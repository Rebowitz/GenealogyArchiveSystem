package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.fo.FoAnalyzer;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Launched;
import gateb.run.RunMode.Outcome;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY F-O runner (plan §5.9 F-O): the token-owned O prefix is the first lock of every EDT, in PostgreSQL UUID
 * order; late discovery rolls back before any later business lock or mutation and rediscovers; zero 40P01 across the
 * contention schedules. Acquisition order comes from the subjects' recorded per-transaction statements
 * ({@code gateb.app.SqlTimeline}, plan §5.8 evidence rule (b)) analysed by {@link FoAnalyzer}, never from {@code pg_locks};
 * waits are corroborated by {@code pg_blocking_pids}. Application retries are disabled: every attempt is one command.
 * <ul>
 *   <li><b>paths</b>: receiving (token in the inserting transaction) and per-operation renewal; INGEST promotion;
 *       reclaim after a killed writer with the quarantine move and settlement of its partial copy; cancellation of a
 *       blocked operation whose uncommitted copy is not shown to be its own (the claim becomes an unresolved record U);
 *       the U release (an EDT); the receiver's own cleanup; recovery's {@code cleanStaging}; a destruction-shaped
 *       multi-operation prefix. A path the timeline does not show is listed, and the case is then INCONCLUSIVE.</li>
 *   <li><b>opposite</b>: two concurrent EDTs of one owner on overlapping operation sets, discovered in opposite order.</li>
 *   <li><b>renewal</b>: an EDT versus the receiver's single-row renewal of the same operation, both orders, each held
 *       by a server-side barrier or the EDT's own hold.</li>
 *   <li><b>stale-cas</b>: an EDT versus the token-free stale-RECEIVING abandonment CAS (T-7), both orders.</li>
 *   <li><b>late</b>: a claimant appears between the settlement's discovery and its EDT (the claim at the source changes
 *       hands while the mover is held at the Java seam before the rename); the EDT must roll back before any business
 *       lock or mutation and the rediscovered settlement must include it.</li>
 * </ul>
 * Fixtures set by the harness (not under test) are stated in the evidence: the BLOCKED state for the cancellation, the
 * aged lease for the stale CAS, the changed claim for late discovery.
 */
public final class FoRunner implements ItemRunner {

    private static final Duration T = Duration.ofSeconds(120);
    private static final int SIZE = 3 * (1 << 20) + 777;

    private Context ctx;

    @Override
    public String item() {
        return "F-O";
    }

    @Override
    public void run(Context context) throws Exception {
        ctx = context;
        ItemRunner.guarded(ctx, item(), List.of("paths"), this::paths);
        ItemRunner.guarded(ctx, item(), List.of("opposite"), this::opposite);
        ItemRunner.guarded(ctx, item(), List.of("renewal"), this::renewal);
        ItemRunner.guarded(ctx, item(), List.of("stale-cas"), this::staleCas);
        ItemRunner.guarded(ctx, item(), List.of("late"), this::late);
        ItemRunner.guarded(ctx, item(), List.of("cross-operation repair"), this::crossOperationRepair);
    }

    // ---- rig ---------------------------------------------------------------------------------------------------------

    private final class Rig implements AutoCloseable {
        final ScratchWorld w;
        final ScratchApp app;
        final Launcher launcher;
        final Path work;
        final List<Launched> subjects = new ArrayList<>();

        Rig(String label) throws Exception {
            Path tmp = Files.createTempDirectory("gateb-fo-" + label);
            work = Files.createDirectories(tmp.resolve("work"));
            launcher = new Launcher(work, null, null);
            w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence());
            app = ScratchApp.create(w, tmp, 4);
        }

        Launched subject(String name, Map<String, String> extra) throws Exception {
            Map<String, String> env = new LinkedHashMap<>();
            env.put("GATEB_DB_URL", w.jdbcUrl(w.database()));
            env.put("GATEB_DB_USER", w.runtime().name());
            env.put("GATEB_DB_PASSWORD", w.runtime().password());
            env.put("GATEB_INSTALLATION_ID", w.seed().installationId().toString());
            env.put("GATEB_HOST_ID", w.seed().hostId());
            env.put("GATEB_VOLUME_ID", app.volumeId.toString());
            env.put("GATEB_VOLUME_ROOT", app.volumeRoot.toString());
            env.put("GATEB_STAGING", app.staging.toString());
            env.put("GATEB_CACHE", app.cache.toString());
            env.put("GATEB_ACTOR_ID", app.editor.userId().toString());
            env.put("GATEB_ACTOR_NAME", app.editor.label());
            env.put("GATEB_ADMIN_ACTOR_ID", app.admin.userId().toString());
            env.put("GATEB_ADMIN_ACTOR_NAME", app.admin.label());
            env.put("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"); // accepted minimum PT1M: renewal every 5 s
            env.putAll(extra);
            Launched s = launcher.launchApp(name, env);
            subjects.add(s);
            return s;
        }

        Path timeline(Launched s) {
            return work.resolve(s.name + ".timeline");
        }

        Map<String, String> timelineEnv(String name) {
            return Map.of("GATEB_TIMELINE", work.resolve(name + ".timeline").toString());
        }

