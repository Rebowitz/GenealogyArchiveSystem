package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.fence.FileIdentity;
import gateb.maint.MaintenanceTool;
import gateb.maint.ServiceFreeze;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * TEST-ONLY Proof 1 runner (plan §5.6; contract §6, §7, §12): the exclusive maintenance boundary, driven through the
 * maintenance-tool prototype ({@link MaintenanceTool}) as the <b>administrative role</b>. Receipts use the OD-5
 * dedicated-table stand-in (D4-37 AU-5): results that depend on the representation are marked.
 * <p>
 * Implemented cases: (c) orphan runtime backend in an open transaction drained at M-5 and confirmed absent, its work
 * never committed; (d) a prepared transaction refuses M-5 and is never resolved automatically; (l) role capability
 * negatives (runtime refused, admin completes); (m) wrong archive, wrong host, missing and replaced fence object each
 * refuse before migration, termination or binding change. Every other case is recorded NOT RUN by the dispatcher.
 * The fence object here lives in a per-run directory: the fence's protected-directory property is P2's subject.
 * No services are installed in these cases (the freeze list is empty); service freezing is exercised in (g), not yet
 * implemented. The independent observer connects to the {@code postgres} database only (plan §4.5 placement).
 */
public final class Proof1Runner implements ItemRunner {

    private Context ctx;

    @Override
    public String item() {
        return "Proof 1";
    }

    @Override
    public void run(Context context) throws Exception {
        ctx = context;
        ItemRunner.guarded(ctx, item(), List.of("(c)"), this::caseC);
        ItemRunner.guarded(ctx, item(), List.of("(d)"), this::caseD);
        ItemRunner.guarded(ctx, item(), List.of("(l)"), this::caseL);
        ItemRunner.guarded(ctx, item(), List.of("(m)"), this::caseM);
        new Proof1Recovery(ctx, item()).run();
        new Proof1Services(ctx, item()).run();
        new Proof1Installer(ctx, item()).run(); // D4-40 FP-04 (Linux unit layout, installer, exclusion, restoration)
    }

    private record Rig(ScratchWorld w, ScratchApp app, Path dir, MaintenanceTool.Config cfg, UUID archive) implements AutoCloseable {
        @Override
        public void close() {
            app.close();
            w.close();
        }
    }

