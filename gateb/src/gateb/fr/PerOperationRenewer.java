package gateb.fr;

import gateb.fr.FrRecords.CommitOutcome;
import gateb.fr.FrRecords.Renewal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

/**
 * TEST-ONLY prototype of per-operation receiver renewal (contract §5.4.1 renewal row [G5-D4V1]; plan §5.9 F-R;
 * D4-37 OD-R10). Each renewal is its own outermost committed transaction on one operation row:
 * {@code UPDATE file_operation SET receiver_alive_at = clock_timestamp() WHERE state = 'RECEIVING' AND
 * operation_id = :id}. No batching.
 *
 * <p><b>Fixed-rate schedule (OD-R10, GAS-GB-PREP-002).</b> Cycle n starts at the first moment at or after
 * {@code scheduleOriginNs + n * periodNs} on {@code System.nanoTime()}; it is never started early. A cycle that
 * overruns delays the next cycle's start but never skips it, and cycles never overlap (one thread). The period
 * is the accepted renewal interval, never shorter. The schedule is explicit rather than delegated to an executor,
 * so its origin is exactly the recorded value.</p>
 *
 * <p>Identity capture (rule (c)): {@code RETURNING operation_id, receiver_alive_at, xmin} and, in the same
 * transaction before COMMIT, {@code pg_current_xact_id()}. All times are {@code System.nanoTime()}.</p>
 *
 * <p><b>Outcome recording.</b> On any failure the connection is <b>aborted</b>, never switched back to
 * auto-commit (which would implicitly commit an open transaction). A failure before COMMIT was sent is therefore
 * {@code NOT_COMMITTED}; a failure at or after sending COMMIT is {@code UNKNOWN}. The renewer then stops and
 * reports a harness defect.</p>
 */
public final class PerOperationRenewer implements AutoCloseable {

    static final String RENEW = """
            UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp()
             WHERE state = 'RECEIVING' AND operation_id = ?
            RETURNING operation_id, receiver_alive_at, xmin::text::bigint
            """;
    static final String XID = "SELECT pg_current_xact_id()::text::bigint";
    static final String BACKEND = "SELECT pg_backend_pid(), (SELECT backend_start::text FROM pg_stat_activity "
            + "WHERE pid = pg_backend_pid())";

    /** Accepted interval rule ({@code IngestionService.leaseIntervalMillis}), unchanged. */
    public static long acceptedIntervalMillis(long receivingTimeoutMillis) {
        return Math.max(200, Math.min(5000, receivingTimeoutMillis / 4));
    }

    /** Called after each renewal whose COMMIT returned, to issue its identifying readback on another connection. */
    public interface AfterCommit {
        void committed(Renewal renewal);
    }

    private final Connection connection;
    private final List<UUID> receiving = new CopyOnWriteArrayList<>();
    private final Consumer<Renewal> sink;
    private final AfterCommit afterCommit;
    private final Consumer<String> defects;
    private final AtomicLong seq;
    private final int backendPid;
    private final String backendStart;
    private volatile long scheduleOriginNs = Long.MIN_VALUE;
    private volatile long periodNs;
    private volatile boolean stopped;
    private Thread thread;

    public PerOperationRenewer(Connection connection, Consumer<Renewal> sink, AfterCommit afterCommit,
                               Consumer<String> defects, AtomicLong seq) throws SQLException {
        this.connection = connection;
        this.sink = sink;
        this.afterCommit = afterCommit;
        this.defects = defects;
        this.seq = seq;
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException("renewer connection must start in auto-commit (no open transaction)");
        }
        connection.setAutoCommit(false); // each renewal is one explicit transaction; never toggled back
        try (PreparedStatement ps = connection.prepareStatement(BACKEND); ResultSet rs = ps.executeQuery()) {
            rs.next();
            this.backendPid = rs.getInt(1);
            this.backendStart = rs.getString(2);
        }
        connection.commit();
    }

    public void add(UUID operationId) {
        receiving.add(operationId);
    }

    public void remove(UUID operationId) {
        receiving.remove(operationId);
    }

    public int size() {
        return receiving.size();
    }

    public int backendPid() {
        return backendPid;
    }

    public String backendStart() {
        return backendStart;
    }

    /** Starts fixed-rate renewal with the given period. */
    public synchronized void start(long periodMillis) {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        periodNs = periodMillis * 1_000_000L;
        scheduleOriginNs = System.nanoTime();
        thread = new Thread(this::loop, "gateb-fr-renewer");
        thread.setDaemon(true);
        thread.start();
    }

    /** Monotonic origin of the fixed-rate schedule. */
    public long scheduleOriginNs() {
        return scheduleOriginNs;
    }

    public long periodNs() {
        return periodNs;
    }

    private void loop() {
        for (long n = 0; !stopped; n++) {
            long target = scheduleOriginNs + n * periodNs;
            long now;
            while (!stopped && (now = System.nanoTime()) - target < 0) {
                LockSupport.parkNanos(target - now);
            }
            if (stopped) {
                return;
            }
            for (UUID op : List.copyOf(receiving)) {
                if (stopped) {
                    return;
                }
                Renewal r = renewOne(op, n);
                sink.accept(r);
                if (r.committed()) {
                    afterCommit.committed(r);
                } else {
                    defects.accept("renewal " + r.seq() + " of " + op + " ended " + r.outcome()
                            + "; renewer connection aborted and renewer stopped");
                    stopped = true;
                    return;
                }
            }
        }
    }

    Renewal renewOne(UUID op, long cycle) {
        long s = seq.incrementAndGet();
        long begin = System.nanoTime();
        UUID returnedId = null;
        Instant alive = null;
        long xmin = -1;
        long xid8 = -1;
        int rows = 0;
        Long commitSend = null;
        Long commitReturn = null;
        CommitOutcome outcome;
        try {
            try (PreparedStatement ps = connection.prepareStatement(RENEW)) {
                ps.setObject(1, op);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows++;
                        returnedId = rs.getObject(1, UUID.class);
                        alive = rs.getObject(2, OffsetDateTime.class).toInstant();
                        xmin = rs.getLong(3);
                    }
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(XID); ResultSet rs = ps.executeQuery()) {
                rs.next();
                xid8 = rs.getLong(1);
            }
            commitSend = System.nanoTime();
            connection.commit();
            commitReturn = System.nanoTime();
            outcome = CommitOutcome.COMMITTED;
        } catch (SQLException | RuntimeException e) {
            outcome = commitSend == null ? CommitOutcome.NOT_COMMITTED : CommitOutcome.UNKNOWN;
            abort();
        }
        if (returnedId != null && !returnedId.equals(op)) {
            rows = -1; // identity mismatch: never credited, reported by the evaluator
        }
        return new Renewal(s, op, alive, xmin, xid8, rows, backendPid, backendStart, cycle, begin, commitSend,
                commitReturn, outcome);
    }

    private void abort() {
        try {
            connection.abort(Runnable::run);
        } catch (SQLException | RuntimeException ignored) {
            // the connection is unusable either way; the server ends the session and rolls back
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // already aborted
        }
    }

    @Override
    public void close() {
        stopped = true;
        Thread t;
        synchronized (this) {
            t = thread;
        }
        if (t != null) {
            LockSupport.unpark(t);
            try {
                t.join(30_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
