package gateb.run;

import gateb.guard.PersistentGuard;
import gateb.identity.MachineIdentifier;

import java.nio.file.Path;

/**
 * TEST-ONLY V-H probe (plan §5.5 test points 1–4). <b>Refuses unless the separate persistent-preparation authority (D4-41 CP-06) covers it.</b> Run once under each
 * service account and the administrative account (the account launch is part of the VM procedure). Prints one line:
 * {@code account, source, VALID value | REFUSED reason}. No fallback source is consulted (D4-34).
 */
public final class VhProbe {

    public static void main(String[] args) {
        // D4-41 CP-06: V-H 5/6 run only under the separate persistent-preparation authority (never AU-9).
        if (args.length != 2 || !(args[1].equals("V-H-5") || args[1].equals("V-H-6"))) {
            System.err.println("usage: VhProbe <guest> V-H-5|V-H-6");
            System.exit(64);
        }
        Path repo = Path.of("").toAbsolutePath();
        // D4-43 CP-04: the single admission entry (generation high-water mark; attributable admission line binding the
        // record digest and the authority medium descriptor, which export cross-checks against the attachment ledger).
        PersistentGuard.Verdict admitted = gateb.identity.PersistentRequests.admit(repo, args[1], "record", args[0], false, null);
        System.out.println("LABEL=" + PersistentGuard.CLASSIFICATION);
        System.out.println(gateb.identity.PersistentRequests.admissionLine(admitted));
        String account = System.getProperty("user.name");
        MachineIdentifier.Result r = MachineIdentifier.read();
        if (r instanceof MachineIdentifier.Valid v) {
            System.out.println("V-H account=" + account + " source=" + v.source() + " VALID " + v.value());
        } else if (r instanceof MachineIdentifier.Refused f) {
            System.out.println("V-H account=" + account + " source=" + f.source() + " REFUSED " + f.reason());
            System.exit(2);
        }
    }
}
