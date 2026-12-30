package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Gate C increment C14: {@link DestructionIT} over the services of the integrated candidate. */
@ExtendWith(CandidateServices.class)
class DestructionCandidateIT extends DestructionIT {

    /**
     * It differs here (GAS-P4-045): a deletion that ends with an error counts as unsettled, so the operation keeps its ownership, and without
     * established storage exclusion nobody retries it. It is visible, and nothing else happens to the copy.
     */
    @Override
    @Test
    void tx007_aRemovalThatCannotCompleteIsVisibleAndRetriedLater() throws Exception {
        ArchivalFile f = fx.ingest(fx.editor, "locked.jpg", new byte[] {1, 2, 3});
        Path stored = fx.storedPath(f);
        ArchivalFile d = fx.preservation().files().delete(fx.admin, f.fileId(), f.version(), "error");
        UUID id = fx.preservation().files().destroy(fx.admin, f.fileId(), d.version(), "error", null).operationId();
        try (AutoCloseable obstacle = obstruct(stored)) {
            fx.preservation().destruction().process(id);
        }
        assertThat(fx.operation(id).message()).contains("incomplete");
        assertThat(fx.preservation().operations().status(fx.admin, fx.preservation().volumes()).cleanupIncomplete()).isEqualTo(1);
        String token = token(id);
        assertThat(token).isNotNull();
        fx.preservation().recovery().runOnce();
        assertThat(token(id)).isEqualTo(token);
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(stored).exists();
    }

    private String token(UUID id) {
        return JdbcClient.create(fx.ds).sql("SELECT effect_interval_id::text FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query(String.class).optional().orElse(null);
    }
}
