package org.genealogyarchive.data;

import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Mutual exclusion for processing one file operation (or one content), so the ingest job, a
 * recovery pass and an Administrator retry never act on the same operation at the same time.
 * <p>
 * Uses a PostgreSQL session-level advisory lock held on a dedicated connection for the duration of
 * the work. If the worker process dies, PostgreSQL drops the connection and the lock with it, so
 * crash recovery is never blocked. Straightforward and proportionate: no lock tables, no leases to
 * expire, no distributed coordination.
 */
public final class OperationLocks {

    private final DataSource dataSource;

    public OperationLocks(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** A held lock; closing it releases the lock and returns the connection. */
    public interface Held extends AutoCloseable {
        @Override
        void close();
    }

    /** The advisory-lock key text for an operation or content; the same key in session and transaction locks. */
    public static String key(String namespace, UUID id) {
        return namespace + ":" + id;
    }

    /** SQL expression turning a key text parameter into the advisory-lock key. */
    public static final String KEY_SQL = "hashtextextended(?, 7340)";

    /**
     * Class of the reserved <b>two-int4</b> advisory keys. Every key above, and {@code KEY_SQL}, is a single-bigint
     * key; PostgreSQL keeps the two-int4 form in a separate key space, so a reserved pair never collides with a hashed
     * operation, content or session key. Future two-int4 callers must not use a reserved pair.
     */
    public static final int RESERVED_KEY_CLASS = 7340;

    /**
     * Reserved pair (7340, 1): <b>user administration</b> (owner decision OD-1, D-LP-9(a), GAS-P4-003; Gate C
     * increment C3). Taken only by {@code UserService.update} as {@code pg_advisory_xact_lock(7340, 1)}: transaction
     * scoped, <b>blocking</b> (the archive's only blocking advisory acquisition), and the first statement of a new
     * outermost READ COMMITTED transaction. See {@code AppUserRepository.lockUserAdministration}.
     */
    public static final int USER_ADMINISTRATION_KEY = 1;

    /** Result of {@link #tryLockAll}: either every lock is held (on one connection), or the first busy id. */
    public record AllOrBusy(Optional<Held> held, Optional<UUID> busy) {
    }

    /**
     * Tries to take the locks of all {@code ids} without waiting, holding them together on ONE pooled
     * connection however many there are (GAS-P2 pool exhaustion: one connection per lock let a handful of
     * idle repairs exhaust the pool). If any is busy, none is kept.
     */
    public AllOrBusy tryLockAll(String namespace, java.util.Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return new AllOrBusy(Optional.of(() -> { }), Optional.empty());
        }
        Connection c = null;
        java.util.List<String> taken = new java.util.ArrayList<>();
        try {
            c = dataSource.getConnection();
            c.setAutoCommit(true);
            for (UUID id : ids) {
                String key = key(namespace, id);
                if (!granted(c, key)) {
                    releaseAll(c, taken);
                    return new AllOrBusy(Optional.empty(), Optional.of(id));
                }
                taken.add(key);
            }
            Connection held = c;
            java.util.List<String> keys = java.util.List.copyOf(taken);
            return new AllOrBusy(Optional.of(() -> releaseAll(held, keys)), Optional.empty());
        } catch (SQLException e) {
            // Its earlier locks are held, and the last one may be.
            discard(c);
            throw new IllegalStateException("Could not take operation locks: " + e.getMessage(), e);
        } catch (RuntimeException | Error e) {
            discard(c);
            throw e;
        }
    }

    private void releaseAll(Connection c, java.util.List<String> keys) {
        try {
            for (String key : keys) {
                try (PreparedStatement ps = c.prepareStatement("SELECT pg_advisory_unlock(" + KEY_SQL + ")")) {
                    ps.setString(1, key);
                    ps.execute();
                }
            }
            closeQuietly(c);
        } catch (SQLException e) {
            discard(c);
        }
    }

    /**
     * Never returns a connection that may still hold a lock to the pool: ends the database session, which releases the
     * lock, and excludes the connection whether or not that succeeded.
     */
    private void discard(Connection c) {
        if (c == null) {
            return;
        }
        ContaminatedConnections.close(c);
        ContaminatedConnections.exclude(dataSource, c);
    }

    /**
     * Tries to take the lock for {@code id} without waiting.
     *
     * @return the held lock, or empty if another process holds it
     */
    public Optional<Held> tryLock(String namespace, UUID id) {
        String key = key(namespace, id);
        Connection c = acquire(null, key);
        return c == null ? Optional.empty() : Optional.of(() -> release(c, key));
    }

