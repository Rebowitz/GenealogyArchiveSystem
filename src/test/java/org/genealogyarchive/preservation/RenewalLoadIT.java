package org.genealogyarchive.preservation;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Finding 53-01 (Gate C increment C14): the gaps between renewals of each receiving upload, measured at the database, with the real renewer at
 * its real 5 s interval and the shortest configurable receiving timeout (PT1M). Each measured value is printed as a line
 * "RENEWAL ...". Development measurements on whatever machine runs this; they are no throughput or capacity statement.
 */
class RenewalLoadIT {

    static final Duration GRACE = Duration.ofMinutes(1);
    static final Duration MEASURED = Duration.ofSeconds(45);
    /** The product's default (database.maxPoolSize). */
    private static final int POOL = 10;

    @TempDir
    Path temp;

    /**
     * @param slow     receivers whose client sends 512 bytes every 200 ms
     * @param stalled  receivers whose client stops sending after the first bytes
     * @param locked   how many of the stalled receivers' rows another transaction holds for {@code lockedFor}
     * @param readers  threads with ordinary queries over the same connection pool, without a pause
     * @param holders  threads that each keep one of its connections for a second at a time
     * @param pause    of a holder between two connections
     */
    record Load(String name, int slow, int stalled, int locked, Duration lockedFor, int readers, int holders, Duration pause) {
    }

    static Stream<Load> loads() {
        return Stream.of(
                new Load("ordinary", 2, 4, 0, Duration.ZERO, 4, 0, Duration.ZERO),
                new Load("contended rows", 2, 6, 4, Duration.ofSeconds(30), 4, 0, Duration.ZERO),
                // A receiving upload keeps no connection in the ordinary product.
                new Load("three times as many receivers as connections", 8, 22, 0, Duration.ZERO, 4, 0, Duration.ZERO),
                // Half as much work again as there are connections: renewals often have to wait for one.
                new Load("queueing for connections", 2, 6, 0, Duration.ZERO, 0, POOL * 3 / 2, Duration.ofMillis(500)),
                // Work that takes every connection back at once.
                new Load("saturated pool", 2, 6, 0, Duration.ZERO, 0, 2 * POOL, Duration.ZERO));
    }

    /** As many as the candidate admits: a receiving upload keeps a connection there, and it leaves four of its twelve free. */
    static Stream<Load> candidateLoads() {
        return Stream.of(new Load("contended rows", 2, 6, 4, Duration.ofSeconds(30), 4, 0, Duration.ZERO));
    }

    @ParameterizedTest
    @MethodSource("loads")
    void measured(Load load) throws Exception {
        try (PreservationFixture fx = PreservationFixture.withPoolSize(temp, POOL)) {
            assertThat(measure(fx, load, POOL, MEASURED)).as("the largest gap of an upload whose own row is free").isLessThan(GRACE.toSeconds());
            // What recovery would select by its own rule, on the same database clock.
            assertThat(fx.preservation().context().operations().abandonStaleReceiving(GRACE)).isEmpty();
        }
    }

    /**
     * The finding itself, and its correction (D4-46 Assignment 101): for longer than the grace period the ordinary pool has no connection left at all,
     * while some rows are held too. The real renewer still renews every upload in time. A renewal over the ordinary pool, as it was before,
     * does not: that upload is abandoned by the unchanged rule, and only that one.
     */
    @Test
    void renewalsDoNotWaitForTheOrdinaryConnections() throws Exception {
        try (PreservationFixture fx = PreservationFixture.withPoolSize(temp, POOL)) {
            withoutAnyOrdinaryConnection(fx, fx::serviceDataSource, POOL, 8, POOL);
        }
    }

