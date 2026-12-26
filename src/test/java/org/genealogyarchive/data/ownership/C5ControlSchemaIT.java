package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.api.FlywayException;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.SchemaCatalog;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C5 (D4-46 Assignment 65): the candidate Architecture C control migration on disposable fresh and
 * inherited databases. All installation and host identities are synthetic.
 */
class C5ControlSchemaIT {

    private static final String INSTALLATION = "synthetic-test-installation";
    private static final String HOST = "synthetic-test-host";
    private static final String TOKEN_COLUMNS = "effect_owner_instance effect_owner_host effect_owner_pid"
            + " effect_owner_started_at effect_owner_process_id effect_interval_id";

    private TestDatabase db;
    private HikariDataSource ds;
    private JdbcClient sql;

    @BeforeEach
    void freshDatabase() {
        db = TestDatabase.createFresh();
        ds = DataSources.create(db.settings(), "test", 4);
        sql = JdbcClient.create(ds);
    }

    @AfterEach
    void drop() {
        ds.close();
        db.close();
    }

    private Map<String, String> seed() {
        return CandidateControlMigration.seed(ds, INSTALLATION, HOST);
    }

    private static String sqlState(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException s && s.getSQLState() != null) {
                return s.getSQLState();
            }
        }
        return null;
    }

    private static List<String> history(JdbcClient sql) {
        return sql.sql("SELECT to_jsonb(h)::text FROM gas.flyway_schema_history h ORDER BY installed_rank").query(String.class).list();
    }

    /** Every row of every table except the history, without the columns this migration adds. */
    private static Map<String, List<String>> rows(JdbcClient sql) {
        Map<String, List<String>> all = new TreeMap<>();
        for (String table : sql.sql("""
                SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' AND table_type = 'BASE TABLE'
                   AND table_name NOT IN ('flyway_schema_history', 'installation_state', 'maintenance_receipt')
                """).query(String.class).list()) {
            all.put(table, sql.sql("SELECT (to_jsonb(t) - string_to_array(:added, ' '))::text AS r FROM gas.\"" + table + "\" t ORDER BY 1")
                    .param("added", TOKEN_COLUMNS).query(String.class).list());
        }
        return all;
    }

    private static Map<String, Object> only(JdbcClient sql, String table) {
        return sql.sql("SELECT * FROM gas." + table).query().singleRow();
    }

    // ---- atomic initialization ----------------------------------------------------------------------------------------------

    @Test
    void c5_seed_aFreshDatabaseStartsOfflineWithItsReceiptAndNoArchive() {
        Map<String, String> seed = seed();
        assertThat(seed).containsEntry("gas_archive_state", "PRISTINE").containsEntry("gas_start_version", "none");
        CandidateControlMigration.flyway(ds, seed).migrate();

        assertThat(only(sql, "installation_state")).containsEntry("mode", "OFFLINE").containsEntry("installation_id", INSTALLATION)
                .containsEntry("host_id", HOST).containsEntry("ready_report_digest", null)
                .containsEntry("maintenance_attempt_id", UUID.fromString(seed.get("gas_attempt_id")));
        assertThat(only(sql, "maintenance_receipt")).containsEntry("kind", "SEED")
                .containsEntry("receipt_id", UUID.fromString(seed.get("gas_receipt_id")))
                .containsEntry("attempt_id", UUID.fromString(seed.get("gas_attempt_id")))
                .containsEntry("new_mode", "OFFLINE").containsEntry("new_installation_id", INSTALLATION)
                .containsEntry("new_host_id", HOST).containsEntry("archive_state", "PRISTINE").containsEntry("archive_id", null)
                .containsEntry("start_version", "none").containsEntry("final_version", CandidateControlMigration.VERSION)
                .containsEntry("database_identity", CandidateControlMigration.databaseIdentity(ds))
                .containsEntry("operator_principal", seed.get("gas_operator"))
                .containsEntry("checkpoint_statement", seed.get("gas_checkpoint_statement"));
        assertThat(rows(sql).get("archive_instance")).as("no Archive ID is created").isEmpty();
        assertOneTransaction(sql);
        assertThat(CandidateControlMigration.flyway(ds, seed()).migrate().migrationsExecuted).as("applied once").isZero();
    }

    /** History row, installation state and receipt were written by the same transaction. */
    private static void assertOneTransaction(JdbcClient sql) {
        assertThat(sql.sql("""
                SELECT count(DISTINCT x) FROM (SELECT xmin::text AS x FROM gas.installation_state
                    UNION ALL SELECT xmin::text FROM gas.maintenance_receipt
                    UNION ALL SELECT xmin::text FROM gas.flyway_schema_history WHERE version = '0026') w
                """).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void c5_seed_anInheritedArchiveKeepsItsIdentityAndEveryRow(@TempDir Path temp) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            fx.receive(fx.editor, "deed.txt", "deed".getBytes(StandardCharsets.UTF_8));
            fx.receive(fx.editor, "will.txt", "will".getBytes(StandardCharsets.UTF_8));
            JdbcClient archive = JdbcClient.create(fx.ds);
            Map<String, List<String>> before = rows(archive);
            List<String> chain = history(archive);
            assertThat(before.get("archive_instance")).hasSize(1);
            assertThat(before.get("file_operation")).hasSize(2);
            UUID archiveId = archive.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();

            CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);

            assertThat(rows(archive)).isEqualTo(before);
            assertThat(history(archive)).hasSize(chain.size() + 1).startsWith(chain.toArray(String[]::new));
            assertThat(only(archive, "maintenance_receipt")).containsEntry("archive_state", "LEGACY_INITIALIZED")
                    .containsEntry("archive_id", archiveId).containsEntry("start_version", "0025");
            assertThat(archive.sql("SELECT count(*) FROM gas.file_operation WHERE num_nonnulls(" + TOKEN_COLUMNS.replace(' ', ',')
                    + ") > 0").query(Long.class).single()).as("no inherited operation gets an owner").isZero();
            assertOneTransaction(archive);
        }
    }

    // ---- refusal and rollback -----------------------------------------------------------------------------------------------

    /** Applies the candidate expecting failure, requires the database to be exactly as before, then succeeds. */
    private void assertRefusedWithoutTrace(Runnable attempt) {
        List<String> catalog = new SchemaCatalog(ds).snapshot(DataSources.APPLICATION_SCHEMA);
        List<String> chain = history(sql);
        Map<String, List<String>> data = rows(sql);
        assertThatThrownBy(attempt::run).isInstanceOf(FlywayException.class);
        assertThat(new SchemaCatalog(ds).snapshot(DataSources.APPLICATION_SCHEMA)).isEqualTo(catalog);
        assertThat(history(sql)).isEqualTo(chain);
        assertThat(rows(sql)).isEqualTo(data);
        assertThat(new SchemaMigrator(ds).status().state()).isEqualTo(SchemaStatus.State.CURRENT);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", value = {
            "gas_attempt_id            | not-a-uuid", "gas_attempt_id            | ''",
            "gas_receipt_id            | ''",
            "gas_installation_id       | ''", "gas_installation_id       | ' x'",
            "gas_host_id               | ''", "gas_host_id               | 'x '",
            "gas_archive_state         | LEGACY_INITIALIZED", "gas_archive_state         | UNKNOWN", "gas_archive_state | ''",
            "gas_archive_id            | 01234567-89ab-7def-8123-456789abcdef",
            "gas_database_identity     | another@1", "gas_database_identity     | ''",
            "gas_start_version         | 0024x", "gas_start_version         | 0026", "gas_start_version | ''",
            "gas_operator              | ''", "gas_freeze_statement      | ' '", "gas_exclusion_statement | ''",
            "gas_checkpoint_statement  | ''"})
    void c5_refusal_anInvalidOrContradictorySeedLeavesTheDatabaseAsItWas(String name, String value) {
        new SchemaMigrator(ds).migrate();
        Map<String, String> seed = seed();
        assertThat(seed.put(name.strip(), value)).isNotNull();
        assertRefusedWithoutTrace(() -> CandidateControlMigration.flyway(ds, seed).migrate());
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        assertThat(only(sql, "installation_state")).containsEntry("mode", "OFFLINE");
    }

    @Test
    void c5_refusal_anInitializedArchiveIsNeverSeededAsAnother(@TempDir Path temp) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            JdbcClient archive = JdbcClient.create(fx.ds);
            List<String> chain = history(archive);
            for (Map<String, String> wrong : List.of(Map.of("gas_archive_state", "PRISTINE", "gas_archive_id", ""),
                    Map.of("gas_archive_state", "PRISTINE"), Map.of("gas_archive_id", UUID.randomUUID().toString()),
                    Map.of("gas_archive_id", ""), Map.of("gas_start_version", "none"))) {
                Map<String, String> seed = CandidateControlMigration.seed(fx.ds, INSTALLATION, HOST);
                seed.putAll(wrong);
                assertThatThrownBy(() -> CandidateControlMigration.flyway(fx.ds, seed).migrate()).as(wrong.toString())
                        .isInstanceOf(FlywayException.class);
                assertThat(history(archive)).isEqualTo(chain);
            }
        }
    }

    @Test
    void c5_refusal_everySeedValueMustBeSupplied() {
        new SchemaMigrator(ds).migrate();
        for (String name : seed().keySet()) {
            Map<String, String> seed = seed();
            seed.remove(name);
            assertRefusedWithoutTrace(() -> CandidateControlMigration.flyway(ds, seed).migrate());
        }
    }

    /** The last write of the transaction is Flyway's own; if it fails, the schema and the seed go with it. */
    @Test
    void c5_refusal_withoutItsHistoryRowNothingOfTheMigrationRemains() {
        new SchemaMigrator(ds).migrate();
        sql.sql("ALTER TABLE gas.flyway_schema_history ADD CONSTRAINT test_no_0026 CHECK (version <> '0026')").update();
        assertRefusedWithoutTrace(() -> CandidateControlMigration.flyway(ds, seed()).migrate());
        assertThat(sql.sql("SELECT to_regclass('gas.maintenance_receipt') IS NULL").query(Boolean.class).single()).isTrue();
    }

    /** Flyway's default: a second connection commits the history row separately, so a crash could leave half of it. */
    @Test
    void c5_refusal_aHistoryRowInAnotherTransactionIsRefused() {
        new SchemaMigrator(ds).migrate();
        assertRefusedWithoutTrace(() -> CandidateControlMigration.flyway(ds, seed(), false).migrate());
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        assertOneTransaction(sql);
    }

    // ---- isolation from the product ------------------------------------------------------------------------------------------

    /** Even pointed at the candidate, the product's migrator has no seed to give it, and refuses before any statement. */
    @Test
    void c5_isolation_theProductMigratorCannotApplyTheCandidate() {
        SchemaMigrator product = new SchemaMigrator(ds);
        product.migrate();
        assertThat(product.status().currentVersion()).isEqualTo("0025");
        assertRefusedWithoutTrace(() ->
                new SchemaMigrator(ds, SchemaMigrator.DEFAULT_LOCATION, CandidateControlMigration.LOCATION).migrate());
    }

    // ---- durable state -------------------------------------------------------------------------------------------------------

    private void assertRefused(String statement) {
        assertThatThrownBy(() -> sql.sql(statement).update()).as(statement).isInstanceOf(DataAccessException.class)
                .satisfies(e -> assertThat(sqlState(e)).as(statement).startsWith("23"));
    }

    @Test
    void c5_state_thereIsExactlyOneValidInstallationState() {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        String insert = "INSERT INTO gas.installation_state (singleton, mode, installation_id, host_id, maintenance_attempt_id)"
                + " VALUES (%s, 'OFFLINE', 'i', 'h', gen_random_uuid())";
        assertRefused(insert.formatted("true"));
        assertRefused(insert.formatted("false"));
        assertRefused("DELETE FROM gas.installation_state");
        assertRefused("TRUNCATE gas.installation_state");
        for (String change : List.of("mode = 'UNKNOWN'", "mode = NULL", "mode = 'READY'", "installation_id = ''", "host_id = ' h'",
                "maintenance_attempt_id = NULL", "mode = 'READY', ready_report_digest = '\\x00'")) {
            assertRefused("UPDATE gas.installation_state SET " + change);
        }
        assertThat(sql.sql("UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = sha256('report')").update())
                .as("positive control").isEqualTo(1);
    }

    @Test
    void c5_token_theSixFieldsAreSetTogetherAndAnIntervalBelongsToOneOperation(@TempDir Path temp) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            UUID a = fx.receive(fx.editor, "a.txt", "a".getBytes(StandardCharsets.UTF_8)).operationId();
            UUID b = fx.receive(fx.editor, "b.txt", "b".getBytes(StandardCharsets.UTF_8)).operationId();
            CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);
            JdbcClient archive = JdbcClient.create(fx.ds);
            Map<String, String> token = new LinkedHashMap<>();
            for (String[] f : new String[][] {{"effect_owner_instance", "gen_random_uuid()"}, {"effect_owner_host", "'h'"},
                    {"effect_owner_pid", "1"}, {"effect_owner_started_at", "now()"}, {"effect_owner_process_id", "'p'"},
                    {"effect_interval_id", "'01234567-89ab-7def-8123-456789abcdef'"}}) {
                token.put(f[0], f[1]);
            }
            for (String missing : token.keySet()) {
                assertThatThrownBy(() -> set(archive, a, token, missing)).as(missing).isInstanceOf(DataAccessException.class)
                        .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
            }
            assertThat(set(archive, a, token, "")).isEqualTo(1);
            assertThatThrownBy(() -> set(archive, b, token, "")).satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
        }
    }

    private static int set(JdbcClient sql, UUID operation, Map<String, String> token, String missing) {
        String assignments = String.join(", ", token.entrySet().stream().filter(e -> !e.getKey().equals(missing))
                .map(e -> e.getKey() + " = " + e.getValue()).toList());
        return sql.sql("UPDATE gas.file_operation SET " + assignments + " WHERE operation_id = :o").param("o", operation).update();
    }

    // ---- receipts ------------------------------------------------------------------------------------------------------------

    private static final String ATTEMPT = "'00000000-0000-7000-8000-0000000000a1'";
    /** Every field that is not the same for all kinds, with a value valid in itself. */
    private static final Map<String, String> FIELDS = fields("old_mode", "'READY'", "new_mode", "'OFFLINE'",
            "old_attempt_id", "gen_random_uuid()", "old_installation_id", "'i1'", "old_host_id", "'h1'",
            "new_installation_id", "'i2'", "new_host_id", "'h2'", "ready_report_digest", "sha256('r')", "start_version", "'0025'",
            "final_version", "'0026'", "reconciled", "false", "archive_state", "'PRISTINE'", "archive_id", "gen_random_uuid()");
    /** Per kind: the required fields, and for the statements which of them are required. */
    private static final Map<String, Map<String, String>> KINDS = Map.of(
            "SEED", fields("new_mode", "'OFFLINE'", "new_installation_id", "'i2'", "new_host_id", "'h2'", "start_version", "'0025'",
                    "final_version", "'0026'", "archive_state", "'LEGACY_INITIALIZED'", "archive_id", "gen_random_uuid()",
                    "freeze_statement", "'f'", "exclusion_statement", "'e'", "checkpoint_statement", "'c'"),
            "ENTER_OFFLINE", fields("old_mode", "'READY'", "new_mode", "'OFFLINE'", "old_attempt_id", "gen_random_uuid()",
                    "archive_id", "gen_random_uuid()", "freeze_statement", "'f'", "exclusion_statement", "'e'"),
            "MIGRATED", fields("start_version", "'0025'", "final_version", "'0026'", "reconciled", "false",
                    "checkpoint_statement", "'c'"),
            "ARCHIVE_INITIALIZED", fields("archive_id", "gen_random_uuid()", "new_installation_id", "'i2'", "new_host_id", "'h2'"),
            "REBIND", fields("old_installation_id", "'i1'", "old_host_id", "'h1'", "new_installation_id", "'i2'", "new_host_id", "'h2'",
                    "archive_id", "gen_random_uuid()", "freeze_statement", "'f'", "former_host_statement", "'x'",
                    "restore_statement", "'r'"),
            "READY", fields("old_mode", "'OFFLINE'", "new_mode", "'READY'", "old_attempt_id", ATTEMPT, "ready_report_digest",
                    "sha256('r')", "archive_id", "gen_random_uuid()"));

    private static Map<String, String> fields(String... pairs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            m.put(pairs[i], pairs[i + 1]);
        }
        return m;
    }

    private static String receipt(String kind, Map<String, String> fields, String attempt) {
        return "INSERT INTO gas.maintenance_receipt (receipt_id, attempt_id, kind, database_identity, operator_principal, "
                + String.join(", ", fields.keySet()) + ") VALUES (gen_random_uuid(), " + attempt + ", '" + kind + "', 'd', 'o', "
                + String.join(", ", fields.values()) + ")";
    }

    private static Map<String, String> with(Map<String, String> fields, String name, String value) {
        Map<String, String> changed = new LinkedHashMap<>(fields);
        changed.put(name, value);
        return changed;
    }

    @ParameterizedTest
    @ValueSource(strings = {"SEED", "ENTER_OFFLINE", "MIGRATED", "ARCHIVE_INITIALIZED", "REBIND", "READY"})
    void c5_receipt_eachKindHasExactlyItsFieldsAndIsUniquePerAttempt(String kind) {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        Map<String, String> valid = KINDS.get(kind);
        for (String required : valid.keySet()) {
            assertRefused(receipt(kind, with(valid, required, "NULL"), ATTEMPT));
        }
        for (String foreign : FIELDS.keySet()) {
            if (!valid.containsKey(foreign) && !(kind.equals("MIGRATED") && foreign.equals("archive_id"))) {
                assertRefused(receipt(kind, with(valid, foreign, FIELDS.get(foreign)), ATTEMPT));
            }
        }
        assertThat(sql.sql(receipt(kind, valid, ATTEMPT)).update()).as("positive control").isEqualTo(1);
        assertRefused(receipt(kind, valid, ATTEMPT));
        if (kind.equals("READY")) {
            assertRefused(receipt(kind, valid, "gen_random_uuid()")); // names another attempt than the one it ends
        } else {
            assertThat(sql.sql(receipt(kind, valid, "gen_random_uuid()")).update()).as("another attempt").isEqualTo(1);
        }
    }

    @Test
    void c5_receipt_checkpointsAndRebindsRepeatOnlyWithAnotherTarget() {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        Map<String, String> migrated = KINDS.get("MIGRATED");
        Map<String, String> rebind = KINDS.get("REBIND");
        sql.sql(receipt("MIGRATED", migrated, ATTEMPT)).update();
        sql.sql(receipt("MIGRATED", with(migrated, "final_version", "'0027'"), ATTEMPT)).update();
        assertRefused(receipt("MIGRATED", with(migrated, "reconciled", "true"), ATTEMPT));
        sql.sql(receipt("REBIND", rebind, ATTEMPT)).update();
        sql.sql(receipt("REBIND", with(rebind, "new_host_id", "'h3'"), ATTEMPT)).update();
        assertRefused(receipt("REBIND", with(rebind, "archive_id", "gen_random_uuid()"), ATTEMPT));
        assertRefused(receipt("REBIND", with(with(rebind, "new_host_id", "'h1'"), "new_installation_id", "'i1'"), ATTEMPT));
    }

    @Test
    void c5_receipt_valuesOutsideTheContractAreRefused() {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        assertRefused(receipt("UNKNOWN", KINDS.get("MIGRATED"), ATTEMPT));
        assertRefused(receipt("SEED", with(KINDS.get("SEED"), "archive_state", "'PRISTINE'"), ATTEMPT));
        assertRefused(receipt("SEED", with(KINDS.get("SEED"), "new_mode", "'READY'"), ATTEMPT));
        assertRefused(receipt("SEED", with(KINDS.get("SEED"), "freeze_statement", "' '"), ATTEMPT));
        assertRefused(receipt("ENTER_OFFLINE", with(KINDS.get("ENTER_OFFLINE"), "old_attempt_id", ATTEMPT), ATTEMPT));
        assertRefused(receipt("ENTER_OFFLINE", with(KINDS.get("ENTER_OFFLINE"), "old_mode", "'OFFLINE'"), ATTEMPT));
        assertRefused(receipt("READY", with(KINDS.get("READY"), "ready_report_digest", "'\\x00'"), ATTEMPT));
        assertRefused(receipt("MIGRATED", with(KINDS.get("MIGRATED"), "final_version", "'none'"), ATTEMPT));
        assertRefused(receipt("MIGRATED", KINDS.get("MIGRATED"), "NULL"));
        assertRefused(receipt("MIGRATED", KINDS.get("MIGRATED"), ATTEMPT).replace("'d', 'o'", "'d', ' '"));
        assertRefused(receipt("MIGRATED", KINDS.get("MIGRATED"), ATTEMPT).replace("'d', 'o'", "NULL, 'o'"));
    }

    @Test
    void c5_receipt_isPermanentAndTimedByTheDatabase() {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        String before = sql.sql("SELECT to_jsonb(r)::text FROM gas.maintenance_receipt r").query(String.class).single();
        assertRefused("UPDATE gas.maintenance_receipt SET operator_principal = 'someone else'");
        assertRefused("UPDATE gas.maintenance_receipt SET kind = kind");
        assertRefused("DELETE FROM gas.maintenance_receipt");
        assertRefused("TRUNCATE gas.maintenance_receipt");
        assertThat(sql.sql("SELECT to_jsonb(r)::text FROM gas.maintenance_receipt r").query(String.class).single()).isEqualTo(before);
        sql.sql(receipt("MIGRATED", with(KINDS.get("MIGRATED"), "at", "'2001-01-01 00:00:00+00'"), ATTEMPT)).update();
        assertThat(sql.sql("SELECT bool_and(at BETWEEN now() - interval '10 minutes' AND clock_timestamp())"
                + " FROM gas.maintenance_receipt").query(Boolean.class).single()).isTrue();
    }

    /** Old receipts never stop a later attempt (contract s.9.2: no foreign key). */
    @Test
    void c5_receipt_doesNotBindTheInstallationStateToItsAttempt() {
        CandidateControlMigration.migrate(ds, INSTALLATION, HOST);
        assertThat(sql.sql("UPDATE gas.installation_state SET maintenance_attempt_id = gen_random_uuid()").update()).isEqualTo(1);
    }
}
