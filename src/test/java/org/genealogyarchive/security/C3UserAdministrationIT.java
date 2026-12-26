package org.genealogyarchive.security;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.cli.Cli;
import org.genealogyarchive.data.AppUserRepository;
import org.genealogyarchive.data.ChangeHistoryRepository;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.OutermostTransactions;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.ChangeRecorder;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.ArchiveFixtures;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.genealogyarchive.testsupport.ArchiveFixtures.PASSWORD;

/**
 * Gate C increment C3: D-LP-9(a) administrator coordination (owner decision OD-1, GAS-P4-003; lock-protocol proposal
 * s.4.10; acceptance population LP-14b (i)-(vi) with its revision-3.3 amendment, the fourth assessment s.8 gate items
 * 1-8). Every test drives the product {@link UserService} on real PostgreSQL transactions, coordinated by
 * {@link UserAdministrationFaults} pause points and by observing PostgreSQL lock waits ({@code pg_locks},
 * {@code pg_blocking_pids}), never by timing. No code under test retries a deadlock; every statement, COMMIT and
 * ROLLBACK outcome is collected with a controller deadline independent of {@code deadlock_timeout} and
 * {@code lock_timeout}.
 * <p>The {@code lp14a_} test is a BASE characterisation (DB class): the removed administrator check
 * ({@code SELECT ... FOR UPDATE} of the enabled administrators) is replayed verbatim on a controller connection
 * against the product history writer, and the old cycle produces an actual 40P01. It does not exercise the new code.
 */
class C3UserAdministrationIT {

    private static final long WAIT_SECONDS = 60;
    /** The removed accepted administrator check, verbatim (GAS-P4-003). Used only by the BASE characterisation. */
    private static final String REMOVED_ADMINISTRATOR_CHECK =
            "SELECT user_id FROM gas.app_user WHERE role = 'ADMINISTRATOR' AND enabled ORDER BY user_id FOR UPDATE";
    private static final String KEY_LOCKS = """
            SELECT pid, granted FROM pg_locks
             WHERE locktype = 'advisory' AND classid = 7340 AND objid = 1 AND objsubid = 2
               AND database = (SELECT oid FROM pg_database WHERE datname = current_database())
            """;

    @TempDir
    Path temp;

    private TestDatabase db;
    private HikariDataSource ds;
    private CoreServices core;
    private JdbcClient jdbc;
    private ExecutorService pool;
    private final List<AutoCloseable> closeables = new ArrayList<>();
    private final Map<String, Consumer<UUID>> hooks = new ConcurrentHashMap<>();
    private final UserAdministrationFaults faults = (point, userId) -> {
        Consumer<UUID> hook = hooks.get(point + ":" + userId);
        if (hook != null) {
            hook.accept(userId);
        }
    };
    private UserService users;
    private AppUser a1;
    private AppUser a2;
    private AppUser editor;

    @BeforeEach
    void setUp() {
        db = TestDatabase.createFresh();
        ds = DataSources.create(db.settings(), "c3", 12);
        new SchemaMigrator(ds).migrate();
        core = ArchiveFixtures.services(ds);
        core.archives().initialize(Actor.commandLine(), "C3 Test");
        jdbc = JdbcClient.create(ds);
        pool = Executors.newCachedThreadPool();
        users = service(ds);
        a1 = core.users().create(Actor.commandLine(), "admin1", "Admin One", Role.ADMINISTRATOR, PASSWORD);
        a2 = core.users().create(Actor.commandLine(), "admin2", "Admin Two", Role.ADMINISTRATOR, PASSWORD);
        editor = core.users().create(a1.asActor(), "editor", "Editor", Role.EDITOR, PASSWORD);
        assertThat(a1.userId()).isNotEqualTo(a2.userId());
    }

    @AfterEach
    void tearDown() throws Exception {
        pool.shutdownNow();
        for (AutoCloseable c : closeables) {
            c.close();
        }
        ds.close();
        db.close();
    }

    // ---- fixtures and controller helpers -----------------------------------------------------------

    /** The product service over {@code dataSource}, with this test's fault points. */
    private UserService service(HikariDataSource dataSource) {
        return new UserService(new AppUserRepository(dataSource),
                new ChangeRecorder(new ChangeHistoryRepository(dataSource), Clock.systemUTC()),
                core.passwordHasher(), Transactions.template(dataSource), Clock.systemUTC(), faults);
    }

    /** A pause at one point for one target user: records its backend and isolation, signals, waits to resume. */
    private final class Pause implements Consumer<UUID> {
        final JdbcClient inTransaction;
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch resume = new CountDownLatch(1);
        volatile int pid;
        volatile String isolation;
        volatile RuntimeException throwOnResume;

        Pause(UserAdministrationFaults.Point point, UUID target, HikariDataSource dataSource) {
            this.inTransaction = JdbcClient.create(dataSource);
            hooks.put(point + ":" + target, this);
        }

        Pause(UserAdministrationFaults.Point point, UUID target) {
            this(point, target, ds);
        }

