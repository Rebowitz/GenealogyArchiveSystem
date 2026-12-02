package gateb.fo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY F-O evaluator (plan §5.9 F-O; contract T-3, §5.4.1). Pure: reads a recorded statement timeline (lines of
 * {@code monoNs, thread, conn, EVENT, text} from {@code gateb.app.SqlTimeline}) and decides, per transaction:
 * <ul>
 *   <li>an <b>EDT</b> is a transaction containing at least one O-prefix statement
 *       ({@code SELECT … FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE});</li>
 *   <li>its prefix statements must be its <b>first</b> statements (nothing before them takes a lock or writes), and
 *       their operation IDs must be in strictly ascending PostgreSQL {@code uuid} order (unsigned, byte-wise);</li>
 *   <li>a transaction that changes {@code gas.file_operation} without a prefix must belong to a recognised terminal
 *       class (token CAS T-1/T-4/T-6, the inserting T-1, single-row receiver renewal, a single-statement EDT carrying
 *       the interval predicate, stale-RECEIVING abandonment); anything else is listed for classification.</li>
 * </ul>
 * The acquisition order is thereby established by recorded per-transaction statements (plan §5.8 evidence rule (b)),
 * never by {@code pg_locks}.
 */
public final class FoAnalyzer {

    public record Tx(String conn, String thread, List<String> statements, String end) {
    }

    public record Verdict(String outcome, int edts, int edtStatementsChecked, List<String> violations,
                          List<String> unclassified, Map<String, Integer> classes) {
    }

    private static final Pattern PREFIX = Pattern.compile(
            "FROM gas\\.file_operation WHERE operation_id = \\? AND effect_interval_id = \\? FOR NO KEY UPDATE\\s*\\|\\| \\[([0-9a-f-]{36}), ");
    private static final Pattern WRITES_O = Pattern.compile("(?i)^(UPDATE gas\\.file_operation |INSERT INTO gas\\.file_operation )");

    private FoAnalyzer() {
    }

    public static List<Tx> transactions(List<String> lines) {
        Map<String, List<String>> open = new LinkedHashMap<>();
        Map<String, String> threadOf = new LinkedHashMap<>();
        List<Tx> out = new ArrayList<>();
        for (String line : lines) {
            String[] f = line.split("\t", 5);
            if (f.length < 4) {
                continue;
            }
            String conn = f[2];
            String text = f.length > 4 ? f[4] : "";
            switch (f[3]) {
                case "BEGIN" -> {
                    open.put(conn, new ArrayList<>());
                    threadOf.put(conn, f[1]);
                }
                case "COMMIT", "ROLLBACK" -> {
                    List<String> st = open.remove(conn);
                    if (st != null) {
                        out.add(new Tx(conn, threadOf.get(conn), st, f[3]));
                    }
                }
                case "EXEC" -> {
                    List<String> st = open.get(conn);
                    if (st != null) {
                        st.add(text);
                    } else {
                        out.add(new Tx(conn, f[1], List.of(text), "AUTOCOMMIT"));
                    }
                }
                default -> { }
            }
        }
        return out;
    }

    /** PostgreSQL uuid order: unsigned, byte-wise. */
    static int compare(UUID a, UUID b) {
        int c = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return c != 0 ? c : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
    }

    public static Verdict evaluate(List<String> lines) {
        List<String> violations = new ArrayList<>();
        List<String> unclassified = new ArrayList<>();
        Map<String, Integer> classes = new LinkedHashMap<>();
        int edts = 0;
        int checked = 0;
        for (Tx tx : transactions(lines)) {
            List<Integer> prefixIdx = new ArrayList<>();
            List<UUID> prefixOps = new ArrayList<>();
            for (int i = 0; i < tx.statements().size(); i++) {
                Matcher m = PREFIX.matcher(tx.statements().get(i));
                if (m.find()) {
                    prefixIdx.add(i);
                    prefixOps.add(UUID.fromString(m.group(1)));
                }
            }
            if (!prefixIdx.isEmpty()) {
                edts++;
                checked += tx.statements().size();
                for (int k = 0; k < prefixIdx.size(); k++) {
                    if (prefixIdx.get(k) != k) {
                        violations.add("conn " + tx.conn() + " (" + tx.thread() + "): prefix statement " + k
                                + " is not among the first statements: " + tx.statements().subList(0, prefixIdx.get(k) + 1));
                        break;
                    }
                }
                for (int k = 1; k < prefixOps.size(); k++) {
                    if (compare(prefixOps.get(k - 1), prefixOps.get(k)) >= 0) {
                        violations.add("conn " + tx.conn() + " (" + tx.thread() + "): prefix not in ascending uuid order: " + prefixOps);
                        break;
                    }
                }
                classes.merge("EDT with O prefix (" + prefixOps.size() + " row" + (prefixOps.size() == 1 ? "" : "s") + ")", 1, Integer::sum);
                continue;
            }
            boolean writesO = tx.statements().stream().anyMatch(s -> WRITES_O.matcher(s).find());
            if (!writesO) {
                continue;
            }
            String cls = terminalClass(tx);
            if (cls == null) {
                unclassified.add("conn " + tx.conn() + " (" + tx.thread() + ", " + tx.end() + "): " + tx.statements());
            } else {
                classes.merge(cls, 1, Integer::sum);
            }
        }
        String outcome = !violations.isEmpty() ? "FAIL" : !unclassified.isEmpty() ? "INCONCLUSIVE" : edts == 0 ? "INVALID" : "PASS";
        return new Verdict(outcome, edts, checked, violations, unclassified, classes);
    }

    /** A recognised terminal or token class (contract §5.4.1 table), or null. */
    static String terminalClass(Tx tx) {
        String all = String.join(" ;; ", tx.statements());
        if (all.contains("pg_backend_pid()") && all.contains("effect_interval_id")) {
            return "token transaction (T-1 / T-4 / T-6, outermost)";
        }
        if (tx.statements().size() <= 2 && all.startsWith("UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp()")) {
            return "single-row receiver renewal (terminal)";
        }
        if (all.contains("UPDATE gas.file_operation") && all.contains("effect_interval_id = ?")
                && !all.contains("effect_interval_id IS NULL")) {
            return "single-statement EDT carrying the interval predicate";
        }
        if (all.contains("INSERT INTO gas.file_operation ") && all.contains("effect_interval_id")) {
            return "inserting transaction with its token (T-1 for a receiving upload)";
        }
        if (all.contains("'ABANDONED'") && all.contains("'RECEIVING'")) {
            return "stale RECEIVING abandonment CAS (terminal, token-free T-7)";
        }
        return null;
    }
}
