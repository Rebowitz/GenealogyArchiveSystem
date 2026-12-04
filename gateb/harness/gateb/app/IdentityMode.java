package gateb.app;

import gateb.identity.OsProcessIdentity;
import gateb.identity.ProcessIdentityClassifier;
import gateb.identity.ProcessIdentityClassifier.Result;
import gateb.identity.StartInstants;
import org.genealogyarchive.preservation.EffectIntervals;

import java.time.Instant;

/**
 * TEST-ONLY selection between the accepted baseline E-1 mechanism ({@link ProcessIdentityClassifier#JAVA}) and the
 * D4-39 CW-1 <b>candidate</b> ({@link OsProcessIdentity}), by {@code GATEB_IDENTITY=os-candidate} (environment) or
 * {@code -Dgateb.identity=os-candidate}. The baseline is the default, so earlier shakedown schedules reproduce
 * unchanged; a runner that exercises the candidate says so in its case identifier.
 */
public final class IdentityMode {

    public static final String CANDIDATE = "os-candidate";

    private IdentityMode() {
    }

    public static boolean candidate() {
        return CANDIDATE.equals(System.getenv("GATEB_IDENTITY")) || CANDIDATE.equals(System.getProperty("gateb.identity"));
    }

    public static String name() {
        return candidate() ? CANDIDATE : "baseline-java";
    }

    /** This process's start identity for its token; the candidate refuses (throws) when it cannot read it. */
    public static Instant ownStart() {
        if (candidate()) {
            OsProcessIdentity.Observation o = OsProcessIdentity.self();
            if (o instanceof OsProcessIdentity.Present p) {
                return p.encodedStart();
            }
            throw new IllegalStateException("candidate identity unavailable for this process: " + o);
        }
        return StartInstants.canonical(ProcessHandle.current().info().startInstant()
                .orElseThrow(() -> new IllegalStateException("own start instant unavailable")));
    }

    public static Result classify(long pid, Instant recorded) {
        return candidate() ? OsProcessIdentity.classify(pid, recorded)
                : new ProcessIdentityClassifier(ProcessIdentityClassifier.JAVA).classify(pid, recorded);
    }

    /** E-1 for {@link EffectIntervals}: only ABSENT or DIFFERENT establishes exclusion; SAME and REFUSE refuse. */
    public static EffectIntervals.Exclusion exclusion(long pid, Instant recorded) {
        Result r = classify(pid, recorded);
        return switch (r.classification()) {
            case ABSENT, DIFFERENT -> new EffectIntervals.Exclusion(true, name() + " " + r.classification() + ": " + r.detail());
            case SAME, REFUSE -> new EffectIntervals.Exclusion(false, name() + " " + r.classification() + ": " + r.detail());
        };
    }
}
