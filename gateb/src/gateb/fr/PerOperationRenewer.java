package gateb.fr;

import gateb.fr.FrRecords.Renewal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * TEST-ONLY prototype of per-operation receiver renewal (contract §5.4.1 renewal row [G5-D4V1]; plan §5.9 F-R;
 * D4-37 OD-R10). Each renewal is its own outermost committed transaction on one operation row:
 * {@code UPDATE file_operation SET receiver_alive_at = clock_timestamp() WHERE state = 'RECEIVING' AND
 * operation_id = :id}. No batching. FIXED-RATE scheduling at the accepted interval (OD-R10): the period is the
 * accepted renewal interval (a quarter of the receiving timeout, clamped to 200 ms…5 s), never shorter.
 * <p>Identity capture (rule (c)): {@code RETURNING operation_id, receiver_alive_at, xmin} and, in the same
 * transaction before COMMIT, {@code pg_current_xact_id()}. All times are {@code System.nanoTime()}.</p>
 * <p>The connection is owned exclusively by this renewer and is in auto-commit between renewals, so each
 * renewal is necessarily outermost.</p>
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

    private final Connection connection;
    private final List<UUID> receiving = new CopyOnWriteArrayList<>();
    private final Consumer<Renewal> sink;
    private final AtomicLong seq;
    private final int backendPid;
    private final String backendStart;
    private final ScheduledExecutorService timer;
    private volatile long scheduleOriginNs = Long.MIN_VALUE;
    private ScheduledFuture<?> task;

    public PerOperationRenewer(Connection connection, Consumer<Renewal> sink, AtomicLong seq) throws SQLException {
        this.connection = connection;
        this.sink = sink;
        this.seq = seq;
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException("renewer connection must start in auto-commit (no open transaction)");
        }
        try (PreparedStatement ps = connection.prepareStatement(BACKEND); ResultSet rs = ps.executeQuery()) {
            rs.next();
            this.backendPid = rs.getInt(1);
            this.backendStart = rs.getString(2);
        }
        this.timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "gateb-fr-renewer");
            t.setDaemon(true);
            return t;
        });
    }

    public void add(UUID operationId) {
        receiving.add(operationId);
    }

    /** Starts fixed-rate renewal. Cycle n is scheduled at {@code scheduleOriginNs + n * period}. */
    public synchronized void start(long periodMillis) {
        if (task != null) {
            throw new IllegalStateException("already started");
        }
        scheduleOriginNs = System.nanoTime();
        task = timer.scheduleAtFixedRate(this::cycle, 0, periodMillis, TimeUnit.MILLISECONDS);
    }

    /** Monotonic origin of the fixed-rate schedule (recorded for the t0 selection rule). */
    public long scheduleOriginNs() {
        return scheduleOriginNs;
    }

    private void cycle() {
        for (UUID op : List.copyOf(receiving)) {
            sink.accept(renewOne(op));
        }
    }

    Renewal renewOne(UUID op) {
        long s = seq.incrementAndGet();
        long begin = System.nanoTime();
        UUID returnedId = null;
        OffsetDateTime alive = null;
        long xmin = -1;
        long xid8 = -1;
        int rows = 0;
        Long commitSend = null;
        Long commitReturn = null;
        boolean committed = false;
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(RENEW)) {
                ps.setObject(1, op);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows++;
                        returnedId = rs.getObject(1, UUID.class);
                        alive = rs.getObject(2, OffsetDateTime.class);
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
            committed = true;
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // recorded as not committed
            }
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // the next renewal fails and is recorded
            }
        }
        if (returnedId != null && !returnedId.equals(op)) {
            rows = -1; // identity mismatch: never credited, reported by the evaluator
        }
        return new Renewal(s, op, alive, xmin, xid8, rows, backendPid, backendStart, begin, commitSend,
                commitReturn, committed);
    }

    @Override
    public void close() {
        timer.shutdownNow();
    }
}
