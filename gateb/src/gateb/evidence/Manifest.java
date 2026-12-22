package gateb.evidence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/**
 * TEST-ONLY per-run SHA-256 manifest (D4-37 AU-10). Writes {@code MANIFEST.sha256} in {@code sha256sum} format
 * ({@code <hex>  <relative/path>}), sorted by path, covering every regular file in the run directory except
 * the manifest itself (nested manifests of sub-runs are covered like any other file). Verifiable with {@code sha256sum -c MANIFEST.sha256}.
 */
public final class Manifest {

    public static final String NAME = "MANIFEST.sha256";

    private Manifest() {
    }

    public static Path write(Path runDir) throws IOException {
        StringBuilder b = new StringBuilder();
        List<Path> files;
        try (Stream<Path> s = Files.walk(runDir)) {
            files = s.filter(Files::isRegularFile)
                    .filter(p -> !p.equals(runDir.resolve(NAME)))
                    .sorted()
                    .toList();
        }
        for (Path p : files) {
            String rel = runDir.relativize(p).toString().replace('\\', '/');
            b.append(sha256(p)).append("  ").append(rel).append('\n');
        }
        Path m = runDir.resolve(NAME);
        Files.writeString(m, b.toString(), StandardCharsets.UTF_8);
        return m;
    }

    public static String sha256(Path file) throws IOException {
        MessageDigest d;
        try {
            d = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) {
                d.update(buf, 0, n);
            }
        }
        return HexFormat.of().formatHex(d.digest());
    }
}
