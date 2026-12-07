package gateb.run;

import gateb.identity.OsProcessIdentity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-40 FP-07 (GB-IR-06, PREP-006; owner approval D-5): the BOUNDED disposable-hosted-runner experiment for a
 * genuinely stalled RENAME on a local NTFS volume. No driver, dependency, privilege or service: two Windows PowerShell 5.1
 * processes with P/Invoke (Add-Type) and the pinned Sysinternals Handle (D4-37 AU-3).
 * <p>
 * <b>Hypothesis.</b> A holder process with a READ|HANDLE oplock ({@code FSCTL_REQUEST_OPLOCK}, level RH) on the source
 * file, opened with full sharing so that no sharing violation can occur, makes another process's
 * {@code MoveFileExW(source, destination)} wait in the kernel after its open succeeds, inside the rename itself
 * (a rename breaks Handle caching and the break requires acknowledgment), until the holder acknowledges by closing its
 * handle after a deliberate delay.
 * <p>
 * <b>Witness required</b> (all, else INCONCLUSIVE): the renamer's own thread (PID and TID it reported immediately before
 * the call) is observed in the Wait state with a kernel wait reason while the call has not returned; the holder's
 * break notification for exactly that file arrives after the rename started; the source keeps its name and bytes while
 * pending; the pinned Handle lists the renamer's and the holder's handles to the source; the call returns only after
 * the holder's close; a no-oplock control rename on the same volume returns promptly. Limitation recorded: the kernel
 * stack itself is not observable without debug privileges, which are not authorized.
 * <p>
 * <b>Owner termination</b> (observation, never required to mutate): with a rename pending, the E-1 decision on the
 * renamer's OS-native identity must REFUSE (owner live); the renamer is then terminated; whether its process ends,
 * and whether the rename completes, is cancelled, or mutates the namespace after the termination request and after the
 * holder's release, is recorded. Bounded: every wait has a deadline; both processes are destroyed at the end.
 * <p>
 * The real stalled COPY is not established by this mechanism (a rename stall is not a copy stall; a write on an open
 * handle breaks Read oplocks without acknowledgment, so it does not stall; a delayed open is a pre-copy stall): it stays
 * NOT RUN with that limitation.
 */
final class WinOplockExperiment {

    private static final String HOLDER = """
            using System;
            using System.Runtime.InteropServices;
            public static class GasHolder {
              [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
              static extern IntPtr CreateFileW(string n, uint a, uint s, IntPtr sa, uint d, uint f, IntPtr t);
              [DllImport("kernel32.dll", SetLastError = true)]
              static extern bool DeviceIoControl(IntPtr h, uint code, IntPtr inb, uint ins, IntPtr outb, uint outs, IntPtr ret, IntPtr ov);
              [DllImport("kernel32.dll", SetLastError = true)] static extern IntPtr CreateEventW(IntPtr a, bool m, bool i, IntPtr n);
              [DllImport("kernel32.dll", SetLastError = true)] static extern uint WaitForSingleObject(IntPtr h, uint ms);
              [DllImport("kernel32.dll", SetLastError = true)] static extern bool CloseHandle(IntPtr h);
              static string Now() { return DateTime.UtcNow.ToString("o"); }
              public static int Run(string path, int delayMs, int maxWaitMs) {
                IntPtr h = CreateFileW(path, 0x80000000, 7, IntPtr.Zero, 3, 0x40000000, IntPtr.Zero);
                if (h == new IntPtr(-1)) { Console.WriteLine("HOLDER OPEN-FAILED err=" + Marshal.GetLastWin32Error()); return 2; }
                IntPtr inb = Marshal.AllocHGlobal(12); IntPtr outb = Marshal.AllocHGlobal(24); IntPtr ov = Marshal.AllocHGlobal(32);
                for (int i = 0; i < 32; i++) { Marshal.WriteByte(ov, i, 0); }
                for (int i = 0; i < 24; i++) { Marshal.WriteByte(outb, i, 0); }
                Marshal.WriteInt16(outb, 0, 1); Marshal.WriteInt16(outb, 2, 24);
                IntPtr ev = CreateEventW(IntPtr.Zero, true, false, IntPtr.Zero);
                Marshal.WriteIntPtr(ov, 24, ev);
                Marshal.WriteInt16(inb, 0, 1); Marshal.WriteInt16(inb, 2, 12); Marshal.WriteInt32(inb, 4, 3); Marshal.WriteInt32(inb, 8, 1);
                bool done = DeviceIoControl(h, 0x00090240, inb, 12, outb, 24, IntPtr.Zero, ov);
                int err = Marshal.GetLastWin32Error();
                if (done || err != 997) { Console.WriteLine("HOLDER NOT-GRANTED done=" + done + " err=" + err); CloseHandle(h); return 3; }
                Console.WriteLine("HOLDER GRANTED level=RH " + Now()); Console.Out.Flush();
                uint w = WaitForSingleObject(ev, (uint)maxWaitMs);
                if (w != 0) { Console.WriteLine("HOLDER NO-BREAK wait=" + w + " " + Now()); CloseHandle(h); return 4; }
                Console.WriteLine("HOLDER BREAK new=" + Marshal.ReadInt32(outb, 8) + " flags=" + Marshal.ReadInt32(outb, 12) + " " + Now());
                Console.Out.Flush();
                System.Threading.Thread.Sleep(delayMs);
                Console.WriteLine("HOLDER CLOSE " + Now()); Console.Out.Flush();
                CloseHandle(h);
                return 0;
              }
            }
            """;

