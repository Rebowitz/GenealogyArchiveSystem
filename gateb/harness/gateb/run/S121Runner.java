package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY §12.1 runner (plan §5.8; contract §12.1), variants A, B and C, each on its own scratch world and schedule
 * (never combined). Common rules: server-side barriers only (no timed sleep is a barrier; bounded waits only observe a
 * named state); application retries disabled (every attempt is one recorded controller-directed command); every
 * SQLSTATE recorded. Lock state is established by (a) verified hook placement on the exact backend
 * {@code (pid, backend_start)}, (b) the recorded statement timeline and the per-operation acquisition instrumentation
 * ({@code gateb_prelock_hooks.sql}), (c) known single-row statement outcomes; {@code pg_blocking_pids} only corroborates.
 * No assertion rests on tuple entries in {@code pg_locks}.
 * <p>
 * <b>A</b> (actual post-reclaim overlap): two RECEIVING REPAIR operations A &lt; B on one content X, both held and renewed
 * one operation per transaction by W1 (the prototype's {@code renewReceiver}). W1's renewal of B is stopped at barrier 1,
 * a RESTRICTIVE row-security policy evaluated while the row is scanned, i.e. before the UPDATE locks it (A-2); W1 is
 * killed and its exit confirmed while that backend R survives (A-3); W2 reclaims A then B (A-4); barrier 1 is released
 * and R stops at barrier 2, the BEFORE ROW UPDATE hook PostgreSQL fires after locking B (A-5); W2's destruction-shaped
 * EDT (the prototype's UUID-ordered prefix A, B, then Ct(X)) holds A and waits on B (A-6); R never requests A (A-7,
 * three sources). Run "success" releases barrier 2 (A-8); run "timeout" keeps it closed throughout the replacement's
 * {@code lock_timeout} (A-9). A-10 in both. The fixture making X repairable (state DAMAGED) is set by the harness.
 * <p>
 * <b>B</b> (busy reclaim and refusal): as before (B-1..B-3).
 * <p>
 * <b>C</b> (characterisation of the superseded multi-row renewal, never validation): the superseded
 * {@code UPDATE … ANY(:ids)} statement over A and B on a harness connection with sequential scans only; A's row version
 * is placed after B's. Whether it locks B before A is ESTABLISHED by the acquisition instrumentation while it is held at
 * the barrier after B's lock; only then is the opposing wait graph built with a UUID-ordered prefix (A, then B) and the
 * outcome (40P01 or not) recorded. Otherwise "not reproduced" is stated with the observed order.
 */
public final class S121Runner implements ItemRunner {

    private static final Duration T = Duration.ofSeconds(120);

    private Context ctx;

    @Override
    public String item() {
        return "12.1";
    }

    @Override
    public void run(Context context) throws Exception {
        ctx = context;
        ItemRunner.guarded(ctx, item(), List.of("B"), this::variantB);
        ItemRunner.guarded(ctx, item(), List.of("A"), this::variantA);
        ItemRunner.guarded(ctx, item(), List.of("C"), this::variantC);
    }

    // ---- shared rig -----------------------------------------------------------------------------------------------

    private final class Rig implements AutoCloseable {
        final ScratchWorld w;
        final ScratchApp app;
        final Connection observer;
        final Launcher launcher;
        final Path work;
        final List<Launched> subjects = new ArrayList<>();

        Rig(String label) throws Exception {
            Path tmp = Files.createTempDirectory("gateb-121" + label);
            work = Files.createDirectories(tmp.resolve("work"));
            launcher = new Launcher(work, null, null);
            w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence());
            app = ScratchApp.create(w, tmp, 4);
            observer = w.connect(w.observer(), w.database(), "observer-reads-named-tables");
            ctx.cases().evidence().event("settings", Map.copyOf(w.settings()));
        }

        Launched subject(String name, Map<String, String> extra) throws Exception {
            Map<String, String> env = new LinkedHashMap<>(extra);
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
            Launched s = launcher.launchApp(name, env);
            subjects.add(s);
            return s;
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
            try {
                observer.close();
            } catch (SQLException ignored) {
                // closing
            }
            app.close();
            w.close();
        }
    }

    private static String appName(Launched s) {
        return "genealogy-archive-gateb-" + s.name;
    }

    // ---- variant B (unchanged schedule) -----------------------------------------------------------------------------

    private void variantB() throws Exception {
        var ev = ctx.cases().evidence();
        try (Rig r = new Rig("b")) {
            Launched w1 = r.subject("W1b", Map.of());
            Launched w2 = r.subject("W2b", Map.of());
            Map<String, Object> e = new LinkedHashMap<>();
            r.launcher.send(w1, "receive-hold v121b 1024");
            UUID b = null;
            for (int i = 0; i < 400 && b == null; i++) {
                b = opByKey(r.observer, "v121b");
                Thread.sleep(50);
            }
            if (b == null) {
                ctx.cases().record(item(), "B", Outcome.INVALID, "the RECEIVING operation was not established");
                return;
            }
            UUID oldInterval = interval(r.observer, b);
            r.launcher.kill(w1);
            var exit = r.launcher.confirmExit(w1, T);
            e.put("B", b.toString());
            e.put("oldInterval", String.valueOf(oldInterval));
            e.put("w1Exit", exit.orElse("NOT CONFIRMED"));
            String holderApp = "genealogy-archive-gateb-runtime";
            r.w.arm(holderApp, b, "renew", "b-holder");
            String b2;
            List<Integer> holder;
            boolean holderAlive;
            UUID intervalAfterB2;
            int eventsAfterB2;
            try (Connection barrier = r.w.holdBarrier("b-holder")) {
                final UUID op = b;
                CompletableFuture<Boolean> renewal = CompletableFuture.supplyAsync(
                        () -> r.app.preservation().context().operations().renewReceiver(op));
                holder = List.of();
                for (int i = 0; i < 200 && holder.isEmpty(); i++) {
                    holder = r.w.waitingAtBarrier(holderApp, "b-holder");
                    Thread.sleep(50);
                }
                e.put("holderAtBarrier", holder);
                b2 = call(r.launcher, w2, "reclaim " + b);
                intervalAfterB2 = interval(r.observer, b);
                eventsAfterB2 = reclaimEvents(r.observer, b);
                holderAlive = !holder.isEmpty() && r.w.waitingAtBarrier(holderApp, "b-holder").equals(holder);
                e.put("B-2", b2);
                e.put("intervalAfterB2", String.valueOf(intervalAfterB2));
                e.put("reclaimEventsAfterB2", eventsAfterB2);
                e.put("holderStillAtBarrier", holderAlive);
                barrier.close();
                e.put("holderRenewalResult", String.valueOf(renewal.get()));
            }
            String b3 = call(r.launcher, w2, "reclaim " + b);
            UUID intervalAfterB3 = interval(r.observer, b);
            e.put("B-3 (fresh attempt)", b3);
            e.put("intervalAfterB3", String.valueOf(intervalAfterB3));
            e.put("reclaimEventsAfterB3", reclaimEvents(r.observer, b));
            ev.event("12.1 B", e);
            boolean invalid = exit.isEmpty() || holder.isEmpty() || !holderAlive;
            boolean b2ok = b2.contains("55P03") && oldInterval.equals(intervalAfterB2) && eventsAfterB2 == 0;
            boolean b3ok = b3.startsWith("HELD") && reclaimEvents(r.observer, b) == 1;
            ctx.cases().record(item(), "B", invalid ? Outcome.INVALID : b2ok && b3ok ? Outcome.PASS : Outcome.FAIL,
                    invalid ? "precondition not established (exit " + e.get("w1Exit") + ", holder " + holder + ", alive "
                            + holderAlive + ")"
                            : "B-2: " + b2 + "; interval unchanged " + oldInterval.equals(intervalAfterB2) + ", events "
                            + eventsAfterB2 + "; B-3 fresh attempt after the holder ended: " + b3 + ", reclaim events "
                            + reclaimEvents(r.observer, b));
            r.launcher.send(w2, "halt");
        }
    }

    // ---- variant A -------------------------------------------------------------------------------------------------

    private void variantA() throws Exception {
        List<String> success = variantARun("success");
        List<String> timeout = variantARun("timeout");
        String invalid = success.get(0).equals("INVALID") ? "success: " + success.get(1)
                : timeout.get(0).equals("INVALID") ? "timeout: " + timeout.get(1) : null;
        boolean fail = success.get(0).equals("FAIL") || timeout.get(0).equals("FAIL");
        Outcome o = fail ? Outcome.FAIL : invalid != null ? Outcome.INVALID : Outcome.PASS;
        ctx.cases().record(item(), "A", o, "run success: " + success.get(1) + " || run timeout: " + timeout.get(1));
    }

    /** One run of variant A. Returns {outcome, basis}. */
    private List<String> variantARun(String run) throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        try (Rig r = new Rig("a-" + run)) {
            r.w.installPrelockHooks();
            // Content X: one File ingested by the harness (setup), then made repairable (fixture: DAMAGED).
            var op0 = r.app.receive("v121a-x", gateb.subject.AppSubject.manufactured("v121a-x", 4096));
            r.app.preservation().processor().process(op0.operationId(), () -> { });
            UUID x = scalarUuid(r.w, "SELECT content_id FROM gas.file_operation WHERE operation_id = '" + op0.operationId() + "'");
            try (Connection s = r.w.superConnection(r.w.database()); Statement st = s.createStatement()) {
                st.execute("UPDATE gas.file_content SET state = 'DAMAGED' WHERE content_id = '" + x + "'");
            }
            e.put("X", String.valueOf(x));
            Path tl1 = r.work.resolve("W1a.timeline");
            Path tl2 = r.work.resolve("W2a.timeline");
            Launched w1 = r.subject("W1a-" + run, Map.of("GATEB_RECEIVING_TIMEOUT_SECONDS", "60", "GATEB_TIMELINE", tl1.toString()));
            Launched w2 = r.subject("W2a-" + run, Map.of("GATEB_TIMELINE", tl2.toString()));
            // A-1: two RECEIVING REPAIR operations of X, held and renewed one per transaction by W1.
            start(r.launcher, w1, "repair-hold " + x + " 64 BODY1"); // each command taken before the next is written
            start(r.launcher, w1, "repair-hold " + x + " 64 BODY2");
            List<UUID> ops = List.of();
            for (int i = 0; i < 400 && ops.size() < 2; i++) {
                ops = repairsOf(r.observer, x);
                Thread.sleep(50);
            }
            if (ops.size() != 2) {
                return List.of("INVALID", "A-1 not established: repairs " + ops);
            }
            List<UUID> sorted = new ArrayList<>(ops);
            sorted.sort(UUID_ORDER);
            UUID a = sorted.get(0);
            UUID b = sorted.get(1);
            e.put("A", a.toString());
            e.put("B", b.toString());
            // A-2: barrier 1 (pre-acquisition) for W1's renewal of B; barrier 2 (after B's lock) armed too.
            String app1 = appName(w1);
            Connection bar1 = r.w.holdBarrier("a121-1-" + run);
            Connection bar2 = r.w.holdBarrier("a121-2-" + run);
            r.w.instrument(app1);
            r.w.armPrelock(app1, b, "a121-1-" + run);
            r.w.arm(app1, b, "renew", "a121-2-" + run);
            String[] at1 = awaitOne(r.w, "a121-1-" + run, 30);
            if (at1 == null) {
                return List.of("INVALID", "A-2: W1's renewal of B never reached barrier 1");
            }
            int rPid = Integer.parseInt(at1[0]);
            String rStart = at1[1];
            List<UUID> lockedAtA2 = r.w.acquiredBy(rPid, List.of(a, b));
            String rQuery = query(r.w, rPid);
            e.put("R", rPid + "/" + rStart);
            e.put("A-2 R query", rQuery);
            e.put("A-2 R acquired (instrumentation)", lockedAtA2.toString());
            // A-3: kill W1; confirm exit; R alive, same (pid, backend_start), still at barrier 1.
            r.launcher.kill(w1);
            var exit = r.launcher.confirmExit(w1, T);
            String[] still = awaitOne(r.w, "a121-1-" + run, 1);
            boolean rAlive = still != null && still[0].equals(at1[0]) && still[1].equals(rStart);
            e.put("A-3 W1 exit", exit.orElse("NOT CONFIRMED"));
            e.put("A-3 R alive at barrier 1", rAlive);
            if (exit.isEmpty() || !rAlive) {
                bar1.close();
                bar2.close();
                return List.of("INVALID", "A-3 not established: exit " + exit.orElse("NOT CONFIRMED") + ", R alive " + rAlive);
            }
            // A-4: reclaim A then B (T-6 under E-1/E-2).
            UUID oldA = interval(r.observer, a);
            UUID oldB = interval(r.observer, b);
            String ra = call(r.launcher, w2, "reclaim-hold " + a);
            String rb = call(r.launcher, w2, "reclaim-hold " + b);
            UUID newA = interval(r.observer, a);
            UUID newB = interval(r.observer, b);
            int evA = reclaimEvents(r.observer, a);
            int evB = reclaimEvents(r.observer, b);
            e.put("A-4", ra + " | " + rb + " events A=" + evA + " B=" + evB);
            if (!ra.startsWith("HELD") || !rb.startsWith("HELD") || evA != 1 || evB != 1 || newA.equals(oldA) || newB.equals(oldB)) {
                fails.add("A-4 both reclaims did not commit: " + ra + " / " + rb + " events " + evA + "/" + evB);
            }
            Map<String, String> rowsBefore = rows(r.w, a, b);
            // A-5: release barrier 1; R locks B and stops at barrier 2.
            bar1.close();
            String[] at2 = awaitOne(r.w, "a121-2-" + run, 30);
            boolean sameR = at2 != null && at2[0].equals(at1[0]) && at2[1].equals(rStart);
            List<UUID> lockedAtA5 = sameR ? r.w.acquiredBy(rPid, List.of(a, b)) : List.of();
            e.put("A-5 R at barrier 2", sameR);
            e.put("A-5 R acquired (instrumentation)", lockedAtA5.toString());
            if (!sameR) {
                bar2.close();
                return List.of("INVALID", "A-5: R did not reach barrier 2 (placement not verified)");
            }
            if (!lockedAtA5.equals(List.of(b))) {
                fails.add("A-5: R's acquired operations at barrier 2 are " + lockedAtA5 + ", not [B]");
            }
            // A-6: the replacement's destruction-shaped EDT: prefix A, B (prototype order), then Ct(X).
            long lockTimeout = "success".equals(run) ? 60_000 : 3_000;
            int edt = start(r.launcher, w2, "edt " + lockTimeout + " " + b + "," + a + " " + x + " go");
            Integer replacementPid = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (replacementPid == null && System.nanoTime() - deadline < 0) {
                replacementPid = waitingPrefix(r.w, appName(w2));
                Thread.sleep(50);
            }
            List<String> w2Prefix = prefixLines(tl2);
            boolean aHeldThenB = w2Prefix.size() >= 2 && w2Prefix.get(w2Prefix.size() - 2).contains("[" + a)
                    && w2Prefix.get(w2Prefix.size() - 1).contains("[" + b);
            String blockers = replacementPid == null ? "none" : blockers(r.w, replacementPid);
            e.put("A-6 W2 prefix statements (timeline)", w2Prefix);
            e.put("A-6 replacement backend", String.valueOf(replacementPid));
            e.put("A-6 pg_blocking_pids (corroboration)", blockers);
            if (replacementPid == null || !aHeldThenB) {
                fails.add("A-6: replacement not established holding A and waiting on B (timeline " + w2Prefix + ", backend "
                        + replacementPid + ")");
            } else if (!blockers.equals("{" + rPid + "}")) {
                fails.add("A-6: replacement blocked by " + blockers + ", not {R=" + rPid + "}");
            }
            // A-7: R never requests A: the captured statement, the hooks (after the fact), the instrumentation.
            List<String> w1Renewals = renewalLines(tl1);
            String edtResult;
            if ("success".equals(run)) {
                bar2.close(); // A-8
                edtResult = await(r.launcher, w2, edt, T);
            } else {
                edtResult = await(r.launcher, w2, edt, T); // A-9: barrier 2 held throughout the replacement's lock_timeout
                boolean aFree = nowaitFree(r.w, a);
                e.put("A-9 A free after the rollback (NOWAIT probe)", aFree);
                if (!aFree) {
                    fails.add("A-9: A still locked after the replacement's rollback");
                }
                bar2.close();
            }
            // R's statement ends (autocommit, client gone).
            for (int i = 0; i < 200 && backendPresent(r.w, rPid, rStart); i++) {
                Thread.sleep(50);
            }
            Map<String, String> rowsAfter = rows(r.w, a, b);
            List<String> firings = r.w.firings();
            e.put("A-7 W1 renewal statements (timeline, last 6)", w1Renewals.subList(Math.max(0, w1Renewals.size() - 6), w1Renewals.size()));
            e.put("A-7 hook firings", firings);
            e.put("edt", edtResult);
            e.put("rowsBefore", rowsBefore);
            e.put("rowsAfter", rowsAfter);
            boolean rQueryIsSingleOp = rQuery.contains("WHERE state = 'RECEIVING' AND operation_id = $1");
            boolean hooksOnlyB = !firings.isEmpty() && firings.stream().allMatch(f -> f.contains("op=" + b));
            boolean lastRenewalB = !w1Renewals.isEmpty() && w1Renewals.get(w1Renewals.size() - 1).contains(b.toString());
            if (!rQueryIsSingleOp || !hooksOnlyB || !lastRenewalB || lockedAtA5.contains(a)) {
                fails.add("A-7: R requested A or its single-operation statement was not established (query single-op "
                        + rQueryIsSingleOp + ", hooks only B " + hooksOnlyB + ", last W1 renewal B " + lastRenewalB + ")");
            }
            if (edtResult.contains("40P01")) {
                fails.add("40P01 on the corrected path: " + edtResult);
            }
            if ("success".equals(run) && !edtResult.contains("COMMITTED")) {
                fails.add("A-8: replacement did not complete: " + edtResult);
            }
            if ("timeout".equals(run) && !edtResult.contains("55P03")) {
                fails.add("A-9: replacement did not get 55P03: " + edtResult);
            }
            // A-10: no stale EDT; R changed only B's receiver_alive_at; the replacement wrote only its notes (success run).
            String diff = rowDiff(rowsBefore, rowsAfter, b, "success".equals(run));
            e.put("A-10 row differences", diff);
            if (!diff.isEmpty()) {
                fails.add("A-10: unexpected row changes: " + diff);
            }
            ctx.cases().evidence().event("12.1 A " + run, e);
            Files.copy(tl1, ctx.cases().runDir().resolve("12.1-A-" + run + "-W1-timeline.tsv"));
            Files.copy(tl2, ctx.cases().runDir().resolve("12.1-A-" + run + "-W2-timeline.tsv"));
            r.launcher.send(w2, "release-held");
            r.launcher.send(w2, "halt");
            String basis = "R=" + rPid + "; A-2 acquired " + lockedAtA2 + "; A-3 R alive after W1's confirmed exit; A-4 " + ra + " / " + rb
                    + "; A-5 R acquired " + lockedAtA5 + "; A-6 blockers " + blockers + "; replacement " + edtResult
                    + "; A-10 " + (diff.isEmpty() ? "only B.receiver_alive_at by R" : diff);
            return fails.isEmpty() ? List.of("PASS", basis) : List.of("FAIL", basis + "; FAILURES: " + String.join("; ", fails));
        }
    }

    // ---- variant C -------------------------------------------------------------------------------------------------

    private void variantC() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        try (Rig r = new Rig("c")) {
            r.w.installPrelockHooks();
            // D4-39 CW-11: no staging pre-creation any more. GAS-P4-008 is corrected on this branch (owner-only creation,
            // concurrent creation validated), so the two concurrent uploads exercise the real first use (the earlier
            // pre-creation hid it, GB review §12).
            Launched w1 = r.subject("W1c", Map.of("GATEB_NO_RENEWAL", "1"));
            start(r.launcher, w1, "receive-hold v121c-1 64");
            start(r.launcher, w1, "receive-hold v121c-2 64");
            UUID o1 = null;
            UUID o2 = null;
            for (int i = 0; i < 400 && (o1 == null || o2 == null); i++) {
                o1 = opByKey(r.observer, "v121c-1");
                o2 = opByKey(r.observer, "v121c-2");
                Thread.sleep(50);
            }
            if (o1 == null || o2 == null) {
                List<String> out = r.launcher.lines(w1.name);
                ctx.cases().record(item(), "C", Outcome.INVALID, "the two RECEIVING operations were not established (" + o1 + ", "
                        + o2 + "); subject record tail: " + out.subList(Math.max(0, out.size() - 6), out.size()));
                return;
            }
            UUID a = UUID_ORDER.compare(o1, o2) < 0 ? o1 : o2;
            UUID b = a.equals(o1) ? o2 : o1;
            try (Connection s = r.w.superConnection(r.w.database()); Statement st = s.createStatement()) {
                // Places a new version of A's row after B's in the heap (characterisation setup; the order actually
                // used is established by the instrumentation below, never assumed).
                st.execute("UPDATE gas.file_operation SET updated_at = updated_at WHERE operation_id = '" + a + "'");
            }
            UUID ia = interval(r.observer, a);
            UUID ib = interval(r.observer, b);
            String barrier = "c121-b";
            String mApp = "gateb-121c-multirow";
            r.w.instrument(mApp);
            Connection hold = r.w.holdBarrier(barrier);
            r.w.arm(mApp, b, "renew", barrier);
            Connection m = r.w.connect(r.w.runtime(), r.w.database(), "121c-multirow");
            try (Statement st = m.createStatement()) {
                st.execute("SET application_name = '" + mApp + "'");
                st.execute("SET enable_indexscan = off");
                st.execute("SET enable_bitmapscan = off");
                st.execute("SET enable_tidscan = off");
            }
            int mPid = VrRunner.pid(m);
            final UUID fa = a;
            final UUID fb = b;
            CompletableFuture<String> multi = CompletableFuture.supplyAsync(() -> {
                try (PreparedStatement p = m.prepareStatement("""
                        UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp()
                         WHERE state = 'RECEIVING' AND operation_id = ANY (CAST(? AS uuid[]))""")) {
                    p.setArray(1, m.createArrayOf("varchar", new String[] {fa.toString(), fb.toString()}));
                    return "updated " + p.executeUpdate();
                } catch (SQLException ex) {
                    return "sqlstate=" + ex.getSQLState() + " " + ex.getMessage();
                }
            });
            String[] at = awaitOne(r.w, barrier, 20);
            List<UUID> order = at == null ? List.of() : r.w.acquiredBy(mPid, List.of(a, b));
            e.put("A", a.toString());
            e.put("B", b.toString());
            e.put("multi-row statement at the barrier after B's lock", at != null);
            e.put("acquired before the barrier (instrumentation)", order.toString());
            if (at == null || !Integer.toString(mPid).equals(at[0])) {
                hold.close();
                multi.get(30, TimeUnit.SECONDS);
                m.close();
                ctx.cases().evidence().event("12.1 C", e);
                ctx.cases().record(item(), "C", Outcome.INVALID, "CHARACTERISATION: the multi-row statement did not reach the "
                        + "barrier after B's lock; acquisition order not established");
                return;
            }
            if (!order.equals(List.of(b))) {
                hold.close();
                String mr = multi.get(30, TimeUnit.SECONDS);
                m.close();
                e.put("multi", mr);
                ctx.cases().evidence().event("12.1 C", e);
                ctx.cases().record(item(), "C", Outcome.PASS, "CHARACTERISATION ONLY (never validation): NOT REPRODUCED — the "
                        + "instrumentation shows the superseded statement had acquired " + order + " when it reached B's "
                        + "barrier, i.e. not B before A; no wait graph was built");
                return;
            }
            // B before A established deterministically. The UUID-ordered prefix takes A, then requests B.
            Connection p = r.w.connect(r.w.runtime(), r.w.database(), "121c-prefix");
            p.setAutoCommit(false);
            int pPid = VrRunner.pid(p);
            String aHeld;
            try (PreparedStatement ps = p.prepareStatement(
                    "SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE")) {
                ps.setObject(1, a);
                ps.setObject(2, ia);
                try (ResultSet rs = ps.executeQuery()) {
                    aHeld = rs.next() ? "A held" : "A not held";
                }
            }
            final UUID fib = ib;
            CompletableFuture<String> prefixB = CompletableFuture.supplyAsync(() -> {
                try (PreparedStatement ps = p.prepareStatement(
                        "SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE")) {
                    ps.setObject(1, fb);
                    ps.setObject(2, fib);
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? "B held" : "B not held";
                    }
                } catch (SQLException ex) {
                    return "sqlstate=" + ex.getSQLState() + " " + ex.getMessage();
                }
            });
            String pBlockers = "none";
            for (int i = 0; i < 200; i++) {
                pBlockers = blockers(r.w, pPid);
                if (!"{}".equals(pBlockers)) {
                    break;
                }
                Thread.sleep(50);
            }
            hold.close(); // the multi-row statement continues to A
            String mr = multi.get(60, TimeUnit.SECONDS);
            String pr = prefixB.get(60, TimeUnit.SECONDS);
            String mBlockers = "(ended)";
            try {
                p.rollback();
            } catch (SQLException ignored) {
                // already aborted
            }
            p.close();
            m.close();
            boolean deadlock = mr.contains("40P01") || pr.contains("40P01");
            e.put("prefix A", aHeld);
            e.put("prefix waiting on B, pg_blocking_pids (corroboration)", pBlockers);
            e.put("multi-row result", mr);
            e.put("prefix B result", pr);
            e.put("multi blockers", mBlockers);
            ctx.cases().evidence().event("12.1 C", e);
            ctx.cases().record(item(), "C", Outcome.PASS, "CHARACTERISATION ONLY (never validation): B locked before A "
                    + "(instrumentation " + order + " at B's barrier); prefix " + aHeld + ", then waited on B (blocked by "
                    + pBlockers + ", multi-row backend " + mPid + "); after the barrier: multi-row " + mr + ", prefix " + pr + " -> "
                    + (deadlock ? "REPRODUCED (40P01 observed)" : "NOT REPRODUCED (no 40P01)"));
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    /** PostgreSQL uuid order: unsigned, byte-wise. */
    static final Comparator<UUID> UUID_ORDER = (x, y) -> {
        int c = Long.compareUnsigned(x.getMostSignificantBits(), y.getMostSignificantBits());
        return c != 0 ? c : Long.compareUnsigned(x.getLeastSignificantBits(), y.getLeastSignificantBits());
    };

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

    private static String query(ScratchWorld w, int pid) throws SQLException {
        try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement(
                "SELECT query FROM pg_stat_activity WHERE pid = ?")) {
            p.setInt(1, pid);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getString(1).replaceAll("\\s+", " ") : "";
            }
        }
    }

    private static String blockers(ScratchWorld w, int pid) throws SQLException {
        try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement("SELECT pg_blocking_pids(?)::text")) {
            p.setInt(1, pid);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    /** The backend of {@code app} waiting on a lock while running an O-prefix statement, if any. */
    private static Integer waitingPrefix(ScratchWorld w, String app) throws SQLException {
        try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement("""
                SELECT pid FROM pg_stat_activity WHERE application_name = ? AND wait_event_type = 'Lock'
                   AND query LIKE '%FOR NO KEY UPDATE%'""")) {
            p.setString(1, app);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    private static boolean backendPresent(ScratchWorld w, int pid, String start) throws SQLException {
        try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement(
                "SELECT count(*) FROM pg_stat_activity WHERE pid = ? AND backend_start::text = ?")) {
            p.setInt(1, pid);
            p.setString(2, start);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1) == 1;
            }
        }
    }

    /** A known single-row statement: a NOWAIT row lock on {@code op} succeeds iff no transaction holds it. */
    private static boolean nowaitFree(ScratchWorld w, UUID op) throws SQLException {
        try (Connection c = w.connect(w.runtime(), w.database(), "nowait-probe")) {
            c.setAutoCommit(false);
            try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR NO KEY UPDATE NOWAIT")) {
                p.setObject(1, op);
                p.executeQuery().close();
                return true;
            } catch (SQLException ex) {
                if ("55P03".equals(ex.getSQLState())) {
                    return false;
                }
                throw ex;
            } finally {
                c.rollback();
            }
        }
    }

    private static Map<String, String> rows(ScratchWorld w, UUID a, UUID b) throws SQLException {
        Map<String, String> out = new LinkedHashMap<>();
        try (Connection c = w.superConnection(w.database()); PreparedStatement p = c.prepareStatement(
                "SELECT operation_id::text, to_jsonb(f)::text FROM gas.file_operation f WHERE operation_id IN (?, ?)")) {
            p.setObject(1, a);
            p.setObject(2, b);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getString(1), rs.getString(2));
                }
            }
        }
        return out;
    }

    /** Columns that differ, other than B's receiver_alive_at and (when allowed) the replacement's notes. */
    private static String rowDiff(Map<String, String> before, Map<String, String> after, UUID b, boolean notesAllowed) {
        List<String> out = new ArrayList<>();
        for (String id : before.keySet()) {
            Map<String, String> x = flat(before.get(id));
            Map<String, String> y = flat(after.getOrDefault(id, "{}"));
            for (String k : x.keySet()) {
                if (java.util.Objects.equals(x.get(k), y.get(k))) {
                    continue;
                }
                if (k.equals("receiver_alive_at") && id.equals(b.toString())) {
                    continue;
                }
                if (k.equals("message") && notesAllowed) {
                    continue;
                }
                out.add(id.substring(0, 8) + "." + k);
            }
        }
        return String.join(",", out);
    }

    /** Minimal flat JSON object reader (top-level keys of to_jsonb output; values compared as raw text). */
    private static Map<String, String> flat(String json) {
        Map<String, String> m = new LinkedHashMap<>();
        Matcher mm = Pattern.compile("\"([a-z_0-9]+)\": (\"(?:[^\"\\\\]|\\\\.)*\"|[^,}]+)").matcher(json);
        while (mm.find()) {
            m.put(mm.group(1), mm.group(2));
        }
        return m;
    }

    private static List<String> prefixLines(Path timeline) throws Exception {
        if (!Files.exists(timeline)) {
            return List.of();
        }
        return Files.readAllLines(timeline, StandardCharsets.UTF_8).stream()
                .filter(l -> l.contains("FOR NO KEY UPDATE") && l.contains("effect_interval_id")).toList();
    }

    private static List<String> renewalLines(Path timeline) throws Exception {
        if (!Files.exists(timeline)) {
            return List.of();
        }
        return Files.readAllLines(timeline, StandardCharsets.UTF_8).stream()
                .filter(l -> l.contains("SET receiver_alive_at")).toList();
    }

    private static UUID scalarUuid(ScratchWorld w, String sql) throws SQLException {
        try (Connection c = w.superConnection(w.database()); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getObject(1, UUID.class);
        }
    }

    private static List<UUID> repairsOf(Connection observer, UUID content) throws Exception {
        List<UUID> out = new ArrayList<>();
        try (PreparedStatement p = observer.prepareStatement(
                "SELECT operation_id FROM gas.file_operation WHERE kind = 'REPAIR' AND state = 'RECEIVING' AND content_id = ?")) {
            p.setObject(1, content);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getObject(1, UUID.class));
                }
            }
        }
        return out;
    }

    private static final Pattern STARTED = Pattern.compile("STARTED (\\d+) (.*)$");

    private static int start(Launcher launcher, Launched s, String command) throws Exception {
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

    private static String await(Launcher launcher, Launched s, int n, Duration timeout) throws Exception {
        return launcher.awaitLine(s.name, Pattern.compile("DONE " + n + " \\S+ (.*)$"), timeout).group(1);
    }

    private static String call(Launcher launcher, Launched s, String command) throws Exception {
        return await(launcher, s, start(launcher, s, command), T);
    }

    private static UUID opByKey(Connection observer, String key) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT operation_id FROM gas.file_operation WHERE item_key = ?")) {
            p.setString(1, key);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getObject(1, UUID.class) : null;
            }
        }
    }

    static UUID interval(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT effect_interval_id FROM gas.file_operation WHERE operation_id = ?")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getObject(1, UUID.class);
            }
        }
    }

    static int reclaimEvents(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT count(*) FROM gas.file_operation_event "
                + "WHERE operation_id = ? AND detail LIKE 'EFFECT_OWNER_RECLAIMED%'")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
