package gateb.subject;

import com.zaxxer.hikari.HikariDataSource;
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
import java.util.List;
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
 * {@code halt}, {@code ping}, {@code reclaim-hold <op>}, {@code release-held}, {@code edt ...} (see {@link #edt}),
 * {@code u-release <unresolvedId>} (needs {@code GATEB_ADMIN_ACTOR_ID}/{@code _NAME}). {@code GATEB_NO_RENEWAL} makes
 * this receiver renew nothing (F-O stale CAS).
 */
public final class AppSubject {

    private static Path work;
    private static String name;
    private static javax.sql.DataSource dataSource;
    private static Actor adminActor;
    /** Intervals entered by {@code reclaim-hold} and kept until {@code release-held}. */
    private static final Map<UUID, EffectIntervals.Entry> HELD = new java.util.concurrent.ConcurrentHashMap<>();
    private static final AtomicInteger SEQ = new AtomicInteger();

    private AppSubject() {
    }

    public static void main(String[] args) throws Exception {
        work = Path.of(args[0]);
        name = args[1];
        Map<String, String> env = new java.util.HashMap<>(System.getenv());
        if (args.length > 2) {
            // Proof 2 (f): a subject under another account receives its environment as a protected properties file.
            java.util.Properties props = new java.util.Properties();
            try (var in = Files.newInputStream(Path.of(args[2]))) {
                props.load(in);
            }
            props.forEach((k, v) -> env.put(k.toString(), v.toString()));
        }
        if (env.containsKey("GATEB_IDENTITY")) {
            // sd-20261204-15 harness defect: IdentityMode read only the process environment, so a subject whose
            // environment came from the properties file (other-account services) silently ran the baseline.
            System.setProperty("gateb.identity", env.get("GATEB_IDENTITY"));
        }
        String url = env.get("GATEB_DB_URL") + (env.containsKey("GATEB_SOCKET_TIMEOUT")
                ? "?socketTimeout=" + env.get("GATEB_SOCKET_TIMEOUT") : "");
        HikariDataSource ds = DataSources.create(new DatabaseSettings(url, env.get("GATEB_DB_USER"),
                Secret.of(env.get("GATEB_DB_PASSWORD")), 6), "gateb-" + name, 6);
        // F-O / §12.1 instrumentation: every statement and transaction boundary of this subject, when requested.
        javax.sql.DataSource base = ds;
        if (env.containsKey("GATEB_APP_NAME")) {
            // Proof 2 (n): the session label is missing, changed or truncated (SET application_name on every connection).
            base = relabelled(ds, env.get("GATEB_APP_NAME"));
        }
        javax.sql.DataSource used = env.containsKey("GATEB_TIMELINE")
                ? new gateb.app.SqlTimeline(base, Path.of(env.get("GATEB_TIMELINE"))) : base;
        dataSource = used;
        if (env.containsKey("GATEB_ADMIN_ACTOR_ID")) {
            adminActor = Actor.user(UUID.fromString(env.get("GATEB_ADMIN_ACTOR_ID")), env.get("GATEB_ADMIN_ACTOR_NAME"),
                    org.genealogyarchive.access.Role.ADMINISTRATOR);
        }
        if (env.containsKey("GATEB_NO_RENEWAL")) {
            // F-O stale CAS: this receiver renews nothing, so its RECEIVING lease ages (harness-chosen condition).
            org.genealogyarchive.data.GatebPrototypeHooks.installRenewalOverride(
                    new org.genealogyarchive.data.GatebPrototypeHooks.ReceiverRenewalOverride() {
                        @Override
                        public void receivingStarted(UUID operationId) {
                        }

                        @Override
                        public void receivingEnded(UUID operationId) {
                        }
                    });
        }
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
        Owner self;
        try {
            // D4-40 FP-02: the adopted OS-native identity (versioned token); the Java baseline only as a labelled diagnostic.
            self = gateb.app.IdentityMode.owner(UUID.randomUUID(), env.get("GATEB_HOST_ID"));
        } catch (IllegalStateException e) {
            say("IDENTITY REFUSED " + e.getMessage());
            Runtime.getRuntime().halt(3);
            return;
        }
        EffectIntervals.install(tokens, self, recorded -> {
            var x = gateb.app.IdentityMode.exclusion(recorded);
            say("E-1 check pid=" + recorded.pid() + " identity=" + recorded.processIdentity() + " -> " + x.reason()
                    + " established=" + x.established());
            return x;
        }, Duration.ofSeconds(10), 2000);
        Actor actor = Actor.user(UUID.fromString(env.get("GATEB_ACTOR_ID")), env.get("GATEB_ACTOR_NAME"),
                org.genealogyarchive.access.Role.EDITOR);
        if (env.containsKey("GATEB_FENCE")) {
            // A compatible producer (Proof 1 (b), (g)): the shared installation fence for the whole process lifetime.
            var fence = gateb.fence.InstallationFence.holdSharedForLife(Path.of(env.get("GATEB_FENCE")), Path.of(env.get("GATEB_FENCE_ANCHOR")));
            if (fence instanceof gateb.fence.InstallationFence.Refused r) {
                say("FENCE REFUSED " + r.reason());
                Runtime.getRuntime().halt(3);
            }
            say("FENCE HELD shared");
        }
        say("READY pid=" + self.pid() + " start=" + start + " user=" + System.getProperty("user.name") + " role=app identity=" + gateb.app.IdentityMode.name() + " instance="
                + self.instance() + " startedAt=" + self.startedAt() + " processIdentity=" + self.processIdentity());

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
                // A RECEIVING upload whose body delivers nothing until the file <name>.release-<KEY> exists (KEY: BODY).
                UUID batch = p.ingestion().startBatch(actor, null).batchId();
                String bodyKey = c.length > 3 ? c[3] : "BODY";
                // "full": after the release the declared bytes are delivered (a slow upload that completes); otherwise EOF.
                boolean full = c.length > 4 && "full".equals(c[4]);
                byte[] bytes = full ? manufactured(c[1], Integer.parseInt(c[2])) : new byte[0];
                java.io.InputStream held = new java.io.InputStream() {
                    private int pos;

                    @Override
                    public int read() throws IOException {
                        if (pos > 0) {
                            return pos < bytes.length ? bytes[pos++] & 0xff : -1;
                        }
                        Path release = work.resolve(name + ".release-" + bodyKey);
                        while (!Files.exists(release)) {
                            try {
                                Thread.sleep(20);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new IOException("interrupted");
                            }
                        }
                        if (bytes.length > 0) {
                            pos = 1;
                            return bytes[0] & 0xff;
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
            case "repair" -> {
                // D4-39 CW-5: a REPAIR of content <id> staged with manufactured bytes (the accepted RepairService path).
                if (adminActor == null) {
                    return "ERROR no administrator actor configured";
                }
                // A repair must supply the content's authoritative bytes (planRepair rejects others): <key> names the
                // manufactured bytes originally received (sd-20261204-19: different bytes were REJECTED at planning).
                byte[] bytes = manufactured(c.length > 3 ? c[3] : c[1] + "-repair", Integer.parseInt(c[2]));
                FileOperation op = p.repair().receive(adminActor, UUID.fromString(c[1]), "replacement.bin", bytes.length,
                        new ByteArrayInputStream(bytes));
                return "op=" + op.operationId() + " state=" + op.state();
            }
            case "repair-hold" -> {
                // A RECEIVING REPAIR of content <id> (needs the administrator actor) whose body is held like receive-hold.
                if (adminActor == null) {
                    return "ERROR no administrator actor configured";
                }
                String key = c.length > 3 ? c[3] : "BODY";
                java.io.InputStream held = new java.io.InputStream() {
                    @Override
                    public int read() throws IOException {
                        Path release = work.resolve(name + ".release-" + key);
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
                say("RECEIVING repair of " + c[1]);
                FileOperation op = p.repair().receive(adminActor, UUID.fromString(c[1]), "replacement.bin", Integer.parseInt(c[2]), held);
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
            case "reclaim-hold" -> {
                // T-1, else T-6 under E-1 and E-2; the interval is KEPT (for an EDT) until release-held.
                UUID op = UUID.fromString(c[1]);
                EffectIntervals.Entry e = EffectIntervals.enter(op);
                if (!e.held()) {
                    return "REFUSED " + e.refusal().replace(' ', '_');
                }
                HELD.put(op, e);
                return "HELD interval=" + e.interval();
            }
            case "release-held" -> {
                int n = 0;
                for (EffectIntervals.Entry e : List.copyOf(HELD.values())) {
                    EffectIntervals.exit(e);
                    n++;
                }
                HELD.clear();
                return "released " + n;
            }
            case "edt" -> {
                return edt(c, tokens);
            }
            case "note" -> {
                // A terminal note (single-row FOR UPDATE and an event), the accepted repository path.
                p.context().operations().note(UUID.fromString(c[1]), "Gate B note (manufactured test)");
                return "noted";
            }
            case "u-release" -> {
                if (adminActor == null) {
                    return "ERROR no administrator actor configured";
                }
                var u = p.unresolved().release(adminActor, UUID.fromString(c[1]), "Gate B harness: manufactured test object");
                return "resolution=" + u.resolution() + " open=" + u.open();
            }
            case "process" -> {
                UUID op = UUID.fromString(c[1]);
                boolean held = p.processor().process(op, () -> { });
                return "lockHeld=" + held + " refusal=" + EffectIntervals.lastRefusal().orElse("none").replace(' ', '_')
                        + " state=" + p.context().operations().find(op).map(o -> o.state() + " " + o.message()).orElse("absent");
            }
            case "reconcile-q" -> {
                // D4-40 FP-06: quarantine-move reconciliation only (the settlement path under the Q operation's interval).
                int settled = p.recovery().reconcileQuarantineMovesForGatebTest();
                return "settled=" + settled + " refusal=" + EffectIntervals.lastRefusal().orElse("none").replace(' ', '_');
            }
            case "recover" -> {
                EffectIntervals.lastRefusal(); // (thread-local; reported below for attribution)
                var r = p.recovery().runOnce();
                return "abandoned=" + r.abandoned() + " examined=" + r.examined() + " failed=" + r.failed()
                        + " refusal=" + EffectIntervals.lastRefusal().orElse("none").replace(' ', '_');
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
            case "staging-verify" -> {
                // D4-42 Decision 2 (GAS-P4-021) placement control: the product's staging rule, decided in this subject's own
                // account (the path may contain spaces, so it is the rest of the command).
                try {
                    new org.genealogyarchive.files.StagingArea(Path.of(cmd.substring("staging-verify ".length()))).verify();
                    return "ADMITTED";
                } catch (RuntimeException e) {
                    return "REFUSED " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
                }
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

    /**
     * {@code edt <lockTimeoutMs> <op,op,... in DISCOVERY order> <contentId|-> <hold|go>}: one destruction-shaped EDT of
     * this owner (F-O, §12.1 A-6): lock_timeout set for the transaction (no lock), then the PROTOTYPE's O prefix
     * ({@code EffectOwnerTokens.prefix}: every listed operation, sorted into PostgreSQL UUID order, under its exact
     * interval), then Ct(X) ({@code file_content} row FOR UPDATE) when given, then one note per operation under the
     * interval predicate. With {@code hold} it waits, inside the transaction, for {@code <name>.release-EDT}. Intervals
     * come from {@code reclaim-hold}, or from the operation's token when this process owns it (a receiver's own).
     * Reports COMMITTED, or the SQLSTATE of the failure (40P01 is reported, never retried).
     */
    private static String edt(String[] c, EffectOwnerTokens tokens) {
        long lockTimeout = Long.parseLong(c[1]);
        List<UUID> discovery = java.util.Arrays.stream(c[2].split(",")).map(UUID::fromString).toList();
        UUID content = "-".equals(c[3]) ? null : UUID.fromString(c[3]);
        boolean hold = c.length > 4 && "hold".equals(c[4]);
        Map<UUID, UUID> intervals = new java.util.LinkedHashMap<>();
        for (UUID op : discovery) {
            EffectIntervals.Entry e = HELD.get(op);
            if (e != null) {
                intervals.put(op, e.interval());
                continue;
            }
            var t = tokens.token(op);
            if (t.isPresent() && t.get().owner() != null && EffectIntervals.self().instance().equals(t.get().owner().instance())) {
                intervals.put(op, t.get().intervalId());
            } else {
                return "REFUSED not_held " + op;
            }
        }
        var jdbc = org.springframework.jdbc.core.simple.JdbcClient.create(dataSource);
        try {
            org.genealogyarchive.data.Transactions.template(dataSource).executeWithoutResult(status -> {
                jdbc.sql("SELECT set_config('lock_timeout', :t, true)").param("t", lockTimeout + "ms").query(String.class).single();
                say("EDT PREFIX REQUESTED discovery=" + discovery);
                tokens.prefix(intervals);
                say("EDT PREFIX HELD");
                if (content != null) {
                    jdbc.sql("SELECT content_id FROM gas.file_content WHERE content_id = :c FOR UPDATE").param("c", content)
                            .query(UUID.class).list();
                    say("EDT Ct HELD " + content);
                }
                if (hold) {
                    say("EDT HOLDING");
                    Path release = work.resolve(name + ".release-EDT");
                    while (!Files.exists(release)) {
                        try {
                            Thread.sleep(20);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("interrupted");
                        }
                    }
                }
                for (Map.Entry<UUID, UUID> m : intervals.entrySet()) {
                    jdbc.sql("UPDATE gas.file_operation SET message = :m WHERE operation_id = :op AND effect_interval_id = :i")
                            .param("m", "Gate B EDT note (manufactured test)").param("op", m.getKey()).param("i", m.getValue()).update();
                }
            });
            return "COMMITTED";
        } catch (RuntimeException e) {
            Throwable t = e;
            while (t != null && !(t instanceof java.sql.SQLException)) {
                t = t.getCause();
            }
            String state = t == null ? "none" : ((java.sql.SQLException) t).getSQLState();
            return "FAILED sqlstate=" + state + " " + String.valueOf(e.getMessage()).replace('\n', ' ');
        }
    }

    /** A DataSource whose every connection runs {@code SET application_name} to {@code label} before use. */
    private static javax.sql.DataSource relabelled(javax.sql.DataSource target, String label) {
        return (javax.sql.DataSource) java.lang.reflect.Proxy.newProxyInstance(javax.sql.DataSource.class.getClassLoader(),
                new Class<?>[] {javax.sql.DataSource.class}, (proxy, m, args) -> {
                    Object r;
                    try {
                        r = m.invoke(target, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                    if (r instanceof java.sql.Connection c && m.getName().equals("getConnection")) {
                        try (var st = c.prepareStatement("SELECT set_config('application_name', ?, false)")) {
                            st.setString(1, label);
                            st.executeQuery().close();
                        }
                    }
                    return r;
                });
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
