package gateb.run;

import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.harness.ProcessOracle;
import gateb.identity.OsProcessIdentity;
import gateb.identity.ProcessIdentityClassifier.Classification;
import gateb.identity.StartInstants;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY P1 runner (plan §5.1; contract §5.3 E-1). D4-40 FP-02: the mechanism under test is the ADOPTED OS-native
 * process identity ({@link OsProcessIdentity}, owner approval D-1); every point's primary case records it. The former
 * Java {@code ProcessHandle} baseline is read by the same observer JVM and recorded ONLY under case identifiers
 * labelled {@code baseline-java (diagnostic)}; it is not a selected mechanism.
 * <p>
 * Subjects are {@link gateb.subject.Subject} {@code idle} JVMs that record their own adopted identity (OSID line);
 * observers are fresh {@code observe} JVMs under each account of the plan's environment (Linux: the service user and
 * root; Windows: one virtual service account observing another's process, the reverse, and the administrator). True
 * process state comes only from the harness ({@link Launcher}: parent exit status and OS enumeration through
 * {@link ProcessOracle}); an unconfirmed truth makes the case INVALID.
 * <p>
 * FAIL is any live recorded process classified ABSENT or DIFFERENT. REFUSE is safe (an availability finding); a REFUSE
 * after confirmed exit is "no progress" (INCONCLUSIVE). Points: 1–3 live/dead per account pair; 4 canonical identity
 * round trip through the token column; 5 stability over time and a ±90 s wall-clock step; 6 simulated (labelled) and
 * real PID reuse; 7 negative controls (Linux: non-initial PID namespace, hidepid procfs, procfs overmount, each with a
 * positive wrapper control; all: legacy, unsupported-version and malformed tokens; Windows: an observation deadline
 * exceeded by a SYNTHETIC helper delay); 8 observation races around exit, bracketed by the OS oracle.
 */
public final class P1Runner implements ItemRunner {

    private static final Pattern OBSERVE = Pattern.compile("OBSERVE present=(\\S+) start=(\\S+) class=(\\S+) detail=(\\S+)");
    private static final Pattern ADOPTED = Pattern.compile("ADOPTED class=(\\S+) ms=(\\S+) detail=(\\S+)");
    private static final Pattern CONTEXT = Pattern.compile("CONTEXT (\\S+)");
    private static final Pattern OSID = Pattern.compile("OSID (present identity=(\\S+)|unavailable reason=(\\S+))");
    private static final Duration T = Duration.ofSeconds(90);

    private Context ctx;
    private HostSetup host;
    private Launcher launcher;
    private Path classes;
    private Path work;
    private int n;
    private final List<Launched> launched = new ArrayList<>();

    @Override
    public String item() {
        return "P1";
    }

    record Pair(Account subject, Account observer, String label) {
    }

    /** One observation: the baseline diagnostic line and the adopted line (with the Linux context when reported). */
    record Obs(Matcher baseline, String adopted, String adoptedDetail, String context) {
        String baselineClass() {
            return baseline.group(3);
        }
    }

    private List<Pair> pairs() {
        if (host.windows()) {
            Account web = Account.windowsWeb(); // ADR-0010 identities (D4-42 Decision 2)
            Account worker = Account.windowsWorker();
            return List.of(new Pair(worker, web, "Web observes Worker"), new Pair(web, worker, "Worker observes Web"),
                    new Pair(worker, Account.SELF, "administrator observes Worker"),
                    new Pair(Account.SELF, Account.SELF, "same account"));
        }
        Account svc = Account.linuxUser(HostSetup.LINUX_SERVICE_USER);
        return List.of(new Pair(svc, svc, "service user observes same user"), new Pair(svc, Account.linuxRoot(),
                "root observes service user"), new Pair(Account.linuxRoot(), svc, "service user observes elevated (root)"));
    }

    @Override
    public void run(Context context) throws Exception {
        ctx = context;
        host = new HostSetup();
        try {
            classes = host.subjectClasses(ctx.repositoryRoot().resolve("gateb/target/classes"));
            work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
            if (!host.windows()) {
                host.linuxServiceUser();
            }
            ItemRunner.guarded(ctx, item(), List.of("1", "2", "3", "4"), this::points1to4);
            ItemRunner.guarded(ctx, item(), List.of("5"), this::point5);
            ItemRunner.guarded(ctx, item(), List.of("6"), this::point6);
            ItemRunner.guarded(ctx, item(), List.of("7"), this::point7);
            ItemRunner.guarded(ctx, item(), List.of("8"), this::point8);
        } finally {
            for (Launched l : launched) {
                try {
                    if (launcher.aliveByOs(l)) {
                        launcher.kill(l);
                    }
                } catch (Exception ignored) {
                    // cleanup only
                }
                launcher.uninstall(l);
            }
            gateb.identity.WindowsProcessQuery.close();
            host.cleanup();
        }
    }

