package org.genealogyarchive.preservation;

import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.OutermostTransactions;
import org.genealogyarchive.data.OutermostTransactions.NestedTransactionRefused;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C1 (D4-46 Assignment 52): the outermost-transaction guard (contract s.5.4), single-row
 * receiver lease renewal (s.5.4.1, s.12.1 "no multi-row renewal"), per-operation stale receiving abandonment (T-7)
 * and the terminal cancellation-request note (s.5.4.1). Each test is built to fail against the pre-C1 code:
 * the multi-row renewal commits every row in one transaction (one xmin), and the unguarded paths join an enclosing
 * transaction instead of refusing.
 *
 * <p>Distinguishing a live receiver from a stopped one is always the database-observed stale predicate (lease or
 * progress within the grace, database clock). These tests do not, and the product does not, claim liveness
 * protection while the database cannot be reached: a renewal that cannot reach the database renews nothing.
 */
class C1OutermostTransactionIT {

    private static final Duration GRACE = Duration.ofMinutes(1);

    @TempDir
    Path temp;
    PreservationFixture fx;
    JdbcClient sql;

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.create(temp);
        sql = JdbcClient.create(fx.ds);
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    private FileOperationRepository operations() {
        return fx.preservation().context().operations();
    }

    /** A RECEIVING upload row, as the receiver inserts it, without a running receiver. */
    private UUID receivingRow() {
        UUID batch = fx.newBatch(fx.editor);
        UUID id = GlobalIds.newId();
        operations().insert(new FileOperationRepository.NewOperation(id, OperationKind.INGEST, OperationState.RECEIVING,
                fx.editor, fx.volumeId, batch, fx.nextKey(), id + ".part", null, null, null, "r.txt", null, null,
                Restriction.NORMAL, null, null), "upload started by test");
        return id;
    }

    /** Moves the row's progress and lease into the past (database clock), as if nothing had renewed them. */
    private void backdate(UUID id, Duration age) {
        sql.sql("""
                UPDATE gas.file_operation
                   SET last_progress_at = clock_timestamp() - make_interval(secs => :s),
                       receiver_alive_at = CASE WHEN receiver_alive_at IS NULL THEN NULL
                                                ELSE clock_timestamp() - make_interval(secs => :s) END
                 WHERE operation_id = :id
                """).param("s", (double) age.toSeconds()).param("id", id).update();
    }

    private Optional<Instant> aliveAt(UUID id) {
        return Optional.ofNullable(operations().find(id).orElseThrow().receiverAliveAt());
    }

    private String xmin(UUID id) {
        return sql.sql("SELECT xmin::text FROM gas.file_operation WHERE operation_id = :id").param("id", id)
                .query(String.class).single();
    }

    private String eventXmin(UUID id, String toState) {
        return sql.sql("SELECT xmin::text FROM gas.file_operation_event WHERE operation_id = :id AND to_state = :to")
                .param("id", id).param("to", toState).query(String.class).single();
    }

    private int eventCount(UUID id) {
        return operations().events(id).size();
    }

    private long cancelJobs() {
        return sql.sql("SELECT count(*) FROM gas.background_job WHERE kind = :k").param("k", PreservationContext.JOB_CANCEL)
                .query(Long.class).single();
    }

    /** Runs {@code body} inside an ordinary product transaction that then commits. */
    private void inCommittedTransaction(Runnable body) {
        Transactions.template(fx.ds).executeWithoutResult(s -> body.run());
    }

    /**
     * Runs {@code guarded} inside a transaction PostgreSQL has already aborted: any SQL the guarded operation issued
     * would fail with "current transaction is aborted" (25P02). Only the refusal proves no SQL was attempted.
     */
    private void assertRefusedBeforeSqlInAbortedTransaction(Runnable guarded) {
        Transactions.template(fx.ds).executeWithoutResult(s -> {
            assertThatThrownBy(() -> JdbcClient.create(fx.ds).sql("SELECT 1 / 0").query(Integer.class).single())
                    .isInstanceOf(DataAccessException.class);
            assertThatThrownBy(guarded::run).isExactlyInstanceOf(NestedTransactionRefused.class);
            s.setRollbackOnly();
        });
    }

