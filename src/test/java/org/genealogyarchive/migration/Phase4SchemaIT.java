package org.genealogyarchive.migration;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Phase 4 schema (WP1: V0024; PHASE-4-PLAN s.8, ADR-0012 s.10). A populated accepted Phase 3 database (V0023)
 * upgrades with every accepted table byte-identical (UP-004, UP-006); V0024 adds only the people and place
 * vocabularies and {@code historical_date}; vocabularies hold only spec-named seeds (D4-11, U-1, U-2); the
 * Historical Date CHECKs enforce the single-row rules of clarifications s.2.2.
 */
class Phase4SchemaIT {

    private static final String USER = "66666666-6666-4666-8666-666666666666";
    private static final String ROW = "e0000000-0000-4000-8000-000000000001";

    private TestDatabase db;
    private HikariDataSource ds;

    @BeforeEach
    void setUp() {
        db = TestDatabase.createFresh();
        ds = DataSources.create(db.settings(), "test");
    }

    @AfterEach
    void tearDown() {
        ds.close();
        db.close();
    }

    // ---- Upgrade --------------------------------------------------------------------------------

    @Test
    void up006_aPopulatedPhase3DatabaseUpgradesWithEveryAcceptedTableUnchanged() throws Exception {
        SchemaMigrator.upTo(ds, "0023").migrate();
        seedPhase3();
        List<String> acceptedTables = query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas'"
                + " AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY 1");
        Map<String, List<String>> before = snapshot(acceptedTables);

        SchemaMigrator current = SchemaMigrator.upTo(ds, "0024");
        SchemaMigrator.MigrationReport report = current.migrate();
        assertThat(report.fromVersion()).isEqualTo("0023");
        assertThat(report.migrationsApplied()).isEqualTo(1);
        assertThat(new PostMigrationValidator(ds, current).validate()).isEmpty();

