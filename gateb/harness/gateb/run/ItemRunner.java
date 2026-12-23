package gateb.run;

import java.nio.file.Path;

/**
 * TEST-ONLY. One Gate B plan item's runner. {@link #run} executes the item's <b>implemented</b> cases on the cell and
 * records every one of them through {@link RunMode.Cases} (formal outcome under AU-9, observation under a D4-38
 * shakedown). Cases the runner does not implement are listed by {@link Matrix} and reported NOT RUN by the dispatcher.
 * A runner never decides its own authority: the dispatcher obtained {@link RunMode} through the guard first.
 */
public interface ItemRunner {

    /** Plan item ID as in {@link Matrix}. */
    String item();

    void run(Context context) throws Exception;

    /**
     * What a runner gets: the mode, the cell, the repository root, the case log of its run directory, and the cases that
     * formal case-level eligibility does not allow to execute on this cell, with their reasons (D4-49E; Plan §7).
     */
    record Context(RunMode mode, String cell, Path repositoryRoot, RunMode.Cases cases, java.util.Map<String, String> blocked) {
        public Context(RunMode mode, String cell, Path repositoryRoot, RunMode.Cases cases) {
            this(mode, cell, repositoryRoot, cases, java.util.Map.of());
        }
    }

    /** One case (or group of cases) of a runner. */
    interface Step {
        void run() throws Exception;
    }

    /**
     * Runs one step; if it throws, every listed case it had not recorded is recorded INVALID (harness defect) with the
     * exception, and the runner continues with its next step. Never turns an exception into PASS or FAIL.
     */
    static void guarded(Context ctx, String item, java.util.List<String> caseIds, Step step) throws java.io.IOException {
        java.util.Map<String, java.util.List<String>> f = CaseFilter.requested;
        if (f != null && ctx.mode().kind() == RunMode.Kind.PROOF) {
            // D4-41 CP-05: caller-injected shakedown filtering can never alter formal execution requirements.
            throw new IllegalStateException("a shakedown case filter is present in a formal proof run; refused");
        }
        if (f != null && f.containsKey(item) && caseIds.stream().noneMatch(id -> f.get(item).stream().anyMatch(id::startsWith))) {
            for (String id : caseIds) {
                ctx.cases().record(item, id, RunMode.Outcome.NOT_RUN, "not in the targeted shakedown schedule (cases= "
                        + f.get(item) + "); not executed, no observation");
            }
            return;
        }
        // D4-49E case-level formal eligibility: a blocked case never executes; it is recorded NOT RUN with its reason. A
        // step that also covers an eligible case does not run either (the eligible case is recorded NOT RUN, attributed).
        java.util.List<String> blockedHere = caseIds.stream().filter(ctx.blocked()::containsKey).toList();
        if (!blockedHere.isEmpty()) {
            for (String id : caseIds) {
                ctx.cases().record(item, id, RunMode.Outcome.NOT_RUN, ctx.blocked().containsKey(id) ? ctx.blocked().get(id)
                        : "not executed: its execution step also covers blocked case(s) " + blockedHere);
            }
            return;
        }
        try {
            step.run();
        } catch (gateb.harness.PrivilegedUse.NotVerified nv) {
            throw nv; // HI-03: the dispatcher records the dependents NOT RUN (never a harness-defect INVALID)
        } catch (Exception | Error e) {
            java.util.Set<String> recorded = new java.util.HashSet<>();
            ctx.cases().results().forEach(r -> recorded.add(String.valueOf(r.get("case"))));
            for (String id : caseIds) {
                if (!recorded.contains(id)) {
                    ctx.cases().recordAborted(item, id, "harness defect: case aborted: " + Dispatcher.describe(e));
                }
            }
        }
    }

    /**
     * D4-40 FP-11: a SHAKEDOWN-ONLY targeted schedule ({@code cases=<item>:<case-prefix>;...} in the request record).
     * Items without an entry run in full; listed items run only the cases whose identifier starts with a listed prefix,
     * and every other case of them is recorded NOT_RUN with this reason (never silently omitted). Formal proof runs never
     * set it.
     */
    final class CaseFilter {
        static volatile java.util.Map<String, java.util.List<String>> requested;

        private CaseFilter() {
        }
    }
}
