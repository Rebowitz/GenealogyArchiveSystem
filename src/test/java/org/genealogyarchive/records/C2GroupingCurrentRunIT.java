package org.genealogyarchive.records;

import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.testsupport.RecordsFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.TransactionException;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C2: B-9 grouping current-run revalidation (Architecture C contract s.4.3; D4-46 Assignment 54).
 * <p>Each chunk transaction must verify, under the capture-session row lock, that its run is RUNNING and is the
 * session's only RUNNING run, and must stay valid until it commits; a superseded, missing or ambiguous run's chunk
 * rolls back whole, and its zero-row counter update can never commit chunk effects. Run-state transitions take the
 * same lock first, so none can invalidate a chunk in progress.
 * <p>Schedules are coordinated with {@link GroupingFaults} pause points and by observing PostgreSQL lock waits, not by
 * timing. The principal late-runner test loses runner A's grouping-session ownership for real: it terminates the
 * database backend holding A's advisory lock, positively identified by lock key and scratch database. Tests marked
 * SIMULATED instead drive a transition or a write directly, as stated in each.
 * <p>Finding 55-01 (startup authority): a runner whose grouping lock session was lost must not close stale runs,
 * register a run or derive chunk authority from a registration. The {@code f55_01_} tests lose runner A's lock
 * session for real in each startup window, let runner B take the lock and register, then resume A.
 */
class C2GroupingCurrentRunIT {

    private static final long WAIT_SECONDS = 60;

    @TempDir
    Path temp;
    RecordsFixture rx;
    JdbcClient jdbc;

    @BeforeEach
    void setUp() throws IOException {
        rx = RecordsFixture.create(temp);
        jdbc = JdbcClient.create(rx.fx.ds);
    }

    @AfterEach
    void tearDown() {
        rx.close();
    }

    // ---- fixtures --------------------------------------------------------------------------------

    /** Three groups of two rows: [f0 f1], [f2 f3], explicit group [f4 f5]. */
    private record Scenario(CaptureSession session, List<ArchivalFile> files) {
        UUID id() {
            return session.captureSessionId();
        }

        String key(int firstRow) {
            return firstRow == 4 ? "g:g" : "s:" + files.get(firstRow).fileId();
        }
    }

    private Scenario threeGroups() {
        List<ArchivalFile> f = rx.files(6);
        CaptureSession s = rx.session("Current run");
        rx.add(s, f);
        rx.start(s, f.get(0));
        rx.start(s, f.get(2));
        rx.mark(s, f.get(4), false, "g", null, null);
        return new Scenario(s, f);
    }

    /** A pause at one point of one group: signals {@code reached}, then waits for {@code resume}. */
    private static final class Pause implements GroupingFaults {
        final GroupingFaults.Point point;
        final String groupKey;
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch resume = new CountDownLatch(1);
        final AtomicReference<UUID> runId = new AtomicReference<>();
        Consumer<UUID> atPause = id -> { };

        Pause(GroupingFaults.Point point, String groupKey) {
            this.point = point;
            this.groupKey = groupKey;
        }

