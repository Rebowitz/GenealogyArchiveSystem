package gateb.fr;

import java.time.Instant;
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
     * What the renewer knows about a renewal transaction's COMMIT.
     * <ul>
     *   <li>{@code COMMITTED}: COMMIT returned successfully.</li>
     *   <li>{@code NOT_COMMITTED}: no COMMIT was ever sent and the connection was closed (aborted), so the server
     *       rolled the transaction back. This is the only outcome that may support "not yet committed at the
     *       deadline" in the Fail rule.</li>
     *   <li>{@code UNKNOWN}: COMMIT was sent (or may have been) and did not return successfully. Such a renewal
     *       may have become visible at any time after {@code commitSendNs}; it never supports a demonstrated miss
     *       for an interval whose deadline is after {@code commitSendNs}.</li>
     * </ul>
     */
    public enum CommitOutcome { COMMITTED, NOT_COMMITTED, UNKNOWN }

    /**
     * One renewal transaction (acceptance rule (c)). {@code aliveAt} is the exact {@code receiver_alive_at}
     * value returned by {@code UPDATE … RETURNING} (PostgreSQL microseconds); {@code writerXmin} is the
     * RETURNING {@code xmin}; {@code topLevelXid8} is {@code pg_current_xact_id()} read in the same transaction
     * before COMMIT. {@code cycle} is the fixed-rate schedule cycle that issued it. {@code commitSendNs} is
     * {@code null} when COMMIT was never sent.
     */
    public record Renewal(long seq, UUID operationId, Instant aliveAt, long writerXmin, long topLevelXid8,
                          int rowCount, int backendPid, String backendStart, long cycle,
                          long beginSendNs, Long commitSendNs, Long commitReturnNs, CommitOutcome outcome) {

        public boolean committed() {
            return outcome == CommitOutcome.COMMITTED;
        }
    }

    /**
     * One identifying readback on a separate connection (acceptance rule (e)). {@code returnedState} is read in
     * the same statement for evidence (an operation that leaves RECEIVING makes the run INVALID).
     */
    public record Readback(long seq, UUID operationId, long sendNs, long completeReceiptNs, boolean rowFound,
                           UUID returnedOperationId, Instant returnedAliveAt, Long returnedXmin,
                           String returnedState, int backendPid) {
    }

    /** A cluster {@code pg_current_xact_id()} sample from a separate connection (rule (d)). */
    public record XidSample(long xid8, long sendNs, long receiptNs) {
    }

    /**
     * One run. {@code scheduleOriginNs} and {@code schedulePeriodNs} describe the renewer's fixed-rate schedule
     * (cycle n starts no earlier than {@code scheduleOriginNs + n * schedulePeriodNs}); {@code t0Ns} must equal
     * {@link FrT0Rule#t0} applied to the recorded data. {@code harnessDefects} lists defects the harness itself
     * detected; any entry makes the run INVALID.
     */
    public record Run(String runId, boolean acceptanceRun, int operationCount, List<UUID> operations,
                      long scheduleOriginNs, long schedulePeriodNs, long t0Ns, long intervalNs, int intervals,
                      XidSample initialSample, XidSample finalSample,
                      boolean trackCommitTimestamp, boolean allTimesFromOneJvm,
                      List<Renewal> renewals, List<Readback> readbacks, List<String> harnessDefects) {
    }
}
