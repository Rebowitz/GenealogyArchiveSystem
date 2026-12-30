package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.CommitFaults.Fault;
import org.genealogyarchive.data.ownership.Maintenance.Bootstrap;
import org.genealogyarchive.data.ownership.Maintenance.Maintain;
import org.genealogyarchive.data.ownership.Maintenance.Rebind;
import org.genealogyarchive.data.ownership.SyntheticMaintenanceHost.Killed;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Findings 94-01 and 94-02 (D4-46 Assignment 95), as their schedules look from outside. Only what the reviewed implementation
 * had as well is used here, so that this class can be run against it and shows there what was wrong.
 */
class C13CorrectionsIT {

    private static final java.nio.file.Path[] LATER = {C13Harness.PRODUCT, C13Harness.CONTROL, C13Harness.LATER};

    private C13Harness h;
    private C13Harness own;

    @AfterEach
    void tearDown() {
        if (own != null) {
            own.close();
        }
    }

    @AfterAll
    static void closeShared() {
        C13Harness.closeShared();
    }

    private void killAt(String action, Maintenance.Request request) {
        h.host.before = name -> {
            if (name.equals(action)) {
                throw new Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(request)).isInstanceOf(Killed.class);
        h.host.before = name -> { };
        h.host.calls.clear();
    }

    /** As the DBA, past the triggers that keep receipts as they are: what a restore, another program or a hand can leave. */
    private void tamper(String... statements) {
        try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
            s.execute("SET session_replication_role = 'replica'");
            for (String statement : statements) {
                assertThat(s.executeUpdate(statement)).as(statement).isPositive();
            }
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void assertNotReopened() {
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        assertThat(h.host.calls).as("nothing is done on the host").isEmpty();
    }

    // ---- 94-01 ------------------------------------------------------------------------------------------------------------

    /** The receipt and digest of the earlier maintenance are still there, and say nothing about this one. */
    @ParameterizedTest
    @ValueSource(strings = {"freeze", "commit closing the runtime role", "excludeProducers", "commit ENTER_OFFLINE"})
    void a95_01_anInterruptedEntryIsNotCompletedAsAnExit(String at) {
        h = C13Harness.ready();
        killAt(at, new Maintain());
        assertThat(h.mode()).isEqualTo("READY");
        boolean open = h.runtimeOpen();
        assertThat(open).isEqualTo(at.equals("freeze") || at.equals("commit closing the runtime role"));

        assertNotReopened();
        assertThat(h.runtimeOpen()).isEqualTo(open);

        h.run(new Maintain());
        assertThat(h.receipts()).as("a new attempt, entered and validated in full").containsExactly("ENTER_OFFLINE", "READY");
        assertThat(h.runtimeOpen()).isTrue();
    }

    @Test
    void a95_01_aCompletedExitIsNotRepeated() {
        h = C13Harness.ready();
        h.run(new Maintain());
        h.sql.sql("ALTER ROLE " + h.roles.runtimeRole() + " NOLOGIN").update();
        h.host.calls.clear();
        assertNotReopened();
        assertThat(h.runtimeOpen()).as("closed by someone since").isFalse();
    }

    /** Everything the database says is right: identities, receipt, digest, roles and privileges. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a95_01_aReadyCopyRestoredOnTheSameHostNeedsCompleteMaintenance(boolean exitPending) {
        h = C13Harness.ready();
        if (exitPending) {
            killAt("installLaunchArtifacts", new Maintain());
        } else {
            h.run(new Maintain());
            h.sql.sql("ALTER ROLE " + h.roles.runtimeRole() + " NOLOGIN").update();
        }
        h.host.calls.clear();
        h.db.replaceByRestoredCopy();
        h.sql.sql("REVOKE ALL ON DATABASE " + h.db.name() + " FROM PUBLIC").update();
        h.sql.sql("GRANT CONNECT ON DATABASE " + h.db.name() + " TO " + h.roles.adminRole() + ", " + h.roles.runtimeRole()).update();
        assertThat(h.mode()).isEqualTo("READY");

        assertNotReopened();
        assertThat(h.runtimeOpen()).isFalse();
        h.run(new Maintain());
        assertThat(h.runtimeOpen()).isTrue();
    }

    // ---- 94-02: outcome of a transition ---------------------------------------------------------------------------------------

    /** The receipt has the ID, attempt and kind that were attempted, the state is as expected, and yet it says something else. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "ENTER_OFFLINE       | old_attempt_id        | gen_random_uuid()",
            "READY               | ready_report_digest   | decode(repeat('ab', 32), 'hex')",
            "REBIND              | former_host_statement | 'something else'",
            "MIGRATED            | start_version         | '0025'",
            "ARCHIVE_INITIALIZED | operator_principal    | 'someone else'"})
    void a95_02_aReceiptWithOtherValuesUnderTheSameIdIsAContradiction(String kind, String column, String value) {
        boolean initialization = kind.equals("ARCHIVE_INITIALIZED");
        if (initialization) {
            own = C13Harness.fresh();
            h = own;
            killAt("commit ARCHIVE_INITIALIZED", new Bootstrap("Test Archive"));
        } else {
            h = C13Harness.ready();
        }
        String host = h.host.hostId;
        h.sql.sql("CREATE FUNCTION gas.interfere() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN NEW." + column + " := " + value + "; RETURN NEW; END $$").update();
        h.sql.sql("ALTER FUNCTION gas.interfere() OWNER TO " + h.roles.adminRole()).update();
        h.sql.sql("CREATE TRIGGER interfere BEFORE INSERT ON gas.maintenance_receipt FOR EACH ROW WHEN (NEW.kind = '" + kind
                + "') EXECUTE FUNCTION gas.interfere()").update();
        boolean[] lost = {false};
        h.faults = c -> {
            if (lost[0] || !h.host.transition.startsWith(kind)) {
                return Fault.NONE;
            }
            lost[0] = true;
            return Fault.ACKNOWLEDGMENT_LOST;
        };
        Maintenance.Request request = initialization ? new Bootstrap("Test Archive") : new Maintain();
        if (kind.equals("REBIND")) {
            h.host.hostId = "synthetic-new-host-" + UUID.randomUUID();
            request = new Rebind(h.host.installationId, host, "former host is off", "restored together");
        }
        Maintenance.Request asked = request;
        assertThatThrownBy(() -> h.run(asked, kind.equals("MIGRATED") ? LATER : new java.nio.file.Path[] {C13Harness.PRODUCT, C13Harness.CONTROL}))
                .isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Contradictory evidence");
        assertThat(lost[0]).isTrue();
        assertThat(h.runtimeOpen()).isFalse();
        assertThat(h.host.calls).doesNotContain("unfreeze", "installLaunchArtifacts");
        h.faults = c -> Fault.NONE;
        h.host.calls.clear();
        assertNotReopened();
    }

    // ---- 94-02: origin of an attempt -------------------------------------------------------------------------------------------

    @Test
    void a95_02_anOfflineAttemptIsContinuedOnlyWithTheReceiptOfItsBeginning() {
        h = C13Harness.ready();
        killAt("keepReport", new Maintain());
        String current = "attempt_id = (SELECT maintenance_attempt_id FROM gas.installation_state)";
        for (String damage : List.of(
                "DELETE FROM gas.maintenance_receipt WHERE kind = 'ENTER_OFFLINE' AND " + current,
                "UPDATE gas.maintenance_receipt SET old_attempt_id = gen_random_uuid() WHERE kind = 'ENTER_OFFLINE' AND " + current,
                "UPDATE gas.maintenance_receipt SET attempt_id = gen_random_uuid() WHERE kind = 'ENTER_OFFLINE' AND " + current,
                "UPDATE gas.maintenance_receipt SET archive_id = gen_random_uuid() WHERE kind = 'ENTER_OFFLINE' AND " + current,
                "INSERT INTO gas.maintenance_receipt SELECT (jsonb_populate_record(r, jsonb_build_object('receipt_id', gen_random_uuid(),"
                        + " 'attempt_id', (SELECT maintenance_attempt_id FROM gas.installation_state)))).* FROM gas.maintenance_receipt r WHERE kind = 'SEED'",
                "INSERT INTO gas.maintenance_receipt SELECT (jsonb_populate_record(r, jsonb_build_object('receipt_id', gen_random_uuid(),"
                        + " 'attempt_id', i.maintenance_attempt_id, 'old_attempt_id', i.maintenance_attempt_id))).*"
                        + " FROM gas.maintenance_receipt r, gas.installation_state i WHERE r.receipt_id = (SELECT receipt_id FROM gas.maintenance_receipt"
                        + " WHERE kind = 'READY' LIMIT 1)")) {
            tamper("CREATE TABLE public.before AS SELECT * FROM gas.maintenance_receipt", damage);
            assertThatThrownBy(() -> h.run(new Maintain())).as(damage).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Contradictory evidence");
            assertThat(h.host.calls).as("before any effect: " + damage).isEmpty();
            tamper("DELETE FROM gas.maintenance_receipt", "INSERT INTO gas.maintenance_receipt SELECT * FROM public.before");
            h.sql.sql("DROP TABLE public.before").update();
        }
        assertThat(h.mode()).isEqualTo("OFFLINE");
        h.run(new Maintain());
        assertThat(h.receipts()).as("the attempt is continued").containsExactly("ENTER_OFFLINE", "READY");
    }

    // ---- 94-02: checkpoints and history -----------------------------------------------------------------------------------------

    @Test
    void a95_02_aCheckpointAheadOfTheHistoryIsRefusedAndNeverTakenForOne() {
        h = C13Harness.ready();
        String ahead = "INSERT INTO gas.maintenance_receipt (receipt_id, attempt_id, kind, start_version, final_version, reconciled, database_identity,"
                + " operator_principal, checkpoint_statement, at) SELECT '00000000-0000-4000-8000-000000000095', maintenance_attempt_id, 'MIGRATED', '0026', '%s', false,"
                + " 'x', 'x', 'x', now() FROM gas.installation_state";
        String remove = "DELETE FROM gas.maintenance_receipt WHERE receipt_id = '00000000-0000-4000-8000-000000000095'";
        for (Map.Entry<String, String> damage : Map.of(ahead.formatted("0027"), remove, ahead.formatted("0099"), remove,
                "UPDATE gas.maintenance_receipt SET final_version = '0027' WHERE kind = 'SEED'",
                "UPDATE gas.maintenance_receipt SET final_version = '0026' WHERE kind = 'SEED'").entrySet()) {
            tamper(damage.getKey());
            // 0027 is pending: once it is applied, the claim made in advance would look true.
            assertThatThrownBy(() -> h.run(new Maintain(), LATER)).as(damage.getKey()).isInstanceOf(MaintenanceRefused.class)
                    .hasMessageContaining("Contradictory evidence");
            assertThat(h.host.calls).as("before any effect").isEmpty();
            assertThat(h.sql.sql("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '0027'").query(Long.class).single()).isZero();
            tamper(damage.getValue());
        }
        assertThat(h.runtimeOpen()).isTrue();
        h.run(new Maintain());
    }

    /** A gap in the receipts, not in the history, is what reconciliation is for (s.7.3). */
    @Test
    void a95_02_anAbsentCheckpointIsReconciledFromTheHistory() {
        own = C13Harness.fresh();
        h = own;
        h.run(new Bootstrap("Test Archive"));
        h.host.before = name -> {
            if (name.equals("commit MIGRATED")) {
                throw new Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain(), LATER)).isInstanceOf(Killed.class);
        assertThat(h.receipts()).doesNotContain("MIGRATED");
        h.host.before = name -> { };
        h.run(new Maintain(), LATER);
        assertThat(h.receipts().subList(3, h.receipts().size())).containsExactly("ENTER_OFFLINE", "MIGRATED", "READY");
        assertThat(h.sql.sql("SELECT start_version || ' ' || final_version || ' ' || reconciled FROM gas.maintenance_receipt WHERE kind = 'MIGRATED'")
                .query(String.class).single()).isEqualTo("0026 0027 true");
    }

    /** With 0027 pending the schema is BEHIND, which by itself says nothing about what was applied. */
    @Test
    void a95_02_aSchemaBehindWhoseAppliedPartIsWrongRefusesBeforeAnyEffect() {
        h = C13Harness.ready();
        String rank = "UPDATE gas.flyway_schema_history SET installed_rank = %d WHERE version = '%s'";
        int seven = h.sql.sql("SELECT installed_rank FROM gas.flyway_schema_history WHERE version = '0007'").query(Integer.class).single();
        tamper("CREATE TABLE public.kept AS SELECT * FROM gas.flyway_schema_history WHERE version = '0007'");
        for (List<List<String>> damage : List.of(
                List.of(List.of("UPDATE gas.flyway_schema_history SET checksum = checksum + 1 WHERE version = '0007'"),
                        List.of("UPDATE gas.flyway_schema_history SET checksum = checksum - 1 WHERE version = '0007'")),
                List.of(List.of("DELETE FROM gas.flyway_schema_history WHERE version = '0007'"),
                        List.of("INSERT INTO gas.flyway_schema_history SELECT * FROM public.kept")),
                List.of(List.of(rank.formatted(900, "0007"), rank.formatted(seven, "0008"), rank.formatted(seven + 1, "0007")),
                        List.of(rank.formatted(900, "0007"), rank.formatted(seven + 1, "0008"), rank.formatted(seven, "0007"))))) {
            tamper(damage.get(0).toArray(String[]::new));
            assertThatThrownBy(() -> h.run(new Maintain(), LATER)).as(damage.get(0).toString()).isInstanceOf(MaintenanceRefused.class)
                    .hasMessageContaining("The schema is INVALID");
            assertThat(h.host.calls).as("before any effect: " + damage.get(0)).isEmpty();
            assertThat(h.mode()).isEqualTo("READY");
            assertThat(h.runtimeOpen()).isTrue();
            tamper(damage.get(1).toArray(String[]::new));
        }
        h.sql.sql("DROP TABLE public.kept").update();
        h.run(new Maintain());
    }

    /** What was valid at the first look and is not under exclusion is seen there. */
    @Test
    void a95_02_theAppliedPartIsValidatedAgainUnderExclusion() {
        h = C13Harness.ready();
        h.host.before = name -> {
            if (name.equals("excludeProducers")) {
                tamper("UPDATE gas.flyway_schema_history SET checksum = checksum + 1 WHERE version = '0007'");
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain(), LATER)).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("The schema is INVALID");
        h.host.before = name -> { };
        assertThat(h.receipts()).as("not even OFFLINE").isEmpty();
        assertThat(h.runtimeOpen()).isFalse();
        tamper("UPDATE gas.flyway_schema_history SET checksum = checksum - 1 WHERE version = '0007'");
        h.run(new Maintain());
        assertThat(h.runtimeOpen()).isTrue();
    }
}