    /** A data source over the fixture's that counts every connection taken from it. */
    private static DataSource counting(DataSource target, AtomicInteger connections) {
        return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(), new Class<?>[]{DataSource.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getConnection")) {
                        connections.incrementAndGet();
                    }
                    try {
                        return method.invoke(target, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    /** Holds {@code FOR UPDATE} on an operation row in an open transaction until closed. */
    private Connection lockRow(UUID id) throws SQLException {
        Connection c = fx.ds.getConnection();
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR UPDATE")) {
            ps.setObject(1, id);
            ps.executeQuery().close();
        }
        return c;
    }

    private static void release(Connection c) throws SQLException {
        c.rollback();
        c.close();
    }

    private static String sqlState(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException e && e.getSQLState() != null) {
                return e.getSQLState();
            }
        }
        return null;
    }

    private UUID waitingOperation() {
        UUID id = fx.receive(fx.editor, "w.tif", "waiting".getBytes(StandardCharsets.UTF_8)).operationId();
        fx.servicesWithRoot(temp.resolve("away")).preservation().processor().process(id, () -> { });
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        return id;
    }

    // ---- A: the guard ------------------------------------------------------------------------------

    @Test
    void c1A_theGuardRefusesInsideATransactionAndPassesOutsideOne() {
        OutermostTransactions.requireOutermost("outside");
        inCommittedTransaction(() -> assertThatThrownBy(() -> OutermostTransactions.requireOutermost("inside"))
                .isExactlyInstanceOf(NestedTransactionRefused.class).hasMessageContaining("inside")
                .hasMessageContaining("nothing was done"));
    }

    @Test
    void c1A_synchronizationActiveWithoutATransactionIsRefusedBeforeAnyConnection() {
        UUID live = receivingRow();
        UUID stale = receivingRow();
        backdate(stale, Duration.ofMinutes(2));
        AtomicInteger connections = new AtomicInteger();
        FileOperationRepository counted = new FileOperationRepository(counting(fx.ds, connections));
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThatThrownBy(() -> counted.renewReceiver(live, Duration.ofSeconds(1)))
                    .isExactlyInstanceOf(NestedTransactionRefused.class);
            assertThatThrownBy(() -> counted.abandonStaleReceiving(GRACE))
                    .isExactlyInstanceOf(NestedTransactionRefused.class);
            assertThatThrownBy(() -> counted.terminalNote(live, "x"))
                    .isExactlyInstanceOf(NestedTransactionRefused.class);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(connections.get()).as("no SQL: no connection was even taken").isZero();
        assertThat(aliveAt(live)).isEmpty();
        assertThat(fx.operation(stale).state()).isEqualTo(OperationState.RECEIVING);
        assertThat(eventCount(live)).isEqualTo(1);
    }

    @Test
    void c1A_aBoundTransactionalResourceAloneIsRefused() {
        TransactionSynchronizationManager.bindResource("c1-test", Boolean.TRUE);
        try {
            assertThatThrownBy(() -> OutermostTransactions.requireOutermost("bound"))
                    .isExactlyInstanceOf(NestedTransactionRefused.class);
        } finally {
            TransactionSynchronizationManager.unbindResource("c1-test");
        }
    }

    // ---- B: receiver lease renewal -----------------------------------------------------------------

    @Test
    void c1B_aNestedRenewalIsRefusedBeforeSqlAndNeverJoinsTheEnclosingTransaction() {
        UUID id = receivingRow();
        assertRefusedBeforeSqlInAbortedTransaction(() -> operations().renewReceiver(id, Duration.ofSeconds(1)));
        inCommittedTransaction(() -> assertThatThrownBy(() -> operations().renewReceiver(id, Duration.ofSeconds(1)))
                .isExactlyInstanceOf(NestedTransactionRefused.class));
        assertThat(aliveAt(id)).as("the enclosing transaction committed, and carried no renewal").isEmpty();
    }