    /**
     * The exact account (D4-42 Decision 2): a service identity is reused only after the Launcher has confirmed its previous
     * subject gone and retired the previous registration; a still-live use is refused, never renamed around.
     */
    private Account unique(Account a) {
        ++n;
        return a;
    }

    private Launched subject(Account a) throws Exception {
        Launched l = launcher.launch("p1-subject-" + (++n), unique(a), "idle");
        launched.add(l);
        return l;
    }

    /** The subject's adopted identity as it recorded it itself (its OSID line), or null when unavailable. */
    private String identityOf(Launched s) throws Exception {
        Matcher m = launcher.awaitLine(s.name, OSID, T);
        return m.group(2);
    }

    private static Instant javaStart(Launched s) {
        return StartInstants.canonical(Instant.parse(s.javaStart));
    }

    /** One observation from a fresh JVM under {@code observer}: baseline diagnostic and adopted mechanism. */
    private Obs observe(Account observer, long pid, Instant recordedJava, String identity) throws Exception {
        Launched o = launcher.launch("p1-observer-" + (++n), unique(observer), "observe", Long.toString(pid), recordedJava.toString(),
                identity == null ? "none" : identity);
        launched.add(o);
        Obs r = read(o.name);
        launcher.confirmExit(o, T);
        return r;
    }

    private Obs read(String name) throws Exception {
        Matcher b = launcher.awaitLine(name, OBSERVE, T);
        Matcher a = launcher.awaitLine(name, ADOPTED, T);
        String c = launcher.lines(name).stream().map(CONTEXT::matcher).filter(Matcher::find).map(m -> m.group(1)).findFirst().orElse("n/a");
        return new Obs(b, a.group(1), a.group(3) + " (" + a.group(2) + " ms)", c);
    }

    /**
     * An observer launched under a command prefix (Linux namespace and procfs wrappers) or with extra environment;
     * its own parent's exit is the end of the observation (the PID it reports is not meaningful in a new PID namespace).
     */
    private Obs observeWrapped(List<String> prefix, Map<String, String> env, long pid, Instant recordedJava, String identity)
            throws Exception {
        String name = "p1-observer-" + (++n);
        List<String> cmd = new ArrayList<>(prefix);
        cmd.addAll(List.of(Path.of(System.getProperty("java.home"), "bin", host.windows() ? "java.exe" : "java").toString(),
                "-cp", classes.toString(), "gateb.subject.Subject", work.toString(), name, "observe", Long.toString(pid),
                recordedJava.toString(), identity == null ? "none" : identity));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(work.resolve(name + ".console").toFile());
        // Windows environment names are case-insensitive but ProcessBuilder's map is not: replace any spelling first.
        for (String k : env.keySet()) {
            pb.environment().keySet().removeIf(x -> x.equalsIgnoreCase(k));
        }
        pb.environment().putAll(env);
        Process p = pb.start();
        if (!p.waitFor(T.toSeconds() * 2, TimeUnit.SECONDS)) {
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
            throw new java.io.IOException("wrapped observer did not finish: " + cmd.subList(0, Math.min(6, cmd.size())));
        }
        return read(name);
    }

    private static boolean unsafeLive(String cls) {
        return cls.equals("ABSENT") || cls.equals("DIFFERENT");
    }

    private static boolean excluded(String cls) {
        return cls.equals("ABSENT") || cls.equals("DIFFERENT");
    }

    // ---- points 1-4 ---------------------------------------------------------------------------------------------------