        @Override
        public void close() {
            for (Launched s : subjects) {
                try {
                    if (launcher.aliveByOs(s)) {
                        launcher.kill(s);
                    }
                } catch (Exception ignored) {
                    // cleanup
                }
            }
            app.close();
            w.close();
        }
    }

    private static String appName(Launched s) {
        return "genealogy-archive-gateb-" + s.name;
    }

    // ---- paths ---------------------------------------------------------------------------------------------------------

    private void paths() throws Exception {
        try (Rig r = new Rig("paths")) {
            Launched w1 = r.subject("W1fo", Map.of());
            Launched w2 = r.subject("W2fo", r.timelineEnv("W2fo"));
            Map<String, Object> e = new LinkedHashMap<>();
            // A killed writer leaves a partial copy: W2 reclaims, quarantines and settles it, and completes.
            UUID op1 = staged(r.launcher, w1, "fo-1");
            call(r.launcher, w1, "block DURING_COPY");
            r.launcher.send(w1, "process " + op1);
            r.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op1), T);
            r.launcher.kill(w1);
            e.put("w1Exit", r.launcher.confirmExit(w1, T).orElse("NOT CONFIRMED"));
            String r1 = "";
            for (int i = 0; i < 20 && !r1.contains("COMPLETED"); i++) {
                r1 = call(r.launcher, w2, "process " + op1); // ordinary worker passes, each recorded
                Thread.sleep(500);
            }
            e.put("reclaimAndSettle", r1);
            // An ordinary receive and promotion by W2.
            UUID op2 = staged(r.launcher, w2, "fo-2");
            e.put("promotion", call(r.launcher, w2, "process " + op2));
            // Cancellation of a blocked operation whose uncommitted copy is not shown to be its own, then the U release.
            Launched w3 = r.subject("W3fo", Map.of());
            UUID op3 = staged(r.launcher, w3, "fo-3");
            call(r.launcher, w3, "block DURING_COPY");
            r.launcher.send(w3, "process " + op3);
            r.launcher.awaitLine(w3.name, Pattern.compile("BLOCKED DURING_COPY op=" + op3), T);
            r.launcher.kill(w3);
            e.put("w3Exit", r.launcher.confirmExit(w3, T).orElse("NOT CONFIRMED"));
            foreignObjectAtTarget(r.w, r.app, op3);
            fixtureBlocked(r.w, op3);
            e.put("cancel", call(r.launcher, w2, "perform-cancel " + op3));
            UUID u = openUnresolved(r.w, op3);
            e.put("unresolved", String.valueOf(u));
            e.put("uRelease", u == null ? "no U record" : call(r.launcher, w2, "u-release " + u));
            // A destruction-shaped multi-operation prefix (discovered in descending order) by W2.
            UUID op4 = staged(r.launcher, w2, "fo-4");
            UUID op5 = staged(r.launcher, w2, "fo-5");
            call(r.launcher, w2, "reclaim-hold " + op4);
            call(r.launcher, w2, "reclaim-hold " + op5);
            List<UUID> two = sorted(op4, op5);
            e.put("multiPrefix", call(r.launcher, w2, "edt 30000 " + two.get(1) + "," + two.get(0) + " - go"));
            call(r.launcher, w2, "release-held");
            // A held receiving upload across at least two renewal periods, then an incomplete body: receiver cleanup.
            r.launcher.send(w2, "receive-hold fo-6 64");
            Thread.sleep(11_000);
            Files.writeString(r.work.resolve("W2fo.release-BODY"), "release");
            Thread.sleep(2000);
            e.put("recovery", call(r.launcher, w2, "recover"));
            r.launcher.send(w2, "halt");
            r.launcher.confirmExit(w2, T);

            List<String> lines = Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(lines);
            String all = String.join("\n", lines);
            Map<String, Boolean> paths = new LinkedHashMap<>();
            paths.put("receiving (token in the inserting transaction)", all.contains("INSERT INTO gas.file_operation"));
            paths.put("per-operation renewal", all.contains("SET receiver_alive_at = clock_timestamp() WHERE state = 'RECEIVING' AND operation_id = ?"));
            paths.put("INGEST promotion", all.contains("PROMOTING"));
            paths.put("quarantine move with settlement", all.contains("gas.quarantine"));
            paths.put("cancellation finalization", e.get("cancel").toString().contains("performed=true"));
            paths.put("U release", all.contains("UPDATE gas.unresolved_object SET status = 'RESOLVED', resolution = 'NOT_ARCHIVAL'"));
            paths.put("cleanStaging", all.toLowerCase().contains("staging_cleaned"));
            paths.put("destruction-shaped multi-operation prefix", v.classes().keySet().stream().anyMatch(k -> k.startsWith("EDT with O prefix (2 rows")));
            List<String> missing = paths.entrySet().stream().filter(x -> !x.getValue()).map(Map.Entry::getKey).toList();
            e.put("fixtures", "op " + op3 + ": a foreign object written at its planned target and the operation set BLOCKED by the "
                    + "harness before the cancellation (UNVERIFIED branch; performCancel precondition)");
            e.put("timelineLines", lines.size());
            e.put("edts", v.edts());
            e.put("classes", v.classes());
            e.put("violations", v.violations());
            e.put("unclassified", v.unclassified().size() > 20 ? v.unclassified().subList(0, 20) : v.unclassified());
            e.put("pathsExercised", paths);
            ctx.cases().evidence().event("F-O paths", e);
            Files.copy(r.timeline(w2), ctx.cases().runDir().resolve("F-O-paths-W2-timeline.tsv"));
            Outcome o = Outcome.valueOf(v.outcome());
            if (o == Outcome.PASS && !missing.isEmpty()) {
                o = Outcome.INCONCLUSIVE;
            }
            ctx.cases().record(item(), "paths", o, v.edts() + " EDTs; prefix-first/order violations " + v.violations().size()
                    + (v.violations().isEmpty() ? "" : " " + v.violations()) + "; unclassified O writes " + v.unclassified().size()
                    + (v.unclassified().isEmpty() ? "" : " e.g. " + v.unclassified().stream().limit(3)
                    .map(x -> x.length() > 300 ? x.substring(0, 300) + "..." : x).toList())
                    + "; classes " + v.classes() + "; paths not exercised: " + (missing.isEmpty() ? "none" : missing)
                    + "; cancel " + e.get("cancel") + "; U release " + e.get("uRelease"));
        }
    }

    // ---- opposite ------------------------------------------------------------------------------------------------------

    private void opposite() throws Exception {
        try (Rig r = new Rig("opposite")) {
            Launched w = r.subject("Wop", r.timelineEnv("Wop"));
            Map<String, Object> e = new LinkedHashMap<>();
            UUID o1 = staged(r.launcher, w, "op-1");
            UUID o2 = staged(r.launcher, w, "op-2");
            UUID o3 = staged(r.launcher, w, "op-3");
            for (UUID o : List.of(o1, o2, o3)) {
                call(r.launcher, w, "reclaim-hold " + o);
            }
            List<UUID> s = sorted(o1, o2, o3);
            UUID a = s.get(0);
            UUID b = s.get(1);
            UUID c = s.get(2);
            // EDT1 discovers (c, a) and holds; EDT2 discovers (b, a, c): overlapping on a and c, opposite order.
            int edt1 = start(r.launcher, w, "edt 30000 " + c + "," + a + " - hold");
            r.launcher.awaitLine(w.name, Pattern.compile("EDT HOLDING"), T);
            int edt2 = start(r.launcher, w, "edt 30000 " + b + "," + a + "," + c + " - go");
            Integer waiting = awaitWaitingPrefix(r.w, appName(w), 20);
            String blockers = waiting == null ? "none" : blockers(r.w, waiting);
            List<String> prefixes = prefixLines(r.timeline(w));
            e.put("A", a.toString());
            e.put("B", b.toString());
            e.put("C", c.toString());
            e.put("EDT2 waiting backend", String.valueOf(waiting));
            e.put("EDT2 blockers (corroboration)", blockers);
            e.put("prefix statements so far", prefixes);
            Files.writeString(r.work.resolve(w.name + ".release-EDT"), "release");
            String r1 = await(r.launcher, w, edt1);
            String r2 = await(r.launcher, w, edt2);
            Files.deleteIfExists(r.work.resolve(w.name + ".release-EDT"));
            call(r.launcher, w, "release-held");
            r.launcher.send(w, "halt");
            e.put("EDT1", r1);
            e.put("EDT2", r2);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(Files.readAllLines(r.timeline(w), StandardCharsets.UTF_8));
            e.put("violations", v.violations());
            e.put("classes", v.classes());
            ctx.cases().evidence().event("F-O opposite", e);
            Files.copy(r.timeline(w), ctx.cases().runDir().resolve("F-O-opposite-timeline.tsv"));
            boolean established = waiting != null;
            boolean ok = r1.equals("COMMITTED") && r2.equals("COMMITTED") && v.violations().isEmpty() && !r1.contains("40P01")
                    && !r2.contains("40P01");
            ctx.cases().record(item(), "opposite", !established ? Outcome.INVALID : ok ? Outcome.PASS : Outcome.FAIL,
                    "EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend " + waiting + ", blocked by "
                            + blockers + "); both took the prototype's UUID-ordered prefix; EDT1 " + r1 + ", EDT2 " + r2
                            + "; prefix-first/order violations " + v.violations().size() + "; zero 40P01 " + !(r1 + r2).contains("40P01"));
        }
    }

    // ---- renewal -------------------------------------------------------------------------------------------------------

    private void renewal() throws Exception {
        try (Rig r = new Rig("renewal")) {
            Launched w = r.subject("Wrn", r.timelineEnv("Wrn"));
            Map<String, Object> e = new LinkedHashMap<>();
            r.launcher.send(w, "receive-hold rn-1 64 B1");
            UUID op = awaitOp(r.w, "rn-1");
            // Order 1: the EDT holds the row; the renewal (every 5 s) waits behind it.
            int edt = start(r.launcher, w, "edt 30000 " + op + " - hold");
            r.launcher.awaitLine(w.name, Pattern.compile("EDT HOLDING"), T);
            Integer renewer = awaitWaiting(r.w, appName(w), "receiver_alive_at", 20);
            String rb = renewer == null ? "none" : blockers(r.w, renewer);
            Files.writeString(r.work.resolve(w.name + ".release-EDT"), "release");
            String r1 = await(r.launcher, w, edt);
            Files.deleteIfExists(r.work.resolve(w.name + ".release-EDT"));
            e.put("order 1 renewal waiting", renewer + " blocked by " + rb);
            e.put("order 1 EDT", r1);
            // Order 2: the renewal holds the row (barrier after its lock); the EDT waits behind it.
            Connection bar = r.w.holdBarrier("fo-renew");
            r.w.arm(appName(w), op, "renew", "fo-renew");
            String[] atBarrier = awaitOne(r.w, "fo-renew", 20);
            int edt2 = start(r.launcher, w, "edt 30000 " + op + " - go");
            Integer edtWaiting = awaitWaitingPrefix(r.w, appName(w), 20);
            String eb = edtWaiting == null ? "none" : blockers(r.w, edtWaiting);
            bar.close();
            String r2 = await(r.launcher, w, edt2);
            e.put("order 2 renewal at barrier", atBarrier == null ? "none" : atBarrier[0]);
            e.put("order 2 EDT waiting", edtWaiting + " blocked by " + eb);
            e.put("order 2 EDT", r2);
            Files.writeString(r.work.resolve(w.name + ".release-B1"), "release");
            Thread.sleep(1000);
            r.launcher.send(w, "halt");
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(Files.readAllLines(r.timeline(w), StandardCharsets.UTF_8));
            e.put("violations", v.violations());
            e.put("classes", v.classes());
            ctx.cases().evidence().event("F-O renewal", e);
            Files.copy(r.timeline(w), ctx.cases().runDir().resolve("F-O-renewal-timeline.tsv"));
            boolean established = renewer != null && atBarrier != null && edtWaiting != null;
            boolean ok = r1.equals("COMMITTED") && r2.equals("COMMITTED") && v.violations().isEmpty();
            ctx.cases().record(item(), "renewal", !established ? Outcome.INVALID : ok ? Outcome.PASS : Outcome.FAIL,
                    "order 1: EDT held the operation, the receiver's renewal waited (blocked by " + rb + "), EDT " + r1
                            + "; order 2: renewal held after its row lock (barrier), EDT waited (blocked by " + eb + "), EDT " + r2
                            + "; violations " + v.violations().size() + "; zero 40P01 " + !(r1 + r2).contains("40P01"));
        }
    }

    // ---- stale CAS -----------------------------------------------------------------------------------------------------

    private void staleCas() throws Exception {
        List<String> parts = new ArrayList<>();
        boolean invalid = false;
        boolean fail = false;
        for (String order : List.of("EDT first", "CAS first")) {
            try (Rig r = new Rig("stale")) {
                Launched w1 = r.subject("W1st", Map.of("GATEB_NO_RENEWAL", "1", "GATEB_TIMELINE", r.work.resolve("W1st.timeline").toString()));
                Launched w2 = r.subject("W2st", r.timelineEnv("W2st"));
                r.launcher.send(w1, "receive-hold st-1 64 B1");
                UUID op = awaitOp(r.w, "st-1");
                try (Connection s = r.w.superConnection(r.w.database()); Statement st = s.createStatement()) {
                    // Fixture: the lease is aged past the receiving timeout (instead of waiting a minute).
                    st.execute("UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp() - interval '10 minutes', "
                            + "last_progress_at = clock_timestamp() - interval '10 minutes' WHERE operation_id = '" + op + "'");
                }
                String edtResult;
                String casResult;
                String established;
                if (order.equals("EDT first")) {
                    int edt = start(r.launcher, w1, "edt 30000 " + op + " - hold");
                    r.launcher.awaitLine(w1.name, Pattern.compile("EDT HOLDING"), T);
                    int rec = start(r.launcher, w2, "recover");
                    Integer cas = awaitWaiting(r.w, appName(w2), "ABANDONED", 20);
                    established = cas == null ? null : "CAS backend " + cas + " blocked by " + blockers(r.w, cas);
                    Files.writeString(r.work.resolve(w1.name + ".release-EDT"), "release");
                    edtResult = await(r.launcher, w1, edt);
                    casResult = await(r.launcher, w2, rec);
                } else {
                    Connection bar = r.w.holdBarrier("fo-cas");
                    r.w.arm(appName(w2), op, "state", "fo-cas");
                    int rec = start(r.launcher, w2, "recover");
                    String[] at = awaitOne(r.w, "fo-cas", 20);
                    int edt = start(r.launcher, w1, "edt 30000 " + op + " - go");
                    Integer waiting = awaitWaitingPrefix(r.w, appName(w1), 20);
                    established = at == null || waiting == null ? null
                            : "CAS at barrier (backend " + at[0] + "); EDT backend " + waiting + " blocked by " + blockers(r.w, waiting);
                    bar.close();
                    casResult = await(r.launcher, w2, rec);
                    edtResult = await(r.launcher, w1, edt);
                }
                String state = scalar(r.w, "SELECT state FROM gas.file_operation WHERE operation_id = '" + op + "'");
                Files.writeString(r.work.resolve(w1.name + ".release-B1"), "release");
                Thread.sleep(1000);
                r.launcher.send(w1, "halt");
                r.launcher.send(w2, "halt");
                FoAnalyzer.Verdict v1 = FoAnalyzer.evaluate(Files.readAllLines(r.work.resolve("W1st.timeline"), StandardCharsets.UTF_8));
                FoAnalyzer.Verdict v2 = FoAnalyzer.evaluate(Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8));
                Files.copy(r.timeline(w2), ctx.cases().runDir().resolve("F-O-stale-cas-" + (order.startsWith("EDT") ? "edt" : "cas") + "-W2-timeline.tsv"));
                boolean no40 = !(edtResult + casResult).contains("40P01");
                boolean ok = no40 && v1.violations().isEmpty() && v2.violations().isEmpty() && !edtResult.startsWith("ERROR")
                        && !casResult.startsWith("ERROR") && edtResult.equals("COMMITTED");
                invalid |= established == null;
                fail |= established != null && !ok;
                String part = order + ": " + (established == null ? "NOT ESTABLISHED" : established) + "; EDT " + edtResult + "; CAS "
                        + casResult + "; final state " + state + "; violations " + (v1.violations().size() + v2.violations().size())
                        + "; zero 40P01 " + no40;
                parts.add(part);
                ctx.cases().evidence().event("F-O stale-cas " + order, Map.of("detail", part, "fixture",
                        "receiver_alive_at aged 10 minutes by the harness; the receiver renews nothing (GATEB_NO_RENEWAL)"));
            }
        }
        ctx.cases().record(item(), "stale-cas", invalid ? Outcome.INVALID : fail ? Outcome.FAIL : Outcome.PASS, String.join(" || ", parts));
    }

    // ---- late discovery ------------------------------------------------------------------------------------------------

    private void late() throws Exception {
        try (Rig r = new Rig("late")) {
            Launched w1 = r.subject("W1lt", Map.of());
            Launched w2 = r.subject("W2lt", r.timelineEnv("W2lt"));
            Map<String, Object> e = new LinkedHashMap<>();
            UUID op = staged(r.launcher, w1, "lt-1");
            call(r.launcher, w1, "block DURING_COPY");
            r.launcher.send(w1, "process " + op);
            r.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
            r.launcher.kill(w1);
            e.put("w1Exit", r.launcher.confirmExit(w1, T).orElse("NOT CONFIRMED"));
            call(r.launcher, w2, "block BEFORE_QUARANTINE_RENAME");
            int p = start(r.launcher, w2, "process " + op);
            r.launcher.awaitLine(w2.name, Pattern.compile("BLOCKED BEFORE_QUARANTINE_RENAME op=" + op), T);
            // Fixture: the claim at the source changes hands after discovery (single owner: the old claim ends first).
            UUID late = UUID.randomUUID();
            try (Connection s = r.w.superConnection(r.w.database())) {
                s.setAutoCommit(false);
                try (Statement st = s.createStatement()) {
                    st.execute("UPDATE gas.file_operation SET target_created = false WHERE operation_id = '" + op + "'");
                }
                try (PreparedStatement ps = s.prepareStatement("""
                        INSERT INTO gas.file_operation
                        SELECT (jsonb_populate_record(NULL::gas.file_operation, to_jsonb(f) || jsonb_build_object(
                                'operation_id', ?::text, 'item_key', f.item_key || '-late', 'effect_interval_id', NULL,
                                'effect_owner_instance', NULL, 'effect_owner_host', NULL, 'effect_owner_pid', NULL,
                                'effect_owner_started_at', NULL, 'effect_owner_process_identity', NULL, 'file_id', NULL, 'content_id', NULL, 'target_created', true))).*
                          FROM gas.file_operation f WHERE operation_id = ?""")) {
                    ps.setString(1, late.toString());
                    ps.setObject(2, op);
                    e.put("lateClaimantInserted", ps.executeUpdate());
                }
                s.commit();
            }
            Files.writeString(r.work.resolve(w2.name + ".release-BEFORE_QUARANTINE_RENAME"), "release");
            String result = await(r.launcher, w2, p);
            String q = scalar(r.w, "SELECT string_agg(state, ',') FROM gas.quarantine_object WHERE operation_id = '" + op + "'");
            String lateClaim = scalar(r.w, "SELECT target_created::text FROM gas.file_operation WHERE operation_id = '" + late + "'");
            r.launcher.send(w2, "halt");
            List<String> lines = Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(lines);
            // The rolled-back settlement EDT: its prefix (without the late claimant), the unlocked re-read, ROLLBACK.
            List<FoAnalyzer.Tx> txs = FoAnalyzer.transactions(lines);
            List<String> rolledBack = new ArrayList<>();
            List<String> rediscovered = new ArrayList<>();
            for (FoAnalyzer.Tx tx : txs) {
                boolean prefixed = tx.statements().stream().anyMatch(st -> st.contains("FOR NO KEY UPDATE") && st.contains("effect_interval_id"));
                boolean revalidate = tx.statements().stream().anyMatch(st -> st.contains("WHERE volume_id = ? AND target_path = ? AND target_created"));
                if (prefixed && revalidate && tx.end().equals("ROLLBACK")) {
                    rolledBack.add(String.join(" ;; ", tx.statements()));
                }
                if (prefixed && revalidate && tx.end().equals("COMMIT") && String.join(" ", tx.statements()).contains(late.toString())) {
                    rediscovered.add(String.join(" ;; ", tx.statements()));
                }
            }
            boolean cleanRollback = rolledBack.size() == 1 && onlyPrefixAndReread(rolledBack.get(0));
            e.put("process", result);
            e.put("quarantine", q);
            e.put("lateClaimAfter", lateClaim);
            e.put("rolledBackSettlement", rolledBack);
            e.put("rediscoveredSettlement", rediscovered.stream().map(x -> x.length() > 400 ? x.substring(0, 400) + "..." : x).toList());
            e.put("violations", v.violations());
            e.put("fixture", "op " + op + "'s claim ended and claimant " + late + " inserted at the same target by the harness while W2 "
                    + "was held before the rename (after discovery)");
            ctx.cases().evidence().event("F-O late", e);
            Files.copy(r.timeline(w2), ctx.cases().runDir().resolve("F-O-late-W2-timeline.tsv"));
            boolean ok = cleanRollback && rediscovered.size() == 1 && "false".equals(lateClaim) && v.violations().isEmpty()
                    && !result.contains("40P01") && q.contains("QUARANTINED");
            ctx.cases().record(item(), "late", ok ? Outcome.PASS : Outcome.FAIL, "late claimant " + late + " after discovery: settlement EDT "
                    + "rolled back with only its prefix and the unlocked re-read " + cleanRollback + " (" + rolledBack.size()
                    + " such transaction(s)); rediscovered settlement committed with the claimant in its prefix " + (rediscovered.size() == 1)
                    + "; its claim released " + "false".equals(lateClaim) + "; quarantine " + q + "; W2 " + result
                    + "; violations " + v.violations().size());
        }
    }

    /**
     * D4-39 CW-5, corrected by D4-40 FP-06 (GB-IR-05, GAS-GB-PREP-007 limitations 1 and 2): cross-operation settlement
     * by a real REPAIR operation R. The adverse history (sd-16, sd-18, sd-19, sd-20 INVALID; sd-21 executed nothing) is
     * preserved. Every step below is a HARD gate; a missing observation makes the case INVALID, a demonstrated unsafe
     * observation FAIL, and a later success never compensates for a first attempt that missed the contention.
     * <ol>
     *   <li>Content ingested; recorded DAMAGED (labelled fixture); R received with the original bytes and staged; R's first
     *       worker killed mid-copy (exit confirmed): the target holds a partial object and R's state is recorded.</li>
     *   <li>Prior operation A (labelled fixture: a clone of R with a LOWER uuid) claims the same target; a live owner L
     *       holds A's interval (T-1 by a real subject; L's PID and OS-native identity recorded).</li>
     *   <li>First attempt by W2 (timeline on): gated by {@link gateb.fo.RepairSettlementCheck#firstAttempt} (refused for
     *       A's live-owner contention, with W2's own E-1 line naming L's PID and identity reading SAME); no prohibited Q, U,
     *       claim, state or content write in W2's timeline window; no row-version (xmin) change of A, Q or U rows; no event
     *       from a filesystem watch on every directory of the volume, staging and cache; content hashes and file
     *       identities unchanged (corroboration). L alive before and after.</li>
     *   <li>L killed; its exit CONFIRMED by the OS oracle (required).</li>
     *   <li>W2 processes R again: R COMPLETED, A's interval reclaimed by W2, ONE committed settlement transaction with the
     *       exact prefix [A, R], R's quarantine entry QUARANTINED and A's claim released
     *       ({@link gateb.fo.RepairSettlementCheck#settlement}); the target's bytes equal the content's recorded SHA-256.</li>
     *   <li>Detector controls (labelled, in-run): a transient file (created and deleted) and a same-size content change
     *       with the modification time restored are reported by the watch and the hash snapshot; the analyzer reports a
     *       premature write inserted before the prefix; the window check reports an inserted Q write.</li>
     * </ol>
     * The separately observed late-discovery rollback is the "late" case of this runner.
     */
    private void crossOperationRepair() throws Exception {
        String caseId = "cross-operation repair";
        try (Rig r = new Rig("xop")) {
            Map<String, Object> e = new LinkedHashMap<>();
            List<String> fails = new ArrayList<>();
            List<String> invalid = new ArrayList<>();
            Launched w0 = r.subject("W0xo", Map.of());
            UUID first = staged(r.launcher, w0, "xo-1");
            String p0 = call(r.launcher, w0, "process " + first);
            String content = scalar(r.w, "SELECT content_id::text FROM gas.file_operation WHERE operation_id = '" + first + "'");
            String contentSha = scalar(r.w, "SELECT encode(sha256, 'hex') FROM gas.file_content WHERE content_id = '" + content + "'");
            e.put("ingest", p0 + " content " + content + " sha256 " + contentSha);
            try (Connection s = r.w.superConnection(r.w.database()); Statement st = s.createStatement()) {
                e.put("damagedFixture (labelled)", st.executeUpdate("UPDATE gas.file_content SET state = 'DAMAGED' WHERE content_id = '" + content + "'"));
            }
            Launched w1 = r.subject("W1xo", Map.of());
            String rr = call(r.launcher, w1, "repair " + content + " " + SIZE + " xo-1"); // the original bytes
            Matcher m = Pattern.compile("op=(\\S+) state=STAGED").matcher(rr);
            if (!m.find()) {
                ctx.cases().record(item(), caseId, Outcome.INVALID, "the repair was not staged: " + rr);
                return;
            }
            UUID repair = UUID.fromString(m.group(1));
            call(r.launcher, w1, "block DURING_COPY");
            r.launcher.send(w1, "process " + repair);
            r.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + repair), T);
            r.launcher.kill(w1);
            String w1Exit = r.launcher.confirmExit(w1, T).orElse(null);
            e.put("w1Exit", String.valueOf(w1Exit));
            if (w1Exit == null) {
                invalid.add("R's first worker's exit not confirmed");
            }
            String target = scalar(r.w, "SELECT target_path FROM gas.file_operation WHERE operation_id = '" + repair + "'");
            Path targetFile = r.app.volumeRoot.resolve(target);
            String repairState = scalar(r.w, "SELECT state || '/' || target_created FROM gas.file_operation WHERE operation_id = '" + repair + "'");
            e.put("(1) repair target before the attempt", target + " exists " + Files.exists(targetFile) + " size "
                    + (Files.exists(targetFile) ? Files.size(targetFile) : -1) + "; R " + repairState);
            if (!Files.isRegularFile(targetFile) || !repairState.endsWith("/true")) {
                invalid.add("(1) the partial object at R's target was not established (" + repairState + ")");
            }
            String rid = repair.toString();
            int b0 = Integer.parseInt(rid.substring(0, 2), 16);
            if (b0 == 0) {
                ctx.cases().record(item(), caseId, Outcome.INVALID, "R's id cannot be lowered: " + rid);
                return;
            }
            UUID prior = UUID.fromString(String.format("%02x", b0 - 1) + rid.substring(2));
            // sd-20261207-22/24: under the accepted single-owner invariant (V0016/V0017) a settlement's claimant set differs
            // from its Q operation only when an OLDER operation's unfinished quarantine move covers a path a NEWER operation
            // now claims (contract §5.4.2 QuarantineMoves row; GAS-P4-004). Labelled fixture: prior operation A (lower uuid,
            // no claim) with an INTENDED partial-copy move of R's target, recorded with the object's size, time and SHA-256;
            // R keeps its own claim and partial object. Recovery's real reconciliation must settle A's move under A's
            // interval with the complete set {A, R}, releasing R's claim; R is then processed to completion.
            String partialSha = sha256(targetFile);
            long partialSize = Files.size(targetFile);
            long partialMicros = java.util.concurrent.TimeUnit.NANOSECONDS.toMicros(
                    Files.getLastModifiedTime(targetFile).to(java.util.concurrent.TimeUnit.NANOSECONDS));
            String qPath = org.genealogyarchive.files.ManagedVolume.quarantinePath(prior, "partial").toString();
            UUID qid = UUID.randomUUID();
            try (Connection s = r.w.superConnection(r.w.database())) {
                s.setAutoCommit(false);
                try (PreparedStatement ps = s.prepareStatement("""
                             INSERT INTO gas.file_operation
                             SELECT (jsonb_populate_record(NULL::gas.file_operation, to_jsonb(f) || jsonb_build_object(
                                     'operation_id', ?::text, 'item_key', f.item_key || '-prior', 'effect_interval_id', NULL,
                                     'effect_owner_instance', NULL, 'effect_owner_host', NULL, 'effect_owner_pid', NULL,
                                     'effect_owner_started_at', NULL, 'effect_owner_process_identity', NULL, 'target_created', false))).*
                               FROM gas.file_operation f WHERE operation_id = ?""");
                     PreparedStatement qi = s.prepareStatement("""
                             INSERT INTO gas.quarantine_object (quarantine_id, volume_id, operation_id, content_id, source_path,
                                     quarantine_path, reason, state, source_size, source_modified_micros, source_sha256, evidence_basis)
                             SELECT ?, f.volume_id, ?, f.content_id, f.target_path, ?, 'PARTIAL_COPY', 'INTENDED', ?, ?, ?,
                                    'OPERATION_COPY_VERIFIED'
                               FROM gas.file_operation f WHERE f.operation_id = ?""")) {
                    ps.setString(1, prior.toString());
                    ps.setObject(2, repair);
                    e.put("(2) prior operation A inserted, no claim (labelled fixture)", ps.executeUpdate());
                    qi.setObject(1, qid);
                    qi.setObject(2, prior);
                    qi.setString(3, qPath);
                    qi.setLong(4, partialSize);
                    qi.setLong(5, partialMicros);
                    qi.setString(6, partialSha);
                    qi.setObject(7, repair);
                    e.put("(2) A's INTENDED partial-copy move of R's target (labelled fixture)", qi.executeUpdate() + " row, "
                            + qid + " -> " + qPath + ", sha256 " + partialSha);
                }
                s.commit();
            }
            String owner0 = scalar(r.w, "SELECT owner_kind || ':' || coalesce(operation_id::text, '-') FROM gas.physical_location_owner "
                    + "WHERE path = '" + target.replace("'", "''") + "'");
            e.put("(2) owner of R's target (physical_location_owner)", owner0);
            if (!owner0.equals("OPERATION:" + repair)) {
                invalid.add("(2) R does not hold the claim on its target: " + owner0);
            }
            e.put("(2) order", "prior " + prior + " < repair " + repair + ": " + scalar(r.w, "SELECT ('" + prior + "'::uuid < '" + repair + "'::uuid)::text"));
            Launched owner = r.subject("Lxo", Map.of());
            String held = call(r.launcher, owner, "reclaim-hold " + prior);
            String ownerIdentity = r.launcher.lines(owner.name).stream().map(x -> {
                Matcher im = Pattern.compile("processIdentity=(\\S+)").matcher(x);
                return im.find() ? im.group(1) : null;
            }).filter(java.util.Objects::nonNull).findFirst().orElse("none");
            String priorToken = scalar(r.w, "SELECT effect_owner_pid || '/' || effect_owner_process_identity || '/' || effect_interval_id FROM gas.file_operation WHERE operation_id = '" + prior + "'");
            e.put("(2) live owner L of A", held + "; L pid " + owner.pid + " identity " + ownerIdentity + "; A's token " + priorToken);
            if (!held.contains("HELD interval=") || !priorToken.startsWith(owner.pid + "/" + ownerIdentity + "/")) {
                ctx.cases().record(item(), caseId, Outcome.INVALID, "the live owner did not hold A with its recorded identity: " + held + " / " + priorToken);
                return;
            }
            Launched w2 = r.subject("W2xo", r.timelineEnv("W2xo"));
            // (3) first attempt, with every witness armed
            String rows0 = rowVersions(r, repair, prior);
            String fs0 = fileSnapshot(r);
            FsWatch watch = FsWatch.start(List.of(r.app.volumeRoot, r.app.staging, r.app.cache));
            int tl0 = Files.exists(r.timeline(w2)) ? Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8).size() : 0;
            int log0 = r.launcher.lines(w2.name).size();
            boolean aliveBefore = r.launcher.aliveByOs(owner);
            String refused = call(r.launcher, w2, "reconcile-q"); // quarantine-move reconciliation only: A's INTENDED move needs {A, R}
            boolean aliveAfter = r.launcher.aliveByOs(owner);
            List<String> events = watch.drain(1500);
            List<String> window = Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8);
            window = window.subList(Math.min(tl0, window.size()), window.size());
            List<String> w2Lines = r.launcher.lines(w2.name);
            List<String> e1 = w2Lines.subList(Math.min(log0, w2Lines.size()), w2Lines.size()).stream().filter(x -> x.contains("E-1 check")).toList();
            String rows1 = rowVersions(r, repair, prior);
            String fs1 = fileSnapshot(r);
            List<String> gate = gateb.fo.RepairSettlementCheck.firstAttempt(refused, prior.toString(), repair.toString(), owner.pid,
                    ownerIdentity, e1);
            List<String> early = gateb.fo.RepairSettlementCheck.prohibitedWrites(window);
            e.put("(3) first attempt response", refused);
            e.put("(3) W2's E-1 observations in the attempt", e1);
            e.put("(3) first-attempt gate", gate.isEmpty() ? "PASSED" : gate);
            e.put("(3) prohibited writes in W2's timeline window (" + window.size() + " lines)", early);
            e.put("(3) row versions (A, Q, U) before / after", rows0 + " / " + rows1);
            e.put("(3) filesystem watch events during the attempt", events);
            e.put("(3) content and identity snapshot unchanged", fs0.equals(fs1));
            e.put("(3) L alive before / after (OS oracle)", aliveBefore + " / " + aliveAfter);
            if (!aliveBefore || !aliveAfter) {
                invalid.add("(3) L did not stay alive through the first attempt");
            }
            if (!gate.isEmpty()) {
                if (refused.contains("COMPLETED")) {
                    fails.add("(3) R completed while A's live owner held A: " + refused);
                } else {
                    invalid.add("(3) the intended contention was not exercised: " + gate);
                }
            }
            if (!early.isEmpty() || !rows0.equals(rows1) || !events.isEmpty() || !fs0.equals(fs1)) {
                fails.add("(3) a mutation was observed before the complete ownership set was held: writes " + early + ", rows "
                        + rows0.equals(rows1) + ", fs events " + events + ", snapshot " + fs0.equals(fs1));
            }
            // (6, part) detector controls: transient file and same-size content change with mtime restored.
            Path dirOfTarget = targetFile.getParent();
            FsWatch cw = FsWatch.start(List.of(r.app.volumeRoot));
            String c0 = fileSnapshot(r);
            Path transientFile = dirOfTarget.resolve("gateb-detector-transient.tmp");
            Files.writeString(transientFile, "x");
            Files.delete(transientFile);
            byte[] bytes = Files.readAllBytes(targetFile);
            java.nio.file.attribute.FileTime mt = Files.getLastModifiedTime(targetFile);
            byte[] flipped = bytes.clone();
            flipped[bytes.length / 2] ^= 0x5a;
            Files.write(targetFile, flipped);
            Files.setLastModifiedTime(targetFile, mt);
            List<String> controlEvents = cw.drain(1500);
            String c1 = fileSnapshot(r);
            Files.write(targetFile, bytes); // the partial object is put back exactly (bytes and time)
            Files.setLastModifiedTime(targetFile, mt);
            boolean watchSees = controlEvents.stream().anyMatch(x -> x.contains("gateb-detector-transient")) && controlEvents.stream().anyMatch(x -> x.contains("MODIFY"));
            boolean hashSees = !c0.equals(c1);
            e.put("(6) detector control: transient file + same-size change with mtime restored", "watch " + controlEvents + "; hash snapshot changed " + hashSees);
            if (!watchSees || !hashSees) {
                fails.add("(6) detector control not sensitive: watch " + watchSees + ", hash " + hashSees);
            }
            List<String> injected = new ArrayList<>(window);
            injected.add("0\tt\tc\tEXEC\tUPDATE gas.quarantine_object SET detail = ? WHERE quarantine_id = ? || []");
            if (gateb.fo.RepairSettlementCheck.prohibitedWrites(injected).isEmpty()) {
                fails.add("(6) window control: an inserted Q write was not reported");
            }
            // (4) L's exit, confirmed
            r.launcher.kill(owner);
            String ownerExit = r.launcher.confirmExit(owner, T).orElse(null);
            e.put("(4) L exit (OS oracle)", String.valueOf(ownerExit));
            if (ownerExit == null) {
                invalid.add("(4) L's exit was not confirmed: no owner-exit witness");
            }
            // (5) resumed settlement
            String settled = call(r.launcher, w2, "reconcile-q");
            for (int i = 0; i < 5 && !"QUARANTINED".equals(scalar(r.w, "SELECT state FROM gas.quarantine_object WHERE quarantine_id = '" + qid + "'")); i++) {
                settled = call(r.launcher, w2, "reconcile-q");
            }
            e.put("(5) recovery after L's confirmed exit", settled);
            // Read at once: R's claim must have been released by A's settlement (R re-claims its target when re-processed).
            String claimAfterSettlement = scalar(r.w, "SELECT target_created::text || '/' || coalesce(effect_interval_id::text, 'no-interval') FROM gas.file_operation WHERE operation_id = '" + repair + "'");
            String after = call(r.launcher, w2, "process " + repair);
            for (int i = 0; i < 5 && !after.contains("COMPLETED"); i++) {
                after = call(r.launcher, w2, "process " + repair);
            }
            String q = scalar(r.w, "SELECT string_agg(quarantine_id || ':' || state, ',') FROM gas.quarantine_object WHERE quarantine_id = '" + qid + "'");
            String priorClaim = claimAfterSettlement;
            String reclaimed = scalar(r.w, "SELECT count(*)::text FROM gas.file_operation_event WHERE operation_id = '" + prior + "' AND detail LIKE 'EFFECT_OWNER_RECLAIMED%'");
            String finalR = scalar(r.w, "SELECT state FROM gas.file_operation WHERE operation_id = '" + repair + "'");
            String targetSha = Files.isRegularFile(targetFile) ? sha256(targetFile) : "absent";
            r.launcher.send(w2, "halt");
            List<String> lines = Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(lines);
            List<FoAnalyzer.Tx> txs = FoAnalyzer.transactions(lines);
            List<String> settlement = gateb.fo.RepairSettlementCheck.settlement(txs, prior.toString(), repair.toString(), qid.toString());
            e.put("(5) after L's confirmed exit", after);
            e.put("(5) R state / target sha256 / content sha256", finalR + " / " + targetSha + " / " + contentSha);
            e.put("(5) quarantine", q);
            e.put("(5) R's claim / interval right after A's settlement", priorClaim);
            e.put("(5) A reclaimed by W2 (events)", reclaimed);
            e.put("(5) settlement attribution", settlement.isEmpty() ? "one committed transaction: prefix [A, R], R's Q entry QUARANTINED, A's claim released" : settlement);
            e.put("F-O violations", v.violations());
            e.put("F-O unclassified", v.unclassified());
            if (!"COMPLETED".equals(finalR) || !targetSha.equals(contentSha)) {
                fails.add("(5) no positive completion with the original bytes: R " + finalR + ", target " + targetSha);
            }
            if (q == null || !q.contains("QUARANTINED")) {
                fails.add("(5) the partial object was not QUARANTINED: " + q);
            }
            if (!priorClaim.startsWith("false/")) {
                fails.add("(5) R's claim was not released by A's settlement: " + priorClaim);
            }
            if ("0".equals(reclaimed)) {
                fails.add("(5) A's interval was never reclaimed after L's exit");
            }
            if (!settlement.isEmpty()) {
                fails.add("(5) settlement not attributed: " + settlement);
            }
            if (!v.violations().isEmpty()) {
                fails.add("F-O violations: " + v.violations());
            }
            // (6) analyzer control on the recorded settlement
            // sd-20261207-26: the control must target the ATTRIBUTED committed settlement (the transaction that moves A's
            // entry to QUARANTINED), not the first prefix row naming A (which can belong to a rolled-back attempt).
            Map<String, Integer> firstPrefixOnConn = new LinkedHashMap<>();
            int injectAt = -1;
            for (int i = 0; i < lines.size() && injectAt < 0; i++) {
                String[] f = lines.get(i).split("\t", 5);
                if (f.length >= 4 && f[3].equals("BEGIN")) {
                    firstPrefixOnConn.remove(f[2]);
                } else if (f.length >= 5 && f[3].equals("EXEC") && f[4].startsWith("SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE")
                        && f[4].contains(prior.toString()) && !firstPrefixOnConn.containsKey(f[2])) {
                    firstPrefixOnConn.put(f[2], i);
                } else if (f.length >= 5 && f[3].equals("EXEC") && f[4].startsWith("UPDATE gas.quarantine_object SET state")
                        && f[4].contains("QUARANTINED") && f[4].contains(qid.toString()) && firstPrefixOnConn.containsKey(f[2])) {
                    injectAt = firstPrefixOnConn.get(f[2]);
                }
            }
            List<String> mutated = new ArrayList<>(lines);
            boolean inserted = injectAt >= 0;
            if (inserted) {
                String[] f = lines.get(injectAt).split("\t", 5);
                mutated.add(injectAt, f[0] + "\t" + f[1] + "\t" + f[2] + "\tEXEC\tUPDATE gas.quarantine_object SET detail = ? WHERE quarantine_id = ? || []");
            }
            String analyzerControl = inserted && FoAnalyzer.evaluate(mutated).outcome().equals("FAIL") ? "premature write before the prefix reported FAIL"
                    : "NOT DETECTED (inserted " + inserted + ")";
            e.put("(6) analyzer control", analyzerControl);
            if (!analyzerControl.startsWith("premature")) {
                fails.add("(6) analyzer control: " + analyzerControl);
            }
            ctx.cases().evidence().event("F-O cross-operation repair", e);
            Files.copy(r.timeline(w2), ctx.cases().runDir().resolve("F-O-cross-operation-W2-timeline.tsv"));
            Outcome o = !fails.isEmpty() ? Outcome.FAIL : !invalid.isEmpty() ? Outcome.INVALID : Outcome.PASS;
            ctx.cases().record(item(), caseId, o, "real REPAIR " + repair + " and PRIOR claimant " + prior
                    + " (labelled fixture) held by live owner pid " + owner.pid + ": " + e
                    + (fails.isEmpty() ? "" : "; FAILURES: " + fails) + (invalid.isEmpty() ? "" : "; NOT ESTABLISHED: " + invalid));
        }
    }

    /** xmin/ctid of A's row and of every Q and U row: any committed update (even to equal values) changes them. */
    private static String rowVersions(Rig r, UUID repair, UUID prior) throws Exception {
        return scalar(r.w, "SELECT 'A=' || (SELECT xmin::text || ctid::text FROM gas.file_operation WHERE operation_id = '" + prior + "')"
                + " || ' Q=' || coalesce((SELECT string_agg(quarantine_id || '@' || xmin::text || ctid::text, ',' ORDER BY quarantine_id) FROM gas.quarantine_object), 'none')"
                + " || ' U=' || coalesce((SELECT string_agg(unresolved_id || '@' || xmin::text || ctid::text, ',' ORDER BY unresolved_id) FROM gas.unresolved_object), 'none')");
    }

    /** Path, size, SHA-256 and file identity of every regular file under the volume, staging and cache. */
    private static String fileSnapshot(Rig r) throws Exception {
        StringBuilder b = new StringBuilder();
        for (Path root : List.of(r.app.volumeRoot, r.app.staging, r.app.cache)) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (var files = Files.walk(root)) {
                for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                    var a = Files.readAttributes(f, java.nio.file.attribute.BasicFileAttributes.class);
                    b.append(root.relativize(f)).append('=').append(a.size()).append(':').append(sha256(f)).append(':')
                            .append(a.fileKey()).append(';');
                }
            }
        }
        return b.toString();
    }

    private static String sha256(Path f) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(f)) {
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) {
                md.update(buf, 0, n);
            }
        }
        return java.util.HexFormat.of().formatHex(md.digest());
    }

    /** A filesystem watch on every directory under the given roots (inotify on Linux, ReadDirectoryChangesW on Windows). */
    private static final class FsWatch {
        private final java.nio.file.WatchService ws;
        private final Map<java.nio.file.WatchKey, Path> dirs = new LinkedHashMap<>();

        private FsWatch(java.nio.file.WatchService ws) {
            this.ws = ws;
        }

        static FsWatch start(List<Path> roots) throws java.io.IOException {
            FsWatch w = new FsWatch(java.nio.file.FileSystems.getDefault().newWatchService());
            for (Path root : roots) {
                if (!Files.isDirectory(root)) {
                    continue;
                }
                try (var all = Files.walk(root)) {
                    for (Path d : all.filter(Files::isDirectory).toList()) {
                        w.dirs.put(d.register(w.ws, java.nio.file.StandardWatchEventKinds.ENTRY_CREATE,
                                java.nio.file.StandardWatchEventKinds.ENTRY_DELETE, java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY), d);
                    }
                }
            }
            return w;
        }

        /** Every event seen up to now plus a settling interval; closes the watch. OVERFLOW is reported as an event. */
        List<String> drain(long settleMillis) throws Exception {
            List<String> out = new ArrayList<>();
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(settleMillis);
            while (true) {
                long left = deadline - System.nanoTime();
                java.nio.file.WatchKey k = left > 0 ? ws.poll(left, TimeUnit.NANOSECONDS) : ws.poll();
                if (k == null) {
                    break;
                }
                for (var ev : k.pollEvents()) {
                    // OVERFLOW has no file name (events were lost): reported as an event, never as quiet.
                    Path d = dirs.get(k);
                    out.add(ev.kind().name().replace("ENTRY_", "") + " " + (d == null ? "(unknown directory)" : d.toString())
                            + (ev.context() == null ? "" : java.io.File.separator + ev.context()));
                }
                k.reset();
            }
            ws.close();
            return out;
        }
    }

    private static int firstBeginOf(List<String> lines, FoAnalyzer.Tx tx) {
        // The BEGIN that opened the settlement transaction: the last BEGIN on its connection before its first statement.
        String firstStmt = tx.statements().get(0);
        int begin = -1;
        for (int i = 0; i < lines.size(); i++) {
            String[] f = lines.get(i).split("\t", 5);
            if (f.length >= 4 && f[2].equals(tx.conn())) {
                if (f[3].equals("BEGIN")) {
                    begin = i;
                } else if (f[3].equals("EXEC") && f.length > 4 && f[4].equals(firstStmt) && begin >= 0) {
                    return begin;
                }
            }
        }
        return begin;
    }

    /** A rolled-back settlement whose statements are only prefix rows and the unlocked claimant re-read. */
    private static boolean onlyPrefixAndReread(String joined) {
        for (String st : joined.split(" ;; ")) {
            boolean prefix = st.contains("FOR NO KEY UPDATE") && st.contains("effect_interval_id");
            boolean reread = st.startsWith("SELECT operation_id FROM gas.file_operation WHERE volume_id = ? AND target_path = ? AND target_created");
            if (!prefix && !reread) {
                return false;
            }
        }
        return true;
    }

    // ---- helpers -------------------------------------------------------------------------------------------------------

    /** Fixture: an object not shown to be the operation's copy is at its planned target (the UNVERIFIED branch). */
    static void foreignObjectAtTarget(ScratchWorld w, ScratchApp app, UUID op) throws Exception {
        String rel = scalar(w, "SELECT target_path FROM gas.file_operation WHERE operation_id = '" + op + "'");
        Path target = app.volumeRoot.resolve(rel);
        Files.createDirectories(target.getParent());
        Files.writeString(target, "foreign object placed by the Gate B harness (fixture)", StandardCharsets.UTF_8);
    }

    private static void fixtureBlocked(ScratchWorld w, UUID op) throws SQLException {
        try (Connection s = w.superConnection(w.database()); Statement st = s.createStatement()) {
            st.execute("UPDATE gas.file_operation SET state = 'BLOCKED', blocked_reason = 'STATE_UNKNOWN', message = 'Gate B fixture: blocked for cancellation' "
                    + "WHERE operation_id = '" + op + "'");
        }
    }

    static UUID openUnresolved(ScratchWorld w, UUID op) throws SQLException {
        try (Connection s = w.superConnection(w.database()); PreparedStatement p = s.prepareStatement(
                "SELECT unresolved_id FROM gas.unresolved_object WHERE operation_id = ? AND status = 'OPEN'")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getObject(1, UUID.class) : null;
            }
        }
    }

    static String scalar(ScratchWorld w, String sql) throws SQLException {
        try (Connection s = w.superConnection(w.database()); Statement st = s.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? String.valueOf(rs.getString(1)) : "none";
        }
    }

    private static UUID awaitOp(ScratchWorld w, String key) throws Exception {
        for (int i = 0; i < 400; i++) {
            String v = scalar(w, "SELECT operation_id FROM gas.file_operation WHERE item_key = '" + key + "'");
            if (!"none".equals(v)) {
                return UUID.fromString(v);
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException("operation " + key + " not established");
    }

    private static List<UUID> sorted(UUID... ops) {
        List<UUID> l = new ArrayList<>(List.of(ops));
        l.sort(S121Runner.UUID_ORDER);
        return l;
    }

    private static String[] awaitOne(ScratchWorld w, String barrier, int seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        do {
            List<String[]> at = w.backendsAtBarrier(barrier);
            if (at.size() == 1) {
                return at.get(0);
            }
            Thread.sleep(50);
        } while (System.nanoTime() - deadline < 0);
        return null;
    }

    private static Integer awaitWaitingPrefix(ScratchWorld w, String app, int seconds) throws Exception {
        return awaitWaiting(w, app, "FOR NO KEY UPDATE", seconds);
    }

    /** A backend of {@code app} waiting on a lock while running a statement containing {@code fragment}. */
    private static Integer awaitWaiting(ScratchWorld w, String app, String fragment, int seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        do {
            try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement("""
                    SELECT pid FROM pg_stat_activity WHERE application_name = ? AND wait_event_type = 'Lock' AND query LIKE ?""")) {
                p.setString(1, app);
                p.setString(2, "%" + fragment + "%");
                try (ResultSet rs = p.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                }
            }
            Thread.sleep(50);
        } while (System.nanoTime() - deadline < 0);
        return null;
    }

    private static String blockers(ScratchWorld w, int pid) throws SQLException {
        return scalar(w, "SELECT pg_blocking_pids(" + pid + ")::text");
    }

    private static List<String> prefixLines(Path timeline) throws Exception {
        return Files.readAllLines(timeline, StandardCharsets.UTF_8).stream()
                .filter(l -> l.contains("FOR NO KEY UPDATE") && l.contains("effect_interval_id")).toList();
    }

    private static UUID staged(Launcher launcher, Launched s, String key) throws Exception {
        String r = call(launcher, s, "receive " + key + " " + SIZE);
        Matcher m = Pattern.compile("op=(\\S+) state=STAGED").matcher(r);
        if (!m.find()) {
            throw new IllegalStateException("not staged: " + r);
        }
        return UUID.fromString(m.group(1));
    }

    private static final Pattern STARTED = Pattern.compile("STARTED (\\d+) (.*)$");

    static int start(Launcher launcher, Launched s, String command) throws Exception {
        int before = launcher.lines(s.name).size();
        launcher.send(s, command);
        long deadline = System.nanoTime() + T.toNanos();
        while (System.nanoTime() - deadline < 0) {
            List<String> l = launcher.lines(s.name);
            for (int i = before; i < l.size(); i++) {
                Matcher m = STARTED.matcher(l.get(i));
                if (m.find() && m.group(2).equals(command)) {
                    return Integer.parseInt(m.group(1));
                }
            }
            Thread.sleep(20);
        }
        throw new IllegalStateException(s.name + " did not start '" + command + "'");
    }

    static String await(Launcher launcher, Launched s, int n) throws Exception {
        return launcher.awaitLine(s.name, Pattern.compile("DONE " + n + " \\S+ (.*)$"), T).group(1);
    }

    static String call(Launcher launcher, Launched s, String command) throws Exception {
        return await(launcher, s, start(launcher, s, command));
    }
}
