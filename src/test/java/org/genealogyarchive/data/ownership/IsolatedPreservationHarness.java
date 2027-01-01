package org.genealogyarchive.data.ownership;

import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Expected;
import org.genealogyarchive.data.ownership.RuntimeAdmission.HostFacts;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.ContentState;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.GenerationState;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The isolated assembly ({@link IsolatedPreservation}) on a throwaway database and storage, shared by the integration tests of
 * Gate C increments C9, C11 and C12. The host and process are synthetic.
 *
 * <p>For every test, a trigger records each change of an operation row that is made without a recorded token and is not one
 * of the token-free transitions of contract s.5.1; none may be left at the end.
 */
abstract class IsolatedPreservationHarness {

    static final String INSTALLATION = "synthetic-test-installation";
    static final String HOST = "synthetic-test-host";
    static final String PROCESS = "gas-pid/1;windows;pid=4242;created=134112345678901234";
    /** More than one copy chunk, so an interrupted copy is a part of it. */
    static final int LARGE = 5 * 1024 * 1024;

    @TempDir
    Path temp;
    PreservationFixture fx;
    DataSource ds;
    JdbcClient sql;
    final EffectLifecycle lifecycle = new EffectLifecycle();
    OwnedOperationEffects effects;
    AdmittedEffects admitted;
    IsolatedPreservation isolated;
    final AtomicReference<ReplacedCommit> nextCommit = new AtomicReference<>();
    final List<List<Acquisition>> locks = new CopyOnWriteArrayList<>();
    AutoCloseable observer;

    @FunctionalInterface
    interface Commit {
        void commit(Connection real) throws SQLException;
    }

