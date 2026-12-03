package gateb.harness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY harness launcher (plan §4.5 "Launch", "Kill", "Exit confirmation") for {@link gateb.subject.Subject}
 * processes, on authorized disposable test hosts only (D4-37 AU-4; D4-38 shakedown cells).
 * <ul>
 *   <li>{@link Account#SELF}: the harness account, as a direct child.</li>
 *   <li>Linux {@code root} and service users: through {@code sudo -n} (the subject reports its own PID; sudo stays
 *       the direct child, and its exit status carries the subject's).</li>
 *   <li>Windows virtual service accounts {@code NT SERVICE\<id>}: a WinSW v2 service (the accepted deployment wrapper,
 *       SHA-256 pinned in {@code deploy/windows/WinSW-x64.exe.sha256}) whose child is the subject; the wrapper log
 *       records the child's exit code.</li>
 * </ul>
 * The subject's own READY line gives its PID and Java start instant; the OS start time comes independently from
 * {@link ProcessOracle}. Kill is {@code SIGKILL} / {@code TerminateProcess}. Exit is confirmed by the launching
 * parent's exit status where there is one (direct, sudo, WinSW log) <b>and</b> a fresh OS enumeration.
 */
public final class Launcher {

    /** An OS account to run a subject under. */
    public record Account(String kind, String name) {
        public static final Account SELF = new Account("self", System.getProperty("user.name"));

        public static Account linuxRoot() {
            return new Account("sudo-root", "root");
        }

        public static Account linuxUser(String user) {
            return new Account("sudo-user", user);
        }

        public static Account windowsVirtual(String serviceId) {
            return new Account("winsw-virtual", "NT SERVICE\\" + serviceId);
        }

        String serviceId() {
            return name.substring(name.indexOf('\\') + 1);
        }
    }

    /** A launched subject. */
    public static final class Launched {
        public final String name;
        public final Account account;
        public Process parent; // null for WinSW-launched subjects, and after releaseParent
        public final long pid;
        public final String javaStart;
        public final String reportedUser;
        public final Optional<ProcessOracle.OsIdentity> osIdentityAtLaunch;
        final Path work;

        Launched(String name, Account account, Process parent, long pid, String javaStart, String reportedUser,
                 Optional<ProcessOracle.OsIdentity> os, Path work) {
            this.name = name;
            this.account = account;
            this.parent = parent;
            this.pid = pid;
            this.javaStart = javaStart;
            this.reportedUser = reportedUser;
            this.osIdentityAtLaunch = os;
            this.work = work;
        }

        public Path outFile() {
            return work.resolve(name + ".out");
        }

        @Override
        public String toString() {
            return name + "{pid=" + pid + ", account=" + account.name() + ", user=" + reportedUser + "}";
        }
    }

    private static final Pattern READY = Pattern.compile("READY pid=(\\d+) start=(\\S+) user=(\\S+)");

    private final Path work;
    private final Path classes;
    private final Path javaExe;
    private final Path winsw;

    /**
     * @param work    shared work directory (must be writable by every account used)
     * @param classes dependency-free subject classes, readable by every account used
     * @param winsw   pinned WinSW executable (Windows virtual accounts only; may be null elsewhere)
     */
    public Launcher(Path work, Path classes, Path winsw) {
        this.work = work;
        this.classes = classes;
        this.javaExe = Path.of(System.getProperty("java.home"), "bin", ProcessOracle.windows() ? "java.exe" : "java");
        this.winsw = winsw;
    }

    public Path work() {
        return work;
    }

    public Launched launch(String name, Account account, String... subjectArgs) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        cmd.add(javaExe.toString());
        cmd.add("-cp");
        cmd.add(classes.toString());
        cmd.add("gateb.subject.Subject");
        cmd.add(work.toString());
        cmd.add(name);
        cmd.addAll(List.of(subjectArgs));
        Process parent = null;
        switch (account.kind()) {
            case "self" -> parent = new ProcessBuilder(cmd).redirectErrorStream(true)
                    .redirectOutput(work.resolve(name + ".console").toFile()).start();
            case "sudo-root", "sudo-user" -> {
                List<String> sudo = new ArrayList<>(List.of("sudo", "-n"));
                if (account.kind().equals("sudo-user")) {
                    sudo.addAll(List.of("-u", account.name()));
                }
                sudo.add("--");
                sudo.addAll(cmd);
                parent = new ProcessBuilder(sudo).redirectErrorStream(true)
                        .redirectOutput(work.resolve(name + ".console").toFile()).start();
            }
            case "winsw-virtual" -> installAndStartService(account.serviceId(), cmd);
            default -> throw new IllegalArgumentException(account.kind());
        }
        Matcher m = awaitLine(name, READY, Duration.ofSeconds(60));
        long pid = Long.parseLong(m.group(1));
        return new Launched(name, account, parent, pid, m.group(2), m.group(3), ProcessOracle.identity(pid), work);
    }

    /**
     * An application subject ({@code gateb.subject.AppSubject}) as a direct child under the harness account, with the
     * harness JVM's own class path and the given environment (database credentials are passed only by environment and
     * are never written to a record).
     */
    public Launched launchApp(String name, java.util.Map<String, String> env) throws IOException, InterruptedException {
        List<String> cmd = List.of(javaExe.toString(), "-cp", System.getProperty("java.class.path"), "gateb.subject.AppSubject",
                work.toString(), name);
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(work.resolve(name + ".console").toFile());
        pb.environment().putAll(env);
        Process parent = pb.start();
        Matcher m = awaitLine(name, READY, Duration.ofSeconds(120));
        long pid = Long.parseLong(m.group(1));
        return new Launched(name, Account.SELF, parent, pid, m.group(2), m.group(3), ProcessOracle.identity(pid), work);
    }

    /**
     * An application subject under another account (Proof 2 (f)): {@code sudo -n [-u user]} on Linux, a WinSW virtual
     * account on Windows. The class path must be readable by that account ({@code HostSetup.appClasspath}). The
     * environment is written to {@code <work>/<name>.env} (Java properties), never to a command line: on Linux the file is
     * then made readable by the target account only; on Windows it inherits the per-run work directory's ACL (Administrators,
     * SYSTEM, SERVICE, Users; disposable host). Values are scratch credentials of a scratch cluster.
     */
    public Launched launchApp(String name, Account account, java.util.Map<String, String> env, String classpath)
            throws IOException, InterruptedException {
        Path envFile = work.resolve(name + ".env");
        java.util.Properties props = new java.util.Properties();
        props.putAll(env);
        try (var out = Files.newOutputStream(envFile)) {
            props.store(out, "TEST-ONLY Gate B subject environment (scratch credentials; disposable host)");
        }
        List<String> cmd = new ArrayList<>(List.of(javaExe.toString(), "-cp", classpath, "gateb.subject.AppSubject",
                work.toString(), name, envFile.toString()));
        Process parent = null;
        switch (account.kind()) {
            case "self" -> parent = new ProcessBuilder(cmd).redirectErrorStream(true)
                    .redirectOutput(work.resolve(name + ".console").toFile()).start();
            case "sudo-root", "sudo-user" -> {
                String owner = account.kind().equals("sudo-user") ? account.name() : "root";
                run(List.of("sudo", "-n", "chown", owner, envFile.toString()));
                run(List.of("sudo", "-n", "chmod", "0600", envFile.toString()));
                List<String> sudo = new ArrayList<>(List.of("sudo", "-n"));
                if (account.kind().equals("sudo-user")) {
                    sudo.addAll(List.of("-u", account.name()));
                }
                sudo.add("--");
                sudo.addAll(cmd);
                parent = new ProcessBuilder(sudo).redirectErrorStream(true)
                        .redirectOutput(work.resolve(name + ".console").toFile()).start();
            }
            case "winsw-virtual" -> installAndStartService(account.serviceId(), cmd);
            default -> throw new IllegalArgumentException(account.kind());
        }
        Matcher m = awaitLine(name, READY, Duration.ofSeconds(120));
        long pid = Long.parseLong(m.group(1));
        return new Launched(name, account, parent, pid, m.group(2), m.group(3), ProcessOracle.identity(pid), work);
    }

    /** Writes a command for the subject and waits for its DONE line. */
    public String command(Launched s, String command, Duration timeout) throws IOException, InterruptedException {
        long before = lines(s.name).size();
        Path tmp = work.resolve(s.name + ".cmd.tmp");
        Files.writeString(tmp, command, StandardCharsets.UTF_8);
        Files.move(tmp, work.resolve(s.name + ".cmd"), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        long deadline = System.nanoTime() + timeout.toNanos();
        String verb = command.split(" ", 2)[0];
        while (System.nanoTime() - deadline < 0) {
            List<String> l = lines(s.name);
            for (int i = (int) before; i < l.size(); i++) {
                if (l.get(i).contains(" DONE " + verb)) {
                    return l.get(i);
                }
            }
            Thread.sleep(50);
        }
        throw new IOException("subject " + s.name + " did not answer '" + command + "' within " + timeout);
    }

    /**
     * An application subject's command ({@code gateb.subject.AppSubject}: {@code STARTED <n> <cmd>} then
     * {@code DONE <n> <verb> <result>}); returns the result text.
     */
    public String appCommand(Launched s, String command, Duration timeout) throws IOException, InterruptedException {
        int before = lines(s.name).size();
        send(s, command);
        long deadline = System.nanoTime() + timeout.toNanos();
        Pattern started = Pattern.compile("STARTED (\\d+) (.*)$");
        int n = -1;
        while (System.nanoTime() - deadline < 0) {
            List<String> l = lines(s.name);
            for (int i = before; i < l.size(); i++) {
                Matcher m = started.matcher(l.get(i));
                if (n < 0 && m.find() && m.group(2).equals(command)) {
                    n = Integer.parseInt(m.group(1));
                }
                if (n >= 0) {
                    Matcher d = Pattern.compile("DONE " + n + " \\S+ (.*)$").matcher(l.get(i));
                    if (d.find()) {
                        return d.group(1);
                    }
                }
            }
            Thread.sleep(50);
        }
        throw new IOException("subject " + s.name + " did not answer '" + command + "' within " + timeout);
    }

    /** Sends a command without waiting (exit, halt, hook-exit end the subject). */
    public void send(Launched s, String command) throws IOException {
        Path tmp = work.resolve(s.name + ".cmd.tmp");
        Files.writeString(tmp, command, StandardCharsets.UTF_8);
        Files.move(tmp, work.resolve(s.name + ".cmd"), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }

    /** First line of the subject's record matching {@code p}, waiting up to {@code timeout}. */
    public Matcher awaitLine(String name, Pattern p, Duration timeout) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() - deadline < 0) {
            for (String line : lines(name)) {
                Matcher m = p.matcher(line);
                if (m.find()) {
                    return m;
                }
            }
            Thread.sleep(50);
        }
        throw new IOException("subject " + name + " produced no line matching " + p + " within " + timeout
                + "; console: " + console(name));
    }

    public List<String> lines(String name) throws IOException {
        Path f = work.resolve(name + ".out");
        return Files.exists(f) ? Files.readAllLines(f, StandardCharsets.UTF_8) : List.of();
    }

    String console(String name) {
        try {
            Path f = work.resolve(name + ".console");
            return Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8).strip() : "(none)";
        } catch (IOException e) {
            return "(unreadable)";
        }
    }

    /** SIGKILL / TerminateProcess of the subject itself (never of the sudo or WinSW parent). */
    public void kill(Launched s) throws IOException {
        if (s.account.kind().startsWith("sudo") && !ProcessOracle.windows()) {
            run(List.of("sudo", "-n", "/bin/kill", "-KILL", Long.toString(s.pid)));
        } else {
            ProcessOracle.kill(s.pid);
        }
    }

    /**
     * Plan §4.5 exit confirmation: the parent's exit status (or the WinSW wrapper's record of the child's exit) and a
     * fresh OS enumeration showing the PID absent or reused by a different start. Returns the evidence, or empty if
     * exit could not be confirmed within the bound.
     */
    public Optional<String> confirmExit(Launched s, Duration bound) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + bound.toNanos();
        String parentStatus = null;
        while (System.nanoTime() - deadline < 0) {
            if (s.parent != null && parentStatus == null && s.parent.waitFor(100, TimeUnit.MILLISECONDS)) {
                parentStatus = "parent exit " + s.parent.exitValue();
            }
            if (s.parent == null && parentStatus == null) {
                parentStatus = winswExit(s).or(() -> winswChildGone(s)).orElse(null);
            }
            Optional<ProcessOracle.OsIdentity> now = ProcessOracle.identity(s.pid);
            boolean gone = now.isEmpty() || (s.osIdentityAtLaunch.isPresent()
                    && now.get().rawStart() != s.osIdentityAtLaunch.get().rawStart());
            if (gone && parentStatus != null) {
                return Optional.of(parentStatus + "; OS enumeration: " + (now.isEmpty() ? "pid absent" : "pid reused by another start"));
            }
            Thread.sleep(100);
        }
        return Optional.empty();
    }

    /**
     * Parent-side evidence for a WinSW subject that ended normally while its wrapper keeps the service RUNNING
     * (GAS-GB-PREP-009 harness defect, P2 points 3 and 4): the SCM's wrapper process is alive and its child list (CIM
     * {@code ParentProcessId}) no longer contains the subject's PID.
     */
    Optional<String> winswChildGone(Launched s) {
        if (!ProcessOracle.windows() || !s.account.kind().equals("winsw-virtual")) {
            return Optional.empty();
        }
        try {
            long wrapper = servicePid(s.account.serviceId());
            if (wrapper == 0) {
                return Optional.empty();
            }
            String children = run(List.of("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "(Get-CimInstance Win32_Process -Filter 'ParentProcessId=" + wrapper + "' | ForEach-Object { $_.ProcessId }) -join ','"));
            for (String c : children.strip().split(",")) {
                if (c.strip().equals(Long.toString(s.pid))) {
                    return Optional.empty();
                }
            }
            return Optional.of("SCM wrapper pid " + wrapper + " alive; its children [" + children.strip() + "] no longer include "
                    + s.pid + " (CIM parent enumeration)");
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** Diagnostics for an unconfirmed exit: the subject's READY records, the SCM view and the CIM view of the PID. */
    public String diagnoseExit(Launched s) {
        StringBuilder b = new StringBuilder();
        try {
            b.append("READY lines ").append(lines(s.name).stream().filter(l -> l.contains("READY")).toList());
        } catch (IOException e) {
            b.append("READY lines unreadable");
        }
        b.append("; osIdentityAtLaunch ").append(s.osIdentityAtLaunch.map(Object::toString).orElse("none"));
        try {
            b.append("; identity now ").append(ProcessOracle.identity(s.pid).map(Object::toString).orElse("none"));
        } catch (IOException e) {
            b.append("; identity now unreadable");
        }
        if (ProcessOracle.windows()) {
            try {
                if (s.account.kind().equals("winsw-virtual")) {
                    b.append("; sc queryex ").append(run(List.of("sc.exe", "queryex", s.account.serviceId())).replaceAll("\s+", " "));
                }
                b.append("; CIM ").append(run(List.of("powershell", "-NoProfile", "-NonInteractive", "-Command",
                        "Get-CimInstance Win32_Process -Filter 'ProcessId=" + s.pid + "' | ForEach-Object { \"$($_.Name) parent=$($_.ParentProcessId) created=$($_.CreationDate)\" }"))
                        .strip());
            } catch (IOException e) {
                b.append("; diagnostics failed: ").append(e.getMessage());
            }
        }
        return b.toString();
    }

    /**
     * P1 point 6 (Windows): after the subject's exit is confirmed, drops the harness's {@link Process} for it so its OS
     * handle is closed (by the JDK's cleaner once unreachable). Windows does not reuse a PID while any handle to the
     * exited process is open, so a held handle would make real PID reuse impossible (a harness artefact).
     */
    public void releaseParent(Launched s) throws InterruptedException {
        s.parent = null;
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(300);
        }
    }

    /** Independent liveness: the OS still shows the subject with its launch start time. */
    public boolean aliveByOs(Launched s) throws IOException {
        Optional<ProcessOracle.OsIdentity> now = ProcessOracle.identity(s.pid);
        return now.isPresent() && s.osIdentityAtLaunch.isPresent()
                && now.get().rawStart() == s.osIdentityAtLaunch.get().rawStart();
    }

    // ---- Windows virtual accounts through WinSW --------------------------------------------------------------------

    private void installAndStartService(String id, List<String> cmd) throws IOException {
        if (winsw == null) {
            throw new IOException("no pinned WinSW executable for a virtual-account subject");
        }
        Path dir = work.resolve("svc-" + id);
        Files.createDirectories(dir);
        Path exe = dir.resolve(id + ".exe");
        Files.copy(winsw, exe, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        StringBuilder args = new StringBuilder();
        for (String a : cmd.subList(1, cmd.size())) {
            args.append('"').append(a).append("\" ");
        }
        String xml = "<service>\n  <id>" + id + "</id>\n  <name>" + id + " (TEST-ONLY Gate B subject)</name>\n"
                + "  <description>TEST-ONLY Gate B subject; disposable host only</description>\n"
                + "  <executable>" + cmd.get(0) + "</executable>\n  <arguments>" + args.toString().strip() + "</arguments>\n"
                + "  <startmode>Manual</startmode>\n  <stoptimeout>5 sec</stoptimeout>\n  <logpath>" + dir + "</logpath>\n"
                + "  <log mode=\"append\"/>\n</service>\n";
        Files.writeString(dir.resolve(id + ".xml"), xml, StandardCharsets.UTF_8);
        run(List.of(exe.toString(), "install"));
        run(List.of("sc.exe", "config", id, "obj=", "NT SERVICE\\" + id));
        run(List.of("sc.exe", "start", id));
    }

    /**
     * Proof 1 (a), (g): a real Windows service through the pinned WinSW: automatic start, optional SCM restart-on-failure
     * actions, under a virtual account ({@code NT SERVICE\<id>}) or, when {@code virtualAccount} is false, the WinSW
     * default (LocalSystem). Started at once. Removal: {@link #removeService}.
     */
    public void installService(String id, List<String> cmd, boolean restartOnFailure, boolean virtualAccount) throws IOException {
        installService(id, cmd, restartOnFailure, virtualAccount, java.util.Map.of());
    }

    /** As above, with environment variables for the service's process (WinSW {@code <env>}; scratch values only). */
    public void installService(String id, List<String> cmd, boolean restartOnFailure, boolean virtualAccount,
                               java.util.Map<String, String> env) throws IOException {
        if (winsw == null) {
            throw new IOException("no pinned WinSW executable for a service");
        }
        Path dir = Files.createDirectories(work.resolve("svc-" + id));
        Path exe = dir.resolve(id + ".exe");
        Files.copy(winsw, exe, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        StringBuilder args = new StringBuilder();
        for (String a : cmd.subList(1, cmd.size())) {
            args.append('"').append(a).append("\" ");
        }
        String xml = "<service>\n  <id>" + id + "</id>\n  <name>" + id + " (TEST-ONLY Gate B service)</name>\n"
                + "  <description>TEST-ONLY Gate B service; disposable host only</description>\n"
                + "  <executable>" + cmd.get(0) + "</executable>\n  <arguments>" + args.toString().strip() + "</arguments>\n"
                + "  <startmode>Automatic</startmode>\n  <stoptimeout>5 sec</stoptimeout>\n  <logpath>" + dir + "</logpath>\n"
                + (restartOnFailure ? "  <onfailure action=\"restart\" delay=\"2 sec\"/>\n  <resetfailure>1 hour</resetfailure>\n" : "")
                + envXml(env) + "  <log mode=\"append\"/>\n</service>\n";
        Files.writeString(dir.resolve(id + ".xml"), xml, StandardCharsets.UTF_8);
        run(List.of(exe.toString(), "install"));
        if (virtualAccount) {
            run(List.of("sc.exe", "config", id, "obj=", "NT SERVICE\\" + id));
        }
        run(List.of("sc.exe", "start", id));
    }

    private static String envXml(java.util.Map<String, String> env) {
        StringBuilder b = new StringBuilder();
        env.forEach((k, v) -> b.append("  <env name=\"").append(k).append("\" value=\"").append(v.replace("&", "&amp;")
                .replace("\"", "&quot;").replace("<", "&lt;")).append("\"/>\n"));
        return b.toString();
    }

    /** The SCM's current PID of a service (0 when not running). */
    public static long servicePid(String id) throws IOException {
        Matcher m = Pattern.compile("PID\\s*:\\s*(\\d+)").matcher(run(List.of("sc.exe", "queryex", id)));
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }

    /** Stops and removes a service installed by {@link #installService} (cleanup). */
    public void removeService(String id) {
        Path exe = work.resolve("svc-" + id).resolve(id + ".exe");
        for (String verb : List.of("stop", "uninstall")) {
            try {
                run(List.of(exe.toString(), verb));
            } catch (IOException e) {
                System.err.println("cleanup: " + id + " " + verb + ": " + e.getMessage());
            }
        }
    }

    /** The WinSW wrapper's record of the child's exit, if present. */
    /**
     * For a service-launched subject the supervising parent is the Service Control Manager (through WinSW): its record
     * of the service as STOPPED, with the exit code, is the parent-side exit evidence (shakedown sd-20261201-03: the
     * WinSW log wording differs by version, so the log is not relied on).
     */
    Optional<String> winswExit(Launched s) throws IOException {
        String q;
        try {
            q = run(List.of("sc.exe", "queryex", s.account.serviceId()));
        } catch (IOException e) {
            return Optional.empty();
        }
        if (!q.matches("(?s).*STATE\\s*:\\s*1\\s+STOPPED.*")) {
            return Optional.empty();
        }
        Matcher m = Pattern.compile("WIN32_EXIT_CODE\\s*:\\s*(\\d+)").matcher(q);
        return Optional.of("SCM: service " + s.account.serviceId() + " STOPPED, WIN32_EXIT_CODE " + (m.find() ? m.group(1) : "?"));
    }

    /** Stops and removes a virtual-account subject's service (cleanup; the subject is already confirmed gone). */
    public void uninstall(Launched s) {
        if (!s.account.kind().equals("winsw-virtual")) {
            return;
        }
        Path exe = work.resolve("svc-" + s.account.serviceId()).resolve(s.account.serviceId() + ".exe");
        try {
            run(List.of(exe.toString(), "stop"));
        } catch (IOException ignored) {
            // already stopped
        }
        try {
            run(List.of(exe.toString(), "uninstall"));
        } catch (IOException e) {
            System.err.println("cleanup: could not uninstall " + s.account.serviceId() + ": " + e.getMessage());
        }
    }

    static String run(List<String> cmd) throws IOException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        p.getOutputStream().close();
        byte[] out = p.getInputStream().readAllBytes();
        try {
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("timed out: " + cmd);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
        String s = new String(out, StandardCharsets.UTF_8);
        if (p.exitValue() != 0) {
            throw new IOException(cmd.get(0) + " exited " + p.exitValue() + ": " + s.strip());
        }
        return s;
    }

    public static String runChecked(List<String> cmd) throws IOException {
        return run(cmd);
    }
}
