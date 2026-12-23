package gateb.evidence;

import gateb.guard.ReleaseDecision;
import gateb.guard.ReleaseScope;
import gateb.legacy.ApprovedExecutables;
import gateb.run.Eligibility;
import gateb.run.FormalRun;
import gateb.run.Matrix;
import gateb.run.Partition;
import gateb.run.RunMode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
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
 * TEST-ONLY independent verifier of one formal run child (D4-46 Assignments 40 §3.4 and 42 §3; owner supplement to
 * Assignment 44). Inputs: the <b>retained job log</b> of the cell's job (authoritative), the preserved run child, and
 * optionally the approved scope and the run's review record. It never trusts the producer's own reconciliation; it
 * re-derives everything from the log binding lines and the bytes.
 * <ol>
 *   <li>Streams: each bound {@code events.jsonl} re-chains from its final bytes and equals its {@code GATEB-EV} lines and
 *       its single {@code GATEB-EVEND}; no unbound stream exists.</li>
 *   <li>Case records: each {@code GATEB-CASE} names a {@code case-result} event with equal item, case, outcome and basis
 *       digest; every {@code case-result} event is logged.</li>
 *   <li>Population: plan cases exactly once; supplementary and pseudo records at most once; nothing else.</li>
 *   <li>Outputs and absences: each {@code GATEB-OUT} / {@code GATEB-ABSENT} names its event; every contract requirement of
 *       a recorded case is accounted for exactly once; conditional absences are classified from bound observations.</li>
 *   <li>Files: the item directory holds exactly the bound streams, the bound outputs (byte-equal), {@code RESULT.txt}
 *       (equal to the canonical rendering of the logged case lines) and the manifest (file = {@code GATEB-MANLINE} lines
 *       = recomputed digests).</li>
 *   <li>Run level: {@code run.json} = {@code GATEB-RUNJSON}; the run-level manifest and {@code COMPLETION.json} are bound;
 *       exactly one {@code GATEB-COMPLETE} whose {@code bind} recomputes; scope and review record agree when given;
 *       Proof 1 case execution is derivable from verified prerequisite results.</li>
 * </ol>
 * Original outcomes are always reported; a defect withholds credit (INVALID FOR CREDIT) and never rewrites an outcome.
 * <p>
 * <b>D4-46 Assignment 46 corrections.</b> HI-01: {@code GATEB-COMPLETE} must be the single terminal binding line, directly
 * after the bound {@code COMPLETION.json} and run-level manifest; every field of {@code COMPLETION.json} (items,
 * scheduled and recorded cases, reconciliation, failed items, not-implemented, exit) is re-derived from the bound lines
 * and must agree, as must the producer's per-case reconciliation defects in {@code RESULT.txt} and, in formal mode, the
 * platform's job and step conclusions. HI-02: <b>formal mode</b> ({@link FormalInputs}, every input obtained
 * independently of the producer) derives the expected population from the approved partition bytes, reconciles run,
 * attempt, job, cell, release, executable, scope, review record, artifact digest and contents, the actually connected
 * PostgreSQL major and the AU-6 digests, requires every stream to have been produced in proof mode, and re-derives every
 * dependency edge after the verifier's own defects (retrospective eligibility). Without formal inputs the result is
 * <b>integrity only</b>: never formal credit. HI-03: on Windows cells a refused point of privileged use must be followed
 * by NOT RUN for the item's remaining cases and every later stage.
 */
public final class FormalEvidenceVerifier {

    /** Classification of a conditional requirement of one case (owner supplement, K-11b). */
    public enum Condition {
        /** Applicability established and the output is bound. */
        APPLICABLE_PRESENT,
        /** Non-applicability established by bound observations; the absence is accepted. */
        NON_APPLICABLE_ESTABLISHED,
        /** Applicability established (bound event) but the output is missing without an absence claim. */
        APPLICABLE_MISSING,
        /** A correctly named CONDITION-NOT-MET absence contradicted by a bound applicability event. */
        CONTRADICTED,
        /** A claimed condition that is not the requirement's contract condition (or an unconditional requirement). */
        UNSUPPORTED,
        /** A claimed non-applicability refuted by the bytes: the output exists at its contract path. */
        DEMONSTRABLY_FALSE,
        /** Neither applicability nor non-applicability is established by bound observations. */
        INSUFFICIENT
    }

    /**
     * One case: its original outcome; {@code integrity} when no defect concerns it; {@code creditable} only in formal mode,
     * with integrity, and for a PASS, FAIL or INCONCLUSIVE outcome.
     */
    public record CaseVerdict(String item, String caseId, String outcome, boolean creditable, boolean integrity, List<String> reasons) {
    }

    /**
     * Formal verification inputs, each obtained independently of the producer and its run child (procedure §5): the
     * scope blob of the release commit, the partition blob of the executable, the owner-dispositioned executable E, the
     * platform run record of attempt 1, the job record of the cell's Proofs job, the run's review record, the run's
     * artifact list, the downloaded artifact archive, and the approved AU-6 digest map blob of E.
     */
    public record FormalInputs(byte[] scopeBytes, byte[] partitionBytes, String expectedExecutable, Object runRecord, Object jobRecord,
                               Object approvalsBody, Object artifactsRecord, Path artifactZip, String au6Approved) {
    }

    public record ConditionFinding(String item, String caseId, String reqId, String claimed, Condition status) {
    }

    public record Report(String runTag, String cell, List<String> runDefects, Map<String, List<String>> itemDefects,
                         List<CaseVerdict> cases, List<ConditionFinding> conditions, boolean complete, boolean formal) {
        /** Integrity verified (no defect anywhere); formal credit additionally requires {@link #formal}. */
        public boolean ok() {
            return runDefects.isEmpty() && itemDefects.values().stream().allMatch(List::isEmpty)
                    && cases.stream().allMatch(c -> c.reasons().isEmpty());
        }

        public CaseVerdict verdict(String item, String caseId) {
            return cases.stream().filter(c -> c.item().equals(item) && c.caseId().equals(caseId)).findFirst().orElse(null);
        }

        public ConditionFinding condition(String item, String caseId, String reqId) {
            return conditions.stream().filter(c -> c.item().equals(item) && c.caseId().equals(caseId) && c.reqId().equals(reqId))
                    .findFirst().orElse(null);
        }
    }

    private FormalEvidenceVerifier() {
    }

    private record Ev(long seq, String type, Map<String, Object> data) {
    }

    private record CaseLine(String writer, String item, String caseId, String outcome, long seq, String basisSha, String display) {
    }

    private record Acct(String writer, String item, String caseId, String reqId, long seq, String sha, long size, String path,
                        String reason) {
    }

    private static final class State {
        final List<String> run = new ArrayList<>();
        final Map<String, List<String>> items = new TreeMap<>();
        final Map<String, List<String>> cases = new HashMap<>();
        final List<ConditionFinding> conditions = new ArrayList<>();

        void item(String item, String d) {
            items.computeIfAbsent(item, k -> new ArrayList<>()).add(d);
        }

        void kase(String item, String c, String d) {
            cases.computeIfAbsent(item + "\u0000" + c, k -> new ArrayList<>()).add(d);
        }
    }

