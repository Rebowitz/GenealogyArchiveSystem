package org.genealogyarchive.platform;

import org.genealogyarchive.testsupport.DirectoryLinks;
import org.genealogyarchive.testsupport.FaultyFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 2 WP1: native behaviour of the archival file primitives on this host (no skips). */
class SafeFilesTest {

    @TempDir
    Path temp;

    private static void write(FileChannel channel, String text) throws IOException {
        channel.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void exclusiveCreateNeverReplacesAnExistingFile() throws IOException {
        Path existing = Files.writeString(temp.resolve("original"), "authoritative bytes");

        assertThatThrownBy(() -> SafeFiles.createExclusive(existing)).isInstanceOf(FileAlreadyExistsException.class);

        assertThat(Files.readString(existing)).isEqualTo("authoritative bytes");
    }

    @Test
    void exclusiveCreateWritesANewFile() throws IOException {
        Path target = temp.resolve("new");
        try (FileChannel channel = SafeFiles.createExclusive(target)) {
            write(channel, "content");
            channel.force(true);
        }
        SafeFiles.flushDirectory(temp);
        assertThat(Files.readString(target)).isEqualTo("content");
    }

    @Test
    void exclusiveCreateRefusesAnExistingDirectoryLinkAtTheName() throws Exception {
        Path elsewhere = Files.createDirectory(temp.resolve("elsewhere"));
        Path link = DirectoryLinks.create(temp.resolve("planted"), elsewhere);
        try {
            assertThatThrownBy(() -> SafeFiles.createExclusive(link)).isInstanceOf(IOException.class);
            assertThat(Files.list(elsewhere).count()).as("nothing written through the link").isZero();
        } finally {
            Files.delete(link);
        }
    }

    @Test
    void readOnlyProtectionIsAppliedVerifiedAndRemovable() throws IOException {
        Path file = Files.writeString(temp.resolve("stored"), "bytes");
        assertThat(SafeFiles.isReadOnly(file)).isFalse();

        SafeFiles.makeReadOnly(file);
        assertThat(SafeFiles.isReadOnly(file)).isTrue();

        SafeFiles.clearReadOnly(file);
        assertThat(SafeFiles.isReadOnly(file)).isFalse();
        Files.delete(file);
    }

    @Test
    void directoryChainWithALinkOrJunctionIsRefused() throws Exception {
        Path root = Files.createDirectory(temp.resolve("volume"));
        Path outside = Files.createDirectory(temp.resolve("outside"));
        Files.createDirectories(root.resolve("originals"));
        Path link = DirectoryLinks.create(root.resolve("originals").resolve("ab"), outside);
        try {
            assertThatThrownBy(() -> SafeFiles.requirePlainDirectoryChain(root, link.resolve("cd").resolve("file")))
                    .isInstanceOf(IOException.class);
            assertThatThrownBy(() -> SafeFiles.requirePlainDirectory(link)).isInstanceOf(SafeFiles.UnsafePathException.class);
            assertThat(SafeFiles.isLinkOrReparsePoint(link)).isTrue();
        } finally {
            Files.delete(link);
        }
    }

    @Test
    void plainDirectoryChainIsAccepted() throws IOException {
        Path root = Files.createDirectory(temp.resolve("volume"));
        Files.createDirectories(root.resolve("originals/ab/cd"));
        SafeFiles.requirePlainDirectoryChain(root, root.resolve("originals/ab/cd/file"));
        assertThat(SafeFiles.isLinkOrReparsePoint(root.resolve("originals"))).isFalse();
    }

    @Test
    void pathOutsideTheRootIsRefusedLexically() throws IOException {
        Path root = Files.createDirectory(temp.resolve("volume"));
        assertThatThrownBy(() -> SafeFiles.requirePlainDirectoryChain(root, temp.resolve("other/file")))
                .isInstanceOf(SafeFiles.UnsafePathException.class);
    }

    @Test
    void ensurePlainDirectoryCreatesOnceAndRefusesALink() throws Exception {
        Path dir = temp.resolve("shard");
        SafeFiles.ensurePlainDirectory(dir);
        SafeFiles.ensurePlainDirectory(dir);
        assertThat(Files.isDirectory(dir)).isTrue();

        Path link = DirectoryLinks.create(temp.resolve("linked-shard"), dir);
        try {
            assertThatThrownBy(() -> SafeFiles.ensurePlainDirectory(link)).isInstanceOf(IOException.class);
        } finally {
            Files.delete(link);
        }
    }

    /** GAS-P4-043: a parent that cannot be opened cannot be flushed. That its entry is already there does not excuse it. */
    @Test
    void theEntryOfADirectoryAlreadyThereIsFlushedToo() throws IOException {
        Path parent = Files.createDirectory(temp.resolve("parent"));
        Path dir = parent.resolve("shard");
        SafeFiles.ensurePlainDirectory(dir);
        if (SafeFiles.host() == HostPlatform.WINDOWS) {
            SafeFiles.ensurePlainDirectory(dir); // a directory is not flushed there
            return;
        }
        Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("-wx------"));
        try {
            assertThatThrownBy(() -> SafeFiles.ensurePlainDirectory(dir)).isInstanceOf(AccessDeniedException.class);
        } finally {
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("rwx------"));
        }
        SafeFiles.ensurePlainDirectory(dir);
    }

    /** Contract s.5.5 C-1: the bytes of a copy found at its location are forced without being changed, protected or not. */
    @Test
    void forcingAnExistingFileChangesNothingAndNeedsAPlainFile() throws IOException {
        Path file = temp.resolve("copy");
        try (FileChannel channel = SafeFiles.createExclusive(file)) {
            write(channel, "content");
        }
        SafeFiles.forceExisting(file, e -> { });
        SafeFiles.makeReadOnly(file);
        SafeFiles.forceExisting(file, e -> { });
        assertThat(Files.readString(file)).isEqualTo("content");
        assertThat(SafeFiles.isReadOnly(file)).isTrue();
        SafeFiles.clearReadOnly(file);
        assertThatThrownBy(() -> SafeFiles.forceExisting(temp.resolve("missing"), e -> { })).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> SafeFiles.forceExisting(temp, e -> { })).isInstanceOf(SafeFiles.UnsafePathException.class);
    }

    @Test
    void sharingRetryReturnsTheResultAndDoesNotRetryDefiniteFailures() throws IOException {
        assertThat(SafeFiles.withSharingRetry(() -> "done", e -> { })).isEqualTo("done");
        int[] calls = {0};
        assertThatThrownBy(() -> SafeFiles.withSharingRetry(() -> {
            calls[0]++;
            throw new java.nio.file.NoSuchFileException("gone");
        }, e -> { })).isInstanceOf(java.nio.file.NoSuchFileException.class);
        assertThat(calls[0]).isEqualTo(1);
    }

    /** GAS-P4-045: only the exclusive creation says that it did nothing; and a repetition hides no failure, whatever it says. */
    @Test
    void whatIsKnownOfAFailedRequestIsSaid() throws IOException {
        Path existing = Files.writeString(temp.resolve("there"), "x");
        assertThatThrownBy(() -> SafeFiles.createExclusive(existing)).isInstanceOfSatisfying(SafeFiles.NothingCreatedException.class,
                e -> assertThat(e.getFile()).isEqualTo(existing.toString()));
        for (String reason : new String[] {"it is being used by another process", "I/O device error"}) {
            java.util.List<IOException> told = new java.util.ArrayList<>();
            int[] calls = {0};
            SafeFiles.IoAction<String> second = () -> {
                if (calls[0]++ == 0) {
                    throw new java.nio.file.FileSystemException("f", null, reason);
                }
                return "done";
            };
            if (SafeFiles.host() == HostPlatform.WINDOWS) {
                assertThat(SafeFiles.withSharingRetry(second, told::add)).isEqualTo("done");
                assertThat(told).as(reason).hasSize(1);
            } else {
                assertThatThrownBy(() -> SafeFiles.withSharingRetry(second, told::add)).isInstanceOf(java.nio.file.FileSystemException.class);
                assertThat(told).isEmpty();
            }
        }
    }

    /** GAS-P4-045: opening the file may be repeated, which is told; the force is asked for once. */
    @Test
    void aFailedForceIsNotRepeated() throws IOException {
        Path file = Files.writeString(temp.resolve("copy"), "x");
        for (FaultyFiles.Request failing : new FaultyFiles.Request[] {FaultyFiles.Request.OPEN, FaultyFiles.Request.FORCE}) {
            FaultyFiles storage = new FaultyFiles(file.getFileSystem());
            java.util.List<FaultyFiles.Request> asked = new java.util.ArrayList<>();
            java.util.List<IOException> told = new java.util.ArrayList<>();
            storage.faults = (request, at, real) -> {
                asked.add(request);
                if (request == failing && java.util.Collections.frequency(asked, request) == 1) {
                    throw new java.nio.file.FileSystemException(at.toString(), null, "it is being used by another process");
                }
                real.run();
            };
            if (failing == FaultyFiles.Request.OPEN && SafeFiles.host() == HostPlatform.WINDOWS) {
                SafeFiles.forceExisting(storage.of(file), told::add);
                assertThat(asked).containsExactly(FaultyFiles.Request.OPEN, FaultyFiles.Request.OPEN, FaultyFiles.Request.FORCE);
                assertThat(told).hasSize(1);
            } else {
                assertThatThrownBy(() -> SafeFiles.forceExisting(storage.of(file), told::add)).isInstanceOf(java.nio.file.FileSystemException.class);
                assertThat(asked).last().isEqualTo(failing);
                assertThat(told).isEmpty();
            }
        }
    }
}
