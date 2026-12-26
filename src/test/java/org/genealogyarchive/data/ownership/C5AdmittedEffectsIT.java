package org.genealogyarchive.data.ownership;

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
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
    private JdbcClient sql;
    private UUID archiveId;
    private final EffectLifecycle lifecycle = new EffectLifecycle();
    private AdmittedEffects effects;
    private EffectOwner owner;

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.withPoolSize(temp, 8);
        sql = JdbcClient.create(fx.ds);
        archiveId = sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();
        CandidateControlMigration.migrate(fx.ds, INSTALLATION, HOST);
        effects = new AdmittedEffects(lifecycle, new EffectOwnership(fx.ds, Duration.ofSeconds(20)), new EffectTransactions(fx.ds));
        owner = owner(HOST, PROCESS);
    }

    @AfterEach
    void tearDown() {
        fx.close();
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
                return HOST;
            }

            @Override
            public String processIdentity() {
                return PROCESS;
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
            lifecycle.apply(new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host"))));
            return written;
        })).isInstanceOf(EffectsStoppedException.class);
        assertThat(fx.operation(id).message()).isNull();
        effects.withdraw(interval);
        assertThat(interval(id)).isEqualTo(interval.token().interval());
    }

    /** The acquisition waits on the row when the mismatch is found, then commits. It must not become an interval. */
    @Test
    void c5_latch_aMismatchDuringAnAcquisitionGivesNoInterval() throws Exception {
        admit();
        UUID id = operation();
        CompletableFuture<Object> acquisition;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.execute("SELECT 1 FROM gas.file_operation WHERE operation_id = '" + id + "' FOR UPDATE");
            acquisition = CompletableFuture.supplyAsync(() -> effects.acquire(id, owner));
            awaitLockWait();
            lifecycle.apply(new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host"))));
            blocker.rollback();
        }
        assertThatThrownBy(() -> acquisition.get(60, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(EffectsStoppedException.class);
        assertThat(interval(id)).as("released again: it had no effect").isNull();
        AtomicInteger exits = new AtomicInteger();
        assertThat(lifecycle.exitWhenQuiet(Duration.ofSeconds(30), exits::incrementAndGet)).isTrue();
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
