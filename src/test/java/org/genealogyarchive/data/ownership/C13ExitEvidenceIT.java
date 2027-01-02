package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.Maintenance.Maintain;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.data.ownership.SyntheticMaintenanceHost.Killed;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Findings 94-01 and 94-02 (D4-46 Assignment 95): what the host's protected record holds, and what an exit may do with it. */
class C13ExitEvidenceIT {

    private C13Harness h;

    @BeforeEach
    void setUp() {
        h = C13Harness.ready();
    }

    @AfterAll
    static void closeShared() {
        C13Harness.closeShared();
    }

    private void interrupted(String at) {
        java.util.function.Consumer<String> kill = name -> {
            if (name.equals(at)) {
                throw new Killed(name);
            }
        };
        h.host.before = kill;
        h.host.beforeNote = kill;
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(Killed.class);
        h.host.before = name -> { };
        h.host.beforeNote = name -> { };
        h.host.calls.clear();
    }

    /** Each point at which an exit can stop: what is noted is not repeated, what is not noted is (it may or may not have happened). */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "installLaunchArtifacts          | installLaunchArtifacts, configureRuntimeCredential, commit opening the runtime role, unfreeze",
            "reopened ARTIFACTS              | installLaunchArtifacts, configureRuntimeCredential, commit opening the runtime role, unfreeze",
            "configureRuntimeCredential      | configureRuntimeCredential, commit opening the runtime role, unfreeze",
            "reopened CREDENTIAL             | configureRuntimeCredential, commit opening the runtime role, unfreeze",
            "commit opening the runtime role | commit opening the runtime role, unfreeze",
            "reopened LOGIN                  | unfreeze",
            "unfreeze                        | unfreeze"})
    void a95_01_anInterruptedExitIsCompletedOnceWithoutAnotherReady(String at, String remaining) {
        interrupted(at);
        assertThat(h.mode()).isEqualTo("READY");
        assertThat(h.host.exit).isNotNull();
        List<String> receipts = h.receipts();
        h.reopen();
        assertThat(h.host.calls).containsExactly(remaining.split(", "));
        assertThat(h.runtimeOpen()).isTrue();
        assertThat(h.receipts()).as("READY is not written again").isEqualTo(receipts).containsExactly("ENTER_OFFLINE", "READY");
        assertThat(h.host.exit).isNull();
        h.host.calls.clear();
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("no exit is pending");
        assertThat(h.host.calls).isEmpty();
    }

    @Test
    void a95_01_onlyTheTargetThatWasValidatedCompletesTheExit() {
        interrupted("installLaunchArtifacts");
        h.host.executable = "synthetic executable 2";
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("synthetic executable 2");
        h.host.executable = "synthetic executable 1";
        assertThatThrownBy(() -> h.reopen(C13Harness.PRODUCT, C13Harness.CONTROL, C13Harness.LATER)).isInstanceOf(MaintenanceRefused.class)
                .hasMessageContaining("0029");
        String host = h.host.hostId;
        h.host.hostId = "another host";
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        h.host.hostId = host;
        UUID archive = h.host.expectedArchiveId;
        h.host.expectedArchiveId = UUID.randomUUID();
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        h.host.expectedArchiveId = archive;
        assertThat(h.host.calls).isEmpty();
        assertThat(h.runtimeOpen()).isFalse();
        h.reopen();
        assertThat(h.runtimeOpen()).isTrue();
    }

    /** A later change of the runtime role was somebody's decision; the exit had already done its part. */
    @Test
    void a95_01_aRoleClosedAfterTheExitOpenedItStaysClosed() {
        interrupted("unfreeze");
        h.sql.sql("ALTER ROLE " + h.roles.runtimeRole() + " NOLOGIN").update();
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("closed again");
        assertThat(h.runtimeOpen()).isFalse();
        assertThat(h.host.calls).isEmpty();
        h.run(new Maintain());
    }

    /** An exit is noted before its COMMIT, so the note alone is no evidence that READY committed. */
    @Test
    void a95_01_anExitWhoseReadyDidNotCommitOpensNothing() {
        interrupted("commit READY");
        assertThat(h.host.exit).isNotNull();
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
        assertThat(h.host.calls).isEmpty();
        assertThat(h.runtimeOpen()).isFalse();
    }

    @Test
    void a95_01_whileAnotherProcessHasTheRecordNothingIsDone() {
        h.host.recordHeldBy = "another process";
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("another process");
        h.host.recordHeldBy = null;
        interrupted("unfreeze");
        h.host.recordHeldBy = "another process";
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("another process");
        assertThat(h.host.calls).isEmpty();
        assertThat(h.host.exit).isNotNull();
    }

    /** s.7.4 step 1, s.9.2: everything that will be compared is noted before the COMMIT. */
    @Test
    void a95_02_theRecordHasEveryValueOfEachTransitionBeforeItsCommit() {
        Map<String, Attempted> noted = new HashMap<>();
        // An earlier test may have left one that never committed.
        h.host.transitions.clear();
        h.host.before = name -> {
            if (name.equals("commit ENTER_OFFLINE") || name.equals("commit READY")) {
                String kind = name.substring("commit ".length());
                Attempted t = h.host.transitions.values().stream().filter(x -> x.kind().equals(kind) && h.sql.sql(
                        "SELECT count(*) FROM gas.maintenance_receipt WHERE receipt_id = :r").param("r", x.receiptId()).query(Long.class).single() == 0)
                        .findFirst().orElseThrow();
                noted.put(kind, t);
            }
        };
        var completed = h.run(new Maintain());
        MaintenanceEvidence evidence = new MaintenanceEvidence(h.sql);
        assertThat(noted).containsOnlyKeys("ENTER_OFFLINE", "READY");
        noted.values().forEach(t -> assertThat(evidence.receipt(t.receiptId())).as(t.kind()).isEqualTo(t.receipt()));
        Attempted ready = noted.get("READY");
        assertThat(ready.attemptId()).isEqualTo(completed.attemptId());
        assertThat(ready.before()).containsEntry("mode", "OFFLINE").doesNotContainKey("ready_report_digest");
        assertThat(ready.after()).containsEntry("mode", "READY").containsEntry("ready_report_digest", ready.receipt().get("ready_report_digest"));
        assertThat(ready.target()).containsEntry("executable", "synthetic executable 1").containsEntry("schema", "0028").containsKeys("migrations", "database");
        assertThat(h.host.reports.get(ready.receipt().get("ready_report_digest"))).contains(ready.target().get("migrations"));
        assertThat(noted.get("ENTER_OFFLINE").before()).containsEntry("mode", "READY");
    }

    /** A receipt that is not what this host attempted under its ID is refused also by a later run. */
    @Test
    void a95_02_aLaterRunComparesTheReceiptsWithWhatWasAttempted() {
        interrupted("keepReport");
        UUID id = h.sql.sql("SELECT receipt_id FROM gas.maintenance_receipt WHERE kind = 'ENTER_OFFLINE' ORDER BY at DESC LIMIT 1").query(UUID.class).single();
        Attempted t = h.host.transitions.get(id);
        Map<String, String> other = new HashMap<>(t.receipt());
        other.put("exclusion_statement", "another statement");
        h.host.transitions.put(id, new Attempted(t.receiptId(), t.attemptId(), t.kind(), t.before(), t.after(), other, t.target()));
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("is not the one attempted");
        assertThat(h.host.calls).isEmpty();
        h.host.transitions.put(id, t);
        h.run(new Maintain());
    }
}
