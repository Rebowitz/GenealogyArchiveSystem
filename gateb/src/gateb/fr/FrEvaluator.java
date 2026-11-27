package gateb.fr;

import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;
import gateb.fr.FrRecords.Run;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * TEST-ONLY. Mechanical application of the accepted F-R acceptance rule (plan Revision 6 §5.9 F-R,
 * rules (a)–(g), Pass, Fail, Inconclusive, Invalid; §11.1 Q-A; D4-35) to a recorded run.
 * It implements the rule as written; it adds no tolerance and no stronger or weaker inference.
 */
public final class FrEvaluator {

    public enum Outcome { PASS, FAIL, INCONCLUSIVE, INVALID }

    public static final long ACCEPTANCE_INTERVAL_NS = 5_000_000_000L;
    public static final int ACCEPTANCE_OPERATIONS = 100;
    public static final int MIN_INTERVALS = 60;
    public static final long XMIN_REUSE_BOUND = 1L << 31;

    /** A missing credit: operation and interval index, and whether the log demonstrates a miss. */
    public record Gap(UUID operationId, int interval, boolean demonstratedMiss, String explanation) {
    }

    public record Verdict(Outcome outcome, List<String> invalidReasons, List<Gap> gaps,
                          Map<UUID, int[]> creditedRenewalSeqByInterval, String summary) {
    }

    private FrEvaluator() {
    }

    public static Verdict evaluate(Run run) {
        List<String> invalid = new ArrayList<>(run.harnessDefects());
        long t0 = run.t0Ns();
        long iNs = run.intervalNs();
        int n = run.intervals();

        // (a) timebase, (b) window, Q-A load.
        if (!run.allTimesFromOneJvm()) {
            invalid.add("acceptance times not all from one JVM's System.nanoTime()");
        }
        if (!run.trackCommitTimestamp()) {
            invalid.add("track_commit_timestamp off");
        }
        if (n < MIN_INTERVALS) {
            invalid.add("fewer than " + MIN_INTERVALS + " intervals (" + n + ")");
        }
        if (iNs <= 0) {
            invalid.add("non-positive interval");
        }
        if (run.acceptanceRun()) {
            if (iNs != ACCEPTANCE_INTERVAL_NS) {
                invalid.add("acceptance run interval is not 5 s");
            }
            if (run.operationCount() != ACCEPTANCE_OPERATIONS || run.operations().size() != ACCEPTANCE_OPERATIONS) {
                invalid.add("acceptance run does not have exactly 100 RECEIVING operations");
            }
        }

        // (d) transaction-ID coverage and no reuse.
        if (run.initialSample() == null || run.finalSample() == null) {
            invalid.add("initial or final xid8 sample missing");
            return finish(invalid, List.of(), Map.of());
        }
        long initial = run.initialSample().xid8();
        List<Renewal> eligible = new ArrayList<>();
        for (Renewal w : run.renewals()) {
            if (w.topLevelXid8() > initial) {
                eligible.add(w);
                if (w.beginSendNs() <= run.initialSample().receiptNs()) {
                    invalid.add("initial sample not recorded before eligible renewal " + w.seq() + " began");
                }
            }
        }
        if (run.finalSample().xid8() - initial >= XMIN_REUSE_BOUND) {
            invalid.add("xid advance from initial to final sample is not below 2^31");
        }
        if (run.finalSample().xid8() < initial) {
            invalid.add("final xid8 sample below initial sample");
        }

        // (c) identity as captured: an eligible committed renewal must have changed exactly one row.
        for (Renewal w : eligible) {
            if (w.committed() && w.rowCount() != 1) {
                invalid.add("renewal " + w.seq() + " committed with row count " + w.rowCount());
            }
            if (w.committed() && (w.aliveAt() == null || w.commitSendNs() == null || w.commitReturnNs() == null)) {
                invalid.add("renewal " + w.seq() + " identity or COMMIT times not captured");
            }
        }

        // (e) identifying readbacks.
        Map<Long, List<Readback>> identifying = new HashMap<>();
        java.util.Set<Long> visibleByT0 = new java.util.HashSet<>();
        long lastEligibleReadbackReceipt = Long.MIN_VALUE;
        for (Readback r : run.readbacks()) {
            if (r.completeReceiptNs() < r.sendNs()) {
                invalid.add("readback " + r.seq() + " receipt before send");
                continue;
            }
            if (!r.rowFound()) {
                continue;
            }
            // Pre-window visibility (used only by the Fail rule): an identifying readback of ANY committed
            // renewal completed by t0 shows that renewal visible before every interval began.
            for (Renewal w : run.renewals()) {
                if (w.committed() && w.rowCount() == 1 && w.commitReturnNs() != null
                        && w.operationId().equals(r.operationId()) && w.operationId().equals(r.returnedOperationId())
                        && Objects.equals(w.aliveAt(), r.returnedAliveAt()) && r.returnedXmin() != null
                        && w.writerXmin() == r.returnedXmin() && r.sendNs() >= w.commitReturnNs()
                        && r.completeReceiptNs() <= t0) {
                    visibleByT0.add(w.seq());
                }
            }
            Renewal match = null;
            int matches = 0;
            for (Renewal w : eligible) {
                if (w.committed() && w.rowCount() == 1 && w.operationId().equals(r.operationId())
                        && w.operationId().equals(r.returnedOperationId())
                        && Objects.equals(w.aliveAt(), r.returnedAliveAt())
                        && r.returnedXmin() != null && w.writerXmin() == r.returnedXmin()
                        && r.sendNs() >= w.commitReturnNs()) {
                    match = w;
                    matches++;
                }
            }
            if (matches > 1) {
                invalid.add("readback " + r.seq() + " identifies more than one renewal");
            } else if (match != null) {
                identifying.computeIfAbsent(match.seq(), k -> new ArrayList<>()).add(r);
                lastEligibleReadbackReceipt = Math.max(lastEligibleReadbackReceipt, r.completeReceiptNs());
            }
        }
        if (lastEligibleReadbackReceipt != Long.MIN_VALUE
                && run.finalSample().sendNs() <= lastEligibleReadbackReceipt) {
            invalid.add("final xid8 sample not recorded after the last eligible readback");
        }

        // (f) interval credit: first timely identifying readback.
        Map<UUID, int[]> credit = new HashMap<>();
        for (UUID op : run.operations()) {
            int[] seqs = new int[Math.max(n, 0)];
            java.util.Arrays.fill(seqs, -1);
            credit.put(op, seqs);
        }
        Map<Long, Integer> creditedInterval = new HashMap<>();
        for (Renewal w : eligible) {
            List<Readback> rs = new ArrayList<>(identifying.getOrDefault(w.seq(), List.of()));
            rs.sort(Comparator.comparingLong(Readback::sendNs));
            for (Readback r : rs) {
                int k = timelyInterval(r, t0, iNs, n);
                if (k >= 0) {
                    creditedInterval.put(w.seq(), k);
                    int[] seqs = credit.get(w.operationId());
                    if (seqs == null) {
                        invalid.add("renewal " + w.seq() + " for an operation outside the run");
                    } else if (seqs[k] < 0) {
                        seqs[k] = (int) w.seq();
                    }
                    break;
                }
            }
        }

        // Window precondition (b): every operation has an eligible, identified, visible renewal by t0.
        for (UUID op : run.operations()) {
            boolean ready = eligible.stream().anyMatch(w -> w.operationId().equals(op)
                    && identifying.getOrDefault(w.seq(), List.of()).stream()
                            .anyMatch(r -> r.completeReceiptNs() <= t0));
            if (!ready) {
                invalid.add("operation " + op + " had no identified visible eligible renewal by t0");
            }
        }

        // Gaps and demonstrated misses (Fail rule).
        List<Gap> gaps = new ArrayList<>();
        for (UUID op : run.operations()) {
            int[] seqs = credit.get(op);
            for (int k = 0; k < n; k++) {
                if (seqs[k] >= 0) {
                    continue;
                }
                long start = t0 + k * iNs;
                long deadline = start + iNs;
                boolean demonstrated = true;
                String why = "every renewal was credited earlier or not committed by the deadline";
                for (Renewal w : run.renewals()) {
                    if (!w.operationId().equals(op)) {
                        continue;
                    }
                    Integer j = creditedInterval.get(w.seq());
                    // Literal rule: shown visible before interval k by a timely identifying readback for an
                    // earlier interval. Reading recorded for results review: a renewal shown visible by t0
                    // (warm-up) is likewise visible before every interval of the window.
                    boolean visibleBefore = (j != null && j < k) || visibleByT0.contains(w.seq());
                    boolean notCommittedAtDeadline = w.commitSendNs() == null || w.commitSendNs() >= deadline;
                    if (!visibleBefore && !notCommittedAtDeadline) {
                        demonstrated = false;
                        why = "renewal " + w.seq() + " may have become visible in the interval (no timely readback)";
                        break;
                    }
                }
                gaps.add(new Gap(op, k, demonstrated, why));
            }
        }
        return finish(invalid, gaps, credit);
    }

