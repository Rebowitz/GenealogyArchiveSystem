package gateb.run;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY. The Gate B proof matrix (plan Revision 6 §3.1, §5; D4-37 AU-7) at case granularity, with the
 * implementation state of each case's runner. This is the single readiness record: the dispatcher reports every case
 * that is not {@link State#IMPLEMENTED} as NOT RUN and, under AU-9, exits 5 so a proof job can never look complete.
 * Changing a state here does not change any acceptance criterion; the criteria are the plan's.
 */
public final class Matrix {

    public enum State {
        /** Runner implemented; executed by the dispatcher. */
        IMPLEMENTED,
        /** Not yet implemented. */
        NOT_IMPLEMENTED,
        /** Runs only in the owner-hosted V-H VMs (D4-37 AU-4 OD-R3 A); installation not yet authorized. */
        OWNER_VM,
        /** NOT RUN by authorization (D4-37 AU-7, NFS deferred). */
        DEFERRED_AU7
    }

    public record Case(String item, String id, String claim, State state, String note) {
    }

    private static final Map<String, List<Case>> ITEMS = new LinkedHashMap<>();

    private static void add(String item, String id, String claim, State state, String note) {
        ITEMS.computeIfAbsent(item, k -> new ArrayList<>()).add(new Case(item, id, claim, state, note));
    }

    static {
        String vh = "V-H";
        add(vh, "1", "each service account and the admin account read the same value", State.IMPLEMENTED,
                "VhRunner launches the probe under each account available on the cell; persistent accounts in the VMs");
        add(vh, "2", "dependency-free Windows read path (reg query) and its failure modes", State.IMPLEMENTED, "VhRunner");
        add(vh, "3", "format validation", State.IMPLEMENTED, "VhRunner (evaluator over the parsers)");
        add(vh, "4", "missing, empty, uninitialized, unreadable, malformed each refuse", State.IMPLEMENTED,
                "VhRunner: synthetic files on disposable hosts; the real source is never modified");
        add(vh, "5", "stability across reboot, service restart and OS update", State.OWNER_VM, "gateb/vm procedure + VhEvaluator");
        add(vh, "6", "clone behaviour recorded (characterisation)", State.OWNER_VM, "gateb/vm procedure + VhEvaluator");

        String vr = "V-R";
        add(vr, "1", "admin owns the schema and runs the full Flyway chain", State.IMPLEMENTED, "VrRunner");
        add(vr, "2", "admin writes installation_state and receipts", State.IMPLEMENTED, "VrRunner");
        add(vr, "3", "admin changes the runtime role's LOGIN/NOLOGIN", State.IMPLEMENTED, "VrRunner");
        add(vr, "4", "admin enumerates every backend of the database", State.IMPLEMENTED, "VrRunner");
        add(vr, "5", "admin terminates this installation's runtime backends; reach measured", State.IMPLEMENTED, "VrRunner");
        add(vr, "N", "runtime negatives (DDL, state/receipt writes, role admin, signalling)", State.IMPLEMENTED, "VrRunner");

        String p1 = "P1";
        // D4-40 FP-02: the mechanism under test is the adopted OS-native identity (D-1); the Java baseline is recorded only
        // under "(diagnostic)" case identifiers.
        add(p1, "1", "live versus confirmed-exited recorded process, per account pair (adopted OS-native identity)", State.IMPLEMENTED, "P1Runner");
        add(p1, "2", "identity readable, cross-account and elevated; unreadable refuses", State.IMPLEMENTED, "P1Runner");
        add(p1, "3", "authoritative absence versus access, query or observation error", State.IMPLEMENTED, "P1Runner");
        add(p1, "4", "versioned identity round trip through the token column", State.IMPLEMENTED, "P1Runner");
        add(p1, "5", "repeated reads over time and across a wall-clock step", State.IMPLEMENTED, "P1Runner");
        add(p1, "6", "PID reuse, real and simulated", State.IMPLEMENTED, "P1Runner");
        add(p1, "7", "negative controls: namespace, hidepid, overmount, legacy/unsupported/malformed tokens, deadline", State.IMPLEMENTED, "P1Runner");
        add(p1, "8", "observation races around exit, bracketed by the OS oracle", State.IMPLEMENTED, "P1Runner");

        String p2 = "P2";
        for (String[] c : new String[][] {{"1", "shared lock from several JVMs and accounts"},
                {"2", "exclusive refused while any shared holder lives"}, {"3", "release on JVM exit (kill and normal)"},
                {"4", "no release while the JVM lives (GC, hooks, partial startup)"},
                {"5", "negative control: second channel in the same JVM"}, {"6", "no silent upgrade or serialisation"},
                {"7", "missing, replaced or re-created object refused (file identity)"},
                {"8", "child processes do not hold or release the fence"}, {"9", "symlink or junction refused"}}) {
            add(p2, c[0], c[1], State.IMPLEMENTED, "P2Runner");
        }

        String ft = "F-T";
        add(ft, "nested-tx", "T-1, T-4, T-6 inside an outer transaction refuse before SQL", State.IMPLEMENTED, "FtRunner");
        add(ft, "nested-edt", "T-1, T-4, T-6 inside an outer EDT holding Ct refuse before SQL", State.IMPLEMENTED, "FtRunner");
        add(ft, "outermost", "each outermost invocation commits or rolls back independently", State.IMPLEMENTED, "FtRunner");

        String fo = "F-O";
        add(fo, "paths", "O prefix first in UUID order on every prototype path", State.IMPLEMENTED, "FoRunner (timeline)");
        add(fo, "opposite", "two EDTs on overlapping sets in opposite discovery order", State.IMPLEMENTED, "FoRunner (timeline)");
        add(fo, "renewal", "EDT versus renewal", State.IMPLEMENTED, "FoRunner (both orders)");
        add(fo, "stale-cas", "EDT versus stale CAS", State.IMPLEMENTED, "FoRunner (both orders)");
        add(fo, "late", "forced late discovery rolls back and rediscovers", State.IMPLEMENTED, "FoRunner (settlement, Java seam)");
        add(fo, "cross-operation repair", "a real repair's settlement reaching a prior operation's claim: complete set, ascending "
                + "prefix, refusal with no Q/U/claim/file change while the lower-ordered owner lives (D4-39 CW-5)", State.IMPLEMENTED,
                "FoRunner (timeline + snapshot, detector controls)");
        // D4-39 CW-11: GAS-P4-007 bounded investigation (accepted job runner). NOT a Gate B plan item and never a proof.
        String job = "GAS-P4-007";
        add(job, "healthy", "investigation: healthy worker renews and completes exactly once (no overlapping owner)", State.IMPLEMENTED,
                "JobLeaseRunner (not a plan item)");
        add(job, "expiry-control", "investigation: deliberate expiry; reclaim only after expiry; one terminal success", State.IMPLEMENTED,
                "JobLeaseRunner (not a plan item)");

        String p1f = "Proof 1";
        for (String c : "abcdefghijklmno".split("")) {
            boolean done = true;
            add(p1f, "(" + c + ")", "contract §12 Proof 1 case (" + c + ")", done ? State.IMPLEMENTED : State.NOT_IMPLEMENTED,
                    "efhijno".contains(c) ? "Proof1Recovery (commit barrier)" : "abgk".contains(c) ? "Proof1Services (real producers, services, AU-6 legacy builds)" : "Proof1Runner");
        }
        add(p1f, "(e) migration atomicity and admission probe", "adopted single-connection Flyway (D-2), admission gate", State.IMPLEMENTED, "Proof1Recovery");
        add(p1f, "(e) connection loss before COMMIT, installation fence", "session advisory lock versus process-held fence (FP-03)", State.IMPLEMENTED, "Proof1Recovery");
        add(p1f, "(e) lost acknowledgment after server COMMIT, installation fence", "session advisory lock versus process-held fence (FP-03)", State.IMPLEMENTED, "Proof1Recovery");
        for (String c : new String[] {"fresh install", "upgrade, exclusion and exact restoration", "refusals", "interruption and resume",
                "interruption and rollback", "pre-existing mask and uninstall",
                // D4-41 CP-03
                "contention and journal integrity", "administrator changes after interruption", "failed service command",
                "unsupported configuration refused", "uninstall refusals", "partial freeze, drift and restoration"}) {
            add(p1f, "(g) installer: " + c, "Linux vendor unit layout (D-3, FP-04); platform-scoped", State.IMPLEMENTED, "Proof1Installer");
        }
        add(p1f, "NAS", "NAS-labelled Proof 1 cases", State.DEFERRED_AU7, "NFS deferred (AU-7)");

        String p2f = "Proof 2";
        for (String c : "abcdefghijklmnopq".split("")) {
            boolean done = true;
            add(p2f, "(" + c + ")", "contract §12 Proof 2 case (" + c + ")", done ? State.IMPLEMENTED : State.NOT_IMPLEMENTED,
                    "b".contains(c) ? "Proof2Extra (Linux local kernel stall; Windows labelled Java seam, OD-R5, INCONCLUSIVE)"
                            : "g".contains(c) ? "Proof2Extra (Linux local kernel stall; Windows: stalled copy NOT RUN, stalled rename by the bounded D-5 oplock experiment, case '(g) Windows rename oplock experiment (D-5)')" : "abcdefghijklmnopq".indexOf(c) >= 0 && "acdhijkoq".contains(c) ? "Proof2Runner" : "Proof2Extra");
        }
        add(p2f, "(p) backend identity", "T-2 exact backend observation (FP-05)", State.IMPLEMENTED, "Proof2Extra");
        add(p2f, "(b)-NFS", "Proof 2 (b) NFS variant", State.DEFERRED_AU7, "NFS deferred (AU-7)");
        add(p2f, "(g)-NFS", "Proof 2 (g) NFS variant", State.DEFERRED_AU7, "NFS deferred (AU-7)");

        String s121 = "12.1";
        add(s121, "A", "variant A: actual post-reclaim overlap (corrected path)", State.IMPLEMENTED, "S121Runner (success and timeout runs)");
        add(s121, "B", "variant B: busy reclaim and refusal", State.IMPLEMENTED, "S121Runner");
        add(s121, "C", "variant C: superseded multi-row renewal (characterisation only)", State.IMPLEMENTED, "S121Runner (characterisation)");

        add("F-R", "acceptance", "100 uploads, I = 5 s, >= 60 intervals, zero missed deadlines", State.IMPLEMENTED, "FrRunner");
        add("P3", "all", "NAS data and namespace completion on NFS", State.DEFERRED_AU7, "NFS deferred (AU-7)");
    }

    private Matrix() {
    }

    public static Map<String, List<Case>> items() {
        return ITEMS;
    }

    public static List<Case> cases(String item) {
        return ITEMS.getOrDefault(item, List.of());
    }

    /** True when every case of every item is implemented, deferred by AU-7, or VM-only. */
    public static boolean completeExceptVmAndDeferred() {
        return ITEMS.values().stream().flatMap(List::stream).allMatch(c -> c.state() != State.NOT_IMPLEMENTED);
    }

    public static String table() {
        StringBuilder b = new StringBuilder();
        for (List<Case> cs : ITEMS.values()) {
            for (Case c : cs) {
                b.append(String.format("%-8s %-11s %-16s %s%s%n", c.item(), c.id(), c.state(), c.claim(),
                        c.note().isEmpty() ? "" : " [" + c.note() + "]"));
            }
        }
        return b.toString();
    }
}
