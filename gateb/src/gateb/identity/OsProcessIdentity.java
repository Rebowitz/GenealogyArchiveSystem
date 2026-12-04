package gateb.identity;

import gateb.identity.ProcessIdentityClassifier.Classification;
import gateb.identity.ProcessIdentityClassifier.Result;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY <b>CANDIDATE</b> process identity for E-1 (D4-39 CW-1; GB-IR-01, GAS-GB-PREP-009). Not adopted: the
 * accepted mechanism under test remains {@link ProcessIdentityClassifier#JAVA}, whose adverse observations are preserved.
 * <p>
 * The candidate replaces the two facts the baseline mis-reads:
 * <ul>
 *   <li><b>Linux, wall-clock dependence.</b> Java derives {@code startInstant} from the boot time in {@code /proc/stat},
 *       which the kernel recomputes from the wall clock, so a clock step changes a live process's "start" (SD-07 P1
 *       point 5). The candidate uses the kernel's own start time, field 22 of {@code /proc/<pid>/stat}, in clock ticks
 *       since boot: it is never recomputed. The token stores it in {@code effect_owner_started_at} as
 *       {@code 1970-01-01T00:00:00Z + ticks µs}, an opaque encoding (equality only), so the accepted column type is
 *       kept; using the column this way is a <b>representation change that needs an owner decision</b>.</li>
 *   <li><b>Windows, access denial read as absence.</b> {@code ProcessHandle.of} opens the process with
 *       query-limited rights; for a process of another virtual service account this is denied and Java returns
 *       empty, which the baseline classifies ABSENT (SD-07, SD-11/13 Proof 2 (f)). The candidate opens the process
 *       the same way, and when that fails consults the system process list, which is complete regardless of access
 *       (Toolhelp snapshot through {@code ProcessHandle.allProcesses()}, corroborated by {@code tasklist.exe}). Only a
 *       PID missing from both lists is ABSENT; a listed but unopenable PID is UNKNOWN, so E-1 refuses.</li>
 * </ul>
 * No privilege, account change, native library or dependency is introduced. An inaccessible, malformed or ambiguous
 * observation is never absence.
 * <p>
 * Linux namespace policy (candidate): a recorded PID is only comparable inside the PID namespace that recorded it.
 * The candidate records and compares only in the <b>initial</b> PID namespace (inode {@code 0xEFFFFFFC}, the kernel's
 * {@code PROC_PID_INIT_INO}); elsewhere it refuses. A procfs mounted with {@code hidepid} or {@code subset=pid}
 * hides processes, so a missing entry is then UNKNOWN. Boot identity: after a reboot every recorded process has
 * ended, and the only misreading a new boot can cause is a PID with identical start ticks read as SAME, which refuses
 * (availability, never safety); a permanent representation would add {@code /proc/sys/kernel/random/boot_id}.
 */
public final class OsProcessIdentity {

    /** The inode of the initial PID namespace (Linux {@code PROC_PID_INIT_INO}). */
    public static final String INITIAL_PID_NAMESPACE = "pid:[4026531836]";

    public sealed interface Observation permits Present, Absent, Unknown {
        long pid();
    }

    /** The process exists and its identity was read. */
    public record Present(long pid, Instant encodedStart, String basis) implements Observation {
    }

    /** Absence established: the PID is in no complete process list visible to this observer. */
    public record Absent(long pid, String basis) implements Observation {
    }

    /** Neither presence with identity nor absence established (access, namespace, hidepid, malformed, error). */
    public record Unknown(long pid, String reason) implements Observation {
    }

    /** Seams for the self-check (synthetic procfs text and process lists); production reads the real host. */
    public interface Host {
        boolean windows();

        Optional<String> ownPidNamespace();

        Optional<String> procHiding();

        String readStat(long pid) throws IOException;

        boolean procEntryExists(long pid);

        Optional<Optional<Instant>> javaOpen(long pid);

        Optional<Boolean> listedByJava(long pid);