        @Override
        public void accept(UUID userId) {
            if (reached.getCount() == 0) {
                return;
            }
            // Both statements run on the service's own transaction connection and take no lock.
            pid = inTransaction.sql("SELECT pg_backend_pid()").query(Integer.class).single();
            isolation = inTransaction.sql("SELECT current_setting('transaction_isolation')").query(String.class).single();
            reached.countDown();
            try {
                if (!resume.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("test pause was never released");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            if (throwOnResume != null) {
                throw throwOnResume;
            }
        }

        void awaitReached() throws InterruptedException {
            assertThat(reached.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("pause reached").isTrue();
        }

        void release() {
            resume.countDown();
        }
    }

    /**
     * One transaction on its own pooled connection, driven step by step from the controller. A failing step rolls
     * the transaction back; {@link #commit} ends it and returns the COMMIT outcome.
     */
    private final class TxWorker {
        private record Step(Callable<Object> body, CompletableFuture<Object> result) {
        }

        private final BlockingQueue<Optional<Step>> steps = new LinkedBlockingQueue<>();
        private final CompletableFuture<Void> done;

        TxWorker() {
            TransactionTemplate tx = Transactions.template(ds);
            done = CompletableFuture.runAsync(() -> tx.executeWithoutResult(status -> {
                while (true) {
                    Optional<Step> next;
                    try {
                        next = steps.poll(WAIT_SECONDS, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                    if (next == null) {
                        throw new IllegalStateException("worker was never ended");
                    }
                    if (next.isEmpty()) {
                        return;
                    }
                    try {
                        next.get().result().complete(next.get().body().call());
                    } catch (Exception e) {
                        next.get().result().completeExceptionally(e);
                        throw e instanceof RuntimeException r ? r : new IllegalStateException(e);
                    }
                }
            }), pool);
        }

        @SuppressWarnings("unchecked")
        <T> CompletableFuture<T> submit(Callable<T> body) {
            CompletableFuture<Object> result = new CompletableFuture<>();
            steps.add(Optional.of(new Step((Callable<Object>) body, result)));
            return (CompletableFuture<T>) result;
        }

        int pid() throws Exception {
            return submit(() -> jdbc.sql("SELECT pg_backend_pid()").query(Integer.class).single())
                    .get(WAIT_SECONDS, TimeUnit.SECONDS);
        }

        CompletableFuture<Void> commit() {
            steps.add(Optional.empty());
            return done;
        }
    }

    /** History written by the product recorder, with {@code actor}: a foreign-key KEY SHARE on the actor's row. */
    private Callable<UUID> history(AppUser actor) {
        ChangeRecorder recorder = new ChangeRecorder(new ChangeHistoryRepository(ds), Clock.systemUTC());
        return () -> recorder.record(actor.asActor(), "lp14_probe", UUID.randomUUID(), "PROBE",
                List.of(FieldChange.set("probe", FieldClass.CORRECTABLE, "x")), null);
    }

    /** The shared non-user resource of the s.11.5 schedule: the archive row, locked FOR UPDATE. */
    private Callable<Integer> lockResource() {
        return () -> jdbc.sql("SELECT 1 FROM gas.archive_instance FOR UPDATE").query(Integer.class).list().size();
    }

    /** Waits until some backend is waiting on a lock held by {@code blockerPid}; returns its pid. */
    private int awaitWaiterOn(int blockerPid) throws Exception {
        return awaitWaiterOn(blockerPid, null);
    }

    private int awaitWaiterOn(int blockerPid, String waitEvent) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (System.nanoTime() < deadline) {
            try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement("""
                    SELECT pid, wait_event FROM pg_stat_activity
                     WHERE datname = current_database() AND wait_event_type = 'Lock'
                       AND ? = ANY (pg_blocking_pids(pid))
                    """)) {
                ps.setInt(1, blockerPid);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (waitEvent == null || waitEvent.equals(rs.getString(2))) {
                            return rs.getInt(1);
                        }
                    }
                }
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no backend waited on " + blockerPid + (waitEvent == null ? "" : " (" + waitEvent + ")"));
    }

    /** Waits until a backend waits for the user-administration key with exactly {@code holderPid} as blocker. */
    private int awaitKeyWaiterBlockedBy(int holderPid) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (System.nanoTime() < deadline) {
            for (KeyLock l : keyLocks()) {
                if (!l.granted()) {
                    List<Integer> blockers = jdbc.sql("SELECT unnest(pg_blocking_pids(?))").param(l.pid())
                            .query(Integer.class).list();
                    assertThat(blockers).as("blockers of the key waiter").containsExactly(holderPid);
                    return l.pid();
                }
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no backend waited on the user-administration key");
    }

    private record KeyLock(int pid, boolean granted) {
    }

    private List<KeyLock> keyLocks() {
        return jdbc.sql(KEY_LOCKS).query((rs, n) -> new KeyLock(rs.getInt(1), rs.getBoolean(2))).list();
    }

    /** The locks a backend holds: "locktype mode" per row, excluding its own virtualxid. */
    private List<String> locksOf(int pid) {
        return jdbc.sql("""
                SELECT locktype || ' ' || mode || coalesce(' ' || classid || '/' || objid || '/' || objsubid, '')
                  FROM pg_locks WHERE pid = ? AND granted AND locktype <> 'virtualxid' ORDER BY 1
                """).param(pid).query(String.class).list();
    }

    private static <T> T get(CompletableFuture<T> f) throws Exception {
        return f.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    private static Throwable failure(CompletableFuture<?> f) throws Exception {
        try {
            f.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            return e.getCause();
        }
        throw new AssertionError("expected a failure, but the call completed");
    }

    private static String sqlState(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException s && s.getSQLState() != null) {
                return s.getSQLState();
            }
        }
        return null;
    }

    private static boolean isDeadlock(Throwable t) {
        return "40P01".equals(sqlState(t));
    }

    private <T> CompletableFuture<T> async(Callable<T> body) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return body.call();
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }, pool);
    }

