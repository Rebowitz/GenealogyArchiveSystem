package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ContainedTransactionManager;
import org.genealogyarchive.data.ContaminatedConnections;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.OutermostTransactions;
import org.postgresql.util.PSQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Outermost READ COMMITTED transactions whose COMMIT outcome is never guessed (contract s.5.4 T-2). Each one first
 * records its own backend {@code (pid, backend_start)}, in memory and in the log. If COMMIT was requested and anything
 * but its success or its rejection by the server came back, the transaction ends with {@link CommitUnknown}, whatever the
 * error says (Spring, for one, reports such a transaction as rolled back), and its connection is aborted rather than
 * returned for reuse. An error before COMMIT was requested is an ordinary rollback and propagates unchanged, and so does a
 * rejection.
 *
 * <p>A rejection is the server's own ERROR reply to the COMMIT, for example from a deferred constraint. PostgreSQL then has
 * aborted the transaction: it has no ERROR to report once the commit is recorded. Everything else stays unknown: an error
 * the driver raised itself, a lost connection, and the FATAL or PANIC with which a backend ends.
 *
 * <p>Whether COMMIT is requested at all is decided by the {@link CommitPermit}, immediately before the request, after the
 * action and every callback before the commit (finding 66-01 and the OD-4 supplement). If it refuses by throwing, COMMIT is
 * never requested: the transaction rolls back and the exception propagates. If it does not, this one transaction is
 * committed, whatever happens meanwhile, and settled as it ended.
 *
 * <p>COMMIT is requested nowhere else; in particular, {@link ContainedTransactionManager} sees to it that restoring
 * auto-commit commits nothing. Closing a connection is cleanup; no outcome depends on its success.
 */
final class OwnTransactions {

    /** COMMIT was requested and its outcome was not received. */
    static final class CommitUnknown extends RuntimeException {
        private final transient BackendId backend;
        /** Null unless it was asked for. */
        private final String transaction;

        private CommitUnknown(String operation, BackendId backend, String transaction, Throwable cause) {
            super("The COMMIT outcome of " + operation + " is unknown (" + backend + ")", cause);
            this.backend = backend;
            this.transaction = transaction;
        }

        /** The server's 64-bit number of the transaction, if it was noted before COMMIT was requested. */
        Optional<String> transaction() {
            return Optional.ofNullable(transaction);
        }

