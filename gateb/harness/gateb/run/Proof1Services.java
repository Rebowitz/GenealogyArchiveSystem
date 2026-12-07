package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.fence.FileIdentity;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.harness.ProcessOracle;
import gateb.maint.MaintenanceTool;
import gateb.maint.ServiceFreeze;
import gateb.run.RunMode.Outcome;

import java.io.IOException;
import java.io.InputStream;
import java.net.CookieManager;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY Proof 1 cases with real producers, services and legacy builds (plan §5.6; contract §6.4, §7.7, §12 Proof 1
 * (a), (b), (g), (k)), driven through the maintenance-tool prototype as the administrative role, on disposable cells:
 * <ul>
 *   <li><b>(b)</b> a compatible producer (application subject) holding the shared installation fence and an open interval:
 *       M-4 must refuse while it lives and acquire after its confirmed exit.</li>
 *   <li><b>(g)</b> a real service (systemd unit with {@code Restart=on-failure}; WinSW service with SCM restart actions)
 *       running a compatible producer. Negative control: its restart policy left enabled (the freeze list misses it while
 *       M-4 verifies it); the producer is killed and the manager restarts it; entry must refuse. Supported path: M-2
 *       freezes it, entry completes, X-3 (d) restores exactly the recorded configuration (GAS-GB-PREP-007 6, executed on
 *       a real service), and the service starts again (the X-4 analogue).</li>
 *   <li><b>(k)</b> the AU-6 legacy builds against an Architecture C database: old configuration with the retired
 *       (rotated) credential, and the new supported configuration given to old binaries, each command observed;
 *       zero database mutation (digests of every table) and zero protected filesystem effect (volume, staging, cache
 *       digests).</li>
 *   <li><b>(a)</b> a legacy installation (phase4-legacy build, database at V0025, no control migration): legacy web and
 *       worker as real services with restart policies, an upload in flight to the web, and an ad-hoc legacy worker
 *       launched from the command line. Entry must refuse while the ad-hoc process lives; after it is gone, entry
 *       completes; no legacy write while OFFLINE.</li>
 * </ul>
 * Disclosed: the tool runs in the harness JVM (administrative rights by {@code sudo} on Linux, the runner's
 * Administrators membership on Windows); the fence object for (b) and (g) lives in a per-run work directory readable by
 * the service accounts (the protected-directory property is P2's subject); on Windows the legacy services of (a) run
 * under the WinSW default account (LocalSystem), so the scratch directories they write need no ACL changes.
 */
final class Proof1Services {

    private static final Duration T = Duration.ofSeconds(120);
    private final ItemRunner.Context ctx;
    private final String item;

    Proof1Services(ItemRunner.Context ctx, String item) {
        this.ctx = ctx;
        this.item = item;
    }

    void run() throws Exception {
        ItemRunner.guarded(ctx, item, List.of("(b)"), this::caseB);
        ItemRunner.guarded(ctx, item, List.of("(g)"), this::caseG);
        ItemRunner.guarded(ctx, item, List.of("(k)"), this::caseK);
        ItemRunner.guarded(ctx, item, List.of("(a)"), this::caseA);
    }

    // ---- common ------------------------------------------------------------------------------------------------------

    private MaintenanceTool tool(ScratchWorld w, Path dir, UUID archive, Path fence, List<String> services, List<String> verify,
                                 List<String> legacy, List<String> log) throws SQLException {
        Connection admin = w.connect(w.admin(), w.database(), "maintenance-tool");
        return new MaintenanceTool(admin, w.dataSource(w.admin()), new MaintenanceTool.Config(w.seed().installationId(),
                w.seed().hostId(), archive, w.runtime().name(), fence, FileIdentity.anchorFor(fence), ctx.repositoryRoot(),
                "gateb-proof1-operator", services, verify, legacy), ServiceFreeze.forThisHost(dir.resolve("tool-state")), log::add);
    }

    private static UUID archiveOf(ScratchWorld w) throws SQLException {
        try (Connection c = w.connect(w.admin(), w.database(), "harness-reads-archive"); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT archive_id FROM gas.archive_instance")) {
            return rs.next() ? rs.getObject(1, UUID.class) : null;
        }
    }

    private static Map<String, String> appEnv(ScratchWorld w, ScratchApp app, Path fence) {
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
        if (fence != null) {
            env.put("GATEB_FENCE", fence.toString());
            env.put("GATEB_FENCE_ANCHOR", FileIdentity.anchorFor(fence).toString());
        }
        return env;
    }

    private static Path fenceIn(Path dir) throws IOException {
        Path f = dir.resolve("installation-" + UUID.randomUUID().toString().substring(0, 6) + ".fence");
        FileIdentity.provision(f);
        return f;
    }

    private static String tryEntry(MaintenanceTool t) {
        try {
            t.m1Bind();
            t.m2Freeze();
            t.m3CloseAdmission();
            t.m4ExcludeProducers();
            t.m5Drain(t.dataSourceBackends(), 10_000);
            return "ENTERED";
        } catch (MaintenanceTool.Refused r) {
            return r.getMessage();
        } catch (Exception e) {
            return "ERROR " + Dispatcher.describe(e);
        }
    }

    private static void reopenAfterRefusal(MaintenanceTool t) {
        try {
            t.x3c();
        } catch (Exception ignored) {
            // nothing closed
        }
        try {
            t.x3d();
        } catch (Exception ignored) {
            // nothing frozen
        }
        try {
            t.close();
        } catch (IOException ignored) {
            // no fence
        }
    }

    // ---- services (systemd unit or WinSW) ----------------------------------------------------------------------------

    /** A real service on this cell. */
    private static final class Service {
        final String name;
        final boolean windows;
        final Launcher launcher;

        private Service(String name, boolean windows, Launcher launcher) {
            this.name = name;
            this.windows = windows;
            this.launcher = launcher;
        }

        static Service install(String base, List<String> cmd, String linuxUser, boolean restart, boolean virtualAccount, Launcher l,
                               Path work) throws IOException {
            return install(base, cmd, linuxUser, restart, virtualAccount, l, work, "/etc/systemd/system");
        }

        /** {@code unitDir}: /etc/systemd/system (the accepted installer's layout) or a vendor unit directory. */
        static Service install(String base, List<String> cmd, String linuxUser, boolean restart, boolean virtualAccount, Launcher l,
                               Path work, String unitDir) throws IOException {
            String sfx = UUID.randomUUID().toString().substring(0, 6);
            if (ProcessOracle.windows()) {
                String id = base + sfx;
                l.installService(id, cmd, restart, virtualAccount);
                return new Service(id, true, l);
            }
            String unit = base.toLowerCase(java.util.Locale.ROOT) + "-" + sfx + ".service";
            StringBuilder exec = new StringBuilder();
            for (String c : cmd) {
                exec.append(c.contains(" ") ? "\"" + c + "\"" : c).append(' ');
            }
            String text = "[Unit]\nDescription=TEST-ONLY Gate B service (disposable host)\n[Service]\nUser=" + linuxUser
                    + "\nExecStart=" + exec.toString().strip() + "\n" + (restart ? "Restart=on-failure\nRestartSec=1\n" : "")
                    + "[Install]\nWantedBy=multi-user.target\n";
            Path src = work.resolve(unit);
            Files.writeString(src, text, StandardCharsets.UTF_8);
            Launcher.runChecked(List.of("sudo", "-n", "install", "-D", "-m", "0644", src.toString(), unitDir + "/" + unit));
            Launcher.runChecked(List.of("sudo", "-n", "systemctl", "daemon-reload"));
            Launcher.runChecked(List.of("sudo", "-n", "systemctl", "enable", "--now", unit));
            return new Service(unit, false, l);
        }

        long pid() throws IOException {
            if (windows) {
                return Launcher.servicePid(name);
            }
            String v = Launcher.runChecked(List.of("systemctl", "show", "-p", "MainPID", "--value", name)).strip();
            return v.isEmpty() ? 0 : Long.parseLong(v);
        }

        void kill(long pid) throws IOException {
            if (windows) {
                Launcher.runChecked(List.of("taskkill", "/F", "/PID", Long.toString(pid)));
            } else {
                Launcher.runChecked(List.of("sudo", "-n", "kill", "-9", Long.toString(pid)));
            }
        }

        void start() throws IOException {
            Launcher.runChecked(windows ? List.of("sc.exe", "start", name) : List.of("sudo", "-n", "systemctl", "start", name));
        }

        void remove() {
            if (windows) {
                launcher.removeService(name);
                return;
            }
            for (List<String> c : List.of(List.of("sudo", "-n", "systemctl", "unmask", name),
                    List.of("sudo", "-n", "systemctl", "disable", "--now", name), List.of("sudo", "-n", "rm", "-f", "/etc/systemd/system/" + name),
                    List.of("sudo", "-n", "rm", "-f", "/usr/local/lib/systemd/system/" + name),
                    List.of("sudo", "-n", "systemctl", "daemon-reload"))) {
                try {
                    Launcher.runChecked(c);
                } catch (IOException ignored) {
                    // cleanup
                }
            }
        }

        /** A new main process different from {@code oldPid} within the bound (the manager restarted it). */
        long awaitRestart(long oldPid, int seconds) throws Exception {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (System.nanoTime() - deadline < 0) {
                long p = pid();
                if (p != 0 && p != oldPid) {
                    return p;
                }
                Thread.sleep(200);
            }
            return 0;
        }
    }

    // ---- (b) ---------------------------------------------------------------------------------------------------------

    private void caseB() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> log = new ArrayList<>();
        Path dir = Files.createTempDirectory("gateb-p1b").toRealPath();
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence()); ScratchApp app = ScratchApp.create(w, dir, 2)) {
            Path work = Files.createDirectories(dir.resolve("work"));
            Path fence = fenceIn(dir);
            Launcher l = new Launcher(work, null, null);
            Launched producer = l.launchApp("P1b", appEnv(w, app, fence));
            boolean fenceHeld = l.lines(producer.name).stream().anyMatch(x -> x.contains("FENCE HELD"));
            var op = app.receive("p1b", gateb.subject.AppSubject.manufactured("p1b", 4096));
            String interval = l.appCommand(producer, "reclaim-hold " + op.operationId(), T);
            app.ds.close();
            UUID archive = archiveOf(w);
            MaintenanceTool t = tool(w, dir, archive, fence, List.of(), List.of(), List.of(), log);
            String whileAlive = tryEntry(t);
            reopenAfterRefusal(t);
            l.kill(producer);
            var exit = l.confirmExit(producer, T);
            MaintenanceTool t2 = tool(w, dir, archive, fence, List.of(), List.of(), List.of(), log);
            String afterExit = tryEntry(t2);
            if ("ENTERED".equals(afterExit)) {
                UUID a = t2.m6Offline();
                byte[] d = t2.x1Validate(dir.resolve("x1.txt"), w.seed());
                t2.x2Ready(a, d);
                t2.x3c();
                t2.x3d();
            }
            t2.close();
            e.put("producerFenceHeld", fenceHeld);
            e.put("producerInterval", interval);
            e.put("entryWhileProducerLives", whileAlive);
            e.put("producerExit", exit.orElse("NOT CONFIRMED"));
            e.put("entryAfterExit", afterExit);
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (b)", e);
            boolean refusedAtM4 = whileAlive.startsWith("M-4 refused");
            Outcome o = !fenceHeld || !interval.startsWith("HELD") || exit.isEmpty() ? Outcome.INVALID
                    : refusedAtM4 && "ENTERED".equals(afterExit) ? Outcome.PASS : Outcome.FAIL;
            ctx.cases().record(item, "(b)", o, "compatible producer holding the shared fence and an open interval (" + interval
                    + "): entry " + whileAlive + "; after its confirmed exit: " + afterExit);
        }
    }

    // ---- (g) ---------------------------------------------------------------------------------------------------------

    private void caseG() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> log = new ArrayList<>();
        HostSetup host = new HostSetup();
        Path dir = Files.createTempDirectory("gateb-p1g").toRealPath();
        Service svc = null;
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence()); ScratchApp app = ScratchApp.create(w, dir, 2)) {
            String cp = host.appClasspath();
            Path work = host.workDirectory();
            Path fence = fenceIn(work);
            String winsw = System.getenv("GATEB_WINSW");
            Launcher l = new Launcher(work, null, winsw == null ? null : Path.of(winsw));
            Path envFile = work.resolve("P1g.env");
            Properties props = new Properties();
            props.putAll(appEnv(w, app, fence));
            try (var out = Files.newOutputStream(envFile)) {
                props.store(out, "TEST-ONLY Gate B service environment (scratch credentials)");
            }
            String java = Path.of(System.getProperty("java.home"), "bin", ProcessOracle.windows() ? "java.exe" : "java").toString();
            List<String> cmd = List.of(java, "-cp", cp, "gateb.subject.AppSubject", work.toString(), "P1g", envFile.toString());
            if (!ProcessOracle.windows()) {
                host.linuxServiceUser();
                Launcher.runChecked(List.of("sudo", "-n", "chown", HostSetup.LINUX_SERVICE_USER, envFile.toString()));
                Launcher.runChecked(List.of("sudo", "-n", "chmod", "0600", envFile.toString()));
                // The service account reads the scratch volume tree (the producer only holds the fence and an interval).
                Launcher.runChecked(List.of("chmod", "-R", "a+rwX", dir.toString()));
            }
            svc = Service.install("gateb-p1g", cmd, HostSetup.LINUX_SERVICE_USER, true, true, l, work);
            l.awaitLine("P1g", Pattern.compile("FENCE HELD"), T);
            long pid1 = lastReadyPid(l, "P1g"); // the producer process itself (on Windows not the WinSW wrapper)
            app.ds.close();
            UUID archive = archiveOf(w);
            // Negative control: the restart policy left in place (the freeze list misses the service; M-4 verifies it).
            svc.kill(pid1);
            MaintenanceTool t = tool(w, dir, archive, fence, List.of(), List.of(svc.name), List.of(), log);
            String negative = tryEntry(t);
            long restartedPid = awaitNewReady(l, "P1g", pid1, 60);
            reopenAfterRefusal(t);
            e.put("negativeControl", Map.of("killedPid", pid1, "entry", negative, "restartedPid", restartedPid));
            // Supported path: frozen at M-2, entry completes, exact restoration at X-3 (d), restart (X-4 analogue).
            Map<String, Object> first = supported(w, dir, archive, fence, svc, "P1g", log, l);
            e.put("supported (" + (ProcessOracle.windows() ? "WinSW" : "accepted layout /etc/systemd/system") + ")", first);
            Map<String, Object> second = null;
            if (!ProcessOracle.windows() && String.valueOf(first.get("entry")).contains("mask")) {
                // GAS-GB-PREP-011: the accepted unit location cannot be masked. The restoration is still exercised on a real
                // service installed in a vendor unit directory, which systemd can mask.
                svc.remove();
                List<String> cmd2 = List.of(java, "-cp", cp, "gateb.subject.AppSubject", work.toString(), "P1g2", envFile.toString());
                svc = Service.install("gateb-p1g", cmd2, HostSetup.LINUX_SERVICE_USER, true, true, l, work, "/usr/local/lib/systemd/system");
                l.awaitLine("P1g2", Pattern.compile("FENCE HELD"), T);
                second = supported(w, dir, archive, fence, svc, "P1g2", log, l);
                e.put("supported (vendor layout /usr/local/lib/systemd/system)", second);
            }
            Map<String, Object> third = null;
            if (!ProcessOracle.windows()) {
                // D4-39 CW-3 candidate: the ACCEPTED layout (/etc/systemd/system) with the drop-in exclusion instead of mask.
                svc.remove();
                List<String> cmd3 = List.of(java, "-cp", cp, "gateb.subject.AppSubject", work.toString(), "P1g3", envFile.toString());
                svc = Service.install("gateb-p1g", cmd3, HostSetup.LINUX_SERVICE_USER, true, true, l, work, "/etc/systemd/system");
                l.awaitLine("P1g3", Pattern.compile("FENCE HELD"), T);
                ServiceFreeze.linuxExclusion(ServiceFreeze.LinuxExclusion.DROPIN);
                try {
                    third = supported(w, dir, archive, fence, svc, "P1g3", log, l);
                } finally {
                    ServiceFreeze.linuxExclusion(ServiceFreeze.LinuxExclusion.MASK);
                }
                e.put("CW-3 candidate: accepted layout /etc/systemd/system with the drop-in exclusion", third);
            }
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (g)", e);
            if (second != null) {
                ctx.cases().record(item, "(g) CW-3 vendor-layout candidate", Boolean.TRUE.equals(second.get("ok")) ? Outcome.PASS
                        : Outcome.FAIL, "DIAGNOSTIC CANDIDATE, not the accepted layout (GB-IR-03): units in /usr/local/lib/systemd/system, "
                        + "native disable+mask: " + second);
            }
            if (third != null) {
                ctx.cases().record(item, "(g) CW-3 drop-in candidate", Boolean.TRUE.equals(third.get("ok")) ? Outcome.PASS : Outcome.FAIL,
                        "CANDIDATE on the accepted layout /etc/systemd/system: exclusion drop-in (ConditionPathExists never met, "
                        + "RefuseManualStart) + disable --now instead of mask (a departure from disable-and-mask: owner decision): " + third);
            }
            boolean negOk = negative.startsWith("M-4 refused") && negative.contains("able to run or restart");
            Map<String, Object> decisive = second != null ? second : first;
            boolean posOk = Boolean.TRUE.equals(decisive.get("ok"));
            boolean maskFinding = second != null;
            ctx.cases().record(item, "(g)", negOk && posOk && !maskFinding ? Outcome.PASS : Outcome.FAIL, "service with a restart policy: "
                    + "NEGATIVE CONTROL (restart policy left enabled; producer killed, manager restarted it as pid " + restartedPid
                    + "): entry " + negative + "; SUPPORTED PATH " + first + (second == null ? "" : "; with the accepted unit layout M-2 "
                    + "could not mask the unit (GAS-GB-PREP-011); SUPPORTED PATH, vendor unit layout: " + second));
        } finally {
            if (svc != null) {
                svc.remove();
            }
            host.cleanup();
        }
    }

    /**
     * The supported path on one real service: M-2 freezes it, entry completes, X-1/X-2, X-3 (d) restores exactly the recorded
     * configuration, and the service starts again (X-4 analogue). If M-4 refuses because the producer still holds the fence
     * after its service reported stopped, the tool waits (bounded) for the producer process to end and enters again; both
     * attempts are recorded.
     */
    private Map<String, Object> supported(ScratchWorld w, Path dir, UUID archive, Path fence, Service svc, String subject,
                                          List<String> log, Launcher l) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        String before = String.join(" ", ServiceFreeze.forThisHost(dir.resolve("observer")).states(List.of(svc.name)));
        MaintenanceTool t = tool(w, dir, archive, fence, List.of(svc.name), List.of(), List.of(), log);
        String entered = tryEntry(t);
        m.put("configurationBefore", before);
        m.put("entry", entered);
        if (entered.contains("holds the fence")) {
            t.close();
            long producer = lastReadyPid(l, subject);
            boolean gone = false;
            for (int i = 0; i < 120 && !gone; i++) {
                gone = producer == 0 || gateb.harness.ProcessOracle.identity(producer).isEmpty();
                Thread.sleep(500);
            }
            m.put("producerProcessAfterServiceStopped", "pid " + producer + " ended " + gone);
            t = tool(w, dir, archive, fence, List.of(svc.name), List.of(), List.of(), log);
            entered = tryEntry(t);
            m.put("entryAfterProducerEnded", entered);
        }
        String restored = "not reached";
        String after = "";
        long pid = 0;
        if ("ENTERED".equals(entered)) {
            if (!ProcessOracle.windows()) {
                // While excluded: a manual start must not produce a producer process, and systemd's own view is recorded.
                long before0 = lastReadyPid(l, subject);
                String manual;
                try {
                    manual = "exit 0: " + Launcher.runChecked(List.of("sudo", "-n", "systemctl", "start", svc.name));
                } catch (IOException refused) {
                    manual = "refused: " + refused.getMessage().replace('\n', ' ');
                }
                long appeared = awaitNewReady(l, subject, before0, 10);
                String view = Launcher.runChecked(List.of("systemctl", "show", "-p",
                        "UnitFileState,ActiveState,SubState,FragmentPath,DropInPaths,RefuseManualStart,ConditionResult", svc.name))
                        .replace('\n', ' ');
                m.put("whileExcluded", Map.of("manualStart", manual, "newProducerPid", appeared, "systemd", view));
                if (appeared != 0) {
                    m.put("EXCLUSION BREACH", "a producer started while excluded: pid " + appeared);
                }
            }
            UUID a = t.m6Offline();
            byte[] d = t.x1Validate(dir.resolve("x1-" + svc.name + ".txt"), w.seed());
            t.x2Ready(a, d);
            t.x3c();
            try {
                restored = String.join(" || ", t.x3d());
            } catch (ServiceFreeze.RestorationFailedException rf) {
                restored = "RESTORATION FAILED: " + rf.getMessage();
            }
            after = String.join(" ", ServiceFreeze.forThisHost(dir.resolve("observer")).states(List.of(svc.name)));
            svc.start();
            pid = svc.awaitRestart(0, 60);
        } else {
            reopenAfterRefusal(t);
        }
        t.close();
        m.put("x3d", restored);
        m.put("configurationAfter", after);
        m.put("startedAgainPid", pid);
        m.put("ok", "ENTERED".equals(entered) && !m.containsKey("EXCLUSION BREACH") && !restored.startsWith("RESTORATION FAILED") && !restored.equals("not reached")
                && before.replaceAll("\\|running=\\S*", "").equals(after.replaceAll("\\|running=\\S*", "")) && pid != 0);
        return m;
    }

    /** A READY record with a PID other than {@code old} within the bound (the manager restarted the producer), or 0. */
    private static long awaitNewReady(Launcher l, String subject, long old, int seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() - deadline < 0) {
            long p = lastReadyPid(l, subject);
            if (p != 0 && p != old) {
                return p;
            }
            Thread.sleep(250);
        }
        return 0;
    }

    /** The PID in the subject's most recent READY record (the current service process), or 0. */
    private static long lastReadyPid(Launcher l, String subject) throws IOException {
        long pid = 0;
        for (String line : l.lines(subject)) {
            Matcher m = Pattern.compile("READY pid=([0-9]+)").matcher(line);
            if (m.find()) {
                pid = Long.parseLong(m.group(1));
            }
        }
        return pid;
    }

    // ---- digests -------------------------------------------------------------------------------------------------------

    /** md5 of every row of every table in schema gas (the observer of "zero database mutation"). */
    private static String dbDigest(ScratchWorld w) throws SQLException {
        Map<String, String> m = new TreeMap<>();
        try (Connection c = w.superConnection(w.database()); Statement s = c.createStatement()) {
            List<String> tables = new ArrayList<>();
            try (ResultSet rs = s.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = 'gas'")) {
                while (rs.next()) {
                    tables.add(rs.getString(1));
                }
            }
            for (String t : tables) {
                try (ResultSet rs = s.executeQuery("SELECT md5(coalesce(string_agg(x::text, '|' ORDER BY x::text), '')) FROM gas.\"" + t + "\" x")) {
                    rs.next();
                    m.put(t, rs.getString(1));
                }
            }
        }
        return Integer.toHexString(m.hashCode()) + " " + m.size() + " tables";
    }

    private static Map<String, String> dbTables(ScratchWorld w) throws SQLException {
        Map<String, String> m = new TreeMap<>();
        try (Connection c = w.superConnection(w.database()); Statement s = c.createStatement()) {
            List<String> tables = new ArrayList<>();
            try (ResultSet rs = s.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = 'gas'")) {
                while (rs.next()) {
                    tables.add(rs.getString(1));
                }
            }
            for (String t : tables) {
                try (ResultSet rs = s.executeQuery("SELECT md5(coalesce(string_agg(x::text, '|' ORDER BY x::text), '')) FROM gas.\"" + t + "\" x")) {
                    rs.next();
                    m.put(t, rs.getString(1));
                }
            }
        }
        return m;
    }

    private static String treeDigest(Path... roots) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (Path root : roots) {
            if (!Files.exists(root)) {
                md.update(("absent " + root).getBytes(StandardCharsets.UTF_8));
                continue;
            }
            try (var walk = Files.walk(root)) {
                for (Path p : walk.sorted().toList()) {
                    md.update(root.relativize(p).toString().getBytes(StandardCharsets.UTF_8));
                    if (Files.isRegularFile(p)) {
                        md.update(Files.readAllBytes(p));
                    }
                }
            }
        }
        return HexFormat.of().formatHex(md.digest()).substring(0, 16);
    }

    // ---- legacy builds -------------------------------------------------------------------------------------------------

    /** The approved AU-6 executables (D4-40 FP-08, D-6), verified against the approved digest map, or the failed prerequisite. */
    private record Legacy(Path phase3, Path phase4, List<String> verified, String failedPrerequisite) {
        boolean usable() {
            return failedPrerequisite == null;
        }
    }

    private static final String PHASE3_JAR = "genealogy-archive-phase3-accepted-c494d6a.jar";
    private static final String PHASE4_JAR = "genealogy-archive-phase4-legacy-9eb66ea.jar";
    /** Loaded once per run from {@code gateb/legacy/AU-6-approved-digests.txt}; every launch is checked against it. */
    private static volatile Map<String, gateb.legacy.ApprovedExecutables.Approved> approved;

    private Legacy legacy() {
        String d = System.getenv("GATEB_LEGACY_DIR");
        String transfer = System.getenv("GATEB_LEGACY_PREREQ");
        if (transfer != null && !transfer.isBlank()) {
            return new Legacy(null, null, List.of(), "after transfer: " + transfer);
        }
        if (d == null) {
            return new Legacy(null, null, List.of(), "AU-6 legacy artifacts not provided (GATEB_LEGACY_DIR)");
        }
        try {
            approved = gateb.legacy.ApprovedExecutables.load(ctx.repositoryRoot());
            List<String> v = gateb.legacy.ApprovedExecutables.verifyDirectory(approved, Path.of(d));
            return new Legacy(Path.of(d, PHASE3_JAR), Path.of(d, PHASE4_JAR), v, null);
        } catch (gateb.legacy.ApprovedExecutables.PrerequisiteFailed e) {
            return new Legacy(null, null, List.of(), e.getMessage());
        }
    }

    /** Immediately before a launch: the exact bytes about to run must carry the approved digest (fail closed). */
    private static String requireApproved(Path jar) throws gateb.legacy.ApprovedExecutables.PrerequisiteFailed {
        if (approved == null) {
            throw new gateb.legacy.ApprovedExecutables.PrerequisiteFailed("approved-digest map not loaded before launch");
        }
        return gateb.legacy.ApprovedExecutables.requireApproved(approved, jar.getFileName().toString(), jar);
    }

    private void notRunPrerequisite(String caseId, Legacy lg) throws IOException {
        ctx.cases().evidence().event("Proof 1 " + caseId + " AU-6 prerequisite", Map.of("failedPrerequisite", lg.failedPrerequisite()));
        ctx.cases().record(item, caseId, Outcome.NOT_RUN, "failed prerequisite AU-6 executable identity (D4-40 D-6; nothing launched): "
                + lg.failedPrerequisite());
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    private static String q(Path p) {
        return "'" + p.toString().replace("'", "''") + "'";
    }

    /** A legacy installation.yml (old keys only, or with the new Architecture C root keys when {@code newKeys}). */
    private static String legacyConfig(ScratchWorld w, String user, int port, UUID volume, Path volumeRoot, Path staging, Path cache,
                                       boolean newKeys) {
        return "database:\n  url: " + w.jdbcUrl(w.database()) + "\n  username: " + user + "\n  maxPoolSize: 4\n"
                + "server:\n  bindAddress: 127.0.0.1\n  port: " + port + "\n"
                + "logging:\n  format: text\n"
                + "storageRoots:\n" + (volume == null ? "  {}\n" : "  '" + volume + "': " + q(volumeRoot) + "\n")
                + "files:\n  stagingDirectory: " + q(staging) + "\n  cacheDirectory: " + q(cache) + "\n  receivingTimeout: PT1M\n"
                + (newKeys ? "installation:\n  id: '" + w.seed().installationId() + "'\n  hostIdSource: 'test'\narchive:\n  expectedId: '"
                + UUID.randomUUID() + "'\n" : "");
    }

    private record Ran(int exit, String tail, String full) {
        @Override
        public String toString() {
            return "exit " + exit + ": " + tail;
        }
    }

    private static Ran runLegacy(Path jar, Path config, String password, Duration bound, String... args) throws Exception {
        requireApproved(jar); // D-6: the exact bytes about to run (throws: nothing launched)
        List<String> cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-jar", jar.toString()));
        cmd.addAll(List.of(args));
        cmd.add("--config=" + config);
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().put("GAS_DB_PASSWORD", password);
        pb.environment().put("GAS_NEW_ADMIN_PASSWORD", "Gate-B-manufactured-1!");
        Process p = pb.start();
        p.getOutputStream().close();
        CompletableFuture<String> out = CompletableFuture.supplyAsync(() -> {
            try (InputStream in = p.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                return "";
            }
        });
        if (!p.waitFor(bound.toSeconds(), TimeUnit.SECONDS)) {
            p.destroyForcibly();
            p.waitFor(30, TimeUnit.SECONDS);
            String o = out.getNow("");
            return new Ran(-1, "STILL RUNNING after " + bound.toSeconds() + " s; killed; " + tail(o), o);
        }
        String o = out.get(30, TimeUnit.SECONDS);
        return new Ran(p.exitValue(), tail(o), o);
    }

    private static String tail(String s) {
        String t = s.strip().replaceAll("\\s+", " ");
        return t.length() > 300 ? "..." + t.substring(t.length() - 300) : t;
    }

    // ---- (k) ---------------------------------------------------------------------------------------------------------

    private void caseK() throws Exception {
        Legacy lg = legacy();
        if (!lg.usable()) {
            notRunPrerequisite("(k)", lg);
            return;
        }
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("au6ApprovedExecutables", lg.verified());
        Path dir = Files.createTempDirectory("gateb-p1k").toRealPath();
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence()); ScratchApp app = ScratchApp.create(w, dir, 2)) {
            app.ds.close();
            // The former schema-owner credential: its own role with the legacy capabilities, then retired (rotated).
            String legacyRole = "gateb_legacy_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            String oldPassword = UUID.randomUUID().toString();
            ctx.cases().evidence().registerSecret(oldPassword);
            try (Connection c = w.superConnection(w.database()); Statement s = c.createStatement()) {
                s.execute("CREATE ROLE " + legacyRole + " LOGIN PASSWORD '" + oldPassword + "'");
                s.execute("GRANT CONNECT ON DATABASE \"" + w.database() + "\" TO " + legacyRole);
                s.execute("GRANT USAGE ON SCHEMA gas TO " + legacyRole);
                s.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA gas TO " + legacyRole);
                s.execute("ALTER ROLE " + legacyRole + " PASSWORD '" + UUID.randomUUID() + "'"); // §7.7 (a): rotated
            }
            int port = freePort();
            Path oldCfg = dir.resolve("old-installation.yml");
            Path newCfg = dir.resolve("new-installation.yml");
            Files.writeString(oldCfg, legacyConfig(w, legacyRole, port, app.volumeId, app.volumeRoot, app.staging, app.cache, false));
            Files.writeString(newCfg, legacyConfig(w, w.runtime().name(), port, app.volumeId, app.volumeRoot, app.staging, app.cache, true));
            String db0 = dbDigest(w);
            Map<String, String> tables0 = dbTables(w);
            String fs0 = treeDigest(app.volumeRoot, app.staging, app.cache);
            Map<String, String> runs = new LinkedHashMap<>();
            List<String[]> commands = List.of(new String[] {"status"}, new String[] {"migrate"},
                    new String[] {"init-volume", "--volume-id=" + app.volumeId}, new String[] {"register-volume", "--name=Legacy", "--purpose=primary"},
                    new String[] {"create-admin", "--username=gatebk"}, new String[] {"serve"}, new String[] {"worker"});
            for (Path jar : List.of(lg.phase3(), lg.phase4())) {
                for (String[] c : commands) {
                    runs.put(jar.getFileName() + " old-config+retired-credential " + c[0], runLegacy(jar, oldCfg, oldPassword, Duration.ofSeconds(60), c).toString());
                    runs.put(jar.getFileName() + " new-config " + c[0], runLegacy(jar, newCfg, w.runtime().password(), Duration.ofSeconds(60), c).toString());
                }
            }
            String db1 = dbDigest(w);
            Map<String, String> tables1 = dbTables(w);
            String fs1 = treeDigest(app.volumeRoot, app.staging, app.cache);
            List<String> changed = new ArrayList<>();
            tables0.forEach((k, v) -> {
                if (!v.equals(tables1.get(k))) {
                    changed.add(k);
                }
            });
            e.put("runs", runs);
            e.put("db", db0 + " -> " + db1);
            e.put("changedTables", changed);
            e.put("protectedFs", fs0 + " -> " + fs1);
            ctx.cases().evidence().event("Proof 1 (k)", e);
            boolean noDb = changed.isEmpty();
            boolean noFs = fs0.equals(fs1);
            ctx.cases().record(item, "(k)", noDb && noFs ? Outcome.PASS : Outcome.FAIL, "phase3-accepted and phase4-legacy builds, "
                    + commands.size() + " commands each, with the old configuration and the retired (rotated) credential, and with the "
                    + "new supported configuration: database mutation none " + noDb + (changed.isEmpty() ? "" : " (changed " + changed + ")")
                    + "; protected filesystem effect none " + noFs + "; per command: " + runs);
        }
    }

    // ---- (a) ---------------------------------------------------------------------------------------------------------

    private void caseA() throws Exception {
        Legacy lg = legacy();
        if (!lg.usable()) {
            notRunPrerequisite("(a)", lg);
            return;
        }
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("au6ApprovedExecutables", lg.verified());
        List<String> log = new ArrayList<>();
        HostSetup host = new HostSetup();
        Path dir = Files.createTempDirectory("gateb-p1a").toRealPath();
        List<Service> services = new ArrayList<>();
        Process adhoc = null;
        try (ScratchWorld w = ScratchWorld.createPristine(ctx.repositoryRoot(), ctx.cases().evidence(), "0025")) {
            // The legacy installation: phase4-legacy (V0025), its single credential (the runtime role, granted the legacy
            // capabilities), archive, administrator and volume made by the legacy CLI itself.
            try (Connection c = w.superConnection(w.database()); Statement s = c.createStatement()) {
                s.execute("GRANT USAGE ON SCHEMA gas TO \"" + w.runtime().name() + "\"");
                s.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA gas TO \"" + w.runtime().name() + "\"");
                s.execute("GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA gas TO \"" + w.runtime().name() + "\"");
                s.execute("ALTER ROLE \"" + w.runtime().name() + "\" LOGIN");
            }
            Path jarSrc = Files.createDirectories(dir.resolve("jar-src"));
            Files.copy(lg.phase4(), jarSrc.resolve(lg.phase4().getFileName()));
            Path jar = host.subjectClasses(jarSrc).resolve(lg.phase4().getFileName()); // readable by every account used
            Path volumeRoot = Files.createDirectories(dir.resolve("legacy-volume"));
            Path staging = dir.resolve("legacy-staging");
            Path cache = dir.resolve("legacy-cache");
            int port = freePort();
            Path cfg = dir.resolve("legacy-installation.yml");
            String pw = w.runtime().password();
            Files.writeString(cfg, legacyConfig(w, w.runtime().name(), port, null, volumeRoot, staging, cache, false));
            Map<String, String> setup = new LinkedHashMap<>();
            setup.put("init-archive", runLegacy(jar, cfg, pw, T, "init-archive", "--name=Gate B legacy archive (manufactured)").toString());
            setup.put("create-admin", runLegacy(jar, cfg, pw, T, "create-admin", "--username=gatebadmin").toString());
            Ran reg = runLegacy(jar, cfg, pw, T, "register-volume", "--name=Legacy", "--purpose=primary", "--required=true");
            setup.put("register-volume", reg.toString());
            Matcher vm = Pattern.compile("([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})").matcher(reg.full());
            if (!vm.find()) {
                ctx.cases().evidence().event("Proof 1 (a) setup", setup);
                ctx.cases().record(item, "(a)", Outcome.INVALID, "legacy installation not established: " + setup);
                return;
            }
            UUID volume = UUID.fromString(vm.group(1));
            Files.writeString(cfg, legacyConfig(w, w.runtime().name(), port, volume, volumeRoot, staging, cache, false));
            setup.put("init-volume", runLegacy(jar, cfg, pw, T, "init-volume", "--volume-id=" + volume).toString());
            setup.put("set-ingestion-volume", runLegacy(jar, cfg, pw, T, "set-ingestion-volume", "--volume-id=" + volume).toString());
            e.put("setup", setup);
            if (!ProcessOracle.windows()) {
                Launcher.runChecked(List.of("chmod", "-R", "a+rwX", dir.toString()));
            }
            // Legacy web and worker as real services with restart policies, under the harness account (Linux) or LocalSystem.
            Path work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            Launcher l = new Launcher(work, null, winsw == null ? null : Path.of(winsw));
            String java = Path.of(System.getProperty("java.home"), "bin", ProcessOracle.windows() ? "java.exe" : "java").toString();
            String user = System.getProperty("user.name");
            Path envWrap = writeEnvWrapper(work, pw);
            // Linux units in a vendor unit directory: the accepted /etc layout cannot be masked by M-2 (GAS-GB-PREP-011 1,
            // shown by Proof 1 (g)); this case is about excluding legacy actors.
            String unitDir = "/usr/local/lib/systemd/system";
            e.put("au6BeforeServiceLaunch", requireApproved(jar)); // D-6: the copy the services will run
            if (ProcessOracle.windows()) {
                // java itself is the WinSW executable (a cmd.exe shell between WinSW and java does not stop with it).
                for (String[] c : List.of(new String[] {"gateb-legacy-web", "serve"}, new String[] {"gateb-legacy-worker", "worker"})) {
                    String id = c[0] + UUID.randomUUID().toString().substring(0, 6);
                    l.installService(id, List.of(java, "-jar", jar.toString(), c[1], "--config=" + cfg), true, false, Map.of("GAS_DB_PASSWORD", pw));
                    services.add(new Service(id, true, l));
                }
            } else {
                services.add(Service.install("gateb-legacy-web", legacyServiceCmd(envWrap, java, jar, cfg, "serve"), user, true, false, l, work, unitDir));
                services.add(Service.install("gateb-legacy-worker", legacyServiceCmd(envWrap, java, jar, cfg, "worker"), user, true, false, l, work, unitDir));
            }
            boolean webUp = awaitHttp(port, 120);
            // An upload in flight to the legacy web (form sign-in, batch, raw-body PUT whose body stops after 64 KiB).
            Upload upload = webUp ? Upload.start(port) : null;
            // An ad-hoc legacy worker launched from the command line.
            e.put("au6BeforeAdhocLaunch", requireApproved(jar));
            ProcessBuilder pb = new ProcessBuilder(java, "-jar", jar.toString(), "worker", "--config=" + cfg).redirectErrorStream(true)
                    .redirectOutput(work.resolve("adhoc-worker.log").toFile());
            pb.environment().put("GAS_DB_PASSWORD", pw);
            adhoc = pb.start();
            Thread.sleep(15_000); // the ad-hoc worker starts (observed below by the tool's own scan, not assumed)
            String uploadState = upload == null ? "web not up" : upload.state();
            String db0 = dbDigest(w);
            List<String> svcNames = services.stream().map(s -> s.name).toList();
            List<String> markers = List.of(jar.getFileName().toString());
            Path fence = fenceIn(dir);
            MaintenanceTool t = tool(w, dir, null, fence, svcNames, List.of(), markers, log);
            String whileAlive = tryEntry(t);
            String afterFreeze = String.join(" ", ServiceFreeze.forThisHost(dir.resolve("observer")).states(svcNames));
            reopenAfterRefusalKeepingFreeze(t);
            adhoc.destroyForcibly();
            boolean adhocGone = adhoc.waitFor(60, TimeUnit.SECONDS);
            MaintenanceTool t2 = tool(w, dir, null, fence, svcNames, List.of(), markers, log);
            String entered = tryEntry(t2);
            String offline = "not reached";
            String dbDuringOffline = "";
            if ("ENTERED".equals(entered)) {
                UUID attempt = UUID.randomUUID();
                t2.migrate(new gateb.db.GatebFlyway.Seed(w.seed().installationId(), w.seed().hostId(), attempt, UUID.randomUUID(),
                        "TEST-ONLY one-time transition of a legacy-initialized archive (Proof 1 (a))"), null);
                String dbStart = dbDigestExcept(w);
                Thread.sleep(20_000); // OFFLINE dwell: legacy services frozen, ad-hoc worker gone, legacy credential NOLOGIN
                dbDuringOffline = dbStart + " -> " + dbDigestExcept(w);
                offline = "OFFLINE " + attempt;
            }
            t2.close();
            e.put("uploadInFlightBeforeEntry", uploadState);
            e.put("entryWhileAdhocLegacyWorkerLives", whileAlive);
            e.put("servicesAfterFreeze", afterFreeze);
            e.put("adhocGone", adhocGone);
            e.put("entryAfter", entered);
            e.put("offline", offline);
            e.put("legacyDatabaseWritesDuringOffline", dbDuringOffline);
            e.put("uploadAfter", upload == null ? "n/a" : upload.finish());
            e.put("db", db0);
            e.put("toolLog", log);
            ctx.cases().evidence().event("Proof 1 (a)", e);
            boolean refused = whileAlive.startsWith("M-4 refused") && whileAlive.contains("legacy");
            boolean noWrite = !dbDuringOffline.isEmpty() && dbDuringOffline.split(" -> ")[0].equals(dbDuringOffline.split(" -> ")[1]);
            Outcome o = !webUp || upload == null || !uploadState.startsWith("IN FLIGHT") ? Outcome.INVALID
                    : refused && "ENTERED".equals(entered) && noWrite ? Outcome.PASS : Outcome.FAIL;
            ctx.cases().record(item, "(a)", o, "legacy web (upload " + uploadState + ") and worker as services with restart policies, "
                    + "and an ad-hoc legacy worker: entry " + whileAlive + "; services after M-2 " + afterFreeze + "; after the ad-hoc "
                    + "process ended: " + entered + ", " + offline + "; legacy writes during OFFLINE none " + noWrite);
        } finally {
            if (adhoc != null) {
                adhoc.destroyForcibly();
            }
            for (Service s : services) {
                s.remove();
            }
            host.cleanup();
        }
    }

    private static void reopenAfterRefusalKeepingFreeze(MaintenanceTool t) {
        try {
            t.close();
        } catch (IOException ignored) {
            // no fence
        }
    }

    /** Digest of the gas tables a legacy actor could write (the tool's own control tables excluded). */
    private static String dbDigestExcept(ScratchWorld w) throws SQLException {
        Map<String, String> m = dbTables(w);
        m.keySet().removeIf(k -> k.equals("installation_state") || k.equals("gateb_maintenance_receipt") || k.equals("flyway_schema_history"));
        return Integer.toHexString(m.hashCode());
    }

    /** A wrapper that supplies the legacy credential by environment (never on a command line). */
    private static Path writeEnvWrapper(Path work, String password) throws IOException {
        if (ProcessOracle.windows()) {
            Path f = work.resolve("legacy-env.cmd");
            Files.writeString(f, "@echo off\r\nset GAS_DB_PASSWORD=" + password + "\r\n%*\r\n");
            return f;
        }
        Path f = work.resolve("legacy-env.sh");
        Files.writeString(f, "#!/bin/sh\nexport GAS_DB_PASSWORD='" + password + "'\nexec \"$@\"\n");
        Launcher.runChecked(List.of("chmod", "0700", f.toString()));
        return f;
    }

    private static List<String> legacyServiceCmd(Path wrapper, String java, Path jar, Path cfg, String command) {
        if (ProcessOracle.windows()) {
            return List.of("cmd.exe", "/c", wrapper.toString(), java, "-jar", jar.toString(), command, "--config=" + cfg);
        }
        return List.of(wrapper.toString(), java, "-jar", jar.toString(), command, "--config=" + cfg);
    }

    private static boolean awaitHttp(int port, int seconds) throws Exception {
        HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() - deadline < 0) {
            try {
                if (c.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/login")).build(),
                        HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                    return true;
                }
            } catch (IOException notYet) {
                // starting
            }
            Thread.sleep(1000);
        }
        return false;
    }

    /** An upload to the legacy web whose body stops after 64 KiB until {@link #finish}. */
    private static final class Upload {
        private CompletableFuture<HttpResponse<String>> response;
        private final java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        private final java.util.concurrent.atomic.AtomicLong sent = new java.util.concurrent.atomic.AtomicLong();

        static Upload start(int port) throws Exception {
            String base = "http://127.0.0.1:" + port;
            HttpClient c = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build();
            String login = c.send(HttpRequest.newBuilder(URI.create(base + "/login")).build(), HttpResponse.BodyHandlers.ofString()).body();
            c.send(HttpRequest.newBuilder(URI.create(base + "/login")).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=gatebadmin&password=" + java.net.URLEncoder.encode(
                            "Gate-B-manufactured-1!", StandardCharsets.UTF_8) + "&_csrf=" + csrf(login))).build(),
                    HttpResponse.BodyHandlers.discarding());
            String page = c.send(HttpRequest.newBuilder(URI.create(base + "/files/upload")).build(), HttpResponse.BodyHandlers.ofString()).body();
            String token = csrf(page);
            HttpResponse<Void> batch = c.send(HttpRequest.newBuilder(URI.create(base + "/files/batches"))
                    .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString("_csrf=" + token))
                    .build(), HttpResponse.BodyHandlers.discarding());
            Matcher m = Pattern.compile("/files/batches/([0-9a-f-]{36})").matcher(batch.headers().firstValue("Location").orElse(""));
            if (!m.find()) {
                return null;
            }
            Upload u = new Upload();
            long length = 8L << 20;
            HttpRequest put = HttpRequest.newBuilder(URI.create(base + "/files/batches/" + m.group(1) + "/items/legacy-a"))
                    .header("X-CSRF-TOKEN", token).header("X-File-Name", "legacy-a.bin").header("X-File-Last-Modified", "1577934245000")
                    .PUT(HttpRequest.BodyPublishers.fromPublisher(HttpRequest.BodyPublishers.ofInputStream(() -> u.body(length)), length)).build();
            u.response = c.sendAsync(put, HttpResponse.BodyHandlers.ofString());
            return u;
        }

        private InputStream body(long length) {
            return new InputStream() {
                private long n;

                @Override
                public int read() throws IOException {
                    if (n == 64 << 10) {
                        try {
                            release.await(10, TimeUnit.MINUTES);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IOException("interrupted");
                        }
                        throw new IOException("upload body ended early by the harness");
                    }
                    if (n >= length) {
                        return -1;
                    }
                    n++;
                    sent.incrementAndGet();
                    return 'g';
                }
            };
        }

        String state() {
            return response.isDone() ? "ENDED before entry: " + describe() : "IN FLIGHT (" + sent.get() + " bytes sent, body held)";
        }

        String finish() {
            release.countDown();
            try {
                response.get(60, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // the connection ended
            }
            return describe();
        }

        private String describe() {
            try {
                HttpResponse<String> r = response.getNow(null);
                return r == null ? "no response" : "HTTP " + r.statusCode() + " " + tail(r.body());
            } catch (Exception ex) {
                return "ended: " + ex.getClass().getSimpleName();
            }
        }

        private static String csrf(String html) {
            Matcher m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"|value=\"([^\"]+)\"[^>]*name=\"_csrf\"|<meta name=\"_csrf\" content=\"([^\"]+)\"")
                    .matcher(html);
            if (!m.find()) {
                return "";
            }
            return m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
        }
    }
}
