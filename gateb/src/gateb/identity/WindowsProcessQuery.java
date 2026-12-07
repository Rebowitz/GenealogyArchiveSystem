package gateb.identity;

import gateb.identity.OsProcessIdentity.WinAnswer;
import gateb.identity.OsProcessIdentity.WinFailed;
import gateb.identity.OsProcessIdentity.WinNotOpened;
import gateb.identity.OsProcessIdentity.WinOpened;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-40 FP-02 §8.5; GB-IR-01). Windows process observation through documented Win32 calls, made by the
 * OS's own Windows PowerShell 5.1 ({@code %SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe}, an OS
 * component; no new dependency, native library, driver, privilege or service) compiling a small P/Invoke class once
 * per helper process:
 * <ul>
 *   <li>{@code OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION)}; on success {@code GetProcessTimes} (creation FILETIME of
 *       THAT handle) and {@code GetExitCodeProcess}, then the handle is closed;</li>
 *   <li>on failure the exact {@code GetLastError} and a complete {@code EnumProcesses} list (retried with a larger
 *       buffer while the buffer is filled; {@code incomplete} when it never fits, {@code failed} with its error).</li>
 * </ul>
 * Every answer is bounded by a deadline measured while its output is collected (a reader thread feeds a queue; the
 * caller waits on the queue, never on a blocking read). On a missed deadline, an unexpected line or a dead helper,
 * the helper is destroyed (forcibly, bounded) and the observation is {@link WinFailed}: never absence.
 * {@code GATEB_PIDQUERY_TEST_DELAY_MS} (harness only, labelled SYNTHETIC in evidence) makes the helper wait before
 * answering, to exercise the deadline.
 */
public final class WindowsProcessQuery {

    private static final String CSHARP = """
            using System;
            using System.Runtime.InteropServices;
            public static class GasPid {
              [DllImport("kernel32.dll", SetLastError = true)] static extern IntPtr OpenProcess(uint access, bool inherit, uint pid);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool GetProcessTimes(IntPtr h, out long c, out long e, out long k, out long u);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool GetExitCodeProcess(IntPtr h, out uint code);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool CloseHandle(IntPtr h);
              [DllImport("psapi.dll", SetLastError = true)] static extern bool EnumProcesses([Out] uint[] ids, uint cb, out uint needed);
              public static string Query(uint pid) {
                IntPtr h = OpenProcess(0x1000, false, pid);
                if (h != IntPtr.Zero) {
                  try {
                    long c, e, k, u;
                    if (!GetProcessTimes(h, out c, out e, out k, out u)) { return "GASPID OPENED-NOTIME err=" + Marshal.GetLastWin32Error(); }
                    uint code;
                    string exit = GetExitCodeProcess(h, out code) ? (code == 259 ? "STILL_ACTIVE" : code.ToString()) : "UNKNOWN";
                    return "GASPID OPENED created=" + c + " exit=" + exit;
                  } finally { CloseHandle(h); }
                }
                int err = Marshal.GetLastWin32Error();
                return "GASPID NOTOPENED err=" + err + " " + Enumerate(pid);
              }
              static string Enumerate(uint pid) {
                uint size = 4096;
                for (int attempt = 0; attempt < 8; attempt++) {
                  uint[] ids = new uint[size]; uint needed;
                  if (!EnumProcesses(ids, size * 4, out needed)) { return "enum=failed listed=unknown enumerr=" + Marshal.GetLastWin32Error(); }
                  if (needed < size * 4) {
                    bool listed = false;
                    for (int i = 0; i < needed / 4; i++) { if (ids[i] == pid) { listed = true; } }
                    return "enum=complete listed=" + (listed ? "true" : "false") + " count=" + (needed / 4);
                  }
                  size *= 2;
                }
                return "enum=incomplete listed=unknown";
              }
            }
            """;

