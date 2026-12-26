package org.genealogyarchive.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.datasource.JdbcTransactionObjectSupport;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Spring's transaction manager, except that ending a transaction never commits by accident (finding 66-01 and
 * GAS-P4-038). After every transaction Spring restores auto-commit, which JDBC defines to commit whatever is still open on
 * the connection, for example because the rollback failed. So that is rolled back first; if it cannot be, the connection is
 * closed; and if that fails too, it is contaminated: no one uses it again, neither Spring nor the operation lock it may
 * belong to nor the pool ({@link ContaminatedConnections}).
 *
 * <p>This is cleanup. It changes no outcome: a failed COMMIT or ROLLBACK is reported as Spring reports it, and neither
 * closing nor excluding a connection says how its transaction ended. Every transaction manager of this archive is one of
 * these.
 */
public class ContainedTransactionManager extends JdbcTransactionManager {

    private static final Logger LOG = LoggerFactory.getLogger(ContainedTransactionManager.class);

    public ContainedTransactionManager(DataSource dataSource) {
        super(dataSource);
    }

    /**
     * A transaction is still open here if neither COMMIT nor ROLLBACK got through, or if a callback after completion used
     * the connection.
     */
    @Override
    protected final void doCleanupAfterCompletion(Object transaction) {
        JdbcTransactionObjectSupport tx = (JdbcTransactionObjectSupport) transaction;
        ConnectionHolder owner = tx.getConnectionHolder();
        Connection connection = owner.getConnection();
        try {
            connection.rollback(); // without effect if nothing is open
        } catch (SQLException | RuntimeException | Error e) {
            if (!ContaminatedConnections.close(connection)) {
                LOG.error("A connection could be neither rolled back nor closed; it is not used again", e);
                contain(tx, owner, connection);
            }
        }
        super.doCleanupAfterCompletion(transaction);
    }

    private void contain(JdbcTransactionObjectSupport tx, ConnectionHolder owner, Connection connection) {
        DataSource dataSource = obtainDataSource();
        ConnectionHolder none = new ConnectionHolder(NO_CONNECTION);
        tx.setConnectionHolder(none);
        // An operation lock keeps its connection bound to the thread after the transaction. Whatever runs there next must
        // not find it, nor take the ended transaction for one it can join.
        if (TransactionSynchronizationManager.getResource(dataSource) == owner) {
            TransactionSynchronizationManager.unbindResource(dataSource);
            TransactionSynchronizationManager.bindResource(dataSource, none);
        }
        if (owner instanceof OperationLocks.LockSession lock) {
            lock.contaminate();
        }
        ContaminatedConnections.exclude(dataSource, connection);
    }

    /** Takes the place of a connection that must not be touched any more: it can be closed, and does nothing else. */
    private static final Connection NO_CONNECTION = (Connection) Proxy.newProxyInstance(
            ContainedTransactionManager.class.getClassLoader(), new Class<?>[] {Connection.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "close" -> null;
                case "isClosed" -> true;
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "no connection";
                default -> throw new SQLException("The connection is in an unknown state and is not used again", "08003");
            });
}