    @Test
    void c1B_anOutermostRenewalCommitsTheLeaseOfThatOneReceivingRowWithTheDatabaseClock() {
        UUID id = receivingRow();
        UUID other = receivingRow();
        Instant before = sql.sql("SELECT clock_timestamp()").query(Instant.class).single();
        assertThat(operations().renewReceiver(id, Duration.ofSeconds(1))).isTrue();
        assertThat(aliveAt(id)).get().satisfies(t -> assertThat(t).isAfterOrEqualTo(before));
        assertThat(aliveAt(other)).as("single row").isEmpty();
        FileOperation op = fx.operation(id);
        assertThat(op.receivedBytes()).as("progress meaning unchanged").isZero();
        assertThat(eventCount(id)).as("a renewal records no event").isEqualTo(1);
    }

    @Test
    void c1B_eachLeaseInAPassIsRenewedInItsOwnCommittedTransaction() {
        UUID a = receivingRow();
        UUID b = receivingRow();
        UUID c = receivingRow();
        assertThat(fx.preservation().ingestion().renewReceiverLeases(List.of(a, b, c))).isEqualTo(3);
        assertThat(List.of(aliveAt(a), aliveAt(b), aliveAt(c))).allSatisfy(t -> assertThat(t).isPresent());
        assertThat(List.of(xmin(a), xmin(b), xmin(c))).as("three transactions, not one multi-row update")
                .doesNotHaveDuplicates();
    }

    @Test
    void c1B_onlyRowsStillReceivingAreRenewed() {
        UUID staged = fx.receive(fx.editor, "s.txt", "staged".getBytes(StandardCharsets.UTF_8)).operationId();
        assertThat(fx.operation(staged).state()).isEqualTo(OperationState.STAGED);
        UUID abandoned = receivingRow();
        backdate(abandoned, Duration.ofMinutes(2));
        assertThat(operations().abandonStaleReceiving(GRACE)).containsExactly(abandoned);
        Optional<Instant> stagedLease = aliveAt(staged);
        String stagedXmin = xmin(staged);

        assertThat(operations().renewReceiver(staged, Duration.ofSeconds(1))).isFalse();
        assertThat(operations().renewReceiver(abandoned, Duration.ofSeconds(1))).isFalse();
        assertThat(fx.preservation().ingestion().renewReceiverLeases(List.of(staged, abandoned))).isZero();
        assertThat(aliveAt(staged)).isEqualTo(stagedLease);
        assertThat(xmin(staged)).as("not even rewritten").isEqualTo(stagedXmin);
        assertThat(aliveAt(abandoned)).isEmpty();
        assertThat(fx.operation(abandoned).state()).isEqualTo(OperationState.ABANDONED);
    }

    @Test
    void c1B_aBusyRowTimesOutAfterTheBoundedWaitAndRenewsNothing() throws Exception {
        UUID busy = receivingRow();
        Connection holder = lockRow(busy);
        try {
            long start = System.nanoTime();
            assertThatThrownBy(() -> operations().renewReceiver(busy, Duration.ofMillis(300)))
                    .isInstanceOf(DataAccessException.class)
                    .satisfies(e -> assertThat(sqlState(e)).as("lock_timeout").isEqualTo("55P03"));
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertThat(millis).isBetween(250L, 5000L);
        } finally {
            release(holder);
        }
        assertThat(aliveAt(busy)).isEmpty();
        assertThat(operations().renewReceiver(busy, Duration.ofMillis(300))).as("renewed on a later pass").isTrue();
        assertThat(sql.sql("SHOW lock_timeout").query(String.class).single())
                .as("the wait bound is transaction-local").isEqualTo("0");
    }

