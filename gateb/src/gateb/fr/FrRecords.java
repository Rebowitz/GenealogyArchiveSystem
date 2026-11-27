package gateb.fr;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * TEST-ONLY F-R evidence records (plan §5.9 F-R "Evidence"). All {@code *Ns} values are
 * {@code System.nanoTime()} readings taken in ONE JVM (D4-35); nothing else enters acceptance.
 */
public final class FrRecords {

    private FrRecords() {
    }

    /**
     * One renewal transaction (acceptance rule (c)). {@code commitSendNs} is {@code null} when COMMIT was never
     * sent; {@code committed} is true only when COMMIT returned successfully.
     */
    public record Renewal(long seq, UUID operationId, OffsetDateTime aliveAt, long writerXmin, long topLevelXid8,
                          int rowCount, int backendPid, String backendStart,
                          long beginSendNs, Long commitSendNs, Long commitReturnNs, boolean committed) {
    }

    /** One identifying readback on a separate connection (acceptance rule (e)). */
    public record Readback(long seq, UUID operationId, long sendNs, long completeReceiptNs, boolean rowFound,
                           UUID returnedOperationId, OffsetDateTime returnedAliveAt, Long returnedXmin,
                           int backendPid) {
    }

    /** A cluster {@code pg_current_xact_id()} sample from a separate connection (rule (d)). */
    public record XidSample(long xid8, long sendNs, long receiptNs) {
    }

    /**
     * One run. {@code harnessDefects} lists defects the harness itself detected (for example an operation that
     * left RECEIVING for a reason other than renewal); any entry makes the run INVALID.
     */
    public record Run(String runId, boolean acceptanceRun, int operationCount, List<UUID> operations,
                      long t0Ns, long intervalNs, int intervals, XidSample initialSample, XidSample finalSample,
                      boolean trackCommitTimestamp, boolean allTimesFromOneJvm,
                      List<Renewal> renewals, List<Readback> readbacks, List<String> harnessDefects) {
    }
}
