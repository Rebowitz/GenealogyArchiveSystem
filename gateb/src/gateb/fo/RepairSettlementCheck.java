package gateb.fo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-40 FP-06; GB-IR-05, PREP-007 (1) and (2), T-3, F-O). The pure decisions of the cross-operation repair
 * settlement fixture, so that each hard gate is self-checked against the false passes the independent review found:
 * <ul>
 *   <li>{@link #firstAttempt}: the first processing of the repair R must be refused for the LIVE-OWNER contention of
 *       the prior operation A specifically: R not completed, the refusal names A and the E-1 decision ("former writer
 *       not excluded"), and the processing subject's own E-1 line for that refusal names the live owner's PID and
 *       recorded identity with SAME. A generic error, another operation's refusal, an unrelated reason, or a completed
 *       R fails the gate.</li>
 *   <li>{@link #prohibitedWrites}: in the processing subject's SQL timeline of the first-attempt window, any write to
 *       quarantine (Q) or unresolved (U) records, to a claim ({@code target_created}) or operation state, or to content
 *       records is a prohibited mutation before the complete ownership set was acquired. Token statements (T-1/T-6 CAS,
 *       the reclaim event) and reads are acquisition, not mutation.</li>
 *   <li>{@link #settlement}: ONE committed transaction of the subject must begin with the exact prefix [A, R] (ascending
 *       PostgreSQL uuid order, nothing else first), and contain R's quarantine entry moved to QUARANTINED by its id and
 *       the release of A's claim restricted to the prefix; the transaction, phase and objects are thereby attributed.</li>
 * </ul>
 */
public final class RepairSettlementCheck {

    private RepairSettlementCheck() {
    }

    private static final Pattern E1_LINE = Pattern.compile("E-1 check pid=(\\d+) identity=(\\S+) -> (.*) established=(true|false)");

    /** Problems of the first attempt (empty: the intended contention was reached and refused correctly). */
    public static List<String> firstAttempt(String response, String prior, String repair, long ownerPid, String ownerIdentity,
                                            List<String> e1LinesOfTheAttempt) {
        List<String> p = new ArrayList<>();
        String r = response == null ? "" : response;
        if (r.contains("COMPLETED") || !r.contains("refusal=")) {
            p.add("first attempt did not end in a refusal (" + head(r) + ")");
        }
        String refusal = r.contains("refusal=") ? r.substring(r.indexOf("refusal=") + 8).split(" ", 2)[0] : "";
        if (!refusal.startsWith(prior + ":")) {
            p.add("the refusal does not concern the prior operation " + prior + " (" + head(refusal) + ")");
        }
        if (!refusal.contains("former_writer_not_excluded")) {
            p.add("the refusal is not the E-1 live-owner refusal (" + head(refusal) + ")");
        }
        boolean attributed = false;
        for (String line : e1LinesOfTheAttempt) {
            Matcher m = E1_LINE.matcher(line);
            if (m.find() && Long.parseLong(m.group(1)) == ownerPid && m.group(2).equals(ownerIdentity)
                    && m.group(3).contains(" SAME:") && m.group(4).equals("false")) {
                attributed = true;
            }
        }
        if (!attributed) {
            p.add("no E-1 observation of the live owner (pid " + ownerPid + ", identity " + ownerIdentity + ") read SAME in the attempt");
        }
        if (refusal.startsWith(repair + ":")) {
            p.add("the refusal concerns the repair's own operation, not the contention");
        }
        return p;
    }

    /** The writes of a timeline window that are prohibited before the complete ownership set is held. */
    public static List<String> prohibitedWrites(List<String> windowLines) {
        List<String> out = new ArrayList<>();
        for (String line : windowLines) {
            String[] f = line.split("\t", 5);
            if (f.length < 5 || !f[3].equals("EXEC")) {
                continue;
            }
            String sql = f[4];
            String s = sql.strip().toUpperCase(Locale.ROOT);
            boolean write = s.startsWith("INSERT") || s.startsWith("UPDATE") || s.startsWith("DELETE") || s.startsWith("MERGE");
            if (!write) {
                continue;
            }
            boolean token = s.startsWith("UPDATE GAS.FILE_OPERATION SET EFFECT_OWNER_INSTANCE")
                    || (s.startsWith("INSERT INTO GAS.FILE_OPERATION_EVENT") && sql.contains("EFFECT_OWNER_RECLAIMED"));
            if (token) {
                continue;
            }
            boolean prohibited = s.contains("GAS.QUARANTINE_OBJECT") || s.contains("GAS.UNRESOLVED_OBJECT") || s.contains("TARGET_CREATED")
                    || s.contains("GAS.FILE_CONTENT") || (s.startsWith("UPDATE GAS.FILE_OPERATION") && s.contains("STATE"));
            if (prohibited) {
                out.add(head(sql));
            }
        }
        return out;
    }

    private static final Pattern PREFIX_ROW = Pattern.compile("FOR NO KEY UPDATE\\s*\\|\\| \\[([0-9a-f-]{36}),");

    /** Problems of the settlement (empty: one committed transaction is attributed to A, R and R's quarantine entry). */
    public static List<String> settlement(List<FoAnalyzer.Tx> txs, String prior, String repair, String quarantineId) {
        List<String> best = null;
        for (FoAnalyzer.Tx tx : txs) {
            if (!"COMMIT".equals(tx.end())) {
                continue;
            }
            boolean quarantined = tx.statements().stream().anyMatch(st -> st.startsWith("UPDATE gas.quarantine_object SET state")
                    && st.contains("QUARANTINED") && st.contains(quarantineId));
            if (!quarantined) {
                continue;
            }
            List<String> p = new ArrayList<>();
            List<String> prefix = new ArrayList<>();
            for (String st : tx.statements()) {
                Matcher m = PREFIX_ROW.matcher(st);
                if (!m.find()) {
                    break;
                }
                prefix.add(m.group(1));
            }
            if (!prefix.equals(List.of(prior, repair))) {
                p.add("settlement prefix " + prefix + " is not exactly [" + prior + ", " + repair + "] at the start of the transaction");
            }
            boolean released = tx.statements().stream().anyMatch(st -> st.startsWith("UPDATE gas.file_operation SET target_created = false")
                    && st.contains("operation_id IN") && st.contains(prior));
            if (!released) {
                p.add("the claims at the moved path (the newer operation's) were not released inside the settlement transaction");
            }
            if (best == null || p.size() < best.size()) {
                best = p;
            }
        }
        return best == null ? List.of("no committed transaction moved R's quarantine entry " + quarantineId + " to QUARANTINED") : best;
    }

    private static String head(String s) {
        return s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }
}
