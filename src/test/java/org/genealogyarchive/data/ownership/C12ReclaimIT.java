package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.AcquisitionUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.EffectTransactions.OwnershipLostException;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.data.OutermostTransactions.NestedTransactionRefused;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C12: T-6, the reclaim of an operation from a former owner (contract s.5.3, s.5.4), on PostgreSQL. What is
 * known about the former process is scripted ({@link C12Harness}); its observation is {@code FormerProcessTest}'s part.
 */
class C12ReclaimIT extends C12Harness {

    /** Every connection that the services took, in order. */
    private final List<Connection> connections = new java.util.concurrent.CopyOnWriteArrayList<>();

    @Override
    <T> T controlled(T real, Class<T> type) {
        if (real instanceof Connection c) {
            connections.add(c);
        }
        return super.controlled(real, type);
    }

    private UUID staged() {
        return ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
    }

    private Acquisition reclaim(UUID id) {
        return admitted.reclaim(id, owner());
    }

    private String row(UUID id) {
        return sql.sql("SELECT to_jsonb(o)::text FROM gas.file_operation o WHERE operation_id = :id").param("id", id)
                .query(String.class).single();
    }

    /** A transaction of another session that has executed {@code statement} on the operation. */
    private Connection holding(String statement, UUID id) throws SQLException {
        Connection c = fx.db.connect();
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement(statement)) {
            if (id != null) {
                ps.setObject(1, id);
            }
            ps.execute();
        }
        return c;
    }

    private static void end(Connection c) throws SQLException {
        c.rollback();
        c.close();
    }

    @ParameterizedTest
    @EnumSource(value = FormerProcess.class, names = {"DIFFERENT", "ABSENT"})
    void c12_t6_anExcludedOwnersTokenIsReplacedWithItsEvent(FormerProcess observed) {
        formerProcess = observed;
        UUID id = staged();
        UUID old = abandoned(id);
        FileOperation before = op(id);
        EffectInterval mine = ((Acquired) reclaim(id)).interval();
        assertThat(token(id)).isEqualTo(mine.token().interval()).isNotEqualTo(old);
        assertThat(op(id).state()).isEqualTo(before.state());
        assertThat(advisoryLockIsFree(id)).as("held for the interval").isFalse();
        assertThat(reclaims(id)).singleElement().asString().contains("interval " + old + " (" + FORMER + ")",
                "interval " + mine.token().interval());
        // The new interval is an ordinary one.
        assertThat(admitted.<Boolean>run("a change", List.of(mine), locked -> {
            new FileOperationRepository(ds).note(id, "by the new owner");
            return true;
        })).isTrue();
        assertThat(admitted.release(mine)).isEqualTo(new Released());
        assertThat(token(id)).isNull();
        assertThat(advisoryLockIsFree(id)).isTrue();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    @ParameterizedTest
    @CsvSource({"SAME,true,OWNER_PRESENT", "REFUSE,true,OWNER_NOT_EXCLUDED", "ABSENT,false,STORAGE_NOT_SETTLED",
            "DIFFERENT,false,STORAGE_NOT_SETTLED"})
    void c12_e1_whatIsNotEstablishedRefuses(FormerProcess observed, boolean settled, Refusal reason) {
        UUID id = staged();
        abandoned(id);
        formerProcess = observed;
        storageSettled = settled;
        String before = row(id);
        assertThat(refusal(reclaim(id))).isEqualTo(reason);
        assertThat(process(id)).isFalse();
        assertThat(row(id)).as("nothing at all was changed").isEqualTo(before);
        assertThat(reclaims(id)).isEmpty();
        assertThat(advisoryLockIsFree(id)).isTrue();
    }

    @Test
    void c12_e1_aFailedObservationRefuses() {
        UUID id = staged();
        UUID old = abandoned(id);
        whileObserved = () -> {
            throw new IllegalStateException("synthetic: no observation");
        };
        assertThat(refusal(reclaim(id))).isEqualTo(Refusal.OWNER_NOT_EXCLUDED);
        assertThat(token(id)).isEqualTo(old);
    }

    static Stream<org.junit.jupiter.params.provider.Arguments> tokens() {
        String host = HOST;
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("another-synthetic-host", 3131L, FORMER, Refusal.OWNER_ON_ANOTHER_HOST),
                org.junit.jupiter.params.provider.Arguments.of(host, 4242L, NEW, Refusal.OWNED_BY_THIS_PROCESS),
                org.junit.jupiter.params.provider.Arguments.of(host, 3131L, "", Refusal.OWNER_NOT_IDENTIFIED),
                org.junit.jupiter.params.provider.Arguments.of(host, 3131L, "3131@2026-12-24T08:00:00Z", Refusal.OWNER_NOT_IDENTIFIED),
                org.junit.jupiter.params.provider.Arguments.of(host, 3131L, FORMER.replace("gas-pid/1", "gas-pid/2"), Refusal.OWNER_NOT_IDENTIFIED),
                org.junit.jupiter.params.provider.Arguments.of(host, 3131L, FORMER + " ", Refusal.OWNER_NOT_IDENTIFIED),
                org.junit.jupiter.params.provider.Arguments.of(host, 3132L, FORMER, Refusal.OWNER_NOT_IDENTIFIED),
                org.junit.jupiter.params.provider.Arguments.of(host, 4242L, PROCESS, Refusal.OWNER_NOT_IDENTIFIED));
    }

    /** Everything else would allow the reclaim: the process is reported absent and its storage settled. */
    @ParameterizedTest
    @org.junit.jupiter.params.provider.MethodSource("tokens")
    void c12_e1_aTokenThatNamesNoExcludableProcessOfThisHostRefuses(String host, long pid, String process, Refusal reason) {
        UUID id = staged();
        record(id, UUID.randomUUID(), host, pid, process, UUID.randomUUID());
        String before = row(id);
        assertThat(refusal(reclaim(id))).isEqualTo(reason);
        assertThat(row(id)).isEqualTo(before);
    }

    @Test
    void c12_e1_anIntervalOfThisInstanceIsNeverReclaimed() {
        UUID id = staged();
        EffectOwner me = owner();
        EffectInterval mine = ((Acquired) admitted.acquire(id, me)).interval();
        assertThat(refusal(admitted.reclaim(id, me))).as("the interval is active").isEqualTo(Refusal.OPERATION_BUSY);
        admitted.withdraw(mine);
        assertThat(refusal(admitted.reclaim(id, me))).isEqualTo(Refusal.OWNED_BY_THIS_PROCESS);
        // The instance alone suffices, whatever process is recorded with it.
        record(id, me.instance(), HOST, 3131, FORMER, UUID.randomUUID());
        assertThat(refusal(admitted.reclaim(id, me))).isEqualTo(Refusal.OWNED_BY_THIS_PROCESS);
    }

    /** Automatic reclaim of a Windows process is not released, whatever is known about it. */
    @Test
    void c12_e1_nothingIsReclaimedOnWindows() {
        UUID id = staged();
        String windows = PROCESS.replace("pid=4242", "pid=777");
        record(id, UUID.randomUUID(), HOST, 777, windows, UUID.randomUUID());
        Peer onWindows = peer(PROCESS);
        assertThat(refusal(onWindows.admitted().reclaim(id, onWindows.owner()))).isEqualTo(Refusal.PLATFORM_NOT_SUPPORTED);
        assertThat(onWindows.services().processor().process(id, () -> { })).isFalse();
        assertThat(reclaims(id)).isEmpty();
    }

    /** The product's own answer to E-1. */
    @Test
    void c12_iso_withoutAnExclusionNothingIsReclaimed() {
        UUID id = staged();
        UUID old = abandoned(id);
        AdmittedEffects product = new AdmittedEffects(lifecycle, ds, Duration.ofSeconds(20));
        assertThat(refusal(product.reclaim(id, owner()))).isEqualTo(Refusal.OWNER_NOT_EXCLUDED);
        assertThat(token(id)).isEqualTo(old);
    }

    @Test
    void c12_t6_whatIsNotOwnedOrNotThereIsNotReclaimed() {
        UUID id = staged();
        assertThat(refusal(reclaim(id))).isEqualTo(Refusal.NOT_ACQUIRED);
        assertThat(refusal(reclaim(UUID.randomUUID()))).isEqualTo(Refusal.NO_SUCH_OPERATION);
        abandoned(id);
        sql.sql("UPDATE gas.installation_state SET mode = 'OFFLINE'").update();
        String before = row(id);
        assertThat(refusal(reclaim(id))).isEqualTo(Refusal.INSTALLATION_NOT_READY);
        assertThat(row(id)).isEqualTo(before);
        fx.preservation().context().tx().executeWithoutResult(s -> assertThatThrownBy(() -> reclaim(id))
                .isInstanceOf(NestedTransactionRefused.class));
    }

    @Test
    void c12_t6_aReclaimNeedsTheOperationsAdvisoryLock() {
        UUID id = staged();
        UUID old = abandoned(id);
        try (OperationLocks.Held other = new OperationLocks(fx.ds).tryLock("file-operation", id).orElseThrow()) {
            assertThat(refusal(reclaim(id))).isEqualTo(Refusal.OPERATION_BUSY);
        }
        assertThat(token(id)).isEqualTo(old);
    }

    /** The authority ends with the session: if that is lost after the observation, nothing is replaced. */
    @Test
    void c12_t6_aReclaimDoesNotOutliveItsAdvisorySession() {
        UUID id = staged();
        UUID old = abandoned(id);
        connections.clear();
        whileObserved = () -> {
            try {
                connections.get(0).abort(Runnable::run); // the first one taken holds the lock until the end
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        };
        assertThatThrownBy(() -> reclaim(id)).isInstanceOf(RuntimeException.class);
        assertThat(token(id)).isEqualTo(old);
        assertThat(reclaims(id)).isEmpty();
        whileObserved = () -> { };
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (!advisoryLockIsFree(id)) {
            assertThat(System.nanoTime()).as("the session did not end").isLessThan(deadline);
        }
        admitted.release(((Acquired) reclaim(id)).interval());
        assertThat(token(id)).isNull();
    }

    /** Trace T-e, T-j: whoever holds the row, it is not waited for and nothing is concluded from it. */
    @ParameterizedTest
    @ValueSource(strings = {"FOR UPDATE", "FOR NO KEY UPDATE", "FOR SHARE"})
    void c12_e2_aBusyRowRefusesAtOnce(String strength) throws SQLException {
        UUID id = staged();
        UUID old = abandoned(id);
        Connection other = holding("SELECT 1 FROM gas.file_operation WHERE operation_id = ? " + strength, id);
        try {
            long start = System.nanoTime();
            assertThat(refusal(reclaim(id))).isEqualTo(Refusal.ROW_BUSY);
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).as("NOWAIT").isLessThan(1900);
            assertThat(token(id)).isEqualTo(old);
        } finally {
            end(other);
        }
        assertThat(reclaim(id)).isInstanceOf(Acquired.class);
    }

    @Test
    void c12_e2_theWaitForTheTableIsBounded() throws SQLException {
        UUID id = staged();
        UUID old = abandoned(id);
        // Taken once the token was read, so that only the transaction of the reclaim meets it.
        Connection[] other = new Connection[1];
        whileObserved = () -> {
            try {
                other[0] = holding("LOCK TABLE gas.file_operation IN ACCESS EXCLUSIVE MODE", null);
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        };
        try {
            assertThat(CompletableFuture.supplyAsync(() -> refusal(reclaim(id))).orTimeout(30, TimeUnit.SECONDS).join())
                    .isEqualTo(Refusal.ROW_BUSY);
        } finally {
            end(other[0]);
        }
        assertThat(token(id)).isEqualTo(old);
        assertThat(sql.sql("SHOW lock_timeout").query(String.class).single()).isEqualTo("0");
    }

    /** Trace T-f: a foreign-key check holds a compatible lock. It gives no authority, and does not stand in the way. */
    @Test
    void c12_e2_aCompatibleLockIsNotTakenForAuthority() throws SQLException {
        UUID id = staged();
        abandoned(id);
        Connection other = holding("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR KEY SHARE", id);
        try {
            admitted.release(((Acquired) reclaim(id)).interval());
        } finally {
            end(other);
        }
        assertThat(reclaims(id)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"released", "another interval", "another start"})
    void c12_e2_aTokenThatChangedAfterItWasExaminedRefuses(String change) {
        UUID id = staged();
        abandoned(id);
        UUID later = UUID.randomUUID();
        whileObserved = () -> sql.sql("UPDATE gas.file_operation SET " + switch (change) {
            case "released" -> OwnerToken.SET_FREE;
            case "another interval" -> "effect_interval_id = '" + later + "'";
            default -> "effect_owner_started_at = effect_owner_started_at + interval '1 microsecond'";
        } + " WHERE operation_id = :id").param("id", id).update();
        assertThat(refusal(reclaim(id))).isEqualTo(Refusal.TOKEN_CHANGED);
        assertThat(reclaims(id)).isEmpty();
        if (change.equals("another interval")) {
            assertThat(token(id)).isEqualTo(later);
        }
    }

    /** The token and its event are recorded together or not at all. */
    @Test
    void c12_t6_withoutTheEventThereIsNoReclaim() {
        UUID id = staged();
        UUID old = abandoned(id);
        sql.sql("CREATE FUNCTION gas.c12_reject() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN RAISE EXCEPTION ''synthetic: no event''; END'").update();
        sql.sql("CREATE TRIGGER c12_reject BEFORE INSERT ON gas.file_operation_event FOR EACH ROW "
                + "WHEN (NEW.detail LIKE 'EFFECT_OWNER_RECLAIMED%') EXECUTE FUNCTION gas.c12_reject()").update();
        assertThatThrownBy(() -> reclaim(id)).hasStackTraceContaining("synthetic: no event");
        assertThat(token(id)).isEqualTo(old);
        assertThat(advisoryLockIsFree(id)).isTrue();
    }

    /** T-2 settles it: the token is either recorded, with its event, or the former one is still there. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_t2_anUnconfirmedReclaimIsSettledByWhatIsRecorded(boolean committed) {
        UUID id = staged();
        UUID old = abandoned(id);
        loseNextCommitReply(committed);
        Acquisition a = reclaim(id);
        assertThat(a).isNotInstanceOf(AcquisitionUndecided.class);
        assertThat(reclaims(id)).hasSize(committed ? 1 : 0);
        if (committed) {
            assertThat(token(id)).isEqualTo(((Acquired) a).interval().token().interval());
        } else {
            assertThat(refusal(a)).isEqualTo(Refusal.NOT_ACQUIRED);
            assertThat(token(id)).isEqualTo(old);
            assertThat(reclaim(id)).as("a fresh attempt").isInstanceOf(Acquired.class);
        }
    }

    /** What the former owner had not begun to commit, it cannot commit any more. */
    @Test
    void c12_edt_aTransactionOfTheFormerOwnerObtainsNothing() {
        UUID id = staged();
        Peer former = peer(FORMER);
        EffectInterval old = ((Acquired) former.admitted().acquire(id, former.owner())).interval();
        // It lost its advisory session but believes itself the owner.
        OwnerToken token = old.token();
        former.admitted().withdraw(old);
        EffectInterval stale = new EffectInterval(id, token, new OperationLocks(fx.ds).tryLockSession("file-operation", id).orElseThrow());
        EffectTransactions its = new EffectTransactions(ds);
        assertThat(its.<Boolean>run("before the reclaim", List.of(stale), locked -> true)).as("control").isTrue();
        stale.leaveForRecovery();
        EffectInterval mine = ((Acquired) reclaim(id)).interval();
        String before = row(id);
        EffectInterval again = new EffectInterval(id, token, new OperationLocks(fx.ds).tryLockSession("file-operation",
                UUID.randomUUID()).orElseThrow());
        assertThatThrownBy(() -> its.run("after the reclaim", List.of(again), locked -> {
            throw new AssertionError("no authority");
        })).isInstanceOf(OwnershipLostException.class);
        assertThat(row(id)).isEqualTo(before);
        again.leaveForRecovery();
        admitted.release(mine);
    }

    /**
     * Trace T-f: the former owner's transaction over A and B survives, still waiting for A. B is reclaimed meanwhile. When the
     * transaction gets A, it finds that B is no longer its own and rolls back, so that A can be reclaimed too.
     */
    @Test
    void c12_edt_aWaitingTransactionOfTheFormerOwnerRollsBack() throws Exception {
        List<UUID> ids = List.copyOf(org.genealogyarchive.data.LockSequence.ordered(List.of(staged(), staged())));
        UUID a = ids.get(0);
        UUID b = ids.get(1);
        Peer former = peer(FORMER);
        abandonedBy(former, a);
        abandonedBy(former, b);
        OwnerToken ofA = recorded(a);
        OwnerToken ofB = recorded(b);
        Connection controller = holding("SELECT 1 FROM gas.file_operation WHERE operation_id = ? FOR NO KEY UPDATE", a);
        CompletableFuture<Object> surviving = CompletableFuture.supplyAsync(() -> {
            // Its advisory sessions are gone, so other keys stand in for them.
            OperationLocks none = new OperationLocks(fx.ds);
            EffectInterval ia = new EffectInterval(a, ofA, none.tryLockSession("c12", a).orElseThrow());
            EffectInterval ib = new EffectInterval(b, ofB, none.tryLockSession("c12", b).orElseThrow());
            try {
                return new EffectTransactions(ds).run("the former owner's change", List.of(ia, ib), locked -> "authority");
            } catch (RuntimeException e) {
                return e;
            } finally {
                ia.leaveForRecovery();
                ib.leaveForRecovery();
            }
        });
        EffectInterval mine;
        try {
            awaitWaiterOn(controller);
            assertThat(refusal(reclaim(a))).isEqualTo(Refusal.ROW_BUSY);
            mine = ((Acquired) reclaim(b)).interval();
        } finally {
            end(controller);
        }
        assertThat(surviving.get(60, TimeUnit.SECONDS)).isInstanceOf(OwnershipLostException.class);
        assertThat(token(b)).isEqualTo(mine.token().interval());
        assertThat(reclaim(a)).isInstanceOf(Acquired.class);
    }

    private OwnerToken recorded(UUID id) {
        return OwnerToken.recordedOn(sql, id).orElseThrow();
    }

    void awaitWaiterOn(Connection blocker) throws Exception {
        int pid;
        try (var s = blocker.createStatement(); var rs = s.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            pid = rs.getInt(1);
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (sql.sql("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND pg_blocking_pids(pid) @> "
                + "ARRAY[CAST(:p AS integer)]").param("p", pid).query(Long.class).single() == 0) {
            assertThat(System.nanoTime()).as("no backend waited").isLessThan(deadline);
            Thread.sleep(20);
        }
    }
}