    /** The enabled administrator the removed check locked first (PostgreSQL uuid order), and the other. */
    private AppUser lowAdministrator() {
        return LockSequence.compareUnsigned(a1.userId(), a2.userId()) < 0 ? a1 : a2;
    }

    private AppUser highAdministrator() {
        return lowAdministrator() == a1 ? a2 : a1;
    }

    private AppUser fresh(AppUser u) {
        return core.users().get(a1.asActor(), u.userId());
    }

    private List<ChangeRecord> historyOf(AppUser u) {
        return core.history().forObject(a1.asActor(), UserService.OBJECT_TYPE, u.userId());
    }

    private List<UUID> enabledAdministrators() {
        return jdbc.sql("SELECT user_id FROM gas.app_user WHERE role = 'ADMINISTRATOR' AND enabled ORDER BY user_id")
                .query(UUID.class).list();
    }

    private static void assertCorrected(ChangeRecord r, AppUser actor, String field, Object from, Object to) {
        assertThat(r.changeKind()).isEqualTo("CORRECTED");
        assertThat(r.actorKind()).isEqualTo(Actor.Kind.USER);
        assertThat(r.actorUserId()).isEqualTo(actor.userId());
        assertThat(r.actorLabel()).isEqualTo(actor.username());
        assertThat(r.fieldChanges()).filteredOn(FieldChange::changed).singleElement().satisfies(c -> {
            assertThat(c.field()).isEqualTo(field);
            assertThat(c.before()).isEqualTo(String.valueOf(from));
            assertThat(c.after()).isEqualTo(String.valueOf(to));
        });
    }

    private void assertKeyFree() {
        assertThat(keyLocks()).as("no backend holds or waits for (7340, 1)").isEmpty();
    }

    /** Holds the user-administration key from a controller session, as a blocker for refusal timing checks. */
    private Connection holdKeyFromController() throws SQLException {
        Connection c = db.connect();
        try (Statement s = c.createStatement()) {
            s.execute("SELECT pg_advisory_lock(7340, 1)");
        }
        closeables.add(c);
        return c;
    }

    // ---- LP-14a: BASE characterisation of the removed check (DB class) -------------------------------

    /**
     * LP-14a / gate item 1 (BASE, DB class; proposal s.11.5): two product history writers and the removed
     * administrator check, replayed verbatim on a controller connection, form the old three-transaction cycle
     * A -> T1 -> T2 -> A and PostgreSQL reports an actual 40P01. Characterises the defect that C3 removes; the
     * product path no longer contains this statement (see the {@code lp14b_} tests).
     */
    @Test
    void lp14a_base_removedAdministratorCheckDeadlocksWithHistoryWriters() throws Exception {
        AppUser lo = lowAdministrator();
        AppUser hi = highAdministrator();
        TxWorker t1 = new TxWorker();
        TxWorker t2 = new TxWorker();
        int t1Pid = t1.pid();
        int t2Pid = t2.pid();
        get(t1.submit(history(hi)));                       // T1: history as hi (KEY SHARE hi)
        get(t2.submit(lockResource()));                    // T2: resource FOR UPDATE

        Connection a = db.connect();
        closeables.add(a);
        a.setAutoCommit(false);
        int aPid;
        try (Statement s = a.createStatement(); ResultSet rs = s.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            aPid = rs.getInt(1);
        }
        CompletableFuture<Integer> check = async(() -> {
            try (Statement s = a.createStatement(); ResultSet rs = s.executeQuery(REMOVED_ADMINISTRATOR_CHECK)) {
                int n = 0;
                while (rs.next()) {
                    n++;
                }
                return n;
            }
        });
        assertThat(awaitWaiterOn(t1Pid)).as("A holds lo and waits on hi, held by T1").isEqualTo(aPid);
        CompletableFuture<Integer> t1Lock = t1.submit(lockResource());
        assertThat(awaitWaiterOn(t2Pid)).as("T1 waits on the resource, held by T2").isEqualTo(t1Pid);
        CompletableFuture<UUID> t2History = t2.submit(history(lo)); // T2: KEY SHARE lo, held FOR UPDATE by A

        // Collect every outcome: exactly one participant is the deadlock victim.
        CompletableFuture<Void> aEnd = check.handle((r, e) -> {
            try {
                a.rollback();
            } catch (SQLException ex) {
                throw new IllegalStateException(ex);
            }
            return null;
        });
        CompletableFuture<Void> t1End = t1Lock.handle((r, e) -> null).thenCompose(x -> t1.commit());
        CompletableFuture<Void> t2End = t2History.handle((r, e) -> null).thenCompose(x -> t2.commit());
        List<Throwable> outcomes = new ArrayList<>();
        for (CompletableFuture<?> f : List.of(check, t1Lock, t2History)) {
            try {
                get(f);
                outcomes.add(null);
            } catch (ExecutionException e) {
                outcomes.add(e.getCause());
            }
        }
        assertThat(outcomes.stream().filter(t -> t != null && isDeadlock(t)).count()).as("one 40P01 victim").isEqualTo(1);
        assertThat(outcomes.stream().filter(t -> t != null && !isDeadlock(t))).as("no other failure").isEmpty();
        get(aEnd);
        for (CompletableFuture<Void> end : List.of(t1End, t2End)) {
            try {
                get(end);
            } catch (ExecutionException e) {
                assertThat(isDeadlock(e.getCause())).as("only the victim's transaction fails").isTrue();
            }
        }
    }

