package gateb.evidence;

import gateb.guard.ReleaseDecision;
import gateb.guard.ReleaseScope;
import gateb.run.Eligibility;
import gateb.run.FormalRun;
import gateb.run.Matrix;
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

    public record CaseVerdict(String item, String caseId, String outcome, boolean creditable, List<String> reasons) {
    }

    public record ConditionFinding(String item, String caseId, String reqId, String claimed, Condition status) {
    }

    public record Report(String runTag, String cell, List<String> runDefects, Map<String, List<String>> itemDefects,
                         List<CaseVerdict> cases, List<ConditionFinding> conditions, boolean complete) {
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

    public static Report verify(List<String> log, Path child, byte[] scopeBytes, Object approvalsBody) throws IOException {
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
            return new Report(null, null, st.run, st.items, List.of(), List.of(), false);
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
        List<String> expectedItems = new ArrayList<>();
        if (runRec != null && runRec.get("items") instanceof List<?> l) {
            for (Object o : l) {
                expectedItems.add(String.valueOf(o));
            }
        }
        if (cell != null && cell.startsWith("W") && runRec != null) {
            expectedItems.add(0, "Prerequisite 8");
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
        verifyRunLevel(st, lines, child, runTag, cell, runRec, expectedItems);
        boolean complete = of(lines, LogLines.COMPLETE).size() == 1;
        // ---- scope and review record ---------------------------------------------------------------------------------
        if (scopeBytes != null && runRec != null) {
            ReleaseScope.Parsed p = ReleaseScope.parse(scopeBytes);
            if (p.scope() == null) {
                st.run.add("scope refused: " + p.refusal());
            } else {
                ReleaseScope.Scope s = p.scope();
                Map<String, String> want = Map.of("scopeSha256", s.sha256(), "label", s.label(), "executable", s.executable(),
                        "partition", s.partition(), "partitionSha256", s.partitionSha256(), "period", s.period(), "preserve", s.preserve());
                for (Map.Entry<String, String> e : want.entrySet()) {
                    if (!e.getValue().equals(String.valueOf(runRec.get(e.getKey())))) {
                        st.run.add("run.json " + e.getKey() + " differs from the approved scope");
                    }
                }
                if (approvalsBody != null) {
                    String expected = ReleaseDecision.expectedComment(String.valueOf(runRec.get("run")), String.valueOf(runRec.get("release")),
                            s.sha256());
                    String r = ReleaseDecision.approvalsRefusal(new ReleaseDecision.Approvals(200, true, null, approvalsBody), expected);
                    if (r != null) {
                        st.run.add("review record does not authorize this run: " + r);
                    }
                }
            }
        }
        // ---- Prerequisite 8 (hosted Windows cells; Part C.2) -----------------------------------------------------------
        if (expectedItems.contains("Prerequisite 8")) {
            String p8 = "protected application executable directory (privileged use)";
            CaseLine rec = caseByKey.get("Prerequisite 8\u0000" + p8);
            if (rec == null) {
                st.item("Prerequisite 8", "no Prerequisite 8 record on a hosted Windows cell");
            }
            if (rec == null || !rec.outcome().equals("PASS")) {
                for (CaseLine c : caseLines) {
                    if (!c.item().equals("Prerequisite 8") && Matrix.isPlanCase(c.item(), c.caseId()) && !c.outcome().equals("NOT_RUN")) {
                        st.kase(c.item(), c.caseId(), "executed although Prerequisite 8 is not verified on this cell");
                    }
                }
            }
        }
        // ---- Proof 1 derivability ------------------------------------------------------------------------------------
        if (expectedItems.contains("Proof 1")) {
            Map<String, Eligibility.ItemResult> status = new LinkedHashMap<>();
            for (String item : List.of("V-H", "V-R", "P2")) {
                if (!expectedItems.contains(item)) {
                    continue;
                }
                List<Eligibility.CaseResult> cr = new ArrayList<>();
                for (CaseLine c : caseLines) {
                    if (c.item().equals(item)) {
                        cr.add(new Eligibility.CaseResult(c.caseId(), c.outcome(), c.display()));
                    }
                }
                Eligibility.ItemResult r = Eligibility.status(item, cell, cr, Matrix.items());
                boolean defective = !st.items.getOrDefault(item, List.of()).isEmpty()
                        || st.cases.keySet().stream().anyMatch(k -> k.startsWith(item + "\u0000"));
                status.put(item, defective ? new Eligibility.ItemResult(item, cell, Eligibility.Status.INVALID, List.of("verifier defects"), List.of())
                        : r);
            }
            Eligibility.CaseGate g = Eligibility.proof1Cases(cell, status);
            for (CaseLine c : caseLines) {
                if (c.item().equals("Proof 1") && Matrix.isPlanCase("Proof 1", c.caseId()) && !c.outcome().equals("NOT_RUN")
                        && (!g.anyEligible() || g.blocked().containsKey(c.caseId()))) {
                    st.kase("Proof 1", c.caseId(), "executed although case-level eligibility is not derivable from verified prerequisites: "
                            + g.blocked().getOrDefault(c.caseId(), g.basis()));
                }
            }
        }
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
            boolean creditable = reasons.isEmpty() && (c.outcome().equals("PASS") || c.outcome().equals("FAIL")
                    || c.outcome().equals("INCONCLUSIVE"));
            verdicts.add(new CaseVerdict(c.item(), c.caseId(), c.outcome(), creditable, reasons));
        }
        for (Map.Entry<String, List<String>> e : st.cases.entrySet()) {
            String[] k = e.getKey().split("\u0000", 2);
            if (!caseByKey.containsKey(e.getKey())) {
                verdicts.add(new CaseVerdict(k[0], k[1], "(no record)", false, e.getValue()));
            }
        }
        return new Report(runTag, cell, st.run, st.items, verdicts, st.conditions, complete);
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

    private static void verifyRunLevel(State st, List<LogLines.Line> lines, Path child, String runTag, String cell, Map<String, Object> runRec,
                                       List<String> items) throws IOException {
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
        StringBuilder b = new StringBuilder("GAS-GATEB-VERIFY v1 run=" + r.runTag() + " cell=" + r.cell() + " complete=" + r.complete()
                + " result=" + (r.ok() ? "VERIFIED" : "DEFECTS") + "\n");
        r.runDefects().forEach(d -> b.append("RUN-DEFECT\t").append(d).append('\n'));
        r.itemDefects().forEach((i, ds) -> ds.forEach(d -> b.append("ITEM-DEFECT\t").append(i).append('\t').append(d).append('\n')));
        for (ConditionFinding c : r.conditions()) {
            b.append("CONDITION\t").append(c.item()).append('\t').append(c.caseId()).append('\t').append(c.reqId()).append('\t')
                    .append(c.claimed()).append('\t').append(c.status()).append('\n');
        }
        for (CaseVerdict c : r.cases()) {
            b.append("CASE\t").append(c.item()).append('\t').append(c.caseId()).append('\t').append(c.outcome()).append('\t')
                    .append(c.creditable() ? "ELIGIBLE FOR CREDIT" : c.reasons().isEmpty() ? "NO CREDIT (outcome)" : "INVALID FOR CREDIT")
                    .append(c.reasons().isEmpty() ? "" : "\t" + c.reasons()).append('\n');
        }
        return b.toString();
    }

    /** {@code <job log> <run child> [--scope <file>] [--approvals <json file>]}; exit 0 verified, 1 defects, 2 usage. */
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("usage: <job log> <run child> [--scope <file>] [--approvals <json file>]");
            System.exit(2);
        }
        byte[] scope = null;
        Object approvals = null;
        for (int i = 2; i + 1 < args.length; i += 2) {
            if (args[i].equals("--scope")) {
                scope = Files.readAllBytes(Path.of(args[i + 1]));
            } else if (args[i].equals("--approvals")) {
                approvals = JsonParse.parse(Files.readString(Path.of(args[i + 1]), StandardCharsets.UTF_8));
            } else {
                System.err.println("unknown option " + args[i]);
                System.exit(2);
            }
        }
        // Lenient decoding: binding lines are ASCII; other log lines may be in any console encoding.
        List<String> log = List.of(new String(Files.readAllBytes(Path.of(args[0])), StandardCharsets.UTF_8).split("\n", -1));
        Report r = verify(log, Path.of(args[1]), scope, approvals);
        System.out.print(render(r));
        System.exit(r.ok() ? 0 : 1);
    }
}
