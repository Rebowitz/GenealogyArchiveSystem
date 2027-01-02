package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.ownership.CommitFaults.Fault;
import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.testsupport.TestDatabase;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * One disposable installation for offline maintenance: a throwaway database with its own two roles, provisioned by the
 * candidate script, and a synthetic host. A maintenance run gets new connections, as a new process would.
 */
final class C13Harness implements AutoCloseable {

    static final Path PRODUCT = Path.of("src/main/resources/db/migration");
    static final Path CONTROL = Path.of("src/test/resources/db/architecture-c");
    static final Path LATER = Path.of("src/test/resources/db/maintenance-chain");

    final TestDatabase db;
    final TestDatabase.Roles roles;
    final SyntheticMaintenanceHost host = new SyntheticMaintenanceHost();
    /** As the server's administrator, who is no part of the installation: open only while a statement runs. */
    final JdbcClient sql;
    Function<Connection, Fault> faults = c -> Fault.NONE;
    CommitFaults lastConnections;

    private C13Harness(TestDatabase db, TestDatabase.Roles roles) {
        this.db = db;
        this.roles = roles;
        this.sql = JdbcClient.create(new DriverManagerDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                return db.connectAsDba();
            }
        });
    }

    /**
     * A READY installation for tests that need one and not its history, since setting one up is slow: the last one, which a
     * maintenance run first brings back to READY, or a new one if a test left it unusable. One class uses it at a time.
     */
    static C13Harness ready() {
        if (shared != null) {
            C13Harness h = shared;
            try {
                h.faults = c -> Fault.NONE;
                h.host.reset();
                if (h.sql.sql("SELECT EXISTS (SELECT 1 FROM gas.flyway_schema_history WHERE version = '0029')").query(Boolean.class).single()) {
                    throw new IllegalStateException("migrated further by a test");
                }
                if (!h.mode().equals("READY") || !h.runtimeOpen()) {
                    h.run(new Maintenance.Maintain());
                }
                h.host.reset();
                h.baseline = h.receipts(0).size();
                return h;
            } catch (RuntimeException e) {
                closeShared();
            }
        }
        C13Harness h = fresh();
        shared = h;
        h.run(new Maintenance.Bootstrap("Test Archive"));
        h.host.reset();
        h.baseline = 3;
        return h;
    }

    static void closeShared() {
        if (shared != null) {
            shared.close();
            shared = null;
        }
    }

    private static C13Harness shared;
    private int baseline;

    static C13Harness fresh() {
        TestDatabase db = TestDatabase.createFresh();
        try {
            return new C13Harness(db, db.provisionNew());
        } catch (RuntimeException e) {
            db.close();
            throw e;
        }
    }

    /** Takes over {@code db}, to which nobody is connected. */
    static C13Harness existing(TestDatabase db) {
        return new C13Harness(db, db.provisionExisting());
    }

    /** The approval is computed from the reviewed source files; the files used come from the class path. */
    static MigrationCorpus corpus(Path... directories) {
        Map<String, String> approved = new TreeMap<>();
        String[] roots = new String[directories.length];
        for (int i = 0; i < directories.length; i++) {
            roots[i] = "db/" + directories[i].getFileName() + "/";
            try (Stream<Path> files = Files.list(directories[i])) {
                for (Path f : files.toList()) {
                    approved.put(f.getFileName().toString(), MigrationCorpus.sha256(Files.readAllBytes(f)));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return MigrationCorpus.read(approved, C13Harness.class.getClassLoader(), roots);
    }

    /** One run of the tool. Sessions a fault left behind stay, as after the end of a process whose server did not notice. */
    Maintenance.Completed run(Maintenance.Request request) {
        return run(request, PRODUCT, CONTROL);
    }

    Maintenance.Completed run(Maintenance.Request request, Path... corpus) {
        try (HikariDataSource ds = DataSources.createOnDemand(roles.admin(), "maintenance")) {
            return tool(ds, corpus).run(request);
        }
    }

    void reopen() {
        reopen(PRODUCT, CONTROL);
    }

    void reopen(Path... corpus) {
        try (HikariDataSource ds = DataSources.createOnDemand(roles.admin(), "maintenance")) {
            tool(ds, corpus).reopen();
        }
    }

    private Maintenance tool(HikariDataSource ds, Path... corpus) {
        lastConnections = new CommitFaults(ds, c -> faults.apply(c));
        return new Maintenance(host, lastConnections, corpus(corpus), roles.adminRole(), roles.runtimeRole(),
                Duration.ofSeconds(10), Duration.ofMillis(150));
    }

    Connection connectAsRuntime() throws SQLException {
        return DriverManager.getConnection(db.url(), roles.runtimeRole(), db.password());
    }

    Connection connectAsAdmin() throws SQLException {
        return DriverManager.getConnection(db.url(), roles.adminRole(), db.password());
    }

    boolean runtimeOpen() {
        return sql.sql("SELECT rolcanlogin FROM pg_roles WHERE rolname = :r").param("r", roles.runtimeRole()).query(Boolean.class).single();
    }

    boolean controlled() {
        return sql.sql("SELECT to_regclass('gas.installation_state') IS NOT NULL").query(Boolean.class).single();
    }

    String mode() {
        return controlled() ? sql.sql("SELECT mode FROM gas.installation_state").query(String.class).single() : "NONE";
    }

    /** The receipts in the order they were written, without those from before {@link #ready} returned. */
    List<String> receipts() {
        return receipts(baseline);
    }

    private List<String> receipts(int from) {
        return !controlled() ? List.of() : sql.sql("SELECT kind FROM gas.maintenance_receipt ORDER BY at OFFSET :n").param("n", from)
                .query(String.class).list();
    }

    long archives() {
        return sql.sql("SELECT count(*) FROM gas.archive_instance").query(Long.class).single();
    }

    @Override
    public void close() {
        db.close();
    }
}
