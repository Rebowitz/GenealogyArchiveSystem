package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.OutermostTransactions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Durable ownership of a file operation's effects (Architecture C contract s.5.4; Gate C increment C4): acquisition
 * (T-1), release (T-4) and resolution of an unknown COMMIT of either (T-2).
 *
 * <p><b>Development only (D4-51).</b> The columns and the {@code installation_state} table this class needs are in no
 * product migration, nothing in the product calls it, and the product cannot supply an {@link InstallationBinding}.
 * Against the product schema every call fails on the missing columns and changes nothing.
 *
 * <p>There is no reclaim (T-6): a token recorded by anyone else is always refused, whatever its age, host or process.
 */
public final class EffectOwnership {

    /** Why an acquisition was refused. Nothing was changed. */
    public enum Refusal {
        /** Another live session holds the operation's advisory lock: in progress elsewhere. */
        OPERATION_BUSY,
        /** A token is recorded: owned elsewhere, or left by a former owner. */
        ALREADY_OWNED,
        /** No {@code installation_state} row, not READY, or bound to another installation or host. */
        INSTALLATION_NOT_READY,
        NO_SUCH_OPERATION,
        /** The own acquisition is known not to have committed, or the refusing condition has passed: may be retried. */
        NOT_ACQUIRED
    }

    /** Outcome of an acquisition. Only {@link Acquired} confers authority. */
    public sealed interface Acquisition {
    }

    public record Acquired(EffectInterval interval) implements Acquisition {
    }

    public record Refused(Refusal reason) implements Acquisition {
    }

    /**
     * T-2: the outcome of the own acquisition is unknown, because {@code backend} was not established absent in time. No
     * authority. If the token was recorded, it stays for recovery.
     */
    public record AcquisitionUndecided(BackendId backend, OwnerToken attempted) implements Acquisition {
    }

    /** Outcome of a release. The interval has ended in every case. */
    public sealed interface Release {
    }

    public record Released() implements Release {
    }

    /** The recorded token was not exactly this interval's; it was left as it was (T-5). */
    public record OwnershipLost() implements Release {
    }

    /** T-2: the outcome of the own release is unknown, because {@code backend} was not established absent in time. */
    public record ReleaseUndecided(BackendId backend) implements Release {
    }

    private enum Settled {
        RECORDED,
        NOT_RECORDED,
        UNDECIDED
    }

    private static final Logger LOG = LoggerFactory.getLogger(EffectOwnership.class);
    private static final String LOCK = "file-operation";
    private static final int RELEASE_ATTEMPTS = 3;
    private static final long POLL_MILLIS = 50;

    private final JdbcClient jdbc;
    private final OwnTransactions transactions;
    private final OperationLocks locks;
    private final FileOperationRepository operations;
    private final Duration backendAbsenceWait;

    /** @param backendAbsenceWait how long T-2 waits for the own attempted backend to be gone before deciding nothing */
    public EffectOwnership(DataSource dataSource, Duration backendAbsenceWait) {
        this.jdbc = JdbcClient.create(dataSource);
        this.transactions = new OwnTransactions(dataSource);
        this.locks = new OperationLocks(dataSource);
        this.operations = new FileOperationRepository(dataSource);
        this.backendAbsenceWait = backendAbsenceWait;
    }

    /**
     * T-1: takes the operation's advisory lock, then records a new token in its own outermost transaction, only if none
     * is recorded and the installation is READY under the owner's binding. Returns {@link Acquired} only once that
     * transaction is known to have committed.
     *
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     */
    public Acquisition acquire(UUID operationId, EffectOwner owner) {
        return scheduled(operationId, owner, () -> { });
    }

    /**
     * T-1 for an operation this writer creates: inserts it (with its first history event) and records the token in the
     * same transaction. If the token cannot be recorded, the operation does not exist either.
     *
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     */
    public Acquisition acquireInserting(NewOperation operation, String detail, EffectOwner owner) {
        return scheduled(operation.operationId(), owner, () -> operations.insert(operation, detail));
    }

    private Acquisition scheduled(UUID operationId, EffectOwner owner, Runnable insertion) {
        OutermostTransactions.requireOutermost(acquisitionOf(operationId));
        Optional<OperationLocks.Held> advisory = locks.tryLock(LOCK, operationId);
        if (advisory.isEmpty()) {
            return new Refused(Refusal.OPERATION_BUSY);
        }
        boolean kept = false;
        try {
            Acquisition a = acquireUnder(advisory.get(), operationId, owner, insertion);
            kept = a instanceof Acquired;
            return a;
        } finally {
            if (!kept) {
                advisory.get().close();
            }
        }
    }

    /** The transaction of T-1. Its safety does not depend on {@code advisory} being held. */
    Acquisition acquireUnder(OperationLocks.Held advisory, UUID operationId, EffectOwner owner, Runnable insertion) {
        OwnerToken token = owner.newToken();
        try {
            Optional<Refusal> refusal = transactions.execute(acquisitionOf(operationId), status -> {
                insertion.run();
                if (recordToken(operationId, owner.binding(), token)) {
                    return Optional.empty();
                }
                Refusal why = explain(operationId, owner.binding());
                status.setRollbackOnly();
                return Optional.of(why);
            });
            if (refusal.isPresent()) {
                return new Refused(refusal.get());
            }
        } catch (OwnTransactions.CommitUnknown unknown) {
            switch (settle(unknown.backend(), operationId, token)) {
                case RECORDED -> LOG.info("{} is established as committed", acquisitionOf(operationId));
                case NOT_RECORDED -> {
                    return new Refused(Refusal.NOT_ACQUIRED);
                }
                case UNDECIDED -> {
                    LOG.warn("Own token transaction outcome unknown; backend still present: {} of operation {}",
                            unknown.backend(), operationId);
                    return new AcquisitionUndecided(unknown.backend(), token);
                }
            }
        }
        return new Acquired(new EffectInterval(operationId, token, advisory));
    }