        Optional<Boolean> listedByTasklist(long pid);
    }

    private static final Host REAL = new RealHost();

    private OsProcessIdentity() {
    }

    /** This process's identity, to record in its token; {@link Unknown} means it must not acquire. */
    public static Observation self() {
        return observe(REAL, ProcessHandle.current().pid());
    }

    public static Observation observe(long pid) {
        return observe(REAL, pid);
    }

    /** The E-1 decision for a recorded {@code (pid, encoded start)}: same contract as the baseline classifier. */
    public static Result classify(long recordedPid, Instant recordedStart) {
        return classify(REAL, recordedPid, recordedStart);
    }

    public static Result classify(Host host, long recordedPid, Instant recordedStart) {
        if (recordedPid <= 0 || recordedStart == null || !recordedStart.equals(StartInstants.canonical(recordedStart))) {
            return new Result(Classification.REFUSE, "invalid recorded token", Optional.empty());
        }
        Observation o = observe(host, recordedPid);
        if (o instanceof Absent a) {
            return new Result(Classification.ABSENT, a.basis(), Optional.empty());
        }
        if (o instanceof Unknown u) {
            return new Result(Classification.REFUSE, "identity unknown: " + u.reason(), Optional.empty());
        }
        Present p = (Present) o;
        return p.encodedStart().equals(recordedStart)
                ? new Result(Classification.SAME, "start identity equal (" + p.basis() + ")", Optional.of(p.encodedStart()))
                : new Result(Classification.DIFFERENT, "start identity differs (" + p.basis() + ")", Optional.of(p.encodedStart()));
    }

