package org.genealogyarchive.records;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.testsupport.RecordsFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C7 (GAS-P4-038, GAS-P4-039) on real PostgreSQL, its real driver and HikariCP, through the C6 worksheet
 * placement and the C2 grouping startup. Between the pool and the driver, a wrapper refuses single calls without sending
 * them, so the server's transaction really is still open and usable. No server or network failure is provoked.
 *
 * <p>Where a test takes {@code contained}, false is the control: the same service over Spring's own transaction manager,
 * as before C7. It shows that the driver commits the refused work.
 */
class C7ConnectionIntegrityIT {

    @TempDir
    Path temp;
    RecordsFixture rx;
    JdbcClient sql;
    HikariDataSource pool;
    final List<Wrapped> opened = new CopyOnWriteArrayList<>();
    /** The next statement containing this is refused, and then every attempt to end its transaction or session. */
    volatile String refuse;
    /** The next statement containing this is executed, but its answer is lost. */
    volatile String loseAnswerOf;

    @BeforeEach
    void setUp() throws Exception {
        rx = RecordsFixture.create(temp);
        sql = JdbcClient.create(rx.fx.ds);
        HikariConfig config = new HikariConfig();
        config.setDataSource(proxy(DataSource.class, (p, m, args) -> {
            if (!m.getName().equals("getConnection")) {
                return m.getReturnType() == int.class ? 0 : null;
            }
            Wrapped w = new Wrapped(rx.fx.db.connect());
            opened.add(w);
            return w.connection;
        }));
        config.setMaximumPoolSize(2);
        config.setSchema(DataSources.APPLICATION_SCHEMA);
        pool = new HikariDataSource(config);
    }

    @AfterEach
    void tearDown() {
        opened.forEach(w -> w.cannotEnd = false);
        pool.close();
        rx.close();
    }

    private final class Wrapped {
        private final Connection real;
        private final int pid;
        private volatile boolean cannotEnd;
        private final Connection connection;

        private Wrapped(Connection real) throws SQLException {
            this.real = real;
            try (Statement st = real.createStatement(); ResultSet rs = st.executeQuery("SELECT pg_backend_pid()")) {
                rs.next();
                pid = rs.getInt(1);
            }
            connection = proxy(Connection.class, (p, m, args) -> {
                String name = m.getName();
                if (cannotEnd && (name.equals("rollback") || name.equals("abort"))) {
                    throw refused();
                }
                if (name.equals("prepareStatement")) {
                    String text = (String) args[0];
                    if (refuse != null && text.contains(refuse)) {
                        refuse = null;
                        cannotEnd = true;
                        throw refused();
                    }
                    if (loseAnswerOf != null && text.contains(loseAnswerOf)) {
                        loseAnswerOf = null;
                        cannotEnd = true;
                        PreparedStatement statement = (PreparedStatement) call(real, m, args);
                        return proxy(PreparedStatement.class, (q, n, a) -> {
                            Object result = call(statement, n, a);
                            if (n.getName().equals("executeQuery")) {
                                throw refused();
                            }
                            return result;
                        });
                    }
                }
                return call(real, m, args);
            });
        }

