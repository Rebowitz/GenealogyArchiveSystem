package org.genealogyarchive.data;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.pool.ProxyConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Pooled connections that must never be used again: whether their transaction was rolled back, or their session ended or
 * released its locks, is not established (finding 66-01, D4-46 Assignment 71). Anything still pending on such a
 * connection would be committed by whoever next enables auto-commit on it, and closing the checkout can put it back in
 * the pool even if the pool's own rollback fails.
 *
 * <p>The rule is therefore that its holder makes <b>no further call</b> on it, not even {@code close()}. The pool lends no
 * checkout that was not returned, so this alone excludes it (quarantine), at the price of one connection of capacity.
 * {@link #exclude} also asks the pool to evict the entry, which restores that capacity. Neither says that the database
 * session has ended.
 */
public final class ContaminatedConnections {

    private static final Logger LOG = LoggerFactory.getLogger(ContaminatedConnections.class);

    private ContaminatedConnections() {
    }

    /** Ends the database session of {@code connection}, whatever its state. False if that failed. */
    public static boolean close(Connection connection) {
        try {
            connection.abort(Runnable::run);
            return true;
        } catch (SQLException | RuntimeException | Error e) {
            LOG.warn("Could not close a connection", e);
            return false;
        }
    }

    /**
     * To be called once the caller has made sure that it will not touch {@code connection} again. Never throws for a
     * failed eviction: the connection then stays checked out for good.
     *
     * @param dataSource the one {@code connection} was obtained from
     */
    public static void exclude(DataSource dataSource, Connection connection) {
        try {
            // The pool ignores a connection that is not its own checkout, for example one wrapped by something else.
            if (connection instanceof ProxyConnection && dataSource.isWrapperFor(HikariDataSource.class)) {
                dataSource.unwrap(HikariDataSource.class).evictConnection(connection);
                LOG.error("A connection in an unknown state is not used again; its eviction from the pool was requested");
                return;
            }
        } catch (SQLException | RuntimeException e) {
            LOG.warn("Could not evict a connection from the pool", e);
        }
        LOG.error("A connection in an unknown state is not used again; it stays checked out until this process ends");
    }
}
