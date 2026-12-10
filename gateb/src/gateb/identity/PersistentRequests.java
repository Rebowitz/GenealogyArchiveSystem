package gateb.identity;

import gateb.guard.PersistentGuard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/**
 * TEST-ONLY D4-41 CP-06: builds the {@link PersistentGuard.Request} for this process (kept outside the self-contained
 * guard package): the clean HEAD commit (git), the SHA-256 of {@code gateb/vm/README.md}, the SHA-256 of this
 * machine's identifier and the current time.
 */
public final class PersistentRequests {

    private PersistentRequests() {
    }

    /**
     * The request for this process: the clean HEAD commit of {@code repositoryRoot} (git), the SHA-256 of
     * {@code gateb/vm/README.md}, the SHA-256 of this machine's identifier and the current time.
     */
    public static PersistentGuard.Request requestFor(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide) {
        return requestFor(repositoryRoot, schedule, operation, guest, hostSide, null);
    }

    /**
     * As above, with the D4-42 FC-05 executable binding: the digest of the class tree the guard was loaded from, of the
     * checkout's {@code gateb/vm} tree, the running JDK, and the invoking script as a path relative to the checkout
     * (its real path must lie inside the checkout; otherwise the raw value is passed and refused).
     */
    public static PersistentGuard.Request requestFor(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide,
                                                     String invokingScript) {
        String head;
        boolean clean = false;
        try {
            head = run(repositoryRoot, "git", "-C", repositoryRoot.toString(), "rev-parse", "HEAD").strip();
            clean = run(repositoryRoot, "git", "-C", repositoryRoot.toString(), "status", "--porcelain").isBlank();
        } catch (IOException e) {
            head = "unreadable";
        }
        String procedure;
        try {
            procedure = PersistentGuard.sha256(Files.readAllBytes(repositoryRoot.resolve("gateb/vm/README.md")));
        } catch (IOException e) {
            procedure = "unreadable";
        }
        String machine;
        try {
            var m = MachineIdentifier.read();
            machine = m instanceof MachineIdentifier.Valid v ? PersistentGuard.sha256(v.value().getBytes(StandardCharsets.UTF_8)) : "refused";
        } catch (RuntimeException e) {
            machine = "unreadable";
        }
        String invoked = invokingScript;
        if (invokingScript != null) {
            try {
                Path real = Path.of(invokingScript).toRealPath();
                Path repo = repositoryRoot.toRealPath();
                if (real.startsWith(repo)) {
                    invoked = repo.relativize(real).toString().replace('\\', '/');
                }
            } catch (IOException | RuntimeException e) {
                invoked = "unresolvable:" + invokingScript;
            }
        }
        return new PersistentGuard.Request(schedule, operation, guest, hostSide, machine, head, clean, procedure, Instant.now(),
                PersistentGuard.treeSha256(PersistentGuard.loadedClassTree()), PersistentGuard.treeSha256(repositoryRoot.resolve("gateb/vm")),
                Runtime.version().toString(), invoked);
    }

    private static String run(Path dir, String... cmd) throws IOException {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        try {
            if (!p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("timed out: " + String.join(" ", cmd));
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.exitValue() != 0) {
                throw new IOException(String.join(" ", cmd) + " exited " + p.exitValue());
            }
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
    }


    /** Exits 3 unless the persistent-preparation authority covers this process's request. */
    public static PersistentGuard.Verdict require(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide) {
        return PersistentGuard.require(repositoryRoot, requestFor(repositoryRoot, schedule, operation, guest, hostSide));
    }
}
