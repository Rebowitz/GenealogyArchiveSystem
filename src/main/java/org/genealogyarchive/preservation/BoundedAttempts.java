package org.genealogyarchive.preservation;

import org.genealogyarchive.preservation.OperationEffects.ChangedException;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;

import java.util.function.Supplier;

/**
 * Bounded repetition of an administrative or closing step whose basis changed (owner decision OD-2, D4-46 Assignment 85). Only
 * {@link ChangedException}, which stands for an established complete rollback, is answered by another attempt. An unknown
 * COMMIT outcome, lost ownership or a failed change of storage is never repeated, so an attempt changes no storage.
 */
final class BoundedAttempts {

    static final int LIMIT = 3;

    private BoundedAttempts() {
    }

    /**
     * @param attempt finds out everything it relies on itself, each time
     * @throws RefusedException if the last attempt was abandoned too; nothing was changed
     */
    static <T> T run(String what, Supplier<T> attempt) {
        ChangedException last = null;
        for (int i = 0; i < LIMIT; i++) {
            try {
                return attempt.get();
            } catch (ChangedException e) {
                last = e;
            }
        }
        RefusedException pending = new RefusedException("What " + what + " depends on changed during each of " + LIMIT
                + " attempts; nothing was changed and it is still pending");
        pending.initCause(last);
        throw pending;
    }
}
