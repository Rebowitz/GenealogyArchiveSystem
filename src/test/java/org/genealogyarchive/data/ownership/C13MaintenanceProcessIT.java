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
            try (MaintenanceProcess second = new MaintenanceProcess(h, state, "bootstrap", "-")) {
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
}
