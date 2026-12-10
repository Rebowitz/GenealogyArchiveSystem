package gateb.identity;

import gateb.guard.PersistentGuard;

import java.nio.file.Path;

/**
 * TEST-ONLY D4-41 CP-06: command-line entry of {@link PersistentGuard} for the host-side VM scripts
 * ({@code gateb/vm/*.ps1}), so that one implementation validates every scoped operation. Usage:
 * {@code PersistentGuardMain <repo> <schedule|-> <operation> <guest|-> host|guest [invoking-script]}. Exit 0 when
 * authorized, 3 when refused, 64 on usage error. D4-42 FC-05: host scripts pass their own path as the invoking script;
 * on success the approved record lines are printed as {@code APPROVED <key>=<value>} for the scripts' at-use checks
 * (guest configuration, media digests).
 */
public final class PersistentGuardMain {

    private PersistentGuardMain() {
    }

    public static void main(String[] args) {
        if ((args.length != 5 && args.length != 6) || !(args[4].equals("host") || args[4].equals("guest"))) {
            System.err.println("usage: PersistentGuardMain <repo> <schedule|-> <operation> <guest|-> host|guest [invoking-script]");
            System.exit(64);
        }
        Path repo = Path.of(args[0]).toAbsolutePath();
        PersistentGuard.Verdict v = PersistentGuard.require(repo, PersistentRequests.requestFor(repo, args[1].equals("-") ? null : args[1],
                args[2], args[3].equals("-") ? null : args[3], args[4].equals("host"), args.length == 6 ? args[5] : null));
        v.record().forEach((k, val) -> System.out.println("APPROVED " + k + "=" + val));
        System.exit(0);
    }
}
