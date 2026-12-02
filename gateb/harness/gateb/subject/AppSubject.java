package gateb.subject;

import com.zaxxer.hikari.HikariDataSource;
import gateb.identity.ProcessIdentityClassifier;
import gateb.identity.StartInstants;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.config.Secret;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.EffectOwnerTokens;
import org.genealogyarchive.data.EffectOwnerTokens.Owner;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.preservation.EffectIntervals;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.ScriptedFaults;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TEST-ONLY application subject for Proof 2, §12.1, F-O and Proof 1 (b): a separate JVM (its own OS process, so E-1
 * applies to it) running the accepted services as the scratch world's runtime role, with the Gate B prototype installed
 * under this process's own effect-owner identity. Launched by a guarded runner; it has no authority of its own.
 * <p>
 * Configuration by environment: {@code GATEB_DB_URL}, {@code GATEB_DB_USER}, {@code GATEB_DB_PASSWORD} (runtime role),
 * {@code GATEB_INSTALLATION_ID}, {@code GATEB_HOST_ID}, {@code GATEB_VOLUME_ID}, {@code GATEB_VOLUME_ROOT},
 * {@code GATEB_STAGING}, {@code GATEB_CACHE}, {@code GATEB_ACTOR_ID}, {@code GATEB_ACTOR_NAME}. The connection pool's
 * {@code application_name} is {@code genealogy-archive-gateb-<name>} (diagnostic only; never authority).
 * <p>
 * Commands, as in {@link Subject} (file {@code <name>.cmd}; each runs on its own thread and reports
 * {@code STARTED <n> <cmd>} then {@code DONE <n> <result>}):
 * {@code receive <key> <size>}, {@code process <op>}, {@code recover}, {@code perform-cancel <op>},
 * {@code block <POINT>} (filesystem-block seam: the next arrival at that fault point reports {@code BLOCKED <POINT> op=}
 * and waits until the file {@code <name>.release-<POINT>} exists), {@code crash <POINT>}, {@code token <op>},
 * {@code halt}, {@code ping}.
 */
public final class AppSubject {

    private static Path work;
    private static String name;
    private static final AtomicInteger SEQ = new AtomicInteger();

    private AppSubject() {
    }

