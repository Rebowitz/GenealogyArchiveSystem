package org.genealogyarchive.data;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The global row-lock order (ADR-0012 s.8; clarifications s.5.5.3; Architecture C contract s.4.1). Every explicit row
 * lock on an archival table is announced here, in the repository, immediately before its SQL, and its result is
 * reported immediately after it.
 *
 * <p>The order is a total order over (level, UUID). Rules:
 * <ol>
 *   <li>Locks are requested in non-decreasing level order; levels may be skipped, never reversed.</li>
 *   <li>Within every level, rows are requested in ascending UUID order (PostgreSQL's unsigned byte order).</li>
 *   <li>A row is locked at its final strength the first time: no upgrade, at any level.</li>
 *   <li>A re-lock of a row already held at the same or a weaker strength never waits; it is recorded, skips the
 *       UUID check of its level, and is still rejected after a higher level (it would reveal a mis-ordered path).
 *       A row is always announced at the same level.</li>
 * </ol>
 * The L1 levels are the retained records-domain order (Gate C increment C6, GAS-P4-002): capture session, Files,
 * stored content, worksheet rows, Archival Record, then the explicit catalog corrections, Source before Repository.
 * A worksheet row is named by its File; inserting one is announced at the same place as locking it, because a second
 * insert for that File waits for the first.
 * O (Gate C increment C4, contract s.5.4 T-3) is the complete token-owned set of {@code file_operation} rows of an
 * effect-dependent transaction, before every other level. Only the effect transaction runner of the {@code ownership}
 * package announces it, and no operational path uses that runner yet. The terminal single-operation writers of
 * contract s.5.4.1 hold no other lock and are not announced.
 *
 * <p><b>Requested is not held.</b> A request is {@link Outcome#ATTEMPTED} until its caller reports the result: the
 * statement may still be waiting, or may have failed. Only {@link Outcome#HELD} means that this transaction holds the
 * row. A request that found nothing to lock is {@link Outcome#NOT_HELD}; it still counts for the order, which is about
 * what a path may wait for. While a request is unresolved, its transaction may request nothing else.
 *
 * <p><b>What this class does not see.</b> It knows only what is announced. Locks PostgreSQL takes by itself (foreign
 * keys, unique keys, triggers, ordinary updates) are not observed here, nor are the preservation rows that contract
 * s.4.1 orders by other means. That those waits are safe rests on the contract's ledgers and on the tests against
 * PostgreSQL, not on this guard. In particular Source, Repository, vocabulary and user rows are otherwise referenced
 * only through foreign keys (terminal references), which have no level.
 *
 * <p>The guard ({@code -Dgas.lockOrderGuard=true}, set for every test run) throws on a violation, so a mis-ordered
 * path fails visibly in the test suites (LO-2). Observers receive each transaction's sequence when it completes
 * (LO-1). With neither enabled this class does nothing.
 */
public final class LockSequence {

    /** Lock levels in acquisition order. Persons precede Places within L2. */
    public enum Level {
        O_OPERATION,
        L0_RESTRICTION_OPERATION,
        L1_SESSION,
        L1_FILE,
        L1_CONTENT,
        L1_WORKSHEET,
        L1_RECORD,
        L1_SOURCE,
        L1_REPOSITORY,
        L2_PERSON,
        L2_PLACE,
        L3_MENTION,
        L4_COLLECTIVE,
        L5_IDENTITY_PROPOSAL
    }

    /** Lock strengths, weakest first. {@code UPDATE} also stands for {@code FOR NO KEY UPDATE} and an insert. */
    public enum Mode {
        KEY_SHARE,
        SHARE,
        UPDATE
    }

    /** What is known about a request. */
    public enum Outcome {
        /** Announced; the statement has not reported success (it may be waiting, or have failed). */
        ATTEMPTED,
        /** The statement returned and this transaction holds the row. */
        HELD,
        /** The statement returned without a lock: no such row, or the key belongs to someone else. */
        NOT_HELD
    }

    public record Acquisition(Level level, String table, UUID id, Mode mode, Outcome outcome) {
        /** A lock that is held. */
        public Acquisition(Level level, String table, UUID id, Mode mode) {
            this(level, table, id, mode, Outcome.HELD);
        }

        private Acquisition with(Outcome result) {
            return new Acquisition(level, table, id, mode, result);
        }
    }

    /** A request whose result its caller reports once, straight after the SQL. If the SQL throws, it is not reported. */
    public static final class Attempt {
        private static final Attempt UNTRACKED = new Attempt(null, -1);
        private final Tracker tracker;
        private final int index;

        private Attempt(Tracker tracker, int index) {
            this.tracker = tracker;
            this.index = index;
        }

        /** @param held whether the statement locked (or inserted) the row */
        public void result(boolean held) {
            if (tracker != null) {
                tracker.resolve(index, held ? Outcome.HELD : Outcome.NOT_HELD);
            }
        }
    }

    /** Thrown by the guard when a lock would break the global order. */
    public static final class LockOrderViolation extends IllegalStateException {
        LockOrderViolation(String message) {
            super(message);
        }
    }

    private static final boolean GUARD = Boolean.getBoolean("gas.lockOrderGuard");
    private static final List<Consumer<List<Acquisition>>> OBSERVERS = new CopyOnWriteArrayList<>();

    private LockSequence() {
    }

    /**
     * Announces an explicit row lock about to be requested in the current transaction. The caller reports the result
     * on the returned attempt. Outside a transaction, or with neither the guard nor an observer active, nothing
     * happens.
     */
    public static Attempt acquire(Level level, String table, UUID id, Mode mode) {
        if (!GUARD && OBSERVERS.isEmpty()) {
            return Attempt.UNTRACKED;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return Attempt.UNTRACKED;
        }
        Tracker tracker = (Tracker) TransactionSynchronizationManager.getResource(LockSequence.class);
        if (tracker == null) {
            Tracker created = new Tracker(GUARD);
            TransactionSynchronizationManager.bindResource(LockSequence.class, created);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(LockSequence.class);
                    for (Consumer<List<Acquisition>> o : OBSERVERS) {
                        o.accept(created.acquisitions());
                    }
                }
            });
            tracker = created;
        }
        return tracker.attempt(new Acquisition(level, table, id, mode, Outcome.ATTEMPTED));
    }

    /**
     * With the guard on, refuses unless the current transaction holds the row at least at {@code mode}: for a step
     * that relies on a lock its caller took earlier. Sends no SQL.
     */
    public static void requireHeld(String table, UUID id, Mode mode) {
        if (!GUARD) {
            return;
        }
        Tracker tracker = (Tracker) TransactionSynchronizationManager.getResource(LockSequence.class);
        Mode held = tracker == null ? null : tracker.strongestHeld(table, id);
        if (held == null || held.compareTo(mode) < 0) {
            throw new LockOrderViolation(table + " " + id + " must already be held at " + mode + ", but is "
                    + (held == null ? "not held" : "held at " + held));
        }
    }

    /**
     * Refuses a first acquisition (the D-LP-9(a) user-administration key, Gate C increment C3) when the current
     * transaction has already announced a row lock here. The caller is required to be the first statement of a new
     * outermost transaction, so in a correct path nothing is recorded; this is the guard's own check of that contract.
     *
     * @param operation what the caller was about to acquire, for the message
     * @throws LockOrderViolation if a lock has already been announced in this transaction
     */
    public static void requireNoneAnnounced(String operation) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        Tracker tracker = (Tracker) TransactionSynchronizationManager.getResource(LockSequence.class);
        if (tracker != null && !tracker.acquisitions.isEmpty()) {
            throw new LockOrderViolation(operation + " must be the first lock of its transaction, but "
                    + tracker.acquisitions + " was already announced");
        }
    }

    /** True if the guard is on in this process. */
    public static boolean guardEnabled() {
        return GUARD;
    }

    /** Registers an observer of completed transactions' lock sequences (tests); returns a handle that removes it. */
    public static AutoCloseable observe(Consumer<List<Acquisition>> observer) {
        OBSERVERS.add(observer);
        return () -> OBSERVERS.remove(observer);
    }

    /** One transaction's sequence; checks the rules when {@code guard} is set. */
    public static final class Tracker {

        private final boolean guard;
        private final List<Acquisition> acquisitions = new ArrayList<>();

        public Tracker(boolean guard) {
            this.guard = guard;
        }

        public List<Acquisition> acquisitions() {
            return List.copyOf(acquisitions);
        }

        /** A request that is granted at once. */
        public void acquire(Acquisition a) {
            attempt(a).result(true);
        }

        /** Checks and records a request; it is not held until its result is reported. */
        public Attempt attempt(Acquisition a) {
            if (guard) {
                check(a);
            }
            acquisitions.add(a.with(Outcome.ATTEMPTED));
            return new Attempt(this, acquisitions.size() - 1);
        }

        private void resolve(int index, Outcome outcome) {
            Acquisition a = acquisitions.get(index);
            if (a.outcome() != Outcome.ATTEMPTED) {
                throw new IllegalStateException("The result of " + a + " was already reported");
            }
            acquisitions.set(index, a.with(outcome));
        }

        private void check(Acquisition a) {
            if (acquisitions.isEmpty()) {
                return;
            }
            Level highest = null;
            for (Acquisition h : acquisitions) {
                if (h.outcome() == Outcome.ATTEMPTED) {
                    throw new LockOrderViolation(a.table() + " " + a.id() + " requested while the result of " + h
                            + " is unknown");
                }
                if (h.table().equals(a.table()) && h.id().equals(a.id()) && h.level() != a.level()) {
                    throw new LockOrderViolation(a.table() + " " + a.id() + " announced at " + a.level()
                            + " but first locked at " + h.level());
                }
                if (highest == null || h.level().compareTo(highest) > 0) {
                    highest = h.level();
                }
            }
            Mode held = strongestHeld(a.table(), a.id());
            if (held != null) {
                // Re-lock of a row this transaction already holds. Its strength must not rise at any level: two
                // holders of SHARE upgrading to UPDATE deadlock each other (WP1-R3).
                if (a.mode().compareTo(held) > 0) {
                    throw new LockOrderViolation("Lock upgrade from " + held + " to " + a.mode() + " on " + a.table()
                            + " " + a.id() + ": lock the row at its final strength the first time");
                }
                // A same-strength or weaker re-lock never waits (the row is already held), so it is exempt from
                // the UUID-order check within its level. It is not exempt from the level order: a re-lock below a
                // higher level already held marks a mis-ordered code path and is rejected like a new lock.
                if (a.level().compareTo(highest) < 0) {
                    throw new LockOrderViolation("Re-lock of " + a.table() + " " + a.id() + " at " + a.level()
                            + " after " + highest + " was locked");
                }
                return;
            }
            if (a.level().compareTo(highest) < 0) {
                Acquisition last = acquisitions.get(acquisitions.size() - 1);
                throw new LockOrderViolation("Lock order reversed: " + a.level() + " " + a.table() + " after "
                        + highest + " (" + last.table() + ")");
            }
            if (a.level() == highest) {
                UUID max = null;
                for (Acquisition h : acquisitions) {
                    if (h.level() == highest && (max == null || compareUnsigned(h.id(), max) > 0)) {
                        max = h.id();
                    }
                }
                if (compareUnsigned(a.id(), max) < 0) {
                    throw new LockOrderViolation("Rows of " + a.level() + " locked out of UUID order: " + a.id()
                            + " after " + max);
                }
            }
        }

        /** The strongest mode at which the row is held, or null if it is not. */
        private Mode strongestHeld(String table, UUID id) {
            Mode m = null;
            for (Acquisition h : acquisitions) {
                if (h.outcome() == Outcome.HELD && h.table().equals(table) && h.id().equals(id)
                        && (m == null || h.mode().compareTo(m) > 0)) {
                    m = h.mode();
                }
            }
            return m;
        }
    }

    /** The distinct ids in lock order (PostgreSQL's uuid order). */
    public static SortedSet<UUID> ordered(Collection<UUID> ids) {
        SortedSet<UUID> out = new TreeSet<>(LockSequence::compareUnsigned);
        out.addAll(ids);
        return out;
    }

    /** PostgreSQL's uuid ordering: unsigned, byte by byte (java.util.UUID#compareTo is signed). */
    public static int compareUnsigned(UUID x, UUID y) {
        int c = Long.compareUnsigned(x.getMostSignificantBits(), y.getMostSignificantBits());
        return c != 0 ? c : Long.compareUnsigned(x.getLeastSignificantBits(), y.getLeastSignificantBits());
    }
}
