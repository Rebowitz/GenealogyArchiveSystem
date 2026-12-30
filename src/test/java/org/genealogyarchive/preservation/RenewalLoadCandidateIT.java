package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@link RenewalLoadIT} over the integrated candidate. */
@ExtendWith(CandidateServices.class)
class RenewalLoadCandidateIT {

    @TempDir
    Path temp;

    @ParameterizedTest
    @MethodSource("org.genealogyarchive.preservation.RenewalLoadIT#candidateLoads")
    void measured(RenewalLoadIT.Load load) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            assertThat(RenewalLoadIT.measure(fx, load, 12 /* CandidateServices */, RenewalLoadIT.MEASURED)).isLessThan(RenewalLoadIT.GRACE.toSeconds());
            assertThat(fx.preservation().context().operations().abandonStaleReceiving(RenewalLoadIT.GRACE)).isEmpty();
        }
    }

    /** Uploads never take the last connections: one too many is refused at once, and everything else goes on. */
    @Test
    void uploadsLeaveConnectionsForEverythingElse() throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            JdbcClient dba = JdbcClient.create(fx.ds);
            String receiving = "SELECT count(*) FROM gas.file_operation WHERE state = 'RECEIVING'";
            CountDownLatch end = new CountDownLatch(1);
            ExecutorService threads = Executors.newCachedThreadPool();
            try {
                for (int i = 0; i < 8; i++) {
                    threads.submit(() -> receive(fx, RenewalLoadIT.body(end, false)));
                    RenewalLoadIT.await(dba, receiving, i + 1);
                }
                assertThatThrownBy(() -> receive(fx, RenewalLoadIT.body(end, false))).isInstanceOf(RuleViolationException.class)
                        .hasMessageContaining("Too many uploads");
                assertThat(dba.sql("SELECT count(*) FROM gas.file_operation").query(Long.class).single()).as("nothing was recorded").isEqualTo(8);
                fx.preservation().ingestion().readiness(fx.editor);
                assertThat(fx.preservation().ingestion().renewReceiverLeases(dba.sql("SELECT operation_id FROM gas.file_operation").query(UUID.class)
                        .list())).isEqualTo(8);
            } finally {
                end.countDown();
                threads.shutdown();
                assertThat(threads.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
            }
            assertThat(dba.sql(receiving).query(Long.class).single()).isZero();
            receive(fx, new ByteArrayInputStream(new byte[] {1}));
        }
    }

    private static void receive(PreservationFixture fx, InputStream body) {
        fx.preservation().ingestion().receive(fx.editor, new IngestionService.Upload(fx.newBatch(fx.editor), "item", "u.tif", null, Restriction.NORMAL,
                null, null, null), -1, body);
    }
}
