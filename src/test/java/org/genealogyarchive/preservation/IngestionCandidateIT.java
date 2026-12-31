package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;

/** Gate C increment C14: {@link IngestionIT} over the services of the integrated candidate. */
@ExtendWith(CandidateServices.class)
class IngestionCandidateIT extends IngestionIT {

    /** And its ownership ends: the upload failed, not storage, which had done all it was asked. */
    @Override
    @Test
    void anUploadThatEndsEarlyIsAbandonedAndNothingIsArchived() throws Exception {
        super.anUploadThatEndsEarlyIsAbandonedAndNothingIsArchived();
        assertThat(JdbcClient.create(fx.ds).sql("SELECT count(*) FROM gas.file_operation WHERE state = 'ABANDONED' AND effect_interval_id IS NULL")
                .query(Long.class).single()).isEqualTo(1);
    }
}
