package gateb.run;

import gateb.evidence.EvidenceWriter;
import gateb.fr.FrEvaluator;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * TEST-ONLY dispatcher shared by the AU-9 entry point ({@link GateBRunner}) and the D4-38 shakedown entry point
 * ({@link ShakedownRunner}). It never obtains authority itself: it receives a {@link RunMode} that a guard produced.
 * <p>
 * For each plan item in scope it opens a run directory under the mode's evidence root, records the environment, runs
 * the item's implemented cases, and records every other case of the item as NOT RUN with its reason
 * ({@link Matrix}). A runner that aborts leaves each of its implemented cases that it had not recorded as INVALID
 * (harness defect), never silently missing. Every run directory gets the mode's summary and a SHA-256 manifest.
 */
public final class Dispatcher {

    private Dispatcher() {
    }

    static Map<String, ItemRunner> runners() {
        Map<String, ItemRunner> r = new LinkedHashMap<>();
        for (ItemRunner ir : List.of(new VhRunner(), new VrRunner(), new FtRunner(), new P1Runner(), new P2Runner(), new FoRunner(), new Proof1Runner(), new Proof2Runner(), new S121Runner(), new FrItem(), new JobLeaseRunner())) {
            r.put(ir.item(), ir);
        }
        return r;
    }