    private static final String RENAMER = """
            using System;
            using System.Runtime.InteropServices;
            public static class GasRenamer {
              [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)] static extern bool MoveFileExW(string a, string b, uint f);
              [DllImport("kernel32.dll")] static extern uint GetCurrentThreadId();
              public static int Run(string src, string dst) {
                Console.WriteLine("RENAMER TID " + GetCurrentThreadId());
                Console.WriteLine("RENAME START " + DateTime.UtcNow.ToString("o")); Console.Out.Flush();
                bool ok = MoveFileExW(src, dst, 0);
                int err = Marshal.GetLastWin32Error();
                Console.WriteLine("RENAME RETURNED ok=" + ok + " err=" + err + " " + DateTime.UtcNow.ToString("o")); Console.Out.Flush();
                return ok ? 0 : 1;
              }
            }
            """;

    private final Path work;
    private final List<Process> started = new ArrayList<>();

    WinOplockExperiment(Path work) {
        this.work = work;
    }

    private static String encoded(String csharp, String call) {
        String script = "$ErrorActionPreference = 'Stop'\nAdd-Type -TypeDefinition @'\n" + csharp + "'@\n" + "exit " + call + "\n";
        return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
    }

    private static String psq(Path p) {
        return "'" + p.toString().replace("'", "''") + "'";
    }

    private Process launch(String name, String csharp, String call) throws IOException {
        Path ps = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
        Process p = new ProcessBuilder(ps.toString(), "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded(csharp, call))
                .redirectErrorStream(true).redirectOutput(work.resolve(name + ".log").toFile()).start();
        started.add(p);
        return p;
    }

    private List<String> lines(String name) throws IOException {
        Path f = work.resolve(name + ".log");
        return Files.exists(f) ? Files.readAllLines(f, StandardCharsets.UTF_8) : List.of();
    }

    private String await(String name, String prefix, long millis) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        while (System.nanoTime() - deadline < 0) {
            for (String l : lines(name)) {
                if (l.startsWith(prefix)) {
                    return l;
                }
            }
            Thread.sleep(50);
        }
        return null;
    }

