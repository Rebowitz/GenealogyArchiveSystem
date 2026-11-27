package gateb.fence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;
import java.util.Optional;

/**
 * TEST-ONLY file-identity check for the installation fence (contract §6.3 "a missing or replaced object makes
 * startup and maintenance refuse"; plan §5.2 test point 7; GAS-GB-PREP-004).
 *
 * <p><b>Method: anchor hard link, both platforms.</b> Provisioning (contract §7.5 B-1) creates the fence object and,
 * in the same protected directory, a second directory entry (hard link) for the same object: the <i>anchor</i>.
 * The fence object is valid only if {@link Files#isSameFile} reports that the lock path and the anchor name the same
 * object. {@code isSameFile} is public Java API: on Windows it compares the volume serial number and file index
 * ({@code GetFileInformationByHandle}); on Linux it compares device and inode by {@code stat}, without opening the
 * file. A deleted, replaced or re-created object at the lock path is a different object, so the check fails and
 * the fence refuses. Because the anchor keeps the original object linked, its inode or file index cannot be
 * reused by a re-created file (a recorded {@code (dev, inode)} value alone can be reused on ext4/xfs).</p>
 *
 * <p><b>Restrictions (P2 must verify them; they are not assumed).</b></p>
 * <ul>
 *   <li>Linux: no code in a fence-holding JVM may <b>open</b> the anchor either. It is the same inode, and closing
 *       any descriptor of an inode releases the process's POSIX record locks on it. {@code isSameFile},
 *       {@code readAttributes} and {@code toRealPath} use {@code stat}/{@code lstat}/{@code realpath} only.</li>
 *   <li>Windows: {@code isSameFile} opens handles to both names. Locks taken with {@code LockFileEx} belong to the
 *       locking handle, so closing another handle is expected not to release them. The producer runs this check
 *       <b>after</b> locking, so P2 test points (2) and (4) exercise exactly this sequence.</li>
 *   <li>NTFS only. On ReFS the 64-bit file index of {@code GetFileInformationByHandle} is not guaranteed unique;
 *       ReFS is not a supported fence location for Gate B.</li>
 * </ul>
 * <p>{@link #diagnosticKey} returns {@code fileKey()} where the platform has one (Linux), for evidence only; it is
 * not the identity decision.</p>
 */
public final class FileIdentity {

    private FileIdentity() {
    }

    /** Conventional anchor name for a fence object: same directory, suffix {@code .anchor}. */
    public static Path anchorFor(Path fenceObject) {
        return fenceObject.resolveSibling(fenceObject.getFileName() + ".anchor");
    }

    /**
     * Empty if {@code fenceObject} and {@code anchor} are both regular files (not links) naming the same object;
     * otherwise the reason to refuse.
     */
    public static Optional<String> checkSameObject(Path fenceObject, Path anchor) {
        try {
            if (!Files.isRegularFile(fenceObject, LinkOption.NOFOLLOW_LINKS)) {
                return Optional.of("fence object missing or not a regular file");
            }
            if (!Files.isRegularFile(anchor, LinkOption.NOFOLLOW_LINKS)) {
                return Optional.of("fence anchor missing or not a regular file");
            }
            if (!Files.isSameFile(fenceObject, anchor)) {
                return Optional.of("fence object replaced or re-created: not the provisioned object");
            }
            return Optional.empty();
        } catch (IOException | SecurityException e) {
            return Optional.of("fence identity unreadable: " + e.getClass().getSimpleName());
        }
    }

    /** {@code fileKey()} where available (Linux device and inode), for evidence only. */
    public static Optional<String> diagnosticKey(Path path) throws IOException {
        BasicFileAttributes a = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object key = a.fileKey();
        if (key == null) {
            return Optional.empty();
        }
        return Optional.of(System.getProperty("os.name", "").toLowerCase(Locale.ROOT) + ":" + key);
    }

    /**
     * Installer step (B-1, run by root or an Administrator, never by a producer): creates the fence object and its
     * anchor exclusively. Refuses if either exists.
     */
    public static void provision(Path fenceObject) throws IOException {
        Path anchor = anchorFor(fenceObject);
        Files.createFile(fenceObject);
        Files.createLink(anchor, fenceObject);
    }
}
