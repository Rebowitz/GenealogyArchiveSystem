package gateb.maint;

import gateb.guard.PersistentGuard;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * TEST-ONLY D4-41 CP-06 / D-8: the maintenance-tool M-2 freeze and X-3 (d) restoration of {@link ServiceFreeze}, from
 * the command line, for the owner-hosted Linux persistent VM schedule ({@code gateb/vm/README.md} Step 9).
 * <b>Refuses unless the separate persistent-preparation authority covers this guest, schedule
 * {@code D-8-linux-exclusion} and the operation</b> ({@link PersistentGuard}; AU-9 never applies). Usage:
 * {@code FreezeCli <repo> <guest> freeze|unfreeze|status|verify-frozen <state-dir> <unit>...}.
 * <p>
 * Exit status (actionable, never text-only): 0 success; 4 a unit is NOT FROZEN or UNREADABLE (verify-frozen); 5 the
 * freeze or restoration failed (the snapshot is kept); 3 refused by the guard; 64 usage.
 */
public final class FreezeCli {

    private FreezeCli() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 5) {
            System.err.println("usage: FreezeCli <repo> <guest> freeze|unfreeze|status|verify-frozen <state-dir> <unit>...");
            System.exit(64);
        }
        Path repo = Path.of(args[0]).toAbsolutePath();
        String op = args[2].equals("unfreeze") ? "resume" : "record";
        PersistentGuard.Verdict admitted = gateb.identity.PersistentRequests.admit(repo, "D-8-linux-exclusion", op, args[1], false, null);
        // D4-44 CP-02: the admission of this phase is already recorded in the scheduled attempt directory (the restoration
        // state stays in its root-only directory); the operator's record of the output is the scheduled member there.
        ServiceFreeze f = ServiceFreeze.forThisHost(Path.of(args[3]));
        String authority = gateb.identity.PersistentRequests.admissionLine(admitted) + " OPERATION=" + op + " AT=" + java.time.Instant.now() + "\n";
        java.nio.file.Files.createDirectories(Path.of(args[3]));
        java.nio.file.Files.writeString(Path.of(args[3]).resolve("AUTHORITY-ADMISSIONS.txt"), authority, java.nio.charset.StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        System.out.print(authority);
        List<String> units = List.of(args).subList(4, args.length);
        System.out.println("LABEL=" + PersistentGuard.CLASSIFICATION);
        try {
            switch (args[2]) {
                case "freeze" -> f.freeze(units).forEach(System.out::println);
                case "unfreeze" -> f.unfreeze(units).forEach(System.out::println);
                case "status" -> f.states(units).forEach(System.out::println);
                case "verify-frozen" -> {
                    boolean all = true;
                    for (String u : units) {
                        String line;
                        try {
                            Optional<String> nf = f.notFrozen(u);
                            line = u + " " + nf.map(x -> "NOT FROZEN: " + x).orElse("FROZEN");
                            all &= nf.isEmpty();
                        } catch (java.io.IOException e) {
                            line = u + " UNREADABLE: " + e.getMessage();
                            all = false;
                        }
                        System.out.println(line);
                    }
                    if (!all) {
                        gateb.identity.PersistentRequests.closeAttempt(admitted, "FAILED");
                        System.exit(4);
                    }
                }
                default -> {
                    System.err.println("unknown command " + args[2]);
                    System.exit(64);
                }
            }
        } catch (java.io.IOException e) {
            System.err.println("FAILED: " + e.getMessage());
            gateb.identity.PersistentRequests.closeAttempt(admitted, "FAILED");
            System.exit(5);
        }
        if (gateb.identity.PersistentRequests.lastPhase(admitted)) {
            gateb.identity.PersistentRequests.closeAttempt(admitted, "COMPLETE");
        }
    }
}