    @Test
    void c1B_aBusyRowNeitherPreventsNorUndoesTheRenewalOfOtherUploads() throws Exception {
        // PT1M: the minimum configurable receiving timeout; renewal interval 5 s, so the wait bound is 1.25 s.
        fx.withSettings(new FileSettings(Optional.of(fx.staging), Optional.of(fx.cache), 1L << 30, GRACE));
        IngestionService ingestion = fx.preservation().ingestion();
        assertThat(ingestion.leaseIntervalMillis()).isEqualTo(5000);
        assertThat(ingestion.renewalLockWaitMillis()).isEqualTo(1250);
        UUID before = receivingRow();
        UUID busy = receivingRow();
        UUID after = receivingRow();
        Connection holder = lockRow(busy);
        try {
            long start = System.nanoTime();
            CompletableFuture<Integer> pass = CompletableFuture.supplyAsync(
                    () -> ingestion.renewReceiverLeases(List.of(before, busy, after)));
            // The first renewal is committed and visible while the pass still waits on the busy row.
            while (aliveAt(before).isEmpty()) {
                assertThat(pass).as("pass finished before the first renewal was visible").isNotDone();
                Thread.sleep(10);
            }
            assertThat(pass).as("still waiting on the busy row").isNotDone();
            assertThat(pass.get(10, TimeUnit.SECONDS)).isEqualTo(2);
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertThat(millis).as("bounded by the transaction-local wait").isBetween(1000L, 5000L);
        } finally {
            release(holder);
        }
        assertThat(aliveAt(before)).as("not rolled back by the failed renewal").isPresent();
        assertThat(aliveAt(after)).as("not prevented by the busy row").isPresent();
        assertThat(aliveAt(busy)).isEmpty();
        assertThat(fx.operation(busy).state()).as("a failed renewal is not taken as receiver death")
                .isEqualTo(OperationState.RECEIVING);
    }

    // ---- C: stale receiving abandonment ------------------------------------------------------------

    @Test
    void c1C_nestedAbandonmentIsRefusedBeforeTheCandidateQueryAndNeverJoins() {
        UUID stale = receivingRow();
        backdate(stale, Duration.ofMinutes(2));
        assertRefusedBeforeSqlInAbortedTransaction(() -> operations().abandonStaleReceiving(GRACE));
        assertRefusedBeforeSqlInAbortedTransaction(() -> fx.preservation().recovery().runOnce());
        inCommittedTransaction(() -> assertThatThrownBy(() -> operations().abandonStaleReceiving(GRACE))
                .isExactlyInstanceOf(NestedTransactionRefused.class));
        assertThat(fx.operation(stale).state()).isEqualTo(OperationState.RECEIVING);
        assertThat(eventCount(stale)).isEqualTo(1);
    }

    @Test
    void c1C_eachStaleUploadIsAbandonedInItsOwnTransactionTogetherWithItsEvent() {
        UUID first = receivingRow();
        UUID second = receivingRow();
        backdate(first, Duration.ofMinutes(2));
        backdate(second, Duration.ofMinutes(2));
        assertThat(operations().abandonStaleReceiving(GRACE)).containsExactlyInAnyOrder(first, second);
        for (UUID id : List.of(first, second)) {
            FileOperation op = fx.operation(id);
            assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
            assertThat(op.completedAt()).isNotNull();
            assertThat(op.message()).isEqualTo(
                    "The process receiving this upload stopped; the upload was abandoned. The source file was not touched.");
            List<OperationEvent> events = operations().events(id);
            assertThat(events).hasSize(2);
            assertThat(events.get(1).fromState()).isEqualTo("RECEIVING");
            assertThat(events.get(1).toState()).isEqualTo("ABANDONED");
            assertThat(events.get(1).detail()).isEqualTo("receiver lease and progress not renewed within " + GRACE);
            assertThat(eventXmin(id, "ABANDONED")).as("CAS and event in one transaction").isEqualTo(xmin(id));
        }
        assertThat(xmin(first)).as("one transaction per operation").isNotEqualTo(xmin(second));
        assertThat(operations().abandonStaleReceiving(GRACE)).as("the CAS applies once").isEmpty();
    }

