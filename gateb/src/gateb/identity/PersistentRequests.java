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
        Path classes = PersistentGuard.loadedClassTree();
        String stamp;
        try {
            stamp = classes == null ? "unreadable" : Files.readString(classes.resolve(PersistentGuard.SOURCES_STAMP), StandardCharsets.US_ASCII).strip();
        } catch (IOException e) {
            stamp = "absent";
        }
        return new PersistentGuard.Request(schedule, operation, guest, hostSide, machine, head, clean, procedure, Instant.now(),
                PersistentGuard.treeSha256(classes), PersistentGuard.treeSha256(repositoryRoot.resolve("gateb/vm")),
                Runtime.version().toString(), invoked, highWater(highWaterFile(repositoryRoot, hostSide)),
                PersistentGuard.treeSha256(repositoryRoot.resolve("gateb/src")), stamp);
    }

    /** D4-43 CP-04: the machine's generation high-water mark (host: workspace file; guest: inside the checkout's .git). */
    static Path highWaterFile(Path repositoryRoot, boolean hostSide) {
        return hostSide ? Path.of("F:\\GAS-GateB", "admitted-generations.txt") : repositoryRoot.resolve(".git").resolve("gateb-authority-generation");
    }

    /** The highest generation recorded in {@code f} (first field of each line); 0 when absent; MAX_VALUE when unreadable. */
    public static int highWater(Path f) {
        try {
            if (!Files.exists(f)) {
                return 0;
            }
            int max = 0;
            for (String l : Files.readAllLines(f, StandardCharsets.US_ASCII)) {
                String first = l.strip().split(" ")[0];
                if (!first.matches("[1-9][0-9]{0,5}")) {
                    return Integer.MAX_VALUE; // malformed: fail closed
                }
                max = Math.max(max, Integer.parseInt(first));
            }
            return max;
        } catch (IOException | RuntimeException e) {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * D4-43 CP-04: the single admission entry for every recorder and host operation. Exits 3 unless authorized; then
     * raises the machine's generation high-water mark (where its location exists) and returns the verdict, whose
     * {@link #admissionLine} each guest recorder writes into its own records (export cross-checks the medium descriptor
     * digest against the host's attachment ledger).
     */
    public static PersistentGuard.Verdict admit(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide,
                                                String invokingScript) {
        PersistentGuard.Verdict v = PersistentGuard.require(repositoryRoot, requestFor(repositoryRoot, schedule, operation, guest, hostSide,
                invokingScript));
        Path hw = highWaterFile(repositoryRoot, hostSide);
        if (hw.getParent() != null && Files.isDirectory(hw.getParent())) {
            try {
                Files.writeString(hw, v.record().get("generation") + " " + v.record().get("record") + " " + v.recordSha256() + " " + Instant.now() + "\n",
                        StandardCharsets.US_ASCII, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.err.println("PERSISTENT PREPARATION GUARD: REFUSED. the generation high-water mark " + hw + " cannot be recorded");
                System.exit(3);
            }
        }
        return v;
    }

    /** The attributable admission line a guest recorder writes into its records. */
    public static String admissionLine(PersistentGuard.Verdict v) {
        return "AUTHORITY=" + v.record().get("record") + " GENERATION=" + v.record().get("generation") + " STAGE=" + v.record().get("stage")
                + " RECORD_SHA256=" + v.recordSha256() + " MEDIUM_DESCRIPTOR_SHA256=" + (v.medium() == null ? "none" : v.medium().descriptorSha256());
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


    /** Exits 3 unless the persistent-preparation authority covers this process's request (guest side: {@link #admit}). */
    public static PersistentGuard.Verdict require(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide) {
        return admit(repositoryRoot, schedule, operation, guest, hostSide, null);
    }
}
