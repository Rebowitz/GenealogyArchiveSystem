package org.genealogyarchive.data.ownership;

import org.flywaydb.core.Flyway;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.migration.SchemaMigrator;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Test-only: applies the candidate Architecture C control migration after the product chain, to throwaway databases. The
 * Flyway settings are those of {@link SchemaMigrator}, plus the seed values, for which the product has no input, and the
 * single connection that makes the history row part of the migration's transaction (contract s.7.5, s.9.2). The product
 * migrator does not have that setting; whether it gets it is an open owner decision.
 */
final class CandidateControlMigration {

    static final String LOCATION = "classpath:db/architecture-c";
    static final String FILE = "V0026__architecture_c_control_schema.sql";
    static final String VERSION = "0026";

    private CandidateControlMigration() {
    }

    /** Valid seed values for this database as it is now; tests change single entries. */
    static Map<String, String> seed(DataSource ds, String installationId, String hostId) {
        JdbcClient sql = JdbcClient.create(ds);
        boolean migrated = sql.sql("SELECT to_regclass('gas.archive_instance') IS NOT NULL").query(Boolean.class).single();
        String archive = !migrated ? "" : sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).optional()
                .map(UUID::toString).orElse("");
        Map<String, String> s = new LinkedHashMap<>();
        s.put("gas_attempt_id", UUID.randomUUID().toString());
        s.put("gas_receipt_id", UUID.randomUUID().toString());
        s.put("gas_installation_id", installationId);
        s.put("gas_host_id", hostId);
        s.put("gas_archive_state", archive.isEmpty() ? "PRISTINE" : "LEGACY_INITIALIZED");
        s.put("gas_archive_id", archive);
        s.put("gas_database_identity", databaseIdentity(ds));
        s.put("gas_start_version", migrated ? "0025" : "none");
        s.put("gas_operator", "test operator O'Brien");
        s.put("gas_freeze_statement", "disposable database; nothing to freeze");
        s.put("gas_exclusion_statement", "disposable database; no producer");
        s.put("gas_checkpoint_statement", "disposable database; no checkpoint needed");
        return s;
    }

    static String databaseIdentity(DataSource ds) {
        return JdbcClient.create(ds).sql("SELECT current_database() || '@' || system_identifier FROM pg_control_system()")
                .query(String.class).single();
    }

    static Flyway flyway(DataSource ds, Map<String, String> seed) {
        return flyway(ds, seed, true);
    }

    static Flyway flyway(DataSource ds, Map<String, String> seed, boolean singleConnection) {
        Map<String, String> placeholders = new LinkedHashMap<>();
        seed.forEach((k, v) -> placeholders.put(k, HexFormat.of().formatHex(v.getBytes(StandardCharsets.UTF_8))));
        return Flyway.configure()
                .dataSource(ds).schemas(DataSources.APPLICATION_SCHEMA).defaultSchema(DataSources.APPLICATION_SCHEMA)
                .createSchemas(true).table(SchemaMigrator.HISTORY_TABLE)
                .locations(SchemaMigrator.DEFAULT_LOCATION, LOCATION).placeholders(placeholders)
                .configuration(Map.of("flyway.postgresql.transactional.lock", Boolean.toString(!singleConnection)))
                .failOnMissingLocations(true).validateMigrationNaming(true).validateOnMigrate(true)
                .ignoreMigrationPatterns(new String[0]).outOfOrder(false).baselineOnMigrate(false).cleanDisabled(true)
                .load();
    }

    static void migrate(DataSource ds, String installationId, String hostId) {
        flyway(ds, seed(ds, installationId, hostId)).migrate();
    }
}
