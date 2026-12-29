package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The database sessions of offline maintenance: its own, which it knows because every connection it uses comes from here, and
 * everyone else's, which it drains (contract s.6.4 M-5, s.10.4).
 *
 * <p><b>What it may end.</b> A session of this installation's runtime role in this database, once the producers are excluded; and
 * a session that maintenance itself recorded. Each is matched by PID and start time in the statement that signals it, and
 * counts as ended only when a later look does not find it. Every other session refuses maintenance and is never signalled:
 * the administrative role could not end it anyway, and it may belong to someone else.
 */
final class MaintenanceSessions extends DelegatingDataSource {

    /** A process of the server itself, for example autovacuum, has no user; a client session always has one. */
    private record Session(BackendId id, int pid, boolean here, String role) {
        @Override
        public String toString() {
            return "PID " + pid + " of role " + role;
        }
    }

    private final Set<BackendId> own = ConcurrentHashMap.newKeySet();
    /** The session of each connection given out, by identity: a closed connection is not asked anything. */
    private final Map<Connection, BackendId> given = Collections.synchronizedMap(new IdentityHashMap<>());
    private final String adminRole;
    private final String runtimeRole;
    private final Consumer<BackendId> opened;
    private final Duration limit;
    private final Duration quiet;

    /**
     * @param opened told of each new session before it is used, so that a later run can recognize one that this run leaves behind
     * @param limit how long to wait for sessions to end
     * @param quiet how long none may appear afterwards; a session that was logging in when the role was closed shows up late
     */
    MaintenanceSessions(DataSource admin, String adminRole, String runtimeRole, Consumer<BackendId> opened, Duration limit,
                        Duration quiet) {
        super(admin);
        this.adminRole = adminRole;
        this.runtimeRole = runtimeRole;
        this.opened = opened;
        this.limit = limit;
        this.quiet = quiet;
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection c = super.getConnection();
        try (var s = c.createStatement();
             var rs = s.executeQuery("SELECT pid, backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()")) {
            rs.next();
            BackendId id = new BackendId(rs.getInt(1), rs.getObject(2, OffsetDateTime.class).toInstant());
            if (!own.contains(id)) {
                opened.accept(id);
                own.add(id);
            }
            given.put(c, id);
            if (!c.getAutoCommit()) {
                c.rollback();
            }
            return c;
        } catch (SQLException | RuntimeException e) {
            try {
                c.close();
            } catch (SQLException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        throw new SQLException("Maintenance uses the administrative account only");
    }

    /** The sessions used so far. */
    Set<BackendId> own() {
        return Set.copyOf(own);
    }

    /** The session of a connection given out here, which may be closed. */
    BackendId of(Connection connection) {
        BackendId id = given.get(connection);
        if (id == null) {
            throw new IllegalArgumentException("Not a connection of this maintenance run");
        }
        return id;
    }

    /** Refuses, without any effect, if the runtime role is in use in another database: closing it would affect that. */
    void requireRuntimeRoleIsOnlyOurs() {
        List<Session> elsewhere = sessions().stream().filter(s -> !s.here && runtimeRole.equals(s.role)).toList();
        if (!elsewhere.isEmpty()) {
            throw new MaintenanceRefused("The runtime role has sessions in another database: " + elsewhere);
        }
    }

    /**
     * M-5. Nothing is signalled if anything is there that may not be ended.
     *
     * @param recorded sessions of earlier maintenance runs
     * @return what was found and ended
     */
    String drain(Set<BackendId> recorded) {
        List<String> ended = new ArrayList<>();
        long deadline = System.nanoTime() + limit.toNanos();
        long quietSince = System.nanoTime();
        while (true) {
            requireNoPreparedTransaction();
            requireRuntimeRoleIsOnlyOurs();
            List<Session> others = others();
            List<Session> foreign = others.stream().filter(s -> !runtimeRole.equals(s.role)
                    && !(adminRole.equals(s.role) && recorded.contains(s.id))).toList();
            if (!foreign.isEmpty()) {
                throw new MaintenanceRefused("Sessions that maintenance may not end are connected to this database: " + foreign);
            }
            if (others.isEmpty()) {
                if (System.nanoTime() - quietSince >= quiet.toNanos()) {
                    return ended.isEmpty() ? "no other session" : "ended " + ended + "; no other session";
                }
            } else {
                if (System.nanoTime() > deadline) {
                    throw new MaintenanceRefused("Sessions did not end: " + others);
                }
                for (Session s : others) {
                    if (terminate(s.id)) {
                        ended.add(s.toString());
                    }
                }
                quietSince = System.nanoTime();
            }
            pause();
        }
    }

    /** Refuses if any session but maintenance's own is connected now, or a transaction is prepared. Ends nothing. */
    void requireAlone() {
        requireNoPreparedTransaction();
        List<Session> others = others();
        if (!others.isEmpty()) {
            throw new MaintenanceRefused("Other sessions are connected to this database: " + others);
        }
    }

    /**
     * Makes sure that a session which attempted one of maintenance's own transactions has ended (s.7.4 step 2), by ending it if
     * it has not. Only then is what the database shows the outcome.
     */
    void confirmEnded(BackendId attempted, String transition, Throwable cause) {
        if (!own.contains(attempted)) {
            throw new IllegalArgumentException("Not a session of this maintenance run: " + attempted);
        }
        try {
            long deadline = System.nanoTime() + limit.toNanos();
            while (present(attempted)) {
                if (System.nanoTime() > deadline) {
                    throw new MaintenanceRefused.Undecided("The session that attempted " + transition + " is still there ("
                            + attempted + "); whether it took effect is not decided", cause);
                }
                terminate(attempted);
                pause();
            }
        } catch (org.springframework.dao.DataAccessException e) {
            e.addSuppressed(cause);
            throw new MaintenanceRefused.Undecided("Whether the session that attempted " + transition
                    + " has ended could not be established (" + attempted + ")", e);
        }
    }

    private void requireNoPreparedTransaction() {
        List<String> prepared = jdbc().sql("SELECT gid || ' of ' || owner FROM pg_prepared_xacts WHERE database = current_database()")
                .query(String.class).list();
        if (!prepared.isEmpty()) {
            throw new MaintenanceRefused("Prepared transactions exist and are never resolved automatically: " + prepared);
        }
    }

    private List<Session> others() {
        return sessions().stream().filter(s -> s.here && !own.contains(s.id)).toList();
    }

    /** Client sessions of this database, and the runtime role's anywhere. A start time this role may not see is null. */
    private List<Session> sessions() {
        // Within a transaction the server otherwise repeats its first answer.
        jdbc().sql("SELECT pg_stat_clear_snapshot()").query((rs, n) -> 1).list();
        return jdbc().sql("""
                SELECT a.pid, a.backend_start, a.datname IS NOT DISTINCT FROM current_database(), pg_get_userbyid(a.usesysid)
                  FROM pg_stat_activity a
                 WHERE a.usesysid IS NOT NULL
                   AND (a.datname = current_database() OR pg_get_userbyid(a.usesysid) = :runtime)
                """).param("runtime", runtimeRole).query((rs, n) -> {
                    OffsetDateTime start = rs.getObject(2, OffsetDateTime.class);
                    Instant at = start == null ? Instant.MIN : start.toInstant();
                    return new Session(new BackendId(rs.getInt(1), at), rs.getInt(1), rs.getBoolean(3), rs.getString(4));
                }).list();
    }

    /** Signals exactly this session of this database, if it is there and the runtime's or the administrative role's. */
    private boolean terminate(BackendId id) {
        return bind(jdbc().sql("""
                SELECT count(*) FILTER (WHERE pg_terminate_backend(a.pid)) > 0 FROM pg_stat_activity a
                 WHERE a.pid = :pid AND a.backend_start = CAST(:start AS timestamptz) AND a.datname = current_database()
                   AND pg_get_userbyid(a.usesysid) IN (:runtime, :admin) AND a.pid <> pg_backend_pid()
                """), id).param("runtime", runtimeRole).param("admin", adminRole).query(Boolean.class).single();
    }

    private boolean present(BackendId id) {
        return bind(jdbc().sql("""
                SELECT EXISTS (SELECT 1 FROM pg_stat_activity
                                WHERE pid = :pid AND (backend_start = CAST(:start AS timestamptz) OR backend_start IS NULL))
                """), id).query(Boolean.class).single();
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, BackendId id) {
        return sql.param("pid", id.pid()).param("start", id.startedAt().atOffset(ZoneOffset.UTC));
    }

    private JdbcClient jdbc() {
        return JdbcClient.create(this);
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MaintenanceRefused("Interrupted while waiting for sessions to end", e);
        }
    }
}