    /**
     * A held lock whose own database session also carries the work that the lock authorizes (finding 55-01: grouping
     * startup authority). A session-level advisory lock excludes other live sessions only while the session holding it
     * lives; the application thread does not learn that the session was lost. Work run through {@link #inLockSession}
     * therefore runs in that very session, so it can commit only while the lock is held: if the session ends, the lock
     * is released and any transaction in progress in it is rolled back by PostgreSQL, before any other session can take
     * the lock.
     */
    public interface SessionHeld extends Held {

        /**
         * Runs {@code work} with this lock's connection bound as the calling thread's connection of this class's
         * DataSource, so a transaction {@code work} begins through a transaction manager over that same DataSource
         * (and the repositories over it) runs in the session holding the lock. Refused before any effect if the thread
         * is already in a transaction or has a connection of that DataSource bound. The connection is unbound
         * afterwards and stays with the lock until {@link #close()}. If the work leaves it contaminated (see
         * {@link LockSession}), it is not used again: this method then refuses, and {@link #close()} does nothing, so
         * the lock is released only when the database session ends.
         */
        void inLockSession(Runnable work);

        /**
         * Inside a transaction begun in {@link #inLockSession}: verifies on the database that the session running the
         * transaction is this lock's session and holds the lock now. Because that session keeps the lock until it ends,
         * and its end rolls the transaction back, the lock then stays held until the transaction ends.
         *
         * @throws LockNotHeld if not
         */
        void requireHeld();
    }

    /**
     * The lock's connection as {@link SessionHeld#inLockSession} binds it. The lock owns the connection and would use it
     * again after the transaction, so a transaction manager that cannot establish how its transaction ended reports it
     * here (finding 66-01, D4-46 Assignment 71).
     */
    public static final class LockSession extends ConnectionHolder {
        private boolean contaminated;

        private LockSession(Connection connection) {
            super(connection);
        }

        /** The lock will not touch the connection again. Permanent. The caller excludes it from the pool. */
        public void contaminate() {
            contaminated = true;
        }
    }

    /** The work was not running in a transaction of the session holding the lock, or that session does not hold it. */
    public static final class LockNotHeld extends IllegalStateException {
        LockNotHeld(String key) {
            super("The operation lock " + key + " is not held by the database session of this transaction; nothing was done");
        }
    }

    /**
     * Like {@link #tryLock}, but the returned lock can also run transactions in its own database session (see
     * {@link SessionHeld}). Taken, held and released exactly as {@link #tryLock}.
     *
     * @return the held lock, or empty if another process holds it
     */
    public Optional<SessionHeld> tryLockSession(String namespace, UUID id) {
        return session().tryLock(namespace, id);
    }

    /** Starts empty: it takes a connection with its first lock and returns it with its last one. */
    public LockingSession session() {
        return new LockingSession();
    }

    /** A connection as {@link LockingSession} holds it. Once unusable, no call is made on it any more. */
    private static final class Checkout {
        private final Connection connection;
        private final Set<String> keys = new HashSet<>();
        private boolean usable = true;

        private Checkout(Connection connection) {
            this.connection = connection;
        }
    }

    /**
     * Any number of {@link SessionHeld} locks held together in one database session, so on <b>one</b> pooled connection
     * (finding 90-01), and released one by one. For use by one thread at a time.
     *
     * <p>If the state of that session is no longer known (a lock request or an unlock without an answer, a contaminated
     * transaction), the connection is excluded as for a single lock, and with it go all locks held in it: their
     * {@link SessionHeld#close()} then does nothing. The next lock is taken in a new session. So a holder must not rely on a
     * lock beyond a transaction in which {@link SessionHeld#requireHeld()} verified it.
     */
    public final class LockingSession {
        /** Null or usable. */
        private Checkout current;

        private LockingSession() {
        }

        /** @return the held lock, or empty if another session holds it or it is already held here */
        public Optional<SessionHeld> tryLock(String namespace, UUID id) {
            String key = key(namespace, id);
            Checkout held = current;
            if (held != null && held.keys.contains(key)) {
                return Optional.empty(); // PostgreSQL would grant it to its own session a second time
            }
            Connection c;
            try {
                c = acquire(held == null ? null : held.connection, key);
            } catch (RuntimeException | Error e) {
                if (held != null) {
                    abandon(held);
                }
                throw e;
            }
            if (c == null) {
                return Optional.empty();
            }
            if (held == null) {
                held = new Checkout(c);
                current = held;
            }
            held.keys.add(key);
            return Optional.of(new Lock(held, key));
        }

        private void abandon(Checkout checkout) {
            checkout.usable = false;
            if (current == checkout) {
                current = null;
            }
        }

