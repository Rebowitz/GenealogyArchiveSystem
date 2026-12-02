package gateb.app;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * TEST-ONLY per-transaction acquisition and statement timeline (plan §5.8 evidence rule (b); F-O, §12.1). Wraps a
 * DataSource and appends, for every connection it hands out, one tab-separated line per event to a file:
 * {@code monoNs, thread, conn, EVENT, text}, where EVENT is {@code BEGIN} (autocommit off), {@code COMMIT},
 * {@code ROLLBACK}, or {@code EXEC} (the statement text followed by {@code ||} and its bound parameters in order). It
 * changes nothing it forwards. Parameter values are the application's own (operation and interval IDs, states); no
 * credential passes through statement parameters.
 */
public final class SqlTimeline implements DataSource {

    private final DataSource target;
    private final Path file;
    private final AtomicLong connections = new AtomicLong();

    public SqlTimeline(DataSource target, Path file) {
        this.target = target;
        this.file = file;
    }

    synchronized void write(long conn, String event, String text) {
        String line = System.nanoTime() + "\t" + Thread.currentThread().getName() + "\t" + conn + "\t" + event + "\t"
                + (text == null ? "" : text.replace('\n', ' ').replace('\t', ' ').replaceAll(" +", " ").strip()) + "\n";
        try {
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("timeline write failed", e);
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
        long id = connections.incrementAndGet();
        InvocationHandler h = (proxy, m, args) -> {
            switch (m.getName()) {
                case "setAutoCommit" -> {
                    if (Boolean.FALSE.equals(args[0])) {
                        write(id, "BEGIN", null);
                    }
                }
                case "commit" -> write(id, "COMMIT", null);
                case "rollback" -> write(id, "ROLLBACK", null);
                default -> { }
            }
            Object r = invoke(c, m, args);
            if (r instanceof PreparedStatement ps && args != null && args.length > 0 && args[0] instanceof String sql) {
                return prepared(id, ps, sql);
            }
            if (r instanceof Statement s && !(r instanceof PreparedStatement)) {
                return plain(id, s);
            }
            return r;
        };
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, h);
    }

    private PreparedStatement prepared(long conn, PreparedStatement ps, String sql) {
        Map<Integer, Object> params = new TreeMap<>();
        InvocationHandler h = (proxy, m, args) -> {
            String n = m.getName();
            if (n.startsWith("set") && args != null && args.length >= 2 && args[0] instanceof Integer i) {
                params.put(i, args[1]);
            } else if (n.equals("clearParameters")) {
                params.clear();
            } else if (n.startsWith("execute") && (args == null || args.length == 0)) {
                write(conn, "EXEC", sql + " || " + params.values());
            }
            return invoke(ps, m, args);
        };
        return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                new Class<?>[] {PreparedStatement.class}, h);
    }

    private Statement plain(long conn, Statement s) {
        InvocationHandler h = (proxy, m, args) -> {
            if (m.getName().startsWith("execute") && args != null && args.length > 0 && args[0] instanceof String sql) {
                write(conn, "EXEC", sql + " || []");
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