    /** @return true when some case in scope is not implemented (the AU-9 entry point then exits 5) */
    public static boolean dispatch(RunMode mode, String cell, Path repositoryRoot, Set<String> scope) throws Exception {
        String runId = (mode.kind() == RunMode.Kind.SHAKEDOWN ? "shakedown-" : "proof-") + cell + "-" + System.currentTimeMillis();
        Map<String, ItemRunner> runners = runners();
        boolean missing = false;
        Map<String, String> status = new LinkedHashMap<>();
        for (var item : Matrix.items().entrySet()) {
            if (scope != null && !scope.contains(item.getKey())) {
                continue;
            }
            Path dir = mode.runDir(item.getKey(), cell, runId);
            Files.createDirectories(dir);
            try (EvidenceWriter ev = new EvidenceWriter(dir); RunMode.Cases cases = mode.new Cases(dir, ev)) {
                ev.event("environment", environment(cell));
                ItemRunner runner = runners.get(item.getKey());
                boolean anyImplemented = item.getValue().stream().anyMatch(c -> c.state() == Matrix.State.IMPLEMENTED);
                String aborted = null;
                // D4-40 FP-11 / plan §7 dependency stops: a failed prerequisite stops every dependent case on this cell.
                List<String> failedPrereq = new ArrayList<>();
                List<String> prereqNotes = new ArrayList<>();
                for (String pre : PREREQUISITES.getOrDefault(item.getKey(), List.of())) {
                    String st = status.getOrDefault(pre, "NOT EVALUATED in this run (out of scope of the targeted schedule)");
                    if (st.startsWith("FAILED")) {
                        failedPrereq.add(pre + " " + st);
                    } else {
                        prereqNotes.add(pre + ": " + st);
                    }
                }
                if (!PREREQUISITES.getOrDefault(item.getKey(), List.of()).isEmpty()) {
                    ev.event("prerequisites", Map.of("failed", failedPrereq, "others", prereqNotes));
                }
                if (!failedPrereq.isEmpty()) {
                    for (Matrix.Case c : item.getValue()) {
                        if (c.state() == Matrix.State.IMPLEMENTED) {
                            cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, "failed prerequisite on this cell (plan §7 dependency stop): "
                                    + failedPrereq);
                        }
                    }
                    anyImplemented = false;
                } else if (!PREREQUISITES.getOrDefault(item.getKey(), List.of()).isEmpty()) {
                    cases.record(item.getKey(), "prerequisites", prereqNotes.stream().allMatch(x -> x.endsWith(": PASS")) ? Outcome.PASS
                            : Outcome.INCONCLUSIVE, "prerequisite status on this cell (not a plan case): " + prereqNotes);
                }
                if (runner != null && anyImplemented) {
                    try {
                        runner.run(new ItemRunner.Context(mode, cell, repositoryRoot, cases));
                    } catch (Exception | Error e) {
                        aborted = describe(e);
                        ev.event("runner-aborted", Map.of("item", item.getKey(), "error", aborted));
                        e.printStackTrace();
                    }
                }
                Set<String> recorded = new HashSet<>();
                cases.results().forEach(r -> recorded.add(String.valueOf(r.get("case"))));
                for (Matrix.Case c : item.getValue()) {
                    switch (c.state()) {
                        case IMPLEMENTED -> {
                            if (!recorded.contains(c.id()) && !recorded.contains("*")) {
                                cases.record(item.getKey(), c.id(), Outcome.INVALID,
                                        "harness defect: the runner ended without recording this case"
                                                + (aborted == null ? "" : " (runner aborted: " + aborted + ")"));
                            }
                        }
                        case NOT_IMPLEMENTED -> {
                            cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, "runner not implemented");
                            missing = true;
                        }
                        case OWNER_VM -> cases.record(item.getKey(), c.id(), Outcome.NOT_RUN,
                                "runs only in the owner-hosted V-H VMs (installation not yet authorized)");
                        case DEFERRED_AU7 -> cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, "D4-37 AU-7 (NFS deferred)");
                    }
                }
                status.put(item.getKey(), itemStatus(cases.results()));
            }
        }
        return missing;
    }

    /** Plan §7: Proof 1 after P2, V-R and V-H; Proof 2 and F-O after P1, V-R and F-T; §12.1 and F-R after P1. */
    static final Map<String, List<String>> PREREQUISITES = Map.of(
            "Proof 1", List.of("P2", "V-R", "V-H"),
            "Proof 2", List.of("P1", "V-R", "F-T"),
            "F-O", List.of("P1", "V-R", "F-T"),
            "12.1", List.of("P1"),
            "F-R", List.of("P1"));

    /** FAILED (a FAIL or INVALID case, diagnostics excluded), NOT FULLY ESTABLISHED (INCONCLUSIVE/NOT_RUN) or PASS. */
    static String itemStatus(List<Map<String, Object>> results) {
        List<String> failed = new ArrayList<>();
        List<String> open = new ArrayList<>();
        for (Map<String, Object> r : results) {
            String id = String.valueOf(r.get("case"));
            String o = String.valueOf(r.get("result")).replace('-', '_');
            if (id.contains("(diagnostic)") || id.equals("prerequisites")) {
                continue;
            }
            if (o.contains("FAIL") || o.contains("INVALID")) {
                failed.add(id + "=" + o);
            } else if (o.contains("INCONCLUSIVE") || o.contains("NOT_RUN")) {
                if (!o.contains("NOT_RUN") || !String.valueOf(r.get("basis")).contains("AU-7") && !String.valueOf(r.get("basis")).contains("owner-hosted")) {
                    open.add(id + "=" + o);
                }
            }
        }
        return !failed.isEmpty() ? "FAILED " + failed : !open.isEmpty() ? "NOT FULLY ESTABLISHED " + open : "PASS";
    }

    /** The exception and the harness frames where it arose (for the record; no secret is ever in a message here). */
    static String describe(Throwable e) {
        StringBuilder b = new StringBuilder(String.valueOf(e));
        int n = 0;
        for (StackTraceElement f : e.getStackTrace()) {
            if (f.getClassName().startsWith("gateb.") && n++ < 4) {
                b.append(" at ").append(f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1)).append('.')
                        .append(f.getMethodName()).append(':').append(f.getLineNumber());
            }
        }
        if (e.getCause() != null) {
            b.append(" caused by ").append(e.getCause());
        }
        return b.toString();
    }

    static Map<String, Object> environment(String cell) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cell", cell);
        m.put("commit", System.getenv().getOrDefault("GITHUB_SHA", "local (see git rev-parse HEAD)"));
        m.put("runId", System.getenv().getOrDefault("GITHUB_RUN_ID", "local"));
        m.put("os", System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        m.put("java", System.getProperty("java.vendor") + " " + System.getProperty("java.runtime.version"));
        m.put("jvmPid", ProcessHandle.current().pid());
        m.put("runnerImage", System.getenv().getOrDefault("ImageOS", "") + " " + System.getenv().getOrDefault("ImageVersion", ""));
        return m;
    }

    /** F-R acceptance as an item runner (its own evidence lives in a subdirectory of the item's run directory). */
    static final class FrItem implements ItemRunner {
        @Override
        public String item() {
            return "F-R";
        }

        @Override
        public void run(Context ctx) throws Exception {
            Path sub = ctx.cases().runDir().resolve("fr-acceptance");
            FrEvaluator.Verdict v = FrRunner.run(sub, ctx.repositoryRoot(), "fr-" + ctx.cell(), 100, 60, 60, 4, true);
            ctx.cases().record(item(), "acceptance", Outcome.valueOf(v.outcome().name()), v.summary()
                    + (v.invalidReasons().isEmpty() ? "" : "; invalid: " + v.invalidReasons()));
        }
    }
}
