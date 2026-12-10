package org.genealogyarchive.files;

import org.genealogyarchive.testsupport.DirectoryLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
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
            // D4-41 CP-04: refused by the trusted-chain rule, naming the untrusted SID (Everyone) and the right.
            assertThatThrownBy(() -> new StagingArea(target).verify())
                    .isInstanceOf(StagingArea.StagingUnavailableException.class)
                    .hasMessageContaining("chain is not protected").hasMessageContaining("S-1-1-0 holds delete-child");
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

    // ---- D4-41 CP-04: Windows trusted-chain controls (real ACLs; supported SIDs only) ----------------------------------

    private static java.nio.file.attribute.UserPrincipal principal(Path p, String name, boolean group) {
        var ls = p.getFileSystem().getUserPrincipalLookupService();
        try {
            return group ? ls.lookupPrincipalByGroupName(name) : ls.lookupPrincipalByName(name);
        } catch (IOException e) {
            org.junit.jupiter.api.Assumptions.abort("principal " + name + " not available on this host: " + e);
            return null;
        }
    }

    private static void grant(Path dir, java.nio.file.attribute.UserPrincipal who, boolean inheritOnly,
                              java.nio.file.attribute.AclEntryPermission... rights) throws IOException {
        var view = Files.getFileAttributeView(dir, java.nio.file.attribute.AclFileAttributeView.class);
        var acl = new java.util.ArrayList<>(view.getAcl());
        var b = java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                .setPrincipal(who).setPermissions(rights);
        if (inheritOnly) {
            b.setFlags(java.nio.file.attribute.AclEntryFlag.FILE_INHERIT, java.nio.file.attribute.AclEntryFlag.DIRECTORY_INHERIT,
                    java.nio.file.attribute.AclEntryFlag.INHERIT_ONLY);
        }
        acl.add(0, b.build());
        view.setAcl(acl);
    }

    private void assertWindowsRefused(Path staging, String fragment) {
        assertThatThrownBy(() -> new StagingArea(staging).verify())
                .isInstanceOf(StagingArea.StagingUnavailableException.class).hasMessageContaining(fragment);
    }

    @Test
    void windowsANamedUserWithDeleteOnTheStagingDirectoryIsRefused() throws IOException {
        Path dir = Files.createDirectory(temp.resolve("named-user"));
        if (posix(dir)) {
            return;
        }
        new StagingArea(dir).verify(); // positive control: the private directory is accepted
        grant(dir, principal(dir, "Guest", false), false, java.nio.file.attribute.AclEntryPermission.DELETE);
        assertWindowsRefused(dir, "untrusted principal");
    }

    @Test
    void windowsAGroupOrAliasedTrusteeThatMayWriteIsRefused() throws IOException {
        for (String[] g : new String[][] {{"Users", "users"}, {"INTERACTIVE", "interactive"}, {"Everyone", "everyone"}}) {
            Path dir = Files.createDirectory(temp.resolve("group-" + g[1]));
            if (posix(dir)) {
                return;
            }
            grant(dir, principal(dir, g[0], true), false, java.nio.file.attribute.AclEntryPermission.ADD_FILE);
            assertWindowsRefused(dir, "untrusted principal");
        }
    }

    @Test
    void windowsAnInheritedDangerousRightIsRefused() throws IOException {
        Path parent = Files.createDirectory(temp.resolve("inheriting-parent"));
        if (posix(parent)) {
            return;
        }
        grant(parent, principal(parent, "Users", true), true, java.nio.file.attribute.AclEntryPermission.DELETE);
        Path staging = Files.createDirectory(parent.resolve("staging")); // inherits DELETE for Users
        assertWindowsRefused(staging, "untrusted principal");
    }

    @Test
    void windowsAncestorReplacementAuthorityIsRefusedAndNothingIsCreated() throws IOException {
        Path grand = Files.createDirectory(temp.resolve("custom-grand"));
        if (posix(grand)) {
            return;
        }
        Path parent = Files.createDirectory(grand.resolve("custom-parent"));
        grant(grand, principal(grand, "Users", true), false, java.nio.file.attribute.AclEntryPermission.DELETE_CHILD);
        assertWindowsRefused(parent.resolve("staging"), "custom-grand");
        assertThat(Files.exists(parent.resolve("staging"))).isFalse();
    }

    @Test
    void windowsChildDeletionAndPermissionAuthorityOnTheParentIsRefused() throws IOException {
        for (var right : List.of(java.nio.file.attribute.AclEntryPermission.DELETE, java.nio.file.attribute.AclEntryPermission.WRITE_ACL,
                java.nio.file.attribute.AclEntryPermission.WRITE_OWNER)) {
            Path parent = Files.createDirectory(temp.resolve("parent-" + right.name().toLowerCase(java.util.Locale.ROOT)));
            if (posix(parent)) {
                return;
            }
            Path staging = Files.createDirectory(parent.resolve("staging"));
            grant(parent, principal(parent, "Users", true), false, right);
            assertWindowsRefused(staging, "untrusted principal");
        }
    }

    @Test
    void windowsAnUnexpectedOwnerIsRefused() throws IOException {
        Path dir = Files.createDirectory(temp.resolve("foreign-owner"));
        if (posix(dir)) {
            return;
        }
        try {
            Files.setOwner(dir, principal(dir, "Guest", false));
        } catch (IOException e) {
            org.junit.jupiter.api.Assumptions.abort("cannot assign another owner on this host (privilege): " + e);
        }
        assertWindowsRefused(dir, "is not a trusted principal");
    }

    private static void grantEveryone(Path dir, java.nio.file.attribute.AclEntryPermission right) throws IOException {
        var view = Files.getFileAttributeView(dir, java.nio.file.attribute.AclFileAttributeView.class);
        var everyone = dir.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByGroupName("Everyone");
        var acl = new java.util.ArrayList<>(view.getAcl());
        acl.add(0, java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                .setPrincipal(everyone).setPermissions(right).build());
        view.setAcl(acl);
    }

    // ---- D4-42 FC-03: dedicated controls at the StagingArea boundary (real native descriptors, written by the OS) ---

    private static final String CONDITIONAL_USERS_MODIFY = "(XA;;0x1301bf;;;BU;(Exists WIN://SYSAPPID))";

    private static String ownSid() {
        return new com.sun.security.auth.module.NTSystem().getUserSID();
    }

    private static void restoreDacl(Path dir, String sddl) throws Exception {
        Path f = Files.createTempFile(dir.getParent(), "acl", ".txt");
        try {
            Files.write(f, ("﻿" + dir.getFileName() + "\r\n" + sddl + "\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
            Process p = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "icacls.exe").toString(),
                    dir.getParent().toString(), "/restore", f.toString()).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            assertThat(p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            assertThat(p.exitValue()).isZero();
        } finally {
            Files.deleteIfExists(f);
        }
    }

    private static List<java.nio.file.attribute.AclEntry> jdkAcl(Path dir) throws IOException {
        return Files.getFileAttributeView(dir, java.nio.file.attribute.AclFileAttributeView.class).getAcl();
    }

    @Test
    void windowsANativeDescriptorChangeInvisibleToTheJdkIsRefusedOnTheNextUse() throws Exception {
        Path dir = Files.createDirectory(temp.resolve("fc03-native-change"));
        if (posix(dir)) {
            return;
        }
        String safe = "D:PAI(A;OICI;FA;;;" + ownSid() + ")(A;OICI;FA;;;BA)(A;OICI;FA;;;SY)";
        restoreDacl(dir, safe);
        new StagingArea(dir).verify(); // positive control
        var projected = jdkAcl(dir);
        restoreDacl(dir, safe.replace("D:PAI", "D:PAI" + CONDITIONAL_USERS_MODIFY));
        assertThat(jdkAcl(dir)).as("identical JDK projection").isEqualTo(projected);
        assertWindowsRefused(dir, "DACL");
        restoreDacl(dir, safe);
        new StagingArea(dir).verify(); // decided afresh again: no sticky refusal or acceptance
    }

    @Test
    void windowsAReplacedStagingDirectoryIsDecidedOnTheReplacementsOwnDescriptor() throws Exception {
        Path dir = Files.createDirectory(temp.resolve("fc03-replaced"));
        if (posix(dir)) {
            return;
        }
        String safe = "D:PAI(A;OICI;FA;;;" + ownSid() + ")(A;OICI;FA;;;BA)(A;OICI;FA;;;SY)";
        restoreDacl(dir, safe);
        new StagingArea(dir).verify(); // the original object is admitted
        var projected = jdkAcl(dir);
        Files.move(dir, temp.resolve("fc03-replaced.original"));
        Files.createDirectory(dir);
        restoreDacl(dir, safe.replace("D:PAI", "D:PAI" + CONDITIONAL_USERS_MODIFY));
        assertThat(jdkAcl(dir)).as("indistinguishable through the JDK projection").isEqualTo(projected);
        assertWindowsRefused(dir, "DACL");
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