    private boolean recordToken(UUID operationId, InstallationBinding binding, OwnerToken token) {
        return token.bind(jdbc.sql("UPDATE gas.file_operation SET " + OwnerToken.SET_THIS
                        + " WHERE operation_id = :op AND " + OwnerToken.IS_FREE + """
                         AND EXISTS (SELECT 1 FROM gas.installation_state s
                                      WHERE s.mode = 'READY' AND s.installation_id = :installation
                                        AND s.host_id = :boundHost)
                        """))
                .param("op", operationId).param("installation", binding.installationId())
                .param("boundHost", binding.hostId()).update() == 1;
    }

    /** Which condition refused, read afterwards: a report, never a basis for authority. */
    private Refusal explain(UUID operationId, InstallationBinding binding) {
        List<Boolean> free = jdbc.sql("SELECT " + OwnerToken.IS_FREE + " FROM gas.file_operation WHERE operation_id = :op")
                .param("op", operationId).query(Boolean.class).list();
        if (free.isEmpty()) {
            return Refusal.NO_SUCH_OPERATION;
        }
        if (!free.get(0)) {
            return Refusal.ALREADY_OWNED;
        }
        boolean ready = jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM gas.installation_state s
                                WHERE s.mode = 'READY' AND s.installation_id = :installation AND s.host_id = :boundHost)
                """).param("installation", binding.installationId()).param("boundHost", binding.hostId())
                .query(Boolean.class).single();
        return ready ? Refusal.NOT_ACQUIRED : Refusal.INSTALLATION_NOT_READY;
    }

    /**
     * T-4: ends the interval, clearing the token in its own outermost transaction, only if exactly this interval's
     * complete token is recorded. The caller must have finished every effect of the interval (contract s.5.1 (a)-(b));
     * condition (c), no transaction with an unknown outcome, is enforced here. From this call on the interval allows no
     * further effect. If the call throws, the token was not cleared by it, and the owner may call it again or
     * {@link EffectInterval#leaveForRecovery() leave the interval for recovery}.
     *
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     * @throws EffectInterval.IntervalNotUsable before any SQL, from another thread or for a stopped or ended interval
     */
    public Release release(EffectInterval interval) {
        String operation = "the ownership release of operation " + interval.operationId();
        OutermostTransactions.requireOutermost(operation);
        interval.beginRelease();
        for (int attempt = 1; ; attempt++) {
            try {
                boolean cleared = transactions.execute(operation, status -> interval.token().bind(jdbc.sql(
                                "UPDATE gas.file_operation SET " + OwnerToken.SET_FREE + " WHERE operation_id = :op AND "
                                        + OwnerToken.IS_THIS))
                        .param("op", interval.operationId()).update() == 1);
                interval.end();
                return cleared ? new Released() : new OwnershipLost();
            } catch (OwnTransactions.CommitUnknown unknown) {
                switch (settle(unknown.backend(), interval.operationId(), interval.token())) {
                    case NOT_RECORDED -> {
                        interval.end();
                        return new Released();
                    }
                    case UNDECIDED -> {
                        LOG.warn("Own token transaction outcome unknown; backend still present: {} of operation {}",
                                unknown.backend(), interval.operationId());
                        interval.end();
                        return new ReleaseUndecided(unknown.backend());
                    }
                    case RECORDED -> {
                        // Known not committed: retry (T-2).
                        if (attempt == RELEASE_ATTEMPTS) {
                            throw unknown;
                        }
                    }
                }
            }
        }
    }

    /**
     * T-2: once the exact attempted backend is absent, its transaction has ended, and the row says how. Until then, or
     * if that cannot be established in time, nothing is decided. No backend is ever signalled.
     */
    private Settled settle(BackendId attempted, UUID operationId, OwnerToken token) {
        long start = System.nanoTime();
        while (true) {
            try {
                if (!present(attempted)) {
                    return recorded(operationId, token) ? Settled.RECORDED : Settled.NOT_RECORDED;
                }
            } catch (DataAccessException e) {
                LOG.warn("Could not observe backend {}: {}", attempted, e.getMessage());
            }
            if (System.nanoTime() - start >= backendAbsenceWait.toNanos()) {
                return Settled.UNDECIDED;
            }
            try {
                TimeUnit.MILLISECONDS.sleep(POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Settled.UNDECIDED;
            }
        }
    }

    /** A row whose start time this role may not see could be the attempted backend, so it counts as present. */
    private boolean present(BackendId b) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM pg_stat_activity
                                WHERE pid = :pid AND (backend_start = CAST(:start AS timestamptz) OR backend_start IS NULL))
                """).param("pid", b.pid()).param("start", b.startedAt().atOffset(ZoneOffset.UTC))
                .query(Boolean.class).single();
    }

    private boolean recorded(UUID operationId, OwnerToken token) {
        return token.bind(jdbc.sql("SELECT EXISTS (SELECT 1 FROM gas.file_operation WHERE operation_id = :op AND "
                + OwnerToken.IS_THIS + ")")).param("op", operationId).query(Boolean.class).single();
    }

    private static String acquisitionOf(UUID operationId) {
        return "the ownership acquisition of operation " + operationId;
    }
}
