package org.genealogyarchive.data;

import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.function.Consumer;

/**
 * Outermost-transaction execution (Architecture C contract s.5.4 "Outermost transactions" and the s.5.4.1 terminal
 * rule; Gate C increment C1). An operation run through this class starts and commits its own transaction, and is
 * refused before any SQL or other effect when the calling thread is already inside a transaction, has transaction
 * synchronization active, or has a transactional resource bound. It never joins, suspends or otherwise works around
 * an enclosing transaction: propagation is the default {@code REQUIRED}, and the check makes "required" always mean
 * "new".
 *
 * <p>Because a thread with no transaction holds no transaction-scoped row or advisory lock, a passed check also
 * establishes that the operation is taken with no prior lock in the global order ({@link LockSequence} tracks only
 * inside a synchronized transaction). Session-scoped advisory locks held on other connections are scheduling
 * locks outside that order and are not detected here; the C1 call paths take none before their guarded operation.
 */
public final class OutermostTransactions {

    /** A guarded operation was invoked inside an active transaction; nothing was executed. */
    public static final class NestedTransactionRefused extends IllegalStateException {
        NestedTransactionRefused(String operation) {
            super(operation + " must run in its own outermost transaction and was refused because a transaction is "
                    + "already active on this thread; nothing was done");
        }
    }

    private final TransactionTemplate tx;

    public OutermostTransactions(DataSource dataSource) {
        this.tx = Transactions.template(dataSource);
    }

    /**
     * As {@link #OutermostTransactions(DataSource)}, with the caller's template, for an operation whose transaction
     * needs explicit settings (the C3 user-administration update sets READ COMMITTED). Propagation must stay
     * {@code REQUIRED}; the outermost check is unchanged.
     */
    public OutermostTransactions(TransactionTemplate template) {
        if (template.getPropagationBehavior() != TransactionTemplate.PROPAGATION_REQUIRED) {
            throw new IllegalArgumentException("An outermost transaction template must use PROPAGATION_REQUIRED");
        }
        this.tx = template;
    }

    /**
     * Refuses, before any effect, when a transaction or transaction synchronization is active on this thread.
     *
     * @param operation what the caller was about to do, for the refusal message
     * @throws NestedTransactionRefused if the thread is not outside every transaction
     */
    public static void requireOutermost(String operation) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.getResourceMap().isEmpty()) {
            throw new NestedTransactionRefused(operation);
        }
    }

    /** Runs {@code action} in a new outermost transaction that commits on return, after {@link #requireOutermost}. */
    public <T> T execute(String operation, TransactionCallback<T> action) {
        requireOutermost(operation);
        return tx.execute(status -> {
            requireNew(operation, status);
            return action.doInTransaction(status);
        });
    }

    /** As {@link #execute}, without a result. */
    public void executeWithoutResult(String operation, Consumer<TransactionStatus> action) {
        requireOutermost(operation);
        tx.executeWithoutResult(status -> {
            requireNew(operation, status);
            action.accept(status);
        });
    }

    private static void requireNew(String operation, TransactionStatus status) {
        if (!status.isNewTransaction()) {
            // Unreachable after requireOutermost; kept so a joined transaction can never run the action.
            throw new NestedTransactionRefused(operation);
        }
    }
}