    // ---- LP-14b (i): the old actors under the new key ----------------------------------------------

    /**
     * LP-14b (i) / gate item 2 (ACC): the same schedule with the product role change. A takes the key, reads the
     * administrators without locking them and demotes a2 while T1 holds a KEY SHARE on a2; it pauses before commit
     * still holding the key, a2's row and its own history. T1 then waits on T2, T2 writes history as a1 without
     * waiting, and every participant commits. No 40P01, 55P03 or cancellation.
     */
    @Test
    void lp14b_i_oldCycleIsGoneAndAllThreeComplete() throws Exception {
        AppUser lo = lowAdministrator();
        AppUser hi = highAdministrator();
        TxWorker t1 = new TxWorker();
        TxWorker t2 = new TxWorker();
        int t2Pid = t2.pid();
        int t1Pid = t1.pid();
        get(t1.submit(history(hi)));
        get(t2.submit(lockResource()));

        Pause aPaused = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, hi.userId());
        CompletableFuture<AppUser> a = async(() ->
                users.update(lo.asActor(), hi.userId(), hi.version(), hi.displayName(), Role.EDITOR, true));
        aPaused.awaitReached();                             // A never waited on T1's KEY SHARE

        CompletableFuture<Integer> t1Lock = t1.submit(lockResource());
        assertThat(awaitWaiterOn(t2Pid)).isEqualTo(t1Pid);
        get(t2.submit(history(lo)));                        // no wait on A
        get(t2.commit());
        assertThat(get(t1Lock)).isEqualTo(1);
        get(t1.commit());
        aPaused.release();
        AppUser demoted = get(a);

