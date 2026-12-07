package gateb.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY (D4-40 FP-08, GB-IR-07; owner approval D-6). The approved AU-6 legacy executable identities, keyed by
 * exact source commit and artifact name ({@code gateb/legacy/AU-6-approved-digests.txt}), and their fail-closed
 * verification. A self-generated checksum from the same run never substitutes for the approved digest.
 * <ul>
 *   <li>{@link #verifyDirectory}: every approved artifact present under its exact name with its approved digest
 *       (missing, mismatched or swapped artifacts are refused) -- at build completion and after transfer;</li>
 *   <li>{@link #requireApproved}: one file, immediately before it is launched (the bytes about to run).</li>
 * </ul>
 */
public final class ApprovedExecutables {

    /** One approved identity. */
    public record Approved(String commit, String artifact, String sha256) {
    }

    /** A failed AU-6 prerequisite: nothing that depends on the artifact may run. */
    public static final class PrerequisiteFailed extends Exception {
        private static final long serialVersionUID = 1L;

        public PrerequisiteFailed(String message) {
            super(message);
        }
    }

    private ApprovedExecutables() {
    }

    /** Parses the map; any malformed line, duplicate name or wrong digest format refuses. */
    public static Map<String, Approved> parse(String text) throws PrerequisiteFailed {
        Map<String, Approved> m = new LinkedHashMap<>();
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\\s+");
            if (f.length != 3 || !f[0].matches("[0-9a-f]{40}") || !f[2].matches("[0-9a-f]{64}")
                    || !f[1].matches("genealogy-archive-[a-z0-9-]+-" + f[0].substring(0, 7) + "\\.jar")) {
                throw new PrerequisiteFailed("malformed approved-digest line: " + line);
            }
            if (m.put(f[1], new Approved(f[0], f[1], f[2])) != null) {
                throw new PrerequisiteFailed("duplicate approved artifact " + f[1]);
            }
        }
        if (m.isEmpty()) {
            throw new PrerequisiteFailed("no approved artifact identities");
        }
        return m;
    }

    public static Map<String, Approved> load(Path repositoryRoot) throws PrerequisiteFailed {
        Path f = repositoryRoot.resolve("gateb/legacy/AU-6-approved-digests.txt");
        try {
            return parse(Files.readString(f, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new PrerequisiteFailed("approved-digest map unreadable: " + f + " (" + e.getClass().getSimpleName() + ")");
        }
    }

    public static String sha256(Path file) throws IOException {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] b = new byte[1 << 16];
            for (int n; (n = in.read(b)) > 0; ) {
                md.update(b, 0, n);
            }
        }
        return HexFormat.of().formatHex(md.digest());
    }

    /**
     * The file about to be launched must be a regular file (not a link) whose SHA-256 equals the approved digest of the
     * approved artifact {@code artifactName}. Returns a one-line record of the verified identity.
     */
    public static String requireApproved(Map<String, Approved> approved, String artifactName, Path file)
            throws PrerequisiteFailed {
        Approved a = approved.get(artifactName);
        if (a == null) {
            throw new PrerequisiteFailed("artifact " + artifactName + " is not an approved AU-6 executable");
        }
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new PrerequisiteFailed("AU-6 artifact " + artifactName + " missing or not a regular file at " + file);
        }
        String got;
        try {
            got = sha256(file);
        } catch (IOException e) {
            throw new PrerequisiteFailed("AU-6 artifact " + artifactName + " unreadable: " + e.getClass().getSimpleName());
        }
        if (!got.equals(a.sha256())) {
            throw new PrerequisiteFailed("AU-6 artifact " + artifactName + " at " + file + " has SHA-256 " + got
                    + ", not the approved " + a.sha256() + " (source " + a.commit() + "); refused, not launched");
        }
        return artifactName + " source=" + a.commit() + " sha256=" + got + " (approved)";
    }

    /** Every approved artifact must be present under its exact name in {@code dir} with its approved digest. */
    public static List<String> verifyDirectory(Map<String, Approved> approved, Path dir) throws PrerequisiteFailed {
        List<String> ok = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (Approved a : approved.values()) {
            try {
                ok.add(requireApproved(approved, a.artifact(), dir.resolve(a.artifact())));
            } catch (PrerequisiteFailed e) {
                failures.add(e.getMessage());
            }
        }
        if (!failures.isEmpty()) {
            throw new PrerequisiteFailed(String.join("; ", failures));
        }
        return ok;
    }

    /** CLI: {@code ApprovedExecutables <repository-root> <artifact-directory>}; exit 0 only when all verify. */
    public static void main(String[] args) {
        try {
            for (String s : verifyDirectory(load(Path.of(args[0])), Path.of(args[1]))) {
                System.out.println("AU-6 VERIFIED " + s);
            }
        } catch (PrerequisiteFailed e) {
            System.out.println("::error title=AU-6 executable identity (failed prerequisite)::" + e.getMessage());
            System.exit(1);
        }
    }
}
