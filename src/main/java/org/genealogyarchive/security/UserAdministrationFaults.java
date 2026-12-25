package org.genealogyarchive.security;

import java.util.UUID;

/**
 * Test seam at named points of user administration (Gate C increment C3, LP-14b), like {@code GroupingFaults}.
 * Production uses {@link #NONE}. A test implementation pauses at a point to schedule a concurrent actor, or throws to
 * roll the transaction back. Reaching a point has no effect on the operation.
 */
public interface UserAdministrationFaults {

    enum Point {
        /** {@code update}: the user-administration key is granted; no other statement has run in the transaction. */
        KEY_HELD,
        /** {@code update}: the target is updated and its history recorded; the transaction is not yet committed. */
        BEFORE_UPDATE_COMMIT,
        /**
         * {@code resetPassword} or {@code changeOwnPassword}: the password is updated (the target row is held); the
         * history is not yet recorded.
         */
        PASSWORD_UPDATED
    }

    UserAdministrationFaults NONE = (point, userId) -> { };

    /** Reached at {@code point} for the target user. */
    void reach(Point point, UUID userId);
}
