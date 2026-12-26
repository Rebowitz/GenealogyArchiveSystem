package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectLifecycle.Registration;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.Release;
import org.genealogyarchive.data.ownership.EffectTransactions.LockedOperations;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Operation ownership under the runtime identity of this process: {@link EffectOwnership} and {@link EffectTransactions},
 * unchanged, behind {@link EffectLifecycle}. This is the only class that may call them ({@code ArchitectureTest}).
 *
 * <p>After an identity mismatch (OD-4) no interval starts and no effect transaction runs or commits. What remains possible
 * for an open interval is to end it: {@link #release} if all its effects are finished, otherwise {@link #withdraw}, which
 * keeps the token for recovery. Development only (D4-51): no product code creates one.
 */
public final class AdmittedEffects {

    private final EffectLifecycle lifecycle;
    private final EffectOwnership ownership;
    private final EffectTransactions transactions;
    private final Map<EffectInterval, Registration> open = new ConcurrentHashMap<>();

    public AdmittedEffects(EffectLifecycle lifecycle, EffectOwnership ownership, EffectTransactions transactions) {
        this.lifecycle = lifecycle;
        this.ownership = ownership;
        this.transactions = transactions;
    }

    /**
     * {@link EffectOwnership#acquire}, for the admitted identity only.
     *
     * @throws EffectsStoppedException if the identity is not admitted, or a mismatch was found meanwhile; a token recorded
     *                                 in that case has been released again or stays for recovery
     */
    public Acquisition acquire(UUID operationId, EffectOwner owner) {
        return start("starting work on operation " + operationId, owner, () -> ownership.acquire(operationId, owner));
    }

    /** {@link EffectOwnership#acquireInserting}, as {@link #acquire}. */
    public Acquisition acquireInserting(NewOperation operation, String detail, EffectOwner owner) {
        return start("creating operation " + operation.operationId(), owner,
                () -> ownership.acquireInserting(operation, detail, owner));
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
                    lifecycle.requireNotStopped(purpose);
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
     * {@link EffectTransactions#run}, unless a mismatch is known when it starts or when its work is done; then it is refused
     * or rolled back.
     */
    public <T> T run(String operation, Collection<EffectInterval> intervals, Function<LockedOperations, T> work) {
        lifecycle.requireNotStopped(operation);
        intervals.forEach(this::requireOpenHere);
        return transactions.run(operation, intervals, locked -> {
            T result = work.apply(locked);
            lifecycle.requireNotStopped(operation);
            return result;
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
