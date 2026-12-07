package gateb.maint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY maintenance-tool prototype, contract §6.4 M-2 (freeze) and §6.5 X-3 (d) (unfreeze). Persistent across
 * reboots and tool crashes: systemd units are disabled (stopping them) and masked; Windows services are stopped, set to
 * start type disabled and have their recovery (restart) actions removed.
 * <p>
 * <b>Restoration restores the recorded pre-freeze configuration, never a fixed substitute</b> (GAS-GB-PREP-007
 * limitation 6). Before the first change, every service's configuration is recorded ({@link ServiceConfig}) in a
 * durable snapshot file, written once and atomically. A repeated M-2 (after a tool crash) reuses the unrestored
 * snapshot, so a frozen state is never recorded as the original. X-3 (d) re-applies each recorded value, reads the
 * configuration back and compares it field by field; any difference, or a missing or unreadable snapshot, fails
 * visibly ({@link RestorationFailedException}) and nothing is reported as restored. A configuration the tool cannot
 * record exactly refuses the freeze before anything changes. Runs only on authorized disposable test hosts (AU-4),
 * inside an AU-9 proof or a D4-38 shakedown run.
 */
public final class ServiceFreeze {

    /** X-3 (d) could not establish that the recorded configuration is back. */
    public static final class RestorationFailedException extends IOException {
        private static final long serialVersionUID = 1L;

        public RestorationFailedException(String message) {
            super(message);
        }
    }

    /** Running commands is abstracted so the restore logic can be exercised without a service manager. */
    public interface Shell {
        String run(boolean allowFailure, List<String> command) throws IOException;
    }

    public static final String SNAPSHOT = "service-freeze.snapshot";

    private final ServiceConfig.Platform platform;
    private final Shell shell;
    private final Path stateDirectory;

    public ServiceFreeze(ServiceConfig.Platform platform, Shell shell, Path stateDirectory) {
        this.platform = platform;
        this.shell = shell;
        this.stateDirectory = stateDirectory;
    }

