package gateb.db;

import gateb.evidence.EvidenceWriter;
import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * TEST-ONLY scratch environment for Gate B runners (plan §4.4). Creates, on the harness's loopback scratch cluster:
 * <ul>
 *   <li>a new database {@code gateb_scratch_<random>};</li>
 *   <li>the roles of {@code gateb/sql/harness/gateb_roles_candidate.sql} (administrative, runtime, observer), executed
 *       as written, plus a second installation's runtime role (V-R point 5 reach), all with per-run random
 *       passwords that are registered as evidence secrets and never written;</li>
 *   <li>the schema, produced by the authentic Flyway chain plus the test-only location ({@link GatebFlyway}), run by
 *       the <b>administrative role</b>, never hand-built;</li>
 *   <li>the runtime grants of {@code gateb_roles_after_migration.sql}, run by the administrative role, and the barrier
 *       seam of {@code gateb_barrier.sql}, installed by the harness superuser (setup only).</li>
 * </ul>
 * The harness superuser (environment {@code GAS_TEST_DB_URL/USER/PASSWORD}) is used only for setup and teardown, and
 * is never the role under test. Every connection records its effective identity (plan §4.5 [GB-N2]). Refuses any
 * non-loopback server. {@link #close} terminates the scratch database's backends and drops it and the roles.
 */
public final class ScratchWorld implements AutoCloseable {

    public record Role(String name, String password) {
        @Override
        public String toString() {
            return name;
        }
    }

    private final URI base;
    private final String superUser;
    private final String superPassword;
    private final String database;
    private final Role admin;
    private final Role runtime;
    private final Role observer;
    private final Role runtime2;
    private final EvidenceWriter evidence;
    private final GatebFlyway.Seed seed;
    private final List<String> createdRoles = new ArrayList<>();
    private final Path repositoryRoot;

    private ScratchWorld(Path repositoryRoot, EvidenceWriter evidence) {
        this.repositoryRoot = repositoryRoot;
        String url = env("GAS_TEST_DB_URL");
        this.base = URI.create(url.substring("jdbc:".length()));
        if (!("127.0.0.1".equals(base.getHost()) || "localhost".equals(base.getHost()) || "::1".equals(base.getHost()))) {
            throw new IllegalArgumentException("refused: Gate B scratch worlds run only against a loopback server");
        }
        this.superUser = env("GAS_TEST_DB_USER");
        this.superPassword = env("GAS_TEST_DB_PASSWORD");
        this.evidence = evidence;
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        this.database = "gateb_scratch_" + suffix;
        this.admin = new Role("gateb_adm_" + suffix, secret());
        this.runtime = new Role("gateb_rt_" + suffix, secret());
        this.observer = new Role("gateb_obs_" + suffix, secret());
        this.runtime2 = new Role("gateb_rt2_" + suffix, secret());
        for (Role r : List.of(admin, runtime, observer, runtime2)) {
            evidence.registerSecret(r.password());
        }
        evidence.registerSecret(superPassword);
        this.seed = new GatebFlyway.Seed(UUID.randomUUID(), "gateb-host-" + suffix, UUID.randomUUID(), UUID.randomUUID(),
                "TEST-ONLY scratch seed; statements recorded in the run evidence");
    }

    /** Creates the database, roles and schema (migrated by the administrative role) and opens admission. */
    public static ScratchWorld create(Path repositoryRoot, EvidenceWriter evidence) throws SQLException, IOException {
        ScratchWorld w = new ScratchWorld(repositoryRoot, evidence);
        try {
            w.build(null);
        } catch (SQLException | IOException | RuntimeException e) {
            w.close();
            throw e;
        }
        return w;
    }

    /**
     * Proof 1 (h) and (o) SEED: a PRISTINE scratch database (contract §7.5 B-1): roles created, the accepted chain
     * migrated only to {@code throughVersion} by the administrative role, no Architecture C control migration, no
     * {@code installation_state}, no archive row. The barrier seams are installed; no runtime grants yet.
     */
    public static ScratchWorld createPristine(Path repositoryRoot, EvidenceWriter evidence, String throughVersion)
            throws SQLException, IOException {
        ScratchWorld w = new ScratchWorld(repositoryRoot, evidence);
        try {
            w.build(throughVersion);
        } catch (SQLException | IOException | RuntimeException e) {
            w.close();
            throw e;
        }
        return w;
    }

    private void build(String pristineThrough) throws SQLException, IOException {
        Path harness = repositoryRoot.resolve("gateb/sql/harness");
        try (Connection c = superConnection("postgres"); Statement s = c.createStatement()) {
            s.execute("CREATE DATABASE " + SqlScript.quoteIdent(database));
            List<String> roles = SqlScript.statements(Files.readString(harness.resolve("gateb_roles_candidate.sql"),
                    StandardCharsets.UTF_8), Map.of("db", database, "runtime", runtime.name(), "admin", admin.name(),
                    "observer", observer.name()));
            for (String sql : roles) {
                s.execute(sql);
                if (sql.startsWith("CREATE ROLE ")) {
                    createdRoles.add(sql.split("\\s+")[2].replace("\"", ""));
                }
            }
            // Second installation's runtime role on the same cluster (plan §4.4), with the same candidate attributes.
            s.execute("CREATE ROLE " + SqlScript.quoteIdent(runtime2.name())
                    + " LOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS");
            createdRoles.add(runtime2.name());
            for (Role r : List.of(admin, runtime, observer, runtime2)) {
                s.execute("ALTER ROLE " + SqlScript.quoteIdent(r.name()) + " PASSWORD '" + r.password() + "'");
            }
            s.execute("GRANT CONNECT ON DATABASE " + SqlScript.quoteIdent(database) + " TO " + SqlScript.quoteIdent(runtime2.name()));
        }
        evidence.event("scratch-world", Map.of("database", database, "admin", admin.name(), "runtime", runtime.name(),
                "observer", observer.name(), "runtime2", runtime2.name(), "candidate", "gateb/sql/harness/gateb_roles_candidate.sql"));
        var migrated = GatebFlyway.migrate(dataSource(admin), repositoryRoot, seed, pristineThrough);
        evidence.event("migrated", Map.of("by", admin.name(), "executed", migrated.migrationsExecuted,
                "target", String.valueOf(migrated.targetSchemaVersion), "pristine", pristineThrough != null));
        if (pristineThrough != null) {
            try (Connection c = superConnection(database); Statement s = c.createStatement()) {
                for (String file : List.of("gateb_barrier.sql", "gateb_commit_barrier.sql")) {
                    for (String sql : SqlScript.statements(Files.readString(harness.resolve(file), StandardCharsets.UTF_8), Map.of())) {
                        s.execute(sql);
                    }
                }
            }
            return;
        }
        try (Connection c = connect(admin); Statement s = c.createStatement()) {
            for (String sql : SqlScript.statements(Files.readString(harness.resolve("gateb_roles_after_migration.sql"),
                    StandardCharsets.UTF_8), Map.of("schema", "gas", "runtime", runtime.name(), "observer", observer.name()))) {
                s.execute(sql);
            }
        }
        try (Connection c = superConnection(database); Statement s = c.createStatement()) {
            for (String file : List.of("gateb_barrier.sql", "gateb_barrier_hooks.sql", "gateb_commit_barrier.sql")) {
                for (String sql : SqlScript.statements(Files.readString(harness.resolve(file), StandardCharsets.UTF_8), Map.of())) {
                    s.execute(sql);
                }
            }
        }
    }

    public String database() {
        return database;
    }

    /** Harness seam: arms the server-side barrier hook for one subject (application_name), operation and kind. */
    public void arm(String app, UUID op, String kind, String barrier) throws SQLException {
        try (Connection c = superConnection(database);
             var p = c.prepareStatement("INSERT INTO gateb_harness.armed (app, op, kind, barrier) VALUES (?, ?, ?, ?)")) {
            p.setString(1, app);
            p.setObject(2, op);
            p.setString(3, kind);
            p.setString(4, barrier);
            p.executeUpdate();
        }
        try {
            evidence.event("barrier-armed", Map.of("app", app, "op", op.toString(), "kind", kind, "barrier", barrier));
        } catch (IOException e) {
            throw new SQLException(e);
        }
    }

    /**
     * Installs the COMMIT-time barrier (gateb_commit_barrier.sql) on {@code gas.<table>}; {@code matchColumn} names the
     * column whose value an arming matches (or null: any row).
     */
    public void installCommitBarrier(String table, String matchColumn) throws SQLException {
        try (Connection c = superConnection(database); Statement s = c.createStatement()) {
            s.execute("CREATE CONSTRAINT TRIGGER " + SqlScript.quoteIdent("gateb_commit_hook_" + table) + " AFTER INSERT OR UPDATE ON gas."
                    + SqlScript.quoteIdent(table) + " DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION gateb_harness.commit_hook("
                    + (matchColumn == null ? "" : "'" + matchColumn.replace("'", "") + "'") + ")");
        }
    }

    /** Installs gateb_prelock_hooks.sql (pre-acquisition barrier and per-operation acquisition instrumentation). */
    public void installPrelockHooks() throws SQLException, IOException {
        try (Connection c = superConnection(database); Statement s = c.createStatement()) {
            for (String sql : SqlScript.statements(Files.readString(repositoryRoot.resolve("gateb/sql/harness/gateb_prelock_hooks.sql"),
                    StandardCharsets.UTF_8), Map.of())) {
                s.execute(sql);
            }
        }
    }

    /** Arms the pre-acquisition barrier once for (application_name, operation). */
    public void armPrelock(String app, UUID op, String barrier) throws SQLException {
        armPrelock(app, op, barrier, null);
    }

    /** As above, firing only for a statement whose text matches {@code queryLike} (SQL LIKE), e.g. an EDT's O check. */
    public void armPrelock(String app, UUID op, String barrier, String queryLike) throws SQLException {
        try (Connection c = superConnection(database);
             var p = c.prepareStatement("INSERT INTO gateb_harness.prelock_armed (app, op, barrier, query_like) VALUES (?, ?, ?, ?)")) {
            p.setString(1, app);
            p.setObject(2, op);
            p.setString(3, barrier);
            p.setString(4, queryLike);
            p.executeUpdate();
        }
        try {
            evidence.event("prelock-armed", Map.of("app", app, "op", op.toString(), "barrier", barrier,
                    "queryLike", String.valueOf(queryLike)));
        } catch (IOException e) {
            throw new SQLException(e);
        }
    }

    /** Turns the per-operation acquisition instrumentation on for an application name. */
    public void instrument(String app) throws SQLException {
        try (Connection c = superConnection(database);
             var p = c.prepareStatement("INSERT INTO gateb_harness.instrumented (app) VALUES (?) ON CONFLICT DO NOTHING")) {
            p.setString(1, app);
            p.executeUpdate();
        }
    }

    /**
     * Plan §5.8 evidence rule (b)/(a): the operations whose acquisition the instrumentation has recorded for backend
     * {@code pid} so far (its granted shared advisory locks on gateb_acq_key), among {@code candidates}.
     */
    public List<UUID> acquiredBy(int pid, List<UUID> candidates) throws SQLException {
        List<UUID> out = new ArrayList<>();
        try (Connection c = superConnection(database); var p = c.prepareStatement("""
                SELECT count(*) FROM pg_locks l WHERE l.pid = ? AND l.locktype = 'advisory' AND l.granted AND l.mode = 'ShareLock'
                   AND l.classid = ((gateb_harness.gateb_acq_key(?) >> 32) & 4294967295)::oid
                   AND l.objid = (gateb_harness.gateb_acq_key(?) & 4294967295)::oid""")) {
            for (UUID op : candidates) {
                p.setInt(1, pid);
                p.setObject(2, op);
                p.setObject(3, op);
                try (ResultSet rs = p.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        out.add(op);
                    }
                }
            }
        }
        return out;
    }

    /** The after-the-fact firing records of both barrier hooks (visible once the firing transaction committed). */
    public List<String> firings() throws SQLException {
        List<String> out = new ArrayList<>();
        for (String q : List.of(
                "SELECT 'row ' || kind || ' op=' || op || ' barrier=' || barrier || ' pid=' || pid FROM gateb_harness.fired ORDER BY fired_at",
                "SELECT 'prelock op=' || op || ' barrier=' || barrier || ' pid=' || pid || ' query=' || coalesce(query, '') "
                        + "FROM gateb_harness.prelock_fired ORDER BY fired_at")) {
            try (Connection c = superConnection(database); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(q)) {
                while (rs.next()) {
                    out.add(rs.getString(1));
                }
            } catch (SQLException e) {
                if (!"42P01".equals(e.getSQLState())) {
                    throw e;
                }
            }
        }
        return out;
    }

    /** Arms the COMMIT-time barrier once for (table, match). */
    public void armCommit(String table, String match, String barrier) throws SQLException {
        try (Connection c = superConnection(database);
             var p = c.prepareStatement("INSERT INTO gateb_harness.commit_armed (tbl, match, barrier) VALUES (?, ?, ?)")) {
            p.setString(1, table);
            p.setString(2, match);
            p.setString(3, barrier);
            p.executeUpdate();
        }
        try {
            evidence.event("commit-barrier-armed", Map.of("table", table, "match", match, "barrier", barrier));
        } catch (IOException e) {
            throw new SQLException(e);
        }
    }

    public void disarmCommits() throws SQLException {
        try (Connection c = superConnection(database); Statement s = c.createStatement()) {
            s.execute("DELETE FROM gateb_harness.commit_armed");
        }
    }

    /**
     * Plan §5.8 evidence rule (a), live, for any application: {pid, backend_start, application_name, usename} of each
     * backend whose not-granted advisory lock is on exactly {@code gateb_barrier_key(barrier)}.
     */
    public List<String[]> backendsAtBarrier(String barrier) throws SQLException {
        List<String[]> out = new ArrayList<>();
        try (Connection c = superConnection(database); var p = c.prepareStatement("""
                SELECT a.pid, a.backend_start::text, a.application_name, a.usename FROM pg_stat_activity a JOIN pg_locks l ON l.pid = a.pid
                 WHERE l.locktype = 'advisory' AND NOT l.granted
                   AND l.classid = ((gateb_harness.gateb_barrier_key(?) >> 32) & 4294967295)::oid
                   AND l.objid = (gateb_harness.gateb_barrier_key(?) & 4294967295)::oid""")) {
            p.setString(1, barrier);
            p.setString(2, barrier);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.add(new String[] {rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)});
                }
            }
        }
        return out;
    }

    /** Holds the named barrier closed (exclusive advisory lock on a harness connection) until the returned connection closes. */
    public Connection holdBarrier(String barrier) throws SQLException {
        Connection c = superConnection(database);
        try (Statement s = c.createStatement()) {
            s.execute("SELECT pg_advisory_lock(gateb_harness.gateb_barrier_key('" + barrier.replace("'", "") + "'))");
        }
        return c;
    }

    /** Backends of {@code app} waiting at a barrier (the hook placement is exact: armed per app, operation and kind). */
    public List<Integer> waitingAtBarrier(String app) throws SQLException {
        return waitingAtBarrier(app, null);
    }

    /**
     * Plan §5.8 evidence rule (a), live: backends of {@code app} whose not-granted advisory lock is on exactly
     * {@code gateb_barrier_key(barrier)} (any barrier when null), with pid and backend_start.
     */
    public List<Integer> waitingAtBarrier(String app, String barrier) throws SQLException {
        List<Integer> out = new ArrayList<>();
        try (Connection c = superConnection(database); var p = c.prepareStatement("""
                SELECT a.pid FROM pg_stat_activity a JOIN pg_locks l ON l.pid = a.pid
                 WHERE a.application_name = ? AND l.locktype = 'advisory' AND NOT l.granted
                   AND (?::text IS NULL OR (l.classid = ((gateb_harness.gateb_barrier_key(?) >> 32) & 4294967295)::oid
                        AND l.objid = (gateb_harness.gateb_barrier_key(?) & 4294967295)::oid))""")) {
            p.setString(1, app);
            p.setString(2, barrier);
            p.setString(3, barrier);
            p.setString(4, barrier);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getInt(1));
                }
            }
        }
        return out;
    }

    public Role admin() {
        return admin;
    }

    public Role runtime() {
        return runtime;
    }

    public Role observer() {
        return observer;
    }

    public Role runtime2() {
        return runtime2;
    }

    public GatebFlyway.Seed seed() {
        return seed;
    }

    public String jdbcUrl(String db) {
        return "jdbc:postgresql://" + base.getHost() + ":" + base.getPort() + "/" + db;
    }

    public DataSource dataSource(Role role) {
        return dataSource(role, database);
    }

    public DataSource dataSource(Role role, String db) {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setServerNames(new String[] {base.getHost()});
        ds.setPortNumbers(new int[] {base.getPort()});
        ds.setDatabaseName(db);
        ds.setUser(role.name());
        ds.setPassword(role.password());
        ds.setApplicationName("gateb-" + role.name());
        return ds;
    }

    /** A connection as {@code role} to the scratch database; its effective identity is recorded. */
    public Connection connect(Role role) throws SQLException {
        return connect(role, database, "subject");
    }

    public Connection connect(Role role, String db, String actor) throws SQLException {
        Connection c = dataSource(role, db).getConnection();
        record(c, actor);
        return c;
    }

    /** The independent observer, on the {@code postgres} database (plan §4.5 placement). */
    public Connection observerOnPostgres() throws SQLException {
        return connect(observer, "postgres", "observer");
    }

    /** Harness setup only (plan §4.4). */
    public Connection superConnection(String db) throws SQLException {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setServerNames(new String[] {base.getHost()});
        ds.setPortNumbers(new int[] {base.getPort()});
        ds.setDatabaseName(db);
        ds.setUser(superUser);
        ds.setPassword(superPassword);
        ds.setApplicationName("gateb-harness-setup");
        // Harness fixtures fire the accepted triggers, whose functions name gas relations unqualified (sd-20261203-08).
        ds.setCurrentSchema("gas,public");
        return ds.getConnection();
    }

    /** Plan §4.5 [GB-N2]: actor, session_user, current_user, rolsuper of each, database, pid, backend_start. */
    public Map<String, Object> record(Connection c, String actor) throws SQLException {
        Map<String, Object> facts = new LinkedHashMap<>();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("""
                SELECT session_user, current_user,
                       (SELECT rolsuper FROM pg_roles WHERE rolname = session_user) AS session_super,
                       (SELECT rolsuper FROM pg_roles WHERE rolname = current_user) AS current_super,
                       current_database(), pg_backend_pid(),
                       (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid())
                """)) {
            rs.next();
            facts.put("actor", actor);
            facts.put("session_user", rs.getString(1));
            facts.put("current_user", rs.getString(2));
            facts.put("session_rolsuper", rs.getBoolean(3));
            facts.put("current_rolsuper", rs.getBoolean(4));
            facts.put("database", rs.getString(5));
            facts.put("pid", rs.getInt(6));
            facts.put("backend_start", rs.getString(7));
        }
        try {
            evidence.event("connection", facts);
        } catch (IOException e) {
            throw new SQLException("evidence write failed", e);
        }
        return facts;
    }

    /** Server settings recorded per run (plan §4.4). */
    public Map<String, String> settings() throws SQLException {
        Map<String, String> out = new LinkedHashMap<>();
        try (Connection c = superConnection(database); Statement s = c.createStatement()) {
            for (String name : List.of("server_version", "lock_timeout", "deadlock_timeout", "statement_timeout",
                    "idle_in_transaction_session_timeout", "client_connection_check_interval", "tcp_keepalives_idle",
                    "tcp_keepalives_interval", "tcp_keepalives_count", "max_prepared_transactions", "log_lock_waits",
                    "track_commit_timestamp")) {
                try (ResultSet rs = s.executeQuery("SHOW " + name)) {
                    rs.next();
                    out.put(name, rs.getString(1));
                }
            }
        }
        return out;
    }

    @Override
    public void close() {
        try (Connection c = superConnection("postgres"); Statement s = c.createStatement()) {
            s.execute("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '" + database + "'");
            s.execute("DROP DATABASE IF EXISTS " + SqlScript.quoteIdent(database) + " WITH (FORCE)");
            for (String r : createdRoles.reversed()) {
                s.execute("DROP ROLE IF EXISTS " + SqlScript.quoteIdent(r));
            }
        } catch (SQLException e) {
            System.err.println("scratch teardown incomplete for " + database + ": " + e.getMessage());
        }
    }

    private static String env(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException(name + " is not set (scratch cluster connection)");
        }
        return v;
    }

    private static String secret() {
        byte[] b = new byte[18];
        new SecureRandom().nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
