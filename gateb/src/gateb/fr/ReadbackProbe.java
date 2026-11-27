package gateb.fr;

import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.XidSample;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TEST-ONLY identifying readback (plan §5.9 F-R rule (e)) and xid8 sampler (rule (d)). Runs in the SAME JVM as
 * the renewer (D4-35), on SEPARATE connections in auto-commit, so each readback is one statement with a fresh
 * snapshot. Readbacks are plain SELECTs and take no row lock. The receipt time is taken after the complete
 * result has been read. {@code state} is read in the same statement for evidence only.
 */
public final class ReadbackProbe {

    static final String READ = "SELECT operation_id, receiver_alive_at, xmin::text::bigint, state"
            + " FROM gas.file_operation WHERE operation_id = ?";
    static final String SAMPLE = "SELECT pg_current_xact_id()::text::bigint";

    private final Connection connection;
    private final AtomicLong seq;
    private final int backendPid;

    public ReadbackProbe(Connection connection, AtomicLong seq) throws SQLException {
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException("readback connection must be in auto-commit");
        }
        this.connection = connection;
        this.seq = seq;
        try (PreparedStatement ps = connection.prepareStatement("SELECT pg_backend_pid()");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            this.backendPid = rs.getInt(1);
        }
    }

    public int backendPid() {
        return backendPid;
    }

    public Readback read(UUID op) throws SQLException {
        long s = seq.incrementAndGet();
        boolean found = false;
        UUID id = null;
        Instant alive = null;
        Long xmin = null;
        String state = null;
        try (PreparedStatement ps = connection.prepareStatement(READ)) {
            ps.setObject(1, op);
            long send = System.nanoTime();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    found = true;
                    id = rs.getObject(1, UUID.class);
                    OffsetDateTime t = rs.getObject(2, OffsetDateTime.class);
                    alive = t == null ? null : t.toInstant();
                    xmin = rs.getLong(3);
                    state = rs.getString(4);
                }
            }
            long receipt = System.nanoTime();
            return new Readback(s, op, send, receipt, found, id, alive, xmin, state, backendPid);
        }
    }

    public XidSample sampleXid() throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SAMPLE)) {
            long send = System.nanoTime();
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                long v = rs.getLong(1);
                return new XidSample(v, send, System.nanoTime());
            }
        }
    }
}
