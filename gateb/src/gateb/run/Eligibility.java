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

    /** An item's status on one cell, and the open (non-PASS, non-exempt) cases behind it. */
    public record ItemResult(String item, String cell, Status status, List<String> openCases) {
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
        return new ItemResult(item, cell, s, open);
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
}
