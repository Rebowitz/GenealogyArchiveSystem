package gateb.run;

import gateb.evidence.LogLines;
import gateb.guard.Git;
import gateb.guard.ReleaseVerdict;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TEST-ONLY Gate B <b>proof</b> entry point (plan §7 execution order; D4-49; D4-46 Assignments 40, 42 and 44), and the
 * <b>only</b> formal entry. {@code --readiness} prints the case matrix and runs nothing. Otherwise it refuses (exit 3)
 * unless it consumes this job's one-use release verdict ({@link RunMode#proof}).
 * <p>
 * A released execution reads its partition from the git blob named by the approved scope (digest re-checked), creates
 * its run child {@code test-evidence/gate-b/<run_id>-<attempt>-<cell>/} exclusively, binds every evidence writer in it
 * to this job's log, writes {@code run.json} exclusively, executes the partition's items in plan order with case-level
 * eligibility, and ends with {@code COMPLETION.json}, the run-level manifest and one {@code GATEB-COMPLETE} line.
 * Exit 0: complete and reconciled; 5: some case in scope is not implemented; 6: a reconciliation discrepancy (affected
 * cases are INVALID for credit; nothing is deleted or rewritten). A D4-38 shakedown never comes through here.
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
        if (args.length != 1) {
            System.err.println("GATE-B GUARD: REFUSED. usage: GateBRunner <cell> | --readiness");
            System.exit(3);
        }
        Path repo = Path.of("").toAbsolutePath();
        String cell = args[0];
        RunMode mode = RunMode.proof(repo, cell); // exits 3 unless this job's one-use verdict is consumed
        System.exit(execute(mode, repo, cell));
    }

    static int execute(RunMode mode, Path repo, String cell) throws Exception {
        ReleaseVerdict.Binding b = mode.release();
        byte[] partBytes = Git.blob(repo, b.release(), b.scope().partition());
        if (partBytes == null || !LogLines.hex(LogLines.sha256(partBytes)).equals(b.scope().partitionSha256())) {
            System.err.println("GATE-B GUARD: REFUSED. partition blob " + b.scope().partition() + " at " + b.release()
                    + " is missing or differs from the approved partition-sha256");
            return 3;
        }
        Partition.Result part = Partition.parse(partBytes, b.scope().partitionName());
        if (!part.valid()) {
            System.err.println("GATE-B GUARD: REFUSED. partition invalid: " + part.reason());
            return 3;
        }
        Path child = mode.runChild();
        Map<String, Object> run = new LinkedHashMap<>();
        run.put("format", "GAS-GATEB-RUN v1");
        run.put("run", b.run());
        run.put("attempt", b.attempt());
        run.put("cell", cell);
        run.put("label", b.scope().label());
        run.put("release", b.release());
        run.put("executable", b.executable());
        run.put("scopeSha256", b.scopeSha256());
        run.put("partition", b.scope().partition());
        run.put("partitionName", part.name());
        run.put("partitionSha256", b.scope().partitionSha256());
        run.put("items", part.items());
        run.put("limits", part.limits());
        run.put("period", b.scope().period());
        run.put("preserve", b.scope().preserve());
        run.put("postgresMajor", String.valueOf(System.getenv("GATEB_POSTGRES_MAJOR")));
        run.put("runnerImage", System.getenv("ImageOS") + " " + System.getenv("ImageVersion"));
        run.put("runnerOs", System.getProperty("os.name") + " " + System.getProperty("os.version"));
        run.put("java", System.getProperty("java.runtime.version"));
        run.put("legacyArtifacts", String.valueOf(System.getenv("GATEB_LEGACY_DIR")));
        run.put("legacyPrerequisite", String.valueOf(System.getenv("GATEB_LEGACY_PREREQ")));
        FormalRun.begin(child, b.runTag(), cell, run, System.out);

        Dispatcher.Summary s = Dispatcher.dispatchFormal(mode, cell, repo, part.items());

        boolean reconOk = s.reconciliationFailed().isEmpty();
        int exit = !reconOk ? 6 : s.missing() ? 5 : 0;
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("format", "GAS-GATEB-COMPLETION v1");
        c.put("run", b.runTag());
        c.put("cell", cell);
        c.put("items", s.items());
        c.put("scheduledCases", s.scheduledCases());
        c.put("recordedCases", s.recordedCases());
        c.put("reconciliation", reconOk ? "OK" : "FAILED");
        c.put("reconciliationFailedItems", s.reconciliationFailed());
        c.put("notImplemented", s.missing());
        c.put("vhReport", s.vhReport());
        c.put("exit", exit);
        FormalRun.complete(child, b.runTag(), cell, b.scopeSha256(), c, reconOk, exit, System.out);
        if (exit == 5) {
            System.out.println("Gate B proof runners are incomplete: this run cannot complete Gate B.");
        } else if (exit == 6) {
            System.out.println("Reconciliation FAILED for " + s.reconciliationFailed() + ": affected cases are INVALID for credit.");
        }
        return exit;
    }
}