    /** @param free how many connections the receivers leave in the pool */
    static void withoutAnyOrdinaryConnection(PreservationFixture fx, Supplier<? extends DataSource> services, int pool, int receivers, int free) throws Exception {
        // Outside the pool that has no connection left.
        var outside = new org.springframework.jdbc.datasource.DriverManagerDataSource(fx.ds.getJdbcUrl(), fx.ds.getUsername(), fx.ds.getPassword());
        outside.setSchema("gas");
        JdbcClient dba = JdbcClient.create(outside);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean on = new AtomicBoolean(true);
        UUID control = UUID.randomUUID();
        ExecutorService threads = Executors.newCachedThreadPool();
        List<UUID> abandoned = new ArrayList<>();
        try {
            double gap = measure(fx, new Load("no ordinary connection", 0, receivers, 4, Duration.ofSeconds(30), 0, 0, Duration.ZERO), pool, GRACE.plusSeconds(12), () -> {
                // Copied from an upload that is being received; no process of the product knows it.
                dba.sql("""
                        INSERT INTO gas.file_operation SELECT (jsonb_populate_record(o, jsonb_build_object('operation_id', CAST(:id AS text), 'batch_id', NULL, 'item_key', NULL, 'staging_name', CAST(:id AS text) || '.part', 'receiver_alive_at', clock_timestamp(),
                            'effect_owner_instance', NULL, 'effect_owner_host', NULL, 'effect_owner_pid', NULL, 'effect_owner_started_at', NULL,
                            'effect_owner_process_id', NULL, 'effect_interval_id', NULL))).*
                          FROM gas.file_operation o WHERE state = 'RECEIVING' LIMIT 1""").param("id", control.toString()).update();
                DataSource ordinary = services.get();
                FileOperationRepository former = new FileOperationRepository(ordinary);
                CountDownLatch taken = new CountDownLatch(free);
                for (int i = 0; i < free; i++) {
                    threads.submit(() -> {
                        while (release.getCount() > 0) {
                            try (Connection c = ordinary.getConnection()) {
                                taken.countDown();
                                release.await();
                            } catch (java.sql.SQLException e) {
                                // Opening a connection took too long; again.
                            }
                        }
                        return null;
                    });
                }
                assertThat(taken.await(90, TimeUnit.SECONDS)).isTrue();
                threads.submit(() -> {
                    while (on.get()) {
                        try {
                            former.renewReceiver(control, Duration.ofSeconds(1));
                        } catch (RuntimeException e) {
                            // No connection in time; the next pass.
                        }
                        Thread.sleep(5000);
                    }
                    return null;
                });
            }, () -> {
                double without = dba.sql("SELECT extract(epoch FROM clock_timestamp() - receiver_alive_at)::float8 FROM gas.file_operation WHERE operation_id = :id")
                        .param("id", control).query(Double.class).single();
                System.out.printf(java.util.Locale.ROOT, "RENEWAL control over the ordinary pool of %d: not renewed for %.2fs%n", pool, without);
                on.set(false);
                abandoned.addAll(new FileOperationRepository(outside).abandonStaleReceiving(GRACE));
                release.countDown();
            });
            // Passes over four held rows take 5 s more; the rest is this machine's scheduling.
            assertThat(gap).isLessThan(GRACE.toSeconds() / 2.0);
            assertThat(abandoned).as("the former behaviour, and the rule that is preserved").containsExactly(control);
        } finally {
            on.set(false);
            release.countDown();
            threads.shutdown();
            assertThat(threads.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        }
    }

    /** While the database accepts no connection nothing is renewed, and once it does renewals go on by themselves. */
    @Test
    void renewalsGoOnAfterTheDatabaseWasUnavailable() throws Exception {
        try (PreservationFixture fx = PreservationFixture.withPoolSize(temp, POOL)) {
            unavailableForAWhile(fx);
        }
    }

    static void unavailableForAWhile(PreservationFixture fx) throws Exception {
        JdbcClient dba = JdbcClient.create(fx.ds);
        CountDownLatch end = new CountDownLatch(1);
        UUID batch = fx.newBatch(fx.editor);
        CompletableFuture<?> upload = CompletableFuture.supplyAsync(() -> fx.preservation().ingestion().receive(fx.editor,
                new IngestionService.Upload(batch, "item", "u.tif", null, Restriction.NORMAL, null, null, null), -1, body(end, false)));
        try {
            await(dba, "SELECT count(*) FROM gas.file_operation WHERE state = 'RECEIVING'", 1);
            List<UUID> receiving = dba.sql("SELECT operation_id FROM gas.file_operation").query(UUID.class).list();
            IngestionService renewer = fx.preservation().ingestion();
            assertThat(renewer.renewReceiverLeases(receiving)).isEqualTo(1);
            String database = fx.db.name();
            try (Connection server = java.sql.DriverManager.getConnection(System.getenv("GAS_TEST_DB_URL"), System.getenv("GAS_TEST_DB_USER"),
                    System.getenv("GAS_TEST_DB_PASSWORD")); Statement st = server.createStatement()) {
                st.execute("ALTER DATABASE " + database + " ALLOW_CONNECTIONS false");
                try {
                    st.execute("SELECT pg_terminate_backend(pid, 10000) FROM pg_stat_activity WHERE datname = '" + database + "' AND application_name LIKE '%-renewal'");
                    assertThat(renewer.renewReceiverLeases(receiving)).as("no renewal is claimed").isZero();
                } finally {
                    st.execute("ALTER DATABASE " + database + " ALLOW_CONNECTIONS true");
                }
            }
            assertThat(renewer.renewReceiverLeases(receiving)).isEqualTo(1);
            assertThat(dba.sql("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND application_name LIKE '%-renewal'")
                    .query(Long.class).single()).as("never more than one connection").isEqualTo(1);
        } finally {
            end.countDown();
            upload.handle((r, e) -> null).get(60, TimeUnit.SECONDS);
        }
    }

    interface Step {
        void run() throws Exception;
    }

    /** @return the largest gap, in seconds, between the renewals of an upload whose own row is free */
    static double measure(PreservationFixture fx, Load load, int pool, Duration measured) throws Exception {
        return measure(fx, load, pool, measured, () -> { }, () -> { });
    }

    /** @param receiving runs once all uploads are being received, before the measurement; {@code ending} after it, while they still are */
    private static double measure(PreservationFixture fx, Load load, int pool, Duration measured, Step receiving, Step ending) throws Exception {
        FileSettings s = fx.settings();
        fx.withSettings(new FileSettings(s.stagingDirectory(), s.cacheDirectory(), s.maxUploadBytes(), GRACE));
        assertThat(fx.preservation().ingestion().leaseIntervalMillis()).isEqualTo(5000);
        JdbcClient dba = JdbcClient.create(new org.springframework.jdbc.datasource.DriverManagerDataSource(fx.ds.getJdbcUrl(), fx.ds.getUsername(), fx.ds.getPassword()));
        dba.sql("""
                CREATE SCHEMA load;
                CREATE TABLE load.renewal (operation_id uuid, at timestamptz, bytes boolean);
                CREATE FUNCTION load.note() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog AS $$
                BEGIN
                    IF NEW.receiver_alive_at IS DISTINCT FROM OLD.receiver_alive_at OR NEW.received_bytes IS DISTINCT FROM OLD.received_bytes THEN
                        INSERT INTO load.renewal VALUES (NEW.operation_id, clock_timestamp(), NEW.received_bytes IS DISTINCT FROM OLD.received_bytes);
                    END IF;
                    RETURN NULL;
                END $$;
                CREATE TRIGGER load_note AFTER UPDATE ON gas.file_operation FOR EACH ROW EXECUTE FUNCTION load.note();
                """).update();
        CountDownLatch end = new CountDownLatch(1);
        AtomicBoolean reading = new AtomicBoolean(true);
        int receivers = load.slow + load.stalled;
        ExecutorService threads = Executors.newCachedThreadPool();
        try {
            List<UUID> batches = new ArrayList<>();
            for (int i = 0; i < receivers; i++) {
                batches.add(fx.newBatch(fx.editor));
            }
            List<CompletableFuture<FileOperation>> uploads = new ArrayList<>();
            for (int i = 0; i < receivers; i++) {
                int n = i;
                // One after the other: what is measured is receiving, not the rush for connections at its beginning.
                uploads.add(CompletableFuture.supplyAsync(() -> fx.preservation().ingestion().receive(fx.editor,
                        new IngestionService.Upload(batches.get(n), "item", "u" + n + ".tif", null, Restriction.NORMAL, null, null, null), -1,
                        body(end, n < load.slow)), threads));
                await(dba, "SELECT count(*) FROM gas.file_operation WHERE state = 'RECEIVING'", n + 1);
            }
            for (int i = 0; i < load.readers; i++) {
                threads.submit(() -> {
                    while (reading.get()) {
                        try {
                            fx.preservation().ingestion().readiness(fx.editor);
                        } catch (RuntimeException e) {
                            // No connection in time; the next one.
                        }
                    }
                });
            }
            for (int i = 0; i < load.holders; i++) {
                threads.submit(() -> {
                    while (reading.get()) {
                        try (Connection c = fx.serviceDataSource().getConnection(); Statement st = c.createStatement()) {
                            st.execute("SELECT pg_sleep(1)");
                        } catch (java.sql.SQLException e) {
                            // No connection in time; the next one.
                        }
                        java.util.concurrent.locks.LockSupport.parkNanos(load.pause.toNanos());
                    }
                });
            }
            receiving.run();
            Instant from = dba.sql("SELECT clock_timestamp()").query(java.time.OffsetDateTime.class).single().toInstant();
            List<UUID> stalled = dba.sql("SELECT operation_id FROM gas.file_operation WHERE state = 'RECEIVING' AND batch_id IN (:b)")
                    .param("b", batches.subList(load.slow, receivers)).query(UUID.class).list();
            List<UUID> locked = List.copyOf(stalled.subList(0, load.locked));
            if (load.locked > 0) {
                try (Connection c = fx.db.connect(); Statement st = c.createStatement()) {
                    c.setAutoCommit(false);
                    st.execute("SELECT 1 FROM gas.file_operation WHERE operation_id IN ('" + locked.stream().map(UUID::toString)
                            .collect(Collectors.joining("','")) + "') FOR UPDATE");
                    Thread.sleep(load.lockedFor.toMillis());
                    c.rollback();
                }
            }
            Thread.sleep(measured.minus(load.lockedFor).toMillis());
            Map<UUID, Double> gaps = gaps(dba, stalled, from);
            ending.run();
            double free = gaps.entrySet().stream().filter(e -> !locked.contains(e.getKey())).mapToDouble(Map.Entry::getValue).max().orElseThrow();
            double busy = locked.stream().mapToDouble(gaps::get).max().orElse(0);
            long passes = dba.sql("SELECT coalesce(max(n), 0) FROM (SELECT count(*) n FROM load.renewal WHERE operation_id IN (:s) AND NOT bytes AND at > :f GROUP BY operation_id) x")
                    .param("s", stalled).param("f", from.atOffset(java.time.ZoneOffset.UTC)).query(Long.class).single();
            System.out.printf(java.util.Locale.ROOT, "RENEWAL load='%s' receivers=%d slow=%d stalled=%d locked=%d lockedFor=%ds readers=%d holders=%d pool=%d measured=%ds "
                            + "maxGapUnlocked=%.2fs maxGapLocked=%.2fs renewalsPerUpload<=%d grace=%ds%n", load.name, receivers, load.slow, load.stalled,
                    load.locked, load.lockedFor.toSeconds(), load.readers, load.holders, pool, measured.toSeconds(), free, busy, passes,
                    GRACE.toSeconds());
            assertThat(busy).as("the largest gap of an upload whose row was held").isLessThan(GRACE.toSeconds());
            if (load.locked > 0) {
                // The finding's arithmetic: the 5 s delay begins after the pass, and each held row adds its 1.25 s to the pass.
                assertThat(free).isGreaterThan(5 + 1.25 * load.locked - 0.5);
                assertThat(busy).isGreaterThan(load.lockedFor.toSeconds() - 6);
            }
            return free;
        } finally {
            reading.set(false);
            end.countDown();
            threads.shutdown();
            assertThat(threads.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        }
    }

    /** From the beginning of the measurement over all renewals to its end. */
    private static Map<UUID, Double> gaps(JdbcClient dba, List<UUID> operations, Instant from) {
        return dba.sql("""
                WITH t AS (SELECT operation_id, at FROM load.renewal WHERE NOT bytes AND at > :f
                           UNION ALL SELECT operation_id, :f FROM gas.file_operation
                           UNION ALL SELECT operation_id, clock_timestamp() FROM gas.file_operation)
                SELECT operation_id, max(gap)::float8 FROM (SELECT operation_id, extract(epoch FROM at - lag(at) OVER (PARTITION BY operation_id ORDER BY at)) AS gap
                  FROM t) g WHERE operation_id IN (:s) GROUP BY operation_id""").param("f", from.atOffset(java.time.ZoneOffset.UTC)).param("s", operations)
                .query((rs, n) -> Map.entry(rs.getObject(1, UUID.class), rs.getDouble(2))).stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    static void await(JdbcClient dba, String count, long expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (dba.sql(count).query(Long.class).single() < expected) {
            assertThat(System.nanoTime()).as(count).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    /** Sends a little; then, a slow client goes on, and a stalled one sends nothing more until the end. */
    static InputStream body(CountDownLatch end, boolean slow) {
        return new InputStream() {
            private boolean begun;

            @Override
            public int read() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int read(byte[] b, int off, int len) {
                try {
                    if (begun && end.await(slow ? 200 : Long.MAX_VALUE, TimeUnit.MILLISECONDS)) {
                        return -1;
                    }
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                begun = true;
                return Math.min(512, len);
            }
        };
    }
}