    @Test
    void c1C_aCurrentLeaseOrCurrentProgressKeepsAnUploadAndOnlyExpiredEligibilityAbandonsIt() {
        UUID renewing = receivingRow();
        UUID progressing = receivingRow();
        UUID stopped = receivingRow();
        for (UUID id : List.of(renewing, progressing, stopped)) {
            backdate(id, Duration.ofMinutes(2));
        }
        // Old progress, but a current lease renewal / current byte progress (database clock).
        assertThat(operations().renewReceiver(renewing, Duration.ofSeconds(1))).isTrue();
        assertThat(operations().heartbeat(progressing, 10)).isTrue();

        assertThat(operations().abandonStaleReceiving(GRACE)).containsExactly(stopped);
        assertThat(fx.operation(renewing).state()).isEqualTo(OperationState.RECEIVING);
        assertThat(fx.operation(progressing).state()).isEqualTo(OperationState.RECEIVING);

        // Once the renewal and the progress themselves are older than the grace, eligibility has expired.
        backdate(renewing, Duration.ofMinutes(2));
        backdate(progressing, Duration.ofMinutes(2));
        assertThat(operations().abandonStaleReceiving(GRACE)).containsExactlyInAnyOrder(renewing, progressing);
        // The late receiver learns it lost the upload: its next progress or renewal does nothing.
        assertThat(operations().heartbeat(renewing, 20)).isFalse();
        assertThat(operations().renewReceiver(progressing, Duration.ofSeconds(1))).isFalse();
        assertThat(fx.operation(renewing).state()).isEqualTo(OperationState.ABANDONED);
    }

    // ---- D: request-only cancellation --------------------------------------------------------------

    @Test
    void c1D_aNestedCancellationRequestIsRefusedWithoutAnEventOrAQueuedJob() {
        UUID id = waitingOperation();
        int events = eventCount(id);
        long jobs = cancelJobs();
        assertRefusedBeforeSqlInAbortedTransaction(() -> fx.preservation().operations().cancel(fx.admin, id));
        assertRefusedBeforeSqlInAbortedTransaction(() -> operations().terminalNote(id, "x"));
        inCommittedTransaction(() -> assertThatThrownBy(() -> fx.preservation().operations().cancel(fx.admin, id))
                .isExactlyInstanceOf(NestedTransactionRefused.class));
        assertThat(eventCount(id)).isEqualTo(events);
        assertThat(cancelJobs()).isEqualTo(jobs);
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
    }

    @Test
    void c1D_anOrdinaryCancellationRequestIsUnchanged() {
        UUID id = waitingOperation();
        int events = eventCount(id);
        long jobs = cancelJobs();
        FileOperation shown = fx.preservation().operations().cancel(fx.admin, id);

        assertThat(shown.state()).as("a request only").isEqualTo(OperationState.WAITING_FOR_VOLUME);
        List<OperationEvent> after = operations().events(id);
        assertThat(after).hasSize(events + 1);
        OperationEvent note = after.get(after.size() - 1);
        assertThat(note.fromState()).isEqualTo("WAITING_FOR_VOLUME");
        assertThat(note.toState()).isEqualTo("WAITING_FOR_VOLUME");
        assertThat(note.detail()).isEqualTo("cancellation requested by " + fx.admin.label());
        assertThat(cancelJobs()).isEqualTo(jobs + 1);
        assertThat(sql.sql("SELECT payload::text FROM gas.background_job WHERE kind = :k")
                .param("k", PreservationContext.JOB_CANCEL).query(String.class).single())
                .contains(id.toString()).contains(fx.admin.label());
        assertThat(fx.preservation().operations().performCancel(id, fx.admin.label())).isTrue();
        assertThat(fx.operation(id).state()).isEqualTo(OperationState.CANCELLED);
    }

    @Test
    void c1D_authorizationAndEligibilityRefusalsAreUnchanged() {
        UUID id = waitingOperation();
        assertThatThrownBy(() -> fx.preservation().operations().cancel(fx.editor, id))
                .isInstanceOf(org.genealogyarchive.access.AccessDeniedException.class);
        UUID staged = fx.receive(fx.editor, "s.txt", "staged".getBytes(StandardCharsets.UTF_8)).operationId();
        assertThatThrownBy(() -> fx.preservation().operations().cancel(fx.admin, staged))
                .isInstanceOf(org.genealogyarchive.service.RuleViolationException.class)
                .hasMessage("Only a blocked or waiting operation can be cancelled.");
        assertThat(cancelJobs()).isZero();
    }
}
