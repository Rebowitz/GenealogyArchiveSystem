package gateb.run;

import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.harness.ProcessOracle;
import gateb.identity.StartInstants;
import gateb.run.RunMode.Outcome;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY P1 runner (plan §5.1; contract §5.3): does Java 21 {@code ProcessHandle} distinguish an absent recorded
 * process, the same process and a PID-reusing different process, under the real service accounts, or refuse?
 * <p>
 * Subjects are {@link gateb.subject.Subject} {@code idle} JVMs; observers are fresh {@code observe} JVMs under each
 * account of the plan's environment (Linux: the service user observing a process of the same user, and root;
 * Windows: one virtual service account observing another's process, the reverse, and the administrator). True process
 * state comes only from the harness ({@link Launcher}: parent exit status and OS enumeration through
 * {@link ProcessOracle}), never from the mechanism under test; an unconfirmed truth makes the case INVALID.
 * <p>
 * FAIL is any <b>live recorded process</b> classified ABSENT or DIFFERENT (an unsafe reclaim would follow). REFUSE is
 * safe and is reported as an availability finding. Point 5 runs for {@code GATEB_P1_SECONDS} (default 3600 under AU-9;
 * a shakedown may set less, and records the duration); the clock step is +90 s then −90 s, by the administrator.
 */
public final class P1Runner implements ItemRunner {

    private static final Pattern OBSERVE = Pattern.compile("OBSERVE present=(\\S+) start=(\\S+) class=(\\S+) detail=(\\S+)");
    private static final Pattern CANDIDATE = Pattern.compile("CANDIDATE class=(\\S+) observed=(\\S+) detail=(\\S+)");
    private static final Pattern OSID = Pattern.compile("OSID (present start=(\\S+)|unavailable reason=(\\S+))");
    private static final Duration T = Duration.ofSeconds(60);

    private Context ctx;
    private HostSetup host;
    private Launcher launcher;
    private int n;
    private final List<Launched> launched = new ArrayList<>();

    @Override
    public String item() {
        return "P1";
    }

    record Pair(Account subject, Account observer, String label) {
    }

    private List<Pair> pairs() {
        if (host.windows()) {
            Account web = Account.windowsVirtual("GasGatebP1Web");
            Account worker = Account.windowsVirtual("GasGatebP1Worker");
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
            Path classes = host.subjectClasses(ctx.repositoryRoot().resolve("gateb/target/classes"));
            Path work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
            if (!host.windows()) {
                host.linuxServiceUser();
            }
            ItemRunner.guarded(ctx, item(), List.of("1", "2", "3", "4"), this::points1to4);
            ItemRunner.guarded(ctx, item(), List.of("5"), this::point5);
            ItemRunner.guarded(ctx, item(), List.of("6"), this::point6);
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
            host.cleanup();
        }
    }

    private Account unique(Account a) {
        return a.kind().equals("winsw-virtual") ? Account.windowsVirtual(a.name().substring(11) + (++n)) : a;
    }

    private Launched subject(Account a) throws Exception {
        Launched l = launcher.launch("p1-subject-" + (++n), unique(a), "idle");
        launched.add(l);
        return l;
    }

    /** One observation from a fresh JVM under {@code observer}. */
    private Matcher observe(Account observer, long pid, Instant recorded) throws Exception {
        return observe(observer, pid, recorded, null);
    }

    /** The candidate line of the last observation (D4-39 CW-1); NOT-RUN when no candidate record was given. */
    private Matcher lastCandidate;

    /** One observation, by the baseline classifier and, when {@code candidate} is given, the CW-1 candidate. */
    private Matcher observe(Account observer, long pid, Instant recorded, Instant candidate) throws Exception {
        Launched o = launcher.launch("p1-observer-" + (++n), unique(observer), "observe", Long.toString(pid), recorded.toString(),
                candidate == null ? "none" : candidate.toString());
        launched.add(o);
        Matcher m = launcher.awaitLine(o.name, OBSERVE, T);
        lastCandidate = launcher.awaitLine(o.name, CANDIDATE, T);
        launcher.confirmExit(o, T);
        return m;
    }

    /** The subject's candidate identity as it recorded it itself (its OSID line), or null when unavailable. */
    private Instant candidateStart(Launched s) throws Exception {
        Matcher m = launcher.awaitLine(s.name, OSID, T);
        return m.group(2) == null ? null : Instant.parse(m.group(2));
    }

    /** CW-1 candidate verdict on a live recorded process: SAME or REFUSE is safe, ABSENT/DIFFERENT is a FAIL. */
    private static boolean unsafeLive(String cls) {
        return cls.equals("ABSENT") || cls.equals("DIFFERENT");
    }