        assertThat(demoted.role()).isEqualTo(Role.EDITOR);
        assertThat(demoted.version()).isEqualTo(hi.version() + 1);
        assertThat(enabledAdministrators()).containsExactly(lo.userId());
        assertThat(historyOf(hi)).filteredOn(r -> r.changeKind().equals("CORRECTED")).singleElement()
                .satisfies(r -> assertCorrected(r, lo, "role", Role.ADMINISTRATOR, Role.EDITOR));
        assertKeyFree();
    }

    // ---- LP-14b (ii): key queueing ------------------------------------------------------------------

    /**
     * LP-14b (ii) / gate items 3 and 7: role change A1 holds the key; at that point the key is the only lock its
     * transaction holds (first statement) and the transaction is READ COMMITTED. Role change A2 is observed waiting
     * on the advisory key with A1 as its only blocker, before touching its target. Both commit, in order.
     */
    @Test
    void lp14b_ii_secondRoleChangeQueuesOnTheAdvisoryKey() throws Exception {
        AppUser n1 = core.users().create(a1.asActor(), "n1", "N One", Role.EDITOR, PASSWORD);
        AppUser n2 = core.users().create(a1.asActor(), "n2", "N Two", Role.EDITOR, PASSWORD);
        Pause first = new Pause(UserAdministrationFaults.Point.KEY_HELD, n1.userId());
        CompletableFuture<AppUser> c1 = async(() ->
                users.update(a1.asActor(), n1.userId(), n1.version(), "N One", Role.VIEWER, true));
        first.awaitReached();
        assertThat(first.isolation).isEqualTo("read committed");
        assertThat(locksOf(first.pid)).as("the key is the transaction's first and only lock")
                .containsExactly("advisory ExclusiveLock 7340/1/2");

        CompletableFuture<AppUser> c2 = async(() ->
                users.update(a2.asActor(), n2.userId(), n2.version(), "N Two", Role.VIEWER, true));
        int waiter = awaitKeyWaiterBlockedBy(first.pid);
        assertThat(locksOf(waiter)).as("the waiter holds nothing").isEmpty();
        assertThat(jdbc.sql("SELECT 1 FROM gas.app_user WHERE user_id = ? FOR UPDATE NOWAIT").param(n2.userId())
                .query(Integer.class).list()).as("A2 has not touched its target").hasSize(1);
        assertThat(c2).isNotDone();

        first.release();
        AppUser r1 = get(c1);
        AppUser r2 = get(c2);
        assertThat(r1.role()).isEqualTo(Role.VIEWER);
        assertThat(r2.role()).isEqualTo(Role.VIEWER);
        ChangeRecord h1 = historyOf(n1).stream().filter(r -> r.changeKind().equals("CORRECTED")).findFirst().orElseThrow();
        ChangeRecord h2 = historyOf(n2).stream().filter(r -> r.changeKind().equals("CORRECTED")).findFirst().orElseThrow();
        assertCorrected(h1, a1, "role", Role.EDITOR, Role.VIEWER);
        assertCorrected(h2, a2, "role", Role.EDITOR, Role.VIEWER);
        assertThat(h2.occurredAt()).as("A2 ran after A1 released the key").isAfterOrEqualTo(h1.occurredAt());
        assertKeyFree();
    }

    // ---- LP-14b (iii): last-administrator race ------------------------------------------------------

    /**
     * LP-14b (iii) / gate item 4, first changer commits. Each of the last two administrators demotes the other. The
     * second waits on the key, then reads the administrators afresh and gets the accepted rule outcome; one enabled
     * administrator remains. Run on connections whose session default is REPEATABLE READ: only the explicit
     * READ COMMITTED of the update makes the read after the key fresh (otherwise both demotions would commit).
     */
    @Test
    void lp14b_iii_lastAdministratorRaceFreshReadUnderRepeatableReadDefault() throws Exception {
        HikariDataSource rr = repeatableReadDefaultPool();
        assertThat(JdbcClient.create(rr).sql("SELECT current_setting('default_transaction_isolation')")
                .query(String.class).single()).isEqualTo("repeatable read");
        UserService rrUsers = service(rr);
        Pause first = new Pause(UserAdministrationFaults.Point.KEY_HELD, a2.userId(), rr);
        CompletableFuture<AppUser> demoteA2 = async(() ->
                rrUsers.update(a1.asActor(), a2.userId(), a2.version(), "Admin Two", Role.EDITOR, true));
        first.awaitReached();
        assertThat(first.isolation).isEqualTo("read committed");
        CompletableFuture<AppUser> demoteA1 = async(() ->
                rrUsers.update(a2.asActor(), a1.userId(), a1.version(), "Admin One", Role.EDITOR, true));
        awaitKeyWaiterBlockedBy(first.pid);
        first.release();

        assertThat(get(demoteA2).role()).isEqualTo(Role.EDITOR);
        assertThat(failure(demoteA1)).isInstanceOf(RuleViolationException.class)
                .hasMessage("The archive must keep at least one enabled Administrator.");
        assertThat(enabledAdministrators()).containsExactly(a1.userId());
        assertThat(fresh(a1).version()).isEqualTo(a1.version());
        assertThat(historyOf(a1)).noneMatch(r -> r.changeKind().equals("CORRECTED"));
        assertThat(historyOf(a2)).filteredOn(r -> r.changeKind().equals("CORRECTED")).singleElement()
                .satisfies(r -> assertCorrected(r, a1, "role", Role.ADMINISTRATOR, Role.EDITOR));
        assertKeyFree();
    }

    private HikariDataSource repeatableReadDefaultPool() {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(ds.getJdbcUrl());
        hc.setUsername(ds.getUsername());
        hc.setPassword(ds.getPassword());
        hc.setSchema(ds.getSchema());
        hc.setMaximumPoolSize(4);
        hc.setPoolName("gas-c3-rr");
        hc.setConnectionInitSql("SET default_transaction_isolation = 'repeatable read'");
        HikariDataSource rr = new HikariDataSource(hc);
        closeables.add(rr);
        return rr;
    }

    /**
     * LP-14b (iii) / gate item 4, first changer rolls back. The first demotion has updated its target and written
     * history when it fails before commit; the key is released by the rollback, the queued demotion reads both
     * administrators still enabled and succeeds. Nothing of the first change remains.
     */
    @Test
    void lp14b_iii_lastAdministratorRaceFirstChangerRollsBack() throws Exception {
        Pause first = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, a2.userId());
        first.throwOnResume = new IllegalStateException("first changer fails before commit");
        CompletableFuture<AppUser> demoteA2 = async(() ->
                users.update(a1.asActor(), a2.userId(), a2.version(), "Admin Two", Role.EDITOR, true));
        first.awaitReached();
        CompletableFuture<AppUser> demoteA1 = async(() ->
                users.update(a2.asActor(), a1.userId(), a1.version(), "Admin One", Role.EDITOR, true));
        awaitKeyWaiterBlockedBy(first.pid);
        first.release();

        assertThat(failure(demoteA2)).isSameAs(first.throwOnResume);
        AppUser a1Demoted = get(demoteA1);
        assertThat(a1Demoted.role()).isEqualTo(Role.EDITOR);
        assertThat(enabledAdministrators()).containsExactly(a2.userId());
        assertThat(fresh(a2)).isEqualTo(a2);
        assertThat(historyOf(a2)).noneMatch(r -> r.changeKind().equals("CORRECTED"));
        assertThat(historyOf(a1)).filteredOn(r -> r.changeKind().equals("CORRECTED")).singleElement()
                .satisfies(r -> assertCorrected(r, a2, "role", Role.ADMINISTRATOR, Role.EDITOR));
        assertKeyFree();
    }

    // ---- LP-14b (iv): create and CLI create-admin ---------------------------------------------------

    /**
     * LP-14b (iv) / gate item 5: while a demotion holds the key (paused before commit), a service {@code create} of
     * an administrator and CLI {@code create-admin} both complete without waiting on the key; usernames stay unique
     * regardless of case; the demotion then commits and enabled administrators remain. Attribution is exact.
     */
    @Test
    void lp14b_iv_createAndCliCreateAdminDoNotWaitOnTheKey() throws Exception {
        Pause demotion = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, a2.userId());
        CompletableFuture<AppUser> demote = async(() ->
                users.update(a1.asActor(), a2.userId(), a2.version(), "Admin Two", Role.EDITOR, true));
        demotion.awaitReached();
        assertThat(keyLocks()).containsExactly(new KeyLock(demotion.pid, true));

        AppUser created = get(async(() ->
                users.create(a1.asActor(), "webadmin", "Web Admin", Role.ADMINISTRATOR, PASSWORD)));
        Path config = Files.writeString(temp.resolve("installation.yml"), db.installationYaml());
        Map<String, String> env = new HashMap<>(db.cliEnvironment());
        env.put(Cli.NEW_ADMIN_PASSWORD_ENV, "cli-admin-passphrase");
        CliRun cli = get(async(() -> runCli(env, "create-admin", "--username=cliadmin", "--config=" + config)));
        assertThat(cli.exitCode()).as(cli.output()).isEqualTo(Cli.EXIT_OK);
        CliRun duplicate = get(async(() -> runCli(env, "create-admin", "--username=CLIADMIN", "--config=" + config)));
        assertThat(duplicate.exitCode()).as(duplicate.output()).isEqualTo(Cli.EXIT_REFUSED);
        assertThatThrownBy(() -> users.create(a1.asActor(), "WEBADMIN", "Other", Role.VIEWER, PASSWORD))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("already in use");
        assertThat(keyLocks()).as("no creator entered the key queue").containsExactly(new KeyLock(demotion.pid, true));
        assertThat(demote).isNotDone();

        demotion.release();
        assertThat(get(demote).role()).isEqualTo(Role.EDITOR);
        AppUser cliAdmin = core.users().credentials("cliadmin").orElseThrow().user();
        assertThat(enabledAdministrators()).containsExactlyInAnyOrderElementsOf(
                List.of(a1.userId(), created.userId(), cliAdmin.userId()));
        assertThat(historyOf(created)).singleElement().satisfies(r -> {
            assertThat(r.changeKind()).isEqualTo("CREATED");
            assertThat(r.actorUserId()).isEqualTo(a1.userId());
        });
        assertThat(historyOf(cliAdmin)).singleElement().satisfies(r -> {
            assertThat(r.changeKind()).isEqualTo("CREATED");
            assertThat(r.actorKind()).isEqualTo(Actor.Kind.SYSTEM);
            assertThat(r.actorUserId()).isNull();
            assertThat(r.actorLabel()).isEqualTo("command line");
        });
        assertThat(jdbc.sql("SELECT count(*) FROM gas.app_user WHERE lower(username) IN ('webadmin', 'cliadmin')")
                .query(Long.class).single()).isEqualTo(2);
        assertKeyFree();
    }

    private record CliRun(int exitCode, String output) {
    }

    private static CliRun runCli(Map<String, String> env, String... args) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Cli.Outcome outcome = new Cli(env, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(out, true, StandardCharsets.UTF_8)).run(args);
        return new CliRun(outcome.exitCode(), out.toString(StandardCharsets.UTF_8));
    }

    // ---- LP-14b (v): password changes of the role change's target -----------------------------------

    /**
     * LP-14b (v) / gate item 6, role change first: the role change holds the key, the target row and its history
     * (paused before commit); a password reset of the same target waits on it, then gets the accepted version
     * Conflict. No 40P01; the password is unchanged.
     */
    @Test
    void lp14b_v_roleChangeThenPasswordResetOfTheTarget() throws Exception {
        Pause roleChange = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, editor.userId());
        CompletableFuture<AppUser> change = async(() ->
                users.update(a1.asActor(), editor.userId(), editor.version(), "Editor", Role.VIEWER, true));
        roleChange.awaitReached();
        CompletableFuture<Void> reset = async(() -> {
            users.resetPassword(a2.asActor(), editor.userId(), editor.version(), "a-new-reset-passphrase");
            return null;
        });
        awaitWaiterOn(roleChange.pid);
        roleChange.release();

        assertThat(get(change).role()).isEqualTo(Role.VIEWER);
        assertThat(failure(reset)).isInstanceOf(ConflictException.class);
        assertThat(core.passwordHasher().matches(PASSWORD,
                core.users().credentials("editor").orElseThrow().passwordHash())).isTrue();
        assertThat(fresh(editor).version()).isEqualTo(editor.version() + 1);
        assertThat(historyOf(editor)).extracting(ChangeRecord::changeKind).containsExactly("CREATED", "CORRECTED");
        assertCorrected(historyOf(editor).get(1), a1, "role", Role.EDITOR, Role.VIEWER);
        assertKeyFree();
    }

    /**
     * LP-14b (v) / gate item 6, password reset first (proposal s.11.7 run 2 through the services): the reset holds
     * the target row and pauses before its history; the role change takes the key, reads the administrators and
     * waits on the target row. The reset then writes history as a1, which the removed check would have held
     * FOR UPDATE (the two-transaction cycle), and commits without waiting; the role change gets the accepted
     * Conflict. No 40P01.
     */
    @Test
    void lp14b_v_passwordResetThenRoleChangeOfTheTarget() throws Exception {
        Pause resetPaused = new Pause(UserAdministrationFaults.Point.PASSWORD_UPDATED, editor.userId());
        CompletableFuture<Void> reset = async(() -> {
            users.resetPassword(a1.asActor(), editor.userId(), editor.version(), "a-new-reset-passphrase");
            return null;
        });
        resetPaused.awaitReached();
        CompletableFuture<AppUser> change = async(() ->
                users.update(a2.asActor(), editor.userId(), editor.version(), "Editor", Role.VIEWER, true));
        int changer = awaitWaiterOn(resetPaused.pid);
        assertThat(locksOf(changer)).as("the waiting role change holds the key")
                .contains("advisory ExclusiveLock 7340/1/2");
        resetPaused.release();

        get(reset);
        assertThat(failure(change)).isInstanceOf(ConflictException.class);
        AppUser after = fresh(editor);
        assertThat(after.role()).isEqualTo(Role.EDITOR);
        assertThat(after.version()).isEqualTo(editor.version() + 1);
        assertThat(core.passwordHasher().matches("a-new-reset-passphrase",
                core.users().credentials("editor").orElseThrow().passwordHash())).isTrue();
        assertThat(historyOf(editor)).extracting(ChangeRecord::changeKind).containsExactly("CREATED", "PASSWORD_RESET");
        assertThat(historyOf(editor).get(1).actorUserId()).isEqualTo(a1.userId());
        assertKeyFree();
    }

    /**
     * LP-14b (v) / gate item 6, own password change: a2 changes its own password while a1's demotion of a2 holds
     * a2's row; the password change waits, then gets the accepted "Your account" Conflict.
     */
    @Test
    void lp14b_v_ownPasswordChangeDuringDemotionOfTheSameUser() throws Exception {
        Pause demotion = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, a2.userId());
        CompletableFuture<AppUser> demote = async(() ->
                users.update(a1.asActor(), a2.userId(), a2.version(), "Admin Two", Role.EDITOR, true));
        demotion.awaitReached();
        CompletableFuture<Void> own = async(() -> {
            users.changeOwnPassword(a2.asActor(), PASSWORD, "my-own-new-passphrase");
            return null;
        });
        awaitWaiterOn(demotion.pid);
        demotion.release();

        assertThat(get(demote).role()).isEqualTo(Role.EDITOR);
        assertThat(failure(own)).isInstanceOf(ConflictException.class).hasMessageContaining("Your account");
        assertThat(historyOf(a2)).extracting(ChangeRecord::changeKind).containsExactly("CREATED", "CORRECTED");
        assertKeyFree();
    }

    // ---- LP-14b (vi) and the amendment: precedence, entry, release, no user FOR UPDATE ---------------

    /**
     * Gate item 6 precedence (serial): permission and input validation precede the transaction and never request
     * the key (they return at once while a controller holds it); then not found, version Conflict, the
     * last-administrator rule (which precedes self-disable), self-disable, display-only change of the last
     * administrator and the no-change return, each with its accepted history.
     */
    @Test
    void lp14b_vi_validationAndRulePrecedence() throws Exception {
        AppUser viewer = core.users().create(a1.asActor(), "viewer", "Viewer", Role.VIEWER, PASSWORD);
        Connection holder = holdKeyFromController();
        assertThat(failure(async(() -> users.update(viewer.asActor(), a2.userId(), a2.version(), "X", Role.EDITOR, true))))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(failure(async(() -> users.update(a1.asActor(), a2.userId(), a2.version(), "  ", Role.EDITOR, true))))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("display name");
        assertThat(failure(async(() -> users.update(a1.asActor(), a2.userId(), a2.version(), "X", null, true))))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("role is required");
        assertThat(keyLocks()).as("refused before the key").hasSize(1).allMatch(KeyLock::granted);
        try (Statement unlock = holder.createStatement(); ResultSet rs = unlock.executeQuery("SELECT pg_advisory_unlock(7340, 1)")) {
            rs.next();
            assertThat(rs.getBoolean(1)).isTrue();
        }
        assertKeyFree();

        assertThatThrownBy(() -> users.update(a1.asActor(), UUID.randomUUID(), 99, "X", Role.EDITOR, true))
                .isInstanceOf(NotFoundException.class);
        // a2 is demoted, a1 is the last enabled administrator from here on.
        AppUser a2Editor = users.update(a1.asActor(), a2.userId(), a2.version(), "Admin Two", Role.EDITOR, true);
        assertThat(a2Editor.role()).isEqualTo(Role.EDITOR);
        assertThatThrownBy(() -> users.update(a1.asActor(), a1.userId(), a1.version() + 5, "Admin One", Role.EDITOR, true))
                .as("version Conflict precedes the last-administrator rule").isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> users.update(a1.asActor(), a1.userId(), a1.version(), "Admin One", Role.ADMINISTRATOR, false))
                .as("last-administrator rule precedes self-disable").isInstanceOf(RuleViolationException.class)
                .hasMessage("The archive must keep at least one enabled Administrator.");
        AppUser renamed = users.update(a1.asActor(), a1.userId(), a1.version(), "Admin One Renamed", Role.ADMINISTRATOR, true);
        assertThat(renamed.version()).as("display-only change of the last administrator").isEqualTo(a1.version() + 1);
        assertCorrected(historyOf(a1).get(historyOf(a1).size() - 1), a1, "display_name", "Admin One", "Admin One Renamed");
        int historyBefore = historyOf(a1).size();
        AppUser same = users.update(a1.asActor(), a1.userId(), renamed.version(), "Admin One Renamed", Role.ADMINISTRATOR, true);
        assertThat(same).as("no-change return").isEqualTo(renamed);
        assertThat(historyOf(a1)).hasSize(historyBefore);

        AppUser a3 = core.users().create(a1.asActor(), "admin3", "Admin Three", Role.ADMINISTRATOR, PASSWORD);
        assertThatThrownBy(() -> users.update(a3.asActor(), a3.userId(), a3.version(), "Admin Three", Role.ADMINISTRATOR, false))
                .isInstanceOf(RuleViolationException.class).hasMessage("You cannot disable your own account.");
        assertThat(fresh(a3)).isEqualTo(a3);
        assertKeyFree();
    }

    /**
     * Gate item 7, entry: called inside an active transaction that already holds a user row, the update is refused
     * before any SQL: it requests no key, changes nothing, and leaves the outer transaction usable.
     */
    @Test
    void lp14b_vi_refusedInsideAnOuterTransactionBeforeAnySql() {
        TransactionTemplate outer = Transactions.template(ds);
        outer.executeWithoutResult(status -> {
            jdbc.sql("SELECT 1 FROM gas.app_user WHERE user_id = ? FOR UPDATE").param(editor.userId())
                    .query(Integer.class).single();
            assertThatThrownBy(() -> users.update(a1.asActor(), editor.userId(), editor.version(), "E", Role.VIEWER, true))
                    .isInstanceOf(OutermostTransactions.NestedTransactionRefused.class);
            assertThat(jdbc.sql("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND classid = 7340 AND objid = 1")
                    .query(Long.class).single()).as("the outer transaction is still usable and holds no key").isZero();
            status.setRollbackOnly();
        });
        assertThat(fresh(editor)).isEqualTo(editor);
        assertThat(historyOf(editor)).extracting(ChangeRecord::changeKind).containsExactly("CREATED");
        assertKeyFree();
    }

    /**
     * Gate item 7, guard: the user-administration key is refused outside a transaction, and inside a transaction that
     * has already announced a row lock, before its SQL.
     */
    @Test
    void lp14b_vi_guardRefusesTheKeyUnlessFirst() throws Exception {
        AppUserRepository repository = new AppUserRepository(ds);
        assertThatThrownBy(repository::lockUserAdministration).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("transaction");
        try (AutoCloseable observing = LockSequence.observe(seq -> { })) {
            Transactions.template(ds).executeWithoutResult(status -> {
                LockSequence.acquire(LockSequence.Level.L1_SESSION, "capture_session", UUID.randomUUID(),
                        LockSequence.Mode.UPDATE);
                assertThatThrownBy(repository::lockUserAdministration)
                        .isInstanceOf(LockSequence.LockOrderViolation.class);
                status.setRollbackOnly();
            });
        }
        assertKeyFree();
    }

    /**
     * Gate item 7, release and no user FOR UPDATE: with three administrators, a demotion paused before commit has
     * read the administrators and updated its target, yet every other administrator row is free for FOR SHARE
     * NOWAIT (the removed check held them FOR UPDATE); its own target is held (positive control). The key is
     * released at commit, and the next update proceeds at once.
     */
    @Test
    void lp14b_vi_noUserRowLockAndKeyReleasedAtCommit() throws Exception {
        AppUser a3 = core.users().create(a1.asActor(), "admin3", "Admin Three", Role.ADMINISTRATOR, PASSWORD);
        Pause demotion = new Pause(UserAdministrationFaults.Point.BEFORE_UPDATE_COMMIT, a3.userId());
        CompletableFuture<AppUser> demote = async(() ->
                users.update(a1.asActor(), a3.userId(), a3.version(), "Admin Three", Role.EDITOR, true));
        demotion.awaitReached();
        for (AppUser other : List.of(a1, a2)) {
            assertThat(jdbc.sql("SELECT 1 FROM gas.app_user WHERE user_id = ? FOR SHARE NOWAIT").param(other.userId())
                    .query(Integer.class).list()).as(other.username() + " is not row-locked").hasSize(1);
        }
        assertThatThrownBy(() -> jdbc.sql("SELECT 1 FROM gas.app_user WHERE user_id = ? FOR SHARE NOWAIT")
                .param(a3.userId()).query(Integer.class).list())
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("55P03"));
        assertThat(locksOf(demotion.pid)).noneMatch(l -> l.startsWith("tuple"));
        demotion.release();
        get(demote);
        assertKeyFree();
        try (Connection c = db.connect(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT pg_try_advisory_lock(7340, 1)")) {
            rs.next();
            assertThat(rs.getBoolean(1)).as("released at commit").isTrue();
        }
        AppUser e = get(async(() -> users.update(a1.asActor(), editor.userId(), editor.version(), "Editor", Role.VIEWER, true)));
        assertThat(e.role()).isEqualTo(Role.VIEWER);
    }
}
