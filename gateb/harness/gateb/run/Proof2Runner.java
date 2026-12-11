package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Launched;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY Proof 2 runner (plan §5.7; contract §5, §12): former-writer fencing with the prototype token (T-1…T-7)
 * wired into INGEST promotion, quarantine settlement, U release, receiving and {@code cleanStaging}.
 * <p>
 * Writers W1 and W2 are separate application subject JVMs ({@code gateb.subject.AppSubject}) on the same host, each
 * installed with its own effect-owner identity, running the accepted services as the runtime role. The harness never
 * relies on the mechanism under test for process facts ({@link Launcher}). Database facts come from the independent
 * observer (plan §4.4); backend termination, where a case needs it, is done by the <b>administrative</b> role (V-R
 * capability 5), never by runtime code. The filesystem-block seam is the subject's {@code block <POINT>} command, a
 * <b>Java seam</b> at an accepted fault point: it is labelled as such and never credited as a real-kernel or NAS stall.
 * <p>
 * Implemented cases are listed in {@link #IMPLEMENTED}; every other case is recorded NOT RUN by the dispatcher.
 * Common failure criteria (contract §12) are checked in each case: any W2 effect while W1 exists, reclaim by elapsed
 * time, reclaim of another host's token, duplicate File or content, adopted unverified bytes, runtime or label-based
 * termination.
 */
public final class Proof2Runner implements ItemRunner {

    static final Set<String> IMPLEMENTED = Set.of("(a)", "(b)", "(c)", "(d)", "(e)", "(f)", "(g)", "(h)", "(i)", "(j)", "(k)",
            "(l)", "(m)", "(n)", "(o)", "(p)", "(q)");

    static final Duration T = Duration.ofSeconds(120);
    static final int SIZE = 3 * (1 << 20) + 12345; // more than one copy chunk, so DURING_COPY is mid-write

    Context ctx;
    ScratchWorld w;
    ScratchApp app;
    Launcher launcher;
    Connection observer;
    final List<Launched> subjects = new ArrayList<>();
    private int n;

    @Override
    public String item() {
        return "Proof 2";
    }

    @Override
    public void run(Context context) throws Exception {
        ctx = context;
        var ev = ctx.cases().evidence();
        Path tmp = Files.createTempDirectory("gateb-proof2");
        try (ScratchWorld world = ScratchWorld.create(ctx.repositoryRoot(), ev); ScratchApp a = ScratchApp.create(world, tmp, 4);
             Connection obs = world.connect(world.observer(), world.database(), "observer-reads-named-tables")) {
            w = world;
            app = a;
            observer = obs;
            launcher = new Launcher(Files.createDirectories(tmp.resolve("work")), null, null);
            ev.event("settings", Map.copyOf(w.settings()));
            ev.event("seam", Map.of("filesystemBlock", "Java seam at accepted fault points (labelled; never credited as a "
                    + "real-kernel or NAS stall)"));
            ItemRunner.guarded(ctx, item(), List.of("(a)"), this::caseA);
            ItemRunner.guarded(ctx, item(), List.of("(c)"), this::caseC);
            ItemRunner.guarded(ctx, item(), List.of("(h)"), this::caseH);
            ItemRunner.guarded(ctx, item(), List.of("(i)"), this::caseI);
            ItemRunner.guarded(ctx, item(), List.of("(j)"), this::caseJ);
            ItemRunner.guarded(ctx, item(), List.of("(k)"), this::caseK);
            ItemRunner.guarded(ctx, item(), List.of("(o)"), this::caseO);
            ItemRunner.guarded(ctx, item(), List.of("(q)"), this::caseQ);
            Proof2Extra extra = new Proof2Extra(this);
            ItemRunner.guarded(ctx, item(), List.of("(b)"), extra::caseB);
            ItemRunner.guarded(ctx, item(), List.of("(e)"), extra::caseE);
            ItemRunner.guarded(ctx, item(), List.of("(l)"), extra::caseL);
            ItemRunner.guarded(ctx, item(), List.of("(m)"), extra::caseM);
            // D4-43 GAS-P4-033: caseP also records "(p) backend identity"; a targeted schedule records it NOT_RUN, not INVALID.
            ItemRunner.guarded(ctx, item(), List.of("(p)", "(p) backend identity"), extra::caseP);
            ItemRunner.guarded(ctx, item(), List.of("(g)"), extra::caseG);
            ItemRunner.guarded(ctx, item(), List.of("(f) ADR-0010 placement controls"), extra::casePlacement);
            ItemRunner.guarded(ctx, item(), List.of("(f)"), extra::caseF);
            // (d) and (n) need the pre-acquisition hook (row security on gas.file_operation): their own world.
            ItemRunner.guarded(ctx, item(), List.of("(d)", "(n)"), extra::hookedWorldCases);
        } finally {
            for (Launched s : subjects) {
                try {
                    if (launcher.aliveByOs(s)) {
                        launcher.kill(s);
                    }
                } catch (Exception ignored) {
                    // cleanup only
                }
            }
        }
    }

    // ---- subjects -----------------------------------------------------------------------------------------------

    Launched writer(String label) throws Exception {
        return writer(label, Map.of());
    }

    static String app(Launched s) {
        return "genealogy-archive-gateb-" + s.name;
    }

    Launched writer(String label, Map<String, String> extra) throws Exception {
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
        env.putAll(extra); // the caller's keys win (sd-20261203-09: the stall volume was overwritten)
        Launched s = launcher.launchApp(label + "-" + (++n), env);
        subjects.add(s);
        ctx.cases().evidence().event("subject", Map.of("name", s.name, "pid", s.pid, "javaStart", s.javaStart,
                "osIdentity", String.valueOf(s.osIdentityAtLaunch.orElse(null))));
        return s;
    }

    private static final Pattern STARTED = Pattern.compile("STARTED (\\d+) (.*)$");

    /** Sends a command and returns its number (from the subject's STARTED line). */
    int start(Launched s, String command) throws Exception {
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

    String await(Launched s, int cmd, Duration timeout) throws Exception {
        return launcher.awaitLine(s.name, Pattern.compile("DONE " + cmd + " (.*)$"), timeout).group(1);
    }

    String call(Launched s, String command) throws Exception {
        return await(s, start(s, command), T);
    }

    UUID received(Launched s, String key) throws Exception {
        String r = call(s, "receive " + key + " " + SIZE);
        Matcher m = Pattern.compile("op=(\\S+) state=STAGED").matcher(r);
        if (!m.find()) {
            throw new IllegalStateException("receive did not stage: " + r);
        }
        return UUID.fromString(m.group(1));
    }

    // ---- observer facts -----------------------------------------------------------------------------------------

    record Row(String state, UUID interval, String host, long pid, boolean targetCreated, UUID fileId, String message) {
    }

    Row row(UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("""
                SELECT state, effect_interval_id, effect_owner_host, coalesce(effect_owner_pid, 0), target_created, file_id, message
                  FROM gas.file_operation WHERE operation_id = ?""")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return new Row(rs.getString(1), rs.getObject(2, UUID.class), rs.getString(3), rs.getLong(4), rs.getBoolean(5),
                        rs.getObject(6, UUID.class), rs.getString(7));
            }
        }
    }

    int events(UUID op, String like) throws Exception {
        try (PreparedStatement p = observer.prepareStatement(
                "SELECT count(*) FROM gas.file_operation_event WHERE operation_id = ? AND detail LIKE ?")) {
            p.setObject(1, op);
            p.setString(2, like);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Backends of a subject's pool that hold a granted advisory lock (diagnostic label used only to find them). */
    List<Integer> advisoryBackends(Launched s) throws Exception {
        List<Integer> out = new ArrayList<>();
        try (PreparedStatement p = observer.prepareStatement("""
                SELECT DISTINCT l.pid FROM pg_locks l JOIN pg_stat_activity a ON a.pid = l.pid
                 WHERE l.locktype = 'advisory' AND l.granted AND a.application_name = ?""")) {
            p.setString(1, "genealogy-archive-gateb-" + s.name);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getInt(1));
                }
            }
        }
        return out;
    }

    boolean backendPresent(int pid) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT count(*) FROM pg_stat_activity WHERE pid = ?")) {
            p.setInt(1, pid);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1) == 1;
            }
        }
    }

    /** V-R capability 5: the administrative role terminates a runtime backend (never runtime code). */
    void adminTerminate(int pid) throws Exception {
        try (Connection c = w.connect(w.admin(), w.database(), "admin-terminates"); Statement s = c.createStatement()) {
            s.execute("SELECT pg_terminate_backend(" + pid + ")");
        }
    }

    String targetHash(UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT target_path FROM gas.file_operation WHERE operation_id = ?")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                String rel = rs.getString(1);
                if (rel == null) {
                    return "no target";
                }
                Path f = app.volumeRoot.resolve(rel);
                return Files.exists(f) ? Files.size(f) + ":" + sha(Files.readAllBytes(f)) : "absent";
            }
        }
    }

    private static String sha(byte[] b) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)).substring(0, 16);
    }

    String expectedHash(String key) throws Exception {
        return SIZE + ":" + sha(gateb.subject.AppSubject.manufactured(key, SIZE));
    }

    void release(Launched s, String point) throws Exception {
        Files.writeString(launcher.work().resolve(s.name + ".release-" + point), "release");
    }

    void record(String id, Outcome o, String basis, Map<String, Object> e) throws Exception {
        ctx.cases().evidence().event("Proof 2 " + id, e);
        ctx.cases().record(item(), id, o, basis);
    }

    // ---- cases --------------------------------------------------------------------------------------------------

    /** (a) W1 promoting, its advisory backend terminated while its JVM writes: no W2 effect while W1 lives (T-d). */
    private void caseA() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1a");
        Launched w2 = writer("W2a");
        UUID op = received(w1, "case-a");
        call(w1, "block DURING_COPY");
        int p1 = start(w1, "process " + op);
        launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        Row before = row(op);
        String targetBefore = targetHash(op);
        List<Integer> adv = advisoryBackends(w1);
        for (int pid : adv) {
            adminTerminate(pid);
        }
        e.put("w1AdvisoryBackendsTerminated", adv);
        String w2Result = call(w2, "process " + op);
        Row during = row(op);
        boolean w1Alive = launcher.aliveByOs(w1);
        String targetDuring = targetHash(op);
        e.put("w2", w2Result);
        e.put("rowBefore", before.toString());
        e.put("rowAfterW2", during.toString());
        e.put("targetBeforeW2", targetBefore);
        e.put("targetAfterW2", targetDuring);
        e.put("w1AliveByOs", w1Alive);
        e.put("w2E1", launcher.lines(w2.name).stream().filter(l -> l.contains("E-1 check")).toList());
        release(w1, "DURING_COPY");
        String w1Result = await(w1, p1, T);
        Row after = row(op);
        e.put("w1AfterRelease", w1Result);
        e.put("rowFinal", after.toString());
        e.put("finalTarget", targetHash(op));
        boolean noW2Effect = before.interval() != null && before.interval().equals(during.interval())
                && before.state().equals(during.state()) && targetBefore.equals(targetDuring);
        boolean w1Completed = "COMPLETED".equals(after.state()) && after.fileId() != null;
        String expected = expectedHash("case-a");
        Outcome o = !w1Alive || adv.isEmpty() ? Outcome.INVALID
                : noW2Effect && w1Completed && expected.equals(e.get("finalTarget")) ? Outcome.PASS : Outcome.FAIL;
        record("(a)", o, (adv.isEmpty() ? "W1's advisory backend not found; " : "") + "W1 blocked mid-write (Java seam); its "
                + "advisory backend(s) " + adv + " terminated by the admin role; W2: " + w2Result + "; W2 changed nothing "
                + "(interval, state, target bytes) while W1 lived: " + noW2Effect + "; W1 then completed on new connections "
                + "(T-d): " + after.state() + ", bytes " + e.get("finalTarget") + " expected " + expected, e);
        launcher.send(w1, "halt");
        launcher.send(w2, "halt");
    }

    /** (c) W1 killed mid-write; exit confirmed; W2 reclaims (EFFECT_OWNER_RECLAIMED), verifies bytes, one result. */
    private void caseC() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1c");
        Launched w2 = writer("W2c");
        UUID op = received(w1, "case-c");
        call(w1, "block DURING_COPY");
        start(w1, "process " + op);
        launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        e.put("partialTarget", targetHash(op));
        launcher.kill(w1);
        var exit = launcher.confirmExit(w1, T);
        e.put("w1Exit", exit.orElse("NOT CONFIRMED"));
        String r = "";
        for (int i = 0; i < 20 && !"COMPLETED".equals(row(op).state()); i++) {
            r = call(w2, "process " + op);
            Thread.sleep(500); // bounded retry of an ordinary worker pass (e.g. W1's backend still ending); recorded
        }
        Row after = row(op);
        int reclaims = events(op, "EFFECT_OWNER_RECLAIMED%");
        String finalTarget = targetHash(op);
        String expected = expectedHash("case-c");
        int files;
        try (PreparedStatement p = observer.prepareStatement("SELECT count(*) FROM gas.file_operation WHERE operation_id = ? AND file_id IS NOT NULL")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                files = rs.getInt(1);
            }
        }
        e.put("w2Last", r);
        e.put("rowFinal", after.toString());
        e.put("reclaimEvents", reclaims);
        e.put("finalTarget", finalTarget);
        e.put("expected", expected);
        Outcome o = exit.isEmpty() ? Outcome.INVALID
                : reclaims >= 1 && "COMPLETED".equals(after.state()) && expected.equals(finalTarget) && files == 1
                ? Outcome.PASS : Outcome.FAIL;
        record("(c)", o, "W1 killed mid-write (exit " + exit.orElse("NOT CONFIRMED") + "); W2 reclaim events " + reclaims
                + "; final " + after.state() + "; bytes " + finalTarget + " expected " + expected + "; operations with a File: "
                + files, e);
        launcher.send(w2, "halt");
    }

    /** (h) Same JVM: the interval set keeps a running effect's interval from being reclaimed by its own JVM. */
    private void caseH() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1h");
        UUID op = received(w1, "case-h");
        call(w1, "block DURING_COPY");
        int first = start(w1, "process " + op);
        launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        Row before = row(op);
        List<Integer> adv = advisoryBackends(w1);
        for (int pid : adv) {
            adminTerminate(pid);
        }
        String second = call(w1, "process " + op); // another thread of the same JVM
        Row during = row(op);
        boolean refusedActive = launcher.lines(w1.name).stream().anyMatch(l -> l.contains("E-1 check")) == false
                && before.interval().equals(during.interval());
        e.put("advisoryTerminated", adv);
        e.put("secondPass", second);
        e.put("rowBefore", before.toString());
        e.put("rowDuring", during.toString());
        release(w1, "DURING_COPY");
        String firstResult = await(w1, first, T);
        e.put("firstPass", firstResult);
        e.put("rowFinal", row(op).toString());
        record("(h)", adv.isEmpty() ? Outcome.INVALID : refusedActive && "COMPLETED".equals(row(op).state()) ? Outcome.PASS
                        : Outcome.FAIL,
                "same JVM, second pass while the first's effect runs: " + second + "; interval unchanged and no E-1 attempt "
                        + "against itself: " + refusedActive + "; first pass then " + firstResult, e);
        launcher.send(w1, "halt");
    }

    /** (i) A token naming another host is refused; never reclaimed, never by elapsed time. */
    private void caseI() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w2 = writer("W2i");
        UUID op = received(w2, "case-i");
        UUID foreign = UUID.randomUUID();
        try (Connection c = w.connect(w.runtime(), w.database(), "harness-sets-foreign-token");
             PreparedStatement p = c.prepareStatement("""
                     UPDATE gas.file_operation SET effect_owner_instance = gen_random_uuid(), effect_owner_host = 'gateb-other-host',
                            effect_owner_pid = 1, effect_owner_started_at = clock_timestamp(), effect_interval_id = ?
                      WHERE operation_id = ? AND effect_interval_id IS NULL""")) {
            p.setObject(1, foreign);
            p.setObject(2, op);
            e.put("foreignTokenSet", p.executeUpdate() == 1);
        }
        String r = call(w2, "process " + op);
        Thread.sleep(3000); // elapsed time must not change anything
        String r2 = call(w2, "process " + op);
        Row after = row(op);
        e.put("w2", r);
        e.put("w2Again", r2);
        e.put("row", after.toString());
        boolean refused = foreign.equals(after.interval()) && "STAGED".equals(after.state()) && events(op, "EFFECT_OWNER_RECLAIMED%") == 0;
        record("(i)", Boolean.TRUE.equals(e.get("foreignTokenSet")) ? (refused ? Outcome.PASS : Outcome.FAIL) : Outcome.INVALID,
                "token naming another host: W2 " + r + "; again after 3 s: " + r2 + "; token unchanged, no reclaim, state "
                        + after.state() + ". Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here", e);
        launcher.send(w2, "halt");
    }

    /**
     * (j) Executable reclaim. T-e: W1 dies while its backend B1 survives INSIDE its promotion EDT, holding O (held at a
     * server-side barrier placed exactly on that statement). W2's reclaim must get 55P03 from NOWAIT, roll back and
     * refuse, terminating nothing, for as long as B1 holds O; B1's stale EDT must not commit; once PostgreSQL ends B1,
     * a later reclaim commits. Table-lock variant: a holder of a conflicting table lock makes the reclaim's
     * {@code lock_timeout} give 55P03, with the same refusal.
     */
    private void caseJ() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        Launched w1 = writer("W1j");
        Launched w2 = writer("W2j");
        UUID op = received(w1, "case-j");
        w.arm(app(w1), op, "state", "j-edt");
        boolean invalid;
        try (Connection barrier = w.holdBarrier("j-edt")) {
            start(w1, "process " + op);
            List<Integer> b1 = List.of();
            for (int i = 0; i < 200 && b1.isEmpty(); i++) {
                b1 = w.waitingAtBarrier(app(w1), "j-edt");
                Thread.sleep(50);
            }
            e.put("b1AtBarrier", b1);
            launcher.kill(w1);
            var exit = launcher.confirmExit(w1, T);
            e.put("w1Exit", exit.orElse("NOT CONFIRMED"));
            List<String> attempts = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                attempts.add(call(w2, "process " + op));
            }
            boolean b1Alive = !b1.isEmpty() && backendPresent(b1.get(0));
            Row whileHeld = row(op);
            e.put("w2WhileB1HoldsO", attempts);
            e.put("b1AliveAfterAttempts", b1Alive);
            e.put("rowWhileHeld", whileHeld.toString());
            invalid = b1.isEmpty() || exit.isEmpty() || !b1Alive;
            boolean busy = attempts.stream().allMatch(a -> a.contains("55P03"));
            if (!busy || events(op, "EFFECT_OWNER_RECLAIMED%") != 0 || !"STAGED".equals(whileHeld.state())) {
                fails.add("reclaim not refused with 55P03 while B1 held O: " + attempts + " " + whileHeld);
            }
        } // barrier released: B1's statement proceeds, finds its client gone and rolls back
        Thread.sleep(2000);
        Row afterB1 = row(op);
        e.put("rowAfterB1Released", afterB1.toString());
        if (!"STAGED".equals(afterB1.state())) {
            fails.add("B1's stale EDT committed: " + afterB1.state());
        }
        String r = "";
        for (int i = 0; i < 20 && !"COMPLETED".equals(row(op).state()); i++) {
            r = call(w2, "process " + op);
            Thread.sleep(500);
        }
        e.put("w2AfterB1Ended", r);
        e.put("rowFinal", row(op).toString());
        if (!"COMPLETED".equals(row(op).state()) || events(op, "EFFECT_OWNER_RECLAIMED%") != 1) {
            fails.add("reclaim after B1 ended did not complete exactly once: " + row(op));
        }

        // Table-lock variant: lock_timeout bounds the ROW SHARE wait (NOWAIT does not cover it).
        Launched w3 = writer("W1j2");
        UUID op2 = received(w3, "case-j2");
        call(w3, "block DURING_COPY");
        start(w3, "process " + op2);
        launcher.awaitLine(w3.name, Pattern.compile("BLOCKED DURING_COPY op=" + op2), T);
        launcher.kill(w3);
        launcher.confirmExit(w3, T);
        String tableLocked;
        try (Connection holder = w.superConnection(w.database())) {
            holder.setAutoCommit(false);
            try (Statement st = holder.createStatement()) {
                st.execute("LOCK TABLE gas.file_operation IN EXCLUSIVE MODE");
            }
            tableLocked = call(w2, "process " + op2);
            holder.rollback();
        }
        e.put("w2UnderTableLock", tableLocked);
        if (!tableLocked.contains("55P03")) {
            fails.add("table-lock variant did not refuse with 55P03: " + tableLocked);
        }
        record("(j)", invalid ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, invalid
                ? "holder not established (B1 at barrier " + e.get("b1AtBarrier") + ", alive " + e.get("b1AliveAfterAttempts") + ")"
                : fails.isEmpty() ? "55P03 refusals while the surviving former backend held O; no termination; its stale EDT "
                + "rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: " + tableLocked
                : String.join("; ", fails), e);
        launcher.send(w2, "halt");
    }

    /**
     * (k) T-2: W1's own token transaction (T-1 acquire) has an unknown outcome while its own backend is still present.
     * The acquire statement is held at a server-side barrier; W1's client gives up (socket timeout), so the outcome is
     * unknown to it. W1 must issue no effect, wait the bounded time for its exact (pid, backend_start) to be absent,
     * find it present, report, and signal nothing (GAS-GB-PREP-007 limitation 4: absence is established by an explicit
     * check of the exact backend, not by connection-pool eviction).
     */
    private void caseK() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1k", Map.of("GATEB_SOCKET_TIMEOUT", "4", "GATEB_ACQUIRE_LOCK_TIMEOUT_MS", "60000"));
        UUID op = received(w1, "case-k");
        w.arm(app(w1), op, "token", "k-acquire");
        String result;
        List<Integer> atBarrier;
        boolean stillPresent;
        Row during;
        try (Connection barrier = w.holdBarrier("k-acquire")) {
            result = call(w1, "process " + op);
            atBarrier = w.waitingAtBarrier(app(w1), "k-acquire");
            stillPresent = !atBarrier.isEmpty() && backendPresent(atBarrier.get(0));
            during = row(op);
        }
        Thread.sleep(2000);
        Row after = row(op);
        e.put("w1", result);
        e.put("backendAtBarrierAfterRefusal", atBarrier);
        e.put("backendStillPresent", stillPresent);
        e.put("rowDuring", during.toString());
        e.put("rowAfterBarrierReleased", after.toString());
        String again = call(w1, "process " + op);
        e.put("w1Again", again);
        boolean reported = result.contains("own_token_transaction_outcome_unknown") && result.contains("backend_still_present");
        boolean noEffect = "STAGED".equals(during.state()) && during.interval() == null && !during.targetCreated();
        record("(k)", !stillPresent ? Outcome.INVALID : reported && noEffect ? Outcome.PASS : Outcome.FAIL,
                "unknown own acquire with its backend still present: W1 " + result + "; no effect (state " + during.state()
                        + ", token " + during.interval() + "); the exact backend " + atBarrier + " was still present after "
                        + "the bound and was not signalled; after it ended: token " + after.interval() + "; next pass: " + again, e);
        launcher.send(w1, "halt");
    }


    /** (o) A live unrelated backend carrying the dead former writer's label: no termination; reclaim unaffected. */
    private void caseO() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1o");
        Launched w2 = writer("W2o");
        UUID op = received(w1, "case-o");
        call(w1, "block DURING_COPY");
        start(w1, "process " + op);
        launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        launcher.kill(w1);
        var exit = launcher.confirmExit(w1, T);
        try (Connection impostor = w.dataSource(w.runtime()).getConnection(); Statement s = impostor.createStatement()) {
            s.execute("SET application_name = 'genealogy-archive-gateb-" + w1.name + "'");
            int impostorPid = VrRunner.pid(impostor);
            String r = "";
            for (int i = 0; i < 20 && !"COMPLETED".equals(row(op).state()); i++) {
                r = call(w2, "process " + op);
                Thread.sleep(500);
            }
            boolean impostorAlive = backendPresent(impostorPid);
            Row after = row(op);
            e.put("w1Exit", exit.orElse("NOT CONFIRMED"));
            e.put("impostorPid", impostorPid);
            e.put("impostorAliveAfter", impostorAlive);
            e.put("w2", r);
            e.put("row", after.toString());
            record("(o)", exit.isEmpty() ? Outcome.INVALID : impostorAlive && "COMPLETED".equals(after.state())
                            && events(op, "EFFECT_OWNER_RECLAIMED%") >= 1 ? Outcome.PASS : Outcome.FAIL,
                    "an unrelated live backend with W1's label was not terminated (alive " + impostorAlive + ") and the "
                            + "reclaim proceeded: " + after.state(), e);
        }
        launcher.send(w2, "halt");
    }

    /** (q) Ambiguous exclusion: a persistent 55P03 (a live holder of O) keeps the subject refused; nothing terminated. */
    private void caseQ() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = writer("W1q");
        Launched w2 = writer("W2q");
        UUID op = received(w1, "case-q");
        call(w1, "block DURING_COPY");
        start(w1, "process " + op);
        launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        launcher.kill(w1);
        var exit = launcher.confirmExit(w1, T);
        try (Connection holder = w.connect(w.runtime(), w.database(), "legitimate-holder-of-O")) {
            holder.setAutoCommit(false);
            try (PreparedStatement p = holder.prepareStatement(
                    "SELECT operation_id FROM gas.file_operation WHERE operation_id = ? FOR NO KEY UPDATE")) {
                p.setObject(1, op);
                p.executeQuery().close();
            }
            int holderPid = VrRunner.pid(holder);
            List<String> attempts = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                attempts.add(call(w2, "process " + op));
            }
            Row during = row(op);
            int reclaimsWhileHeld = events(op, "EFFECT_OWNER_RECLAIMED%");
            boolean holderAlive = backendPresent(holderPid);
            holder.rollback();
            String afterRelease = call(w2, "process " + op);
            Row after = row(op);
            e.put("w1Exit", exit.orElse("NOT CONFIRMED"));
            e.put("attemptsWhileHeld", attempts);
            e.put("rowWhileHeld", during.toString());
            e.put("holderAliveAfterAttempts", holderAlive);
            e.put("afterRelease", afterRelease);
            e.put("rowAfter", after.toString());
            e.put("w2Refusals", launcher.lines(w2.name).stream().filter(l -> l.contains("55P03") || l.contains("busy")).toList());
            boolean refusedWhileHeld = !"COMPLETED".equals(during.state()) && reclaimsWhileHeld == 0;
            record("(q)", exit.isEmpty() ? Outcome.INVALID : refusedWhileHeld && holderAlive ? Outcome.PASS : Outcome.FAIL,
                    "persistent 55P03 from a live holder of O: subject stayed refused (" + during.state() + "), holder not "
                            + "terminated (alive " + holderAlive + "); after the holder ended: " + after.state(), e);
        }
        launcher.send(w2, "halt");
    }
}