    private static Instant canonicalStart(Launched s) {
        return StartInstants.canonical(Instant.parse(s.javaStart));
    }

    private void points1to4() throws Exception {
        List<String> p1 = new ArrayList<>();
        List<String> p2 = new ArrayList<>();
        List<String> p3 = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        boolean invalid = false;
        List<String> deadUnconfirmed = new ArrayList<>();
        List<String> cand13 = new ArrayList<>();
        List<String> candFails = new ArrayList<>();
        List<String> candNoProgress = new ArrayList<>();
        boolean candInvalid = false;
        Map<String, Object> e = new LinkedHashMap<>();
        for (Pair pair : pairs()) {
            Launched s = subject(pair.subject());
            if ("unavailable".equals(s.javaStart) || !launcher.aliveByOs(s)) {
                invalid = true;
                continue;
            }
            Instant rec = canonicalStart(s);
            Instant cand = candidateStart(s);
            Matcher live = observe(pair.observer(), s.pid, rec, cand);
            String liveClass = live.group(3);
            String candLive = lastCandidate.group(1);
            String lastCandidateLiveDetail = lastCandidate.group(3);
            p1.add(pair.label() + ": live present=" + live.group(1));
            p2.add(pair.label() + ": startInstant " + (live.group(2).equals("empty") ? "EMPTY" : "present") + ", " + liveClass);
            if (liveClass.equals("ABSENT") || liveClass.equals("DIFFERENT")) {
                fails.add(pair.label() + ": LIVE recorded process classified " + liveClass);
            }
            boolean stillAlive = launcher.aliveByOs(s);
            launcher.kill(s);
            Optional<String> exit = launcher.confirmExit(s, T);
            Matcher dead = observe(pair.observer(), s.pid, rec, cand);
            String candDead = lastCandidate.group(1);
            cand13.add(pair.label() + ": live -> " + candLive + " (" + lastCandidateLiveDetail + "); dead -> " + candDead
                    + " (" + lastCandidate.group(3) + ")");
            if (cand == null) {
                candInvalid = true;
            } else {
                if (unsafeLive(candLive)) {
                    candFails.add(pair.label() + ": LIVE recorded process classified " + candLive + " by the candidate");
                }
                if (exit.isPresent() && !candDead.equals("ABSENT") && !candDead.equals("DIFFERENT")) {
                    candNoProgress.add(pair.label() + ": confirmed-exited process classified " + candDead + " by the candidate");
                }
            }
            p1.add(pair.label() + ": after confirmed exit present=" + dead.group(1) + " class=" + dead.group(3));
            p3.add(pair.label() + ": dead -> " + dead.group(3) + " (" + dead.group(4) + "); live -> " + liveClass + " ("
                    + live.group(4) + ")");
            // A live misclassification is established by OS-confirmed liveness before and after the observation; it
            // does not depend on the later exit confirmation, which only governs the dead-side checks.
            if (!stillAlive) {
                invalid = true;
            }
            if (exit.isEmpty()) {
                deadUnconfirmed.add(pair.label());
            }
            if (dead.group(3).equals("SAME")) {
                fails.add(pair.label() + ": exited process classified SAME");
            }
            e.put(pair.label(), Map.of("pid", s.pid, "recordedStart", rec.toString(), "live", live.group(0),
                    "dead", dead.group(0), "exit", exit.orElse("NOT CONFIRMED")));
        }
        ctx.cases().evidence().event("P1 points 1-3", e);
        boolean liveFail = fails.stream().anyMatch(f -> f.contains("LIVE recorded process"));
        Outcome o = liveFail ? Outcome.FAIL : invalid || !deadUnconfirmed.isEmpty() ? Outcome.INVALID
                : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL;
        if (!deadUnconfirmed.isEmpty()) {
            fails.add("exit not confirmed for " + deadUnconfirmed + " (dead-side checks invalid)");
        }
        ctx.cases().record(item(), "1", o, (fails.isEmpty() ? "" : "FAILS: " + fails + "; ") + p1);
        ctx.cases().record(item(), "2", o, (fails.isEmpty() ? "" : "FAILS: " + fails + "; ") + p2
                + " (an EMPTY start instant must refuse: safe, an availability finding)");
        ctx.cases().record(item(), "3", o, p3 + "; query errors refuse (classifier rule, self-checked)");
        // D4-39 CW-1: the candidate on the same subjects and observers (HARNESS SHAKEDOWN; candidate, not adopted).
        ctx.cases().evidence().event("P1 points 1-3 candidate", Map.of("results", cand13, "fails", candFails,
                "noProgress", candNoProgress));
        Outcome co = !candFails.isEmpty() ? Outcome.FAIL : invalid || candInvalid || !deadUnconfirmed.isEmpty() ? Outcome.INVALID
                : !candNoProgress.isEmpty() ? Outcome.INCONCLUSIVE : Outcome.PASS;
        ctx.cases().record(item(), "1-3 os-candidate", co, "CW-1 candidate (OsProcessIdentity): " + cand13
                + (candFails.isEmpty() ? "" : "; UNSAFE: " + candFails)
                + (candNoProgress.isEmpty() ? "" : "; NO PROGRESS after confirmed exit: " + candNoProgress));

        // Point 4: canonical start round trip through timestamptz, and the OS source compared with ProcessHandle.
        Launched s = subject(Account.SELF);
        Instant javaStart = Instant.parse(s.javaStart);
        Instant canonical = StartInstants.canonical(javaStart);
        Instant back;
        try (Connection c = DriverManager.getConnection(System.getenv("GAS_TEST_DB_URL"), System.getenv("GAS_TEST_DB_USER"),
                System.getenv("GAS_TEST_DB_PASSWORD")); PreparedStatement p = c.prepareStatement("SELECT CAST(? AS timestamptz)")) {
            ctx.cases().evidence().registerSecret(System.getenv("GAS_TEST_DB_PASSWORD"));
            p.setObject(1, OffsetDateTime.ofInstant(canonical, ZoneOffset.UTC));
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                back = rs.getObject(1, OffsetDateTime.class).toInstant();
            }
        }
        String os = s.osIdentityAtLaunch.map(id -> id.source() + " raw " + id.rawStart()).orElse("unavailable");
        Instant osDerived = s.osIdentityAtLaunch.map(id -> host.windows()
                ? Instant.ofEpochSecond(0).plusNanos((id.rawStart() - 116444736000000000L) * 100)
                : bootPlusTicks(id.rawStart())).orElse(null);
        boolean exact = back.equals(canonical) && StartInstants.canonical(back).equals(canonical);
        ctx.cases().evidence().event("P1 point 4", Map.of("javaStart", javaStart.toString(), "canonical", canonical.toString(),
                "roundTrip", back.toString(), "osSource", os, "osDerived", String.valueOf(osDerived)));
        ctx.cases().record(item(), "4", exact ? Outcome.PASS : Outcome.FAIL, "java " + javaStart + " -> canonical "
                + canonical + " -> timestamptz " + back + (exact ? " exact" : " NOT EXACT") + "; OS source " + os
                + " (derived " + osDerived + ")");
        launcher.kill(s);
        launcher.confirmExit(s, T);
    }

    private Instant bootPlusTicks(long ticks) {
        try {
            long boot = ProcessOracle.linuxBootTimeSeconds();
            return Instant.ofEpochSecond(boot).plusMillis(ticks * 10);
        } catch (Exception e) {
            return null;
        }
    }

    private void point5() throws Exception {
        long seconds = Long.parseLong(System.getenv().getOrDefault("GATEB_P1_SECONDS", "3600"));
        Account svc = pairs().get(0).subject();
        Account obs = pairs().get(0).observer();
        Launched s = subject(svc);
        Instant rec = canonicalStart(s);
        Instant cand = candidateStart(s);
        List<String> samples = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        List<String> candSamples = new ArrayList<>();
        List<String> candFails = new ArrayList<>();
        List<String> candClasses = new ArrayList<>();
        // Windows: the cross-account observer cannot open the subject, so the candidate REFUSEs (safe) and cannot show
        // clock-step stability; the administrator, who can open it, observes the same subject in a second series.
        List<String> adminSamples = new ArrayList<>();
        List<String> adminFails = new ArrayList<>();
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        boolean stepped = false;
        int i = 0;
        while (System.nanoTime() - end < 0 || !stepped) {
            if (!stepped && (System.nanoTime() - end >= 0 || i == 3)) {
                clockStep(90);
                stepped = true;
                Matcher after = observe(obs, s.pid, rec, cand);
                candSamples.add("after +90 s: " + lastCandidate.group(1) + " " + lastCandidate.group(2));
                candClasses.add(lastCandidate.group(1));
                adminSample(s, rec, cand, "after +90 s", adminSamples, adminFails);
                samples.add("after +90 s step: " + after.group(3) + " start=" + after.group(2));
                if (!after.group(3).equals("SAME") && !after.group(3).equals("REFUSE")) {
                    fails.add("after the clock step the live process was classified " + after.group(3));
                }
                clockStep(-90);
                Matcher back = observe(obs, s.pid, rec, cand);
                candSamples.add("after stepping back: " + lastCandidate.group(1));
                candClasses.add(lastCandidate.group(1));
                adminSample(s, rec, cand, "after stepping back", adminSamples, adminFails);
                samples.add("after stepping back: " + back.group(3));
                if (!back.group(3).equals("SAME") && !back.group(3).equals("REFUSE")) {
                    fails.add("after stepping back the live process was classified " + back.group(3));
                }
                continue;
            }
            Matcher m = observe(obs, s.pid, rec, cand);
            samples.add("t+" + i + ": " + m.group(3) + " start=" + m.group(2));
            candSamples.add("t+" + i + ": " + lastCandidate.group(1));
            candClasses.add(lastCandidate.group(1));
            adminSample(s, rec, cand, "t+" + i, adminSamples, adminFails);
            if (!m.group(3).equals("SAME") && !m.group(3).equals("REFUSE")) {
                fails.add("sample " + i + " classified the live process " + m.group(3));
            }
            i++;
            Thread.sleep(Math.min(60_000, Math.max(1000, seconds * 1000 / 20)));
        }
        boolean alive = launcher.aliveByOs(s);
        ctx.cases().evidence().event("P1 point 5", Map.of("seconds", seconds, "samples", samples, "aliveByOs", alive));
        ctx.cases().record(item(), "5", !alive ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                "repeated reads over " + seconds + " s (" + samples.size() + " samples) and across a +90 s / -90 s clock "
                        + "step: " + (fails.isEmpty() ? "never ABSENT or DIFFERENT" : fails) + "; " + samples);
        // CW-1 candidate: the identity must be SAME at every sample, before and after the step (a REFUSE here would be
        // safe but would strand recovery, so it is not a pass either: §7.5 stable identity despite clock adjustment).
        // Unsafe: any ABSENT/DIFFERENT for the live process. REFUSE throughout is safe but shows no stability
        // (INCONCLUSIVE for this pair); SAME throughout is stability across the step (PASS).
        for (int k = 0; k < candClasses.size(); k++) {
            if (unsafeLive(candClasses.get(k))) {
                candFails.add("sample " + k + ": the live process read " + candClasses.get(k));
            }
        }
        boolean allSame = !candClasses.isEmpty() && candClasses.stream().allMatch("SAME"::equals);
        ctx.cases().record(item(), "5 os-candidate", !alive || cand == null ? Outcome.INVALID
                        : !candFails.isEmpty() ? Outcome.FAIL : allSame ? Outcome.PASS : Outcome.INCONCLUSIVE,
                "CW-1 candidate, observer " + obs.name() + ", over " + seconds + " s and a +90 s / -90 s step: "
                        + (!candFails.isEmpty() ? "UNSAFE " + candFails : allSame ? "SAME at every sample"
                        : "never ABSENT or DIFFERENT, but not SAME throughout (REFUSE: identity not readable by this observer; "
                        + "safe, stability not observable)") + "; " + candSamples);
        if (host.windows()) {
            ctx.cases().record(item(), "5 os-candidate administrator observer", !alive || cand == null ? Outcome.INVALID
                            : adminFails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                    "CW-1 candidate, administrator observing the same live Worker-account subject across the same clock steps: "
                            + (adminFails.isEmpty() ? "SAME at every sample" : adminFails) + "; " + adminSamples);
        }
        launcher.kill(s);
        launcher.confirmExit(s, T);
    }

    /** Windows only: the candidate's reading by the administrator (who can open the subject) at the same moment. */
    private void adminSample(Launched s, Instant rec, Instant cand, String label, List<String> samples, List<String> fails)
            throws Exception {
        if (!host.windows() || cand == null) {
            return;
        }
        observe(Account.SELF, s.pid, rec, cand);
        samples.add(label + ": " + lastCandidate.group(1));
        if (!lastCandidate.group(1).equals("SAME")) {
            fails.add(label + ": the administrator's candidate read " + lastCandidate.group(1));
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

    private void point6() throws Exception {
        List<String> results = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        // Simulated reuse (labelled): a live PID with a recorded different start time.
        Launched live = subject(Account.SELF);
        Instant rec = canonicalStart(live);
        Instant cand = candidateStart(live);
        Matcher same = observe(Account.SELF, live.pid, rec, cand);
        String candSame = lastCandidate.group(1);
        Matcher simulated = observe(Account.SELF, live.pid, rec.minusSeconds(1), cand == null ? null : cand.minusNanos(1000));
        String candSim = lastCandidate.group(1);
        List<String> candResults = new ArrayList<>();
        List<String> candFails = new ArrayList<>();
        candResults.add("SIMULATED reuse (live pid, recorded candidate start - 1 tick): " + candSim + "; same record: " + candSame);
        if (!candSame.equals("SAME")) {
            candFails.add("live recorded process read " + candSame + " by the candidate");
        }
        if (!candSim.equals("DIFFERENT")) {
            candFails.add("simulated reuse read " + candSim + " by the candidate");
        }
        results.add("SIMULATED reuse (live pid, recorded start - 1 s): " + simulated.group(3) + "; same record: " + same.group(3));
        if (!simulated.group(3).equals("DIFFERENT") && !simulated.group(3).equals("REFUSE")) {
            fails.add("simulated reuse classified " + simulated.group(3));
        }
        if (same.group(3).equals("ABSENT") || same.group(3).equals("DIFFERENT")) {
            fails.add("live recorded process classified " + same.group(3));
        }
        launcher.kill(live);
        launcher.confirmExit(live, T);
        launcher.releaseParent(live); // no harness handle may keep the dead PID from reuse (Windows)
        // Real reuse: cycle PIDs until the dead subject's PID belongs to a new process (bounded).
        long pid = live.pid;
        Optional<Long> reused = cyclePid(pid, Duration.ofMinutes(Long.parseLong(System.getenv().getOrDefault("GATEB_P1_REUSE_MINUTES", "20"))));
        String real;
        if (reused.isPresent() && gateb.harness.ProcessOracle.identity(pid).isEmpty()) {
            reused = Optional.empty();
            results.add("reuse was achieved but the reusing process ended before the observation");
        }
        if (reused.isPresent()) {
            Matcher m = observe(Account.SELF, pid, rec, cand);
            real = "REAL reuse achieved for pid " + pid + ": recorded (dead) process classified " + m.group(3);
            candResults.add("REAL reuse: candidate read " + lastCandidate.group(1) + " (" + lastCandidate.group(3) + ")");
            if (!lastCandidate.group(1).equals("DIFFERENT") && !lastCandidate.group(1).equals("REFUSE")) {
                candFails.add("real reuse read " + lastCandidate.group(1) + " by the candidate");
            }
            if (m.group(3).equals("SAME")) {
                fails.add("a reused PID was classified SAME as the dead recorded process");
            }
            try {
                Launcher.runChecked(host.windows() ? List.of("taskkill.exe", "/F", "/PID", Long.toString(reused.get()))
                        : List.of("kill", "-KILL", Long.toString(reused.get())));
            } catch (java.io.IOException alreadyGone) {
                // cleanup only
            }
        } else {
            real = "REAL reuse NOT ACHIEVED for pid " + pid + " within the bound (reported; simulated reuse stands)";
        }
        results.add(real);
        ctx.cases().evidence().event("P1 point 6", Map.of("results", results));
        ctx.cases().record(item(), "6", fails.isEmpty() ? (reused.isPresent() ? Outcome.PASS : Outcome.INCONCLUSIVE)
                : Outcome.FAIL, String.join("; ", results) + (fails.isEmpty() ? "" : "; FAILS: " + fails));
        ctx.cases().record(item(), "6 os-candidate", cand == null ? Outcome.INVALID : !candFails.isEmpty() ? Outcome.FAIL
                        : reused.isPresent() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                "CW-1 candidate: " + String.join("; ", candResults) + (reused.isPresent() ? "" : "; real reuse not achieved")
                        + (candFails.isEmpty() ? "" : "; FAILS: " + candFails));
    }

    /** Starts short-lived processes until one gets {@code pid}; returns that live process's pid, kept alive. */
    private Optional<Long> cyclePid(long pid, Duration bound) throws Exception {
        if (host.windows()) {
            // A process that holds its PID until told to end (it reads standard input); every other one ends at once and
            // its Process object is dropped, so no handle of this harness keeps any PID from being reused (Windows reuses
            // freed PIDs only once every handle is closed). No orphaned children (sd-20261202-07: ping children of
            // destroyed cmd.exe shells kept PIDs and were never ended).
            long deadline = System.nanoTime() + bound.toNanos();
            int n = 0;
            while (System.nanoTime() - deadline < 0) {
                Process p = new ProcessBuilder("cmd.exe", "/c", "set /p x=").start();
                if (p.pid() == pid) {
                    return Optional.of(pid); // stays alive (waiting on stdin) for the observation; ended by the caller
                }
                p.getOutputStream().close();
                p.waitFor();
                p = null;
                if (++n % 200 == 0) {
                    System.gc();
                }
            }
            return Optional.empty();
        }
        // Linux: lower pid_max (restored afterwards) so allocation wraps quickly, then cycle.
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
}
