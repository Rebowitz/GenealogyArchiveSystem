package org.genealogyarchive.data.ownership;

/**
 * Whether a transaction of {@link OwnTransactions} may start its work, and whether it may commit (OD-4 supplement, D4-46
 * Assignment 69).
 *
 * <p>The last call, made after the work and every callback before the commit, is the <b>final commitment
 * authorization</b>. If it returns, exactly the transaction that asked may be committed, once, on its own connection. The
 * authorization is no object that could be kept, passed on or used again, and it covers no further statement. A mismatch
 * recorded afterwards does not revoke it.
 */
@FunctionalInterface
interface CommitPermit {

    /** For transactions that are always permitted: releases, and C4 used by itself. */
    CommitPermit ALWAYS = operation -> { };

    /** Throws if {@code operation} may not start its work or, at the last call, may not commit. */
    void requirePermitted(String operation);
}
