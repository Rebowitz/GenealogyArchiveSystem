package gateb.selfcheck;

import gateb.evidence.FormalEvidenceVerifier;
import gateb.evidence.FormalEvidenceVerifier.Condition;
import gateb.evidence.JsonParse;
import gateb.evidence.LogLines;
import gateb.guard.Au9Guard;
import gateb.guard.ReleaseDecision;
import gateb.guard.ReleaseDecision.Approvals;
import gateb.guard.ReleaseDecision.Facts;
import gateb.guard.ReleaseDecision.Mode;
import gateb.guard.ReleaseDecision.Stage;
import gateb.guard.ReleaseMain;
import gateb.guard.ReleaseScope;
import gateb.guard.ReleaseVerdict;
import gateb.run.Eligibility;
import gateb.run.EvidenceFixture;
import gateb.run.Matrix;
import gateb.run.Partition;
import gateb.run.RunMode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

/**
 * TEST-ONLY local controls of the hosted release and evidence integrity (D4-46 Assignment 41 K-1 to K-14; Assignment 44).
 * Each line is reported. These are fixtures: no hosted run, no proof runner, no formal evidence. K-15 and the live parts
 * of K-1 to K-6 run on the hosted platform and are recorded in the Assignment 44 readiness record.
 */
final class ReleaseControls {

    private ReleaseControls() {
    }

    static void check(boolean ok, String what) {
        SelfCheck.check(ok, "REL " + what);
        if (ok) {
            System.out.println("ok: REL " + what);
        }
    }

    static final String E = "1111111111111111111111111111111111111111";
    static final String R = "2222222222222222222222222222222222222222";
    static final String RUN = "20000000001";
    static final String CONTROL_LABEL = "RC-20261222-01";
    static final String FORMAL_LABEL = "RA-20261222-01";

    static byte[] partition() {
        return ("GAS-GATEB-PARTITION v1\nname=full\nitem=V-H\nitem=V-R\nitem=P1\nitem=P2\nitem=F-T\nitem=F-O\nitem=Proof 1\nitem=Proof 2\n"
                + "item=12.1\nitem=F-R\nitem=P3\nlimit=PREP-007 limitation 2 (fixture)\n").getBytes(StandardCharsets.UTF_8);
    }

    static String psha() {
        return LogLines.hex(LogLines.sha256(partition()));
    }

    static byte[] scope(String kind, String label) {
        return ReleaseScope.render(kind, label, E, "gateb/formal/partition-full.txt", psha(), "2026-12-22..2026-12-31",
                "test-evidence/gate-b/<run_id>-<attempt>-<cell>/").getBytes(StandardCharsets.UTF_8);
    }

    static Facts base(Stage stage, Mode mode, byte[] scope, String cell, Approvals ap) {
        return new Facts(stage, mode, scope, E, true, List.of(ReleaseScope.PATH), partition(), R, "push", ReleaseDecision.BRANCH_REF, "1",
                RUN, R, ReleaseDecision.REPOSITORY, ReleaseDecision.WORKFLOW_REF, cell, null, false, false, false, false, ap);
    }

    static String sha(byte[] b) {
        return LogLines.hex(LogLines.sha256(b));
    }

    static Object record(String state, String login, String env, String comment) {
        String json = "[{\"state\":\"" + state + "\",\"comment\":" + (comment == null ? "null" : "\"" + comment + "\"")
                + ",\"environments\":[{\"id\":1,\"name\":\"" + env + "\"}],\"user\":{\"login\":\"" + login + "\"}}]";
        return JsonParse.parse(json);
    }

