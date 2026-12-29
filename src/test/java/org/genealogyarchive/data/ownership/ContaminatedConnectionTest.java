package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.OutermostTransactions;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.AcquisitionUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.Refused;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.access.Actor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ParameterMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Finding 66-01, D4-46 Assignments 70 and 71: a connection whose transaction could be neither rolled back nor closed is
 * never used again, although the operation lock owns it and would return it to the pool. The pool is the real HikariCP,
 * with one connection, so whatever it lends next is the same physical connection unless that was excluded. The driver
 * below it is synthetic: like PostgreSQL's, it commits an open transaction when auto-commit is restored, and closing it
 * discards the transaction. Its failures carry SQLSTATE HY000, for which HikariCP does not evict.
 *
 * <p>Gate C increment C7 ({@code c7_...}): the same for the archive's ordinary transactions (GAS-P4-038) and for a lock
 * whose acquisition was not answered (GAS-P4-039). Restoring auto-commit succeeds in all of them unless stated.
 */
class ContaminatedConnectionTest {

    private static final Admitted ADMITTED = new Admitted("test-installation", "test-host", UUID.randomUUID(),
            "gas-pid/1;windows;pid=4242;created=134112345678901234");
    private static final NotAdmitted MISMATCH = new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host")));
    private static final UUID ID = UUID.randomUUID();

    /** Every physical connection ever opened. */
    private final List<Physical> opened = new CopyOnWriteArrayList<>();
    /** Effects in effect, by whatever call they were committed. */
    private final List<String> committed = new CopyOnWriteArrayList<>();
    private Runnable atToken = () -> { };
    /** Keys some other session holds. */
    private final Set<String> busy = ConcurrentHashMap.newKeySet();

    private HikariDataSource pool;
    private final EffectLifecycle lifecycle = new EffectLifecycle();
    private final EffectOwner owner = new EffectOwner(new InstallationBinding(ADMITTED.installationId(), ADMITTED.hostId(),
            ProcessIdentity.Platform.WINDOWS), UUID.randomUUID(), Instant.parse("2026-12-26T10:00:00Z"),
            ProcessIdentity.parse(ADMITTED.processIdentity()));

    @BeforeEach
    void setUp() {
        HikariConfig config = new HikariConfig();
        config.setDataSource(fake(DataSource.class, (p, m, args) -> {
            if (m.getName().equals("getConnection")) {
                Physical physical = new Physical();
                opened.add(physical);
                return physical.connection;
            }
            return other(p, m.getName(), args, m.getReturnType());
        }));
        config.setMaximumPoolSize(1);
        config.setConnectionTimeout(10_000);
        pool = new HikariDataSource(config);
        lifecycle.apply(ADMITTED);
    }

    @AfterEach
    void tearDown() {
        // Closing the pool waits for connections that are still checked out, unless they can be closed.
        opened.forEach(p -> p.abortFails = p.closeFails = false);
        pool.close();
    }

    // ---- the synthetic driver ------------------------------------------------------------------------

    private final class Physical {
        private final List<String> calls = new CopyOnWriteArrayList<>();
        private final List<String> pending = new ArrayList<>();
        private boolean autoCommit = true;
        private volatile boolean closed;
        private volatile boolean commitFails;
        private volatile boolean rollbackFails;
        private volatile boolean abortFails;
        private volatile boolean autoCommitFails;
        private volatile boolean unlockFails;
        private volatile boolean closeFails;
        /** Session-level advisory locks, which only an unlock or the end of the session releases. */
        private final List<String> locks = new CopyOnWriteArrayList<>();
        /** The acquisition of this key takes effect, but its answer is this failure. */
        private volatile String unansweredKey;
        private volatile Throwable answer = new SQLException("synthetic", "HY000");

        private final Connection connection = fake(Connection.class, (p, m, args) -> {
            String name = m.getName();
            if (closed && !List.of("isClosed", "close", "abort", "toString", "hashCode", "equals").contains(name)) {
                throw new SQLException("synthetic: closed", "08003");
            }
            return switch (name) {
                case "isClosed" -> closed;
                case "isValid" -> true;
                case "getAutoCommit" -> autoCommit;
                case "getTransactionIsolation" -> Connection.TRANSACTION_READ_COMMITTED;
                case "getMetaData" -> fake(DatabaseMetaData.class, (q, n, a) -> n.getReturnType() == String.class ? "synthetic"
                        : other(q, n.getName(), a, n.getReturnType()));
                case "createStatement" -> statement(Statement.class, "");
                case "prepareStatement" -> statement(PreparedStatement.class, (String) args[0]);
                case "commit" -> {
                    calls.add("commit");
                    failIf(commitFails);
                    commitPending();
                    yield null;
                }
                case "rollback" -> {
                    calls.add("rollback");
                    failIf(rollbackFails);
                    pending.clear();
                    yield null;
                }
                case "setAutoCommit" -> {
                    calls.add("auto-commit " + args[0]);
                    failIf(autoCommitFails && (boolean) args[0]);
                    if ((boolean) args[0] && !autoCommit) {
                        commitPending();
                    }
                    autoCommit = (boolean) args[0];
                    yield null;
                }
                case "abort", "close" -> {
                    calls.add(name);
                    failIf(name.equals("abort") ? abortFails : closeFails);
                    closed = true;
                    pending.clear();
                    locks.clear();
                    yield null;
                }
                default -> other(p, name, args, m.getReturnType());
            };
        });

