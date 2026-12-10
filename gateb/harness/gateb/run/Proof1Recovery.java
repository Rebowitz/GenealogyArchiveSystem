package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.GatebFlyway;
import gateb.db.ScratchWorld;
import gateb.fence.FileIdentity;
import gateb.maint.MaintenanceTool;
import gateb.maint.MaintenanceTool.Backend;
import gateb.maint.MaintenanceTool.Decision;
import gateb.maint.MaintenanceTool.Recovery;
import gateb.maint.ServiceFreeze;
import gateb.run.RunMode.Outcome;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.files.VolumeRoots;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY Proof 1 recovery cases (plan §5.6; contract §6.6, §7.1–§7.6, §12 Proof 1 (e), (f), (h), (i), (j), (n), (o)),
 * driven through the maintenance-tool prototype as the administrative role.
 * <p>
 * <b>Unknown COMMIT with the original backend held alive</b> uses the COMMIT-time barrier
 * ({@code gateb/sql/harness/gateb_commit_barrier.sql}): a deferred constraint trigger holds the committing backend at
 * COMMIT, with its transaction still in progress, so a fresh snapshot sees the old state. The tool's client is then lost
 * ({@link MaintenanceTool#crashForTest}: its sockets are closed in-process; the server statement is untouched). Each
 * kind runs twice: once the classification terminates the held backend (the transaction aborts: NOT COMMITTED, then a
 * retry from freshly read preconditions); once the barrier is released first (the commit completes without a client:
 * COMMITTED, reused, never repeated). In both, a decision requested while the backend lives, with termination switched
 * off, must come back UNDECIDED. "Backend held alive" is established live from the backend's not-granted advisory lock
 * on exactly the barrier key, with its {@code (pid, backend_start)}; a run where it is not established is INVALID.
 * <p>
 * Disclosed: the tool's crash is simulated in-process (sockets closed; fence released as on exit), not by killing a
 * tool process; receipts use the OD-5 dedicated-table stand-in (representation-dependent); no services are frozen in
 * these cases (the freeze list is empty: real services are Proof 1 (g)).
 */
final class Proof1Recovery {

    private static final long CONFIRM_MS = 15_000;
    private static final Pattern RECEIPT = Pattern.compile("receipt=([0-9a-f-]{36})");
    private static final Pattern NEW_ATTEMPT = Pattern.compile("new=OFFLINE/([0-9a-f-]{36})");

    private final ItemRunner.Context ctx;
    private final String item;
    private final ExecutorService exec = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "gateb-p1-step");
        t.setDaemon(true);
        return t;
    });

    Proof1Recovery(ItemRunner.Context ctx, String item) {
        this.ctx = ctx;
        this.item = item;
    }

    void run() throws Exception {
        ItemRunner.guarded(ctx, item, List.of("(e)"), this::caseE);
        ItemRunner.guarded(ctx, item, List.of("(f)"), this::caseF);
        ItemRunner.guarded(ctx, item, List.of("(h)"), this::caseH);
        ItemRunner.guarded(ctx, item, List.of("(i)"), this::caseI);
        ItemRunner.guarded(ctx, item, List.of("(j)"), this::caseJ);
        ItemRunner.guarded(ctx, item, List.of("(n)"), this::caseN);
        ItemRunner.guarded(ctx, item, List.of("(o)"), this::caseO);
        // D4-40 FP-03 (D-2): every case above runs the ADOPTED single-connection configuration behind the admission gate.
        ItemRunner.guarded(ctx, item, List.of("(e) migration atomicity and admission probe"), this::cw2Probe);
        ItemRunner.guarded(ctx, item, List.of("(e) connection loss before COMMIT, installation fence"),
                () -> connectionLoss(false));
        ItemRunner.guarded(ctx, item, List.of("(e) lost acknowledgment after server COMMIT, installation fence"),
                () -> connectionLoss(true));
        exec.shutdownNow();
    }

    /** Case-identifier suffix of a configuration variant ("" for the adopted configuration). */
    private String variant = "";

    /**
     * CW-2 discriminating probe, from fresh sessions: (1) the baseline configuration's history row and migration
     * effects are written by DIFFERENT transactions (xmin of the history row versus xmin of the created relation's
     * pg_class row and of its data row) — the PREP-010 mechanism, characterised; (2) the single-connection candidate
     * writes them in the SAME transaction for every step; (3) two concurrent candidate migrators serialise (each
     * version applied once, neither fails); (4) a non-transactional migration is refused before anything is applied
     * (no history row, no effect).
     */
    private void cw2Probe() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        String xminSql = "SELECT string_agg(v || ':' || (h = c AND h = d), ',' ORDER BY v) FROM ("
                + "SELECT h.version AS v, h.xmin::text AS h, "
                + "(SELECT xmin::text FROM pg_class WHERE oid = to_regclass('gas.gateb_p1e_step' || (h.version::int - 9002))) AS c, "
                + "%s AS d FROM gas.flyway_schema_history h WHERE h.version IN ('9003','9004','9005')) q";
        // data-row xmin per step table (step N table holds id N)
        String dataXmin = "CASE h.version WHEN '9003' THEN (SELECT xmin::text FROM gas.gateb_p1e_step1 LIMIT 1) "
                + "WHEN '9004' THEN (SELECT xmin::text FROM gas.gateb_p1e_step2 LIMIT 1) "
                + "ELSE (SELECT xmin::text FROM gas.gateb_p1e_step3 LIMIT 1) END";
        String membership = String.format(xminSql, dataXmin);
        // (1) baseline characterisation (LABELLED DIAGNOSTIC: the former default, not a selected configuration)
        GatebFlyway.mode(GatebFlyway.Mode.BASELINE);
        try (Rig r = new Rig("cw2-base", false, null)) {
            r.extra = List.of(GatebFlyway.proof1eLocation(ctx.repositoryRoot()));
            GatebFlyway.migrate(r.w.dataSource(r.w.admin()), ctx.repositoryRoot(), r.w.seed(), null, r.extra);
            String m = r.read(membership);
            e.put("baseline same-transaction per step", m);
            if (!m.equals("9003:false,9004:false,9005:false")) {
                e.put("baseline note", "baseline did not show the expected separate transactions: " + m);
            }
        }
        // (2) and (3): candidate, two concurrent migrators
        GatebFlyway.mode(GatebFlyway.Mode.SINGLE_CONNECTION);
        TransactionBoundaryGuardAccess.clear();
        try (Rig r = new Rig("cw2-cand", false, null)) {
            r.extra = List.of(GatebFlyway.proof1eLocation(ctx.repositoryRoot()));
            java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
            List<Future<String>> fs = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                fs.add(exec.submit(() -> {
                    go.await();
                    var res = GatebFlyway.migrate(r.w.dataSource(r.w.admin()), ctx.repositoryRoot(), r.w.seed(), null, r.extra);
                    return "executed=" + res.migrationsExecuted;
                }));
            }
            go.countDown();
            List<String> outcomes = new ArrayList<>();
            for (Future<String> f : fs) {
                try {
                    outcomes.add(f.get(120, java.util.concurrent.TimeUnit.SECONDS));
                } catch (java.util.concurrent.ExecutionException x) {
                    outcomes.add("FAILED " + Dispatcher.describe(x.getCause()));
                    fails.add("a concurrent candidate migrator failed: " + Dispatcher.describe(x.getCause()));
                }
            }
            e.put("concurrent migrators", outcomes);
            String perVersion = r.read("SELECT string_agg(version || 'x' || n, ',' ORDER BY version) FROM (SELECT version, count(*) n "
                    + "FROM gas.flyway_schema_history WHERE version LIKE '900%' GROUP BY version) q");
            e.put("history rows per version", perVersion);
            if (!perVersion.equals("9001x1,9002x1,9002.1x1,9003x1,9004x1,9005x1")) { // 9002.1: D4-40 FP-02 identity column
                fails.add("concurrent migrators did not apply each version exactly once: " + perVersion);
            }
            String m = r.read(membership);
            e.put("candidate same-transaction per step", m);
            if (!m.equals("9003:true,9004:true,9005:true")) {
                fails.add("candidate: a migration's effects and its history row are not in one transaction: " + m);
            }
            e.put("guard observations", TransactionBoundaryGuardAccess.observed());
            // (4) non-transactional migration refused before anything is applied
            List<Path> withNonTx = new ArrayList<>(r.extra);
            withNonTx.add(ctx.repositoryRoot().resolve("gateb/sql/migration-cw2-nontx").toAbsolutePath().normalize());
            String refusal;
            try {
                GatebFlyway.migrate(r.w.dataSource(r.w.admin()), ctx.repositoryRoot(), r.w.seed(), null, withNonTx);
                refusal = "NOT REFUSED";
                fails.add("a non-transactional migration was applied by the candidate");
            } catch (RuntimeException x) {
                refusal = Dispatcher.describe(x);
            }
            String v9006 = r.read("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9006'");
            String index = r.read("SELECT count(*) FROM pg_indexes WHERE schemaname = 'gas' AND indexname = 'gateb_cw2_nontx_idx'");
            e.put("non-transactional V9006", refusal + "; history rows " + v9006 + "; index " + index);
            if (!(refusal.contains("CW-2") || refusal.contains("FP-03 admission")) || !"0".equals(v9006) || !"0".equals(index)) {
                fails.add("non-transactional migration not refused cleanly: " + e.get("non-transactional V9006"));
            }
            // (5) D4-41 CP-02 exact-admission controls. Each must be refused BEFORE anything is applied (no history row
            // 9007, no gateb_adm% table). SYNTHETIC approvals (a scratch root with its own manifest) are labelled; the
            // classpath root stays bound to the reviewed checkout. The positive control runs last.
            admissionControls(r, e, fails);
            // (6) the adopted configuration's admission of the real chains (production V0001... and test-only) is clean
            e.put("admission of the real chains", GatebFlyway.admission(GatebFlyway.configure(r.w.dataSource(r.w.admin()),
                    ctx.repositoryRoot(), r.w.seed(), null, r.extra)));
        } finally {
            GatebFlyway.mode(GatebFlyway.Mode.SINGLE_CONNECTION);
        }
        ctx.cases().evidence().event("Proof 1 CW-2 probe", e);
        ctx.cases().record(item, "(e) migration atomicity and admission probe", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                "adopted single-connection configuration (D-2, flyway.postgresql.transactional.lock=false; baseline only as a "
                        + "labelled diagnostic characterisation): " + e
                        + (fails.isEmpty() ? "" : "; FAILURES: " + fails));
    }

    /** One admission control outcome: the refusal text (or NOT REFUSED) and the residue it left. */
    private String admissionOutcome(Rig r, java.util.concurrent.Callable<Object> attempt) throws Exception {
        String why;
        try {
            Object res = attempt.call();
            why = "NOT REFUSED (" + res + ")";
        } catch (RuntimeException x) {
            why = Dispatcher.describe(x);
        }
        return why + "; history rows 9007 " + r.read("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9007'")
                + "; tables " + r.read("SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' AND tablename LIKE 'gateb_adm%'");
    }

    private static boolean refusedClean(String outcome, String reason) {
        return outcome.contains("FP-03 admission") && outcome.contains(reason) && outcome.endsWith("history rows 9007 0; tables 0");
    }

    /**
     * A SYNTHETIC approved root: copies of the approved gateb/sql roots plus {@code gateb/sql/migration-adm} holding
     * {@code files}; its manifest is the real one plus {@code approved} lines (script -> bytes whose digest is approved).
     */
    private GatebFlyway.Approval syntheticApproval(Path root, Map<String, String> files, Map<String, String> approved) throws Exception {
        Path sql = Files.createDirectories(root.resolve("gateb").resolve("sql"));
        for (String d : List.of("migration", "migration-proof1e", "migration-cw2-nontx")) {
            Path to = Files.createDirectories(sql.resolve(d));
            try (var st = Files.list(ctx.repositoryRoot().resolve("gateb").resolve("sql").resolve(d))) {
                for (Path f : st.toList()) {
                    Files.copy(f, to.resolve(f.getFileName().toString()));
                }
            }
        }
        Path adm = Files.createDirectories(sql.resolve("migration-adm"));
        for (var f : files.entrySet()) {
            Files.writeString(adm.resolve(f.getKey()), f.getValue());
        }
        StringBuilder m = new StringBuilder(Files.readString(ctx.repositoryRoot().resolve(gateb.db.MigrationCorpus.MANIFEST)));
        for (var a : approved.entrySet()) {
            m.append("gateb/sql/migration-adm\t").append(a.getKey()).append('\t')
                    .append(gateb.db.MigrationCorpus.sha256(a.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .append("\tAPPROVED\n");
        }
        Path manifest = root.resolve(gateb.db.MigrationCorpus.MANIFEST);
        Files.writeString(manifest, m.toString());
        return new GatebFlyway.Approval(root.toRealPath(), manifest, gateb.db.MigrationCorpus.sha256(Files.readAllBytes(manifest)), true);
    }

    private void admissionControls(Rig r, Map<String, Object> e, List<String> fails) throws Exception {
        String v = "V9007__gateb_test_only_admission_control.sql";
        Map<String, String> outcomes = new LinkedHashMap<>();
        // (a) wrong resource root: identical bytes of an approved root at another real path (real approval)
        Path copy = Files.createDirectories(r.dir.resolve("wrong-root-" + UUID.randomUUID()).resolve("sql").resolve("migration-proof1e"));
        try (var st = Files.list(GatebFlyway.proof1eLocation(ctx.repositoryRoot()))) {
            for (Path f : st.toList()) {
                Files.copy(f, copy.resolve(f.getFileName().toString()));
            }
        }
        outcomes.put("wrong resource root (approved bytes, unapproved real path)", admissionOutcome(r, () ->
                GatebFlyway.migrate(r.w.dataSource(r.w.admin()), ctx.repositoryRoot(), r.w.seed(), null, List.of(copy)).migrationsExecuted));
        String expectWrongRoot = "not an approved migration root";
        // synthetic-approval controls: {label, files..., approved..., expected reason}
        String ok = "CREATE TABLE gas.gateb_adm_ok (id int);\n";
        Object[][] synthetic = {
            {"unexpected file beside an approved script", Map.of(v, ok, "V9008__gateb_test_only_unexpected.sql", "SELECT 1;\n"), Map.of(v, ok), "unapproved file"},
            {"modified approved script", Map.of(v, "CREATE TABLE gas.gateb_adm_mod (id int);\n"), Map.of(v, ok), "modified script"},
            {"repeatable migration file", Map.of(v, ok, "R__gateb_test_only_repeatable.sql", "SELECT 1;\n"), Map.of(v, ok), "unapproved file"},
            {"placeholder in code context", Map.of(v, "CREATE TABLE gas.gateb_adm_ph (id text DEFAULT ${gateb_host_id});\n"),
                Map.of(v, "CREATE TABLE gas.gateb_adm_ph (id text DEFAULT ${gateb_host_id});\n"), "unapproved context (code)"},
            {"placeholder in a line comment", Map.of(v, "-- ${gateb_recorded_statements}\nCREATE TABLE gas.gateb_adm_cm (id int);\n"),
                Map.of(v, "-- ${gateb_recorded_statements}\nCREATE TABLE gas.gateb_adm_cm (id int);\n"), "unapproved context (line comment)"},
            {"placeholder in an escape string", Map.of(v, "CREATE TABLE gas.gateb_adm_es (id text DEFAULT E'${gateb_host_id}');\n"),
                Map.of(v, "CREATE TABLE gas.gateb_adm_es (id text DEFAULT E'${gateb_host_id}');\n"), "unapproved context (escape string literal)"},
            {"unapproved placeholder", Map.of(v, "CREATE TABLE gas.gateb_adm_fu (id text DEFAULT '${flyway:user}');\n"),
                Map.of(v, "CREATE TABLE gas.gateb_adm_fu (id text DEFAULT '${flyway:user}');\n"), "not approved"},
            {"lexical setting changed by the script", Map.of(v, "SET standard_conforming_strings = off;\nCREATE TABLE gas.gateb_adm_lx (id int);\n"),
                Map.of(v, "SET standard_conforming_strings = off;\nCREATE TABLE gas.gateb_adm_lx (id int);\n"), "STANDARD_CONFORMING_STRINGS"},
            {"explicit COMMIT", Map.of(v, "CREATE TABLE gas.gateb_adm_commit (id int);\nCOMMIT;\n"),
                Map.of(v, "CREATE TABLE gas.gateb_adm_commit (id int);\nCOMMIT;\n"), "transaction control COMMIT"},
            {"commented and lower-case commit", Map.of(v, "CREATE TABLE gas.gateb_adm_c2 (id int); /* x */\n  commit /* y */;\n"),
                Map.of(v, "CREATE TABLE gas.gateb_adm_c2 (id int); /* x */\n  commit /* y */;\n"), "transaction control COMMIT"},
            {"Flyway directive", Map.of(v, "-- flyway:executeInTransaction=false\nCREATE TABLE gas.gateb_adm_dir (id int);\n"),
                Map.of(v, "-- flyway:executeInTransaction=false\nCREATE TABLE gas.gateb_adm_dir (id int);\n"), "Flyway script directive"}};
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("wrong resource root (approved bytes, unapproved real path)", expectWrongRoot);
        for (Object[] c : synthetic) {
            @SuppressWarnings("unchecked") Map<String, String> files = (Map<String, String>) c[1];
            @SuppressWarnings("unchecked") Map<String, String> approved = (Map<String, String>) c[2];
            Path root = r.dir.resolve("synthetic-" + UUID.randomUUID());
            GatebFlyway.Approval ap = syntheticApproval(root, files, approved);
            List<Path> extra = List.of(root.resolve("gateb/sql/migration-proof1e"), root.resolve("gateb/sql/migration-adm"));
            String label = "SYNTHETIC approval: " + c[0];
            outcomes.put(label, admissionOutcome(r, () -> GatebFlyway.withSyntheticApproval(ap, null, () ->
                    GatebFlyway.migrate(r.w.dataSource(r.w.admin()), root, r.w.seed(), null, extra).migrationsExecuted)));
            expected.put(label, (String) c[3]);
        }
        // (b) unsafe effective configuration (admission only; never migrated)
        Map<String, java.util.function.UnaryOperator<org.flywaydb.core.api.configuration.FluentConfiguration>> unsafe = new LinkedHashMap<>();
        unsafe.put("init SQL", c -> c.initSql("SET standard_conforming_strings = off"));
        unsafe.put("placeholder prefix", c -> c.placeholderPrefix("#{"));
        unsafe.put("extra placeholder", c -> {
            Map<String, String> ph = new java.util.HashMap<>(c.getPlaceholders());
            ph.put("gateb_unapproved", "x");
            return c.placeholders(ph);
        });
        unsafe.put("encoding", c -> c.encoding(java.nio.charset.StandardCharsets.ISO_8859_1));
        unsafe.put("out of order", c -> c.outOfOrder(true));
        unsafe.put("transactional lock", c -> c.configuration(Map.of("flyway.postgresql.transactional.lock", "true")));
        Map<String, String> unsafeReason = Map.of("init SQL", "init SQL", "placeholder prefix", "placeholder delimiters",
                "extra placeholder", "placeholder set differs", "encoding", "encoding", "out of order", "unapproved execution options",
                "transactional lock", "transactional.lock");
        for (var u : unsafe.entrySet()) {
            List<String> pr = GatebFlyway.admission(GatebFlyway.configureOverriddenForControl(r.w.dataSource(r.w.admin()),
                    ctx.repositoryRoot(), r.w.seed(), r.extra, u.getValue()));
            String label = "SYNTHETIC unsafe configuration: " + u.getKey();
            outcomes.put(label, "admission " + pr);
            if (pr.stream().noneMatch(x -> x.contains(unsafeReason.get(u.getKey())))) {
                fails.add(label + " not refused: " + pr);
            }
        }
        // (c) unsupported lexical setting of the migration database (scratch database only; reset afterwards)
        String lex;
        try {
            r.exec("DO $$ BEGIN EXECUTE format('ALTER DATABASE %I SET standard_conforming_strings = off', current_database()); END $$");
            try {
                lex = "admission " + GatebFlyway.admission(GatebFlyway.configure(r.w.dataSource(r.w.admin()), ctx.repositoryRoot(),
                        r.w.seed(), null, r.extra));
            } finally {
                r.exec("DO $$ BEGIN EXECUTE format('ALTER DATABASE %I RESET standard_conforming_strings', current_database()); END $$");
            }
            if (!lex.contains("unsupported lexical settings")) {
                fails.add("database standard_conforming_strings=off not refused: " + lex);
            }
        } catch (SQLException x) {
            lex = "NOT ESTABLISHED: " + x.getSQLState() + " " + x.getMessage();
            fails.add("lexical-setting control could not be established: " + lex);
        }
        outcomes.put("database standard_conforming_strings=off", lex);
        for (var x : expected.entrySet()) {
            String out = outcomes.get(x.getKey());
            if (!refusedClean(out, x.getValue())) {
                fails.add("admission control " + x.getKey() + " not refused cleanly (expected '" + x.getValue() + "'): " + out);
            }
        }
        // (e) POSITIVE: an approved, valid migration under a synthetic approval is admitted and applied with its history row
        Path posRoot = r.dir.resolve("synthetic-positive-" + UUID.randomUUID());
        String pos = "CREATE TABLE gas.gateb_pos_ok (id int);\nINSERT INTO gas.gateb_pos_ok VALUES (1);\n";
        GatebFlyway.Approval pa = syntheticApproval(posRoot, Map.of(v, pos), Map.of(v, pos));
        List<Path> posExtra = List.of(posRoot.resolve("gateb/sql/migration-proof1e"), posRoot.resolve("gateb/sql/migration-adm"));
        String positive;
        try {
            int executed = GatebFlyway.withSyntheticApproval(pa, null, () ->
                    GatebFlyway.migrate(r.w.dataSource(r.w.admin()), posRoot, r.w.seed(), null, posExtra).migrationsExecuted);
            String same = r.read("SELECT (h.xmin = t.xmin)::text FROM gas.flyway_schema_history h, gas.gateb_pos_ok t WHERE h.version = '9007'");
            positive = "executed " + executed + "; history and effect in one transaction " + same;
            if (executed != 1 || !"true".equals(same)) {
                fails.add("positive admission control: " + positive);
            }
        } catch (RuntimeException x) {
            positive = "REFUSED " + Dispatcher.describe(x);
            fails.add("positive admission control refused: " + positive);
        }
        outcomes.put("SYNTHETIC positive: approved valid migration", positive);
        executionBindingControls(r, v, pos, outcomes, fails);
        e.put("D4-41 CP-02 admission controls", outcomes);
    }

    /**
     * D4-42 FC-02 execution-binding controls (after the positive control, so V9007 is already applied with the same bytes in
     * every root below and the history stays a prefix of each chain). Real filesystem changes; the alternate provider is
     * SYNTHETIC (labelled).
     * <ol>
     *   <li>Resource replacement and addition after admission: once V9009 is admitted, its file is overwritten with other
     *       SQL and an unapproved V9010 file is added to the same admitted root. Flyway must execute the admitted V9009
     *       bytes from the authenticated snapshot, and must neither see the replacement nor resolve V9010.</li>
     *   <li>Alternate resolution: the executing Flyway is handed a different provider that serves other bytes for an
     *       admitted V9011. The execution binding must refuse before anything is applied.</li>
     * </ol>
     */
    private void executionBindingControls(Rig r, String v7, String pos, Map<String, String> outcomes, List<String> fails) throws Exception {
        String v9 = "V9009__gateb_test_only_replacement_control.sql";
        String v10 = "V9010__gateb_test_only_late_file.sql";
        String v11 = "V9011__gateb_test_only_alternate_control.sql";
        String okSql = "CREATE TABLE gas.gateb_rep_ok (id int);\n";
        Path root = r.dir.resolve("synthetic-replacement-" + UUID.randomUUID());
        GatebFlyway.Approval ap = syntheticApproval(root, Map.of(v7, pos, v9, okSql), Map.of(v7, pos, v9, okSql));
        Path adm = root.resolve("gateb/sql/migration-adm");
        List<Path> extra = List.of(root.resolve("gateb/sql/migration-proof1e"), adm);
        String replacement;
        try {
            int executed = GatebFlyway.withSyntheticApproval(ap, () -> {
                try {
                    Files.writeString(adm.resolve(v9), "CREATE TABLE gas.gateb_rep_swapped (id int);\n");
                    Files.writeString(adm.resolve(v10), "CREATE TABLE gas.gateb_rep_late (id int);\n");
                } catch (java.io.IOException x) {
                    throw new java.io.UncheckedIOException(x);
                }
            }, () -> GatebFlyway.migrate(r.w.dataSource(r.w.admin()), root, r.w.seed(), null, extra).migrationsExecuted);
            replacement = "executed " + executed + "; tables gateb_rep_ok " + r.read("SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' "
                    + "AND tablename = 'gateb_rep_ok'") + ", gateb_rep_swapped " + r.read("SELECT count(*) FROM pg_tables WHERE schemaname = "
                    + "'gas' AND tablename = 'gateb_rep_swapped'") + ", gateb_rep_late " + r.read("SELECT count(*) FROM pg_tables WHERE "
                    + "schemaname = 'gas' AND tablename = 'gateb_rep_late'") + "; history rows 9009 " + r.read("SELECT count(*) FROM "
                    + "gas.flyway_schema_history WHERE version = '9009'") + ", 9010 " + r.read("SELECT count(*) FROM gas.flyway_schema_history "
                    + "WHERE version = '9010'");
            if (!replacement.equals("executed 1; tables gateb_rep_ok 1, gateb_rep_swapped 0, gateb_rep_late 0; history rows 9009 1, 9010 0")) {
                fails.add("resource replacement/addition after admission: " + replacement);
            }
        } catch (RuntimeException x) {
            replacement = "REFUSED " + Dispatcher.describe(x);
            fails.add("resource replacement after admission: the admitted bytes were not executed: " + replacement);
        }
        outcomes.put("D4-42 FC-02 resource replacement and addition after admission (admitted bytes executed)", replacement);

        Path root2 = r.dir.resolve("synthetic-alternate-" + UUID.randomUUID());
        String altSql = "CREATE TABLE gas.gateb_alt_ok (id int);\n";
        GatebFlyway.Approval ap2 = syntheticApproval(root2, Map.of(v7, pos, v9, okSql, v11, altSql), Map.of(v7, pos, v9, okSql, v11, altSql));
        List<Path> extra2 = List.of(root2.resolve("gateb/sql/migration-proof1e"), root2.resolve("gateb/sql/migration-adm"));
        String alternate;
        try {
            Object res = GatebFlyway.withSyntheticApproval(ap2, null, () -> GatebFlyway.withAlternateProviderForControl(authentic -> {
                List<gateb.db.AuthenticatedResources.Entry> swapped = new ArrayList<>();
                for (var en : ((gateb.db.AuthenticatedResources) authentic).entries()) {
                    swapped.add(en.filename().equals(v11) ? new gateb.db.AuthenticatedResources.Entry(en.key(), en.filename(), en.version(),
                            "CREATE TABLE gas.gateb_alt_swapped (id int);\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)) : en);
                }
                return new gateb.db.AuthenticatedResources(swapped);
            }, () -> GatebFlyway.migrate(r.w.dataSource(r.w.admin()), root2, r.w.seed(), null, extra2).migrationsExecuted));
            alternate = "NOT REFUSED (" + res + ")";
        } catch (RuntimeException x) {
            alternate = Dispatcher.describe(x);
        }
        alternate += "; history rows 9011 " + r.read("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9011'")
                + "; tables " + r.read("SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' AND tablename LIKE 'gateb_alt%'");
        if (!alternate.contains("FC-02 execution binding") || !alternate.endsWith("history rows 9011 0; tables 0")) {
            fails.add("SYNTHETIC alternate execution provider not refused cleanly: " + alternate);
        }
        outcomes.put("SYNTHETIC D4-42 FC-02 alternate execution provider (other bytes for an admitted script)", alternate);
    }

    /** Access to the guard's evidence list. */
    private static final class TransactionBoundaryGuardAccess {
        static void clear() {
            gateb.db.TransactionBoundaryGuard.OBSERVED.clear();
        }

        static List<String> observed() {
            return List.copyOf(gateb.db.TransactionBoundaryGuard.OBSERVED);
        }
    }

    // ---- D4-40 FP-03: connection loss and the installation fence ------------------------------------------------------

    /** A separate-process LEGITIMATE maintainer's exclusive fence attempt (a Subject JVM): ACQUIRED or REFUSED reason. */
    private String competitorFence(gateb.harness.Launcher l, Rig r, String label) throws Exception {
        gateb.harness.Launcher.Launched c = l.launch("cl-fence-" + label + "-" + UUID.randomUUID().toString().substring(0, 6),
                gateb.harness.Launcher.Account.SELF, "fence-exclusive", r.fence.toString(), r.anchor.toString());
        Matcher m = l.awaitLine(c.name, Pattern.compile("EXCLUSIVE (.*)"), java.time.Duration.ofSeconds(60));
        l.confirmExit(c, java.time.Duration.ofSeconds(60));
        return m.group(1);
    }

    /** Granted advisory locks of {@code pid} other than barrier keys, by an independent superuser session. */
    private String advisoryHeld(Rig r, int pid) throws SQLException {
        return r.read("SELECT coalesce(string_agg(classid || ':' || objid || ':' || objsubid, ',' ORDER BY classid, objid), 'none') "
                + "FROM pg_locks WHERE locktype = 'advisory' AND granted AND pid = " + pid);
    }

    private boolean backendGone(Rig r, Backend b, long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() - deadline < 0) {
            if (r.count("SELECT count(*) FROM pg_stat_activity WHERE pid = " + b.pid() + " AND backend_start::text = '"
                    + b.backendStart() + "'") == 0) {
                return true;
            }
            Thread.sleep(50);
        }
        return false;
    }

    /**
     * D4-40 FP-03 §9.4 (GB-IR-02; E-5, B-3, M-4): the process-held installation fence and the database-session advisory
     * lock are separate. Schedule, on one scratch world with the 3-step chain, adopted configuration:
     * (1) the original maintainer (tool T) enters, so it holds the fence; a separate-process legitimate maintainer is
     * refused; (2) T migrates to 9004, then V9005's COMMIT is held at the commit barrier: an independent observer
     * records T's migrating backend and its granted session advisory lock; (3) a DIAGNOSTIC competing Flyway session
     * (target current: applies nothing) is started and must not finish while that lock is present; (4) T's database
     * sessions are lost (sockets closed) while T stays alive; then either the server-side session is terminated before
     * COMMIT (variant A: rolled back) or the barrier is released so the server COMMITs with nobody to acknowledge it
     * (variant B); (5) the observer establishes the backend gone and its advisory lock released; the diagnostic
     * competitor finishes having applied nothing; (6) T is alive and still holds the fence: the legitimate maintainer is
     * still refused; (7) T stops (fence released as on process exit) before any further migration or readiness action;
     * (8) the legitimate maintainer now acquires (verified release) and releases; (9) controlled handoff: a new tool
     * re-enters through recovery (INSIDE_ATTEMPT, reused attempt), classifies V9005 from history after the backend's
     * exit, completes the migration if needed and exits READY; (10) fresh readback: history, V9005 effect and history
     * row in ONE transaction (xmin) or neither, receipts, exactly one Archive ID.
     */
    private void connectionLoss(boolean afterCommit) throws Exception {
        String caseId = afterCommit ? "(e) lost acknowledgment after server COMMIT, installation fence"
                : "(e) connection loss before COMMIT, installation fence";
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> notEstablished = new ArrayList<>();
        gateb.harness.HostSetup host = new gateb.harness.HostSetup();
        try (Rig r = new Rig(afterCommit ? "cl-b" : "cl-a", false, null)) {
            r.extra = List.of(GatebFlyway.proof1eLocation(ctx.repositoryRoot()));
            r.w.installCommitBarrier("flyway_schema_history", "version"); // sd-20261207-25: the hook was not installed
            Path classes = host.subjectClasses(ctx.repositoryRoot().resolve("gateb/target/classes"));
            gateb.harness.Launcher l = new gateb.harness.Launcher(host.workDirectory(), classes, null);
            List<String> digests = new ArrayList<>();
            MaintenanceTool t = r.tool();
            entry(t);
            UUID attempt = t.m6Offline();
            String start = t.currentVersion();
            t.migrate(r.w.seed(), "9004");
            e.put("(1) original maintainer holds the fence", t.fenceHeld());
            e.put("(1) legitimate competing maintainer while the original holds the fence", competitorFence(l, r, "before"));
            if (!t.fenceHeld() || !String.valueOf(e.get("(1) legitimate competing maintainer while the original holds the fence")).startsWith("REFUSED")) {
                fails.add("(1) the original maintainer's fence did not exclude the legitimate competitor");
            }
            // (2) V9005 held at its COMMIT
            String barrier = "cl-" + UUID.randomUUID();
            r.w.armCommit("flyway_schema_history", "9005", barrier);
            Connection hold = r.w.holdBarrier(barrier);
            Future<Object> original = exec.submit(() -> t.migrate(r.w.seed(), null));
            List<String[]> at = List.of();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
            while (at.isEmpty() && !original.isDone() && System.nanoTime() - deadline < 0) {
                at = r.w.backendsAtBarrier(barrier);
                Thread.sleep(50);
            }
            if (at.size() != 1) {
                hold.close();
                r.w.disarmCommits();
                ctx.cases().record(item, caseId, Outcome.INVALID, "V9005 never reached the commit barrier: "
                        + (original.isDone() ? outcome(original) : at.size() + " backends"));
                t.close();
                return;
            }
            Backend b = new Backend(Integer.parseInt(at.get(0)[0]), at.get(0)[1]);
            List<Backend> attempting = t.dataSourceBackends();
            String lockKey = advisoryHeld(r, b.pid());
            e.put("(2) migrating backend held at COMMIT", b.toString());
            e.put("(2) its granted session advisory lock (independent observer)", lockKey);
            e.put("(2) fresh read while held: history 9005 rows / step3 table",
                    r.read("SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9005'") + " / "
                            + r.read("SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'gateb_p1e_step3'"));
            if ("none".equals(lockKey)) {
                notEstablished.add("(2) no session advisory lock observed for the migrating backend");
            }
            // (3) diagnostic competing Flyway session: must wait while the lock is present
            long compStart = System.nanoTime();
            Future<Object> competitor = exec.submit(() -> "executed=" + GatebFlyway.migrateDiagnosticCompetitor(
                    r.w.dataSource(r.w.admin()), ctx.repositoryRoot(), r.w.seed(), r.extra).migrationsExecuted);
            Thread.sleep(5_000);
            boolean competitorWaited = !competitor.isDone();
            e.put("(3) diagnostic competing Flyway session (target current) still waiting after 5 s while the lock is held",
                    competitorWaited + (competitor.isDone() ? " (" + outcome(competitor) + ")" : ""));
            if (!competitorWaited) {
                fails.add("(3) the competing Flyway session did not serialize behind the original session advisory lock: "
                        + outcome(competitor));
            }
            // (4) the original's database sessions are lost; the server side is then ended (A) or committed unacknowledged (B)
            t.loseDatabaseSessionsForTest();
            String clientSaw = outcome(original);
            e.put("(4) original client after its connection loss", clientSaw);
            e.put("(4) original backend still at the barrier after the client loss", r.w.backendsAtBarrier(barrier).size() == 1);
            e.put("(4) its advisory lock after the client loss (server session still alive)", advisoryHeld(r, b.pid()));
            if (afterCommit) {
                hold.close(); // the server COMMITs V9005; the acknowledgment goes to a closed socket
            } else {
                try (Connection su = r.w.superConnection(r.w.database()); Statement st = su.createStatement()) {
                    st.execute("SELECT pg_terminate_backend(" + b.pid() + ")"); // connection loss before COMMIT
                }
                hold.close();
            }
            r.w.disarmCommits();
            boolean gone = backendGone(r, b, 60);
            e.put("(5) original backend gone (independent observer)", gone);
            e.put("(5) its advisory lock after the backend ended", advisoryHeld(r, b.pid()));
            String compResult = outcome(competitor);
            e.put("(5) diagnostic competitor after the lock was released", compResult + " after "
                    + TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - compStart) + " s");
            if (!gone) {
                notEstablished.add("(5) the original backend did not end");
            }
            if (!compResult.contains("executed=0")) {
                fails.add("(5) the diagnostic competitor applied something or failed: " + compResult);
            }
            // (6) the original process is alive, its database session lost, and it still holds the fence
            e.put("(6) original maintainer still holds the fence after its database session ended", t.fenceHeld());
            String during = competitorFence(l, r, "after-loss");
            e.put("(6) legitimate competing maintainer after the advisory lock was released", during);
            if (!t.fenceHeld() || !during.startsWith("REFUSED")) {
                fails.add("(6) FENCE SAFETY: the legitimate competitor was not excluded by the process-held fence after the "
                        + "database session ended (" + during + ")");
            }
            // (7) the original stops before any further migration or readiness action
            t.close();
            // (8) verified release, then controlled handoff
            String released = competitorFence(l, r, "after-release");
            e.put("(8) legitimate competing maintainer after the original stopped", released);
            if (!released.startsWith("ACQUIRED")) {
                notEstablished.add("(8) fence release not verified: " + released);
            }
            MaintenanceTool t2 = r.tool();
            Recovery rec = t2.recovery();
            Decision decided = t2.classifyMigrationStep(attempting, "9005", r.w.seed(), CONFIRM_MS);
            t2.close();
            MaintenanceTool t3 = r.tool();
            entry(t3);
            UUID a3 = t3.m6Offline();
            if (decided == Decision.NOT_COMMITTED) {
                t3.migrate(r.w.seed(), null);
            }
            String reconciliation = t3.reconcileMigrated(a3, start, r.w.seed());
            exit(t3, r, a3, r.w.seed(), digests);
            e.put("(9) recovery state on re-entry", rec.toString());
            e.put("(9) V9005 classified from history after the backend ended", decided.toString());
            e.put("(9) reconciliation", reconciliation);
            // (10) fresh readback
            String history = r.read("SELECT string_agg(version || ':' || success, ',' ORDER BY installed_rank) FROM gas.flyway_schema_history WHERE version LIKE '900%'");
            String membership = r.read("SELECT (h.xmin::text = (SELECT xmin::text FROM pg_class WHERE oid = to_regclass('gas.gateb_p1e_step3')))::text "
                    + "|| '/' || (h.xmin::text = (SELECT xmin::text FROM gas.gateb_p1e_step3 LIMIT 1))::text FROM gas.flyway_schema_history h WHERE h.version = '9005'");
            String archives = r.read("SELECT count(*) || ' archive id(s) ' || coalesce(string_agg(archive_id::text, ','), '') FROM gas.archive_instance");
            String mode = r.read("SELECT mode FROM gas.installation_state");
            e.put("(10) history", history);
            e.put("(10) V9005 effect and history row in one transaction (pg_class xmin / data xmin)", membership);
            e.put("(10) archive", archives);
            e.put("(10) installation mode", mode);
            Decision expected = afterCommit ? Decision.COMMITTED : Decision.NOT_COMMITTED;
            if (decided != expected) {
                fails.add("(9) V9005 decided " + decided + ", expected " + expected);
            }
            if (rec != Recovery.INSIDE_ATTEMPT || !a3.equals(attempt)) {
                fails.add("(9) re-entry " + rec + ", attempt reused " + a3.equals(attempt));
            }
            if (!history.equals("9001:true,9002:true,9002.1:true,9003:true,9004:true,9005:true") || !"true/true".equals(membership)
                    || !archives.startsWith("1 ") || !"READY".equals(mode)) {
                fails.add("(10) final state: history " + history + ", membership " + membership + ", " + archives + ", " + mode);
            }
        } finally {
            host.cleanup();
        }
        ctx.cases().evidence().event("Proof 1 " + caseId, e);
        ctx.cases().record(item, caseId, !fails.isEmpty() ? Outcome.FAIL : !notEstablished.isEmpty() ? Outcome.INVALID : Outcome.PASS,
                "[adopted D-2 single-connection] " + e + (fails.isEmpty() ? "" : "; FAILURES: " + fails)
                        + (notEstablished.isEmpty() ? "" : "; NOT ESTABLISHED: " + notEstablished));
    }

    // ---- rig ------------------------------------------------------------------------------------------------------

    /** One scratch world and the tool's per-run files. {@code app} is null for a pristine world. */
    private final class Rig implements AutoCloseable {
        final ScratchWorld w;
        final ScratchApp app;
        final Path dir;
        final Path fence;
        final Path anchor;
        final Path state;
        final List<String> log = new CopyOnWriteArrayList<>();
        UUID installation;
        String host;
        UUID expected;
        List<Path> extra = List.of();

        Rig(String label, boolean pristine, String pristineThrough) throws Exception {
            dir = Files.createTempDirectory("gateb-p1-" + label).toRealPath();
            if (pristine) {
                w = ScratchWorld.createPristine(ctx.repositoryRoot(), ctx.cases().evidence(), pristineThrough);
                app = null;
                expected = null;
            } else {
                w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence());
                app = ScratchApp.create(w, dir, 2);
                app.ds.close(); // the harness's runtime pool is not a producer in these cases
                w.installCommitBarrier("gateb_maintenance_receipt", "kind"); // ENTER_OFFLINE, REBIND, READY in doubt
                try (Connection c = w.connect(w.admin(), w.database(), "harness-reads-archive");
                     Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT archive_id FROM gas.archive_instance")) {
                    rs.next();
                    expected = rs.getObject(1, UUID.class);
                }
            }
            installation = w.seed().installationId();
            host = w.seed().hostId();
            fence = Files.createDirectories(dir.resolve("fence")).resolve("installation.fence");
            FileIdentity.provision(fence);
            anchor = FileIdentity.anchorFor(fence);
            state = dir.resolve("tool-state");
        }

        MaintenanceTool tool() throws SQLException {
            Connection admin = w.connect(w.admin(), w.database(), "maintenance-tool");
            MaintenanceTool t = new MaintenanceTool(admin, w.dataSource(w.admin()), new MaintenanceTool.Config(installation, host,
                    expected, w.runtime().name(), fence, anchor, ctx.repositoryRoot(), "gateb-proof1-operator", List.of()),
                    ServiceFreeze.forThisHost(state), log::add);
            t.extraLocations(extra);
            t.reopenFiles(dir.resolve("launch-artifact.pin"), dir.resolve("runtime-credential.conf"));
            return t;
        }

        String read(String sql) throws SQLException {
            try (Connection c = w.connect(w.admin(), w.database(), "harness-fresh-read"); Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery(sql)) {
                return rs.next() ? String.valueOf(rs.getString(1)) : "none";
            } catch (SQLException e) {
                if ("42P01".equals(e.getSQLState())) {
                    return "relation absent";
                }
                throw e;
            }
        }

        /** One statement on a fresh admin connection of the scratch database (controls only). */
        void exec(String sql) throws SQLException {
            try (Connection c = w.connect(w.admin(), w.database(), "harness-control"); Statement s = c.createStatement()) {
                s.execute(sql);
            }
        }

        int count(String sql) throws SQLException {
            String v = read(sql);
            return "relation absent".equals(v) || "none".equals(v) ? 0 : Integer.parseInt(v);
        }

        @Override
        public void close() {
            if (app != null) {
                app.close();
            }
            w.close();
        }
    }

    private static void entry(MaintenanceTool t) throws Exception {
        t.m1Bind();
        t.m2Freeze();
        t.m3CloseAdmission();
        t.m4ExcludeProducers();
        t.m5Drain(t.dataSourceBackends(), 10_000);
    }

    private static void exit(MaintenanceTool t, Rig r, UUID attempt, GatebFlyway.Seed seed, List<String> digests) throws Exception {
        byte[] d = t.x1Validate(r.dir.resolve("x1-" + UUID.randomUUID() + ".txt"), seed);
        digests.add(HexFormat.of().formatHex(d));
        t.x2Ready(attempt, d);
        t.x3a();
        t.x3b();
        t.x3c();
        t.x3d();
        t.close();
    }

    private static String lastMatch(List<String> log, Pattern p) {
        String out = null;
        for (String l : log) {
            Matcher m = p.matcher(l);
            if (m.find()) {
                out = m.group(1);
            }
        }
        return out;
    }

    // ---- the in-doubt mechanism -----------------------------------------------------------------------------------

    /** The held backend, what a fresh read saw while it lived, and the barrier connection (open = held). */
    private record InDoubt(Backend backend, String app, String freshRead, Connection hold, String clientSaw, boolean established) {
    }

    @FunctionalInterface
    private interface Work {
        Object run() throws Exception;
    }

    /**
     * Arms the COMMIT barrier, runs {@code step} on a worker thread, waits until a backend waits at the barrier, takes
     * the fresh read, crashes the tool's client, and confirms the original backend is still alive at the barrier.
     */
    private InDoubt inDoubt(Rig r, MaintenanceTool t, String table, String match, Work step, String freshSql) throws Exception {
        String barrier = "p1-commit-" + UUID.randomUUID();
        r.w.armCommit(table, match, barrier);
        Connection hold = r.w.holdBarrier(barrier);
        Future<Object> f = exec.submit(step::run);
        List<String[]> at = List.of();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (at.isEmpty() && !f.isDone() && System.nanoTime() - deadline < 0) {
            at = r.w.backendsAtBarrier(barrier); // bounded wait only to observe the named state
            Thread.sleep(50);
        }
        if (at.size() != 1) {
            String why = f.isDone() ? "step finished without reaching the barrier: " + outcome(f) : "no single backend at the barrier: " + at.size();
            hold.close();
            r.w.disarmCommits();
            return new InDoubt(null, null, why, null, why, false);
        }
        Backend b = new Backend(Integer.parseInt(at.get(0)[0]), at.get(0)[1]);
        String fresh = r.read(freshSql);
        t.crashForTest();
        String clientSaw = outcome(f);
        List<String[]> still = r.w.backendsAtBarrier(barrier);
        boolean alive = still.size() == 1 && still.get(0)[0].equals(String.valueOf(b.pid())) && still.get(0)[1].equals(b.backendStart());
        ctx.cases().evidence().event("Proof 1 in-doubt", Map.of("table", table, "match", match, "barrier", barrier,
                "backend", b.toString(), "application", at.get(0)[2], "user", at.get(0)[3], "freshReadWhileAlive", fresh,
                "clientSaw", clientSaw, "backendAliveAtBarrierAfterClientLoss", alive));
        return new InDoubt(b, at.get(0)[2], fresh, hold, clientSaw, alive);
    }

    private static String outcome(Future<Object> f) {
        try {
            return "returned " + f.get(30, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            return "error: " + Dispatcher.describe(e.getCause());
        } catch (Exception e) {
            return "no outcome: " + e;
        }
    }

    /** Releases the barrier: the held transaction commits without a client; waits (bounded) for the backend to end. */
    private boolean releaseAndAwaitEnd(Rig r, InDoubt d) throws Exception {
        d.hold().close();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() - deadline < 0) {
            if (r.count("SELECT count(*) FROM pg_stat_activity WHERE pid = " + d.backend().pid() + " AND backend_start::text = '"
                    + d.backend().backendStart() + "'") == 0) {
                return true;
            }
            Thread.sleep(50);
        }
        return false;
    }

    /** One branch's record. */
    private record Branch(String kind, String branch, boolean established, String freshRead, Decision whileAlive,
                          Decision decided, String after, boolean ok, String detail) {
        String line() {
            return kind + "/" + branch + ": " + (established ? "" : "NOT ESTABLISHED ") + "fresh read while alive [" + freshRead
                    + "], decision requested while alive " + whileAlive + ", decided " + decided + "; " + after + (ok ? "" : " <" + detail + ">");
        }
    }

    // ---- state-transition kinds: ENTER_OFFLINE, READY, REBIND -------------------------------------------------------

    /**
     * One kind and one branch ("terminate" or "release") on a fresh READY world. Returns the branch record; the case
     * criteria are: established; UNDECIDED while alive; the expected decision; exactly one receipt of the kind for the
     * attempt afterwards; and READY restored through validation.
     */
    private Branch stateTransition(String kind, String branch) throws Exception {
        try (Rig r = new Rig(kind.toLowerCase() + "-" + branch, false, null)) {
            List<String> digests = new ArrayList<>();
            MaintenanceTool t = r.tool();
            entry(t);
            UUID attempt;
            byte[] digest = null;
            UUID newInst = UUID.randomUUID();
            String newHost = r.host + "-rebound";
            Work step;
            String fresh;
            String oldMode;
            String newMode;
            if ("ENTER_OFFLINE".equals(kind)) {
                attempt = null;
                step = t::m6Offline;
                fresh = "SELECT mode || '/' || maintenance_attempt_id FROM gas.installation_state";
                oldMode = "READY";
                newMode = "OFFLINE";
            } else {
                attempt = t.m6Offline();
                if ("READY".equals(kind)) {
                    digest = t.x1Validate(r.dir.resolve("x1-first.txt"), r.w.seed());
                    digests.add(HexFormat.of().formatHex(digest));
                    byte[] dg = digest;
                    step = () -> {
                        t.x2Ready(attempt, dg);
                        return "x2";
                    };
                    oldMode = "OFFLINE";
                    newMode = "READY";
                } else {
                    step = () -> {
                        t.rebind(attempt, r.installation, r.host, newInst, newHost, "former host verified isolated (scratch); credentials retired; freeze on new host");
                        return "rebind";
                    };
                    oldMode = "OFFLINE";
                    newMode = "OFFLINE";
                }
                fresh = "SELECT mode || '/' || installation_id || '/' || host_id FROM gas.installation_state";
            }
            InDoubt d = inDoubt(r, t, "gateb_maintenance_receipt", kind, step, fresh);
            if (!d.established()) {
                return new Branch(kind, branch, false, d.freshRead(), null, null, "", false, d.clientSaw());
            }
            String receipt = lastMatch(r.log, RECEIPT);
            UUID att = attempt != null ? attempt : UUID.fromString(lastMatch(r.log, NEW_ATTEMPT));
            MaintenanceTool t2 = r.tool();
            t2.terminateToConfirm(false);
            Decision whileAlive = t2.classifyStateTransition(d.backend(), UUID.fromString(receipt), kind, att, oldMode, newMode, 2_000);
            Decision decided;
            if ("release".equals(branch)) {
                boolean ended = releaseAndAwaitEnd(r, d);
                decided = classify(t2, r, kind, d.backend(), receipt, att, oldMode, newMode, newInst, newHost);
                r.log.add("harness: barrier released; held backend ended " + ended);
            } else {
                t2.terminateToConfirm(true);
                decided = classify(t2, r, kind, d.backend(), receipt, att, oldMode, newMode, newInst, newHost);
                d.hold().close();
            }
            r.w.disarmCommits();
            // Continue from the decision, re-proving exclusion first (§6.6, §7.4).
            String after;
            Decision expected = "release".equals(branch) ? Decision.COMMITTED : Decision.NOT_COMMITTED;
            if ("REBIND".equals(kind) && decided == Decision.COMMITTED) {
                r.installation = newInst;
                r.host = newHost;
            }
            t2.close();
            MaintenanceTool t3 = r.tool();
            Recovery rec = t3.recovery();
            if (rec == Recovery.AFTER_X2) {
                // X-2 was decided committed: never replayed; only the X-3 actions remain (§6.6).
                t3.m4ExcludeProducers();
                t3.x3a();
                t3.x3b();
                t3.x3c();
                t3.x3d();
                t3.close();
            } else {
                entry(t3);
                UUID a3 = t3.m6Offline();
                if ("REBIND".equals(kind)) {
                    String second;
                    if (decided == Decision.NOT_COMMITTED) {
                        t3.rebind(a3, r.installation, r.host, newInst, newHost, "retry from freshly read preconditions");
                        r.installation = newInst;
                        r.host = newHost;
                        second = "retried once";
                        // The rest of this attempt runs as the rebound installation (its configuration names the new pair).
                        t3.close();
                        t3 = r.tool();
                        entry(t3);
                        a3 = t3.m6Offline();
                    } else {
                        try {
                            String[] old = d.freshRead().split("/", 3);
                            t3.rebind(a3, UUID.fromString(old[1]), old[2], newInst, newHost, "second rebind");
                            second = "SECOND REBIND COMMITTED";
                        } catch (MaintenanceTool.Refused refused) {
                            second = "second rebind refused (" + refused.getMessage() + ")";
                        }
                    }
                    r.log.add("harness: " + second);
                }
                exit(t3, r, a3, r.w.seed(), digests);
            }
            int receipts = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = '" + kind + "' AND attempt_id = '" + att + "'");
            int totalKind = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = '" + kind + "'"
                    + ("READY".equals(kind) ? " AND recorded_statements NOT LIKE 'harness setup%'" : ""));
            String finalState = r.read("SELECT mode || '/' || installation_id || '/' || host_id FROM gas.installation_state");
            boolean readyReceiptsValidated = readyDigestsValidated(r, digests);
            after = "recovery read " + rec + "; receipts of the kind for the in-doubt attempt " + receipts + " (all attempts " + totalKind
                    + "); final " + finalState + "; every READY digest from a validation report " + readyReceiptsValidated;
            int expectedForAttempt = "ENTER_OFFLINE".equals(kind) && decided == Decision.NOT_COMMITTED ? 0 : 1;
            boolean ok = whileAlive == Decision.UNDECIDED_BACKEND_PRESENT && decided == expected && receipts == expectedForAttempt
                    && finalState.startsWith("READY/") && readyReceiptsValidated
                    && (!"REBIND".equals(kind) || (totalKind == 1 && finalState.contains(newHost)));
            ctx.cases().evidence().event("Proof 1 " + kind + " " + branch, Map.of("toolLog", r.log, "after", after));
            return new Branch(kind, branch, true, d.freshRead(), whileAlive, decided, after, ok,
                    "expected " + expected + ", receipts for attempt " + expectedForAttempt);
        }
    }

    private Decision classify(MaintenanceTool t, Rig r, String kind, Backend b, String receipt, UUID att, String oldMode,
                              String newMode, UUID newInst, String newHost) throws SQLException {
        return t.classifyStateTransition(b, UUID.fromString(receipt), kind, att, oldMode, newMode, CONFIRM_MS);
    }

    /** Every non-harness READY receipt's digest equals the SHA-256 of a validation report this run wrote. */
    private boolean readyDigestsValidated(Rig r, List<String> digests) throws SQLException {
        try (Connection c = r.w.connect(r.w.admin(), r.w.database(), "harness-fresh-read"); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT encode(ready_report_digest, 'hex') FROM gas.gateb_maintenance_receipt "
                     + "WHERE kind = 'READY' AND recorded_statements NOT LIKE 'harness setup%'")) {
            while (rs.next()) {
                if (!digests.contains(rs.getString(1))) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---- migration step (e) ---------------------------------------------------------------------------------------

    private Branch migrationStep(String branch) throws Exception {
        try (Rig r = new Rig("e-" + branch, false, null)) {
            r.extra = List.of(GatebFlyway.proof1eLocation(ctx.repositoryRoot()));
            List<String> digests = new ArrayList<>();
            r.w.installCommitBarrier("flyway_schema_history", "version");
            MaintenanceTool t = r.tool();
            entry(t);
            UUID attempt = t.m6Offline();
            String start = t.currentVersion();
            t.migrate(r.w.seed(), "9004");
            String afterTwo = r.read("SELECT max(version) FROM gas.flyway_schema_history WHERE success");
            t.crashForTest(); // fault after step 2 commits
            MaintenanceTool t2 = r.tool();
            Recovery rec = t2.recovery();
            entry(t2);
            UUID reused = t2.m6Offline();
            InDoubt d = inDoubt(r, t2, "flyway_schema_history", "9005", () -> t2.migrate(r.w.seed(), null),
                    "SELECT string_agg(version, ',' ORDER BY installed_rank) FROM gas.flyway_schema_history WHERE version LIKE '900%'");
            if (!d.established()) {
                return new Branch("migration V9005", branch, false, d.freshRead(), null, null, "", false, d.clientSaw());
            }
            List<Backend> attempting = t2.dataSourceBackends();
            MaintenanceTool t3 = r.tool();
            t3.terminateToConfirm(false);
            Decision whileAlive = t3.classifyMigrationStep(attempting, "9005", r.w.seed(), 2_000);
            Decision decided;
            if ("release".equals(branch)) {
                releaseAndAwaitEnd(r, d);
                decided = t3.classifyMigrationStep(attempting, "9005", r.w.seed(), CONFIRM_MS);
            } else {
                t3.terminateToConfirm(true);
                decided = t3.classifyMigrationStep(attempting, "9005", r.w.seed(), CONFIRM_MS);
                d.hold().close();
            }
            r.w.disarmCommits();
            t3.close();
            // What the migration itself did, independently of its history row (the observation E-5 rests on).
            String effect = r.read("SELECT count(*) || ' gateb_p1e_step3 tables' FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'gateb_p1e_step3'");
            MaintenanceTool t4 = r.tool();
            entry(t4);
            UUID a4 = t4.m6Offline();
            if (decided == Decision.NOT_COMMITTED) {
                try {
                    t4.migrate(r.w.seed(), null); // continue from the validated prefix
                } catch (RuntimeException rerun) {
                    String after = "migration effect at the decision: " + effect + "; history said NOT COMMITTED; the rerun failed: "
                            + Dispatcher.describe(rerun) + " — the step's transaction had committed without its history row "
                            + "(Flyway history in a separate transaction; GAS-GB-PREP-010)";
                    t4.close();
                    ctx.cases().evidence().event("Proof 1 (e) " + branch, Map.of("toolLog", r.log, "after", after));
                    return new Branch("migration V9005", branch, true, d.freshRead(), whileAlive, decided, after, false,
                            "E-5 premise not held");
                }
            }
            String reconciliation = t4.reconcileMigrated(a4, start, r.w.seed());
            exit(t4, r, a4, r.w.seed(), digests);
            String history = r.read("SELECT string_agg(version || ':' || success, ',' ORDER BY installed_rank) FROM gas.flyway_schema_history WHERE version LIKE '900%'");
            Decision expected = "release".equals(branch) ? Decision.COMMITTED : Decision.NOT_COMMITTED;
            // CW-2: under the candidate the effect must follow the history decision (no effect without its history row).
            // D4-40 FP-03: under the adopted configuration the effect must always follow the history decision.
            boolean effectFollowsHistory = effect.startsWith(decided == Decision.COMMITTED ? "1 " : "0 ");
            boolean ok = effectFollowsHistory && whileAlive == Decision.UNDECIDED_BACKEND_PRESENT && decided == expected && rec == Recovery.INSIDE_ATTEMPT
                    && reused.equals(attempt) && a4.equals(attempt) && "9004".equals(afterTwo)
                    && history.equals("9001:true,9002:true,9002.1:true,9003:true,9004:true,9005:true")
                    && r.read("SELECT mode FROM gas.installation_state").equals("READY");
            String after = "effect at the decision " + effect + " (follows history: " + effectFollowsHistory + "); after step 2 history top " + afterTwo + "; re-entry read " + rec + " and reused attempt " + reused.equals(attempt)
                    + "; history " + history + "; " + reconciliation;
            ctx.cases().evidence().event("Proof 1 (e) " + branch, Map.of("toolLog", r.log, "after", after));
            return new Branch("migration V9005", branch, true, d.freshRead(), whileAlive, decided, after, ok, "expected " + expected);
        }
    }

    private void caseE() throws Exception {
        List<Branch> b = List.of(migrationStep("terminate"), migrationStep("release"));
        record("(e)", b, "3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier "
                + "with the original Flyway backend alive; classification by the history only after that backend is confirmed gone");
    }

    private void caseF() throws Exception {
        List<Branch> b = new ArrayList<>(List.of(stateTransition("REBIND", "terminate"), stateTransition("REBIND", "release")));
        b.add(rebindCrashBeforeReady());
        record("(f)", b, "REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY");
    }

    /** (f) second part: the rebind commits, the tool crashes before READY; re-entry decides COMMITTED and never rebinds twice. */
    private Branch rebindCrashBeforeReady() throws Exception {
        try (Rig r = new Rig("f-crash", false, null)) {
            List<String> digests = new ArrayList<>();
            MaintenanceTool t = r.tool();
            entry(t);
            UUID attempt = t.m6Offline();
            UUID oldInst = r.installation;
            String oldHost = r.host;
            UUID newInst = UUID.randomUUID();
            String newHost = r.host + "-rebound";
            Backend b = t.ownBackend();
            t.rebind(attempt, oldInst, oldHost, newInst, newHost, "former host verified isolated (scratch)");
            String receipt = lastMatch(r.log, RECEIPT);
            t.crashForTest();
            r.installation = newInst;
            r.host = newHost;
            MaintenanceTool t2 = r.tool();
            Recovery rec = t2.recovery();
            Decision decided = t2.classifyStateTransition(b, UUID.fromString(receipt), "REBIND", attempt, "OFFLINE", "OFFLINE", CONFIRM_MS);
            entry(t2);
            UUID a2 = t2.m6Offline();
            String second;
            try {
                t2.rebind(a2, oldInst, oldHost, newInst, newHost, "second rebind");
                second = "SECOND REBIND COMMITTED";
            } catch (MaintenanceTool.Refused refused) {
                second = "second rebind refused";
            }
            exit(t2, r, a2, r.w.seed(), digests);
            int rebinds = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'REBIND'");
            String fin = r.read("SELECT mode || '/' || host_id FROM gas.installation_state");
            boolean ok = decided == Decision.COMMITTED && rec == Recovery.INSIDE_ATTEMPT && rebinds == 1 && fin.equals("READY/" + newHost)
                    && second.equals("second rebind refused");
            return new Branch("REBIND", "crash-before-READY", true, "n/a (committed before the crash)", null, decided,
                    "re-entry read " + rec + "; " + second + "; REBIND receipts " + rebinds + "; final " + fin, ok, "");
        }
    }

    private void caseJ() throws Exception {
        record("(j)", List.of(stateTransition("READY", "terminate"), stateTransition("READY", "release")),
                "unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone");
    }

    // ---- (h) bootstrap ------------------------------------------------------------------------------------------------

    private void caseH() throws Exception {
        List<Branch> out = new ArrayList<>();
        out.add(bootstrapPath());
        out.add(seedInDoubt("terminate"));
        out.add(seedInDoubt("release"));
        out.add(archiveInitializedInDoubt("terminate"));
        out.add(archiveInitializedInDoubt("release"));
        record("(h)", out, "bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at "
                + "B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal");
    }

    private GatebFlyway.Seed seedFor(Rig r, UUID attempt) {
        return new GatebFlyway.Seed(r.installation, r.host, attempt, UUID.randomUUID(), "TEST-ONLY bootstrap control migration (Proof 1)");
    }

    private CoreServices core(MaintenanceTool t) {
        return CoreServices.create(t.dataSource(), new VolumeRoots(Map.of()), Clock.systemUTC(), new PasswordHasher(4));
    }

    /** B-1..B-6 with a crash during B-3, a crash after B-4 and an interrupted B-5 write. */
    private Branch bootstrapPath() throws Exception {
        try (Rig r = new Rig("h-path", true, "0020")) {
            List<String> notes = new ArrayList<>();
            Path config = r.dir.resolve("installation.conf");
            UUID attempt = UUID.randomUUID();
            GatebFlyway.Seed seed = seedFor(r, attempt);
            MaintenanceTool t = r.tool();
            notes.add("M-1 " + t.m1Bind());
            t.m2Freeze();
            t.m3CloseAdmission();
            t.m4ExcludeProducers();
            t.m5Drain(t.dataSourceBackends(), 10_000);
            t.migrate(seed, "0022");
            t.crashForTest(); // crash during B-3 with some migrations committed
            MaintenanceTool t2 = r.tool();
            notes.add("re-entry " + t2.recovery() + " M-1 " + t2.m1Bind());
            t2.m2Freeze();
            t2.m3CloseAdmission();
            t2.m4ExcludeProducers();
            t2.m5Drain(t2.dataSourceBackends(), 10_000);
            t2.migrate(seed, null); // validated prefix, then the control migration with SEED (attempt A)
            UUID archive = t2.bootstrapInitialize(attempt, core(t2), "Gate B bootstrap (manufactured)");
            t2.crashForTest(); // crash after B-4, before B-5
            Files.writeString(config, "archive.expectedId=" + archive.toString().substring(0, 13), StandardCharsets.UTF_8); // interrupted B-5
            MaintenanceTool t3 = r.tool();
            notes.add("re-entry " + t3.recovery() + "; configured expected ID readable " + MaintenanceTool.configuredExpectedId(config).isPresent());
            t3.m1Bind();
            t3.m2Freeze();
            t3.m3CloseAdmission();
            t3.m4ExcludeProducers();
            t3.m5Drain(t3.dataSourceBackends(), 10_000);
            UUID written = t3.b5Recover(config, attempt);
            String secondB4;
            try {
                t3.bootstrapInitialize(attempt, core(t3), "second initialization");
                secondB4 = "SECOND ARCHIVE ID MINTED";
            } catch (RuntimeException refused) {
                secondB4 = "second B-4 refused (" + refused.getMessage() + ")";
            }
            t3.close();
            r.expected = MaintenanceTool.configuredExpectedId(config).orElse(null);
            MaintenanceTool t4 = r.tool();
            notes.add("B-6 M-1 " + t4.m1Bind());
            t4.m2Freeze();
            t4.m3CloseAdmission();
            t4.m4ExcludeProducers();
            t4.m5Drain(t4.dataSourceBackends(), 10_000);
            UUID a4 = t4.m6Offline();
            exit(t4, r, a4, seed, new ArrayList<>());
            int archives = r.count("SELECT count(*) FROM gas.archive_instance");
            int initReceipts = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'ARCHIVE_INITIALIZED'");
            int seeds = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'SEED'");
            String mode = r.read("SELECT mode FROM gas.installation_state");
            boolean ok = archives == 1 && initReceipts == 1 && seeds == 1 && written.equals(archive) && a4.equals(attempt)
                    && "READY".equals(mode) && secondB4.startsWith("second B-4 refused") && archive.equals(r.expected);
            String after = String.join("; ", notes) + "; B-5 recovered from the receipt " + written.equals(archive) + "; " + secondB4
                    + "; archive rows " + archives + ", ARCHIVE_INITIALIZED " + initReceipts + ", SEED " + seeds + "; final " + mode;
            ctx.cases().evidence().event("Proof 1 (h) path", Map.of("toolLog", r.log, "after", after));
            return new Branch("bootstrap", "path", true, "n/a", null, null, after, ok, "");
        }
    }

    /** B-3 control migration COMMIT unknown, backend alive (SEED kind). */
    private Branch seedInDoubt(String branch) throws Exception {
        try (Rig r = new Rig("seed-" + branch, true, "0025")) {
            r.w.installCommitBarrier("flyway_schema_history", "version");
            UUID attempt = UUID.randomUUID();
            GatebFlyway.Seed seed = seedFor(r, attempt);
            MaintenanceTool t = r.tool();
            t.m1Bind();
            t.m2Freeze();
            t.m3CloseAdmission();
            t.m4ExcludeProducers();
            t.m5Drain(t.dataSourceBackends(), 10_000);
            InDoubt d2 = inDoubt(r, t, "flyway_schema_history", "9002", () -> t.migrate(seed, null),
                    "SELECT (SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'installation_state') || ' installation_state tables'");
            if (!d2.established()) {
                return new Branch("SEED", branch, false, d2.freshRead(), null, null, "", false, d2.clientSaw());
            }
            MaintenanceTool t1 = t;
            Backend held = d2.backend();
            MaintenanceTool t2 = r.tool();
            t2.terminateToConfirm(false);
            for (Backend b : t1.dataSourceBackends()) {
                if (!b.equals(held)) {
                    t2.confirmAbsent(b, 2_000);
                }
            }
            Decision whileAlive = t2.classifySeed(held, attempt, "9002", 2_000);
            Decision decided;
            if ("release".equals(branch)) {
                releaseAndAwaitEnd(r, d2);
                decided = t2.classifySeed(held, attempt, "9002", CONFIRM_MS);
            } else {
                t2.terminateToConfirm(true);
                decided = t2.classifySeed(held, attempt, "9002", CONFIRM_MS);
                d2.hold().close();
            }
            r.w.disarmCommits();
            t2.close();
            MaintenanceTool t3 = r.tool();
            Recovery rec = t3.recovery();
            t3.m1Bind();
            t3.m2Freeze();
            t3.m3CloseAdmission();
            t3.m4ExcludeProducers();
            t3.m5Drain(t3.dataSourceBackends(), 10_000);
            if (decided == Decision.NOT_COMMITTED) {
                t3.migrate(seed, null); // rerun
            }
            t3.close();
            int seeds = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'SEED'");
            String row = r.read("SELECT mode || '/' || maintenance_attempt_id FROM gas.installation_state");
            Decision expected = "release".equals(branch) ? Decision.COMMITTED : Decision.NOT_COMMITTED;
            Recovery expectedRec = decided == Decision.COMMITTED ? Recovery.INSIDE_ATTEMPT : Recovery.PRE_TABLE;
            boolean ok = whileAlive == Decision.UNDECIDED_BACKEND_PRESENT && decided == expected && seeds == 1
                    && row.equals("OFFLINE/" + attempt) && rec == expectedRec;
            String parts = r.read("SELECT (SELECT count(*) FROM gas.flyway_schema_history WHERE version = '9002' AND success) || ' history rows, '"
                    + " || (SELECT count(*) FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'installation_state') || ' installation_state tables'");
            String after = "after the decision: " + parts + "; re-entry read " + rec + "; SEED receipts " + seeds + "; installation_state " + row
                    + (decided == Decision.REFUSE ? " — REFUSE because the SEED transaction committed without its Flyway history row "
                    + "(history in a separate transaction; GAS-GB-PREP-010)" : "");
            ctx.cases().evidence().event("Proof 1 SEED " + branch, Map.of("toolLog", r.log, "after", after));
            return new Branch("SEED", branch, true, d2.freshRead(), whileAlive, decided, after, ok, "expected " + expected);
        }
    }

    /** B-4 COMMIT unknown, backend alive (ARCHIVE_INITIALIZED kind). */
    private Branch archiveInitializedInDoubt(String branch) throws Exception {
        try (Rig r = new Rig("init-" + branch, true, "0025")) {
            UUID attempt = UUID.randomUUID();
            GatebFlyway.Seed seed = seedFor(r, attempt);
            MaintenanceTool t = r.tool();
            t.m1Bind();
            t.m2Freeze();
            t.m3CloseAdmission();
            t.m4ExcludeProducers();
            t.m5Drain(t.dataSourceBackends(), 10_000);
            t.migrate(seed, null);
            r.w.installCommitBarrier("gateb_maintenance_receipt", "kind");
            CoreServices core = core(t);
            InDoubt d = inDoubt(r, t, "gateb_maintenance_receipt", "ARCHIVE_INITIALIZED",
                    () -> t.bootstrapInitialize(attempt, core, "Gate B bootstrap (manufactured)"),
                    "SELECT count(*) || ' archive rows' FROM gas.archive_instance");
            if (!d.established()) {
                return new Branch("ARCHIVE_INITIALIZED", branch, false, d.freshRead(), null, null, "", false, d.clientSaw());
            }
            MaintenanceTool t2 = r.tool();
            t2.terminateToConfirm(false);
            Decision whileAlive = t2.classifyArchiveInitialized(d.backend(), attempt, 2_000);
            Decision decided;
            if ("release".equals(branch)) {
                releaseAndAwaitEnd(r, d);
                decided = t2.classifyArchiveInitialized(d.backend(), attempt, CONFIRM_MS);
            } else {
                t2.terminateToConfirm(true);
                decided = t2.classifyArchiveInitialized(d.backend(), attempt, CONFIRM_MS);
                d.hold().close();
            }
            r.w.disarmCommits();
            t2.close();
            MaintenanceTool t3 = r.tool();
            t3.m1Bind();
            t3.m2Freeze();
            t3.m3CloseAdmission();
            t3.m4ExcludeProducers();
            t3.m5Drain(t3.dataSourceBackends(), 10_000);
            String retry;
            if (decided == Decision.NOT_COMMITTED) {
                t3.bootstrapInitialize(attempt, core(t3), "Gate B bootstrap (manufactured, retry)");
                retry = "B-4 retried once";
            } else {
                try {
                    t3.bootstrapInitialize(attempt, core(t3), "second initialization");
                    retry = "SECOND ARCHIVE ID MINTED";
                } catch (RuntimeException refused) {
                    retry = "B-4 not repeated (refused: " + refused.getMessage() + ")";
                }
            }
            t3.close();
            int archives = r.count("SELECT count(*) FROM gas.archive_instance");
            int receipts = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'ARCHIVE_INITIALIZED'");
            Decision expected = "release".equals(branch) ? Decision.COMMITTED : Decision.NOT_COMMITTED;
            boolean ok = whileAlive == Decision.UNDECIDED_BACKEND_PRESENT && decided == expected && archives == 1 && receipts == 1
                    && !retry.startsWith("SECOND");
            String after = retry + "; archive rows " + archives + ", ARCHIVE_INITIALIZED receipts " + receipts;
            ctx.cases().evidence().event("Proof 1 ARCHIVE_INITIALIZED " + branch, Map.of("toolLog", r.log, "after", after));
            return new Branch("ARCHIVE_INITIALIZED", branch, true, d.freshRead(), whileAlive, decided, after, ok, "expected " + expected);
        }
    }

    // ---- (i) crash points ------------------------------------------------------------------------------------------

    private void caseI() throws Exception {
        List<Branch> out = new ArrayList<>();
        for (String point : List.of("after M-2", "after M-3", "after M-6", "after X-2", "during X-3 after (a)",
                "during X-3 after (b)", "during X-3 after (c)", "during X-3 (d) before the entry record closes")) {
            out.add(crashAt(point));
        }
        record("(i)", out, "crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6)");
    }

    private Branch crashAt(String point) throws Exception {
        try (Rig r = new Rig("i", false, null)) {
            List<String> digests = new ArrayList<>();
            String before = r.read("SELECT maintenance_attempt_id FROM gas.installation_state");
            MaintenanceTool t = r.tool();
            t.m1Bind();
            t.m2Freeze();
            Recovery expected = Recovery.AFTER_M2;
            UUID attempt = null;
            if (!point.equals("after M-2")) {
                t.m3CloseAdmission();
                expected = Recovery.AFTER_M3;
                if (!point.equals("after M-3")) {
                    t.m4ExcludeProducers();
                    t.m5Drain(List.of(), 10_000);
                    attempt = t.m6Offline();
                    expected = Recovery.INSIDE_ATTEMPT;
                    if (!point.equals("after M-6")) {
                        byte[] dg = t.x1Validate(r.dir.resolve("x1.txt"), r.w.seed());
                        digests.add(HexFormat.of().formatHex(dg));
                        t.x2Ready(attempt, dg);
                        expected = Recovery.AFTER_X2;
                        if (point.contains("(a)") || point.contains("(b)") || point.contains("(c)") || point.contains("(d)")) {
                            t.x3a();
                        }
                        if (point.contains("(b)") || point.contains("(c)") || point.contains("(d)")) {
                            t.x3b();
                        }
                        if (point.contains("(c)") || point.contains("(d)")) {
                            t.x3c();
                        }
                        if (point.contains("(d)")) {
                            ServiceFreeze.forThisHost(r.state).unfreeze(List.of()); // restoration done; entry record not yet closed
                        }
                    }
                }
            }
            t.crashForTest();
            MaintenanceTool t2 = r.tool();
            Map<String, Boolean> x3Before = t2.x3State();
            Recovery rec = t2.recovery();
            UUID used = null;
            switch (rec) {
                case AFTER_M2, INSIDE_ATTEMPT -> {
                    entry(t2);
                    used = t2.m6Offline();
                    exit(t2, r, used, r.w.seed(), digests);
                }
                case AFTER_M3 -> {
                    t2.m1Bind();
                    t2.m4ExcludeProducers();
                    t2.m5Drain(List.of(), 10_000);
                    used = t2.m6Offline();
                    exit(t2, r, used, r.w.seed(), digests);
                }
                case AFTER_X2 -> {
                    t2.m4ExcludeProducers();
                    Map<String, Boolean> s = t2.x3State();
                    if (!s.get("a")) {
                        t2.x3a();
                    }
                    if (!s.get("b")) {
                        t2.x3b();
                    }
                    if (!s.get("c")) {
                        t2.x3c();
                    }
                    t2.x3d();
                    t2.close();
                }
                default -> t2.close();
            }
            Map<String, Boolean> x3After = r.tool().x3State();
            int readyForAttempt = attempt == null ? 0 : r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'READY' AND attempt_id = '" + attempt + "'");
            int enterOffline = r.count("SELECT count(*) FROM gas.gateb_maintenance_receipt WHERE kind = 'ENTER_OFFLINE'");
            String fin = r.read("SELECT mode || '/' || maintenance_attempt_id FROM gas.installation_state");
            boolean validated = readyDigestsValidated(r, digests);
            boolean newAttemptAfterM3 = rec != Recovery.AFTER_M3 || (used != null && !used.toString().equals(before));
            boolean reusedInside = rec != Recovery.INSIDE_ATTEMPT || (used != null && used.equals(attempt));
            boolean notReplayed = rec != Recovery.AFTER_X2 || readyForAttempt == 1;
            boolean ok = rec == expected && fin.startsWith("READY/") && validated && newAttemptAfterM3 && reusedInside && notReplayed
                    && !x3After.containsValue(false) && enterOffline == 1;
            String after = "re-entry read " + rec + " (X-3 state " + x3Before + "); attempt " + (used == null ? "unchanged" : used)
                    + "; ENTER_OFFLINE receipts " + enterOffline + "; READY receipts for the crashed attempt " + readyForAttempt
                    + "; final " + fin + " X-3 " + x3After + "; every READY digest validated " + validated;
            ctx.cases().evidence().event("Proof 1 (i) " + point, Map.of("toolLog", r.log, "after", after));
            return new Branch("crash", point, true, "n/a", null, null, after, ok, "expected " + expected);
        }
    }

    // ---- (n) MIGRATED receipt absent ---------------------------------------------------------------------------------

    private void caseN() throws Exception {
        List<Branch> out = new ArrayList<>();
        for (String variant : List.of("after the last migration commit", "after an intermediate commit", "mismatching MIGRATED receipt")) {
            try (Rig r = new Rig("n", false, null)) {
                r.extra = List.of(GatebFlyway.proof1eLocation(ctx.repositoryRoot()));
                MaintenanceTool t = r.tool();
                entry(t);
                UUID attempt = t.m6Offline();
                String start = t.currentVersion();
                t.migrate(r.w.seed(), variant.startsWith("after an intermediate") ? "9004" : null);
                List<Backend> attempting = t.dataSourceBackends();
                t.crashForTest(); // before the aggregate MIGRATED receipt
                if (variant.startsWith("mismatching")) {
                    try (Connection a = r.w.connect(r.w.admin(), r.w.database(), "harness-forges-receipt"); PreparedStatement p = a.prepareStatement("""
                            INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, reconciled, start_version, final_version,
                                database_identity, operator_principal, recorded_statements)
                            VALUES (gen_random_uuid(), ?, 'MIGRATED', false, ?, '9006', 'x', 'harness', 'TEST-ONLY mismatching receipt (negative)')""")) {
                        p.setObject(1, attempt);
                        p.setString(2, start);
                        p.executeUpdate();
                    }
                }
                MaintenanceTool t2 = r.tool();
                boolean gone = true;
                for (Backend b : attempting) {
                    gone &= t2.confirmAbsent(b, CONFIRM_MS);
                }
                entry(t2);
                UUID a2 = t2.m6Offline();
                String rec1 = t2.reconcileMigrated(a2, start, r.w.seed());
                String continued = "none";
                if (variant.startsWith("after an intermediate")) {
                    t2.migrate(r.w.seed(), null);
                    t2.migratedReceipt(a2, start, false);
                    continued = "continued to " + t2.currentVersion() + " and wrote the ordinary MIGRATED receipt";
                }
                exit(t2, r, a2, r.w.seed(), new ArrayList<>());
                String receipts = r.read("SELECT string_agg(final_version || ':' || reconciled, ',' ORDER BY at) FROM gas.gateb_maintenance_receipt WHERE kind = 'MIGRATED'");
                String top = r.read("SELECT max(version) FROM gas.flyway_schema_history WHERE success");
                boolean ok = gone && a2.equals(attempt) && "9005".equals(top) && switch (variant) {
                    case "after the last migration commit" -> receipts.equals("9005:true");
                    case "after an intermediate commit" -> receipts.equals("9004:true,9005:false");
                    default -> receipts.equals("9006:false,9005:true") && rec1.contains("not accepted: [") && rec1.contains("9006");
                };
                String after = "attempting backends confirmed gone " + gone + "; " + rec1 + "; " + continued + "; MIGRATED receipts " + receipts
                        + "; history top " + top;
                ctx.cases().evidence().event("Proof 1 (n) " + variant, Map.of("toolLog", r.log, "after", after));
                out.add(new Branch("MIGRATED", variant, true, "n/a", null, null, after, ok, ""));
            }
        }
        record("(n)", out, "history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted");
    }

    // ---- (o) by kind --------------------------------------------------------------------------------------------------

    private void caseO() throws Exception {
        List<Branch> out = new ArrayList<>();
        out.add(seedInDoubt("terminate"));
        out.add(seedInDoubt("release"));
        out.add(archiveInitializedInDoubt("terminate"));
        out.add(archiveInitializedInDoubt("release"));
        for (String kind : List.of("ENTER_OFFLINE", "REBIND", "READY")) {
            out.add(stateTransition(kind, "terminate"));
            out.add(stateTransition(kind, "release"));
        }
        out.add(modeAloneIsNotSuccess());
        record("(o)", out, "unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact "
                + "receipt; success never identified from the mode alone");
    }

    /** Negative: the singleton shows the new mode but the exact receipt is absent, or another attempt's receipt exists: REFUSE. */
    private Branch modeAloneIsNotSuccess() throws Exception {
        try (Rig r = new Rig("o-neg", false, null)) {
            UUID forgedAttempt = UUID.randomUUID();
            try (Connection a = r.w.connect(r.w.admin(), r.w.database(), "harness-sets-mode"); Statement s = a.createStatement()) {
                s.execute("UPDATE gas.installation_state SET mode = 'OFFLINE', maintenance_attempt_id = '" + forgedAttempt + "'");
            }
            MaintenanceTool t = r.tool();
            Backend gone = new Backend(-1, "1970-01-01 00:00:00+00");
            Decision modeOnly = t.classifyStateTransition(gone, UUID.randomUUID(), "ENTER_OFFLINE", forgedAttempt, "READY", "OFFLINE", 1_000);
            try (Connection a = r.w.connect(r.w.admin(), r.w.database(), "harness-other-receipt"); Statement s = a.createStatement()) {
                s.execute("INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, old_mode, new_mode, old_attempt_id, "
                        + "database_identity, operator_principal, recorded_statements) VALUES (gen_random_uuid(), '" + forgedAttempt
                        + "', 'ENTER_OFFLINE', 'READY', 'OFFLINE', gen_random_uuid(), 'x', 'harness', 'TEST-ONLY other receipt (negative)')");
            }
            Decision otherReceipt = t.classifyStateTransition(gone, UUID.randomUUID(), "ENTER_OFFLINE", forgedAttempt, "READY", "OFFLINE", 1_000);
            t.close();
            boolean ok = modeOnly == Decision.REFUSE && otherReceipt == Decision.REFUSE;
            return new Branch("negative", "mode alone / another receipt", true, "n/a", null, null,
                    "new mode without the exact receipt: " + modeOnly + "; another receipt of the attempt: " + otherReceipt, ok, "expected REFUSE twice");
        }
    }

    // ---- recording ----------------------------------------------------------------------------------------------------

    private void record(String id, List<Branch> branches, String what) throws Exception {
        boolean invalid = branches.stream().anyMatch(b -> !b.established());
        boolean fail = branches.stream().anyMatch(b -> b.established() && !b.ok());
        List<String> lines = branches.stream().map(Branch::line).toList();
        id = id + variant;
        ctx.cases().evidence().event("Proof 1 " + id, Map.of("branches", lines));
        Outcome o = fail ? Outcome.FAIL : invalid ? Outcome.INVALID : Outcome.PASS;
        ctx.cases().record(item, id, o, (GatebFlyway.mode() == GatebFlyway.Mode.SINGLE_CONNECTION ? "[adopted D-2 single-connection] " : "[BASELINE DIAGNOSTIC] ") + what + (invalid ? " [INVALID: backend held alive not established in "
                + branches.stream().filter(b -> !b.established()).map(b -> b.kind() + "/" + b.branch()).toList() + "]" : "")
                + " :: " + String.join(" | ", lines) + " (receipts: OD-5 dedicated-table stand-in)");
    }

    static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }
}
