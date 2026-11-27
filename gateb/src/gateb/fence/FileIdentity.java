package gateb.fence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;
import java.util.Optional;

/**
 * TEST-ONLY file-identity source for the installation fence (contract §6.3 "a missing or replaced object makes
 * startup and maintenance refuse"; plan §5.2 test point 7).
 * <p>Linux: {@link BasicFileAttributes#fileKey()} (device and inode). Windows: {@code fileKey()} may be null, and
 * no dependency-free Windows method is established yet. On Windows this class therefore reports
 * {@link Optional#empty()}, which makes the fence REFUSE. Finding a dependency-free Windows method is a P2 test
 * point; if none works, P2 fails and returns to the owner (D4-34). Nothing here substitutes another mechanism.</p>
 */
public final class FileIdentity {

    private FileIdentity() {
    }

    public static Optional<String> of(Path path) throws IOException {
        BasicFileAttributes a = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!a.isRegularFile()) {
            return Optional.empty();
        }
        Object key = a.fileKey();
        if (key == null) {
            return Optional.empty();
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return Optional.of(os + ":" + key);
    }
}
