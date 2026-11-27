package gateb.db;

import org.postgresql.ds.PGSimpleDataSource;

import java.net.URI;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

/**
 * TEST-ONLY NON-PROOF preparation check (D4-37 §8: "non-proof compilation … and appropriate preparation validation").
 * Applies the authentic accepted chain plus {@code gateb/sql/migration} to a NEW scratch database through
 * {@link GatebFlyway}, then checks the SEED atomic target (contract §9.2): history row, {@code installation_state} row
 * and SEED receipt together. It exercises no Gate B hypothesis: it runs as the harness superuser (setup role, plan
 * §4.4), not the administrative role under V-R, and starts no subject process.
 * <p>
 * Safety: refuses unless the server is on the loopback interface and the database name begins with
 * {@code gateb_scratch_}; creates that database and drops it at the end. Arguments: jdbcBaseUrl (without database),
 * user; password from environment {@code GATEB_SCRATCH_PASSWORD}; repository root.
 */
public final class MigrationWiringCheck {

    public static void main(String[] args) throws Exception {
        String base = args[0];
        String user = args[1];
        Path repo = Path.of(args[2]).toAbsolutePath();
        String password = System.getenv("GATEB_SCRATCH_PASSWORD");
        URI u = URI.create(base.substring("jdbc:".length()));
        if (!("127.0.0.1".equals(u.getHost()) || "localhost".equals(u.getHost()))) {
            throw new IllegalArgumentException("refused: scratch checks run only against a loopback server");
        }
        String db = "gateb_scratch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        PGSimpleDataSource maintenance = source(u, "postgres", user, password);
        try (Connection c = maintenance.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE DATABASE " + db);
        }
        try {
            PGSimpleDataSource ds = source(u, db, user, password);
            var seed = new GatebFlyway.Seed(UUID.randomUUID(), "scratch-host-0123456789abcdef", UUID.randomUUID(),
                    UUID.randomUUID(), "non-proof wiring check; it's quoted");
            var r = GatebFlyway.migrate(ds, repo, seed, null);
            System.out.println("migrated: executed=" + r.migrationsExecuted + " target=" + r.targetSchemaVersion);
            var v = GatebFlyway.validate(ds, repo, seed);
            System.out.println("validate after migrate: " + v.validationSuccessful);
            try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
                print(s, "SELECT version, description, success FROM gas.flyway_schema_history WHERE version >= '9000' ORDER BY installed_rank");
                print(s, "SELECT mode, installation_id = '" + seed.installationId() + "', host_id, maintenance_attempt_id = '"
                        + seed.attemptId() + "' FROM gas.installation_state");
                print(s, "SELECT kind, receipt_id = '" + seed.seedReceiptId() + "', archive_state, new_mode, recorded_statements"
                        + " FROM gas.gateb_maintenance_receipt");
                print(s, "SELECT count(*) FROM information_schema.columns WHERE table_schema = 'gas' AND table_name = 'file_operation'"
                        + " AND column_name LIKE 'effect_%'");
                boolean refused;
                try {
                    s.execute("UPDATE gas.gateb_maintenance_receipt SET operator_principal = 'x'");
                    refused = false;
                } catch (java.sql.SQLException e) {
                    refused = true;
                    System.out.println("receipt UPDATE refused: " + e.getSQLState());
                }
                if (!refused || !v.validationSuccessful) {
                    throw new IllegalStateException("wiring check FAILED");
                }
            }
            System.out.println("MIGRATION WIRING CHECK PASSED (non-proof)");
        } finally {
            try (Connection c = maintenance.getConnection(); Statement s = c.createStatement()) {
                s.execute("DROP DATABASE " + db + " WITH (FORCE)");
            }
        }
    }

    private static PGSimpleDataSource source(URI u, String db, String user, String password) {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setServerNames(new String[] {u.getHost()});
        ds.setPortNumbers(new int[] {u.getPort()});
        ds.setDatabaseName(db);
        ds.setUser(user);
        ds.setPassword(password);
        ds.setApplicationName("gateb-harness-setup");
        return ds;
    }

    private static void print(Statement s, String sql) throws Exception {
        try (ResultSet rs = s.executeQuery(sql)) {
            int n = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                StringBuilder b = new StringBuilder("  ");
                for (int i = 1; i <= n; i++) {
                    b.append(i > 1 ? " | " : "").append(rs.getString(i));
                }
                System.out.println(b);
            }
        }
    }
}
