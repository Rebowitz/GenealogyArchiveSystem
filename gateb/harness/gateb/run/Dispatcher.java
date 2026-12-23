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

    /** @return true when some case in scope is not implemented (the shakedown entry point reports it) */
    public static boolean dispatch(RunMode mode, String cell, Path repositoryRoot, Set<String> scope) throws Exception {
        if (mode.bound()) {
            throw new IllegalStateException("formal and fixture runs use dispatchFormal");
        }
        return run(mode, cell, repositoryRoot, scope, null).missing();
    }

    /** What a formal dispatch produced, for the completion record (Assignment 40 §3.5). */
    public record Summary(boolean missing, List<String> items, int scheduledCases, int recordedCases, List<String> reconciliationFailed,
                          Map<String, String> vhReport) {
    }

    /**
     * Formal execution of the partition's items, in plan order, under the run child of {@code mode}. {@code inputsBlocked}:
     * the reason a bound input observed by the entry point (actual connected PostgreSQL major) does not hold, or null;
     * when set, every stage is recorded NOT RUN with it (D4-46 Assignment 46, HI-02).
     */
    public static Summary dispatchFormal(RunMode mode, String cell, Path repositoryRoot, List<String> items, String inputsBlocked)
            throws Exception {
        if (!mode.bound()) {
            throw new IllegalStateException("dispatchFormal needs a formal run");
        }
        return run(mode, cell, repositoryRoot, Set.copyOf(items), inputsBlocked);
    }

    /** D4-49C / Part C.2: the only Prerequisite 8 check of hosted formal execution, on each hosted Windows cell. */
    public static final String PREREQ8_ITEM = "Prerequisite 8";
    public static final String PREREQ8_CASE = "protected application executable directory (privileged use)";

    private static Summary run(RunMode mode, String cell, Path repositoryRoot, Set<String> scope, String inputsBlocked) throws Exception {
        boolean privileged = mode.kind() == RunMode.Kind.PROOF && gateb.harness.ProcessOracle.windows();
        gateb.harness.PrivilegedUse.required = privileged;
        try {
            return runItems(mode, cell, repositoryRoot, scope, inputsBlocked, privileged);
        } finally {
            gateb.harness.PrivilegedUse.required = false;
            gateb.harness.PrivilegedUse.sink = null;
        }
    }

    private static Summary runItems(RunMode mode, String cell, Path repositoryRoot, Set<String> scope, String inputsBlocked,
                                    boolean privileged) throws Exception {
        String runId = mode.bound() ? mode.runTag()
                : (mode.kind() == RunMode.Kind.SHAKEDOWN ? "shakedown-" : "proof-") + cell + "-" + System.currentTimeMillis();
        Map<String, ItemRunner> runners = runners();
        boolean missing = false;
        int scheduled = 0;
        int recorded = 0;
        List<String> ran = new ArrayList<>();
        List<String> failedRecon = new ArrayList<>();
        Map<String, Eligibility.ItemResult> status = new LinkedHashMap<>();
        String stageBlocked = null;
        if (privileged) {
            stageBlocked = prerequisite8(mode, cell, runId, failedRecon);
        }
        if (inputsBlocked != null) {
            stageBlocked = inputsBlocked;
        }
        for (var item : Matrix.items().entrySet()) {
            if (scope != null && !scope.contains(item.getKey())) {
                continue;
            }
            ran.add(item.getKey());
            Path dir = mode.runDir(item.getKey(), cell, runId);
            if (mode.bound()) {
                Files.createDirectory(dir); // exclusive: a pre-existing item directory refuses (Assignment 40 §3.1)
            } else {
                Files.createDirectories(dir);
            }
            RunMode.Cases closedCases;
            try (EvidenceWriter ev = new EvidenceWriter(dir); RunMode.Cases cases = mode.new Cases(dir, ev, item.getKey())) {
                closedCases = cases;
                ev.event("environment", environment(cell));
                ItemRunner runner = runners.get(item.getKey());
                boolean anyImplemented = item.getValue().stream().anyMatch(c -> c.state() == Matrix.State.IMPLEMENTED);
                String aborted = null;
                Map<String, String> blocked = Map.of();
                if (stageBlocked != null) {
                    for (Matrix.Case c : item.getValue()) {
                        if (c.state() == Matrix.State.IMPLEMENTED) {
                            cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, stageBlocked);
                        }
                    }
                    anyImplemented = false;
                } else if (mode.bound() && item.getKey().equals("Proof 1")) {
                    // D4-49E / Part C.7 / Plan §7: case-level eligibility; V-H (1)-(4) only for binding cases, P2 only for
                    // fence cases, V-R for every case; never a full V-H PASS.
                    Eligibility.CaseGate g = Eligibility.proof1Cases(cell, status);
                    ev.event("prerequisites", Map.of("execute", g.anyEligible(), "basis", g.basis(), "blocked", g.blocked()));
                    if (!g.anyEligible()) {
                        for (Matrix.Case c : item.getValue()) {
                            if (c.state() == Matrix.State.IMPLEMENTED) {
                                cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, g.blocked().getOrDefault(c.id(), g.basis()));
                            }
                        }
                        anyImplemented = false;
                    } else {
                        cases.record(item.getKey(), "prerequisites", g.blocked().isEmpty() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                                "prerequisite status on this cell (not a plan case): " + g.basis());
                        blocked = g.blocked();
                    }
                } else if (!Eligibility.PREREQUISITES.getOrDefault(item.getKey(), List.of()).isEmpty()) {
                    // D4-41 CP-05 (GAS-P4-010): prerequisite eligibility per item and cell (Eligibility). Formal: every
                    // applicable prerequisite must be an established PASS on this cell. Diagnostic: FAIL/INVALID stops, other
                    // states continue under the labelled preparation rule with no readiness inference.
                    Eligibility.Decision d = Eligibility.decide(mode.kind() == RunMode.Kind.SHAKEDOWN ? RunMode.Kind.SHAKEDOWN
                            : RunMode.Kind.PROOF, item.getKey(), cell, status);
                    ev.event("prerequisites", Map.of("execute", d.execute(), "basis", d.basis(), "notEstablished", d.notEstablished()));
                    if (!d.execute()) {
                        for (Matrix.Case c : item.getValue()) {
                            if (c.state() == Matrix.State.IMPLEMENTED) {
                                cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, d.basis());
                            }
                        }
                        anyImplemented = false;
                    } else {
                        cases.record(item.getKey(), "prerequisites", d.readinessInference() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                                "prerequisite status on this cell (not a plan case): " + d.basis());
                    }
                }
                String privilegedRefusal = null;
                if (runner != null && anyImplemented) {
                    if (privileged) {
                        gateb.harness.PrivilegedUse.sink = obs -> {
                            try {
                                ev.event(gateb.harness.PrivilegedUse.EVENT, obs);
                            } catch (java.io.IOException x) {
                                throw new java.io.UncheckedIOException(x);
                            }
                        };
                    }
                    try {
                        runner.run(new ItemRunner.Context(mode, cell, repositoryRoot, cases, blocked));
                    } catch (gateb.harness.PrivilegedUse.NotVerified nv) {
                        // HI-03: a refused point of privileged use. Nothing ran with privilege; the item's unrecorded cases and
                        // every later stage are recorded NOT RUN with the reason (Part A; Part C.2).
                        privilegedRefusal = nv.getMessage();
                        ev.event("Prerequisite 8 refused", Map.of("item", item.getKey(), "reason", privilegedRefusal));
                        stageBlocked = privilegedRefusal;
                    } catch (Exception | Error e) {
                        aborted = describe(e);
                        ev.event("runner-aborted", Map.of("item", item.getKey(), "error", aborted));
                        e.printStackTrace();
                    } finally {
                        gateb.harness.PrivilegedUse.sink = null;
                    }
                    if (gateb.harness.ProcessOracle.windows()) {
                        // D4-42 Decision 2 (GAS-P4-021): the item is the fixture; both ADR-0010 identities are retired and
                        // confirmed absent from the SCM before the next item, so no registration crosses fixtures.
                        List<String> problems = gateb.harness.Launcher.retireAll();
                        ev.event("service lifecycle (D4-42 Decision 2)", Map.of("item", item.getKey(),
                                "journal", gateb.harness.Launcher.serviceLifecycle(), "problems", problems));
                        if (!problems.isEmpty()) {
                            cases.record(item.getKey(), "service lifecycle", Outcome.INVALID,
                                    "ADR-0010 service identities not retired at the end of the item: " + problems);
                        }
                    }
                }
                Set<String> recordedIds = new HashSet<>();
                Map<String, Object> wildcard = null;
                for (Map<String, Object> r : cases.results()) {
                    recordedIds.add(String.valueOf(r.get("case")));
                    if ("*".equals(String.valueOf(r.get("case")))) {
                        wildcard = r;
                    }
                }
                for (Matrix.Case c : item.getValue()) {
                    switch (c.state()) {
                        case IMPLEMENTED -> {
                            if (!recordedIds.contains(c.id()) && wildcard != null) {
                                // D4-41 CP-05: an item-level result is mapped to an attributable per-case record.
                                String w = String.valueOf(wildcard.get("result")).replace("OBSERVED-", "").replace('-', '_');
                                Outcome o = w.contains("PASS") ? Outcome.INVALID : w.contains("NOT_RUN") ? Outcome.NOT_RUN : Outcome.INVALID;
                                String basis = "not individually executed: covered only by the item-level record '*' ("
                                        + wildcard.get("result") + ": " + wildcard.get("basis") + ")";
                                if (o == Outcome.INVALID) {
                                    cases.recordAborted(item.getKey(), c.id(), basis);
                                } else {
                                    cases.record(item.getKey(), c.id(), o, basis);
                                }
                            } else if (!recordedIds.contains(c.id()) && privilegedRefusal != null) {
                                cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, privilegedRefusal);
                            } else if (!recordedIds.contains(c.id())) {
                                cases.recordAborted(item.getKey(), c.id(), "harness defect: the runner ended without recording this case"
                                        + (aborted == null ? "" : " (runner aborted: " + aborted + ")"));
                            }
                        }
                        case NOT_IMPLEMENTED -> {
                            cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, "runner not implemented");
                            missing = true;
                        }
                        case OWNER_VM -> cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, c.item().equals("V-H")
                                ? "D4-49D / Part C.7: Track P (persistent owner-hosted V-H VMs); NOT RUN in hosted formal execution"
                                : "runs only in the owner-hosted V-H VMs (installation not yet authorized)");
                        case DEFERRED_AU7 -> cases.record(item.getKey(), c.id(), Outcome.NOT_RUN, "D4-37 AU-7 (NFS deferred)");
                    }
                }
                scheduled += item.getValue().size();
                recorded += cases.results().size();
                if (mode.bound() && item.getKey().equals("V-H")) {
                    List<Eligibility.CaseResult> vr = new ArrayList<>();
                    for (Map<String, Object> r : cases.results()) {
                        vr.add(new Eligibility.CaseResult(String.valueOf(r.get("case")), String.valueOf(r.get("result")), String.valueOf(r.get("basis"))));
                    }
                    Map<String, Eligibility.ItemResult> one = Map.of("V-H", Eligibility.status("V-H", cell, vr, Matrix.items()));
                    ev.event("V-H report (D4-49E)", Map.of("report", Eligibility.vhReport(cell, one)));
                }
            }
            List<Eligibility.CaseResult> cr = new ArrayList<>();
            for (Map<String, Object> r : closedCases.results()) {
                cr.add(new Eligibility.CaseResult(String.valueOf(r.get("case")), String.valueOf(r.get("result")),
                        String.valueOf(r.get("basis"))));
            }
            Eligibility.ItemResult st = Eligibility.status(item.getKey(), cell, cr, Matrix.items());
            if (mode.bound() && closedCases.reconciliationFailed()) {
                // A reconciliation discrepancy withholds credit from the item: dependents never treat it as established.
                failedRecon.add(item.getKey());
                st = new Eligibility.ItemResult(item.getKey(), cell, Eligibility.Status.INVALID,
                        List.of("reconciliation=FAILED " + closedCases.defects().keySet()), List.of());
            }
            status.put(item.getKey(), st);
        }
        Map<String, String> vh = new LinkedHashMap<>();
        if (status.containsKey("V-H")) {
            vh.put(cell, Eligibility.vhReport(cell, status));
        }
        return new Summary(missing, List.copyOf(ran), scheduled, recorded, List.copyOf(failedRecon), vh);
    }

    /**
     * Prerequisite 8 (hosted part only, D4-49C; Part C.2; D4-46 Assignment 46, HI-03), pre-stage on each hosted Windows
     * cell: the protected application root under which every application executable directory of the run is created
     * ({@link gateb.harness.PrivilegedUse#root}) is established in the installer's shape by privileged use and verified
     * natively, with its shared ancestors. Each later privileged use (a WinSW registration) is verified at its point of use
     * on the actual wrapper, configuration and class-path objects ({@link gateb.harness.PrivilegedUse#admit}). When this
     * pre-stage is not verified, every formal stage on the cell is recorded NOT RUN with the reason. Returns that reason
     * or null.
     */
    static String prerequisite8(RunMode mode, String cell, String runId, List<String> failedRecon) throws Exception {
        Path dir = mode.runDir(PREREQ8_ITEM, cell, runId);
        Files.createDirectory(dir);
        String blockedReason;
        RunMode.Cases closed;
        try (EvidenceWriter ev = new EvidenceWriter(dir); RunMode.Cases cases = mode.new Cases(dir, ev, PREREQ8_ITEM)) {
            closed = cases;
            ev.event("environment", environment(cell));
            Outcome o;
            String basis;
            try {
                gateb.harness.PrivilegedUse.Observation obs = gateb.harness.PrivilegedUse.prepareRoot();
                ev.event("Prerequisite 8 observation", obs.event());
                o = obs.verified() ? Outcome.PASS : Outcome.FAIL;
                basis = obs.verified() ? "protected application root " + gateb.harness.PrivilegedUse.root() + " verified natively with its "
                        + "shared ancestors (owner SYSTEM, Administrators or TrustedInstaller; no write right for any other principal); "
                        + "each privileged use is verified at its point of use on the actual objects"
                        : "NOT VERIFIED: " + obs.defects();
            } catch (Exception e) {
                o = Outcome.INVALID;
                basis = "Prerequisite 8 check could not be completed: " + describe(e);
            }
            cases.record(PREREQ8_ITEM, PREREQ8_CASE, o, basis);
            blockedReason = o == Outcome.PASS ? null : "Prerequisite 8 (protected Windows application executable directories through "
                    + "privileged use) not verified on " + cell + " (Part C.2): " + basis;
        }
        if (closed.reconciliationFailed()) {
            failedRecon.add(PREREQ8_ITEM);
            blockedReason = "Prerequisite 8 record failed reconciliation on " + cell;
        }
        return blockedReason;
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
            // Assignment 42 §2.3: the nested producer's sub-manifest is adopted when it returns (its events are chained).
            ctx.cases().adopt(item(), "acceptance", "fr-sub-manifest");
            ctx.cases().record(item(), "acceptance", Outcome.valueOf(v.outcome().name()), v.summary()
                    + (v.invalidReasons().isEmpty() ? "" : "; invalid: " + v.invalidReasons()));
        }
    }
}
