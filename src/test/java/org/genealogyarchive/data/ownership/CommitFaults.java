package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Test-only: connections whose COMMIT ends as {@code plan} says, asked on the connection just before it. */
final class CommitFaults extends DelegatingDataSource {

    enum Fault {
        NONE,
        /** The server commits; the answer is lost and the session ends. */
        ACKNOWLEDGMENT_LOST,
        /** The request never arrives; the session ends. */
        REQUEST_LOST,
        /** The request does not arrive, and the server keeps the session with its open transaction. */
        REQUEST_LOST_SESSION_REMAINS
    }

    private final Function<Connection, Fault> plan;
    final List<Connection> remaining = new CopyOnWriteArrayList<>();
    /** Set: no connection is given out. */
    volatile boolean unreachable;

    CommitFaults(DataSource real, Function<Connection, Fault> plan) {
        super(real);
        this.plan = plan;
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (unreachable) {
            throw lost();
        }
        Connection real = super.getConnection();
        boolean[] cut = {false};
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Connection.class}, (p, m, args) -> {
            if (cut[0] && !m.getName().equals("isClosed")) {
                if (m.getName().equals("close") || m.getName().equals("abort")) {
                    if (!remaining.contains(real)) {
                        real.close();
                    }
                    return null;
                }
                throw lost();
            }
            if (m.getName().equals("commit")) {
                Fault fault = plan.apply(real);
                if (fault != Fault.NONE) {
                    if (fault == Fault.ACKNOWLEDGMENT_LOST) {
                        real.commit();
                    }
                    cut[0] = true;
                    if (fault == Fault.REQUEST_LOST_SESSION_REMAINS) {
                        remaining.add(real);
                    } else {
                        // Also takes it out of the pool.
                        real.abort(Runnable::run);
                    }
                    throw lost();
                }
            }
            try {
                return m.invoke(real, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }

    private static SQLException lost() {
        return new SQLException("synthetic connection loss", "08006");
    }
}