    public static ServiceFreeze forThisHost(Path stateDirectory) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
        return new ServiceFreeze(windows ? ServiceConfig.Platform.WINDOWS : ServiceConfig.Platform.SYSTEMD,
                ServiceFreeze::exec, stateDirectory);
    }

    /**
     * D4-39 CW-3 (GB-IR-03, GAS-GB-PREP-011 (1)): how systemd units are excluded. MASK is the accepted M-2 action
     * ({@code systemctl mask}); it cannot mask a unit whose file is in {@code /etc/systemd/system} (the accepted
     * installer's layout). DROPIN is the CANDIDATE persistent equivalent that keeps that layout: a drop-in
     * {@code /etc/systemd/system/<unit>.d/zz-gas-maintenance-exclusion.conf} with an unsatisfiable
     * {@code ConditionPathExists} (no start by any trigger, restart policy or reboot) and {@code RefuseManualStart=yes},
     * removed first at X-3 (d). Not adopted: departing from "disable and mask" is an owner decision.
     */
    public enum LinuxExclusion { MASK, DROPIN }

    public static final String DROPIN_NAME = "zz-gas-maintenance-exclusion.conf";

    /** An absolute path that never exists on a test host; the condition can therefore never be met. */
    static final String DROPIN_CONDITION = "/nonexistent/gas-maintenance-exclusion-in-force";

    /** D4-40 FP-04 (D-3): MASK is adopted; DROPIN remains only as the labelled historical diagnostic (not adopted). */
    private static volatile LinuxExclusion linuxExclusion = "dropin-diagnostic".equals(System.getenv("GATEB_LINUX_EXCLUSION"))
            ? LinuxExclusion.DROPIN : LinuxExclusion.MASK;

    public static LinuxExclusion linuxExclusion() {
        return linuxExclusion;
    }

    public static void linuxExclusion(LinuxExclusion m) {
        linuxExclusion = m;
    }

    static String dropInText() {
        return "# TEST-ONLY Gate B CW-3 candidate: GAS maintenance exclusion (M-2). Removed by X-3 (d).\n"
                + "[Unit]\nConditionPathExists=" + DROPIN_CONDITION + "\nRefuseManualStart=yes\n";
    }

    static String dropInPath(String unit) {
        return "/etc/systemd/system/" + unit + (unit.contains(".") ? "" : ".service") + ".d/" + DROPIN_NAME;
    }

    private void writeDropIn(String unit) throws IOException {
        Path tmp = Files.createTempFile("gas-exclusion", ".conf");
        try {
            Files.writeString(tmp, dropInText(), StandardCharsets.UTF_8);
            shell.run(false, rootCommand(List.of("install", "-D", "-m", "0644", tmp.toString(), dropInPath(unit))));
        } finally {
            Files.deleteIfExists(tmp);
        }
        shell.run(false, List.of("systemctl", "daemon-reload"));
    }

    private void removeDropIn(String unit) throws IOException {
        shell.run(false, rootCommand(List.of("rm", "-f", dropInPath(unit))));
        shell.run(false, List.of("systemctl", "daemon-reload"));
    }

    /** True if the drop-in is in force for the unit, as systemd itself reports it. */
    private boolean dropInInForce(String unit) throws IOException {
        String show = shell.run(true, List.of("systemctl", "show", "-p", "DropInPaths,RefuseManualStart", unit));
        return show.contains(dropInPath(unit)) && show.contains("RefuseManualStart=yes");
    }

    private static List<String> rootCommand(List<String> command) {
        if ("root".equals(System.getProperty("user.name"))) {
            return command;
        }
        List<String> c = new ArrayList<>(List.of("sudo", "-n"));
        c.addAll(command);
        return c;
    }

    public Path snapshotFile() {
        return stateDirectory.resolve(SNAPSHOT);
    }

    /** The current configuration of one service, or a refusal. Read-only. */
    public ServiceConfig.Parsed capture(String service) throws IOException {
        if (platform == ServiceConfig.Platform.SYSTEMD) {
            String show = shell.run(true, List.of("systemctl", "show", "-p",
                    "UnitFileState,Restart,ActiveState,FragmentPath,DropInPaths", service));
            java.util.regex.Matcher fp = java.util.regex.Pattern.compile("(?m)^FragmentPath=(\\S+)$").matcher(show);
            String stat = fp.find() ? shell.run(true, List.of("stat", "-c", "%U:%G:%a", fp.group(1))).strip() : "";
            return ServiceConfig.parseSystemd(service, show + "\nFragmentStat=" + stat + "\n");
        }
        return ServiceConfig.parseWindows(service, shell.run(true, List.of("sc.exe", "qc", service)),
                shell.run(true, List.of("sc.exe", "qfailure", service)),
                shell.run(true, List.of("sc.exe", "qfailureflag", service)),
                shell.run(true, List.of("sc.exe", "query", service)));
    }

    /** The recorded pre-freeze snapshot, if one is pending restoration. */
    public Optional<List<ServiceConfig>> recorded() throws IOException {
        Path f = snapshotFile();
        if (!Files.isRegularFile(f)) {
            return Optional.empty();
        }
        List<ServiceConfig> out = new ArrayList<>();
        for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
            if (!line.isBlank() && !line.startsWith("#")) {
                out.add(ServiceConfig.decode(line));
            }
        }
        return Optional.of(out);
    }

    /** M-2. Records (once) and freezes; returns the recorded snapshot lines followed by the states after the action. */
    public List<String> freeze(List<String> services) throws IOException {
        List<ServiceConfig> snapshot = recorded().orElse(null);
        if (snapshot == null) {
            snapshot = new ArrayList<>();
            for (String s : services) {
                ServiceConfig.Parsed p = capture(s);
                if (!p.ok()) {
                    throw new IOException("M-2 refused before any change: " + p.refusal());
                }
                // D4-40 FP-04 (D-3): a unit whose file is a regular file in /etc/systemd/system (the former layout) cannot
                // be masked natively; refuse before any change rather than discover it half-frozen.
                String frag = p.config().values().getOrDefault("FragmentPath", "");
                if (platform == ServiceConfig.Platform.SYSTEMD && linuxExclusion == LinuxExclusion.MASK
                        && frag.startsWith("/etc/systemd/system/") && !"masked".equals(p.config().values().get("UnitFileState"))) {
                    throw new IOException("M-2 refused before any change: " + s + " is installed in the former layout ("
                            + frag + "); upgrade it to the vendor layout with the installer first");
                }
                snapshot.add(p.config());
            }
            writeAtomically(snapshot);
            interruptPoint("snapshot");
        } else if (!snapshot.stream().map(ServiceConfig::service).toList().equals(services)) {
            throw new IOException("M-2 refused: an unrestored snapshot for " + snapshot.stream().map(ServiceConfig::service)
                    .toList() + " exists; restore it (X-3) before freezing " + services);
        }
        for (String s : services) {
            if (platform == ServiceConfig.Platform.SYSTEMD) {
                if (linuxExclusion == LinuxExclusion.DROPIN) {
                    // Exclusion first (no start by any trigger from here on), then disable and stop.
                    writeDropIn(s);
                    shell.run(false, List.of("systemctl", "disable", "--now", s));
                } else {
                    shell.run(false, List.of("systemctl", "disable", "--now", s));
                    interruptPoint("disable:" + s);
                    shell.run(false, List.of("systemctl", "mask", s));
                    interruptPoint("mask:" + s);
                }
            } else {
                shell.run(false, List.of("sc.exe", "config", s, "start=", "disabled"));
                shell.run(false, List.of("sc.exe", "failure", s, "reset=", "0", "actions=", ""));
                shell.run(true, List.of("sc.exe", "stop", s));
                // "Stop services" (§6.4): wait, bounded, until the SCM reports the service STOPPED; M-4 verifies.
                for (int i = 0; i < 120; i++) {
                    if (shell.run(true, List.of("sc.exe", "query", s)).matches("(?s).*STATE\\s*:\\s*1\\s+STOPPED.*")) {
                        break;
                    }
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("interrupted while stopping " + s);
                    }
                }
            }
        }
        List<String> out = new ArrayList<>();
        snapshot.forEach(c -> out.add("recorded " + c.encode()));
        out.addAll(states(services));
        return out;
    }

    /**
     * X-3 (d). Re-applies the recorded configuration and verifies it. Returns the recorded and restored configurations;
     * throws {@link RestorationFailedException} if the snapshot is missing or any configured field differs afterwards.
     */
    public List<String> unfreeze(List<String> services) throws IOException {
        List<ServiceConfig> snapshot = recorded().orElseThrow(() -> new RestorationFailedException(
                "X-3 (d): no recorded pre-freeze configuration at " + snapshotFile() + "; nothing restored"));
        if (!snapshot.stream().map(ServiceConfig::service).toList().equals(services)) {
            throw new RestorationFailedException("X-3 (d): the recorded snapshot covers " + snapshot.stream()
                    .map(ServiceConfig::service).toList() + ", not " + services + "; nothing restored");
        }
        for (ServiceConfig c : snapshot) {
            if (platform == ServiceConfig.Platform.SYSTEMD && linuxExclusion == LinuxExclusion.DROPIN) {
                removeDropIn(c.service()); // before the recorded state is re-applied (a recorded start would be skipped)
            }
            for (List<String> cmd : c.restoreCommands()) {
                shell.run(false, cmd);
                interruptPoint("restore:" + cmd.get(1) + ":" + c.service());
            }
        }
        List<String> out = new ArrayList<>();
        List<String> differences = new ArrayList<>();
        for (ServiceConfig c : snapshot) {
            ServiceConfig.Parsed now = capture(c.service());
            if (!now.ok()) {
                differences.add(c.service() + ": configuration unreadable after restoration: " + now.refusal());
                continue;
            }
            c.differenceFrom(now.config()).ifPresent(differences::add);
            out.add("recorded " + c.encode());
            out.add("restored " + now.config().encode());
        }
        if (!differences.isEmpty()) {
            throw new RestorationFailedException("X-3 (d): restoration not established: " + differences
                    + "; the snapshot is kept at " + snapshotFile());
        }
        Files.move(snapshotFile(), stateDirectory.resolve(SNAPSHOT + ".restored-" + Instant.now().toEpochMilli()),
                StandardCopyOption.ATOMIC_MOVE);
        return out;
    }

    /**
     * M-4 verification (contract §6.4: "anything unverifiable means refuse"): empty when the service is frozen — systemd:
     * masked and not active; Windows: start disabled, no failure (restart) actions, STOPPED — otherwise the reason it
     * could still run or be restarted.
     */
    public Optional<String> notFrozen(String service) throws IOException {
        ServiceConfig.Parsed p = capture(service);
        if (!p.ok()) {
            return Optional.of(p.refusal());
        }
        ServiceConfig c = p.config();
        if (platform == ServiceConfig.Platform.SYSTEMD) {
            String state = c.values().get("UnitFileState");
            boolean inactive = c.runningState().equals("inactive") || c.runningState().equals("failed");
            if (linuxExclusion == LinuxExclusion.DROPIN) {
                boolean inForce = dropInInForce(service);
                return inForce && !"enabled".equals(state) && inactive ? Optional.empty()
                        : Optional.of(service + " exclusion drop-in in force=" + inForce + " UnitFileState=" + state
                        + " ActiveState=" + c.runningState() + " Restart=" + c.values().get("Restart"));
            }
            return "masked".equals(state) && inactive ? Optional.empty()
                    : Optional.of(service + " UnitFileState=" + state + " ActiveState=" + c.runningState() + " Restart=" + c.values().get("Restart"));
        }
        boolean ok = "disabled".equals(c.values().get("start")) && c.actions().isEmpty() && "STOPPED".equals(c.runningState());
        return ok ? Optional.empty() : Optional.of(service + " start=" + c.values().get("start") + " failureActions=" + c.actions()
                + " state=" + c.runningState());
    }

    /** Current state of each service, read-only (§6.6 actual-state recovery). */
    public List<String> states(List<String> services) throws IOException {
        List<String> out = new ArrayList<>();
        for (String s : services) {
            ServiceConfig.Parsed p = capture(s);
            out.add(p.ok() ? p.config().encode() : s + ": " + p.refusal());
        }
        return out;
    }

    private void writeAtomically(List<ServiceConfig> snapshot) throws IOException {
        Files.createDirectories(stateDirectory);
        StringBuilder b = new StringBuilder("# TEST-ONLY M-2 pre-freeze service configuration (GAS-GB-PREP-007 6)\n");
        snapshot.forEach(c -> b.append(c.encode()).append('\n'));
        Path tmp = stateDirectory.resolve(SNAPSHOT + ".tmp");
        Files.writeString(tmp, b.toString(), StandardCharsets.UTF_8);
        Files.move(tmp, snapshotFile(), StandardCopyOption.ATOMIC_MOVE);
    }

    /**
     * TEST-ONLY D4-40 FP-12 seam (persistent-VM schedules only, never a hosted proof): with
     * {@code GATEB_FREEZE_TEST_INTERRUPT_AFTER=<point>} the JVM halts (status 99) right after that point, leaving the
     * service manager exactly as an interrupted tool would. Points: {@code snapshot}, {@code disable:<unit>},
     * {@code mask:<unit>}, {@code restore:<verb>:<unit>}.
     */
    static void interruptPoint(String point) {
        if (point.equals(System.getenv("GATEB_FREEZE_TEST_INTERRUPT_AFTER"))) {
            System.out.println("TEST-ONLY: interrupted after " + point);
            System.out.flush();
            Runtime.getRuntime().halt(99);
        }
    }

    /** Runs a command; returns its combined output; throws on a non-zero exit unless {@code allowFailure}. */
    static String exec(boolean allowFailure, List<String> command) throws IOException {
        if (!command.isEmpty() && command.get(0).equals("systemctl") && command.size() > 1 && !command.get(1).equals("show")
                && !"root".equals(System.getProperty("user.name"))) {
            // The tool runs with administrative OS rights (contract §6.4); a non-root harness account obtains them by sudo.
            List<String> elevated = new ArrayList<>(List.of("sudo", "-n"));
            elevated.addAll(command);
            command = elevated;
        }
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        try {
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("timed out: " + String.join(" ", command));
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            if (p.exitValue() != 0 && !allowFailure) {
                throw new IOException(String.join(" ", command) + " exited " + p.exitValue() + ": " + out);
            }
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }
}
