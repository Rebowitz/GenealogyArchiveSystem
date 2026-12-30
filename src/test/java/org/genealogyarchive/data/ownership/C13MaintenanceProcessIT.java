package org.genealogyarchive.data.ownership;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C13: maintenance processes that really end or really exclude one another. The fence is the real one on a file
 * of the test; that the services of an installation are excluded is not shown here.
 */
class C13MaintenanceProcessIT {

    @TempDir
    Path temp;

    @Test
    void c13_40_aKilledMaintenanceKeepsTheInstallationClosedAndItsSuccessorFinishes() throws Exception {
        Path state = Files.createDirectories(temp.toRealPath().resolve("state"));
        Files.createFile(state.resolve("fence"));
        Files.createLink(state.resolve("fence.anchor"), state.resolve("fence"));
        try (C13Harness h = C13Harness.fresh();
             MaintenanceProcess first = new MaintenanceProcess(h, state, "bootstrap", "commit ARCHIVE_INITIALIZED")) {
            assertThat(first.result()).startsWith("STOPPED");
            assertThat(h.mode()).isEqualTo("OFFLINE");
            assertThat(h.runtimeOpen()).isFalse();
            // While it lives, it keeps the fence, and another one may not even end its sessions.
            try (MaintenanceProcess second = new MaintenanceProcess(h, state, "bootstrap", "-", false)) {
                assertThat(second.result()).startsWith("REFUSED The fence is not free");
            }
            first.kill();
            assertThat(h.mode()).isEqualTo("OFFLINE");
            assertThat(h.archives()).as("its open transaction is not committed").isZero();

            try (MaintenanceProcess third = new MaintenanceProcess(h, state, "bootstrap", "commit opening the runtime role")) {
                assertThat(third.result()).startsWith("STOPPED");
                assertThat(h.mode()).isEqualTo("READY");
                assertThat(h.runtimeOpen()).as("READY alone does not open it").isFalse();
                third.kill();
            }
            try (MaintenanceProcess fourth = new MaintenanceProcess(h, state, "maintain", "-")) {
                assertThat(fourth.result()).isEqualTo("DONE");
            }
            assertThat(h.receipts()).containsExactly("SEED", "ARCHIVE_INITIALIZED", "READY", "ENTER_OFFLINE", "READY");
            assertThat(h.archives()).isEqualTo(1);
            assertThat(h.runtimeOpen()).isTrue();
        }
    }

    /** Finding 94-01: entering and reopening exclude one another over everything they do, on the host as well as in the database. */
    @Test
    void a95_01_enteringAndReopeningNeverActAtTheSameTime() throws Exception {
        Path state = Files.createDirectories(temp.toRealPath().resolve("state"));
        Files.createFile(state.resolve("fence"));
        Files.createLink(state.resolve("fence.anchor"), state.resolve("fence"));
        try (C13Harness h = C13Harness.fresh()) {
            try (MaintenanceProcess exit = new MaintenanceProcess(h, state, "bootstrap", "commit opening the runtime role")) {
                assertThat(exit.result()).startsWith("STOPPED");
                exit.kill();
            }
            // Between opening the role and ending the freeze: a competing entry has no effect, and does not take the exit away.
            try (MaintenanceProcess reopening = new MaintenanceProcess(h, state, "reopen", "unfreeze")) {
                assertThat(reopening.result()).startsWith("STOPPED");
                assertThat(h.runtimeOpen()).isTrue();
                try (MaintenanceProcess entry = new MaintenanceProcess(h, state, "maintain", "freeze")) {
                    assertThat(entry.result()).startsWith("REFUSED The attempt record is in use");
                }
                assertThat(h.runtimeOpen()).isTrue();
                reopening.kill();
            }
            // The other way round: once an entry has begun, no reopening acts, neither beside it nor after it was killed.
            try (MaintenanceProcess entry = new MaintenanceProcess(h, state, "maintain", "excludeProducers")) {
                assertThat(entry.result()).startsWith("STOPPED");
                assertThat(h.runtimeOpen()).isFalse();
                try (MaintenanceProcess reopening = new MaintenanceProcess(h, state, "reopen", "installLaunchArtifacts")) {
                    assertThat(reopening.result()).startsWith("REFUSED The attempt record is in use");
                }
                entry.kill();
            }
            assertThat(h.mode()).isEqualTo("READY");
            try (MaintenanceProcess reopening = new MaintenanceProcess(h, state, "reopen", "installLaunchArtifacts")) {
                assertThat(reopening.result()).startsWith("REFUSED").contains("no exit is pending");
            }
            assertThat(h.runtimeOpen()).isFalse();
            try (MaintenanceProcess entry = new MaintenanceProcess(h, state, "maintain", "-")) {
                assertThat(entry.result()).isEqualTo("DONE");
            }
            assertThat(h.receipts()).containsExactly("SEED", "ARCHIVE_INITIALIZED", "READY", "ENTER_OFFLINE", "READY");
            assertThat(h.runtimeOpen()).isTrue();
        }
    }
}
