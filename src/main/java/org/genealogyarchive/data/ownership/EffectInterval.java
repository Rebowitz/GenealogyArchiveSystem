package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.OperationLocks;

import java.util.UUID;

/**
 * One open effect interval (contract s.5.1): the committed ownership of one {@code file_operation}, held by the thread
 * that acquired it. Only {@link EffectOwnership} creates one, and only after the token's COMMIT is established.
 *
 * <p>Only the owning thread may use it: for effect-dependent transactions ({@link EffectTransactions}) and to end it.
 * Helper threads may perform filesystem work only. An interval that lost its ownership, or that has a transaction whose
 * outcome is unknown, is stopped for good: it allows no further transaction and no release, and its token (if still
 * recorded) stays for recovery. The interval also carries the operation's advisory lock, which only schedules work
 * among live sessions and is no evidence of ownership.
 */
public final class EffectInterval {

    /** The interval cannot be used this way; nothing was done. */
    public static final class IntervalNotUsable extends IllegalStateException {
        IntervalNotUsable(String message) {
            super(message);
        }
    }

    enum State {
        OPEN,
        /** The owner began T-4: no further effect, the release may still have to be retried. */
        RELEASING,
        OWNERSHIP_LOST,
        OUTCOME_UNKNOWN,
        ENDED
    }

    private final UUID operationId;
    private final OwnerToken token;
    private final OperationLocks.Held advisoryLock;
    private final Thread owner = Thread.currentThread();
    private State state = State.OPEN;

    EffectInterval(UUID operationId, OwnerToken token, OperationLocks.Held advisoryLock) {
        this.operationId = operationId;
        this.token = token;
        this.advisoryLock = advisoryLock;
    }

    public UUID operationId() {
        return operationId;
    }

    public OwnerToken token() {
        return token;
    }

    /**
     * Gives the interval up without releasing the token, which stays recorded for recovery (contract s.5.1 (b)). Only
     * the advisory lock is released. For an interval that is stopped, or whose effects cannot be completed.
     */
    public void leaveForRecovery() {
        requireOwningThread("leaving the interval for recovery");
        if (state != State.ENDED) {
            end();
        }
    }

    void requireOpen(String operation) {
        requireOwningThread(operation);
        if (state != State.OPEN) {
            throw notUsable(operation);
        }
    }

    void beginRelease() {
        requireOwningThread("the release");
        if (state != State.OPEN && state != State.RELEASING) {
            throw notUsable("the release");
        }
        state = State.RELEASING;
    }

    /** Stops the interval permanently. */
    void stop(State reason) {
        state = reason;
    }

    void end() {
        state = State.ENDED;
        advisoryLock.close();
    }

    private void requireOwningThread(String operation) {
        if (Thread.currentThread() != owner) {
            throw new IntervalNotUsable("Refused: " + operation + " on operation " + operationId
                    + " was not called by the thread that owns its interval; nothing was done");
        }
    }

    private IntervalNotUsable notUsable(String operation) {
        return new IntervalNotUsable("Refused: " + operation + " on operation " + operationId + ", whose interval is "
                + state + "; nothing was done");
    }
}
