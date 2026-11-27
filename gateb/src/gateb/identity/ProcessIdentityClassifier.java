package gateb.identity;

import java.time.Instant;
import java.util.Optional;

/**
 * TEST-ONLY prototype of the E-1 process-identity decision (contract §5.3; plan §5.1 P1).
 * Input: the recorded token {@code (pid, effect_owner_started_at)}. Output: ABSENT, SAME, DIFFERENT or REFUSE.
 * The rule is exact: no tolerance window, because a tolerance could only hide what P1 must measure.
 * P1 compares every result with the harness oracle ({@code gateb.harness.ProcessOracle}), which does not use
 * {@link ProcessHandle}.
 */
public final class ProcessIdentityClassifier {

    public enum Classification { ABSENT, SAME, DIFFERENT, REFUSE }

    public record Result(Classification classification, String detail, Optional<Instant> observedCanonicalStart) {
    }

    /** Seam so the decision rule can be checked on synthetic inputs without touching processes. */
    public interface ProcessLookup {
        /** Empty: the platform reports no such process. Throws on a query error. */
        Optional<Optional<Instant>> startOf(long pid);
    }

    public static final ProcessLookup JAVA = pid -> ProcessHandle.of(pid).map(h -> h.info().startInstant());

    private final ProcessLookup lookup;

    public ProcessIdentityClassifier(ProcessLookup lookup) {
        this.lookup = lookup;
    }

    public Result classify(long recordedPid, Instant recordedCanonicalStart) {
        if (recordedPid <= 0 || !recordedCanonicalStart.equals(StartInstants.canonical(recordedCanonicalStart))) {
            return new Result(Classification.REFUSE, "invalid recorded token", Optional.empty());
        }
        Optional<Optional<Instant>> found;
        try {
            found = lookup.startOf(recordedPid);
        } catch (RuntimeException e) {
            // An access or query error is never "absent" (contract §5.3: empty result vs query error).
            return new Result(Classification.REFUSE, "query error: " + e.getClass().getSimpleName(), Optional.empty());
        }
        if (found == null) {
            return new Result(Classification.REFUSE, "lookup returned null", Optional.empty());
        }
        if (found.isEmpty()) {
            return new Result(Classification.ABSENT, "no process with pid " + recordedPid, Optional.empty());
        }
        Optional<Instant> start = found.get();
        if (start == null || start.isEmpty()) {
            return new Result(Classification.REFUSE, "start instant unavailable for pid " + recordedPid, Optional.empty());
        }
        Instant observed = StartInstants.canonical(start.get());
        return observed.equals(recordedCanonicalStart)
                ? new Result(Classification.SAME, "start instants equal", Optional.of(observed))
                : new Result(Classification.DIFFERENT, "start instants differ", Optional.of(observed));
    }
}
