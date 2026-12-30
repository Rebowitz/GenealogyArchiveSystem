package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.OutermostTransactions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs effect-dependent transactions (contract s.5.4 T-3 and T-5, s.5.4.1; Gate C increment C4). Each is an outermost
 * READ COMMITTED transaction on the thread that owns every interval it uses. Before the caller's work it locks the
 * complete set of operation rows in PostgreSQL's UUID order, {@code FOR NO KEY UPDATE}, each only if exactly the
 * interval's complete token is recorded. The work then takes its other locks in the retained order.
 *
 * <p>Development only, with the same isolation as {@link EffectOwnership}.
 */
public final class EffectTransactions {

    private static final Logger LOG = LoggerFactory.getLogger(EffectTransactions.class);

    /**
     * An operation of the set no longer carries its interval's token. The transaction took no later lock, changed nothing
     * and rolled back; that interval is stopped.
     */
    public static final class OwnershipLostException extends IllegalStateException {
        private final transient UUID operationId;

        OwnershipLostException(UUID operationId) {
            super("Ownership lost: operation " + operationId + " no longer carries this interval's token; nothing was done");
            this.operationId = operationId;
        }

        public UUID operationId() {
            return operationId;
        }
    }

    /**
     * The work needs operation rows outside the locked set. The transaction rolled back; the caller determines the
     * complete set again, acquires what is missing and starts a new transaction.
     */
    public static final class LateOperationException extends IllegalStateException {
        private final transient Set<UUID> missing;

        LateOperationException(Set<UUID> missing) {
            super("Operations " + missing + " were found after the operation rows were locked; the transaction must start"
                    + " again with the complete set");
            this.missing = missing;
        }

        public Set<UUID> missing() {
            return missing;
        }
    }

    /**
     * COMMIT was requested and not confirmed, for whatever reason. The writes may or may not be in effect. Every interval
     * of the transaction is stopped, so nothing further is done or released on an assumption (contract s.5.1 (c)).
     */
    public static final class EffectOutcomeUnknownException extends IllegalStateException {
        private final transient BackendId backend;

        EffectOutcomeUnknownException(OwnTransactions.CommitUnknown unknown) {
            super(unknown.getMessage(), unknown);
            this.backend = unknown.backend();
        }

        public BackendId backend() {
            return backend;
        }
    }

    /**
     * The COMMIT was not confirmed at first, but it is established that the transaction did not commit (T-2). Nothing was
     * recorded; its intervals remain usable.
     */
    public static final class NotCommittedException extends IllegalStateException {
        NotCommittedException(OwnTransactions.CommitUnknown unknown) {
            super(unknown.getMessage() + "; it is established that it did not commit", unknown);
        }
    }

    /** What the owner of a transaction could establish about its unconfirmed COMMIT (T-2). */
    enum Established {
        COMMITTED,
        NOT_COMMITTED,
        UNKNOWN
    }

    /** The operation rows locked by the running transaction. */
    public static final class LockedOperations {
        private final Set<UUID> ids;
        private final Thread thread = Thread.currentThread();
        private LateOperationException late;

        private LockedOperations(Set<UUID> ids) {
            this.ids = ids;
        }

        /**
         * To be called by the work for every operation it discovers it must lock or change. If any is not in the locked
         * set, the transaction rolls back, even if the work catches the exception.
         */
        public void require(Collection<UUID> operationIds) {
            if (Thread.currentThread() != thread) {
                throw new EffectInterval.IntervalNotUsable("Refused: only the owning thread works in an effect transaction");
            }
            Set<UUID> missing = operationIds.stream().filter(id -> !ids.contains(id)).collect(Collectors.toUnmodifiableSet());
            if (!missing.isEmpty()) {
                late = new LateOperationException(missing);
                throw late;
            }
        }
    }

    private final JdbcClient jdbc;
    private final OwnTransactions transactions;
    private final Duration settlementWait;

    public EffectTransactions(DataSource dataSource) {
        this(dataSource, CommitPermit.ALWAYS);
    }

    /** @param permit see {@link CommitPermit}: a transaction it refuses does not start its work, or does not commit */
    EffectTransactions(DataSource dataSource, CommitPermit permit) {
        this(dataSource, permit, Duration.ZERO);
    }

    /**
     * @param settlementWait how long to ask the server what became of a transaction whose COMMIT was not confirmed (GAS-P4-045). Zero:
     *                       it is not asked, and the outcome stays unknown.
     */
    EffectTransactions(DataSource dataSource, CommitPermit permit, Duration settlementWait) {
        this.settlementWait = settlementWait;
        this.jdbc = JdbcClient.create(dataSource);
        this.transactions = new OwnTransactions(dataSource, permit, !settlementWait.isZero());
    }