        private void failIf(boolean fails) throws SQLException {
            if (fails) {
                throw new SQLException("synthetic", "HY000");
            }
        }

        private void commitPending() {
            committed.addAll(pending);
            pending.clear();
        }

        private <T extends Statement> T statement(Class<T> type, String sql) {
            String[] key = new String[1];
            return fake(type, (p, m, args) -> switch (m.getName()) {
                case "setString" -> {
                    key[0] = (String) args[1];
                    yield null;
                }
                case "getConnection" -> connection;
                case "getParameterMetaData" -> fake(ParameterMetaData.class,
                        (q, n, a) -> other(q, n.getName(), a, n.getReturnType()));
                case "executeQuery" -> {
                    run(sql);
                    if (sql.contains("pg_try_advisory_lock(")) {
                        yield lock(key[0]);
                    }
                    yield row(sql);
                }
                case "execute" -> {
                    run(sql);
                    if (sql.contains("pg_advisory_unlock")) {
                        locks.remove(key[0]);
                    }
                    yield true;
                }
                case "executeUpdate" -> {
                    run(sql);
                    yield 1;
                }
                default -> other(p, m.getName(), args, m.getReturnType());
            });
        }

        private ResultSet lock(String key) throws Throwable {
            boolean granted = !busy.contains(key);
            if (granted) {
                locks.add(key);
            }
            if (key.equals(unansweredKey)) {
                throw answer;
            }
            return fake(ResultSet.class, (p, m, args) -> m.getName().equals("next") ? (Object) true
                    : m.getName().equals("getBoolean") ? (Object) granted : other(p, m.getName(), args, m.getReturnType()));
        }

        private void run(String sql) throws SQLException {
            if (closed) {
                throw new SQLException("synthetic: closed", "08003");
            }
            String effect = sql.contains("INSERT INTO gas.file_operation_event") ? "history"
                    : sql.contains("INSERT INTO gas.file_operation") ? "operation"
                    : sql.contains("SET effect_owner_instance = NULL") ? "release"
                    : sql.contains("UPDATE gas.file_operation SET") ? "token"
                    : sql.startsWith("WORK") ? "work" : null;
            if (sql.contains("pg_advisory_unlock")) {
                calls.add("unlock");
                failIf(unlockFails);
            }
            if (effect != null) {
                calls.add(effect);
                (autoCommit ? committed : pending).add(effect);
                if (effect.equals("token")) {
                    atToken.run();
                }
            }
        }

        /** One row: the own backend, whether that backend is present, whether the token is recorded, otherwise true. */
        private ResultSet row(String sql) {
            boolean[] next = {true};
            boolean value = sql.contains("pid = ?") ? !opened.get(0).closed
                    : !sql.contains("SELECT EXISTS (SELECT 1 FROM gas.file_operation") || committed.contains("token");
            return fake(ResultSet.class, (p, m, args) -> switch (m.getName()) {
                case "next" -> {
                    boolean had = next[0];
                    next[0] = false;
                    yield had;
                }
                case "getInt" -> 7;
                case "getBoolean" -> value;
                case "getObject" -> args.length == 2 && args[1] == OffsetDateTime.class
                        ? OffsetDateTime.parse("2026-12-26T10:00:00Z") : value;
                case "getMetaData" -> fake(ResultSetMetaData.class, (q, n, a) -> n.getName().equals("getColumnCount") ? 1
                        : other(q, n.getName(), a, n.getReturnType()));
                default -> other(p, m.getName(), args, m.getReturnType());
            });
        }
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(ContaminatedConnectionTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object other(Object proxy, String method, Object[] args, Class<?> returns) {
        return switch (method) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "synthetic";
            default -> returns == boolean.class ? (Object) false : returns == int.class ? (Object) 0 : null;
        };
    }

    // ---- driving and checking ------------------------------------------------------------------------

