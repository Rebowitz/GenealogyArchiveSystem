package org.genealogyarchive.migration;

import org.genealogyarchive.data.ContaminatedConnections;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The connections of one migration run (GAS-P4-040). Flyway ends its transactions itself: if a rollback fails it only logs
 * that and then restores auto-commit, which JDBC defines to commit whatever is still open. Flyway reaches the database
 * only through the connections it gets here, so the run is stopped here instead:
 * <ul>
 * <li>Once COMMIT, ROLLBACK or a change of auto-commit has failed, how the transaction ended is not established. That
 * connection is closed and excluded from the pool, whether or not closing it succeeds, and accepts no further call. No
 * further connection is given out, so the run cannot continue or repeat anything ({@link #unresolved()}).</li>
 * <li>Auto-commit is never restored over an open transaction: that is rolled back first.</li>
 * <li>A connection on which anything failed is not returned to the pool, because it may still hold Flyway's session
 * lock.</li>
 * </ul>
 * Neither closing nor excluding a connection says how its transaction ended, or that its database session has.
 */
final class MigrationConnections extends DelegatingDataSource implements AutoCloseable {

    private final List<Guarded> opened = new ArrayList<>();
    private Throwable unresolved;
    private final List<Connection> undecided = new ArrayList<>();

    MigrationConnections(DataSource dataSource) {
        super(dataSource);
    }

    /** The first failure to end a transaction, if there was one. */
    Optional<Throwable> unresolved() {
        return Optional.ofNullable(unresolved);
    }

    /** The connections, as the DataSource gave them out and closed since, on which a transaction could not be ended. */
    List<Connection> undecided() {
        return List.copyOf(undecided);
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (unresolved != null) {
            throw refused();
        }
        Guarded guarded = new Guarded(super.getConnection());
        opened.add(guarded);
        return guarded.connection;
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        throw new SQLException("Migrations use the configured database account only");
    }

    /** Ends the run: a connection Flyway did not close is not used again. */
    @Override
    public void close() {
        opened.forEach(Guarded::discard);
    }

    private static SQLException refused() {
        return new SQLException("How a migration transaction ended is not established; the migration run has stopped", "08003");
    }

    private final class Guarded {
        private final Connection real;
        private final Connection connection;
        private boolean failed;
        private boolean gone;

        private Guarded(Connection real) {
            this.real = real;
            this.connection = proxy(Connection.class, this::onConnection);
        }

        private Object onConnection(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "isClosed" -> {
                    return gone || real.isClosed();
                }
                case "close" -> {
                    release();
                    return null;
                }
                case "abort" -> {
                    discard();
                    return null;
                }
                case "commit", "rollback", "setAutoCommit" -> {
                    return end(method, args);
                }
                default -> {
                    return child(call(real, method, args));
                }
            }
        }

        private Object end(Method method, Object[] args) throws Throwable {
            requireUsable();
            try {
                if (method.getName().equals("setAutoCommit") && (boolean) args[0]) {
                    rollBackWhatIsOpen();
                }
                return invoke(real, method, args);
            } catch (Throwable e) {
                stop(e);
                throw e;
            }
        }

        private void release() throws SQLException {
            if (failed) {
                discard();
            }
            if (gone) {
                return;
            }
            try {
                rollBackWhatIsOpen();
            } catch (SQLException | RuntimeException | Error e) {
                stop(e);
                throw e;
            }
            gone = true;
            real.close();
        }

        private void rollBackWhatIsOpen() throws SQLException {
            if (!real.getAutoCommit()) {
                real.rollback(); // without effect if nothing is open
            }
        }

        private void stop(Throwable e) {
            if (unresolved == null) {
                unresolved = e;
            }
            undecided.add(real);
            discard();
        }

        private void discard() {
            if (!gone) {
                gone = true;
                ContaminatedConnections.close(real);
                ContaminatedConnections.exclude(getTargetDataSource(), real);
            }
        }

        /** What leads back to the connection leads to this one, and is refused together with it. */
        private Object child(Object result) {
            if (result instanceof CallableStatement s) {
                return child(CallableStatement.class, s);
            } else if (result instanceof PreparedStatement s) {
                return child(PreparedStatement.class, s);
            } else if (result instanceof Statement s) {
                return child(Statement.class, s);
            } else if (result instanceof DatabaseMetaData m) {
                return child(DatabaseMetaData.class, m);
            }
            return result;
        }

        private <T> T child(Class<T> type, T target) {
            return proxy(type, (proxy, method, args) -> switch (method.getName()) {
                case "getConnection" -> connection;
                case "close" -> gone ? null : call(target, method, args);
                default -> call(target, method, args);
            });
        }

        private Object call(Object target, Method method, Object[] args) throws Throwable {
            requireUsable();
            try {
                return invoke(target, method, args);
            } catch (Throwable e) {
                failed = true;
                throw e;
            }
        }

        private void requireUsable() throws SQLException {
            if (gone) {
                throw unresolved != null ? refused() : new SQLException("The connection is closed", "08003");
            }
        }
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(MigrationConnections.class.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "migration " + type.getSimpleName();
                    default -> handler.invoke(proxy, method, args);
                }));
    }
}
