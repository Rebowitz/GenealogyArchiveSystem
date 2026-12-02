package gateb.identity;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY. Evaluates a V-H records file written by {@link VmVhRecord} (pure; reads only the file). Arguments: the
 * records file of one VM, then the routine events in order (first = initial), then optionally {@code --clone <event>}
 * naming the clone's event. Prints point 1 per event, point 5 across the routine events, and point 6 (characterisation).
 */
public final class VhEvaluatorMain {

    private static final Pattern LINE = Pattern.compile(
            "EVENT=(\\S+) ACCOUNT=(\\S+(?: \\S+)?) RESULT=(VALID sha256=(\\S+) SOURCE=(\\S+)|REFUSED REASON=(\\S*)) AT=\\S+");

    private VhEvaluatorMain() {
    }

    public static void main(String[] args) throws Exception {
        List<VhEvaluator.Observation> obs = new ArrayList<>();
        for (String l : Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)) {
            Matcher m = LINE.matcher(l);
            if (m.find()) {
                boolean valid = m.group(3).startsWith("VALID");
                obs.add(new VhEvaluator.Observation(m.group(1), m.group(2), valid, valid ? m.group(4) : null,
                        valid ? m.group(5) : m.group(6)));
            }
        }
        List<String> events = new ArrayList<>();
        String clone = null;
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--clone")) {
                clone = args[++i];
            } else {
                events.add(args[i]);
            }
        }
        Map<String, List<VhEvaluator.Observation>> byEvent = new LinkedHashMap<>();
        obs.forEach(o -> byEvent.computeIfAbsent(o.event(), k -> new ArrayList<>()).add(o));
        for (String e : events) {
            VhEvaluator.Verdict v = VhEvaluator.accounts(byEvent.getOrDefault(e, List.of()));
            System.out.println("V-H point 1 at " + e + ": " + v.outcome() + " — " + v.basis());
        }
        VhEvaluator.Verdict five = VhEvaluator.stability(obs.stream().filter(o -> events.contains(o.event())).toList(), events);
        System.out.println("V-H point 5: " + five.outcome() + " — " + five.basis());
        if (clone != null) {
            List<VhEvaluator.Observation> c = byEvent.getOrDefault(clone, List.of());
            List<VhEvaluator.Observation> first = byEvent.getOrDefault(events.get(0), List.of());
            System.out.println("V-H point 6: " + (c.isEmpty() || first.isEmpty() ? "INVALID — no clone or initial observation"
                    : VhEvaluator.clone(first.get(0), c.get(0)).basis()));
        }
    }
}