    /**
     * @param operation what the transaction does, for messages and the log
     * @param intervals the open intervals of <b>every</b> operation whose row the work locks or changes
     * @param work      runs after all of them are locked; everything it does through this DataSource commits or rolls
     *                  back with the transaction
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     * @throws EffectInterval.IntervalNotUsable before any SQL, if an interval is not open or not this thread's
     */
    public <T> T run(String operation, Collection<EffectInterval> intervals, Function<LockedOperations, T> work) {
        if (intervals.isEmpty()) {
            throw new IllegalArgumentException("An effect transaction needs the interval of an operation");
        }
        return run(operation, intervals, work, null);
    }

    /**
     * What the server itself says about the transaction by its number: the authoritative record of its outcome, which cannot change once it
     * is committed or aborted (contract s.5.1 (c)). That it committed counts only if every operation row it had locked also carries its
     * number, because after a crash of the server an unrecorded number can be given out again. Everything else, and every failure to
     * ask, leaves the outcome unknown.
     */
    private Established askServer(OwnTransactions.CommitUnknown unknown, Set<UUID> locked) {
        if (unknown.transaction().isEmpty()) {
            return Established.UNKNOWN;
        }
        String number = unknown.transaction().get();
        long deadline = System.nanoTime() + settlementWait.toNanos();
        while (true) {
            try {
                String status = jdbc.sql("SELECT coalesce(pg_xact_status(CAST(:x AS xid8)), 'forgotten')").param("x", number).query(String.class).single();
                if (status.equals("aborted")) {
                    return Established.NOT_COMMITTED;
                }
                if (status.equals("committed")) {
                    long marked = jdbc.sql("SELECT count(*) FROM gas.file_operation WHERE operation_id IN (:ids)"
                                    + " AND (xmin = xid(CAST(:x AS xid8)) OR xmax = xid(CAST(:x AS xid8)))")
                            .param("ids", locked).param("x", number).query(Long.class).single();
                    return marked == locked.size() ? Established.COMMITTED : Established.UNKNOWN;
                }
                if (!status.equals("in progress")) {
                    return Established.UNKNOWN;
                }
            } catch (DataAccessException e) {
                LOG.warn("The server could not be asked about transaction {} yet: {}", number, e.getMessage());
            }
            if (System.nanoTime() > deadline) {
                return Established.UNKNOWN;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Established.UNKNOWN;
            }
        }
    }

    /**
     * @param intervals  may be empty: the work then changes only operations that it creates
     * @param settlement what is established about a COMMIT that was not confirmed, given its backend; null: what the server says, if it is asked
     */
    <T> T run(String operation, Collection<EffectInterval> intervals, Function<LockedOperations, T> work,
              Function<BackendId, Established> settlement) {
        OutermostTransactions.requireOutermost(operation);
        List<EffectInterval> ordered = intervals.stream()
                .sorted((x, y) -> LockSequence.compareUnsigned(x.operationId(), y.operationId())).toList();
        Set<UUID> ids = ordered.stream().map(EffectInterval::operationId).collect(Collectors.toUnmodifiableSet());
        if (ids.size() != ordered.size()) {
            throw new IllegalArgumentException("An effect transaction needs exactly one interval for each of its operations");
        }
        ordered.forEach(i -> i.requireOpen(operation));
        AtomicReference<T> done = new AtomicReference<>();
        try {
            return transactions.execute(operation, status -> {
                ordered.forEach(this::lock);
                LockedOperations locked = new LockedOperations(ids);
                T result = work.apply(locked);
                if (locked.late != null) {
                    throw locked.late;
                }
                done.set(result);
                return result;
            });
        } catch (OwnTransactions.CommitUnknown unknown) {
            switch (settlement == null ? askServer(unknown, ids) : settlement.apply(unknown.backend())) {
                case COMMITTED -> {
                    return done.get();
                }
                case NOT_COMMITTED -> throw new NotCommittedException(unknown);
                case UNKNOWN -> { }
            }
            ordered.forEach(i -> i.stop(EffectInterval.State.OUTCOME_UNKNOWN));
            throw new EffectOutcomeUnknownException(unknown);
        }
    }

    private void lock(EffectInterval interval) {
        UUID id = interval.operationId();
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.O_OPERATION, "file_operation", id,
                LockSequence.Mode.UPDATE);
        boolean owned = !interval.token().bind(jdbc.sql("SELECT 1 FROM gas.file_operation WHERE operation_id = :op AND "
                + OwnerToken.IS_THIS + " FOR NO KEY UPDATE")).param("op", id).query(Integer.class).list().isEmpty();
        lock.result(owned);
        if (!owned) {
            interval.stop(EffectInterval.State.OWNERSHIP_LOST);
            throw new OwnershipLostException(id);
        }
    }
}
