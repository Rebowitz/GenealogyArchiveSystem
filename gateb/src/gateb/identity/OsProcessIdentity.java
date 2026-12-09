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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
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
 * <b>Linux</b> (initial PID namespace, trusted procfs; D4-41 CP-01). The observer establishes its observation
 * context: {@code /proc/self} names this process's own PID, and every further read uses the RESOLVED
 * {@code /proc/<own pid>} paths; its {@code ns/pid} is the initial PID namespace; its {@code status} lists exactly one
 * NSpid equal to the PID; its {@code mountinfo} shows EXACTLY ONE mount at {@code /proc} (stacked mounts are
 * ambiguous and refused), whose parent is the root mount (not itself overmounted), of type {@code proc}, root
 * {@code /}, without {@code hidepid} (other than 0/off) or {@code subset=pid}; nothing is mounted on or above any
 * relevant path ({@code /proc/<pid>}, {@code /proc/self}, {@code /proc/thread-self}, {@code /proc/sys},
 * {@code /proc/sys/kernel}, {@code /proc/sys/kernel/random}, the boot identity); the {@code st_dev} of {@code /proc},
 * of the resolved self paths, of the boot identity and of the observed {@code /proc/<pid>} and its {@code stat} equals
 * that mount's device (misbound paths refused); the boot identity is a well-formed UUID. The SAME context (boot, mount
 * id, device, options and machine identity) is re-established AFTER every observation that permits a reclaim: ABSENT
 * (ENOENT for {@code /proc/<pid>} itself, read without following links), DIFFERENT (other start ticks) and an ended
 * boot (which additionally requires this host's machine identity; the token's binding to the designated installation
 * host is checked by the caller before E-1). Any other error, an unreadable, hidden, malformed or incomplete
 * observation, or a changed context is REFUSE. Within a boot a same-PID/same-tick collision reads SAME (conservative).
 * Out of scope: privileged adversarial fabrication of kernel or procfs views; ordinary misconfiguration is detected.
 * <p>
 * <b>Windows</b> ({@link WindowsProcessQuery}; D4-41 CP-01): creation time and termination (signaled handle) are read
 * on the same opened process object. ABSENT requires the primary observation, a successful, complete, system-wide
 * {@code EnumProcesses} list (scope established by the System process and the helper's own PID) that omits the PID,
 * corroborated by a second such list and by {@code OpenProcess} failing with {@code ERROR_INVALID_PARAMETER} twice;
 * any listing, access denial, incomplete or failed enumeration, unestablished scope, disagreement, malformed answer or
 * missed end-to-end deadline is REFUSE. A signaled handle (terminated object, possibly kept by a retained handle) with
 * equal creation time is ABSENT for E-1; E-2 and the target-I/O conditions still apply. Termination is never inferred
 * from an exit code alone; exit 259 is live. A continuously present owner can never read ABSENT.
 */
public final class OsProcessIdentity {

    /** The inode of the initial PID namespace (Linux {@code PROC_PID_INIT_INO}). */
    public static final String INITIAL_PID_NAMESPACE = "pid:[4026531836]";

    /**
     * END-TO-END bound on one Windows observation (D4-41 CP-01): lock acquisition, helper start-up (when needed), the
     * request write and the answer. A missed bound is REFUSE, never absence.
     */
    public static final Duration WINDOWS_DEADLINE = Duration.ofSeconds(60);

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

    /**
     * Opened: creation FILETIME read on the handle; exit code ({@code STILL_ACTIVE} = 259, a number, or {@code UNKNOWN});
     * the handle's signal state ({@code signaled} = the process object has terminated, {@code unsignaled},
     * {@code unavailable} when SYNCHRONIZE access was denied, {@code error}).
     */
    public record WinOpened(long created, String exit, String signal) implements WinAnswer {
        /** A consistent synthetic answer (self-check): signaled exactly when the exit code is not STILL_ACTIVE. */
        public static WinOpened consistent(long created, String exit) {
            return new WinOpened(created, exit, exit.equals("STILL_ACTIVE") || exit.equals("259") ? "unsignaled"
                    : exit.equals("UNKNOWN") ? "error" : "signaled");
        }
    }

    /** One EnumProcesses observation: {@code complete}/{@code incomplete}/{@code failed}, listed, scope ({@code system} when it holds PID 4 and the helper). */
    public record WinEnum(String state, Boolean listed, String scope) {
        boolean omitsWithSystemScope() {
            return "complete".equals(state) && Boolean.FALSE.equals(listed) && "system".equals(scope);
        }
    }

    /** Not opened: the OpenProcess errors of two attempts and the enumerations taken around the second attempt. */
    public record WinNotOpened(int error, int error2, WinEnum first, WinEnum second) implements WinAnswer {
        /** A synthetic answer whose two observations agree (self-check). */
        public static WinNotOpened both(int error, String enumeration, Boolean listed) {
            WinEnum e = new WinEnum(enumeration, listed, "complete".equals(enumeration) ? "system" : "unknown");
            return new WinNotOpened(error, error, e, e);
        }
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

        /** {@code st_dev} of a path, not following a final link; empty when it cannot be examined. */
        OptionalLong device(String path);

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
            return linuxObserve(host, pid, ctx);
        } catch (RuntimeException e) {
            return new Unknown(pid, "observation error " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    // ---- Linux ----------------------------------------------------------------------------------------------------

    /**
     * The verified observation context (D4-41 CP-01): the boot identity, the identity of the one visible procfs mount
     * (mount id, device, options) and the designated host's machine identity, or the reason the context is not trusted.
     * Two contexts are the same context only when {@link #fingerprint()} is equal.
     */
    record Context(String bootId, String fingerprint, long procDevice, String machineId, String problem) {
        static Context untrusted(String problem) {
            return new Context(null, null, -1, null, problem);
        }
    }

    /** Relevant procfs paths: the target and self PID directories, /proc/self, /proc/thread-self and the boot identity chain. */
    private static final Pattern RELEVANT_PROC = Pattern.compile(
            "/proc/([0-9]+|self|thread-self)(/.*)?|/proc/sys|/proc/sys/kernel|/proc/sys/kernel/random|/proc/sys/kernel/random/boot_id");
    private static final Pattern MACHINE_ID = Pattern.compile("[0-9a-f]{32}");

    static Context linuxContext(Host host) {
        Optional<String> selfLink = host.readLink("/proc/self");
        long own = host.ownPid();
        if (selfLink.isEmpty() || !selfLink.get().equals(Long.toString(own))) {
            return Context.untrusted("/proc/self does not name this process (" + selfLink.orElse("unreadable") + " vs " + own
                    + "): procfs of another PID view");
        }
        // Every further observation uses the RESOLVED self directory, bound below to the visible procfs mount.
        String selfDir = "/proc/" + own;
        Optional<String> ns = host.readLink(selfDir + "/ns/pid");
        if (ns.isEmpty()) {
            return Context.untrusted("own PID namespace unreadable");
        }
        if (!ns.get().equals(INITIAL_PID_NAMESPACE)) {
            return Context.untrusted("observer not in the initial PID namespace (" + ns.get() + ")");
        }
        try {
            String nspid = null;
            for (String line : host.readText(selfDir + "/status").split("\n")) {
                if (line.startsWith("NSpid:")) {
                    if (nspid != null) {
                        return Context.untrusted("status lists NSpid twice");
                    }
                    nspid = line.substring(6).strip();
                }
            }
            if (nspid == null || !nspid.equals(Long.toString(own))) {
                return Context.untrusted("NSpid " + nspid + " is not exactly this process's PID " + own + " (nested PID namespace)");
            }
            ProcMount mount = visibleProcMount(host.readText(selfDir + "/mountinfo"));
            if (mount.problem() != null) {
                return Context.untrusted(mount.problem());
            }
            // Bind the resolved paths actually read to the visible procfs mount (st_dev of each equals its device).
            for (String p : List.of("/proc", selfDir, selfDir + "/status", selfDir + "/mountinfo", selfDir + "/ns",
                    "/proc/sys/kernel/random/boot_id")) {
                OptionalLong dev = host.device(p);
                if (dev.isEmpty()) {
                    return Context.untrusted(p + " could not be examined (device unknown)");
                }
                if (dev.getAsLong() != mount.device()) {
                    return Context.untrusted(p + " is not on the visible procfs mount (device " + dev.getAsLong() + " vs "
                            + mount.device() + "): misbound observation path");
                }
            }
            String boot = host.readText("/proc/sys/kernel/random/boot_id").strip();
            if (!ProcessIdentityToken.BOOT_ID.matcher(boot).matches()) {
                return Context.untrusted("boot identity malformed");
            }
            String machine;
            try {
                machine = host.readText("/etc/machine-id").strip();
            } catch (IOException e) {
                machine = null;
            }
            if (machine != null && !MACHINE_ID.matcher(machine).matches()) {
                machine = null;
            }
            return new Context(boot, boot + "|" + mount.id() + "|" + mount.device() + "|" + mount.options() + "|" + machine,
                    mount.device(), machine, null);
        } catch (IOException e) {
            return Context.untrusted("observation context unreadable: " + e.getClass().getSimpleName());
        }
    }

    /** The one visible procfs mount at {@code /proc}: its mount id, device and options, or why it is not established. */
    record ProcMount(String id, long device, String options, String problem) {
        static ProcMount bad(String problem) {
            return new ProcMount(null, -1, null, problem);
        }
    }

    /** Linux {@code makedev} (glibc encoding of {@code st_dev}). */
    public static long makedev(long major, long minor) {
        return ((major & 0xfffff000L) << 32) | ((major & 0xfffL) << 8) | ((minor & 0xffffff00L) << 12) | (minor & 0xffL);
    }

    /** Decodes mountinfo octal escapes ({@code \040}, {@code \011}, {@code \012}, {@code \134}). */
    public static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 4 <= s.length() && s.substring(i + 1, i + 4).matches("[0-7]{3}")) {
                b.append((char) Integer.parseInt(s.substring(i + 1, i + 4), 8));
                i += 3;
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    /** Null problem when exactly one procfs mount is visible at /proc, its parent is the root mount and nothing relevant is mounted over or above the observed paths. */
    static ProcMount visibleProcMount(String mountinfo) {
        record M(String id, String parent, String devNo, String root, String point, String opts, String type, String superOpts) {
        }
        List<M> all = new ArrayList<>();
        for (String line : mountinfo.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            int dash = line.indexOf(" - ");
            if (dash < 0) {
                return ProcMount.bad("mountinfo line malformed");
            }
            String[] f = line.substring(0, dash).split(" ");
            String[] tail = line.substring(dash + 3).split(" ");
            if (f.length < 6 || tail.length < 3 || !f[0].matches("[0-9]+") || !f[1].matches("[0-9]+") || !f[2].matches("[0-9]+:[0-9]+")) {
                return ProcMount.bad("mountinfo line malformed");
            }
            all.add(new M(f[0], f[1], f[2], unescape(f[3]), unescape(f[4]), f[5], tail[0], tail[2]));
        }
        List<M> procs = all.stream().filter(m -> m.point().equals("/proc")).toList();
        if (procs.isEmpty()) {
            return ProcMount.bad("no /proc mount");
        }
        if (procs.size() > 1) {
            return ProcMount.bad(procs.size() + " mounts stacked at /proc (ambiguous visible procfs)");
        }
        M proc = procs.get(0);
        List<M> parents = all.stream().filter(m -> m.id().equals(proc.parent())).toList();
        if (parents.size() != 1 || !parents.get(0).point().equals("/")) {
            return ProcMount.bad("the /proc mount's parent is not the root mount (mount-parent chain not established)");
        }
        M root = parents.get(0);
        if (all.stream().anyMatch(m -> m.point().equals("/") && m.parent().equals(root.id()))) {
            return ProcMount.bad("the root mount holding /proc is itself overmounted (ambiguous visible root)");
        }
        for (M m : all) {
            if (m != proc && m.point().startsWith("/proc/") && RELEVANT_PROC.matcher(m.point()).matches()) {
                return ProcMount.bad("a filesystem is mounted on " + m.point() + " (procfs view overmounted)");
            }
        }
        if (!proc.type().equals("proc")) {
            return ProcMount.bad("the /proc mount is " + proc.type() + ", not proc");
        }
        if (!proc.root().equals("/")) {
            return ProcMount.bad("the /proc mount has root " + proc.root() + ", not /");
        }
        for (String o : (proc.opts() + "," + proc.superOpts()).split(",")) {
            if (o.equals("subset=pid") || (o.startsWith("hidepid=") && !o.equals("hidepid=0") && !o.equals("hidepid=off"))) {
                return ProcMount.bad("procfs hides processes (" + o + ")");
            }
        }
        String[] mm = proc.devNo().split(":");
        return new ProcMount(proc.id(), makedev(Long.parseLong(mm[0]), Long.parseLong(mm[1])), proc.opts() + ";" + proc.superOpts(), null);
    }

    /** Compatibility for evidence and tests: null when the visible /proc mount is trusted, else the problem. */
    static String mountProblem(String mountinfo) {
        return visibleProcMount(mountinfo).problem();
    }

    static Result classifyLinux(Host host, ProcessIdentityToken.Linux rec) {
        Context before = linuxContext(host);
        if (before.problem() != null) {
            return refuse("observation context not trusted: " + before.problem());
        }
        Result r;
        if (!before.bootId().equals(rec.bootId())) {
            // A different boot permits reclaim only with the designated host's machine identity established (the token's
            // host binding to this installation host is checked by the caller before E-1, EffectIntervals).
            if (before.machineId() == null) {
                return refuse("recorded boot differs but this host's machine identity is not established");
            }
            r = new Result(Classification.ABSENT, "recorded boot " + rec.bootId() + " has ended (current boot " + before.bootId()
                    + ", machine " + before.machineId() + "); every process of it has ended", Optional.empty());
        } else {
            Observation o = linuxObserve(host, rec.pid(), before);
            if (o instanceof Unknown u) {
                return refuse("identity unknown: " + u.reason());
            }
            if (o instanceof Present p && p.identity().equals(rec)) {
                return new Result(Classification.SAME, "kernel start ticks equal (" + p.basis() + ")", Optional.empty());
            }
            r = o instanceof Absent a ? new Result(Classification.ABSENT, a.basis(), Optional.empty())
                    : new Result(Classification.DIFFERENT, "PID " + rec.pid() + " now has " + ((Present) o).identity().canonical()
                            + " (" + ((Present) o).basis() + ")", Optional.empty());
        }
        // Every reclaim-permitting outcome (ABSENT, DIFFERENT, ended boot) requires the SAME trusted context afterwards.
        Context after = linuxContext(host);
        if (after.problem() != null || !after.fingerprint().equals(before.fingerprint())) {
            return refuse("observation context changed or untrusted after a reclaim-permitting observation ("
                    + r.classification() + "): " + (after.problem() != null ? after.problem() : "context differs"));
        }
        return r;
    }

    static Observation linuxObserve(Host host, long pid, Context ctx) {
        String dir = "/proc/" + pid;
        String text;
        try {
            text = host.readText(dir + "/stat");
        } catch (NoSuchFileException e) {
            return entryGone(host, pid, "no /proc/" + pid);
        } catch (AccessDeniedException e) {
            return new Unknown(pid, "procfs entry not readable (access denied)");
        } catch (IOException e) {
            // ESRCH while the process ends during the read: absent only if its entry itself is now gone (ENOENT).
            return entryGone(host, pid, "ended during the observation");
        }
        // The stat actually read must be on the visible procfs mount.
        for (String p : List.of(dir, dir + "/stat")) {
            OptionalLong dev = host.device(p);
            if (dev.isEmpty()) {
                return new Unknown(pid, p + " could not be examined after its read (not identity, not absence)");
            }
            if (dev.getAsLong() != ctx.procDevice()) {
                return new Unknown(pid, p + " is not on the visible procfs mount: misbound stat path");
            }
        }
        return parseStat(pid, text, ctx.bootId());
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
            boolean stillActive = o.exit().equals("STILL_ACTIVE") || o.exit().equals("259");
            String basis = "opened; creation FILETIME " + o.created() + ", signal " + o.signal() + ", exit " + o.exit()
                    + " (all read on the same handle)";
            return switch (o.signal()) {
                // Signaled: the process object has terminated (its pending I/O completed or was cancelled before
                // termination completed, per TerminateProcess/ExitProcess documentation). A retained handle can keep the
                // object and its PID; E-2 and the target-I/O conditions still apply to any reclaim.
                case "signaled" -> new Present(pid, new ProcessIdentityToken.Windows(pid, o.created()), true, basis);
                // Unsignaled: live. An exit code other than STILL_ACTIVE would disagree: no decision.
                case "unsignaled" -> stillActive && !o.exit().equals("UNKNOWN")
                        ? new Present(pid, new ProcessIdentityToken.Windows(pid, o.created()), false, basis)
                        : new Unknown(pid, "contradictory observation: handle unsignaled but exit " + o.exit());
                // SYNCHRONIZE denied: the identity is read, but termination is never inferred from the exit code alone.
                case "unavailable" -> stillActive
                        ? new Present(pid, new ProcessIdentityToken.Windows(pid, o.created()), false, basis)
                        : new Present(pid, new ProcessIdentityToken.Windows(pid, o.created()), false,
                                basis + "; termination NOT affirmatively observed (no SYNCHRONIZE access): treated as live");
                default -> new Unknown(pid, "opened, creation FILETIME " + o.created() + ", termination state unreadable");
            };
        }
        if (a instanceof WinNotOpened n) {
            String seen = "OpenProcess errors " + n.error() + "/" + n.error2() + ", enumerations " + n.first() + " and " + n.second();
            boolean listedAnywhere = Boolean.TRUE.equals(n.first().listed()) || Boolean.TRUE.equals(n.second().listed());
            if (n.first().omitsWithSystemScope() && n.second().omitsWithSystemScope() && n.error() == 87 && n.error2() == 87) {
                return new Absent(pid, "two complete system-wide EnumProcesses lists omit the PID, corroborated by OpenProcess "
                        + "ERROR_INVALID_PARAMETER twice (" + seen + ")");
            }
            if (listedAnywhere) {
                return new Unknown(pid, "the PID is listed but could not be opened (" + seen + "): an existing process, not absence");
            }
            if (n.error() == 5 || n.error2() == 5) {
                return new Unknown(pid, "access denied without established absence (" + seen + "): not absence");
            }
            return new Unknown(pid, "no authoritative absence (" + seen + ")");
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
                ? new Result(Classification.ABSENT, "the recorded process object has terminated (signaled handle; the object "
                        + "may still be referenced by a retained handle; " + p.basis() + ")", Optional.empty())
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
        public OptionalLong device(String path) {
            try {
                Object d = Files.getAttribute(Path.of(path), "unix:dev", LinkOption.NOFOLLOW_LINKS);
                return d instanceof Long l ? OptionalLong.of(l) : OptionalLong.empty();
            } catch (IOException | RuntimeException e) {
                return OptionalLong.empty();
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
