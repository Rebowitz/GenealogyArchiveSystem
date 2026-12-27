package org.genealogyarchive.migration;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.internal.jdbc.TransactionalExecutionTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GAS-P4-040: the installed Flyway's own transaction code over the connections of a migration run. The pool is the real
 * HikariCP with one connection; the driver is synthetic and, like PostgreSQL's, commits an open transaction when
 * auto-commit is switched on. Its failures carry SQLSTATE HY000, for which HikariCP does not evict. The same with all of
 * Flyway on a real server: {@link MigrationIntegrityIT}.
 */
class MigrationConnectionsTest {

    private final List<Physical> opened = new CopyOnWriteArrayList<>();
    /** Work in effect, by whatever call it was committed. */
    private final List<String> committed = new CopyOnWriteArrayList<>();
    private HikariDataSource pool;
    private MigrationConnections run;

    @BeforeEach
    void setUp() {
        HikariConfig config = new HikariConfig();
        config.setDataSource(fake(DataSource.class, (p, m, args) -> {
            if (!m.getName().equals("getConnection")) {
                return none(m);
            }
            Physical physical = new Physical();
            opened.add(physical);
            return physical.connection;
        }));
        config.setMaximumPoolSize(1);
        config.setConnectionTimeout(1_000);
        pool = new HikariDataSource(config);
        run = new MigrationConnections(pool);
    }

    @AfterEach
    void tearDown() {
        opened.forEach(p -> p.failing.clear());
        run.close();
        pool.close();
    }

    private final class Physical {
        private static final List<String> RECORDED =
                List.of("commit", "rollback", "auto-commit true", "auto-commit false", "abort", "close");
        private final List<String> calls = new CopyOnWriteArrayList<>();
        private final List<String> pending = new CopyOnWriteArrayList<>();
        /** Calls that fail without taking effect. */
        private final List<String> failing = new CopyOnWriteArrayList<>();
        private volatile boolean commitAnswerLost;
        private volatile boolean autoCommit = true;
        private volatile boolean closed;
        private final Connection connection = fake(Connection.class, (p, m, args) -> {
            String name = m.getName().equals("setAutoCommit") ? "auto-commit " + args[0] : m.getName();
            if (RECORDED.contains(name)) {
                calls.add(name);
                if (failing.contains(name)) {
                    throw synthetic();
                }
            }
            return switch (name) {
                case "commit" -> {
                    commitPending();
                    if (commitAnswerLost) {
                        throw synthetic();
                    }
                    yield null;
                }
                case "rollback" -> {
                    pending.clear();
                    yield null;
                }
                case "auto-commit true" -> {
                    commitPending();
                    autoCommit = true;
                    yield null;
                }
                case "auto-commit false" -> {
                    autoCommit = false;
                    yield null;
                }
                case "abort", "close" -> {
                    closed = true;
                    pending.clear();
                    yield null;
                }
                case "isClosed" -> closed;
                case "isValid" -> !closed;
                case "getAutoCommit" -> autoCommit;
                case "getTransactionIsolation" -> Connection.TRANSACTION_READ_COMMITTED;
                case "getMetaData" -> fake(DatabaseMetaData.class, (q, n, a) -> none(n));
                case "createStatement" -> statement(Statement.class);
                case "prepareStatement" -> statement(PreparedStatement.class);
                default -> none(m);
            };
        });

        private void commitPending() {
            committed.addAll(pending);
            pending.clear();
        }

        private <T extends Statement> T statement(Class<T> type) {
            return fake(type, (p, m, args) -> {
                if (m.getName().equals("execute") && args != null) {
                    if (args[0].equals("FAIL")) {
                        throw synthetic();
                    }
                    (autoCommit ? committed : pending).add((String) args[0]);
                    calls.add("work");
                    return true;
                }
                return m.getName().equals("getConnection") ? connection : none(m);
            });
        }
    }

    private static SQLException synthetic() {
        return new SQLException("synthetic", "HY000");
    }