    private static Instant ts(String line) {
        if (line == null) {
            return null;
        }
        Matcher m = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}T\\S+Z)").matcher(line);
        return m.find() ? Instant.parse(m.group(1)) : null;
    }

    /** Thread state and wait reason of {@code tid} in {@code pid}, read with the OS's own process view. */
    private static String threadState(long pid, long tid) {
        try {
            Path ps = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            Process p = new ProcessBuilder(ps.toString(), "-NoProfile", "-NonInteractive", "-Command",
                    "$t = (Get-Process -Id " + pid + ").Threads | Where-Object { $_.Id -eq " + tid + " }; "
                            + "if ($t) { 'STATE ' + $t.ThreadState + ' ' + $(if ($t.ThreadState -eq 'Wait') { $t.WaitReason } else { '-' }) } else { 'STATE absent' }")
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            return p.waitFor(30, TimeUnit.SECONDS) ? out : "STATE timeout";
        } catch (Exception e) {
            return "STATE error " + e.getClass().getSimpleName();
        }
    }

    private static String handles(long pid, Path dir) {
        String handle = System.getenv("GATEB_HANDLE");
        if (handle == null) {
            return "pinned Handle not provided";
        }
        try {
            Process p = new ProcessBuilder(handle, "-accepteula", "-nobanner", "-p", Long.toString(pid), dir.toString())
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip().replaceAll("\\s+", " ");
            return p.waitFor(60, TimeUnit.SECONDS) ? out : "timeout";
        } catch (Exception e) {
            return "error " + e.getClass().getSimpleName();
        }
    }

    record Result(boolean controlPrompt, boolean witness, Map<String, Object> evidence, List<String> missing, String termination) {
    }

    Result run() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        Path dir = Files.createDirectories(work.resolve("oplock-vol"));
        byte[] bytes = "Gate B D-5 oplock experiment manufactured bytes\n".repeat(200).getBytes(StandardCharsets.UTF_8);
        try {
            // A. no-oplock control
            Path c1 = Files.write(dir.resolve("control-src.bin"), bytes);
            Path c2 = dir.resolve("control-dst.bin");
            Process r0 = launch("control-renamer", RENAMER, "[GasRenamer]::Run(" + psq(c1) + ", " + psq(c2) + ")");
            String s0 = await("control-renamer", "RENAME START", 90_000);
            String d0 = await("control-renamer", "RENAME RETURNED", 60_000);
            r0.waitFor(30, TimeUnit.SECONDS);
            long ms0 = s0 == null || d0 == null ? -1 : java.time.Duration.between(ts(s0), ts(d0)).toMillis();
            boolean controlPrompt = d0 != null && d0.contains("ok=True") && ms0 >= 0 && ms0 < 2000 && Files.exists(c2);
            e.put("A no-oplock control", "rename returned in " + ms0 + " ms: " + d0 + "; destination present " + Files.exists(c2));

            // B. stall with delayed acknowledgment
            Path src = Files.write(dir.resolve("stall-src.bin"), bytes);
            Path dst = dir.resolve("stall-dst.bin");
            int delay = 25_000;
            launch("holder", HOLDER, "[GasHolder]::Run(" + psq(src) + ", " + delay + ", 120000)");
            String granted = await("holder", "HOLDER GRANTED", 90_000);
            e.put("B holder", granted == null ? String.join(" | ", lines("holder")) : granted);
            if (granted == null) {
                missing.add("the RH oplock was not granted");
                return new Result(controlPrompt, false, e, missing, "not reached");
            }
            Process r1 = launch("renamer", RENAMER, "[GasRenamer]::Run(" + psq(src) + ", " + psq(dst) + ")");
            String tidLine = await("renamer", "RENAMER TID", 90_000);
            String start = await("renamer", "RENAME START", 10_000);
            Thread.sleep(3000);
            String returnedEarly = await("renamer", "RENAME RETURNED", 1);
            String break1 = await("holder", "HOLDER BREAK", 1);
            long tid = tidLine == null ? -1 : Long.parseLong(tidLine.replaceAll("\\D+", ""));
            String state = tid < 0 ? "no TID" : threadState(r1.pid(), tid);
            boolean nameKept = Files.exists(src) && !Files.exists(dst) && java.util.Arrays.equals(Files.readAllBytes(src), bytes);
            String hRenamer = handles(r1.pid(), dir);
            e.put("B renamer", "pid " + r1.pid() + ", " + tidLine + ", " + start);
            e.put("B after 3 s: call returned", String.valueOf(returnedEarly));
            e.put("B after 3 s: renamer thread (OS process view)", state);
            e.put("B holder break notification", String.valueOf(break1));
            e.put("B namespace and bytes unchanged while pending", nameKept);
            e.put("B pinned Handle, renamer handles in the volume", hRenamer);
            String done = await("renamer", "RENAME RETURNED", 120_000);
            String close = await("holder", "HOLDER CLOSE", 1);
            r1.waitFor(30, TimeUnit.SECONDS);
            e.put("B holder close (acknowledgment)", String.valueOf(close));
            e.put("B rename returned", String.valueOf(done));
            boolean afterClose = done != null && close != null && !ts(done).isBefore(ts(close));
            boolean breakAfterStart = break1 != null && start != null && !ts(break1).isBefore(ts(start));
            boolean kernelWait = state.startsWith("STATE Wait") && !state.contains("UserRequest") && !state.contains("absent");
            boolean renamerHandle = hRenamer.contains("stall-src.bin");
            boolean moved = Files.exists(dst) && !Files.exists(src) && java.util.Arrays.equals(Files.readAllBytes(dst), bytes);
            e.put("B final namespace", "destination present with the same bytes " + moved);
            if (returnedEarly != null) {
                missing.add("the rename returned within 3 s (no stall)");
            }
            if (!breakAfterStart) {
                missing.add("no holder break notification after the rename started");
            }
            if (!kernelWait) {
                missing.add("the renamer thread was not observed in a kernel wait (" + state + ")");
            }
            if (!nameKept) {
                missing.add("the namespace or bytes changed while the rename was pending");
            }
            if (!renamerHandle) {
                missing.add("the pinned Handle did not list the renamer's handle to the source");
            }
            if (!afterClose) {
                missing.add("the rename did not return only after the holder's close");
            }
            if (!moved) {
                missing.add("the rename did not complete after the release");
            }

            // C. owner-live refusal and owner termination while the rename is pending
            String termination;
            Path src2 = Files.write(dir.resolve("term-src.bin"), bytes);
            Path dst2 = dir.resolve("term-dst.bin");
            launch("holder2", HOLDER, "[GasHolder]::Run(" + psq(src2) + ", 20000, 120000)");
            if (await("holder2", "HOLDER GRANTED", 90_000) == null) {
                termination = "not reached (oplock not granted)";
            } else {
                Process r2 = launch("renamer2", RENAMER, "[GasRenamer]::Run(" + psq(src2) + ", " + psq(dst2) + ")");
                await("renamer2", "RENAME START", 90_000);
                Thread.sleep(3000);
                OsProcessIdentity.Observation id = OsProcessIdentity.observe(r2.pid());
                String e1 = id instanceof OsProcessIdentity.Present p
                        ? OsProcessIdentity.classify(p.identity().canonical()).classification() + "" : "identity unavailable: " + id;
                boolean pendingBefore = await("renamer2", "RENAME RETURNED", 1) == null;
                Instant killAt = Instant.now();
                r2.destroyForcibly();
                List<String> life = new ArrayList<>();
                Instant goneAt = null;
                for (int i = 0; i < 80 && goneAt == null; i++) {
                    OsProcessIdentity.Observation o = OsProcessIdentity.observe(r2.pid());
                    boolean present = o instanceof OsProcessIdentity.Present pp && !pp.exited();
                    if (!present) {
                        goneAt = Instant.now();
                    }
                    if (i % 4 == 0) {
                        life.add((java.time.Duration.between(killAt, Instant.now()).toMillis()) + "ms:" + (present ? "live" : "ended"));
                    }
                    Thread.sleep(500);
                }
                String close2 = await("holder2", "HOLDER CLOSE", 40_000);
                Thread.sleep(2000);
                boolean renamedAfterTermination = Files.exists(dst2);
                boolean sourceKept = Files.exists(src2);
                termination = "E-1 while pending " + e1 + " (owner-live refusal expected); pending before termination " + pendingBefore
                        + "; renamer process ended " + (goneAt == null ? "NOT within 40 s" : java.time.Duration.between(killAt, goneAt).toMillis() + " ms after TerminateProcess")
                        + " (holder close " + close2 + "); lifecycle " + life + "; after the release: destination present " + renamedAfterTermination
                        + ", source present " + sourceKept + " -> " + (renamedAfterTermination ? "the pending rename COMPLETED after the owner's termination request"
                        : sourceKept ? "the pending rename was CANCELLED (no namespace mutation)" : "namespace ambiguous");
                if (!e1.equals("SAME")) {
                    missing.add("owner-live refusal not observed (E-1 " + e1 + ")");
                }
            }
            e.put("C owner termination while pending", termination);
            boolean witness = missing.isEmpty() && controlPrompt;
            return new Result(controlPrompt, witness, e, missing, termination);
        } finally {
            for (Process p : started) {
                p.descendants().forEach(ProcessHandle::destroyForcibly);
                p.destroyForcibly();
            }
        }
    }
}