    /** Lends the pool's connections in a wrapper the pool does not recognize, so none can be evicted. */
    private DataSource notEvictable() {
        return fake(DataSource.class, (p, m, args) -> {
            Object result = invoke(pool, m, args);
            return result instanceof Connection c ? fake(Connection.class, (q, n, a) -> invoke(c, n, a)) : result;
        });
    }

    private static Object invoke(Object target, java.lang.reflect.Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private Physical first() throws SQLException {
        if (opened.isEmpty()) {
            pool.getConnection().close();
        }
        return opened.get(0);
    }

    private Acquisition acquire(DataSource by, boolean inserting) {
        return acquire(by, inserting, Duration.ofSeconds(10));
    }

    private Acquisition acquire(DataSource by, boolean inserting, Duration backendAbsenceWait) {
        AdmittedEffects effects = new AdmittedEffects(lifecycle, by, backendAbsenceWait);
        return inserting ? effects.acquireInserting(new NewOperation(ID, OperationKind.INGEST, OperationState.RECEIVING,
                Actor.commandLine(), UUID.randomUUID(), UUID.randomUUID(), "key", "a.part", null, null, null, "a.txt", null,
                null, Restriction.NORMAL, null, null), "created", owner) : effects.acquire(ID, owner);
    }

    /** What T-1 leaves pending in either form. */
    private static List<String> effectsOf(boolean inserting) {
        return inserting ? List.of("operation", "history", "token") : List.of("token");
    }

    private static void await(String what, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as(what).isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    /** What every later borrower does first, whether it takes an operation lock or observes an outcome (T-2). */
    private void borrowLater() throws SQLException {
        for (int i = 0; i < 3; i++) {
            try (Connection c = pool.getConnection()) {
                c.setAutoCommit(true);
            }
            new OperationLocks(pool).tryLockSession("file-operation", UUID.randomUUID()).orElseThrow().close();
        }
    }

    /** After the failed termination no call but the pool's own close of the evicted entry reached the connection. */
    private static void assertUntouchedAfterAbort(Physical contaminated, String... then) {
        List<String> calls = contaminated.calls;
        assertThat(calls.subList(calls.lastIndexOf("abort") + 1, calls.size())).containsExactly(then);
    }

    // ---- T-1 -----------------------------------------------------------------------------------------

    /** Assignment 70's schedule: refused, rollback, termination and pool rollback fail, then the pool is used again. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a71_aRefusedAcquisitionThatCannotBeRolledBackIsNeverCommitted(boolean inserting) throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        atToken = () -> lifecycle.apply(MISMATCH);
        assertThatThrownBy(() -> acquire(pool, inserting)).isInstanceOf(RuntimeException.class);
        assertThat(contaminated.calls).containsAll(effectsOf(inserting)).doesNotContain("commit");

        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(opened).as("another physical connection took its place").hasSize(2);
        await("the pool closes the evicted connection", () -> contaminated.closed);
        assertUntouchedAfterAbort(contaminated, "close");
    }

    /** Eviction says nothing about the database session: here even the pool cannot close it. It is still not lent again. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a71_anEvictedConnectionThatStaysOpenIsNotUsedAgain(boolean inserting) throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        contaminated.closeFails = true;
        atToken = () -> lifecycle.apply(MISMATCH);
        assertThatThrownBy(() -> acquire(pool, inserting)).isInstanceOf(RuntimeException.class);

        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(opened).hasSize(2);
        await("the pool tries to close the evicted connection", () -> contaminated.calls.contains("close"));
        assertUntouchedAfterAbort(contaminated, "close");
        assertThat(contaminated.pending).as("still pending, and nobody's to commit").isEqualTo(effectsOf(inserting));
    }

    /** If it cannot be evicted, it stays checked out: the pool has no connection left rather than this one. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a71_withoutEvictionTheConnectionStaysInQuarantine(boolean inserting) throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        atToken = () -> lifecycle.apply(MISMATCH);
        assertThatThrownBy(() -> acquire(notEvictable(), inserting)).isInstanceOf(RuntimeException.class);

        pool.setConnectionTimeout(300);
        assertThatThrownBy(this::borrowLater).isInstanceOf(SQLTransientConnectionException.class);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
        assertThat(opened).hasSize(1);
        assertThat(committed).isEmpty();
        assertUntouchedAfterAbort(contaminated);
        assertThat(contaminated.pending).isEqualTo(effectsOf(inserting));
    }

    /**
     * T-2 keeps deciding from the backend, not from the eviction. The authorized COMMIT was not sent: the outcome is
     * known once the backend is gone, and undecided while it is present.
     */
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void a71_evictionDoesNotDecideAnUnconfirmedAcquisition(boolean inserting, boolean staysOpen) throws Exception {
        Physical contaminated = first();
        contaminated.commitFails = true;
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        contaminated.closeFails = staysOpen;
        Acquisition outcome = acquire(pool, inserting, staysOpen ? Duration.ofMillis(500) : Duration.ofSeconds(10));
        if (staysOpen) {
            assertThat(outcome).isInstanceOf(AcquisitionUndecided.class);
        } else {
            assertThat(outcome).isEqualTo(new Refused(EffectOwnership.Refusal.NOT_ACQUIRED));
        }
        borrowLater();
        await("the pool closes the evicted connection, or tries to", () -> contaminated.calls.contains("close"));
        assertThat(contaminated.calls).containsOnlyOnce("commit");
        assertUntouchedAfterAbort(contaminated, "close");
        assertThat(committed).isEmpty();
    }

    /** A confirmed acquisition stands although a later write on its connection contaminated it; its end leaves that alone. */
    @Test
    void a71_aConfirmedAcquisitionSurvivesTheLossOfItsConnection() throws Exception {
        Physical contaminated = first();
        atToken = () -> TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                JdbcClient.create(pool).sql("WORK after completion").update();
                contaminated.rollbackFails = true;
                contaminated.abortFails = true;
            }
        });
        EffectOwnership ownership = new EffectOwnership(pool, Duration.ofSeconds(10));
        Acquired acquired = (Acquired) ownership.acquire(ID, owner);
        assertThat(committed).containsExactly("token");
        assertThat(ownership.release(acquired.interval())).isEqualTo(new Released());
        borrowLater();
        assertThat(committed).containsExactly("token", "release");
        await("the pool closes the evicted connection", () -> contaminated.closed);
        assertUntouchedAfterAbort(contaminated, "close");
    }

