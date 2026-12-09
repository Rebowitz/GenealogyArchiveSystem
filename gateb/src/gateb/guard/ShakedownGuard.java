package gateb.guard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY. Fail-closed guard for <b>non-evidentiary harness shakedown</b> runs (D4-38 part A, GAS-GB-PREP-008
 * Option B). It is deliberately separate from {@link Au9Guard} and can never satisfy it:
 * <ul>
 *   <li>its record is {@value #RECORD}, a different file from {@link Au9Guard#RECORD}, and carries
 *       {@code authorization=D4-38}, never a {@code decision=} line (the only form {@link Au9Guard} accepts);</li>
 *   <li>its variable is {@value #ENV}, never {@link Au9Guard#ENV};</li>
 *   <li>it accepts exactly one authorizing decision, {@value #DECISION}; any other value refuses.</li>
 * </ul>
 * A shakedown needs all of:
 * <ol>
 *   <li>the record, with {@code authorization=D4-38}, the label line {@code label=}{@value #LABEL} and exactly one
 *       {@code request=<id>} line ({@code [A-Za-z0-9._-]{4,64}});</li>
 *   <li>{@value #ENV} equal to that request ID. The branch workflow sets it only in its shakedown job, and only when
 *       the pushed head commit itself changed the record: publishing any other commit never starts a shakedown.</li>
 * </ol>
 * A shakedown writes only under {@code test-evidence/gate-b-shakedown/}, and its results are observations, never a
 * Gate B outcome ({@link gateb.run.RunMode}).
 */
public final class ShakedownGuard {

    public static final String RECORD = "gateb/shakedown/SHAKEDOWN.request";
    public static final String ENV = "GAS_GATEB_SHAKEDOWN";
    public static final String DECISION = "D4-38";
    public static final String LABEL = "HARNESS SHAKEDOWN — NOT GATE B EVIDENCE";

    private static final Pattern AUTH = Pattern.compile("(?m)^authorization=(\\S+)\\s*$");
    private static final Pattern REQUEST = Pattern.compile("(?m)^request=([A-Za-z0-9._-]{4,64})\\s*$");
    private static final Pattern LABEL_LINE = Pattern.compile("(?m)^label=(.*?)\\s*$");
    private static final Pattern DECISION_LINE = Pattern.compile("(?m)^decision=");

    private ShakedownGuard() {
    }

    /** The decision, the request ID when authorized, or the reason for refusal. */
    public record Verdict(boolean authorized, String request, String detail) {
    }

    public static Verdict evaluate(String recordContent, String envValue) {
        if (recordContent == null) {
            return refuse("shakedown record " + RECORD + " is absent: shakedown NOT REQUESTED");
        }
        if (DECISION_LINE.matcher(recordContent).find()) {
            return refuse("shakedown record contains a decision= line; that form belongs to the AU-9 record only");
        }
        Matcher a = AUTH.matcher(recordContent);
        if (!a.find()) {
            return refuse("shakedown record has no authorization= line");
        }
        String auth = a.group(1);
        if (a.find()) {
            return refuse("shakedown record names more than one authorization");
        }
        if (!DECISION.equals(auth)) {
            return refuse("shakedown authorization must be " + DECISION + ", was " + auth);
        }
        Matcher l = LABEL_LINE.matcher(recordContent);
        if (!l.find() || !LABEL.equals(l.group(1))) {
            return refuse("shakedown record lacks the label line: label=" + LABEL);
        }
        Matcher r = REQUEST.matcher(recordContent);
        if (!r.find()) {
            return refuse("shakedown record has no valid request= line");
        }
        String request = r.group(1);
        if (r.find()) {
            return refuse("shakedown record names more than one request");
        }
        if (envValue == null || envValue.isBlank()) {
            return refuse(ENV + " is not set: shakedown NOT INVOKED (only the branch workflow's shakedown job sets it)");
        }
        if (!envValue.strip().equals(request)) {
            return refuse(ENV + " does not match the committed shakedown request");
        }
        return new Verdict(true, request, "shakedown " + request + " invoked under " + DECISION + " (" + LABEL + ")");
    }

    public static Verdict evaluate(Path repositoryRoot) {
        Path record = repositoryRoot.resolve(RECORD);
        String content;
        try {
            content = Files.isRegularFile(record) ? Files.readString(record) : null;
        } catch (IOException e) {
            return refuse("shakedown record unreadable: " + e.getClass().getSimpleName());
        }
        if (PersistentGuard.contextPresent(repositoryRoot)) {
            // D4-41 CP-06: hosted shakedown authority is never extended to, or mixed with, persistent preparation.
            return refuse("a persistent-preparation context (" + PersistentGuard.RECORD + " or " + PersistentGuard.ENV + ") is present");
        }
        return evaluate(content, System.getenv(ENV));
    }

    /** Exits the JVM with status 4 unless a shakedown is invoked. Returns the request ID. */
    public static String requireInvoked(Path repositoryRoot) {
        Verdict v = evaluate(repositoryRoot);
        if (!v.authorized()) {
            System.err.println("GATE-B SHAKEDOWN GUARD: REFUSED. " + v.detail());
            System.exit(4);
        }
        System.err.println("GATE-B SHAKEDOWN GUARD: " + v.detail());
        return v.request();
    }

    private static Verdict refuse(String detail) {
        return new Verdict(false, null, detail);
    }
}