        private void unlock(Checkout checkout, String key) {
            if (!checkout.usable || !checkout.keys.remove(key)) {
                return;
            }
            if (checkout.keys.isEmpty()) {
                abandon(checkout);
                release(checkout.connection, key);
                return;
            }
            try {
                unlockOn(checkout.connection, key);
            } catch (SQLException | RuntimeException e) {
                abandon(checkout);
                discard(checkout.connection);
            }
        }

        private final class Lock implements SessionHeld {
            private final Checkout checkout;
            private final String key;

            private Lock(Checkout checkout, String key) {
                this.checkout = checkout;
                this.key = key;
            }

            @Override
            public void inLockSession(Runnable work) {
                if (TransactionSynchronizationManager.isActualTransactionActive()
                        || TransactionSynchronizationManager.isSynchronizationActive()
                        || TransactionSynchronizationManager.hasResource(dataSource)) {
                    throw new IllegalStateException("Work in the session of operation lock " + key
                            + " must begin outside any transaction; nothing was done");
                }
                if (!checkout.usable || !checkout.keys.contains(key)) {
                    throw new IllegalStateException("The session of operation lock " + key
                            + " was given up or is in an unknown state and is not used again; nothing was done");
                }
                LockSession session = new LockSession(checkout.connection);
                TransactionSynchronizationManager.bindResource(dataSource, session);
                try {
                    work.run();
                } finally {
                    TransactionSynchronizationManager.unbindResource(dataSource);
                    if (session.contaminated) {
                        abandon(checkout);
                    } else if (!inAutoCommit(checkout.connection)) {
                        // The transaction manager could not restore what acquire() set: a transaction may still be open.
                        abandon(checkout);
                        ContaminatedConnections.exclude(dataSource, checkout.connection);
                    }
                }
            }

            @Override
            public void requireHeld() {
                Object bound = TransactionSynchronizationManager.getResource(dataSource);
                if (!TransactionSynchronizationManager.isActualTransactionActive()
                        || !(bound instanceof ConnectionHolder h) || h.getConnection() != checkout.connection) {
                    throw new LockNotHeld(key);
                }
                boolean held;
                try (PreparedStatement ps = checkout.connection.prepareStatement("""
                        WITH k AS (SELECT %s AS v)
                        SELECT EXISTS (SELECT 1 FROM pg_locks l, k
                         WHERE l.locktype = 'advisory' AND l.granted AND l.pid = pg_backend_pid() AND l.objsubid = 1
                           AND l.database = (SELECT oid FROM pg_database WHERE datname = current_database())
                           AND l.classid::bigint = ((k.v >> 32) & 4294967295) AND l.objid::bigint = (k.v & 4294967295))
                        """.formatted(KEY_SQL))) {
                    ps.setString(1, key);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        held = rs.getBoolean(1);
                    }
                } catch (SQLException e) {
                    throw new IllegalStateException("Could not verify the operation lock " + key + ": " + e.getMessage(), e);
                }
                if (!held) {
                    throw new LockNotHeld(key);
                }
            }

            @Override
            public void close() {
                unlock(checkout, key);
            }
        }
    }

    /**
     * The connection holding the lock, or null (and no connection taken) if it is busy. If the answer does not arrive, the
     * session may hold the lock all the same (GAS-P4-039): that is no authority, and the connection is not used again.
     *
     * @param held the connection to take it on, or null for one from the pool
     */
    private Connection acquire(Connection held, String key) {
        Connection c = held;
        boolean granted;
        try {
            if (c == null) {
                c = dataSource.getConnection();
                c.setAutoCommit(true);
            }
            granted = granted(c, key);
        } catch (SQLException e) {
            discard(c);
            throw new IllegalStateException("Could not take an operation lock: " + e.getMessage(), e);
        } catch (RuntimeException | Error e) {
            discard(c);
            throw e;
        }
        if (!granted) {
            if (held == null) {
                closeQuietly(c);
            }
            return null;
        }
        return c;
    }

    /** Asks for the lock without waiting. An exception, even one from the server, does not say that it was not taken. */
    private static boolean granted(Connection c, String key) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT pg_try_advisory_lock(" + KEY_SQL + ")")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        }
    }

    private static boolean inAutoCommit(Connection c) {
        try {
            return c.getAutoCommit();
        } catch (SQLException | RuntimeException e) {
            return false;
        }
    }

    private void release(Connection c, String key) {
        try {
            unlockOn(c, key);
            closeQuietly(c);
        } catch (SQLException e) {
            discard(c);
        }
    }

    private static void unlockOn(Connection c, String key) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT pg_advisory_unlock(" + KEY_SQL + ")")) {
            ps.setString(1, key);
            ps.execute();
        }
    }

    private static void closeQuietly(Connection c) {
        if (c != null) {
            try {
                c.close();
            } catch (SQLException e) {
                // nothing further to do
            }
        }
    }
}
