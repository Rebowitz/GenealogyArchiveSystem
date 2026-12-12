package gateb.identity;

import gateb.guard.PersistentGuard;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-41 CP-06 / owner approval D-8: process identity across a guest restart on the owner-hosted persistent
 * VMs ({@code gateb/vm/README.md} Step 8). <b>Refuses unless the separate persistent-preparation authority covers this
 * guest, schedule {@code D-8-identity} and operation {@code record}</b> ({@link PersistentGuard}; AU-9 never applies).
 * Results are labelled {@value PersistentGuard#CLASSIFICATION}. Nothing here runs a hosted case.
 * <p>
 * Usage: {@code VmIdentityRecord before-reboot|after-reboot <repo> <state-dir> <records> <guest> <scenario>} with
 * scenario {@code reboot}, {@code guest-restart}, {@code os-update}, {@code clean-clone} or {@code identity-negative}.
 * <p>
 * {@code before-reboot} starts an {@code idle} subject under each account of the exact account matrix, reads each
 * subject's adopted identity, and writes durably (fsync, atomic rename) {@code identity-tokens.txt}: a header binding the
 * scenario, guest, account matrix, boot identity and machine digest, then one {@code account pid identity} per line.
 * <p>
 * {@code after-reboot} requires a COMPLETE positive observation; zero UNSAFE markers is never sufficient. PASS needs:
 * the same scenario and guest; the exact account matrix with one valid, parsed, same-platform, PID-bound token each;
 * readable boot identities and machine digests; the scenario's host expectation (unchanged machine for reboot,
 * guest-restart and os-update; a changed machine for clean-clone and identity-negative); a changed boot; every
 * classification of every old token by every observer ABSENT or DIFFERENT; a fresh live control reading SAME and the
 * same subject reading ABSENT or DIFFERENT after its confirmed exit; and, for every token, an attributable PID reuse
 * that never reads SAME. A SAME for an old token is UNSAFE (FAIL). A missing, unreadable or REFUSE observation, an
 * unexpected host, an unchanged boot or an exhausted reuse budget is INCONCLUSIVE. Spawned processes are bounded in
 * lifetime and number and are terminated through their own Process objects.
 * <p>
 * Exit status: 0 PASS, 1 FAIL, 2 INCONCLUSIVE, 3 refused by the guard.
 */
public final class VmIdentityRecord {

    private static final Pattern OSID = Pattern.compile("OSID (present identity=(\\S+)|unavailable reason=(\\S+))");
    private static final Pattern ADOPTED = Pattern.compile("ADOPTED class=(\\S+) ms=(\\S+) detail=(\\S+)");
    static final List<String> SCENARIOS = List.of("reboot", "guest-restart", "os-update", "clean-clone", "identity-negative");
    /** Bounds on PID cycling: wall time and number of spawned processes per token. */
    static final Duration REUSE_TIME = Duration.ofMinutes(20);
    static final int REUSE_SPAWNS = 200_000;