        @Override
        public void reach(GroupingFaults.Point p, UUID run, String key, int chunk) {
            if (p == point && (groupKey == null || groupKey.equals(key)) && reached.getCount() > 0) {
                runId.set(run);
                atPause.accept(run);
                reached.countDown();
                try {
                    if (!resume.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("test pause was never released");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
        }

        void awaitReached() throws InterruptedException {
            assertThat(reached.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("pause " + point + " reached").isTrue();
        }
    }

    /** A pause at one startup point (55-01); records every ordinary point reached after it. */
    private static final class StartupPause implements GroupingFaults {
        final GroupingFaults.StartupPoint point;
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch resume = new CountDownLatch(1);
        final AtomicReference<UUID> runId = new AtomicReference<>();
        final List<GroupingFaults.Point> after = new CopyOnWriteArrayList<>();

        StartupPause(GroupingFaults.StartupPoint point) {
            this.point = point;
        }

        @Override
        public void reach(GroupingFaults.Point p, UUID run, String key, int chunk) {
            if (reached.getCount() == 0) {
                after.add(p);
            }
        }

        @Override
        public void reachStartup(GroupingFaults.StartupPoint p, UUID run) {
            if (p == point && reached.getCount() > 0) {
                runId.set(run);
                reached.countDown();
                try {
                    if (!resume.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("test pause was never released");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
        }

        void awaitReached() throws InterruptedException {
            assertThat(reached.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("pause " + point + " reached").isTrue();
        }
    }

    /** Work on its own thread; the outcome is kept for the test thread. */
    private static final class Runner {
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread thread;

        Runner(Runnable body) {
            thread = new Thread(() -> {
                try {
                    body.run();
                } catch (Throwable t) {
                    failure.set(t);
                }
            });
        }

        static Runner start(Runnable body) {
            Runner r = new Runner(body);
            r.thread.start();
            return r;
        }

        /** A grouping run by the Administrator on its own thread. */
        static Runner apply(GroupingService g, RecordsFixture rx, UUID session) {
            AtomicReference<GroupingRun> out = new AtomicReference<>();
            Runner r = new Runner(() -> out.set(g.apply(rx.admin, session)));
            r.resultSource = out;
            r.thread.start();
            return r;
        }

        private AtomicReference<GroupingRun> resultSource;

        GroupingRun run() {
            return resultSource.get();
        }

        void join() throws InterruptedException {
            thread.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
            assertThat(thread.isAlive()).as("thread finished").isFalse();
        }
    }

    /** A direct connection to this test's scratch database, outside the application pool. */
    private Connection direct() throws SQLException {
        TestDatabase db = rx.fx.db;
        Connection c = DriverManager.getConnection(db.url(), db.user(), db.password());
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT current_database()")) {
            rs.next();
            String name = rs.getString(1);
            assertThat(name).as("scratch database").isEqualTo(db.name()).startsWith(TestDatabase.NAME_PREFIX);
        }
        return c;
    }

    /** Backends of this scratch database holding the session's grouping advisory lock. */
    private List<Integer> groupingLockHolders(Connection c, UUID sessionId) throws SQLException {
        List<Integer> pids = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                WITH k AS (SELECT hashtextextended(?, 7340) AS v)
                SELECT l.pid FROM pg_locks l CROSS JOIN k JOIN pg_stat_activity a ON a.pid = l.pid
                 WHERE l.locktype = 'advisory' AND l.granted AND l.objsubid = 1
                   AND a.datname = current_database()
                   AND l.database = (SELECT oid FROM pg_database WHERE datname = current_database())
                   AND l.classid::bigint = ((k.v >> 32) & 4294967295) AND l.objid::bigint = (k.v & 4294967295)
                """)) {
            ps.setString(1, OperationLocks.key("capture-session-grouping", sessionId));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    pids.add(rs.getInt(1));
                }
            }
        }
        return pids;
    }

    /**
     * ACTUAL session loss: terminates the one backend of this scratch database that holds the session's grouping
     * advisory lock, and waits until the lock is gone.
     */
    private void loseGroupingOwnership(UUID sessionId) throws Exception {
        try (Connection c = direct()) {
            List<Integer> holders = groupingLockHolders(c, sessionId);
            assertThat(holders).as("exactly one holder of the grouping lock").hasSize(1);
            try (PreparedStatement ps = c.prepareStatement("SELECT pg_backend_pid() <> ? AND pg_terminate_backend(?)")) {
                ps.setInt(1, holders.get(0));
                ps.setInt(2, holders.get(0));
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertThat(rs.getBoolean(1)).as("terminated runner A's lock session").isTrue();
                }
            }
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
            while (!groupingLockHolders(c, sessionId).isEmpty()) {
                assertThat(System.nanoTime()).as("advisory lock released").isLessThan(deadline);
                Thread.sleep(20);
            }
        }
    }

    /** Waits until a backend of this scratch database is blocked on a lock while running SQL containing both texts. */
    private void awaitLockWait(String sqlText1, String sqlText2) throws Exception {
        try (Connection c = direct(); PreparedStatement ps = c.prepareStatement("""
                SELECT count(*) FROM pg_stat_activity
                 WHERE datname = current_database() AND wait_event_type = 'Lock' AND pid <> pg_backend_pid()
                   AND query LIKE ? AND query LIKE ?
                """)) {
            ps.setString(1, "%" + sqlText1 + "%");
            ps.setString(2, "%" + sqlText2 + "%");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
            while (true) {
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getLong(1) > 0) {
                        return;
                    }
                }
                assertThat(System.nanoTime()).as("a backend waits on " + sqlText1).isLessThan(deadline);
                Thread.sleep(20);
            }
        }
    }

    /** The pg_stat_activity state of the one backend holding the session's grouping lock. */
    private String groupingLockHolderState(UUID sessionId) throws SQLException {
        try (Connection c = direct()) {
            List<Integer> holders = groupingLockHolders(c, sessionId);
            assertThat(holders).as("exactly one holder of the grouping lock").hasSize(1);
            try (PreparedStatement ps = c.prepareStatement("SELECT state FROM pg_stat_activity WHERE pid = ?")) {
                ps.setInt(1, holders.get(0));
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getString(1);
                }
            }
        }
    }

    /** Every run of the session, as "run_id:state", oldest first. */
    private List<String> sessionRuns(Scenario sc) {
        return jdbc.sql("""
                SELECT run_id || ':' || state FROM gas.grouping_run WHERE capture_session_id = :s
                 ORDER BY started_at, run_id
                """).param("s", sc.id()).query(String.class).list();
    }

    /** A runner that lost its lock session fails on that session's connection: neither a B-9 refusal nor a success. */
    private static void assertRefusedByLostLockSession(Throwable failure) {
        assertThat(failure).as("A refuses: its grouping lock session is gone").isNotNull()
                .isInstanceOfAny(DataAccessException.class, TransactionException.class)
                .isNotInstanceOf(GroupingService.RunNotCurrent.class);
    }

    /** B, legitimately holding the lock, completes all six rows under its own run. */
    private void assertReplacementCompletes(Runner b, Pause bPlanned, Scenario sc) throws InterruptedException {
        UUID runB = bPlanned.runId.get();
        bPlanned.resume.countDown();
        b.join();
        assertThat(b.failure.get()).isNull();
        assertThat(b.run().runId()).isEqualTo(runB);
        assertThat(b.run().state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(b.run().rowsApplied()).isEqualTo(6);
        assertThat(b.run().recordsCreated()).isEqualTo(3);
        for (ArchivalFile f : sc.files()) {
            assertThat(row(f).appliedRunId()).isEqualTo(runB);
        }
        assertAppliedExactlyOnce(sc);
    }

    private CaptureRow row(ArchivalFile f) {
        return rx.row(f.fileId());
    }

    private GroupingRun runOf(UUID runId) {
        return rx.records().context().runs().find(runId).orElseThrow();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    /** Every durable effect a chunk could leave, for before/after comparison. */
    private record Effects(long records, long links, long appliedRows, long rowVersionSum, long chunks,
                           List<String> runCounters, long events) {
    }

    private Effects effects(Scenario sc) {
        String s = "'" + sc.id() + "'";
        List<String> counters = jdbc.sql("""
                SELECT run_id || ':' || state || ':' || rows_applied || ':' || records_created || ':' || records_extended
                       || ':' || rows_conflicted || ':' || rows_held FROM gas.grouping_run
                 WHERE capture_session_id = :s ORDER BY started_at, run_id
                """).param("s", sc.id()).query(String.class).list();
        return new Effects(
                count("SELECT count(*) FROM gas.archival_record WHERE capture_session_id = " + s),
                count("SELECT count(*) FROM gas.record_file l JOIN gas.file_capture_context c ON c.file_id = l.file_id "
                        + "WHERE c.capture_session_id = " + s),
                count("SELECT count(*) FROM gas.file_capture_context WHERE applied_record_id IS NOT NULL AND capture_session_id = " + s),
                count("SELECT coalesce(sum(row_version), 0) FROM gas.file_capture_context WHERE capture_session_id = " + s),
                count("SELECT count(*) FROM gas.grouping_run_group g JOIN gas.grouping_run r ON r.run_id = g.run_id "
                        + "WHERE r.capture_session_id = " + s),
                counters,
                count("SELECT count(*) FROM gas.change_history"));
    }

    private void assertAppliedExactlyOnce(Scenario sc) {
        String s = "'" + sc.id() + "'";
        assertThat(count("SELECT count(*) FROM gas.archival_record WHERE capture_session_id = " + s)).isEqualTo(3);
        for (ArchivalFile f : sc.files()) {
            assertThat(row(f).applied()).isTrue();
            assertThat(count("SELECT count(*) FROM gas.record_file WHERE file_id = '" + f.fileId() + "'")).isEqualTo(1);
        }
    }

    // ---- tests -----------------------------------------------------------------------------------

    /** C2: ordinary current-run grouping is unchanged and each chunk's counters are recorded. */
    @Test
    void c2_ordinaryCurrentRunGroupingSucceeds() {
        Scenario sc = threeGroups();
        List<Boolean> currentAtEachChunk = new ArrayList<>();
        GroupingService g = rx.grouping((p, run, key, c) -> {
            if (p == GroupingFaults.Point.BEFORE_CHUNK_COMMIT) {
                // Inside the chunk transaction, which holds the session lock.
                currentAtEachChunk.add(rx.records().context().runs().isCurrent(run, sc.id()));
            }
        });
        GroupingRun run = g.apply(rx.admin, sc.id());
        assertThat(run.state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(run.rowsApplied()).isEqualTo(6);
        assertThat(run.recordsCreated()).isEqualTo(3);
        assertThat(currentAtEachChunk).containsExactly(true, true, true);
        assertThat(rx.records().context().runs().chunks(run.runId())).hasSize(3);
        assertThat(rx.records().context().runs().isCurrent(run.runId(), sc.id())).as("finished").isFalse();
        assertAppliedExactlyOnce(sc);
    }

    /**
     * C2 principal B-9 late-runner schedule, with ACTUAL session loss: runner A commits its first chunk, then pauses
     * before its next chunk; A's grouping advisory session is terminated; runner B takes the lock, closes A's run,
     * starts its own and pauses; A resumes its late chunk, whose planned rows are still unapplied, unchanged and
     * eligible. A's chunk must refuse with no effect at all; A's committed chunk stays; B then completes the work.
     */
    @Test
    void c2_b9_lateRunnerAfterLostOwnershipRefusesAndTheReplacementRunProgresses() throws Exception {
        Scenario sc = threeGroups();
        Pause aLate = new Pause(GroupingFaults.Point.BEFORE_CHUNK, sc.key(2));
        Runner a = Runner.apply(rx.grouping(aLate), rx, sc.id());
        aLate.awaitReached();
        UUID runA = aLate.runId.get();
        assertThat(row(sc.files().get(0)).applied()).as("A's first chunk committed").isTrue();
        CaptureRow f2Before = row(sc.files().get(2));
        CaptureRow f3Before = row(sc.files().get(3));

        loseGroupingOwnership(sc.id());

        Pause bPlanned = new Pause(GroupingFaults.Point.AFTER_PLAN, null);
        Runner b = Runner.apply(rx.grouping(bPlanned), rx, sc.id());
        bPlanned.awaitReached();
        UUID runB = bPlanned.runId.get();
        assertThat(runOf(runA).state()).as("B closed A's run").isEqualTo(GroupingRun.State.INTERRUPTED);
        assertThat(runOf(runB).state()).isEqualTo(GroupingRun.State.RUNNING);
        // A's late rows remain eligible: unapplied and unchanged.
        assertThat(row(sc.files().get(2))).isEqualTo(f2Before);
        assertThat(row(sc.files().get(3))).isEqualTo(f3Before);
        assertThat(f2Before.applied()).isFalse();
        Effects before = effects(sc);

        aLate.resume.countDown();
        a.join();
        assertThat(a.failure.get()).as("A's late chunk refuses").isInstanceOf(GroupingService.RunNotCurrent.class);
        assertThat(effects(sc)).as("no Record, link, mark, chunk, counter or event effect").isEqualTo(before);
        assertThat(row(sc.files().get(2))).isEqualTo(f2Before);
        assertThat(row(sc.files().get(3))).isEqualTo(f3Before);
        // A's committed chunk is intact.
        assertThat(row(sc.files().get(0)).appliedRunId()).isEqualTo(runA);
        assertThat(row(sc.files().get(1)).appliedRunId()).isEqualTo(runA);
        assertThat(rx.records().context().runs().chunks(runA)).hasSize(1);
        assertThat(runOf(runA).rowsApplied()).isEqualTo(2);

        bPlanned.resume.countDown();
        b.join();
        assertThat(b.failure.get()).isNull();
        assertThat(b.run().state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(b.run().rowsApplied()).isEqualTo(4);
        for (int i = 2; i < 6; i++) {
            assertThat(row(sc.files().get(i)).appliedRunId()).as("row " + i).isEqualTo(runB);
        }
        assertAppliedExactlyOnce(sc);
    }

    /**
     * C2 B-9, ACTUAL session loss, replacement run already finished: B applies only through f1 and completes; A's
     * late chunk still refuses, leaving its rows for the next run.
     */
    @Test
    void c2_b9_lateRunnerRefusesAfterTheReplacementRunCompleted() throws Exception {
        Scenario sc = threeGroups();
        Pause aLate = new Pause(GroupingFaults.Point.BEFORE_CHUNK, sc.key(2));
        Runner a = Runner.apply(rx.grouping(aLate), rx, sc.id());
        aLate.awaitReached();
        loseGroupingOwnership(sc.id());
        GroupingRun b = rx.records().grouping().apply(rx.admin, sc.id(), sc.files().get(1).fileId());
        assertThat(b.state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(b.rowsApplied()).isZero();
        Effects before = effects(sc);

        aLate.resume.countDown();
        a.join();
        assertThat(a.failure.get()).isInstanceOf(GroupingService.RunNotCurrent.class);
        assertThat(effects(sc)).isEqualTo(before);
        assertThat(row(sc.files().get(2)).applied()).isFalse();

        GroupingRun next = rx.records().grouping().apply(rx.admin, sc.id());
        assertThat(next.state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(next.rowsApplied()).isEqualTo(4);
        assertAppliedExactlyOnce(sc);
    }

    private enum Transition { CLOSE_STALE, START, FINISH }

    /**
     * C2 lifecycle race (SIMULATED transition: driven directly through the service's transition methods on another
     * thread, not by a second runner). Runner A pauses inside its first chunk transaction after the current-run check
     * and all effects, before commit. Each transition must wait on the session lock (observed in pg_stat_activity),
     * so A's chunk commits as current with its counters; the transition then applies and A's next chunk refuses.
     * <p>Since 55-01 the startup transitions (CLOSE_STALE, START) require the session's grouping lock, held in the
     * session that runs them: for those two, A's lock session is first actually lost (A's chunk runs on another
     * connection and is unaffected), and the transition takes the lock and runs as its holder. FINISH needs no lock.
     */
    @Test
    void c2_lifecycleTransitionsCannotInvalidateAChunkInProgress() throws Exception {
        for (Transition t : Transition.values()) {
            Scenario sc = threeGroups();
            GroupingService grouping = rx.grouping(GroupingFaults.NONE);
            Pause inChunk = new Pause(GroupingFaults.Point.BEFORE_CHUNK_COMMIT, sc.key(0));
            Runner a = Runner.apply(rx.grouping(inChunk), rx, sc.id());
            inChunk.awaitReached();
            UUID runA = inChunk.runId.get();
            UUID other = UUID.randomUUID();
            if (t != Transition.FINISH) {
                loseGroupingOwnership(sc.id());
            }
            Runner transition = Runner.start(() -> {
                switch (t) {
                    case CLOSE_STALE -> {
                        try (OperationLocks.SessionHeld lock = grouping.lockSession(sc.id()).orElseThrow()) {
                            grouping.closeStaleRuns(lock, sc.id());
                        }
                    }
                    case START -> {
                        try (OperationLocks.SessionHeld lock = grouping.lockSession(sc.id()).orElseThrow()) {
                            grouping.startRun(lock, other, sc.id(), true, rx.admin.userId());
                        }
                    }
                    case FINISH -> grouping.finishRun(sc.id(), runA, GroupingRun.State.INTERRUPTED);
                }
            });
            awaitLockWait("capture_session", "FOR UPDATE");
            assertThat(transition.thread.isAlive()).as(t + " waits").isTrue();
            assertThat(runOf(runA).state()).as(t + ": A still RUNNING during its chunk").isEqualTo(GroupingRun.State.RUNNING);

            inChunk.resume.countDown();
            transition.join();
            assertThat(transition.failure.get()).as(t.name()).isNull();
            a.join();
            assertThat(a.failure.get()).as(t + ": A's next chunk refuses").isInstanceOf(GroupingService.RunNotCurrent.class);
            GroupingRun ra = runOf(runA);
            assertThat(ra.state()).isEqualTo(GroupingRun.State.INTERRUPTED);
            assertThat(ra.rowsApplied()).as(t + ": A's chunk committed with its counters").isEqualTo(2);
            assertThat(rx.records().context().runs().chunks(runA)).hasSize(1);
            assertThat(row(sc.files().get(0)).appliedRunId()).isEqualTo(runA);
            assertThat(row(sc.files().get(2)).applied()).as(t + ": nothing after the transition").isFalse();
            if (t == Transition.START) {
                assertThat(runOf(other).state()).isEqualTo(GroupingRun.State.RUNNING);
                assertThat(rx.records().context().runs().isCurrent(other, sc.id())).isTrue();
            }
            GroupingRun next = rx.records().grouping().apply(rx.admin, sc.id());
            assertThat(next.state()).isEqualTo(GroupingRun.State.COMPLETED);
            assertThat(next.rowsApplied()).isEqualTo(4);
            assertAppliedExactlyOnce(sc);
            if (t == Transition.START) {
                assertThat(runOf(other).state()).as("closed as stale by the next run").isEqualTo(GroupingRun.State.INTERRUPTED);
            }
        }
    }

    /** C2: missing, foreign, finished or ambiguous current-run authority is refused by the check itself. */
    @Test
    void c2_missingOrAmbiguousCurrentRunAuthorityIsNotCurrent() {
        Scenario sc = threeGroups();
        Scenario other = threeGroups();
        var ctx = rx.records().context();
        UUID r1 = UUID.randomUUID();
        UUID r2 = UUID.randomUUID();
        UUID foreign = UUID.randomUUID();
        // SIMULATED: runs inserted directly with the repository, bypassing the service's start.
        ctx.tx().executeWithoutResult(s -> ctx.runs().start(foreign, other.id(), true, Instant.now(), rx.admin.userId()));
        ctx.tx().executeWithoutResult(s -> ctx.runs().start(r1, sc.id(), true, Instant.now(), rx.admin.userId()));
        assertThat(ctx.runs().isCurrent(r1, sc.id())).isTrue();
        assertThat(ctx.runs().isCurrent(UUID.randomUUID(), sc.id())).as("missing").isFalse();
        assertThat(ctx.runs().isCurrent(foreign, sc.id())).as("another session's run").isFalse();
        ctx.tx().executeWithoutResult(s -> ctx.runs().start(r2, sc.id(), true, Instant.now(), rx.admin.userId()));
        assertThat(ctx.runs().isCurrent(r1, sc.id())).as("ambiguous").isFalse();
        assertThat(ctx.runs().isCurrent(r2, sc.id())).as("ambiguous").isFalse();
        ctx.tx().executeWithoutResult(s -> ctx.runs().finish(r1, GroupingRun.State.INTERRUPTED, Instant.now()));
        assertThat(ctx.runs().isCurrent(r1, sc.id())).as("finished").isFalse();
        assertThat(ctx.runs().isCurrent(r2, sc.id())).isTrue();
        // The service's start makes the new run the only current one.
        UUID r3 = UUID.randomUUID();
        GroupingService grouping = rx.grouping(GroupingFaults.NONE);
        try (OperationLocks.SessionHeld lock = grouping.lockSession(sc.id()).orElseThrow()) {
            grouping.startRun(lock, r3, sc.id(), true, rx.admin.userId());
        }
        assertThat(runOf(r2).state()).isEqualTo(GroupingRun.State.INTERRUPTED);
        assertThat(ctx.runs().isCurrent(r3, sc.id())).isTrue();
    }

    /**
     * C2: ambiguous authority during a run (SIMULATED: a second RUNNING run inserted directly, bypassing the service's
     * start, while A pauses before its second chunk). A's chunk refuses with no effect; its first chunk stays.
     */
    @Test
    void c2_aChunkRefusesWhenTheCurrentRunIsAmbiguous() throws Exception {
        Scenario sc = threeGroups();
        Pause aLate = new Pause(GroupingFaults.Point.BEFORE_CHUNK, sc.key(2));
        Runner a = Runner.apply(rx.grouping(aLate), rx, sc.id());
        aLate.awaitReached();
        var ctx = rx.records().context();
        UUID intruder = UUID.randomUUID();
        ctx.tx().executeWithoutResult(s -> ctx.runs().start(intruder, sc.id(), true, Instant.now(), rx.admin.userId()));
        long records = count("SELECT count(*) FROM gas.archival_record WHERE capture_session_id = '" + sc.id() + "'");
        long chunks = ctx.runs().chunks(aLate.runId.get()).size();

        aLate.resume.countDown();
        a.join();
        assertThat(a.failure.get()).isInstanceOf(GroupingService.RunNotCurrent.class);
        assertThat(count("SELECT count(*) FROM gas.archival_record WHERE capture_session_id = '" + sc.id() + "'"))
                .isEqualTo(records);
        assertThat(ctx.runs().chunks(aLate.runId.get())).hasSize((int) chunks);
        assertThat(row(sc.files().get(2)).applied()).isFalse();
        assertThat(row(sc.files().get(0)).applied()).isTrue();
        assertThat(runOf(aLate.runId.get()).rowsApplied()).isEqualTo(2);

        GroupingRun next = rx.records().grouping().apply(rx.admin, sc.id());
        assertThat(next.state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(runOf(intruder).state()).isEqualTo(GroupingRun.State.INTERRUPTED);
        assertAppliedExactlyOnce(sc);
    }

    /**
     * C2: a zero-row counter update rolls back the whole chunk. SIMULATED writer: the run is set INTERRUPTED by a
     * direct UPDATE that bypasses the session lock every product transition takes, after A's chunk passed its
     * current-run check (A is held waiting on a worksheet-row lock taken by the test). The chunk's links, marks,
     * Record and chunk row are all written, then its counter update touches no row: nothing may commit.
     */
    @Test
    void c2_aZeroRowCounterUpdateLeavesNoChunkEffects() throws Exception {
        Scenario sc = threeGroups();
        ArchivalFile second = sc.files().get(1);
        try (Connection rowLock = direct(); Connection writer = direct()) {
            rowLock.setAutoCommit(false);
            Pause before = new Pause(GroupingFaults.Point.BEFORE_CHUNK, sc.key(0));
            before.atPause = run -> {
                try (PreparedStatement ps = rowLock.prepareStatement(
                        "SELECT 1 FROM gas.file_capture_context WHERE file_id = ? FOR UPDATE")) {
                    ps.setObject(1, second.fileId());
                    ps.executeQuery().close();
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            };
            before.resume.countDown(); // pass straight through after taking the row lock
            Runner a = Runner.apply(rx.grouping(before), rx, sc.id());
            before.awaitReached();
            UUID runA = before.runId.get();
            awaitLockWait("file_capture_context", "FOR UPDATE");
            Effects atCheck = effects(sc);
            try (PreparedStatement ps = writer.prepareStatement("""
                    UPDATE gas.grouping_run SET state = 'INTERRUPTED', finished_at = now()
                     WHERE run_id = ? AND state = 'RUNNING'
                    """)) {
                ps.setObject(1, runA);
                assertThat(ps.executeUpdate()).isEqualTo(1);
            }
            rowLock.rollback();
            a.join();
            assertThat(a.failure.get()).isInstanceOf(GroupingService.RunNotCurrent.class);
            Effects after = effects(sc);
            assertThat(after.records()).isZero();
            assertThat(after.links()).isZero();
            assertThat(after.appliedRows()).isZero();
            assertThat(after.chunks()).isZero();
            assertThat(after.rowVersionSum()).isEqualTo(atCheck.rowVersionSum());
            assertThat(after.events()).isEqualTo(atCheck.events());
            assertThat(runOf(runA).rowsApplied()).isZero();
            assertThat(runOf(runA).recordsCreated()).isZero();
        }
        GroupingRun next = rx.records().grouping().apply(rx.admin, sc.id());
        assertThat(next.state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertAppliedExactlyOnce(sc);
    }

    // ---- finding 55-01: startup authority -------------------------------------------------------

    /**
     * 55-01 window A, ACTUAL session loss before stale-run closure. Runner A takes the grouping lock and pauses before
     * closing stale runs; the backend holding A's lock is terminated; runner B takes the lock, closes stale runs,
     * plans, registers and pauses with every row unapplied; A resumes. A's closure runs in its lost lock session, so it
     * fails at its first statement: A does not interrupt B, plan, register or apply anything. B stays the session's
     * only current run and completes.
     */
    @Test
    void f55_01_runnerThatLostItsLockBeforeStaleClosureCannotInterruptTheReplacement() throws Exception {
        Scenario sc = threeGroups();
        var ctx = rx.records().context();
        StartupPause aStart = new StartupPause(GroupingFaults.StartupPoint.BEFORE_STALE_CLOSE);
        Runner a = Runner.apply(rx.grouping(aStart), rx, sc.id());
        aStart.awaitReached();
        assertThat(groupingLockHolderState(sc.id())).as("A's lock session, idle before closure").isEqualTo("idle");
        loseGroupingOwnership(sc.id());

        Pause bPlanned = new Pause(GroupingFaults.Point.AFTER_PLAN, null);
        Runner b = Runner.apply(rx.grouping(bPlanned), rx, sc.id());
        bPlanned.awaitReached();
        UUID runB = bPlanned.runId.get();
        assertThat(sessionRuns(sc)).containsExactly(runB + ":RUNNING");
        assertThat(ctx.runs().isCurrent(runB, sc.id())).isTrue();
        Effects before = effects(sc);
        assertThat(before.appliedRows()).isZero();

        aStart.resume.countDown();
        a.join();
        assertRefusedByLostLockSession(a.failure.get());
        assertThat(aStart.after).as("A never planned, registered or applied").isEmpty();
        assertThat(sessionRuns(sc)).as("B not interrupted; no run of A").containsExactly(runB + ":RUNNING");
        assertThat(ctx.runs().isCurrent(runB, sc.id())).isTrue();
        assertThat(effects(sc)).isEqualTo(before);

        assertReplacementCompletes(b, bPlanned, sc);
    }

    /**
     * 55-01 window B, ACTUAL session loss between stale-run closure and registration. A stale RUNNING run is left by a
     * stopped process (SIMULATED: inserted directly). Runner A takes the lock and performs its authorized closure of
     * that run, then pauses before planning; A's lock backend is terminated; runner B takes the lock, registers and
     * pauses with every row unapplied; A resumes, plans and attempts its late registration. The registration runs in
     * A's lost lock session and fails: A neither supersedes B nor registers, so it gains no chunk authority and applies
     * nothing. B completes.
     */
    @Test
    void f55_01_runnerThatLostItsLockBeforeRegistrationCannotSupersedeTheReplacement() throws Exception {
        Scenario sc = threeGroups();
        var ctx = rx.records().context();
        UUID stale = UUID.randomUUID();
        ctx.tx().executeWithoutResult(s -> ctx.runs().start(stale, sc.id(), true, Instant.now(), rx.admin.userId()));
        Pause aBeforePlan = new Pause(GroupingFaults.Point.BEFORE_PLAN, null);
        Runner a = Runner.apply(rx.grouping(aBeforePlan), rx, sc.id());
        aBeforePlan.awaitReached();
        assertThat(sessionRuns(sc)).as("A's authorized closure").containsExactly(stale + ":INTERRUPTED");
        loseGroupingOwnership(sc.id());

        Pause bPlanned = new Pause(GroupingFaults.Point.AFTER_PLAN, null);
        Runner b = Runner.apply(rx.grouping(bPlanned), rx, sc.id());
        bPlanned.awaitReached();
        UUID runB = bPlanned.runId.get();
        assertThat(sessionRuns(sc)).containsExactly(stale + ":INTERRUPTED", runB + ":RUNNING");
        Effects before = effects(sc);
        assertThat(before.appliedRows()).isZero();

        aBeforePlan.resume.countDown();
        a.join();
        assertRefusedByLostLockSession(a.failure.get());
        assertThat(sessionRuns(sc)).as("B not superseded; no run of A")
                .containsExactly(stale + ":INTERRUPTED", runB + ":RUNNING");
        assertThat(ctx.runs().isCurrent(runB, sc.id())).isTrue();
        assertThat(effects(sc)).isEqualTo(before);

        assertReplacementCompletes(b, bPlanned, sc);
    }

    /**
     * 55-01 check-to-mutation race at registration, ACTUAL session loss. Runner A pauses inside its start transaction,
     * after verifying there that it holds the lock, closing other RUNNING runs and inserting its run, before commit.
     * That transaction is observed running in A's lock session ("idle in transaction"). The backend is terminated,
     * which ends the transaction together with the lock: runner B takes the lock and registers. A resumes and its
     * commit fails; its run never existed, and B completes. A passed check therefore cannot be followed by a mutation
     * committed without the lock.
     */
    @Test
    void f55_01_startupAuthorityLostAfterTheCheckCannotCommitTheRegistration() throws Exception {
        Scenario sc = threeGroups();
        var ctx = rx.records().context();
        StartupPause aInStart = new StartupPause(GroupingFaults.StartupPoint.BEFORE_START_COMMIT);
        Runner a = Runner.apply(rx.grouping(aInStart), rx, sc.id());
        aInStart.awaitReached();
        UUID runA = aInStart.runId.get();
        assertThat(groupingLockHolderState(sc.id())).as("A's start transaction runs in its lock session")
                .isEqualTo("idle in transaction");
        assertThat(ctx.runs().find(runA)).as("not yet committed").isEmpty();
        loseGroupingOwnership(sc.id());

        Pause bPlanned = new Pause(GroupingFaults.Point.AFTER_PLAN, null);
        Runner b = Runner.apply(rx.grouping(bPlanned), rx, sc.id());
        bPlanned.awaitReached();
        UUID runB = bPlanned.runId.get();
        assertThat(sessionRuns(sc)).containsExactly(runB + ":RUNNING");
        Effects before = effects(sc);

        aInStart.resume.countDown();
        a.join();
        assertRefusedByLostLockSession(a.failure.get());
        assertThat(aInStart.after).as("A never planned its run or applied").isEmpty();
        assertThat(ctx.runs().find(runA)).as("A's registration never committed").isEmpty();
        assertThat(sessionRuns(sc)).containsExactly(runB + ":RUNNING");
        assertThat(ctx.runs().isCurrent(runB, sc.id())).isTrue();
        assertThat(effects(sc)).isEqualTo(before);

        assertReplacementCompletes(b, bPlanned, sc);
    }
}
