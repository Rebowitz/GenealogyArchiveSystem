package gateb.harness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY harness oracle for process facts (plan §4.5). It must not rely on the mechanism under test, so it
 * never uses {@link ProcessHandle}:
 * <ul>
 *   <li>Linux: {@code /proc/<pid>/stat} field 22 (start time in clock ticks since boot, immune to wall-clock
 *       steps) and {@code btime} from {@code /proc/stat}; state field 3 (Z = exited, not reaped).</li>
 *   <li>Windows: {@code Win32_Process.CreationDate} through the built-in PowerShell CIM cmdlets, as a FILETIME.</li>
 * </ul>
 * Kills use OS tools ({@code kill -KILL}, {@code taskkill /F}), never {@code destroyForcibly}.
 */
public final class ProcessOracle {

    /** Raw OS identity: on Linux, ticks since boot; on Windows, FILETIME (100 ns since 1601) UTC. */
    public record OsIdentity(long pid, long rawStart, char state, String source) {
    }

    private ProcessOracle() {
    }

    public static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /** Empty when the OS reports no such process. Throws on a query failure (never conflated with absence). */
    public static Optional<OsIdentity> identity(long pid) throws IOException {
        return windows() ? windowsIdentity(pid) : linuxIdentity(pid);
    }

    static Optional<OsIdentity> linuxIdentity(long pid) throws IOException {
        String stat;
        try {
            stat = Files.readString(Path.of("/proc", Long.toString(pid), "stat"), StandardCharsets.US_ASCII);
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
        return Optional.of(parseLinuxStat(pid, stat));
    }

    /** Parses {@code /proc/<pid>/stat}; the command name may itself contain spaces and parentheses. */
    public static OsIdentity parseLinuxStat(long pid, String stat) {
        int close = stat.lastIndexOf(')');
        int open = stat.indexOf('(');
        if (open < 0 || close < open) {
            throw new IllegalArgumentException("malformed /proc stat");
        }
        long statPid = Long.parseLong(stat.substring(0, open).strip());
        if (statPid != pid) {
            throw new IllegalArgumentException("pid mismatch in /proc stat");
        }
        String[] f = stat.substring(close + 1).strip().split(" +");
        // f[0] is field 3 (state); field 22 (starttime) is f[19].
        if (f.length < 20) {
            throw new IllegalArgumentException("short /proc stat");
        }
        return new OsIdentity(pid, Long.parseLong(f[19]), f[0].charAt(0), "/proc/" + pid + "/stat field 22");
    }

    /** Boot time in seconds since the epoch, from {@code /proc/stat} {@code btime}. */
    public static long linuxBootTimeSeconds() throws IOException {
        for (String line : Files.readAllLines(Path.of("/proc/stat"), StandardCharsets.US_ASCII)) {
            if (line.startsWith("btime ")) {
                return Long.parseLong(line.substring(6).strip());
            }
        }
        throw new IOException("btime not found");
    }

    static Optional<OsIdentity> windowsIdentity(long pid) throws IOException {
        String script = "$p = Get-CimInstance -ClassName Win32_Process -Filter 'ProcessId=" + pid + "' -ErrorAction Stop;"
                + " if ($null -eq $p) { 'ABSENT' } else { 'START ' + $p.CreationDate.ToFileTimeUtc() }";
        String out = run(List.of(powershell(), "-NoProfile", "-NonInteractive", "-Command", script)).strip();
        if (out.equals("ABSENT")) {
            return Optional.empty();
        }
        if (!out.startsWith("START ")) {
            throw new IOException("unexpected CIM output");
        }
        return Optional.of(new OsIdentity(pid, Long.parseLong(out.substring(6).strip()), 'R',
                "Win32_Process.CreationDate"));
    }

    /** SIGKILL / TerminateProcess through OS tools. */
    public static void kill(long pid) throws IOException {
        if (windows()) {
            run(List.of(Path.of(System.getenv("SystemRoot"), "System32", "taskkill.exe").toString(),
                    "/F", "/PID", Long.toString(pid)));
        } else {
            run(List.of("/bin/kill", "-KILL", Long.toString(pid)));
        }
    }

    private static String powershell() {
        return Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe")
                .toString();
    }

    private static String run(List<String> cmd) throws IOException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        p.getOutputStream().close();
        byte[] out = p.getInputStream().readAllBytes();
        try {
            if (!p.waitFor(30, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("OS tool timed out: " + cmd.get(0));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
        if (p.exitValue() != 0) {
            throw new IOException("OS tool " + cmd.get(0) + " exit status " + p.exitValue());
        }
        return new String(out, StandardCharsets.UTF_8);
    }
}
