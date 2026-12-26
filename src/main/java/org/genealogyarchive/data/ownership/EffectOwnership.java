package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.OutermostTransactions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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

    private final DataSource dataSource;
    private final JdbcClient jdbc;
    private final OwnTransactions acquisitions;
    private final OwnTransactions releases;
    private final OperationLocks locks;
    private final FileOperationRepository operations;
    private final Duration backendAbsenceWait;

    /**
     * @param backendAbsenceWait the T-2 bound: how long, from an unconfirmed COMMIT, the own attempted backend may take to
     *                           be established absent and the row read. After it, nothing is decided.
     */
    public EffectOwnership(DataSource dataSource, Duration backendAbsenceWait) {
        this(dataSource, backendAbsenceWait, CommitPermit.ALWAYS);
    }

    /**
     * @param permit see {@link CommitPermit}: an acquisition it refuses is not committed, so neither the token nor an
     *               inserted operation is recorded. Releases are never subject to it.
     */
    EffectOwnership(DataSource dataSource, Duration backendAbsenceWait, CommitPermit permit) {
        this.dataSource = dataSource;
        this.jdbc = JdbcClient.create(dataSource);
        this.acquisitions = new OwnTransactions(dataSource, permit);
        this.releases = new OwnTransactions(dataSource, CommitPermit.ALWAYS);
        this.locks = new OperationLocks(dataSource);
        this.operations = new FileOperationRepository(dataSource);
        this.backendAbsenceWait = backendAbsenceWait;
    }

    /**
     * T-1: takes the operation's advisory lock, then records a new token in its own outermost transaction, only if none
     * is recorded and the installation is READY under the owner's binding. Returns {@link Acquired} only once that
     * transaction is known to have committed. The transaction runs in the database session holding the advisory lock, so
     * it cannot commit once that lock is lost. After the commit the token alone carries the ownership: losing the
     * advisory lock then does not end the interval. If the call throws, no token was recorded.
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
        Optional<OperationLocks.SessionHeld> advisory = locks.tryLockSession(LOCK, operationId);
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

    /**
     * The transaction of T-1, in the session of {@code advisory}. That a token has one owner rests on the compare-and-set
     * alone, not on which lock {@code advisory} is.
     */
    Acquisition acquireUnder(OperationLocks.SessionHeld advisory, UUID operationId, EffectOwner owner, Runnable insertion) {
        OwnerToken token = owner.newToken();
        try {
            Optional<Refusal> refusal = acquisitions.executeHolding(advisory, acquisitionOf(operationId), status -> {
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
                boolean cleared = releases.execute(operation, status -> interval.token().bind(jdbc.sql(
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
     * T-2: once the exact attempted backend is absent, its transaction has ended, and the row says how. One monotonic
     * deadline covers everything this needs: obtaining connections, each query and the pauses between them (finding
     * 62-02). If both facts are not established before it, nothing is decided, even if the backend ends right after.
     *
     * <p>The observation runs on a helper thread, because obtaining a connection cannot be bounded otherwise. The helper
     * only reads, and runs no effect transaction (T-3 sequencing); this thread alone decides. Once it has stopped
     * waiting, whatever the helper still finds is discarded. No backend is ever signalled.
     */
    private Settled settle(BackendId attempted, UUID operationId, OwnerToken token) {
        long deadline = System.nanoTime() + backendAbsenceWait.toNanos();
        FutureTask<Settled> observation = new FutureTask<>(() -> observe(attempted, operationId, token, deadline));
        Thread.ofPlatform().daemon().name("gas-own-outcome-" + operationId).start(observation);
        try {
            return observation.get(Math.max(0, remaining(deadline)), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            return Settled.UNDECIDED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Settled.UNDECIDED;
        } catch (ExecutionException e) {
            LOG.warn("Could not observe backend {}", attempted, e.getCause());
            return Settled.UNDECIDED;
        } finally {
            observation.cancel(true);
        }
    }

    /** Polls until the outcome is established or the deadline has passed. A finding completed after it does not count. */
    private Settled observe(BackendId attempted, UUID operationId, OwnerToken token, long deadline) {
        while (remaining(deadline) > 0) {
            try (Connection c = dataSource.getConnection()) {
                if (!boundNetworkWait(c, deadline)) {
                    return Settled.UNDECIDED;
                }
                c.setAutoCommit(true); // each query must see the current state
                JdbcClient observer = JdbcClient.create(new SingleConnectionDataSource(c, true));
                if (!present(observer, attempted)) {
                    if (!boundNetworkWait(c, deadline)) {
                        return Settled.UNDECIDED;
                    }
                    Settled outcome = recorded(observer, operationId, token) ? Settled.RECORDED : Settled.NOT_RECORDED;
                    return remaining(deadline) > 0 ? outcome : Settled.UNDECIDED;
                }
            } catch (SQLException | DataAccessException e) {
                LOG.warn("Could not observe backend {}: {}", attempted, e.getMessage());
            }
            try {
                TimeUnit.NANOSECONDS.sleep(Math.min(TimeUnit.MILLISECONDS.toNanos(POLL_MILLIS), remaining(deadline)));
            } catch (InterruptedException e) {
                return Settled.UNDECIDED;
            }
        }
        return Settled.UNDECIDED;
    }

    private static long remaining(long deadline) {
        return deadline - System.nanoTime();
    }

    /** Lets no read on {@code c} outlast the deadline, so an abandoned helper ends too. False if it has passed. */
    private static boolean boundNetworkWait(Connection c, long deadline) throws SQLException {
        long left = remaining(deadline);
        if (left <= 0) {
            return false;
        }
        // 0 would mean no limit.
        c.setNetworkTimeout(Runnable::run, Math.clamp(TimeUnit.NANOSECONDS.toMillis(left), 1, Integer.MAX_VALUE));
        return true;
    }

    /** A row whose start time this role may not see could be the attempted backend, so it counts as present. */
    private static boolean present(JdbcClient observer, BackendId b) {
        return observer.sql("""
                SELECT EXISTS (SELECT 1 FROM pg_stat_activity
                                WHERE pid = :pid AND (backend_start = CAST(:start AS timestamptz) OR backend_start IS NULL))
                """).param("pid", b.pid()).param("start", b.startedAt().atOffset(ZoneOffset.UTC))
                .query(Boolean.class).single();
    }

    private static boolean recorded(JdbcClient observer, UUID operationId, OwnerToken token) {
        return token.bind(observer.sql("SELECT EXISTS (SELECT 1 FROM gas.file_operation WHERE operation_id = :op AND "
                + OwnerToken.IS_THIS + ")")).param("op", operationId).query(Boolean.class).single();
    }

    private static String acquisitionOf(UUID operationId) {
        return "the ownership acquisition of operation " + operationId;
    }
}
