package org.genealogyarchive.files;

import org.genealogyarchive.testsupport.DirectoryLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 2 requirement 2: staging is isolated, protected and re-validated. */
class StagingAreaTest {

    @TempDir
    Path temp;

    private static boolean posix(Path p) {
        return p.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    @Test
    void missingStagingDirectoryIsCreatedPrivate() throws IOException {
        StagingArea staging = new StagingArea(temp.resolve("staging"));
        staging.verify();
        assertThat(Files.isDirectory(staging.directory())).isTrue();
        if (posix(temp)) {
            assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(staging.directory()))).isEqualTo("rwx------");
        }
    }

    /**
     * GAS-P4-008 (feasibility branch, D4-39 CW-11): concurrent first-use callers on a missing staging directory all
     * succeed, and the directory is owner-only (POSIX) as soon as it exists. Before the correction one caller could
     * see it between creation and tightening and refuse ("accessible to other users"), or fail on the second
     * createDirectory ("cannot be used").
     */
    @Test
    void concurrentFirstUseCallersAllSucceedAndTheDirectoryIsPrivateFromCreation() throws Exception {
        int callers = 8;
        for (int round = 0; round < 25; round++) {
            Path target = temp.resolve("first-use-" + round);
            java.util.concurrent.CyclicBarrier start = new java.util.concurrent.CyclicBarrier(callers);
            java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(callers);
            try {
                java.util.List<java.util.concurrent.Future<String>> results = new java.util.ArrayList<>();
                for (int i = 0; i < callers; i++) {
                    results.add(pool.submit(() -> {
                        start.await();
                        new StagingArea(target).verify();
                        return posix(target) ? PosixFilePermissions.toString(Files.getPosixFilePermissions(target)) : "ok";
                    }));
                }
                for (var r : results) {
                    assertThat(r.get(30, java.util.concurrent.TimeUnit.SECONDS)).isIn("rwx------", "ok");
                }
            } finally {
                pool.shutdownNow();
            }
        }
    }

    /**
     * D4-40 FP-10 (GAS-P4-008): a parent writable by others without the sticky bit lets another user replace the
     * staging directory between creation and tightening, or between validation and use; it is refused before
     * anything is created, and nothing is created in it.
     */
    @Test
    void aParentWritableByOthersIsRefusedBeforeCreation() throws IOException {
        Path parent = Files.createDirectory(temp.resolve("open-parent"));
        Path target = parent.resolve("staging");
        if (posix(parent)) {
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("rwxrwxrwx"));
            assertThatThrownBy(() -> new StagingArea(target).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("parent is not protected");
            assertThat(Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)).isFalse();
            // An existing private staging directory in that parent is refused too (validate-to-use substitution).
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("rwx------"));
            new StagingArea(target).verify();
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("rwxrwx---"));
            assertThatThrownBy(() -> new StagingArea(target).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("parent is not protected");
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("rwx------"));
        } else {
            grantEveryone(parent, java.nio.file.attribute.AclEntryPermission.DELETE_CHILD);
            assertThatThrownBy(() -> new StagingArea(target).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("parent is not protected");
            assertThat(Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)).isFalse();
        }
    }

    /** D4-40 FP-10: a sticky, world-writable parent (as /tmp) protects entries by owner, so it is accepted (POSIX). */
    @Test
    void aStickyWorldWritableParentIsAccepted() throws Exception {
        Path parent = Files.createDirectory(temp.resolve("sticky-parent"));
        if (!posix(parent) || !Files.isExecutable(Path.of("/bin/chmod"))) {
            return;
        }
        Process p = new ProcessBuilder("/bin/chmod", "1777", parent.toString()).inheritIO().start();
        assertThat(p.waitFor()).isZero();
        new StagingArea(parent.resolve("staging")).verify();
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(parent.resolve("staging")))).isEqualTo("rwx------");
    }

    /** D4-40 FP-10: a link or junction anywhere in the parent chain is refused (the path could be redirected). */
    @Test
    void aLinkInTheParentChainIsRefused() throws Exception {
        Path real = Files.createDirectory(temp.resolve("real-parent"));
        Path link = DirectoryLinks.create(temp.resolve("linked-parent"), real);
        try {
            assertThatThrownBy(() -> new StagingArea(link.resolve("staging")).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("parent is not protected");
            assertThat(Files.exists(real.resolve("staging"))).isFalse();
        } finally {
            Files.delete(link);
        }
    }

    /** Windows only: a parent in which broad groups may create entries refuses to create a missing staging directory. */
    @Test
    void aMissingStagingDirectoryIsNotCreatedWhereBroadGroupsMayCreateEntries() throws IOException {
        Path parent = Files.createDirectory(temp.resolve("creatable-parent"));
        if (posix(parent)) {
            return;
        }
        grantEveryone(parent, java.nio.file.attribute.AclEntryPermission.APPEND_DATA);
        assertThatThrownBy(() -> new StagingArea(parent.resolve("staging")).verify())
                .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("created by the installer");
        assertThat(Files.exists(parent.resolve("staging"))).isFalse();
    }

    /**
     * D4-40 FP-10: Java names the Everyone group {@code \Everyone}; the former exact-name match never recognised it, so
     * a staging directory readable by Everyone was accepted on Windows. It is now refused.
     */
    @Test
    void aStagingDirectoryReadableByEveryoneIsRefusedOnWindows() throws IOException {
        Path dir = Files.createDirectory(temp.resolve("everyone-staging"));
        if (posix(dir)) {
            return;
        }
        grantEveryone(dir, java.nio.file.attribute.AclEntryPermission.READ_DATA);
        assertThatThrownBy(() -> new StagingArea(dir).verify())
                .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("other users");
    }

    private static void grantEveryone(Path dir, java.nio.file.attribute.AclEntryPermission right) throws IOException {
        var view = Files.getFileAttributeView(dir, java.nio.file.attribute.AclFileAttributeView.class);
        var everyone = dir.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByGroupName("Everyone");
        var acl = new java.util.ArrayList<>(view.getAcl());
        acl.add(0, java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                .setPrincipal(everyone).setPermissions(right).build());
        view.setAcl(acl);
    }

    @Test
    void anExistingPrivateStagingDirectoryRemainsUsable() throws IOException {
        Path dir = Files.createDirectory(temp.resolve("existing-private"));
        if (posix(dir)) {
            Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwx------"));
        }
        new StagingArea(dir).verify();
        new StagingArea(dir).verify();
    }

    @Test
    void aFileAtTheStagingPathIsRefused() throws IOException {
        Path notADirectory = Files.writeString(temp.resolve("staging-file"), "x");
        assertThatThrownBy(() -> new StagingArea(notADirectory).verify())
                .isInstanceOf(StagingArea.StagingUnavailableException.class);
    }

    @Test
    void stagingDirectoryAccessibleToOthersIsRefused() throws IOException {
        Path dir = Files.createDirectory(temp.resolve("open-staging"));
        if (posix(dir)) {
            Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwxrwxrwx"));
            assertThatThrownBy(() -> new StagingArea(dir).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining("other users");
        } else {
            // Windows: the installer sets the authoritative ACL by SID; the temp directory is owner-only.
            new StagingArea(dir).verify();
        }
    }

    @Test
    void stagingDirectoryThatIsALinkOrJunctionIsRefused() throws Exception {
        Path real = Files.createDirectory(temp.resolve("real"));
        Path link = DirectoryLinks.create(temp.resolve("staging-link"), real);
        try {
            assertThatThrownBy(() -> new StagingArea(link).verify()).isInstanceOf(StagingArea.StagingUnavailableException.class);
        } finally {
            Files.delete(link);
        }
    }

    @Test
    void stagedFilesAreExclusiveNamedByOperationAndRevalidated() throws IOException {
        StagingArea staging = new StagingArea(temp.resolve("staging"));
        staging.verify();
        UUID op = UUID.randomUUID();
        try (var channel = staging.create(op)) {
            channel.write(java.nio.ByteBuffer.wrap(new byte[] {1, 2, 3}));
        }
        assertThatThrownBy(() -> staging.create(op)).isInstanceOf(FileAlreadyExistsException.class);
        assertThat(staging.existing(op)).contains(staging.fileFor(op));
        assertThat(StagingArea.operationOf(staging.nameFor(op))).contains(op);
        assertThat(StagingArea.operationOf("stray.tmp")).isEmpty();
        assertThat(staging.list()).containsExactly(op + ".part");

        assertThat(staging.delete(op)).isTrue();
        assertThat(staging.existing(op)).isEmpty();
    }

    @Test
    void aLinkPlantedAtAStagedNameIsNotAcceptedAsTheStagedFile() throws Exception {
        StagingArea staging = new StagingArea(temp.resolve("staging"));
        staging.verify();
        UUID op = UUID.randomUUID();
        Path elsewhere = Files.createDirectory(temp.resolve("elsewhere"));
        Path link = DirectoryLinks.create(staging.fileFor(op), elsewhere);
        try {
            assertThatThrownBy(() -> staging.existing(op)).isInstanceOf(IOException.class);
        } finally {
            Files.delete(link);
        }
    }
}
