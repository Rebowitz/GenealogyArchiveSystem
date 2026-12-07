package gateb.app;

import gateb.identity.OsProcessIdentity;
import gateb.identity.ProcessIdentityClassifier;
import gateb.identity.ProcessIdentityClassifier.Result;
import gateb.identity.StartInstants;
import org.genealogyarchive.data.EffectOwnerTokens.Owner;
import org.genealogyarchive.preservation.EffectIntervals;

import java.time.Instant;
import java.util.UUID;

/**
 * TEST-ONLY selection of the E-1 process-identity mechanism (D4-40 FP-02 §8.1).
 * <ul>
 *   <li><b>{@value #ADOPTED}</b> (default): the adopted OS-native mechanism ({@link OsProcessIdentity}, owner approval
 *       D-1): the token records the versioned identity, and E-1 decides on it alone.</li>
 *   <li><b>{@value #BASELINE_DIAGNOSTIC}</b>: the former Java {@code ProcessHandle} baseline, selectable ONLY explicitly
 *       ({@code GATEB_IDENTITY} or {@code -Dgateb.identity}) as a labelled diagnostic control; its adverse historical
 *       observations are preserved and it is never the selected mechanism of the preparation baseline.</li>
 * </ul>
 * Any other value (including the retired {@code os-candidate}) is refused, so a mismatch can never silently select a
 * mechanism.
 */
public final class IdentityMode {

    public static final String ADOPTED = "os-native";
    public static final String BASELINE_DIAGNOSTIC = "baseline-java-diagnostic";

    private IdentityMode() {
    }

    private static String selected() {
        String v = System.getProperty("gateb.identity");
        if (v == null) {
            v = System.getenv("GATEB_IDENTITY");
        }
        if (v == null || v.isBlank() || v.equals(ADOPTED)) {
            return ADOPTED;
        }
        if (v.equals(BASELINE_DIAGNOSTIC)) {
            return BASELINE_DIAGNOSTIC;
        }
        throw new IllegalStateException("unknown identity mechanism '" + v + "' (only " + ADOPTED + " or the diagnostic "
                + BASELINE_DIAGNOSTIC + ")");
    }

    public static boolean adopted() {
        return selected().equals(ADOPTED);
    }

    public static String name() {
        return selected();
    }

    /**
     * This process's token owner: the versioned OS-native identity (adopted) or none (diagnostic baseline), plus the
     * canonical Java start instant for attribution. Throws when the adopted identity cannot be established, so the
     * process must not acquire.
     */
    public static Owner owner(UUID instance, String host) {
        Instant javaStart = StartInstants.canonical(ProcessHandle.current().info().startInstant()
                .orElseThrow(() -> new IllegalStateException("own start instant unavailable")));
        String identity = adopted() ? OsProcessIdentity.selfToken() : null;
        return new Owner(instance, host, ProcessHandle.current().pid(), javaStart, identity);
    }

    public static Result classify(Owner recorded) {
        if (adopted()) {
            if (recorded.processIdentity() != null && !recorded.processIdentity().contains(";pid=" + recorded.pid() + ";")) {
                return new Result(ProcessIdentityClassifier.Classification.REFUSE, "token PID " + recorded.pid()
                        + " does not match its recorded identity", java.util.Optional.empty());
            }
            return OsProcessIdentity.classify(recorded.processIdentity());
        }
        return new ProcessIdentityClassifier(ProcessIdentityClassifier.JAVA).classify(recorded.pid(), recorded.startedAt());
    }

    /** E-1 process identity for {@link EffectIntervals}: only ABSENT or DIFFERENT establishes it; SAME and REFUSE refuse. */
    public static EffectIntervals.Exclusion exclusion(Owner recorded) {
        Result r = classify(recorded);
        return switch (r.classification()) {
            case ABSENT, DIFFERENT -> new EffectIntervals.Exclusion(true, name() + " " + r.classification() + ": " + r.detail());
            case SAME, REFUSE -> new EffectIntervals.Exclusion(false, name() + " " + r.classification() + ": " + r.detail());
        };
    }
}
