package gateb.fence;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/**
 * TEST-ONLY prototype of the FileChannel installation fence (contract §6.3; D4-34 OD-3 A, conditional on P2).
 * <ul>
 *   <li>Producers hold a SHARED lock from before their first database connection until JVM exit
 *       ({@link #holdSharedForLife(Path, String)}). There is deliberately no release method.</li>
 *   <li>The maintenance tool takes an EXCLUSIVE, NON-BLOCKING lock ({@link #tryExclusive(Path, String)}).</li>
 * </ul>
 * The seven §6.3 conditions are kept: one strong reference to one channel and lock for the JVM's life; nothing
 * releases it early; the lock path is opened nowhere else in the JVM (a second channel can release POSIX locks;
 * see the plan §5.2 negative control); fixed range {@code [0, Long.MAX_VALUE)} on a canonical local path; a
 * silent shared-to-exclusive upgrade refuses; partial startup releases only on exit; a missing or replaced
 * object refuses (via {@link FileIdentity}).
 */
public final class InstallationFence {

    public static final long POSITION = 0L;
    public static final long SIZE = Long.MAX_VALUE;

    public sealed interface Outcome permits Held, Exclusive, Refused {
    }

    public record Held(Path path, String identity, boolean shared) implements Outcome {
    }

    public record Refused(Path path, String reason) implements Outcome {
    }

    /** The producer's lifetime holder: a strong reference that is never cleared. */
    private static volatile Object[] lifetimeHolder;

    private InstallationFence() {
    }

    /** Validates the path: absolute, canonical (no link or junction component), a regular file, expected identity. */
    static Optional<String> validate(Path path, String expectedIdentity) {
        if (!path.isAbsolute()) {
            return Optional.of("path not absolute");
        }
        try {
            for (Path p = path; p != null; p = p.getParent()) {
                if (Files.isSymbolicLink(p)) {
                    return Optional.of("symbolic link in path: " + p);
                }
            }
            if (!path.toRealPath().equals(path)) {
                return Optional.of("path is not canonical (link, junction or alias)");
            }
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                return Optional.of("fence object missing or not a regular file");
            }
            Optional<String> id = FileIdentity.of(path);
            if (id.isEmpty()) {
                return Optional.of("file identity unavailable on this platform (P2 test point 7)");
            }
            if (expectedIdentity != null && !expectedIdentity.equals(id.get())) {
                return Optional.of("fence object replaced: identity differs");
            }
            return Optional.empty();
        } catch (IOException | SecurityException e) {
            return Optional.of("fence object unreadable: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Producer path. Returns {@link Held} and keeps the channel and lock for the life of the JVM, or
     * {@link Refused}. A refusal after the channel was opened keeps nothing: the channel is closed only if no
     * lock was obtained.
     */
    public static synchronized Outcome holdSharedForLife(Path path, String expectedIdentity) {
        if (lifetimeHolder != null) {
            return new Refused(path, "fence already held by this JVM");
        }
        Optional<String> invalid = validate(path, expectedIdentity);
        if (invalid.isPresent()) {
            return new Refused(path, invalid.get());
        }
        FileChannel ch = null;
        try {
            ch = FileChannel.open(path, StandardOpenOption.READ);
            FileLock lock = ch.lock(POSITION, SIZE, true);
            if (!lock.isShared()) {
                // Silent upgrade: refuse rather than serialise every JVM. The exclusive lock is kept until
                // exit as well, because releasing a lock is never done by producer code.
                lifetimeHolder = new Object[] {ch, lock};
                return new Refused(path, "platform upgraded the shared lock to exclusive");
            }
            Optional<String> after = validate(path, expectedIdentity);
            lifetimeHolder = new Object[] {ch, lock};
            if (after.isPresent()) {
                return new Refused(path, "after locking: " + after.get());
            }
            return new Held(path, FileIdentity.of(path).orElseThrow(), true);
        } catch (IOException | OverlappingFileLockException | SecurityException e) {
            if (ch != null && lifetimeHolder == null) {
                try {
                    ch.close();
                } catch (IOException ignored) {
                    // the refusal stands either way
                }
            }
            return new Refused(path, "shared lock not obtained: " + e.getClass().getSimpleName());
        }
    }

    /** Maintenance-tool handle; closing it releases the exclusive lock. */
    public record Exclusive(FileChannel channel, FileLock lock, String identity) implements Outcome, AutoCloseable {
        @Override
        public void close() throws IOException {
            channel.close();
        }
    }

    /** Maintenance path: exclusive, non-blocking. Returns {@link Exclusive} or {@link Refused}. */
    public static Outcome tryExclusive(Path path, String expectedIdentity) {
        Optional<String> invalid = validate(path, expectedIdentity);
        if (invalid.isPresent()) {
            return new Refused(path, invalid.get());
        }
        FileChannel ch = null;
        try {
            ch = FileChannel.open(path, StandardOpenOption.READ, StandardOpenOption.WRITE);
            FileLock lock = ch.tryLock(POSITION, SIZE, false);
            if (lock == null) {
                ch.close();
                return new Refused(path, "a compatible producer holds the fence");
            }
            Optional<String> after = validate(path, expectedIdentity);
            if (after.isPresent()) {
                ch.close();
                return new Refused(path, "after locking: " + after.get());
            }
            return new Exclusive(ch, lock, FileIdentity.of(path).orElseThrow());
        } catch (IOException | OverlappingFileLockException | SecurityException e) {
            try {
                if (ch != null) {
                    ch.close();
                }
            } catch (IOException ignored) {
                // refusal stands
            }
            return new Refused(path, "exclusive lock not obtained: " + e.getClass().getSimpleName());
        }
    }
}
