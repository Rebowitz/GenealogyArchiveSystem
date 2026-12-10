package gateb.identity;

import gateb.identity.OsProcessIdentity.WinAnswer;
import gateb.identity.OsProcessIdentity.WinFailed;
import gateb.identity.OsProcessIdentity.WinNotOpened;
import gateb.identity.OsProcessIdentity.WinOpened;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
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
 * <b>Deadline and lifecycle</b> (D4-42 FC-01): {@link HelperChannel}. The caller-facing observation deadline covers
 * lock acquisition, earlier-retirement confirmation, start-up (process creation and executable admission on a separate
 * start thread), publication, request transmission and response collection. Final cleanup is outside the deadline but
 * gates every later admission. Request identifiers prevent a stale answer from satisfying a later request. Any failure is
 * {@link WinFailed}, which the classifier treats as REFUSE (never absence).
 * <p>
 * <b>Executable trust</b> (D4-42 FC-01): {@link WindowsExecutableAdmission}. This JVM admits the executable from its own
 * observations: no reparse components; the {@code %SystemRoot%}, {@code System32}, {@code v1.0} and
 * {@code powershell.exe} anchors owned by TrustedInstaller; and the running child's OS-reported image path. Nothing the
 * helper returns establishes its own trust. The helper runs with an allowlisted environment and loads no PowerShell
 * module.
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

    /**
     * No cmdlet is used (so no module is auto-loaded through PSModulePath): the C# is compiled in memory by
     * CSharpCodeProvider directly. Requests are {@code <id> <pid>}; answers are {@code GASPID <id> ...}.
     */
    private static final String SCRIPT = "$ErrorActionPreference = 'Stop'\n"
            + "$src = @'\n" + CSHARP + "'@\n"
            + "$cp = [System.CodeDom.Compiler.CompilerParameters]::new()\n"
            + "$cp.GenerateInMemory = $true\n"
            + "[void]$cp.ReferencedAssemblies.Add('System.dll')\n"
            + "$res = [Microsoft.CSharp.CSharpCodeProvider]::new().CompileAssemblyFromSource($cp, $src)\n"
            + "if ($res.Errors.HasErrors) { [Console]::Out.WriteLine('GASPID COMPILEFAILED'); [Console]::Out.Flush(); exit 3 }\n"
            + "$t = $res.CompiledAssembly.GetType('GasPid')\n"
            + "$delay = [int]('0' + $env:GATEB_PIDQUERY_TEST_DELAY_MS)\n"
            + "[Console]::Out.WriteLine('GASPID READY ' + [System.Diagnostics.Process]::GetCurrentProcess().MainModule.FileName); [Console]::Out.Flush()\n"
            + "while ($true) {\n"
            + "  $l = [Console]::In.ReadLine(); if ($l -eq $null) { break }\n"
            + "  $l = $l.Trim()\n"
            + "  if ($l -match '^([0-9]{1,19}) ([0-9]{1,10})$') {\n"
            + "    $id = $Matches[1]\n"
            + "    if ($delay -gt 0) { [System.Threading.Thread]::Sleep($delay) }\n"
            + "    $r = $t::Query([uint32]$Matches[2])\n"
            + "    [Console]::Out.WriteLine('GASPID ' + $id + ' ' + $r.Substring(7))\n"
            + "  } else { [Console]::Out.WriteLine('GASPID BADREQUEST') }\n"
            + "  [Console]::Out.Flush()\n"
            + "}\n";

    private static final Pattern OPENED = Pattern.compile(
            "GASPID OPENED created=([0-9]{1,19}) exit=(STILL_ACTIVE|UNKNOWN|[0-9]{1,10}) signal=(signaled|unsignaled|unavailable|error)");
    private static final String ENUM = "enum=(complete|incomplete|failed) listed=(true|false|unknown) scope=(system|partial|unknown)";
    private static final Pattern NOT_OPENED = Pattern.compile(
            "GASPID NOTOPENED err=([0-9]{1,10}) err2=([0-9]{1,10}) " + ENUM + " \\| " + ENUM);

    private static final HelperChannel CHANNEL = new HelperChannel("GASPID", WindowsProcessQuery::launch);

    private WindowsProcessQuery() {
    }

    /** The syntactic candidate only (the self-check's unsupported-context cases); admission is {@link #launch}. */
    public static Path powershell(String root, String windir) {
        Path c = WindowsExecutableAdmission.candidate(root, windir);
        if (c == null) {
            return null;
        }
        try {
            return WindowsExecutableAdmission.admit(root, windir, System.getenv()).executable();
        } catch (IOException e) {
            return null;
        }
    }

    /** Runs on the channel's start thread: pre-launch admission, creation with an allowlisted environment. */
    private static HelperChannel.Launched launch() throws IOException {
        WindowsExecutableAdmission.Admitted a = WindowsExecutableAdmission.admit(System.getenv("SystemRoot"),
                System.getenv("windir"), System.getenv());
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder(a.executable().toString(), "-NoLogo", "-NoProfile", "-NonInteractive",
                "-EncodedCommand", encoded).redirectError(ProcessBuilder.Redirect.DISCARD);
        Map<String, String> env = pb.environment();
        Map<String, String> allowed = WindowsExecutableAdmission.environment(a, Map.copyOf(env));
        env.clear();
        env.putAll(allowed);
        Process p = pb.start();
        return new HelperChannel.Launched(p, (proc, self) -> WindowsExecutableAdmission.running(proc, a, self));
    }

    /** One observation, bounded END TO END by {@code deadline} (see {@link HelperChannel}). */
    public static WinAnswer query(long pid, Duration deadline) {
        if (pid <= 0 || pid > 0xFFFFFFFFL) {
            return new WinFailed("pid out of range");
        }
        try {
            WinAnswer a = parse("GASPID " + CHANNEL.exchange(Long.toString(pid), deadline));
            if (a instanceof WinFailed) {
                CHANNEL.close();
            }
            return a;
        } catch (HelperChannel.Failure f) {
            return new WinFailed(f.getMessage());
        }
    }

    /** Parses one helper answer (without its request id); anything unrecognised is {@link WinFailed}. Public for the self-check. */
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

    /** Ends the helper (tests and shutdown). */
    public static void close() {
        CHANNEL.close();
    }

    /**
     * Real control (D4-41 CP-01, retained under D4-42 FC-01): a query interrupted during helper start-up must leave no
     * helper published or running. "PASS" when the exact started Process object has ended and was never published.
     */
    public static String startupInterruptionControl() throws InterruptedException {
        close();
        CHANNEL.forgetLastLaunched();
        Thread t = new Thread(() -> query(ProcessHandle.current().pid(), Duration.ofSeconds(60)), "gateb-startup-interrupt");
        t.start();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (CHANNEL.lastLaunched() == null && System.nanoTime() < until) {
            Thread.sleep(5);
        }
        Process started = CHANNEL.lastLaunched();
        boolean publishedBefore = started != null && CHANNEL.published() == started;
        t.interrupt();
        t.join(30_000);
        if (started == null) {
            return "NOT ESTABLISHED: no helper process was started";
        }
        if (publishedBefore) {
            return "NOT ESTABLISHED: start-up completed before the interruption (helper pid " + started.pid() + ")";
        }
        boolean ended = started.waitFor(30, TimeUnit.SECONDS);
        boolean published = CHANNEL.published() == started;
        return (ended && !published ? "PASS" : "FAIL") + " helper pid " + started.pid() + " alive=" + !ended + " published="
                + published + " querying-thread-ended=" + !t.isAlive() + " " + CHANNEL.state();
    }

    /** For evidence: the executable admission in this process (JVM-side observations only). */
    public static String executableContext() {
        return WindowsExecutableAdmission.report().toLowerCase(Locale.ROOT);
    }

    /** For evidence: the helper lifecycle journal. */
    public static List<String> lifecycleJournal() {
        return CHANNEL.journal();
    }
}
