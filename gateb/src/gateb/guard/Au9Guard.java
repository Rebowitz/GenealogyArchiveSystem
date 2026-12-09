package gateb.guard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY. Fail-closed AU-9 execution guard (D4-37 AU-3). Every feasibility-proof entry point calls
 * {@link #requireAuthorized(Path)} before doing anything. Proof execution needs BOTH:
 * <ol>
 *   <li>a committed record {@code gateb/AU-9.authorization} containing {@code decision=<ID>} (for example
 *       {@code decision=D4-nn}), which can only arrive by a reviewed commit after the owner grants AU-9; and</li>
 *   <li>the environment variable {@code GAS_GATEB_AU9} equal to the same decision ID, supplied by the
 *       workflow from a repository variable that only the owner can set in the repository settings.</li>
 * </ol>
 * Anything else, including a missing, unreadable, malformed or mismatching value, refuses.
 */
public final class Au9Guard {

    public static final String RECORD = "gateb/AU-9.authorization";
    public static final String ENV = "GAS_GATEB_AU9";
    /** D4-41 CP-06: the persistent-preparation record and variable (equal to PersistentGuard's; self-checked). */
    public static final String PERSISTENT_RECORD = "gateb/PERSISTENT-PREPARATION.authorization";
    public static final String PERSISTENT_ENV = "GAS_GATEB_PV";
    private static final Pattern DECISION = Pattern.compile("(?m)^decision=(D4-[0-9]{2,3})\\s*$");
    private static final Pattern ID = Pattern.compile("D4-[0-9]{2,3}");

    private Au9Guard() {
    }

    /** The decision, or the reason for refusal. */
    public record Verdict(boolean authorized, String detail) {
    }

    public static Verdict evaluate(String recordContent, String envValue) {
        if (recordContent == null) {
            return new Verdict(false, "AU-9 record " + RECORD + " is absent: proof execution NOT AUTHORIZED");
        }
        // D4-41 CP-06: a persistent-preparation record (or its fields) never satisfies AU-9.
        if (recordContent.contains("record=PV-") || recordContent.contains("classification=PERSISTENT")
                || recordContent.contains("owner_decision=")) {
            return new Verdict(false, "AU-9 record carries persistent-preparation fields; persistent authority never satisfies AU-9");
        }
        Matcher m = DECISION.matcher(recordContent);
        if (!m.find()) {
            return new Verdict(false, "AU-9 record has no decision=D4-nn line");
        }
        String decision = m.group(1);
        if (m.find()) {
            return new Verdict(false, "AU-9 record names more than one decision");
        }
        if (envValue == null || !ID.matcher(envValue.strip()).matches()) {
            return new Verdict(false, ENV + " is not set to a decision ID");
        }
        if (!envValue.strip().equals(decision)) {
            return new Verdict(false, ENV + " does not match the committed AU-9 record");
        }
        return new Verdict(true, "AU-9 recorded by " + decision);
    }

    public static Verdict evaluate(Path repositoryRoot) {
        Path record = repositoryRoot.resolve(RECORD);
        String content;
        try {
            content = Files.isRegularFile(record) ? Files.readString(record) : null;
        } catch (IOException e) {
            return new Verdict(false, "AU-9 record unreadable: " + e.getClass().getSimpleName());
        }
        if (System.getenv(PERSISTENT_ENV) != null || Files.exists(repositoryRoot.resolve(PERSISTENT_RECORD))) {
            return new Verdict(false, "a persistent-preparation context (" + PERSISTENT_RECORD + " or " + PERSISTENT_ENV
                    + ") is present; formal execution refuses it (D4-41 CP-06)");
        }
        return evaluate(content, System.getenv(ENV));
    }

    /** Exits the JVM with status 3 unless AU-9 is recorded. */
    public static void requireAuthorized(Path repositoryRoot) {
        Verdict v = evaluate(repositoryRoot);
        if (!v.authorized()) {
            System.err.println("GATE-B GUARD: REFUSED. " + v.detail());
            System.exit(3);
        }
        System.err.println("GATE-B GUARD: " + v.detail());
    }
}
