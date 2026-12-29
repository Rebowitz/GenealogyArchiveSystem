package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.ContentState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileLifecycle;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.service.RuleViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Finding 90-01, D4-46 Assignment 91: one piece of work holds the advisory locks of all operations taking part on one pooled
 * connection, and needs one more at a time for its transactions, reads and releases, however many operations there are. The
 * isolated services run on a pool of their own, whose use is measured at every checkout.
 */
class C12ConnectionBoundIT extends C12Harness {

    /** One for the advisory locks, one for whatever is done under them. */
    private static final int BOUND = 2;

    private HikariDataSource pool;
    private final AtomicInteger peak = new AtomicInteger();
    private final AtomicInteger timeouts = new AtomicInteger();
    private final AtomicBoolean wrapped = new AtomicBoolean();
    private final List<Connection> elsewhere = new ArrayList<>();

    /**
     * The services on a pool of {@code size}; what they borrow is counted from now on. All its connections are open first, so
     * that a timeout means that they are in use and not that one is slow to open.
     */
    private void on(int size) {
        pool = DataSources.create(fx.db.settings(), "bound", size);
        pool.setConnectionTimeout(5_000);
        pool.setMinimumIdle(size);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (pool.getHikariPoolMXBean() == null || pool.getHikariPoolMXBean().getIdleConnections() < size) {
            assertThat(System.nanoTime()).as("the pool fills").isLessThan(deadline);
            try {
                pool.getConnection().close();
                TimeUnit.MILLISECONDS.sleep(20);
            } catch (SQLException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        DataSource measured = (DataSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {DataSource.class},
                (p, m, args) -> {
                    if (m.getName().equals("equals")) {
                        return p == args[0];
                    }
                    try {
                        Object result = m.invoke(pool, args);
                        if (result instanceof Connection c) {
                            peak.accumulateAndGet(active(), Math::max);
                            return wrapped.get() ? controlled(c, Connection.class) : c;
                        }
                        return result;
                    } catch (InvocationTargetException e) {
                        if (e.getCause() instanceof SQLTransientConnectionException) {
                            timeouts.incrementAndGet();
                        }
                        throw e.getCause();
                    }
                });
        isolated = assemble(measured, fx, lifecycle);
    }

    @AfterEach
    void closePool() throws SQLException {
        for (Connection c : elsewhere) {
            c.close();
        }
        if (pool != null) {
            pool.close();
        }
    }

    private int active() {
        return pool.getHikariPoolMXBean().getActiveConnections();
    }

    /** Other work of the process takes all connections but {@link #BOUND}, and keeps them. */
    private void otherWorkTakesTheRest() throws SQLException {
        while (elsewhere.size() < pool.getMaximumPoolSize() - BOUND) {
            elsewhere.add(pool.getConnection());
        }
    }

    private void assertWithinTheBound() {
        assertThat(timeouts).as("connection timeouts").hasValue(0);
        assertThat(peak.get() - elsewhere.size()).as("connections used at once").isEqualTo(BOUND);
        assertThat(active()).as("connections not returned").isEqualTo(elsewhere.size());
    }

    private List<UUID> owned() {
        return sql.sql("SELECT operation_id FROM gas.file_operation WHERE effect_interval_id IS NOT NULL").query(UUID.class).list();
    }

    private ArchivalFile deleted(ArchivalFile f) {
        return ordinarily(() -> fx.preservation().files().delete(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "test"));
    }

    private FileOperation destroy(ArchivalFile f) {
        return isolated.files().destroy(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "uploaded in error", null);
    }

    /** Repairs that were received and not worked on. */
    private List<UUID> idleRepairs(ArchivalFile f, byte[] bytes, int count) {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                    new ByteArrayInputStream(bytes))).operationId());
        }
        return ids;
    }

    /** Repairs of the content that ended long ago. */
    private List<UUID> endedRepairs(ArchivalFile f, int count) {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            UUID id = UUID.randomUUID();
            fx.preservation().context().operations().insert(new NewOperation(id, OperationKind.REPAIR, OperationState.RECEIVING,
                    fx.admin, fx.volumeId, null, null, id + ".part", null, f.contentId(), null, "earlier.tif", null, null, null, null,
                    null), "inserted by test");
            outside("UPDATE gas.file_operation SET state = 'ABANDONED', completed_at = clock_timestamp(), staging_cleaned = true "
                    + "WHERE operation_id = :id", id);
            ids.add(id);
        }
        return ids;
    }

    /** An archived original whose removal concerns {@code total} operations: its ingest, ended repairs, and the destruction. */
    private record Removal(ArchivalFile file, Path stored, UUID destruction, List<UUID> ended) {
    }

    private Removal removalOf(int total) {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        List<UUID> ended = endedRepairs(f, total - 2);
        deleted(f);
        UUID destruction = destroy(f).operationId();
        assertThat(count("file_operation WHERE content_id = '" + f.contentId() + "'")).isEqualTo(total);
        assertThat(owned()).isEmpty();
        return new Removal(f, stored, destruction, ended);
    }

    private boolean remove(UUID destruction) {
        return isolated.destruction().process(destruction);
    }

    private void assertDestroyed(ArchivalFile f, UUID destruction) throws IOException {
        assertThat(op(destruction).state()).as(op(destruction).message()).isEqualTo(OperationState.COMPLETED);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROYED);
        assertThat(originals()).isEmpty();
        assertThat(owned()).as("stranded tokens").isEmpty();
    }

    private void assertNothingRemoved(Removal r) {
        assertThat(op(r.destruction()).state()).isIn(OperationState.CLEANUP_PENDING, OperationState.CLEANUP_INCOMPLETE);
        assertThat(contentState(r.file())).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(r.stored()).exists();
    }

    // ---- the reviewed behaviour -------------------------------------------------------------------------------------------------

    /** Control: with a session for each operation, six idle repairs exhaust a pool of five, and one of them is stranded. */
    @Test
    void a91_90_01_controlIntentWithASessionEachExhaustsThePool() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        List<UUID> repairs = idleRepairs(f, bytes, 6);
        deleted(f);
        on(5);
        pool.setConnectionTimeout(1_000);
        effects.oneSessionEach = true;
        assertThatThrownBy(() -> destroy(f)).hasStackTraceContaining("Connection is not available");
        assertThat(peak).hasValue(5);
        assertThat(timeouts.get()).as("the acquisition, and then a release").isGreaterThanOrEqualTo(2);
        assertThat(fx.file(f.fileId()).lifecycle()).isEqualTo(FileLifecycle.DELETED);
        assertThat(owned()).as("no one works on it, and this process cannot take it again").hasSize(1).isSubsetOf(repairs);
        effects.oneSessionEach = false;
        assertThatThrownBy(() -> destroy(f)).isInstanceOf(RuleViolationException.class).hasMessageContaining("OWNED_BY_THIS_PROCESS");
    }

    /**
     * Control: finished operations alone exhaust the pool of ten. With ten taking part, the first read or transaction after the
     * acquisitions finds no connection; with eleven, the last acquisition does. No other work, failure or uncertainty is involved.
     */
    @ParameterizedTest
    @ValueSource(ints = {10, 11})
    void a91_90_01_controlRemovalWithASessionEachExhaustsThePool(int total) {
        Removal r = removalOf(total);
        on(10);
        pool.setConnectionTimeout(1_000);
        effects.oneSessionEach = true;
        assertThatThrownBy(() -> remove(r.destruction())).hasStackTraceContaining("Connection is not available");
        assertThat(peak).hasValue(10);
        assertThat(timeouts.get()).isGreaterThanOrEqualTo(2);
        assertNothingRemoved(r);
        assertThat(owned()).as("stranded by the exhaustion alone").hasSize(1);
        assertThat(remove(r.destruction()) && op(r.destruction()).state() == OperationState.COMPLETED).as("ever again here").isFalse();
        assertThat(r.stored()).exists();
    }

    // ---- healthy work -----------------------------------------------------------------------------------------------------------

    /** The schedule of the control, then 40 repairs, with no connection to spare. */
    @ParameterizedTest
    @ValueSource(ints = {6, 40})
    void a91_90_01_intentAndRemovalNeedTwoConnectionsForAnyNumberOfRepairs(int count) throws Exception {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        List<UUID> repairs = idleRepairs(f, bytes, count);
        deleted(f);
        on(5);
        otherWorkTakesTheRest();
        UUID destruction = destroy(f).operationId();
        assertThat(repairs).allSatisfy(id -> {
            assertThat(op(id).state()).isEqualTo(OperationState.CANCELLED);
            assertThat(staged(id)).doesNotExist();
        });
        assertThat(owned()).isEmpty();
        assertWithinTheBound();
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
        assertWithinTheBound();
    }

    /** One connection holds the lock of every operation; the others of the pool are in use elsewhere all the time. */
    @ParameterizedTest
    @ValueSource(ints = {2, 10, 11, 60})
    void a91_90_01_removalNeedsTwoConnectionsForAnyHistory(int total) throws Exception {
        Removal r = removalOf(total);
        on(10);
        otherWorkTakesTheRest();
        List<Long> sessions = new ArrayList<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the deletion of an object")) {
                sessions.addAll(sql.sql("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND granted AND objsubid = 1 "
                        + "AND database = (SELECT oid FROM pg_database WHERE datname = current_database()) GROUP BY pid")
                        .query(Long.class).list());
                assertThat(owned()).hasSize(total);
                assertThat(advisoryLockIsFree(r.destruction())).isFalse();
                assertThat(advisoryLockIsFree(r.ended().isEmpty() ? r.destruction() : r.ended().getLast())).isFalse();
            }
        };
        assertThat(remove(r.destruction())).isTrue();
        assertThat(sessions).as("locks in each session").containsExactly((long) total);
        assertDestroyed(r.file(), r.destruction());
        assertWithinTheBound();
        assertThat(r.ended()).allMatch(this::advisoryLockIsFree);
    }

    /** Recovery of a removal that a former process left takes over all of its intervals within the same bound. */
    @Test
    void a91_90_01_recoveryReclaimsAnyNumberWithinTheBound() throws Exception {
        Removal r = removalOf(15);
        dies(Point.AFTER_INVENTORY, former -> former.destruction().process(r.destruction()));
        assertThat(owned()).hasSize(15);
        on(10);
        otherWorkTakesTheRest();
        assertThat(isolated.recovery().runOnce().failed()).isZero();
        assertDestroyed(r.file(), r.destruction());
        assertThat(r.ended()).allSatisfy(id -> assertThat(reclaims(id)).hasSize(1));
        assertWithinTheBound();
    }

    /** A change of the content (here a recorded absence) takes the unfinished operations on it in the same way. */
    @Test
    void a91_90_01_anIntegrityChangeBesideManyRepairsStaysWithinTheBound() throws Exception {
        ArchivalFile f = archived(b("letter"));
        SafeFiles.clearReadOnly(fx.storedPath(f));
        Files.delete(fx.storedPath(f));
        for (UUID id : endedRepairs(f, 15)) {
            outside("UPDATE gas.file_operation SET state = 'BLOCKED', completed_at = NULL, blocked_reason = 'COLLISION' "
                    + "WHERE operation_id = :id", id);
        }
        on(10);
        otherWorkTakesTheRest();
        assertThatThrownBy(() -> isolated.files().download(fx.admin, f.fileId())).isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("is missing");
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        assertThat(owned()).isEmpty();
        assertWithinTheBound();
    }

    // ---- refusal and failure ----------------------------------------------------------------------------------------------------

    /** Someone else may be working on one of many: nothing is removed, everything is given up, and a retry succeeds. */
    @ParameterizedTest
    @ValueSource(strings = {"live", "busy", "late", "acquisition fails"})
    void a91_90_01_aRefusalGivesUpAllAndARetrySucceeds(String kind) throws Exception {
        Removal r = removalOf(15);
        UUID one = r.ended().stream().sorted(java.util.Comparator.comparing(UUID::toString)).toList().get(9);
        UUID old = kind.equals("live") ? abandoned(one) : null;
        formerProcess = FormerProcess.SAME;
        on(10);
        otherWorkTakesTheRest();
        List<UUID> late = new ArrayList<>();
        AutoCloseable end = switch (kind) {
            case "busy" -> new OperationLocks(fx.ds).tryLock("file-operation", one).orElseThrow();
            case "late" -> {
                effects.beforeTransaction = what -> {
                    if (what.startsWith("the deletion of an object") && late.isEmpty()) {
                        late.addAll(endedRepairs(r.file(), 1));
                    }
                };
                yield () -> { };
            }
            case "acquisition fails" -> {
                rejectAtCommit("NEW.operation_id = '" + one + "' AND NEW.effect_interval_id IS NOT NULL");
                yield () -> sql.sql("DROP TRIGGER c9_reject ON gas.file_operation").update();
            }
            default -> () -> formerProcess = FormerProcess.ABSENT;
        };
        if (kind.equals("acquisition fails")) {
            assertThatThrownBy(() -> remove(r.destruction())).hasStackTraceContaining("synthetic: rejected at COMMIT");
        } else {
            assertThat(remove(r.destruction())).isTrue();
            assertThat(op(r.destruction()).message()).contains(kind.equals("late") ? "is incomplete" : "waits for operation " + one);
        }
        assertNothingRemoved(r);
        assertThat(owned()).as("only the one that was not ours").isEqualTo(old == null ? List.of() : List.of(one));
        assertWithinTheBound();
        end.close();
        assertThat(remove(r.destruction())).isTrue();
        assertDestroyed(r.file(), r.destruction());
        assertWithinTheBound();
    }

    @Test
    void a91_90_01_aRefusedIntentGivesUpAllAndARetrySucceeds() throws Exception {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        List<UUID> repairs = idleRepairs(f, bytes, 12);
        deleted(f);
        on(5);
        otherWorkTakesTheRest();
        try (OperationLocks.Held other = new OperationLocks(fx.ds).tryLock("file-operation", repairs.get(11)).orElseThrow()) {
            assertThat(other).isNotNull();
            assertThatThrownBy(() -> destroy(f)).isInstanceOf(RuleViolationException.class).hasMessageContaining("Try again");
        }
        assertThat(owned()).isEmpty();
        assertThat(repairs).allSatisfy(id -> assertThat(op(id).state()).isEqualTo(OperationState.STAGED));
        assertWithinTheBound();
        UUID destruction = destroy(f).operationId();
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
        assertWithinTheBound();
    }

    /**
     * The COMMIT of one acquisition is not confirmed. That ends the shared session, and with it only the locks: whether the token
     * is there is established, the others go on under their tokens, and what follows is taken in a new session.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a91_90_01_anUnconfirmedAcquisitionIsSettledAmongMany(boolean committed) throws IOException {
        Removal r = removalOf(15);
        UUID one = r.ended().get(6);
        abandoned(one);
        on(10);
        wrapped.set(true);
        whileObserved = () -> loseNextCommitReply(committed);
        assertThat(remove(r.destruction())).isTrue();
        if (!committed) {
            assertNothingRemoved(r);
            assertThat(owned()).as("still the former one's").containsExactly(one);
            whileObserved = () -> { };
            assertThat(remove(r.destruction())).isTrue();
        }
        assertDestroyed(r.file(), r.destruction());
        assertThat(reclaims(one)).hasSize(1);
        assertWithinTheBound();
    }

    /** What was not made durable, or not confirmed, keeps every token; the connections come back all the same. */
    @ParameterizedTest
    @ValueSource(strings = {"flush", "completion"})
    void a91_90_01_whatIsUnresolvedKeepsEveryToken(String unresolved) throws IOException {
        Removal r = removalOf(15);
        on(10);
        if (unresolved.equals("flush")) {
            effects.beforeDurability = (id, path) -> {
                throw new IOException("synthetic: not durable");
            };
            assertThat(remove(r.destruction())).isTrue();
            assertThat(op(r.destruction()).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        } else {
            wrapped.set(true);
            effects.beforeTransaction = what -> {
                if (what.startsWith("the completion")) {
                    loseNextCommitReply(false);
                }
            };
            assertThatThrownBy(() -> remove(r.destruction())).isInstanceOf(EffectOutcomeUnknownException.class);
        }
        effects.beforeDurability = (id, path) -> { };
        effects.beforeTransaction = what -> { };
        assertThat(contentState(r.file())).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(owned()).hasSize(15);
        assertThat(timeouts).hasValue(0);
        assertThat(peak).hasValue(BOUND);
        assertThat(active()).isZero();
        assertThat(advisoryLockIsFree(r.destruction())).isTrue();
        assertThat(remove(r.destruction())).as("a free advisory lock is no permission").isFalse();
        assertThat(owned()).hasSize(15);
        // Another process, once this one has ended.
        assertThat(peer(FORMER).services().destruction().process(r.destruction())).isTrue();
        assertDestroyed(r.file(), r.destruction());
    }
}