    public static Observation observe(Host host, long pid) {
        if (pid <= 0) {
            return new Unknown(pid, "invalid pid");
        }
        try {
            return host.windows() ? windows(host, pid) : linux(host, pid);
        } catch (RuntimeException e) {
            return new Unknown(pid, "observation error " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    // ---- Linux ----------------------------------------------------------------------------------------------------

    static Observation linux(Host host, long pid) {
        Optional<String> ns = host.ownPidNamespace();
        if (ns.isEmpty()) {
            return new Unknown(pid, "own PID namespace unreadable");
        }
        if (!ns.get().equals(INITIAL_PID_NAMESPACE)) {
            return new Unknown(pid, "observer not in the initial PID namespace (" + ns.get() + "); recorded PIDs are not comparable");
        }
        Optional<String> hiding = host.procHiding();
        String text;
        try {
            text = host.readStat(pid);
        } catch (NoSuchFileException e) {
            return hiding.isPresent()
                    ? new Unknown(pid, "no procfs entry, but procfs hides processes (" + hiding.get() + ")")
                    : new Absent(pid, "no /proc/" + pid + " in the initial PID namespace (procfs lists every process)");
        } catch (AccessDeniedException e) {
            return new Unknown(pid, "procfs entry not readable (access denied)");
        } catch (IOException e) {
            // ESRCH and similar when the process ends during the read: absent only if its entry is now gone.
            if (hiding.isEmpty() && !host.procEntryExists(pid)) {
                return new Absent(pid, "ended during the observation (procfs entry gone)");
            }
            return new Unknown(pid, "procfs read failed: " + e.getClass().getSimpleName());
        }
        return parseStat(pid, text);
    }

    /** Field 22 ({@code starttime}) of a {@code /proc/<pid>/stat} line; the command name may contain spaces and ')'. */
    public static Observation parseStat(long pid, String text) {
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
        if (ticks < 0 || ticks > 9_000_000_000_000_000L) {
            return new Unknown(pid, "starttime out of range " + ticks);
        }
        return new Present(pid, Instant.EPOCH.plus(ticks, ChronoUnit.MICROS),
                "kernel starttime " + ticks + " ticks since boot, state " + f[0]);
    }

    // ---- Windows --------------------------------------------------------------------------------------------------

    static Observation windows(Host host, long pid) {
        Optional<Optional<Instant>> opened = host.javaOpen(pid);
        if (opened.isPresent()) {
            return opened.get().<Observation>map(s -> new Present(pid, StartInstants.canonical(s),
                            "process opened (query-limited); creation time"))
                    .orElseGet(() -> new Unknown(pid, "process opened but its creation time is unavailable"));
        }
        Optional<Boolean> java = host.listedByJava(pid);
        Optional<Boolean> tasklist = host.listedByTasklist(pid);
        if (java.isEmpty() || tasklist.isEmpty()) {
            return new Unknown(pid, "not openable, and the system process list is unavailable (java "
                    + java.map(String::valueOf).orElse("error") + ", tasklist " + tasklist.map(String::valueOf).orElse("error") + ")");
        }
        if (java.get() || tasklist.get()) {
            return new Unknown(pid, "listed in the system process list (java " + java.get() + ", tasklist " + tasklist.get()
                    + ") but not openable by this account: access denied, not absence");
        }
        return new Absent(pid, "absent from the complete system process list (Toolhelp snapshot and tasklist)");
    }

    // ---- the real host --------------------------------------------------------------------------------------------

    private static final class RealHost implements Host {
        @Override
        public boolean windows() {
            return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        }

        @Override
        public Optional<String> ownPidNamespace() {
            try {
                return Optional.of(Files.readSymbolicLink(Path.of("/proc/self/ns/pid")).toString());
            } catch (IOException | UnsupportedOperationException e) {
                return Optional.empty();
            }
        }

        @Override
        public Optional<String> procHiding() {
            List<String> lines;
            try {
                lines = Files.readAllLines(Path.of("/proc/self/mountinfo"), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return Optional.of("mountinfo unreadable");
            }
            boolean found = false;
            for (String line : lines) {
                String[] f = line.split(" ");
                if (f.length < 5 || !f[4].equals("/proc")) {
                    continue;
                }
                found = true;
                int dash = line.indexOf(" - ");
                String opts = (dash < 0 ? line : line.substring(dash)) + "," + f[Math.min(5, f.length - 1)];
                for (String o : opts.split("[ ,]")) {
                    if ((o.startsWith("hidepid=") && !o.equals("hidepid=0") && !o.equals("hidepid=off")) || o.equals("subset=pid")) {
                        return Optional.of(o);
                    }
                }
            }
            return found ? Optional.empty() : Optional.of("no /proc mount found");
        }

        @Override
        public String readStat(long pid) throws IOException {
            return Files.readString(Path.of("/proc", Long.toString(pid), "stat"), StandardCharsets.ISO_8859_1);
        }

        @Override
        public boolean procEntryExists(long pid) {
            return Files.exists(Path.of("/proc", Long.toString(pid)));
        }

        @Override
        public Optional<Optional<Instant>> javaOpen(long pid) {
            return ProcessHandle.of(pid).map(h -> h.info().startInstant());
        }

        @Override
        public Optional<Boolean> listedByJava(long pid) {
            try {
                return Optional.of(ProcessHandle.allProcesses().anyMatch(h -> h.pid() == pid));
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        }

        @Override
        public Optional<Boolean> listedByTasklist(long pid) {
            try {
                Process p = new ProcessBuilder("tasklist.exe", "/NH", "/FO", "CSV", "/FI", "PID eq " + pid)
                        .redirectErrorStream(true).start();
                String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (!p.waitFor(30, TimeUnit.SECONDS) || p.exitValue() != 0) {
                    return Optional.empty();
                }
                for (String line : out.split("\\R")) {
                    String[] c = line.split("\",\"");
                    if (c.length > 1 && c[1].replace("\"", "").strip().equals(Long.toString(pid))) {
                        return Optional.of(true);
                    }
                }
                // "INFO: No tasks are running which match the specified criteria." (localised text is not parsed:
                // only the absence of a matching CSV row counts, and an unexpected output is not read as absence).
                return out.strip().startsWith("INFO:") ? Optional.of(false) : Optional.empty();
            } catch (IOException e) {
                return Optional.empty();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            }
        }
    }
}
