package gateb.app;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * TEST-ONLY (F-T, F-O, §12.1 instrumentation). A DataSource wrapper that records, per calling thread while recording
 * is on, the text of every SQL statement prepared or executed through connections it hands out, with the backend it
 * went to when known. Used to show that a refused token transaction issued <b>no SQL at all</b>, and to capture
 * per-transaction statement sequences. It changes nothing it forwards.
 */
public final class RecordingDataSource implements DataSource {

    public record Sql(long monoNs, String method, String text) {
    }

    private final DataSource target;
    private final ThreadLocal<List<Sql>> recording = new ThreadLocal<>();

    public RecordingDataSource(DataSource target) {
        this.target = target;
    }

    public void start() {
        recording.set(Collections.synchronizedList(new ArrayList<>()));
    }

    public List<Sql> stop() {
        List<Sql> r = recording.get();
        recording.remove();
        return r == null ? List.of() : List.copyOf(r);
    }

    private void note(String method, String sql) {
        List<Sql> r = recording.get();
        if (r != null) {
            r.add(new Sql(System.nanoTime(), method, sql));
        }
    }

    @Override
    public Connection getConnection() throws SQLException {
        return wrap(target.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return wrap(target.getConnection(username, password));
    }

    private Connection wrap(Connection c) {
        note("getConnection", null);
        InvocationHandler h = (proxy, m, args) -> {
            if (args != null && args.length > 0 && args[0] instanceof String sql
                    && (m.getName().startsWith("prepare") || m.getName().equals("nativeSQL"))) {
                note(m.getName(), sql);
            }
            Object r = invoke(c, m, args);
            if (r instanceof Statement s && !(r instanceof java.sql.PreparedStatement)) {
                return wrapStatement(s);
            }
            return r;
        };
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, h);
    }

    private Statement wrapStatement(Statement s) {
        InvocationHandler h = (proxy, m, args) -> {
            if (args != null && args.length > 0 && args[0] instanceof String sql
                    && (m.getName().startsWith("execute") || m.getName().equals("addBatch"))) {
                note(m.getName(), sql);
            }
            return invoke(s, m, args);
        };
        return (Statement) Proxy.newProxyInstance(Statement.class.getClassLoader(), new Class<?>[] {Statement.class}, h);
    }

    private static Object invoke(Object target, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return target.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        target.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        target.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return target.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return target.getParentLogger();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        return target.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return target.isWrapperFor(iface);
    }
}