    public static void main(String[] args) throws Exception {
        work = Path.of(args[0]);
        name = args[1];
        Map<String, String> env = System.getenv();
        String url = env.get("GATEB_DB_URL") + (env.containsKey("GATEB_SOCKET_TIMEOUT")
                ? "?socketTimeout=" + env.get("GATEB_SOCKET_TIMEOUT") : "");
        HikariDataSource ds = DataSources.create(new DatabaseSettings(url, env.get("GATEB_DB_USER"),
                Secret.of(env.get("GATEB_DB_PASSWORD")), 6), "gateb-" + name, 6);
        // F-O / §12.1 instrumentation: every statement and transaction boundary of this subject, when requested.
        javax.sql.DataSource used = env.containsKey("GATEB_TIMELINE")
                ? new gateb.app.SqlTimeline(ds, Path.of(env.get("GATEB_TIMELINE"))) : ds;
        UUID volumeId = UUID.fromString(env.get("GATEB_VOLUME_ID"));
        ScriptedFaults faults = new ScriptedFaults();
        FileSettings settings = new FileSettings(Optional.of(Path.of(env.get("GATEB_STAGING"))),
                Optional.of(Path.of(env.get("GATEB_CACHE"))), FileSettings.DEFAULT_MAX_UPLOAD_BYTES,
                Duration.ofSeconds(Long.parseLong(env.getOrDefault("GATEB_RECEIVING_TIMEOUT_SECONDS", "900"))));
        CoreServices services = CoreServices.create(used, new VolumeRoots(Map.of(volumeId, Path.of(env.get("GATEB_VOLUME_ROOT")))),
                Clock.systemUTC(), new PasswordHasher(4), settings, faults);
        if (env.containsKey("GATEB_ACQUIRE_LOCK_TIMEOUT_MS")) {
            // Proof 2 (k): the server-side wait must outlast the client's socket timeout, so the client, not the server,
            // gives up first and the outcome is unknown to it (the network-failure condition T-2 addresses).
            EffectOwnerTokens.acquireLockTimeoutMillis = Long.parseLong(env.get("GATEB_ACQUIRE_LOCK_TIMEOUT_MS"));
        }
        EffectOwnerTokens tokens = new EffectOwnerTokens(used, services.preservation().context().operations(),
                UUID.fromString(env.get("GATEB_INSTALLATION_ID")), env.get("GATEB_HOST_ID"));
        Instant start = ProcessHandle.current().info().startInstant().orElseThrow();
        Owner self = new Owner(UUID.randomUUID(), env.get("GATEB_HOST_ID"), ProcessHandle.current().pid(),
                StartInstants.canonical(start));
        ProcessIdentityClassifier classifier = new ProcessIdentityClassifier(ProcessIdentityClassifier.JAVA);
        EffectIntervals.install(tokens, self, recorded -> {
            var r = classifier.classify(recorded.pid(), recorded.startedAt());
            say("E-1 check pid=" + recorded.pid() + " -> " + r.classification() + " (" + r.detail() + ")");
            return switch (r.classification()) {
                case ABSENT, DIFFERENT -> new EffectIntervals.Exclusion(true, r.detail());
                case SAME, REFUSE -> new EffectIntervals.Exclusion(false, r.classification() + ": " + r.detail());
            };
        }, Duration.ofSeconds(10), 2000);
        Actor actor = Actor.user(UUID.fromString(env.get("GATEB_ACTOR_ID")), env.get("GATEB_ACTOR_NAME"),
                org.genealogyarchive.access.Role.EDITOR);
        say("READY pid=" + self.pid() + " start=" + start + " user=" + System.getProperty("user.name") + " role=app instance="
                + self.instance() + " startedAt=" + self.startedAt());

        Path cmdFile = work.resolve(name + ".cmd");
        while (true) {
            if (Files.exists(cmdFile)) {
                Path taken = work.resolve(name + ".cmd.taken-" + SEQ.incrementAndGet());
                try {
                    Files.move(cmdFile, taken, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException e) {
                    Thread.sleep(20);
                    continue;
                }
                String cmd = Files.readString(taken, StandardCharsets.UTF_8).strip();
                int n = SEQ.get();
                say("STARTED " + n + " " + cmd);
                Thread t = new Thread(() -> {
                    String result;
                    try {
                        result = execute(cmd, services, faults, tokens, actor);
                    } catch (Throwable e) {
                        result = "ERROR " + e.getClass().getName() + ": " + String.valueOf(e.getMessage()).replace('\n', ' ');
                    }
                    say("DONE " + n + " " + cmd.split(" ", 2)[0] + " " + result);
                }, "cmd-" + n);
                t.start();
            }
            Thread.sleep(20);
        }
    }

    private static String execute(String cmd, CoreServices services, ScriptedFaults faults, EffectOwnerTokens tokens,
                                  Actor actor) throws Exception {
        String[] c = cmd.split(" ");
        var p = services.preservation();
        switch (c[0]) {
            case "ping" -> {
                return "alive";
            }
            case "receive" -> {
                byte[] bytes = manufactured(c[1], Integer.parseInt(c[2]));
                UUID batch = p.ingestion().startBatch(actor, null).batchId();
                FileOperation op = p.ingestion().receive(actor, new IngestionService.Upload(batch, c[1], c[1] + ".bin",
                        Instant.parse("2020-01-02T03:04:05Z"), Restriction.NORMAL, "Gate B manufactured test data", null, null),
                        bytes.length, new ByteArrayInputStream(bytes));
                return "op=" + op.operationId() + " state=" + op.state();
            }
            case "receive-hold" -> {
                // A RECEIVING upload whose body delivers nothing until the file <name>.release-BODY exists.
                UUID batch = p.ingestion().startBatch(actor, null).batchId();
                java.io.InputStream held = new java.io.InputStream() {
                    @Override
                    public int read() throws IOException {
                        Path release = work.resolve(name + ".release-BODY");
                        while (!Files.exists(release)) {
                            try {
                                Thread.sleep(20);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new IOException("interrupted");
                            }
                        }
                        return -1;
                    }
                };
                say("RECEIVING key=" + c[1]);
                FileOperation op = p.ingestion().receive(actor, new IngestionService.Upload(batch, c[1], c[1] + ".bin",
                        Instant.parse("2020-01-02T03:04:05Z"), Restriction.NORMAL, "Gate B manufactured test data", null, null),
                        Integer.parseInt(c[2]), held);
                return "op=" + op.operationId() + " state=" + op.state();
            }
            case "reclaim" -> {
                // T-1, else T-6 under E-1 and E-2 (EffectIntervals.enter); released at once when held.
                UUID op = UUID.fromString(c[1]);
                EffectIntervals.Entry e = EffectIntervals.enter(op);
                String r = e.held() ? "HELD interval=" + e.interval() : "REFUSED " + e.refusal().replace(' ', '_');
                EffectIntervals.exit(e);
                return r;
            }
            case "process" -> {
                UUID op = UUID.fromString(c[1]);
                boolean held = p.processor().process(op, () -> { });
                return "lockHeld=" + held + " refusal=" + EffectIntervals.lastRefusal().orElse("none").replace(' ', '_')
                        + " state=" + p.context().operations().find(op).map(o -> o.state() + " " + o.message()).orElse("absent");
            }
            case "recover" -> {
                var r = p.recovery().runOnce();
                return "abandoned=" + r.abandoned() + " examined=" + r.examined() + " failed=" + r.failed();
            }
            case "perform-cancel" -> {
                UUID op = UUID.fromString(c[1]);
                boolean done = p.operations().performCancel(op, "gateb-harness");
                return "performed=" + done + " state=" + p.context().operations().find(op).map(o -> o.state().name()).orElse("absent");
            }
            case "block" -> {
                FaultPoints.Point point = FaultPoints.Point.valueOf(c[1]);
                faults.arm(point, id -> {
                    say("BLOCKED " + point + " op=" + id + " thread=" + Thread.currentThread().getName());
                    Path release = work.resolve(name + ".release-" + point);
                    while (!Files.exists(release)) {
                        try {
                            Thread.sleep(20);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IOException("interrupted while blocked");
                        }
                    }
                    say("RELEASED " + point + " op=" + id);
                });
                return "armed " + point;
            }
            case "crash" -> {
                faults.crashAt(FaultPoints.Point.valueOf(c[1]));
                return "armed crash at " + c[1];
            }
            case "token" -> {
                return String.valueOf(tokens.token(UUID.fromString(c[1])).orElse(null));
            }
            case "halt" -> {
                say("HALTING");
                Runtime.getRuntime().halt(0);
                return "unreachable";
            }
            default -> {
                return "unknown command";
            }
        }
    }

    /** Deterministic manufactured bytes (no real data). */
    public static byte[] manufactured(String key, int size) {
        byte[] b = new byte[size];
        byte[] k = ("gateb:" + key + ":").getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < size; i++) {
            b[i] = (byte) (k[i % k.length] + i / k.length);
        }
        return b;
    }

    static synchronized void say(String line) {
        try {
            Files.writeString(work.resolve(name + ".out"), Instant.now() + " " + line + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
        } catch (IOException e) {
            System.err.println("app subject could not record: " + e);
        }
    }
}
