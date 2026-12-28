package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileContentRepository;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

/**
 * Gate C increment C12: development schedules after the variants of contract s.12.1, of a lease renewal that outlives its
 * process. The renewal is the product's (C1) and runs in a process of its own ({@link RenewalProcess}), which really ends while
 * its statement waits in the server. Barriers are advisory locks taken by triggers for that session only; the key of the
 * second one names the operation whose row is locked. Nothing rests on time, or on row locks being shown in {@code pg_locks}.
 *
 * <p>The tokens of the ended process are synthetic: its PID is real, its start is not, and that it has ended is taken from the
 * process handle. These schedules are regression evidence for the isolated mechanism, not the formal proof of Gate B.
 */
class C12SurvivingRenewalIT extends C12Harness {

    /** A two-int4 advisory class of this test; the first barrier is number 1 in it. */
    private static final int BARRIERS = 7341;

    private final ExecutorService replacement = Executors.newSingleThreadExecutor();
    private RenewalProcess renewal;
    private Connection controller;
    private UUID content;
    private UUID a;
    private UUID b;

    @AfterEach
    void endOthers() throws SQLException {
        replacement.shutdownNow();
        if (renewal != null) {
            renewal.close();
        }
        if (controller != null) {
            controller.close();
        }
    }

    /** Two repairs A < B of one content that are being received. B's row is the older one. */
    private void twoReceivingRepairs() throws SQLException {
        ArchivalFile f = archived(b("letter"));
        content = f.contentId();
        a = UUID.fromString("10000000-0000-7000-8000-000000000001");
        b = UUID.fromString("90000000-0000-7000-8000-000000000001");
        for (UUID id : List.of(b, a)) {
            fx.preservation().context().operations().insert(new NewOperation(id, OperationKind.REPAIR, OperationState.RECEIVING,
                    fx.admin, fx.volumeId, null, null, id + ".part", null, content, null, "good.tif", null, null, null, null, null),
                    "inserted by test");
        }
        controller = fx.db.connect();
        sql.sql("""
                CREATE FUNCTION gas.c12_barrier() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF current_setting('application_name') = '%s' THEN
                        PERFORM pg_advisory_xact_lock_shared(%d, CASE WHEN TG_LEVEL = 'STATEMENT' THEN 1
                            ELSE hashtext(to_jsonb(NEW)->>'operation_id') END);
                    END IF;
                    IF TG_LEVEL = 'ROW' AND TG_WHEN = 'BEFORE' THEN
                        RETURN NEW;
                    END IF;
                    RETURN NULL;
                END
                $$
                """.formatted(RenewalProcess.APPLICATION, BARRIERS)).update();
    }

    private void barrier(String when) {
        sql.sql("CREATE TRIGGER c12_" + (when.endsWith("STATEMENT") ? "first" : "second") + " " + when.replace(" FOR", " UPDATE ON gas.file_operation FOR")
                + " EXECUTE FUNCTION gas.c12_barrier()").update();
    }

    private static final String BEFORE_ANY_ROW = "BEFORE FOR EACH STATEMENT";
    private static final String AFTER_THE_ROW = "AFTER FOR EACH ROW";

    /** Closed until {@link #open}: null is the first barrier, an id the second one for that operation. */
    private void close(UUID id) throws SQLException {
        controller("SELECT pg_advisory_lock(" + BARRIERS + ", " + key(id) + ")");
    }

    private void open(UUID id) throws SQLException {
        controller("SELECT pg_advisory_unlock(" + BARRIERS + ", " + key(id) + ")");
    }

    private void controller(String statement) throws SQLException {
        try (Statement s = controller.createStatement()) {
            s.execute(statement);
        }
    }

    private int key(UUID id) {
        return id == null ? 1 : sql.sql("SELECT hashtext(:id)").param("id", id.toString()).query(Integer.class).single();
    }

    private List<BackendId> waitingAt(UUID id) {
        return sql.sql("""
                SELECT a.pid, a.backend_start FROM pg_locks l JOIN pg_stat_activity a ON a.pid = l.pid
                 WHERE l.locktype = 'advisory' AND NOT l.granted AND l.objsubid = 2 AND l.classid::bigint = :c
                   AND l.objid::bigint = (CAST(:k AS bigint) & 4294967295) AND a.datname = current_database()
                """).param("c", (long) BARRIERS).param("k", (long) key(id)).query((rs, n) -> new BackendId(rs.getInt(1),
                rs.getObject(2, java.time.OffsetDateTime.class).toInstant())).list();
    }

    private BackendId stoppedAt(UUID id) throws Exception {
        await("a session at the barrier of " + id, () -> waitingAt(id).size() == 1);
        return waitingAt(id).getFirst();
    }

    private boolean present(BackendId r) {
        return sql.sql("SELECT count(*) FROM pg_stat_activity WHERE pid = :p AND backend_start = :s").param("p", r.pid())
                .param("s", r.startedAt().atOffset(java.time.ZoneOffset.UTC)).query(Long.class).single() == 1;
    }

    private String statementOf(BackendId r) {
        return sql.sql("SELECT query FROM pg_stat_activity WHERE pid = :p").param("p", r.pid()).query(String.class).single();
    }