    private static final String SCRIPT = "$ErrorActionPreference = 'Stop'\n"
            + "Add-Type -TypeDefinition @'\n" + CSHARP + "'@\n"
            + "$delay = [int]('0' + $env:GATEB_PIDQUERY_TEST_DELAY_MS)\n"
            + "[Console]::Out.WriteLine('GASPID READY'); [Console]::Out.Flush()\n"
            + "while ($true) {\n"
            + "  $l = [Console]::In.ReadLine(); if ($l -eq $null) { break }\n"
            + "  $l = $l.Trim()\n"
            + "  if ($l -match '^[0-9]{1,10}$') {\n"
            + "    if ($delay -gt 0) { Start-Sleep -Milliseconds $delay }\n"
            + "    $r = [GasPid]::Query([uint32]$l)\n"
            + "  } else { $r = 'GASPID BADREQUEST' }\n"
            + "  [Console]::Out.WriteLine($r); [Console]::Out.Flush()\n"
            + "}\n";

    private static final Pattern OPENED = Pattern.compile("GASPID OPENED created=([0-9]{1,19}) exit=(STILL_ACTIVE|UNKNOWN|[0-9]{1,10})");
    private static final Pattern NOT_OPENED = Pattern.compile(
            "GASPID NOTOPENED err=([0-9]{1,10}) enum=(complete|incomplete|failed) listed=(true|false|unknown)( .*)?");

    private static Process helper;
    private static BlockingQueue<String> lines;
    private static OutputStream input;

    private WindowsProcessQuery() {
    }

    /** The pinned OS PowerShell, or null when it cannot be established (absolute, regular file, not a link). */
    static Path powershell() {
        String root = System.getenv("SystemRoot");
        if (root == null || !Path.of(root).isAbsolute()) {
            return null;
        }
        Path p = Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
        return Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) ? p : null;
    }

    public static synchronized WinAnswer query(long pid, Duration deadline) {
        if (pid <= 0 || pid > 0xFFFFFFFFL) {
            return new WinFailed("pid out of range");
        }
        try {
            if (helper == null || !helper.isAlive()) {
                String startFailure = start(Duration.ofSeconds(90));
                if (startFailure != null) {
                    return new WinFailed(startFailure);
                }
            }
            lines.clear();
            input.write((pid + "\n").getBytes(StandardCharsets.US_ASCII));
            input.flush();
            String line = lines.poll(deadline.toMillis(), TimeUnit.MILLISECONDS);
            if (line == null) {
                stop();
                return new WinFailed("no answer within the " + deadline.toMillis() + " ms deadline (helper destroyed)");
            }
            Matcher m = OPENED.matcher(line);
            if (m.matches()) {
                return new WinOpened(Long.parseLong(m.group(1)), m.group(2));
            }
            m = NOT_OPENED.matcher(line);
            if (m.matches()) {
                Boolean listed = m.group(3).equals("unknown") ? null : Boolean.valueOf(m.group(3));
                return new WinNotOpened(Integer.parseInt(m.group(1)), m.group(2), listed);
            }
            stop();
            return new WinFailed("unrecognised helper answer: " + (line.length() > 120 ? line.substring(0, 120) : line));
        } catch (IOException | NumberFormatException e) {
            stop();
            return new WinFailed("helper I/O: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stop();
            return new WinFailed("interrupted");
        }
    }

    private static String start(Duration startup) throws IOException, InterruptedException {
        Path ps = powershell();
        if (ps == null) {
            return "the system PowerShell (SystemRoot\\System32\\WindowsPowerShell\\v1.0\\powershell.exe) is not available";
        }
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder(ps.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        BlockingQueue<String> q = new LinkedBlockingQueue<>();
        Thread reader = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.US_ASCII))) {
                for (String l; (l = r.readLine()) != null; ) {
                    if (l.startsWith("GASPID ")) {
                        q.add(l.strip());
                    }
                }
            } catch (IOException ignored) {
                // the helper ended; the caller's deadline reports it
            }
        }, "gateb-pid-query-reader");
        reader.setDaemon(true);
        reader.start();
        String ready = q.poll(startup.toMillis(), TimeUnit.MILLISECONDS);
        if (!"GASPID READY".equals(ready)) {
            p.destroyForcibly();
            p.waitFor(10, TimeUnit.SECONDS);
            return "helper did not become ready within " + startup.toSeconds() + " s (" + ready + ")";
        }
        helper = p;
        lines = q;
        input = p.getOutputStream();
        return null;
    }

    private static void stop() {
        Process p = helper;
        helper = null;
        if (p != null) {
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
            try {
                p.waitFor(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Ends the helper (tests and shutdown). */
    public static synchronized void close() {
        stop();
    }
}
