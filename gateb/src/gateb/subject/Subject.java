package gateb.subject;

import gateb.fence.InstallationFence;
import gateb.identity.MachineIdentifier;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * TEST-ONLY subject process for Gate B runners (plan §4.5): a child JVM launched by the harness, possibly under another
 * OS account or as a service, and controlled through files in a shared work directory (no console needed):
 * <ul>
 *   <li>on start it appends {@code READY pid=<pid> start=<instant> user=<user.name> role=<role>} and the role's
 *       start result to {@code <name>.out};</li>
 *   <li>it then executes commands written by the harness as {@code <name>.cmd} (consumed by atomic rename), one per
 *       file, appending {@code DONE <command> <result>} lines.</li>
 * </ul>
 * It carries no authority of its own: it acts only as the launching runner (guarded by AU-9 or the D4-38 shakedown
 * guard) directs, on scratch objects of that run. Roles:
 * <ul>
 *   <li>{@code fence-holder <fence> <anchor>}: the producer fence, shared, for the life of the JVM (P2);</li>
 *   <li>{@code fence-partial <fence> <anchor>}: as above, then a startup step fails; the JVM stays alive (P2 point 4);</li>
 *   <li>{@code fence-exclusive <fence> <anchor>}: one non-blocking exclusive attempt, reported, released, exit (P2);</li>
 *   <li>{@code fence-provision <fence>}: provisions the fence object and its anchor (run as the admin account);</li>
 *   <li>{@code idle}: does nothing but answer commands (P1 subject, P2 grandchild);</li>
 *   <li>{@code observe <pid> <canonical-start> [<identity>|legacy-null|none]}: P1 classification of another process from this\n *       JVM and account, by the labelled Java baseline diagnostic and by the adopted OS-native mechanism (D4-40 FP-02);</li>
 *   <li>{@code machine-id}: reads the OS machine identifier (V-H), reports, exits.</li>
 * </ul>
 * Commands: {@code gc}, {@code second-channel <path>} (P2 negative control), {@code spawn <name>} (an {@code idle}
 * grandchild), {@code hook-exit <millis>} (exit with a shutdown hook that runs that long), {@code exit <code>},
 * {@code halt <code>}, {@code ping}.
 */
public final class Subject {

    private static Path out;
    private static final List<Object> KEEP = new ArrayList<>();

    private Subject() {
    }

