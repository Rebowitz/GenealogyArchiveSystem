package gateb.fr;

import gateb.fr.FrRecords.CommitOutcome;
import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;
import gateb.fr.FrRecords.Run;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * TEST-ONLY. Mechanical application of the accepted F-R acceptance rule (plan Revision 6 §5.9 F-R,
 * rules (a)–(g), Pass, Fail, Inconclusive, Invalid; §11.1 Q-A; D4-35) to a recorded run.
 * It implements the rule as written; it adds no tolerance.
 *
 * <p><b>Fail rule, warm-up renewals (GAS-GB-PREP-003).</b> The Fail rule requires every renewal of the operation
 * to be shown "committed and visible before interval k began (by a timely identifying readback for an earlier
 * interval)" or "not yet committed at the deadline". Interval 0 has no earlier interval, and a renewal made and
 * identified before t0 is never credited to any interval, so read with no further step no miss could ever be
 * demonstrated. This evaluator therefore also treats a renewal as shown visible before every interval when an
 * identifying readback of it (rule (e)) was completely received at or before t0. That is the same evidence type
 * the rule names, completed before the interval began. It is used <b>only</b> under three conditions that make
 * it sound, so it cannot produce an incorrect FAIL:</p>
 * <ol>
 *   <li>the renewal is credit-eligible (rule (d)), so its identity is covered by the no-reuse bound;</li>
 *   <li>the renewal log of the operation is complete: a readback that observes a row version produced by no
 *       logged renewal makes the run INVALID (an unlogged writer could have made the row visible in the
 *       interval);</li>
 *   <li>a renewal whose COMMIT outcome is unknown is never "not yet committed" for a deadline after its COMMIT
 *       was sent.</li>
 * </ol>
 * <p>Without the warm-up reading, every such gap is INCONCLUSIVE. The results reviewer must be told of it.</p>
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
                          Map<UUID, long[]> creditedRenewalSeqByInterval, String summary) {
    }

    private FrEvaluator() {
    }

    public static Verdict evaluate(Run run) {
        List<String> invalid = new ArrayList<>(run.harnessDefects());
        long t0 = run.t0Ns();
        long iNs = run.intervalNs();
        int n = run.intervals();

        // (a) timebase, (b) window, Q-A load, OD-R10 period.
        if (!run.allTimesFromOneJvm()) {
            invalid.add("acceptance times not all from one JVM's System.nanoTime()");
        }
        if (!run.trackCommitTimestamp()) {
            invalid.add("track_commit_timestamp off");
        }
        if (n < MIN_INTERVALS) {
            invalid.add("fewer than " + MIN_INTERVALS + " intervals (" + n + ")");
        }
        if (iNs <= 0 || run.schedulePeriodNs() <= 0) {
            invalid.add("non-positive interval or schedule period");
            return finish(invalid, List.of(), Map.of());
        }
        if (run.acceptanceRun()) {
            if (iNs != ACCEPTANCE_INTERVAL_NS) {
                invalid.add("acceptance run interval is not 5 s");
            }
            if (run.schedulePeriodNs() != iNs) {
                invalid.add("acceptance run renewal period is not the accepted interval (OD-R10: never shortened)");
            }
            if (run.operationCount() != ACCEPTANCE_OPERATIONS || run.operations().size() != ACCEPTANCE_OPERATIONS) {
                invalid.add("acceptance run does not have exactly 100 RECEIVING operations");
            }
        }
        Set<UUID> ops = new HashSet<>(run.operations());

        // (d) transaction-ID coverage and no reuse.
        if (run.initialSample() == null || run.finalSample() == null) {
            invalid.add("initial or final xid8 sample missing");
            return finish(invalid, List.of(), Map.of());
        }
        long initial = run.initialSample().xid8();
        List<Renewal> eligible = new ArrayList<>();
        for (Renewal w : run.renewals()) {
            if (!ops.contains(w.operationId())) {
                invalid.add("renewal " + w.seq() + " for an operation outside the run");
                continue;
            }
            if (FrT0Rule.eligible(w, initial)) {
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

        // (c) identity as captured.
        for (Renewal w : eligible) {
            if (w.committed() && w.rowCount() != 1) {
                invalid.add("renewal " + w.seq() + " committed with row count " + w.rowCount());
            }
            if (w.committed() && (w.aliveAt() == null || w.commitSendNs() == null || w.commitReturnNs() == null)) {
                invalid.add("renewal " + w.seq() + " identity or COMMIT times not captured");
            }
            if (w.outcome() == CommitOutcome.NOT_COMMITTED && w.commitSendNs() != null) {
                invalid.add("renewal " + w.seq() + " recorded NOT_COMMITTED although COMMIT was sent");
            }
        }

        // (e) identifying readbacks; renewal-log completeness; operations stay RECEIVING.
        Map<UUID, Long> firstCommitReturn = new HashMap<>();
        for (Renewal w : run.renewals()) {
            if (w.committed() && w.commitReturnNs() != null) {
                firstCommitReturn.merge(w.operationId(), w.commitReturnNs(), Math::min);
            }
        }
        Map<UUID, Set<String>> producedVersions = new HashMap<>();
        for (Renewal w : run.renewals()) {
            if (w.aliveAt() != null) {
                producedVersions.computeIfAbsent(w.operationId(), k -> new HashSet<>()).add(version(w.aliveAt(), w.writerXmin()));
            }
        }
        Map<UUID, List<Renewal>> eligibleByOp = new HashMap<>();
        for (Renewal w : eligible) {
            eligibleByOp.computeIfAbsent(w.operationId(), k -> new ArrayList<>()).add(w);
        }
        Map<Long, List<Readback>> identifying = new HashMap<>();
        Set<Long> visibleByT0 = new HashSet<>();
        long lastEligibleReadbackReceipt = Long.MIN_VALUE;
        for (Readback r : run.readbacks()) {
            if (r.completeReceiptNs() < r.sendNs()) {
                invalid.add("readback " + r.seq() + " receipt before send");
                continue;
            }
            if (!r.rowFound()) {
                invalid.add("readback " + r.seq() + " found no row for operation " + r.operationId());
                continue;
            }
            if (r.returnedState() != null && !"RECEIVING".equals(r.returnedState())) {
                invalid.add("operation " + r.operationId() + " left RECEIVING (" + r.returnedState() + ")");
            }
            // Completeness: once a logged renewal of this operation has returned COMMIT, every row version a fresh
            // readback can see must be one written by a logged renewal (values match, timing aside).
            Long first = firstCommitReturn.get(r.operationId());
            if (first != null && r.sendNs() >= first) {
                boolean produced = r.returnedAliveAt() != null && r.returnedXmin() != null
                        && producedVersions.getOrDefault(r.operationId(), Set.of())
                                .contains(version(r.returnedAliveAt(), r.returnedXmin()));
                if (!produced) {
                    invalid.add("readback " + r.seq() + " observed a row version of " + r.operationId()
                            + " written by no logged renewal (renewal log incomplete)");
                }
            }
            Renewal match = null;
            int matches = 0;
            for (Renewal w : eligibleByOp.getOrDefault(r.operationId(), List.of())) {
                if (FrT0Rule.identifies(w, r)) {
                    match = w;
                    matches++;
                }
            }
            if (matches > 1) {
                invalid.add("readback " + r.seq() + " identifies more than one renewal");
            } else if (match != null) {
                identifying.computeIfAbsent(match.seq(), k -> new ArrayList<>()).add(r);
                lastEligibleReadbackReceipt = Math.max(lastEligibleReadbackReceipt, r.completeReceiptNs());
                if (r.completeReceiptNs() <= t0) {
                    visibleByT0.add(match.seq()); // eligible only (condition 1)
                }
            }
        }
        if (lastEligibleReadbackReceipt != Long.MIN_VALUE
                && run.finalSample().sendNs() <= lastEligibleReadbackReceipt) {
            invalid.add("final xid8 sample not recorded after the last eligible readback");
        }

        // (b) window precondition and the disclosed t0 rule (GAS-GB-PREP-002).
        OptionalLong pre = FrT0Rule.preconditionNs(run.operations(), run.renewals(), run.readbacks(), initial);
        if (pre.isEmpty()) {
            invalid.add("window precondition never established (some operation had no identified visible eligible renewal)");
        } else {
            long expected = FrT0Rule.t0(run.scheduleOriginNs(), run.schedulePeriodNs(), pre.getAsLong());
            if (expected != t0) {
                invalid.add("t0 does not follow the recorded selection rule (expected " + expected + ", recorded " + t0 + ")");
            }
        }

        // (f) interval credit: first timely identifying readback; each renewal credited at most once.
        Map<UUID, long[]> credit = new HashMap<>();
        for (UUID op : run.operations()) {
            long[] seqs = new long[Math.max(n, 0)];
            Arrays.fill(seqs, -1);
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
                    long[] seqs = credit.get(w.operationId());
                    if (seqs[k] < 0) {
                        seqs[k] = w.seq();
                    }
                    break;
                }
            }
        }

        // Gaps and demonstrated misses (Fail rule).
        Map<UUID, List<Renewal>> renewalsByOp = new HashMap<>();
        for (Renewal w : run.renewals()) {
            renewalsByOp.computeIfAbsent(w.operationId(), k -> new ArrayList<>()).add(w);
        }
        List<Gap> gaps = new ArrayList<>();
        for (UUID op : run.operations()) {
            long[] seqs = credit.get(op);
            for (int k = 0; k < n; k++) {
                if (seqs[k] >= 0) {
                    continue;
                }
                long deadline = t0 + (k + 1) * iNs;
                boolean demonstrated = true;
                String why = "every renewal was shown visible before the interval or was not committed by the deadline";
                for (Renewal w : renewalsByOp.getOrDefault(op, List.of())) {
                    Integer j = creditedInterval.get(w.seq());
                    boolean visibleBefore = (j != null && j < k) || visibleByT0.contains(w.seq());
                    boolean notCommittedAtDeadline = switch (w.outcome()) {
                        case NOT_COMMITTED -> true;
                        case COMMITTED, UNKNOWN -> w.commitSendNs() != null && w.commitSendNs() >= deadline;
                    };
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

    private static String version(java.time.Instant aliveAt, long xmin) {
        return aliveAt + "|" + xmin;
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

    private static Verdict finish(List<String> invalid, List<Gap> gaps, Map<UUID, long[]> credit) {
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