    private static Object none(Method m) {
        return m.getReturnType() == boolean.class ? (Object) false : m.getReturnType() == int.class ? (Object) 0
                : m.getReturnType() == String.class ? "synthetic" : null;
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(MigrationConnectionsTest.class.getClassLoader(), new Class<?>[] {type},
                (p, m, args) -> switch (m.getName()) {
                    case "equals" -> p == args[0];
                    case "hashCode" -> System.identityHashCode(p);
                    default -> handler.invoke(p, m, args);
                }));
    }

    private static Object invoke(Object target, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** A migration as Flyway runs it: its statements in Flyway's transaction, on one connection. */
    private static void migrate(Connection c, String... statements) {
        new TransactionalExecutionTemplate(c, true).execute(() -> {
            try (Statement st = c.createStatement()) {
                for (String statement : statements) {
                    st.execute(statement);
                }
            }
            return null;
        });
    }

    private Physical first() {
        return opened.get(0);
    }

    private static void assertRefused(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("08003"));
    }

    /** Every way back to the first connection is refused, and none of these calls reaches it. */
    private void assertStopped(Connection c, Statement earlier, DatabaseMetaData metaData) throws SQLException {
        assertThat(run.unresolved()).isPresent();
        List<String> effects = List.copyOf(committed);
        List<String> calls = callsByTheRun();
        assertRefused(() -> c.setAutoCommit(true));
        assertRefused(() -> c.setAutoCommit(false));
        assertRefused(c::commit);
        assertRefused(c::rollback);
        assertRefused(c::createStatement);
        assertRefused(c::getAutoCommit);
        assertRefused(() -> c.unwrap(Connection.class));
        assertRefused(() -> earlier.execute("later"));
        assertRefused(() -> earlier.getConnection().setAutoCommit(true));
        assertRefused(() -> metaData.getConnection().commit());
        assertRefused(run::getConnection);
        assertThat(c.isClosed()).isTrue();
        c.close();
        earlier.close();
        run.close();
        assertThat(callsByTheRun()).isEqualTo(calls);
        assertThat(committed).isEqualTo(effects);
    }

    /** The pool closes an evicted connection itself, at a time of its own. */
    private List<String> callsByTheRun() {
        return first().calls.stream().filter(call -> !call.equals("close")).toList();
    }

    /** What Flyway does with an ordinary connection: GAS-P4-040. */
    @Test
    void c8_040_control_flywayItselfCommitsAfterAFailedRollback() throws Exception {
        try (Connection c = pool.getConnection()) {
            first().failing.add("rollback");
            assertThatThrownBy(() -> migrate(c, "work", "FAIL")).hasRootCauseMessage("synthetic");
            assertThat(first().calls).containsExactly("auto-commit false", "work", "rollback", "auto-commit true");
            assertThat(committed).containsExactly("work");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rollback", "rollback abort", "rollback abort close"})
    void c8_040_aFailedRollbackIsNeverTurnedIntoACommit(String failing) throws Exception {
        Connection c = run.getConnection();
        Statement earlier = c.createStatement();
        DatabaseMetaData metaData = c.getMetaData();
        first().failing.addAll(List.of(failing.split(" ")));
        assertThatThrownBy(() -> migrate(c, "work", "FAIL")).hasRootCauseMessage("synthetic");
        assertThat(callsByTheRun()).containsExactly("auto-commit false", "work", "rollback", "abort");
        assertStopped(c, earlier, metaData);
        // The pool goes on with another connection, never with this one.
        try (Connection next = pool.getConnection()) {
            next.setAutoCommit(true);
        }
        assertThat(opened).hasSize(2);
        assertThat(committed).isEmpty();
    }

    /** A pool that cannot evict: the connection stays checked out, and nothing more is called on it. */
    @Test
    void c8_040_withoutEvictionTheConnectionIsQuarantined() throws Exception {
        run = new MigrationConnections(fake(DataSource.class, (p, m, args) -> {
            Object result = invoke(pool, m, args);
            return result instanceof Connection c ? fake(Connection.class, (q, n, a) -> invoke(c, n, a)) : result;
        }));
        Connection c = run.getConnection();
        first().failing.addAll(List.of("rollback", "abort"));
        assertThatThrownBy(() -> migrate(c, "work", "FAIL")).hasRootCauseMessage("synthetic");
        c.close();
        run.close();
        assertThat(first().calls).containsExactly("auto-commit false", "work", "rollback", "abort");
        assertThatThrownBy(pool::getConnection).as("still checked out").isInstanceOf(SQLException.class);
        assertThat(committed).isEmpty();
    }

    /** Whether the COMMIT took effect or not, the run knows only that it does not know. */
    @ParameterizedTest
    @CsvSource({"true,false", "true,true", "false,false", "false,true"})
    void c8_040_aFailedCommitStaysUnresolved(boolean tookEffect, boolean abortFails) throws Exception {
        Connection c = run.getConnection();
        Statement earlier = c.createStatement();
        DatabaseMetaData metaData = c.getMetaData();
        first().commitAnswerLost = tookEffect;
        if (!tookEffect) {
            first().failing.add("commit");
        }
        if (abortFails) {
            first().failing.add("abort");
        }
        assertThatThrownBy(() -> migrate(c, "work")).hasRootCauseMessage("synthetic");
        assertThat(callsByTheRun()).containsExactly("auto-commit false", "work", "commit", "abort");
        assertStopped(c, earlier, metaData);
        assertThat(committed).isEqualTo(tookEffect ? List.of("work") : List.of());
    }

    /** Flyway only logs that auto-commit could not be restored and reports success; the run stops all the same. */
    @Test
    void c8_040_aFailureThatFlywayOnlyLogsStopsTheRun() throws Exception {
        Connection c = run.getConnection();
        Statement earlier = c.createStatement();
        DatabaseMetaData metaData = c.getMetaData();
        first().failing.add("auto-commit true");
        migrate(c, "work");
        assertThat(committed).containsExactly("work");
        assertStopped(c, earlier, metaData);
    }

    @Test
    void c8_040_healthyMigrationsKeepTheirConnection() throws Exception {
        Connection c = run.getConnection();
        migrate(c, "one");
        migrate(c, "two");
        assertThat(c.createStatement().getConnection()).isSameAs(c);
        assertThat(c.getMetaData().getConnection()).isSameAs(c);
        c.close();
        assertThat(run.unresolved()).isEmpty();
        assertRefused(c::createStatement);
        run.close();
        run = new MigrationConnections(pool);
        run.getConnection().close();
        assertThat(opened).as("the same connection again").hasSize(1);
        assertThat(first().calls).doesNotContain("abort", "close");
        assertThat(committed).containsExactly("one", "two");
    }

    /** A confirmed rollback leaves nothing unresolved. The session may still hold Flyway's lock, so it is ended. */
    @Test
    void c8_040_aCleanRollbackIsAnOrdinaryFailure() throws Exception {
        Connection c = run.getConnection();
        assertThatThrownBy(() -> migrate(c, "work", "FAIL")).hasRootCauseMessage("synthetic");
        assertThat(run.unresolved()).isEmpty();
        assertThat(c.getAutoCommit()).as("still usable, so that Flyway can release its lock").isTrue();
        c.close();
        assertThat(first().closed).isTrue();
        assertThat(committed).isEmpty();
        migrate(run.getConnection(), "work");
        assertThat(opened).hasSize(2);
        assertThat(committed).containsExactly("work");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c8_040_closingNeverCommitsAnOpenTransaction(boolean rollbackFails) throws Exception {
        Connection c = run.getConnection();
        c.setAutoCommit(false);
        c.createStatement().execute("work");
        if (rollbackFails) {
            first().failing.addAll(List.of("rollback", "abort"));
            assertThatThrownBy(c::close).isInstanceOf(SQLException.class);
        } else {
            c.close();
        }
        assertThat(run.unresolved().isPresent()).isEqualTo(rollbackFails);
        assertThat(first().calls).startsWith("auto-commit false", "work", "rollback");
        assertThat(committed).isEmpty();
    }

    /** Without any earlier failure: switching auto-commit on is not a way to commit. */
    @Test
    void c8_040_restoringAutoCommitNeverCommitsAnOpenTransaction() throws Exception {
        Connection c = run.getConnection();
        c.setAutoCommit(false);
        c.createStatement().execute("work");
        c.setAutoCommit(true);
        assertThat(first().calls).containsExactly("auto-commit false", "work", "rollback", "auto-commit true");
        assertThat(committed).isEmpty();
        assertThat(run.unresolved()).isEmpty();
    }

    /** Flyway may give up without closing: the end of the run ends what is left. */
    @Test
    void c8_040_theEndOfTheRunEndsItsConnections() throws Exception {
        Connection c = run.getConnection();
        c.setAutoCommit(false);
        c.createStatement().execute("work");
        run.close();
        assertThat(first().calls).contains("abort");
        assertThat(first().closed).isTrue();
        assertThat(committed).isEmpty();
        assertRefused(c::commit);
    }
}
