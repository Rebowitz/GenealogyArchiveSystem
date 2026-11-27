package gateb.db;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.flywaydb.core.api.output.ValidateResult;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.migration.SchemaMigrator;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/**
 * TEST-ONLY Flyway configuration for Gate B scratch databases (D4-37 AU-3; feasibility branch only).
 * <p>
 * The authentic accepted chain ({@code classpath:db/migration}, V0001…V0025) plus the test-only location
 * {@code gateb/sql/migration} (V9001 token columns; V9002 {@code installation_state} and the OD-5 dedicated-table
 * stand-in, whose SEED is the contract §7.5 B-3 control migration). Settings mirror {@link SchemaMigrator}: one
 * transaction per migration, validate on migrate, no out-of-order, no baseline, clean disabled. The test-only range
 * V9xxx cannot collide with production versions, and the location is never on the production classpath.
 * <p>
 * V9002 takes its seed values from placeholders. The production migrations contain no {@code ${…}} sequence (checked
 * 2026-11-27), so enabling placeholder replacement does not alter them.
 */
public final class GatebFlyway {

    /** Seed values for the control migration (contract §7.5 B-3, §9.2 SEED). */
    public record Seed(UUID installationId, String hostId, UUID attemptId, UUID seedReceiptId, String recordedStatements) {
    }

    private GatebFlyway() {
    }

    public static Path testOnlyLocation(Path repositoryRoot) {
        Path p = repositoryRoot.resolve("gateb").resolve("sql").resolve("migration").toAbsolutePath().normalize();
        if (!Files.isDirectory(p)) {
            throw new IllegalStateException("test-only migration location not found: " + p);
        }
        return p;
    }

    /**
     * @param target the highest version to apply, or null for all (Proof 1 (e) and (n) stop at intermediate versions)
     */
    public static Flyway configure(DataSource dataSource, Path repositoryRoot, Seed seed, String target) {
        return configure(dataSource, repositoryRoot, seed, target, new String[0]);
    }

    private static Flyway configure(DataSource dataSource, Path repositoryRoot, Seed seed, String target,
                                    String[] ignorePatterns) {
        var c = Flyway.configure()
                .dataSource(dataSource)
                .schemas(DataSources.APPLICATION_SCHEMA)
                .defaultSchema(DataSources.APPLICATION_SCHEMA)
                .createSchemas(true)
                .table(SchemaMigrator.HISTORY_TABLE)
                .locations(SchemaMigrator.DEFAULT_LOCATION, "filesystem:" + testOnlyLocation(repositoryRoot))
                .failOnMissingLocations(true)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                .ignoreMigrationPatterns(ignorePatterns)
                .outOfOrder(false)
                .baselineOnMigrate(false)
                .cleanDisabled(true)
                .placeholderReplacement(true)
                .placeholders(Map.of(
                        "gateb_installation_id", seed.installationId().toString(),
                        "gateb_host_id", sqlText(seed.hostId()),
                        "gateb_attempt_id", seed.attemptId().toString(),
                        "gateb_seed_receipt_id", seed.seedReceiptId().toString(),
                        "gateb_recorded_statements", sqlText(seed.recordedStatements())));
        if (target != null) {
            c = c.target(target);
        }
        return c.load();
    }

    public static MigrateResult migrate(DataSource dataSource, Path repositoryRoot, Seed seed, String target) {
        return configure(dataSource, repositoryRoot, seed, target).migrate();
    }

    /** Contract §7.1 E-1/E-2: the history is a validated prefix of the target chain. */
    public static ValidateResult validate(DataSource dataSource, Path repositoryRoot, Seed seed) {
        return configure(dataSource, repositoryRoot, seed, null).validateWithResult();
    }

    /**
     * Contract §7.1 E-1/E-2 before migrating: the applied history matches the target chain (names, checksums, order)
     * and is a prefix of it. Only not-yet-applied (pending) migrations are tolerated; failed, missing or future ones are
     * not.
     */
    public static ValidateResult validatePrefix(DataSource dataSource, Path repositoryRoot, Seed seed) {
        return configure(dataSource, repositoryRoot, seed, null, new String[] {"*:pending"}).validateWithResult();
    }

    /** Placeholder values are inserted inside single-quoted SQL literals: quotes are doubled, control characters refused. */
    static String sqlText(String value) {
        if (value == null) {
            throw new IllegalArgumentException("placeholder value missing");
        }
        if (value.chars().anyMatch(ch -> ch < 0x20 && ch != '\n' && ch != '\t')) {
            throw new IllegalArgumentException("placeholder value contains control characters");
        }
        return value.replace("'", "''");
    }
}
