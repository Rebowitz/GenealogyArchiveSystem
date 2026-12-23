package gateb.run;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * TEST-ONLY frozen hosted schedule partition (D4-46 Assignments 38 §5–6 and 40 §2.1–2.2; implemented under Assignment
 * 44). A partition file {@code gateb/formal/partition-<name>.txt} lists <b>whole plan items</b> only, in canonical form:
 * <pre>
 * GAS-GATEB-PARTITION v1
 * name=&lt;name&gt;
 * item=&lt;plan item&gt;        (one or more, no duplicates)
 * limit=&lt;disclosed coverage limit&gt;   (zero or more)
 * </pre>
 * LF line endings, one trailing newline, no other line. A case filter, an unknown item, the non-plan investigation
 * item {@code GAS-P4-007}, or a schedule that is not dependency-complete at item <b>and</b> case level refuses. The bytes
 * are bound by the release scope's {@code partition-sha256}, computed over the git blob.
 */
public final class Partition {

    public static final String HEADER = "GAS-GATEB-PARTITION v1";
    public static final Set<String> NON_PLAN_ITEMS = Set.of("GAS-P4-007");
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,40}");

    private Partition() {
    }

    /** The PostgreSQL major of a hosted formal cell (D4-37 AU-4 cell table: L16, L18, W16, W18), or null. */
    public static String cellMajor(String cell) {
        return cell != null && cell.matches("[LW](16|18)") ? cell.substring(1) : null;
    }

    /** A validated partition, or the reason it refuses. */
    public record Result(boolean valid, String reason, String name, List<String> items, List<String> limits) {
    }

    public static Result parse(byte[] bytes, String expectedName) {
        return parse(bytes, expectedName, Matrix.items());
    }

    static Result refuse(String why) {
        return new Result(false, why, null, List.of(), List.of());
    }

    public static Result parse(byte[] bytes, String expectedName, Map<String, List<Matrix.Case>> matrix) {
        if (bytes == null) {
            return refuse("partition file absent");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            return refuse("partition is not valid UTF-8");
        }
        if (text.indexOf('\r') >= 0 || !text.endsWith("\n") || text.endsWith("\n\n")) {
            return refuse("partition is not canonical (LF only, exactly one trailing newline)");
        }
        String[] lines = text.substring(0, text.length() - 1).split("\n", -1);
        if (!lines[0].equals(HEADER)) {
            return refuse("partition header is not '" + HEADER + "'");
        }
        if (lines.length < 3 || !lines[1].startsWith("name=")) {
            return refuse("partition has no name= line in second position");
        }
        String name = lines[1].substring(5);
        if (!NAME.matcher(name).matches() || (expectedName != null && !name.equals(expectedName))) {
            return refuse("partition name '" + name + "' is malformed or differs from its file name");
        }
        Set<String> items = new LinkedHashSet<>();
        List<String> limits = new ArrayList<>();
        boolean inLimits = false;
        for (int i = 2; i < lines.length; i++) {
            String l = lines[i];
            if (l.startsWith("item=") && !inLimits) {
                String it = l.substring(5);
                if (it.contains(":") || it.contains(";") || it.contains("=") || !it.equals(it.strip()) || it.isEmpty()) {
                    return refuse("partition item '" + it + "' is not a whole plan item (case filters are refused)");
                }
                if (!matrix.containsKey(it)) {
                    return refuse("partition item '" + it + "' is not a plan item of the matrix");
                }
                if (NON_PLAN_ITEMS.contains(it)) {
                    return refuse("partition item '" + it + "' is not a Gate B plan item");
                }
                if (!items.add(it)) {
                    return refuse("partition lists item '" + it + "' twice");
                }
            } else if (l.startsWith("limit=") && !items.isEmpty()) {
                inLimits = true;
                if (l.length() == 6) {
                    return refuse("empty limit= line");
                }
                limits.add(l.substring(6));
            } else {
                return refuse("partition line " + (i + 1) + " is not canonical: '" + l + "' (only item= then limit= lines; no case filter)");
            }
        }
        if (items.isEmpty()) {
            return refuse("partition lists no item");
        }
        String closure = closure(List.copyOf(items), matrix);
        if (closure != null) {
            return refuse(closure);
        }
        return new Result(true, "valid partition " + name + " " + items, name, List.copyOf(items), List.copyOf(limits));
    }

    /**
     * Null when the item list is dependency-complete: the item graph ({@link Eligibility#PREREQUISITES}) and the case
     * graph (formal Proof 1: V-R for every case, P2 for {@link Eligibility#FENCE_CASES}, V-H points (1)–(4) implemented
     * for {@link Eligibility#BINDING_CASES}). Otherwise the first missing prerequisite.
     */
    public static String closure(List<String> items, Map<String, List<Matrix.Case>> matrix) {
        Set<String> have = Set.copyOf(items);
        for (String it : items) {
            for (String pre : Eligibility.PREREQUISITES.getOrDefault(it, List.of())) {
                if (!have.contains(pre)) {
                    return "partition is not dependency-complete: " + it + " requires " + pre + " in the same execution";
                }
            }
        }
        if (have.contains("Proof 1")) {
            for (Matrix.Case c : matrix.getOrDefault("Proof 1", List.of())) {
                if (c.state() != Matrix.State.IMPLEMENTED) {
                    continue;
                }
                if (!have.contains("V-R")) {
                    return "case-level closure: Proof 1 " + c.id() + " requires V-R";
                }
                if (Eligibility.FENCE_CASES.contains(c.id()) && !have.contains("P2")) {
                    return "case-level closure: Proof 1 " + c.id() + " (fence case) requires P2";
                }
                if (Eligibility.BINDING_CASES.contains(c.id())) {
                    if (!have.contains("V-H")) {
                        return "case-level closure: Proof 1 " + c.id() + " (binding case) requires V-H (1)-(4)";
                    }
                    for (String p : Eligibility.VH_HOSTED) {
                        boolean impl = matrix.getOrDefault("V-H", List.of()).stream()
                                .anyMatch(v -> v.id().equals(p) && v.state() == Matrix.State.IMPLEMENTED);
                        if (!impl) {
                            return "case-level closure: Proof 1 " + c.id() + " requires V-H (" + p + ") implemented";
                        }
                    }
                }
            }
            for (String b : Eligibility.BINDING_CASES) {
                if (!Matrix.isPlanCase("Proof 1", b)) {
                    return "binding case " + b + " is not a Proof 1 plan case";
                }
            }
            for (String f : Eligibility.FENCE_CASES) {
                if (!Matrix.isPlanCase("Proof 1", f)) {
                    return "fence case " + f + " is not a Proof 1 plan case";
                }
            }
        }
        return null;
    }
}
