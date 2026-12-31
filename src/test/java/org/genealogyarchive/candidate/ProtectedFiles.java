package org.genealogyarchive.candidate;

import org.genealogyarchive.platform.SafeFiles;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Files of the installation that maintenance writes: replaced in one step, durable, with the access of the file they replace. */
final class ProtectedFiles {

    private ProtectedFiles() {
    }

    static void replace(Path file, InputStream content) throws IOException {
        replace(file, content, null);
    }

    /**
     * The file has the new content completely, or is as it was.
     *
     * @param sha256 what the content has to be, or the file stays as it was; null if that is not known in advance
     */
    static void replace(Path file, InputStream content, String sha256) throws IOException {
        SafeFiles.requirePlainFile(file);
        Path next = file.resolveSibling(file.getFileName() + ".new");
        Files.deleteIfExists(next); // left by an interrupted run, never in use
        try (FileChannel out = FileChannel.open(next, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            PosixFileAttributeView posix = Files.getFileAttributeView(file, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            // Before there is anything to read in it.
            if (posix != null) {
                var from = posix.readAttributes();
                PosixFileAttributeView to = Files.getFileAttributeView(next, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                to.setPermissions(from.permissions());
                if (!to.readAttributes().owner().equals(from.owner())) {
                    to.setOwner(from.owner());
                }
                to.setGroup(from.group());
            } else {
                AclFileAttributeView from = Files.getFileAttributeView(file, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                AclFileAttributeView to = Files.getFileAttributeView(next, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                to.setAcl(from.getAcl());
                if (!to.getOwner().equals(from.getOwner())) {
                    to.setOwner(from.getOwner());
                }
            }
            MessageDigest written = digest();
            byte[] chunk = new byte[65536];
            for (int n = content.read(chunk); n >= 0; n = content.read(chunk)) {
                written.update(chunk, 0, n);
                write(out, ByteBuffer.wrap(chunk, 0, n));
            }
            if (sha256 != null && !HexFormat.of().formatHex(written.digest()).equals(sha256)) {
                throw new IOException("the content is not the expected one; " + file + " was not changed");
            }
            out.force(true);
        }
        SafeFiles.withSharingRetry(() -> Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING),
                e -> { }); // no operation owns this file
        SafeFiles.flushDirectory(file.getParent());
    }

    static void replace(Path file, String content) throws IOException {
        replace(file, new java.io.ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    static void write(FileChannel out, ByteBuffer bytes) throws IOException {
        while (bytes.hasRemaining()) {
            out.write(bytes);
        }
    }

    static String sha256(Path file) throws IOException {
        SafeFiles.requirePlainFile(file);
        try (DigestInputStream in = new DigestInputStream(Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS), digest())) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        }
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