    static String osid(gateb.identity.OsProcessIdentity.Observation o) {
        return o instanceof gateb.identity.OsProcessIdentity.Present p && !p.exited() ? "present identity=" + p.identity().canonical()
                : "unavailable reason=" + o.toString().replace(' ', '_');
    }

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]);
        String name = args[1];
        String role = args[2];
        out = work.resolve(name + ".out");
        long pid = ProcessHandle.current().pid();
        String start = ProcessHandle.current().info().startInstant().map(Instant::toString).orElse("unavailable");
        say("READY pid=" + pid + " start=" + start + " user=" + System.getProperty("user.name") + " role=" + role
                + " nanoTime=" + System.nanoTime());
        switch (role) {
            case "fence-holder", "fence-partial" -> {
                InstallationFence.Outcome o = InstallationFence.holdSharedForLife(Path.of(args[3]), Path.of(args[4]));
                say("FENCE " + describe(o));
                if (role.equals("fence-partial")) {
                    try {
                        throw new IllegalStateException("simulated startup failure after the fence was taken");
                    } catch (IllegalStateException e) {
                        say("STARTUP-FAILED " + e.getMessage() + " (JVM stays alive)");
                    }
                }
            }
            case "fence-exclusive" -> {
                InstallationFence.Outcome o = InstallationFence.tryExclusive(Path.of(args[3]), Path.of(args[4]));
                say("EXCLUSIVE " + describe(o));
                if (o instanceof InstallationFence.Exclusive ex) {
                    ex.close();
                }
                return;
            }
            case "fence-provision" -> {
                // Provisioning by the administrative account (root on Linux): fence object and anchor hard link.
                gateb.fence.FileIdentity.provision(Path.of(args[3]));
                say("PROVISIONED " + args[3] + " key=" + gateb.fence.FileIdentity.diagnosticKey(Path.of(args[3])).orElse("none"));
                return;
            }
            case "observe" -> {
                // P1 observer: classifies a recorded (pid, canonical start) from this fresh JVM and account.
                long target = Long.parseLong(args[3]);
                Instant recorded = Instant.parse(args[4]);
                var h = ProcessHandle.of(target);
                String seen = h.map(x -> x.info().startInstant().map(Instant::toString).orElse("empty")).orElse("no-handle");
                var r = new gateb.identity.ProcessIdentityClassifier(gateb.identity.ProcessIdentityClassifier.JAVA)
                        .classify(target, recorded);
                say("OBSERVE present=" + h.isPresent() + " start=" + seen + " class=" + r.classification()
                        + " detail=" + r.detail().replace(' ', '_'));
                if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")) {
                    say("CONTEXT " + gateb.identity.OsProcessIdentity.linuxContextReport().replace(' ', '_'));
                }
                if (args.length > 5 && !args[5].equals("none")) {
                    // D4-40 FP-02: the adopted OS-native mechanism on the same target from the same JVM and account.
                    String recordedIdentity = args[5].equals("legacy-null") ? null : args[5];
                    long t0 = System.nanoTime();
                    var c = gateb.identity.OsProcessIdentity.classify(recordedIdentity);
                    say("ADOPTED class=" + c.classification() + " ms=" + (System.nanoTime() - t0) / 1_000_000
                            + " detail=" + c.detail().replace(' ', '_'));
                } else {
                    say("ADOPTED class=NOT-RUN ms=0 detail=no_recorded_identity");
                }
                gateb.identity.WindowsProcessQuery.close();
                return;
            }
            case "machine-id" -> {
                MachineIdentifier.Result r = MachineIdentifier.read();
                say("MACHINE-ID " + (r instanceof MachineIdentifier.Valid v ? "VALID source=" + v.source() + " value=" + v.value()
                        : "REFUSED " + r));
                return;
            }
            case "idle" -> {
                // D4-40 FP-02: the adopted OS-native identity of this process (read by P1 and the VM recorder). Only the idle
                // role reports it: on Windows the first read starts the OS PowerShell helper (seconds), which must not delay
                // a fence role's lock (sd-20261207-26 W18 P2 6 measured that delay as start-to-lock time).
                say("OSID " + osid(gateb.identity.OsProcessIdentity.self()));
            }
            default -> {
                say("UNKNOWN-ROLE " + role);
                return;
            }
        }
        Path cmdFile = work.resolve(name + ".cmd");
        while (true) {
            if (Files.exists(cmdFile)) {
                Path taken = work.resolve(name + ".cmd.taken");
                try {
                    Files.move(cmdFile, taken, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Thread.sleep(50);
                    continue;
                }
                String cmd = Files.readString(taken, StandardCharsets.UTF_8).strip();
                say("DONE " + cmd + " " + execute(work, args, cmd));
            }
            Thread.sleep(50);
        }
    }

    private static String execute(Path work, String[] args, String cmd) throws Exception {
        String[] c = cmd.split(" ", 2);
        switch (c[0]) {
            case "ping" -> {
                return "alive nanoTime=" + System.nanoTime();
            }
            case "gc" -> {
                for (int i = 0; i < 50; i++) {
                    byte[][] garbage = new byte[64][];
                    for (int j = 0; j < garbage.length; j++) {
                        garbage[j] = new byte[1 << 16];
                    }
                    KEEP.clear();
                }
                System.gc();
                System.gc();
                return "gc pressure applied, " + Runtime.getRuntime().freeMemory() + " free";
            }
            case "second-channel" -> {
                // P2 point 5, the labelled negative control: a second channel to the lock path, opened and closed in
                // the producer JVM, which contract §6.3 forbids on supported paths.
                try (FileChannel ch = FileChannel.open(Path.of(c[1]), StandardOpenOption.READ)) {
                    return "opened and closed a second channel (size " + ch.size() + ")";
                }
            }
            case "spawn" -> {
                String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
                Process p = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), Subject.class.getName(),
                        work.toString(), c[1], "idle").redirectErrorStream(true)
                        .redirectOutput(work.resolve(c[1] + ".console").toFile()).start();
                KEEP.add(p);
                return "spawned " + c[1] + " pid=" + p.pid();
            }
            case "hook-exit" -> {
                long millis = Long.parseLong(c[1]);
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    say("HOOK-RUNNING for " + millis + " ms");
                    try {
                        Thread.sleep(millis);
                    } catch (InterruptedException ignored) {
                        // exiting anyway
                    }
                    say("HOOK-DONE");
                }));
                new Thread(() -> System.exit(0)).start();
                return "exiting through a shutdown hook";
            }
            case "exit" -> {
                say("EXITING " + c[1]);
                System.exit(Integer.parseInt(c[1]));
                return "unreachable";
            }
            case "halt" -> {
                say("HALTING " + c[1]);
                Runtime.getRuntime().halt(Integer.parseInt(c[1]));
                return "unreachable";
            }
            default -> {
                return "unknown command";
            }
        }
    }

    private static String describe(InstallationFence.Outcome o) {
        if (o instanceof InstallationFence.Held h) {
            return "HELD shared=" + h.shared();
        }
        if (o instanceof InstallationFence.Exclusive) {
            return "ACQUIRED";
        }
        return "REFUSED " + ((InstallationFence.Refused) o).reason();
    }

    static synchronized void say(String line) {
        try {
            Files.writeString(out, Instant.now() + " " + line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND, StandardOpenOption.WRITE);
        } catch (IOException e) {
            System.err.println("subject could not record: " + e);
        }
    }
}
