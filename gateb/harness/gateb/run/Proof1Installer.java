package gateb.run;

import gateb.harness.ProcessOracle;
import gateb.maint.ServiceConfig;
import gateb.maint.ServiceFreeze;
import gateb.run.RunMode.Outcome;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * TEST-ONLY D4-40 FP-04 (GB-IR-03; PREP-011 (1), PREP-007 (6); contract M-2, M-4, X-3; Proof 1 (g); owner approval D-3):
 * the REAL deploy/linux/install.sh and uninstall.sh on a disposable Linux runner, with a MANUFACTURED stand-in
 * application JAR (a class that only sleeps; labelled) so the units can be active. Platform-scoped: Linux cells only.
 * <ul>
 *   <li>(g) installer: fresh install in the vendor layout; native mask works.</li>
 *   <li>(g) installer: upgrade from the former /etc layout (known version, enabled and active, administrator drop-in):
 *       moved, enabled/active restored, drop-in byte-identical, enablement links to the vendor unit; then the adopted
 *       M-2 maintenance exclusion (disable --now, mask) on those units: manual start, dependency start and restart
 *       policy refused for longer than RestartSec; X-3 (d) exact restoration (state, active, fragment, drop-ins, owner
 *       and mode).</li>
 *   <li>(g) installer: refusals (administrator-modified /etc unit; /etc unit linked elsewhere): nothing changed.</li>
 *   <li>(g) installer: interruption after every journaled step, then resume (re-run) or --rollback: converges to the
 *       vendor layout with the captured state, or back to the exact former layout.</li>
 *   <li>(g) installer: a pre-existing administrator mask preserved; uninstall refuses an unidentified unit and leaves
 *       masks and drop-ins in place.</li>
 * </ul>
 * Persistent (reboot) behaviour is not observable on hosted runners: deferred to the separately authorized VM work.
 */
final class Proof1Installer {

    private static final String[] UNITS = {"web", "worker"};
    private static final String VENDOR = "/usr/local/lib/systemd/system/";
    private static final String OLD = "/etc/systemd/system/";
    private static final List<String> STEPS = List.of("capture", "stop-web", "disable-web", "remove-old-web", "vendor-web",
            "stop-worker", "disable-worker", "remove-old-worker", "vendor-worker", "reload", "restore-web", "restore-worker");

    private final ItemRunner.Context ctx;
    private final String item;
    private Path jar;
    private String javaExe;
    private Path repo;

    Proof1Installer(ItemRunner.Context ctx, String item) {
        this.ctx = ctx;
        this.item = item;
    }

