package gateb.db;

import java.io.IOException;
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
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-41 CP-02; GB-IR-02, PREP-010, proposed B-5). The exact approved migration corpus: every migration
 * Flyway may resolve, by approved root and script name, with the SHA-256 of its exact bytes. The manifest
 * ({@value #MANIFEST}) is itself authenticated by {@link #APPROVED_MANIFEST_SHA256}, pinned in reviewed code, so a
 * changed, added or removed migration (or a changed manifest) cannot pass admission without a reviewed code change.
 * <p>
 * Roots: {@code classpath:db/migration} (the authentic chain, packaged from {@code src/main/resources/db/migration}
 * without filtering) and the test-only directories under {@code gateb/sql/}. A filesystem location is admitted only when
 * its REAL path equals the real path of an approved root under the approved repository root (a directory merely named
 * {@code sql} is not sufficient). Role {@code NEGATIVE-CONTROL} marks a script admitted to the corpus only so that the
 * later transactionality checks can be shown to refuse it.
 */
public final class MigrationCorpus {

    public static final String MANIFEST = "gateb/sql/APPROVED-MIGRATION-CORPUS.tsv";

    /** SHA-256 of the reviewed manifest bytes (D4-41 CP-02). Changing any approved migration requires changing this. */
    public static final String APPROVED_MANIFEST_SHA256 = "2a8cb8b8ba16b249e91bf39e26e8d3fabf798332a2d9696dd3a613f0cb6e5df7";

    public static final String CLASSPATH_ROOT = "classpath:db/migration";

    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern ROOT_ID = Pattern.compile("classpath:db/migration|gateb/sql/[a-z0-9-]+");
    private static final Pattern SCRIPT = Pattern.compile("V[0-9]+(_[0-9]+)*__[A-Za-z0-9_]+\\.sql");

    public record Entry(String root, String script, String sha256, String role) {
    }

    /** A parsed, authenticated corpus, or the reason it is not established. */
    public record Corpus(Map<String, Map<String, Entry>> byRoot, String problem) {
        public Set<String> roots() {
            return byRoot.keySet();
        }

        public Entry entry(String root, String script) {
            Map<String, Entry> m = byRoot.get(root);
            return m == null ? null : m.get(script);
        }
    }

    private MigrationCorpus() {
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads and authenticates a manifest against the expected digest. */
    public static Corpus load(Path manifest, String expectedSha256) {
        byte[] bytes;
        try {
            if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)) {
                return new Corpus(Map.of(), "approved corpus manifest missing or not a regular file: " + manifest);
            }
            bytes = Files.readAllBytes(manifest);
        } catch (IOException e) {
            return new Corpus(Map.of(), "approved corpus manifest unreadable: " + e.getClass().getSimpleName());
        }
        String digest = sha256(bytes);
        if (!digest.equals(expectedSha256)) {
            return new Corpus(Map.of(), "approved corpus manifest digest " + digest + " is not the approved " + expectedSha256);
        }
        return parse(new String(bytes, StandardCharsets.UTF_8));
    }

    public static Corpus parse(String text) {
        Map<String, Map<String, Entry>> by = new LinkedHashMap<>();
        Set<String> versions = new TreeSet<>();
        for (String line : text.split("\n", -1)) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\t", -1);
            if (f.length != 4 || !ROOT_ID.matcher(f[0]).matches() || !SCRIPT.matcher(f[1]).matches() || !SHA.matcher(f[2]).matches()
                    || !(f[3].equals("APPROVED") || f[3].equals("NEGATIVE-CONTROL"))) {
                return new Corpus(Map.of(), "approved corpus manifest line malformed: " + line);
            }
            Map<String, Entry> m = by.computeIfAbsent(f[0], k -> new LinkedHashMap<>());
            if (m.put(f[1], new Entry(f[0], f[1], f[2], f[3])) != null) {
                return new Corpus(Map.of(), "duplicate corpus entry: " + f[0] + " " + f[1]);
            }
            String version = f[1].substring(1, f[1].indexOf("__"));
            if (f[3].equals("APPROVED") && !versions.add(version)) {
                return new Corpus(Map.of(), "duplicate approved version " + version);
            }
        }
        if (by.isEmpty()) {
            return new Corpus(Map.of(), "approved corpus manifest is empty");
        }
        return new Corpus(by, null);
    }

    /**
     * Problems of one filesystem location: its real path must be an approved root's real path, and its files must be
     * EXACTLY that root's approved scripts with their approved bytes (no extra, missing, linked or modified file).
     * Returns the root id through {@code rootOut[0]} when the location is approved.
     */
    public static List<String> checkDirectory(Corpus corpus, Path approvedRepositoryRoot, Path location, String[] rootOut) {
        List<String> problems = new ArrayList<>();
        Path real;
        try {
            real = location.toRealPath();
        } catch (IOException e) {
            problems.add("location unreadable: " + location);
            return problems;
        }
        String root = null;
        for (String id : corpus.roots()) {
            if (id.equals(CLASSPATH_ROOT)) {
                continue;
            }
            try {
                Path approved = approvedRepositoryRoot.resolve(id).toRealPath();
                if (approved.equals(real)) {
                    root = id;
                }
            } catch (IOException ignored) {
                // an approved root absent from this checkout cannot match
            }
        }
        if (root == null) {
            problems.add("location not an approved migration root (real path " + real + ")");
            return problems;
        }
        rootOut[0] = root;
        Map<String, Entry> expected = corpus.byRoot().get(root);
        Set<String> seen = new TreeSet<>();
        try (var st = Files.list(real)) {
            for (Path file : st.toList()) {
                String name = file.getFileName().toString();
                Entry e = expected.get(name);
                if (e == null) {
                    problems.add("unapproved file in " + root + ": " + name);
                    continue;
                }
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    problems.add("approved script is not a regular file: " + root + "/" + name);
                    continue;
                }
                String digest = sha256(Files.readAllBytes(file));
                if (!digest.equals(e.sha256())) {
                    problems.add("modified script " + root + "/" + name + " (sha256 " + digest + ", approved " + e.sha256() + ")");
                }
                seen.add(name);
            }
        } catch (IOException e) {
            problems.add("location unreadable: " + location);
        }
        for (String name : expected.keySet()) {
            if (!seen.contains(name)) {
                problems.add("approved script missing from " + root + ": " + name);
            }
        }
        return problems;
    }

    /** The approved repository root: the nearest ancestor of {@code start} holding the manifest; null when none. */
    public static Path locateRepositoryRoot(Path start) {
        for (Path p = start.toAbsolutePath().normalize(); p != null; p = p.getParent()) {
            if (Files.isRegularFile(p.resolve(MANIFEST), LinkOption.NOFOLLOW_LINKS)) {
                try {
                    return p.toRealPath();
                } catch (IOException e) {
                    return null;
                }
            }
        }
        return null;
    }
}
