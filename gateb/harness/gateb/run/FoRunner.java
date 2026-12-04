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
                                'effect_owner_started_at', NULL, 'file_id', NULL, 'content_id', NULL, 'target_created', true))).*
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
     * D4-39 CW-5 (GB-IR-05, GAS-GB-PREP-007 limitation 2): cross-operation settlement by a real REPAIR operation.
     * <ol>
     *   <li>Content ingested and completed; a REPAIR R of it is received (RepairService) and staged.</li>
     *   <li>R's first worker is killed mid-copy (DURING_COPY), leaving a partial object at R's target; R's next worker
     *       must quarantine it, and that settlement releases every claim at R's target.</li>
     *   <li>Fixture: a PRIOR operation A with an operation id LOWER than R's (PostgreSQL uuid order) claims the same
     *       target (target_created), and a live owner L holds A's interval (T-1 by a real subject).</li>
     *   <li>R's worker processes R: the settlement's complete set is {A, R}; establishing A's interval is refused while L
     *       lives, so nothing may change: the quarantine record, unresolved records, every claim at the target and the
     *       files on the volume are compared before and after (a database and filesystem snapshot).</li>
     *   <li>L is killed and its exit confirmed; R's worker processes R again: A's interval is reclaimed, the settlement EDT
     *       takes the prefix [A, R] in ascending uuid order before anything else, the object is QUARANTINED and A's claim
     *       released.</li>
     *   <li>Detector controls (sensitivity, labelled): the snapshot comparison reports a deliberate harness change, and
     *       the F-O analyzer reports a premature write inserted before the prefix of the recorded settlement EDT.</li>
     * </ol>
     */
    private void crossOperationRepair() throws Exception {
        try (Rig r = new Rig("xop")) {
            Map<String, Object> e = new LinkedHashMap<>();
            List<String> fails = new ArrayList<>();
            Launched w0 = r.subject("W0xo", Map.of());
            UUID first = staged(r.launcher, w0, "xo-1");
            String p0 = call(r.launcher, w0, "process " + first);
            String content = scalar(r.w, "SELECT content_id::text FROM gas.file_operation WHERE operation_id = '" + first + "'");
            e.put("ingest", p0 + " content " + content);
            // Labelled fixture (sd-20261204-16: repair of ACTIVE content is refused by the accepted rule): the content is
            // recorded DAMAGED, the state a fixity check would record, so the accepted RepairService path is taken.
            try (Connection s = r.w.superConnection(r.w.database()); Statement st = s.createStatement()) {
                e.put("damagedFixture", st.executeUpdate("UPDATE gas.file_content SET state = 'DAMAGED' WHERE content_id = '" + content + "'"));
            }
            Launched w1 = r.subject("W1xo", Map.of());
            String rr = call(r.launcher, w1, "repair " + content + " " + SIZE + " xo-1"); // the original bytes
            Matcher m = Pattern.compile("op=(\\S+) state=STAGED").matcher(rr);
            if (!m.find()) {
                ctx.cases().record(item(), "cross-operation repair", Outcome.INVALID, "the repair was not staged: " + rr);
                return;
            }
            UUID repair = UUID.fromString(m.group(1));
            // sd-20261204-18: a REPAIR's first processing step only plans it (planRepair: STAGED -> PROMOTING) and returns;
            // the copy that reaches DURING_COPY is the next step.
            String planned = call(r.launcher, w1, "process " + repair);
            if (!"PROMOTING".equals(scalar(r.w, "SELECT state FROM gas.file_operation WHERE operation_id = '" + repair + "'"))) {
                ctx.cases().record(item(), "cross-operation repair", Outcome.INVALID, "the repair was not planned for promotion: "
                        + planned + " (" + e + ")");
                return;
            }
            e.put("repairPlanned", planned + " state " + scalar(r.w, "SELECT state FROM gas.file_operation WHERE operation_id = '" + repair + "'"));
            call(r.launcher, w1, "block DURING_COPY");
            r.launcher.send(w1, "process " + repair);
            r.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + repair), T);
            r.launcher.kill(w1);
            e.put("w1Exit", r.launcher.confirmExit(w1, T).orElse("NOT CONFIRMED"));
            // Prior operation A: a lower uuid than R (R's id with its first byte decreased), the same target, claimed.
            String rid = repair.toString();
            int b0 = Integer.parseInt(rid.substring(0, 2), 16);
            if (b0 == 0) {
                ctx.cases().record(item(), "cross-operation repair", Outcome.INVALID, "R's id cannot be lowered: " + rid);
                return;
            }
            UUID prior = UUID.fromString(String.format("%02x", b0 - 1) + rid.substring(2));
            try (Connection s = r.w.superConnection(r.w.database()); PreparedStatement ps = s.prepareStatement("""
                    INSERT INTO gas.file_operation
                    SELECT (jsonb_populate_record(NULL::gas.file_operation, to_jsonb(f) || jsonb_build_object(
                            'operation_id', ?::text, 'item_key', f.item_key || '-prior', 'effect_interval_id', NULL,
                            'effect_owner_instance', NULL, 'effect_owner_host', NULL, 'effect_owner_pid', NULL,
                            'effect_owner_started_at', NULL, 'target_created', true))).*
                      FROM gas.file_operation f WHERE operation_id = ?""")) {
                ps.setString(1, prior.toString());
                ps.setObject(2, repair);
                e.put("priorClaimantInserted", ps.executeUpdate());
            }
            e.put("order", "prior " + prior + " < repair " + repair + " (uuid order): "
                    + scalar(r.w, "SELECT ('" + prior + "'::uuid < '" + repair + "'::uuid)::text"));
            // Live owner L holds A's interval.
            Launched owner = r.subject("Lxo", Map.of());
            String held = call(r.launcher, owner, "reclaim-hold " + prior);
            e.put("ownerOfPrior", held);
            if (!held.contains("HELD interval=")) {
                ctx.cases().record(item(), "cross-operation repair", Outcome.INVALID, "the live owner did not hold A: " + held);
                return;
            }
            Launched w2 = r.subject("W2xo", r.timelineEnv("W2xo"));
            String target = scalar(r.w, "SELECT target_path FROM gas.file_operation WHERE operation_id = '" + repair + "'");
            String before = snapshot(r, repair, prior, target);
            String refused = call(r.launcher, w2, "process " + repair);
            String during = snapshot(r, repair, prior, target);
            boolean ownerAlive = r.launcher.aliveByOs(owner);
            e.put("whileOwnerLives", refused);
            e.put("ownerAliveDuring", ownerAlive);
            e.put("snapshotUnchanged", before.equals(during));
            if (!before.equals(during)) {
                fails.add("a mutation happened while A's owner lived: before " + before + " / after " + during);
            }
            if (!ownerAlive) {
                ctx.cases().record(item(), "cross-operation repair", Outcome.INVALID, "the live owner died during the refusal window");
                return;
            }
            // Snapshot detector sensitivity control: a deliberate harness change must be reported.
            Path probe = r.app.volumeRoot.resolve(target).resolveSibling("gateb-detector-control.txt");
            Files.writeString(probe, "detector control", StandardCharsets.UTF_8);
            boolean detectorSees = !snapshot(r, repair, prior, target).equals(during);
            Files.delete(probe);
            e.put("snapshotDetectorControl", detectorSees ? "a deliberate file change was reported" : "NOT REPORTED");
            if (!detectorSees) {
                fails.add("snapshot detector control: a deliberate change was not reported (detector insensitive)");
            }
            r.launcher.kill(owner);
            e.put("ownerExit", r.launcher.confirmExit(owner, T).orElse("NOT CONFIRMED"));
            String after = call(r.launcher, w2, "process " + repair);
            for (int i = 0; i < 5 && !after.contains("COMPLETED") && !after.contains("PROMOT"); i++) {
                after = call(r.launcher, w2, "process " + repair);
            }
            String q = scalar(r.w, "SELECT string_agg(state, ',') FROM gas.quarantine_object WHERE operation_id = '" + repair + "'");
            String priorClaim = scalar(r.w, "SELECT target_created::text FROM gas.file_operation WHERE operation_id = '" + prior + "'");
            String reclaimed = scalar(r.w, "SELECT count(*)::text FROM gas.file_operation_event WHERE operation_id = '" + prior
                    + "' AND detail LIKE 'EFFECT_OWNER_RECLAIMED%'");
            r.launcher.send(w2, "halt");
            List<String> lines = Files.readAllLines(r.timeline(w2), StandardCharsets.UTF_8);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(lines);
            // The committed settlement EDT: prefix rows for exactly {A, R}, A first.
            List<String> settlement = new ArrayList<>();
            List<FoAnalyzer.Tx> txs = FoAnalyzer.transactions(lines);
            FoAnalyzer.Tx settled = null;
            for (FoAnalyzer.Tx tx : txs) {
                boolean revalidate = tx.statements().stream().anyMatch(st -> st.contains("WHERE volume_id = ? AND target_path = ? AND target_created"));
                if (revalidate && tx.end().equals("COMMIT")) {
                    settled = tx;
                    settlement.add(String.join(" ;; ", tx.statements().subList(0, Math.min(4, tx.statements().size()))));
                }
            }
            List<String> prefixOps = new ArrayList<>();
            if (settled != null) {
                for (String st : settled.statements()) {
                    Matcher pm = Pattern.compile("FOR NO KEY UPDATE\\s*\\|\\| \\[([0-9a-f-]{36}),").matcher(st);
                    if (pm.find()) {
                        prefixOps.add(pm.group(1));
                    } else {
                        break;
                    }
                }
            }
            boolean completeOrderedPrefix = prefixOps.equals(List.of(prior.toString(), repair.toString()));
            // Analyzer sensitivity control: the same settlement EDT with a write inserted before its prefix must FAIL.
            String analyzerControl = "no settlement EDT recorded";
            if (settled != null) {
                List<String> mutated = new ArrayList<>();
                boolean injected = false;
                for (String line : lines) {
                    mutated.add(line);
                    String[] f = line.split("\t", 5);
                    if (!injected && f.length >= 4 && f[2].equals(settled.conn()) && f[3].equals("BEGIN")
                            && lines.indexOf(line) == firstBeginOf(lines, settled)) {
                        mutated.add(f[0] + "\t" + f[1] + "\t" + f[2] + "\tEXEC\tUPDATE gas.quarantine_object SET detail = ? WHERE quarantine_id = ?");
                        injected = true;
                    }
                }
                FoAnalyzer.Verdict cv = FoAnalyzer.evaluate(mutated);
                analyzerControl = injected && cv.outcome().equals("FAIL") ? "premature write before the prefix reported FAIL"
                        : "NOT DETECTED (" + cv.outcome() + ", injected " + injected + ")";
                if (!(injected && cv.outcome().equals("FAIL"))) {
                    fails.add("analyzer control: a premature write before the prefix was not detected");
                }
            }
            e.put("afterOwnerExit", after);
            e.put("quarantine", q);
            e.put("priorClaimAfter", priorClaim);
            e.put("priorReclaimEvents", reclaimed);
            e.put("settlementPrefix", prefixOps);
            e.put("settlementEdt", settlement);
            e.put("analyzerControl", analyzerControl);
            e.put("violations", v.violations());
            e.put("unclassified", v.unclassified());
            ctx.cases().evidence().event("F-O cross-operation repair", e);
            Files.copy(r.timeline(w2), ctx.cases().runDir().resolve("F-O-cross-operation-W2-timeline.tsv"));
            if (!refused.contains("REFUS") && !refused.contains("WAIT") && !refused.contains("not") && refused.contains("COMPLETED")) {
                fails.add("R completed while A's live owner held A: " + refused);
            }
            if (!completeOrderedPrefix) {
                fails.add("settlement prefix " + prefixOps + " is not the complete ascending set [" + prior + ", " + repair + "]");
            }
            if (!"false".equals(priorClaim)) {
                fails.add("A's claim was not released by the settlement: " + priorClaim);
            }
            if (q == null || !q.contains("QUARANTINED")) {
                fails.add("the partial object was not QUARANTINED: " + q);
            }
            if (!v.violations().isEmpty()) {
                fails.add("F-O violations: " + v.violations());
            }
            ctx.cases().record(item(), "cross-operation repair", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                    "real REPAIR " + repair + " settling a quarantine move whose claimant set includes PRIOR operation " + prior
                            + " (lower uuid; fixture-inserted claim at the same target) held by a live owner: while it lived R "
                            + refused + ", snapshot unchanged " + before.equals(during) + "; after its confirmed exit R " + after
                            + ", prefix " + prefixOps + ", quarantine " + q + ", A's claim " + priorClaim + "; detector controls: "
                            + e.get("snapshotDetectorControl") + " / " + analyzerControl
                            + (fails.isEmpty() ? "" : "; FAILURES: " + fails));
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

    /** Database rows and volume files the refused settlement must not change (Q, U, claims, filesystem). */
    private static String snapshot(Rig r, UUID repair, UUID prior, String target) throws Exception {
        StringBuilder b = new StringBuilder();
        b.append(scalar(r.w, "SELECT coalesce(string_agg(state || ':' || source_path || ':' || coalesce(detail, ''), ',' ORDER BY created_at), 'none') "
                + "FROM gas.quarantine_object WHERE operation_id = '" + repair + "'")).append(" | ");
        b.append(scalar(r.w, "SELECT coalesce(string_agg(status || ':' || path, ',' ORDER BY path), 'none') FROM gas.unresolved_object")).append(" | ");
        b.append(scalar(r.w, "SELECT string_agg(operation_id || ':' || target_created || ':' || state, ',' ORDER BY operation_id) "
                + "FROM gas.file_operation WHERE operation_id IN ('" + repair + "','" + prior + "')")).append(" | ");
        try (var files = Files.walk(r.app.volumeRoot)) {
            for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                b.append(r.app.volumeRoot.relativize(f)).append('=').append(Files.size(f)).append(':')
                        .append(Files.getLastModifiedTime(f).toMillis()).append(';');
            }
        }
        return b.toString();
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