    private static void await(String what, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (!condition.call()) {
            assertThat(System.nanoTime()).as("waited in vain for " + what).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    /** The only session that waits for {@code r}. */
    private int blockedOnlyBy(BackendId r) throws Exception {
        List<Integer> waiting = new ArrayList<>();
        await("a session blocked by " + r, () -> {
            waiting.clear();
            waiting.addAll(sql.sql("SELECT pid FROM pg_stat_activity WHERE datname = current_database() "
                    + "AND pg_blocking_pids(pid) = ARRAY[CAST(:r AS integer)]").param("r", r.pid()).query(Integer.class).list());
            return !waiting.isEmpty();
        });
        assertThat(waiting).hasSize(1);
        return waiting.getFirst();
    }

    private void start() throws IOException {
        renewal = new RenewalProcess(fx.db.url(), fx.db.user(), fx.db.password());
        for (UUID id : List.of(a, b)) {
            record(id, UUID.fromString("00000000-0000-4000-8000-00000000c012"), HOST, renewal.pid(), "gas-pid/1;linux;boot=" + BOOT
                    + ";pid=" + renewal.pid() + ";ticks=1", UUID.randomUUID());
        }
        // E-1 follows the real process.
        whileObserved = () -> formerProcess = renewal.ended() ? FormerProcess.ABSENT : FormerProcess.SAME;
    }

    private String row(UUID id) {
        return sql.sql("SELECT (to_jsonb(o) - 'receiver_alive_at')::text FROM gas.file_operation o WHERE operation_id = :id")
                .param("id", id).query(String.class).single();
    }

    private String lease(UUID id) {
        return sql.sql("SELECT coalesce(receiver_alive_at::text, 'never') FROM gas.file_operation WHERE operation_id = :id")
                .param("id", id).query(String.class).single();
    }

    /** The outcome of a known statement that needs only this row. */
    private String lockNow(UUID id) throws SQLException {
        try (Connection c = fx.db.connect(); PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR NO KEY UPDATE NOWAIT")) {
            ps.setObject(1, id);
            ps.execute();
            return "free";
        } catch (SQLException e) {
            return e.getSQLState();
        }
    }

    private static String sqlState(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException s && s.getSQLState() != null) {
                return s.getSQLState();
            }
        }
        return null;
    }

    private EffectInterval reclaimed(UUID id) throws Exception {
        return replacement.submit(() -> ((Acquired) admitted.reclaim(id, owner())).interval()).get(60, TimeUnit.SECONDS);
    }

    /** A destruction-shaped transaction: the prefix A, B, then the content, then a change. "committed" or the SQLSTATE. */
    private Future<String> replacementOf(EffectInterval ofA, EffectInterval ofB, String lockTimeout) {
        DriverManagerDataSource bounded = new DriverManagerDataSource(fx.db.url() + (fx.db.url().contains("?") ? "&" : "?")
                + "options=-c%20lock_timeout=" + lockTimeout, fx.db.user(), fx.db.password());
        return replacement.submit(() -> {
            try {
                return new EffectTransactions(bounded).run("the replacement", List.of(ofB, ofA), locked -> {
                    new FileContentRepository(bounded).lock(content).orElseThrow();
                    new FileOperationRepository(bounded).note(a, "by the replacement");
                    return "committed";
                });
            } catch (RuntimeException e) {
                return sqlState(e);
            }
        });
    }

    /** Variant A. The statement of the ended process proceeds after both its operations were reclaimed (A-8, A-9). */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c12_sur_a_aRenewalThatOutlivesTheReclaimLocksOneRowOnly(boolean released) throws Exception {
        twoReceivingRepairs();
        start();
        renewal.ask(a);
        assertThat(renewal.answer()).isEqualTo("RENEWED " + a + " true");
        String leaseOfA = lease(a);
        barrier(BEFORE_ANY_ROW);
        barrier(AFTER_THE_ROW);
        close(null);
        close(a);
        close(b);
        renewal.ask(b);
        BackendId r = stoppedAt(null);

        assertThat(replacement.submit(() -> refusal(admitted.reclaim(b, owner()))).get(60, TimeUnit.SECONDS))
                .as("its process is alive").isEqualTo(Refusal.OWNER_PRESENT);
        renewal.exit();
        assertThat(present(r)).as("the session outlives its process").isTrue();
        assertThat(waitingAt(null)).containsExactly(r);

        EffectInterval ofA = reclaimed(a);
        EffectInterval ofB = reclaimed(b);
        assertThat(token(a)).isEqualTo(ofA.token().interval());
        assertThat(token(b)).isEqualTo(ofB.token().interval());
        assertThat(reclaims(a)).hasSize(1);
        assertThat(reclaims(b)).hasSize(1);
        String rowOfB = row(b);

        open(null);
        assertThat(stoppedAt(b)).as("the statement goes on and has locked B").isEqualTo(r);
        assertThat(statementOf(r)).contains("UPDATE gas.file_operation SET receiver_alive_at", "WHERE operation_id = $")
                .doesNotContain("ANY");
        String rowOfA = row(a);
        int eventsOfA = details(a).size();
        Future<String> outcome = replacementOf(ofA, ofB, released ? "60s" : "3s");
        blockedOnlyBy(r);
        assertThat(lockNow(a)).as("held by the replacement, which waits for B").isEqualTo("55P03");
        if (released) {
            open(b);
            assertThat(outcome.get(60, TimeUnit.SECONDS)).isEqualTo("committed");
            assertThat(details(a)).hasSize(eventsOfA + 1);
        } else {
            assertThat(outcome.get(60, TimeUnit.SECONDS)).isEqualTo("55P03");
            assertThat(waitingAt(b)).as("throughout").containsExactly(r);
            assertThat(lockNow(a)).as("given up again").isEqualTo("free");
            assertThat(details(a)).hasSize(eventsOfA);
            assertThat(row(a)).isEqualTo(rowOfA);
            open(b);
        }
        await("the end of the surviving session", () -> !present(r));
        assertThat(row(b)).as("at most its lease was renewed").isEqualTo(rowOfB);
        assertThat(lease(a)).isEqualTo(leaseOfA);
        assertThat(op(b).state()).isEqualTo(OperationState.RECEIVING);
    }

