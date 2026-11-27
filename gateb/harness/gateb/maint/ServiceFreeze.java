package gateb.maint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY maintenance-tool prototype, contract §6.4 M-2 (freeze) and §6.5 X-3 (d) (unmask and enable). Persistent
 * across reboots and tool crashes: systemd units are disabled and masked; Windows services are set to start type
 * disabled with their recovery (restart) actions removed. Both are idempotent. Runs only on authorized test hosts
 * (AU-4) and only inside an AU-9 run.
 */
public interface ServiceFreeze {

    /** Freezes every named service; returns the recorded unit or service states after the action (M-2 receipt text). */
    List<String> freeze(List<String> services) throws IOException;

    /** Reverses the freeze (X-3 (d)); returns the states after the action. */
    List<String> unfreeze(List<String> services) throws IOException;

    /** Current state of each service, read-only (§6.6 actual-state recovery). */
    List<String> states(List<String> services) throws IOException;

    static ServiceFreeze forThisHost() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")
                ? new WindowsServices() : new SystemdUnits();
    }

    /** Runs a command; returns its combined output; throws on a non-zero exit unless {@code allowFailure}. */
    static String run(boolean allowFailure, String... command) throws IOException {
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

    /** Linux: {@code systemctl disable --now} then {@code mask} (masking also blocks Restart= and manual starts). */
    final class SystemdUnits implements ServiceFreeze {
        @Override
        public List<String> freeze(List<String> services) throws IOException {
            for (String u : services) {
                run(false, "systemctl", "disable", "--now", u);
                run(false, "systemctl", "mask", u);
            }
            return states(services);
        }

        @Override
        public List<String> unfreeze(List<String> services) throws IOException {
            for (String u : services) {
                run(false, "systemctl", "unmask", u);
                run(false, "systemctl", "enable", u);
            }
            return states(services);
        }

        @Override
        public List<String> states(List<String> services) throws IOException {
            List<String> out = new ArrayList<>();
            for (String u : services) {
                out.add(u + ": " + run(true, "systemctl", "show", "-p", "UnitFileState,ActiveState,SubState,Restart,MainPID", u)
                        .replace('\n', ' '));
            }
            return out;
        }
    }

    /** Windows (WinSW services): start type disabled, recovery actions removed, service stopped. */
    final class WindowsServices implements ServiceFreeze {
        @Override
        public List<String> freeze(List<String> services) throws IOException {
            for (String s : services) {
                run(false, "sc.exe", "config", s, "start=", "disabled");
                run(false, "sc.exe", "failure", s, "reset=", "0", "actions=", "");
                run(true, "sc.exe", "stop", s);
            }
            return states(services);
        }

        @Override
        public List<String> unfreeze(List<String> services) throws IOException {
            for (String s : services) {
                run(false, "sc.exe", "config", s, "start=", "auto");
                run(false, "sc.exe", "failure", s, "reset=", "86400", "actions=", "restart/10000");
            }
            return states(services);
        }

        @Override
        public List<String> states(List<String> services) throws IOException {
            List<String> out = new ArrayList<>();
            for (String s : services) {
                out.add(s + ": " + (run(true, "sc.exe", "qc", s) + " | " + run(true, "sc.exe", "qfailure", s) + " | "
                        + run(true, "sc.exe", "query", s)).replaceAll("\\s+", " "));
            }
            return out;
        }
    }
}
