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

    /** {@code server_version_num} of the scratch cluster the harness actually connects to, or {@code unavailable: <reason>}. */
    static String connectedServerVersion() {
        try (java.sql.Connection c = java.sql.DriverManager.getConnection(System.getenv("GAS_TEST_DB_URL"), System.getenv("GAS_TEST_DB_USER"),
                System.getenv("GAS_TEST_DB_PASSWORD")); java.sql.Statement st = c.createStatement();
             java.sql.ResultSet rs = st.executeQuery("SHOW server_version_num")) {
            return rs.next() ? rs.getString(1).strip() : "unavailable: no result";
        } catch (Exception e) {
            return "unavailable: " + e.getClass().getSimpleName();
        }
    }

    static String majorOf(String serverVersionNum) {
        try {
            return String.valueOf(Integer.parseInt(serverVersionNum) / 10000);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** AU-6 legacy artifacts, re-hashed in-process against {@code gateb/legacy/AU-6-approved-digests.txt}. */
    static Map<String, Object> au6(Path repo) {
        Map<String, Object> m = new LinkedHashMap<>();
        String transfer = System.getenv("GATEB_LEGACY_PREREQ");
        String dir = System.getenv("GATEB_LEGACY_DIR");
        if (transfer != null && !transfer.isBlank()) {
            m.put("status", "FAILED");
            m.put("reason", "after transfer: " + transfer);
            return m;
        }
        if (dir == null) {
            m.put("status", "ABSENT");
            m.put("reason", "AU-6 legacy artifacts not provided (GATEB_LEGACY_DIR)");
            return m;
        }
        try {
            Map<String, gateb.legacy.ApprovedExecutables.Approved> approved = gateb.legacy.ApprovedExecutables.load(repo);
            gateb.legacy.ApprovedExecutables.verifyDirectory(approved, Path.of(dir));
            Map<String, Object> digests = new java.util.TreeMap<>();
            for (String name : approved.keySet()) {
                digests.put(name, gateb.legacy.ApprovedExecutables.sha256(Path.of(dir, name)));
            }
            m.put("status", "VERIFIED");
            m.put("artifacts", digests);
        } catch (gateb.legacy.ApprovedExecutables.PrerequisiteFailed | java.io.IOException e) {
            m.put("status", "FAILED");
            m.put("reason", e.getMessage());
        }
        return m;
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
        // D4-46 Assignment 46 (HI-02; Assignment 40 §3.2): the PostgreSQL version actually connected, and the AU-6 legacy
        // digests re-hashed in-process and compared with the approved map; both re-checked by the verifier.
        String serverVersion = connectedServerVersion();
        run.put("postgresServerVersionNum", serverVersion);
        run.put("au6", au6(repo));
        run.put("runnerImage", System.getenv("ImageOS") + " " + System.getenv("ImageVersion"));
        run.put("runnerOs", System.getProperty("os.name") + " " + System.getProperty("os.version"));
        run.put("java", System.getProperty("java.runtime.version"));
        run.put("legacyArtifacts", String.valueOf(System.getenv("GATEB_LEGACY_DIR")));
        run.put("legacyPrerequisite", String.valueOf(System.getenv("GATEB_LEGACY_PREREQ")));
        FormalRun.begin(child, b.runTag(), cell, run, System.out);

        String expectedMajor = Partition.cellMajor(cell);
        String inputsBlocked = expectedMajor != null && expectedMajor.equals(majorOf(serverVersion)) ? null
                : "actual connected PostgreSQL (server_version_num " + serverVersion + ") is not the cell's major " + expectedMajor
                + " (Assignment 40 §3.2): bound input not established";
        Dispatcher.Summary s = Dispatcher.dispatchFormal(mode, cell, repo, part.items(), inputsBlocked);

        int exit = FormalRun.complete(child, b.runTag(), cell, b.scopeSha256(), new FormalRun.Completion(null, s.items(), s.scheduledCases(),
                s.recordedCases(), s.reconciliationFailed(), s.missing(), s.vhReport()), System.out);
        if (exit == 5) {
            System.out.println("Gate B proof runners are incomplete: this run cannot complete Gate B.");
        } else if (exit == 6) {
            System.out.println("Reconciliation FAILED for " + s.reconciliationFailed() + ": affected cases are INVALID for credit.");
        }
        return exit;
    }
}
