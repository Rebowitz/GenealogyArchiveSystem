package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.installation.InstallationFence.Mode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C5, OD-3: the installation fence between real processes (contract s.6.3). Development tests; they give no
 * P2 credit. This JVM itself never obtains a fence.
 */
class InstallationFenceTest {

    @TempDir
    Path temp;
    private Path fence;
    private Path anchor;
    private final List<FenceProcess> processes = new ArrayList<>();

    @BeforeEach
    void provision() throws IOException {
        fence = Files.createFile(temp.toRealPath().resolve("installation.fence"));
        anchor = Files.createLink(fence.resolveSibling("installation.fence.anchor"), fence);
    }

    @AfterEach
    void endAll() throws Exception {
        for (FenceProcess p : processes) {
            p.kill();
        }
    }

    private FenceProcess start(String mode) throws Exception {
        FenceProcess p = FenceProcess.start(fence, mode);
        processes.add(p);
        return p;
    }

    @Test
    void c5_fence_producersShareItAndMaintenanceWaitsForTheLastToEnd() throws Exception {
        FenceProcess web = start("SHARED");
        FenceProcess worker = start("SHARED");
        assertThat(web.first).isEqualTo("HELD");
        assertThat(worker.first).isEqualTo("HELD");
        assertThat(start("EXCLUSIVE").first).isEqualTo("A process of this installation is still running");
        web.exitNormally();
        assertThat(start("EXCLUSIVE").held()).as("one producer left").isFalse();
        worker.kill();
        FenceProcess maintenance = start("EXCLUSIVE");
        assertThat(maintenance.first).as("released by the end of both processes").isEqualTo("HELD");
        assertThat(start("SHARED").first).isEqualTo("The installation is under maintenance");
        assertThat(start("EXCLUSIVE").held()).isFalse();
        assertThat(maintenance.ask("problem")).isEqualTo("NONE");
    }

    @Test
    void c5_fence_nothingInTheProcessLetsGoOfIt() throws Exception {
        FenceProcess producer = start("SHARED");
        assertThat(producer.ask("again")).as("one fence per process").isEqualTo("REFUSED");
        assertThat(producer.ask("problem")).isEqualTo("NONE");
        assertThat(producer.ask("forget")).isEqualTo("FORGOTTEN");
        assertThat(start("EXCLUSIVE").held()).as("the caller dropped its reference").isFalse();
    }

    @Test
    void c5_fence_aFailureAfterTheLockKeepsItUntilTheProcessEnds() throws Exception {
        FenceProcess partial = start("PARTIAL");
        assertThat(partial.first).isEqualTo("fails after the lock");
        assertThat(partial.ask("again")).isEqualTo("REFUSED");
        assertThat(start("EXCLUSIVE").held()).isFalse();
        partial.kill();
        assertThat(start("EXCLUSIVE").first).isEqualTo("HELD");
    }

    @Test
    void c5_fence_aChildOfTheHolderDoesNotKeepIt() throws Exception {
        FenceProcess producer = start("SHARED");
        ProcessHandle child = ProcessHandle.of(Long.parseLong(producer.ask("spawn"))).orElseThrow();
        try {
            assertThat(start("EXCLUSIVE").held()).isFalse();
            // Its input ends with its parent, so whether it lives is only observed, not assumed.
            producer.kill();
            assertThat(start("EXCLUSIVE").first).isEqualTo("HELD");
        } finally {
            child.destroyForcibly();
        }
    }

    @Test
    void c5_fence_aReplacedFileIsRecognisedByHolderAndNewcomer() throws Exception {
        FenceProcess producer = start("SHARED");
        assertThat(producer.ask("problem")).as("positive control").isEqualTo("NONE");
        Files.move(fence, fence.resolveSibling("moved"));
        assertThat(producer.ask("problem")).as("missing").isNotEqualTo("NONE");
        assertThat(start("EXCLUSIVE").held()).isFalse();
        Files.createFile(fence);
        assertThat(producer.ask("problem")).contains("not the provisioned object");
        assertThat(start("EXCLUSIVE").first).contains("not the provisioned object");
        assertThat(start("SHARED").first).contains("not the provisioned object");
    }

    // ---- refusals before any lock ----------------------------------------------------------------------------------------

    private void assertRefused(Path file, HostProtection.Rule rule) {
        for (Mode mode : Mode.values()) {
            assertThatThrownBy(() -> InstallationFence.hold(file, mode, rule)).as(mode + " " + file)
                    .isInstanceOf(NotEstablishedException.class);
        }
    }

    @Test
    void c5_fence_anUnprovisionedObjectIsRefusedAndNeverCreated() throws IOException {
        Path missing = fence.resolveSibling("missing");
        assertRefused(missing, FenceProcess.FIXTURE);
        assertThat(missing).doesNotExist();
        Files.delete(anchor);
        assertRefused(fence, FenceProcess.FIXTURE);
        Files.createFile(anchor);
        assertRefused(fence, FenceProcess.FIXTURE);
        assertRefused(fence.getParent(), FenceProcess.FIXTURE);
        assertRefused(Path.of("installation.fence"), FenceProcess.FIXTURE);
    }

    /** The only rule the product has. A directory that ordinary accounts can change cannot hold a fence. */
    @Test
    void c5_fence_anUnprotectedDirectoryIsRefused() {
        for (Mode mode : Mode.values()) {
            assertThatThrownBy(() -> InstallationFence.hold(fence, mode)).isInstanceOf(NotEstablishedException.class);
        }
    }

    @Test
    void c5_fence_theDirectoryOfTheFenceMustNotBeWritableByOthers() {
        assertRefused(fence, (object, level) -> {
            if (object.equals(fence.getParent()) && level == HostProtection.Level.NOT_WRITABLE) {
                throw new NotEstablishedException("others can write to the directory");
            }
        });
    }
}
