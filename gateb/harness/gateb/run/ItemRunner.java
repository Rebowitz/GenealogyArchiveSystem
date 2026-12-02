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
}
