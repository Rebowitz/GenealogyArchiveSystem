package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.CommitFaults.Fault;
import org.genealogyarchive.data.ownership.Maintenance.Bootstrap;
import org.genealogyarchive.data.ownership.Maintenance.Completed;
import org.genealogyarchive.data.ownership.Maintenance.Maintain;
import org.genealogyarchive.data.ownership.Maintenance.Rebind;
import org.genealogyarchive.data.ownership.Maintenance.Transition;
import org.genealogyarchive.data.ownership.SyntheticMaintenanceHost.Killed;
import org.genealogyarchive.migration.MigrationCorpus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C13 (D4-46 Assignment 93): offline maintenance on real PostgreSQL, with the adopted roles, in disposable
 * databases. The host is synthetic, so nothing here shows that a platform excludes a process or a service.
 */
class C13MaintenanceIT {

    private static final Bootstrap BOOTSTRAP = new Bootstrap("Test Archive");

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

    private void fresh() {
        own = C13Harness.fresh();
        h = own;
    }

    @Test
    void c13_01_bootstrapReachesReadyInTheOrderOfTheProtocol() throws Exception {
        fresh();
        Completed c = h.run(BOOTSTRAP);

        assertThat(h.receipts()).containsExactly("SEED", "ARCHIVE_INITIALIZED", "READY");
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.host.expectedArchiveId).isEqualTo(c.archiveId());
        assertThat(h.sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single()).isEqualTo(c.archiveId());
        String digest = MigrationCorpus.sha256(c.report().getBytes(StandardCharsets.UTF_8));
        assertThat(h.host.reports).containsEntry(digest, c.report());
        assertThat(h.sql.sql("SELECT encode(ready_report_digest, 'hex') FROM gas.installation_state").query(String.class).single()).isEqualTo(digest);
        assertThat(h.sql.sql("SELECT archive_state || ' ' || start_version || ' ' || final_version FROM gas.maintenance_receipt WHERE kind = 'SEED'")
                .query(String.class).single()).isEqualTo("PRISTINE none 0026");
        assertThat(h.host.calls).containsExactly("freeze", "excludeProducers", "checkpoint", "checkpoint",
                "commit ARCHIVE_INITIALIZED", "configureExpectedArchive", "commit granting the adopted privileges", "keepReport",
                "commit READY", "installLaunchArtifacts", "configureRuntimeCredential", "commit opening the runtime role", "unfreeze");
        try (Connection runtime = h.connectAsRuntime()) {
            assertThat(runtime.isValid(5)).isTrue();
        }
    }

    @Test
    void c13_02_aLaterMaintenanceIsANewAttemptAndNothingInitializesTheArchiveAgain() {
        h = C13Harness.ready();
        UUID archive = h.host.expectedArchiveId;
        UUID former = h.sql.sql("SELECT maintenance_attempt_id FROM gas.installation_state").query(UUID.class).single();
        Completed second = h.run(new Maintain());

        assertThat(second.attemptId()).isNotEqualTo(former);
        assertThat(second.archiveId()).isEqualTo(archive);
        assertThat(h.receipts()).containsExactly("ENTER_OFFLINE", "READY");
        int calls = h.host.calls.size();
        for (var request : List.of(BOOTSTRAP, new Transition(archive))) {
            assertThatThrownBy(() -> h.run(request)).isInstanceOf(MaintenanceRefused.class);
        }
        UUID configured = h.host.expectedArchiveId;
        h.host.expectedArchiveId = UUID.randomUUID();
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Archive ID");
        h.host.expectedArchiveId = null;
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class);
        assertThatThrownBy(() -> h.run(BOOTSTRAP)).isInstanceOf(MaintenanceRefused.class);
        h.host.expectedArchiveId = configured;
        assertThat(h.host.calls).as("refused before any effect").hasSize(calls);
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.runtimeOpen()).isTrue();
        assertThat(h.archives()).isEqualTo(1);
    }

    /** One installation, killed at the first action, continued and killed at the next one, and so on until a run completes. */
    @Test
    void c13_03_maintenanceKilledAtAnyActionContinuesFromWhatIsThere() {
        fresh();
        killedEverywhere(BOOTSTRAP, () -> assertThat(h.receipts()).containsExactly("SEED", "ARCHIVE_INITIALIZED", "READY"));
        UUID archive = h.host.expectedArchiveId;

        h.host.calls.clear();
        killedEverywhere(new Maintain(), () -> assertThat(h.receipts().subList(3, h.receipts().size())).containsExactly("ENTER_OFFLINE", "READY"));

        assertThat(h.sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single()).isEqualTo(archive);
        assertThat(h.archives()).isEqualTo(1);
    }

    private void killedEverywhere(Maintenance.Request request, Runnable receipts) {
        Set<String> killedAt = new TreeSet<>();
        Consumer<String> kill = name -> {
            if (killedAt.add(name)) {
                throw new Killed(name);
            }
        };
        for (int i = 0; ; i++) {
            assertThat(i).as("ends").isLessThan(30);
            h.host.before = kill;
            try {
                // Once READY is committed only the reopening is left, which validates and decides nothing again.
                if (h.mode().equals("READY") && killedAt.contains("commit READY")) {
                    h.reopen();
                } else {
                    h.run(request);
                }
                break;
            } catch (Killed e) {
                boolean ready = h.mode().equals("READY");
                boolean beforeEntry = !killedAt.contains("commit ENTER_OFFLINE") && request instanceof Maintain;
                if (!ready || h.host.calls.contains("commit READY")) {
                    assertThat(h.runtimeOpen() && !ready).as("open though not READY, at " + e.getMessage()).isFalse();
                }
                assertThat(ready).as("READY at " + e.getMessage()).isEqualTo(beforeEntry || h.host.calls.contains("commit READY")
                        || request instanceof Maintain && e.getMessage().endsWith("commit ENTER_OFFLINE"));
                assertThat(h.host.calls).as("services stay frozen").doesNotContain("unfreeze");
            }
        }
        h.host.before = name -> { };
        assertThat(killedAt).contains("freeze", "excludeProducers", "keepReport", "commit READY", "commit opening the runtime role", "unfreeze");
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.runtimeOpen()).isTrue();
        receipts.run();
    }

    /** s.7.4: every administrative transaction, and two migrations, end without an answer once. */
    @ParameterizedTest
    @EnumSource(value = Fault.class, names = "NONE", mode = EnumSource.Mode.EXCLUDE)
    void c13_04_anUnconfirmedCommitIsDecidedByItsEvidenceOnceItsSessionHasEnded(Fault fault) throws Exception {
        fresh();
        Set<String> faulted = new TreeSet<>();
        h.faults = c -> {
            String what;
            try (var s = c.createStatement();
                 var rs = s.executeQuery("SELECT to_regclass('gas.flyway_schema_history') IS NOT NULL")) {
                rs.next();
                String version = null;
                if (rs.getBoolean(1)) {
                    try (var v = s.executeQuery("SELECT max(version) FROM gas.flyway_schema_history")) {
                        v.next();
                        version = v.getString(1);
                    }
                }
                what = h.host.transition.isEmpty() || "0027".equals(version) && h.receipts().stream().noneMatch("MIGRATED"::equals)
                        && !h.host.transition.startsWith("MIGRATED") ? "migration " + version : h.host.transition.replaceAll(" (of|to) .*", "");
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
            return !what.startsWith("migration") || Set.of("migration 0010", "migration 0026", "migration 0027").contains(what)
                    ? faulted.add(what) ? fault : Fault.NONE : Fault.NONE;
        };

        Completed bootstrap = h.run(BOOTSTRAP);
        assertThat(h.receipts()).containsExactly("SEED", "ARCHIVE_INITIALIZED", "READY");
        UUID archive = bootstrap.archiveId();

        faulted.remove("READY");
        faulted.remove("opening the runtime role");
        h.run(new Maintain(), C13Harness.PRODUCT, C13Harness.CONTROL, C13Harness.LATER);
        assertThat(h.receipts().subList(3, 6)).containsExactly("ENTER_OFFLINE", "MIGRATED", "READY");
        assertThat(h.sql.sql("SELECT start_version || ' ' || final_version || ' ' || reconciled FROM gas.maintenance_receipt WHERE kind = 'MIGRATED'")
                .query(String.class).single()).as("the history was reconciled, not the run's own word").isEqualTo("0026 0027 true");

        h.host.hostId = "synthetic-new-host";
        h.run(new Rebind(h.host.installationId, "synthetic-test-host", "former host is off", "restored together"),
                C13Harness.PRODUCT, C13Harness.CONTROL, C13Harness.LATER);
        assertThat(h.receipts().subList(6, h.receipts().size())).containsExactly("ENTER_OFFLINE", "REBIND", "READY");

        assertThat(faulted).contains("migration 0010", "migration 0026", "migration 0027", "ARCHIVE_INITIALIZED", "READY", "ENTER_OFFLINE", "MIGRATED",
                "REBIND", "granting the adopted privileges", "opening the runtime role", "closing the runtime role");
        assertThat(h.sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single()).isEqualTo(archive);
        assertThat(h.sql.sql("SELECT count(*) FROM gas.change_history WHERE object_id = (SELECT archive_id FROM gas.archive_instance)").query(Long.class).single())
                .as("initialized once").isEqualTo(1);
    }

    /** Neither the disappearance of the connection nor a later look decides; the next run does, after draining the session. */
    @Test
    void c13_05_withoutProofThatTheSessionEndedNothingIsDecided() {
        h = C13Harness.ready();
        List<String> before = h.receipts();
        h.faults = c -> {
            if (!h.host.transition.startsWith("ENTER_OFFLINE")) {
                return Fault.NONE;
            }
            h.lastConnections.unreachable = true;
            return Fault.REQUEST_LOST_SESSION_REMAINS;
        };
        List<Connection> left = new ArrayList<>();
        assertThatThrownBy(() -> {
            try {
                h.run(new Maintain());
            } finally {
                left.addAll(h.lastConnections.remaining);
            }
        }).isInstanceOf(MaintenanceRefused.Undecided.class);
        assertThat(h.receipts()).isEqualTo(before);
        assertThat(h.runtimeOpen()).as("stays closed").isFalse();

        h.faults = c -> Fault.NONE;
        h.run(new Maintain());
        assertThat(h.receipts().subList(before.size(), h.receipts().size())).containsExactly("ENTER_OFFLINE", "READY");
        assertThat(left).hasSize(1);
    }

    @Test
    void c13_06_aRuntimeSessionIsEndedWithItsOpenWorkAndNoNewOneIsAccepted() throws Exception {
        h = C13Harness.ready();
        try (Connection runtime = h.connectAsRuntime(); var s = runtime.createStatement()) {
            runtime.setAutoCommit(false);
            s.execute("UPDATE gas.archive_instance SET archive_name = 'written by open work'");
            boolean[] refused = {false};
            h.host.before = name -> {
                if (name.equals("excludeProducers")) {
                    assertThatThrownBy(() -> h.connectAsRuntime().close()).isInstanceOf(SQLException.class).hasMessageContaining("not permitted to log in");
                    refused[0] = true;
                }
            };
            h.run(new Maintain());
            assertThat(refused[0]).isTrue();
            assertThatThrownBy(() -> s.execute("SELECT 1")).isInstanceOf(SQLException.class);
        }
        assertThat(h.sql.sql("SELECT archive_name FROM gas.archive_instance").query(String.class).single()).isEqualTo("Test Archive");
        assertThat(h.sql.sql("SELECT exclusion_statement FROM gas.maintenance_receipt WHERE kind = 'ENTER_OFFLINE' ORDER BY at DESC LIMIT 1").query(String.class).single())
                .contains("ended [PID ").contains(h.roles.runtimeRole());
    }

    @Test
    void c13_07_sessionsThatAreNotTheRuntimesRefuseMaintenanceAndAreNeverEnded() throws Exception {
        h = C13Harness.ready();
        List<String> before = h.receipts();
        try (Connection dba = h.db.connectAsDba()) {
            assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("may not end");
            assertThat(dba.isValid(5)).isTrue();
        }
        // The administrative role's own sessions are ended only if this tool recorded them.
        try (Connection admin = h.connectAsAdmin()) {
            assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("may not end");
            assertThat(admin.isValid(5)).isTrue();
        }
        assertThat(h.receipts()).isEqualTo(before);
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.runtimeOpen()).isFalse();
    }

    @Test
    void c13_07_aRuntimeRoleInUseInAnotherDatabaseRefusesBeforeAnyEffect() throws Exception {
        h = C13Harness.ready();
        try (var other = org.genealogyarchive.testsupport.TestDatabase.createFresh();
             Connection elsewhere = DriverManager.getConnection(other.url(), h.roles.runtimeRole(), h.db.password())) {
            assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("another database");
            assertThat(elsewhere.isValid(5)).isTrue();
        }
        assertThat(h.host.calls).isEmpty();
        assertThat(h.runtimeOpen()).isTrue();
    }

    @Test
    void c13_07_aPreparedTransactionRefusesAndStays() throws Exception {
        h = C13Harness.ready();
        String gid = h.db.name();
        try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
            var rs = s.executeQuery("SHOW max_prepared_transactions");
            rs.next();
            org.junit.jupiter.api.Assumptions.assumeTrue(rs.getInt(1) > 0, "the server allows no prepared transaction, so there cannot be one");
            s.execute("BEGIN; UPDATE gas.archive_instance SET archive_name = 'prepared'; PREPARE TRANSACTION '" + gid + "'");
            try {
                c.close();
                assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Prepared");
                assertThat(h.sql.sql("SELECT count(*) FROM pg_prepared_xacts WHERE gid = :g").param("g", gid).query(Long.class).single()).isEqualTo(1);
            } finally {
                h.sql.sql("ROLLBACK PREPARED '" + gid + "'").update();
            }
        }
    }

    @Test
    void c13_08_missingExclusionEvidenceChangesNothing() {
        h = C13Harness.ready();
        List<String> before = h.receipts();
        h.host.exclusionStatement = " ";
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("exclusion");
        h.host.exclusionStatement = "claimed";
        h.host.fenceProblem = "held by another process";
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("fence");
        h.host.fenceProblem = null;
        h.host.freezeStatement = null;
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("freeze");
        assertThat(h.receipts()).isEqualTo(before);
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.runtimeOpen()).as("no reopening without completing").isFalse();
    }

    @Test
    void c13_08_aFenceLostLaterPreventsReady() {
        h = C13Harness.ready();
        h.host.before = name -> {
            if (name.equals("commit READY")) {
                h.host.fenceProblem = "lost";
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain())).hasMessageContaining("fence");
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(h.receipts()).last().isEqualTo("ENTER_OFFLINE");
        assertThat(h.runtimeOpen()).isFalse();
    }

    @Test
    void c13_08_aSessionThatAppearsBeforeReadyPreventsIt() throws Exception {
        h = C13Harness.ready();
        List<Connection> late = new ArrayList<>();
        h.host.before = name -> {
            if (name.equals("keepReport")) {
                try {
                    late.add(h.connectAsAdmin());
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Other sessions");
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(late.get(0).isValid(5)).isTrue();
        late.get(0).close();
    }

    /** s.9.2: a mode that merely looks right is not success. */
    @Test
    void c13_09_readyWithoutItsReceiptIsNeitherReopenedNorAccepted() {
        h = C13Harness.ready();
        h.host.before = name -> {
            if (name.equals("commit READY")) {
                throw new Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(Killed.class);
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not READY");
        h.sql.sql("UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = decode(repeat('ab', 32), 'hex')").update();
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not READY");
        assertThat(h.runtimeOpen()).isFalse();
        assertThat(h.host.calls).doesNotContain("unfreeze");
    }

    @Test
    void c13_09_aReceiptOfAnotherStateIsAContradictionAndStops() {
        fresh();
        h.run(BOOTSTRAP);
        h.faults = c -> {
            if (!h.host.transition.startsWith("READY")) {
                return Fault.NONE;
            }
            h.host.transition = "";
            return Fault.ACKNOWLEDGMENT_LOST;
        };
        // Someone changes the state between the lost answer and the look at the evidence.
        h.host.before = name -> { };
        h.sql.sql("""
                CREATE FUNCTION gas.interfere() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN NEW.host_id := 'someone else'; RETURN NEW; END $$
                """).update();
        // As one of the schema's own: a function of anyone else is refused before READY is attempted (94-04).
        h.sql.sql("ALTER FUNCTION gas.interfere() OWNER TO " + h.roles.adminRole()).update();
        h.sql.sql("CREATE TRIGGER interfere BEFORE UPDATE ON gas.installation_state FOR EACH ROW WHEN (NEW.mode = 'READY') EXECUTE FUNCTION gas.interfere()").update();
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Contradictory evidence");
        assertThat(h.runtimeOpen()).isFalse();
    }

    @Test
    void c13_10_aRebindingNeedsTheExactFormerBindingAndHappensOnce() {
        h = C13Harness.ready();
        UUID archive = h.host.expectedArchiveId;
        String installation = h.host.installationId;
        String formerHost = h.host.hostId;
        h.host.hostId = "synthetic-new-host";
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("bound to");
        assertThatThrownBy(() -> h.run(new Rebind(installation, "some other host", "off", "restored"))).isInstanceOf(MaintenanceRefused.class);
        assertThat(h.mode()).isEqualTo("READY");
        for (Rebind incomplete : List.of(new Rebind(installation, formerHost, " ", "restored"),
                new Rebind(installation, formerHost, "off", null))) {
            assertThatThrownBy(() -> h.run(incomplete)).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("statement");
        }
        assertThat(h.receipts()).doesNotContain("REBIND");

        Rebind rebind = new Rebind(installation, formerHost, "former host is off, its credentials retired", "restored together");
        h.host.before = name -> {
            if (name.equals("keepReport")) {
                throw new Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(rebind)).isInstanceOf(Killed.class);
        h.host.before = name -> { };
        assertThat(h.run(rebind).archiveId()).isEqualTo(archive);
        assertThat(h.receipts()).filteredOn("REBIND"::equals).hasSize(1);
        assertThat(h.sql.sql("SELECT installation_id || ' ' || host_id FROM gas.installation_state").query(String.class).single())
                .isEqualTo(installation + " synthetic-new-host");
        assertThatThrownBy(() -> h.run(rebind)).as("it is complete").isInstanceOf(MaintenanceRefused.class);
        assertThatThrownBy(() -> h.run(new Rebind(installation, "synthetic-new-host", "off", "restored"))).isInstanceOf(MaintenanceRefused.class)
                .hasMessageContaining("the same");
        assertThat(h.mode()).isEqualTo("READY");
        h.run(new Maintain());
    }

    /** s.6.6, s.7.6: what a restored database says about an attempt counts, not what happened after the checkpoint. */
    @Test
    void c13_12_aRestoredDatabaseIsTakenUpFromItsOwnStateAndNeverReopenedAsItIs() {
        fresh();
        UUID archive = h.run(BOOTSTRAP).archiveId();
        h.host.before = name -> {
            if (name.equals("commit READY")) {
                throw new Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(Killed.class);
        h.host.before = name -> { };
        UUID attempt = h.sql.sql("SELECT maintenance_attempt_id FROM gas.installation_state").query(UUID.class).single();

        h.db.replaceByRestoredCopy();
        assertThatThrownBy(() -> h.run(new Maintain())).as("the DBA has not restored the privileges on the database")
                .isInstanceOf(MaintenanceRefused.class).hasMessageContaining("privileges on the database");
        restoreDatabasePrivileges();
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        assertThat(h.run(new Maintain()).attemptId()).as("the open attempt is continued").isEqualTo(attempt);

        // A READY checkpoint restored for another host is READY for the former one only.
        String formerHost = h.host.hostId;
        h.db.replaceByRestoredCopy();
        restoreDatabasePrivileges();
        h.host.hostId = "synthetic-new-host";
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("bound to");
        h.host.markers = Map.of(UUID.randomUUID(), UUID.randomUUID());
        Rebind rebind = new Rebind(h.host.installationId, formerHost, "former host is off", "restored together");
        assertThatThrownBy(() -> h.run(rebind)).as("storage of another archive").isInstanceOf(MaintenanceRefused.class).hasMessageContaining("marker");
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(h.runtimeOpen()).isFalse();
        h.host.markers = Map.of();
        assertThat(h.run(rebind).archiveId()).isEqualTo(archive);
        assertThat(h.receipts()).filteredOn("REBIND"::equals).hasSize(1);
    }

    private void restoreDatabasePrivileges() {
        h.sql.sql("REVOKE ALL ON DATABASE " + h.db.name() + " FROM PUBLIC").update();
        h.sql.sql("GRANT CONNECT ON DATABASE " + h.db.name() + " TO " + h.roles.adminRole() + ", " + h.roles.runtimeRole()).update();
    }

    @Test
    void c13_11_anInstallationThatStartsWithLaterMigrationsRecordsThemOnce() {
        fresh();
        h.run(BOOTSTRAP, C13Harness.PRODUCT, C13Harness.CONTROL, C13Harness.LATER);
        assertThat(h.receipts()).containsExactly("SEED", "MIGRATED", "ARCHIVE_INITIALIZED", "READY");
        assertThat(h.sql.sql("SELECT start_version || ' ' || final_version || ' ' || reconciled FROM gas.maintenance_receipt WHERE kind = 'MIGRATED'")
                .query(String.class).single()).isEqualTo("0026 0027 false");
        assertThatThrownBy(() -> h.run(new Maintain())).as("an older tool").isInstanceOf(MaintenanceRefused.class).hasMessageContaining("AHEAD");
    }

    @Test
    void c13_11_aSchemaThatIsNotThePrefixOfTheCorpusRefusesBeforeAnyEffect() {
        h = C13Harness.ready();
        for (Map.Entry<String, String> damage : Map.of(
                "UPDATE gas.flyway_schema_history SET checksum = checksum + 1 WHERE version = '0007'",
                "UPDATE gas.flyway_schema_history SET checksum = checksum - 1 WHERE version = '0007'",
                "UPDATE gas.flyway_schema_history SET version = '0099' WHERE version = '0026'",
                "UPDATE gas.flyway_schema_history SET version = '0026' WHERE version = '0099'",
                "UPDATE gas.flyway_schema_history SET success = false WHERE version = '0026'",
                "UPDATE gas.flyway_schema_history SET success = true WHERE version = '0026'").entrySet()) {
            h.sql.sql(damage.getKey()).update();
            assertThatThrownBy(() -> h.run(new Maintain())).as(damage.getKey()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("schema is");
            h.sql.sql(damage.getValue()).update();
        }
        assertThat(h.host.calls).isEmpty();
        assertThat(h.runtimeOpen()).isTrue();
    }
}