    /** The interval k for which a readback is timely, or -1. */
    static int timelyInterval(Readback r, long t0, long iNs, int n) {
        if (r.sendNs() < t0) {
            return -1;
        }
        long k = (r.sendNs() - t0) / iNs;
        if (k >= n) {
            return -1;
        }
        long deadline = t0 + (k + 1) * iNs;
        return r.completeReceiptNs() < deadline ? (int) k : -1;
    }

    private static Verdict finish(List<String> invalid, List<Gap> gaps, Map<UUID, int[]> credit) {
        long demonstrated = gaps.stream().filter(Gap::demonstratedMiss).count();
        Outcome o;
        String summary;
        if (!invalid.isEmpty()) {
            o = Outcome.INVALID;
            summary = "INVALID: " + invalid.size() + " defect(s)"
                    + (demonstrated > 0 ? "; " + demonstrated + " apparent demonstrated miss(es) reported with the"
                    + " INVALID run (results review decides whether each depends on the defect)" : "");
        } else if (demonstrated > 0) {
            o = Outcome.FAIL;
            summary = "FAIL: " + demonstrated + " demonstrated missed deadline(s)";
        } else if (!gaps.isEmpty()) {
            o = Outcome.INCONCLUSIVE;
            summary = "INCONCLUSIVE: " + gaps.size() + " uncredited operation-interval(s), none demonstrated";
        } else {
            o = Outcome.PASS;
            summary = "PASS: every operation credited in every interval";
        }
        return new Verdict(o, List.copyOf(invalid), List.copyOf(gaps), credit, summary);
    }
}