    private VmIdentityRecord() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 6 || !SCENARIOS.contains(args[5]) || !(args[0].equals("before-reboot") || args[0].equals("after-reboot"))) {
            System.err.println("usage: VmIdentityRecord before-reboot|after-reboot <repo> <state-dir> <records> <guest> " + SCENARIOS);
            System.exit(64);
        }
        Path repo = Path.of(args[1]).toAbsolutePath();
        String guest = args[4];
        String scenario = args[5];
        PersistentGuard.Verdict admitted = PersistentRequests.admit(repo, "D-8-identity", "record", guest, false, null);
        String mode = args[0];
        Path state = Path.of(args[2]);
        Path records = Path.of(args[3]);
        // D4-44 CP-02: the records lie in the admitted attempt directory; the attempt ends with STATUS after the last phase.
        PersistentRequests.requireInAttempt(admitted, records);
        Files.createDirectories(state);
        HostSetup host = new HostSetup();
        Path classes = host.subjectClasses(repo.resolve("gateb/target/classes"));
        Path work = host.workDirectory();
        String winsw = System.getenv("GATEB_WINSW");
        Launcher launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
        List<Account> accounts;
        if (host.windows()) {
            accounts = List.of(Account.windowsWeb(), Account.windowsWorker(), Account.SELF);
        } else {
            host.linuxServiceUser();
            accounts = List.of(Account.linuxUser(HostSetup.LINUX_SERVICE_USER), Account.linuxRoot());
        }
        String matrix = String.join(",", accounts.stream().map(Account::name).toList());
        String boot = bootIdentity(host.windows());
        String machine = machine();
        record(records, "LABEL=" + PersistentGuard.CLASSIFICATION.replace(' ', '_') + " EVENT=" + mode + "-authority " + PersistentRequests.admissionLine(admitted));
        record(records, "LABEL=" + PersistentGuard.CLASSIFICATION.replace(' ', '_') + " EVENT=" + mode + " SCENARIO=" + scenario
                + " GUEST=" + guest + " BOOT=" + boot + " MACHINE=" + machine + " CONTEXT="
                + (host.windows() ? "windows" : OsProcessIdentity.linuxContextReport().replace(' ', '_')));
        Path tokens = state.resolve("identity-tokens.txt");
        if (mode.equals("before-reboot")) {
            List<String> lines = new ArrayList<>(List.of("SCENARIO=" + scenario, "GUEST=" + guest, "ACCOUNTS=" + matrix,
                    "BOOT=" + boot, "MACHINE=" + machine));
            int i = 0;
            for (Account a : accounts) {
                var s = launcher.launch("vm-id-subject-" + (++i), a, "idle");
                Matcher m = launcher.awaitLine(s.name, OSID, Duration.ofSeconds(90));
                String id = m.group(2) == null ? "unavailable:" + m.group(3) : m.group(2);
                lines.add(a.name() + " " + s.pid + " " + id);
                record(records, "EVENT=before-reboot ACCOUNT=" + a.name() + " PID=" + s.pid + " IDENTITY=" + id);
            }
            writeDurably(tokens, String.join("\n", lines) + "\n");
            System.out.println("Recorded " + accounts.size() + " ownership tokens in " + tokens + "; the subjects stay running. "
                    + "Perform the '" + scenario + "' event now.");
            return;
        }
        List<String> problems = new ArrayList<>();
        List<String> inconclusive = new ArrayList<>();
        List<String> stored = Files.isRegularFile(tokens) ? Files.readAllLines(tokens, StandardCharsets.UTF_8) : List.of();
        Map<String, String> header = new LinkedHashMap<>();
        List<String[]> tokenLines = new ArrayList<>();
        for (String l : stored) {
            if (l.matches("[A-Z]+=.*")) {
                header.put(l.substring(0, l.indexOf('=')), l.substring(l.indexOf('=') + 1));
            } else if (!l.isBlank()) {
                tokenLines.add(l.split(" ", 3));
            }
        }
        expect(header, "SCENARIO", scenario, problems);
        expect(header, "GUEST", guest, problems);
        expect(header, "ACCOUNTS", matrix, problems);
        boolean sameMachine = machine.equals(header.get("MACHINE"));
        boolean hostChangeExpected = scenario.equals("clean-clone") || scenario.equals("identity-negative");
        if (machine.startsWith("refused") || machine.startsWith("unreadable") || header.getOrDefault("MACHINE", "").startsWith("unreadable")) {
            inconclusive.add("machine identity unreadable (" + header.get("MACHINE") + " -> " + machine + ")");
        } else if (sameMachine == hostChangeExpected) {
            (hostChangeExpected ? problems : inconclusive).add("machine digest " + (sameMachine ? "unchanged" : "changed")
                    + " for scenario " + scenario + " (" + header.get("MACHINE") + " -> " + machine + ")");
        }
        if (boot.startsWith("unreadable") || header.getOrDefault("BOOT", "unreadable").startsWith("unreadable")) {
            inconclusive.add("boot identity unreadable");
        } else if (boot.equals(header.get("BOOT"))) {
            inconclusive.add("boot identity unchanged: the " + scenario + " event did not occur");
        }
        if (tokenLines.size() != accounts.size()) {
            inconclusive.add("token file holds " + tokenLines.size() + " tokens for " + accounts.size() + " accounts");
        }
        int i = 0;
        long spawned = 0;
        for (String[] f : tokenLines) {
            if (f.length != 3) {
                inconclusive.add("malformed token line " + String.join(" ", f));
                continue;
            }
            var parsed = ProcessIdentityToken.parse(f[2]);
            if (!(parsed instanceof ProcessIdentityToken.Valid v) || !v.token().canonical().contains(";pid=" + f[1] + ";")
                    || host.windows() != (v.token() instanceof ProcessIdentityToken.Windows)) {
                inconclusive.add("token of " + f[0] + " missing, malformed or not bound to its PID: " + f[2]);
                continue;
            }
            for (Account obs : accounts) {
                String c = classify(launcher, obs, Long.parseLong(f[1]), f[2], "vm-id-obs-" + (++i));
                boolean unsafe = c.startsWith("class=SAME");
                record(records, "EVENT=after-reboot TOKEN_OF=" + f[0] + " PID=" + f[1] + " OBSERVER=" + obs.name() + " " + c
                        + (unsafe ? " UNSAFE" : ""));
                if (unsafe) {
                    problems.add("old token of " + f[0] + " read SAME by " + obs.name());
                } else if (!c.startsWith("class=ABSENT") && !c.startsWith("class=DIFFERENT")) {
                    inconclusive.add("old token of " + f[0] + " by " + obs.name() + ": " + c);
                }
            }
            Reuse reuse = cyclePid(Long.parseLong(f[1]), host.windows());
            spawned += reuse.spawned();
            if (reuse.process() != null) {
                try {
                    String c = classify(launcher, Account.SELF, Long.parseLong(f[1]), f[2], "vm-id-reuse-" + (++i));
                    boolean unsafe = c.startsWith("class=SAME");
                    record(records, "EVENT=after-reboot-pid-reuse TOKEN_OF=" + f[0] + " PID=" + f[1] + " REUSED_BY_NEW_PROCESS "
                            + c + (unsafe ? " UNSAFE" : "") + " SPAWNED=" + reuse.spawned());
                    if (unsafe) {
                        problems.add("reused PID " + f[1] + " read SAME for the token of " + f[0]);
                    } else if (!c.startsWith("class=DIFFERENT") && !c.startsWith("class=ABSENT")) {
                        inconclusive.add("reused PID " + f[1] + ": " + c);
                    }
                } finally {
                    reuse.process().destroyForcibly();
                    reuse.process().waitFor();
                }
            } else {
                record(records, "EVENT=after-reboot-pid-reuse TOKEN_OF=" + f[0] + " PID=" + f[1] + " REUSE_NOT_ACHIEVED_WITHIN_BOUND SPAWNED="
                        + reuse.spawned());
                inconclusive.add("PID " + f[1] + " not reused within " + REUSE_TIME.toMinutes() + " min / " + REUSE_SPAWNS + " processes");
            }
        }
        // Fresh live and exit controls on this boot.
        var live = launcher.launch("vm-id-live-control", Account.SELF, "idle");
        Matcher lm = launcher.awaitLine(live.name, OSID, Duration.ofSeconds(90));
        if (lm.group(2) == null) {
            inconclusive.add("fresh live control identity unavailable: " + lm.group(3));
        } else {
            String c = classify(launcher, Account.SELF, live.pid, lm.group(2), "vm-id-live-obs");
            record(records, "EVENT=after-reboot-live-control PID=" + live.pid + " " + c);
            if (!c.startsWith("class=SAME")) {
                problems.add("fresh live control read " + c + " (a live owner must read SAME)");
            }
            launcher.kill(live);
            Optional<String> exit = launcher.confirmExit(live, Duration.ofSeconds(60));
            String e = classify(launcher, Account.SELF, live.pid, lm.group(2), "vm-id-exit-obs");
            record(records, "EVENT=after-reboot-exit-control PID=" + live.pid + " EXIT=" + exit.orElse("confirmed").replace(' ', '_') + " " + e);
            if (exit.isPresent()) {
                inconclusive.add("fresh control exit not confirmed: " + exit.get());
            } else if (!e.startsWith("class=ABSENT") && !e.startsWith("class=DIFFERENT")) {
                problems.add("exited control read " + e);
            }
        }
        String verdict = !problems.isEmpty() ? "FAIL" : !inconclusive.isEmpty() ? "INCONCLUSIVE" : "PASS";
        record(records, "VERDICT=" + verdict + " SCENARIO=" + scenario + " SPAWNED=" + spawned + " PROBLEMS=" + problems.toString().replace(' ', '_')
                + " INCONCLUSIVE=" + inconclusive.toString().replace(' ', '_'));
        host.cleanup();
        PersistentRequests.closeAttempt(admitted, verdict.equals("PASS") ? "COMPLETE" : verdict.equals("FAIL") ? "FAILED" : "INCONCLUSIVE");
        System.exit(verdict.equals("PASS") ? 0 : verdict.equals("FAIL") ? 1 : 2);
    }

    private static void expect(Map<String, String> header, String key, String want, List<String> problems) {
        if (!want.equals(header.get(key))) {
            problems.add(key + " recorded '" + header.get(key) + "', now '" + want + "' (not the same scenario binding)");
        }
    }

    private static String classify(Launcher l, Account obs, long pid, String identity, String name) throws Exception {
        var o = l.launch(name, obs, "observe", Long.toString(pid), "1970-01-01T00:00:00Z", identity.startsWith("unavailable") ? "none" : identity);
        try {
            Matcher m = l.awaitLine(o.name, ADOPTED, Duration.ofSeconds(120));
            return "class=" + m.group(1) + " detail=" + m.group(3);
        } catch (IOException | RuntimeException e) {
            return "UNREADABLE " + e.getClass().getSimpleName();
        } finally {
            l.confirmExit(o, Duration.ofSeconds(60));
            l.uninstall(o);
        }
    }

    record Reuse(Process process, long spawned) {
    }

    /** Spawns short-lived processes (each destroyed through its own Process object) until {@code pid} is reused. */
    static Reuse cyclePid(long pid, boolean windows) throws Exception {
        long deadline = System.nanoTime() + REUSE_TIME.toNanos();
        long n = 0;
        while (System.nanoTime() - deadline < 0 && n < REUSE_SPAWNS) {
            Process p = windows ? new ProcessBuilder("cmd.exe", "/c", "set /p x=").start() : new ProcessBuilder("sleep", "600").start();
            n++;
            if (p.pid() == pid) {
                return new Reuse(p, n);
            }
            p.destroyForcibly();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
                throw new IOException("a cycling process did not end within 30 s");
            }
        }
        return new Reuse(null, n);
    }

    private static String bootIdentity(boolean windows) {
        try {
            if (windows) {
                Process p = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0",
                        "powershell.exe").toString(), "-NoProfile", "-Command", "(Get-CimInstance Win32_OperatingSystem).LastBootUpTime.ToUniversalTime().ToString('o')")
                        .redirectErrorStream(true).start();
                if (!p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    return "unreadable:timeout";
                }
                String v = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
                return v.matches("[0-9T:.\\-+Z]{10,40}") ? "lastboot:" + v : "unreadable:" + v.replace(' ', '_');
            }
            String b = Files.readString(Path.of("/proc/sys/kernel/random/boot_id")).strip();
            return ProcessIdentityToken.BOOT_ID.matcher(b).matches() ? "boot_id:" + b : "unreadable:malformed";
        } catch (Exception e) {
            return "unreadable:" + e.getClass().getSimpleName();
        }
    }

    private static String machine() {
        try {
            MachineIdentifier.Result r = MachineIdentifier.read();
            return r instanceof MachineIdentifier.Valid v ? "sha256:" + PersistentGuard.sha256(v.value().getBytes(StandardCharsets.UTF_8)) : "refused";
        } catch (Exception e) {
            return "unreadable";
        }
    }

    /** Durable write: temporary file, fsync, atomic rename. */
    static void writeDurably(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (FileChannel ch = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ch.write(ByteBuffer.wrap(content.getBytes(StandardCharsets.UTF_8)));
            ch.force(true);
        }
        Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Durable append with wall and monotonic time. */
    static void record(Path records, String line) throws IOException {
        String l = line + " AT=" + Instant.now() + " MONO_NS=" + System.nanoTime() + "\n";
        try (FileChannel ch = FileChannel.open(records, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
            ch.write(ByteBuffer.wrap(l.getBytes(StandardCharsets.UTF_8)));
            ch.force(true);
        }
        System.out.print(l);
    }
}
