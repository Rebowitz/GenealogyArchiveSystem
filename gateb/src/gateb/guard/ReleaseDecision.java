package gateb.guard;

import gateb.evidence.LogLines;
import gateb.run.Partition;

import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY AU-9 release decision for hosted formal execution (supplement Part C.3; D4-49F; D4-46 Assignment 40 §2,
 * Assignment 41 conditions; implemented under Assignment 44). A <b>pure function</b> over explicitly supplied facts,
 * shared by the pre-approval guard job, the in-job approval check (formal and control mode) and the non-proof fixtures,
 * so the fixtures exercise exactly the logic the workflow runs (DA-7).
 * <p>
 * Authority for one run is the owner's positive review record for <b>that</b> {@code run_id} in the protected
 * environment {@value #ENVIRONMENT}, whose comment repeats the run, the release commit R and the scope digest. No run
 * history is enumerated (HD-01). The scope is the immutable committed {@link ReleaseScope} at R, a child of the reviewed
 * executable commit E that changes nothing but the scope file (HD-03). Anything missing, uncertain, ambiguous or
 * mismatching refuses.
 */
public final class ReleaseDecision {

    /** The single owner and only writer of the user-owned repository (reviewed constant; DA-6). */
    public static final String OWNER = "Rebowitz";
    public static final String REPOSITORY = "Rebowitz/GenealogyArchiveSystem";
    public static final String BRANCH_REF = "refs/heads/phase-4-gate-b-feasibility";
    public static final String WORKFLOW_REF = REPOSITORY + "/.github/workflows/gate-b-feasibility.yml@" + BRANCH_REF;
    public static final String ENVIRONMENT = "gate-b-formal";

    private ReleaseDecision() {
    }

    public enum Stage { GUARD, CHECK }

    /** The checking job's mode (CHECK only). */
    public enum Mode { FORMAL, CONTROL }

    /** The outcome of reading the run's review record ({@code GET .../actions/runs/{run_id}/approvals}). */
    public record Approvals(int status, boolean complete, String error, Object body) {
        public static Approvals of(Object parsedBody) {
            return new Approvals(200, true, null, parsedBody);
        }
    }

    /**
     * Everything the decision depends on. {@code eChecked} is the commit for which {@code eIsAncestor} and
     * {@code changedFromE} were computed (the scope's {@code executable} must equal it).
     */
    public record Facts(Stage stage, Mode mode, byte[] scopeBytes, String eChecked, boolean eIsAncestor, List<String> changedFromE,
                        byte[] partitionBytes, String head, String event, String ref, String attempt, String runId, String sha,
                        String repository, String workflowRef, String cell, String legacyEnv, boolean legacyRecord,
                        boolean persistentContext, boolean shakedownContext, boolean caseFilter, Approvals approvals) {
    }

    /** {@code admit}: formal-eligible / admitted (formal) or would-admit (control). */
    public record Verdict(boolean admit, String kind, String reason, String expectedComment, ReleaseScope.Scope scope) {
    }

    public static String expectedComment(String runId, String releaseCommit, String scopeSha256) {
        return "GAS-GATEB-RELEASE run=" + runId + " commit=" + releaseCommit + " scope=" + scopeSha256;
    }

    static Verdict refuse(String kind, String why, ReleaseScope.Scope s) {
        return new Verdict(false, kind, why, null, s);
    }

    public static Verdict evaluate(Facts f) {
        // (f) legacy and mixed authority (DA-3): any of these is ambiguous authority and refuses.
        if (f.legacyEnv() != null && !f.legacyEnv().isEmpty()) {
            return refuse(null, Au9Guard.ENV + " is set: retired decision-level authority present (ambiguous authority, DA-3)", null);
        }
        if (f.legacyRecord()) {
            return refuse(null, Au9Guard.RECORD + " exists: retired decision-level record present (ambiguous authority, DA-3)", null);
        }
        if (f.persistentContext()) {
            return refuse(null, "a persistent-preparation context is present; hosted formal execution refuses it", null);
        }
        if (f.shakedownContext()) {
            return refuse(null, "a shakedown context is present; release and shakedown never mix (D4-38)", null);
        }
        if (f.caseFilter()) {
            return refuse(null, "a shakedown case filter is present; a formal schedule contains none (DA-3)", null);
        }
        // (c) platform context bound to repository, workflow, event, branch and attempt
        if (!"push".equals(f.event())) {
            return refuse(null, "event '" + f.event() + "' is not push (only the push of a release commit creates a candidate run)", null);
        }
        if (!BRANCH_REF.equals(f.ref())) {
            return refuse(null, "ref '" + f.ref() + "' is not " + BRANCH_REF, null);
        }
        if (!REPOSITORY.equals(f.repository())) {
            return refuse(null, "repository '" + f.repository() + "' is not " + REPOSITORY, null);
        }
        if (!WORKFLOW_REF.equals(f.workflowRef())) {
            return refuse(null, "workflow '" + f.workflowRef() + "' is not " + WORKFLOW_REF, null);
        }
        if (!"1".equals(f.attempt())) {
            return refuse(null, "run attempt " + f.attempt() + " is not 1: a re-run or resume of a released run is replay and refuses (DA-2)", null);
        }
        if (f.runId() == null || !f.runId().matches("[1-9][0-9]{0,19}")) {
            return refuse(null, "run id '" + f.runId() + "' is malformed", null);
        }
        if (f.sha() == null || !f.sha().matches("[0-9a-f]{40}") || !f.sha().equals(f.head())) {
            return refuse(null, "the checked-out head " + f.head() + " is not the run's commit " + f.sha(), null);
        }
        // §2.2 scope
        ReleaseScope.Parsed p = ReleaseScope.parse(f.scopeBytes());
        if (p.scope() == null) {
            return refuse(null, p.refusal(), null);
        }
        ReleaseScope.Scope s = p.scope();
        // §2.1 exact-commit rule
        if (!s.executable().equals(f.eChecked())) {
            return refuse(s.kind(), "ancestry facts were computed for " + f.eChecked() + ", not the scope's executable " + s.executable(), s);
        }
        if (s.executable().equals(f.sha())) {
            return refuse(s.kind(), "the run's commit is the executable commit itself; a release is a child commit adding the scope", s);
        }
        if (!f.eIsAncestor()) {
            return refuse(s.kind(), "executable " + s.executable() + " is not an ancestor of the run's commit (or history is insufficient)", s);
        }
        if (f.changedFromE() == null || !f.changedFromE().equals(List.of(ReleaseScope.PATH))) {
            return refuse(s.kind(), "the release commit must differ from the executable only in " + ReleaseScope.PATH + "; changed: "
                    + f.changedFromE(), s);
        }
        // partition: exact bytes consumed, digest over the blob, canonical and dependency-complete
        if (f.partitionBytes() == null) {
            return refuse(s.kind(), "partition " + s.partition() + " is absent at the run's commit", s);
        }
        String psha = LogLines.hex(LogLines.sha256(f.partitionBytes()));
        if (!psha.equals(s.partitionSha256())) {
            return refuse(s.kind(), "partition-sha256 mismatch: blob " + psha + ", scope " + s.partitionSha256(), s);
        }
        Partition.Result pr = Partition.parse(f.partitionBytes(), s.partitionName());
        if (!pr.valid()) {
            return refuse(s.kind(), "partition refused: " + pr.reason(), s);
        }
        String comment = expectedComment(f.runId(), f.sha(), s.sha256());
        if (f.stage() == Stage.GUARD) {
            return new Verdict(true, s.kind(), (s.formal() ? "eligible, awaiting approval" : "control release, awaiting approval")
                    + " (" + s.label() + ", partition " + pr.name() + " " + pr.items() + ")", comment, s);
        }
        // CHECK: this job's mode, cell and the run's own review record
        if (f.mode() == null) {
            return refuse(s.kind(), "check mode not stated", s);
        }
        if (f.mode() == Mode.FORMAL && !s.formal()) {
            return refuse(s.kind(), "kind=control can never admit formal execution (DA-7 barrier)", s);
        }
        if (f.mode() == Mode.CONTROL && s.formal()) {
            return refuse(s.kind(), "the control job refuses a formal scope (no control evaluation of a formal release)", s);
        }
        if (f.cell() == null || !ReleaseScope.CELLS.contains(f.cell())) {
            return refuse(s.kind(), "job cell '" + f.cell() + "' is not in the released cell set " + ReleaseScope.CELLS, s);
        }
        String a = approvalsRefusal(f.approvals(), comment);
        if (a != null) {
            return refuse(s.kind(), a, s);
        }
        return new Verdict(true, s.kind(), (s.formal() ? "ADMITTED" : "WOULD ADMIT (control; proof-disabled)") + ": owner approval of run "
                + f.runId() + " for " + ENVIRONMENT + " with the exact release comment; cell " + f.cell(), comment, s);
    }

    /** Null when the review record positively authorizes this run; otherwise the refusal reason (Assignment 40 §2.3 (a)–(b)). */
    public static String approvalsRefusal(Approvals ap, String expected) {
        if (ap == null) {
            return "approval record not read";
        }
        if (ap.error() != null) {
            return "approval record unreadable: " + ap.error();
        }
        if (ap.status() != 200) {
            return "approval record request returned HTTP " + ap.status();
        }
        if (!ap.complete()) {
            return "approval record response incomplete (paginated or truncated)";
        }
        if (!(ap.body() instanceof List<?> list)) {
            return "approval record is not a JSON array";
        }
        if (list.isEmpty()) {
            return "no approval record exists for this run (not approved, or not yet visible)";
        }
        int n = 0;
        for (Object o : list) {
            n++;
            if (!(o instanceof Map<?, ?> r)) {
                return "approval record " + n + " is not an object";
            }
            if (!"approved".equals(r.get("state"))) {
                return "approval record " + n + " state is '" + r.get("state") + "', not approved";
            }
            Object u = r.get("user");
            if (!(u instanceof Map<?, ?> um) || !OWNER.equals(um.get("login"))) {
                return "approval record " + n + " is by '" + (u instanceof Map<?, ?> um2 ? um2.get("login") : u) + "', not the owner " + OWNER;
            }
            Object envs = r.get("environments");
            // The platform lists the approved environment once per pending job (hosted control run 51005724273: four
            // identical entries for four jobs). The rule is on the SET of environments: it must be exactly {gate-b-formal},
            // one environment identity, with no other environment (D4-46 Assignment 44 correction).
            if (!(envs instanceof List<?> el) || el.isEmpty()) {
                return "approval record " + n + " names no environment";
            }
            Object envId = null;
            for (Object e : el) {
                if (!(e instanceof Map<?, ?> em) || !ENVIRONMENT.equals(em.get("name"))) {
                    return "approval record " + n + " does not name exactly the environment " + ENVIRONMENT;
                }
                Object id = em.get("id");
                if (envId != null && !envId.equals(id)) {
                    return "approval record " + n + " names two environments called " + ENVIRONMENT;
                }
                envId = id;
            }
            if (!expected.equals(r.get("comment"))) {
                return "approval record " + n + " comment differs from the expected release comment (it must name this run, "
                        + "the release commit and the scope digest exactly)";
            }
        }
        return null;
    }
}
