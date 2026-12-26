package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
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
import java.util.UUID;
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
            return fake(type, (p, m, args) -> switch (m.getName()) {
                case "getConnection" -> connection;
                case "getParameterMetaData" -> fake(ParameterMetaData.class,
                        (q, n, a) -> other(q, n.getName(), a, n.getReturnType()));
                case "executeQuery" -> {
                    run(sql);
                    yield row(sql);
                }
                case "execute" -> {
                    run(sql);
                    yield true;
                }
                case "executeUpdate" -> {
                    run(sql);
                    yield 1;
                }
                default -> other(p, m.getName(), args, m.getReturnType());
            });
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
}
