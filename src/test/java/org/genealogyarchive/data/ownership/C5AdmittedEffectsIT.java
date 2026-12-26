package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Decision;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Expected;
import org.genealogyarchive.data.ownership.RuntimeAdmission.HostFacts;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C5: runtime admission against real databases, and the OD-4 latch in front of the accepted C4 ownership.
 * Host facts and identities are synthetic. A schema status of CURRENT for the candidate schema is supplied by the test,
 * because no product build reports it.
 */
class C5AdmittedEffectsIT {

    private static final String INSTALLATION = "synthetic-test-installation";
    private static final String HOST = "synthetic-test-host";
    private static final String PROCESS = "gas-pid/1;windows;pid=4242;created=134112345678901234";
    private static final Supplier<SchemaStatus> CURRENT =
            () -> new SchemaStatus(SchemaStatus.State.CURRENT, "0026", List.of(), List.of());

    @TempDir
    Path temp;
    private PreservationFixture fx;
    /** The fixture's DataSource, whose next COMMIT can be replaced. Effects and test statements share it. */
    private DataSource ds;
    private final AtomicReference<Commit> nextCommit = new AtomicReference<>();
    /** What happens instead of closing a connection; null closes it. */
    private volatile Commit termination;
    private String host = HOST;
    private String process = PROCESS;
    private JdbcClient sql;
    private UUID archiveId;
    private final EffectLifecycle lifecycle = new EffectLifecycle();
    private AdmittedEffects effects;
    private EffectOwner owner;

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.withPoolSize(temp, 8);
        ds = controlled(fx.ds, DataSource.class);
        sql = JdbcClient.create(ds);
        archiveId = sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();
        CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);
        effects = new AdmittedEffects(lifecycle, ds, Duration.ofSeconds(20));
        owner = owner(HOST, PROCESS);
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    /** What happens at a COMMIT that the product has requested. */
    @FunctionalInterface
    private interface Commit {
        void commit(Connection real) throws SQLException;
    }

    private <T> T controlled(T real, Class<T> type) {
        return type.cast(Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {type}, (p, m, args) -> {
            if (m.getDeclaringClass() == Object.class) {
                return switch (m.getName()) {
                    case "equals" -> p == args[0];
                    case "hashCode" -> System.identityHashCode(p);
                    default -> "controlled " + real;
                };
            }
            Commit replaced = m.getName().equals("commit") ? nextCommit.getAndSet(null) : null;
            if (replaced != null) {
                replaced.commit((Connection) real);
                return null;
            }
            Commit replacedTermination = m.getName().equals("abort") ? termination : null;
            if (replacedTermination != null) {
                replacedTermination.commit((Connection) real);
                return null;
            }
            Object result = invoke(real, m, args);
            return result instanceof Connection c ? controlled(c, Connection.class) : result;
        }));
    }

    private static Object invoke(Object target, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static EffectOwner owner(String host, String process) {
        return new EffectOwner(new InstallationBinding(INSTALLATION, host, ProcessIdentity.Platform.WINDOWS), UUID.randomUUID(),
                Instant.parse("2026-12-25T10:11:12.123456Z"), ProcessIdentity.parse(process));
    }

    private Decision check(PreservationFixture of, Supplier<SchemaStatus> schema) {
        HostFacts facts = new HostFacts() {
            @Override
            public Optional<String> fenceProblem() {
                return Optional.empty();
            }

            @Override
            public String hostId() {
                if (host == null) {
                    throw new IllegalStateException("unreadable");
                }
                return host;
            }

            @Override
            public String processIdentity() {
                return process;
            }
        };
        return new RuntimeAdmission(new Expected(INSTALLATION, archiveId), facts, schema, new ControlStateReader(of.ds)::read).check();
    }

    private void assertNotAdmitted(Decision decision, boolean mismatch, Check check) {
        assertThat(decision).isInstanceOfSatisfying(NotAdmitted.class, n -> {
            assertThat(n.problems()).extracting(Problem::check).containsExactly(check);
            assertThat(n.mismatch()).isEqualTo(mismatch);
        });
    }

    private void state(String assignment) {
        assertThat(sql.sql("UPDATE gas.installation_state SET " + assignment).update()).isEqualTo(1);
    }

    private void admit() {
        state("mode = 'READY', ready_report_digest = sha256('synthetic report')");
        lifecycle.apply(check(fx, CURRENT));
    }

    private void mismatch() {
        state("mode = 'OFFLINE'");
        lifecycle.apply(check(fx, CURRENT));
        assertThat(lifecycle.stopped()).isTrue();
    }

    /** Another host is established, as {@link #mismatch}, but without using the database. */
    private void stop() {
        lifecycle.apply(new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host"))));
    }

    private void assertExits(boolean expected) throws InterruptedException {
        AtomicInteger exits = new AtomicInteger();
        assertThat(lifecycle.exitWhenQuiet(expected ? Duration.ofSeconds(30) : Duration.ofMillis(100), exits::incrementAndGet))
                .isEqualTo(expected);
        assertThat(exits).hasValue(expected ? 1 : 0);
    }

    private UUID operation() {
        return fx.receive(fx.editor, "f.txt", "f".getBytes(StandardCharsets.UTF_8)).operationId();
    }

    private EffectInterval acquire(UUID id) {
        return ((Acquired) effects.acquire(id, owner)).interval();
    }

    private String row(UUID id) {
        return sql.sql("SELECT xmin::text || ' ' || ctid::text FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query(String.class).single();
    }

    private UUID interval(UUID id) {
        return sql.sql("SELECT effect_interval_id FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query((rs, n) -> Optional.ofNullable(rs.getObject(1, UUID.class))).single().orElse(null);
    }

    private int write(UUID id, String text) {
        return sql.sql("UPDATE gas.file_operation SET message = :m WHERE operation_id = :id").param("m", text).param("id", id).update();
    }

    // ---- admission ------------------------------------------------------------------------------------------------------------

    @Test
    void c5_admission_theSeededInstallationIsRefusedUntilItIsReady() {
        assertNotAdmitted(check(fx, CURRENT), true, Check.INSTALLATION_MODE);
        state("mode = 'READY', ready_report_digest = sha256('synthetic report')");
        assertThat(check(fx, CURRENT)).isEqualTo(new Admitted(INSTALLATION, HOST, archiveId, PROCESS));
        state("installation_id = 'another-installation'");
        assertNotAdmitted(check(fx, CURRENT), true, Check.INSTALLATION_BINDING);
        state("installation_id = '" + INSTALLATION + "', host_id = 'another-host'");
        assertNotAdmitted(check(fx, CURRENT), true, Check.HOST_BINDING);
    }

    /** D4-51D: with the product's own schema check, neither kind of database can ever be admitted. */
    @Test
    void c5_isolation_theProductBuildAdmitsNoDatabase() throws IOException {
        state("mode = 'READY', ready_report_digest = sha256('synthetic report')");
        SchemaMigrator product = new SchemaMigrator(fx.ds);
        assertThat(product.status().state()).isEqualTo(SchemaStatus.State.AHEAD);
        assertNotAdmitted(check(fx, product::status), true, Check.SCHEMA);
        try (PreservationFixture ordinary = PreservationFixture.create(temp.resolve("ordinary"))) {
            SchemaMigrator current = new SchemaMigrator(ordinary.ds);
            assertThat(current.status().state()).isEqualTo(SchemaStatus.State.CURRENT);
            assertNotAdmitted(check(ordinary, current::status), false, Check.INSTALLATION_STATE);
        }
    }

    @Test
    void c5_admission_aLostDatabaseSuspendsWithoutStoppingTheProcess() throws Exception {
        admit();
        lifecycle.apply(check(fx, () -> {
            throw new IllegalStateException("no connection");
        }));
        assertThat(lifecycle.stopped()).isFalse();
        UUID id = operation();
        assertThatThrownBy(() -> effects.acquire(id, owner)).isInstanceOf(EffectsStoppedException.class);
        lifecycle.apply(check(fx, CURRENT));
        assertThat(effects.release(acquire(id))).isEqualTo(new Released());
    }

    // ---- ownership behind the latch -------------------------------------------------------------------------------------------

    @Test
    void c5_latch_noTokenIsRecordedWithoutAdmissionOrForAnotherIdentity() {
        UUID id = operation();
        String before = row(id);
        assertThatThrownBy(() -> effects.acquire(id, owner)).isInstanceOf(EffectsStoppedException.class);
        admit();
        for (EffectOwner other : List.of(owner("another-host", PROCESS),
                owner(HOST, "gas-pid/1;windows;pid=4242;created=134112345678901235"))) {
            assertThatThrownBy(() -> effects.acquire(id, other)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(row(id)).isEqualTo(before);
        assertThat(effects.release(acquire(id))).as("positive control").isEqualTo(new Released());
    }

    @Test
    void c5_latch_afterAMismatchAnOpenIntervalCanOnlyEnd() throws Exception {
        admit();
        UUID finished = operation();
        UUID unfinished = operation();
        UUID next = operation();
        EffectInterval a = acquire(finished);
        EffectInterval b = acquire(unfinished);
        assertThat(effects.<Integer>run("write", List.of(a), l -> write(finished, "before"))).isEqualTo(1);
        mismatch();
        String untouched = row(next);
        assertThatThrownBy(() -> effects.acquire(next, owner)).isInstanceOf(EffectsStoppedException.class);
        assertThat(row(next)).isEqualTo(untouched);
        AtomicInteger ran = new AtomicInteger();
        assertThatThrownBy(() -> effects.run("write", List.of(b), l -> ran.incrementAndGet())).isInstanceOf(EffectsStoppedException.class);
        assertThat(ran).hasValue(0);

        AtomicInteger exits = new AtomicInteger();
        assertThat(lifecycle.exitWhenQuiet(Duration.ofMillis(100), exits::incrementAndGet)).isFalse();
        assertThat(effects.release(a)).isEqualTo(new Released());
        assertThat(interval(finished)).isNull();
        assertThat(lifecycle.exitWhenQuiet(Duration.ofMillis(100), exits::incrementAndGet)).as("one is still open").isFalse();
        effects.withdraw(b);
        assertThat(interval(unfinished)).as("the token stays for recovery").isEqualTo(b.token().interval());
        assertThat(exits).hasValue(0);
        assertThat(lifecycle.exitWhenQuiet(Duration.ofSeconds(30), exits::incrementAndGet)).isTrue();
        assertThat(exits).hasValue(1);
    }

    @Test
    void c5_latch_aMismatchDuringAnEffectTransactionRollsItBack() {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> {
            int written = write(id, "during");
            stop();
            return written;
        })).isInstanceOf(EffectsStoppedException.class);
        assertThat(fx.operation(id).message()).isNull();
        effects.withdraw(interval);
        assertThat(interval(id)).isEqualTo(interval.token().interval());
    }

    /** The acquisition waits on the row when the mismatch is found. It must neither commit nor become an interval. */
    @Test
    void c5_latch_aMismatchDuringAnAcquisitionGivesNoInterval() throws Exception {
        admit();
        UUID id = operation();
        String before = row(id);
        CompletableFuture<Object> acquisition;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.execute("SELECT 1 FROM gas.file_operation WHERE operation_id = '" + id + "' FOR UPDATE");
            acquisition = CompletableFuture.supplyAsync(() -> effects.acquire(id, owner));
            awaitLockWait();
            stop();
            blocker.rollback();
        }
        assertThatThrownBy(() -> acquisition.get(60, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(EffectsStoppedException.class);
        assertThat(interval(id)).isNull();
        assertThat(row(id)).as("never recorded, rather than released again").isEqualTo(before);
        assertExits(true);
    }

    // ---- finding 66-01 and the OD-4 supplement: mismatch and final commitment authorization, in both orders ----------------

    /** The insertion waits for its batch row when the mismatch is found, before the event and the token are written. */
    @Test
    void f66_01_aMismatchDuringAnInsertingAcquisitionLeavesNoOperationAndNoHistory() throws Exception {
        admit();
        NewOperation creation = newOperation();
        CompletableFuture<Object> acquisition;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.execute("SELECT 1 FROM gas.file_upload_batch WHERE batch_id = '" + creation.batchId() + "' FOR UPDATE");
            acquisition = CompletableFuture.supplyAsync(() -> effects.acquireInserting(creation, "created", owner));
            awaitLockWait();
            stop();
            blocker.rollback();
        }
        assertThatThrownBy(() -> acquisition.get(60, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(EffectsStoppedException.class);
        assertThat(operations().find(creation.operationId())).isEmpty();
        assertThat(operations().events(creation.operationId())).isEmpty();
        assertExits(true);
    }

    /** The acquisition committed, so its operation and history stay. The interval is not given out; its token is cleared. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void f66_01_anAcquisitionCommittedBeforeTheMismatchIsSettled(boolean inserting) throws Exception {
        admit();
        NewOperation creation = newOperation();
        UUID id = inserting ? creation.operationId() : operation();
        AtomicReference<UUID> recorded = new AtomicReference<>();
        nextCommit.set(real -> {
            real.commit();
            recorded.set(interval(id));
            stop();
        });
        assertThatThrownBy(() -> {
            if (inserting) {
                effects.acquireInserting(creation, "created", owner);
            } else {
                effects.acquire(id, owner);
            }
        }).isInstanceOf(EffectsStoppedException.class);
        assertThat(recorded.get()).as("the token was committed").isNotNull();
        assertThat(interval(id)).as("and released again: it had no effect").isNull();
        if (inserting) {
            assertThat(operations().find(id)).isPresent();
            assertThat(operations().events(id)).hasSize(1);
        }
        assertExits(true);
    }

    /**
     * OD-4 supplement D: authorized before the mismatch, sent after it. The acquisition commits, and is settled as one that
     * did: no interval is given out, the token is cleared, and an inserted operation keeps its history.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_anAcquisitionAuthorizedBeforeTheMismatchMayCommitAfterIt(boolean inserting) throws Exception {
        admit();
        NewOperation creation = newOperation();
        UUID id = inserting ? creation.operationId() : operation();
        AtomicReference<UUID> recorded = new AtomicReference<>();
        termination = NOT_CLOSED;
        nextCommit.set(real -> {
            stop();
            real.commit();
            recorded.set(interval(id));
        });
        assertThatThrownBy(() -> start(effects, inserting, creation, id)).isInstanceOf(EffectsStoppedException.class)
                .hasMessageContaining("had committed");
        assertThat(recorded.get()).as("the token was committed").isNotNull();
        assertThat(interval(id)).isNull();
        if (inserting) {
            assertThat(operations().find(id)).isPresent();
            assertThat(operations().events(id)).hasSize(1);
        }
        assertThatThrownBy(() -> effects.acquire(id, owner)).isInstanceOf(EffectsStoppedException.class);
        assertExits(true);
    }

    /**
     * Supplement G, H: the authorized COMMIT fails before it is sent and its connection cannot be closed. Nothing else may
     * commit it, and as its backend stays present the outcome is undecided rather than guessed.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_anAcquisitionWhoseCommitWasNotSentIsNotCommittedByTheCleanup(boolean inserting) throws Exception {
        admit();
        NewOperation creation = newOperation();
        UUID id = inserting ? creation.operationId() : operation();
        String before = inserting ? null : row(id);
        termination = NOT_CLOSED;
        nextCommit.set(real -> {
            stop();
            throw new SQLException("synthetic: COMMIT not sent", "08006");
        });
        assertThat(start(new AdmittedEffects(lifecycle, ds, Duration.ofMillis(300)), inserting, creation, id))
                .isInstanceOf(EffectOwnership.AcquisitionUndecided.class);
        if (inserting) {
            assertThat(operations().find(id)).isEmpty();
            assertThat(operations().events(id)).isEmpty();
        } else {
            assertThat(row(id)).isEqualTo(before);
        }
        assertExits(true);
    }

    private EffectOwnership.Acquisition start(AdmittedEffects by, boolean inserting, NewOperation creation, UUID id) {
        return inserting ? by.acquireInserting(creation, "created", owner) : by.acquire(id, owner);
    }

    private static final Commit NOT_CLOSED = real -> {
        throw new SQLException("synthetic: the connection cannot be closed");
    };

    /** The run waits for its operation row when the mismatch is found. Its work must not begin. */
    @Test
    void f66_01_aMismatchWhileWaitingForTheRowPreventsTheWork() throws Exception {
        admit();
        UUID id = operation();
        CompletableFuture<Void> acquired = new CompletableFuture<>();
        CompletableFuture<Void> go = new CompletableFuture<>();
        AtomicInteger ran = new AtomicInteger();
        CompletableFuture<Void> work = CompletableFuture.runAsync(() -> {
            EffectInterval interval = acquire(id);
            acquired.complete(null);
            go.join();
            assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> ran.incrementAndGet()))
                    .isInstanceOf(EffectsStoppedException.class);
            assertThat(effects.release(interval)).isEqualTo(new Released());
        });
        CompletableFuture.anyOf(acquired, work).get(60, TimeUnit.SECONDS);
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.execute("SELECT 1 FROM gas.file_operation WHERE operation_id = '" + id + "' FOR UPDATE");
            go.complete(null);
            awaitLockWait();
            stop();
            blocker.rollback();
        }
        work.get(60, TimeUnit.SECONDS);
        assertThat(ran).hasValue(0);
        assertExits(true);
    }

    /** The work has returned; the mismatch is found in the last callback before the COMMIT. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void f66_01_aMismatchAfterTheWorkButBeforeTheCommitRollsBack(boolean atCompletion) throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    if (!atCompletion) {
                        stop();
                    }
                }

                @Override
                public void beforeCompletion() {
                    if (atCompletion) {
                        stop();
                    }
                }
            });
            return write(id, "pending");
        })).isInstanceOf(EffectsStoppedException.class);
        assertThat(fx.operation(id).message()).isNull();
        assertExits(false);
        assertThat(effects.release(interval)).as("a known rollback leaves the interval releasable").isEqualTo(new Released());
        assertExits(true);
    }

    /** Mismatch first, and no connection can be closed: still a known rollback. */
    @Test
    void a69_aRefusedEffectDoesNotDependOnClosingItsConnection() throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        String before = row(id);
        termination = NOT_CLOSED;
        AtomicInteger commits = new AtomicInteger();
        nextCommit.set(real -> commits.incrementAndGet());
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> {
            int written = write(id, "pending");
            stop();
            return written;
        })).isInstanceOf(EffectsStoppedException.class);
        assertThat(commits).as("COMMIT requests").hasValue(0);
        nextCommit.set(null);
        assertThat(row(id)).isEqualTo(before);
        assertThat(effects.release(interval)).isEqualTo(new Released());
        assertExits(true);
    }

    /** Supplement D and its explicit consequence: several authorized transactions commit after the mismatch, and no other. */
    @Test
    void a69_effectsAuthorizedBeforeTheMismatchMayCommitAfterItAndNothingElse() throws Exception {
        admit();
        termination = NOT_CLOSED;
        List<UUID> ids = List.of(operation(), operation());
        CompletableFuture<Void> send = new CompletableFuture<>();
        List<CompletableFuture<Void>> owners = new ArrayList<>();
        for (UUID id : ids) {
            CompletableFuture<Void> authorized = new CompletableFuture<>();
            CompletableFuture<Void> thread = new CompletableFuture<>();
            Thread.ofPlatform().start(() -> {
                try {
                    EffectInterval interval = acquire(id);
                    nextCommit.set(real -> {
                        authorized.complete(null);
                        send.join();
                        real.commit();
                    });
                    assertThat(effects.<Integer>run("write", List.of(interval), l -> write(id, "authorized"))).isEqualTo(1);
                    assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "later")))
                            .isInstanceOf(EffectsStoppedException.class);
                    assertThat(effects.release(interval)).isEqualTo(new Released());
                    thread.complete(null);
                } catch (Throwable t) {
                    thread.completeExceptionally(t);
                }
            });
            CompletableFuture.anyOf(authorized, thread).get(60, TimeUnit.SECONDS);
            owners.add(thread);
        }
        stop();
        for (UUID id : ids) {
            assertThat(fx.operation(id).message()).as("not sent yet").isNull();
        }
        assertExits(false);
        send.complete(null);
        for (CompletableFuture<Void> thread : owners) {
            thread.get(60, TimeUnit.SECONDS);
        }
        for (UUID id : ids) {
            assertThat(fx.operation(id).message()).isEqualTo("authorized");
            assertThat(interval(id)).isNull();
        }
        assertExits(true);
    }

    /** The authorized COMMIT fails before it is sent, and its connection cannot be closed. The cleanup must not commit. */
    @Test
    void a69_anEffectWhoseCommitWasNotSentIsNotCommittedByTheCleanup() throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        String before = row(id);
        termination = NOT_CLOSED;
        nextCommit.set(real -> {
            stop();
            throw new SQLException("synthetic: COMMIT not sent", "08006");
        });
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "unsent")))
                .isInstanceOf(EffectTransactions.EffectOutcomeUnknownException.class);
        assertThat(row(id)).isEqualTo(before);
        assertExits(false);
        effects.withdraw(interval);
        assertThat(interval(id)).as("the token stays for recovery").isEqualTo(interval.token().interval());
        assertExits(true);
    }

    /** Closing the connection of an unconfirmed COMMIT hangs. The mismatch is recorded all the same, and the process stays. */
    @Test
    void a69_aStalledTerminationDelaysNoMismatchAndReleasesNoRegistration() throws Exception {
        admit();
        UUID id = operation();
        CompletableFuture<Void> stalled = new CompletableFuture<>();
        CompletableFuture<Void> resume = new CompletableFuture<>();
        termination = real -> {
            stalled.complete(null);
            resume.join();
            real.abort(Runnable::run);
        };
        CompletableFuture<Void> work = CompletableFuture.runAsync(() -> {
            EffectInterval interval = acquire(id);
            nextCommit.set(real -> {
                real.commit();
                throw new SQLException("synthetic: COMMIT reply lost", "08006");
            });
            assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "authorized")))
                    .isInstanceOf(EffectTransactions.EffectOutcomeUnknownException.class);
            assertThatThrownBy(() -> effects.release(interval)).isInstanceOf(EffectInterval.IntervalNotUsable.class);
            effects.withdraw(interval);
        });
        try {
            CompletableFuture.anyOf(stalled, work).get(60, TimeUnit.SECONDS);
            CompletableFuture.runAsync(this::stop).get(60, TimeUnit.SECONDS);
            assertThat(lifecycle.stopped()).isTrue();
            assertThat(work).isNotDone();
            assertExits(false);
        } finally {
            resume.complete(null);
        }
        work.get(60, TimeUnit.SECONDS);
        assertThat(fx.operation(id).message()).isEqualTo("authorized");
        assertThat(interval(id)).as("the token stays for recovery").isNotNull();
        assertExits(true);
    }

    /** Supplement B: a callback after the commit, or after the rollback, writes on the same connection. It never commits. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_noWriteAfterCompletionIsCommitted(boolean refused) {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        AtomicInteger late = new AtomicInteger();
        Supplier<Integer> run = () -> effects.run("write", List.of(interval), l -> {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCompletion() {
                    if (refused) {
                        stop();
                    }
                }

                @Override
                public void afterCompletion(int status) {
                    late.addAndGet(write(id, "after completion"));
                }
            });
            return write(id, "authorized");
        });
        if (refused) {
            assertThatThrownBy(run::get).isInstanceOf(EffectsStoppedException.class);
        } else {
            assertThat(run.get()).isEqualTo(1);
        }
        assertThat(late).as("the late statement was executed").hasValue(1);
        assertThat(fx.operation(id).message()).isEqualTo(refused ? null : "authorized");
        assertThat(effects.release(interval)).isEqualTo(new Released());
    }

    /** The server is executing the COMMIT when the mismatch is found. The mismatch does not wait; the result is awaited. */
    @Test
    void a69_aCommitAlreadySentIsSettledByItsReply() throws Exception {
        admit();
        UUID id = operation();
        sql.sql("CREATE FUNCTION gas.f66_wait() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN PERFORM pg_advisory_xact_lock(66, 1); RETURN NULL; END'").update();
        sql.sql("CREATE CONSTRAINT TRIGGER f66_wait AFTER UPDATE OF message ON gas.file_operation "
                + "DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION gas.f66_wait()").update();
        CompletableFuture<Void> work;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            s.execute("SELECT pg_advisory_lock(66, 1)");
            work = CompletableFuture.runAsync(() -> {
                EffectInterval interval = acquire(id);
                assertThat(effects.<Integer>run("write", List.of(interval), l -> write(id, "sent"))).isEqualTo(1);
                assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "later")))
                        .isInstanceOf(EffectsStoppedException.class);
                assertThat(effects.release(interval)).isEqualTo(new Released());
            });
            awaitLockWait();
            stop();
            assertExits(false);
            assertThat(work).as("the server has not finished").isNotDone();
            assertThat(fx.operation(id).message()).isNull();
        }
        work.get(60, TimeUnit.SECONDS);
        assertThat(fx.operation(id).message()).isEqualTo("sent");
        assertExits(true);
    }

    @Test
    void f66_01_aCommitConfirmedAroundTheMismatchStandsAndKeepsItsRegistration() throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        nextCommit.set(real -> {
            real.commit();
            stop();
        });
        assertThat(effects.<Integer>run("write", List.of(interval), l -> write(id, "decided"))).isEqualTo(1);
        assertThat(fx.operation(id).message()).isEqualTo("decided");
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "later")))
                .isInstanceOf(EffectsStoppedException.class);
        assertExits(false);
        assertThat(effects.release(interval)).isEqualTo(new Released());
        assertExits(true);
    }

    @Test
    void f66_01_aDecidedCommitWithoutAReplyIsStillReportedAsUnknown() throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        nextCommit.set(real -> {
            real.commit();
            stop();
            throw new SQLException("synthetic: COMMIT reply lost", "08006");
        });
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "decided")))
                .isInstanceOf(EffectTransactions.EffectOutcomeUnknownException.class);
        assertThatThrownBy(() -> effects.release(interval)).isInstanceOf(EffectInterval.IntervalNotUsable.class);
        assertExits(false);
        effects.withdraw(interval);
        assertThat(interval(id)).as("the token stays for recovery").isEqualTo(interval.token().interval());
        assertExits(true);
    }

    // ---- finding 66-02: a contradiction found by an incomplete check --------------------------------------------------------

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void f66_02_aChangedIdentityStopsAnOpenIntervalAlthoughAnotherFactIsMissing(boolean otherProcess) throws Exception {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        if (otherProcess) {
            host = null;
            process = "gas-pid/1;windows;pid=4242;created=134112345678901235";
            lifecycle.apply(check(fx, CURRENT));
        } else {
            host = "another-host";
            lifecycle.apply(check(fx, () -> {
                throw new IllegalStateException("no connection");
            }));
        }
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "wrong identity")))
                .isInstanceOf(EffectsStoppedException.class);
        host = HOST;
        process = PROCESS;
        Decision matching = check(fx, CURRENT);
        assertThat(matching).isInstanceOf(Admitted.class);
        lifecycle.apply(matching);
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> write(id, "wrong identity")))
                .isInstanceOf(EffectsStoppedException.class);
        assertThat(fx.operation(id).message()).isNull();
        assertExits(false);
        effects.withdraw(interval);
        assertExits(true);
    }

    @Test
    void f66_02_factsThatAreOnlyMissingDoNotStopAnOpenInterval() {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        host = null;
        lifecycle.apply(check(fx, () -> {
            throw new IllegalStateException("no connection");
        }));
        assertThat(lifecycle.stopped()).isFalse();
        assertThatThrownBy(() -> effects.acquire(operation(), owner)).isInstanceOf(EffectsStoppedException.class);
        assertThat(effects.<Integer>run("write", List.of(interval), l -> write(id, "same identity"))).isEqualTo(1);
        assertThat(effects.release(interval)).isEqualTo(new Released());
        host = HOST;
        lifecycle.apply(check(fx, CURRENT));
        assertThat(effects.release(acquire(id))).isEqualTo(new Released());
    }

    private FileOperationRepository operations() {
        return new FileOperationRepository(ds);
    }

    private NewOperation newOperation() {
        UUID id = UUID.randomUUID();
        return new NewOperation(id, OperationKind.INGEST, OperationState.RECEIVING, fx.editor, fx.volumeId,
                fx.newBatch(fx.editor), fx.nextKey(), id + ".part", null, null, null, "c5.txt", null, null,
                Restriction.NORMAL, null, null);
    }

    private void awaitLockWait() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (sql.sql("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock'")
                .query(Long.class).single() == 0) {
            assertThat(System.nanoTime()).as("no acquisition waited for the row").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    @Test
    void c5_latch_anIntervalNotOpenedHereIsRefused() {
        admit();
        UUID id = operation();
        EffectInterval interval = acquire(id);
        assertThat(effects.release(interval)).isEqualTo(new Released());
        assertThatThrownBy(() -> effects.release(interval)).isInstanceOf(EffectInterval.IntervalNotUsable.class);
        assertThatThrownBy(() -> effects.run("write", List.of(interval), l -> 1)).isInstanceOf(EffectInterval.IntervalNotUsable.class);
        assertThatThrownBy(() -> effects.withdraw(interval)).isInstanceOf(EffectInterval.IntervalNotUsable.class);
    }
}
