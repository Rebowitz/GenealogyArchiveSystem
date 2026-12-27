package org.genealogyarchive.migration;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.migration.SchemaMigrator.MigrationUnresolvedException;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C8 (GAS-P4-037, GAS-P4-040): complete Flyway runs on real PostgreSQL, its real driver and HikariCP.
 * Between the pool and the driver, a wrapper refuses single calls without sending them, or loses the answer of a COMMIT
 * that was sent. No server, network or process failure is provoked.
 *
 * <p>{@link Migrator} selects the product or a control. The test migration creates two tables after the product corpus.
 */
class MigrationIntegrityIT {

    private static final String TWO_TABLES = "classpath:db/test-migrations/two-tables";
    private static final String HISTORY_INSERT = "INSERT INTO \"gas\".\"flyway_schema_history\"";

    enum Migrator {
        /** Flyway as the product configured it before C8. */
        BEFORE_C8,
        /** That, with only the single connection of D-2 added. */
        SINGLE_CONNECTION_ONLY,
        PRODUCT
    }

    private TestDatabase db;
    private HikariDataSource plain;
    private HikariDataSource pool;
    private JdbcClient sql;
    private final List<Wrapped> opened = new CopyOnWriteArrayList<>();
    /** The next statement containing this is refused, and then the calls in {@link #thenRefuse} on every connection. */
    private volatile String refuse;
    private volatile List<String> thenRefuse = List.of();
    /** The commit of the connection that executes a statement containing this fails, and then {@link #thenRefuse}. */
    private volatile String failCommitOf;
    private volatile boolean commitIsSent;
    private volatile Runnable beforeSecondTable = () -> { };

    @BeforeEach
    void setUp() {
        db = TestDatabase.createFresh();
        plain = DataSources.create(db.settings(), "test", 2);
        sql = JdbcClient.create(plain);
        HikariConfig config = new HikariConfig();
        config.setDataSource(proxy(DataSource.class, (p, m, args) -> {
            if (!m.getName().equals("getConnection")) {
                return m.getReturnType() == int.class ? 0 : null;
            }
            Wrapped w = new Wrapped(db.connect());
            opened.add(w);
            return w.connection;
        }));
        config.setMaximumPoolSize(3);
        config.setSchema(DataSources.APPLICATION_SCHEMA);
        pool = new HikariDataSource(config);
    }

    @AfterEach
    void tearDown() {
        opened.forEach(w -> w.refused = List.of());
        pool.close();
        plain.close();
        db.close();
    }

    private final class Wrapped {
        private final Connection real;
        private final int pid;
        private final List<String> calls = new CopyOnWriteArrayList<>();
        private volatile List<String> refused = List.of();
        private volatile boolean commitFails;
        private final Connection connection;

        private Wrapped(Connection real) throws SQLException {
            this.real = real;
            this.pid = pid(real);
            connection = proxy(Connection.class, (p, m, args) -> {
                String name = m.getName();
                calls.add(name.equals("setAutoCommit") ? name + " " + args[0] : name);
                if (refused.contains(name)) {
                    throw synthetic();
                }
                if (name.equals("commit") && commitFails) {
                    commitFails = false;
                    if (commitIsSent) {
                        real.commit();
                    }
                    refused = thenRefuse;
                    throw synthetic();
                }
                if (name.equals("prepareStatement")) {
                    before((String) args[0]);
                }
                Object result = call(real, m, args);
                return result instanceof Statement st && !(st instanceof PreparedStatement && name.equals("prepareStatement"))
                        ? proxy(Statement.class, (q, n, a) -> {
                            if (n.getName().startsWith("execute") && a != null) {
                                before((String) a[0]);
                            }
                            return call(st, n, a);
                        }) : result;
            });
        }

        private void before(String text) throws SQLException {
            if (text.contains("c8_second")) {
                beforeSecondTable.run();
            }
            if (refuse != null && text.contains(refuse)) {
                refuse = null;
                opened.forEach(w -> w.refused = thenRefuse);
                throw synthetic();
            }
            if (failCommitOf != null && text.contains(failCommitOf)) {
                failCommitOf = null;
                commitFails = true;
            }
        }
    }

