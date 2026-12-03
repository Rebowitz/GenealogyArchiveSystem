package gateb.maint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY maintenance-tool prototype, M-4 for legacy builds without a fence (contract §6.4, §7.7): every live process
 * whose command line carries a configured legacy launch-artifact marker is reported, and so is every Java process whose
 * command line cannot be read (unverifiable means refuse). Linux: {@code ProcessHandle} (procfs). Windows: the CIM
 * process list read with the tool's administrative rights ({@code Win32_Process}), since another account's command line
 * is not readable through {@code ProcessHandle} there. Read-only.
 */
public final class LegacyProcesses {

    private LegacyProcesses() {
    }

    public static List<String> scan(List<String> markers) {
        List<String> out = new ArrayList<>();
        long self = ProcessHandle.current().pid();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            String list;
            try {
                Process p = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command",
                        "Get-CimInstance Win32_Process | ForEach-Object { \"$($_.ProcessId)`t$($_.Name)`t$($_.CommandLine)\" }")
                        .redirectErrorStream(true).start();
                p.getOutputStream().close();
                list = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (!p.waitFor(60, TimeUnit.SECONDS) || p.exitValue() != 0) {
                    return List.of("process list unreadable (CIM query failed)");
                }
            } catch (IOException | InterruptedException e) {
                return List.of("process list unreadable: " + e);
            }
            for (String line : list.split("\\R")) {
                String[] f = line.split("\t", 3);
                if (f.length < 2 || f[0].isBlank() || f[0].strip().equals(Long.toString(self))) {
                    continue;
                }
                String name = f[1].strip().toLowerCase(Locale.ROOT);
                String cl = f.length > 2 ? f[2].strip() : "";
                classify(out, f[0].strip(), name.startsWith("java"), cl.isEmpty() ? null : cl, markers);
            }
            return out;
        }
        ProcessHandle.allProcesses().forEach(ph -> {
            if (ph.pid() == self) {
                return;
            }
            var info = ph.info();
            String cmd = info.command().orElse("");
            classify(out, Long.toString(ph.pid()), cmd.endsWith("/java") || cmd.endsWith("java"), info.commandLine().orElse(null), markers);
        });
        return out;
    }

    private static void classify(List<String> out, String pid, boolean java, String commandLine, List<String> markers) {
        if (commandLine == null) {
            if (java) {
                out.add("pid " + pid + ": Java process with an unreadable command line (unverifiable)");
            }
            return;
        }
        for (String m : markers) {
            if (commandLine.contains(m)) {
                out.add("pid " + pid + ": " + (commandLine.length() > 200 ? commandLine.substring(0, 200) + "..." : commandLine));
                return;
            }
        }
    }
}
