package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.OutermostTransactions.NestedTransactionRefused;
import org.genealogyarchive.data.SchemaCatalog;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.data.ownership.EffectInterval.IntervalNotUsable;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.AcquisitionUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.OwnershipLost;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.EffectOwnership.Refused;
import org.genealogyarchive.data.ownership.EffectOwnership.ReleaseUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.data.ownership.EffectTransactions.LateOperationException;
import org.genealogyarchive.data.ownership.EffectTransactions.OwnershipLostException;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.NestedRuntimeException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C4 (D4-46 Assignment 61; Assignment 60 s.5.4): durable operation ownership on real PostgreSQL, using
 * the real operation table and repository with the development-only schema {@code db/architecture-c}. Test names carry
 * the number of the acceptance control they cover. Waiting transactions are observed through {@code pg_blocking_pids},
 * never assumed from elapsed time, and every wait has a controller deadline. Host and process identities are synthetic.
 *
 * <p>The {@code f62_01_} and {@code f62_02_} tests cover findings 62-01 (an acquisition commits only while its advisory
 * lock is held) and 62-02 (T-2 decides nothing after its deadline).
 */
class C4EffectOwnershipIT {

    private static final long WAIT_SECONDS = 60;
    private static final Duration ABSENCE_WAIT = Duration.ofSeconds(20);
    private static final String INSTALLATION = "synthetic-test-installation";
    private static final String HOST = "synthetic-test-host";
    private static final String PROCESS = "gas-pid/1;windows;pid=4242;created=134112345678901234";

    /** Ascending in PostgreSQL's order. Java's signed order is TOP, LOW, HIGH. */
    private static final UUID LOW = UUID.fromString("00000000-0000-7000-8000-000000000001");
    private static final UUID HIGH = UUID.fromString("70000000-0000-7000-8000-000000000001");
    private static final UUID TOP = UUID.fromString("f0000000-0000-7000-8000-000000000001");

