package gateb.selfcheck;

import gateb.evidence.FormalEvidenceVerifier;
import gateb.evidence.FormalEvidenceVerifier.FormalInputs;
import gateb.evidence.FormalEvidenceVerifier.Report;
import gateb.evidence.JsonParse;
import gateb.evidence.LogLines;
import gateb.evidence.Manifest;
import gateb.guard.ReleaseDecision;
import gateb.guard.ReleaseScope;
import gateb.harness.PrivilegedUse;
import gateb.run.EvidenceFixture;
import gateb.run.FormalRun;
import gateb.run.Matrix;
import gateb.run.RunMode;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * TEST-ONLY discriminating controls of the D4-46 Assignment 46 corrections (HI-01 truthful completion, HI-02 approved
 * population and eligibility, HI-03 Windows privileged use). Fixtures only: no hosted run, no proof runner, no formal
 * evidence. Formal-mode checks run against labelled fixtures with synthetic independent inputs and are <b>differential</b>:
 * a fixture is never formal evidence (its streams are FIXTURE mode), so each negative is shown by the presence of its own
 * specific defect and the positive by that defect's absence.
 */
final class HiControls {

    private HiControls() {
    }

    static void check(boolean ok, String what) {
        ReleaseControls.check(ok, what);
    }

    static final String E = ReleaseControls.E;
    static final String R = ReleaseControls.R;
    static final String LABEL = "RA-20261223-01";
    static final String PARTITION = "GAS-GATEB-PARTITION v1\nname=full\nitem=P1\nitem=12.1\n";
    static final String AU6_COMMIT = "abcdef1" + "0".repeat(33);
    static final String AU6_JAR = "genealogy-archive-fixture-abcdef1.jar";
    static final String AU6_SHA = "a".repeat(64);
    static final String AU6_MAP = AU6_COMMIT + " " + AU6_JAR + " " + AU6_SHA + "\n";

    static void run() throws Exception {
        Path parent = Files.createTempDirectory("gateb-hi");
        try {
            hi01(parent);
            hi02(parent);
            hi03(parent);
        } finally {
            ReleaseControls.deleteTree(parent);
        }
    }

    // ---- HI-01 truthful completion -----------------------------------------------------------------------------------