    /** Variant B. The surviving renewal already holds the row: the reclaim refuses, and a later one succeeds. */
    @Test
    void c12_sur_b_aReclaimMeetsTheRowOfASurvivingRenewal() throws Exception {
        twoReceivingRepairs();
        start();
        barrier(AFTER_THE_ROW);
        close(b);
        renewal.ask(b);
        BackendId holder = stoppedAt(b);
        renewal.exit();
        assertThat(present(holder)).isTrue();
        UUID old = token(b);
        String before = row(b);
        assertThat(lockNow(b)).isEqualTo("55P03");
        assertThat(replacement.submit(() -> refusal(admitted.reclaim(b, owner()))).get(60, TimeUnit.SECONDS)).isEqualTo(Refusal.ROW_BUSY);
        assertThat(waitingAt(b)).as("never disturbed").containsExactly(holder);
        assertThat(token(b)).isEqualTo(old);
        assertThat(row(b)).isEqualTo(before);
        assertThat(reclaims(b)).isEmpty();
        assertThat(lockNow(a)).isEqualTo("free");

        open(b);
        await("the end of the surviving session", () -> !present(holder));
        EffectInterval mine = reclaimed(b);
        assertThat(token(b)).isEqualTo(mine.token().interval()).isNotEqualTo(old);
        assertThat(reclaims(b)).hasSize(1);
    }

    /**
     * Variant C. Characterisation of the renewal that C1 replaced, never evidence for the corrected one: a statement over
     * several rows that takes B first deadlocks with the prefix. Where it takes A first, this is reported as not reproduced.
     */
    @Test
    void c12_sur_c_control_theFormerRenewalOfSeveralRowsDeadlocks() throws Exception {
        twoReceivingRepairs();
        EffectInterval ofA = replacement.submit(() -> ((Acquired) admitted.acquire(a, owner())).interval()).get(60, TimeUnit.SECONDS);
        EffectInterval ofB = replacement.submit(() -> ((Acquired) admitted.acquire(b, owner())).interval()).get(60, TimeUnit.SECONDS);
        barrier("BEFORE FOR EACH ROW"); // fires when the row is locked, before the next one is looked for
        close(a);
        close(b);
        ExecutorService former = Executors.newSingleThreadExecutor();
        try {
            Future<String> several = former.submit(() -> {
                try (Connection c = fx.db.connect(); Statement s = c.createStatement()) {
                    s.execute("SET application_name = '" + RenewalProcess.APPLICATION + "'");
                    s.execute("SET enable_indexscan = off");
                    s.execute("SET enable_bitmapscan = off");
                    s.executeUpdate("UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp() WHERE state = 'RECEIVING' "
                            + "AND operation_id = ANY(ARRAY['" + a + "', '" + b + "']::uuid[])");
                    return "committed";
                } catch (SQLException e) {
                    return e.getSQLState();
                }
            });
            await("the first row of the statement", () -> waitingAt(a).size() + waitingAt(b).size() == 1);
            boolean bFirst = !waitingAt(b).isEmpty();
            if (!bFirst) {
                open(a);
                open(b);
            }
            assumeThat(bFirst).as("not reproduced: the statement locked A first").isTrue();
            BackendId m = waitingAt(b).getFirst();
            Future<String> prefix = replacementOf(ofA, ofB, "60s");
            int its = blockedOnlyBy(m);
            open(b);
            List<String> outcomes = new ArrayList<>(List.of(several.isDone() ? several.get() : ""));
            open(a);
            outcomes.set(0, several.get(60, TimeUnit.SECONDS));
            outcomes.add(prefix.get(60, TimeUnit.SECONDS));
            assertThat(its).isNotEqualTo(m.pid());
            assertThat(outcomes).as("one of the two is the victim").containsExactlyInAnyOrder("40P01", "committed");
        } catch (ExecutionException e) {
            throw new AssertionError(e.getCause());
        } finally {
            former.shutdownNow();
        }
    }
}