        BackendId backend() {
            return backend;
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(OwnTransactions.class);

    private final DataSource dataSource;
    private final CommitPermit permit;
    private final boolean numbered;
    private final JdbcClient jdbc;
    private final TransactionTemplate readCommitted;
    private final OutermostTransactions outermost;

    OwnTransactions(DataSource dataSource, CommitPermit permit) {
        this(dataSource, permit, false);
    }

    /** @param numbered whether each transaction notes its number at the server, by which its outcome can be asked for later */
    OwnTransactions(DataSource dataSource, CommitPermit permit, boolean numbered) {
        this.numbered = numbered;
        this.dataSource = dataSource;
        this.permit = permit;
        this.jdbc = JdbcClient.create(dataSource);
        // Explicit, whatever the pool or server default: after a row-lock wait the predicate must be evaluated again
        // on the current row version (theorem A).
        this.readCommitted = new TransactionTemplate(new PermittedCommits(dataSource));
        readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.outermost = new OutermostTransactions(readCommitted);
    }

    /**
     * Runs {@code action} in its own outermost transaction and commits, unless the action marked it for rollback.
     *
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     * @throws CommitUnknown if COMMIT was requested and not confirmed
     */
    <T> T execute(String operation, TransactionCallback<T> action) {
        return attempt(operation, body -> outermost.execute(operation, body), action);
    }

    /**
     * As {@link #execute}, but in the database session that holds {@code lock}, which is verified there before
     * {@code action} (finding 62-01). The session keeps the lock until it ends, and its end rolls the transaction back
     * before another session can take the lock, so the transaction commits only while the lock is held.
     *
     * @param lock taken from the same DataSource
     * @throws OutermostTransactions.NestedTransactionRefused before any SQL, if a transaction is active
     * @throws CommitUnknown if COMMIT was requested and not confirmed
     */
    <T> T executeHolding(OperationLocks.SessionHeld lock, String operation, TransactionCallback<T> action) {
        OutermostTransactions.requireOutermost(operation);
        return attempt(operation, body -> {
            AtomicReference<T> result = new AtomicReference<>();
            lock.inLockSession(() -> result.set(readCommitted.execute(body)));
            return result.get();
        }, status -> {
            lock.requireHeld();
            return action.doInTransaction(status);
        });
    }

    private <T> T attempt(String operation, Function<TransactionCallback<T>, T> transaction, TransactionCallback<T> action) {
        Attempt attempt = new Attempt(operation);
        try {
            return transaction.apply(status -> {
                attempt.backend = ownBackend();
                attempt.connection = ((ConnectionHolder) TransactionSynchronizationManager.getResource(dataSource)).getConnection();
                TransactionSynchronizationManager.registerSynchronization(attempt);
                LOG.info("{} runs in database backend {}", operation, attempt.backend);
                permit.requirePermitted(operation);
                T result = action.doInTransaction(status);
                if (numbered && !status.isRollbackOnly()) {
                    attempt.transaction = jdbc.sql("SELECT pg_current_xact_id()::text").query(String.class).single();
                }
                attempt.commitRequested = !status.isRollbackOnly();
                return result;
            });
        } catch (RuntimeException | Error e) {
            if (attempt.rejected) {
                LOG.warn("The server rejected the COMMIT of {}; it is rolled back; backend {}", operation, attempt.backend, e);
                throw e;
            }
            if (attempt.commitRequested) {
                LOG.warn("The COMMIT outcome of {} is unknown; backend {}", operation, attempt.backend, e);
                throw new CommitUnknown(operation, attempt.backend, attempt.transaction, e);
            }
            throw e;
        }
    }

    /** @param failure of the JDBC COMMIT itself. The severity is compared as sent; a localized one is not recognized. */
    private static boolean rejectedByServer(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof PSQLException e) {
                return e.getServerErrorMessage() != null && "ERROR".equals(e.getServerErrorMessage().getSeverity());
            }
        }
        return false;
    }

    private BackendId ownBackend() {
        return jdbc.sql("SELECT pid, backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()")
                .query((rs, n) -> new BackendId(rs.getInt(1), rs.getObject(2, OffsetDateTime.class).toInstant())).single();
    }

    /** Asks {@link #permit} as the last thing before the JDBC COMMIT; nothing the caller supplies runs in between. */
    private final class PermittedCommits extends ContainedTransactionManager {
        private PermittedCommits(DataSource dataSource) {
            super(dataSource);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            Attempt attempt = (Attempt) TransactionSynchronizationManager.getSynchronizations().stream()
                    .filter(Attempt.class::isInstance).findFirst().orElseThrow();
            try {
                permit.requirePermitted(attempt.operation); // the final commitment authorization
            } catch (RuntimeException | Error refused) {
                attempt.commitRequested = false; // and never will be: this is a known rollback
                throw refused;
            }
            try {
                super.doCommit(status);
            } catch (RuntimeException e) {
                attempt.rejected = rejectedByServer(e);
                throw e;
            }
        }
    }

    private static final class Attempt implements TransactionSynchronization {
        private final String operation;
        private BackendId backend;
        private Connection connection;
        private String transaction;
        private boolean commitRequested;
        private boolean rejected;

        private Attempt(String operation) {
            this.operation = operation;
        }

        /** Runs before the connection goes back to the pool. */
        @Override
        public void afterCompletion(int status) {
            if (commitRequested && status != STATUS_COMMITTED) {
                // If this fails, the backend stays present, and nothing is decided from it.
                ContaminatedConnections.close(connection);
            }
        }
    }
}
