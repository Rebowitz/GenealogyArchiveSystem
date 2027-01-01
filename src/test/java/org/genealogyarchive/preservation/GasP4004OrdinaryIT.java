package org.genealogyarchive.preservation;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.LockSequence.Mode;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.testsupport.FormerGenerationRule;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * WP1 closing increment, GAS-P4-004 in the ordinary product: both places that plan a copy of stored content first lock the content row and then
 * take a number above every one ever stored or planned. {@link FormerGenerationRule} is the control. The effect on an older move is in
 * {@code candidate/GasP4004CandidateIT}.
 */
class GasP4004OrdinaryIT {

    @TempDir
    Path temp;
    private PreservationFixture fx;
    private byte[] bytes;
    private ArchivalFile missing;

    @BeforeEach
    void setUp() throws Exception {
        // A worker holds two connections (its lock and its transaction); two workers and the test itself need more than the usual four.
        fx = PreservationFixture.withPoolSize(temp, 8);
        bytes = new byte[3_000_000];
        new Random(4).nextBytes(bytes);
        missing = fx.ingest(fx.editor, "parish register.tif", bytes);
        assertThat(fx.storedPath(missing).toFile().setWritable(true)).isTrue();
        Files.delete(fx.storedPath(missing));
        fx.scan(fx.services(), "QUICK");
        assertThat(fx.preservation().context().effects().owned()).as("the ordinary product").isFalse();
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p004_aNumberThatAnotherRepairPlannedIsNotPlannedAgain(boolean formerRule) {
        if (formerRule) {
            FormerGenerationRule.install(fx.ds);
        }
        UUID first = repair();
        crash(first, Point.BEFORE_TARGET_CREATE);
        UUID second = repair();
        crash(second, Point.BEFORE_TARGET_CREATE);
        assertThat(fx.operation(first).targetGeneration()).isEqualTo(2);
        assertThat(fx.operation(second).targetGeneration()).isEqualTo(formerRule ? 2 : 3);
        assertThat(fx.operation(second).targetPath().equals(fx.operation(first).targetPath())).isEqualTo(formerRule);
    }

    /** The second place: the new plan after a partial copy was set aside. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p004_aNewPlanAfterAPartialCopyAvoidsWhatOthersPlanned(boolean formerRule) throws Exception {
        UUID partial = repair();
        crash(partial, Point.DURING_COPY);
        UUID other = repair();
        crash(other, Point.BEFORE_TARGET_CREATE);
        assertThat(fx.operation(partial).targetGeneration()).isEqualTo(2);
        assertThat(fx.operation(other).targetGeneration()).isEqualTo(3);
        if (formerRule) {
            FormerGenerationRule.install(fx.ds);
        }
        crash(partial, Point.BEFORE_TARGET_CREATE);
        assertThat(fx.operation(partial).targetGeneration()).isEqualTo(formerRule ? 3 : 4);
        assertThat(fx.operation(partial).targetPath().equals(fx.operation(other).targetPath())).isEqualTo(formerRule);
        if (!formerRule) {
            assertThat(fx.process(partial).state()).isEqualTo(OperationState.COMPLETED);
            assertThat(Files.readAllBytes(fx.storedPath(missing))).isEqualTo(bytes);
        }
    }

    /** Both wait for the content row before they choose, so neither misses what the other has not committed yet. */
    @Test
    void p004_concurrentPlannersGetDifferentNumbers() throws Exception {
        List<UUID> ids = List.of(repair(), repair());
        fx.faults.armSticky(Point.BEFORE_TARGET_CREATE, operation -> {
            throw new SimulatedCrash(Point.BEFORE_TARGET_CREATE);
        });
        List<CompletableFuture<Void>> planners;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.execute("SELECT 1 FROM gas.file_content WHERE content_id = '" + missing.contentId() + "' FOR UPDATE");
            planners = ids.stream().map(id -> CompletableFuture.runAsync(() -> fx.process(id))).toList();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            while (JdbcClient.create(fx.ds).sql("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()")
                    .query(Long.class).single() < 2) {
                assertThat(System.nanoTime()).as("both planners wait for the content").isLessThan(deadline);
                Thread.sleep(20);
            }
            blocker.rollback();
        }
        for (CompletableFuture<Void> p : planners) {
            assertThatThrownBy(() -> p.get(60, TimeUnit.SECONDS)).hasRootCauseInstanceOf(SimulatedCrash.class);
        }
        assertThat(ids.stream().map(id -> fx.operation(id).targetGeneration())).containsExactlyInAnyOrder(2, 3);
    }

    /** Each planning transaction announces exactly one ordered lock, the content at its final strength: no new lock order. */
    @Test
    void p004_planningLocksTheContentRowAndNothingElse() throws Exception {
        UUID id = repair();
        List<List<Acquisition>> seen = new CopyOnWriteArrayList<>();
        try (AutoCloseable ignored = LockSequence.observe(seen::add)) {
            crash(id, Point.BEFORE_TARGET_CREATE);
            assertThat(seen).as("the plan").containsExactly(List.of(content()));
            crash(id, Point.DURING_COPY);
            seen.clear();
            crash(id, Point.BEFORE_TARGET_CREATE);
            assertThat(seen).as("the new plan").containsExactly(List.of(content()));
        }
        assertThat(fx.operation(id).targetGeneration()).isEqualTo(3);
    }

    private Acquisition content() {
        return new Acquisition(Level.L1_CONTENT, "file_content", missing.contentId(), Mode.UPDATE);
    }

    @Test
    void p004_exhaustedNumberingBlocks() {
        UUID last = repair();
        JdbcClient.create(fx.ds).sql("UPDATE gas.file_operation SET target_generation = 2147483647 WHERE operation_id = :id").param("id", last).update();
        UUID id = repair();
        FileOperation after = fx.process(id);
        assertThat(after.state()).isEqualTo(OperationState.BLOCKED);
        assertThat(after.blockedReason()).isEqualTo(BlockedReason.STATE_UNKNOWN);
        assertThat(after.message()).contains("exhausted");
        assertThat(after.targetPath()).isNull();
    }

    private UUID repair() {
        return fx.preservation().repair().receive(fx.admin, missing.contentId(), "good.tif", bytes.length, new ByteArrayInputStream(bytes))
                .operationId();
    }

    private void crash(UUID operation, Point at) {
        fx.faults.crashAt(at);
        assertThatThrownBy(() -> fx.process(operation)).isInstanceOf(SimulatedCrash.class);
    }
}
