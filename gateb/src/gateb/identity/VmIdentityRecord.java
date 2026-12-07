package gateb.identity;

import gateb.guard.Au9Guard;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-40 FP-12 / owner approval D-8: process identity across a REBOOT on the owner-hosted persistent VMs
 * ({@code gateb/vm/README.md} Step 8). <b>Refuses unless the execution authority is recorded</b> (the AU-9 guard, as
 * {@link VmVhRecord}); persistent VM provisioning and execution are NOT authorized by D4-40. Nothing here runs a
 * hosted case.
 * <p>
 * {@code before-reboot <repo> <state-dir> <records>}: starts an {@code idle} subject under each account of the plan's
 * environment, reads each subject's adopted OS-native identity (its own OSID line), writes the durable token file
 * {@code <state-dir>/identity-tokens.txt} (one {@code account pid identity} per line, the recorded ownership tokens) and
 * appends to {@code <records>} the boot identity (Linux boot id; Windows last boot time), the machine identifier's
 * SHA-256 prefix and the observation context. The subjects are left running into the reboot.
 * <p>
 * {@code after-reboot <repo> <state-dir> <records>}: re-reads the boot identity and machine identifier (unchanged host,
 * changed boot expected), classifies every stored token from a fresh JVM under each account (expected: never SAME;
 * Linux ABSENT because the recorded boot ended; Windows ABSENT or DIFFERENT), then cycles PIDs (bounded) until a stored
 * PID is reused by a new process and classifies that token again (a reused PID must never read SAME), and appends
 * every observation. A SAME for an old token is recorded as {@code UNSAFE}.
 */
public final class VmIdentityRecord {

    private static final Pattern OSID = Pattern.compile("OSID (present identity=(\\S+)|unavailable reason=(\\S+))");
    private static final Pattern ADOPTED = Pattern.compile("ADOPTED class=(\\S+) ms=(\\S+) detail=(\\S+)");

    private VmIdentityRecord() {
    }

    public static void main(String[] args) throws Exception {
        Path repo = Path.of(args[1]).toAbsolutePath();
        Au9Guard.requireAuthorized(repo);
        String mode = args[0];
        Path state = Path.of(args[2]);
        Path records = Path.of(args[3]);
        Files.createDirectories(state);
        HostSetup host = new HostSetup();
        Path classes = host.subjectClasses(repo.resolve("gateb/target/classes"));
        Path work = host.workDirectory();
        String winsw = System.getenv("GATEB_WINSW");
        Launcher launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
        List<Account> accounts;
        if (host.windows()) {
            accounts = List.of(Account.windowsVirtual("GasGatebVmIdA"), Account.windowsVirtual("GasGatebVmIdB"), Account.SELF);
        } else {
            host.linuxServiceUser();
            accounts = List.of(Account.linuxUser(HostSetup.LINUX_SERVICE_USER), Account.linuxRoot());
        }
        record(records, "EVENT=" + mode + " BOOT=" + bootIdentity(host.windows()) + " MACHINE=" + machine() + " CONTEXT="
                + (host.windows() ? "windows" : OsProcessIdentity.linuxContextReport().replace(' ', '_')));
        Path tokens = state.resolve("identity-tokens.txt");
        if (mode.equals("before-reboot")) {
            List<String> lines = new ArrayList<>();
            int i = 0;
            for (Account a : accounts) {
                var s = launcher.launch("vm-id-subject-" + (++i), a, "idle");
                Matcher m = launcher.awaitLine(s.name, OSID, Duration.ofSeconds(90));
                String id = m.group(2) == null ? "unavailable:" + m.group(3) : m.group(2);
                lines.add(a.name() + " " + s.pid + " " + id);
                record(records, "EVENT=before-reboot ACCOUNT=" + a.name() + " PID=" + s.pid + " IDENTITY=" + id);
            }
            Files.write(tokens, lines, StandardCharsets.UTF_8);
            System.out.println("Recorded " + lines.size() + " ownership tokens in " + tokens + "; the subjects stay running. Reboot now.");
            return;
        }
        List<String> stored = Files.readAllLines(tokens, StandardCharsets.UTF_8);
        int i = 0;
        for (String line : stored) {
            String[] f = line.split(" ", 3);
            for (Account obs : accounts) {
                String c = classify(launcher, obs, Long.parseLong(f[1]), f[2], "vm-id-obs-" + (++i));
                record(records, "EVENT=after-reboot TOKEN_OF=" + f[0] + " PID=" + f[1] + " OBSERVER=" + obs.name() + " " + c
                        + (c.startsWith("class=SAME") ? " UNSAFE" : ""));
            }
            Optional<Long> reused = cyclePid(Long.parseLong(f[1]), host.windows(), Duration.ofMinutes(20));
            if (reused.isPresent()) {
                String c = classify(launcher, Account.SELF, Long.parseLong(f[1]), f[2], "vm-id-reuse-" + (++i));
                record(records, "EVENT=after-reboot-pid-reuse TOKEN_OF=" + f[0] + " PID=" + f[1] + " REUSED_BY_NEW_PROCESS " + c
                        + (c.startsWith("class=SAME") ? " UNSAFE" : ""));
                ProcessHandle.of(reused.get()).ifPresent(ProcessHandle::destroyForcibly);
            } else {
                record(records, "EVENT=after-reboot-pid-reuse TOKEN_OF=" + f[0] + " PID=" + f[1] + " REUSE_NOT_ACHIEVED_WITHIN_BOUND");
            }
        }
        host.cleanup();
    }

    private static String classify(Launcher l, Account obs, long pid, String identity, String name) throws Exception {
        var o = l.launch(name, obs, "observe", Long.toString(pid), "1970-01-01T00:00:00Z", identity.startsWith("unavailable") ? "none" : identity);
        Matcher m = l.awaitLine(o.name, ADOPTED, Duration.ofSeconds(120));
        l.confirmExit(o, Duration.ofSeconds(60));
        l.uninstall(o);
        return "class=" + m.group(1) + " detail=" + m.group(3);
    }

    private static Optional<Long> cyclePid(long pid, boolean windows, Duration bound) throws Exception {
        long deadline = System.nanoTime() + bound.toNanos();
        while (System.nanoTime() - deadline < 0) {
            Process p = windows ? new ProcessBuilder("cmd.exe", "/c", "set /p x=").start() : new ProcessBuilder("sleep", "600").start();
            if (p.pid() == pid) {
                return Optional.of(pid);
            }
            p.destroyForcibly();
            p.waitFor();
        }
        return Optional.empty();
    }

    private static String bootIdentity(boolean windows) {
        try {
            if (windows) {
                Process p = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0",
                        "powershell.exe").toString(), "-NoProfile", "-Command", "(Get-CimInstance Win32_OperatingSystem).LastBootUpTime.ToUniversalTime().ToString('o')")
                        .redirectErrorStream(true).start();
                return "lastboot:" + new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            }
            return "boot_id:" + Files.readString(Path.of("/proc/sys/kernel/random/boot_id")).strip();
        } catch (Exception e) {
            return "unreadable:" + e.getClass().getSimpleName();
        }
    }

    private static String machine() {
        try {
            MachineIdentifier.Result r = MachineIdentifier.read();
            return r instanceof MachineIdentifier.Valid v ? "sha256:" + VmVhRecord.sha(v.value()) : "refused";
        } catch (Exception e) {
            return "unreadable";
        }
    }

    private static void record(Path records, String line) throws Exception {
        String l = line + " AT=" + Instant.now() + "\n";
        Files.writeString(records, l, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        System.out.print(l);
    }
}