    void run() throws Exception {
        List<String> ids = List.of("(g) installer: fresh install", "(g) installer: upgrade, exclusion and exact restoration",
                "(g) installer: refusals", "(g) installer: interruption and resume", "(g) installer: interruption and rollback",
                "(g) installer: pre-existing mask and uninstall");
        if (ProcessOracle.windows()) {
            for (String id : ids) {
                ctx.cases().record(item, id, Outcome.NOT_RUN, "platform-scoped: Linux systemd unit layout (D-3); Windows "
                        + "restoration is unchanged and covered by Proof 1 (g)");
            }
            return;
        }
        repo = ctx.repositoryRoot();
        javaExe = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        jar = standInJar();
        try {
            ItemRunner.guarded(ctx, item, List.of(ids.get(0)), this::fresh);
            ItemRunner.guarded(ctx, item, List.of(ids.get(1)), this::upgradeExclusionRestoration);
            ItemRunner.guarded(ctx, item, List.of(ids.get(2)), this::refusals);
            ItemRunner.guarded(ctx, item, List.of(ids.get(3)), () -> interruptions(false));
            ItemRunner.guarded(ctx, item, List.of(ids.get(4)), () -> interruptions(true));
            ItemRunner.guarded(ctx, item, List.of(ids.get(5)), this::maskAndUninstall);
        } finally {
            reset();
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------

    record Ran(int exit, String out) {
    }

    private static Ran root(String script) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("sudo", "-n", "bash", "-c", script).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        if (!p.waitFor(300, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            return new Ran(-1, out + " (timed out)");
        }
        return new Ran(p.exitValue(), out);
    }

    private Ran install(String interruptAfter) throws Exception {
        return root((interruptAfter == null ? "" : "GAS_INSTALL_TEST_INTERRUPT_AFTER=" + interruptAfter + " ")
                + "bash " + q(repo.resolve("deploy/linux/install.sh")) + " " + q(jar) + " " + q(Path.of(javaExe)));
    }

    private Ran rollback() throws Exception {
        return root("bash " + q(repo.resolve("deploy/linux/install.sh")) + " --rollback");
    }

    private Ran uninstall() throws Exception {
        return root("bash " + q(repo.resolve("deploy/linux/uninstall.sh")));
    }

    private static String q(Path p) {
        return "'" + p.toString().replace("'", "'\\''") + "'";
    }

    /** {state/active/fragment/load} of both units plus file facts. */
    private Map<String, String> state() throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        for (String u : UNITS) {
            String unit = "genealogy-archive-" + u + ".service";
            m.put(u, root("systemctl show -p UnitFileState,ActiveState,FragmentPath,LoadState,DropInPaths --value " + unit
                    + " | tr '\\n' '|'; echo; echo old=$(test -L " + OLD + unit + " && echo link:$(readlink " + OLD + unit
                    + ") || (test -f " + OLD + unit + " && sha256sum " + OLD + unit + " | cut -c1-16) || echo absent)"
                    + " vendor=$(test -f " + VENDOR + unit + " && sha256sum " + VENDOR + unit + " | cut -c1-16 || echo absent)"
                    + " wants=$(find /etc/systemd/system -path '*.wants/*' -name " + unit + " -printf '%l ' 2>/dev/null)").out()
                    .replace('\n', ' '));
        }
        m.put("journal", root("ls /var/lib/genealogy-archive-installer 2>/dev/null | tr '\\n' ' '").out());
        return m;
    }

    private String field(String unit, String prop) throws Exception {
        return root("systemctl show -p " + prop + " --value genealogy-archive-" + unit + ".service").out();
    }

    /** Removes every unit file, mask, drop-in, link and journal of the two units (disposable runner only). */
    private void reset() throws Exception {
        StringBuilder s = new StringBuilder();
        for (String u : UNITS) {
            String unit = "genealogy-archive-" + u + ".service";
            s.append("systemctl stop ").append(unit).append(" 2>/dev/null; systemctl disable ").append(unit).append(" 2>/dev/null; ")
                    .append("rm -f ").append(OLD).append(unit).append(' ').append(VENDOR).append(unit).append("; ")
                    .append("rm -rf ").append(OLD).append(unit).append(".d; ")
                    .append("find /etc/systemd/system -path '*.wants/*' -name ").append(unit).append(" -delete; ");
        }
        s.append("rm -f /etc/systemd/system/gateb-dep.service; rm -rf /var/lib/genealogy-archive-installer; systemctl daemon-reload; "
                + "systemctl reset-failed 2>/dev/null; true");
        root(s.toString());
    }

    /** The former layout exactly as the former installer wrote it (current template = known version 3c50145), enabled and started. */
    private Map<String, String> formerLayout(boolean withDropIn) throws Exception {
        reset();
        Ran app = install(null); // application files and account (then the units are removed again for the former layout)
        if (app.exit() != 0) {
            throw new IOException("preparatory install failed: " + app.out());
        }
        reset();
        StringBuilder s = new StringBuilder();
        for (String u : UNITS) {
            String unit = "genealogy-archive-" + u + ".service";
            s.append("sed -e 's|@JAVA@|").append(javaExe).append("|g' -e 's|@APP_DIR@|/opt/genealogy-archive|g' ")
                    .append(q(repo.resolve("deploy/linux/known-units/" + unit + ".3c50145"))).append(" > ").append(OLD).append(unit)
                    .append(" && chmod 0644 ").append(OLD).append(unit).append(" && ");
        }
        if (withDropIn) {
            s.append("mkdir -p ").append(OLD).append("genealogy-archive-web.service.d && printf '[Service]\\nEnvironment=GAS_ADMIN_OVERRIDE=1\\n' > ")
                    .append(OLD).append("genealogy-archive-web.service.d/50-admin.conf && ");
        }
        s.append("systemctl daemon-reload && systemctl enable --now genealogy-archive-web.service genealogy-archive-worker.service");
        Ran r = root(s.toString());
        if (r.exit() != 0) {
            throw new IOException("former layout not established: " + r.out());
        }
        Thread.sleep(3000);
        return state();
    }

    private Path standInJar() throws Exception {
        Path dir = Files.createTempDirectory("gateb-standin");
        Path src = dir.resolve("GatebStandIn.java");
        Files.writeString(src, "public class GatebStandIn { public static void main(String[] a) throws Exception {"
                + " System.out.println(\"MANUFACTURED stand-in application (Gate B FP-04 installer schedule); args \" + String.join(\" \", a));"
                + " Thread.sleep(Long.MAX_VALUE); } }");
        javax.tools.JavaCompiler jc = javax.tools.ToolProvider.getSystemJavaCompiler();
        if (jc.run(null, null, null, "-d", dir.toString(), src.toString()) != 0) {
            throw new IOException("stand-in compile failed");
        }
        Manifest mf = new Manifest();
        mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        mf.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "GatebStandIn");
        Path j = dir.resolve("genealogy-archive-standin.jar");
        try (OutputStream o = Files.newOutputStream(j); JarOutputStream jo = new JarOutputStream(o, mf)) {
            jo.putNextEntry(new JarEntry("GatebStandIn.class"));
            jo.write(Files.readAllBytes(dir.resolve("GatebStandIn.class")));
            jo.closeEntry();
        }
        Files.setPosixFilePermissions(dir, java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
        Files.setPosixFilePermissions(j, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
        return j;
    }

    private boolean vendorLayoutWith(String unitState, String active, List<String> fails, String label) throws Exception {
        boolean ok = true;
        for (String u : UNITS) {
            String unit = "genealogy-archive-" + u + ".service";
            String frag = field(u, "FragmentPath");
            String st = field(u, "UnitFileState");
            String ac = field(u, "ActiveState");
            boolean oldGone = root("test -e " + OLD + unit + " || test -L " + OLD + unit).exit() != 0;
            if (!frag.equals(VENDOR + unit) || !st.equals(unitState) || !(active.equals("active") == ac.equals("active")) || !oldGone) {
                fails.add(label + ": " + u + " fragment " + frag + ", " + st + "/" + ac + ", old file gone " + oldGone
                        + " (expected vendor, " + unitState + "/" + active + ")");
                ok = false;
            }
        }
        return ok;
    }

    private void record(String id, Map<String, Object> e, List<String> fails, List<String> notEstablished, String summary)
            throws IOException {
        ctx.cases().evidence().event("Proof 1 " + id, e);
        ctx.cases().record(item, id, !fails.isEmpty() ? Outcome.FAIL : !notEstablished.isEmpty() ? Outcome.INVALID : Outcome.PASS,
                "[real deploy/linux/install.sh, MANUFACTURED stand-in application JAR] " + summary + "; " + e
                        + (fails.isEmpty() ? "" : "; FAILURES: " + fails) + (notEstablished.isEmpty() ? "" : "; NOT ESTABLISHED: " + notEstablished));
    }

    // ---- cases ---------------------------------------------------------------------------------------------------------

    private void fresh() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        reset();
        Ran r = install(null);
        e.put("install", "exit " + r.exit());
        e.put("state", state());
        if (r.exit() != 0) {
            fails.add("fresh install failed: " + r.out());
        }
        vendorLayoutWith("disabled", "inactive", fails, "fresh");
        Ran mask = root("systemctl mask genealogy-archive-worker.service && systemctl show -p LoadState --value genealogy-archive-worker.service");
        e.put("native mask", mask.exit() + " " + mask.out());
        if (mask.exit() != 0 || !mask.out().endsWith("masked")) {
            fails.add("native mask not in force on the vendor layout: " + mask.out());
        }
        root("systemctl unmask genealogy-archive-worker.service");
        record("(g) installer: fresh install", e, fails, List.of(), "fresh install: units in " + VENDOR + ", disabled and inactive, native mask works");
    }

    private void upgradeExclusionRestoration() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> notEstablished = new ArrayList<>();
        e.put("former layout", formerLayout(true));
        String dropIn = root("sha256sum " + OLD + "genealogy-archive-web.service.d/50-admin.conf").out();
        if (!"active".equals(field("worker", "ActiveState"))) {
            notEstablished.add("the stand-in worker was not active in the former layout");
        }
        Ran r = install(null);
        e.put("upgrade", "exit " + r.exit());
        e.put("after upgrade", state());
        if (r.exit() != 0) {
            fails.add("upgrade failed: " + r.out());
        }
        vendorLayoutWith("enabled", "active", fails, "upgrade");
        String dropInAfter = root("sha256sum " + OLD + "genealogy-archive-web.service.d/50-admin.conf").out();
        String wants = root("find /etc/systemd/system -path '*.wants/*' -name 'genealogy-archive-*' -printf '%l '").out();
        e.put("drop-in", dropIn + " -> " + dropInAfter);
        e.put("enablement links", wants);
        if (!dropIn.equals(dropInAfter) || !field("web", "DropInPaths").contains("50-admin.conf")) {
            fails.add("administrator drop-in not preserved in force");
        }
        if (!wants.contains(VENDOR) || wants.contains(OLD + "genealogy-archive")) {
            fails.add("enablement links do not name the vendor units: " + wants);
        }
        // The adopted M-2 exclusion and X-3 (d) exact restoration on the installed units.
        Path stateDir = Files.createTempDirectory("gateb-fp04-freeze");
        ServiceFreeze f = ServiceFreeze.forThisHost(stateDir);
        List<String> svc = List.of("genealogy-archive-web.service", "genealogy-archive-worker.service");
        e.put("M-2 freeze", f.freeze(svc));
        for (String s : svc) {
            f.notFrozen(s).ifPresent(x -> fails.add("not frozen: " + x));
        }
        Ran manual = root("systemctl start genealogy-archive-worker.service");
        root("printf '[Unit]\\nDescription=gateb dependency probe\\nRequires=genealogy-archive-worker.service\\nWants=genealogy-archive-web.service\\n"
                + "After=genealogy-archive-worker.service\\n[Service]\\nType=oneshot\\nExecStart=/bin/true\\n' > /etc/systemd/system/gateb-dep.service "
                + "&& systemctl daemon-reload");
        Ran dep = root("systemctl start gateb-dep.service");
        Thread.sleep(40_000); // longer than RestartSec=30: no restart policy may bring a frozen unit back
        String webActive = field("web", "ActiveState");
        String workerActive = field("worker", "ActiveState");
        e.put("manual start while excluded", manual.exit() + " " + manual.out());
        e.put("dependency start while excluded", dep.exit() + " " + dep.out());
        e.put("after 40 s (> RestartSec)", "web " + webActive + ", worker " + workerActive);
        if (manual.exit() == 0 || dep.exit() == 0 || "active".equals(webActive) || "active".equals(workerActive)) {
            fails.add("exclusion not effective: manual " + manual.exit() + ", dependency " + dep.exit() + ", web " + webActive + ", worker " + workerActive);
        }
        root("rm -f /etc/systemd/system/gateb-dep.service && systemctl daemon-reload");
        try {
            e.put("X-3 (d) restoration", f.unfreeze(svc));
        } catch (ServiceFreeze.RestorationFailedException x) {
            fails.add("exact restoration failed: " + x.getMessage());
        }
        Thread.sleep(3000);
        e.put("after restoration", state());
        vendorLayoutWith("enabled", "active", fails, "after X-3 (d)");
        ServiceConfig.Parsed web = f.capture("genealogy-archive-web.service");
        e.put("restored web configuration", web.ok() ? web.config().encode() : web.refusal());
        record("(g) installer: upgrade, exclusion and exact restoration", e, fails, notEstablished,
                "former /etc layout (known version, enabled, active, administrator drop-in) upgraded; M-2 mask exclusion refused "
                        + "manual, dependency and restart-policy starts; X-3 (d) restored the recorded configuration exactly");
    }

