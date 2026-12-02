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

    /** What a runner gets: the mode, the cell, the repository root, and the case log of its run directory. */
    record Context(RunMode mode, String cell, Path repositoryRoot, RunMode.Cases cases) {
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
        try {
            step.run();
        } catch (Exception | Error e) {
            java.util.Set<String> recorded = new java.util.HashSet<>();
            ctx.cases().results().forEach(r -> recorded.add(String.valueOf(r.get("case"))));
            for (String id : caseIds) {
                if (!recorded.contains(id)) {
                    ctx.cases().record(item, id, RunMode.Outcome.INVALID, "harness defect: case aborted: " + Dispatcher.describe(e));
                }
            }
        }
    }
}
