package org.genealogyarchive.platform.installation;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.Set;

/**
 * The installation fence (contract s.6.3, OD-3): a {@code FileChannel} lock on one protected local file, shared by every
 * producer process and exclusive for maintenance, held from before the first database connection until the process ends.
 *
 * <p><b>There is no release.</b> The operating system releases the lock when the process has ended, and nothing else may:
 * code that let go of it earlier could do so while a thread still works on archive files. That includes a process that
 * obtained the lock and then failed its checks. The single instance is therefore kept in a static field for good.
 *
 * <p>The fence file and its anchor, a second directory entry (hard link) of the same file next to it, are created by
 * installation, which is not implemented here. The fence is valid only while both name the same file. The anchor keeps the
 * file's identity from being reused, so a deleted, replaced or re-created fence file is recognised.
 *
 * <p><b>No other code in the process may open either file:</b> on Linux, closing any channel to it would release the lock.
 * The checks here only examine names and attributes.
 *
 * <p><b>Development only (D4-51).</b> P2 is accepted for the tested cells only. No product code calls this, and holding a
 * fence confers no authority.
 */
public final class InstallationFence {

    /** How the fence is held. */
    public enum Mode {
        /** A producer: compatible with other producers. */
        SHARED,
        /** Maintenance: no compatible producer of the installation is alive on this host. */
        EXCLUSIVE
    }

    static final String ANCHOR_SUFFIX = ".anchor";
    /** Local filesystem types; network and unknown ones are refused (contract C-05). */
    private static final Set<String> LOCAL_TYPES = Set.of("ext2/ext3", "ext3", "ext4", "xfs", "NTFS");

    /** The strong reference for the life of the process. Set once a lock was obtained, whatever happened next. */
    private static InstallationFence heldByThisProcess;

    private final Path file;
    private final Mode mode;
    private final HostProtection.Rule rule;
    private final FileChannel channel;
    private final FileLock lock;

    private InstallationFence(Path file, Mode mode, HostProtection.Rule rule, FileChannel channel, FileLock lock) {
        this.file = file;
        this.mode = mode;
        this.rule = rule;
        this.channel = channel;
        this.lock = lock;
    }

    /**
     * Takes the fence without waiting and keeps it until this process ends.
     *
     * @param file the canonical absolute path of the provisioned fence file
     * @throws NotEstablishedException if it is not held afterwards, or not provably the provisioned, protected object. The
     *                                 process must then not start work, and should end.
     */
    public static InstallationFence hold(Path file, Mode mode) throws NotEstablishedException {
        return hold(file, mode, HostProtection.HOST);
    }

    static synchronized InstallationFence hold(Path file, Mode mode, HostProtection.Rule rule) throws NotEstablishedException {
        if (heldByThisProcess != null) {
            throw new NotEstablishedException("This process has already taken an installation fence");
        }
        requireProvisioned(file, rule);
        FileChannel channel = null;
        try {
            channel = mode == Mode.SHARED
                    ? FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)
                    : FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            FileLock lock = channel.tryLock(0, Long.MAX_VALUE, mode == Mode.SHARED);
            if (lock != null) {
                heldByThisProcess = new InstallationFence(file, mode, rule, channel, lock);
            }
        } catch (IOException | OverlappingFileLockException e) {
            throw new NotEstablishedException("The installation fence could not be taken", e);
        } finally {
            if (heldByThisProcess == null && channel != null) {
                closeWithoutLock(channel);
            }
        }
        if (heldByThisProcess == null) {
            throw new NotEstablishedException(mode == Mode.SHARED ? "The installation is under maintenance"
                    : "A process of this installation is still running");
        }
        Optional<String> problem = heldByThisProcess.problem();
        if (problem.isPresent()) {
            throw new NotEstablishedException(problem.get());
        }
        return heldByThisProcess;
    }

    /** No lock was obtained through this channel, and no other channel to the file exists in this process. */
    private static void closeWithoutLock(FileChannel channel) throws NotEstablishedException {
        try {
            channel.close();
        } catch (IOException e) {
            throw new NotEstablishedException("The installation fence could not be taken", e);
        }
    }

    public Mode mode() {
        return mode;
    }

    /** Why the fence no longer counts as held; empty if it does. Checks the lock and the provisioned object again. */
    public Optional<String> problem() {
        if (!lock.isValid() || !channel.isOpen()) {
            return Optional.of("The installation fence is no longer held");
        }
        if (lock.isShared() != (mode == Mode.SHARED)) {
            // Accepting it would silently run the installation's processes one at a time.
            return Optional.of("This platform does not provide the " + mode + " lock that was requested");
        }
        try {
            requireProvisioned(file, rule);
            return Optional.empty();
        } catch (NotEstablishedException e) {
            return Optional.of(e.getMessage());
        }
    }

    private static void requireProvisioned(Path file, HostProtection.Rule rule) throws NotEstablishedException {
        try {
            HostProtection.requireChain(file, rule);
            // Others must not be able to add or remove names here, not only not replace the directory.
            rule.require(file.getParent(), HostProtection.Level.NOT_WRITABLE);
            Path anchor = file.resolveSibling(file.getFileName() + ANCHOR_SUFFIX);
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !Files.isRegularFile(anchor, LinkOption.NOFOLLOW_LINKS)
                    || !Files.isSameFile(file, anchor)) {
                throw new NotEstablishedException("The installation fence is not the provisioned object: " + file);
            }
            String type = Files.getFileStore(file).type();
            if (!LOCAL_TYPES.contains(type) || file.toString().startsWith("\\\\")) {
                throw new NotEstablishedException("The installation fence is not on a supported local filesystem: " + type);
            }
        } catch (IOException | RuntimeException e) {
            throw new NotEstablishedException("The installation fence could not be examined", e);
        }
    }
}