    private static SQLException synthetic() {
        return new SQLException("synthetic", "HY000");
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(MigrationIntegrityIT.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object call(Object target, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static int pid(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static SchemaMigrator product(DataSource ds) {
        return new SchemaMigrator(ds, SchemaMigrator.DEFAULT_LOCATION, TWO_TABLES);
    }

    private void migrate(Migrator migrator) {
        if (migrator == Migrator.PRODUCT) {
            product(pool).migrate();
            return;
        }
        var configuration = Flyway.configure()
                .dataSource(pool).schemas(DataSources.APPLICATION_SCHEMA).defaultSchema(DataSources.APPLICATION_SCHEMA)
                .createSchemas(true).table(SchemaMigrator.HISTORY_TABLE).locations(SchemaMigrator.DEFAULT_LOCATION, TWO_TABLES)
                .failOnMissingLocations(true).validateMigrationNaming(true).validateOnMigrate(true)
                .ignoreMigrationPatterns(new String[0]).outOfOrder(false).baselineOnMigrate(false).cleanDisabled(true);
        if (migrator == Migrator.SINGLE_CONNECTION_ONLY) {
            configuration = configuration.configuration(Map.of("flyway.postgresql.transactional.lock", "false"));
        }
        configuration.load().migrate();
    }

    private boolean table(String name) {
        return sql.sql("SELECT to_regclass(:t) IS NOT NULL").param("t", "gas." + name).query(Boolean.class).single();
    }

    private boolean recorded() {
        return sql.sql("SELECT EXISTS (SELECT 1 FROM gas.flyway_schema_history WHERE version = '9200')").query(Boolean.class).single();
    }

    private void assertNothingOfTheMigration() {
        assertThat(List.of(table("c8_first"), table("c8_second"), recorded())).containsOnly(false);
    }

    /** Catalog entries written by the transaction that wrote this version's history row. */
    private long effectsInTheTransactionOf(String version) {
        return sql.sql("""
                WITH h AS (SELECT xmin::text AS x FROM gas.flyway_schema_history WHERE version = :v)
                SELECT count(*) FROM h JOIN (SELECT xmin::text AS x FROM pg_depend UNION ALL SELECT xmin::text FROM pg_attribute
                    UNION ALL SELECT xmin::text FROM pg_constraint UNION ALL SELECT xmin::text FROM pg_proc) e ON e.x = h.x
                """).param("v", version).query(Long.class).single();
    }

    /** The connection the product gave up. */
    private Wrapped stopped() {
        return opened.stream().filter(w -> w.calls.contains("abort")).findFirst().orElseThrow();
    }

    private boolean alive(Wrapped w) {
        return sql.sql("SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE pid = :pid)").param("pid", w.pid)
                .query(Boolean.class).single();
    }

    private void awaitSessionEnd(Wrapped w) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (alive(w)) {
            assertThat(System.nanoTime()).as("backend " + w.pid + " ended").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private List<Integer> advisoryLockHolders() {
        return sql.sql("SELECT pid FROM pg_locks WHERE locktype = 'advisory' AND granted AND database ="
                + " (SELECT oid FROM pg_database WHERE datname = current_database())").query(Integer.class).list();
    }

    // ---- GAS-P4-037: the migration and its history row -------------------------------------------------------------

    @Test
    void c8_037_everyProductMigrationIsRecordedInItsOwnTransaction() {
        List<String> versions = new SchemaMigrator(plain).status().pendingVersions();
        assertThat(versions).hasSizeGreaterThanOrEqualTo(25);
        for (String version : versions) {
            assertThat(SchemaMigrator.upTo(plain, version).migrate().migrationsApplied()).as(version).isEqualTo(1);
            assertThat(effectsInTheTransactionOf(version)).as(version).isPositive();
        }
        SchemaMigrator migrator = new SchemaMigrator(plain);
        assertThat(migrator.status().state()).isEqualTo(SchemaStatus.State.CURRENT);
        assertThat(new PostMigrationValidator(plain, migrator).validate()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Migrator.class)
    void c8_037_theHistoryRowSharesTheTransactionOnlyOnASingleConnection(Migrator migrator) {
        migrate(migrator);
        assertThat(table("c8_second")).isTrue();
        assertThat(effectsInTheTransactionOf("9200") > 0).isEqualTo(migrator != Migrator.BEFORE_C8);
    }

    /** The commit that carries the history row does not reach the server. */
    @ParameterizedTest
    @EnumSource(Migrator.class)
    void c8_037_noMigrationRemainsWithoutItsHistoryRow(Migrator migrator) throws Exception {
        new SchemaMigrator(plain).migrate();
        failCommitOf = HISTORY_INSERT;
        assertThatThrownBy(() -> migrate(migrator)).isInstanceOf(RuntimeException.class);
        if (migrator == Migrator.PRODUCT) {
            awaitSessionEnd(stopped());
        }
        assertThat(recorded()).isFalse();
        assertThat(table("c8_first")).as("applied, but not recorded").isEqualTo(migrator == Migrator.BEFORE_C8);
        assertThat(table("c8_second")).isEqualTo(migrator == Migrator.BEFORE_C8);
    }

    /** The server refuses the history row: a confirmed rollback, after which the same migrator may be used again. */
    @Test
    void c8_037_aFailedMigrationIsRolledBackCompletelyAndCanBeRepeated() {
        new SchemaMigrator(plain).migrate();
        sql.sql("ALTER TABLE gas.flyway_schema_history ADD CONSTRAINT test_no_9200 CHECK (version <> '9200')").update();
        SchemaMigrator migrator = product(pool);
        assertThatThrownBy(migrator::migrate).isInstanceOf(FlywayException.class);
        assertNothingOfTheMigration();
        assertThat(migrator.status().state()).isEqualTo(SchemaStatus.State.BEHIND);
        sql.sql("ALTER TABLE gas.flyway_schema_history DROP CONSTRAINT test_no_9200").update();
        assertThat(migrator.migrate().migrationsApplied()).isEqualTo(1);
        assertThat(migrator.status().state()).isEqualTo(SchemaStatus.State.CURRENT);
    }

    /** While one run is inside its migration, its session holds the lock and another run waits; then nothing is left to do. */
    @Test
    void c8_037_concurrentMigrationsAreSerialized() throws Exception {
        new SchemaMigrator(plain).migrate();
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch proceed = new CountDownLatch(1);
        beforeSecondTable = () -> {
            inside.countDown();
            try {
                assertThat(proceed.await(60, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
        try (HikariDataSource other = DataSources.create(db.settings(), "other", 2)) {
            CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> product(pool).migrate().migrationsApplied());
            CompletableFuture<Integer> second;
            try {
                assertThat(inside.await(60, TimeUnit.SECONDS)).isTrue();
                assertThat(advisoryLockHolders()).hasSize(1).allMatch(pid -> opened.stream().anyMatch(w -> w.pid == pid));
                second = CompletableFuture.supplyAsync(() -> product(other).migrate().migrationsApplied());
                Thread.sleep(2_500);
                assertThat(second).as("waits for the first").isNotDone();
            } finally {
                proceed.countDown();
            }
            assertThat(first.get(60, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(second.get(60, TimeUnit.SECONDS)).isZero();
        }
        assertThat(sql.sql("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9200'").query(Long.class).single())
                .isEqualTo(1);
        assertThat(advisoryLockHolders()).as("released").isEmpty();
    }

    // ---- GAS-P4-040: a migration that can be neither committed nor rolled back ---------------------------------------

    /** The migration fails on the client's side with work pending, and its rollback and termination fail. */
    @ParameterizedTest
    @CsvSource({"BEFORE_C8,second table", "BEFORE_C8,history row", "SINGLE_CONNECTION_ONLY,second table",
            "SINGLE_CONNECTION_ONLY,history row", "PRODUCT,second table", "PRODUCT,history row"})
    void c8_040_aFailedMigrationIsNotCommittedAfterAFailedRollback(Migrator migrator, String at) throws Exception {
        new SchemaMigrator(plain).migrate();
        refuse = at.equals("history row") ? HISTORY_INSERT : "c8_second";
        thenRefuse = List.of("rollback", "abort");
        if (migrator != Migrator.PRODUCT) {
            assertThatThrownBy(() -> migrate(migrator)).isInstanceOf(RuntimeException.class);
            assertThat(table("c8_first")).as("control: restoring auto-commit committed the failed migration").isTrue();
            assertThat(table("c8_second")).isEqualTo(at.equals("history row"));
            assertThat(recorded()).isFalse();
            return;
        }
        SchemaMigrator failing = product(pool);
        assertThatThrownBy(failing::migrate).isInstanceOf(MigrationUnresolvedException.class)
                .satisfies(e -> assertThat(e.getSuppressed()).as("what Flyway reported").isNotEmpty());
        Wrapped stopped = stopped();
        assertThat(stopped.calls.subList(stopped.calls.lastIndexOf("rollback"), stopped.calls.size()))
                .doesNotContain("setAutoCommit true", "commit", "createStatement", "prepareStatement");
        awaitSessionEnd(stopped);
        assertNothingOfTheMigration();
        assertThatThrownBy(failing::migrate).as("no repetition").isInstanceOf(MigrationUnresolvedException.class);
        assertNothingOfTheMigration();
        assertThat(product(plain).migrate().migrationsApplied()).as("a new, deliberate run").isEqualTo(1);
        assertThat(effectsInTheTransactionOf("9200")).isPositive();
    }

    /** Nothing can end the session: it keeps its uncommitted work and Flyway's lock, and is not lent again. */
    @Test
    void c8_040_aSessionThatCannotBeEndedStaysIsolated() throws Exception {
        new SchemaMigrator(plain).migrate();
        refuse = HISTORY_INSERT;
        thenRefuse = List.of("rollback", "abort", "close");
        assertThatThrownBy(product(pool)::migrate).isInstanceOf(MigrationUnresolvedException.class);
        Wrapped stopped = stopped();
        assertThat(alive(stopped)).isTrue();
        assertThat(advisoryLockHolders()).as("excludes every other migration").containsExactly(stopped.pid);
        assertNothingOfTheMigration();
        try (Connection a = pool.getConnection(); Connection b = pool.getConnection()) {
            assertThat(List.of(pid(a), pid(b))).doesNotContain(stopped.pid);
        }
        stopped.real.close();
        awaitSessionEnd(stopped);
        assertNothingOfTheMigration();
        assertThat(product(plain).migrate().migrationsApplied()).isEqualTo(1);
    }

    /** The run reports the same whether the COMMIT took effect or not; only the history tells, and it is complete. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c8_040_anUnansweredCommitStaysUnresolvedAndIsNotRepeated(boolean sent) throws Exception {
        new SchemaMigrator(plain).migrate();
        failCommitOf = HISTORY_INSERT;
        commitIsSent = sent;
        thenRefuse = List.of("rollback", "abort");
        SchemaMigrator failing = product(pool);
        assertThatThrownBy(failing::migrate).isInstanceOf(MigrationUnresolvedException.class)
                .hasMessageContaining("not established");
        Wrapped stopped = stopped();
        assertThat(stopped.calls.subList(stopped.calls.lastIndexOf("commit") + 1, stopped.calls.size()))
                .doesNotContain("rollback", "setAutoCommit true", "createStatement", "prepareStatement");
        assertThatThrownBy(failing::migrate).isInstanceOf(MigrationUnresolvedException.class);
        awaitSessionEnd(stopped);
        assertThat(List.of(table("c8_first"), table("c8_second"), recorded())).containsOnly(sent);
        SchemaMigrator next = product(plain);
        assertThat(next.status().state()).isEqualTo(sent ? SchemaStatus.State.CURRENT : SchemaStatus.State.BEHIND);
        assertThat(next.migrate().migrationsApplied()).isEqualTo(sent ? 0 : 1);
    }
}