        private static SQLException refused() {
            return new SQLException("synthetic", "HY000");
        }
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(C7ConnectionIntegrityIT.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object call(Object target, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** The records services over the pool under test, contained as in the product or with Spring's manager. */
    private RecordsServices services(boolean contained) {
        var services = org.genealogyarchive.testsupport.ArchiveFixtures.services(pool).records();
        if (contained) {
            return services;
        }
        RecordsContext c = services.context();
        return RecordsServices.create(new RecordsContext(c.catalog(), c.sessions(), c.records(), c.vocabularies(), c.runs(),
                c.files(), c.archive(), c.friendlyIds(), new TransactionTemplate(new JdbcTransactionManager(pool)),
                c.recorder(), c.locks(), c.clock()));
    }

    /** The connection that could not be ended; excluded, its database session ends when the pool closes it. */
    private Wrapped broken() {
        return opened.stream().filter(w -> w.cannotEnd).findFirst().orElseThrow();
    }

    private void awaitSessionEnd(Wrapped w) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (sql.sql("SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE pid = :pid)").param("pid", w.pid)
                .query(Boolean.class).single()) {
            assertThat(System.nanoTime()).as("backend " + w.pid + " ended").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private List<Integer> places(UUID session) {
        return sql.sql("SELECT sequence_number FROM gas.file_capture_context WHERE capture_session_id = :s ORDER BY 1")
                .param("s", session).query(Integer.class).list();
    }

    private long runs(UUID session) {
        return sql.sql("SELECT count(*) FROM gas.grouping_run WHERE capture_session_id = :s").param("s", session)
                .query(Long.class).single();
    }

    /** C6: an addition fails after its rows were inserted at provisional places and the first was moved. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c7_038_provisionalPlacementIsNotCommittedAfterAFailedRollback(boolean contained) throws Exception {
        List<ArchivalFile> files = rx.files(3);
        rx.add(rx.session("Elsewhere"), files.subList(0, 1));
        UUID session = rx.session("Placement").captureSessionId();
        List<UUID> ids = files.stream().map(ArchivalFile::fileId).toList();
        CaptureSessionService sessions = services(contained).sessions();

        refuse = "INSERT INTO gas.change_history";
        assertThatThrownBy(() -> sessions.addFiles(rx.admin, session, ids)).isInstanceOf(RuntimeException.class);
        if (!contained) {
            assertThat(places(session)).as("control: refused rows committed, one still at its provisional place")
                    .containsExactly(1, 3);
            return;
        }
        awaitSessionEnd(broken());
        assertThat(places(session)).isEmpty();
        assertThat(sessions.addFiles(rx.admin, session, ids)).isEqualTo(new CaptureSessionService.AddResult(2, 1, 0));
        assertThat(places(session)).containsExactly(1, 2);
    }

    /** C2: the start of a grouping run fails in the session that holds the grouping lock. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c7_038_aGroupingRunIsNotRegisteredAfterAFailedRollback(boolean contained) throws Exception {
        List<ArchivalFile> files = rx.files(2);
        CaptureSession session = rx.session("Startup");
        UUID id = session.captureSessionId();
        rx.add(session, files);
        rx.start(session, files.get(0));
        RecordsServices r = services(contained);
        GroupingService failing = new GroupingService(r.context(), r.records(), r.sessions(), new GroupingFaults() {
            @Override
            public void reach(Point point, UUID runId, String groupKey, int chunk) {
            }

            @Override
            public void reachStartup(StartupPoint point, UUID runId) {
                if (point == StartupPoint.BEFORE_START_COMMIT) {
                    opened.stream().filter(C7ConnectionIntegrityIT::inTransaction).forEach(w -> w.cannotEnd = true);
                    throw new IllegalStateException("refused");
                }
            }
        });
        assertThatThrownBy(() -> failing.apply(rx.admin, id)).isInstanceOf(RuntimeException.class);
        if (!contained) {
            assertThat(runs(id)).as("control: the refused run is registered").isEqualTo(1);
            return;
        }
        awaitSessionEnd(broken());
        assertThat(runs(id)).isZero();
        assertThat(r.grouping().apply(rx.admin, id).state()).as("the lock ended with its session")
                .isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(runs(id)).isEqualTo(1);
    }

    private static boolean inTransaction(Wrapped w) {
        try {
            return !w.real.isClosed() && !w.real.getAutoCommit();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The server granted the lock, but the answer is lost: nobody is given that session, and the lock ends with it. */
    @Test
    void c7_039_aLockGrantedWithoutAnAnswerIsNotLentAgain() throws Exception {
        UUID id = UUID.randomUUID();
        OperationLocks locks = new OperationLocks(pool);
        loseAnswerOf = "pg_try_advisory_lock";
        assertThatThrownBy(() -> locks.tryLock("test", id)).isInstanceOf(IllegalStateException.class);
        Wrapped uncertain = broken();
        try (Connection a = pool.getConnection(); Connection b = pool.getConnection()) {
            assertThat(List.of(pid(a), pid(b))).as("every connection the pool can lend").doesNotContain(uncertain.pid);
        }
        awaitSessionEnd(uncertain);
        try (OperationLocks.Held held = locks.tryLock("test", id).orElseThrow()) {
            assertThat(new OperationLocks(rx.fx.ds).tryLock("test", id)).as("a real lock").isEmpty();
        }
        Transactions.template(pool).executeWithoutResult(status -> JdbcClient.create(pool).sql("SELECT 1").query().singleValue());
    }

    private static int pid(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
