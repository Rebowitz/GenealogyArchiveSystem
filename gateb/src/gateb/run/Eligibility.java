package gateb.run;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY D4-41 CP-05 (GAS-P4-010): prerequisite eligibility per plan item and platform cell (accepted plan §7:
 * Proof 1 after P2, V-R and V-H; Proof 2 and F-O after P1, V-R and F-T; §12.1 and F-R after P1).
 * <p>
 * <b>Formal path</b> ({@link RunMode.Kind#PROOF}): a dependent item executes only when EVERY applicable prerequisite has
 * an established PASS on the same cell. FAIL, INVALID, INCONCLUSIVE, NOT RUN, a missing record and a record of another
 * cell all prevent it; its cases are then recorded NOT RUN with the attributable reason. An item's status ignores only
 * explicitly modelled exemptions ({@link #EXEMPTIONS}: plan platform scope, AU-7 owner-approved deferral) and labelled
 * diagnostics; nothing is inferred from an absent record. Prior accepted evidence is admitted only from
 * {@link #APPROVED_PRIOR_EVIDENCE}, which is empty (no prior evidence is accepted for formal use).
 * <p>
 * <b>Diagnostic path</b> ({@link RunMode.Kind#SHAKEDOWN}, D4-38 preparation rule, explicitly labelled): a FAIL or
 * INVALID prerequisite stops dependents; otherwise dependents run for diagnosis with the label
 * {@link #NO_READINESS}; such observations confer no formal readiness or proof credit.
 */
public final class Eligibility {

    public enum Status { PASS, FAIL, INVALID, INCONCLUSIVE, NOT_RUN, MISSING }

    /** An item's status on one cell, the open (non-PASS, non-exempt) cases behind it, and its PASS cases. */
    public record ItemResult(String item, String cell, Status status, List<String> openCases, List<String> passed) {
        public ItemResult(String item, String cell, Status status, List<String> openCases) {
            this(item, cell, status, openCases, List.of());
        }
    }

    /** A plan-approved exemption: cases of {@code item} starting with {@code casePrefix} on {@code platform} cells. */
    public record Exemption(String item, String casePrefix, String platform, String reason) {
        boolean covers(String item, String caseId, String cell) {
            return this.item.equals(item) && caseId.startsWith(casePrefix) && (platform.equals("any") || platform.equals(platformOf(cell)));
        }
    }

    /** Accepted prior evidence admitted for a prerequisite on a cell (with its reference). */
    public record PriorEvidence(String item, String cell, String reference) {
    }

    /** One case outcome of an item, as recorded. */
    public record CaseResult(String caseId, String outcome, String basis) {
    }

    /** The decision for a dependent item on a cell. */
    public record Decision(boolean execute, String basis, boolean readinessInference, List<String> notEstablished) {
    }

    public static final String NO_READINESS = "DIAGNOSTIC PREPARATION RULE (D4-38): prerequisites not all established; "
            + "observations confer no readiness inference or proof credit";

    public static final Map<String, List<String>> PREREQUISITES = Map.of(
            "Proof 1", List.of("P2", "V-R", "V-H"),
            "Proof 2", List.of("P1", "V-R", "F-T"),
            "F-O", List.of("P1", "V-R", "F-T"),
            "12.1", List.of("P1"),
            "F-R", List.of("P1"));

    /** Explicit plan-approved exemptions (never inferred from absent records). AU-7 cases are exempt via {@link Matrix}. */
    public static final List<Exemption> EXEMPTIONS = List.of(
            new Exemption("V-H", "2", "linux", "plan scope: V-H 2 (Windows machine identity) is Windows-only"),
            new Exemption("Proof 1", "(g) installer", "windows", "platform scope: Linux systemd unit layout (D-3)"));

    /** No prior evidence is accepted for formal use (D4-41: none approved). */
    public static final List<PriorEvidence> APPROVED_PRIOR_EVIDENCE = List.of();

    private Eligibility() {
    }

    public static String platformOf(String cell) {
        return cell.startsWith("W") ? "windows" : cell.startsWith("L") ? "linux" : "unknown";
    }

    /** True when the case is exempt from an item's status: explicit exemption or AU-7 deferral in the matrix. */
    static boolean exempt(String item, String caseId, String cell, Map<String, List<Matrix.Case>> matrix) {
        if (EXEMPTIONS.stream().anyMatch(x -> x.covers(item, caseId, cell))) {
            return true;
        }
        return matrix.getOrDefault(item, List.of()).stream()
                .anyMatch(c -> c.id().equals(caseId) && c.state() == Matrix.State.DEFERRED_AU7);
    }

    /** An item's status on {@code cell} from its recorded cases (diagnostics and the prerequisites record excluded). */
    public static ItemResult status(String item, String cell, List<CaseResult> results, Map<String, List<Matrix.Case>> matrix) {
        List<String> failed = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        List<String> inconclusive = new ArrayList<>();
        List<String> notRun = new ArrayList<>();
        int counted = 0;
        List<String> passed = new ArrayList<>();
        for (CaseResult r : results) {
            String id = r.caseId();
            if (id.contains("(diagnostic)") || id.equals("prerequisites") || exempt(item, id, cell, matrix)) {
                continue;
            }
            counted++;
            String o = r.outcome().replace('-', '_');
            if (o.contains("INVALID")) {
                invalid.add(id);
            } else if (o.contains("FAIL")) {
                failed.add(id);
            } else if (o.contains("INCONCLUSIVE")) {
                inconclusive.add(id);
            } else if (o.contains("NOT_RUN")) {
                notRun.add(id);
            } else if (!o.contains("PASS")) {
                inconclusive.add(id + " (unrecognised outcome " + r.outcome() + ")");
            } else {
                passed.add(id);
            }
        }
        Status s;
        List<String> open = new ArrayList<>();
        if (counted == 0) {
            s = Status.MISSING;
        } else if (!invalid.isEmpty()) {
            s = Status.INVALID;
        } else if (!failed.isEmpty()) {
            s = Status.FAIL;
        } else if (!inconclusive.isEmpty()) {
            s = Status.INCONCLUSIVE;
        } else if (!notRun.isEmpty()) {
            s = Status.NOT_RUN;
        } else {
            s = Status.PASS;
        }
        invalid.forEach(x -> open.add(x + "=INVALID"));
        failed.forEach(x -> open.add(x + "=FAIL"));
        inconclusive.forEach(x -> open.add(x + "=INCONCLUSIVE"));
        notRun.forEach(x -> open.add(x + "=NOT_RUN"));
        return new ItemResult(item, cell, s, open, List.copyOf(passed));
    }

    /** The decision for {@code item} on {@code cell}; formal runs use only {@link #APPROVED_PRIOR_EVIDENCE}. */
    public static Decision decide(RunMode.Kind kind, String item, String cell, Map<String, ItemResult> results) {
        return decide(kind, item, cell, results, APPROVED_PRIOR_EVIDENCE);
    }

    static Decision decide(RunMode.Kind kind, String item, String cell, Map<String, ItemResult> results, List<PriorEvidence> prior) {
        List<String> notEstablished = new ArrayList<>();
        List<String> stopping = new ArrayList<>();
        for (String pre : PREREQUISITES.getOrDefault(item, List.of())) {
            ItemResult r = results.get(pre);
            if (prior.stream().anyMatch(p -> p.item().equals(pre) && p.cell().equals(cell))) {
                continue;
            }
            Status s = r == null ? Status.MISSING : !r.cell().equals(cell) ? Status.MISSING : r.status();
            String why = pre + "=" + s + (r == null ? " (no record on this cell)" : !r.cell().equals(cell)
                    ? " (record of cell " + r.cell() + ", not " + cell + ")" : r.openCases().isEmpty() ? "" : " " + r.openCases());
            if (s != Status.PASS) {
                notEstablished.add(why);
            }
            if (s == Status.FAIL || s == Status.INVALID) {
                stopping.add(why);
            }
        }
        if (notEstablished.isEmpty()) {
            return new Decision(true, "every applicable prerequisite established on " + cell, true, List.of());
        }
        if (kind == RunMode.Kind.PROOF) {
            return new Decision(false, "formal eligibility: prerequisite not established on " + cell + " (plan §7): "
                    + notEstablished, false, notEstablished);
        }
        if (!stopping.isEmpty()) {
            return new Decision(false, "failed prerequisite on this cell (plan §7 dependency stop): " + stopping, false, notEstablished);
        }
        return new Decision(true, NO_READINESS + ": " + notEstablished, false, notEstablished);
    }

    // ---- D4-49E / Part C.7 / Plan §5.6 and §7: case-level eligibility of formal Proof 1 on the hosted cells ----------

    /**
     * Proof 1 cases whose required observation depends on the installation's host-ID binding (Plan §5.6 "V-H PASS
     * (binding cases)"; contract §10.2 Host ID "Bound", §12 Proof 1). Crosswalk (Assignment 44 record, H-I confirms):
     * (f) rebind and unknown REBIND COMMIT; (h) bootstrap establishing the single binding; (i) entry and exit suffixes,
     * whose X-3 reopen compares the binding with the configuration; (j) unknown READY COMMIT classified by the exact
     * receipt bound to the host; (m) wrong archive, <b>wrong host</b> or configuration; (o) unknown COMMIT by kind,
     * including REBIND and READY. Every other Proof 1 case uses the binding only as an unchanged precondition.
     */
    public static final java.util.Set<String> BINDING_CASES = java.util.Set.of("(f)", "(h)", "(i)", "(j)", "(m)", "(o)");

    /**
     * Proof 1 cases whose required observation depends on the installation fence (Plan §5.6 "P2 PASS (fence-dependent
     * cases)"): (b) compatible worker holding the fence; (m) missing or replaced fence object; and the two (e) installation
     * fence variants. Narrowed from the former item-wide P2 check (Assignment 39 Q3; Assignment 40 §6), so that an
     * unrelated fence case never suppresses an independent eligible case.
     */
    public static final java.util.Set<String> FENCE_CASES = java.util.Set.of("(b)", "(m)",
            "(e) connection loss before COMMIT, installation fence", "(e) lost acknowledgment after server COMMIT, installation fence");

    /**
     * Binding cases whose required observation depends on identifier stability across reboot, service restart, OS update
     * or clone (D4-49E; Part C.7): recorded NOT RUN in hosted formal execution. Empty at this commit: no binding case's
     * required observation spans such an event (the hosted run performs none; the harness host ID is a fixed test value
     * within the execution), and the stability claims themselves are V-H (5) and (6), recorded NOT RUN. The rule is
     * enforced for any member (K-12 fixture).
     */
    public static final java.util.Set<String> STABILITY_DEPENDENT = java.util.Set.of();

    /** V-H points applicable on hosted cells (D4-49E): (1)–(4); (2) is plan-scoped to Windows. */
    public static final List<String> VH_HOSTED = List.of("1", "2", "3", "4");

    /** Null when V-H (1)–(4) are established PASS on {@code cell} in this execution; otherwise the reason. */
    public static String vhHostedNotEstablished(String cell, Map<String, ItemResult> results, Map<String, List<Matrix.Case>> matrix) {
        ItemResult vh = results.get("V-H");
        if (vh == null) {
            return "V-H (1)-(4) not established: no V-H record on this cell in this execution";
        }
        if (!vh.cell().equals(cell)) {
            return "V-H (1)-(4) not established: record of cell " + vh.cell() + ", not " + cell;
        }
        List<String> missing = new ArrayList<>();
        for (String c : VH_HOSTED) {
            if (exempt("V-H", c, cell, matrix)) {
                continue;
            }
            if (!vh.passed().contains(c)) {
                String open = vh.openCases().stream().filter(x -> x.startsWith(c + "=")).findFirst().orElse(c + "=MISSING");
                missing.add(open);
            }
        }
        return missing.isEmpty() ? null : "V-H (1)-(4) not established on " + cell + " in this execution: " + missing;
    }

    /** The case-level decision for formal Proof 1 on a hosted cell: the cases that may not execute, with their reasons. */
    public record CaseGate(boolean anyEligible, java.util.Map<String, String> blocked, String basis) {
    }

    public static CaseGate proof1Cases(String cell, Map<String, ItemResult> results) {
        return proof1Cases(cell, results, STABILITY_DEPENDENT, Matrix.items());
    }

    public static CaseGate proof1Cases(String cell, Map<String, ItemResult> results, java.util.Set<String> stabilityDependent,
                                       Map<String, List<Matrix.Case>> matrix) {
        String vr = established("V-R", cell, results);
        String p2 = established("P2", cell, results);
        String vh = vhHostedNotEstablished(cell, results, matrix);
        java.util.Map<String, String> blocked = new java.util.LinkedHashMap<>();
        boolean any = false;
        for (Matrix.Case c : matrix.getOrDefault("Proof 1", List.of())) {
            if (c.state() != Matrix.State.IMPLEMENTED) {
                continue;
            }
            List<String> why = new ArrayList<>();
            if (vr != null) {
                why.add(vr);
            }
            if (FENCE_CASES.contains(c.id()) && p2 != null) {
                why.add(p2);
            }
            if (BINDING_CASES.contains(c.id())) {
                if (stabilityDependent.contains(c.id())) {
                    why.add("D4-49E: the required observation depends on identifier stability across reboot, service restart, "
                            + "OS update or clone (Track P; NOT RUN in hosted formal execution)");
                } else if (vh != null) {
                    why.add(vh);
                }
            }
            if (why.isEmpty()) {
                any = true;
            } else {
                blocked.put(c.id(), "formal eligibility (plan §7; D4-49E case-level): " + String.join("; ", why));
            }
        }
        String basis = "Proof 1 case-level eligibility on " + cell + ": V-R " + (vr == null ? "PASS" : vr) + "; P2 (fence cases) "
                + (p2 == null ? "PASS" : p2) + "; V-H (1)-(4) (binding cases) " + (vh == null ? "PASS" : vh)
                + "; V-H: NOT PASSED — (5), (6) NOT RUN; blocked cases " + blocked.keySet();
        return new CaseGate(any, java.util.Collections.unmodifiableMap(blocked), basis);
    }

    /** Null when {@code pre} is an established PASS on {@code cell}; otherwise the attributable reason. */
    static String established(String pre, String cell, Map<String, ItemResult> results) {
        ItemResult r = results.get(pre);
        if (r == null) {
            return pre + "=MISSING (no record on this cell)";
        }
        if (!r.cell().equals(cell)) {
            return pre + "=MISSING (record of cell " + r.cell() + ", not " + cell + ")";
        }
        return r.status() == Status.PASS ? null : pre + "=" + r.status() + (r.openCases().isEmpty() ? "" : " " + r.openCases());
    }

    /** D4-49E report wording for V-H on a hosted cell. */
    public static String vhReport(String cell, Map<String, ItemResult> results) {
        String nn = vhHostedNotEstablished(cell, results, Matrix.items());
        return "V-H (1)–(4): " + (nn == null ? "PASS" : "NOT ESTABLISHED (" + nn + ")") + "; V-H: NOT PASSED — (5), (6) NOT RUN";
    }
}
