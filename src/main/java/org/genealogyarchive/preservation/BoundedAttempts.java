package org.genealogyarchive.preservation;

import org.genealogyarchive.preservation.OperationEffects.ChangedException;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;

/**
 * Bounded repetition of an administrative or closing step whose basis changed (owner decision OD-2, D4-46 Assignment 85). Only
 * {@link ChangedException}, which stands for an established complete rollback, is answered by another attempt. An unknown
 * COMMIT outcome, lost ownership or a failed change of storage is never repeated, so an attempt changes no storage.
 *
 * <p>Evidence lives no longer than the attempt that gathered it (finding 86-01). Ownership keeps other governed work away, but
 * it does not show that an object, its absence or the volume is still as it was. An attempt that rests on something physical
 * therefore examines it itself, and compares it once more under the locks of its transaction ({@link Presence.Probe#sameAs}).
 */
final class BoundedAttempts {

    static final int LIMIT = 3;

    private BoundedAttempts() {
    }

    @FunctionalInterface
    interface Attempt<T, X extends Exception> {
        T run() throws X;
    }

    /**
     * @param attempt finds out everything it relies on itself, each time, physical evidence included
     * @throws RefusedException if the last attempt was abandoned too; no attempt recorded anything
     */
    static <T, X extends Exception> T run(String what, Attempt<T, X> attempt) throws X {
        ChangedException last = null;
        for (int i = 0; i < LIMIT; i++) {
            try {
                return attempt.run();
            } catch (ChangedException e) {
                last = e;
            }
        }
        RefusedException pending = new RefusedException("What " + what + " depends on changed during each of " + LIMIT
                + " attempts; none of them recorded anything and it is still pending");
        pending.initCause(last);
        throw pending;
    }
}