    public static Report verify(List<String> log, Path child, FormalInputs in) throws IOException {
        boolean formal = in != null;
        State st = new State();
        child = child.toAbsolutePath().normalize();
        List<LogLines.Line> lines = LogLines.parse(log);
        for (LogLines.Line l : lines) {
            if (l.kind().equals("MALFORMED")) {
                st.run.add("malformed binding line at log line " + l.position() + ": " + l.fields().get(0));
            }
        }
        // ---- run identity --------------------------------------------------------------------------------------------
        List<LogLines.Line> runJsons = of(lines, LogLines.RUNJSON);
        String runTag = null;
        String cell = null;
        Map<String, Object> runRec = null;
        if (runJsons.size() != 1) {
            st.run.add("expected exactly one GATEB-RUNJSON line, found " + runJsons.size());
        }
        if (!runJsons.isEmpty()) {
            runTag = runJsons.get(0).fields().get(0);
            cell = runJsons.get(0).fields().get(1);
        }
        if (runTag == null) {
            return new Report(null, null, st.run, st.items, List.of(), List.of(), false, in != null);
        }
        for (LogLines.Line l : lines) {
            if (!l.kind().equals("MALFORMED") && (!l.fields().get(0).equals(runTag) || !l.fields().get(1).equals(cell))) {
                st.run.add("binding line of another run or cell at log line " + l.position() + " (" + l.kind() + " " + l.fields().get(0)
                        + " " + l.fields().get(1) + ")");
            }
        }
        if (!child.getFileName().toString().equals(runTag + "-" + cell)) {
            st.run.add("run child " + child.getFileName() + " is not " + runTag + "-" + cell);
        }
        Path rj = child.resolve(FormalRun.RUN_JSON);
        if (!Files.isRegularFile(rj, LinkOption.NOFOLLOW_LINKS)) {
            st.run.add("run.json missing");
        } else {
            String text = Files.readString(rj, StandardCharsets.UTF_8);
            if (!text.equals(runJsons.get(0).fields().get(2) + "\n")) {
                st.run.add("run.json differs from its GATEB-RUNJSON line");
            }
            checkFileLine(st, lines, FormalRun.RUN_JSON, rj);
            try {
                runRec = asMap(JsonParse.parse(text.strip()));
            } catch (IllegalArgumentException e) {
                st.run.add("run.json is not valid JSON: " + e.getMessage());
            }
        }
        if (runRec != null && !(runRec.get("run") + "-" + runRec.get("attempt")).equals(runTag)) {
            st.run.add("run.json run/attempt do not match the log run " + runTag);
        }
        if (runRec != null && !String.valueOf(runRec.get("cell")).equals(cell)) {
            st.run.add("run.json cell does not match the log cell");
        }
        // ---- streams -------------------------------------------------------------------------------------------------
        Map<String, List<LogLines.Line>> evByWriter = new LinkedHashMap<>();
        for (LogLines.Line l : of(lines, LogLines.EV)) {
            evByWriter.computeIfAbsent(l.fields().get(2), k -> new ArrayList<>()).add(l);
        }
        Map<String, List<LogLines.Line>> endByWriter = new LinkedHashMap<>();
        for (LogLines.Line l : of(lines, LogLines.EVEND)) {
            endByWriter.computeIfAbsent(l.fields().get(2), k -> new ArrayList<>()).add(l);
        }
        Map<String, Map<Long, Ev>> events = new HashMap<>();
        Set<String> sound = new LinkedHashSet<>();
        Set<String> writers = new LinkedHashSet<>(evByWriter.keySet());
        writers.addAll(endByWriter.keySet());
        for (String w : writers) {
            String item = itemOfWriter(w);
            List<String> before = new ArrayList<>(st.items.getOrDefault(item, List.of()));
            Map<Long, Ev> evs = verifyStream(st, child, w, item, evByWriter.getOrDefault(w, List.of()), endByWriter.getOrDefault(w, List.of()));
            events.put(w, evs);
            if (st.items.getOrDefault(item, List.of()).size() == before.size()) {
                sound.add(w);
            }
        }
        Set<String> boundStreams = new LinkedHashSet<>(writers);
        try (Stream<Path> s = Files.walk(child)) {
            for (Path p : s.filter(p -> p.getFileName().toString().equals("events.jsonl")).toList()) {
                String rel = child.relativize(p).toString().replace('\\', '/');
                if (!boundStreams.contains(rel)) {
                    st.item(itemOfWriter(rel), "unbound event stream " + rel + " (no GATEB-EV lines in the log)");
                }
            }
        }
        // ---- case records --------------------------------------------------------------------------------------------
        List<CaseLine> caseLines = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.CASE)) {
            List<String> f = l.fields();
            caseLines.add(new CaseLine(f.get(2), f.get(3), f.get(4), f.get(5), parseLong(f.get(6)), f.get(7), f.get(8)));
        }
        Set<String> loggedCaseEvents = new LinkedHashSet<>();
        for (CaseLine c : caseLines) {
            Ev e = events.getOrDefault(c.writer(), Map.of()).get(c.seq());
            loggedCaseEvents.add(c.writer() + "#" + c.seq());
            if (e == null || !e.type().equals("case-result")) {
                st.kase(c.item(), c.caseId(), "GATEB-CASE names no case-result event at " + c.writer() + " #" + c.seq());
                continue;
            }
            if (!c.item().equals(e.data().get("item")) || !c.caseId().equals(e.data().get("case"))
                    || !c.outcome().equals(e.data().get("result"))) {
                st.kase(c.item(), c.caseId(), "GATEB-CASE differs from its case-result event (item, case or outcome)");
            }
            if (!(e.data().get("basis") instanceof String b) || !LogLines.sha256Hex(b).equals(c.basisSha())) {
                st.kase(c.item(), c.caseId(), "basis digest differs from the case-result event");
            }
            if (!itemOfWriter(c.writer()).equals(c.item())) {
                st.kase(c.item(), c.caseId(), "case recorded by writer " + c.writer() + " of another item");
            }
        }
        for (Map.Entry<String, Map<Long, Ev>> w : events.entrySet()) {
            for (Ev e : w.getValue().values()) {
                if (e.type().equals("case-result") && !loggedCaseEvents.contains(w.getKey() + "#" + e.seq())) {
                    st.item(itemOfWriter(w.getKey()), "case-result event #" + e.seq() + " of " + w.getKey() + " has no GATEB-CASE line");
                }
            }
        }
        // ---- population ----------------------------------------------------------------------------------------------
        List<String> claimedItems = new ArrayList<>();
        if (runRec != null && runRec.get("items") instanceof List<?> l) {
            for (Object o : l) {
                claimedItems.add(String.valueOf(o));
            }
        }
        ReleaseScope.Scope scope = null;
        List<String> expectedItems = new ArrayList<>(claimedItems);
        if (formal) {
            // HI-02: the expected population is the approved partition's, independently of the producer's run.json.
            ReleaseScope.Parsed sp = in.scopeBytes() == null ? null : ReleaseScope.parse(in.scopeBytes());
            scope = sp == null ? null : sp.scope();
            if (scope == null) {
                st.run.add("approved scope not supplied or refused: " + (sp == null ? "absent" : sp.refusal()));
            }
            Partition.Result part = null;
            if (scope != null && in.partitionBytes() != null) {
                if (!LogLines.hex(LogLines.sha256(in.partitionBytes())).equals(scope.partitionSha256())) {
                    st.run.add("supplied partition bytes do not match the approved partition-sha256");
                } else {
                    part = Partition.parse(in.partitionBytes(), scope.partitionName());
                    if (!part.valid()) {
                        st.run.add("approved partition refused: " + part.reason());
                        part = null;
                    }
                }
            } else if (in.partitionBytes() == null) {
                st.run.add("approved partition bytes not supplied");
            }
            expectedItems = part == null ? new ArrayList<>() : new ArrayList<>(part.items());
            if (part != null && !claimedItems.equals(part.items())) {
                st.run.add("run.json items " + claimedItems + " differ from the approved partition's items " + part.items());
            }
        }
        if (cell != null && cell.startsWith("W") && runRec != null) {
            expectedItems.add(0, "Prerequisite 8");
        }
        for (String item : claimedItems) {
            if (!expectedItems.contains(item)) {
                st.item(item, "item claimed by run.json is outside the approved partition");
            }
        }
        Map<String, Map<String, Integer>> counts = new LinkedHashMap<>();
        for (CaseLine c : caseLines) {
            counts.computeIfAbsent(c.item(), k -> new LinkedHashMap<>()).merge(c.caseId(), 1, Integer::sum);
        }
        for (String item : counts.keySet()) {
            if (!expectedItems.contains(item)) {
                st.item(item, "records for an item outside the run's partition");
            }
        }
        for (String item : expectedItems) {
            Map<String, Integer> m = counts.getOrDefault(item, Map.of());
            for (Map.Entry<String, Integer> e : m.entrySet()) {
                boolean plan = Matrix.isPlanCase(item, e.getKey());
                if (!plan && !Matrix.supplementary(item).contains(e.getKey()) && !Matrix.PSEUDO_CASES.contains(e.getKey())) {
                    st.kase(item, e.getKey(), "extra case record outside the schedule");
                }
                if (e.getValue() > 1) {
                    st.kase(item, e.getKey(), "duplicated case record (" + e.getValue() + ")");
                }
            }
            for (Matrix.Case c : Matrix.cases(item)) {
                if (!m.containsKey(c.id())) {
                    st.kase(item, c.id(), "expected case has no record");
                }
            }
            if (!Files.isDirectory(child.resolve(RunMode.safe(item)), LinkOption.NOFOLLOW_LINKS)) {
                st.item(item, "item directory missing");
            }
        }
        // ---- outputs, absences, accounting ---------------------------------------------------------------------------
        List<Acct> accts = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.OUT)) {
            List<String> f = l.fields();
            accts.add(new Acct(f.get(2), f.get(3), f.get(4), f.get(5), parseLong(f.get(6)), f.get(7), parseLong(f.get(8)), f.get(9), null));
        }
        for (LogLines.Line l : of(lines, LogLines.ABSENT)) {
            List<String> f = l.fields();
            accts.add(new Acct(f.get(2), f.get(3), f.get(4), f.get(5), parseLong(f.get(6)), null, -1, null, f.get(7)));
        }
        Map<String, List<Acct>> byReq = new LinkedHashMap<>();
        for (Acct a : accts) {
            byReq.computeIfAbsent(a.item() + "\u0000" + a.caseId() + "\u0000" + a.reqId(), k -> new ArrayList<>()).add(a);
            Ev e = events.getOrDefault(a.writer(), Map.of()).get(a.seq());
            String type = a.reason() == null ? "output" : "absence";
            if (e == null || !e.type().equals(type) || !a.item().equals(e.data().get("item")) || !a.caseId().equals(e.data().get("case"))
                    || !a.reqId().equals(e.data().get("reqId"))) {
                st.kase(a.item(), a.caseId(), "binding line for " + a.reqId() + " names no matching " + type + " event");
                continue;
            }
            if (a.reason() != null && !a.reason().equals(e.data().get("reason"))) {
                st.kase(a.item(), a.caseId(), "absence reason of " + a.reqId() + " differs from its event");
            }
            if (a.reason() == null) {
                if (!a.path().equals(e.data().get("path")) || !a.sha().equals(e.data().get("sha256"))
                        || !String.valueOf(a.size()).equals(String.valueOf(e.data().get("size")))) {
                    st.kase(a.item(), a.caseId(), "output binding of " + a.reqId() + " differs from its event");
                }
                Matrix.Output o = contract(a.item(), a.caseId(), a.reqId());
                if (o == null || !o.path().equals(a.path())) {
                    st.kase(a.item(), a.caseId(), "output " + a.reqId() + " at " + a.path() + " is not in the output contract");
                }
                Path f = child.resolve(RunMode.safe(a.item())).resolve(a.path());
                if (!Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) {
                    st.kase(a.item(), a.caseId(), "bound output " + a.path() + " is missing");
                } else if (!Manifest.sha256(f).equals(a.sha()) || Files.size(f) != a.size()) {
                    st.kase(a.item(), a.caseId(), "bound output " + a.path() + " was substituted (digest or size differs)");
                }
            }
        }
        Map<String, CaseLine> caseByKey = new LinkedHashMap<>();
        for (CaseLine c : caseLines) {
            caseByKey.putIfAbsent(c.item() + "\u0000" + c.caseId(), c);
        }
        for (CaseLine c : caseByKey.values()) {
            List<Matrix.Output> reqs = Matrix.outputs(c.item(), c.caseId());
            for (Matrix.Output o : reqs) {
                List<Acct> as = byReq.getOrDefault(c.item() + "\u0000" + c.caseId() + "\u0000" + o.id(), List.of());
                if (as.size() > 1) {
                    st.kase(c.item(), c.caseId(), "requirement " + o.id() + " accounted for " + as.size() + " times");
                }
                Acct a = as.isEmpty() ? null : as.get(0);
                List<String> span = span(events.get(c.writer()), c.seq());
                boolean spanSound = sound.contains(c.writer()) && span != null;
                Path contractFile = child.resolve(RunMode.safe(c.item())).resolve(o.path());
                if (o.when() == Matrix.When.CONDITIONAL) {
                    Matrix.Condition cond = Matrix.condition(o.condition());
                    boolean applicable = spanSound && span.contains(cond.eventType());
                    Condition cls;
                    String claimed = a == null ? "(none)" : a.reason() == null ? "output" : a.reason();
                    if (a != null && a.reason() == null) {
                        cls = Condition.APPLICABLE_PRESENT; // the bound output is itself the observation that the condition held
                    } else if (a == null) {
                        cls = applicable ? Condition.APPLICABLE_MISSING : Condition.INSUFFICIENT;
                    } else if (!a.reason().startsWith("CONDITION-NOT-MET:")) {
                        cls = null; // NOT-RUN / ABORTED: checked below like any requirement
                    } else if (!a.reason().equals("CONDITION-NOT-MET:" + cond.name())) {
                        cls = Condition.UNSUPPORTED;
                    } else if (Files.exists(contractFile, LinkOption.NOFOLLOW_LINKS)) {
                        cls = Condition.DEMONSTRABLY_FALSE;
                    } else if (applicable) {
                        cls = Condition.CONTRADICTED;
                    } else if (spanSound && (c.outcome().equals("INVALID") || c.outcome().equals("NOT_RUN"))) {
                        cls = Condition.NON_APPLICABLE_ESTABLISHED;
                    } else {
                        cls = Condition.INSUFFICIENT;
                    }
                    if (cls != null) {
                        st.conditions.add(new ConditionFinding(c.item(), c.caseId(), o.id(), claimed, cls));
                        if (cls != Condition.APPLICABLE_PRESENT && cls != Condition.NON_APPLICABLE_ESTABLISHED) {
                            st.kase(c.item(), c.caseId(), "conditional requirement " + o.id() + ": " + cls + " (claimed " + claimed + ")");
                        }
                        continue;
                    }
                }
                if (a == null) {
                    st.kase(c.item(), c.caseId(), "required output " + o.id() + " has no account");
                } else if (a.reason() != null) {
                    if (a.reason().startsWith("CONDITION-NOT-MET:")) {
                        st.conditions.add(new ConditionFinding(c.item(), c.caseId(), o.id(), a.reason(), Condition.UNSUPPORTED));
                        st.kase(c.item(), c.caseId(), "requirement " + o.id() + " is unconditional: " + a.reason() + " is UNSUPPORTED");
                    } else if (a.reason().equals("NOT-RUN") && !c.outcome().equals("NOT_RUN")) {
                        st.kase(c.item(), c.caseId(), "NOT-RUN absence of " + o.id() + " with outcome " + c.outcome());
                    } else if (a.reason().equals("ABORTED") && !c.outcome().equals("INVALID")) {
                        st.kase(c.item(), c.caseId(), "ABORTED absence of " + o.id() + " with outcome " + c.outcome());
                    } else if (!a.reason().equals("NOT-RUN") && !a.reason().equals("ABORTED")) {
                        st.kase(c.item(), c.caseId(), "absence reason " + a.reason() + " is outside the closed set");
                    } else if (Files.exists(contractFile, LinkOption.NOFOLLOW_LINKS)) {
                        st.kase(c.item(), c.caseId(), "absence of " + o.id() + " claimed but " + o.path() + " exists (DEMONSTRABLY FALSE)");
                    }
                }
            }
        }
        for (Acct a : accts) {
            if (!caseByKey.containsKey(a.item() + "\u0000" + a.caseId())) {
                st.kase(a.item(), a.caseId(), "output or absence for a case that has no record");
            }
        }
        // ---- files, RESULT, manifests --------------------------------------------------------------------------------
        for (String item : expectedItems) {
            verifyItemFiles(st, lines, child, item, accts, boundStreams, caseLines);
        }
        verifyRunLevel(st, lines, child, runTag, cell, runRec, expectedItems, caseLines);
        boolean complete = of(lines, LogLines.COMPLETE).size() == 1;
        // ---- formal inputs: scope, executable, review record, platform records, artifact, actual inputs (HI-02) ----------
        if (formal && runRec != null) {
            verifyFormalInputs(st, in, scope, runRec, runTag, cell, child, events, lines);
        }
        // ---- Prerequisite 8 (hosted Windows cells; Part C.2; HI-03) ---------------------------------------------------
        if (expectedItems.contains("Prerequisite 8")) {
            String p8 = "protected application executable directory (privileged use)";
            CaseLine rec = caseByKey.get("Prerequisite 8\u0000" + p8);
            if (rec == null) {
                st.item("Prerequisite 8", "no Prerequisite 8 record on a hosted Windows cell");
            }
            if (rec == null || !rec.outcome().equals("PASS") || defective(st, "Prerequisite 8")) {
                for (CaseLine c : caseLines) {
                    if (!c.item().equals("Prerequisite 8") && Matrix.isPlanCase(c.item(), c.caseId()) && !c.outcome().equals("NOT_RUN")) {
                        st.kase(c.item(), c.caseId(), "executed although Prerequisite 8 is not verified on this cell");
                    }
                }
            }
            pointOfUse(st, expectedItems, events, caseLines);
        }
        // ---- AU-6 (formal): legacy-dependent Proof 1 cases only with verified digests ----------------------------------
        if (formal && runRec != null && expectedItems.contains("Proof 1")) {
            Object au6 = runRec.get("au6");
            boolean verified = au6 instanceof Map<?, ?> m && "VERIFIED".equals(m.get("status"));
            if (!verified) {
                for (CaseLine c : caseLines) {
                    if (c.item().equals("Proof 1") && (c.caseId().equals("(a)") || c.caseId().equals("(k)")) && !c.outcome().equals("NOT_RUN")) {
                        st.kase("Proof 1", c.caseId(), "executed although the AU-6 legacy digests are not verified in run.json");
                    }
                }
            }
        }
        // ---- dependency derivation, prospective and retrospective (plan §7; D4-49E; HI-02) ------------------------------
        derive(st, cell, formal, expectedItems, caseLines);
        // ---- verdicts ------------------------------------------------------------------------------------------------
        List<CaseVerdict> verdicts = new ArrayList<>();
        for (CaseLine c : caseByKey.values()) {
            List<String> reasons = new ArrayList<>(st.cases.getOrDefault(c.item() + "\u0000" + c.caseId(), List.of()));
            if (!st.items.getOrDefault(c.item(), List.of()).isEmpty()) {
                reasons.add("item-level defects: " + st.items.get(c.item()));
            }
            if (!st.run.isEmpty()) {
                reasons.add("run-level defects");
            }
            if (!complete) {
                reasons.add("run interrupted: no single GATEB-COMPLETE line");
            }
            boolean creditable = formal && reasons.isEmpty() && (c.outcome().equals("PASS") || c.outcome().equals("FAIL")
                    || c.outcome().equals("INCONCLUSIVE"));
            verdicts.add(new CaseVerdict(c.item(), c.caseId(), c.outcome(), creditable, reasons.isEmpty(), reasons));
        }
        for (Map.Entry<String, List<String>> e : st.cases.entrySet()) {
            String[] k = e.getKey().split("\u0000", 2);
            if (!caseByKey.containsKey(e.getKey())) {
                verdicts.add(new CaseVerdict(k[0], k[1], "(no record)", false, false, e.getValue()));
            }
        }
        return new Report(runTag, cell, st.run, st.items, verdicts, st.conditions, complete, formal);
    }

    private static Map<Long, Ev> verifyStream(State st, Path child, String w, String item, List<LogLines.Line> evs, List<LogLines.Line> ends)
            throws IOException {
        Map<Long, Ev> out = new LinkedHashMap<>();
        Path f = child.resolve(w).normalize();
        if (!f.startsWith(child) || !w.endsWith("events.jsonl") || !Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) {
            st.item(item, "bound stream " + w + " is missing or outside the run child");
            return out;
        }
        String text = Files.readString(f, StandardCharsets.UTF_8);
        if (!text.isEmpty() && !text.endsWith("\n")) {
            st.item(item, w + " does not end with a complete line");
        }
        List<String> fl = new ArrayList<>(List.of(text.split("\n", -1)));
        if (!fl.isEmpty() && fl.get(fl.size() - 1).isEmpty()) {
            fl.remove(fl.size() - 1);
        }
        String chain = evs.isEmpty() ? "" : LogLines.chain0(evs.get(0).fields().get(0), evs.get(0).fields().get(1), w);
        for (int i = 0; i < evs.size(); i++) {
            List<String> e = evs.get(i).fields();
            long seq = parseLong(e.get(3));
            if (seq != i + 1) {
                st.item(item, w + ": GATEB-EV sequence " + seq + " at position " + (i + 1));
            }
            chain = LogLines.chainNext(chain, e.get(4));
            if (!chain.equals(e.get(5))) {
                st.item(item, w + ": chain differs at event " + seq);
            }
            if (i >= fl.size()) {
                st.item(item, w + ": event " + seq + " is in the log but not in the stream (truncated or deleted)");
                continue;
            }
            if (!LogLines.sha256Hex(fl.get(i)).equals(e.get(4))) {
                st.item(item, w + ": event " + seq + " differs from its bound digest (modified)");
            }
            try {
                Map<String, Object> m = asMap(JsonParse.parse(fl.get(i)));
                out.put(seq, new Ev(seq, String.valueOf(m.get("type")), m.get("data") instanceof Map<?, ?> ? asMap(m.get("data")) : Map.of()));
            } catch (IllegalArgumentException ex) {
                st.item(item, w + ": event " + seq + " is not valid JSON");
            }
        }
        if (fl.size() > evs.size()) {
            st.item(item, w + ": " + (fl.size() - evs.size()) + " event line(s) in the stream were never bound (inserted or appended)");
        }
        if (ends.size() != 1) {
            st.item(item, w + ": expected one GATEB-EVEND, found " + ends.size() + (ends.isEmpty() ? " (stream not closed: interrupted)" : ""));
        } else {
            List<String> e = ends.get(0).fields();
            if (parseLong(e.get(3)) != evs.size() || !e.get(4).equals(chain)) {
                st.item(item, w + ": GATEB-EVEND count or chain differs from the GATEB-EV lines");
            }
        }
        return out;
    }

    /** Event types of the case span: after the previous case-result (exclusive) up to and including {@code seq}. */
    private static List<String> span(Map<Long, Ev> evs, long seq) {
        if (evs == null || !evs.containsKey(seq)) {
            return null;
        }
        long start = 0;
        for (Ev e : evs.values()) {
            if (e.seq() < seq && e.type().equals("case-result")) {
                start = Math.max(start, e.seq());
            }
        }
        List<String> t = new ArrayList<>();
        for (long s = start + 1; s <= seq; s++) {
            Ev e = evs.get(s);
            if (e == null) {
                return null; // a gap: the span cannot be delimited
            }
            t.add(e.type());
        }
        return t;
    }

    private static void verifyItemFiles(State st, List<LogLines.Line> lines, Path child, String item, List<Acct> accts, Set<String> streams,
                                        List<CaseLine> caseLines) throws IOException {
        String dirName = RunMode.safe(item);
        Path dir = child.resolve(dirName);
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Set<String> allowed = new LinkedHashSet<>();
        for (Acct a : accts) {
            if (a.item().equals(item) && a.path() != null) {
                allowed.add(a.path());
            }
        }
        for (String w : streams) {
            if (w.startsWith(dirName + "/")) {
                allowed.add(w.substring(dirName.length() + 1));
            }
        }
        allowed.add(RunMode.RESULT);
        allowed.add(Manifest.NAME);
        Map<String, String> actual = new TreeMap<>();
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.toList()) {
                if (p.equals(dir) || Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                String rel = dir.relativize(p).toString().replace('\\', '/');
                if (!Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                    st.item(item, "non-regular file " + rel);
                    continue;
                }
                actual.put(rel, Manifest.sha256(p));
                if (!allowed.contains(rel)) {
                    st.item(item, "extra file " + rel + " (never emitted, adopted or bound)");
                }
            }
        }
        // RESULT.txt: bound and canonical
        Path result = dir.resolve(RunMode.RESULT);
        if (!Files.isRegularFile(result, LinkOption.NOFOLLOW_LINKS)) {
            st.item(item, "RESULT.txt missing");
        } else {
            checkFileLine(st, lines, dirName + "/" + RunMode.RESULT, result);
            String run = of(lines, LogLines.RUNJSON).get(0).fields().get(0);
            String cell = of(lines, LogLines.RUNJSON).get(0).fields().get(1);
            StringBuilder b = new StringBuilder(RunMode.resultHeader(run, cell, item));
            for (CaseLine c : caseLines) {
                if (c.item().equals(item)) {
                    b.append(c.item()).append('\t').append(c.caseId()).append('\t').append(c.outcome()).append('\t').append(c.seq())
                            .append('\t').append(c.basisSha()).append('\t').append(c.display()).append('\n');
                }
            }
            String text = Files.readString(result, StandardCharsets.UTF_8);
            if (!text.startsWith(b + "RECONCILIATION: ")) {
                st.item(item, "RESULT.txt is not the canonical rendering of the logged case lines");
            } else {
                resultTail(st, lines, item, text.substring(b.length()));
            }
        }
        // manifest: file = MANLINE lines = recomputed digests
        String mrel = dirName + "/" + Manifest.NAME;
        Path m = dir.resolve(Manifest.NAME);
        if (!Files.isRegularFile(m, LinkOption.NOFOLLOW_LINKS)) {
            st.item(item, "item manifest missing");
            return;
        }
        checkManifestLine(st, lines, mrel, m, item);
        List<String> fileLines = Files.readAllLines(m, StandardCharsets.UTF_8);
        List<String> logged = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.MANLINE)) {
            if (l.fields().get(2).equals(mrel)) {
                logged.add(l.fields().get(3) + "  " + l.fields().get(4));
            }
        }
        List<String> recomputed = new ArrayList<>();
        for (Map.Entry<String, String> e : actual.entrySet()) {
            if (!e.getKey().equals(Manifest.NAME)) {
                recomputed.add(e.getValue() + "  " + e.getKey());
            }
        }
        if (!fileLines.equals(logged)) {
            st.item(item, "manifest file differs from its GATEB-MANLINE lines");
        }
        if (!sameLines(fileLines, recomputed)) {
            st.item(item, "manifest differs from the recomputed digests of the item directory");
        }
        List<LogLines.Line> recon = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.RECON)) {
            if (l.fields().get(2).equals(item)) {
                recon.add(l);
            }
        }
        if (recon.size() != 1) {
            st.item(item, "expected one GATEB-RECON line, found " + recon.size());
        } else if (recon.get(0).fields().get(3).equals("FAILED")) {
            st.item(item, "producer reconciliation FAILED (" + recon.get(0).fields().get(4) + " defect(s); see RESULT.txt)");
        }
    }

    /**
     * HI-01: the reconciliation section of {@code RESULT.txt}: its status equals the item's {@code GATEB-RECON} line, its
     * defect count equals that line's count, and every case it names INVALID FOR CREDIT is denied credit here.
     */
    private static void resultTail(State st, List<LogLines.Line> lines, String item, String tail) {
        List<String> tl = List.of(tail.split("\n", -1));
        String status = tl.get(0).substring("RECONCILIATION: ".length());
        int n = 0;
        for (int i = 1; i < tl.size(); i++) {
            String l = tl.get(i);
            if (l.isEmpty() && i == tl.size() - 1) {
                continue;
            }
            String[] f = l.split("\t", 3);
            if (f.length != 3 || !f[0].equals("INVALID-FOR-CREDIT")) {
                st.item(item, "RESULT.txt reconciliation section has an unrecognised line: " + l);
                continue;
            }
            n++;
            if (Matrix.isPlanCase(item, f[1]) || Matrix.supplementary(item).contains(f[1]) || Matrix.PSEUDO_CASES.contains(f[1])) {
                st.kase(item, f[1], "producer reconciliation: INVALID FOR CREDIT: " + f[2]);
            }
        }
        for (LogLines.Line r : of(lines, LogLines.RECON)) {
            if (r.fields().get(2).equals(item) && (!r.fields().get(3).equals(status) || parseLong(r.fields().get(4)) != n)) {
                st.item(item, "RESULT.txt reconciliation (" + status + ", " + n + " defect line(s)) differs from its GATEB-RECON line ("
                        + r.fields().get(3) + ", " + r.fields().get(4) + ")");
            }
        }
        if (!status.equals("OK") && !status.equals("FAILED")) {
            st.item(item, "RESULT.txt reconciliation status '" + status + "' is not OK or FAILED");
        } else if (status.equals("OK") != (n == 0)) {
            st.item(item, "RESULT.txt reconciliation " + status + " contradicts its " + n + " defect line(s)");
        }
    }

    private static void verifyRunLevel(State st, List<LogLines.Line> lines, Path child, String runTag, String cell, Map<String, Object> runRec,
                                       List<String> items, List<CaseLine> caseLines) throws IOException {
        Set<String> top = new LinkedHashSet<>(List.of(FormalRun.RUN_JSON, FormalRun.COMPLETION_JSON, Manifest.NAME));
        for (String i : items) {
            top.add(RunMode.safe(i));
        }
        try (Stream<Path> s = Files.list(child)) {
            for (Path p : s.toList()) {
                if (!top.contains(p.getFileName().toString())) {
                    st.run.add("extra entry in the run child: " + p.getFileName());
                }
            }
        }
        List<LogLines.Line> complete = of(lines, LogLines.COMPLETE);
        Path cj = child.resolve(FormalRun.COMPLETION_JSON);
        Path m = child.resolve(Manifest.NAME);
        if (complete.size() != 1) {
            st.run.add("expected one GATEB-COMPLETE line, found " + complete.size() + (complete.isEmpty() ? " (run interrupted)" : ""));
        }
        if (Files.isRegularFile(cj, LinkOption.NOFOLLOW_LINKS)) {
            checkFileLine(st, lines, FormalRun.COMPLETION_JSON, cj);
        } else if (!complete.isEmpty()) {
            st.run.add("COMPLETION.json missing");
        }
        if (!Files.isRegularFile(m, LinkOption.NOFOLLOW_LINKS)) {
            if (!complete.isEmpty()) {
                st.run.add("run-level manifest missing");
            }
            return;
        }
        String msha = Manifest.sha256(m);
        checkManifestLine(st, lines, Manifest.NAME, m, null);
        List<String> recomputed = new ArrayList<>();
        try (Stream<Path> s = Files.walk(child)) {
            for (Path p : s.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                if (!p.equals(m)) {
                    recomputed.add(Manifest.sha256(p) + "  " + child.relativize(p).toString().replace('\\', '/'));
                }
            }
        }
        if (!sameLines(Files.readAllLines(m, StandardCharsets.UTF_8), recomputed)) {
            st.run.add("run-level manifest differs from the recomputed digests of the run child");
        }
        if (complete.size() == 1 && runRec != null) {
            List<String> f = complete.get(0).fields();
            boolean reconOk = f.get(3).equals("reconciliation=OK");
            int exit = (int) parseLong(f.get(4).replace("exit=", ""));
            String bind = FormalRun.bind(runTag, cell, msha, reconOk, exit, String.valueOf(runRec.get("scopeSha256")));
            if (!f.get(2).equals("manifest=" + msha)) {
                st.run.add("GATEB-COMPLETE names another run-level manifest");
            }
            if (!f.get(5).equals("bind=" + bind)) {
                st.run.add("GATEB-COMPLETE bind digest does not recompute");
            }
            boolean anyFailed = of(lines, LogLines.RECON).stream().anyMatch(l -> l.fields().get(3).equals("FAILED"));
            if (reconOk == anyFailed) {
                st.run.add("GATEB-COMPLETE reconciliation disagrees with the GATEB-RECON lines");
            }
            terminal(st, lines, complete.get(0));
            completion(st, lines, cj, runTag, cell, items, caseLines, reconOk, exit);
        }
    }

    /**
     * HI-01: one terminal completion. {@code GATEB-COMPLETE} follows every other binding line, and is directly preceded by
     * the {@code GATEB-FILE} line of {@code COMPLETION.json} and the {@code GATEB-MANIFEST} line of the run-level manifest.
     */
    private static void terminal(State st, List<LogLines.Line> lines, LogLines.Line complete) {
        int idx = lines.indexOf(complete);
        if (idx != lines.size() - 1) {
            st.run.add("GATEB-COMPLETE is not the terminal binding line: " + (lines.size() - 1 - idx) + " binding line(s) follow it (first: "
                    + lines.get(idx + 1).kind() + " at log line " + lines.get(idx + 1).position() + ")");
        }
        boolean preceded = idx >= 2 && lines.get(idx - 1).kind().equals(LogLines.MANIFEST) && lines.get(idx - 1).fields().get(2).equals(Manifest.NAME)
                && lines.get(idx - 2).kind().equals(LogLines.FILE) && lines.get(idx - 2).fields().get(2).equals(FormalRun.COMPLETION_JSON);
        if (!preceded) {
            st.run.add("GATEB-COMPLETE is not directly preceded by the COMPLETION.json and run-level manifest binding lines");
        }
    }

    /** HI-01: every field of {@code COMPLETION.json} re-derived from the bound lines. */
    private static void completion(State st, List<LogLines.Line> lines, Path cj, String runTag, String cell, List<String> expected,
                                   List<CaseLine> caseLines, boolean lineReconOk, int lineExit) throws IOException {
        Map<String, Object> c;
        try {
            c = asMap(JsonParse.parse(Files.readString(cj, StandardCharsets.UTF_8).strip()));
        } catch (IOException | IllegalArgumentException e) {
            st.run.add("COMPLETION.json unreadable or not a JSON object: " + e.getMessage());
            return;
        }
        List<String> items = new ArrayList<>();
        for (String i : Matrix.items().keySet()) {
            if (expected.contains(i)) {
                items.add(i);
            }
        }
        int scheduled = items.stream().mapToInt(i -> Matrix.cases(i).size()).sum();
        long recorded = caseLines.stream().filter(x -> !x.item().equals("Prerequisite 8")).count();
        List<String> failed = new ArrayList<>();
        for (LogLines.Line r : of(lines, LogLines.RECON)) {
            if (r.fields().get(3).equals("FAILED")) {
                failed.add(r.fields().get(2));
            }
        }
        boolean notImplemented = items.stream().anyMatch(i -> Matrix.cases(i).stream().anyMatch(x -> x.state() == Matrix.State.NOT_IMPLEMENTED));
        int exit = !failed.isEmpty() ? 6 : notImplemented ? 5 : 0;
        Map<String, Object> want = new LinkedHashMap<>();
        want.put("format", FormalRun.FORMAT);
        want.put("run", runTag);
        want.put("cell", cell);
        want.put("items", items);
        want.put("scheduledCases", String.valueOf(scheduled));
        want.put("recordedCases", String.valueOf(recorded));
        want.put("reconciliation", failed.isEmpty() ? "OK" : "FAILED");
        want.put("reconciliationFailedItems", failed);
        want.put("notImplemented", notImplemented);
        want.put("exit", String.valueOf(exit));
        for (Map.Entry<String, Object> e : want.entrySet()) {
            Object got = c.get(e.getKey());
            Object norm = got instanceof java.math.BigDecimal n ? n.stripTrailingZeros().toPlainString()
                    : got instanceof List<?> l ? l.stream().map(String::valueOf).toList() : got;
            if (!e.getValue().equals(norm)) {
                st.run.add("COMPLETION.json " + e.getKey() + " " + got + " contradicts the independently derived " + e.getValue());
            }
        }
        if (lineReconOk != failed.isEmpty() || lineExit != exit) {
            st.run.add("GATEB-COMPLETE (reconciliation " + (lineReconOk ? "OK" : "FAILED") + ", exit " + lineExit
                    + ") contradicts the independently derived reconciliation " + (failed.isEmpty() ? "OK" : "FAILED") + ", exit " + exit);
        }
    }

    /** True when the verifier found any defect in {@code item} (item-level or case-level). */
    private static boolean defective(State st, String item) {
        return !st.items.getOrDefault(item, List.of()).isEmpty() || st.cases.keySet().stream().anyMatch(k -> k.startsWith(item + "\u0000"));
    }

    /** The item's status on the cell from its verified case lines; any verifier defect makes it INVALID. */
    private static Eligibility.ItemResult status(State st, String item, String cell, List<CaseLine> caseLines) {
        List<Eligibility.CaseResult> cr = new ArrayList<>();
        for (CaseLine c : caseLines) {
            if (c.item().equals(item)) {
                cr.add(new Eligibility.CaseResult(c.caseId(), c.outcome(), c.display()));
            }
        }
        return defective(st, item) ? new Eligibility.ItemResult(item, cell, Eligibility.Status.INVALID, List.of("verifier defects"), List.of())
                : Eligibility.status(item, cell, cr, Matrix.items());
    }

    /**
     * Plan §7 / D4-49E / HI-02: every dependency edge, in plan order, from the verified statuses (the verifier's own
     * defects included), so that a dependent case executed on a prerequisite that is not established, or later found
     * defective, receives no credit. NOT RUN and deferred records stand as recorded. In integrity-only mode an edge to a
     * prerequisite outside the run's items is not derivable and is skipped (never formal credit there).
     */
    private static void derive(State st, String cell, boolean formal, List<String> expected, List<CaseLine> caseLines) {
        Map<String, Eligibility.ItemResult> status = new LinkedHashMap<>();
        for (String item : Matrix.items().keySet()) {
            if (!expected.contains(item)) {
                continue;
            }
            List<String> pre = Eligibility.PREREQUISITES.getOrDefault(item, List.of());
            boolean derivable = formal || expected.containsAll(pre);
            if (item.equals("Proof 1") && derivable) {
                Eligibility.CaseGate g = Eligibility.proof1Cases(cell, status);
                for (CaseLine c : caseLines) {
                    if (c.item().equals("Proof 1") && Matrix.isPlanCase("Proof 1", c.caseId()) && !c.outcome().equals("NOT_RUN")
                            && (!g.anyEligible() || g.blocked().containsKey(c.caseId()))) {
                        st.kase("Proof 1", c.caseId(), "executed although case-level eligibility is not derivable from verified prerequisites: "
                                + g.blocked().getOrDefault(c.caseId(), g.basis()));
                    }
                }
            } else if (!pre.isEmpty() && derivable) {
                Eligibility.Decision d = Eligibility.decide(RunMode.Kind.PROOF, item, cell, status);
                if (!d.execute()) {
                    for (CaseLine c : caseLines) {
                        if (c.item().equals(item) && Matrix.isPlanCase(item, c.caseId()) && !c.outcome().equals("NOT_RUN")) {
                            st.kase(item, c.caseId(), "dependent credit withheld: " + d.basis());
                        }
                    }
                }
            }
            status.put(item, status(st, item, cell, caseLines));
        }
    }

    /**
     * HI-03: after a refused point of privileged use ({@code verified=false}), the item's later plan cases and every plan
     * case of a later stage must be NOT RUN; an observation without a verified flag is itself a defect.
     */
    private static void pointOfUse(State st, List<String> expected, Map<String, Map<Long, Ev>> events, List<CaseLine> caseLines) {
        String refusedItem = null;
        long refusedSeq = -1;
        String refusedWriter = null;
        for (String item : expected) {
            if (item.equals("Prerequisite 8")) {
                continue;
            }
            for (Map.Entry<String, Map<Long, Ev>> w : events.entrySet()) {
                if (!itemOfWriter(w.getKey()).equals(item) || refusedItem != null) {
                    continue;
                }
                for (Ev e : w.getValue().values()) {
                    if (!e.type().equals(gateb.harness.PrivilegedUse.EVENT)) {
                        continue;
                    }
                    Object v = e.data().get("verified");
                    if (!(v instanceof Boolean)) {
                        st.item(item, "Prerequisite 8 point-of-use observation #" + e.seq() + " has no verified flag");
                    } else if (!(Boolean) v) {
                        refusedItem = item;
                        refusedSeq = e.seq();
                        refusedWriter = w.getKey();
                        break;
                    }
                }
            }
            if (refusedItem != null && !refusedItem.equals(item)) {
                break;
            }
        }
        if (refusedItem == null) {
            return;
        }
        boolean later = false;
        for (String item : expected) {
            if (item.equals(refusedItem)) {
                later = true;
                for (CaseLine c : caseLines) {
                    if (c.item().equals(item) && c.writer().equals(refusedWriter) && c.seq() > refusedSeq && Matrix.isPlanCase(item, c.caseId())
                            && !c.outcome().equals("NOT_RUN")) {
                        st.kase(item, c.caseId(), "executed after a refused point of privileged use (Prerequisite 8, event #" + refusedSeq + ")");
                    }
                }
                continue;
            }
            if (later && !item.equals("Prerequisite 8")) {
                for (CaseLine c : caseLines) {
                    if (c.item().equals(item) && Matrix.isPlanCase(item, c.caseId()) && !c.outcome().equals("NOT_RUN")) {
                        st.kase(item, c.caseId(), "executed in a stage after a refused point of privileged use (Prerequisite 8 in " + refusedItem + ")");
                    }
                }
            }
        }
    }

    private static String str(Object o) {
        if (o instanceof java.math.BigDecimal n) {
            return n.stripTrailingZeros().toPlainString();
        }
        return String.valueOf(o);
    }

    private static Map<String, Object> mapOrEmpty(Object o) {
        return o instanceof Map<?, ?> ? asMap(o) : Map.of();
    }

    /** HI-02: the independently obtained formal inputs against the run child and its log. */
    private static void verifyFormalInputs(State st, FormalInputs in, ReleaseScope.Scope s, Map<String, Object> runRec, String runTag, String cell,
                                           Path child, Map<String, Map<Long, Ev>> events, List<LogLines.Line> lines) throws IOException {
        String run = str(runRec.get("run"));
        String release = str(runRec.get("release"));
        if (in.expectedExecutable() == null || !in.expectedExecutable().matches("[0-9a-f]{40}")) {
            st.run.add("owner-dispositioned executable E not supplied");
        }
        if (s != null) {
            Map<String, String> want = Map.of("scopeSha256", s.sha256(), "label", s.label(), "executable", s.executable(),
                    "partition", s.partition(), "partitionSha256", s.partitionSha256(), "period", s.period(), "preserve", s.preserve());
            for (Map.Entry<String, String> e : want.entrySet()) {
                if (!e.getValue().equals(str(runRec.get(e.getKey())))) {
                    st.run.add("run.json " + e.getKey() + " differs from the approved scope");
                }
            }
            if (!s.kind().equals("formal")) {
                st.run.add("the approved scope is not kind=formal");
            }
            if (!s.executable().equals(in.expectedExecutable())) {
                st.run.add("scope executable " + s.executable() + " is not the owner-dispositioned executable " + in.expectedExecutable());
            }
            if (!s.cells().contains(cell)) {
                st.run.add("cell " + cell + " is not in the approved cells");
            }
            if (in.approvalsBody() == null) {
                st.run.add("review record not supplied");
            } else {
                String r = ReleaseDecision.approvalsRefusal(new ReleaseDecision.Approvals(200, true, null, in.approvalsBody()),
                        ReleaseDecision.expectedComment(run, release, s.sha256()));
                if (r != null) {
                    st.run.add("review record does not authorize this run: " + r);
                }
            }
        }
        if (RunMode.FIXTURE_LABEL.equals(str(runRec.get("label")))) {
            st.run.add("run.json carries the fixture label: a fixture is never formal evidence");
        }
        for (Map.Entry<String, Map<Long, Ev>> w : events.entrySet()) {
            for (Ev e : w.getValue().values()) {
                if (e.type().equals("run-mode") && !"PROOF".equals(e.data().get("mode"))) {
                    st.run.add("stream " + w.getKey() + " was produced in mode " + e.data().get("mode") + ", not PROOF: never formal evidence");
                }
            }
        }
        // platform run record (attempt 1) and job record
        Map<String, Object> rr = mapOrEmpty(in.runRecord());
        Map<String, Object> jr = mapOrEmpty(in.jobRecord());
        if (rr.isEmpty() || jr.isEmpty()) {
            st.run.add("platform run record or job record not supplied");
        }
        Map<String, String> runWant = new LinkedHashMap<>();
        runWant.put("id", run);
        runWant.put("run_attempt", "1");
        runWant.put("head_sha", release);
        runWant.put("event", "push");
        runWant.put("head_branch", ReleaseDecision.BRANCH_REF.substring("refs/heads/".length()));
        runWant.put("path", ".github/workflows/gate-b-feasibility.yml");
        for (Map.Entry<String, String> e : runWant.entrySet()) {
            if (!rr.isEmpty() && !e.getValue().equals(str(rr.get(e.getKey())))) {
                st.run.add("platform run record " + e.getKey() + " " + str(rr.get(e.getKey())) + " contradicts " + e.getValue());
            }
        }
        if (!rr.isEmpty() && !ReleaseDecision.REPOSITORY.equals(str(mapOrEmpty(rr.get("repository")).get("full_name")))) {
            st.run.add("platform run record repository is not " + ReleaseDecision.REPOSITORY);
        }
        if (!str(runRec.get("attempt")).equals("1")) {
            st.run.add("run.json attempt " + runRec.get("attempt") + " is not 1 (a re-run or resume is never formal evidence)");
        }
        Map<String, String> jobWant = new LinkedHashMap<>();
        jobWant.put("run_id", run);
        jobWant.put("run_attempt", "1");
        jobWant.put("name", "Proofs / " + cell);
        jobWant.put("head_sha", release);
        jobWant.put("status", "completed");
        for (Map.Entry<String, String> e : jobWant.entrySet()) {
            if (!jr.isEmpty() && !e.getValue().equals(str(jr.get(e.getKey())))) {
                st.run.add("platform job record " + e.getKey() + " " + str(jr.get(e.getKey())) + " contradicts " + e.getValue());
            }
        }
        // HI-01: platform step and job conclusions against the completion's exit
        List<LogLines.Line> complete = of(lines, LogLines.COMPLETE);
        if (!jr.isEmpty() && complete.size() == 1) {
            int exit = (int) parseLong(complete.get(0).fields().get(4).replace("exit=", ""));
            String want = exit == 0 ? "success" : "failure";
            String exec = null;
            String check = null;
            if (jr.get("steps") instanceof List<?> steps) {
                for (Object o : steps) {
                    Map<String, Object> step = mapOrEmpty(o);
                    String name = str(step.get("name"));
                    if (name.startsWith("Formal execution of the released partition")) {
                        exec = str(step.get("conclusion"));
                    } else if (name.startsWith("Approval check")) {
                        check = str(step.get("conclusion"));
                    }
                }
            }
            if (!"success".equals(check)) {
                st.run.add("platform approval-check step conclusion " + check + " is not success");
            }
            if (!want.equals(exec)) {
                st.run.add("platform formal-execution step conclusion " + exec + " contradicts the completion exit " + exit);
            }
            if (!want.equals(str(jr.get("conclusion")))) {
                st.run.add("platform job conclusion " + str(jr.get("conclusion")) + " contradicts the completion exit " + exit);
            }
        }
        // artifact: platform digest, archive bytes, and archive contents equal to the run child
        Map<String, Object> art = null;
        Object list = mapOrEmpty(in.artifactsRecord()).get("artifacts");
        int matches = 0;
        if (list instanceof List<?> l) {
            for (Object o : l) {
                if (("gateb-evidence-" + cell).equals(str(mapOrEmpty(o).get("name")))) {
                    art = mapOrEmpty(o);
                    matches++;
                }
            }
        }
        if (matches != 1 || in.artifactZip() == null) {
            st.run.add("platform artifact record of gateb-evidence-" + cell + " (" + matches + " found) or the downloaded archive not supplied");
        } else {
            String digest = str(art.get("digest"));
            if (!run.equals(str(mapOrEmpty(art.get("workflow_run")).get("id")))) {
                st.run.add("platform artifact belongs to another run");
            }
            String zipSha = Manifest.sha256(in.artifactZip());
            if (!digest.startsWith("sha256:")) {
                st.run.add("platform artifact digest unavailable (" + digest + "): formal provenance not established");
            } else if (!digest.substring(7).equals(zipSha)) {
                st.run.add("downloaded archive SHA-256 " + zipSha + " differs from the platform artifact digest " + digest);
            }
            Map<String, String> zip = new java.util.TreeMap<>();
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(in.artifactZip().toFile())) {
                for (java.util.zip.ZipEntry e : java.util.Collections.list(z.entries())) {
                    if (!e.isDirectory()) {
                        try (var is = z.getInputStream(e)) {
                            zip.put(e.getName(), LogLines.hex(LogLines.sha256(is.readAllBytes())));
                        }
                    }
                }
            }
            Map<String, String> dir = new java.util.TreeMap<>();
            try (Stream<Path> w = Files.walk(child)) {
                for (Path p : w.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList()) {
                    dir.put(child.relativize(p).toString().replace('\\', '/'), Manifest.sha256(p));
                }
            }
            if (!zip.equals(dir)) {
                st.run.add("the run child differs from the platform artifact's contents");
            }
        }
        // actual connected PostgreSQL major (Assignment 40 §3.2)
        String major = Partition.cellMajor(cell);
        String num = str(runRec.get("postgresServerVersionNum"));
        String actual;
        try {
            actual = String.valueOf(Integer.parseInt(num) / 10000);
        } catch (NumberFormatException e) {
            actual = null;
        }
        if (major == null || !major.equals(actual)) {
            st.run.add("actual connected PostgreSQL (server_version_num " + num + ") is not the cell's major " + major);
        }
        // AU-6: run.json digests equal the approved map of E, when verified
        Map<String, Object> au6 = mapOrEmpty(runRec.get("au6"));
        if (au6.isEmpty()) {
            st.run.add("run.json has no AU-6 record");
        } else if ("VERIFIED".equals(au6.get("status"))) {
            try {
                Map<String, ApprovedExecutables.Approved> approved = ApprovedExecutables.parse(in.au6Approved() == null ? "" : in.au6Approved());
                Map<String, String> want = new java.util.TreeMap<>();
                approved.forEach((k, v) -> want.put(k, v.sha256()));
                Map<String, String> got = new java.util.TreeMap<>();
                mapOrEmpty(au6.get("artifacts")).forEach((k, v) -> got.put(k, str(v)));
                if (!want.equals(got)) {
                    st.run.add("run.json AU-6 digests " + got + " differ from the approved map " + want);
                }
            } catch (ApprovedExecutables.PrerequisiteFailed e) {
                st.run.add("approved AU-6 map not supplied or malformed: " + e.getMessage());
            }
        }
    }

    private static void checkFileLine(State st, List<LogLines.Line> lines, String rel, Path f) throws IOException {
        List<LogLines.Line> ls = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.FILE)) {
            if (l.fields().get(2).equals(rel)) {
                ls.add(l);
            }
        }
        if (ls.size() != 1) {
            st.run.add("expected one GATEB-FILE line for " + rel + ", found " + ls.size());
        } else if (!ls.get(0).fields().get(3).equals(Manifest.sha256(f))) {
            st.run.add(rel + " differs from its GATEB-FILE digest");
        }
    }

    private static void checkManifestLine(State st, List<LogLines.Line> lines, String rel, Path f, String item) throws IOException {
        List<LogLines.Line> ls = new ArrayList<>();
        for (LogLines.Line l : of(lines, LogLines.MANIFEST)) {
            if (l.fields().get(2).equals(rel)) {
                ls.add(l);
            }
        }
        String d = ls.size() != 1 ? "expected one GATEB-MANIFEST line for " + rel + ", found " + ls.size()
                : !ls.get(0).fields().get(3).equals(Manifest.sha256(f)) ? rel + " differs from its GATEB-MANIFEST digest" : null;
        if (d != null) {
            if (item == null) {
                st.run.add(d);
            } else {
                st.item(item, d);
            }
        }
    }

    /** Equal line populations, order-independent (manifest order follows the platform's path ordering); no duplicates. */
    private static boolean sameLines(List<String> a, List<String> b) {
        return a.size() == b.size() && new java.util.HashSet<>(a).size() == a.size() && new java.util.HashSet<>(a).equals(new java.util.HashSet<>(b));
    }

    private static Matrix.Output contract(String item, String caseId, String reqId) {
        for (Matrix.Output o : Matrix.outputs(item, caseId)) {
            if (o.id().equals(reqId)) {
                return o;
            }
        }
        return null;
    }

    /** The item a writer belongs to, from its first path segment (the item directory). */
    private static String itemOfWriter(String w) {
        String dir = w.contains("/") ? w.substring(0, w.indexOf('/')) : w;
        for (String item : Matrix.items().keySet()) {
            if (RunMode.safe(item).equals(dir)) {
                return item;
            }
        }
        return dir.equals(RunMode.safe("Prerequisite 8")) ? "Prerequisite 8" : "(unknown:" + dir + ")";
    }

    private static List<LogLines.Line> of(List<LogLines.Line> lines, String kind) {
        return lines.stream().filter(l -> l.kind().equals(kind)).toList();
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        if (!(o instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("not a JSON object");
        }
        return (Map<String, Object>) o;
    }

    /** Renders a report; one line per finding, then one line per case. */
    public static String render(Report r) {
        String mode = r.formal() ? "FORMAL" : "INTEGRITY-ONLY (no independent formal inputs or a fixture; never formal credit)";
        StringBuilder b = new StringBuilder("GAS-GATEB-VERIFY v2 run=" + r.runTag() + " cell=" + r.cell() + " complete=" + r.complete()
                + " result=" + (r.ok() ? "VERIFIED" : "DEFECTS") + " mode=" + mode + "\n");
        r.runDefects().forEach(d -> b.append("RUN-DEFECT\t").append(d).append('\n'));
        r.itemDefects().forEach((i, ds) -> ds.forEach(d -> b.append("ITEM-DEFECT\t").append(i).append('\t').append(d).append('\n')));
        for (ConditionFinding c : r.conditions()) {
            b.append("CONDITION\t").append(c.item()).append('\t').append(c.caseId()).append('\t').append(c.reqId()).append('\t')
                    .append(c.claimed()).append('\t').append(c.status()).append('\n');
        }
        for (CaseVerdict c : r.cases()) {
            String v = !c.integrity() ? "INVALID FOR CREDIT" : c.creditable() ? "ELIGIBLE FOR CREDIT"
                    : r.formal() ? "NO CREDIT (outcome)" : "INTEGRITY VERIFIED (no formal credit)";
            b.append("CASE\t").append(c.item()).append('\t').append(c.caseId()).append('\t').append(c.outcome()).append('\t').append(v)
                    .append(c.reasons().isEmpty() ? "" : "\t" + c.reasons()).append('\n');
        }
        return b.toString();
    }

    private static final List<String> FORMAL_OPTIONS = List.of("--scope", "--partition", "--executable", "--run", "--job", "--approvals",
            "--artifacts", "--artifact-zip", "--au6");

    /**
     * {@code <job log> <run child>} verifies integrity only (fixtures; never formal credit). Formal verification requires
     * every one of {@code --scope <scope blob of R> --partition <partition blob of E> --executable <E> --run <attempt-1 run
     * record json> --job <job record json> --approvals <review record json> --artifacts <artifact list json>
     * --artifact-zip <downloaded archive> --au6 <approved AU-6 map blob of E>}. Exit 0 verified, 1 defects, 2 usage.
     */
    public static void main(String[] args) throws IOException {
        if (args.length < 2 || args.length % 2 != 0) {
            System.err.println("usage: <job log> <run child> [" + String.join(" <v> ", FORMAL_OPTIONS) + " <v>]");
            System.exit(2);
        }
        Map<String, String> o = new LinkedHashMap<>();
        for (int i = 2; i + 1 < args.length; i += 2) {
            if (!FORMAL_OPTIONS.contains(args[i]) || o.put(args[i], args[i + 1]) != null) {
                System.err.println("unknown or repeated option " + args[i]);
                System.exit(2);
            }
        }
        FormalInputs in = null;
        if (!o.isEmpty()) {
            List<String> missing = FORMAL_OPTIONS.stream().filter(k -> !o.containsKey(k)).toList();
            if (!missing.isEmpty()) {
                System.err.println("formal verification requires every independent input; missing " + missing);
                System.exit(2);
            }
            in = new FormalInputs(Files.readAllBytes(Path.of(o.get("--scope"))), Files.readAllBytes(Path.of(o.get("--partition"))),
                    o.get("--executable"), json(o.get("--run")), json(o.get("--job")), json(o.get("--approvals")), json(o.get("--artifacts")),
                    Path.of(o.get("--artifact-zip")), Files.readString(Path.of(o.get("--au6")), StandardCharsets.UTF_8));
        }
        // Lenient decoding: binding lines are ASCII; other log lines may be in any console encoding.
        List<String> log = List.of(new String(Files.readAllBytes(Path.of(args[0])), StandardCharsets.UTF_8).split("\n", -1));
        Report r = verify(log, Path.of(args[1]), in);
        System.out.print(render(r));
        System.exit(r.ok() ? 0 : 1);
    }

    private static Object json(String file) throws IOException {
        return JsonParse.parse(Files.readString(Path.of(file), StandardCharsets.UTF_8).strip());
    }
}
