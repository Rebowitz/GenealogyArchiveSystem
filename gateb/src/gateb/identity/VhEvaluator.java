package gateb.identity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * TEST-ONLY V-H evaluator (plan §5.5). Pure: decides from recorded probe observations, never reads anything itself.
 * An observation is one read of the identifier by one account at one recorded event (for example "initial",
 * "after-reboot", "after-service-restart", "after-update", or a clone).
 * <ul>
 *   <li>{@link #accounts} (point 1): PASS only if every account read VALID and all values are equal; FAIL if any account
 *       read a different value, or read nothing without refusing.</li>
 *   <li>{@link #stability} (point 5): PASS only if every observation at every routine event is VALID and equal to the
 *       initial value; FAIL on any change or refusal after a routine event (instability); INVALID if an event lacks an
 *       observation.</li>
 *   <li>{@link #clone} (point 6): characterisation only: "matches" (the C-05 residual) or "differs".</li>
 * </ul>
 */
public final class VhEvaluator {

    public record Observation(String event, String account, boolean valid, String value, String detail) {
    }

    public record Verdict(String outcome, String basis) {
    }

    private VhEvaluator() {
    }

    public static Verdict accounts(List<Observation> obs) {
        if (obs.isEmpty()) {
            return new Verdict("INVALID", "no observation");
        }
        Set<String> values = new LinkedHashSet<>();
        List<String> refusals = new ArrayList<>();
        for (Observation o : obs) {
            if (o.valid()) {
                values.add(o.value());
            } else {
                refusals.add(o.account() + ": " + o.detail());
            }
        }
        if (values.size() > 1) {
            return new Verdict("FAIL", "accounts read different values: " + byAccount(obs));
        }
        if (!refusals.isEmpty()) {
            // A refusal is safe (no operation is permitted) but the account cannot run: not a PASS of point 1.
            return new Verdict(values.isEmpty() ? "FAIL" : "FAIL", "account(s) could not read the identifier: " + refusals);
        }
        return new Verdict("PASS", obs.size() + " reads by " + byAccount(obs).keySet() + " all VALID and equal");
    }

    public static Verdict stability(List<Observation> obs, List<String> requiredEvents) {
        Map<String, List<Observation>> byEvent = new LinkedHashMap<>();
        for (Observation o : obs) {
            byEvent.computeIfAbsent(o.event(), k -> new ArrayList<>()).add(o);
        }
        for (String e : requiredEvents) {
            if (!byEvent.containsKey(e)) {
                return new Verdict("INVALID", "no observation recorded for event " + e);
            }
        }
        String initial = null;
        for (Observation o : byEvent.getOrDefault(requiredEvents.get(0), List.of())) {
            if (o.valid()) {
                initial = o.value();
                break;
            }
        }
        if (initial == null) {
            return new Verdict("FAIL", "no VALID initial value");
        }
        for (String e : requiredEvents) {
            for (Observation o : byEvent.get(e)) {
                if (!o.valid()) {
                    return new Verdict("FAIL", "refusal after routine event " + e + " (" + o.account() + "): " + o.detail());
                }
                if (!o.value().equals(initial)) {
                    return new Verdict("FAIL", "value changed at " + e + " (" + o.account() + ")");
                }
            }
        }
        return new Verdict("PASS", "stable across " + requiredEvents);
    }

    public static Verdict clone(Observation original, Observation clone) {
        if (!original.valid() || !clone.valid()) {
            return new Verdict("INVALID", "original or clone did not read a VALID value");
        }
        return new Verdict("RECORDED", original.value().equals(clone.value())
                ? "clone MATCHES the original (C-05 residual; characterisation)" : "clone DIFFERS from the original");
    }

    private static Map<String, String> byAccount(List<Observation> obs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Observation o : obs) {
            m.put(o.account(), o.valid() ? o.value() : "REFUSED");
        }
        return m;
    }
}
