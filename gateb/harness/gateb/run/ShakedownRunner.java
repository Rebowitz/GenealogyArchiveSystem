package gateb.run;

import gateb.guard.ShakedownGuard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * TEST-ONLY D4-38 <b>non-evidentiary harness shakedown</b> entry point. <b>Refuses unless a shakedown is invoked</b>
 * ({@link RunMode#shakedown}: the committed request record plus the workflow variable that only the branch workflow's
 * shakedown job sets). It exercises the same runners as a proof run, but every record goes to
 * {@code test-evidence/gate-b-shakedown/}, carries the label {@value ShakedownGuard#LABEL}, and states observations
 * ({@code OBSERVED-…}), never a Gate B outcome. Scope: the {@code scope=} line of the request (comma-separated plan item
 * IDs), or every item. Exit status 0 after recording, whatever was observed: a shakedown decides nothing.
 */
public final class ShakedownRunner {

    private ShakedownRunner() {
    }

    public static void main(String[] args) throws Exception {
        Path repo = Path.of("").toAbsolutePath();
        RunMode mode = RunMode.shakedown(repo); // exits 4 unless a D4-38 shakedown is invoked
        String cell = args[0];
        Set<String> scope = scope(Files.readString(repo.resolve(ShakedownGuard.RECORD), StandardCharsets.UTF_8));
        System.out.println(ShakedownGuard.LABEL + " — cell " + cell + ", scope " + (scope == null ? "all items" : scope));
        ItemRunner.CaseFilter.requested = cases(Files.readString(repo.resolve(ShakedownGuard.RECORD), StandardCharsets.UTF_8));
        if (ItemRunner.CaseFilter.requested != null) {
            System.out.println(ShakedownGuard.LABEL + " — targeted cases " + ItemRunner.CaseFilter.requested);
        }
        Dispatcher.dispatch(mode, cell, repo, scope);
        System.out.println(ShakedownGuard.LABEL + " — recorded under " + RunMode.SHAKEDOWN_ROOT);
    }

    /** {@code cases=Proof 1:(e) connection;Proof 1:(g)} -> {Proof 1=[(e) connection, (g)]}; null when absent. */
    static java.util.Map<String, java.util.List<String>> cases(String record) {
        for (String line : record.split("\\R")) {
            if (line.startsWith("cases=")) {
                java.util.Map<String, java.util.List<String>> m = new java.util.LinkedHashMap<>();
                for (String part : line.substring("cases=".length()).split(";")) {
                    int c = part.indexOf(':');
                    if (c > 0) {
                        m.computeIfAbsent(part.substring(0, c).strip(), k -> new java.util.ArrayList<>()).add(part.substring(c + 1).strip());
                    }
                }
                return m.isEmpty() ? null : m;
            }
        }
        return null;
    }

    static Set<String> scope(String record) {
        for (String line : record.split("\\R")) {
            if (line.startsWith("scope=")) {
                Set<String> s = new LinkedHashSet<>();
                for (String item : line.substring("scope=".length()).split(",")) {
                    if (!item.isBlank()) {
                        s.add(item.strip());
                    }
                }
                return s.isEmpty() ? null : s;
            }
        }
        return null;
    }
}