    private void refusals() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        for (String variant : List.of("administrator-modified /etc unit", "/etc unit linked to another file")) {
            formerLayout(false);
            String unit = OLD + "genealogy-archive-web.service";
            if (variant.startsWith("administrator")) {
                root("printf '# administrator edit\\n' >> " + unit + " && systemctl daemon-reload");
            } else {
                root("cp " + unit + " /etc/gateb-web-elsewhere.service && rm " + unit + " && ln -s /etc/gateb-web-elsewhere.service " + unit
                        + " && systemctl daemon-reload");
            }
            Map<String, String> before = state();
            Ran r = install(null);
            Map<String, String> after = state();
            e.put(variant, "exit " + r.exit() + ": " + r.out().lines().filter(l -> l.startsWith("REFUSED")).findFirst().orElse(r.out()));
            if (r.exit() != 2 || !before.equals(after)) {
                fails.add(variant + ": not refused with nothing changed (exit " + r.exit() + "; before " + before + "; after " + after + ")");
            }
            root("rm -f /etc/gateb-web-elsewhere.service");
        }
        record("(g) installer: refusals", e, fails, List.of(), "unidentified unit files refused before any change");
    }

    private void interruptions(boolean rollback) throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> steps = rollback ? List.of("capture", "remove-old-web", "vendor-worker", "reload", "restore-web") : STEPS;
        for (String step : steps) {
            Map<String, String> former = formerLayout(true);
            Ran r = install(step);
            Map<String, String> mid = state();
            if (r.exit() != 99) {
                fails.add(step + ": interruption not reached (exit " + r.exit() + ")");
                continue;
            }
            if (rollback) {
                Ran rb = rollback();
                Thread.sleep(3000);
                Map<String, String> back = state();
                boolean same = true;
                for (String u : UNITS) {
                    // The former layout's fragment, file digest, enablement and active state are back (journal archived).
                    same &= stripJournal(back.get(u)).equals(stripJournal(former.get(u)));
                }
                e.put(step, "interrupted; --rollback exit " + rb.exit() + "; restored to the former layout " + same);
                if (rb.exit() != 0 || !same) {
                    fails.add(step + ": rollback did not restore the former layout (exit " + rb.exit() + "; former " + former + "; now " + back
                            + "; output " + rb.out() + ")");
                }
            } else {
                Ran resume = install(null);
                Thread.sleep(2000);
                List<String> f2 = new ArrayList<>();
                vendorLayoutWith("enabled", "active", f2, step);
                boolean drop = field("web", "DropInPaths").contains("50-admin.conf");
                e.put(step, "interrupted (state " + mid + "); resume exit " + resume.exit() + "; converged " + f2.isEmpty() + "; drop-in " + drop);
                if (resume.exit() != 0 || !f2.isEmpty() || !drop) {
                    fails.add(step + ": resume did not converge (exit " + resume.exit() + "; " + f2 + "; drop-in " + drop + "; " + resume.out() + ")");
                }
            }
        }
        record(rollback ? "(g) installer: interruption and rollback" : "(g) installer: interruption and resume", e, fails, List.of(),
                (rollback ? "interrupted after each listed step, then --rollback: exact former layout and state"
                        : "interrupted after every journaled step, then re-run: vendor layout with the captured enabled/active state"));
    }

    private static String stripJournal(String s) {
        return s == null ? "" : s;
    }

    private void maskAndUninstall() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        reset();
        install(null);
        root("systemctl mask genealogy-archive-web.service");
        Ran again = install(null);
        String load = field("web", "LoadState");
        boolean vendor = root("test -f " + VENDOR + "genealogy-archive-web.service").exit() == 0;
        e.put("re-install over an administrator mask", "exit " + again.exit() + ", LoadState " + load + ", vendor unit present " + vendor);
        if (again.exit() != 0 || !"masked".equals(load) || !vendor) {
            fails.add("administrator mask not preserved by the installer: " + again.out());
        }
        root("mkdir -p " + OLD + "genealogy-archive-worker.service.d && printf '[Service]\\nNice=5\\n' > " + OLD
                + "genealogy-archive-worker.service.d/60-admin.conf && printf '# local edit\\n' >> " + VENDOR + "genealogy-archive-worker.service");
        Ran refused = uninstall();
        boolean stillThere = root("test -f " + VENDOR + "genealogy-archive-worker.service").exit() == 0;
        e.put("uninstall with an unidentified vendor unit", "exit " + refused.exit() + ", unit still present " + stillThere);
        if (refused.exit() != 2 || !stillThere) {
            fails.add("uninstall did not refuse an unidentified unit file: " + refused.out());
        }
        root("sed -i '$ d' " + VENDOR + "genealogy-archive-worker.service");
        Ran un = uninstall();
        boolean maskKept = root("test -L " + OLD + "genealogy-archive-web.service").exit() == 0;
        boolean dropKept = root("test -f " + OLD + "genealogy-archive-worker.service.d/60-admin.conf").exit() == 0;
        boolean unitsGone = root("test ! -e " + VENDOR + "genealogy-archive-web.service -a ! -e " + VENDOR + "genealogy-archive-worker.service").exit() == 0;
        e.put("uninstall", "exit " + un.exit() + ", mask kept " + maskKept + ", drop-in kept " + dropKept + ", units removed " + unitsGone);
        if (un.exit() != 0 || !maskKept || !dropKept || !unitsGone) {
            fails.add("uninstall: " + un.out());
        }
        record("(g) installer: pre-existing mask and uninstall", e, fails, List.of(),
                "administrator mask preserved by the installer; uninstall refuses unidentified units and keeps masks and drop-ins");
    }
}
