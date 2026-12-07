package gateb.maint;

import gateb.guard.Au9Guard;

import java.nio.file.Path;
import java.util.List;

/**
 * TEST-ONLY D4-40 FP-12 / D-8: the maintenance-tool M-2 freeze and X-3 (d) restoration of {@link ServiceFreeze}, from
 * the command line, for the owner-hosted Linux persistent VM schedule ({@code gateb/vm/README.md} Step 9).
 * <b>Refuses unless the execution authority is recorded</b> (AU-9 guard); persistent VM execution is NOT authorized by
 * D4-40. Usage: {@code FreezeCli <repo> freeze|unfreeze|status|verify-frozen <state-dir> <unit>...}.
 */
public final class FreezeCli {

    private FreezeCli() {
    }

    public static void main(String[] args) throws Exception {
        Au9Guard.requireAuthorized(Path.of(args[0]).toAbsolutePath());
        ServiceFreeze f = ServiceFreeze.forThisHost(Path.of(args[2]));
        List<String> units = List.of(args).subList(3, args.length);
        List<String> out = switch (args[1]) {
            case "freeze" -> f.freeze(units);
            case "unfreeze" -> f.unfreeze(units);
            case "status" -> f.states(units);
            case "verify-frozen" -> units.stream().map(u -> {
                try {
                    return u + " " + f.notFrozen(u).map(x -> "NOT FROZEN: " + x).orElse("FROZEN");
                } catch (java.io.IOException e) {
                    return u + " UNREADABLE: " + e.getMessage();
                }
            }).toList();
            default -> throw new IllegalArgumentException("unknown command " + args[1]);
        };
        out.forEach(System.out::println);
    }
}
