package gateb.run;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.LogLines;
import gateb.evidence.Manifest;
import gateb.guard.Au9Guard;
import gateb.guard.Git;
import gateb.guard.ReleaseScope;
import gateb.guard.ReleaseVerdict;
import gateb.guard.ShakedownGuard;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * TEST-ONLY. The authority under which a Gate B runner executes, and the only place that decides where its records go
 * and how its results are worded.
 * <ul>
 *   <li>{@link Kind#PROOF}: formal Gate B proof execution. Obtainable only by consuming this job's one-use release
 *       verdict ({@link ReleaseVerdict}; supplement Part C.3). Records go to the exclusively created run child
 *       {@code test-evidence/gate-b/<run_id>-<attempt>-<cell>/}; case results are the plan §4.6 outcomes, bound at
 *       production time to the retained job log ({@link LogLines}).</li>
 *   <li>{@link Kind#FIXTURE}: the non-proof evidence-integrity fixtures (K-11). Identical recording and reconciliation,
 *       in an explicitly given temporary directory; labelled, never formal evidence, and never obtainable from the proof
 *       entry point.</li>
 *   <li>{@link Kind#SHAKEDOWN}: D4-38 non-evidentiary harness shakedown. Obtainable only through
 *       {@link ShakedownGuard}. Records go to {@code test-evidence/gate-b-shakedown/}; every record carries the label
 *       {@value ShakedownGuard#LABEL}; a case result is an <b>observation</b> ({@code OBSERVED-…}), never a Gate B
 *       outcome; no {@code RESULT} file is written.</li>
 * </ul>
 * The kinds never mix: a proof run refuses when a shakedown is invoked in the same environment, and the shakedown guard
 * cannot satisfy the release.
 */
public final class RunMode {

    public enum Kind { PROOF, SHAKEDOWN, FIXTURE }

    /** Plan §4.6 outcome categories. */
    public enum Outcome { PASS, FAIL, INVALID, INCONCLUSIVE, NOT_RUN }

    public static final String PROOF_ROOT = "test-evidence/gate-b";
    public static final String SHAKEDOWN_ROOT = "test-evidence/gate-b-shakedown";
    public static final String FIXTURE_LABEL = "EVIDENCE-INTEGRITY FIXTURE — NOT GATE B EVIDENCE";
    /** Harness-owned records of an item directory written at close (bound by GATEB-FILE / GATEB-MANIFEST). */
    public static final String RESULT = "RESULT.txt";

    private final Kind kind;
    private final String authority;
    private final Path repositoryRoot;
    private final ReleaseVerdict.Binding release;
    private final Path runChild;
    private final String runTag;
    private final String cell;

    private RunMode(Kind kind, String authority, Path repositoryRoot, ReleaseVerdict.Binding release, Path runChild, String runTag,
                    String cell) {
        this.kind = kind;
        this.authority = authority;
        this.repositoryRoot = repositoryRoot;
        this.release = release;
        this.runChild = runChild;
        this.runTag = runTag;
        this.cell = cell;
    }

    /**
     * Formal proof execution for {@code cell}: consumes this job's one-use release verdict before any effect; exits 3 when
     * there is none, it does not match, it was already consumed, or any retired, mixed or shakedown authority is present.
     */
    public static RunMode proof(Path repositoryRoot, String cell) {
        ReleaseVerdict.Binding b;
        try {
            String temp = System.getenv("RUNNER_TEMP");
            b = ReleaseVerdict.consume(temp == null ? null : Path.of(temp), cell, System.getenv(),
                    Git.blob(repositoryRoot, "HEAD", ReleaseScope.PATH), Git.head(repositoryRoot),
                    Files.exists(repositoryRoot.resolve(Au9Guard.RECORD)) || Git.blob(repositoryRoot, "HEAD", Au9Guard.RECORD) != null,
                    Files.exists(repositoryRoot.resolve(Au9Guard.PERSISTENT_RECORD)));
        } catch (ReleaseVerdict.Refused r) {
            System.err.println("GATE-B GUARD: REFUSED. " + r.getMessage());
            System.exit(3);
            throw new IllegalStateException("unreachable");
        }
        Path child = repositoryRoot.resolve(PROOF_ROOT).resolve(b.runTag() + "-" + cell).toAbsolutePath().normalize();
        String auth = "release " + b.scope().label() + " run=" + b.run() + " attempt=" + b.attempt() + " cell=" + cell + " release="
                + b.release() + " executable=" + b.executable() + " scope-sha256=" + b.scopeSha256();
        System.err.println("GATE-B GUARD: verdict consumed: " + auth);
        return new RunMode(Kind.PROOF, auth, repositoryRoot, b, child, b.runTag(), cell);
    }

    /** Non-evidentiary shakedown: exits 4 unless a D4-38 shakedown is invoked. */
    public static RunMode shakedown(Path repositoryRoot) {
        String request = ShakedownGuard.requireInvoked(repositoryRoot);
        return new RunMode(Kind.SHAKEDOWN, ShakedownGuard.DECISION + " request " + request, repositoryRoot, null, null, null, null);
    }

    /** Evidence-integrity fixture in {@code runChild} (a temporary directory the caller created). Never formal evidence. */
    public static RunMode fixture(Path runChild, String runTag, String cell) {
        if (runChild.toAbsolutePath().normalize().toString().replace('\\', '/').contains("/" + PROOF_ROOT + "/")) {
            throw new IllegalArgumentException("a fixture never writes under " + PROOF_ROOT);
        }
        return new RunMode(Kind.FIXTURE, FIXTURE_LABEL, runChild, null, runChild.toAbsolutePath().normalize(), runTag, cell);
    }

    public Kind kind() {
        return kind;
    }

    public String authority() {
        return authority;
    }

    public ReleaseVerdict.Binding release() {
        return release;
    }

    /** The run child of a formal or fixture run ({@code <run_id>-<attempt>-<cell>}), null for a shakedown. */
    public Path runChild() {
        return runChild;
    }

    /** {@code <run_id>-<attempt>} of a formal or fixture run. */
    public String runTag() {
        return runTag;
    }

    public String cell() {
        return cell;
    }

    /** True for the recording discipline of formal runs (and of their fixtures). */
    public boolean bound() {
        return kind == Kind.PROOF || kind == Kind.FIXTURE;
    }

    public static String evidenceRoot(Kind kind) {
        return kind == Kind.SHAKEDOWN ? SHAKEDOWN_ROOT : PROOF_ROOT;
    }

    /** Shakedown: {@code <root>/<item>/<cell>/<runId>}. Formal and fixture: {@code <run child>/<item>}. */
    public Path runDir(String item, String cell, String runId) {
        if (bound()) {
            return runChild.resolve(safe(item)).toAbsolutePath().normalize();
        }
        return repositoryRoot.resolve(evidenceRoot(kind)).resolve(safe(item)).resolve(cell).resolve(runId)
                .toAbsolutePath().normalize();
    }

    /** How a case result is worded under this mode. A shakedown can never state a Gate B outcome. */
    public static String wording(Kind kind, Outcome outcome) {
        return kind == Kind.SHAKEDOWN ? "OBSERVED-" + outcome.name() : outcome.name();
    }

    public String wording(Outcome outcome) {
        return wording(kind, outcome);
    }

    public static String safe(String item) {
        return item.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** One account of an output requirement (Assignment 42 §2.3). */
    public record Account(String reqId, String how, String path, String sha256, long size, long evSeq) {
    }

    /** An output file bound at emission or adoption. */
    public record Emission(String item, String caseId, String reqId, String path, String sha256, long size) {
    }

    /**
     * Collects case results for one item directory and writes the mode-specific summary and the SHA-256 manifest.
     * Every case is recorded, including unsuccessful and harness-defective ones (D4-38: no selective retention).
     * <p>
     * Under a bound (formal or fixture) writer it also implements D4-46 Assignments 40 §3 and 42 §2–3: outputs enter the
     * item directory only through {@link #emit} or {@link #adopt}; every reviewed requirement of a case is accounted for
     * exactly once by the time the case is recorded; each record, output and absence is printed as a binding line; and
     * {@link #close} reconciles exact case and file populations before {@code RESULT.txt} and the manifest. A discrepancy
     * makes the affected case INVALID <b>for credit</b> while its producer outcome stays recorded and visible; nothing is
     * deleted, rewritten or repaired.
     */
    public final class Cases implements AutoCloseable {
        private final Path runDir;
        private final EvidenceWriter evidence;
        private final String item;
        private final List<Map<String, Object>> results = new ArrayList<>();
        private final List<String> caseLines = new ArrayList<>();
        private final Map<String, Map<String, Account>> accounts = new HashMap<>();
        private final Map<String, Emission> emitted = new LinkedHashMap<>();
        private final Map<String, List<String>> defects = new LinkedHashMap<>();
        private Map<String, String> snapshot = new TreeMap<>();
        private long lastCaseResultSeq;
        private boolean reconciliationFailed;

        public Cases(Path runDir, EvidenceWriter evidence, String item) throws IOException {
            this.runDir = runDir;
            this.evidence = evidence;
            this.item = item;
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("mode", kind.name());
            header.put("authority", authority);
            header.put("item", item);
            if (kind == Kind.SHAKEDOWN) {
                header.put("label", ShakedownGuard.LABEL);
            }
            if (kind == Kind.FIXTURE) {
                header.put("label", FIXTURE_LABEL);
            }
            lastCaseResultSeq = evidence.event("run-mode", header);
            if (evidence.isBound()) {
                snapshot = scan();
            }
        }

        public EvidenceWriter evidence() {
            return evidence;
        }

        public Path runDir() {
            return runDir;
        }

        public String item() {
            return item;
        }

        private PrintStream log() {
            return EvidenceWriter.runBinding().log();
        }

        private String run() {
            return EvidenceWriter.runBinding().run();
        }

        private String cellTag() {
            return EvidenceWriter.runBinding().cell();
        }

        private Matrix.Output requirement(String it, String caseId, String reqId) {
            if (!item.equals(it)) {
                throw new IllegalArgumentException("output for item " + it + " recorded in the directory of " + item);
            }
            for (Matrix.Output o : Matrix.outputs(it, caseId)) {
                if (o.id().equals(reqId)) {
                    return o;
                }
            }
            throw new IllegalArgumentException("requirement " + reqId + " is not in the output contract of " + it + " " + caseId);
        }

        private void account(String caseId, Account a) {
            Map<String, Account> m = accounts.computeIfAbsent(caseId, k -> new LinkedHashMap<>());
            if (m.containsKey(a.reqId())) {
                throw new IllegalStateException("requirement " + a.reqId() + " of " + item + " " + caseId + " is already accounted for");
            }
            m.put(a.reqId(), a);
        }

        /** Copies {@code source} exclusively to the requirement's contract path, hashes it and binds it at creation. */
        public void emit(String it, String caseId, String reqId, Path source) throws IOException {
            Matrix.Output o = requirement(it, caseId, reqId);
            if (accounts.getOrDefault(caseId, Map.of()).containsKey(reqId)) {
                throw new IllegalStateException("requirement " + reqId + " of " + it + " " + caseId + " is already accounted for");
            }
            Path target = runDir.resolve(o.path());
            Files.copy(source, target); // exclusive: fails if the path exists
            bindOutput(it, caseId, reqId, o.path(), target, "emitted");
        }

        /** Binds a file a nested producer wrote in place at the requirement's contract path (called when it returns). */
        public void adopt(String it, String caseId, String reqId) throws IOException {
            Matrix.Output o = requirement(it, caseId, reqId);
            if (accounts.getOrDefault(caseId, Map.of()).containsKey(reqId)) {
                throw new IllegalStateException("requirement " + reqId + " of " + it + " " + caseId + " is already accounted for");
            }
            Path target = runDir.resolve(o.path());
            if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("adopted output " + o.path() + " is not a regular file");
            }
            bindOutput(it, caseId, reqId, o.path(), target, "adopted");
        }

        private void bindOutput(String it, String caseId, String reqId, String rel, Path target, String how) throws IOException {
            String sha = Manifest.sha256(target);
            long size = Files.size(target);
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("item", it);
            e.put("case", caseId);
            e.put("reqId", reqId);
            e.put("how", how);
            e.put("path", rel);
            e.put("sha256", sha);
            e.put("size", size);
            long seq = evidence.event("output", e);
            account(caseId, new Account(reqId, how, rel, sha, size, seq));
            emitted.put(rel, new Emission(it, caseId, reqId, rel, sha, size));
            if (evidence.isBound()) {
                log().println(LogLines.line(LogLines.OUT, run(), cellTag(), LogLines.enc(evidence.writer()), LogLines.enc(it),
                        LogLines.enc(caseId), LogLines.enc(reqId), seq, sha, size, LogLines.enc(rel)));
                log().flush();
            }
        }

        /**
         * Records an absence ({@code NOT-RUN}, {@code ABORTED} or {@code CONDITION-NOT-MET:<name>}). Normally made by
         * {@link #record} itself; package-visible so that the evidence-integrity fixtures can place defective claims.
         */
        void absent(String it, String caseId, String reqId, String reason) throws IOException {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("item", it);
            e.put("case", caseId);
            e.put("reqId", reqId);
            e.put("reason", reason);
            long seq = evidence.event("absence", e);
            account(caseId, new Account(reqId, "absent:" + reason, null, null, -1, seq));
            if (evidence.isBound()) {
                log().println(LogLines.line(LogLines.ABSENT, run(), cellTag(), LogLines.enc(evidence.writer()), LogLines.enc(it),
                        LogLines.enc(caseId), LogLines.enc(reqId), seq, LogLines.enc(reason)));
                log().flush();
            }
        }

        private void defect(String caseId, String what) {
            defects.computeIfAbsent(caseId, k -> new ArrayList<>()).add(what);
        }

        public void record(String it, String caseId, Outcome outcome, String basis) throws IOException {
            record(it, caseId, outcome, basis, false);
        }

        /** A harness-defect record (aborted step, runner ended without recording): INVALID, unaccounted outputs ABORTED. */
        public void recordAborted(String it, String caseId, String basis) throws IOException {
            record(it, caseId, Outcome.INVALID, basis, true);
        }

        private void record(String it, String caseId, Outcome outcome, String basis, boolean aborted) throws IOException {
            if (evidence.isBound()) {
                accountAtRecord(it, caseId, outcome, aborted);
                crossCheckDelta(caseId);
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("item", it);
            r.put("case", caseId);
            r.put("result", wording(outcome));
            r.put("basis", basis);
            if (kind == Kind.SHAKEDOWN) {
                r.put("label", ShakedownGuard.LABEL);
            }
            long seq = evidence.event("case-result", r);
            lastCaseResultSeq = seq;
            r.put("evSeq", seq);
            results.add(r);
            if (evidence.isBound()) {
                String stored = evidence.redact(basis); // the basis exactly as the event stream holds it
                String basisSha = LogLines.sha256Hex(stored);
                String display = LogLines.basisDisplay(EvidenceWriter.Json.write(stored));
                caseLines.add(it + "\t" + caseId + "\t" + wording(outcome) + "\t" + seq + "\t" + basisSha + "\t" + display);
                log().println(LogLines.line(LogLines.CASE, run(), cellTag(), LogLines.enc(evidence.writer()), LogLines.enc(it),
                        LogLines.enc(caseId), wording(outcome), seq, basisSha, display));
                log().flush();
            } else {
                System.out.println("[" + (kind == Kind.SHAKEDOWN ? "SHAKEDOWN" : "PROOF") + "] " + it + " " + caseId
                        + ": " + wording(outcome) + " — " + basis);
            }
        }

        /** Assignment 42 §2.3 and the owner supplement: every requirement accounted for exactly once at record. */
        private void accountAtRecord(String it, String caseId, Outcome outcome, boolean aborted) throws IOException {
            Map<String, Account> have = accounts.getOrDefault(caseId, Map.of());
            List<String> spanTypes = evidence.typesAfter(lastCaseResultSeq);
            for (Matrix.Output o : Matrix.outputs(it, caseId)) {
                if (have.containsKey(o.id())) {
                    continue;
                }
                if (outcome == Outcome.NOT_RUN) {
                    absent(it, caseId, o.id(), "NOT-RUN");
                } else if (aborted) {
                    absent(it, caseId, o.id(), "ABORTED");
                } else if (o.when() == Matrix.When.CONDITIONAL) {
                    Matrix.Condition c = Matrix.condition(o.condition());
                    boolean applicable = spanTypes.contains(c.eventType());
                    if (applicable) {
                        defect(caseId, "required output " + o.id() + " missing although its condition " + c.name()
                                + " is established applicable by the bound event '" + c.eventType() + "'");
                    } else if (outcome == Outcome.INVALID) {
                        absent(it, caseId, o.id(), "CONDITION-NOT-MET:" + c.name());
                    } else {
                        defect(caseId, "required output " + o.id() + " has no account: condition " + c.name()
                                + " non-applicability is not established by bound observations (no '" + c.eventType()
                                + "' event, outcome " + outcome + ")");
                    }
                } else {
                    defect(caseId, "required output " + o.id() + " (" + o.path() + ") was never emitted");
                }
            }
            // Claims placed before the record are classified from the same bound observations (owner supplement).
            for (Matrix.Output o : Matrix.outputs(it, caseId)) {
                Account a = have.get(o.id());
                if (a == null || !a.how().startsWith("absent:CONDITION-NOT-MET:")) {
                    continue;
                }
                String claimed = a.how().substring("absent:".length());
                Matrix.Condition c = o.when() == Matrix.When.CONDITIONAL ? Matrix.condition(o.condition()) : null;
                if (c == null || !claimed.equals("CONDITION-NOT-MET:" + c.name())) {
                    defect(caseId, "UNSUPPORTED condition " + claimed + " for " + o.id());
                } else if (Files.exists(runDir.resolve(o.path()), LinkOption.NOFOLLOW_LINKS)) {
                    defect(caseId, "DEMONSTRABLY FALSE " + claimed + ": " + o.path() + " exists");
                } else if (spanTypes.contains(c.eventType())) {
                    defect(caseId, "CONTRADICTED " + claimed + ": bound event '" + c.eventType() + "' establishes applicability");
                } else if (outcome != Outcome.INVALID && outcome != Outcome.NOT_RUN) {
                    defect(caseId, "INSUFFICIENT observations for " + claimed + " (outcome " + outcome + ")");
                }
            }
            if (outcome == Outcome.PASS) {
                for (Account a : have.values()) {
                    if (a.how().startsWith("absent:") && !a.how().startsWith("absent:CONDITION-NOT-MET:")) {
                        defect(caseId, "absence " + a.how() + " of " + a.reqId() + " cannot accompany PASS");
                    }
                }
            }
        }

        /** Assignment 42 §2.4: the directory delta since the previous record must equal this case's bound outputs. */
        private void crossCheckDelta(String caseId) throws IOException {
            Map<String, String> now = scan();
            Set<String> mine = new LinkedHashSet<>();
            for (Account a : accounts.getOrDefault(caseId, Map.of()).values()) {
                if (a.path() != null) {
                    mine.add(a.path());
                }
            }
            for (Map.Entry<String, String> e : now.entrySet()) {
                String prev = snapshot.get(e.getKey());
                if (e.getValue().equals(prev)) {
                    continue;
                }
                Emission em = emitted.get(e.getKey());
                if (em == null) {
                    defect(caseId, "unexpected file " + e.getKey() + " present at this record (not emitted or adopted)");
                } else if (!em.sha256().equals(e.getValue())) {
                    defect(em.caseId(), "output " + e.getKey() + " substituted after its binding (cross-case modification seen at "
                            + caseId + ")");
                    if (!em.caseId().equals(caseId)) {
                        defect(caseId, "cross-case modification of " + e.getKey() + " (bound to " + em.caseId() + ")");
                    }
                } else if (!mine.contains(e.getKey())) {
                    defect(caseId, "file " + e.getKey() + " appeared at this record but is bound to " + em.caseId());
                }
            }
            for (String p : snapshot.keySet()) {
                if (!now.containsKey(p) && emitted.containsKey(p)) {
                    defect(emitted.get(p).caseId(), "bound output " + p + " missing at a later record");
                }
            }
            for (String p : mine) {
                if (!now.containsKey(p)) {
                    defect(caseId, "bound output " + p + " missing at its own record");
                }
            }
            snapshot = now;
        }

        /** Regular files of the item directory, excluding bound evidence streams and the close-time harness records. */
        private Map<String, String> scan() throws IOException {
            Set<Path> streams = new java.util.HashSet<>();
            for (EvidenceWriter w : EvidenceWriter.boundWriters()) {
                streams.add(w.runDir().resolve("events.jsonl").toAbsolutePath().normalize());
            }
            Map<String, String> m = new TreeMap<>();
            Path base = runDir.toAbsolutePath().normalize();
            try (Stream<Path> s = Files.walk(base)) {
                for (Path p : s.toList()) {
                    Path a = p.toAbsolutePath().normalize();
                    if (a.equals(base) || Files.isDirectory(a, LinkOption.NOFOLLOW_LINKS) || streams.contains(a)) {
                        continue;
                    }
                    String rel = base.relativize(a).toString().replace('\\', '/');
                    if (rel.equals(RESULT) || rel.equals(Manifest.NAME)) {
                        continue;
                    }
                    m.put(rel, Files.isRegularFile(a, LinkOption.NOFOLLOW_LINKS) ? Manifest.sha256(a) : "not-a-regular-file");
                }
            }
            return m;
        }

        public List<Map<String, Object>> results() {
            return List.copyOf(results);
        }

        /** In-process integrity defects per case (early detection; the verifier is authoritative). */
        public Map<String, List<String>> defects() {
            return Map.copyOf(defects);
        }

        /** True when the in-process reconciliation at close found any discrepancy. */
        public boolean reconciliationFailed() {
            return reconciliationFailed;
        }

        /** Assignment 40 §3.4(3): plan cases exactly once; supplementary and pseudo records at most once; nothing else. */
        private void reconcilePopulation() {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (Map<String, Object> r : results) {
                if (!item.equals(r.get("item"))) {
                    defect(String.valueOf(r.get("case")), "record for item " + r.get("item") + " in the directory of " + item);
                }
                counts.merge(String.valueOf(r.get("case")), 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                String c = e.getKey();
                boolean plan = Matrix.isPlanCase(item, c);
                boolean known = plan || Matrix.supplementary(item).contains(c) || Matrix.PSEUDO_CASES.contains(c);
                if (!known) {
                    defect(c, "extra case record outside the schedule");
                }
                if (e.getValue() > 1) {
                    defect(c, "duplicated case record (" + e.getValue() + " records)");
                }
            }
            for (Matrix.Case c : Matrix.cases(item)) {
                if (!counts.containsKey(c.id())) {
                    defect(c.id(), "expected case has no record");
                }
            }
        }

        /** Assignment 40 §3.4(1): the final item-directory population equals the bound outputs, byte for byte. */
        private void reconcileFiles() throws IOException {
            Map<String, String> fin = scan();
            for (Map.Entry<String, String> e : fin.entrySet()) {
                Emission em = emitted.get(e.getKey());
                if (em == null) {
                    defect("(directory)", "extra file " + e.getKey() + " (never emitted or adopted)");
                } else if (!em.sha256().equals(e.getValue())) {
                    defect(em.caseId(), "substituted file " + e.getKey() + " (digest differs from its binding)");
                }
            }
            for (Emission em : emitted.values()) {
                if (!fin.containsKey(em.path())) {
                    defect(em.caseId(), "missing file " + em.path() + " (bound, absent at close)");
                }
            }
        }

        /** Assignment 42 §3(1): each bound writer of this directory re-chains from its final bytes. */
        private void reconcileStreams() throws IOException {
            Path base = runDir.toAbsolutePath().normalize();
            for (EvidenceWriter w : EvidenceWriter.boundWriters()) {
                Path f = w.runDir().resolve("events.jsonl").toAbsolutePath().normalize();
                if (!f.startsWith(base)) {
                    continue;
                }
                List<String> lines = new ArrayList<>();
                byte[] bytes = Files.readAllBytes(f);
                String text = new String(bytes, StandardCharsets.UTF_8);
                if (!text.isEmpty() && !text.endsWith("\n")) {
                    defect("(stream)", w.writer() + " does not end with a complete line");
                }
                for (String l : text.split("\n", -1)) {
                    lines.add(l);
                }
                if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
                    lines.remove(lines.size() - 1);
                }
                List<String> bound = w.lineDigests();
                if (lines.size() != bound.size()) {
                    defect("(stream)", w.writer() + " has " + lines.size() + " lines; " + bound.size() + " were bound");
                }
                for (int i = 0; i < Math.min(lines.size(), bound.size()); i++) {
                    if (!LogLines.sha256Hex(lines.get(i)).equals(bound.get(i))) {
                        defect("(stream)", w.writer() + " event " + (i + 1) + " differs from its bound digest");
                    }
                }
            }
        }

        @Override
        public void close() throws IOException {
            if (!evidence.isBound()) {
                closeUnbound();
                return;
            }
            reconcilePopulation();
            reconcileFiles();
            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("item", item);
            rec.put("defects", new TreeMap<>(defects));
            evidence.event("reconciliation", rec);
            evidence.close();
            reconcileStreams();
            reconciliationFailed = !defects.isEmpty();
            StringBuilder b = new StringBuilder();
            b.append(resultHeader(run(), cellTag(), item));
            for (String l : caseLines) {
                b.append(l).append('\n');
            }
            b.append("RECONCILIATION: ").append(reconciliationFailed ? "FAILED" : "OK").append('\n');
            for (Map.Entry<String, List<String>> e : new TreeMap<>(defects).entrySet()) {
                for (String d : e.getValue()) {
                    b.append("INVALID-FOR-CREDIT\t").append(e.getKey()).append('\t').append(d).append('\n');
                }
            }
            Path result = runDir.resolve(RESULT);
            Files.writeString(result, b.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            String rel = runChild.relativize(result.toAbsolutePath().normalize()).toString().replace('\\', '/');
            log().println(LogLines.line(LogLines.FILE, run(), cellTag(), LogLines.enc(rel), Manifest.sha256(result)));
            Path m = Manifest.write(runDir);
            String mrel = runChild.relativize(m.toAbsolutePath().normalize()).toString().replace('\\', '/');
            log().println(LogLines.line(LogLines.MANIFEST, run(), cellTag(), LogLines.enc(mrel), Manifest.sha256(m)));
            for (String line : Files.readAllLines(m, StandardCharsets.UTF_8)) {
                int sp = line.indexOf("  ");
                if (sp == 64) {
                    log().println(LogLines.line(LogLines.MANLINE, run(), cellTag(), LogLines.enc(mrel), line.substring(0, 64),
                            LogLines.enc(line.substring(66))));
                }
            }
            log().println(LogLines.line(LogLines.RECON, run(), cellTag(), LogLines.enc(item), reconciliationFailed ? "FAILED" : "OK",
                    defects.values().stream().mapToInt(List::size).sum()));
            log().flush();
        }

        private void closeUnbound() throws IOException {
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
            String name = kind == Kind.SHAKEDOWN ? "SHAKEDOWN-OBSERVATIONS.txt" : RESULT;
            evidence.close();
            Files.writeString(runDir.resolve(name), b.toString(), StandardCharsets.UTF_8);
            Manifest.write(runDir);
        }
    }

    /** The canonical header of an item's {@code RESULT.txt}; the case lines follow, one per {@code GATEB-CASE} line. */
    public static String resultHeader(String run, String cell, String item) {
        return "GAS-GATEB-RESULT v1\nrun=" + run + "\ncell=" + cell + "\nitem=" + item
                + "\ncolumns=item\tcase\toutcome\tev-seq\tbasis-sha256\tbasis (display)\n";
    }
}
