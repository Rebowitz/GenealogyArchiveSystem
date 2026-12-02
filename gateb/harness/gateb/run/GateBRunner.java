package gateb.run;

import java.nio.file.Path;

/**
 * TEST-ONLY Gate B <b>proof</b> entry point (plan §7 execution order; D4-37). <b>Refuses unless AU-9 is recorded</b>
 * ({@link RunMode#proof}), except for {@code --readiness}, which prints the case matrix and runs nothing.
 * <p>
 * Every case of the plan matrix ({@link Matrix}) is either run by its runner or recorded NOT RUN with the reason. While
 * any case is not implemented, the entry point exits with status 5, so a proof job can never appear complete. Items
 * deferred by D4-37 AU-7 are NOT RUN by authorization. A D4-38 shakedown never comes through here; it uses
 * {@link ShakedownRunner}, whose guard cannot satisfy this one.
 */
public final class GateBRunner {

    private GateBRunner() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--readiness".equals(args[0])) {
            System.out.print(Matrix.table());
            System.out.println(Matrix.completeExceptVmAndDeferred()
                    ? "All cases implemented, except VM-only and AU-7-deferred ones."
                    : "Some cases are NOT IMPLEMENTED: a proof run would exit 5.");
            return;
        }
        Path repo = Path.of("").toAbsolutePath();
        RunMode mode = RunMode.proof(repo); // exits 3 unless AU-9 is recorded
        String cell = args[0];
        boolean missing = Dispatcher.dispatch(mode, cell, repo, null);
        if (missing) {
            System.out.println("Gate B proof runners are incomplete: this run cannot complete Gate B.");
            System.exit(5);
        }
    }
}
