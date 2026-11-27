package gateb.run;

import gateb.guard.Au9Guard;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TEST-ONLY Gate B proof dispatcher (plan §7 execution order; D4-37). <b>Refuses unless AU-9 is recorded</b>, except
 * for {@code --readiness}, which only prints the table below and runs nothing.
 * <p>
 * Every plan item is listed with the state of its runner. An item whose runner is not implemented is reported
 * <b>NOT RUN (runner not implemented)</b>; the dispatcher then exits with status 5, so a proof job can never appear
 * complete. Items deferred by D4-37 AU-7 are NOT RUN by authorization.
 */
public final class GateBRunner {

    public enum Runner { IMPLEMENTED, PARTIAL, NOT_IMPLEMENTED, DEFERRED_AU7 }

    public record Item(String id, Runner runner, String note) {
    }

    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    static {
        add("V-H", Runner.PARTIAL, "gateb.run.VhProbe reads the identifier as the invoking account; per-account launch and "
                + "reboot/restart/update stability steps are the owner-run VM procedure (gateb/vm); evaluator not yet written");
        add("V-R", Runner.NOT_IMPLEMENTED, "grant candidate sql/harness/gateb_roles_candidate.sql exists; capability runner not written");
        add("P1", Runner.NOT_IMPLEMENTED, "classifier and process oracle exist; account-pair launcher, PID-reuse and clock-step runner not written");
        add("P2", Runner.NOT_IMPLEMENTED, "fence with anchor identity exists; multi-JVM, service-account and negative-control runner not written");
        add("F-T", Runner.NOT_IMPLEMENTED, "guard OutermostTransactions exists; nested-invocation runner with statement and pg_locks capture not written");
        add("Proof 1", Runner.NOT_IMPLEMENTED, "maintenance-tool prototype exists; cases (a)-(o) runners, service installation and legacy launch not written");
        add("Proof 2", Runner.NOT_IMPLEMENTED, "token protocol and wiring exist; cases (a)-(q) runners and filesystem block seam not written");
        add("12.1", Runner.NOT_IMPLEMENTED, "barrier SQL exists; variants A-C schedules, triggers and acquisition instrumentation not written");
        add("F-O", Runner.NOT_IMPLEMENTED, "O prefix wired on the prototype paths; contention schedules and acquisition timelines not written");
        add("F-R", Runner.IMPLEMENTED, "gateb.run.FrRunner (acceptance: 100 uploads, PT1M, 60 intervals)");
        add("P3", Runner.DEFERRED_AU7, "NFS deferred (D4-37 AU-7): NOT RUN");
        add("NFS variants", Runner.DEFERRED_AU7, "Proof 2 (b)/(g) NFS and NAS-labelled Proof 1 cases: NOT RUN (AU-7)");
    }

    private static void add(String id, Runner r, String note) {
        ITEMS.put(id, new Item(id, r, note));
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--readiness".equals(args[0])) {
            ITEMS.values().forEach(i -> System.out.printf("%-13s %-16s %s%n", i.id(), i.runner(), i.note()));
            return;
        }
        Au9Guard.requireAuthorized(Path.of("").toAbsolutePath());
        String cell = args[0];
        boolean missing = false;
        for (Item i : ITEMS.values()) {
            switch (i.runner()) {
                case IMPLEMENTED -> {
                    if ("F-R".equals(i.id())) {
                        FrRunner.run(Path.of("test-evidence/gate-b/F-R", cell, "acceptance-" + System.currentTimeMillis())
                                .toAbsolutePath(), "fr-" + cell, 100, 60, 60, 4, true);
                    }
                }
                case DEFERRED_AU7 -> System.out.println(i.id() + ": NOT RUN (D4-37 AU-7)");
                default -> {
                    System.out.println(i.id() + ": NOT RUN (runner not implemented: " + i.note() + ")");
                    missing = true;
                }
            }
        }
        if (missing) {
            System.out.println("Gate B proof runners are incomplete: this run cannot complete Gate B.");
            System.exit(5);
        }
    }
}
