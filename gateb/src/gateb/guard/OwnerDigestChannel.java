package gateb.guard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-42 FC-05: the independent owner-controlled channels through which {@link PersistentGuard} receives the
 * owner-approved digest of the persistent-preparation record. Neither channel is writable by the caller of the guard:
 * <ul>
 *   <li><b>Host</b> ({@value #HOST}): the GitHub repository variable {@value PersistentGuard#HOST_VARIABLE} of
 *       {@value #REPOSITORY}, set only by the owner in the repository settings, read through the owner's authenticated
 *       GitHub CLI at its installed path ({@code %ProgramFiles%\GitHub CLI\gh.exe}). The builder never sets it.</li>
 *   <li><b>Guest</b> ({@value #GUEST}): the read-only authority medium, an ISO 9660/UDF optical image that the host
 *       builds and attaches only after it has verified the host channel ({@code gateb/vm/07-AuthorityMedium.ps1},
 *       operation {@code authority}). It carries {@value #MEDIUM_FILE}. The guest reads it from a mounted optical
 *       filesystem only (CDFS/UDF on Windows; iso9660/udf from {@code /dev/sr*} on Linux). Guests are offline, so this
 *       is their only channel.</li>
 * </ul>
 * Any failure to observe a channel is a refusal (fail closed). Residual: a guest administrator controls the guest
 * kernel. The channel defends against a caller that constructs a self-consistent record and digest. It does not defend
 * against a hostile guest kernel, which is outside the trusted-administrator model.
 */
public final class OwnerDigestChannel {

    public static final String HOST = "github-repository-variable";
    public static final String GUEST = "authority-medium";
    public static final String REPOSITORY = "Rebowitz/GenealogyArchiveSystem";
    public static final String MEDIUM_FILE = "GASPV/PV.sha256";
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");

    /** A channel observation: the digest, or null with the reason. */
    public record Reading(String channel, String digest, String detail) {
    }

    private OwnerDigestChannel() {
    }

    /** Validates a channel value: exactly one lower-case SHA-256 hex digest (surrounding whitespace ignored). */
    public static Reading parse(String channel, String raw) {
        String v = raw == null ? "" : raw.strip();
        return SHA.matcher(v).matches() ? new Reading(channel, v, "ok") : new Reading(channel, null, "value is not a SHA-256 digest");
    }

    public static Reading host() {
        String pf = System.getenv("ProgramFiles");
        if (pf == null || !System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
            return new Reading(HOST, null, "the host channel is read on the Windows host only");
        }
        Path gh = Path.of(pf, "GitHub CLI", "gh.exe");
        if (!Files.isRegularFile(gh, LinkOption.NOFOLLOW_LINKS)) {
            return new Reading(HOST, null, "GitHub CLI not found at " + gh);
        }
        try {
            Process p = new ProcessBuilder(gh.toString(), "api", "repos/" + REPOSITORY + "/actions/variables/"
                    + PersistentGuard.HOST_VARIABLE, "--jq", ".value").redirectErrorStream(true).start();
            p.getOutputStream().close();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Reading(HOST, null, "GitHub CLI timed out");
            }
            if (p.exitValue() != 0) {
                return new Reading(HOST, null, "GitHub CLI exited " + p.exitValue() + " (variable absent or not readable)");
            }
            return parse(HOST, out);
        } catch (IOException e) {
            return new Reading(HOST, null, "GitHub CLI not runnable: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Reading(HOST, null, "interrupted");
        }
    }

    public static Reading guest() {
        try {
            if (System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
                for (Path root : java.nio.file.FileSystems.getDefault().getRootDirectories()) {
                    FileStore fs;
                    try {
                        fs = Files.getFileStore(root);
                    } catch (IOException notReady) {
                        continue;
                    }
                    String type = fs.type().toUpperCase(Locale.ROOT);
                    Path f = root.resolve(MEDIUM_FILE);
                    if ((type.equals("CDFS") || type.equals("UDF")) && fs.isReadOnly() && Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) {
                        return parse(GUEST, Files.readString(f, StandardCharsets.US_ASCII));
                    }
                }
                return new Reading(GUEST, null, "no read-only optical authority medium carrying " + MEDIUM_FILE);
            }
            for (String line : Files.readAllLines(Path.of("/proc/mounts"), StandardCharsets.UTF_8)) {
                List<String> f = List.of(line.split(" "));
                if (f.size() < 4 || !f.get(0).matches("/dev/sr[0-9]+") || !(f.get(2).equals("iso9660") || f.get(2).equals("udf"))
                        || !List.of(f.get(3).split(",")).contains("ro")) {
                    continue;
                }
                Path file = Path.of(f.get(1).replace("\\040", " ")).resolve(MEDIUM_FILE);
                if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    return parse(GUEST, Files.readString(file, StandardCharsets.US_ASCII));
                }
            }
            return new Reading(GUEST, null, "no read-only optical authority medium carrying " + MEDIUM_FILE);
        } catch (IOException | RuntimeException e) {
            return new Reading(GUEST, null, "authority medium unreadable: " + e.getClass().getSimpleName());
        }
    }
}
