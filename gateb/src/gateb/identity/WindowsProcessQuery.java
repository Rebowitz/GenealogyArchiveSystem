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
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-41 CP-01; GB-IR-01, PREP-009). Windows process observation through documented Win32 calls, made by the
 * OS's own Windows PowerShell 5.1 ({@code %SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe}, an OS
 * component; no new dependency, native library, driver, privilege or service) compiling a small P/Invoke class once
 * per helper process.
 * <p>
 * <b>Opened</b>: {@code OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION | SYNCHRONIZE)} (falling back to query-limited
 * access only when SYNCHRONIZE is denied); on THAT handle {@code GetProcessTimes} (creation FILETIME),
 * {@code WaitForSingleObject(h, 0)} (signaled = the process object has terminated; Microsoft documents that a process
 * does not finish terminating until its pending I/O has completed or been cancelled) and {@code GetExitCodeProcess}.
 * Creation time and termination therefore describe the same opened object, even when a retained handle keeps a
 * terminated object (and its PID) in existence.
 * <p>
 * <b>Not opened</b>: the primary absence observation is a successful, complete, system-wide {@code EnumProcesses}
 * list (buffer not filled; the list contains the System process, PID 4, and the helper's own PID, establishing scope)
 * that omits the PID. It is corroborated by an independent second complete list and by {@code OpenProcess} failing with
 * {@code ERROR_INVALID_PARAMETER} on two attempts. {@code ERROR_INVALID_PARAMETER} for a nonzero PID is corroboration
 * within this supported scope only, never an independent universal guarantee.
 * <p>
 * <b>Deadline</b>: {@link #query} enforces ONE end-to-end bound covering lock acquisition, helper start-up, the request
 * write and the answer. A helper started by a query that is interrupted or times out before it is published is
 * destroyed (that exact Process object and its descendants). The executable is used only when SystemRoot is an absolute
 * local path agreeing with windir and every path component to powershell.exe is an ordinary directory or regular file
 * (no link or reparse point).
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
              [DllImport("kernel32.dll", SetLastError = true)] static extern uint WaitForSingleObject(IntPtr h, uint ms);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool CloseHandle(IntPtr h);
              [DllImport("kernel32.dll")] static extern uint GetCurrentProcessId();
              [DllImport("psapi.dll", SetLastError = true)] static extern bool EnumProcesses([Out] uint[] ids, uint cb, out uint needed);
              public static string Query(uint pid) {
                IntPtr h = OpenProcess(0x1000 | 0x00100000, false, pid);
                string sync = "granted";
                if (h == IntPtr.Zero && Marshal.GetLastWin32Error() == 5) { h = OpenProcess(0x1000, false, pid); sync = "denied"; }
                if (h != IntPtr.Zero) {
                  try {
                    long c, e, k, u;
                    if (!GetProcessTimes(h, out c, out e, out k, out u)) { return "GASPID OPENED-NOTIME err=" + Marshal.GetLastWin32Error(); }
                    string signal = "unavailable";
                    if (sync == "granted") {
                      uint w = WaitForSingleObject(h, 0);
                      signal = w == 0 ? "signaled" : (w == 0x102 ? "unsignaled" : "error");
                    }
                    uint code;
                    string exit = GetExitCodeProcess(h, out code) ? (code == 259 ? "STILL_ACTIVE" : code.ToString()) : "UNKNOWN";
                    return "GASPID OPENED created=" + c + " exit=" + exit + " signal=" + signal;
                  } finally { CloseHandle(h); }
                }
                int err = Marshal.GetLastWin32Error();
                string first = Enumerate(pid);
                IntPtr h2 = OpenProcess(0x1000, false, pid);
                int err2 = h2 == IntPtr.Zero ? Marshal.GetLastWin32Error() : 0;
                if (h2 != IntPtr.Zero) { CloseHandle(h2); }
                string second = Enumerate(pid);
                return "GASPID NOTOPENED err=" + err + " err2=" + err2 + " " + first + " | " + second;
              }
              static string Enumerate(uint pid) {
                uint size = 4096;
                uint me = GetCurrentProcessId();
                for (int attempt = 0; attempt < 8; attempt++) {
                  uint[] ids = new uint[size]; uint needed;
                  if (!EnumProcesses(ids, size * 4, out needed)) { return "enum=failed listed=unknown scope=unknown"; }
                  if (needed % 4 != 0) { return "enum=failed listed=unknown scope=unknown"; }
                  if (needed < size * 4) {
                    bool listed = false, self = false, sys = false;
                    for (int i = 0; i < needed / 4; i++) { if (ids[i] == pid) { listed = true; } if (ids[i] == me) { self = true; } if (ids[i] == 4) { sys = true; } }
                    return "enum=complete listed=" + (listed ? "true" : "false") + " scope=" + (self && sys && needed / 4 > 2 ? "system" : "partial");
                  }
                  size *= 2;
                }
                return "enum=incomplete listed=unknown scope=unknown";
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

    private static final Pattern OPENED = Pattern.compile(
            "GASPID OPENED created=([0-9]{1,19}) exit=(STILL_ACTIVE|UNKNOWN|[0-9]{1,10}) signal=(signaled|unsignaled|unavailable|error)");
    private static final String ENUM = "enum=(complete|incomplete|failed) listed=(true|false|unknown) scope=(system|partial|unknown)";
    private static final Pattern NOT_OPENED = Pattern.compile(
            "GASPID NOTOPENED err=([0-9]{1,10}) err2=([0-9]{1,10}) " + ENUM + " \\| " + ENUM);

    private static final ReentrantLock LOCK = new ReentrantLock();
    private static Process helper;
    private static BlockingQueue<String> lines;
    private static OutputStream input;
    /** The last helper Process object started (published or not), for the start-up interruption control. */
    private static volatile Process lastStarted;

    private WindowsProcessQuery() {
    }

    /** The pinned OS PowerShell, or null when it cannot be established (see the class comment). */
    static Path powershell() {
        return powershell(System.getenv("SystemRoot"), System.getenv("windir"));
    }

    public static Path powershell(String root, String windir) {
        if (root == null || windir == null || !root.equalsIgnoreCase(windir) || !root.matches("(?i)[A-Z]:\\\\[^\\\\/:*?\"<>|]+")) {
            return null;
        }
        Path p = Path.of(root);
        if (!p.isAbsolute()) {
            return null;
        }
        Path cur = p.getRoot();
        for (Path part : Path.of(root, "System32", "WindowsPowerShell", "v1.0")) {
            cur = cur.resolve(part);
            if (!ordinary(cur, true)) {
                return null;
            }
        }
        Path exe = cur.resolve("powershell.exe");
        return ordinary(exe, false) ? exe : null;
    }

    private static boolean ordinary(Path p, boolean directory) {
        try {
            BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return !a.isSymbolicLink() && !a.isOther() && (directory ? a.isDirectory() : a.isRegularFile());
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** One observation, bounded END TO END by {@code deadline} (lock, start-up, write and answer). */
    public static WinAnswer query(long pid, Duration deadline) {
        if (pid <= 0 || pid > 0xFFFFFFFFL) {
            return new WinFailed("pid out of range");
        }
        long end = System.nanoTime() + deadline.toNanos();
        try {
            if (!LOCK.tryLock(remaining(end), TimeUnit.NANOSECONDS)) {
                return new WinFailed("deadline " + deadline.toMillis() + " ms passed waiting for another observation");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new WinFailed("interrupted");
        }
        try {
            if (helper == null || !helper.isAlive()) {
                String startFailure = start(end, deadline);
                if (startFailure != null) {
                    return new WinFailed(startFailure);
                }
            }
            lines.clear();
            OutputStream in = input;
            try {
                CompletableFuture.runAsync(() -> {
                    try {
                        in.write((pid + "\n").getBytes(StandardCharsets.US_ASCII));
                        in.flush();
                    } catch (IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }).get(remaining(end), TimeUnit.NANOSECONDS);
            } catch (TimeoutException e) {
                stop();
                return new WinFailed("request write did not complete within the " + deadline.toMillis() + " ms deadline (helper destroyed)");
            } catch (ExecutionException e) {
                stop();
                return new WinFailed("helper I/O: " + e.getCause().getClass().getSimpleName());
            }
            String line = lines.poll(remaining(end), TimeUnit.NANOSECONDS);
            if (line == null) {
                stop();
                return new WinFailed("no answer within the " + deadline.toMillis() + " ms deadline (helper destroyed)");
            }
            WinAnswer a = parse(line);
            if (a instanceof WinFailed) {
                stop();
            }
            return a;
        } catch (IOException | RuntimeException e) {
            stop();
            return new WinFailed("helper I/O: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stop();
            return new WinFailed("interrupted");
        } finally {
            LOCK.unlock();
        }
    }

    private static long remaining(long end) {
        return Math.max(0, end - System.nanoTime());
    }

    /** Parses one helper answer; anything unrecognised is {@link WinFailed}. Public for the self-check. */
    public static WinAnswer parse(String line) {
        Matcher m = OPENED.matcher(line);
        if (m.matches()) {
            return new WinOpened(Long.parseLong(m.group(1)), m.group(2), m.group(3));
        }
        m = NOT_OPENED.matcher(line);
        if (m.matches()) {
            return new WinNotOpened(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    new OsProcessIdentity.WinEnum(m.group(3), listed(m.group(4)), m.group(5)),
                    new OsProcessIdentity.WinEnum(m.group(6), listed(m.group(7)), m.group(8)));
        }
        return new WinFailed("unrecognised helper answer: " + (line.length() > 120 ? line.substring(0, 120) : line));
    }

    private static Boolean listed(String s) {
        return s.equals("unknown") ? null : Boolean.valueOf(s);
    }

    private static String start(long end, Duration deadline) throws IOException, InterruptedException {
        Path ps = powershell();
        if (ps == null) {
            return "the system PowerShell (SystemRoot\\System32\\WindowsPowerShell\\v1.0\\powershell.exe) is not established "
                    + "(SystemRoot/windir disagree, not absolute, or a path component is a link, reparse point or missing)";
        }
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder(ps.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        lastStarted = p;
        boolean published = false;
        try {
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
            String ready = q.poll(remaining(end), TimeUnit.NANOSECONDS);
            if (!"GASPID READY".equals(ready)) {
                return "helper did not become ready within the " + deadline.toMillis() + " ms deadline (" + ready + ")";
            }
            helper = p;
            lines = q;
            input = p.getOutputStream();
            published = true;
            return null;
        } finally {
            if (!published) {
                destroy(p);
            }
        }
    }

    private static void destroy(Process p) {
        p.descendants().forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
        boolean interrupted = Thread.interrupted();
        try {
            p.waitFor(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            interrupted = true;
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void stop() {
        Process p = helper;
        helper = null;
        if (p != null) {
            destroy(p);
        }
    }

    /** Ends the helper (tests and shutdown). */
    public static void close() {
        LOCK.lock();
        try {
            stop();
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Real control (D4-41 CP-01): a query interrupted during helper start-up must leave no helper running. Returns the
     * observation text; "PASS" prefix when the exact started Process object is no longer alive.
     */
    public static String startupInterruptionControl() throws InterruptedException {
        close();
        lastStarted = null;
        Thread t = new Thread(() -> query(ProcessHandle.current().pid(), Duration.ofSeconds(60)), "gateb-startup-interrupt");
        t.start();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (lastStarted == null && System.nanoTime() < until) {
            Thread.sleep(5);
        }
        Process started = lastStarted;
        t.interrupt();
        t.join(30_000);
        if (started == null) {
            return "NOT ESTABLISHED: no helper process was started";
        }
        boolean published = helper == started;
        boolean alive = started.isAlive();
        if (published) {
            return "NOT ESTABLISHED: start-up completed before the interruption (helper pid " + started.pid() + ")";
        }
        return (!alive ? "PASS" : "FAIL") + " helper pid " + started.pid() + " alive=" + alive + " published="
                + published + " querying-thread-ended=" + !t.isAlive();
    }

    /** For evidence: the executable context. */
    public static String executableContext() {
        Path p = powershell();
        return p == null ? "NOT ESTABLISHED" : p.toString().toLowerCase(Locale.ROOT);
    }
}