    @TempDir
    Path temp;
    private PreservationFixture fx;
    private JdbcClient sql;
    private Commits commits;
    private EffectOwnership ownership;
    private EffectTransactions effects;
    private EffectOwner owner;
    private ExecutorService pool;
    private final List<AutoCloseable> closeables = new ArrayList<>();

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.withPoolSize(temp, 12);
        CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);
        sql = JdbcClient.create(fx.ds);
        installation("READY", INSTALLATION, HOST);
        commits = new Commits(fx.ds);
        ownership = new EffectOwnership(commits.dataSource, ABSENCE_WAIT);
        effects = new EffectTransactions(commits.dataSource);
        owner = owner();
        pool = Executors.newCachedThreadPool();
    }

    @AfterEach
    void tearDown() throws Exception {
        pool.shutdownNow();
        for (AutoCloseable c : closeables) {
            c.close();
        }
        fx.close();
    }

    // ---- fixtures and controller helpers -----------------------------------------------------------

    private static EffectOwner owner() {
        return new EffectOwner(new InstallationBinding(INSTALLATION, HOST, ProcessIdentity.Platform.WINDOWS),
                UUID.randomUUID(), Instant.parse("2026-12-25T10:11:12.123456Z"), ProcessIdentity.parse(PROCESS));
    }

    private void installation(String mode, String installationId, String hostId) {
        sql.sql("""
                INSERT INTO gas.installation_state (mode, installation_id, host_id, maintenance_attempt_id, ready_report_digest)
                VALUES (:m, :i, :h, :a, sha256('synthetic report'))
                ON CONFLICT (singleton) DO UPDATE SET mode = excluded.mode, installation_id = excluded.installation_id,
                    host_id = excluded.host_id, maintenance_attempt_id = excluded.maintenance_attempt_id,
                    ready_report_digest = excluded.ready_report_digest
                """).param("m", mode).param("i", installationId).param("h", hostId).param("a", UUID.randomUUID()).update();
    }

    /** A state the schema itself refuses to produce. */
    private void removeInstallationState() {
        sql.sql("ALTER TABLE gas.installation_state DISABLE TRIGGER installation_state_no_delete").update();
        sql.sql("DELETE FROM gas.installation_state").update();
        sql.sql("ALTER TABLE gas.installation_state ENABLE TRIGGER installation_state_no_delete").update();
    }

    private FileOperationRepository operations() {
        return fx.preservation().context().operations();
    }

    private NewOperation newOperation(UUID id) {
        return new NewOperation(id, OperationKind.INGEST, OperationState.RECEIVING, fx.editor, fx.volumeId,
                fx.newBatch(fx.editor), fx.nextKey(), id + ".part", null, null, null, "c4.txt", null, null,
                Restriction.NORMAL, null, null);
    }

    private UUID operation(UUID id) {
        operations().insert(newOperation(id), "inserted by test");
        return id;
    }

    private UUID operation() {
        return operation(UUID.randomUUID());
    }

    private EffectInterval acquire(UUID id) {
        return ((Acquired) ownership.acquire(id, owner)).interval();
    }

    /** The recorded token as text, or null if all six fields are null. */
    private String tokenOf(UUID id) {
        return sql.sql("""
                SELECT concat_ws('|', effect_owner_instance, effect_owner_host, effect_owner_pid,
                                 effect_owner_started_at AT TIME ZONE 'UTC', effect_owner_process_id, effect_interval_id)
                  FROM gas.file_operation WHERE operation_id = :id
                """).param("id", id).query(String.class).single().transform(s -> s.isEmpty() ? null : s);
    }

    private void assertRecorded(UUID id, OwnerToken token) {
        assertThat(sql.sql("""
                SELECT effect_owner_instance, effect_owner_host, effect_owner_pid, effect_owner_started_at,
                       effect_owner_process_id, effect_interval_id FROM gas.file_operation WHERE operation_id = :id
                """).param("id", id).query((rs, n) -> new OwnerToken(rs.getObject(1, UUID.class), rs.getString(2), rs.getLong(3),
                rs.getObject(4, OffsetDateTime.class).toInstant(), ProcessIdentity.parse(rs.getString(5)),
                rs.getObject(6, UUID.class))).single()).isEqualTo(token);
    }

    /** Changes with every update of the row, including one that writes equal values. */
    private String version(UUID id) {
        return sql.sql("SELECT xmin::text || ' ' || ctid::text FROM gas.file_operation WHERE operation_id = :id")
                .param("id", id).query(String.class).single();
    }

    private void set(UUID id, String assignment) {
        assertThat(sql.sql("UPDATE gas.file_operation SET " + assignment + " WHERE operation_id = :id").param("id", id)
                .update()).isEqualTo(1);
    }

    private String message(UUID id) {
        return fx.operation(id).message();
    }

    private Integer write(UUID id, String text) {
        return JdbcClient.create(commits.dataSource).sql("UPDATE gas.file_operation SET message = :m WHERE operation_id = :id")
                .param("m", text).param("id", id).update();
    }

    private int rowsWritten(String operation, Collection<EffectInterval> intervals,
                            Function<EffectTransactions.LockedOperations, Integer> work) {
        return effects.run(operation, intervals, work);
    }

    private boolean rowIsLocked(UUID id) {
        try {
            sql.sql("SELECT 1 FROM gas.file_operation WHERE operation_id = :id FOR NO KEY UPDATE NOWAIT").param("id", id)
                    .query(Integer.class).single();
            return false;
        } catch (DataAccessException e) {
            assertThat(sqlState(e)).isEqualTo("55P03");
            return true;
        }
    }

    private boolean advisoryLockIsFree(UUID id) {
        var held = new org.genealogyarchive.data.OperationLocks(fx.ds).tryLock("file-operation", id);
        held.ifPresent(org.genealogyarchive.data.OperationLocks.Held::close);
        return held.isPresent();
    }

    private boolean present(BackendId b) {
        return sql.sql("SELECT count(*) FROM pg_stat_activity WHERE pid = :p AND backend_start = :s").param("p", b.pid())
                .param("s", b.startedAt().atOffset(java.time.ZoneOffset.UTC)).query(Long.class).single() == 1;
    }

    private static int pid(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** A controller transaction on its own connection, rolled back at the end of the test unless ended before. */
    private Connection controller(String statement, UUID id) throws SQLException {
        Connection c = fx.db.connect();
        closeables.add(c);
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement(statement)) {
            ps.setObject(1, id);
            ps.execute();
        }
        return c;
    }

    /** Waits until a backend is waiting for a lock held by exactly {@code blocker}; returns the waiting backend. */
    private int awaitWaiterOn(int blocker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (System.nanoTime() < deadline) {
            List<Integer> waiting = sql.sql("""
                    SELECT pid FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock'
                       AND pg_blocking_pids(pid) = ARRAY[CAST(:b AS integer)]
                    """).param("b", blocker).query(Integer.class).list();
            if (!waiting.isEmpty()) {
                return waiting.get(0);
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no backend waited on " + blocker);
    }

    private <T> CompletableFuture<T> async(Callable<T> body) {
        CompletableFuture<T> f = new CompletableFuture<>();
        pool.execute(() -> {
            try {
                f.complete(body.call());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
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

    /** Runs {@code body} while recording the locks announced by completed transactions. */
    private static List<List<UUID>> announcedOperations(Callable<?> body) throws Exception {
        List<List<UUID>> seen = new CopyOnWriteArrayList<>();
        try (AutoCloseable observing = LockSequence.observe(seq -> seen.add(seq.stream()
                .filter(a -> a.level() == LockSequence.Level.O_OPERATION).map(LockSequence.Acquisition::id).toList()))) {
            body.call();
        }
        return seen;
    }

    /** What happens at the next COMMIT of a transaction, in place of an ordinary COMMIT. */
    private interface CommitFault {
        void commit(Connection real) throws SQLException;
    }

    private static final String CHECKOUT = "<checkout>";
    private static final String BEGIN = "<begin>";
    private static final String COMMIT = "<commit>";
    private static final String COMPARE_AND_SET = "UPDATE gas.file_operation SET " + OwnerToken.SET_THIS.substring(0, 21);
    private static final String PRESENCE = "OR backend_start IS NULL";
    private static final String READBACK = "SELECT EXISTS (SELECT 1 FROM gas.file_operation";

    private record Armed(String point, Pause pause) {
    }

    private static final class Stranded implements AutoCloseable {
        private final CompletableFuture<Integer> backend = new CompletableFuture<>();
        private volatile Connection connection;

        /** Closes the socket; the backend then ends by itself, rolling back what it had not committed. */
        @Override
        public void close() {
            Connection c = connection;
            if (c != null) {
                try {
                    c.abort(Runnable::run);
                    c.close();
                } catch (SQLException e) {
                    // Already closed.
                }
            }
        }
    }

    /**
     * The fixture's DataSource with controllable COMMITs, so that a commit can be paused, fail, or lose its reply. It
     * can also keep the connection alive against the product's abort, as an undelivered socket close would.
     */
    private static final class Commits {
        private final LinkedBlockingQueue<CommitFault> faults = new LinkedBlockingQueue<>();
        private final AtomicInteger connections = new AtomicInteger();
        private volatile boolean ignoreAbort;
        /** Connections the client has given up while their backend lives on. */
        private final Set<Connection> stranded = ConcurrentHashMap.newKeySet();
        private final AtomicReference<Armed> armed = new AtomicReference<>();
        /** T-2 queries issued: backend presence and row readback. */
        private final AtomicInteger observations = new AtomicInteger();
        private final CompletableFuture<Void> presenceQueried = new CompletableFuture<>();
        private final DataSource dataSource;

        private Commits(DataSource target) {
            dataSource = (DataSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{DataSource.class},
                    (p, m, args) -> {
                        if (m.getDeclaringClass() == Object.class) {
                            return switch (m.getName()) {
                                case "equals" -> p == args[0];
                                case "hashCode" -> System.identityHashCode(p);
                                default -> "controlled " + target;
                            };
                        }
                        Object result = invoke(target, m, args);
                        if (result instanceof Connection c) {
                            connections.incrementAndGet();
                            pauseIfArmed(CHECKOUT, c);
                            return controlled(c);
                        }
                        return result;
                    });
        }

        private Connection controlled(Connection real) {
            return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class},
                    (p, m, args) -> {
                        if (stranded.contains(real) && m.getDeclaringClass() != Object.class) {
                            return switch (m.getName()) {
                                case "abort", "close" -> null;
                                case "isClosed" -> true;
                                default -> throw new SQLException("synthetic: closed by the client", "08003");
                            };
                        }
                        if (m.getName().equals("setAutoCommit") && Boolean.FALSE.equals(args[0])) {
                            pauseIfArmed(BEGIN, real);
                        }
                        if (m.getName().equals("prepareStatement")) {
                            String statement = (String) args[0];
                            if (statement.contains(PRESENCE) || statement.contains(READBACK)) {
                                observations.incrementAndGet();
                            }
                            if (statement.contains(PRESENCE)) {
                                presenceQueried.complete(null);
                            }
                            pauseIfArmed(statement, real);
                        }
                        if (m.getName().equals("commit")) {
                            CommitFault fault = faults.poll();
                            if (fault != null) {
                                fault.commit(real);
                                return null;
                            }
                        }
                        if (m.getName().equals("abort") && ignoreAbort) {
                            return null;
                        }
                        return invoke(real, m, args);
                    });
        }

        private static Object invoke(Object target, java.lang.reflect.Method m, Object[] args) throws Throwable {
            try {
                return m.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        /** The next connection or statement reaching {@code point} (one of the constants) waits for the test. */
        private Pause pauseAt(String point) {
            Pause pause = new Pause();
            armed.set(new Armed(point, pause));
            return pause;
        }

        private void pauseIfArmed(String reached, Connection real) throws SQLException {
            Armed a = armed.get();
            if (a != null && reached.contains(a.point()) && armed.compareAndSet(a, null)) {
                a.pause().reachUninterruptibly(pid(real));
            }
        }

        /** COMMIT succeeds, its reply is lost, and what T-2 does next is paused at {@code point}. */
        private Pause loseReplyAndPauseAt(String point) {
            Pause pause = new Pause();
            faults.add(real -> {
                real.commit();
                armed.set(new Armed(point, pause));
                throw new SQLException("synthetic: COMMIT reply lost", "08006");
            });
            return pause;
        }

        /** The client loses the connection at COMMIT, but the backend stays, committed or not, until the test ends it. */
        private Stranded strand(boolean committed) {
            Stranded s = new Stranded();
            faults.add(real -> {
                int backend = pid(real);
                if (committed) {
                    real.commit();
                }
                stranded.add(real);
                s.connection = real;
                s.backend.complete(backend);
                throw new SQLException("synthetic: connection lost at COMMIT", "08006");
            });
            return s;
        }

        /** COMMIT succeeds on the server, but its reply is lost. */
        private void loseReply() {
            faults.add(real -> {
                real.commit();
                throw new SQLException("synthetic: COMMIT reply lost", "08006");
            });
        }

        /** The connection breaks before COMMIT reaches the server. */
        private void loseRequest() {
            faults.add(real -> {
                real.abort(Runnable::run);
                throw new SQLException("synthetic: COMMIT request lost", "08006");
            });
        }

        /** The server refuses the COMMIT and rolls back. */
        private void refuse() {
            faults.add(real -> {
                real.rollback();
                throw new SQLException("synthetic: refused at COMMIT", "40001");
            });
        }

        private Pause pause() {
            Pause pause = new Pause();
            faults.add(real -> {
                pause.reach(pid(real));
                real.commit();
            });
            return pause;
        }
    }

    /** A point at which another thread's transaction waits for the test. */
    private static final class Pause {
        private final CompletableFuture<Integer> reached = new CompletableFuture<>();
        private final CountDownLatch go = new CountDownLatch(1);

        private void reach(int backendPid) {
            reached.complete(backendPid);
            try {
                if (!go.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("the test never resumed this transaction");
                }
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        /** As {@link #reach}, also while the product cancels the waiting thread. */
        private void reachUninterruptibly(int backendPid) {
            reached.complete(backendPid);
            boolean interrupted = false;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
            while (true) {
                try {
                    if (!go.await(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) {
                        throw new IllegalStateException("the test never resumed this thread");
                    }
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        private int awaitReached() throws Exception {
            return get(reached);
        }

        private void resume() {
            go.countDown();
        }
    }

    private int backendOfThisTransaction() {
        return JdbcClient.create(commits.dataSource).sql("SELECT pg_backend_pid()").query(Integer.class).single();
    }

    private void assertUntouched(UUID id, String version) {
        assertThat(version(id)).as("row not written").isEqualTo(version);
        assertThat(advisoryLockIsFree(id)).as("no advisory lock kept").isTrue();
    }

    // ---- 1: outermost ------------------------------------------------------------------------------

    /** Each call runs inside a transaction PostgreSQL has already aborted, where any SQL would fail with 25P02. */
    @Test
    void c4_01_acquireReleaseAndRunnerAreRefusedInsideATransactionBeforeAnySql() {
        UUID owned = operation();
        UUID free = operation();
        UUID created = UUID.randomUUID();
        NewOperation creation = newOperation(created);
        EffectInterval interval = acquire(owned);
        String version = version(free);
        AtomicInteger ran = new AtomicInteger();
        List<Runnable> calls = List.of(() -> ownership.acquire(free, owner),
                () -> ownership.acquireInserting(creation, "x", owner), () -> ownership.release(interval),
                () -> effects.run("nested", List.of(interval), l -> ran.incrementAndGet()));
        for (DataSource enclosing : List.of(commits.dataSource, fx.ds)) {
            for (Runnable call : calls) {
                Transactions.template(enclosing).executeWithoutResult(s -> {
                    assertThatThrownBy(() -> JdbcClient.create(enclosing).sql("SELECT 1 / 0").query(Integer.class).single())
                            .isInstanceOf(DataAccessException.class);
                    int before = commits.connections.get();
                    assertThatThrownBy(call::run).isExactlyInstanceOf(NestedTransactionRefused.class);
                    assertThat(commits.connections.get()).as("no connection used").isEqualTo(before);
                    s.setRollbackOnly();
                });
            }
        }
        assertThat(ran).hasValue(0);
        assertThat(operations().find(created)).isEmpty();
        assertUntouched(free, version);
        assertRecorded(owned, interval.token());
        assertThat(ownership.release(interval)).as("the refusal did not end the interval").isEqualTo(new Released());
    }

    // ---- 2: durable before authority ---------------------------------------------------------------

    @Test
    void c4_02_authorityIsReturnedOnlyAfterTheTokenIsCommittedAndVisible() throws Exception {
        UUID id = operation();
        Pause atCommit = commits.pause();
        CompletableFuture<Acquisition> acquiring = async(() -> ownership.acquire(id, owner));
        atCommit.awaitReached();
        assertThat(tokenOf(id)).as("recorded but not committed").isNull();
        assertThat(acquiring).as("no authority before the COMMIT").isNotDone();
        atCommit.resume();
        EffectInterval interval = ((Acquired) get(acquiring)).interval();
        assertRecorded(id, interval.token());
        assertThat(interval.token().instance()).isEqualTo(owner.instance());
        assertThat(advisoryLockIsFree(id)).as("the interval carries the advisory lock").isFalse();
    }

    @Test
    void c4_02_aRolledBackAcquisitionLeavesNoTokenAndNoAuthority() {
        UUID id = operation();
        commits.refuse();
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.NOT_ACQUIRED));
        assertThat(tokenOf(id)).isNull();
        assertThat(advisoryLockIsFree(id)).isTrue();
        EffectInterval interval = acquire(id);
        assertThat(ownership.release(interval)).isEqualTo(new Released());
        assertThat(tokenOf(id)).as("all six fields cleared").isNull();
        assertThat(advisoryLockIsFree(id)).isTrue();
    }

    // ---- 3: contention -----------------------------------------------------------------------------

    /** The advisory lock is bypassed (each contender holds an unrelated one), so only the compare-and-set decides. */
    @Test
    void c4_03_ofTwoContendersWithoutAdvisorySchedulingExactlyOneAcquires() throws Exception {
        UUID id = operation();
        Pause atCommit = commits.pause();
        CompletableFuture<Acquisition> first = async(() -> ownership.acquireUnder(unrelatedLock(), id, owner, () -> { }));
        int firstBackend = atCommit.awaitReached();
        CompletableFuture<Acquisition> second = async(() -> ownership.acquireUnder(unrelatedLock(), id, owner(), () -> { }));
        awaitWaiterOn(firstBackend);
        atCommit.resume();
        EffectInterval won = ((Acquired) get(first)).interval();
        String version = version(id);
        assertThat(get(second)).isEqualTo(new Refused(Refusal.ALREADY_OWNED));
        assertRecorded(id, won.token());
        assertThat(version(id)).isEqualTo(version);
    }

    private OperationLocks.SessionHeld unrelatedLock() {
        return new OperationLocks(commits.dataSource).tryLockSession("c4-03-unrelated", UUID.randomUUID()).orElseThrow();
    }

    @Test
    void c4_03_anOperationInProgressInAnotherSessionIsBusy() {
        UUID id = operation();
        String version = version(id);
        try (var held = new org.genealogyarchive.data.OperationLocks(fx.ds).tryLock("file-operation", id).orElseThrow()) {
            assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.OPERATION_BUSY));
        }
        assertUntouched(id, version);
    }

    // ---- 4: installation state ---------------------------------------------------------------------

    @Test
    void c4_04_acquisitionNeedsAReadyInstallationWithExactlyThisBinding() {
        UUID id = operation();
        String version = version(id);
        installation("OFFLINE", INSTALLATION, HOST);
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.INSTALLATION_NOT_READY));
        installation("READY", "another-installation", HOST);
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.INSTALLATION_NOT_READY));
        installation("READY", INSTALLATION, "another-host");
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.INSTALLATION_NOT_READY));
        removeInstallationState();
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.INSTALLATION_NOT_READY));
        assertUntouched(id, version);
        installation("READY", INSTALLATION, HOST);
        assertThat(ownership.acquire(UUID.randomUUID(), owner)).isEqualTo(new Refused(Refusal.NO_SUCH_OPERATION));
        assertThat(ownership.acquire(id, owner)).as("positive control").isInstanceOf(Acquired.class);
    }

    // ---- 5: exact-token release --------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {
            "effect_owner_instance = gen_random_uuid()",
            "effect_owner_host = effect_owner_host || '-other'",
            "effect_owner_pid = effect_owner_pid + 1",
            "effect_owner_started_at = effect_owner_started_at + interval '1 microsecond'",
            "effect_owner_process_id = 'gas-pid/1;windows;pid=4242;created=134112345678901235'",
            "effect_interval_id = gen_random_uuid()"})
    void c4_05_releaseAndRunnerRefuseATokenDifferingInAnyOneField(String difference) {
        UUID id = operation();
        EffectInterval released = acquire(id);
        set(id, difference);
        String version = version(id);
        assertThat(ownership.release(released)).isEqualTo(new OwnershipLost());
        assertUntouched(id, version);
        assertThatThrownBy(() -> ownership.release(released)).isInstanceOf(IntervalNotUsable.class);

        UUID other = operation();
        EffectInterval used = acquire(other);
        set(other, difference);
        assertThatThrownBy(() -> effects.run("write", List.of(used), l -> write(other, "stale")))
                .isInstanceOf(OwnershipLostException.class);
        assertThat(message(other)).isNull();
    }

    // ---- 6: no reclaim -----------------------------------------------------------------------------

    @Test
    void c4_06_anyExistingTokenIsRefusedWhateverItsOwner() {
        String base = "effect_owner_instance = gen_random_uuid(), effect_interval_id = gen_random_uuid(), ";
        ProcessHandle self = ProcessHandle.current();
        List<String> owners = List.of(
                // a live process on this host; an absent one; an old one; another host; an ended Linux boot
                base + "effect_owner_host = '" + HOST + "', effect_owner_pid = " + self.pid()
                        + ", effect_owner_started_at = now(), effect_owner_process_id = 'gas-pid/1;windows;pid=" + self.pid() + ";created=1'",
                base + "effect_owner_host = '" + HOST + "', effect_owner_pid = 4294967295, effect_owner_started_at = now(),"
                        + " effect_owner_process_id = 'gas-pid/1;windows;pid=4294967295;created=1'",
                base + "effect_owner_host = '" + HOST + "', effect_owner_pid = 4242, effect_owner_started_at = '2001-01-01 00:00:00+00',"
                        + " effect_owner_process_id = 'gas-pid/1;windows;pid=4242;created=1'",
                base + "effect_owner_host = 'another-host', effect_owner_pid = 4242, effect_owner_started_at = now(),"
                        + " effect_owner_process_id = '" + PROCESS + "'",
                base + "effect_owner_host = '" + HOST + "', effect_owner_pid = 1, effect_owner_started_at = '2001-01-01 00:00:00+00',"
                        + " effect_owner_process_id = 'gas-pid/1;linux;boot=00000000-0000-4000-8000-000000000000;pid=1;ticks=1'");
        for (String recorded : owners) {
            UUID id = operation();
            set(id, recorded);
            String version = version(id);
            assertThat(ownership.acquire(id, owner)).as(recorded).isEqualTo(new Refused(Refusal.ALREADY_OWNED));
            assertUntouched(id, version);
        }
        UUID own = operation();
        EffectInterval interval = acquire(own);
        interval.leaveForRecovery();
        assertThat(ownership.acquire(own, owner)).as("not even by the same process").isEqualTo(new Refused(Refusal.ALREADY_OWNED));
        assertRecorded(own, interval.token());
    }

    // ---- 7: UUID order -----------------------------------------------------------------------------

    @Test
    void c4_07_operationRowsAreLockedFirstInPostgresqlUuidOrder() throws Exception {
        List.of(HIGH, TOP, LOW).forEach(this::operation);
        Connection holder = controller("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR UPDATE", HIGH);
        List<List<UUID>> announced = announcedOperations(() -> {
            CompletableFuture<String> run = async(() -> {
                List<EffectInterval> intervals = List.of(acquire(TOP), acquire(HIGH), acquire(LOW));
                return effects.run("ordered", intervals, l -> {
                    assertThat(rowIsLocked(LOW) && rowIsLocked(HIGH) && rowIsLocked(TOP)).as("the complete set").isTrue();
                    return "done";
                });
            });
            // The acquisition of HIGH waits for the holder first; the runner must be the waiter examined below.
            awaitWaiterOn(pid(holder));
            holder.rollback();
            return get(run);
        });
        assertThat(announced).contains(List.of(LOW, HIGH, TOP));
    }

    @Test
    void c4_07_whileWaitingForARowOnlyLowerRowsAreHeld() throws Exception {
        List.of(HIGH, TOP, LOW).forEach(this::operation);
        CompletableFuture<Void> acquired = new CompletableFuture<>();
        CountDownLatch held = new CountDownLatch(1);
        CompletableFuture<String> run = async(() -> {
            List<EffectInterval> intervals = List.of(acquire(TOP), acquire(HIGH), acquire(LOW));
            acquired.complete(null);
            assertThat(held.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
            return effects.run("ordered", intervals, l -> "done");
        });
        get(acquired);
        Connection holder = controller("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR UPDATE", HIGH);
        held.countDown();
        awaitWaiterOn(pid(holder));
        assertThat(rowIsLocked(LOW)).as("lower row held").isTrue();
        assertThat(rowIsLocked(TOP)).as("higher row not yet locked").isFalse();
        holder.rollback();
        assertThat(get(run)).isEqualTo("done");
    }

    /** The second runner carries the same tokens on another thread, as a surviving backend of the owner would. */
    @Test
    void c4_07_twoRequestsInOppositeOrderBothFinishWithoutDeadlock() throws Exception {
        operation(LOW);
        operation(TOP);
        EffectInterval low = acquire(LOW);
        EffectInterval top = acquire(TOP);
        Pause working = new Pause();
        CompletableFuture<Integer> first = async(() -> effects.run("first", List.of(copy(low), copy(top)), l -> {
            working.reach(backendOfThisTransaction());
            return write(TOP, "first");
        }));
        int firstBackend = working.awaitReached();
        CompletableFuture<Integer> second = async(() -> effects.run("second", List.of(copy(top), copy(low)),
                l -> write(LOW, "second")));
        int secondBackend = awaitWaiterOn(firstBackend);
        assertThat(sql.sql("SELECT count(*) FROM pg_locks WHERE pid = :p AND granted AND locktype = 'transactionid'")
                .param("p", secondBackend).query(Long.class).single()).as("the waiter has locked no row").isZero();
        working.resume();
        assertThat(get(first)).isEqualTo(1);
        assertThat(get(second)).isEqualTo(1);
        assertThat(message(TOP)).isEqualTo("first");
        assertThat(message(LOW)).isEqualTo("second");
    }

    /** An interval object of the calling thread with the same token. */
    private static EffectInterval copy(EffectInterval interval) {
        return new EffectInterval(interval.operationId(), interval.token(), () -> { });
    }

    // ---- 8, 9: ownership loss ----------------------------------------------------------------------

    @Test
    void c4_08_aStaleIntervalOnALaterRowStopsTheTransactionBeforeAnyLaterLockOrChange() throws Exception {
        List.of(LOW, HIGH, TOP).forEach(this::operation);
        EffectInterval low = acquire(LOW);
        EffectInterval high = acquire(HIGH);
        EffectInterval top = acquire(TOP);
        set(HIGH, "effect_interval_id = gen_random_uuid()");
        List<String> versions = List.of(version(LOW), version(HIGH), version(TOP));
        // A lock on TOP would wait for this holder.
        Connection holder = controller("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR UPDATE", TOP);
        AtomicInteger ran = new AtomicInteger();
        List<List<UUID>> announced = announcedOperations(() -> {
            assertThatThrownBy(() -> effects.run("stale", List.of(top, high, low), l -> ran.incrementAndGet()))
                    .isInstanceOfSatisfying(OwnershipLostException.class, e -> assertThat(e.operationId()).isEqualTo(HIGH));
            return null;
        });
        assertThat(announced).containsExactly(List.of(LOW, HIGH));
        assertThat(ran).as("no business work").hasValue(0);
        assertThat(rowIsLocked(LOW)).as("earlier lock released").isFalse();
        holder.rollback();
        assertThat(List.of(version(LOW), version(HIGH), version(TOP))).isEqualTo(versions);

        // Continuation: the affected interval is stopped for good, before any SQL; the others are not affected.
        String foreign = tokenOf(HIGH);
        int connections = commits.connections.get();
        assertThatThrownBy(() -> effects.run("continue", List.of(high), l -> ran.incrementAndGet())).isInstanceOf(IntervalNotUsable.class);
        assertThatThrownBy(() -> effects.run("continue", List.of(low, high), l -> ran.incrementAndGet())).isInstanceOf(IntervalNotUsable.class);
        assertThatThrownBy(() -> ownership.release(high)).isInstanceOf(IntervalNotUsable.class);
        assertThat(commits.connections.get()).isEqualTo(connections);
        assertThat(ran).hasValue(0);
        high.leaveForRecovery();
        assertThat(tokenOf(HIGH)).as("left to its current owner").isEqualTo(foreign);
        assertThat(advisoryLockIsFree(HIGH)).isTrue();
        assertThat(rowsWritten("unaffected", List.of(low, top), l -> write(LOW, "ok"))).isEqualTo(1);
        assertThat(ownership.release(low)).isEqualTo(new Released());
    }

    /**
     * The row matches when the transaction starts waiting and no longer matches when it gets the lock. With a pool whose
     * sessions default to REPEATABLE READ, a runner without explicit READ COMMITTED would fail with 40001 instead.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c4_09_anIntervalChangedDuringTheLockWaitGivesNoAuthority(boolean repeatableReadPool) throws Exception {
        DataSource source = repeatableReadPool ? repeatableReadDefaultPool() : fx.ds;
        EffectTransactions runner = new EffectTransactions(source);
        UUID id = operation();
        EffectInterval interval = acquire(id);
        AtomicInteger ran = new AtomicInteger();

        Connection unchanged = controller("UPDATE gas.file_operation SET effect_interval_id = gen_random_uuid() WHERE operation_id = ?", id);
        CompletableFuture<String> kept = async(() -> runner.run("wait", List.of(copy(interval)), l ->
                JdbcClient.create(source).sql("SHOW transaction_isolation").query(String.class).single()));
        awaitWaiterOn(pid(unchanged));
        unchanged.rollback();
        assertThat(get(kept)).as("positive control: the change was rolled back").isEqualTo("read committed");

        Connection changing = controller("UPDATE gas.file_operation SET effect_interval_id = gen_random_uuid() WHERE operation_id = ?", id);
        CompletableFuture<Integer> lost = async(() -> runner.run("wait", List.of(copy(interval)), l -> ran.incrementAndGet()));
        awaitWaiterOn(pid(changing));
        changing.commit();
        assertThat(failure(lost)).isInstanceOf(OwnershipLostException.class);
        assertThat(ran).hasValue(0);
        assertThat(rowIsLocked(id)).isFalse();
    }

    private DataSource repeatableReadDefaultPool() {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(fx.ds.getJdbcUrl());
        hc.setUsername(fx.ds.getUsername());
        hc.setPassword(fx.ds.getPassword());
        hc.setSchema(fx.ds.getSchema());
        hc.setMaximumPoolSize(3);
        hc.setPoolName("gas-c4-rr");
        hc.setConnectionInitSql("SET default_transaction_isolation = 'repeatable read'");
        HikariDataSource rr = new HikariDataSource(hc);
        closeables.add(rr);
        assertThat(JdbcClient.create(rr).sql("SHOW transaction_isolation").query(String.class).single())
                .isEqualTo("repeatable read");
        return rr;
    }

    // ---- 10: late discovery and the lock-order guard -----------------------------------------------

    @Test
    void c4_10_lateDiscoveryRollsBackAndAFreshRunWithTheCompleteSetSucceeds() {
        operation(LOW);
        operation(HIGH);
        EffectInterval low = acquire(LOW);
        assertThatThrownBy(() -> effects.run("late", List.of(low), l -> {
            write(LOW, "incomplete");
            l.require(List.of(LOW, HIGH));
            return write(HIGH, "incomplete");
        })).isInstanceOfSatisfying(LateOperationException.class, e -> assertThat(e.missing()).containsExactly(HIGH));
        assertThat(message(LOW)).isNull();
        assertThatThrownBy(() -> effects.run("late, exception swallowed", List.of(low), l -> {
            write(LOW, "incomplete");
            try {
                l.require(List.of(HIGH));
            } catch (LateOperationException e) {
                // The runner must roll back all the same.
            }
            return null;
        })).isInstanceOf(LateOperationException.class);
        assertThat(message(LOW)).isNull();
        assertThat(message(HIGH)).isNull();

        EffectInterval high = acquire(HIGH);
        assertThat(rowsWritten("complete", List.of(high, low), l -> {
            l.require(List.of(LOW, HIGH));
            return write(LOW, "complete") + write(HIGH, "complete");
        })).isEqualTo(2);
        assertThat(message(LOW)).isEqualTo("complete");
        assertThat(message(HIGH)).isEqualTo("complete");
    }

    @Test
    void c4_10_theGuardRejectsAnOperationRowAfterAFileLock() {
        operation(LOW);
        EffectInterval low = acquire(LOW);
        assertThatThrownBy(() -> effects.run("reversed", List.of(low), l -> {
            write(LOW, "reversed");
            LockSequence.acquire(LockSequence.Level.L1_FILE, "archival_file", UUID.randomUUID(), LockSequence.Mode.UPDATE)
                    .result(true);
            LockSequence.acquire(LockSequence.Level.O_OPERATION, "file_operation", TOP, LockSequence.Mode.UPDATE);
            return null;
        })).isInstanceOf(LockSequence.LockOrderViolation.class);
        assertThat(message(LOW)).isNull();
    }

    // ---- 11: token-free transitions ----------------------------------------------------------------

    @Test
    void c4_11_renewalAbandonmentAndTheCancelNoteLeaveTheTokenAndWorkAlongsideTheRunner() throws Exception {
        UUID id = operation();
        UUID other = operation();
        EffectInterval interval = acquire(id);
        Pause working = new Pause();
        CompletableFuture<Boolean> run = async(() -> effects.run("in progress", List.of(copy(interval)), l -> {
            // An accepted repository method joins the runner's transaction.
            boolean progressed = new FileOperationRepository(commits.dataSource).heartbeat(id, 7);
            working.reach(backendOfThisTransaction());
            return progressed;
        }));
        int backend = working.awaitReached();
        assertThatThrownBy(() -> operations().renewReceiver(id, Duration.ofMillis(200)))
                .as("bounded wait on the row held by the runner").satisfies(e -> assertThat(sqlState(e)).isEqualTo("55P03"));
        assertThat(operations().renewReceiver(other, Duration.ofSeconds(5))).as("another upload is not delayed").isTrue();
        CompletableFuture<Boolean> note = async(() -> {
            operations().terminalNote(id, "cancellation requested by test");
            return true;
        });
        awaitWaiterOn(backend);
        assertThat(fx.operation(id).receivedBytes()).as("not visible before the runner commits").isZero();
        working.resume();
        assertThat(get(run)).isTrue();
        assertThat(get(note)).isTrue();
        assertThat(fx.operation(id).receivedBytes()).isEqualTo(7);
        assertThat(operations().renewReceiver(id, Duration.ofSeconds(5))).isTrue();
        assertRecorded(id, interval.token());

        set(id, "last_progress_at = clock_timestamp() - interval '1 hour', receiver_alive_at = clock_timestamp() - interval '1 hour'");
        assertThat(operations().abandonStaleReceiving(Duration.ofMinutes(5))).containsExactly(id);
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.ABANDONED);
        assertRecorded(id, interval.token());
        assertThat(ownership.release(interval)).isEqualTo(new Released());
    }

    // ---- 12: unknown COMMIT ------------------------------------------------------------------------

    @Test
    void c4_12_acquireCommittedButUnacknowledgedIsEstablishedFromTheRow() {
        UUID id = operation();
        commits.loseReply();
        EffectInterval interval = acquire(id);
        assertRecorded(id, interval.token());
        assertThat(rowsWritten("use", List.of(interval), l -> write(id, "owned"))).isEqualTo(1);
        assertThat(ownership.release(interval)).isEqualTo(new Released());

        UUID created = UUID.randomUUID();
        NewOperation creation = newOperation(created);
        commits.loseReply();
        assertRecorded(created, ((Acquired) ownership.acquireInserting(creation, "created", owner)).interval().token());
    }

    @Test
    void c4_12_acquireThatNeverCommittedGivesNoAuthority() {
        UUID id = operation();
        String version = version(id);
        commits.loseRequest();
        assertThat(ownership.acquire(id, owner)).isEqualTo(new Refused(Refusal.NOT_ACQUIRED));
        assertUntouched(id, version);
        UUID created = UUID.randomUUID();
        NewOperation creation = newOperation(created);
        commits.loseRequest();
        assertThat(ownership.acquireInserting(creation, "created", owner)).isEqualTo(new Refused(Refusal.NOT_ACQUIRED));
        assertThat(operations().find(created)).isEmpty();
    }

    /** The token did commit, but the backend is still there, so nothing may be concluded from the row. */
    @Test
    void c4_12_acquireWhoseBackendIsStillPresentIsUndecidedAndGivesNoAuthority() {
        UUID id = operation();
        EffectOwnership shortWait = new EffectOwnership(commits.dataSource, Duration.ofMillis(300));
        commits.ignoreAbort = true;
        commits.loseReply();
        Acquisition outcome = shortWait.acquire(id, owner);
        assertThat(outcome).isInstanceOfSatisfying(AcquisitionUndecided.class, u -> {
            assertThat(present(u.backend())).as("reported backend exists and was not signalled").isTrue();
            assertRecorded(id, u.attempted());
        });
        assertThat(advisoryLockIsFree(id)).isTrue();
        commits.ignoreAbort = false;
        assertThat(ownership.acquire(id, owner)).as("left for recovery").isEqualTo(new Refused(Refusal.ALREADY_OWNED));
    }

    @Test
    void c4_12_releaseCommittedButUnacknowledgedIsEstablishedFromTheRow() {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        commits.loseReply();
        assertThat(ownership.release(interval)).isEqualTo(new Released());
        assertThat(tokenOf(id)).isNull();
        assertThat(advisoryLockIsFree(id)).isTrue();
    }

    @Test
    void c4_12_releaseThatNeverCommittedIsRetriedAndOtherwiseLeavesTheIntervalClosedToEffects() {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        commits.loseRequest();
        assertThat(ownership.release(interval)).isEqualTo(new Released());
        assertThat(tokenOf(id)).isNull();

        EffectInterval again = acquire(id);
        IntStream.range(0, 3).forEach(i -> commits.loseRequest());
        assertThatThrownBy(() -> ownership.release(again)).isInstanceOf(OwnTransactions.CommitUnknown.class);
        assertRecorded(id, again.token());
        assertThatThrownBy(() -> effects.run("after release began", List.of(again), l -> write(id, "late")))
                .isInstanceOf(IntervalNotUsable.class);
        assertThat(ownership.release(again)).as("the owner may still release").isEqualTo(new Released());
    }

    @Test
    void c4_12_releaseWhoseBackendIsStillPresentIsUndecidedAndEndsTheInterval() {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        EffectOwnership shortWait = new EffectOwnership(commits.dataSource, Duration.ofMillis(300));
        commits.ignoreAbort = true;
        commits.loseReply();
        assertThat(shortWait.release(interval)).isInstanceOfSatisfying(ReleaseUndecided.class,
                u -> assertThat(present(u.backend())).isTrue());
        commits.ignoreAbort = false;
        assertThatThrownBy(() -> effects.run("after", List.of(interval), l -> write(id, "late"))).isInstanceOf(IntervalNotUsable.class);
        assertThatThrownBy(() -> ownership.release(interval)).isInstanceOf(IntervalNotUsable.class);
        assertThat(message(id)).isNull();
    }

    /** Contract s.5.1 (c): an effect transaction of unknown outcome closes its intervals to effects and to release. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c4_12_anEffectTransactionOfUnknownOutcomeStopsItsIntervals(boolean committed) {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        if (committed) {
            commits.loseReply();
        } else {
            commits.loseRequest();
        }
        assertThatThrownBy(() -> effects.run("unknown", List.of(interval), l -> write(id, "written")))
                .isInstanceOfSatisfying(EffectOutcomeUnknownException.class, e -> assertThat(e.backend()).isNotNull());
        assertThatThrownBy(() -> effects.run("continue", List.of(interval), l -> write(id, "continued"))).isInstanceOf(IntervalNotUsable.class);
        assertThatThrownBy(() -> ownership.release(interval)).isInstanceOf(IntervalNotUsable.class);
        interval.leaveForRecovery();
        assertRecorded(id, interval.token());
        assertThat(message(id)).isEqualTo(committed ? "written" : null);
    }

    // ---- finding 62-01: the advisory lock is held through the acquisition's commit ------------------

    /** The backends holding the operation's advisory lock. */
    private List<Integer> advisoryHolders(UUID id) {
        return sql.sql("""
                SELECT l.pid FROM pg_locks l, (SELECT hashtextextended(:key, 7340) AS v) k
                 WHERE l.locktype = 'advisory' AND l.granted AND l.objsubid = 1
                   AND l.database = (SELECT oid FROM pg_database WHERE datname = current_database())
                   AND l.classid::bigint = ((k.v >> 32) & 4294967295) AND l.objid::bigint = (k.v & 4294967295)
                """).param("key", OperationLocks.key("file-operation", id)).query(Integer.class).list();
    }

    /** Actual session loss: the test ends the backend holding the operation's advisory lock. */
    private void loseAdvisorySession(UUID id) throws Exception {
        List<Integer> holders = advisoryHolders(id);
        assertThat(holders).as("one holder of the advisory lock").hasSize(1);
        assertThat(sql.sql("SELECT pg_terminate_backend(:p)").param("p", holders.get(0)).query(Boolean.class).single()).isTrue();
        awaitTrue("advisory lock released", () -> advisoryHolders(id).isEmpty());
    }

    private static void awaitTrue(String what, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (!condition.call()) {
            assertThat(System.nanoTime()).as(what).isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    /**
     * A loses its advisory session in the middle of its acquisition. A successor takes the lock, acquires, and works
     * while A is still paused. A then resumes and gets nothing.
     */
    @ParameterizedTest
    @CsvSource({"<begin>,false", "<begin>,true", "compare-and-set,false", "compare-and-set,true", "<commit>,false",
            "<commit>,true"})
    void f62_01_anAcquisitionWhoseAdvisorySessionIsLostNeverCommits(String window, boolean inserting) throws Exception {
        UUID id = UUID.randomUUID();
        if (!inserting) {
            operation(id);
        }
        NewOperation creation = newOperation(id);
        NewOperation successorsCreation = newOperation(id);
        Pause paused = window.equals(COMMIT) ? commits.pause() : commits.pauseAt(window.equals(BEGIN) ? BEGIN : COMPARE_AND_SET);
        CompletableFuture<Acquisition> first = async(() -> inserting
                ? ownership.acquireInserting(creation, "first", owner) : ownership.acquire(id, owner));
        paused.awaitReached();
        loseAdvisorySession(id);
        if (inserting) {
            assertThat(operations().find(id)).as("neither operation nor token").isEmpty();
            assertThat(operations().events(id)).isEmpty();
        } else {
            assertThat(tokenOf(id)).isNull();
        }

        EffectOwner other = owner();
        OwnerToken successor = get(async(() -> {
            EffectInterval interval = ((Acquired) (inserting ? ownership.acquireInserting(successorsCreation, "successor", other)
                    : ownership.acquire(id, other))).interval();
            assertThat(rowsWritten("successor", List.of(interval), l -> write(id, "successor"))).isEqualTo(1);
            return interval.token();
        }));
        String version = version(id);
        paused.resume();
        if (window.equals(COMMIT)) {
            assertThat(get(first)).as("COMMIT requested, established as not committed").isEqualTo(new Refused(Refusal.NOT_ACQUIRED));
        } else {
            assertThat(failure(first)).as("ended before COMMIT was requested").isInstanceOf(NestedRuntimeException.class);
        }
        assertRecorded(id, successor);
        assertThat(version(id)).as("the successor's row is untouched").isEqualTo(version);
        assertThat(message(id)).isEqualTo("successor");
        assertThat(operations().events(id)).hasSize(1);
        assertThat(advisoryHolders(id)).as("the successor's lock is untouched").hasSize(1);
    }

    /** After a valid acquisition the token alone carries the ownership. */
    @Test
    void f62_01_losingTheAdvisorySessionAfterTheAcquisitionDoesNotEndTheInterval() throws Exception {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        loseAdvisorySession(id);
        assertThat(ownership.acquire(id, owner())).as("the token still excludes others").isEqualTo(new Refused(Refusal.ALREADY_OWNED));
        assertThat(rowsWritten("still the owner", List.of(interval), l -> write(id, "owned"))).isEqualTo(1);
        assertRecorded(id, interval.token());
        assertThat(ownership.release(interval)).isEqualTo(new Released());
        assertThat(tokenOf(id)).isNull();
    }

    // ---- finding 62-02: T-2 decides within one deadline or not at all --------------------------------

    /** Acquires, or acquires and then releases, on a thread of its own; {@code fault} is set just before the call tested. */
    private CompletableFuture<Object> settling(boolean release, UUID id, EffectOwnership with, Runnable fault) {
        return async(() -> {
            if (!release) {
                fault.run();
                return with.acquire(id, owner);
            }
            EffectInterval interval = acquire(id);
            fault.run();
            return with.release(interval);
        });
    }

    private BackendId assertUndecided(boolean release, Object outcome) {
        if (release) {
            assertThat(outcome).isInstanceOf(ReleaseUndecided.class);
            return ((ReleaseUndecided) outcome).backend();
        }
        assertThat(outcome).isInstanceOf(AcquisitionUndecided.class);
        return ((AcquisitionUndecided) outcome).backend();
    }

    private void awaitNoConnectionInUse() throws Exception {
        awaitTrue("every connection returned", () -> fx.ds.getHikariPoolMXBean().getActiveConnections() == 0);
    }

    private Stranded strand(boolean committed) {
        Stranded s = commits.strand(committed);
        closeables.add(s);
        return s;
    }

    /**
     * The reviewer's schedule: the backend is present at the first poll and at the deadline, and ends just after it. The
     * deadline starts before the first poll, so ending the backend a full bound after that poll is always too late.
     */
    @ParameterizedTest
    @CsvSource({"false,true", "false,false", "true,true", "true,false"})
    void f62_02_aBackendEndingJustAfterTheDeadlineDecidesNothing(boolean release, boolean committed) throws Exception {
        UUID id = operation();
        AtomicReference<Stranded> stranded = new AtomicReference<>();
        CompletableFuture<Object> call = settling(release, id, new EffectOwnership(commits.dataSource, Duration.ofMillis(30)),
                () -> stranded.set(strand(committed)));
        get(CompletableFuture.anyOf(commits.presenceQueried, call));
        Thread.sleep(31);
        stranded.get().close();
        int backend = get(stranded.get().backend);
        awaitTrue("the backend ended", () -> sql.sql("SELECT count(*) FROM pg_stat_activity WHERE pid = :p")
                .param("p", backend).query(Long.class).single() == 0);

        Object outcome = get(call);
        assertThat(assertUndecided(release, outcome).pid()).as("the attempted backend is reported").isEqualTo(backend);
        awaitNoConnectionInUse();
        // The row shows what the server did; the caller claimed nothing and changed nothing more.
        if (release == committed) {
            assertThat(tokenOf(id)).isNull();
        } else {
            assertThat(tokenOf(id)).as("no late release, or left for recovery").isNotNull();
        }
        if (!release && committed) {
            assertRecorded(id, ((AcquisitionUndecided) outcome).attempted());
        }
    }

    /** The caller has its refusal while the observation is still held up; what that finds later changes nothing. */
    @ParameterizedTest
    @CsvSource({"false,<checkout>", "false,presence", "false,readback", "true,<checkout>", "true,presence", "true,readback"})
    void f62_02_anObservationHeldUpPastTheDeadlineDecidesNothing(boolean release, String heldUp) throws Exception {
        UUID id = operation();
        String point = switch (heldUp) {
            case "presence" -> PRESENCE;
            case "readback" -> READBACK;
            default -> CHECKOUT;
        };
        CompletableFuture<Pause> pause = new CompletableFuture<>();
        CompletableFuture<Object> call = settling(release, id, new EffectOwnership(commits.dataSource, Duration.ofSeconds(3)),
                () -> pause.complete(commits.loseReplyAndPauseAt(point)));
        get(pause).awaitReached();
        Object outcome = get(call);
        assertUndecided(release, outcome);

        String version = version(id);
        int observations = commits.observations.get();
        get(pause).resume();
        awaitNoConnectionInUse();
        assertThat(commits.observations.get()).as("nothing more is asked after the deadline").isEqualTo(observations);
        assertThat(version(id)).as("nothing more is written").isEqualTo(version);
        if (release) {
            assertThat(tokenOf(id)).isNull();
        } else {
            assertRecorded(id, ((AcquisitionUndecided) outcome).attempted());
        }
    }

    /** Positive control: the backend is seen present, ends well within the bound, and the row then decides. */
    @ParameterizedTest
    @CsvSource({"false,true", "false,false", "true,true", "true,false"})
    void f62_02_aBackendEndingWithinTheDeadlineIsDecidedFromTheRow(boolean release, boolean committed) throws Exception {
        UUID id = operation();
        AtomicReference<Stranded> stranded = new AtomicReference<>();
        CompletableFuture<Object> call = settling(release, id, ownership, () -> stranded.set(strand(committed)));
        get(commits.presenceQueried);
        assertThat(call).as("nothing is decided while the backend is present").isNotDone();
        stranded.get().close();
        Object outcome = get(call);
        if (release) {
            assertThat(outcome).as("released, by a retry if the first did not commit").isEqualTo(new Released());
            assertThat(tokenOf(id)).isNull();
        } else if (committed) {
            assertRecorded(id, ((Acquired) outcome).interval().token());
        } else {
            assertThat(outcome).isEqualTo(new Refused(Refusal.NOT_ACQUIRED));
            assertThat(tokenOf(id)).isNull();
        }
    }

    // ---- 13: inserting form ------------------------------------------------------------------------

    @Test
    void c4_13_theOperationAndItsTokenAreCreatedTogetherOrNotAtAll() throws Exception {
        UUID refused = UUID.randomUUID();
        NewOperation refusedOperation = newOperation(refused);
        installation("OFFLINE", INSTALLATION, HOST);
        assertThat(ownership.acquireInserting(refusedOperation, "refused", owner))
                .isEqualTo(new Refused(Refusal.INSTALLATION_NOT_READY));
        assertThat(operations().find(refused)).isEmpty();
        assertThat(operations().events(refused)).isEmpty();
        assertThat(advisoryLockIsFree(refused)).isTrue();

        installation("READY", INSTALLATION, HOST);
        UUID id = UUID.randomUUID();
        NewOperation creation = newOperation(id);
        Pause atCommit = commits.pause();
        CompletableFuture<Acquisition> creating = async(() -> ownership.acquireInserting(creation, "created", owner));
        atCommit.awaitReached();
        assertThat(operations().find(id)).as("neither is visible before the COMMIT").isEmpty();
        atCommit.resume();
        assertRecorded(id, ((Acquired) get(creating)).interval().token());
        assertThat(operations().events(id)).hasSize(1);
        assertThat(sql.sql("""
                SELECT o.xmin = e.xmin FROM gas.file_operation o JOIN gas.file_operation_event e USING (operation_id)
                 WHERE operation_id = :id
                """).param("id", id).query(Boolean.class).single()).as("one transaction").isTrue();
    }

    // ---- owning thread -----------------------------------------------------------------------------

    @Test
    void c4_threads_onlyTheOwningThreadMayUseOrEndAnInterval() throws Exception {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        String version = version(id);
        AtomicInteger ran = new AtomicInteger();
        int connections = commits.connections.get();
        assertThat(failure(async(() -> effects.run("helper", List.of(interval), l -> ran.incrementAndGet()))))
                .isInstanceOf(IntervalNotUsable.class);
        assertThat(failure(async(() -> ownership.release(interval)))).isInstanceOf(IntervalNotUsable.class);
        assertThat(failure(async(() -> {
            interval.leaveForRecovery();
            return null;
        }))).isInstanceOf(IntervalNotUsable.class);
        assertThat(commits.connections.get()).as("refused before any SQL").isEqualTo(connections);
        assertThat(ran).hasValue(0);
        assertThat(version(id)).isEqualTo(version);
        assertThat(advisoryLockIsFree(id)).as("still held by the interval").isFalse();

        // The refusals changed nothing for the owner; within its transaction a helper is refused as well.
        assertThat(rowsWritten("owner", List.of(interval), l -> {
            Throwable helper;
            try {
                helper = failure(async(() -> {
                    l.require(List.of(id));
                    return null;
                }));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            assertThat(helper).isInstanceOf(IntervalNotUsable.class);
            return write(id, "owner");
        })).isEqualTo(1);
        assertThat(ownership.release(interval)).isEqualTo(new Released());
        assertThatThrownBy(() -> effects.run("ended", List.of(interval), l -> ran.incrementAndGet())).isInstanceOf(IntervalNotUsable.class);
        assertThat(ran).hasValue(0);
    }

    @Test
    void c4_threads_aRunNeedsExactlyOneIntervalPerOperation() {
        UUID id = operation();
        EffectInterval interval = acquire(id);
        for (Collection<EffectInterval> intervals : List.of(List.<EffectInterval>of(), List.of(interval, copy(interval)))) {
            assertThatThrownBy(() -> effects.run("set", intervals, l -> write(id, "x"))).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(message(id)).isNull();
    }

    // ---- 15: isolation -----------------------------------------------------------------------------

    @Test
    void c4_15_againstTheProductSchemaEveryCallFailsOnMissingColumnsAndChangesNothing() throws IOException {
        try (PreservationFixture product = PreservationFixture.create(temp.resolve("product"))) {
            SchemaStatus status = new SchemaMigrator(product.ds).status();
            assertThat(status.state()).isEqualTo(SchemaStatus.State.CURRENT);
            assertThat(status.currentVersion()).isEqualTo("0025");
            assertThat(new SchemaCatalog(product.ds).snapshot(DataSources.APPLICATION_SCHEMA)).isNotEmpty()
                    .noneMatch(line -> OwnershipIsolationTest.DEVELOPMENT_NAMES.stream().anyMatch(line::contains));

            UUID id = product.receive(product.editor, "p.txt", "p".getBytes(StandardCharsets.UTF_8)).operationId();
            UUID created = UUID.randomUUID();
            NewOperation creation = new NewOperation(created, OperationKind.INGEST, OperationState.RECEIVING, product.editor,
                    product.volumeId, product.newBatch(product.editor), product.nextKey(), created + ".part", null, null,
                    null, "p.txt", null, null, Restriction.NORMAL, null, null);
            JdbcClient productSql = JdbcClient.create(product.ds);
            String row = "SELECT xmin::text || ' ' || ctid::text FROM gas.file_operation WHERE operation_id = :id";
            String version = productSql.sql(row).param("id", id).query(String.class).single();
            EffectOwnership productOwnership = new EffectOwnership(product.ds, ABSENCE_WAIT);
            EffectInterval invented = new EffectInterval(id, owner.newToken(), () -> { });
            AtomicInteger ran = new AtomicInteger();
            for (Runnable call : List.<Runnable>of(() -> productOwnership.acquire(id, owner),
                    () -> productOwnership.acquireInserting(creation, "x", owner),
                    () -> new EffectTransactions(product.ds).run("x", List.of(invented), l -> ran.incrementAndGet()),
                    () -> productOwnership.release(invented))) {
                assertThatThrownBy(call::run).isInstanceOf(DataAccessException.class)
                        .satisfies(e -> assertThat(sqlState(e)).as("undefined column").isEqualTo("42703"));
            }
            assertThat(ran).hasValue(0);
            assertThat(productSql.sql(row).param("id", id).query(String.class).single()).isEqualTo(version);
            assertThat(product.preservation().context().operations().find(created)).isEmpty();
        }
    }

    @Test
    void c4_15_theProductBuildReportsADevelopmentDatabaseAsAheadAndRefusesToMigrateIt() {
        SchemaMigrator product = new SchemaMigrator(fx.ds);
        assertThat(product.status().state()).isEqualTo(SchemaStatus.State.AHEAD);
        assertThatThrownBy(product::migrate).isInstanceOf(SchemaMigrator.MigrationRefusedException.class);
    }

    /** The integration-test phase runs after packaging, so this is the JAR an administrator would install. */
    @Test
    void c4_15_thePackagedJarHasTheProductMigrationsAndNoDevelopmentSchema() throws IOException {
        try (ZipFile jar = new ZipFile(Path.of("target/genealogy-archive.jar").toFile())) {
            List<String> entries = jar.stream().map(ZipEntry::getName).toList();
            assertThat(entries).noneMatch(e -> e.contains("architecture-c")
                    || e.contains(OwnershipIsolationTest.DEVELOPMENT_MIGRATION));
            List<String> sqlFiles = entries.stream().filter(e -> e.endsWith(".sql") && e.contains("db/")).toList();
            assertThat(sqlFiles).hasSize(25).allMatch(e -> e.contains("classes/db/migration/V00"));
            for (String e : sqlFiles) {
                assertThat(new String(jar.getInputStream(jar.getEntry(e)).readAllBytes(), StandardCharsets.UTF_8))
                        .as(e).doesNotContain(OwnershipIsolationTest.DEVELOPMENT_NAMES);
            }
        }
    }
}