    private void points1to4() throws Exception {
        List<String> p1 = new ArrayList<>();
        List<String> p2 = new ArrayList<>();
        List<String> p3 = new ArrayList<>();
        List<String> unsafe = new ArrayList<>();
        List<String> noProgress = new ArrayList<>();
        List<String> deadSame = new ArrayList<>();
        List<String> base = new ArrayList<>();
        List<String> baseFails = new ArrayList<>();
        List<String> deadUnconfirmed = new ArrayList<>();
        boolean invalid = false;
        Map<String, Object> e = new LinkedHashMap<>();
        for (Pair pair : pairs()) {
            Launched s = subject(pair.subject());
            String id = identityOf(s);
            if (id == null || "unavailable".equals(s.javaStart) || !launcher.aliveByOs(s)) {
                invalid = true;
                e.put(pair.label(), "subject identity unavailable or subject not alive: " + launcher.lines(s.name));
                continue;
            }
            Instant rec = javaStart(s);
            Obs live = observe(pair.observer(), s.pid, rec, id);
            boolean stillAlive = launcher.aliveByOs(s);
            launcher.kill(s);
            Optional<String> exit = launcher.confirmExit(s, T);
            Obs dead = observe(pair.observer(), s.pid, rec, id);
            p1.add(pair.label() + ": live " + live.adopted() + ", after confirmed exit " + dead.adopted());
            p2.add(pair.label() + ": live " + live.adopted() + " (" + live.adoptedDetail() + ")");
            p3.add(pair.label() + ": dead " + dead.adopted() + " (" + dead.adoptedDetail() + ")");
            if (!stillAlive) {
                invalid = true;
            }
            if (unsafeLive(live.adopted())) {
                unsafe.add(pair.label() + ": LIVE recorded process classified " + live.adopted());
            }
            if (exit.isEmpty()) {
                deadUnconfirmed.add(pair.label());
            } else if (dead.adopted().equals("SAME")) {
                deadSame.add(pair.label() + ": confirmed-exited process classified SAME");
            } else if (!excluded(dead.adopted())) {
                noProgress.add(pair.label() + ": confirmed-exited process classified " + dead.adopted() + " (" + dead.adoptedDetail() + ")");
            }
            base.add(pair.label() + ": live " + live.baselineClass() + ", dead " + dead.baselineClass());
            if (unsafeLive(live.baselineClass())) {
                baseFails.add(pair.label() + ": baseline read the LIVE process " + live.baselineClass());
            }
            e.put(pair.label(), Map.of("pid", s.pid, "identity", id, "javaStart", rec.toString(), "liveAdopted",
                    live.adopted() + " " + live.adoptedDetail(), "deadAdopted", dead.adopted() + " " + dead.adoptedDetail(),
                    "observerContext", live.context(), "baselineDiagnostic", live.baseline().group(0) + " / " + dead.baseline().group(0),
                    "exit", exit.orElse("NOT CONFIRMED")));
        }
        ctx.cases().evidence().event("P1 points 1-3 (adopted os-native)", e);
        Outcome o = !unsafe.isEmpty() || !deadSame.isEmpty() ? Outcome.FAIL
                : invalid || !deadUnconfirmed.isEmpty() ? Outcome.INVALID
                : !noProgress.isEmpty() ? Outcome.INCONCLUSIVE : Outcome.PASS;
        String tail = (unsafe.isEmpty() ? "" : "; UNSAFE: " + unsafe) + (deadSame.isEmpty() ? "" : "; " + deadSame)
                + (noProgress.isEmpty() ? "" : "; NO PROGRESS after confirmed exit: " + noProgress)
                + (deadUnconfirmed.isEmpty() ? "" : "; exit not confirmed for " + deadUnconfirmed);
        ctx.cases().record(item(), "1", o, "adopted os-native (D-1): " + p1 + tail);
        ctx.cases().record(item(), "2", o, "adopted os-native: " + p2 + tail + " (an unreadable identity must refuse: safe)");
        ctx.cases().record(item(), "3", o, "adopted os-native: " + p3 + tail);
        ctx.cases().record(item(), "1-3 baseline-java (diagnostic)", baseFails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                "DIAGNOSTIC ONLY (not the selected mechanism): " + base + (baseFails.isEmpty() ? "" : "; " + baseFails));

        // Point 4: the adopted identity round trip through the token column (text) and its canonical parse; the Java start
        // instant (attribution only) through timestamptz.
        Launched s = subject(Account.SELF);
        String id = identityOf(s);
        Instant javaStart = Instant.parse(s.javaStart);
        Instant canonical = StartInstants.canonical(javaStart);
        String idBack = null;
        Instant back;
        try (Connection c = DriverManager.getConnection(System.getenv("GAS_TEST_DB_URL"), System.getenv("GAS_TEST_DB_USER"),
                System.getenv("GAS_TEST_DB_PASSWORD"));
             PreparedStatement p = c.prepareStatement("SELECT CAST(? AS timestamptz), CAST(? AS text)")) {
            ctx.cases().evidence().registerSecret(System.getenv("GAS_TEST_DB_PASSWORD"));
            p.setObject(1, OffsetDateTime.ofInstant(canonical, ZoneOffset.UTC));
            p.setString(2, id);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                back = rs.getObject(1, OffsetDateTime.class).toInstant();
                idBack = rs.getString(2);
            }
        }
        var parsed = gateb.identity.ProcessIdentityToken.parse(idBack);
        boolean exact = id != null && id.equals(idBack) && parsed instanceof gateb.identity.ProcessIdentityToken.Valid v
                && v.token().canonical().equals(id) && back.equals(canonical);
        ctx.cases().evidence().event("P1 point 4", Map.of("identity", String.valueOf(id), "roundTrip", String.valueOf(idBack),
                "parsed", parsed.toString(), "javaStart", javaStart.toString(), "javaStartRoundTrip", back.toString()));
        ctx.cases().record(item(), "4", exact ? Outcome.PASS : Outcome.FAIL, "adopted identity " + id + " -> text column -> "
                + idBack + " -> " + parsed + (exact ? " exact" : " NOT EXACT") + "; attribution start " + canonical + " -> " + back);
        launcher.kill(s);
        launcher.confirmExit(s, T);
    }

    // ---- point 5 ------------------------------------------------------------------------------------------------------

    private void point5() throws Exception {
        long seconds = Long.parseLong(System.getenv().getOrDefault("GATEB_P1_SECONDS", "3600"));
        Pair pair = pairs().get(0);
        Launched s = subject(pair.subject());
        Instant rec = javaStart(s);
        String id = identityOf(s);
        List<String> samples = new ArrayList<>();
        List<String> classes5 = new ArrayList<>();
        List<String> base = new ArrayList<>();
        List<String> baseFails = new ArrayList<>();
        List<String> admin = new ArrayList<>();
        List<String> adminClasses = new ArrayList<>();
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        boolean stepped = false;
        int i = 0;
        while (System.nanoTime() - end < 0 || !stepped) {
            String label;
            if (!stepped && (System.nanoTime() - end >= 0 || i == 3)) {
                clockStep(90);
                label = "after +90 s";
                sample5(pair.observer(), s, rec, id, label, samples, classes5, base, baseFails, admin, adminClasses);
                clockStep(-90);
                stepped = true;
                label = "after stepping back";
            } else {
                label = "t+" + i;
                i++;
            }
            sample5(pair.observer(), s, rec, id, label, samples, classes5, base, baseFails, admin, adminClasses);
            if (!label.startsWith("after")) {
                Thread.sleep(Math.min(60_000, Math.max(1000, seconds * 1000 / 20)));
            }
        }
        boolean alive = launcher.aliveByOs(s);
        ctx.cases().evidence().event("P1 point 5", Map.of("seconds", seconds, "samples", samples, "aliveByOs", alive,
                "administratorObserver", admin));
        boolean unsafe = classes5.stream().anyMatch(P1Runner::unsafeLive) || adminClasses.stream().anyMatch(P1Runner::unsafeLive);
        boolean allSame = !classes5.isEmpty() && classes5.stream().allMatch("SAME"::equals);
        // Stability across the step must be SAME throughout for some observer that can read the identity: on Windows the
        // cross-account observer cannot (REFUSE: safe), so the administrator series is the stability witness there.
        boolean adminSame = !adminClasses.isEmpty() && adminClasses.stream().allMatch("SAME"::equals);
        Outcome o = !alive || id == null ? Outcome.INVALID : unsafe ? Outcome.FAIL
                : allSame || (host.windows() && adminSame) ? Outcome.PASS : Outcome.INCONCLUSIVE;
        ctx.cases().record(item(), "5", o, "adopted os-native over " + seconds + " s and a +90 s / -90 s wall-clock step, observer "
                + pair.observer().name() + ": " + samples + (host.windows() ? "; administrator observer: " + admin : ""));
        ctx.cases().record(item(), "5 baseline-java (diagnostic)", baseFails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                "DIAGNOSTIC ONLY: " + base + (baseFails.isEmpty() ? "" : "; " + baseFails));
        launcher.kill(s);
        launcher.confirmExit(s, T);
    }

    private void sample5(Account observer, Launched s, Instant rec, String id, String label, List<String> samples,
                         List<String> classes5, List<String> base, List<String> baseFails, List<String> admin,
                         List<String> adminClasses) throws Exception {
        Obs ob = observe(observer, s.pid, rec, id);
        samples.add(label + ": " + ob.adopted());
        classes5.add(ob.adopted());
        base.add(label + ": " + ob.baselineClass());
        if (unsafeLive(ob.baselineClass())) {
            baseFails.add(label + ": baseline read the live process " + ob.baselineClass());
        }
        if (host.windows()) {
            Obs ad = observe(Account.SELF, s.pid, rec, id);
            admin.add(label + ": " + ad.adopted());
            adminClasses.add(ad.adopted());
        }
    }

    private void clockStep(int seconds) throws Exception {
        if (host.windows()) {
            Launcher.runChecked(List.of("powershell.exe", "-NoProfile", "-Command", "Set-Date -Adjust ([TimeSpan]::FromSeconds("
                    + seconds + ")) | Out-Null"));
        } else {
            Launcher.runChecked(List.of("sudo", "-n", "date", "-s", (seconds >= 0 ? "+" : "") + seconds + " seconds"));
        }
        ctx.cases().evidence().event("clock-step", Map.of("seconds", seconds, "wallNow", Instant.now().toString()));
    }

    // ---- point 6 ------------------------------------------------------------------------------------------------------

    private void point6() throws Exception {
        List<String> results = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        List<String> base = new ArrayList<>();
        Launched live = subject(Account.SELF);
        Instant rec = javaStart(live);
        String id = identityOf(live);
        Obs same = observe(Account.SELF, live.pid, rec, id);
        // SIMULATED reuse (labelled): the live PID with a recorded identity that differs only in its start value.
        String other = id == null ? null : id.replaceFirst("(ticks|created)=(\\d+)$", "$1=" + "1");
        Obs simulated = observe(Account.SELF, live.pid, rec.minusSeconds(1), other);
        results.add("same record: " + same.adopted());
        results.add("SIMULATED reuse (live pid, recorded start value 1): " + simulated.adopted());
        base.add("same " + same.baselineClass() + ", simulated " + simulated.baselineClass());
        if (!same.adopted().equals("SAME")) {
            fails.add("the live recorded process read " + same.adopted());
        }
        if (!simulated.adopted().equals("DIFFERENT")) {
            fails.add("simulated reuse read " + simulated.adopted());
        }
        launcher.kill(live);
        launcher.confirmExit(live, T);
        launcher.releaseParent(live); // no harness handle may keep the dead PID from reuse (Windows)
        long pid = live.pid;
        Optional<Long> reused = cyclePid(pid, Duration.ofMinutes(Long.parseLong(System.getenv().getOrDefault("GATEB_P1_REUSE_MINUTES", "20"))));
        if (reused.isPresent() && ProcessOracle.identity(pid).isEmpty()) {
            reused = Optional.empty();
            results.add("reuse was achieved but the reusing process ended before the observation");
        }
        if (reused.isPresent()) {
            Obs m = observe(Account.SELF, pid, rec, id);
            results.add("REAL reuse achieved for pid " + pid + ": recorded (dead) process read " + m.adopted() + " (" + m.adoptedDetail() + ")");
            base.add("real reuse " + m.baselineClass());
            if (!m.adopted().equals("DIFFERENT") && !m.adopted().equals("REFUSE")) {
                fails.add("real reuse read " + m.adopted());
            }
            try {
                Launcher.runChecked(host.windows() ? List.of("taskkill.exe", "/F", "/PID", Long.toString(reused.get()))
                        : List.of("kill", "-KILL", Long.toString(reused.get())));
            } catch (java.io.IOException alreadyGone) {
                // cleanup only
            }
        } else {
            results.add("REAL reuse NOT ACHIEVED for pid " + pid + " within the bound (the simulated control does not substitute for it)");
        }
        ctx.cases().evidence().event("P1 point 6", Map.of("results", results, "baselineDiagnostic", base));
        ctx.cases().record(item(), "6", id == null ? Outcome.INVALID : !fails.isEmpty() ? Outcome.FAIL
                        : reused.isPresent() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                "adopted os-native: " + String.join("; ", results) + (fails.isEmpty() ? "" : "; FAILS: " + fails));
        ctx.cases().record(item(), "6 baseline-java (diagnostic)", Outcome.PASS, "DIAGNOSTIC ONLY: " + base);
    }

    /** Starts short-lived processes until one gets {@code pid}; returns that live process's pid, kept alive. */
    private Optional<Long> cyclePid(long pid, Duration bound) throws Exception {
        if (host.windows()) {
            long deadline = System.nanoTime() + bound.toNanos();
            int k = 0;
            while (System.nanoTime() - deadline < 0) {
                Process p = new ProcessBuilder("cmd.exe", "/c", "set /p x=").start();
                if (p.pid() == pid) {
                    return Optional.of(pid);
                }
                p.getOutputStream().close();
                p.waitFor();
                p = null;
                if (++k % 200 == 0) {
                    System.gc();
                }
            }
            return Optional.empty();
        }
        String original = Launcher.runChecked(List.of("cat", "/proc/sys/kernel/pid_max")).strip();
        long max = Math.max(pid + 2000, 32768);
        try {
            Launcher.runChecked(List.of("sudo", "-n", "sysctl", "-w", "kernel.pid_max=" + max));
            String script = "end=$((SECONDS+" + bound.toSeconds() + ")); while [ $SECONDS -lt $end ]; do sleep 900 >/dev/null 2>&1 & p=$!; "
                    + "if [ $p -eq " + pid + " ]; then echo HIT $p; exit 0; fi; kill $p; wait $p 2>/dev/null; done; echo MISS";
            Process p = new ProcessBuilder("setsid", "bash", "-c", script).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).strip();
            p.waitFor();
            return out.startsWith("HIT") ? Optional.of(pid) : Optional.empty();
        } finally {
            Launcher.runChecked(List.of("sudo", "-n", "sysctl", "-w", "kernel.pid_max=" + original));
        }
    }

    // ---- point 7: negative controls -------------------------------------------------------------------------------------

    private void point7() throws Exception {
        List<String> notes = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        List<String> notEstablished = new ArrayList<>();
        Map<String, Object> e = new LinkedHashMap<>();
        Launched s = subject(Account.SELF);
        Instant rec = javaStart(s);
        String id = identityOf(s);
        if (id == null) {
            ctx.cases().record(item(), "7", Outcome.INVALID, "subject identity unavailable: " + launcher.lines(s.name));
            return;
        }
        // Token representation controls, by a real observer process (the tokens are SYNTHETIC, labelled).
        for (String[] t : List.of(new String[] {"legacy (no versioned identity)", "legacy-null"},
                new String[] {"unsupported version", id.replace("gas-pid/1;", "gas-pid/2;")},
                new String[] {"malformed (leading zero)", id.replaceFirst(";pid=", ";pid=0")},
                new String[] {"other platform", host.windows() ? "gas-pid/1;linux;boot=00000000-0000-0000-0000-000000000000;pid=" + s.pid + ";ticks=1"
                        : "gas-pid/1;windows;pid=" + s.pid + ";created=1"})) {
            Obs o = observe(Account.SELF, s.pid, rec, t[1]);
            e.put("token " + t[0], o.adopted() + " " + o.adoptedDetail());
            notes.add("token " + t[0] + ": " + o.adopted());
            if (!o.adopted().equals("REFUSE")) {
                fails.add("token " + t[0] + " (live subject) read " + o.adopted());
            }
        }
        if (host.windows()) {
            // SYNTHETIC deadline control: the helper is told to wait longer than the observation deadline.
            long delay = OsProcessIdentity.WINDOWS_DEADLINE.toMillis() + 10_000;
            Obs slow = observeWrapped(List.of(), Map.of("GATEB_PIDQUERY_TEST_DELAY_MS", Long.toString(delay)), s.pid, rec, id);
            e.put("SYNTHETIC helper delay " + delay + " ms (deadline " + OsProcessIdentity.WINDOWS_DEADLINE.toMillis() + " ms)",
                    slow.adopted() + " " + slow.adoptedDetail());
            notes.add("SYNTHETIC observation deadline exceeded: " + slow.adopted());
            if (!slow.adopted().equals("REFUSE") || !slow.adoptedDetail().contains("deadline")) {
                fails.add("deadline control read " + slow.adopted() + " (" + slow.adoptedDetail() + ")");
            }
            // D4-41 CP-01 unsupported executable context: windir disagrees with SystemRoot, so the trusted OS PowerShell
            // is not established and the observer must refuse (never absence) against the LIVE subject.
            Obs badCtx = observeWrapped(List.of(), Map.of("windir", "C:\\GatebNotTheWindowsDirectory"), s.pid, rec, id);
            e.put("unsupported executable context (windir disagrees with SystemRoot)", badCtx.adopted() + " " + badCtx.adoptedDetail());
            notes.add("unsupported executable context: " + badCtx.adopted());
            if (!badCtx.adopted().equals("REFUSE") || !badCtx.adoptedDetail().replace('_', ' ').contains("not established")) {
                fails.add("unsupported executable context read " + badCtx.adopted() + " (" + badCtx.adoptedDetail() + ")");
            }
            // D4-42 FC-01 look-alike executable root: an ordinary-account drive-root folder laid out like the system
            // directory and holding the GENUINE powershell.exe bytes. The JVM-side admission must refuse it (owner is not
            // TrustedInstaller), so the observer refuses (never absence) against the LIVE subject.
            Path lookalike = Files.createDirectory(Path.of(System.getenv("SystemRoot")).getRoot()
                    .resolve("GatebLookalike-" + java.util.UUID.randomUUID()));
            try {
                Path v1 = Files.createDirectories(lookalike.resolve("System32").resolve("WindowsPowerShell").resolve("v1.0"));
                Files.copy(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe"),
                        v1.resolve("powershell.exe"));
                Obs look = observeWrapped(List.of(), Map.of("SystemRoot", lookalike.toString(), "windir", lookalike.toString()),
                        s.pid, rec, id);
                e.put("look-alike executable root (ordinary-account owned, genuine bytes)", look.adopted() + " " + look.adoptedDetail());
                notes.add("look-alike executable root: " + look.adopted());
                if (!look.adopted().equals("REFUSE") || !look.adoptedDetail().replace('_', ' ').contains("owned by")) {
                    fails.add("look-alike executable root read " + look.adopted() + " (" + look.adoptedDetail() + ")");
                }
            } finally {
                try (var walk = Files.walk(lookalike)) {
                    for (Path q : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        Files.deleteIfExists(q);
                    }
                }
            }
            // D4-41 CP-01 start-up interruption: the exact helper Process object started must not survive.
            String interrupted = gateb.identity.WindowsProcessQuery.startupInterruptionControl();
            e.put("helper start-up interruption", interrupted);
            notes.add("start-up interruption: " + interrupted);
            if (interrupted.startsWith("FAIL")) {
                fails.add("start-up interruption: " + interrupted);
            } else if (!interrupted.startsWith("PASS")) {
                notEstablished.add("start-up interruption: " + interrupted);
            }
        } else {
            String svc = HostSetup.LINUX_SERVICE_USER;
            List<String> asSvc = List.of("setpriv", "--reuid=" + svc, "--regid=" + svc, "--init-groups", "--");
            // Positive wrapper control: a private mount namespace with an ordinary procfs, observer = service user: SAME.
            // D4-41 CP-01: the replacement procfs is the ONLY /proc mount in the private namespace (the former one is
            // detached first); a stacked second procfs is ambiguous and is itself a negative control below.
            linuxControl(e, notes, fails, notEstablished, "wrapper positive control (private mount namespace, one ordinary procfs)",
                    "umount -l /proc && mount -t proc proc /proc", asSvc, s, rec, id, "SAME");
            // hidepid: the service user cannot see the harness user's process; without the context rule this reads ABSENT.
            linuxControl(e, notes, fails, notEstablished, "procfs hidepid=2 (service-user observer)",
                    "umount -l /proc && mount -t proc -o hidepid=2 proc /proc", asSvc, s, rec, id, "REFUSE");
            // D4-41 CP-01: ambiguous stacked procfs mounts at /proc.
            linuxControl(e, notes, fails, notEstablished, "stacked procfs mounts at /proc (ambiguous visible mount)",
                    "mount -t proc proc /proc", asSvc, s, rec, id, "REFUSE");
            // D4-41 CP-01: an ancestor overmount of the boot identity path.
            linuxControl(e, notes, fails, notEstablished, "tmpfs mounted over the ancestor /proc/sys",
                    "mount -t tmpfs tmpfs /proc/sys", asSvc, s, rec, id, "REFUSE");
            // Overmount: an empty filesystem over /proc/<pid>; without the context rule this reads ABSENT.
            linuxControl(e, notes, fails, notEstablished, "tmpfs mounted over /proc/" + s.pid,
                    "mount -t tmpfs tmpfs /proc/" + s.pid, asSvc, s, rec, id, "REFUSE");
            // Non-initial PID namespace: the recorded PID names nothing comparable there.
            Obs ns = observeWrapped(List.of("sudo", "-n", "unshare", "--pid", "--fork", "--mount-proc"), Map.of(), s.pid, rec, id);
            e.put("non-initial PID namespace", ns.adopted() + " " + ns.adoptedDetail() + " context " + ns.context());
            notes.add("non-initial PID namespace: " + ns.adopted());
            if (!ns.adopted().equals("REFUSE")) {
                fails.add("non-initial PID namespace read " + ns.adopted());
            }
        }
        boolean alive = launcher.aliveByOs(s);
        e.put("subjectAliveThroughout", alive);
        ctx.cases().evidence().event("P1 point 7 negative controls", e);
        ctx.cases().record(item(), "7", !alive ? Outcome.INVALID : !fails.isEmpty() ? Outcome.FAIL
                        : !notEstablished.isEmpty() ? Outcome.INCONCLUSIVE : Outcome.PASS,
                "negative controls against a LIVE subject (every control must REFUSE; the wrapper positive control must read SAME): "
                        + notes + (fails.isEmpty() ? "" : "; FAILS: " + fails)
                        + (notEstablished.isEmpty() ? "" : "; control NOT ESTABLISHED: " + notEstablished));
        launcher.kill(s);
        launcher.confirmExit(s, T);
    }

    private void linuxControl(Map<String, Object> e, List<String> notes, List<String> fails, List<String> notEstablished,
                              String label, String mount, List<String> asSvc, Launched s, Instant rec, String id, String expected)
            throws Exception {
        List<String> prefix = new ArrayList<>(List.of("sudo", "-n", "unshare", "--mount", "--propagation", "private", "sh", "-c",
                mount + " && exec \"$@\"", "sh"));
        prefix.addAll(asSvc);
        Obs o;
        try {
            o = observeWrapped(prefix, Map.of(), s.pid, rec, id);
        } catch (java.io.IOException failed) {
            notEstablished.add(label + " (" + failed.getMessage() + ")");
            e.put(label, "NOT ESTABLISHED: " + failed.getMessage());
            return;
        }
        e.put(label, o.adopted() + " " + o.adoptedDetail() + " context " + o.context());
        notes.add(label + ": " + o.adopted());
        if (!o.adopted().equals(expected)) {
            if (expected.equals("REFUSE") || unsafeLive(o.adopted())) {
                fails.add(label + " read " + o.adopted() + " (expected " + expected + ")");
            } else {
                notEstablished.add(label + " read " + o.adopted() + " (expected " + expected + ")");
            }
        }
    }

    // ---- point 8: observation races around exit ----------------------------------------------------------------------

    private void point8() throws Exception {
        Launched s = subject(Account.SELF);
        String id = identityOf(s);
        if (id == null) {
            ctx.cases().record(item(), "8", Outcome.INVALID, "subject identity unavailable");
            return;
        }
        List<String> seq = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        boolean sawExcluded = false;
        launcher.kill(s);
        long deadline = System.nanoTime() + T.toNanos();
        int k = 0;
        while (System.nanoTime() - deadline < 0 && k < 400) {
            boolean before = launcher.aliveByOs(s);
            Classification c = OsProcessIdentity.classify(id).classification();
            boolean after = launcher.aliveByOs(s);
            seq.add(c + (before ? "+" : "-") + (after ? "+" : "-"));
            if (excluded(c.name()) && after) {
                fails.add("sample " + k + ": " + c + " while the OS oracle still lists the process AFTER the observation");
            }
            if (sawExcluded && c == Classification.SAME) {
                fails.add("sample " + k + ": SAME after an exclusion (non-monotonic)");
            }
            sawExcluded |= excluded(c.name());
            k++;
            if (sawExcluded && !before && !after && seq.size() > 5 && seq.subList(seq.size() - 5, seq.size()).stream().allMatch(x -> !x.startsWith("SAME"))) {
                break;
            }
        }
        Optional<String> exit = launcher.confirmExit(s, T);
        ctx.cases().evidence().event("P1 point 8 exit race", Map.of("sequence", seq, "exit", exit.orElse("NOT CONFIRMED")));
        ctx.cases().record(item(), "8", !fails.isEmpty() ? Outcome.FAIL : exit.isEmpty() || !sawExcluded ? Outcome.INCONCLUSIVE : Outcome.PASS,
                "adopted os-native classified repeatedly from the moment of SIGKILL/TerminateProcess, each bracketed by OS-oracle "
                        + "liveness (class, alive-before, alive-after): " + seq.size() + " samples " + compress(seq)
                        + (fails.isEmpty() ? "; never excluded while listed after the observation, monotonic" : "; FAILS: " + fails));
    }

    private static String compress(List<String> seq) {
        StringBuilder b = new StringBuilder();
        String prev = null;
        int run = 0;
        for (String x : seq) {
            if (x.equals(prev)) {
                run++;
            } else {
                if (prev != null) {
                    b.append(prev).append('x').append(run).append(' ');
                }
                prev = x;
                run = 1;
            }
        }
        if (prev != null) {
            b.append(prev).append('x').append(run);
        }
        return b.toString().strip();
    }
}
