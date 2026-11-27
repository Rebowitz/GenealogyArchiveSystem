package gateb.fr;

import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * TEST-ONLY. Shared identity predicate (plan §5.9 F-R rule (e)) and the t0 selection rule (GAS-GB-PREP-002).
 *
 * <p><b>t0 selection rule (disclosed harness rule, fixed before any run).</b> The window precondition (rule (b))
 * holds at the earliest monotonic time P by which every operation has an identifying readback, completely
 * received, of a credit-eligible committed renewal. t0 is the <b>first scheduled renewal-cycle start at or after
 * P</b>: {@code t0 = origin + ceil((P - origin) / period) * period}. With fixed-rate renewal at exactly the
 * interval (OD-R10), interval k then begins at the scheduled start of a renewal cycle, so the verdict measures
 * whether each cycle's renewals become visible within that cycle's period, not the phase of an arbitrary t0.
 * The online harness and {@link FrEvaluator} both compute t0 with this one method; a recorded t0 that differs
 * makes the run INVALID, so t0 cannot be chosen after the data are seen.</p>
 */
public final class FrT0Rule {

    private FrT0Rule() {
    }

    /** Rule (e): the readback identifies the renewal (exact operation, value and writer xmin; sent after COMMIT returned). */
    public static boolean identifies(Renewal w, Readback r) {
        return w.committed() && w.rowCount() == 1 && w.commitReturnNs() != null && w.aliveAt() != null
                && r.rowFound() && w.operationId().equals(r.operationId())
                && w.operationId().equals(r.returnedOperationId())
                && w.aliveAt().equals(r.returnedAliveAt())
                && r.returnedXmin() != null && w.writerXmin() == r.returnedXmin()
                && r.sendNs() >= w.commitReturnNs();
    }

    /** Rule (d): credit eligibility. */
    public static boolean eligible(Renewal w, long initialXid8) {
        return w.topLevelXid8() > initialXid8;
    }

    /**
     * The precondition time P, or empty if some operation never had an identified, visible, eligible renewal.
     */
    public static OptionalLong preconditionNs(List<UUID> operations, List<Renewal> renewals, List<Readback> readbacks,
                                              long initialXid8) {
        Map<UUID, Long> earliest = new HashMap<>();
        Map<UUID, List<Renewal>> byOp = new HashMap<>();
        for (Renewal w : renewals) {
            if (eligible(w, initialXid8) && w.committed()) {
                byOp.computeIfAbsent(w.operationId(), k -> new java.util.ArrayList<>()).add(w);
            }
        }
        for (Readback r : readbacks) {
            for (Renewal w : byOp.getOrDefault(r.operationId(), List.of())) {
                if (identifies(w, r) && r.completeReceiptNs() >= r.sendNs()) {
                    earliest.merge(r.operationId(), r.completeReceiptNs(), Math::min);
                    break;
                }
            }
        }
        long p = Long.MIN_VALUE;
        for (UUID op : operations) {
            Long e = earliest.get(op);
            if (e == null) {
                return OptionalLong.empty();
            }
            p = Math.max(p, e);
        }
        return operations.isEmpty() ? OptionalLong.empty() : OptionalLong.of(p);
    }

    /** First scheduled cycle start at or after {@code preconditionNs}. */
    public static long t0(long scheduleOriginNs, long periodNs, long preconditionNs) {
        if (periodNs <= 0) {
            throw new IllegalArgumentException("period must be positive");
        }
        long delta = preconditionNs - scheduleOriginNs;
        long cycles = delta <= 0 ? 0 : Math.ceilDiv(delta, periodNs);
        return scheduleOriginNs + cycles * periodNs;
    }
}