    /** Only a COMMIT of the thread that armed it: the lease renewal commits on its own. */
    record ReplacedCommit(Thread thread, Commit instead) {
    }

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.withPoolSize(temp, 10);
        ds = controlled(fx.serviceDataSource(), DataSource.class);
        sql = JdbcClient.create(fx.ds);
        CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);
        sql.sql("UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = sha256('synthetic report')").update();
        admit(lifecycle, process());
        isolated = assemble(ds, fx, lifecycle);
        sql.sql("CREATE TABLE gas.c9_unowned (operation_id uuid, change text)").update();
        // Its trigger writes there with the rights of whoever writes the operation.
        sql.sql("GRANT INSERT ON gas.c9_unowned TO PUBLIC").update();
        sql.sql("""
                CREATE FUNCTION gas.c9_watch() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE
                    token CONSTANT text[] := ARRAY['effect_owner_instance', 'effect_owner_host', 'effect_owner_pid',
                        'effect_owner_started_at', 'effect_owner_process_id', 'effect_interval_id'];
                BEGIN
                    IF current_setting('c9.outside', true) = 'on' OR OLD.effect_interval_id IS NOT NULL
                       OR to_jsonb(OLD) - token = to_jsonb(NEW) - token
                       OR to_jsonb(OLD) - 'receiver_alive_at' = to_jsonb(NEW) - 'receiver_alive_at'
                       OR (OLD.state = 'RECEIVING' AND NEW.state = 'ABANDONED'
                           AND NEW.message LIKE 'The process receiving this upload stopped%') THEN
                        RETURN NULL;
                    END IF;
                    INSERT INTO gas.c9_unowned VALUES (NEW.operation_id, OLD.state || ' -> ' || NEW.state);
                    RETURN NULL;
                END
                $$
                """).update();
        sql.sql("CREATE TRIGGER c9_watch AFTER UPDATE ON gas.file_operation FOR EACH ROW EXECUTE FUNCTION gas.c9_watch()").update();
        observer = LockSequence.observe(locks::add);
    }

    @AfterEach
    void tearDown() throws Exception {
        try {
            observer.close();
            assertThat(unowned()).as("changes of operation rows without ownership").isEmpty();
        } finally {
            fx.close();
        }
    }

    List<String> unowned() {
        return sql.sql("SELECT change FROM gas.c9_unowned").query(String.class).list();
    }

    void admit(EffectLifecycle lifecycle, String process) {
        lifecycle.apply(new RuntimeAdmission(
                new Expected(INSTALLATION, sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single()),
                new SyntheticHost(process), () -> new SchemaStatus(SchemaStatus.State.CURRENT, "0027", List.of(), List.of()),
                new ControlStateReader(fx.serviceDataSource())::read).check());
    }

    record SyntheticHost(String process) implements HostFacts {
        @Override
        public Optional<String> fenceProblem() {
            return Optional.empty();
        }

        @Override
        public String hostId() {
            return HOST;
        }

        @Override
        public String processIdentity() {
            return process;
        }
    }

    IsolatedPreservation assemble(DataSource on, PreservationFixture of, EffectLifecycle with) {
        admitted = new AdmittedEffects(with, on, Duration.ofSeconds(20), exclusion());
        effects = new OwnedOperationEffects(admitted, with, owner(), on);
        return over(on, of, effects);
    }

    static IsolatedPreservation over(DataSource on, PreservationFixture of, OwnedOperationEffects effects) {
        CoreServices product = CoreServices.create(on, new VolumeRoots(Map.of(of.volumeId, of.volumeRoot)), Clock.systemUTC(),
                new PasswordHasher(4), of.settings(), of.faults);
        return IsolatedPreservation.over(product.preservation().context(), effects);
    }

    /** What the assembly may rely on to reclaim. Unless a test class says otherwise, nothing, as in the product. */
    FormerOwnerExclusion exclusion() {
        return FormerOwnerExclusion.NONE;
    }

    /** The synthetic process of the isolated assembly. */
    String process() {
        return PROCESS;
    }

    EffectOwner owner() {
        return owner(process());
    }

    static EffectOwner owner(String process) {
        ProcessIdentity identity = ProcessIdentity.parse(process);
        return new EffectOwner(new InstallationBinding(INSTALLATION, HOST, identity.platform()), UUID.randomUUID(),
                Instant.parse("2026-12-25T10:11:12.123456Z"), identity);
    }

    <T> T controlled(T real, Class<T> type) {
        return type.cast(Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {type}, (p, m, args) -> {
            if (m.getDeclaringClass() == Object.class) {
                return switch (m.getName()) {
                    case "equals" -> p == args[0];
                    case "hashCode" -> System.identityHashCode(p);
                    default -> "controlled " + real;
                };
            }
            ReplacedCommit replaced = m.getName().equals("commit") ? nextCommit.get() : null;
            if (replaced != null && replaced.thread() == Thread.currentThread()) {
                nextCommit.set(null);
                replaced.instead().commit((Connection) real);
                return null;
            }
            try {
                Object result = m.invoke(real, args);
                return result instanceof Connection c ? controlled(c, Connection.class) : result;
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }));
    }

    /** The next COMMIT of this thread takes effect or not, and its reply does not arrive. */
    void loseNextCommitReply(boolean committed) {
        nextCommit.set(new ReplacedCommit(Thread.currentThread(), real -> {
            if (committed) {
                real.commit();
            }
            throw new SQLException("synthetic: COMMIT outcome lost", "08006");
        }));
    }

    // ---- helpers --------------------------------------------------------------------------------------------------------------

    static byte[] b(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    static byte[] large() {
        byte[] bytes = new byte[LARGE];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 31 + i / 4096);
        }
        return bytes;
    }

    IngestionService.Upload upload(String name, UUID parent) {
        return new IngestionService.Upload(isolated.ingestion().startBatch(fx.editor, null).batchId(), fx.nextKey(), name, null,
                Restriction.NORMAL, null, parent, parent == null ? null : "cropped");
    }

    FileOperation receive(long length, InputStream body) {
        return isolated.ingestion().receive(fx.editor, upload("scan.tif", null), length, body);
    }

    FileOperation receive(byte[] bytes) {
        return receive(bytes.length, new ByteArrayInputStream(bytes));
    }

    FileOperation receiveRepair(ArchivalFile f, byte[] bytes) {
        return isolated.repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length, new ByteArrayInputStream(bytes));
    }

    boolean process(UUID id) {
        return isolated.processor().process(id, () -> { });
    }

    FileOperation op(UUID id) {
        return fx.operation(id);
    }

    UUID token(UUID id) {
        return sql.sql("SELECT effect_interval_id FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query((rs, n) -> Optional.ofNullable(rs.getObject(1, UUID.class))).single().orElse(null);
    }

    long count(String from) {
        return sql.sql("SELECT count(*) FROM gas." + from).query(Long.class).single();
    }

    Path staged(UUID id) {
        return fx.staging.resolve(id + ".part");
    }

    Path target(UUID id) {
        return fx.volumeRoot.resolve(op(id).targetPath());
    }

    List<Path> originals() throws IOException {
        try (Stream<Path> s = Files.walk(fx.volumeRoot.resolve("originals"))) {
            return s.filter(Files::isRegularFile).toList();
        }
    }

    /** A change by the test itself or by the ordinary product, which the watch does not count. */
    void outside(String statement, UUID id) {
        Transactions.template(fx.ds).executeWithoutResult(s -> {
            sql.sql("SELECT set_config('c9.outside', 'on', true)").query(String.class).single();
            assertThat(sql.sql(statement).param("id", id).update()).isEqualTo(1);
        });
    }

    /** Ordinary product steps before the isolated ones. */
    <T> T ordinarily(java.util.function.Supplier<T> steps) {
        try {
            return steps.get();
        } finally {
            sql.sql("DELETE FROM gas.c9_unowned").update();
            locks.clear();
        }
    }

    ArchivalFile archived(byte[] bytes) {
        return ordinarily(() -> fx.ingest(fx.editor, "original.tif", bytes));
    }

    ArchivalFile missing(byte[] bytes) throws IOException {
        ArchivalFile f = archived(bytes);
        SafeFiles.clearReadOnly(fx.storedPath(f));
        Files.delete(fx.storedPath(f));
        ordinarily(() -> fx.scan(fx.services(), "QUICK"));
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        return f;
    }

    ContentState contentState(ArchivalFile f) {
        return fx.preservation().context().contents().find(f.contentId()).orElseThrow().state();
    }

    GenerationState generation(UUID contentId, int generation) {
        return fx.preservation().context().contents().generation(contentId, generation).orElseThrow().state();
    }

    /** The ordered locks of the last transaction that locked at {@code level}. */
    List<Level> locksOfTransactionWith(Level level) {
        return locks.stream().map(t -> t.stream().map(Acquisition::level).toList()).filter(t -> t.contains(level))
                .reduce((x, y) -> y).orElseThrow();
    }

    boolean advisoryLockIsFree(UUID id) {
        var held = new OperationLocks(fx.ds).tryLock("file-operation", id);
        held.ifPresent(OperationLocks.Held::close);
        return held.isPresent();
    }

    void rejectAtCommit(String when) {
        sql.sql("CREATE FUNCTION gas.c9_reject() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN RAISE EXCEPTION ''synthetic: rejected at COMMIT''; END'").update();
        sql.sql("CREATE CONSTRAINT TRIGGER c9_reject AFTER UPDATE ON gas.file_operation DEFERRABLE INITIALLY DEFERRED "
                + "FOR EACH ROW WHEN (" + when + ") EXECUTE FUNCTION gas.c9_reject()").update();
    }

    /** Every required force (the file) and flush (the directory) in order; the one numbered {@code failing}, from 0, fails. */
    List<Path> durability(int failing) {
        List<Path> seen = new CopyOnWriteArrayList<>();
        effects.beforeDurability = (id, path) -> {
            seen.add(path);
            if (seen.size() == failing + 1) {
                throw new IOException("synthetic: not durable");
            }
        };
        return seen;
    }

    /** Nobody else gets authority over the operation: not a worker, not recovery, not an acquisition. */
    void assertKept(UUID id, UUID token) {
        assertThat(token).isNotNull();
        effects.beforeDurability = (operation, path) -> { };
        FileOperation before = op(id);
        assertThat(process(id)).isFalse();
        isolated.recovery().runOnce();
        assertThat(admitted.acquire(id, owner())).isInstanceOf(EffectOwnership.Refused.class);
        assertThat(token(id)).isEqualTo(token);
        assertThat(op(id).state()).isEqualTo(before.state());
        assertThat(op(id).targetCreated()).isEqualTo(before.targetCreated());
    }
}
