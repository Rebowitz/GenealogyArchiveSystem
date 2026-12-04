package org.genealogyarchive.data;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * TEST-ONLY Gate B prototype (D4-37 AU-3; feasibility branch only; never merged). Requires the test-only migration
 * {@code gateb/sql/migration/V9001} (token columns) and {@code V9002} ({@code installation_state}); production
 * code never constructs this class.
 * <p>
 * The durable effect-owner token protocol of the Architecture C contract §5.4:
 * <ul>
 *   <li><b>T-1</b> {@link #acquire}: one outermost CAS that commits before any effect, conditioned on
 *       {@code installation_state} READY with this installation's binding; {@link #insertWithToken} sets the token in
 *       the inserting transaction of a receiving upload.</li>
 *   <li><b>T-2</b> {@link #ownBackend} and {@link #backendPresent}: the writer's own attempted backend, recorded when
 *       the transaction ran, and its absence checked from a fresh connection. Runtime code never signals.</li>
 *   <li><b>T-3</b> {@link #prefix}: the token-owned O prefix, every row in operation-UUID order under its exact
 *       interval predicate, {@code FOR NO KEY UPDATE}, as the first locks of an EDT; zero rows means ownership lost
 *       and the EDT rolls back.</li>
 *   <li><b>T-4</b> {@link #release}: outermost CAS to null on the exact interval.</li>
 *   <li><b>T-6</b> {@link #reclaim}: one short outermost transaction with {@code SET LOCAL lock_timeout},
 *       {@code FOR NO KEY UPDATE NOWAIT} on the exact old interval, the CAS, and an {@code EFFECT_OWNER_RECLAIMED}
 *       event. E-1 (former process gone, this host, not active in this JVM) is established by the caller before it
 *       calls; this class adds no label census and terminates nothing.</li>
 * </ul>
 * T-1, T-4 and T-6 run through {@link OutermostTransactions}, which refuses before any SQL when nested (F-T).
 */
public final class EffectOwnerTokens {

    /** The writer identity stored in the token (contract §5.1, §5.4). */
    public record Owner(UUID instance, String host, long pid, Instant startedAt) {
    }

    /** A token as stored. */
    public record Token(UUID operationId, Owner owner, UUID intervalId) {
    }

    /** {@code (pid, backend_start)} of a backend, read from the server on that backend (T-2). */
    public record Backend(int pid, String backendStart) {
    }

    /** Outcome of a token transaction, with the backend that ran it (recorded before COMMIT). */
    public record Attempt(boolean changed, Backend backend) {
    }

    public enum ReclaimOutcome { RECLAIMED, TOKEN_CHANGED, BUSY_55P03 }

    public record Reclaim(ReclaimOutcome outcome, Backend backend, String sqlState) {
    }

    /** The O prefix found a row whose interval is not the expected one: the EDT must roll back (T-3, T-5). */
    public static final class OwnershipLostException extends IllegalStateException {
        public OwnershipLostException(UUID operationId, UUID interval) {
            super("ownership lost: operation " + operationId + " is no longer in interval " + interval);
        }
    }

    /** PostgreSQL {@code uuid} order (unsigned, byte-wise); {@link UUID#compareTo} is signed and differs. */
    public static final Comparator<UUID> POSTGRES_UUID_ORDER = (a, b) -> {
        int c = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return c != 0 ? c : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
    };

    /**
     * A backend's start as whole microseconds since the epoch (text): independent of the session's TimeZone and
     * DateStyle, so two sessions compare the same value (D4-39 CW-4; the former {@code backend_start::text} was
     * session-formatted).
     */
    private static final String START_US = "floor(extract(epoch FROM pg_stat_get_backend_start(i)) * 1000000)::bigint";

    /**
     * T-2 own backend (D4-39 CW-4, GB-IR-04): {@code pg_backend_pid()} and this backend's start, read through the
     * per-backend statistics functions rather than the {@code pg_stat_activity} census (contract §10.1, Proof 2 (p)).
     * {@code pg_stat_get_backend_idset()} yields backend identifiers (not PIDs) on PostgreSQL 16 and 18; each is
     * resolved to its PID with {@code pg_stat_get_backend_pid}. The start is visible for backends of the same role
     * (PostgreSQL's own permission rule), which the own backend always is. No statistics role and no signalling.
     */
    private static final String BACKEND = "SELECT pg_backend_pid() AS pid, (SELECT " + START_US
            + " FROM pg_stat_get_backend_idset() AS i WHERE pg_stat_get_backend_pid(i) = pg_backend_pid())::text AS bs";

    private final JdbcClient jdbc;
    private final OutermostTransactions outermost;
    private final FileOperationRepository operations;
    private final UUID installationId;
    private final String hostId;

    public EffectOwnerTokens(DataSource dataSource, FileOperationRepository operations, UUID installationId, String hostId) {
        this.jdbc = JdbcClient.create(dataSource);
        this.outermost = new OutermostTransactions(dataSource);
        this.operations = operations;
        this.installationId = installationId;
        this.hostId = hostId;
    }

    public OutermostTransactions outermost() {
        return outermost;
    }

    /** T-2: the backend of the calling thread's most recent token transaction, recorded before its CAS ran. */
    private static final ThreadLocal<Backend> LAST_ATTEMPT = new ThreadLocal<>();

    private Backend backendInTransaction() {
        Backend b = jdbc.sql(BACKEND).query((rs, n) -> new Backend(rs.getInt("pid"), rs.getString("bs"))).single();
        LAST_ATTEMPT.set(b);
        return b;
    }

    /**
     * T-2: the backend of this thread's last token transaction, available even when that transaction ended with an
     * error (unknown outcome). Empty if no token transaction reached the server.
     */
    public static Optional<Backend> lastAttemptBackend() {
        return Optional.ofNullable(LAST_ATTEMPT.get());
    }

    /** Clears the T-2 record before a new token transaction. */
    static void clearLastAttempt() {
        LAST_ATTEMPT.remove();
    }

    /** T-2: the backend of a fresh autocommit connection (used by callers that record it in their own log). */
    public Backend ownBackend() {
        return backendInTransaction();
    }

    /**
     * T-2: true if that exact backend may still be present, from a fresh connection and snapshot (D4-39 CW-4). The
     * recorded backend is one of this role's own (it ran this thread's token transaction). Read through the
     * per-backend statistics functions, not the census:
     * <ul>
     *   <li>a backend with the recorded PID and the recorded start: present;</li>
     *   <li>a backend with the recorded PID, of this role, whose start is not visible: ambiguous, treated as present
     *       (fail closed; it cannot occur for a same-role backend under PostgreSQL's permission rule);</li>
     *   <li>a backend with the recorded PID but another role ({@code pg_stat_get_backend_userid}, readable without
     *       privilege) or another start: a different backend, so the recorded one has exited;</li>
     *   <li>no backend with the recorded PID: exited (the backend status array lists every backend, and a backend
     *       leaves it only after its transaction has ended).</li>
     * </ul>
     * An unrecorded own start ({@code null}) can never establish absence. A query error propagates (no inference).
     */
    public boolean backendPresent(Backend b) {
        if (b.backendStart() == null) {
            return true;
        }
        return Boolean.TRUE.equals(jdbc.sql("SELECT EXISTS (SELECT 1 FROM (SELECT " + START_US + " AS st, "
                        + "pg_stat_get_backend_userid(i) AS uid FROM pg_stat_get_backend_idset() AS i "
                        + "WHERE pg_stat_get_backend_pid(i) = :pid) s "
                        + "WHERE s.st::text = :bs OR (s.st IS NULL AND s.uid = current_user::text::regrole::oid))")
                .param("pid", b.pid()).param("bs", b.backendStart()).query(Boolean.class).single());
    }

    private static final String SET_MINE = """
            effect_owner_instance = :inst, effect_owner_host = :host, effect_owner_pid = :pid,
            effect_owner_started_at = :started, effect_interval_id = :interval""";

    private static final String READY_AND_BOUND = """
            EXISTS (SELECT 1 FROM gas.installation_state s WHERE s.mode = 'READY'
                     AND s.installation_id = :installation AND s.host_id = :hostid)""";

    private JdbcClient.StatementSpec mine(JdbcClient.StatementSpec spec, Owner o, UUID interval) {
        return spec.param("inst", o.instance()).param("host", o.host()).param("pid", o.pid())
                .param("started", Rows.param(o.startedAt())).param("interval", interval)
                .param("installation", installationId).param("hostid", hostId);
    }

    /**
     * TEST-ONLY bound on T-1's wait for the operation row (contract §5.4 residual: a new owner that needs a lock held by
     * a surviving backend "waits, or hits lock_timeout and retries, reporting busy"). D4-38 shakedown sd-20261202-04:
     * without it, T-1 waited without bound on a surviving former backend that held O, so the worker never reached the
     * reclaim's refusal.
     */
    public static volatile long acquireLockTimeoutMillis = 2000;

    /**
     * T-1: compare-and-set acquisition; commits before any effect. Zero rows: in progress elsewhere or not ready. A
     * 55P03 from the bounded row wait rolls the whole attempt back (a known outcome, not T-2) and is reported as not
     * acquired; the caller then reads the token and decides (T-6 or refusal).
     */
    public Attempt acquire(UUID operationId, Owner owner, UUID interval) {
        clearLastAttempt();
        Backend[] backend = new Backend[1];
        try {
            return outermost.run("T-1 acquire", () -> {
                backend[0] = backendInTransaction();
                jdbc.sql("SELECT set_config('lock_timeout', :t, true)").param("t", acquireLockTimeoutMillis + "ms")
                        .query(String.class).single();
                int n = mine(jdbc.sql("UPDATE gas.file_operation SET " + SET_MINE
                        + " WHERE operation_id = :op AND effect_interval_id IS NULL AND " + READY_AND_BOUND), owner, interval)
                        .param("op", operationId).update();
                return new Attempt(n == 1, backend[0]);
            });
        } catch (DataAccessException e) {
            if ("55P03".equals(sqlState(e))) {
                return new Attempt(false, backend[0]);
            }
            throw e;
        }
    }

    /**
     * T-1 for a receiving upload: the row is inserted with its first event and the token is set in the same
     * outermost transaction, which commits before the staging file is created. If the installation is not READY
     * and bound, nothing is inserted.
     */
    public Attempt insertWithToken(FileOperationRepository.NewOperation op, String detail, Owner owner, UUID interval) {
        clearLastAttempt();
        return outermost.run("T-1 insert with token", () -> {
            Backend b = backendInTransaction();
            operations.insert(op, detail); // joins this transaction (PROPAGATION_REQUIRED)
            int n = mine(jdbc.sql("UPDATE gas.file_operation SET " + SET_MINE
                    + " WHERE operation_id = :op AND effect_interval_id IS NULL AND " + READY_AND_BOUND), owner, interval)
                    .param("op", op.operationId()).update();
            if (n != 1) {
                throw new InstallationNotReadyException();
            }
            return new Attempt(true, b);
        });
    }

    /** The installation is not READY with this binding: T-1 refuses and the inserting transaction rolls back. */
    public static final class InstallationNotReadyException extends IllegalStateException {
        public InstallationNotReadyException() {
            super("installation_state is not READY for this installation and host; no effect is permitted (T-1)");
        }
    }

    /**
     * T-3: the token-owned O prefix. Must be called inside the EDT's transaction, before any other lock or write of
     * that transaction. Locks every listed operation row in PostgreSQL UUID order under its exact interval predicate.
     */
    public void prefix(Map<UUID, UUID> intervalByOperation) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("the O prefix must be taken inside the EDT's transaction");
        }
        List<UUID> ordered = new ArrayList<>(intervalByOperation.keySet());
        ordered.sort(POSTGRES_UUID_ORDER);
        for (UUID op : ordered) {
            UUID interval = intervalByOperation.get(op);
            boolean held = !jdbc.sql("""
                    SELECT operation_id FROM gas.file_operation
                     WHERE operation_id = :op AND effect_interval_id = :interval
                       FOR NO KEY UPDATE
                    """).param("op", op).param("interval", interval).query(UUID.class).list().isEmpty();
            if (!held) {
                throw new OwnershipLostException(op, interval);
            }
        }
    }

    /** T-4: release on the exact interval, as an outermost transaction. */
    public Attempt release(UUID operationId, UUID interval) {
        clearLastAttempt();
        return outermost.run("T-4 release", () -> {
            Backend b = backendInTransaction();
            int n = jdbc.sql("""
                    UPDATE gas.file_operation
                       SET effect_owner_instance = NULL, effect_owner_host = NULL, effect_owner_pid = NULL,
                           effect_owner_started_at = NULL, effect_interval_id = NULL
                     WHERE operation_id = :op AND effect_interval_id = :interval
                    """).param("op", operationId).param("interval", interval).update();
            return new Attempt(n == 1, b);
        });
    }

    /**
     * T-6: reclaim the exact old interval. The caller has established E-1. {@code 55P03} (NOWAIT or
     * {@code lock_timeout}) rolls the whole attempt back and is reported as BUSY; nothing is terminated. Any other
     * error, including 40P01, propagates: it is never hidden.
     */
    public Reclaim reclaim(UUID operationId, UUID oldInterval, Owner owner, UUID newInterval, long lockTimeoutMillis) {
        Backend[] backend = new Backend[1];
        clearLastAttempt();
        try {
            boolean done = outermost.run("T-6 reclaim", () -> {
                backend[0] = backendInTransaction();
                jdbc.sql("SELECT set_config('lock_timeout', :t, true)").param("t", lockTimeoutMillis + "ms")
                        .query(String.class).single();
                List<UUID> row = jdbc.sql("""
                        SELECT operation_id FROM gas.file_operation
                         WHERE operation_id = :op AND effect_interval_id = :old
                           FOR NO KEY UPDATE NOWAIT
                        """).param("op", operationId).param("old", oldInterval).query(UUID.class).list();
                if (row.isEmpty()) {
                    return false;
                }
                int n = mine(jdbc.sql("UPDATE gas.file_operation SET " + SET_MINE
                        + " WHERE operation_id = :op AND effect_interval_id = :old"), owner, newInterval)
                        .param("op", operationId).param("old", oldInterval).update();
                if (n != 1) {
                    throw new IllegalStateException("reclaim CAS changed " + n + " rows after the NOWAIT lock");
                }
                jdbc.sql("""
                        INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail)
                        SELECT :op, coalesce(max(e.seq), 0) + 1, o.state, o.state, :detail
                          FROM gas.file_operation o LEFT JOIN gas.file_operation_event e ON e.operation_id = o.operation_id
                         WHERE o.operation_id = :op
                         GROUP BY o.state
                        """).param("op", operationId)
                        .param("detail", "EFFECT_OWNER_RECLAIMED old_interval=" + oldInterval + " new_interval=" + newInterval
                                + " new_instance=" + owner.instance() + " (TEST-ONLY Gate B prototype)")
                        .update();
                return true;
            });
            return new Reclaim(done ? ReclaimOutcome.RECLAIMED : ReclaimOutcome.TOKEN_CHANGED, backend[0], null);
        } catch (DataAccessException e) {
            String state = sqlState(e);
            if ("55P03".equals(state)) {
                return new Reclaim(ReclaimOutcome.BUSY_55P03, backend[0], state);
            }
            throw e;
        }
    }

    /** The current token, from a fresh read (never a cached object). */
    public Optional<Token> token(UUID operationId) {
        List<Optional<Token>> rows = jdbc.sql("""
                SELECT effect_owner_instance, effect_owner_host, effect_owner_pid, effect_owner_started_at, effect_interval_id
                  FROM gas.file_operation WHERE operation_id = :op
                """).param("op", operationId).query((rs, n) -> {
                    UUID interval = Rows.uuid(rs, "effect_interval_id");
                    if (interval == null) {
                        return Optional.<Token>empty();
                    }
                    return Optional.of(new Token(operationId, new Owner(Rows.uuid(rs, "effect_owner_instance"),
                            rs.getString("effect_owner_host"), rs.getLong("effect_owner_pid"),
                            Rows.instant(rs, "effect_owner_started_at")), interval));
                }).list();
        return rows.isEmpty() ? Optional.empty() : rows.get(0);
    }

    static String sqlState(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException s && s.getSQLState() != null) {
                return s.getSQLState();
            }
        }
        return null;
    }
}