        assertThat(snapshot(acceptedTables)).as("every accepted table is byte-identical").isEqualTo(before);
        assertThat(query("SELECT count(*) FROM gas.historical_date")).as("no date is created or parsed")
                .containsExactly("0");
        assertThat(query("SELECT record_date_text, filing_date_text FROM gas.archival_record"))
                .containsExactly("12 Feb 1720/21|March 1721");
    }

    @Test
    void v0024AddsOnlyVocabulariesAndHistoricalDate() throws Exception {
        SchemaMigrator.upTo(ds, "0023").migrate();
        List<String> before = query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' ORDER BY 1");
        SchemaMigrator.upTo(ds, "0024").migrate();
        List<String> after = new ArrayList<>(query(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' ORDER BY 1"));
        after.removeAll(before);
        assertThat(after).containsExactlyInAnyOrder("relationship_type", "parentage_qualifier", "person_name_type",
                "place_type", "place_name_type", "historical_date");
    }

    // ---- Vocabularies (D4-11, U-1, U-2) ---------------------------------------------------------

    @Test
    void d4_11_seedsAreOnlyTheSpecNamedValues() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        assertThat(query("SELECT code, directed, category FROM gas.relationship_type ORDER BY code")).containsExactly(
                "GRANDPARENT_GRANDCHILD|t|DIRECT_ANCESTRY", "GUARDIAN_WARD|t|GUARDIANSHIP", "HOUSEHOLD_MEMBER|f|SOCIAL",
                "MASTER_APPRENTICE|t|SOCIAL", "PARENT_CHILD|t|PARENTAGE", "SIBLING|f|SIBLING", "SPOUSE|f|SPOUSE");
        assertThat(query("SELECT code FROM gas.parentage_qualifier ORDER BY code"))
                .containsExactly("ADOPTIVE", "BIOLOGICAL", "FOSTER", "STEP", "UNSPECIFIED");
        assertThat(query("SELECT code FROM gas.person_name_type ORDER BY code"))
                .containsExactly("BIRTH", "MARRIED", "NICKNAME", "VARIANT");
        assertThat(query("SELECT code, category FROM gas.place_type ORDER BY code"))
                .containsExactly("COUNTY|JURISDICTIONAL", "STATE|JURISDICTIONAL");
        assertThat(query("SELECT code FROM gas.place_name_type ORDER BY code"))
                .containsExactly("CURRENT", "HISTORICAL", "VARIANT");
    }

    @Test
    void vocabularyCodesArePermanentAndMeaningIsImmutable() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        assertThat(failure("DELETE FROM relationship_type WHERE code = 'SIBLING'")).contains("cannot be removed");
        assertThat(failure("UPDATE relationship_type SET category = 'OTHER' WHERE code = 'SIBLING'")).contains("Immutable");
        assertThat(failure("UPDATE relationship_type SET directed = true WHERE code = 'SIBLING'")).contains("Immutable");
        assertThat(failure("UPDATE place_type SET category = 'LOCALITY' WHERE code = 'COUNTY'")).contains("Immutable");
        assertThat(failure("DELETE FROM place_name_type WHERE code = 'VARIANT'")).contains("cannot be removed");
        assertThat(failure("DELETE FROM person_name_type WHERE code = 'BIRTH'")).contains("cannot be removed");
        // Relabelling and retiring stay possible (D3-08 pattern); administrators may add place types.
        execute("UPDATE relationship_type SET label = 'Parent (of)', row_version = row_version + 1 WHERE code = 'PARENT_CHILD'");
        execute("UPDATE place_name_type SET retired = true WHERE code = 'VARIANT'");
        execute("INSERT INTO place_type (code, label, category) VALUES ('TOWN', 'Town', 'LOCALITY')");
        assertThat(failure("INSERT INTO place_type (code, label, category) VALUES ('X', 'X', 'NEIGHBOURHOOD')"))
                .contains("place_type_category_check");
        // An undirected type reads the same both ways.
        assertThat(failure("INSERT INTO relationship_type (code, label, inverse_label, directed, category) VALUES "
                + "('COUSIN', 'Cousin', 'Other cousin', false, 'OTHER')")).contains("relationship_type_check");
    }

    @Test
    void parentageQualifiersAreFixedBySpecification() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        assertThat(failure("INSERT INTO parentage_qualifier (code, label) VALUES ('GOD', 'Godparent')")).contains("fixed");
        assertThat(failure("UPDATE parentage_qualifier SET label = 'Natural' WHERE code = 'BIOLOGICAL'")).contains("fixed");
        assertThat(failure("DELETE FROM parentage_qualifier WHERE code = 'STEP'")).contains("cannot be removed");
    }

    // ---- Historical Date single-row rules (clarifications s.2.2) ------------------------------------

    @Test
    void historicalDateChecksRejectInvalidRows() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        execute("INSERT INTO app_user (user_id, username, display_name, role, password_hash) VALUES ('" + USER
                + "', 'r', 'R', 'EDITOR', 'xxxxxxxxxxxxxxxxxxxx')");
        // Valid: an expression alone, and a confirmed point.
        execute(insert("'12 Feb 1720/21'", "'NOT_INTERPRETED'", "NULL, NULL, NULL, NULL", "NULL", "NULL, NULL"));
        execute(insert("'abt 1847'", "'POINT'", "1847, NULL, NULL, 'ABOUT'", "NULL", "2395663, 2396123"));

        Map<String, String> invalid = new LinkedHashMap<>();
        invalid.put("day without month", insert("'x'", "'POINT'", "1847, NULL, 3, 'EXACT'", "NULL", "1, 2"));
        invalid.put("month 13", insert("'x'", "'POINT'", "1847, 13, NULL, 'EXACT'", "NULL", "1, 2"));
        invalid.put("year 0", insert("'x'", "'POINT'", "0, NULL, NULL, 'EXACT'", "NULL", "1, 2"));
        invalid.put("year without modifier", insert("'x'", "'POINT'", "1847, NULL, NULL, NULL", "NULL", "1, 2"));
        invalid.put("point without year", insert("'x'", "'POINT'", "NULL, NULL, NULL, NULL", "NULL", "1, 2"));
        invalid.put("range without second point", insert("'x'", "'BETWEEN'", "1845, NULL, NULL, 'EXACT'", "NULL", "1, 2"));
        invalid.put("second point on a POINT", insert("'x'", "'POINT'", "1845, NULL, NULL, 'EXACT'", "1849", "1, 2"));
        invalid.put("unknown with a point", insert("'x'", "'UNKNOWN'", "1845, NULL, NULL, 'EXACT'", "NULL", "NULL, NULL"));
        invalid.put("uninterpreted with an envelope", insert("'x'", "'NOT_INTERPRETED'", "NULL, NULL, NULL, NULL", "NULL", "1, 2"));
        invalid.put("structured form with no bound", insert("'x'", "'POINT'", "1847, NULL, NULL, 'EXACT'", "NULL", "NULL, NULL"));
        invalid.put("reversed bounds", insert("'x'", "'POINT'", "1847, NULL, NULL, 'EXACT'", "NULL", "5, 2"));
        invalid.put("blank expression", insert("'  '", "'NOT_INTERPRETED'", "NULL, NULL, NULL, NULL", "NULL", "NULL, NULL"));
        for (Map.Entry<String, String> e : invalid.entrySet()) {
            assertThat(catchThrowable(() -> execute(e.getValue()))).as(e.getKey()).isNotNull();
        }
        assertThat(failure("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_modifier, "
                + "p1_dual_year, interpretation_origin, interpreted_expression, confirmed_at, earliest_jdn, latest_jdn, "
                + "created_at) VALUES (gen_random_uuid(), 'x', 'POINT', 1720, 'EXACT', 1722, 'RESEARCHER', 'x', now(), 1, 2, "
                + "now())")).contains("historical_date_p1_parts");
        assertThat(failure("INSERT INTO historical_date (historical_date_id, expression, form, calendar, created_at) "
                + "VALUES (gen_random_uuid(), 'x', 'NOT_INTERPRETED', 'JULIAN', now())")).contains("historical_date_uninterpreted");
        assertThat(failure("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_modifier, "
                + "earliest_jdn, latest_jdn, created_at) VALUES (gen_random_uuid(), 'x', 'POINT', 1847, 'EXACT', 1, 2, now())"))
                .as("a structured interpretation is always confirmed").contains("historical_date_confirmation");
        // Dates are permanent; identity is immutable.
        assertThat(failure("DELETE FROM historical_date")).contains("cannot be removed");
        assertThat(failure("UPDATE historical_date SET historical_date_id = gen_random_uuid()")).contains("Immutable");
    }

    // ---- WP1-R2: NULL-safe point constraints (V0025) ----------------------------------------------

    private static final String CONFIRMED_COLUMNS = "interpretation_origin, interpreted_expression, confirmed_at, created_at";
    private static final String CONFIRMED_VALUES = "'RESEARCHER', 'x', now(), now()";

    @Test
    void wp1r2_orphanDualYearsAreRejectedOnInsertAndUpdate() throws Exception {
        SchemaMigrator.upTo(ds, "0025").migrate();
        assertThat(failure("INSERT INTO historical_date (historical_date_id, expression, form, p1_dual_year, created_at)"
                + " VALUES (gen_random_uuid(), 'x', 'NOT_INTERPRETED', 1721, now())")).contains("historical_date_p1_parts");
        assertThat(failure("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_modifier,"
                + " p2_dual_year, earliest_jdn, latest_jdn, " + CONFIRMED_COLUMNS + ") VALUES (gen_random_uuid(), 'x', 'POINT',"
                + " 1847, 'EXACT', 1849, 1, 2, " + CONFIRMED_VALUES + ")")).contains("historical_date_p2_parts");
        execute("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_modifier, p2_year,"
                + " p2_modifier, earliest_jdn, latest_jdn, " + CONFIRMED_COLUMNS + ") VALUES ('" + ROW + "', 'x', 'BETWEEN',"
                + " 1845, 'EXACT', 1849, 'EXACT', 1, 2, " + CONFIRMED_VALUES + ")");
        assertThat(failure("UPDATE historical_date SET p1_year = NULL, p1_modifier = NULL, p1_dual_year = 1846"))
                .isNotBlank();
        assertThat(failure("UPDATE historical_date SET form = 'POINT', p2_year = NULL, p2_modifier = NULL, p2_dual_year = 1850"))
                .contains("historical_date_p2_parts");
        assertThat(failure("UPDATE historical_date SET p1_dual_year = 1847")).contains("historical_date_p1_parts");
        execute("UPDATE historical_date SET p1_dual_year = 1846, p2_dual_year = 1850");
        assertThat(query("SELECT p1_dual_year, p2_dual_year FROM gas.historical_date")).containsExactly("1846|1850");
    }

    @Test
    void wp1r2_unknownAndUninterpretedCarryNoPointFields() throws Exception {
        SchemaMigrator.upTo(ds, "0025").migrate();
        for (String field : List.of("p1_dual_year = 1721", "p1_uncertain = true", "p2_dual_year = 1721",
                "p2_uncertain = true")) {
            String column = field.substring(0, field.indexOf(' '));
            String value = field.substring(field.indexOf("= ") + 2);
            assertThat(catchThrowable(() -> execute("INSERT INTO historical_date (historical_date_id, expression, form, "
                    + column + ", created_at) VALUES (gen_random_uuid(), 'x', 'NOT_INTERPRETED', " + value + ", now())")))
                    .as("NOT_INTERPRETED with " + field).isNotNull();
            assertThat(catchThrowable(() -> execute("INSERT INTO historical_date (historical_date_id, expression, form, "
                    + column + ", " + CONFIRMED_COLUMNS + ") VALUES (gen_random_uuid(), 'x', 'UNKNOWN', " + value + ", "
                    + CONFIRMED_VALUES + ")"))).as("UNKNOWN with " + field).isNotNull();
        }
        execute("INSERT INTO historical_date (historical_date_id, expression, form, created_at) VALUES ('" + ROW
                + "', 'x', 'NOT_INTERPRETED', now())");
        assertThat(failure("UPDATE historical_date SET p1_dual_year = 1721")).contains("historical_date_p1_parts");
        assertThat(failure("UPDATE historical_date SET p2_uncertain = true")).contains("historical_date_p2_parts");
    }

    @Test
    void wp1r2_aFormWithoutASecondPointKeepsNoGhostValues() throws Exception {
        SchemaMigrator.upTo(ds, "0025").migrate();
        execute("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_modifier, earliest_jdn,"
                + " latest_jdn, " + CONFIRMED_COLUMNS + ") VALUES ('" + ROW + "', 'x', 'POINT', 1847, 'EXACT', 1, 2, "
                + CONFIRMED_VALUES + ")");
        for (String ghost : List.of("p2_dual_year = 1849", "p2_uncertain = true", "p2_modifier = 'EXACT'", "p2_month = 3")) {
            assertThat(catchThrowable(() -> execute("UPDATE historical_date SET " + ghost))).as(ghost).isNotNull();
        }
        assertThat(query("SELECT conname FROM pg_constraint WHERE conname = 'historical_date_points_by_form'"))
                .containsExactly("historical_date_points_by_form");
    }

    @Test
    void wp1r2_upgradeFromV0024KeepsValidDatesUnchanged() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        execute("INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_month, p1_day, p1_modifier,"
                + " p1_dual_year, calendar, earliest_jdn, latest_jdn, " + CONFIRMED_COLUMNS + ") VALUES ('" + ROW
                + "', '12 Feb 1720/21', 'POINT', 1720, 2, 12, 'EXACT', 1721, 'JULIAN', 2349696, 2349696, " + CONFIRMED_VALUES + ")");
        execute("INSERT INTO historical_date (historical_date_id, expression, form, created_at) VALUES "
                + "(gen_random_uuid(), 'in the fifth year of the reign', 'NOT_INTERPRETED', now())");
        List<String> before = query("SELECT * FROM gas.historical_date ORDER BY 1");
        SchemaMigrator.MigrationReport report = SchemaMigrator.upTo(ds, "0025").migrate();
        assertThat(report.fromVersion()).isEqualTo("0024");
        assertThat(report.migrationsApplied()).isEqualTo(1);
        assertThat(query("SELECT * FROM gas.historical_date ORDER BY 1")).isEqualTo(before);
    }

    @Test
    void wp1r2_upgradeStopsVisiblyOnMalformedRowsAndChangesNothing() throws Exception {
        SchemaMigrator.upTo(ds, "0024").migrate();
        execute("INSERT INTO historical_date (historical_date_id, expression, form, p1_dual_year, created_at) VALUES ('"
                + ROW + "', 'orphan', 'NOT_INTERPRETED', 1721, now())");
        List<String> before = query("SELECT * FROM gas.historical_date ORDER BY 1");
        Throwable t = catchThrowable(() -> SchemaMigrator.upTo(ds, "0025").migrate());
        StringBuilder messages = new StringBuilder();
        for (Throwable c = t; c != null; c = c.getCause()) {
            messages.append(c.getMessage()).append('\n');
        }
        assertThat(messages.toString()).contains("V0025 stopped: 1 historical_date row(s)");
        assertThat(query("SELECT * FROM gas.historical_date ORDER BY 1")).as("nothing repaired or deleted").isEqualTo(before);
        assertThat(query("SELECT conname FROM pg_constraint WHERE conname = 'historical_date_points_by_form'")).isEmpty();
        assertThat(query("SELECT max(version) FROM gas.flyway_schema_history WHERE success")).containsExactly("0024");
    }

    // ---- WP2: People (V0026) -----------------------------------------------------------------------

    private static final String P1 = "a1000000-0000-4000-8000-000000000001";
    private static final String P2 = "a2000000-0000-4000-8000-000000000002";

    /** UP-004, UP-006: the accepted tables keep every byte; only the identifier series gains Persons. */
    @Test
    void wp2_aPopulatedDatabaseUpgradesAndNoPersonIsMadeFromExistingText() throws Exception {
        SchemaMigrator.upTo(ds, "0023").migrate();
        seedPhase3();
        SchemaMigrator.upTo(ds, "0025").migrate();
        execute("INSERT INTO historical_date (historical_date_id, expression, form, created_at) VALUES ('" + ROW + "', '1847', 'NOT_INTERPRETED', now())");
        List<String> accepted = new ArrayList<>(query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas'"
                + " AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY 1"));
        Map<String, List<String>> before = snapshot(accepted);

        SchemaMigrator to26 = SchemaMigrator.upTo(ds, "0026");
        SchemaMigrator.MigrationReport report = to26.migrate();
        assertThat(report.fromVersion()).isEqualTo("0025");
        assertThat(report.migrationsApplied()).isEqualTo(1);
        assertThat(new PostMigrationValidator(ds, to26).validate()).isEmpty();

        Map<String, List<String>> after = snapshot(accepted);
        List<String> series = new ArrayList<>(after.get("friendly_id_series"));
        series.removeAll(before.get("friendly_id_series"));
        assertThat(series).singleElement().asString().startsWith("person|P|5|friendly_id_seq_person");
        assertThat(after.get("friendly_id_series")).containsAll(before.get("friendly_id_series"));
        before.remove("friendly_id_series");
        after.remove("friendly_id_series");
        assertThat(after).as("every other accepted table is byte-identical").isEqualTo(before);
        List<String> added = new ArrayList<>(query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' ORDER BY 1"));
        added.removeAll(accepted);
        added.remove("flyway_schema_history");
        assertThat(added).containsExactly("person", "person_identity_proposal", "person_name", "person_relationship");
        for (String t : added) {
            assertThat(query("SELECT count(*) FROM gas." + t)).as(t).containsExactly("0");
        }
        assertThat(query("SELECT cycle FROM pg_sequences WHERE schemaname = 'gas' AND sequencename = 'friendly_id_seq_person'")).containsExactly("f");
    }

    /** What a Person does not have: sex (D4-22), a birth or death date (D4-07), a merged state (D4-09). */
    @Test
    void wp2_aPersonHasNoFieldThatTheArchiveWouldHaveToGuess() throws Exception {
        SchemaMigrator.upTo(ds, "0026").migrate();
        assertThat(query("SELECT column_name FROM information_schema.columns WHERE table_schema = 'gas' AND table_name = 'person' ORDER BY ordinal_position"))
                .containsExactly("person_id", "friendly_number", "display_name_id", "living_status", "note", "restriction", "lifecycle", "deleted_at",
                        "deleted_by", "created_at", "created_by", "row_version");
        execute("INSERT INTO person (person_id, friendly_number, created_at) VALUES ('" + P1 + "', 1, now())");
        assertThat(query("SELECT living_status, restriction, lifecycle FROM gas.person")).containsExactly("UNKNOWN|NORMAL|ACTIVE");
        assertThat(failure("UPDATE person SET lifecycle = 'MERGED_INTO'")).contains("person_lifecycle_check");
    }

    @Test
    void wp2_theDatabaseRefusesWhatTheRulesExclude() throws Exception {
        SchemaMigrator.upTo(ds, "0026").migrate();
        execute("INSERT INTO person (person_id, friendly_number, created_at) VALUES ('" + P1 + "', 1, now()), ('" + P2 + "', 2, now())");
        execute("INSERT INTO person_name (person_name_id, person_id, name_as_written, sequence_number, created_at) VALUES ('" + ROW + "', '" + P1
                + "', 'Ann Example', 1, now())");
        assertThat(failure("UPDATE person SET display_name_id = '" + ROW + "' WHERE person_id = '" + P2 + "'")).contains("person_display_name_is_own");
        assertThat(failure("UPDATE person SET lifecycle = 'DELETED'")).contains("check");
        assertThat(failure("UPDATE person SET friendly_number = 9 WHERE person_id = '" + P1 + "'")).contains("Immutable");
        assertThat(failure("UPDATE person_name SET person_id = '" + P2 + "'")).contains("Immutable");
        assertThat(failure("UPDATE person_name SET name_as_written = ' '")).contains("name_as_written");
        String relate = "INSERT INTO person_relationship (relationship_id, relationship_type, person_a_id, person_b_id, parentage_qualifier, created_at)"
                + " VALUES (gen_random_uuid(), ";
        assertThat(failure(relate + "'SPOUSE', '" + P1 + "', '" + P1 + "', NULL, now())")).contains("person_relationship_not_to_self");
        assertThat(failure(relate + "'SPOUSE', '" + P1 + "', '" + P2 + "', 'STEP', now())")).contains("only for parentage");
        assertThat(failure(relate + "'PARENT_CHILD', '" + P1 + "', '" + P2 + "', NULL, now())")).contains("only for parentage");
        execute(relate + "'PARENT_CHILD', '" + P1 + "', '" + P2 + "', 'UNSPECIFIED', now())");
        execute(relate + "'PARENT_CHILD', '" + P1 + "', '" + P2 + "', 'UNSPECIFIED', now())");
        assertThat(failure("UPDATE person_relationship SET relationship_type = 'SPOUSE', parentage_qualifier = NULL")).contains("Immutable");
        String decide = "INSERT INTO person_identity_proposal (proposal_id, person_low_id, person_high_id, state, proposed_at, created_at)"
                + " VALUES (gen_random_uuid(), ";
        assertThat(failure(decide + "'" + P2 + "', '" + P1 + "', 'PROPOSED', now(), now())")).contains("person_identity_pair_order");
        assertThat(failure(decide + "'" + P1 + "', '" + P2 + "', 'RESOLVED', now(), now())")).contains("person_identity_state_attribution");
        assertThat(failure(decide + "'" + P1 + "', '" + P2 + "', 'REJECTED', now(), now())")).contains("begins as PROPOSED or RESOLVED");
        execute(decide + "'" + P1 + "', '" + P2 + "', 'PROPOSED', now(), now())");
        assertThat(failure(decide + "'" + P1 + "', '" + P2 + "', 'PROPOSED', now(), now())")).contains("person_identity_one_open_per_pair");
        for (String t : List.of("person", "person_name", "person_relationship", "person_identity_proposal")) {
            assertThat(failure("DELETE FROM " + t)).as(t).contains("cannot be removed");
            assertThat(failure("TRUNCATE " + t + " CASCADE")).as(t).contains("cannot be removed");
        }
    }

    /** ADR-0009: a migration that fails leaves the database as it was, and can be run again. */
    @Test
    void wp2_aFailedUpgradeChangesNothing() throws Exception {
        SchemaMigrator.upTo(ds, "0025").migrate();
        execute("CREATE TABLE person_identity_proposal (in_the_way integer)");
        assertThat(catchThrowable(() -> SchemaMigrator.upTo(ds, "0026").migrate())).isNotNull();
        assertThat(query("SELECT to_regclass('gas.person') IS NULL, to_regclass('gas.friendly_id_seq_person') IS NULL,"
                + " (SELECT count(*) FROM gas.friendly_id_series WHERE object_type = 'person')")).containsExactly("t|t|0");
        assertThat(query("SELECT max(version) FROM gas.flyway_schema_history WHERE success")).containsExactly("0025");
        execute("DROP TABLE person_identity_proposal");
        SchemaMigrator.upTo(ds, "0026").migrate();
        assertThat(query("SELECT max(version) FROM gas.flyway_schema_history WHERE success")).containsExactly("0026");
    }

    // ---- WP3: Places (V0027) -----------------------------------------------------------------------

    /** UP-004, UP-006: People and everything before them keep every byte, and no Place comes from a name or a jurisdiction text. */
    @Test
    void wp3_aPopulatedDatabaseUpgradesAndNoPlaceIsMadeFromExistingText() throws Exception {
        SchemaMigrator.upTo(ds, "0023").migrate();
        seedPhase3();
        SchemaMigrator.upTo(ds, "0026").migrate();
        execute("INSERT INTO historical_date (historical_date_id, expression, form, created_at) VALUES ('" + ROW + "', '1838', 'NOT_INTERPRETED', now())");
        execute("INSERT INTO person (person_id, friendly_number, note, created_at) VALUES ('" + P1 + "', 1, 'of Frederick County, Virginia', now())");
        execute("INSERT INTO person_name (person_name_id, person_id, name_as_written, valid_from_date_id, sequence_number, created_at)"
                + " VALUES (gen_random_uuid(), '" + P1 + "', 'Ann of Millbrook', '" + ROW + "', 1, now())");
        execute("INSERT INTO place_type (code, label, category) VALUES ('TOWN', 'Town', 'LOCALITY')");
        List<String> accepted = new ArrayList<>(query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas'"
                + " AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY 1"));
        Map<String, List<String>> before = snapshot(accepted);

        SchemaMigrator to27 = SchemaMigrator.upTo(ds, "0027");
        SchemaMigrator.MigrationReport report = to27.migrate();
        assertThat(report.fromVersion()).isEqualTo("0026");
        assertThat(report.migrationsApplied()).isEqualTo(1);
        assertThat(new PostMigrationValidator(ds, to27).validate()).isEmpty();

        Map<String, List<String>> after = snapshot(accepted);
        List<String> series = new ArrayList<>(after.get("friendly_id_series"));
        series.removeAll(before.get("friendly_id_series"));
        assertThat(series).singleElement().asString().startsWith("place|PL|5|friendly_id_seq_place");
        assertThat(after.get("friendly_id_series")).containsAll(before.get("friendly_id_series"));
        before.remove("friendly_id_series");
        after.remove("friendly_id_series");
        assertThat(after).as("every other accepted table is byte-identical").isEqualTo(before);
        assertThat(query("SELECT jurisdiction_text FROM gas.source")).containsExactly("County of Frederick");
        List<String> added = new ArrayList<>(query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' ORDER BY 1"));
        added.removeAll(accepted);
        added.remove("flyway_schema_history");
        assertThat(added).containsExactly("jurisdiction_link", "place", "place_name");
        for (String t : added) {
            assertThat(query("SELECT count(*) FROM gas." + t)).as(t).containsExactly("0");
        }
        assertThat(query("SELECT cycle FROM pg_sequences WHERE schemaname = 'gas' AND sequencename = 'friendly_id_seq_place'")).containsExactly("f");
    }

    @Test
    void wp3_theDatabaseRefusesWhatTheRulesExclude() throws Exception {
        SchemaMigrator.upTo(ds, "0027").migrate();
        execute("INSERT INTO place (place_id, friendly_number, created_at) VALUES ('" + P1 + "', 1, now()), ('" + P2 + "', 2, now())");
        assertThat(query("SELECT DISTINCT place_type, latitude, note, lifecycle FROM gas.place")).as("nothing is required").containsExactly("null|null|null|ACTIVE");
        execute("INSERT INTO place_name (place_name_id, place_id, name_as_written, sequence_number, created_at) VALUES ('" + ROW + "', '" + P1
                + "', 'Millbrook', 1, now())");
        assertThat(failure("UPDATE place SET display_name_id = '" + ROW + "' WHERE place_id = '" + P2 + "'")).contains("place_display_name_is_own");
        assertThat(failure("UPDATE place SET latitude = 39.1")).contains("place_coordinates_together");
        assertThat(failure("UPDATE place SET precision_note = 'exact'")).contains("place_precision_of_coordinates");
        assertThat(failure("UPDATE place SET latitude = 90.1, longitude = 0")).contains("place_latitude_check");
        assertThat(failure("UPDATE place SET latitude = 0, longitude = 'NaN'")).contains("place_longitude_check");
        assertThat(failure("UPDATE place SET place_type = 'NOWHERE'")).contains("place_place_type_fkey");
        assertThat(failure("UPDATE place SET lifecycle = 'MERGED_INTO'")).contains("place_lifecycle_check");
        assertThat(failure("UPDATE place SET lifecycle = 'DELETED'")).contains("check");
        assertThat(failure("UPDATE place SET friendly_number = 9 WHERE place_id = '" + P1 + "'")).contains("Immutable");
        assertThat(failure("UPDATE place_name SET place_id = '" + P2 + "'")).contains("Immutable");
        assertThat(failure("UPDATE place_name SET name_as_written = ' '")).contains("name_as_written");
        String link = "INSERT INTO jurisdiction_link (jurisdiction_link_id, place_id, jurisdiction_place_id, jurisdiction_kind, created_at)"
                + " VALUES (gen_random_uuid(), ";
        assertThat(failure(link + "'" + P1 + "', '" + P1 + "', 'CIVIL', now())")).contains("jurisdiction_link_not_to_self");
        assertThat(failure(link + "'" + P1 + "', '" + P2 + "', 'FORMED_FROM', now())")).contains("jurisdiction_kind_check");
        execute(link + "'" + P1 + "', '" + P2 + "', 'CIVIL', now())");
        execute(link + "'" + P1 + "', '" + P2 + "', 'CIVIL', now())");
        execute(link + "'" + P2 + "', '" + P1 + "', 'CIVIL', now())");
        assertThat(query("SELECT DISTINCT basis, lifecycle FROM gas.jurisdiction_link")).as("equal links and a cycle are stored").containsExactly("UNKNOWN|ACTIVE");
        assertThat(failure("UPDATE jurisdiction_link SET jurisdiction_place_id = '" + ROW + "' WHERE place_id = '" + P2 + "'")).contains("Immutable");
        assertThat(failure("UPDATE jurisdiction_link SET lifecycle = 'WITHDRAWN'")).contains("check");
        execute("UPDATE jurisdiction_link SET lifecycle = 'WITHDRAWN', withdrawn_at = now() WHERE place_id = '" + P2 + "'");
        assertThat(failure("UPDATE jurisdiction_link SET lifecycle = 'ACTIVE', withdrawn_at = NULL WHERE place_id = '" + P2 + "'")).contains("no longer changes");
        for (String t : List.of("place", "place_name", "jurisdiction_link")) {
            assertThat(failure("DELETE FROM " + t)).as(t).contains("cannot be removed");
            assertThat(failure("TRUNCATE " + t + " CASCADE")).as(t).contains("cannot be removed");
        }
    }

    /** ADR-0009: a migration that fails leaves the database as it was, and can be run again. */
    @Test
    void wp3_aFailedUpgradeChangesNothing() throws Exception {
        SchemaMigrator.upTo(ds, "0026").migrate();
        execute("CREATE TABLE jurisdiction_link (in_the_way integer)");
        assertThat(catchThrowable(() -> SchemaMigrator.upTo(ds, "0027").migrate())).isNotNull();
        assertThat(query("SELECT to_regclass('gas.place') IS NULL, to_regclass('gas.place_name') IS NULL, to_regclass('gas.friendly_id_seq_place') IS NULL,"
                + " (SELECT count(*) FROM gas.friendly_id_series WHERE object_type = 'place')")).containsExactly("t|t|t|0");
        assertThat(query("SELECT max(version) FROM gas.flyway_schema_history WHERE success")).containsExactly("0026");
        execute("DROP TABLE jurisdiction_link");
        SchemaMigrator.upTo(ds, "0027").migrate();
        assertThat(query("SELECT max(version) FROM gas.flyway_schema_history WHERE success")).containsExactly("0027");
    }

    // ---- helpers ---------------------------------------------------------------------------------

    /** points: "p1_year, p1_month, p1_day, p1_modifier"; second: p2_year or NULL; bounds: "earliest, latest". */
    private static String insert(String expression, String form, String points, String second, String bounds) {
        boolean confirmed = !form.equals("'NOT_INTERPRETED'");
        return "INSERT INTO historical_date (historical_date_id, expression, form, p1_year, p1_month, p1_day, p1_modifier,"
                + " p2_year, p2_modifier, earliest_jdn, latest_jdn, interpretation_origin, interpreted_expression,"
                + " confirmed_at, confirmed_by, created_at, created_by) VALUES (gen_random_uuid(), " + expression + ", " + form
                + ", " + points + ", " + second + ", " + (second.equals("NULL") ? "NULL" : "'EXACT'") + ", " + bounds + ", "
                + (confirmed ? "'RESEARCHER', " + expression + ", now(), '" + USER + "'" : "NULL, NULL, NULL, NULL")
                + ", now(), NULL)";
    }

    /** An accepted Phase 3 installation: user, volume, Files, Repository, Source, session, Record, Role, Citation. */
    private void seedPhase3() throws Exception {
        String[] sql = {
                "INSERT INTO storage_volume (volume_id, name, purpose, required) VALUES ('11111111-1111-4111-8111-111111111111', 'v', 'originals', true)",
                "INSERT INTO app_user (user_id, username, display_name, role, password_hash) VALUES ('" + USER + "', 'legacy', 'Legacy', 'ADMINISTRATOR', 'xxxxxxxxxxxxxxxxxxxx')",
                "INSERT INTO file_operation (operation_id, kind, state, actor_kind, actor_label, volume_id) VALUES ('22222222-2222-4222-8222-222222222221', 'INGEST', 'COMMITTED', 'SYSTEM', 'legacy', '11111111-1111-4111-8111-111111111111')",
                "INSERT INTO file_content (content_id, volume_id, byte_size, sha256, state, created_by_operation) VALUES ('44444444-4444-4444-8444-444444444441', '11111111-1111-4111-8111-111111111111', 3, decode(repeat('ab', 32), 'hex'), 'ACTIVE', '22222222-2222-4222-8222-222222222221')",
                "INSERT INTO archival_file (file_id, friendly_number, content_id, ingest_operation_id, original_filename, managed_filename, media_type, ingested_at, ingested_by) VALUES ('77777777-7777-4777-8777-777777777771', 1, '44444444-4444-4444-8444-444444444441', '22222222-2222-4222-8222-222222222221', 'a.tif', 'a.tif', 'image/tiff', now(), '" + USER + "')",
                "INSERT INTO repository (repository_id, friendly_number, name, created_at) VALUES ('a0000000-0000-4000-8000-000000000001', 1, 'County courthouse (invented)', now())",
                "INSERT INTO source (source_id, friendly_number, title, jurisdiction_text, created_at) VALUES ('b0000000-0000-4000-8000-000000000001', 1, 'Deed Book Q (invented)', 'County of Frederick', now())",
                "INSERT INTO capture_session (capture_session_id, friendly_number, title, created_at) VALUES ('50000000-0000-4000-8000-000000000001', 1, 'Courthouse visit', now())",
                "INSERT INTO file_capture_context (file_id, capture_session_id, sequence_number, added_at) VALUES ('77777777-7777-4777-8777-777777777771', '50000000-0000-4000-8000-000000000001', 1, now())",
                "INSERT INTO archival_record (record_id, friendly_number, source_id, record_date_text, filing_date_text, created_at) VALUES ('30000000-0000-4000-8000-000000000001', 1, 'b0000000-0000-4000-8000-000000000001', '12 Feb 1720/21', 'March 1721', now())",
                "INSERT INTO record_file (record_id, file_id, sequence_number, page_designation, linked_at) VALUES ('30000000-0000-4000-8000-000000000001', '77777777-7777-4777-8777-777777777771', 1, '227', now())",
                "INSERT INTO record_role (role_id, record_id, role_code, party_as_written, sequence_number, created_at) VALUES ('c0000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', 'GRANTOR', 'Robt. Andrews (invented)', 1, now()), ('c0000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001', 'GRANTEE', NULL, 2, now())",
                "INSERT INTO citation (citation_id, friendly_number, source_id, record_id, locator, created_at) VALUES ('d0000000-0000-4000-8000-000000000001', 1, 'b0000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', 'p. 227', now())"};
        for (String s : sql) {
            execute(s);
        }
    }

    private Map<String, List<String>> snapshot(List<String> tables) throws Exception {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String t : tables) {
            out.put(t, query("SELECT * FROM gas." + t + " ORDER BY 1"));
        }
        return out;
    }

    private void execute(String sql) throws Exception {
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("SET search_path = gas");
            st.execute(sql);
        }
    }

    private List<String> query(String sql) throws Exception {
        List<String> out = new ArrayList<>();
        try (Connection c = ds.getConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            int columns = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                StringBuilder row = new StringBuilder();
                for (int i = 1; i <= columns; i++) {
                    row.append(i > 1 ? "|" : "").append(rs.getString(i));
                }
                out.add(row.toString());
            }
        }
        return out;
    }

    private String failure(String sql) {
        Throwable t = catchThrowable(() -> execute(sql));
        assertThat(t).as(sql).isNotNull();
        StringBuilder sb = new StringBuilder();
        for (Throwable c = t; c != null; c = c.getCause()) {
            sb.append(c.getMessage()).append('\n');
        }
        return sb.toString();
    }
}
