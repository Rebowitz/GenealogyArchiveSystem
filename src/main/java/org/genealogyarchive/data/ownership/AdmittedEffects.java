package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks.LockingSession;
import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectLifecycle.Registration;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.Created;
import org.genealogyarchive.data.ownership.EffectOwnership.Creation;
import org.genealogyarchive.data.ownership.EffectOwnership.Release;
import org.genealogyarchive.data.ownership.EffectTransactions.LockedOperations;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Operation ownership under the runtime identity of this process: {@link EffectOwnership} and {@link EffectTransactions}
 * behind {@link EffectLifecycle}. This is the only class that may call them ({@code ArchitectureTest}).
 *
 * <p>After an identity mismatch (OD-4 and its supplement) no interval starts, and no acquisition or effect transaction
 * starts its work or is authorized to commit: what is pending rolls back. A transaction whose commit was authorized before
 * the mismatch may still commit, even if COMMIT is only sent afterwards. Several such transactions can be outstanding. Each
 * is settled as it really ended, under a registration that keeps the process and its fence, and gives no further
 * authority. What remains possible for an open interval is to end it: {@link #release} if all its effects are finished,
 * otherwise {@link #withdraw}, which keeps the token for recovery. Development only (D4-51): no product code creates one.
 */
public final class AdmittedEffects {

    private final EffectLifecycle lifecycle;
    private final EffectOwnership ownership;
    private final EffectTransactions transactions;
    private final FormerOwnerExclusion exclusion;
    private final Map<EffectInterval, Registration> open = new ConcurrentHashMap<>();

    /** @param backendAbsenceWait see {@link EffectOwnership#EffectOwnership(DataSource, Duration)} */
    public AdmittedEffects(EffectLifecycle lifecycle, DataSource dataSource, Duration backendAbsenceWait) {
        this(lifecycle, dataSource, backendAbsenceWait, FormerOwnerExclusion.NONE);
    }

    /**
     * With established outcomes (GAS-P4-045): if the COMMIT of an effect transaction is not confirmed, the server is asked for up to
     * {@code backendAbsenceWait} what became of it. Only what it does not answer stays unknown.
     */
    public static AdmittedEffects establishingOutcomes(EffectLifecycle lifecycle, DataSource dataSource, Duration backendAbsenceWait) {
        return new AdmittedEffects(lifecycle, dataSource, backendAbsenceWait, FormerOwnerExclusion.NONE, backendAbsenceWait);
    }

    /** @param exclusion what a reclaim may rely on; see {@link EffectOwnership#reclaim} */
    AdmittedEffects(EffectLifecycle lifecycle, DataSource dataSource, Duration backendAbsenceWait,
                    FormerOwnerExclusion exclusion) {
        this(lifecycle, dataSource, backendAbsenceWait, exclusion, Duration.ZERO);
    }

    private AdmittedEffects(EffectLifecycle lifecycle, DataSource dataSource, Duration backendAbsenceWait,
                            FormerOwnerExclusion exclusion, Duration settlementWait) {
        this.exclusion = exclusion;
        this.lifecycle = lifecycle;
        CommitPermit permit = lifecycle::requireNotStopped;
        this.ownership = new EffectOwnership(dataSource, backendAbsenceWait, permit);
        this.transactions = new EffectTransactions(dataSource, permit, settlementWait);
    }

    /**
     * {@link EffectOwnership#acquire}, for the admitted identity only.
     *
     * @throws EffectsStoppedException if the identity is not admitted, or a mismatch was found meanwhile. If the
     *                                 acquisition had committed by then, the message says so: its token has been
     *                                 released again or stays for recovery, and an operation it inserted remains, with
     *                                 its history; otherwise nothing was recorded
     */
    public Acquisition acquire(UUID operationId, EffectOwner owner) {
        return acquire(session(), operationId, owner);
    }

    /** The same, with the advisory lock in {@code session}, which holds one connection for all its intervals (finding 90-01). */
    public Acquisition acquire(LockingSession session, UUID operationId, EffectOwner owner) {
        return start("starting work on operation " + operationId, owner, () -> ownership.acquire(session, operationId, owner));
    }

    /** {@link EffectOwnership#session}: for the operations that one piece of work covers. */
    public LockingSession session() {
        return ownership.session();
    }

    /** {@link EffectOwnership#reclaim}, as {@link #acquire}. */
    public Acquisition reclaim(UUID operationId, EffectOwner owner) {
        return reclaim(session(), operationId, owner);
    }

    /** The same, with the advisory lock in {@code session}. */
    public Acquisition reclaim(LockingSession session, UUID operationId, EffectOwner owner) {
        return start("taking over operation " + operationId, owner,
                () -> ownership.reclaim(session, operationId, owner, exclusion));
    }

    /**
     * {@link EffectOwnership#create}, refused or rolled back as {@link #run} is. If a mismatch is found after the COMMIT, the
     * transaction remains in effect, as for {@link #acquireInserting}.
     */
    public <T> Created<T> create(LockingSession session, String what, Collection<EffectInterval> participants,
                                 UUID operationId, EffectOwner owner, BiFunction<LockedOperations, Creation, T> work) {
        participants.forEach(this::requireOpenHere);
        AtomicReference<Created<T>> created = new AtomicReference<>();
        start(what, owner, () -> {
            created.set(ownership.create(session, what, participants, operationId, owner, transactions, (locked, creation) -> {
                lifecycle.requireNotStopped(what);
                return work.apply(locked, creation);
            }));
            return new Acquired(created.get().interval());
        });
        return created.get();
    }

    /** {@link EffectOwnership#acquireInserting}, as {@link #acquire}. */
    public Acquisition acquireInserting(NewOperation operation, String detail, EffectOwner owner) {
        return acquireInserting(session(), operation, detail, owner);
    }

    /** The same, with the advisory lock in {@code session}. */
    public Acquisition acquireInserting(LockingSession session, NewOperation operation, String detail, EffectOwner owner) {
        return start("creating operation " + operation.operationId(), owner,
                () -> ownership.acquireInserting(session, operation, detail, owner));
    }

    private Acquisition start(String purpose, EffectOwner owner, Supplier<Acquisition> acquisition) {
        Registration registration = lifecycle.start(purpose);
        boolean kept = false;
        try {
            requireAdmitted(owner, registration.admitted());
            Acquisition result = acquisition.get();
            if (result instanceof Acquired a) {
                if (lifecycle.stopped()) {
                    handBack(a.interval());
                    lifecycle.requireNotStopped(purpose + " (the acquisition had committed; its token was released again or"
                            + " stays for recovery)");
                }
                open.put(a.interval(), registration);
                kept = true;
            }
            return result;
        } finally {
            if (!kept) {
                registration.close();
            }
        }
    }

    private static void requireAdmitted(EffectOwner owner, Admitted admitted) {
        if (!owner.binding().installationId().equals(admitted.installationId())
                || !owner.binding().hostId().equals(admitted.hostId())
                || !owner.identity().toString().equals(admitted.processIdentity())) {
            throw new IllegalArgumentException("Refused: the owner is not the admitted identity of this process");
        }
    }

    /** The interval was never given to the caller, so it has no effect to finish. */
    private void handBack(EffectInterval interval) {
        try {
            ownership.release(interval);
        } catch (RuntimeException e) {
            interval.leaveForRecovery();
        }
    }

    /**
     * {@link EffectTransactions#run}, refused or rolled back if a mismatch is known when it starts, once its operation rows
     * are locked, or at its final commitment authorization.
     */
    public <T> T run(String operation, Collection<EffectInterval> intervals, Function<LockedOperations, T> work) {
        lifecycle.requireNotStopped(operation);
        intervals.forEach(this::requireOpenHere);
        return transactions.run(operation, intervals, locked -> {
            lifecycle.requireNotStopped(operation); // waiting for the rows may have taken long
            return work.apply(locked);
        });
    }

    /** {@link EffectOwnership#release}. If it throws, the interval is still open here. */
    public Release release(EffectInterval interval) {
        requireOpenHere(interval);
        Release result = ownership.release(interval);
        open.remove(interval).close();
        return result;
    }

    /** {@link EffectInterval#leaveForRecovery}: ends the interval and keeps its token. */
    public void withdraw(EffectInterval interval) {
        requireOpenHere(interval);
        interval.leaveForRecovery();
        open.remove(interval).close();
    }

    private void requireOpenHere(EffectInterval interval) {
        if (!open.containsKey(interval)) {
            throw new EffectInterval.IntervalNotUsable("Refused: the interval of operation " + interval.operationId()
                    + " is not open here");
        }
    }
}