    static void hi01(Path parent) throws Exception {
        EvidenceFixture.Built clean = EvidenceFixture.build(parent, "hi01clean", "L16", EvidenceFixture::clean, true, null);
        Report pos = verify(clean.log(), clean);
        check(pos.ok(), "HI-01 positive: a clean fixture with one terminal completion verifies (integrity)" + (pos.ok() ? "" : " "
                + FormalEvidenceVerifier.render(pos)));

        // A45 reproduction 1: the sole completion line moved before the binding records (bytes, hashes, manifests unchanged)
        Report moved = verify(moveCompleteFirst(clean.log()), clean);
        check(!moved.ok() && text(moved).contains("not the terminal binding line"),
                "HI-01 A45 case 1: a completion line moved before the binding records is refused (not terminal)");
        Report appended = verify(appendAfterComplete(clean.log()), clean);
        check(!appended.ok() && text(appended).contains("not the terminal binding line"),
                "HI-01 a binding line after the completion line is refused");

        // A45 reproduction 2: contradictory COMPLETION.json (999 scheduled, 0 recorded, FAILED, exit 6) with the line saying
        // OK / exit 0, and every later hash, manifest and the bind digest recomputed so that they all agree
        EvidenceFixture.Built c2 = EvidenceFixture.build(parent, "hi01seal", "L16", EvidenceFixture::clean, true, null);
        List<String> sealed = reseal(c2, json -> json.replace("\"scheduledCases\":3", "\"scheduledCases\":999")
                .replace("\"recordedCases\":3", "\"recordedCases\":0").replace("\"reconciliation\":\"OK\"", "\"reconciliation\":\"FAILED\"")
                .replace("\"reconciliationFailedItems\":[]", "\"reconciliationFailedItems\":[\"12.1\"]").replace("\"exit\":0", "\"exit\":6"),
                true, 0);
        Report rs = verify(sealed, c2);
        String t = text(rs);
        check(!rs.ok() && t.contains("COMPLETION.json scheduledCases") && t.contains("COMPLETION.json recordedCases")
                        && t.contains("COMPLETION.json exit") && !t.contains("GATEB-FILE digest") && !t.contains("GATEB-MANIFEST digest")
                        && !t.contains("bind digest does not recompute") && !t.contains("recomputed digests"),
                "HI-01 A45 case 2: a contradictory COMPLETION.json is refused although its later hashes, manifests and bind agree");
        check(rs.cases().stream().noneMatch(FormalEvidenceVerifier.CaseVerdict::integrity)
                        && rs.verdict("12.1", "B").outcome().equals("FAIL"),
                "HI-01 A45 case 2: no case keeps integrity (the recorded FAIL is preserved as FAIL, not credited)");
        EvidenceFixture.Built c3 = EvidenceFixture.build(parent, "hi01seal2", "L16", EvidenceFixture::clean, true, null);
        Report rs2 = verify(reseal(c3, json -> json.replace("\"reconciliation\":\"OK\"", "\"reconciliation\":\"FAILED\"")
                .replace("\"reconciliationFailedItems\":[]", "\"reconciliationFailedItems\":[\"12.1\"]").replace("\"exit\":0", "\"exit\":6"),
                false, 6), c3);
        check(!rs2.ok() && text(rs2).contains("contradicts the independently derived reconciliation OK, exit 0"),
                "HI-01 a resealed completion whose line and record both claim FAILED/exit 6 contradicts the reconciliation lines");
        EvidenceFixture.Built c4 = EvidenceFixture.build(parent, "hi01seal3", "L16", EvidenceFixture::clean, true, null);
        Report rs3 = verify(reseal(c4, json -> json.replace("\"items\":[\"12.1\"]", "\"items\":[]"), true, 0), c4);
        check(!rs3.ok() && text(rs3).contains("COMPLETION.json items"), "HI-01 a completion record omitting an item is refused");

        // the producer cannot state a contradictory completion: reconciliation and exit are derived
        FormalRun.Completion f = new FormalRun.Completion(null, List.of("12.1"), 3, 3, List.of("12.1"), false, Map.of());
        FormalRun.Completion n = new FormalRun.Completion(null, List.of("12.1"), 3, 3, List.of(), true, Map.of());
        check(!f.reconOk() && f.exit() == 6 && n.reconOk() && n.exit() == 5,
                "HI-01 producer: reconciliation and exit are derived from the dispatch facts (FAILED -> 6, not implemented -> 5)");

        // RESULT.txt per-case reconciliation defects enter case-level credit
        EvidenceFixture.Built cross = EvidenceFixture.build(parent, "hi01cross", "L16", (c, s) -> {
            EvidenceFixture.runA(c, s, "success");
            EvidenceFixture.runA(c, s, "timeout");
            c.record("12.1", "A", RunMode.Outcome.PASS, "fixture");
            Files.writeString(c.runDir().resolve("12.1-A-success-W1-timeline.tsv"), "modified by B\n");
            c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
            c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
        }, true, null);
        Report cr = verify(cross.log(), cross);
        check(cr.verdict("12.1", "A").reasons().stream().anyMatch(x -> x.startsWith("producer reconciliation: INVALID FOR CREDIT")),
                "HI-01 the producer's per-case reconciliation defects (RESULT.txt) are applied at case level");
        EvidenceFixture.Built tail = EvidenceFixture.build(parent, "hi01tail", "L16", EvidenceFixture::clean, true, null);
        // a RESULT.txt reconciliation status edited after production contradicts its GATEB-RECON line
        Path res = tail.child().resolve("12.1/RESULT.txt");
        String rtext = Files.readString(res, StandardCharsets.UTF_8).replace("RECONCILIATION: OK\n", "RECONCILIATION: FAILED\n");
        Files.writeString(res, rtext, StandardCharsets.UTF_8);
        check(!verify(tail.log(), tail).ok() && text(verify(tail.log(), tail)).contains("RESULT.txt reconciliation"),
                "HI-01 a RESULT.txt reconciliation status differing from its GATEB-RECON line is refused");

        // platform job/step conclusion against the exit (formal mode, differential)
        EvidenceFixture.Built fp = formalFixture(parent, "hi01plat", "L16", Map.of());
        Report okSteps = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION, rr -> rr, jr -> jr, a -> a));
        Report badStep = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION, rr -> rr,
                jr -> jr.replace("partition (exit)\",\"conclusion\":\"success\"", "partition (exit)\",\"conclusion\":\"failure\""), a -> a));
        Report badJob = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION, rr -> rr,
                jr -> jr.replace("\"status\":\"completed\",\"conclusion\":\"success\"", "\"status\":\"completed\",\"conclusion\":\"failure\""), a -> a));
        check(!text(okSteps).contains("conclusion") && text(badStep).contains("formal-execution step conclusion failure contradicts the completion exit 0")
                        && text(badJob).contains("job conclusion failure contradicts the completion exit 0"),
                "HI-01 platform step and job conclusions must agree with the completion exit (positive clean; both negatives refused)");
    }

    // ---- HI-02 approved population and eligibility -------------------------------------------------------------------

    static void hi02(Path parent) throws Exception {
        EvidenceFixture.Built fp = formalFixture(parent, "hi02pos", "L16", Map.of());
        Report pos = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION, rr -> rr, jr -> jr, a -> a));
        boolean onlyFixture = pos.runDefects().stream().allMatch(d -> d.contains("produced in mode FIXTURE")) && !pos.runDefects().isEmpty()
                && pos.itemDefects().values().stream().allMatch(List::isEmpty);
        check(pos.formal() && !pos.ok() && onlyFixture,
                "HI-02 positive: every independent input reconciles; the only defects are the fixture streams (a fixture is never formal)"
                        + (onlyFixture ? "" : " " + pos.runDefects()));
        Report integrityOnly = FormalEvidenceVerifier.verify(fp.log(), fp.child(), null);
        check(!integrityOnly.formal() && integrityOnly.ok() && integrityOnly.cases().stream().noneMatch(FormalEvidenceVerifier.CaseVerdict::creditable)
                        && FormalEvidenceVerifier.render(integrityOnly).contains("mode=INTEGRITY-ONLY"),
                "HI-02 integrity-only verification (no independent inputs) never confers formal credit and says so");

        // an omitted whole item: the producer lists and produces only 12.1; the approved partition schedules P1 and 12.1
        Map<String, EvidenceFixture.Producer> only121 = new LinkedHashMap<>();
        only121.put("12.1", EvidenceFixture::clean);
        EvidenceFixture.Built omit = EvidenceFixture.build(parent, "hi02omit", "L16", only121, formalExtra("hi02omit", "L16"), true, null);
        Report om = FormalEvidenceVerifier.verify(omit.log(), omit.child(), inputs(omit, "L16", PARTITION, rr -> rr, jr -> jr, a -> a));
        String ot = text(om);
        check(ot.contains("differ from the approved partition's items") && ot.contains("P1") && ot.contains("expected case has no record")
                        && ot.contains("item directory missing") && ot.contains("dependent credit withheld"),
                "HI-02 an omitted whole item (absent from run.json and the evidence) is detected from the approved partition; its dependents lose credit");
        check(FormalEvidenceVerifier.verify(omit.log(), omit.child(), null).ok(),
                "HI-02 (contrast) the same omission is invisible to integrity-only verification, which therefore never confers formal credit");

        // contradictory input identities
        String[][] identity = {
                {"job head_sha", "job", "\"head_sha\":\"" + R + "\"", "\"head_sha\":\"" + "3".repeat(40) + "\"", "platform job record head_sha"},
                {"job attempt", "job", "\"run_attempt\":1", "\"run_attempt\":2", "platform job record run_attempt"},
                {"job cell", "job", "\"name\":\"Proofs / L16\"", "\"name\":\"Proofs / L18\"", "platform job record name"},
                {"run event", "run", "\"event\":\"push\"", "\"event\":\"workflow_dispatch\"", "platform run record event"},
                {"run id", "run", "\"id\":\"hi02pos\"", "\"id\":\"hi02other\"", "platform run record id"},
                {"artifact digest", "art", "\"digest\":\"sha256:", "\"digest\":\"sha256:0", "differs from the platform artifact digest"},
                {"artifact run", "art", "\"workflow_run\":{\"id\":\"hi02pos\"}", "\"workflow_run\":{\"id\":\"hi02x\"}", "artifact belongs to another run"},
        };
        for (String[] c : identity) {
            UnaryOperator<String> op = x -> x.replace(c[2], c[3]);
            Report r = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION,
                    c[1].equals("run") ? op : x -> x, c[1].equals("job") ? op : x -> x, c[1].equals("art") ? op : x -> x));
            check(text(r).contains(c[4]) && !text(pos).contains(c[4]), "HI-02 contradictory input identity refused: " + c[0]);
        }
        Report otherE = FormalEvidenceVerifier.verify(fp.log(), fp.child(), new FormalInputs(scopeBytes(), PARTITION.getBytes(StandardCharsets.UTF_8),
                "4".repeat(40), json(runRecord("hi02pos")), json(jobRecord("hi02pos", "L16")), approvals("hi02pos"),
                json(artifacts(fp, "L16", "hi02pos")), zipOf(fp), AU6_MAP));
        check(text(otherE).contains("is not the owner-dispositioned executable"), "HI-02 a scope executable other than the owner-dispositioned E is refused");
        Report wrongPart = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION.replace("item=12.1\n", "item=12.1\nitem=F-R\n"),
                rr -> rr, jr -> jr, a -> a));
        check(text(wrongPart).contains("do not match the approved partition-sha256"), "HI-02 partition bytes other than the approved digest are refused");
        // the artifact's contents must equal the run child
        Path extra = fp.child().resolve("12.1/late.tsv");
        Files.writeString(extra, "x\n");
        Report contents = FormalEvidenceVerifier.verify(fp.log(), fp.child(), inputs(fp, "L16", PARTITION, rr -> rr, jr -> jr, a -> a, true));
        Files.delete(extra);
        check(text(contents).contains("differs from the platform artifact's contents"), "HI-02 a run child differing from the platform artifact is refused");

        // actual inputs: connected PostgreSQL major and AU-6 digests
        EvidenceFixture.Built pg = formalFixture(parent, "hi02pg", "L16", Map.of("postgresServerVersionNum", "180001"));
        check(text(FormalEvidenceVerifier.verify(pg.log(), pg.child(), inputs(pg, "L16", PARTITION, rr -> rr, jr -> jr, a -> a)))
                .contains("is not the cell's major 16"), "HI-02 an actually connected PostgreSQL 18 on cell L16 is refused");
        Map<String, Object> badAu6 = new LinkedHashMap<>();
        badAu6.put("status", "VERIFIED");
        badAu6.put("artifacts", Map.of(AU6_JAR, "b".repeat(64)));
        EvidenceFixture.Built au = formalFixture(parent, "hi02au6", "L16", Map.of("au6", badAu6));
        check(text(FormalEvidenceVerifier.verify(au.log(), au.child(), inputs(au, "L16", PARTITION, rr -> rr, jr -> jr, a -> a)))
                .contains("AU-6 digests"), "HI-02 run.json AU-6 digests differing from the approved map of E are refused");
        check(!text(pos).contains("cell's major") && !text(pos).contains("AU-6"), "HI-02 positive: matching PostgreSQL major and AU-6 digests raise nothing");

        // unjustified dependent credit: P1 evidence found defective after production withholds 12.1 credit (retrospective)
        EvidenceFixture.Built dep = formalFixture(parent, "hi02dep", "L16", Map.of());
        Files.writeString(dep.child().resolve("P1/planted.txt"), "x\n");
        Report dr = FormalEvidenceVerifier.verify(dep.log(), dep.child(), null);
        check(dr.verdict("12.1", "B").reasons().stream().anyMatch(x -> x.startsWith("dependent credit withheld"))
                        && dr.verdict("12.1", "B").outcome().equals("FAIL")
                        && pos.verdict("12.1", "B").reasons().stream().noneMatch(x -> x.startsWith("dependent credit withheld")),
                "HI-02 a prerequisite (P1) found defective by the verifier withholds dependent (12.1) credit; outcome preserved");
        // a dependent executed although its prerequisite is not established (P1 FAIL recorded, 12.1 still executed)
        Map<String, EvidenceFixture.Producer> failP1 = new LinkedHashMap<>();
        failP1.put("P1", (c, s) -> {
            boolean first = true;
            for (Matrix.Case k : Matrix.cases("P1")) {
                c.record("P1", k.id(), first ? RunMode.Outcome.FAIL : RunMode.Outcome.PASS, "fixture");
                first = false;
            }
        });
        failP1.put("12.1", EvidenceFixture::clean);
        EvidenceFixture.Built fx = EvidenceFixture.build(parent, "hi02fail", "L16", failP1, formalExtra("hi02fail", "L16"), true, null);
        Report fr = FormalEvidenceVerifier.verify(fx.log(), fx.child(), null);
        check(fr.verdict("12.1", "A").reasons().stream().anyMatch(x -> x.contains("dependent credit withheld") && x.contains("P1=FAIL")),
                "HI-02 a dependent executed on a FAILED prerequisite receives no credit (P1=FAIL)");
        // NOT RUN and deferred classifications stand as recorded
        Map<String, EvidenceFixture.Producer> nr = new LinkedHashMap<>();
        nr.put("P1", (c, s) -> {
            for (Matrix.Case k : Matrix.cases("P1")) {
                c.record("P1", k.id(), RunMode.Outcome.FAIL, "fixture");
            }
        });
        nr.put("12.1", (c, s) -> {
            for (String k : List.of("A", "B", "C")) {
                c.record("12.1", k, RunMode.Outcome.NOT_RUN, "formal eligibility: prerequisite not established (fixture)");
            }
        });
        EvidenceFixture.Built nrb = EvidenceFixture.build(parent, "hi02nr", "L16", nr, formalExtra("hi02nr", "L16"), true, null);
        Report nrr = FormalEvidenceVerifier.verify(nrb.log(), nrb.child(), null);
        check(nrr.ok() && nrr.verdict("12.1", "A").outcome().equals("NOT_RUN") && nrr.verdict("12.1", "A").integrity(),
                "HI-02 NOT RUN dependents of a failed prerequisite are preserved as NOT RUN without defect");
    }

    // ---- HI-03 Windows privileged use ----------------------------------------------------------------------------------

    static void hi03(Path parent) throws Exception {
        String web = "S-1-5-80-1111111111-2222222222-3333333333-4444444444-5555555555";
        String harness = "O:BAG:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICI;0x1200a9;;;" + web + ")";
        check(PrivilegedUse.sddlDefects("x", harness, true).isEmpty(), "HI-03 the harness's protected descriptor is admitted (strict)");
        check(PrivilegedUse.sddlDefects("x", "O:S-1-5-18G:SYD:AI(A;ID;FA;;;SY)(A;ID;FA;;;BA)(A;ID;0x1200a9;;;BU)", true).isEmpty(),
                "HI-03 an inherited read/execute entry for Users is admitted (strict)");
        String[][] strictNeg = {
                {"individual owner", "O:S-1-5-21-1-2-3-500G:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)"},
                {"service SID modify", "O:BAG:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICI;0x1301bf;;;" + web + ")"},
                {"Users write", "O:BAG:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;;FW;;;BU)"},
                {"Authenticated Users inheritable modify", "O:BAG:SYD:PAI(A;OICI;FA;;;SY)(A;OICIIO;0x1301bf;;;AU)"},
                {"Everyone generic all", "O:BAG:SYD:PAI(A;;GA;;;WD)"},
                {"service permission change", "O:BAG:SYD:PAI(A;;WD;;;" + web + ")"},
                {"uninterpretable right", "O:BAG:SYD:PAI(A;;ZZ;;;BU)"},
                {"null DACL", "O:BAG:SYD:NO_ACCESS_CONTROL"},
        };
        for (String[] n : strictNeg) {
            check(!PrivilegedUse.sddlDefects("x", n[1], true).isEmpty(), "HI-03 strict rule refuses: " + n[0]);
        }
        String programData = "O:SYG:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICIIO;GA;;;CO)(A;OICI;0x1200a9;;;BU)(A;CI;DCLCRPCR;;;BU)";
        String drive = "O:S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464G:SYD:PAI(A;OICI;FA;;;BA)(A;OICI;FA;;;SY)"
                + "(A;OICI;0x1200a9;;;BU)(A;CI;LC;;;AU)(A;OICIIO;SDGXGWGR;;;AU)";
        check(PrivilegedUse.sddlDefects("x", programData, false).isEmpty() && PrivilegedUse.sddlDefects("x", drive, false).isEmpty(),
                "HI-03 shared ancestors with add-subdirectory and inherit-only rights are admitted (shared rule)");
        check(!PrivilegedUse.sddlDefects("x", programData, true).isEmpty(), "HI-03 the same shared-ancestor descriptor is refused as an application object");
        check(!PrivilegedUse.sddlDefects("x", "O:SYG:SYD:PAI(A;OICI;FA;;;SY)(A;CI;DT;;;BU)", false).isEmpty()
                        && !PrivilegedUse.sddlDefects("x", "O:S-1-5-21-1-2-3-500G:SYD:PAI(A;OICI;FA;;;SY)", false).isEmpty(),
                "HI-03 shared rule refuses a delete-child right and an untrusted owner");
        String sep = java.io.File.pathSeparator;
        List<Path> objs = PrivilegedUse.commandObjects(List.of("java", "-cp", "a" + sep + "b", "Main", "-jar", "x"));
        List<Path> jar = PrivilegedUse.commandObjects(List.of("java", "-jar", "app.jar", "--config=c"));
        check(objs.equals(List.of(Path.of("a"), Path.of("b"))) && jar.equals(List.of(Path.of("app.jar"))),
                "HI-03 the class-path and JAR objects of a service command are the objects verified");
        PrivilegedUse.required = false;
        PrivilegedUse.admit("not required", List.of(Path.of("anything")));
        check(true, "HI-03 the point-of-use check is inert unless formal Windows execution requires it");

        // verifier: a refused point of privileged use must be followed by NOT RUN (Windows cell, differential)
        Report refused = verify121W(parent, "hi03ref", false);
        Report admitted = verify121W(parent, "hi03adm", true);
        check(text(refused).contains("executed after a refused point of privileged use") && !text(admitted).contains("refused point of privileged use"),
                "HI-03 verifier: a case executed after a refused point of privileged use loses credit (positive: verified use raises nothing)");
    }

    static Report verify121W(Path parent, String run, boolean verified) throws IOException {
        EvidenceFixture.Built b = EvidenceFixture.build(parent, run, "W16", (c, s) -> {
            EvidenceFixture.runA(c, s, "success");
            EvidenceFixture.runA(c, s, "timeout");
            c.record("12.1", "A", RunMode.Outcome.PASS, "fixture");
            Map<String, Object> obs = new LinkedHashMap<>();
            obs.put("use", "fixture registration");
            obs.put("verified", verified);
            c.evidence().event(PrivilegedUse.EVENT, obs);
            c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
            c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
        }, true, null);
        return verify(b.log(), b);
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------------

    static Report verify(List<String> log, EvidenceFixture.Built b) throws IOException {
        return FormalEvidenceVerifier.verify(log, b.child(), null);
    }

    static String text(Report r) {
        return FormalEvidenceVerifier.render(r);
    }

    static List<String> moveCompleteFirst(List<String> log) {
        List<String> out = new ArrayList<>(log);
        int c = -1;
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).startsWith(LogLines.COMPLETE + " ")) {
                c = i;
            }
        }
        String line = out.remove(c);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).startsWith("GATEB-")) {
                out.add(i, line);
                break;
            }
        }
        return out;
    }

    static List<String> appendAfterComplete(List<String> log) {
        List<String> out = new ArrayList<>(log);
        for (String l : log) {
            if (l.startsWith(LogLines.RECON + " ")) {
                out.add(l);
                break;
            }
        }
        return out;
    }

    /**
     * Rewrites {@code COMPLETION.json} and reseals everything after it: the run-level manifest, the GATEB-FILE and
     * GATEB-MANIFEST lines, and the GATEB-COMPLETE line with a recomputed bind ({@code reconOk}, {@code exit}).
     */
    static List<String> reseal(EvidenceFixture.Built b, UnaryOperator<String> edit, boolean reconOk, int exit) throws IOException {
        Path cj = b.child().resolve(FormalRun.COMPLETION_JSON);
        String before = Files.readString(cj, StandardCharsets.UTF_8);
        String after = edit.apply(before);
        if (after.equals(before)) {
            throw new IllegalStateException("reseal edit changed nothing: " + before);
        }
        Files.writeString(cj, after, StandardCharsets.UTF_8);
        Path m = Manifest.write(b.child());
        String msha = Manifest.sha256(m);
        String runTag = null;
        String cell = null;
        List<String> out = new ArrayList<>();
        for (String l : b.log()) {
            if (l.startsWith(LogLines.RUNJSON + " ")) {
                String[] f = l.split(" ", 4);
                runTag = f[1];
                cell = f[2];
            }
            if (l.startsWith(LogLines.FILE + " ") && l.split(" ")[3].equals(FormalRun.COMPLETION_JSON)) {
                l = LogLines.line(LogLines.FILE, runTag, cell, FormalRun.COMPLETION_JSON, Manifest.sha256(cj));
            } else if (l.startsWith(LogLines.MANIFEST + " ") && l.split(" ")[3].equals(Manifest.NAME)) {
                l = LogLines.line(LogLines.MANIFEST, runTag, cell, Manifest.NAME, msha);
            } else if (l.startsWith(LogLines.COMPLETE + " ")) {
                l = LogLines.line(LogLines.COMPLETE, runTag, cell, "manifest=" + msha, "reconciliation=" + (reconOk ? "OK" : "FAILED"),
                        "exit=" + exit, "bind=" + FormalRun.bind(runTag, cell, msha, reconOk, exit, "fixture-no-scope"));
            }
            out.add(l);
        }
        return out;
    }

    static byte[] scopeBytes() {
        return ReleaseScope.render("formal", LABEL, E, "gateb/formal/partition-full.txt", sha(PARTITION.getBytes(StandardCharsets.UTF_8)),
                "2026-12-23..2026-12-31", "test-evidence/gate-b/<run_id>-<attempt>-<cell>/").getBytes(StandardCharsets.UTF_8);
    }

    static String sha(byte[] b) {
        return LogLines.hex(LogLines.sha256(b));
    }

    static Map<String, Object> formalExtra(String run, String cell) {
        ReleaseScope.Scope s = ReleaseScope.parse(scopeBytes()).scope();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", s.label());
        m.put("release", R);
        m.put("executable", s.executable());
        m.put("scopeSha256", s.sha256());
        m.put("partition", s.partition());
        m.put("partitionSha256", s.partitionSha256());
        m.put("period", s.period());
        m.put("preserve", s.preserve());
        m.put("postgresServerVersionNum", Integer.parseInt(cell.substring(1)) * 10000 + 4 + "");
        Map<String, Object> au6 = new LinkedHashMap<>();
        au6.put("status", "VERIFIED");
        au6.put("artifacts", Map.of(AU6_JAR, AU6_SHA));
        m.put("au6", au6);
        return m;
    }

    /** A formal-shaped fixture of P1 and 12.1 (run.json as a formal run would write it; streams remain FIXTURE mode). */
    static EvidenceFixture.Built formalFixture(Path parent, String run, String cell, Map<String, Object> override) throws IOException {
        Map<String, EvidenceFixture.Producer> items = new LinkedHashMap<>();
        items.put("P1", EvidenceFixture.allPass("P1"));
        items.put("12.1", EvidenceFixture::clean);
        Map<String, Object> extra = formalExtra(run, cell);
        extra.putAll(override);
        return EvidenceFixture.build(parent, run, cell, items, extra, true, null);
    }

    static String runId(EvidenceFixture.Built b) {
        String n = b.child().getFileName().toString();
        return n.substring(0, n.indexOf('-'));
    }

    static String runRecord(String run) {
        return "{\"id\":\"" + run + "\",\"run_attempt\":1,\"head_sha\":\"" + R + "\",\"event\":\"push\",\"head_branch\":\"phase-4-gate-b-feasibility\","
                + "\"path\":\".github/workflows/gate-b-feasibility.yml\",\"repository\":{\"full_name\":\"" + ReleaseDecision.REPOSITORY + "\"}}";
    }

    static String jobRecord(String run, String cell) {
        return "{\"id\":1,\"run_id\":\"" + run + "\",\"run_attempt\":1,\"name\":\"Proofs / " + cell + "\",\"head_sha\":\"" + R
                + "\",\"status\":\"completed\",\"conclusion\":\"success\",\"steps\":[{\"name\":\"Approval check (step 1)\",\"conclusion\":\"success\"},"
                + "{\"name\":\"Formal execution of the released partition (exit)\",\"conclusion\":\"success\"}]}";
    }

    static Object approvals(String run) {
        ReleaseScope.Scope s = ReleaseScope.parse(scopeBytes()).scope();
        return ReleaseControls.record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT, ReleaseDecision.expectedComment(run, R, s.sha256()));
    }

    static String artifacts(EvidenceFixture.Built b, String cell, String run) throws IOException {
        return "{\"total_count\":1,\"artifacts\":[{\"name\":\"gateb-evidence-" + cell + "\",\"digest\":\"sha256:" + Manifest.sha256(zipOf(b))
                + "\",\"workflow_run\":{\"id\":\"" + run + "\"}}]}";
    }

    static final Map<Path, Path> ZIPS = new LinkedHashMap<>();

    /** The run child as the platform's artifact archive (entries relative to the child), built once per fixture. */
    static Path zipOf(EvidenceFixture.Built b) throws IOException {
        Path z = ZIPS.get(b.child());
        if (z == null) {
            z = zip(b.child(), b.child().resolveSibling(b.child().getFileName() + ".zip"));
            ZIPS.put(b.child(), z);
        }
        return z;
    }

    static Path zip(Path child, Path target) throws IOException {
        Files.deleteIfExists(target);
        try (OutputStream os = Files.newOutputStream(target); java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(os);
             Stream<Path> w = Files.walk(child)) {
            for (Path p : w.filter(Files::isRegularFile).sorted().toList()) {
                zo.putNextEntry(new java.util.zip.ZipEntry(child.relativize(p).toString().replace('\\', '/')));
                zo.write(Files.readAllBytes(p));
                zo.closeEntry();
            }
        }
        return target;
    }

    static FormalInputs inputs(EvidenceFixture.Built b, String cell, String partition, UnaryOperator<String> run, UnaryOperator<String> job,
                               UnaryOperator<String> art) throws IOException {
        return inputs(b, cell, partition, run, job, art, false);
    }

    static FormalInputs inputs(EvidenceFixture.Built b, String cell, String partition, UnaryOperator<String> run, UnaryOperator<String> job,
                               UnaryOperator<String> art, boolean staleZip) throws IOException {
        String id = runId(b);
        return new FormalInputs(scopeBytes(), partition.getBytes(StandardCharsets.UTF_8), E, json(run.apply(runRecord(id))),
                json(job.apply(jobRecord(id, cell))), approvals(id), json(art.apply(artifacts(b, cell, id))), zipOf(b), AU6_MAP);
    }

    static Object json(String s) {
        return JsonParse.parse(s);
    }
}
