package gateb.identity;

import gateb.guard.EvidenceSchedule;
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
        PersistentGuard.Request rq = requestFor(repositoryRoot, schedule, operation, guest, hostSide, invokingScript);
        PersistentGuard.Verdict v = PersistentGuard.require(repositoryRoot, rq);
        if (!hostSide) {
            // D4-44 CP-02: a guest-side recorder records only a scheduled recording, as its scheduled recorder, into the
            // attempt directory the schedule defines; the admission file is written here, never by the recorder.
            String problem = openAttempt(v, rq, recorder(), evidenceMount(), System.getenv(RECORDING_ENV));
            if (problem != null) {
                System.err.println("PERSISTENT PREPARATION GUARD: REFUSED. " + problem);
                System.exit(3);
            }
        }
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
        String rec = "";
        Object r = EvidenceSchedule.parseRecording(System.getenv(RECORDING_ENV));
        if (v.schedule() != null && r instanceof EvidenceSchedule.Recording x) {
            rec = " SCHEDULE_SHA256=" + v.schedule().sha256() + " CASE=" + x.caseId() + " ATTEMPT=" + x.attempt();
        }
        return "AUTHORITY=" + v.record().get("record") + " GENERATION=" + v.record().get("generation") + " STAGE=" + v.record().get("stage")
                + " RECORD_SHA256=" + v.recordSha256() + " MEDIUM_DESCRIPTOR_SHA256=" + (v.medium() == null ? "none" : v.medium().descriptorSha256()) + rec;
    }

    // ---- D4-44 CP-02: scheduled recordings and attempts ---------------------------------------------------------------

    /** The recording identity a guest recorder is started for: {@code <case>/a<N>/<phase>[+resumes=a<N-1>]}. */
    public static final String RECORDING_ENV = "GAS_GATEB_RECORDING";

    /** The guest's evidence volume (fixed by the procedure; never chosen by the caller). */
    public static Path evidenceMount() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows") ? Path.of("E:\\") : Path.of("/mnt/gas-evidence");
    }

    /** The class that called into this boundary: the recorder identity (not a caller-supplied value). */
    static String recorder() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(f -> f.map(StackWalker.StackFrame::getDeclaringClass).filter(c -> c != PersistentRequests.class).findFirst())
                .map(Class::getName).orElse("unknown");
    }

    static java.util.Set<String> names(Path dir) {
        if (!Files.isDirectory(dir, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            return null;
        }
        try (var st = Files.list(dir)) {
            return new java.util.TreeSet<>(st.map(q -> q.getFileName().toString()).toList());
        } catch (IOException e) {
            return null;
        }
    }

    static String statusOf(Path dir) {
        try {
            Path st = dir.resolve("STATUS");
            if (!Files.isRegularFile(st, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                return null;
            }
            String t = Files.readString(st, StandardCharsets.US_ASCII);
            return t.startsWith("STATUS=") ? t.substring(7).split(" ")[0] : "MALFORMED";
        } catch (IOException e) {
            return "UNREADABLE";
        }
    }

    /** The attempt directory of the recording this process was admitted for (guest side). */
    public static Path attemptDirectory(PersistentGuard.Verdict v) {
        Object r = EvidenceSchedule.parseRecording(System.getenv(RECORDING_ENV));
        if (v.schedule() == null || !(r instanceof EvidenceSchedule.Recording x)) {
            throw new IllegalStateException("no admitted recording");
        }
        return evidenceMount().resolve(x.attemptPath(v.schedule().id()));
    }

    /**
     * Opens (or continues, for a later phase) the scheduled attempt: checks the recording against the schedule and the
     * attempt directories' state ({@link EvidenceSchedule#admissionProblem}) and writes {@code ADMISSION-<phase>.txt}
     * durably with create-new. Returns the refusal reason, or null.
     */
    public static String openAttempt(PersistentGuard.Verdict v, PersistentGuard.Request rq, String recorder, Path mount, String recording) {
        if (v.schedule() == null) {
            return "no admitted schedule";
        }
        Object r = EvidenceSchedule.parseRecording(recording);
        if (r instanceof String why) {
            return why;
        }
        EvidenceSchedule.Recording x = (EvidenceSchedule.Recording) r;
        if (!Files.isDirectory(mount)) {
            return "the evidence volume " + mount + " is not mounted";
        }
        Path dir = mount.resolve(x.attemptPath(v.schedule().id()));
        Path prev = x.attempt() > 1 ? dir.resolveSibling("a" + (x.attempt() - 1)) : null;
        java.util.Set<String> current = names(dir);
        String problem = EvidenceSchedule.admissionProblem(v.schedule(), x, rq.schedule(), rq.operation(), rq.guest(), rq.machineSha256(), recorder,
                current == null ? java.util.Set.of() : current, prev == null ? null : names(prev), prev == null ? null : statusOf(prev));
        if (problem != null) {
            return problem;
        }
        java.util.Map<String, String> a = new java.util.LinkedHashMap<>();
        a.put("SCHEDULE", v.schedule().id());
        a.put("SCHEDULE_SHA256", v.schedule().sha256());
        a.put("CASE", x.caseId());
        a.put("ATTEMPT", Integer.toString(x.attempt()));
        a.put("PHASE", x.phase());
        a.put("OPERATION", rq.operation());
        a.put("RESUMES", x.resumes() == 0 ? "none" : "a" + x.resumes());
        a.put("RECORDER", recorder);
        a.put("GUEST", rq.guest());
        a.put("GUEST_MACHINE", rq.machineSha256());
        a.put("AUTHORITY", v.record().get("record"));
        a.put("GENERATION", v.record().get("generation"));
        a.put("RECORD_SHA256", v.recordSha256());
        a.put("MEDIUM_DESCRIPTOR_SHA256", v.medium() == null ? "none" : v.medium().descriptorSha256());
        a.put("BASELINE", rq.headCommit());
        a.put("BUILD_SHA256", rq.buildSha256());
        a.put("SCRIPTS_SHA256", rq.scriptsSha256());
        a.put("JDK", rq.jdk().replace(' ', '_'));
        a.put("AT", Instant.now().toString());
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("ADMISSION-" + x.phase() + ".txt"), EvidenceSchedule.admissionText(a), StandardCharsets.US_ASCII,
                    java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE, java.nio.file.StandardOpenOption.DSYNC);
        } catch (IOException | RuntimeException e) {
            return "the admission of " + recording + " cannot be recorded durably: " + e.getClass().getSimpleName();
        }
        return null;
    }

    /** Exits 3 unless every output path lies inside the admitted attempt directory. */
    public static void requireInAttempt(PersistentGuard.Verdict v, Path... outputs) {
        Path dir = attemptDirectory(v).toAbsolutePath().normalize();
        for (Path o : outputs) {
            if (!o.toAbsolutePath().normalize().startsWith(dir) || o.toAbsolutePath().normalize().equals(dir)) {
                System.err.println("PERSISTENT PREPARATION GUARD: REFUSED. output " + o + " is outside the admitted attempt directory " + dir);
                System.exit(3);
            }
        }
    }

    /** True when this process was admitted for the last phase of its case (the phase that ends the attempt). */
    public static boolean lastPhase(PersistentGuard.Verdict v) {
        Object r = EvidenceSchedule.parseRecording(System.getenv(RECORDING_ENV));
        if (v.schedule() == null || !(r instanceof EvidenceSchedule.Recording x)) {
            return false;
        }
        var phases = v.schedule().cases().get(x.caseId()).phases();
        return phases.get(phases.size() - 1).name().equals(x.phase());
    }

    /** Ends the admitted attempt with a status (COMPLETE, FAILED, INVALID or INCONCLUSIVE); create-new and durable. */
    public static void closeAttempt(PersistentGuard.Verdict v, String status) {
        closeAttempt(attemptDirectory(v), (EvidenceSchedule.Recording) EvidenceSchedule.parseRecording(System.getenv(RECORDING_ENV)), status);
    }

    /** D4-45: the same, for an attempt directory and recording identity (the selfcheck's manufactured mount). */
    public static void closeAttempt(Path dir, EvidenceSchedule.Recording x, String status) {
        if (!EvidenceSchedule.STATUSES.contains(status)) {
            throw new IllegalArgumentException(status);
        }
        try {
            Files.writeString(dir.resolve("STATUS"), "STATUS=" + status + " CASE=" + x.caseId() + " ATTEMPT=" + x.attempt() + " AT="
                    + Instant.now() + "\n", StandardCharsets.US_ASCII, java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE,
                    java.nio.file.StandardOpenOption.DSYNC);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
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