    static Approvals good(byte[] scope) {
        return Approvals.of(record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT,
                ReleaseDecision.expectedComment(RUN, R, sha(scope))));
    }

    static boolean refuses(Facts f, String contains) {
        ReleaseDecision.Verdict v = ReleaseDecision.evaluate(f);
        return !v.admit() && (contains == null || v.reason().contains(contains));
    }

    static void run() throws Exception {
        byte[] control = scope("control", CONTROL_LABEL);
        byte[] formal = scope("formal", FORMAL_LABEL);
        // ---- positive baselines (fixtures only: a formal admission here is a pure-function result, never an execution)
        check(ReleaseDecision.evaluate(base(Stage.GUARD, null, control, null, null)).admit(), "guard: canonical control release is eligible");
        check(ReleaseDecision.evaluate(base(Stage.CHECK, Mode.CONTROL, control, "L16", good(control))).admit(),
                "check: control release with the exact owner approval would admit");
        check(ReleaseDecision.evaluate(base(Stage.CHECK, Mode.FORMAL, formal, "W18", good(formal))).admit(),
                "check: formal release with the exact owner approval admits (pure decision only)");

        k1k2();
        k3k4();
        k5k6(control, formal);
        k7k8(control);
        k9(control);
        k10(formal, control);
        k11();
        k12();
        k13();
        k14();
        HiControls.run();
    }

    // K-1: no scope; K-2: malformed or non-canonical scope and partition (pure, then real git facts)
    static void k1k2() throws Exception {
        check(refuses(base(Stage.GUARD, null, null, null, null), "no release scope"), "K-1 no scope at the head commit refuses");
        check(!Au9Guard.evaluate("decision=D4-49\n", "D4-49").authorized(), "K-1 retired decision-level authority cannot release");
        Map<String, UnaryOperator<String>> bad = new java.util.LinkedHashMap<>();
        bad.put("decision-only label", s -> s.replace(CONTROL_LABEL, "D4-49"));
        bad.put("missing line", s -> s.replace("period=2026-12-22..2026-12-31\n", ""));
        bad.put("extra line", s -> s + "decision=D4-49\n");
        bad.put("CRLF", s -> s.replace("\n", "\r\n"));
        bad.put("reordered keys", s -> s.replace("kind=control\nlabel=" + CONTROL_LABEL, "label=" + CONTROL_LABEL + "\nkind=control"));
        bad.put("cell subset", s -> s.replace("cells=L16,L18,W16,W18", "cells=L16,L18"));
        bad.put("cell reorder", s -> s.replace("cells=L16,L18,W16,W18", "cells=L18,L16,W16,W18"));
        bad.put("unknown kind", s -> s.replace("kind=control", "kind=shakedown"));
        bad.put("abbreviated executable", s -> s.replace(E, E.substring(0, 12)));
        bad.put("partition digest mismatch", s -> s.replace(psha(), "0".repeat(64)));
        bad.put("other partition path", s -> s.replace("partition-full.txt", "partition-other.txt"));
        bad.put("no trailing newline", s -> s.substring(0, s.length() - 1));
        bad.put("control label with formal kind", s -> s.replace("kind=control", "kind=formal"));
        String text = new String(scope("control", CONTROL_LABEL), StandardCharsets.UTF_8);
        for (Map.Entry<String, UnaryOperator<String>> e : bad.entrySet()) {
            byte[] s = e.getValue().apply(text).getBytes(StandardCharsets.UTF_8);
            check(refuses(base(Stage.GUARD, null, s, null, null), null), "K-2 malformed scope refuses: " + e.getKey());
        }
        // real git facts (temporary repository): E has no scope; R = E + scope only; other diffs refuse
        Path repo = Files.createTempDirectory("gateb-k1-repo");
        try {
            git(repo, "init", "-q", "-b", "main");
            Files.createDirectories(repo.resolve("gateb/formal"));
            Files.write(repo.resolve("gateb/formal/partition-full.txt"), partition());
            Files.writeString(repo.resolve("README.txt"), "executable\n");
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "E");
            String e = git(repo, "rev-parse", "HEAD").strip();
            Map<String, String> env = env(e);
            check(refuses(ReleaseMain.facts(Stage.GUARD, null, repo, null, env, null), "no release scope"),
                    "K-1 (git) the executable commit itself has no scope and refuses");
            Files.writeString(repo.resolve(ReleaseScope.PATH), "GAS-GATEB-SCOPE v1\nkind=control\n");
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "R0 malformed");
            check(refuses(ReleaseMain.facts(Stage.GUARD, null, repo, null, env(git(repo, "rev-parse", "HEAD").strip()), null), null),
                    "K-2 (git) a malformed scope commit refuses");
            git(repo, "reset", "-q", "--hard", e);
            String good = ReleaseScope.render("control", CONTROL_LABEL, e, "gateb/formal/partition-full.txt", psha(), "fixture", "fixture");
            Files.writeString(repo.resolve(ReleaseScope.PATH), good);
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "R");
            String r = git(repo, "rev-parse", "HEAD").strip();
            ReleaseDecision.Verdict v = ReleaseDecision.evaluate(ReleaseMain.facts(Stage.GUARD, null, repo, null, env(r), null));
            check(v.admit() && v.expectedComment().equals(ReleaseDecision.expectedComment(RUN, r,
                    sha(good.getBytes(StandardCharsets.UTF_8)))), "K-1 (git) the release child of E is eligible with the exact comment");
            Files.writeString(repo.resolve("README.txt"), "changed executable\n");
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "R + code");
            check(refuses(ReleaseMain.facts(Stage.GUARD, null, repo, null, env(git(repo, "rev-parse", "HEAD").strip()), null),
                    "differ from the executable only"), "K-9 (git) a release that changes anything but the scope refuses");
            git(repo, "checkout", "-q", "--orphan", "other");
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "unrelated history");
            check(refuses(ReleaseMain.facts(Stage.GUARD, null, repo, null, env(git(repo, "rev-parse", "HEAD").strip()), null),
                    "not an ancestor"), "K-9 (git) a scope whose executable is not an ancestor refuses");
            git(repo, "checkout", "-q", "main");
            Files.writeString(repo.resolve(Au9Guard.RECORD), "decision=D4-49\n");
            check(refuses(ReleaseMain.facts(Stage.GUARD, null, repo, null, env(git(repo, "rev-parse", "HEAD").strip()), null),
                    "retired"), "K-7 (git) a retired AU-9 record in the checkout refuses");
        } finally {
            deleteTree(repo);
        }
    }

    static Map<String, String> env(String sha) {
        Map<String, String> m = new HashMap<>();
        m.put("GITHUB_EVENT_NAME", "push");
        m.put("GITHUB_REF", ReleaseDecision.BRANCH_REF);
        m.put("GITHUB_RUN_ATTEMPT", "1");
        m.put("GITHUB_RUN_ID", RUN);
        m.put("GITHUB_SHA", sha);
        m.put("GITHUB_REPOSITORY", ReleaseDecision.REPOSITORY);
        m.put("GITHUB_WORKFLOW_REF", ReleaseDecision.WORKFLOW_REF);
        return m;
    }

    // K-3 re-run all jobs (guard refuses attempt > 1); K-4 re-run failed jobs (in-job check refuses attempt > 1)
    static void k3k4() {
        byte[] c = scope("control", CONTROL_LABEL);
        Facts g = base(Stage.GUARD, null, c, null, null);
        check(refuses(new Facts(g.stage(), g.mode(), g.scopeBytes(), g.eChecked(), g.eIsAncestor(), g.changedFromE(), g.partitionBytes(),
                g.head(), g.event(), g.ref(), "2", g.runId(), g.sha(), g.repository(), g.workflowRef(), g.cell(), null, false, false, false,
                false, null), "attempt 2"), "K-3 a re-run (attempt 2) refuses at the guard");
        Facts k = base(Stage.CHECK, Mode.CONTROL, c, "L16", good(c));
        check(refuses(new Facts(k.stage(), k.mode(), k.scopeBytes(), k.eChecked(), k.eIsAncestor(), k.changedFromE(), k.partitionBytes(),
                k.head(), k.event(), k.ref(), "2", k.runId(), k.sha(), k.repository(), k.workflowRef(), k.cell(), null, false, false, false,
                false, k.approvals()), "attempt 2"), "K-4 re-run of failed jobs (attempt 2) refuses at the in-job check despite approval");
    }

    // K-5 review record defects; K-6 approval comment of another run
    static void k5k6(byte[] control, byte[] formal) {
        String ok = ReleaseDecision.expectedComment(RUN, R, sha(control));
        Map<String, Approvals> bad = new java.util.LinkedHashMap<>();
        bad.put("empty record (not approved or not visible)", Approvals.of(JsonParse.parse("[]")));
        bad.put("HTTP 404", new Approvals(404, false, null, null));
        bad.put("paginated response", new Approvals(200, false, null, record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT, ok)));
        bad.put("transport error", new Approvals(0, false, "IOException", null));
        bad.put("not an array", Approvals.of(JsonParse.parse("{\"state\":\"approved\"}")));
        bad.put("rejected", Approvals.of(record("rejected", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT, ok)));
        bad.put("another reviewer", Approvals.of(record("approved", "someone-else", ReleaseDecision.ENVIRONMENT, ok)));
        bad.put("another environment", Approvals.of(record("approved", ReleaseDecision.OWNER, "production", ok)));
        bad.put("no comment", Approvals.of(record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT, null)));
        bad.put("comment with trailing space", Approvals.of(record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT, ok + " ")));
        bad.put("comment of another scope", Approvals.of(record("approved", ReleaseDecision.OWNER, ReleaseDecision.ENVIRONMENT,
                ReleaseDecision.expectedComment(RUN, R, sha(formal)))));
        bad.put("one good and one other record", Approvals.of(JsonParse.parse("[" + json(ok, ReleaseDecision.OWNER) + "," + json(ok, "x") + "]")));
        bad.put("two environments in one record", Approvals.of(JsonParse.parse("[{\"state\":\"approved\",\"comment\":\"" + ok
                + "\",\"environments\":[{\"name\":\"gate-b-formal\"},{\"name\":\"other\"}],\"user\":{\"login\":\"Rebowitz\"}}]")));
        for (Map.Entry<String, Approvals> e : bad.entrySet()) {
            check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "L16", e.getValue()), null), "K-5 review record refuses: " + e.getKey());
        }
        String four = "[{\"state\":\"approved\",\"comment\":\"" + ok + "\",\"environments\":[" + String.join(",",
                java.util.Collections.nCopies(4, "{\"id\":31693150358,\"name\":\"gate-b-formal\"}")) + "],\"user\":{\"login\":\"Rebowitz\"}}]";
        check(ReleaseDecision.evaluate(base(Stage.CHECK, Mode.CONTROL, control, "L16", Approvals.of(JsonParse.parse(four)))).admit(),
                "K-5 the platform's shape (one environment listed once per pending job) with the exact comment would admit");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "L16", Approvals.of(JsonParse.parse(four.replace("\"comment\":\"" + ok + "\"",
                "\"comment\":\"\"")))), "comment"), "K-5 the hosted record of run 51005724273 (empty comment) refuses");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "L16", Approvals.of(JsonParse.parse(four.replaceFirst(
                "\"id\":31693150358,\"name\":\"gate-b-formal\"", "\"id\":1,\"name\":\"gate-b-formal\"")))), "two environments"),
                "K-5 two distinct environments both called gate-b-formal refuse");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "L16", Approvals.of(record("approved", ReleaseDecision.OWNER,
                ReleaseDecision.ENVIRONMENT, ReleaseDecision.expectedComment("20000000000", R, sha(control))))), "comment"),
                "K-6 the approval comment of another run refuses");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "L16", Approvals.of(record("approved", ReleaseDecision.OWNER,
                ReleaseDecision.ENVIRONMENT, ReleaseDecision.expectedComment(RUN, E, sha(control))))), "comment"),
                "K-6 the approval comment naming another commit refuses");
        check(refuses(base(Stage.CHECK, Mode.FORMAL, control, "L16", good(control)), "DA-7"), "K-5 kind=control never admits formal execution");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, formal, "L16", good(formal)), "refuses a formal scope"),
                "K-5 the control job refuses a formal scope");
        check(refuses(base(Stage.CHECK, Mode.CONTROL, control, "X99", good(control)), "cell"), "K-5 a job cell outside the released set refuses");
        check(refuses(base(Stage.CHECK, null, control, "L16", good(control)), null), "K-5 a check without a mode refuses");
    }

    static String json(String comment, String login) {
        return "{\"state\":\"approved\",\"comment\":\"" + comment + "\",\"environments\":[{\"name\":\"gate-b-formal\"}],\"user\":{\"login\":\""
                + login + "\"}}";
    }

    // K-7 retired/mixed authority; K-8 unauthorized direct or alternate entry (event, ref, repository, workflow)
    static void k7k8(byte[] c) {
        Facts f = base(Stage.GUARD, null, c, null, null);
        check(refuses(with(f, 16, "D4-49"), "retired"), "K-7 the retired AU-9 variable refuses");
        check(refuses(withB(f, 17), "retired"), "K-7 the retired AU-9 record refuses");
        check(refuses(withB(f, 18), "persistent"), "K-7 a persistent-preparation context refuses");
        check(refuses(withB(f, 19), "shakedown"), "K-7 a shakedown context refuses");
        check(refuses(withB(f, 20), "case filter"), "K-7 a case filter refuses");
        check(refuses(with(f, 8, "workflow_dispatch"), "not push"), "K-8 workflow_dispatch entry refuses");
        check(refuses(with(f, 8, "pull_request"), "not push"), "K-8 pull_request entry refuses");
        check(refuses(with(f, 8, "schedule"), "not push"), "K-8 scheduled entry refuses");
        check(refuses(with(f, 9, "refs/heads/main"), "is not"), "K-8 another branch refuses");
        check(refuses(with(f, 9, "refs/tags/x"), "is not"), "K-8 a tag refuses");
        check(refuses(with(f, 13, "someone/fork"), "repository"), "K-8 a fork or another repository refuses");
        check(refuses(with(f, 14, ReleaseDecision.REPOSITORY + "/.github/workflows/other.yml@" + ReleaseDecision.BRANCH_REF), "workflow"),
                "K-8 another workflow file refuses");
        check(refuses(with(f, 11, "12x"), "malformed"), "K-8 a malformed run id refuses");
    }

    /** Facts with component {@code i} replaced (String components). */
    static Facts with(Facts f, int i, String v) {
        Object[] a = components(f);
        a[i] = v;
        return make(a);
    }

    static Facts withB(Facts f, int i) {
        Object[] a = components(f);
        a[i] = Boolean.TRUE;
        return make(a);
    }

    static Object[] components(Facts f) {
        return new Object[] {f.stage(), f.mode(), f.scopeBytes(), f.eChecked(), f.eIsAncestor(), f.changedFromE(), f.partitionBytes(),
            f.head(), f.event(), f.ref(), f.attempt(), f.runId(), f.sha(), f.repository(), f.workflowRef(), f.cell(), f.legacyEnv(),
            f.legacyRecord(), f.persistentContext(), f.shakedownContext(), f.caseFilter(), f.approvals()};
    }

    @SuppressWarnings("unchecked")
    static Facts make(Object[] a) {
        return new Facts((Stage) a[0], (Mode) a[1], (byte[]) a[2], (String) a[3], (Boolean) a[4], (List<String>) a[5], (byte[]) a[6],
                (String) a[7], (String) a[8], (String) a[9], (String) a[10], (String) a[11], (String) a[12], (String) a[13], (String) a[14],
                (String) a[15], (String) a[16], (Boolean) a[17], (Boolean) a[18], (Boolean) a[19], (Boolean) a[20], (Approvals) a[21]);
    }

    // K-9 changed scope / exact-commit rule (pure)
    static void k9(byte[] c) {
        Facts f = base(Stage.GUARD, null, c, null, null);
        check(refuses(with(with(f, 7, E), 12, E), "executable commit itself"), "K-9 running the executable commit itself refuses");
        Object[] a = components(f);
        a[5] = List.of(ReleaseScope.PATH, "gateb/src/x.java");
        check(refuses(make(a), "differ from the executable only"), "K-9 a release changing code as well refuses");
        a = components(f);
        a[4] = Boolean.FALSE;
        check(refuses(make(a), "not an ancestor"), "K-9 an executable that is not an ancestor refuses");
        check(refuses(with(f, 3, R.replace('2', '3')), "ancestry facts"), "K-9 ancestry facts for another commit refuse");
        a = components(f);
        a[6] = null;
        check(refuses(make(a), "absent"), "K-9 an absent partition refuses");
        check(refuses(with(f, 7, E.replace('1', '4')), "head"), "K-9 a checkout other than the run's commit refuses");
    }

    // K-10 one-use verdict: consumption, repeat, restore, copy, race, control, missing
    static void k10(byte[] formal, byte[] control) throws Exception {
        Path dir = Files.createTempDirectory("gateb-k10");
        try {
            Map<String, String> env = Map.of("GITHUB_RUN_ID", RUN, "GITHUB_RUN_ATTEMPT", "1", "GITHUB_SHA", R);
            ReleaseScope.Scope s = ReleaseScope.parse(formal).scope();
            ReleaseVerdict.write(dir, RUN, "1", "L16", R, E, s.sha256());
            String text = Files.readString(dir.resolve(ReleaseVerdict.VERDICT));
            ReleaseVerdict.Binding b = ReleaseVerdict.consume(dir, "L16", env, formal, R, false, false);
            check(b.runTag().equals(RUN + "-1") && !Files.exists(dir.resolve(ReleaseVerdict.VERDICT)),
                    "K-10 the admitted verdict is consumed once (verdict removed, marker created)");
            check(refusedConsume(dir, "L16", env, formal, R), "K-10 a second invocation in the job refuses (already consumed)");
            Files.writeString(dir.resolve(ReleaseVerdict.VERDICT), text);
            check(refusedConsume(dir, "L16", env, formal, R), "K-10 a restored verdict after consumption refuses");
            Path d2 = Files.createTempDirectory("gateb-k10b");
            try {
                check(refusedConsume(d2, "L16", env, formal, R), "K-10 a missing verdict refuses (no in-job admission)");
                Files.writeString(d2.resolve(ReleaseVerdict.VERDICT), text.replace("cell=L16", "cell=L18"));
                check(refusedConsume(d2, "L16", env, formal, R), "K-10 a verdict copied from another cell refuses");
                Files.delete(d2.resolve(ReleaseVerdict.VERDICT));
                Files.writeString(d2.resolve(ReleaseVerdict.VERDICT), text.replace("run=" + RUN, "run=20000000000"));
                check(refusedConsume(d2, "L16", env, formal, R), "K-10 a verdict of another run refuses");
                Files.delete(d2.resolve(ReleaseVerdict.VERDICT));
                Files.writeString(d2.resolve(ReleaseVerdict.VERDICT), text);
                check(refusedConsume(d2, "L16", Map.of("GITHUB_RUN_ID", RUN, "GITHUB_RUN_ATTEMPT", "2", "GITHUB_SHA", R), formal, R),
                        "K-10 consumption in a re-run attempt refuses");
                check(refusedConsume(d2, "L16", env, control, R), "K-10 a control scope never reaches proof execution");
                check(refusedConsume(d2, "L16", env, formal, E), "K-10 a checkout other than the release commit refuses");
                Map<String, String> legacy = new HashMap<>(env);
                legacy.put(Au9Guard.ENV, "D4-49");
                check(refusedConsume(d2, "L16", legacy, formal, R), "K-10 the retired AU-9 variable refuses at the point of use");
                check(refusedConsume(null, "L16", env, formal, R), "K-10 no RUNNER_TEMP refuses");
            } finally {
                deleteTree(d2);
            }
            Path d3 = Files.createTempDirectory("gateb-k10c");
            try {
                ReleaseVerdict.write(d3, RUN, "1", "L16", R, E, s.sha256());
                AtomicInteger admitted = new AtomicInteger();
                CountDownLatch go = new CountDownLatch(1);
                List<Thread> ts = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    Thread t = new Thread(() -> {
                        try {
                            go.await();
                            ReleaseVerdict.consume(d3, "L16", env, formal, R, false, false);
                            admitted.incrementAndGet();
                        } catch (Exception ignored) {
                            // refused
                        }
                    });
                    t.start();
                    ts.add(t);
                }
                go.countDown();
                for (Thread t : ts) {
                    t.join();
                }
                check(admitted.get() == 1, "K-10 eight racing consumers: exactly one admitted (" + admitted.get() + ")");
            } finally {
                deleteTree(d3);
            }
            try {
                Files.deleteIfExists(dir.resolve(ReleaseVerdict.VERDICT));
                ReleaseVerdict.write(dir, RUN, "1", "L16", R, E, s.sha256());
                ReleaseVerdict.write(dir, RUN, "1", "L16", R, E, s.sha256());
                check(false, "K-10 a verdict is never overwritten");
            } catch (java.nio.file.FileAlreadyExistsException e) {
                check(true, "K-10 a verdict is never overwritten");
            }
        } finally {
            deleteTree(dir);
        }
        check(RunMode.class.getMethod("proof", Path.class, String.class).getParameterCount() == 2
                && java.util.Arrays.stream(RunMode.class.getMethods()).filter(m -> m.getName().equals("proof")).count() == 1,
                "K-10 the only proof-mode constructor consumes a verdict (no alternate signature)");
    }

    static boolean refusedConsume(Path dir, String cell, Map<String, String> env, byte[] scope, String head) {
        try {
            ReleaseVerdict.consume(dir, cell, env, scope, head, false, false);
            return false;
        } catch (ReleaseVerdict.Refused r) {
            return true;
        }
    }

    // K-11 evidence integrity: a, post-production tampering; b, conditional absences; c, population; d, interruption
    static void k11() throws Exception {
        Path parent = Files.createTempDirectory("gateb-k11");
        try {
            EvidenceFixture.Built clean = EvidenceFixture.build(parent, "k11clean", "L16", EvidenceFixture::clean, true, null);
            FormalEvidenceVerifier.Report r = verify(clean);
            check(!clean.reconciliationFailed() && r.ok() && r.complete(), "K-11 clean fixture: producer reconciliation OK and verifier VERIFIED"
                    + (r.ok() ? "" : " " + FormalEvidenceVerifier.render(r)));
            check(clean.log().stream().filter(l -> l.startsWith("GATEB-")).map(l -> l.endsWith("\r") ? l.substring(0, l.length() - 1) : l)
                    .allMatch(l -> l.chars().allMatch(ch -> ch >= 0x20 && ch <= 0x7E)),
                    "K-11e every binding line is printable ASCII (a non-ASCII basis is escaped), so a console code page cannot alter it");
            check(r.verdict("12.1", "B").outcome().equals("FAIL") && r.verdict("12.1", "B").integrity() && !r.verdict("12.1", "B").creditable(),
                    "K-11 an adverse outcome is preserved with integrity (integrity-only mode: never formal credit)");
            check(r.condition("12.1", "A", "timeout-W1-timeline").status() == Condition.APPLICABLE_PRESENT,
                    "K-11b applicable conditional output bound (APPLICABLE PRESENT)");

            // K-11a: tampering after production (each on a fresh copy); the log is the authority
            tamper(parent, "substituted output", (c) -> Files.writeString(c.resolve("12.1/12.1-A-success-W1-timeline.tsv"), "forged\n"),
                    "substituted");
            tamper(parent, "extra file", (c) -> Files.writeString(c.resolve("12.1/extra.tsv"), "x\n"), "extra file");
            tamper(parent, "deleted output", (c) -> Files.delete(c.resolve("12.1/12.1-A-timeout-W2-timeline.tsv")), "missing");
            tamper(parent, "modified event line", (c) -> rewrite(c.resolve("12.1/events.jsonl"), s -> s.replaceFirst("fixture: adverse",
                    "fixture: benign")), "differs from its bound digest");
            tamper(parent, "appended event", (c) -> Files.writeString(c.resolve("12.1/events.jsonl"), "{\"seq\":99}\n",
                    java.nio.file.StandardOpenOption.APPEND), "never bound");
            tamper(parent, "truncated stream", (c) -> rewrite(c.resolve("12.1/events.jsonl"), s -> s.substring(0, s.indexOf('\n') + 1)),
                    "not in the stream");
            tamper(parent, "edited RESULT.txt", (c) -> rewrite(c.resolve("12.1/RESULT.txt"), s -> s.replace("\tFAIL\t", "\tPASS\t")),
                    "RESULT.txt");
            tamper(parent, "edited item manifest", (c) -> rewrite(c.resolve("12.1/MANIFEST.sha256"), s -> (s.charAt(0) == '0' ? "1" : "0") + s.substring(1)),
                    "manifest");
            tamper(parent, "edited run.json", (c) -> rewrite(c.resolve("run.json"), s -> s.replace("12.1", "F-R")), "run.json");
            FormalEvidenceVerifier.Report foreign = FormalEvidenceVerifier.verify(replace(clean.log(), "k11clean-1", "k11other-1"),
                    clean.child(), null);
            check(!foreign.ok(), "K-11a a log of another run does not verify this run child");
            FormalEvidenceVerifier.Report forged = FormalEvidenceVerifier.verify(replace(clean.log(), " FAIL ", " PASS "), clean.child(), null);
            check(!forged.ok() && !forged.verdict("12.1", "B").integrity(), "K-11a an outcome changed in the log copy does not verify");

            // K-11a in-process: a cross-case modification is detected at the next record
            EvidenceFixture.Built cross = EvidenceFixture.build(parent, "k11cross", "L16", (c, s) -> {
                EvidenceFixture.runA(c, s, "success");
                EvidenceFixture.runA(c, s, "timeout");
                c.record("12.1", "A", RunMode.Outcome.PASS, "fixture");
                Files.writeString(c.runDir().resolve("12.1-A-success-W1-timeline.tsv"), "modified by B\n");
                c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
                c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
            }, true, null);
            check(cross.reconciliationFailed() && cross.defects().containsKey("A") && cross.defects().containsKey("B") && !verify(cross).ok(),
                    "K-11a cross-case modification: in-process INVALID for A and B; verifier rejects");
            check(verify(cross).verdict("12.1", "A").outcome().equals("PASS"), "K-11a the producer outcome stays recorded (PASS, INVALID for credit)");

            // K-11b conditional absence (owner supplement): established / contradicted / unsupported / demonstrably false / insufficient
            k11b(parent, "established", "s121-a-timeout-analysed", false, false, RunMode.Outcome.INVALID, Condition.NON_APPLICABLE_ESTABLISHED, false);
            k11b(parent, "contradicted", "s121-a-timeout-analysed", true, false, RunMode.Outcome.INVALID, Condition.CONTRADICTED, true);
            k11b(parent, "unsupported", "fo-cross-operation-analysed", false, false, RunMode.Outcome.INVALID, Condition.UNSUPPORTED, true);
            k11b(parent, "false", "s121-a-timeout-analysed", false, true, RunMode.Outcome.INVALID, Condition.DEMONSTRABLY_FALSE, true);
            k11b(parent, "insufficient", "s121-a-timeout-analysed", false, false, RunMode.Outcome.PASS, Condition.INSUFFICIENT, true);
            EvidenceFixture.Built auto = EvidenceFixture.build(parent, "k11auto", "L16", (c, s) -> {
                EvidenceFixture.runA(c, s, "success");
                c.record("12.1", "A", RunMode.Outcome.INVALID, "fixture: timeout run not established");
                c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
                c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
            }, true, null);
            FormalEvidenceVerifier.Report ar = verify(auto);
            check(!auto.reconciliationFailed() && ar.ok() && ar.condition("12.1", "A", "timeout-W2-timeline").status()
                    == Condition.NON_APPLICABLE_ESTABLISHED, "K-11b the producer's own absence (INVALID, no event) is established and accepted");
            EvidenceFixture.Built missing = EvidenceFixture.build(parent, "k11missing", "L16", (c, s) -> {
                EvidenceFixture.runA(c, s, "success");
                c.evidence().event("12.1 A timeout", Map.of("fixture", true));
                c.record("12.1", "A", RunMode.Outcome.PASS, "fixture: timeout analysed, timelines never emitted");
                c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
                c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
            }, true, null);
            check(missing.reconciliationFailed() && verify(missing).condition("12.1", "A", "timeout-W1-timeline").status()
                    == Condition.APPLICABLE_MISSING, "K-11b applicable but missing output: INVALID for credit (in-process and verifier)");
            FormalEvidenceVerifier.Report dup = FormalEvidenceVerifier.verify(duplicateFirst(clean.log(), LogLines.OUT), clean.child(), null);
            check(!dup.ok(), "K-11b contradictory accounting (a requirement accounted for twice) does not verify");

            // K-11c population
            EvidenceFixture.Built extra = EvidenceFixture.build(parent, "k11extra", "L16", (c, s) -> {
                EvidenceFixture.clean(c, s);
                c.record("12.1", "D", RunMode.Outcome.PASS, "fixture: outside the schedule");
            }, true, null);
            check(extra.reconciliationFailed() && !verify(extra).ok(), "K-11c an extra case record outside the schedule is rejected");
            EvidenceFixture.Built twice = EvidenceFixture.build(parent, "k11twice", "L16", (c, s) -> {
                EvidenceFixture.clean(c, s);
                c.record("12.1", "C", RunMode.Outcome.FAIL, "fixture: second record");
            }, true, null);
            check(twice.reconciliationFailed() && !verify(twice).ok(), "K-11c a duplicated case record is rejected");
            EvidenceFixture.Built gap = EvidenceFixture.build(parent, "k11gap", "L16", (c, s) -> {
                EvidenceFixture.runA(c, s, "success");
                EvidenceFixture.runA(c, s, "timeout");
                c.record("12.1", "A", RunMode.Outcome.PASS, "fixture");
                c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
            }, true, null);
            check(gap.reconciliationFailed() && !verify(gap).ok(), "K-11c a missing case record is rejected");
            check(!FormalEvidenceVerifier.verify(dropFirst(clean.log(), LogLines.CASE), clean.child(), null).ok(),
                    "K-11c a case record missing from the log is rejected");

            // K-11d interruption: preserved, never complete, never creditable
            EvidenceFixture.Built cut = EvidenceFixture.build(parent, "k11cut", "L16", EvidenceFixture::clean, false, null);
            FormalEvidenceVerifier.Report cr = verify(cut);
            check(!cr.complete() && !cr.ok() && cr.cases().stream().noneMatch(FormalEvidenceVerifier.CaseVerdict::integrity)
                    && Files.exists(cut.child().resolve("12.1/RESULT.txt")), "K-11d an interrupted run is preserved, incomplete and not creditable");
            check(!FormalEvidenceVerifier.verify(dropFirst(clean.log(), LogLines.COMPLETE), clean.child(), null).complete(),
                    "K-11d a run without its completion line is incomplete");
            try {
                RunMode.fixture(parent.resolve("x/test-evidence/gate-b/y"), "t-1", "L16");
                check(false, "K-11 a fixture never writes under test-evidence/gate-b");
            } catch (IllegalArgumentException e) {
                check(true, "K-11 a fixture never writes under test-evidence/gate-b");
            }
            try {
                EvidenceFixture.build(parent, "k11clean", "L16", EvidenceFixture::clean, true, null);
                check(false, "K-11 an existing run child is never reused (exclusive creation)");
            } catch (java.nio.file.FileAlreadyExistsException e) {
                check(true, "K-11 an existing run child is never reused (exclusive creation)");
            }
        } finally {
            deleteTree(parent);
        }
    }

    static void k11b(Path parent, String name, String condition, boolean event, boolean fileExists, RunMode.Outcome outcome,
                     Condition expected, boolean defect) throws IOException {
        EvidenceFixture.Built b = EvidenceFixture.build(parent, "k11b" + name, "L16", (c, s) -> {
            EvidenceFixture.runA(c, s, "success");
            if (event) {
                c.evidence().event("12.1 A timeout", Map.of("fixture", true));
            }
            if (fileExists) {
                Files.writeString(c.runDir().resolve("12.1-A-timeout-W1-timeline.tsv"), "written but never emitted\n");
            }
            EvidenceFixture.claim(c, "A", "timeout-W1-timeline", "CONDITION-NOT-MET:" + condition);
            EvidenceFixture.claim(c, "A", "timeout-W2-timeline", "CONDITION-NOT-MET:" + condition);
            c.record("12.1", "A", outcome, "fixture: K-11b " + name);
            c.record("12.1", "B", RunMode.Outcome.PASS, "fixture");
            c.record("12.1", "C", RunMode.Outcome.PASS, "fixture");
        }, true, null);
        FormalEvidenceVerifier.Report r = verify(b);
        FormalEvidenceVerifier.ConditionFinding f = r.condition("12.1", "A", "timeout-W1-timeline");
        boolean integrity = r.verdict("12.1", "A").integrity();
        check(f != null && f.status() == expected && b.reconciliationFailed() == defect && integrity == !defect
                && !r.verdict("12.1", "A").creditable()
                && r.verdict("12.1", "A").outcome().equals(outcome.name()),
                "K-11b " + name + ": " + expected + (defect ? ", INVALID for credit" : ", accepted") + ", outcome " + outcome + " preserved"
                        + (f == null ? " (no finding)" : f.status() == expected ? "" : " (got " + f.status() + ")"));
    }

    interface Tamper {
        void apply(Path child) throws IOException;
    }

    static void tamper(Path parent, String what, Tamper t, String expect) throws IOException {
        String run = "k11t" + Integer.toHexString(what.hashCode());
        EvidenceFixture.Built b = EvidenceFixture.build(parent, run, "L16", EvidenceFixture::clean, true, null);
        t.apply(b.child());
        FormalEvidenceVerifier.Report r = verify(b);
        String text = FormalEvidenceVerifier.render(r);
        check(!r.ok() && text.contains(expect) && r.verdict("12.1", "B").outcome().equals("FAIL"),
                "K-11a " + what + " is detected (" + expect + "), original outcomes still reported");
    }

    static FormalEvidenceVerifier.Report verify(EvidenceFixture.Built b) throws IOException {
        return FormalEvidenceVerifier.verify(b.log(), b.child(), null);
    }

    static void rewrite(Path f, UnaryOperator<String> op) throws IOException {
        Files.writeString(f, op.apply(Files.readString(f, StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
    }

    static List<String> replace(List<String> log, String a, String b) {
        return log.stream().map(l -> l.replace(a, b)).toList();
    }

    static List<String> duplicateFirst(List<String> log, String kind) {
        List<String> out = new ArrayList<>(log);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).startsWith(kind + " ")) {
                out.add(i + 1, out.get(i));
                break;
            }
        }
        return out;
    }

    static List<String> dropFirst(List<String> log, String kind) {
        List<String> out = new ArrayList<>(log);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).startsWith(kind + " ")) {
                out.remove(i);
                break;
            }
        }
        return out;
    }

    // K-12 partition identity and closure
    static void k12() throws IOException {
        check(Partition.parse(partition(), "full").valid(), "K-12 the full partition fixture is valid and dependency-complete");
        Path real = Files.exists(Path.of("formal/partition-full.txt")) ? Path.of("formal/partition-full.txt")
                : Path.of("gateb/formal/partition-full.txt"); // build.sh runs from gateb/
        Partition.Result p = Files.exists(real) ? Partition.parse(Files.readAllBytes(real), "full") : null;
        check(p != null && p.valid() && p.limits().size() == 2 && !p.items().contains("GAS-P4-007")
                        && p.items().equals(List.of("V-H", "V-R", "P1", "P2", "F-T", "F-O", "Proof 1", "Proof 2", "12.1", "F-R", "P3")),
                "K-12 gateb/formal/partition-full.txt is valid, closed, excludes GAS-P4-007 and records the two PREP-007 limits");
        String t = new String(partition(), StandardCharsets.UTF_8);
        Map<String, String> bad = new java.util.LinkedHashMap<>();
        bad.put("case filter", t.replace("item=Proof 1\n", "item=Proof 1:(b)\n"));
        bad.put("non-plan item GAS-P4-007", t.replace("item=P3\n", "item=P3\nitem=GAS-P4-007\n"));
        bad.put("Proof 1 without V-R", t.replace("item=V-R\n", ""));
        bad.put("Proof 1 without P2 (fence cases)", t.replace("item=P2\n", ""));
        bad.put("Proof 1 without V-H (binding cases)", t.replace("item=V-H\n", ""));
        bad.put("duplicate item", t.replace("item=P3\n", "item=P3\nitem=P3\n"));
        bad.put("unknown item", t.replace("item=P3\n", "item=P9\n"));
        bad.put("limit before items", t.replace("item=V-H\n", "limit=x\nitem=V-H\n"));
        bad.put("CRLF", t.replace("\n", "\r\n"));
        for (Map.Entry<String, String> e : bad.entrySet()) {
            check(!Partition.parse(e.getValue().getBytes(StandardCharsets.UTF_8), "full").valid(), "K-12 partition refuses: " + e.getKey());
        }
        check(!Partition.parse(partition(), "other").valid(), "K-12 a partition whose name differs from its file refuses");
        check(Partition.parse("GAS-GATEB-PARTITION v1\nname=p\nitem=P1\nitem=12.1\n".getBytes(StandardCharsets.UTF_8), "p").valid()
                && !Partition.parse("GAS-GATEB-PARTITION v1\nname=p\nitem=12.1\n".getBytes(StandardCharsets.UTF_8), "p").valid(),
                "K-12 item-graph closure: 12.1 requires P1 in the same execution");
    }

    // K-13 same-execution, same-cell case-level eligibility (D4-49E) and V-H wording
    static void k13() {
        Map<String, Eligibility.ItemResult> all = new HashMap<>();
        all.put("V-H", new Eligibility.ItemResult("V-H", "L16", Eligibility.Status.NOT_RUN, List.of("5=NOT_RUN", "6=NOT_RUN"),
                List.of("1", "3", "4")));
        all.put("V-R", new Eligibility.ItemResult("V-R", "L16", Eligibility.Status.PASS, List.of(), List.of()));
        all.put("P2", new Eligibility.ItemResult("P2", "L16", Eligibility.Status.PASS, List.of(), List.of()));
        Eligibility.CaseGate g = Eligibility.proof1Cases("L16", all);
        check(g.anyEligible() && g.blocked().isEmpty(), "K-13 Linux: V-H (1),(3),(4) PASS (2 exempt), V-R and P2 PASS: every case eligible");
        check(Eligibility.vhReport("L16", all).equals("V-H (1)–(4): PASS; V-H: NOT PASSED — (5), (6) NOT RUN"),
                "K-13 V-H report wording is exact and never a full V-H PASS");
        Map<String, Eligibility.ItemResult> w = new HashMap<>(all);
        w.replaceAll((k, v) -> new Eligibility.ItemResult(v.item(), "W16", v.status(), v.openCases(), v.passed()));
        Eligibility.CaseGate wg = Eligibility.proof1Cases("W16", w);
        check(wg.anyEligible() && wg.blocked().keySet().containsAll(Eligibility.BINDING_CASES)
                && wg.blocked().size() == Eligibility.BINDING_CASES.size(), "K-13 Windows without V-H 2: exactly the binding cases blocked");
        Map<String, Eligibility.ItemResult> noP2 = new HashMap<>(all);
        noP2.put("P2", new Eligibility.ItemResult("P2", "L16", Eligibility.Status.FAIL, List.of("x=FAIL"), List.of()));
        Eligibility.CaseGate pg = Eligibility.proof1Cases("L16", noP2);
        check(pg.anyEligible() && pg.blocked().keySet().equals(Eligibility.FENCE_CASES), "K-13 P2 not PASS: exactly the fence cases blocked");
        Map<String, Eligibility.ItemResult> otherCell = new HashMap<>(all);
        otherCell.put("V-R", new Eligibility.ItemResult("V-R", "L18", Eligibility.Status.PASS, List.of(), List.of()));
        check(!Eligibility.proof1Cases("L16", otherCell).anyEligible(), "K-13 V-R of another cell does not count: no case eligible");
        Map<String, Eligibility.ItemResult> none = new HashMap<>();
        check(!Eligibility.proof1Cases("L16", none).anyEligible(), "K-13 no prerequisite in this execution: no case eligible");
        check(Eligibility.FENCE_CASES.stream().allMatch(c -> Matrix.isPlanCase("Proof 1", c))
                && Eligibility.BINDING_CASES.stream().allMatch(c -> Matrix.isPlanCase("Proof 1", c)),
                "K-13 binding and fence crosswalks name plan cases only");
    }

    // K-14 deferred persistent (Track P) cases refused or recorded NOT RUN
    static void k14() {
        check(Matrix.cases("V-H").stream().filter(c -> c.id().equals("5") || c.id().equals("6"))
                .allMatch(c -> c.state() == Matrix.State.OWNER_VM), "K-14 V-H (5) and (6) are owner-VM (Track P): never run on hosted cells");
        check(Eligibility.STABILITY_DEPENDENT.isEmpty(), "K-14 no hosted Proof 1 case depends on identifier stability (STABILITY_DEPENDENT empty)");
        Map<String, Eligibility.ItemResult> all = new HashMap<>();
        all.put("V-H", new Eligibility.ItemResult("V-H", "L16", Eligibility.Status.NOT_RUN, List.of(), List.of("1", "3", "4")));
        all.put("V-R", new Eligibility.ItemResult("V-R", "L16", Eligibility.Status.PASS, List.of(), List.of()));
        all.put("P2", new Eligibility.ItemResult("P2", "L16", Eligibility.Status.PASS, List.of(), List.of()));
        Eligibility.CaseGate g = Eligibility.proof1Cases("L16", all, java.util.Set.of("(f)"), Matrix.items());
        check(g.blocked().containsKey("(f)") && g.blocked().get("(f)").contains("Track P"),
                "K-14 a stability-dependent case, were one designated, is blocked NOT RUN as Track P");
    }

    static String git(Path repo, String... args) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of("git", "-C", repo.toString(), "-c", "user.name=gateb-fixture", "-c",
                "user.email=fixture@invalid", "-c", "core.autocrlf=false", "-c", "commit.gpgsign=false"));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            throw new IOException("git " + String.join(" ", args) + " failed: " + out);
        }
        return out;
    }

    static void deleteTree(Path p) throws IOException {
        if (p == null || !Files.exists(p)) {
            return;
        }
        try (var s = Files.walk(p)) {
            for (Path x : s.sorted(java.util.Comparator.reverseOrder()).toList()) {
                x.toFile().setWritable(true);
                Files.deleteIfExists(x);
            }
        }
    }
}
