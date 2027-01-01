package org.genealogyarchive.testsupport;

import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.InstallationConfig.LogFormat;
import org.genealogyarchive.config.InstallationConfig.LoggingSettings;
import org.genealogyarchive.config.InstallationConfig.ServerSettings;
import org.genealogyarchive.config.Secret;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A throwaway PostgreSQL database for one test class (PHASE-0: "test isolation does not depend on
 * production data").
 * <p>
 * The harness connects to a PostgreSQL server named by test-only environment variables, creates a
 * new uniquely named database {@code gas_test_<random>}, and drops it afterwards. It never reads
 * installation configuration and refuses to drop any database without the test prefix.
 * <p>
 * Required environment (integration tests FAIL, not skip, when absent):
 * <ul>
 *   <li>{@code GAS_TEST_DB_URL} - JDBC URL of an administrative database on the test server,
 *       e.g. {@code jdbc:postgresql://localhost:5432/postgres}</li>
 *   <li>{@code GAS_TEST_DB_USER} - a role allowed to CREATE DATABASE</li>
 *   <li>{@code GAS_TEST_DB_PASSWORD}</li>
 * </ul>
 */
public final class TestDatabase implements AutoCloseable {

    public static final String NAME_PREFIX = "gas_test_";
    private static final Pattern JDBC_URL = Pattern.compile("^(jdbc:postgresql://[^/]+/)([^?]*)(\\?.*)?$");

    private final String adminUrl;
    private final String user;
    private final String password;
    private final String name;
    private final String url;
    /** The server's administrator; {@link #user} may be another role ({@link #createOwnedByOneRole}). */
    private final String dba;
    private final String dbaPassword;
    /** Whether roles of this database's own may exist. */
    private volatile boolean hasRoles;

    /** The two roles of the candidate deployment (Gate C increment C13), for this database only and dropped with it. */
    public record Roles(String adminRole, String runtimeRole, DatabaseSettings admin, DatabaseSettings runtime) {
    }

    private TestDatabase(String adminUrl, String user, String password, String name) {
        this(adminUrl, user, password, user, password, name);
    }

    private TestDatabase(String adminUrl, String dba, String dbaPassword, String user, String password, String name) {
        this.dba = dba;
        this.dbaPassword = dbaPassword;
        this.hasRoles = !user.equals(dba);
        this.adminUrl = adminUrl;
        this.user = user;
        this.password = password;
        this.name = name;
        this.url = databaseUrl(adminUrl, name);
    }

    /** Creates a new empty database on the test server. */
    public static TestDatabase createFresh() {
        String adminUrl = requiredEnv("GAS_TEST_DB_URL");
        String user = requiredEnv("GAS_TEST_DB_USER");
        String password = requiredEnv("GAS_TEST_DB_PASSWORD");
        String name = NAME_PREFIX + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toLowerCase(Locale.ROOT);
        TestDatabase db = new TestDatabase(adminUrl, user, password, name);
        db.adminExecute("CREATE DATABASE " + name + " ENCODING 'UTF8' TEMPLATE template0");
        return db;
    }

    /** As an installation set up so far: one ordinary role owns the database, migrates it and runs the services. */
    public static TestDatabase createOwnedByOneRole() {
        TestDatabase plain = createFresh();
        String role = plain.name + "_former";
        plain.adminExecute("CREATE ROLE " + role + " LOGIN PASSWORD '" + plain.password + "'");
        plain.adminExecute("ALTER DATABASE " + plain.name + " OWNER TO " + role);
        return new TestDatabase(plain.adminUrl, plain.dba, plain.dbaPassword, role, plain.password, plain.name);
    }

    /** Runs the candidate provisioning of a new installation as the DBA. */
    public Roles provisionNew() {
        return provision("provision-new.sql");
    }

    /** Runs the candidate transfer of this database, created by {@link #createOwnedByOneRole}, as the DBA. */
    public Roles provisionExisting() {
        return provision("provision-existing.sql");
    }

    /** Until this database's own role has no session: closing a connection ends it at the client first (GAS-P4-047). Bounded. */
    public void awaitNoSession() throws SQLException, InterruptedException {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
        try (Connection c = connectAsDba(); var s = c.prepareStatement("SELECT string_agg(application_name, ', ') FROM pg_stat_activity WHERE usename = ?")) {
            s.setString(1, user);
            while (true) {
                String sessions;
                try (var rs = s.executeQuery()) {
                    rs.next();
                    sessions = rs.getString(1);
                }
                if (sessions == null) {
                    return;
                }
                if (System.nanoTime() > deadline) {
                    throw new IllegalStateException("role " + user + " still has a session after 30 seconds: " + sessions);
                }
                Thread.sleep(50);
            }
        }
    }

    private Roles provision(String script) {
        hasRoles = true;
        String admin = name + "_admin";
        String runtime = name + "_runtime";
        try (var in = TestDatabase.class.getResourceAsStream("/deployment/" + script); Connection c = connectAsDba();
             Statement s = c.createStatement()) {
            c.setAutoCommit(false);
            s.execute("SET LOCAL gas_provision.admin = '" + admin + "'; SET LOCAL gas_provision.runtime = '" + runtime
                    + "'; SET LOCAL gas_provision.former = '" + user + "'");
            s.execute(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            s.execute("ALTER ROLE " + admin + " PASSWORD '" + password + "'; ALTER ROLE " + runtime + " PASSWORD '" + password + "'");
            c.commit();
        } catch (java.io.IOException | SQLException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
        return new Roles(admin, runtime, new DatabaseSettings(url, admin, Secret.of(password), 12),
                new DatabaseSettings(url, runtime, Secret.of(password), 4));
    }

    /** To this database, as the server's administrator. */
    public Connection connectAsDba() throws SQLException {
        return DriverManager.getConnection(url, dba, dbaPassword);
    }

    static String databaseUrl(String adminUrl, String databaseName) {
        Matcher m = JDBC_URL.matcher(adminUrl);
        if (!m.matches()) {
            throw new IllegalStateException("GAS_TEST_DB_URL must look like jdbc:postgresql://host:port/database");
        }
        return m.group(1) + databaseName + (m.group(3) != null ? m.group(3) : "");
    }

    /**
     * A byte-for-byte copy of this database (PostgreSQL TEMPLATE copy), as a restore onto another
     * server would produce. All connections to this database must be closed first.
     */
    public TestDatabase copy() {
        String name = NAME_PREFIX + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toLowerCase(Locale.ROOT);
        TestDatabase copy = new TestDatabase(adminUrl, dba, dbaPassword, user, password, name);
        copy.adminExecute("CREATE DATABASE " + name + " TEMPLATE " + this.name);
        return copy;
    }

    /** Takes a checkpoint of this database and restores it: a new database of the same name, without the privileges on the old one. */
    public void replaceByRestoredCopy() {
        TestDatabase copy = copy();
        adminExecute("DROP DATABASE " + name);
        adminExecute("ALTER DATABASE " + copy.name + " RENAME TO " + name);
    }

    /** Guard: only harness-created databases may ever be dropped. */
    static void requireTestDatabaseName(String databaseName) {
        if (!databaseName.startsWith(NAME_PREFIX) || !databaseName.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("Refusing to drop non-test database '" + databaseName + "'");
        }
    }

    public String name() {
        return name;
    }

    public String url() {
        return url;
    }

    public String user() {
        return user;
    }

    public String password() {
        return password;
    }

    public DatabaseSettings settings() {
        return new DatabaseSettings(url, user, Secret.of(password), 4);
    }

    /** Settings for this database but with a different (wrong) password. */
    public DatabaseSettings settingsWithPassword(String otherPassword) {
        return new DatabaseSettings(url, user, Secret.of(otherPassword), 2);
    }

    /** Installation configuration for an ephemeral-port web process using this database. */
    public InstallationConfig installationConfig() {
        return installationConfig(settings());
    }

    public static InstallationConfig installationConfig(DatabaseSettings settings) {
        return new InstallationConfig(Path.of("test-installation.yml"), settings,
                new ServerSettings("127.0.0.1", 0),
                new LoggingSettings(LogFormat.TEXT, Optional.empty()),
                Map.of());
    }

    /** Environment map for CLI tests: the password is supplied the way installations supply it. */
    public Map<String, String> cliEnvironment() {
        return Map.of("GAS_DB_PASSWORD", password);
    }

    /** YAML installation file content pointing at this database (no password inside). */
    public String installationYaml() {
        return """
                database:
                  url: '%s'
                  username: '%s'
                server:
                  bindAddress: 127.0.0.1
                  port: 0
                logging:
                  format: text
                """.formatted(url.replace("'", "''"), user.replace("'", "''"));
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    @Override
    public void close() {
        requireTestDatabaseName(name);
        adminExecute("DROP DATABASE IF EXISTS " + name + " WITH (FORCE)");
        if (hasRoles) {
            // Only then: each of these would cost every other test a connection.
            adminExecute("DROP ROLE IF EXISTS " + name + "_runtime, " + name + "_admin, " + name + "_former");
        }
    }

    private void adminExecute(String sql) {
        try (Connection c = DriverManager.getConnection(adminUrl, dba, dbaPassword);
             Statement s = c.createStatement()) {
            s.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("Test database administration failed (" + sql + "): " + e.getMessage(), e);
        }
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("PostgreSQL integration tests require environment variable " + name
                    + " (see README 'Running the tests'). Integration tests are never skipped silently.");
        }
        return value;
    }
}