    /** Control: a refused acquisition that did roll back leaves a healthy connection, which is unlocked and used again. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a71_aCleanRollbackKeepsTheConnectionInUse(boolean inserting) throws Exception {
        Physical healthy = first();
        atToken = () -> lifecycle.apply(MISMATCH);
        assertThatThrownBy(() -> acquire(pool, inserting)).isInstanceOf(EffectsStoppedException.class);
        assertThat(healthy.calls).containsAll(effectsOf(inserting)).contains("rollback", "unlock").doesNotContain("commit", "abort");

        borrowLater();
        assertThat(committed).isEmpty();
        atToken = () -> { };
        EffectOwnership another = new EffectOwnership(pool, Duration.ofSeconds(10));
        EffectInterval interval = ((Acquired) another.acquire(ID, owner)).interval();
        assertThat(committed).containsExactly("token");
        interval.leaveForRecovery();
        borrowLater();
        assertThat(opened).as("one physical connection throughout").containsExactly(healthy);
        assertThat(healthy.closed).isFalse();
    }

    // ---- the other users of the same mechanisms ------------------------------------------------------

    /** An effect or release transaction owns its connection itself; the pool replaces that one too. */
    @Test
    void a71_aTransactionOnItsOwnConnectionIsContainedToo() throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        OwnTransactions transactions = new OwnTransactions(pool, CommitPermit.ALWAYS);
        assertThatThrownBy(() -> transactions.execute("test", status -> {
            JdbcClient.create(pool).sql("WORK").update();
            throw new IllegalStateException("refused");
        })).isInstanceOf(RuntimeException.class);
        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(opened).hasSize(2);
        await("the pool closes the evicted connection", () -> contaminated.closed);
        assertUntouchedAfterAbort(contaminated, "close");
    }

    /**
     * C2's grouping startup uses the lock session with an ordinary transaction manager, which reports nothing. That it
     * could not restore auto-commit shows that its transaction may be open.
     */
    @Test
    void a71_theLockFindsAnOpenTransactionLeftByAnyTransactionManager() throws Exception {
        Physical contaminated = first();
        TransactionTemplate ordinary = new TransactionTemplate(new JdbcTransactionManager(pool));
        OperationLocks.SessionHeld lock = new OperationLocks(pool).tryLockSession("grouping", ID).orElseThrow();
        contaminated.rollbackFails = true;
        contaminated.autoCommitFails = true;
        assertThatThrownBy(() -> lock.inLockSession(() -> ordinary.executeWithoutResult(status -> {
            JdbcClient.create(pool).sql("WORK").update();
            throw new IllegalStateException("refused");
        }))).isInstanceOf(RuntimeException.class);
        contaminated.autoCommitFails = false;

        assertThatThrownBy(() -> lock.inLockSession(() -> committed.add("work was run")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("not used again");
        lock.close();
        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(contaminated.calls).doesNotContain("unlock");
        assertThat(opened).hasSize(2);
    }

    /** A connection that may still hold a lock is not returned either, if ending its session fails. */
    @ParameterizedTest
    @ValueSource(strings = {"one", "all", "session"})
    void a71_aConnectionThatMayStillHoldItsLockIsNotReturned(String form) throws Exception {
        Physical contaminated = first();
        contaminated.unlockFails = true;
        contaminated.abortFails = true;
        OperationLocks locks = new OperationLocks(pool);
        (switch (form) {
            case "one" -> locks.tryLock("test", ID).orElseThrow();
            case "all" -> locks.tryLockAll("test", List.of(ID)).held().orElseThrow();
            default -> locks.tryLockSession("test", ID).orElseThrow();
        }).close();
        borrowLater();
        assertThat(opened).hasSize(2);
        await("the pool closes the evicted connection", () -> contaminated.closed);
        assertUntouchedAfterAbort(contaminated, "close");
    }

    // ---- C7: ordinary transactions (GAS-P4-038) ------------------------------------------------------

    /** Writes in the thread's transaction over {@code by}, as every repository does. */
    private static void work(DataSource by) {
        JdbcClient.create(by).sql("WORK").update();
    }

    private static void writeAndFail(DataSource by) {
        work(by);
        throw new IllegalStateException("refused");
    }

    /** Records how the transaction ended according to Spring. */
    private static List<Integer> status() {
        List<Integer> ended = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                ended.add(status);
            }
        });
        return ended;
    }

    /** The defect: the rollback fails, the connection still works, and restoring auto-commit would commit. */
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "true,true"})
    void c7_038_aFailedRollbackIsNotCommittedByRestoringAutoCommit(boolean abortFails, boolean closeFails) throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = abortFails;
        contaminated.closeFails = closeFails;
        List<List<Integer>> ended = new ArrayList<>();
        assertThatThrownBy(() -> Transactions.template(pool).executeWithoutResult(status -> {
            ended.add(status());
            writeAndFail(pool);
        })).isInstanceOf(RuntimeException.class);
        assertThat(committed).isEmpty();
        assertThat(ended).as("not reported as rolled back").containsExactly(List.of(TransactionSynchronization.STATUS_UNKNOWN));

        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(contaminated.calls).doesNotContain("commit");
        assertThat(opened).as("another physical connection took its place").hasSize(2);
        if (abortFails) {
            await("the pool closes the evicted connection, or tries to", () -> contaminated.calls.contains("close"));
            assertUntouchedAfterAbort(contaminated, "close");
        }
    }

    /** Eviction impossible: the sole connection stays checked out, with the refused write still pending. */
    @Test
    void c7_038_withoutEvictionTheConnectionStaysInQuarantine() throws Exception {
        Physical contaminated = first();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        DataSource by = notEvictable();
        assertThatThrownBy(() -> Transactions.template(by).executeWithoutResult(status -> writeAndFail(by)))
                .isInstanceOf(RuntimeException.class);
        pool.setConnectionTimeout(300);
        assertThatThrownBy(this::borrowLater).isInstanceOf(SQLTransientConnectionException.class);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
        assertThat(opened).hasSize(1);
        assertThat(committed).isEmpty();
        assertUntouchedAfterAbort(contaminated);
        assertThat(contaminated.pending).containsExactly("work");
    }

    /**
     * Grouping startup (C2) runs an ordinary transaction in the operation lock's session. The lock learns of the
     * contamination, and what still runs in that session afterwards neither reaches the connection nor takes the ended
     * transaction for its own.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c7_038_theOperationLockIsToldAndNothingElseRunsInItsSession(boolean evictable) throws Exception {
        Physical contaminated = first();
        DataSource by = evictable ? pool : notEvictable();
        TransactionTemplate tx = Transactions.template(by);
        OperationLocks.SessionHeld lock = new OperationLocks(by).tryLockSession("grouping", ID).orElseThrow();
        contaminated.rollbackFails = true;
        contaminated.abortFails = true;
        List<String> ran = new ArrayList<>();
        lock.inLockSession(() -> {
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> writeAndFail(by))).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> work(by)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> ran.add("a later transaction")))
                    .isInstanceOf(RuntimeException.class);
        });
        assertThatThrownBy(() -> lock.inLockSession(() -> ran.add("later work"))).hasMessageContaining("not used again");
        lock.close();
        assertThat(ran).isEmpty();
        assertThat(committed).isEmpty();
        assertThat(contaminated.calls).doesNotContain("unlock").containsOnlyOnce("work");
        assertThat(TransactionSynchronizationManager.getResourceMap()).isEmpty();
        if (evictable) {
            borrowLater();
            assertThat(opened).hasSize(2);
            await("the pool closes the evicted connection", () -> contaminated.closed);
            assertUntouchedAfterAbort(contaminated, "close");
        } else {
            pool.setConnectionTimeout(300);
            assertThatThrownBy(this::borrowLater).isInstanceOf(SQLTransientConnectionException.class);
            assertUntouchedAfterAbort(contaminated);
            assertThat(contaminated.pending).containsExactly("work");
        }
        assertThat(committed).isEmpty();
    }

    /** A failed COMMIT, after which Spring attempts no rollback, stays unknown and is not committed by the cleanup. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c7_038_aFailedCommitIsNotCommittedByRestoringAutoCommit(boolean cannotBeEnded) throws Exception {
        Physical physical = first();
        physical.commitFails = true;
        physical.rollbackFails = cannotBeEnded;
        physical.abortFails = cannotBeEnded;
        List<List<Integer>> ended = new ArrayList<>();
        assertThatThrownBy(() -> Transactions.template(pool).executeWithoutResult(status -> {
            ended.add(status());
            work(pool);
        })).isInstanceOf(RuntimeException.class);
        assertThat(ended).containsExactly(List.of(TransactionSynchronization.STATUS_UNKNOWN));
        borrowLater();
        assertThat(committed).isEmpty();
        assertThat(physical.calls).containsOnlyOnce("commit");
        assertThat(opened).hasSize(cannotBeEnded ? 2 : 1);
    }

    /** Control: commit and rollback of healthy transactions, and one physical connection throughout. */
    @Test
    void c7_038_healthyTransactionsKeepTheirOutcomeAndTheirConnection() throws Exception {
        Physical healthy = first();
        TransactionTemplate tx = Transactions.template(pool);
        List<List<Integer>> ended = new ArrayList<>();
        assertThat(tx.<String>execute(status -> {
            ended.add(status());
            work(pool);
            return "done";
        })).isEqualTo("done");
        assertThat(committed).containsExactly("work");
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            ended.add(status());
            writeAndFail(pool);
        })).isInstanceOf(IllegalStateException.class).hasMessage("refused");
        tx.executeWithoutResult(status -> {
            ended.add(status());
            work(pool);
            status.setRollbackOnly();
        });
        assertThat(ended).containsExactly(List.of(TransactionSynchronization.STATUS_COMMITTED),
                List.of(TransactionSynchronization.STATUS_ROLLED_BACK), List.of(TransactionSynchronization.STATUS_ROLLED_BACK));

        OperationLocks.SessionHeld lock = new OperationLocks(pool).tryLockSession("grouping", ID).orElseThrow();
        lock.inLockSession(() -> assertThatThrownBy(() -> tx.executeWithoutResult(status -> writeAndFail(pool)))
                .hasMessage("refused"));
        lock.inLockSession(() -> tx.executeWithoutResult(status -> work(pool)));
        lock.close();
        borrowLater();
        assertThat(committed).containsExactly("work", "work");
        assertThat(healthy.locks).isEmpty();
        assertThat(opened).containsExactly(healthy);
        assertThat(healthy.calls).doesNotContain("abort", "close");
    }

    /** Joining, the outermost check and an independent transaction behave as before. */
    @Test
    void c7_038_participationIsUnchanged() throws Exception {
        Physical healthy = first();
        TransactionTemplate tx = Transactions.template(pool);
        tx.executeWithoutResult(status -> tx.executeWithoutResult(joined -> {
            assertThat(joined.isNewTransaction()).isFalse();
            work(pool);
        }));
        assertThat(healthy.calls).containsOnlyOnce("commit");
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            work(pool);
            assertThatThrownBy(() -> tx.executeWithoutResult(joined -> writeAndFail(pool))).hasMessage("refused");
        })).isInstanceOf(UnexpectedRollbackException.class);
        assertThatThrownBy(() -> tx.executeWithoutResult(status ->
                new OutermostTransactions(pool).executeWithoutResult("test", inner -> work(pool))))
                .isInstanceOf(OutermostTransactions.NestedTransactionRefused.class);
        assertThat(committed).containsExactly("work");
        assertThat(opened).containsExactly(healthy);

        pool.setMaximumPoolSize(2);
        TransactionTemplate independent = Transactions.template(pool);
        independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            assertThatThrownBy(() -> independent.executeWithoutResult(inner -> {
                work(pool);
                Physical contaminated = opened.stream().filter(p -> !p.pending.isEmpty()).findFirst().orElseThrow();
                contaminated.rollbackFails = true;
                contaminated.abortFails = true;
                throw new IllegalStateException("refused");
            })).isInstanceOf(RuntimeException.class);
            work(pool); // the suspended transaction is back on its own connection
        });
        assertThat(committed).containsExactly("work", "work");
    }

    // ---- C7: a lock whose acquisition was not answered (GAS-P4-039) ----------------------------------

    /** Takes the lock on {@link #ID} in the given form; "all" takes {@code before} first, on the same connection. */
    private static boolean lock(OperationLocks locks, String form, UUID before) {
        return switch (form) {
            case "one" -> locks.tryLock("test", ID).isPresent();
            case "all" -> locks.tryLockAll("test", List.of(before, ID)).held().isPresent();
            default -> locks.tryLockSession("test", ID).isPresent();
        };
    }

    /** The defect: the session holds the lock, the caller is told that it could not be taken, and the pool lends it again. */
    @ParameterizedTest
    @CsvSource({"one,false,true", "one,true,true", "one,true,false", "session,false,true", "session,true,true",
            "session,true,false", "all,false,true", "all,true,true", "all,true,false"})
    void c7_039_aLockThatMayBeHeldIsNeitherAuthorityNorLentAgain(String form, boolean abortFails, boolean evictable)
            throws Exception {
        Physical uncertain = first();
        uncertain.unansweredKey = OperationLocks.key("test", ID);
        uncertain.abortFails = abortFails;
        uncertain.closeFails = abortFails;
        UUID before = UUID.randomUUID();
        assertThatThrownBy(() -> lock(new OperationLocks(evictable ? pool : notEvictable()), form, before))
                .isInstanceOf(IllegalStateException.class).hasMessageStartingWith("Could not take");
        if (evictable) {
            borrowLater();
            assertThat(opened).as("another physical connection took its place").hasSize(2);
            assertThat(opened.get(1).locks).isEmpty();
        } else {
            pool.setConnectionTimeout(300);
            assertThatThrownBy(this::borrowLater).isInstanceOf(SQLTransientConnectionException.class);
            assertThat(opened).hasSize(1);
            assertUntouchedAfterAbort(uncertain);
        }
        assertThat(uncertain.calls).as("no unlock is trusted").doesNotContain("unlock");
        if (abortFails) {
            // Excluded, but not released: only the end of the session does that, and it did not end.
            assertThat(uncertain.locks).contains(OperationLocks.key("test", ID)).hasSize(form.equals("all") ? 2 : 1);
        }
    }

    /** The same if the answer is lost to something other than an {@code SQLException}, which propagates unchanged. */
    @ParameterizedTest
    @ValueSource(strings = {"one", "session", "all"})
    void c7_039_anyFailureOfTheAnswerIsUncertain(String form) throws Exception {
        Physical uncertain = first();
        uncertain.unansweredKey = OperationLocks.key("test", ID);
        uncertain.answer = new IllegalArgumentException("synthetic");
        assertThatThrownBy(() -> lock(new OperationLocks(pool), form, UUID.randomUUID())).isSameAs(uncertain.answer);
        borrowLater();
        assertThat(opened).hasSize(2);
    }

    /** Ownership is not acquired either (T-1): nothing was attempted, and nothing is recorded. */
    @Test
    void c7_039_anUncertainLockGrantsNoOwnership() throws Exception {
        Physical uncertain = first();
        uncertain.unansweredKey = OperationLocks.key("file-operation", ID);
        uncertain.abortFails = true;
        assertThatThrownBy(() -> acquire(pool, false)).isInstanceOf(IllegalStateException.class);
        borrowLater();
        assertThat(uncertain.calls).doesNotContain("token", "commit");
        assertThat(committed).isEmpty();
        assertThat(opened).hasSize(2);
    }

    /** Part of a group was taken when another lock proved busy, and releasing that part fails. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c7_039_aPartlyTakenGroupIsReleasedOrExcluded(boolean unlockFails) throws Exception {
        Physical physical = first();
        physical.unlockFails = unlockFails;
        physical.abortFails = unlockFails;
        busy.add(OperationLocks.key("test", ID));
        assertThat(new OperationLocks(pool).tryLockAll("test", List.of(UUID.randomUUID(), ID)).busy()).contains(ID);
        borrowLater();
        assertThat(opened).hasSize(unlockFails ? 2 : 1);
        assertThat(opened.get(opened.size() - 1).locks).isEmpty();
    }

    /** Control: a busy answer is an answer, and a granted lock is released; the connection stays in use. */
    @ParameterizedTest
    @ValueSource(strings = {"one", "session", "all"})
    void c7_039_answeredAcquisitionsKeepTheirConnection(String form) throws Exception {
        Physical healthy = first();
        OperationLocks locks = new OperationLocks(pool);
        busy.add(OperationLocks.key("test", ID));
        assertThat(lock(locks, form, UUID.randomUUID())).isFalse();
        assertThat(healthy.locks).isEmpty();
        busy.clear();
        OperationLocks.Held held = switch (form) {
            case "one" -> locks.tryLock("test", ID).orElseThrow();
            case "all" -> locks.tryLockAll("test", List.of(ID, UUID.randomUUID())).held().orElseThrow();
            default -> locks.tryLockSession("test", ID).orElseThrow();
        };
        assertThat(healthy.locks).hasSize(form.equals("all") ? 2 : 1);
        held.close();
        assertThat(healthy.locks).isEmpty();
        borrowLater();
        assertThat(opened).containsExactly(healthy);
        assertThat(healthy.calls).doesNotContain("abort", "close");
    }

    // ---- D4-46 Assignment 91: several locks in one session (finding 90-01) ----------------------------

    /** Held together on one connection and released one by one; the last one returns it. */
    @Test
    void a91_locksShareOneConnectionUntilTheLastIsReleased() throws Exception {
        Physical healthy = first();
        OperationLocks.LockingSession session = new OperationLocks(pool).session();
        UUID other = UUID.randomUUID();
        OperationLocks.SessionHeld a = session.tryLock("test", ID).orElseThrow();
        OperationLocks.SessionHeld b = session.tryLock("test", other).orElseThrow();
        assertThat(healthy.locks).hasSize(2);
        assertThat(session.tryLock("test", ID)).as("PostgreSQL would grant it again").isEmpty();
        UUID taken = UUID.randomUUID();
        busy.add(OperationLocks.key("test", taken));
        assertThat(session.tryLock("test", taken)).isEmpty();
        a.close();
        a.close();
        assertThat(healthy.locks).containsExactly(OperationLocks.key("test", other));
        assertThatThrownBy(() -> a.inLockSession(() -> committed.add("work was run"))).isInstanceOf(IllegalStateException.class);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
        b.inLockSession(() -> Transactions.template(pool).executeWithoutResult(status -> work(pool)));
        b.close();
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(healthy.locks).isEmpty();
        session.tryLock("test", ID).orElseThrow().close();
        borrowLater();
        assertThat(committed).containsExactly("work");
        assertThat(opened).containsExactly(healthy);
    }

    /**
     * An unanswered lock or unlock, or a contaminated transaction, excludes the connection with all locks in it. No holder
     * touches it again, and the next lock is taken on another one.
     */
    @ParameterizedTest
    @CsvSource({"lock,false", "lock,true", "unlock,false", "unlock,true", "transaction,true"})
    void a91_aSharedSessionInAnUnknownStateIsExcludedWithAllItsLocks(String at, boolean abortFails) throws Exception {
        Physical contaminated = first();
        OperationLocks.LockingSession session = new OperationLocks(pool).session();
        OperationLocks.SessionHeld a = session.tryLock("test", UUID.randomUUID()).orElseThrow();
        OperationLocks.SessionHeld b = session.tryLock("test", UUID.randomUUID()).orElseThrow();
        contaminated.abortFails = abortFails;
        switch (at) {
            case "lock" -> {
                contaminated.unansweredKey = OperationLocks.key("test", ID);
                assertThatThrownBy(() -> session.tryLock("test", ID)).hasMessageStartingWith("Could not take");
            }
            case "unlock" -> {
                contaminated.unlockFails = true;
                b.close();
            }
            default -> {
                contaminated.rollbackFails = true;
                assertThatThrownBy(() -> b.inLockSession(() -> Transactions.template(pool)
                        .executeWithoutResult(status -> writeAndFail(pool)))).isInstanceOf(RuntimeException.class);
            }
        }
        int calls = contaminated.calls.size();
        assertThatThrownBy(() -> a.inLockSession(() -> committed.add("work was run"))).hasMessageContaining("not used again");
        OperationLocks.SessionHeld next = session.tryLock("test", ID).orElseThrow();
        a.close();
        b.close();
        assertThat(opened).hasSize(2);
        assertThat(opened.get(1).locks).containsExactly(OperationLocks.key("test", ID));
        next.close();
        assertThat(opened.get(1).locks).isEmpty();
        borrowLater();
        await("the pool closes the evicted connection", () -> contaminated.closed || contaminated.calls.contains("close"));
        assertThat(contaminated.calls.subList(calls, contaminated.calls.size())).as("only the pool's own closing").isSubsetOf("close");
        assertThat(committed).isEmpty();
        assertThat(opened).hasSize(2);
    }
}
