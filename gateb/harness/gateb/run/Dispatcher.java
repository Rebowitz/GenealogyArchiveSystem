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
        return run(mode, cell, repositoryRoot, scope).missing();
    }

    /** What a formal dispatch produced, for the completion record (Assignment 40 §3.5). */
    public record Summary(boolean missing, List<String> items, int scheduledCases, int recordedCases, List<String> reconciliationFailed,
                          Map<String, String> vhReport) {
    }

    /** Formal execution of the partition's items, in plan order, under the run child of {@code mode}. */
    public static Summary dispatchFormal(RunMode mode, String cell, Path repositoryRoot, List<String> items) throws Exception {
        if (!mode.bound()) {
            throw new IllegalStateException("dispatchFormal needs a formal run");
        }
        return run(mode, cell, repositoryRoot, Set.copyOf(items));
    }

    /** D4-49C / Part C.2: the only Prerequisite 8 check of hosted formal execution, on each hosted Windows cell. */
    public static final String PREREQ8_ITEM = "Prerequisite 8";
    public static final String PREREQ8_CASE = "protected application executable directory (privileged use)";

    private static Summary run(RunMode mode, String cell, Path repositoryRoot, Set<String> scope) throws Exception {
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
        if (mode.kind() == RunMode.Kind.PROOF && gateb.harness.ProcessOracle.windows()) {
            stageBlocked = prerequisite8(mode, cell, runId, failedRecon);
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
                if (runner != null && anyImplemented) {
                    try {
                        runner.run(new ItemRunner.Context(mode, cell, repositoryRoot, cases, blocked));
                    } catch (Exception | Error e) {
                        aborted = describe(e);
                        ev.event("runner-aborted", Map.of("item", item.getKey(), "error", aborted));
                        e.printStackTrace();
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
     * Prerequisite 8 (hosted part only, D4-49C; Part C.2): an application executable directory created in the accepted
     * installer's protected shape by privileged (administrative) use is verified natively: owned by Administrators,
     * inheritance removed, and not writable by any service principal or Users. Recorded on each hosted Windows cell; when
     * it is not verified, every formal stage on the cell is recorded NOT RUN with the reason. Returns that reason or null.
     */
    static String prerequisite8(RunMode mode, String cell, String runId, List<String> failedRecon) throws Exception {
        Path dir = mode.runDir(PREREQ8_ITEM, cell, runId);
        Files.createDirectory(dir);
        String blockedReason;
        RunMode.Cases closed;
        try (EvidenceWriter ev = new EvidenceWriter(dir); RunMode.Cases cases = mode.new Cases(dir, ev, PREREQ8_ITEM)) {
            closed = cases;
            ev.event("environment", environment(cell));
            gateb.harness.HostSetup host = new gateb.harness.HostSetup();
            Outcome o;
            String basis;
            try {
                Path exe = host.windowsDirectory("appexe", "RX", "RX");
                Path placed = Files.writeString(exe.resolve("gateb-prereq8.marker"), "placed by privileged use\n");
                String owner = gateb.harness.Launcher.runChecked(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                        "(Get-Acl -LiteralPath '" + exe.toString().replace("'", "''") + "').Owner")).strip();
                String acl = host.describePermissions(exe);
                java.util.Optional<String> defect = host.permissionDefect(exe);
                boolean inherited = acl.lines().anyMatch(l -> l.contains("(I)"));
                boolean adminOwned = owner.equalsIgnoreCase("BUILTIN\\Administrators");
                ev.event("Prerequisite 8 observation", Map.of("directory", exe.toString(), "owner", owner, "acl", acl,
                        "permissionDefect", defect.orElse("none"), "inheritedEntries", inherited, "privilegedWrite", Files.exists(placed)));
                List<String> fails = new ArrayList<>();
                if (!adminOwned) {
                    fails.add("owner " + owner + " is not BUILTIN\\Administrators");
                }
                if (inherited) {
                    fails.add("inherited entries present (inheritance not removed)");
                }
                defect.ifPresent(fails::add);
                o = fails.isEmpty() ? Outcome.PASS : Outcome.FAIL;
                basis = fails.isEmpty() ? "protected application executable directory verified through privileged use: owner " + owner
                        + ", inheritance removed, no service principal or Users write" : "NOT VERIFIED: " + fails;
            } catch (Exception e) {
                o = Outcome.INVALID;
                basis = "Prerequisite 8 check could not be completed: " + describe(e);
            } finally {
                host.cleanup();
            }
            cases.record(PREREQ8_ITEM, PREREQ8_CASE, o, basis);
            blockedReason = o == Outcome.PASS ? null : "Prerequisite 8 (protected Windows application executable directory through "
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
