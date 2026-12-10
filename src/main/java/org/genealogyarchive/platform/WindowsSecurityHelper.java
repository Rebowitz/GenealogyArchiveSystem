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
 * Executable trust: the helper reports its own loaded image path, read from the OS for the running process
 * ({@code Process.GetCurrentProcess().MainModule.FileName}); {@link WindowsTrustedChain} requires that image and its
 * directory chain to be TrustedInstaller-owned or otherwise trusted with no untrusted mutation right, so a caller-selected
 * look-alike root (created by an ordinary account, hence owned by it) is refused; the environment text only proposes
 * the candidate. A process whose environment is controlled by a trusted administrator (the SCM for an installed service)
 * is the supported context.
 * <p>
 * Every exchange is bounded by a per-request deadline; a missed deadline, malformed answer or dead helper retires the
 * helper (its exact Process object is destroyed and never reused) and the observation fails closed.
 */
public final class WindowsSecurityHelper {

    private static final String CSHARP = """
            using System;
            using System.Runtime.InteropServices;
            public static class GasSec {
              [StructLayout(LayoutKind.Sequential)] public struct BHFI { public uint attrs; public long c; public long a; public long w;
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
            + "Add-Type -TypeDefinition @'\n" + CSHARP + "'@\n"
            + "[Console]::Out.WriteLine([GasSec]::Self()); [Console]::Out.Flush()\n"
            + "while ($true) {\n"
            + "  $l = [Console]::In.ReadLine(); if ($l -eq $null) { break }\n"
            + "  $p = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($l.Trim()))\n"
            + "  [Console]::Out.WriteLine([GasSec]::Describe($p)); [Console]::Out.Flush()\n"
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

    private static final Pattern OK = Pattern.compile("GASSEC OK attrs=([0-9a-f]{1,8}) vol=([0-9a-f]{1,8}) idx=([0-9a-f]{1,8}:[0-9a-f]{1,8}) sddl=(\\S+)");
    private static final Pattern SELF = Pattern.compile("GASSEC SELF (.+)");

    private static Process helper;
    private static BlockingQueue<String> lines;
    private static OutputStream input;
    private static String selfImage;

    private WindowsSecurityHelper() {
    }

    /** The helper's own loaded image path as the OS reports it (starting the helper if needed). */
    public static synchronized String selfImage(Path candidate, Duration startup) throws IOException {
        ensure(candidate, startup);
        return selfImage;
    }

    /** One authoritative observation of {@code path}; fails closed (IOException) on any error or missed deadline. */
    public static synchronized Observation describe(Path candidate, Path path, Duration deadline) throws IOException {
        ensure(candidate, deadline.multipliedBy(6));
        lines.clear();
        try {
            input.write((Base64.getEncoder().encodeToString(path.toString().getBytes(StandardCharsets.UTF_8)) + "\n")
                    .getBytes(StandardCharsets.US_ASCII));
            input.flush();
            String line = lines.poll(deadline.toMillis(), TimeUnit.MILLISECONDS);
            if (line == null) {
                retire();
                throw new IOException("security observation missed its " + deadline.toMillis() + " ms deadline (helper retired)");
            }
            Matcher m = OK.matcher(line);
            if (!m.matches()) {
                if (!line.startsWith("GASSEC ERR ")) {
                    retire();
                }
                throw new IOException("no security observation for " + path + ": " + line);
            }
            return new Observation(Long.parseLong(m.group(1), 16), m.group(2), m.group(3), m.group(4));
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
        if (candidate == null) {
            throw new IOException("no candidate system PowerShell");
        }
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        Process p = new ProcessBuilder(candidate.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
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
            String first = q.poll(startup.toMillis(), TimeUnit.MILLISECONDS);
            Matcher m = first == null ? null : SELF.matcher(first);
            if (m == null || !m.matches()) {
                throw new IOException("security helper did not start within " + startup.toMillis() + " ms (" + first + ")");
            }
            helper = p;
            lines = q;
            input = p.getOutputStream();
            selfImage = m.group(1).strip();
            published = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while starting the security helper");
        } finally {
            if (!published) {
                p.descendants().forEach(ProcessHandle::destroyForcibly);
                p.destroyForcibly();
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
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
        }
    }
}
