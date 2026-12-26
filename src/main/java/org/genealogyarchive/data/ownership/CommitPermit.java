package org.genealogyarchive.data.ownership;

/** Whether the transactions of {@link OwnTransactions} may start their work and commit (finding 66-01). */
interface CommitPermit {

    /** For transactions that are always permitted: releases, and C4 used by itself. */
    CommitPermit ALWAYS = new CommitPermit() {
        @Override
        public void requirePermitted(String operation) {
        }

        @Override
        public Runnable decideCommit(String operation, Runnable cutConnection) {
            return () -> { };
        }
    };

    /** Throws if {@code operation} may not start its work. */
    void requirePermitted(String operation);

    /**
     * Decides, immediately before COMMIT is requested, that it may be. Throws if it may not; COMMIT is then never requested.
     *
     * @param cutConnection closes the transaction's connection without waiting. Called if the permission ends while the
     *                      COMMIT is under way: a COMMIT not yet sent can then no longer be sent
     * @return to be run once the COMMIT call has ended; {@code cutConnection} is not called after that
     */
    Runnable decideCommit(String operation, Runnable cutConnection);
}
