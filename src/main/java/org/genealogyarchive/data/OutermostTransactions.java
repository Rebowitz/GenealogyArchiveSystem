package org.genealogyarchive.data;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.function.Supplier;

/**
 * TEST-ONLY Gate B prototype (D4-37 AU-3; feasibility branch {@code phase-4-gate-b-feasibility} only; never merged).
 * <p>
 * Outermost-transaction guard for the token transactions T-1, T-4 and T-6 (Architecture C contract §5.4 "Outermost
 * transactions"; plan §5.9 F-T). The accepted {@link Transactions} helper is an ordinary Spring
 * {@code TransactionTemplate} with PROPAGATION_REQUIRED, which would silently <b>join</b> an enclosing transaction and
 * defer the token's durability. This guard <b>refuses before any SQL</b> when the calling thread already has:
 * <ul>
 *   <li>an actual Spring-managed transaction ({@code isActualTransactionActive});</li>
 *   <li>active transaction synchronization (any enclosing template, even one that has not yet opened a connection);
 *       or</li>
 *   <li>a connection bound to this data source on the thread ({@code hasResource}).</li>
 * </ul>
 * Otherwise it runs the work in a new transaction of its own (PROPAGATION_REQUIRES_NEW is not used, because it would
 * suspend, not refuse, an enclosing transaction). The F-T proof decides whether this enforces outermost ownership on
 * the prototype paths; nothing here claims it.
 */
public final class OutermostTransactions {

    /** Raised before any SQL when a token transaction would not be outermost. */
    public static final class NotOutermostException extends IllegalStateException {
        public NotOutermostException(String what) {
            super(what + " must run as an outermost transaction, but the calling thread already has a transaction"
                    + " or a bound connection; refused before any SQL (contract §5.4, T-1/T-4/T-6)");
        }
    }

    private final DataSource dataSource;
    private final TransactionTemplate template;

    public OutermostTransactions(DataSource dataSource) {
        this.dataSource = dataSource;
        this.template = Transactions.template(dataSource);
        this.template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    /** Refuses unless the calling thread holds no transaction, synchronization or bound connection. */
    public void requireOutermost(String what) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isSynchronizationActive()
                || TransactionSynchronizationManager.hasResource(dataSource)) {
            throw new NotOutermostException(what);
        }
    }

    /** Runs {@code work} as its own outermost transaction, or refuses before any SQL. */
    public <T> T run(String what, Supplier<T> work) {
        requireOutermost(what);
        return template.execute(status -> work.get());
    }
}
