package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.testsupport.ScriptedFaults;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14: {@link RecoveryIT} over the services of the integrated candidate. It differs where a worker ends in the middle of a
 * storage effect: nothing here establishes that its last requests are settled, so its ownership stays and nobody goes on (D4-50B). The
 * ordinary product's resumption is what {@link RecoveryIT} itself tests.
 */
@ExtendWith(CandidateServices.class)
class RecoveryCandidateIT extends RecoveryIT {

    @Override
    @ParameterizedTest
    @EnumSource(value = FaultPoints.Point.class, names = {"BEFORE_TARGET_CREATE", "DURING_COPY", "BEFORE_PROTECT",
            "AFTER_PROTECT", "AFTER_VERIFY_BEFORE_COMMIT", "AFTER_COMMIT_BEFORE_CLEANUP"})
    void f002_aWorkerCrashAtAnyPointRecoversToExactlyOneVerifiedFile(FaultPoints.Point point) throws Exception {
        if (point == FaultPoints.Point.DURING_COPY) {
            crashedInAStorageEffectIsNotTakenOver(true);
        } else {
            super.f002_aWorkerCrashAtAnyPointRecoversToExactlyOneVerifiedFile(point);
        }
    }

    @Override
    @Test
    void tx003_aPartialCopyFromAnInterruptedAttemptIsQuarantinedNotOverwritten() throws Exception {
        crashedInAStorageEffectIsNotTakenOver(false);
    }

    private void crashedInAStorageEffectIsNotTakenOver(boolean restarted) throws Exception {
        UUID id = fx.receive(fx.editor, "page.tif", new byte[2_600_000]).operationId();
        fx.faults.crashAt(FaultPoints.Point.DURING_COPY);
        assertThatThrownBy(() -> fx.process(id)).isInstanceOf(ScriptedFaults.SimulatedCrash.class);
        String token = token(id);
        assertThat(token).isNotNull();
        Path partial = fx.volumeRoot.resolve(fx.operation(id).targetPath());
        long size = Files.size(partial);
        assertThat(size).isPositive().isLessThan(2_600_000);
        if (restarted) {
            fx.rebuild();
        }
        fx.preservation().recovery().runOnce();
        fx.process(id);
        assertThat(token(id)).isEqualTo(token);
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(fx.operation(id).targetCreated()).as("still accounted for").isTrue();
        assertThat(Files.size(partial)).isEqualTo(size);
    }

    private String token(UUID id) {
        return JdbcClient.create(fx.ds).sql("SELECT effect_interval_id::text FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query(String.class).optional().orElse(null);
    }
}
