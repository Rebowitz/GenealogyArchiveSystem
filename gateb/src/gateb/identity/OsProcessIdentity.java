package gateb.identity;

import gateb.identity.ProcessIdentityClassifier.Classification;
import gateb.identity.ProcessIdentityClassifier.Result;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * TEST-ONLY. The ADOPTED feasibility-branch E-1 process identity (D4-40 FP-02; GB-IR-01, PREP-009; owner approval D-1:
 * OS-native identity, Linux boot identity and kernel start ticks, versioned representation, trusted observation,
 * conservative Windows refusal, separate service accounts preserved). Adoption is within the feasibility branch only.
 * The former baseline ({@link ProcessIdentityClassifier#JAVA}) remains selectable only as an explicitly labelled
 * diagnostic control.
 * <p>
 * Outcomes: {@code SAME} (the recorded process is observed), {@code DIFFERENT} (the PID is observed with another
 * identity: reused), {@code ABSENT} (authoritative absence of the recorded process) and {@code REFUSE} (anything
 * else). Only ABSENT and DIFFERENT satisfy the process-identity part of E-1; every other E-1, E-2, fence, transaction,
 * host-binding and target-I/O condition still applies to a reclaim. An observation never turns uncertainty into
 * absence: an unreadable, malformed, timed-out, incomplete or unsupported observation is REFUSE.
 * <p>
 * <b>Linux</b> (initial PID namespace, trusted procfs). Before and after any negative observation the observer
 * verifies its observation context: {@code /proc/self/ns/pid} is the initial PID namespace; {@code /proc/self} names
 * this process's own PID and {@code /proc/self/status} lists exactly one NSpid equal to it (the procfs shows this
 * PID namespace's view); the TOPMOST mount at {@code /proc} is a {@code proc} filesystem of root {@code /}, without
 * {@code hidepid} (other than 0/off) or {@code subset=pid}; nothing is mounted on {@code /proc/<pid>},
 * {@code /proc/self}, {@code /proc/thread-self} or {@code /proc/sys/kernel}; the boot identity is a well-formed UUID.
 * A recorded identity of another boot is ABSENT (every process of an ended boot has ended). Within the boot, field 22
 * of {@code /proc/<pid>/stat} decides SAME or DIFFERENT; ABSENT requires {@code ENOENT} for {@code /proc/<pid>} itself
 * (read without following links) with the context re-verified afterwards. Any other error is REFUSE. Residual (out of
 * scope): an adversary with root can fabricate any procfs view.
 * <p>
 * <b>Windows</b> ({@link WindowsProcessQuery}): the process is opened with query-limited access and its creation time
 * read with {@code GetProcessTimes} on that handle, so the identity is tied to the opened process. ABSENT requires
 * BOTH kernel-authoritative facts: {@code OpenProcess} failed with {@code ERROR_INVALID_PARAMETER} (no process object
 * has that PID; an existing process the caller may not open yields {@code ERROR_ACCESS_DENIED}) AND a complete
 * {@code EnumProcesses} list (buffer not filled) omits the PID. A continuously present owner can therefore never read
 * ABSENT: it is SAME (openable) or REFUSE (access denied, as across the separate service accounts). Access denial,
 * an incomplete or failed enumeration, disagreement, a malformed answer or a missed deadline is REFUSE. A dead
 * owner's PID reused by a process this account cannot open is REFUSE until that process ends (availability only).
 */
public final class OsProcessIdentity {

    /** The inode of the initial PID namespace (Linux {@code PROC_PID_INIT_INO}). */
    public static final String INITIAL_PID_NAMESPACE = "pid:[4026531836]";

    /** Bound on one Windows observation, including helper output collection (FP-02 §8.5). */
    public static final Duration WINDOWS_DEADLINE = Duration.ofSeconds(20);

    public sealed interface Observation permits Present, Absent, Unknown {
        long pid();
    }

    /** The process exists and its identity was read (tied to the observed process). */
    public record Present(long pid, ProcessIdentityToken identity, boolean exited, String basis) implements Observation {
    }

    /** Authoritative absence: no process with this PID exists (or the recorded boot has ended). */
    public record Absent(long pid, String basis) implements Observation {
    }

    /** Neither identity nor authoritative absence established. */
    public record Unknown(long pid, String reason) implements Observation {
    }

    /** Result of a Windows query (from {@link WindowsProcessQuery}). */
    public sealed interface WinAnswer permits WinOpened, WinNotOpened, WinFailed {
    }

    /** Opened: creation FILETIME read on the handle; exit code {@code STILL_ACTIVE} (259) or another value, or unknown. */
    public record WinOpened(long created, String exit) implements WinAnswer {
    }

    /** Not opened: the Win32 error of OpenProcess and the enumeration state ({@code complete}, {@code incomplete}, {@code failed}). */
    public record WinNotOpened(int error, String enumeration, Boolean listed) implements WinAnswer {
    }

    /** No usable answer (helper unavailable, deadline, malformed output). */
    public record WinFailed(String reason) implements WinAnswer {
    }

    /** Seams for the self-check (synthetic procfs and Windows answers); production reads the real host. */
    public interface Host {
        boolean windows();

        long ownPid();

        /** Target of a symbolic link (e.g. {@code /proc/self/ns/pid}); empty when it cannot be read. */
        Optional<String> readLink(String path);

        String readText(String path) throws IOException;

        /** {@code /proc/<pid>} without following links: PRESENT, NO_ENTRY (ENOENT) or ERROR (anything else). */
        EntryState procEntry(long pid);

        WinAnswer windowsQuery(long pid);
    }

    public enum EntryState { PRESENT, NO_ENTRY, ERROR }

    private static final Host REAL = new RealHost();

    private OsProcessIdentity() {
    }

    /** This process's identity, to record in its token; {@link Unknown} means it must not acquire. */
    public static Observation self() {
        return self(REAL);
    }

    public static Observation self(Host host) {
        return observe(host, host.ownPid());
    }

    /** This process's canonical identity, or an exception naming why it cannot be established (no acquisition). */
    public static String selfToken() {
        Observation o = self();
        if (o instanceof Present p && !p.exited()) {
            return p.identity().canonical();
        }
        throw new IllegalStateException("own OS-native process identity unavailable: " + o);
    }

    public static Observation observe(long pid) {
        return observe(REAL, pid);
    }

    /** The E-1 process-identity decision for a recorded versioned identity (null: a legacy token). */
    public static Result classify(String recordedIdentity) {
        return classify(REAL, recordedIdentity);
    }

    public static Result classify(Host host, String recordedIdentity) {
        ProcessIdentityToken.Parsed parsed = ProcessIdentityToken.parse(recordedIdentity);
        if (!(parsed instanceof ProcessIdentityToken.Valid v)) {
            return refuse("recorded identity not usable: " + parsed);
        }
        ProcessIdentityToken rec = v.token();
        try {
            if (host.windows() != (rec instanceof ProcessIdentityToken.Windows)) {
                return refuse("recorded identity is for another platform: " + rec.canonical());
            }
            return host.windows() ? classifyWindows(host, (ProcessIdentityToken.Windows) rec)
                    : classifyLinux(host, (ProcessIdentityToken.Linux) rec);
        } catch (RuntimeException e) {
            return refuse("observation error " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static Result refuse(String why) {
        return new Result(Classification.REFUSE, why, Optional.empty());
    }

    public static Observation observe(Host host, long pid) {
        if (pid <= 0) {
            return new Unknown(pid, "invalid pid");
        }
        try {
            if (host.windows()) {
                return windowsObservation(pid, host.windowsQuery(pid));
            }
            Context ctx = linuxContext(host);
            if (ctx.problem() != null) {
                return new Unknown(pid, ctx.problem());
            }
            return linuxObserve(host, pid, ctx.bootId());
        } catch (RuntimeException e) {
            return new Unknown(pid, "observation error " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    // ---- Linux ----------------------------------------------------------------------------------------------------

    /** The verified observation context: the boot identity, or the reason it is not trusted. */
    record Context(String bootId, String problem) {
    }

    private static final Pattern NUMERIC_PROC = Pattern.compile("/proc/([0-9]+|self|thread-self|sys/kernel)(/.*)?");

    static Context linuxContext(Host host) {
        Optional<String> ns = host.readLink("/proc/self/ns/pid");
        if (ns.isEmpty()) {
            return new Context(null, "own PID namespace unreadable");
        }
        if (!ns.get().equals(INITIAL_PID_NAMESPACE)) {
            return new Context(null, "observer not in the initial PID namespace (" + ns.get() + ")");
        }
        long own = host.ownPid();
        Optional<String> selfLink = host.readLink("/proc/self");
        if (selfLink.isEmpty() || !selfLink.get().equals(Long.toString(own))) {
            return new Context(null, "/proc/self does not name this process (" + selfLink.orElse("unreadable") + " vs " + own
                    + "): procfs of another PID view");
        }
        try {
            String nspid = null;
            for (String line : host.readText("/proc/self/status").split("\n")) {
                if (line.startsWith("NSpid:")) {
                    nspid = line.substring(6).strip();
                }
            }
            if (nspid == null || !nspid.equals(Long.toString(own))) {
                return new Context(null, "NSpid " + nspid + " is not exactly this process's PID " + own + " (nested PID namespace)");
            }
            String mounts = mountProblem(host.readText("/proc/self/mountinfo"));
            if (mounts != null) {
                return new Context(null, mounts);
            }
            String boot = host.readText("/proc/sys/kernel/random/boot_id").strip();
            if (!ProcessIdentityToken.BOOT_ID.matcher(boot).matches()) {
                return new Context(null, "boot identity malformed");
            }
            return new Context(boot, null);
        } catch (IOException e) {
            return new Context(null, "observation context unreadable: " + e.getClass().getSimpleName());
        }
    }

    /** Null when the topmost {@code /proc} mount is a trusted procfs view without overmounts; else the problem. */
    static String mountProblem(String mountinfo) {
        String[] top = null;
        String topSuper = null;
        for (String line : mountinfo.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            int dash = line.indexOf(" - ");
            if (dash < 0) {
                return "mountinfo line malformed";
            }
            String[] f = line.substring(0, dash).split(" ");
            String[] tail = line.substring(dash + 3).split(" ");
            if (f.length < 6 || tail.length < 3) {
                return "mountinfo line malformed";
            }
            String mountPoint = f[4].replace("\\040", " ");
            if (mountPoint.equals("/proc")) {
                top = new String[] {f[3], f[5], tail[0]};
                topSuper = tail[2];
            } else if (NUMERIC_PROC.matcher(mountPoint).matches()) {
                return "a filesystem is mounted on " + mountPoint + " (procfs view overmounted)";
            }
        }
        if (top == null) {
            return "no /proc mount";
        }
        if (!top[2].equals("proc")) {
            return "the topmost /proc mount is " + top[2] + ", not proc";
        }
        if (!top[0].equals("/")) {
            return "the topmost /proc mount has root " + top[0] + ", not /";
        }
        for (String o : (top[1] + "," + topSuper).split(",")) {
            if (o.equals("subset=pid") || (o.startsWith("hidepid=") && !o.equals("hidepid=0") && !o.equals("hidepid=off"))) {
                return "procfs hides processes (" + o + ")";
            }
        }
        return null;
    }

    static Result classifyLinux(Host host, ProcessIdentityToken.Linux rec) {
        Context ctx = linuxContext(host);
        if (ctx.problem() != null) {
            return refuse("observation context not trusted: " + ctx.problem());
        }
        if (!ctx.bootId().equals(rec.bootId())) {
            return new Result(Classification.ABSENT, "recorded boot " + rec.bootId() + " has ended (current boot "
                    + ctx.bootId() + "); every process of it has ended", Optional.empty());
        }
        Observation o = linuxObserve(host, rec.pid(), ctx.bootId());
        if (o instanceof Unknown u) {
            return refuse("identity unknown: " + u.reason());
        }
        if (o instanceof Absent a) {
            Context after = linuxContext(host);
            if (after.problem() != null || !after.bootId().equals(ctx.bootId())) {
                return refuse("observation context changed during a negative observation: " + after.problem());
            }
            return new Result(Classification.ABSENT, a.basis(), Optional.empty());
        }
        Present p = (Present) o;
        return p.identity().equals(rec)
                ? new Result(Classification.SAME, "kernel start ticks equal (" + p.basis() + ")", Optional.empty())
                : new Result(Classification.DIFFERENT, "PID " + rec.pid() + " now has " + p.identity().canonical()
                        + " (" + p.basis() + ")", Optional.empty());
    }

    static Observation linuxObserve(Host host, long pid, String bootId) {
        String text;
        try {
            text = host.readText("/proc/" + pid + "/stat");
        } catch (NoSuchFileException e) {
            return entryGone(host, pid, "no /proc/" + pid);
        } catch (AccessDeniedException e) {
            return new Unknown(pid, "procfs entry not readable (access denied)");
        } catch (IOException e) {
            // ESRCH while the process ends during the read: absent only if its entry itself is now gone (ENOENT).
            return entryGone(host, pid, "ended during the observation");
        }
        return parseStat(pid, text, bootId);
    }

    private static Observation entryGone(Host host, long pid, String what) {
        return switch (host.procEntry(pid)) {
            case NO_ENTRY -> new Absent(pid, what + " (ENOENT for /proc/" + pid + " in the verified initial-namespace view)");
            case PRESENT -> new Unknown(pid, "/proc/" + pid + " exists but its stat could not be read");
            case ERROR -> new Unknown(pid, "/proc/" + pid + " could not be examined (not treated as absence)");
        };
    }

    /** Field 22 ({@code starttime}) of a {@code /proc/<pid>/stat} line; the command name may contain spaces and ')'. */
    public static Observation parseStat(long pid, String text, String bootId) {
        if (text == null) {
            return new Unknown(pid, "empty stat");
        }
        int open = text.indexOf('(');
        int close = text.lastIndexOf(')');
        if (open < 0 || close < open || close + 2 > text.length()) {
            return new Unknown(pid, "malformed stat (command field)");
        }
        String head = text.substring(0, open).strip();
        if (!head.equals(Long.toString(pid))) {
            return new Unknown(pid, "malformed stat (pid field " + head + ")");
        }
        String[] f = text.substring(close + 1).strip().split(" +");
        // f[0] is field 3 (state); field 22 (starttime) is f[19].
        if (f.length < 20) {
            return new Unknown(pid, "malformed stat (" + f.length + " fields after the command)");
        }
        long ticks;
        try {
            ticks = Long.parseLong(f[19]);
        } catch (NumberFormatException e) {
            return new Unknown(pid, "malformed stat (starttime " + f[19] + ")");
        }
        if (ticks < 0) {
            return new Unknown(pid, "starttime out of range " + ticks);
        }
        // A zombie (state Z) has ended but keeps its PID until reaped: reported SAME (conservative refusal) until then.
        return new Present(pid, new ProcessIdentityToken.Linux(bootId, pid, ticks), false,
                "kernel starttime " + ticks + " ticks since boot " + bootId + ", state " + f[0]);
    }

    // ---- Windows --------------------------------------------------------------------------------------------------

    static Observation windowsObservation(long pid, WinAnswer a) {
        if (a instanceof WinOpened o) {
            if (o.exit() == null || o.exit().equals("UNKNOWN")) {
                return new Unknown(pid, "opened, creation FILETIME " + o.created() + ", exit state unreadable");
            }
            // Exit code 259 is STILL_ACTIVE: a process that exited with 259 is indistinguishable, so it is treated as live.
            boolean exited = !o.exit().equals("STILL_ACTIVE") && !o.exit().equals("259");
            return new Present(pid, new ProcessIdentityToken.Windows(pid, o.created()), exited,
                    "opened (query-limited); creation FILETIME " + o.created() + " read on the handle; exit " + o.exit());
        }
        if (a instanceof WinNotOpened n) {
            if (n.error() == 87 && "complete".equals(n.enumeration()) && Boolean.FALSE.equals(n.listed())) {
                return new Absent(pid, "OpenProcess ERROR_INVALID_PARAMETER (no process object has this PID) and absent from "
                        + "a complete EnumProcesses list");
            }
            if (n.error() == 5) {
                return new Unknown(pid, "access denied (an existing process this account may not open; enumeration "
                        + n.enumeration() + ", listed " + n.listed() + "): not absence");
            }
            return new Unknown(pid, "not opened (error " + n.error() + "), enumeration " + n.enumeration() + ", listed "
                    + n.listed() + ": no authoritative absence");
        }
        return new Unknown(pid, "Windows observation failed: " + ((WinFailed) a).reason());
    }

    static Result classifyWindows(Host host, ProcessIdentityToken.Windows rec) {
        Observation o = windowsObservation(rec.pid(), host.windowsQuery(rec.pid()));
        if (o instanceof Unknown u) {
            return refuse("identity unknown: " + u.reason());
        }
        if (o instanceof Absent a) {
            return new Result(Classification.ABSENT, a.basis(), Optional.empty());
        }
        Present p = (Present) o;
        if (!p.identity().equals(rec)) {
            return new Result(Classification.DIFFERENT, "PID " + rec.pid() + " now has " + p.identity().canonical() + " ("
                    + p.basis() + ")", Optional.empty());
        }
        return p.exited()
                ? new Result(Classification.ABSENT, "the recorded process has exited (its object is still referenced; "
                        + p.basis() + ")", Optional.empty())
                : new Result(Classification.SAME, "creation time equal (" + p.basis() + ")", Optional.empty());
    }

    // ---- the real host --------------------------------------------------------------------------------------------

    private static final class RealHost implements Host {
        @Override
        public boolean windows() {
            return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        }

        @Override
        public long ownPid() {
            return ProcessHandle.current().pid();
        }

        @Override
        public Optional<String> readLink(String path) {
            try {
                return Optional.of(Files.readSymbolicLink(Path.of(path)).toString());
            } catch (IOException | UnsupportedOperationException | SecurityException e) {
                return Optional.empty();
            }
        }

        @Override
        public String readText(String path) throws IOException {
            return Files.readString(Path.of(path), StandardCharsets.ISO_8859_1);
        }

        @Override
        public EntryState procEntry(long pid) {
            try {
                BasicFileAttributes a = Files.readAttributes(Path.of("/proc", Long.toString(pid)), BasicFileAttributes.class,
                        LinkOption.NOFOLLOW_LINKS);
                return a.isDirectory() ? EntryState.PRESENT : EntryState.ERROR;
            } catch (NoSuchFileException e) {
                return EntryState.NO_ENTRY;
            } catch (IOException | RuntimeException e) {
                return EntryState.ERROR;
            }
        }

        @Override
        public WinAnswer windowsQuery(long pid) {
            return WindowsProcessQuery.query(pid, WINDOWS_DEADLINE);
        }
    }

    /** For evidence: the Linux observation context of this process (null problem when trusted). */
    public static String linuxContextReport() {
        Context c = linuxContext(REAL);
        return c.problem() == null ? "trusted boot=" + c.bootId() : "NOT TRUSTED: " + c.problem();
    }
}
