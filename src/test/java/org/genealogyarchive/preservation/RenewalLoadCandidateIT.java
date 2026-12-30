package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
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

    /** Finding 53-01: eight receivers keep eight of its twelve connections, and other work the rest. */
    @Test
    void renewalsDoNotWaitForTheOrdinaryConnections() throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            RenewalLoadIT.withoutAnyOrdinaryConnection(fx, CandidateServices::connections, 12, 8, 4);
        }
    }

    @Test
    void renewalsGoOnAfterTheDatabaseWasUnavailable() throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            RenewalLoadIT.unavailableForAWhile(fx);
        }
    }

    /** Finding 100-04. Four connections are left, or nothing is received at all; ingests and repairs together, and nothing is recorded. */
    @ParameterizedTest
    @CsvSource({"1, 0", "4, 0", "5, 1", "10, 6"})
    void receivingIsBoundedByThePool(int pool, int capacity) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            var archived = fx.ingest(fx.editor, "lost.tif", new byte[] {1, 2, 3});
            Path stored = fx.storedPath(archived);
            org.genealogyarchive.platform.SafeFiles.clearReadOnly(stored);
            java.nio.file.Files.delete(stored);
            fx.scan(fx.services(), "QUICK"); // so that it can be repaired
            List<UUID> batches = java.util.stream.IntStream.range(0, 3 * capacity + 3).mapToObj(i -> fx.newBatch(fx.editor)).toList();
            CandidateServices.POOL = pool;
            fx.rebuild();
            JdbcClient dba = JdbcClient.create(fx.ds);
            String receiving = "SELECT count(*) FROM gas.file_operation WHERE state = 'RECEIVING'";
            CountDownLatch end = new CountDownLatch(1);
            ExecutorService threads = Executors.newCachedThreadPool();
            java.util.function.Consumer<InputStream> repair = body -> fx.preservation().repair().receive(fx.admin, archived.contentId(), "good.tif", 100_000, body);
            long before = dba.sql("SELECT count(*) FROM gas.file_operation").query(Long.class).single();
            try {
                for (int i = 0; i < capacity; i++) {
                    UUID batch = batches.get(i);
                    boolean last = i == capacity - 1;
                    threads.submit(() -> {
                        if (last) {
                            repair.accept(RenewalLoadIT.body(end, false));
                        } else {
                            receive(fx, batch, RenewalLoadIT.body(end, false));
                        }
                    });
                    RenewalLoadIT.await(dba, receiving, i + 1);
                }
                String why = capacity == 0 ? "too few database connections" : "Too many uploads";
                assertThatThrownBy(() -> receive(fx, batches.get(capacity), new ByteArrayInputStream(new byte[] {1}))).isInstanceOf(RuleViolationException.class)
                        .hasMessageContaining(why);
                assertThatThrownBy(() -> repair.accept(new ByteArrayInputStream(new byte[] {1, 2, 3}))).isInstanceOf(RuleViolationException.class)
                        .hasMessageContaining(why);
                assertThat(dba.sql("SELECT count(*) FROM gas.file_operation").query(Long.class).single()).as("nothing was recorded").isEqualTo(before + capacity);
            } finally {
                end.countDown();
                threads.shutdown();
                assertThat(threads.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
            }
            if (capacity > 0) {
                failedAndStillOwned(fx, batches.get(3 * capacity + 2));
            }
            // Each failed upload gave its place back, more often than there are places.
            for (int i = 0; i < 2 * capacity; i++) {
                UUID batch = batches.get(capacity + 1 + i);
                Throwable failure = org.assertj.core.api.Assertions.catchThrowable(() -> receive(fx, batch, new InputStream() {
                    @Override
                    public int read() throws java.io.IOException {
                        throw new java.io.IOException("synthetic: the client is gone");
                    }
                }));
                assertThat(failure instanceof RuleViolationException).as("refused although a place is free: " + failure).isFalse();
                assertThat(dba.sql("SELECT state FROM gas.file_operation WHERE batch_id = :b").param("b", batch).query(String.class).single())
                        .isEqualTo("ABANDONED");
            }
            if (capacity > 0) {
                receive(fx, batches.get(3 * capacity + 1), new ByteArrayInputStream(new byte[] {1}));
            }
        }
    }

    /** The client is gone, and the host does not let the partial file be removed: the operation keeps its ownership, but no place. */
    private static void failedAndStillOwned(PreservationFixture fx, UUID batch) throws Exception {
        List<AutoCloseable> obstacle = new java.util.ArrayList<>();
        try {
            org.assertj.core.api.Assertions.catchThrowable(() -> receive(fx, batch, new InputStream() {
                private boolean begun;

                @Override
                public int read() {
                    throw new UnsupportedOperationException();
                }

                @Override
                public int read(byte[] b, int off, int len) throws java.io.IOException {
                    if (!begun) {
                        begun = true;
                        return 512;
                    }
                    UUID operation = JdbcClient.create(fx.ds).sql("SELECT operation_id FROM gas.file_operation WHERE batch_id = :b").param("b", batch)
                            .query(UUID.class).single();
                    obstacle.add(DestructionIT.obstruct(fx.staging.resolve(operation + ".part")));
                    throw new java.io.IOException("synthetic: the client is gone");
                }
            }));
        } finally {
            for (AutoCloseable o : obstacle) {
                o.close();
            }
        }
        assertThat(obstacle).hasSize(1);
        assertThat(JdbcClient.create(fx.ds).sql("SELECT effect_interval_id IS NOT NULL FROM gas.file_operation WHERE batch_id = :b").param("b", batch)
                .query(Boolean.class).single()).as("ownership is retained").isTrue();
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
        receive(fx, fx.newBatch(fx.editor), body);
    }

    private static void receive(PreservationFixture fx, UUID batch, InputStream body) {
        fx.preservation().ingestion().receive(fx.editor, new IngestionService.Upload(batch, "item", "u.tif", null, Restriction.NORMAL,
                null, null, null), -1, body);
    }
}
