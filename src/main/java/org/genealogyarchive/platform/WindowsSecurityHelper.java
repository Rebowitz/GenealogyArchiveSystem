package org.genealogyarchive.platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * D4-42 FC-03 (GAS-P4-008/018; FEASIBILITY BRANCH, pending independent verification): one authoritative native
 * security observation per filesystem object, through the operating system's own Windows PowerShell 5.1 compiling a
 * small P/Invoke class (an OS component; no new dependency, driver or privilege). For a path the helper opens ONE
 * handle ({@code CreateFileW} with {@code READ_CONTROL | FILE_READ_ATTRIBUTES}, {@code FILE_FLAG_BACKUP_SEMANTICS |
 * FILE_FLAG_OPEN_REPARSE_POINT}: a reparse point is opened itself, never followed) and reads, on that same handle, the
 * object identity and attributes ({@code GetFileInformationByHandle}: volume serial number, file index, attributes)
 * and the owner SID and DACL ({@code GetSecurityInfo}, rendered by
 * {@code ConvertSecurityDescriptorToStringSecurityDescriptorW} as SDDL). Owner and DACL therefore come from one
 * descriptor of one opened object; nothing is joined with the JDK's ACL projection, and nothing is cached.
 * <p>
 * <b>Executable trust (D4-42 FC-01).</b> The helper is admitted by THIS JVM's own observations
 * ({@link WindowsExecutableAdmission}): every path component is ordinary (no reparse point); the {@code %SystemRoot%},
 * {@code System32}, {@code v1.0} and {@code powershell.exe} anchors are owned by TrustedInstaller (read by the JDK, so
 * a look-alike root an ordinary account created is refused); and the running child's OS-reported image path is the
 * admitted executable. The helper's self-reported image is corroboration only. The helper runs with an allowlisted
 * environment and compiles its P/Invoke class through {@code CSharpCodeProvider} directly, so no PowerShell module is
 * loaded. {@link WindowsTrustedChain#executableProblems} then checks the executable chain's native DACLs from the
 * admitted helper. That is defense in depth, not the trust anchor. The supported context is a process whose
 * environment a trusted administrator controls (the SCM for installed services).
 * <p>
 * Every exchange carries a request identifier and must be answered with it; a missed deadline, malformed or misattributed
 * answer, or dead helper retires the helper (its exact Process object is destroyed and never reused), and the
 * observation fails closed. A new helper is admitted only after every retired helper's exit is confirmed.
 */
public final class WindowsSecurityHelper {

    private static final String CSHARP = """
            using System;
            using System.Runtime.InteropServices;
            public static class GasSec {
              // BY_HANDLE_FILE_INFORMATION, 52 bytes: FILETIMEs as two DWORDs each, so no field is realigned (D4-42 FC-03 fix).
              [StructLayout(LayoutKind.Sequential)] public struct BHFI { public uint attrs; public uint cLow; public uint cHigh;
                public uint aLow; public uint aHigh; public uint wLow; public uint wHigh;
                public uint vol; public uint sizeHigh; public uint sizeLow; public uint links; public uint idxHigh; public uint idxLow; }
              [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)] static extern IntPtr CreateFileW(string p, uint access, uint share, IntPtr sa, uint disp, uint flags, IntPtr t);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool GetFileInformationByHandle(IntPtr h, out BHFI i);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool CloseHandle(IntPtr h);
              [DllImport("advapi32.dll", SetLastError = true)] static extern uint GetSecurityInfo(IntPtr h, int type, uint info, IntPtr o, IntPtr g, IntPtr d, IntPtr s, out IntPtr sd);
              [DllImport("advapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)] static extern bool ConvertSecurityDescriptorToStringSecurityDescriptorW(IntPtr sd, uint rev, uint info, out IntPtr str, out uint len);
              [DllImport("kernel32.dll")] static extern IntPtr LocalFree(IntPtr p);
              public static string Describe(string path) {
                IntPtr h = CreateFileW(path, 0x00020000 | 0x0080, 7, IntPtr.Zero, 3, 0x02000000 | 0x00200000, IntPtr.Zero);
                if (h == new IntPtr(-1)) { return "GASSEC ERR open=" + Marshal.GetLastWin32Error(); }
                try {
                  BHFI i;
                  if (!GetFileInformationByHandle(h, out i)) { return "GASSEC ERR info=" + Marshal.GetLastWin32Error(); }
                  IntPtr sd;
                  uint r = GetSecurityInfo(h, 1, 1 | 4, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero, out sd);
                  if (r != 0) { return "GASSEC ERR security=" + r; }
                  try {
                    IntPtr s; uint len;
                    if (!ConvertSecurityDescriptorToStringSecurityDescriptorW(sd, 1, 1 | 4, out s, out len)) { return "GASSEC ERR sddl=" + Marshal.GetLastWin32Error(); }
                    string sddl = Marshal.PtrToStringUni(s); LocalFree(s);
                    return "GASSEC OK attrs=" + i.attrs.ToString("x") + " vol=" + i.vol.ToString("x") + " idx=" + i.idxHigh.ToString("x") + ":" + i.idxLow.ToString("x") + " sddl=" + sddl;
                  } finally { LocalFree(sd); }
                } finally { CloseHandle(h); }
              }
              public static string Self() { return "GASSEC SELF " + System.Diagnostics.Process.GetCurrentProcess().MainModule.FileName; }
            }
            """;

    private static final String SCRIPT = "$ErrorActionPreference = 'Stop'\n"
            + "$src = @'\n" + CSHARP + "'@\n"
            + "$cp = [System.CodeDom.Compiler.CompilerParameters]::new()\n"
            + "$cp.GenerateInMemory = $true\n"
            + "[void]$cp.ReferencedAssemblies.Add('System.dll')\n"
            + "$res = [Microsoft.CSharp.CSharpCodeProvider]::new().CompileAssemblyFromSource($cp, $src)\n"
            + "if ($res.Errors.HasErrors) { [Console]::Out.WriteLine('GASSEC COMPILEFAILED'); [Console]::Out.Flush(); exit 3 }\n"
            + "$t = $res.CompiledAssembly.GetType('GasSec')\n"
            + "[Console]::Out.WriteLine($t::Self()); [Console]::Out.Flush()\n"
            + "while ($true) {\n"
            + "  $l = [Console]::In.ReadLine(); if ($l -eq $null) { break }\n"
            + "  if ($l.Trim() -match '^([0-9]{1,19}) ([A-Za-z0-9+/=]+)$') {\n"
            + "    $p = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($Matches[2]))\n"
            + "    [Console]::Out.WriteLine('GASSEC ' + $Matches[1] + ' ' + $t::Describe($p).Substring(7))\n"
            + "  } else { [Console]::Out.WriteLine('GASSEC BADREQUEST') }\n"
            + "  [Console]::Out.Flush()\n"
            + "}\n";

    /** One native observation of one opened object. */
    public record Observation(long attributes, String volume, String index, String sddl) {
        public boolean reparsePoint() {
            return (attributes & 0x400) != 0;
        }

        public boolean directory() {
            return (attributes & 0x10) != 0;
        }

        public String identity() {
            return volume + ":" + index;
        }
    }

    private static final Pattern OK = Pattern.compile("GASSEC ([0-9]{1,19}) OK attrs=([0-9a-f]{1,8}) vol=([0-9a-f]{1,8}) idx=([0-9a-f]{1,8}:[0-9a-f]{1,8}) sddl=(\\S.*)"); // SDDL may contain spaces (conditional entries)
    private static final Pattern SELF = Pattern.compile("GASSEC SELF (.+)");

    private static Process helper;
    private static BlockingQueue<String> lines;
    private static OutputStream input;
    private static String selfImage;
    private static long requestIds;
    /** Retired helpers whose exit is not yet confirmed; no new helper is admitted until they have ended. */
    private static final java.util.List<Process> RETIRING = new java.util.ArrayList<>();

    private WindowsSecurityHelper() {
    }

    /** The running helper's image path as this JVM observes it through its own process object (starting the helper if needed). */
    public static synchronized String selfImage(Path candidate, Duration startup) throws IOException {
        ensure(candidate, startup);
        return selfImage;
    }

    /** One authoritative observation of {@code path}; fails closed (IOException) on any error or missed deadline. */
    public static synchronized Observation describe(Path candidate, Path path, Duration deadline) throws IOException {
        ensure(candidate, deadline.multipliedBy(6));
        long id = ++requestIds;
        String unsolicited = lines.poll();
        if (unsolicited != null) {
            retire();
            throw new IOException("unsolicited security-helper output before request " + id + " (helper retired)");
        }
        try {
            input.write((id + " " + Base64.getEncoder().encodeToString(path.toString().getBytes(StandardCharsets.UTF_8)) + "\n")
                    .getBytes(StandardCharsets.US_ASCII));
            input.flush();
            String line = lines.poll(deadline.toMillis(), TimeUnit.MILLISECONDS);
            if (line == null) {
                retire();
                throw new IOException("security observation missed its " + deadline.toMillis() + " ms deadline (helper retired)");
            }
            Matcher m = OK.matcher(line);
            if (m.matches() && Long.parseLong(m.group(1)) == id) {
                return new Observation(Long.parseLong(m.group(2), 16), m.group(3), m.group(4), m.group(5));
            }
            if (!line.startsWith("GASSEC " + id + " ERR ")) {
                retire(); // malformed, or an answer for another request: never accepted
            }
            throw new IOException("no security observation for " + path + ": " + line);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            retire();
            throw new IOException("interrupted");
        } catch (IOException e) {
            if (helper != null && !helper.isAlive()) {
                retire();
            }
            throw e;
        }
    }

    private static void ensure(Path candidate, Duration startup) throws IOException {
        if (helper != null && helper.isAlive()) {
            return;
        }
        retire();
        long end = System.nanoTime() + startup.toNanos();
        for (Process r : java.util.List.copyOf(RETIRING)) {
            try {
                if (!r.waitFor(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                    throw new IOException("a retired security helper has not been confirmed ended; a new helper is refused");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while confirming helper retirement");
            }
            RETIRING.remove(r);
        }
        WindowsExecutableAdmission.Admitted admitted = WindowsExecutableAdmission.admit(System.getenv("SystemRoot"),
                System.getenv("windir"), System.getenv());
        if (candidate == null || !candidate.toString().equalsIgnoreCase(admitted.executable().toString())) {
            throw new IOException("the proposed system PowerShell " + candidate + " is not the admitted " + admitted.executable());
        }
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder(admitted.executable().toString(), "-NoLogo", "-NoProfile", "-NonInteractive",
                "-EncodedCommand", encoded).redirectError(ProcessBuilder.Redirect.DISCARD);
        java.util.Map<String, String> allowed = WindowsExecutableAdmission.environment(admitted, java.util.Map.copyOf(pb.environment()));
        pb.environment().clear();
        pb.environment().putAll(allowed);
        Process p = pb.start();
        boolean published = false;
        try {
            BlockingQueue<String> q = new LinkedBlockingQueue<>();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    for (String l; (l = r.readLine()) != null; ) {
                        if (l.startsWith("GASSEC ")) {
                            q.add(l.strip());
                        }
                    }
                } catch (IOException ignored) {
                    // helper ended; the caller's deadline reports it
                }
            }, "gas-security-helper-reader");
            reader.setDaemon(true);
            reader.start();
            String first = q.poll(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS);
            Matcher m = first == null ? null : SELF.matcher(first);
            if (m == null || !m.matches()) {
                throw new IOException("security helper did not start within " + startup.toMillis() + " ms (" + first + ")");
            }
            String refusal = WindowsExecutableAdmission.running(p, admitted, m.group(1).strip());
            if (refusal != null) {
                throw new IOException("security helper not admitted: " + refusal);
            }
            helper = p;
            lines = q;
            input = p.getOutputStream();
            selfImage = p.info().command().orElseThrow(); // the JVM's own observation, already admitted
            published = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while starting the security helper");
        } finally {
            if (!published) {
                destroy(p);
            }
        }
    }

    /** Destroys the exact current helper; a retired helper is never asked again. */
    static synchronized void retire() {
        Process p = helper;
        helper = null;
        lines = null;
        input = null;
        selfImage = null;
        if (p != null) {
            destroy(p);
        }
    }

    private static void destroy(Process p) {
        p.descendants().forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
        RETIRING.add(p);
    }
}
