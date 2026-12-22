package gateb.guard;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * TEST-ONLY. The <b>retired</b> decision-level AU-9 authority (D4-37 AU-3, superseded by the per-run release of
 * supplement Part C.3 / D4-49F; D4-46 Assignment 40 §2, HD-03; implemented under Assignment 44).
 * <p>
 * Formerly, proof execution needed a committed {@code gateb/AU-9.authorization} with {@code decision=D4-nn} and the
 * repository variable {@code GAS_GATEB_AU9} naming the same decision. That bound no run, so it is retired: formal
 * execution is admitted only by {@link ReleaseDecision} (the owner's review record for the identified run) and
 * {@link ReleaseVerdict} (one in-process consumption). The old record and variable now <b>never authorize</b>; their
 * presence is ambiguous authority and makes the release decision refuse (DA-3). Their names stay here because the
 * shakedown and persistent guards refuse them too.
 */
public final class Au9Guard {

    public static final String RECORD = "gateb/AU-9.authorization";
    public static final String ENV = "GAS_GATEB_AU9";
    /** D4-41 CP-06: the persistent-preparation record and variable (equal to PersistentGuard's; self-checked). */
    public static final String PERSISTENT_RECORD = "gateb/PERSISTENT-PREPARATION.authorization";
    public static final String PERSISTENT_ENV = "GAS_GATEB_PV";

    private Au9Guard() {
    }

    /** The decision, or the reason for refusal. Never authorized under the retired mechanism. */
    public record Verdict(boolean authorized, String detail) {
    }

    /** Always refuses: decision-level authority binds no run (HD-03). States which retired input, if any, is present. */
    public static Verdict evaluate(String recordContent, String envValue) {
        if (recordContent != null && (recordContent.contains("record=PV-") || recordContent.contains("classification=PERSISTENT")
                || recordContent.contains("owner_decision="))) {
            return new Verdict(false, "AU-9 record carries persistent-preparation fields; persistent authority never satisfies AU-9");
        }
        if (recordContent != null) {
            return new Verdict(false, "retired decision-level record " + RECORD + " is present: it never authorizes and is ambiguous "
                    + "authority (DA-3); formal execution requires a run-specific release (" + ReleaseScope.PATH + " plus the owner's "
                    + "review of the identified run)");
        }
        if (envValue != null && !envValue.isBlank()) {
            return new Verdict(false, "retired variable " + ENV + " is set: it never authorizes and is ambiguous authority (DA-3)");
        }
        return new Verdict(false, "decision-level AU-9 authority is retired; formal execution requires a run-specific release "
                + "(supplement Part C.3; " + ReleaseScope.PATH + " and the owner's review of the identified run)");
    }

    public static Verdict evaluate(Path repositoryRoot) {
        Path record = repositoryRoot.resolve(RECORD);
        String content;
        try {
            content = Files.isRegularFile(record) ? Files.readString(record) : null;
        } catch (java.io.IOException e) {
            content = "unreadable";
        }
        if (System.getenv(PERSISTENT_ENV) != null || Files.exists(repositoryRoot.resolve(PERSISTENT_RECORD))) {
            return new Verdict(false, "a persistent-preparation context (" + PERSISTENT_RECORD + " or " + PERSISTENT_ENV
                    + ") is present; formal execution refuses it (D4-41 CP-06)");
        }
        return evaluate(content, System.getenv(ENV));
    }
}