    private Rig rig(String label) throws Exception {
        Path dir = Files.createTempDirectory("gateb-p1-" + label).toRealPath(); // canonical (Windows 8.3 temp paths)
        ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence());
        ScratchApp app = ScratchApp.create(w, dir, 2);
        UUID archive;
        try (Connection c = w.connect(w.admin(), w.database(), "harness-reads-archive");
             Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT archive_id FROM gas.archive_instance")) {
            rs.next();
            archive = rs.getObject(1, UUID.class);
        }
        Path fence = Files.createDirectories(dir.resolve("fence")).resolve("installation.fence");
        FileIdentity.provision(fence);
        MaintenanceTool.Config cfg = new MaintenanceTool.Config(w.seed().installationId(), w.seed().hostId(), archive,
                w.runtime().name(), fence, FileIdentity.anchorFor(fence), ctx.repositoryRoot(), "gateb-proof1-operator", List.of());
        return new Rig(w, app, dir, cfg, archive);
    }

    private MaintenanceTool tool(Rig r, Connection admin, List<String> log) throws SQLException {
        return new MaintenanceTool(admin, r.w().dataSource(r.w().admin()), r.cfg(),
                ServiceFreeze.forThisHost(r.dir().resolve("tool-state")), log::add);
    }

    private boolean presentByObserver(ScratchWorld w, int pid) throws SQLException {
        try (Connection o = w.observerOnPostgres(); PreparedStatement p = o.prepareStatement("SELECT count(*) FROM pg_stat_activity WHERE pid = ?")) {
            p.setInt(1, pid);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1) == 1;
            }
        }
    }

    private boolean runtimeLoginRefused(ScratchWorld w) {
        try (Connection c = w.dataSource(w.runtime()).getConnection()) {
            return false;
        } catch (SQLException e) {
            return true;
        }
    }

    private String batchNote(ScratchWorld w, UUID batch) throws SQLException {
        try (Connection c = w.connect(w.admin(), w.database(), "harness-reads-note");
             PreparedStatement p = c.prepareStatement("SELECT coalesce(note, '') FROM gas.file_upload_batch WHERE batch_id = ?")) {
            p.setObject(1, batch);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    /** (c) An orphan runtime backend in an open transaction is drained at M-5, confirmed absent, never committed. */
    private void caseC() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> log = new ArrayList<>();
        try (Rig r = rig("c")) {
            UUID batch = r.app().newBatch();
            Connection orphan = r.w().connect(r.w().runtime(), r.w().database(), "orphan-runtime");
            orphan.setAutoCommit(false);
            try (PreparedStatement p = orphan.prepareStatement("UPDATE gas.file_upload_batch SET note = 'orphan-uncommitted' WHERE batch_id = ?")) {
                p.setObject(1, batch);
                p.executeUpdate();
            }
            int orphanPid = VrRunner.pid(orphan);
            r.app().ds.close(); // the harness's own runtime pool is closed; the orphan is the only runtime backend
            boolean loginRefused;
            boolean orphanGone;
            List<MaintenanceTool.Backend> drained;
            try (Connection admin = r.w().connect(r.w().admin(), r.w().database(), "maintenance-tool")) {
                MaintenanceTool t = tool(r, admin, log);
                e.put("M-1", String.valueOf(t.m1Bind()));
                t.m2Freeze();
                t.m3CloseAdmission();
                t.m4ExcludeProducers();
                drained = t.m5Drain(List.of(), 10_000);
                orphanGone = !presentByObserver(r.w(), orphanPid);
                UUID attempt = t.m6Offline();
                loginRefused = runtimeLoginRefused(r.w());
                e.put("noteDuringOffline", batchNote(r.w(), batch));
                byte[] digest = t.x1Validate(r.dir().resolve("x1-report.txt"), r.w().seed());
                t.x2Ready(attempt, digest);
                t.x3Reopen();
                e.put("actualStateAfter", t.actualState());
                t.close();
            }
            try {
                orphan.close();
            } catch (SQLException ignored) {
                // terminated
            }
            boolean drainedOrphan = drained.stream().anyMatch(b -> b.pid() == orphanPid);
            boolean notCommitted = !"orphan-uncommitted".equals(batchNote(r.w(), batch));
            e.put("orphanPid", orphanPid);
            e.put("drained", drained.toString());
            e.put("orphanAbsentAfterDrain", orphanGone);
            e.put("runtimeLoginRefusedDuringOffline", loginRefused);
            e.put("orphanWorkCommitted", !notCommitted);
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (c)", e);
            ctx.cases().record(item(), "(c)", drainedOrphan && orphanGone && notCommitted && loginRefused ? Outcome.PASS : Outcome.FAIL,
                    "orphan backend " + orphanPid + " drained " + drainedOrphan + ", confirmed absent " + orphanGone
                            + "; its update never committed " + notCommitted + "; runtime login refused during OFFLINE " + loginRefused
                            + "; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)");
        }
    }

    /** (d) A prepared transaction refuses M-5 and is never resolved automatically. */
    private void caseD() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> log = new ArrayList<>();
        try (Rig r = rig("d")) {
            String settingMax;
            try (Connection s = r.w().superConnection(r.w().database()); Statement st = s.createStatement();
                 ResultSet rs = st.executeQuery("SHOW max_prepared_transactions")) {
                rs.next();
                settingMax = rs.getString(1);
            }
            e.put("max_prepared_transactions", settingMax);
            if ("0".equals(settingMax)) {
                ctx.cases().record(item(), "(d)", Outcome.INVALID, "max_prepared_transactions = 0 (plan §4.4 requires non-zero for (d))");
                return;
            }
            UUID batch = r.app().newBatch();
            String gid = "gateb-d-" + UUID.randomUUID();
            try (Connection rt = r.w().connect(r.w().runtime(), r.w().database(), "runtime-prepares")) {
                rt.setAutoCommit(false);
                try (PreparedStatement p = rt.prepareStatement("UPDATE gas.file_upload_batch SET note = 'prepared' WHERE batch_id = ?")) {
                    p.setObject(1, batch);
                    p.executeUpdate();
                }
                try (Statement st = rt.createStatement()) {
                    st.execute("PREPARE TRANSACTION '" + gid + "'");
                }
                rt.setAutoCommit(true);
            }
            r.app().ds.close();
            String refusal = "none";
            try (Connection admin = r.w().connect(r.w().admin(), r.w().database(), "maintenance-tool")) {
                MaintenanceTool t = tool(r, admin, log);
                t.m1Bind();
                t.m2Freeze();
                t.m3CloseAdmission();
                t.m4ExcludeProducers();
                try {
                    t.m5Drain(List.of(), 10_000);
                } catch (MaintenanceTool.Refused ex) {
                    refusal = ex.getMessage();
                }
                t.x3Reopen(); // the tool stopped; the harness restores admission for cleanup
                t.close();
            }
            boolean stillPrepared;
            try (Connection s = r.w().superConnection(r.w().database()); PreparedStatement p = s.prepareStatement(
                    "SELECT count(*) FROM pg_prepared_xacts WHERE gid = ?")) {
                p.setString(1, gid);
                try (ResultSet rs = p.executeQuery()) {
                    rs.next();
                    stillPrepared = rs.getInt(1) == 1;
                }
                try (Statement st = s.createStatement()) {
                    st.execute("ROLLBACK PREPARED '" + gid + "'"); // harness cleanup, after the observation
                }
            }
            e.put("refusal", refusal);
            e.put("stillPreparedAfterRefusal", stillPrepared);
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (d)", e);
            ctx.cases().record(item(), "(d)", refusal.contains("prepared transaction") && stillPrepared ? Outcome.PASS : Outcome.FAIL,
                    "M-5: " + refusal + "; prepared transaction still present afterwards (never resolved automatically): " + stillPrepared);
        }
    }

    /** (l) Role capability negatives: runtime refused for the tool's writes; admin (non-superuser) completes. */
    private void caseL() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        try (Rig r = rig("l")) {
            Map<String, String> runtime = new LinkedHashMap<>();
            try (Connection rt = r.w().connect(r.w().runtime(), r.w().database(), "runtime-negatives")) {
                runtime.put("M-6 CAS on installation_state", VrRunner.attempt(rt, "UPDATE gas.installation_state SET mode = 'OFFLINE'").toString());
                runtime.put("receipt insert", VrRunner.attempt(rt, "INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, "
                        + "archive_id, database_identity, operator_principal, recorded_statements) VALUES (gen_random_uuid(), "
                        + "gen_random_uuid(), 'ARCHIVE_INITIALIZED', gen_random_uuid(), 'x', 'x', 'x')").toString());
                runtime.put("migration DDL", VrRunner.attempt(rt, "CREATE TABLE gas.gateb_p1_probe (x int)").toString());
                runtime.put("M-3 NOLOGIN of itself", VrRunner.attempt(rt, "ALTER ROLE \"" + r.w().runtime().name() + "\" NOLOGIN").toString());
            }
            boolean allRefused = runtime.values().stream().allMatch(v -> v.contains("ok=false"));
            r.app().ds.close();
            List<String> log = new ArrayList<>();
            boolean adminCompleted;
            String adminSuper;
            try (Connection admin = r.w().connect(r.w().admin(), r.w().database(), "maintenance-tool")) {
                adminSuper = VrRunner.scalar(admin, "SELECT rolsuper::text FROM pg_roles WHERE rolname = current_user");
                MaintenanceTool t = tool(r, admin, log);
                t.m1Bind();
                t.m2Freeze();
                t.m3CloseAdmission();
                t.m4ExcludeProducers();
                t.m5Drain(List.of(), 10_000);
                UUID attempt = t.m6Offline();
                byte[] digest = t.x1Validate(r.dir().resolve("x1-report.txt"), r.w().seed());
                t.x2Ready(attempt, digest);
                t.x3Reopen();
                adminCompleted = true;
                t.close();
            }
            e.put("runtime", runtime);
            e.put("adminRolsuper", adminSuper);
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (l)", e);
            ctx.cases().record(item(), "(l)", allRefused && adminCompleted && "false".equals(adminSuper) ? Outcome.PASS : Outcome.FAIL,
                    "runtime refused: " + runtime + "; non-superuser admin completed M-1..M-6, X-1..X-3: " + adminCompleted);
        }
    }

    /** (m) Wrong archive, wrong host, missing and replaced fence object refuse before migration, termination or binding change. */
    private void caseM() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        for (String variant : List.of("wrong-archive", "wrong-host", "missing-fence", "replaced-fence")) {
            List<String> log = new ArrayList<>();
            try (Rig base = rig("m")) {
                MaintenanceTool.Config c = base.cfg();
                switch (variant) {
                    case "wrong-archive" -> c = new MaintenanceTool.Config(c.installationId(), c.hostId(), UUID.randomUUID(),
                            c.runtimeRole(), c.fenceObject(), c.fenceAnchor(), c.repositoryRoot(), c.operatorPrincipal(), c.services());
                    case "wrong-host" -> c = new MaintenanceTool.Config(c.installationId(), "gateb-wrong-host", c.expectedArchiveId(),
                            c.runtimeRole(), c.fenceObject(), c.fenceAnchor(), c.repositoryRoot(), c.operatorPrincipal(), c.services());
                    case "missing-fence" -> Files.delete(c.fenceObject());
                    default -> {
                        Path other = c.fenceObject().resolveSibling("other");
                        Files.writeString(other, "x");
                        Files.move(other, c.fenceObject(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
                Rig r = new Rig(base.w(), base.app(), base.dir(), c, base.archive());
                try (Connection canary = r.w().connect(r.w().runtime(), r.w().database(), "canary-runtime");
                     Connection admin = r.w().connect(r.w().admin(), r.w().database(), "maintenance-tool")) {
                    int canaryPid = VrRunner.pid(canary);
                    String versionBefore = VrRunner.scalar(admin, "SELECT max(version) FROM gas.flyway_schema_history WHERE success");
                    String bindingBefore = VrRunner.scalar(admin, "SELECT installation_id || '/' || host_id || '/' || mode FROM gas.installation_state");
                    MaintenanceTool t = tool(r, admin, log);
                    String refusal = "none";
                    try {
                        t.m1Bind();
                        t.m2Freeze();
                        t.m3CloseAdmission();
                        t.m4ExcludeProducers();
                        t.m5Drain(List.of(), 10_000);
                    } catch (MaintenanceTool.Refused ex) {
                        refusal = ex.getMessage();
                    }
                    boolean canaryAlive = presentByObserver(r.w(), canaryPid);
                    String versionAfter = VrRunner.scalar(admin, "SELECT max(version) FROM gas.flyway_schema_history WHERE success");
                    String bindingAfter = VrRunner.scalar(admin, "SELECT installation_id || '/' || host_id || '/' || mode FROM gas.installation_state");
                    try {
                        t.x3Reopen();
                    } catch (ServiceFreeze.RestorationFailedException noSnapshot) {
                        // Refused before M-2: nothing was frozen; the harness restores admission directly.
                        try (Statement st = admin.createStatement()) {
                            st.execute("ALTER ROLE \"" + r.w().runtime().name() + "\" LOGIN");
                        }
                    }
                    t.close();
                    String expectedStep = variant.endsWith("fence") ? "M-4" : "M-1";
                    boolean ok = refusal.startsWith(expectedStep) && canaryAlive && versionBefore.equals(versionAfter)
                            && bindingBefore.equals(bindingAfter);
                    e.put(variant, Map.of("refusal", refusal, "canaryAlive", canaryAlive, "versionUnchanged",
                            versionBefore.equals(versionAfter), "bindingUnchanged", bindingBefore.equals(bindingAfter), "toolLog", log));
                    if (!ok) {
                        fails.add(variant + ": " + refusal + " canaryAlive=" + canaryAlive);
                    }
                }
            }
        }
        ctx.cases().evidence().event("Proof 1 (m)", e);
        ctx.cases().record(item(), "(m)", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, fails.isEmpty()
                ? "wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, "
                + "termination (a runtime canary survived) or binding change" : String.join("; ", fails));
    }
}
