package gateb.run;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.Manifest;
import gateb.guard.Au9Guard;
import gateb.guard.ShakedownGuard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY. The authority under which a Gate B runner executes, and the only place that decides where its records go
 * and how its results are worded.
 * <ul>
 *   <li>{@link Kind#PROOF}: formal Gate B proof execution. Obtainable only through {@link Au9Guard} (AU-9). Records go
 *       to {@code test-evidence/gate-b/}; case results are the plan §4.6 outcomes.</li>
 *   <li>{@link Kind#SHAKEDOWN}: D4-38 non-evidentiary harness shakedown. Obtainable only through
 *       {@link ShakedownGuard}. Records go to {@code test-evidence/gate-b-shakedown/}; every record carries the label
 *       {@value ShakedownGuard#LABEL}; a case result is an <b>observation</b> ({@code OBSERVED-…}), never a Gate B
 *       outcome; no {@code RESULT} file is written.</li>
 * </ul>
 * The two never mix: a proof run refuses when a shakedown is invoked in the same environment, and the shakedown guard
 * cannot satisfy the AU-9 guard.
 */
public final class RunMode {

    public enum Kind { PROOF, SHAKEDOWN }

    /** Plan §4.6 outcome categories. */
    public enum Outcome { PASS, FAIL, INVALID, INCONCLUSIVE, NOT_RUN }

    public static final String PROOF_ROOT = "test-evidence/gate-b";
    public static final String SHAKEDOWN_ROOT = "test-evidence/gate-b-shakedown";

    private final Kind kind;
    private final String authority;
    private final Path repositoryRoot;

    private RunMode(Kind kind, String authority, Path repositoryRoot) {
        this.kind = kind;
        this.authority = authority;
        this.repositoryRoot = repositoryRoot;
    }

    /** Formal proof execution: exits 3 unless AU-9 is recorded, and refuses if a shakedown is invoked alongside. */
    public static RunMode proof(Path repositoryRoot) {
        Au9Guard.requireAuthorized(repositoryRoot);
        if (System.getenv(ShakedownGuard.ENV) != null) {
            System.err.println("GATE-B GUARD: REFUSED. " + ShakedownGuard.ENV + " is set: proof and shakedown never mix");
            System.exit(3);
        }
        return new RunMode(Kind.PROOF, Au9Guard.evaluate(repositoryRoot).detail(), repositoryRoot);
    }

    /** Non-evidentiary shakedown: exits 4 unless a D4-38 shakedown is invoked. */
    public static RunMode shakedown(Path repositoryRoot) {
        String request = ShakedownGuard.requireInvoked(repositoryRoot);
        return new RunMode(Kind.SHAKEDOWN, ShakedownGuard.DECISION + " request " + request, repositoryRoot);
    }

    public Kind kind() {
        return kind;
    }

    public String authority() {
        return authority;
    }

    public static String evidenceRoot(Kind kind) {
        return kind == Kind.PROOF ? PROOF_ROOT : SHAKEDOWN_ROOT;
    }

    /** {@code <root>/<item>/<cell>/<runId>} under the repository. */
    public Path runDir(String item, String cell, String runId) {
        return repositoryRoot.resolve(evidenceRoot(kind)).resolve(safe(item)).resolve(cell).resolve(runId)
                .toAbsolutePath().normalize();
    }

    /** How a case result is worded under this mode. A shakedown can never state a Gate B outcome. */
    public static String wording(Kind kind, Outcome outcome) {
        return kind == Kind.PROOF ? outcome.name() : "OBSERVED-" + outcome.name();
    }

    public String wording(Outcome outcome) {
        return wording(kind, outcome);
    }

    static String safe(String item) {
        return item.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /**
     * Collects case results for one run directory and writes the mode-specific summary and the SHA-256 manifest.
     * Every case is recorded, including unsuccessful and harness-defective ones (D4-38: no selective retention).
     */
    public final class Cases implements AutoCloseable {
        private final Path runDir;
        private final EvidenceWriter evidence;
        private final List<Map<String, Object>> results = new ArrayList<>();

        public Cases(Path runDir, EvidenceWriter evidence) throws IOException {
            this.runDir = runDir;
            this.evidence = evidence;
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("mode", kind.name());
            header.put("authority", authority);
            if (kind == Kind.SHAKEDOWN) {
                header.put("label", ShakedownGuard.LABEL);
            }
            evidence.event("run-mode", header);
        }

        public EvidenceWriter evidence() {
            return evidence;
        }

        public Path runDir() {
            return runDir;
        }

        public void record(String item, String caseId, Outcome outcome, String basis) throws IOException {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("item", item);
            r.put("case", caseId);
            r.put("result", wording(outcome));
            r.put("basis", basis);
            if (kind == Kind.SHAKEDOWN) {
                r.put("label", ShakedownGuard.LABEL);
            }
            results.add(r);
            evidence.event("case-result", r);
            System.out.println("[" + (kind == Kind.SHAKEDOWN ? "SHAKEDOWN" : "PROOF") + "] " + item + " " + caseId
                    + ": " + wording(outcome) + " — " + basis);
        }

        public List<Map<String, Object>> results() {
            return List.copyOf(results);
        }

        @Override
        public void close() throws IOException {
            StringBuilder b = new StringBuilder();
            if (kind == Kind.SHAKEDOWN) {
                b.append(ShakedownGuard.LABEL).append('\n');
                b.append("Observations only. No line below is a Gate B outcome or counts toward Gate B.\n");
            }
            b.append("authority: ").append(authority).append('\n');
            for (Map<String, Object> r : results) {
                b.append(r.get("item")).append('\t').append(r.get("case")).append('\t').append(r.get("result"))
                        .append('\t').append(r.get("basis")).append('\n');
            }
            String name = kind == Kind.PROOF ? "RESULT.txt" : "SHAKEDOWN-OBSERVATIONS.txt";
            evidence.close();
            Files.writeString(runDir.resolve(name), b.toString(), StandardCharsets.UTF_8);
            Manifest.write(runDir);
        }
    }
}
