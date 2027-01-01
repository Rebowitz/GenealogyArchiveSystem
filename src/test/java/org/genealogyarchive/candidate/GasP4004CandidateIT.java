package org.genealogyarchive.candidate;

import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.FormerGenerationRule;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14, GAS-P4-004 through ordinary operations only: the attested move of an object that a cancelled repair left is
 * interrupted before its settlement, and then a newer repair of the same content begins. With the numbering that the
 * product had before the WP1 closing increment, as a control ({@link FormerGenerationRule}), the newer repair plans the location just emptied.
 * Since C11 a settlement looks again whether the location is empty; if the copy is made after that look, the settlement still takes away the claim
 * on it. In the product and in the candidate the newer repair has a location of its own, and its claim stays.
 */
@ExtendWith(CandidateServices.class)
class GasP4004CandidateIT {

    @TempDir
    Path temp;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c14_g4_aLateSettlementCannotReleaseANewerRepairsClaim(boolean candidate) throws Exception {
        lateSettlement(candidate, false);
    }

    /** Control: with the former numbering the settlement takes away the claim of the newer repair. */
    @Test
    void p004_control_theFormerRuleLosesTheClaim() throws Exception {
        lateSettlement(false, true);
    }

    private void lateSettlement(boolean candidate, boolean formerRule) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            CoreServices product = CoreServices.create(fx.ds, new VolumeRoots(Map.of(fx.volumeId, fx.volumeRoot)),
                    Clock.systemUTC(), new PasswordHasher(4), fx.settings(), fx.faults);
            CoreServices s = candidate ? fx.services() : product;
            byte[] bytes = new byte[3_000_000];
            new Random(4).nextBytes(bytes);
            ArchivalFile f = fx.ingest(fx.editor, "parish register.tif", bytes);
            assertThat(fx.storedPath(f).toFile().setWritable(true)).isTrue();
            Files.delete(fx.storedPath(f));
            fx.scan(s, "QUICK"); // records it as missing
            // By the ordinary product in both cases, as an archive may well bring it along: a repair whose copy was changed by somebody is
            // blocked and cancelled, and what it left at the location is recorded as unresolved.
            UUID older = repair(product, fx, f, bytes);
            crash(product, fx, Point.DURING_COPY, older);
            String location = fx.operation(older).targetPath();
            Files.write(fx.volumeRoot.resolve(location), new byte[] {1, 2, 3});
            product.preservation().processor().process(older, () -> { });
            assertThat(fx.operation(older).state()).isEqualTo(OperationState.BLOCKED);
            product.preservation().operations().cancel(fx.admin, older);
            product.preservation().operations().performCancel(older, "test");
            UUID unresolved = product.preservation().unresolved().open(fx.admin).stream().filter(u -> u.path().equals(location)).findFirst().orElseThrow()
                    .unresolvedId();

            // An Administrator attests the object. Its move is interrupted before the settlement.
            s.preservation().unresolved().attest(fx.admin, unresolved, "inspected");
            fx.faults.crashAt(Point.AFTER_QUARANTINE_MOVE);
            assertThatThrownBy(() -> s.preservation().unresolved().quarantineAttested(unresolved)).isInstanceOf(SimulatedCrash.class);
            assertThat(fx.volumeRoot.resolve(location)).as("moved, and not settled").doesNotExist();
            UUID newer = repair(s, fx, f, bytes);
            if (formerRule) {
                FormerGenerationRule.install(fx.ds);
            }
            // The worker's next attempt settles the move. Between its last look at the emptied location and the release of the claims there,
            // the newer repair makes its copy; the held row only makes sure of that order.
            CompletableFuture<Void> settlement;
            CompletableFuture<Void> repair;
            try (Connection blocker = fx.db.connect(); Statement st = blocker.createStatement()) {
                blocker.setAutoCommit(false);
                st.execute("SELECT 1 FROM gas.quarantine_object WHERE state = 'INTENDED' FOR UPDATE");
                settlement = CompletableFuture.runAsync(() -> s.preservation().unresolved().quarantineAttested(unresolved));
                await(fx, () -> waiting(fx) >= 1);
                repair = CompletableFuture.runAsync(() -> crash(s, fx, Point.BEFORE_PROTECT, newer));
                // In the candidate it has to wait for the settlement, which holds the content.
                await(fx, () -> candidate ? waiting(fx) >= 2 : repair.isDone());
                blocker.rollback();
            }
            settlement.get(60, TimeUnit.SECONDS);
            repair.get(60, TimeUnit.SECONDS);
            assertThat(fx.operation(newer).targetPath().equals(location)).as("planned at the same location").isEqualTo(formerRule);
            assertThat(fx.volumeRoot.resolve(fx.operation(newer).targetPath())).exists();
            assertThat(fx.operation(newer).state()).isEqualTo(OperationState.PROMOTING);
            assertThat(fx.operation(newer).targetCreated()).as("the newer repair's claim on its copy").isEqualTo(!formerRule);
            if (!formerRule) {
                assertThat(fx.process(newer).state()).isEqualTo(OperationState.COMPLETED);
                assertThat(Files.readAllBytes(fx.storedPath(f))).as("repaired").isEqualTo(bytes);
            }
        }
    }

    private static long waiting(PreservationFixture fx) {
        return JdbcClient.create(fx.ds).sql("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()")
                .query(Long.class).single();
    }

    private static void await(PreservationFixture fx, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("%d waiting", waiting(fx)).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private static UUID repair(CoreServices s, PreservationFixture fx, ArchivalFile f, byte[] bytes) {
        return s.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length, new ByteArrayInputStream(bytes)).operationId();
    }

    private static void crash(CoreServices s, PreservationFixture fx, Point at, UUID operation) {
        fx.faults.crashAt(at);
        assertThatThrownBy(() -> s.preservation().processor().process(operation, () -> { })).isInstanceOf(SimulatedCrash.class);
    }
}
