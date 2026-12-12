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
        // D4-44 CP-02: the probe's record is the scheduled member vh-probe.txt of the admitted attempt.
        java.nio.file.Path out = gateb.identity.PersistentRequests.attemptDirectory(admitted).resolve("vh-probe.txt");
        StringBuilder rec = new StringBuilder("LABEL=" + PersistentGuard.CLASSIFICATION.replace(' ', '_') + "\n"
                + gateb.identity.PersistentRequests.admissionLine(admitted) + "\n");
        String account = System.getProperty("user.name");
        MachineIdentifier.Result r = MachineIdentifier.read();
        boolean valid = r instanceof MachineIdentifier.Valid;
        if (r instanceof MachineIdentifier.Valid v) {
            rec.append("V-H account=" + account + " source=" + v.source() + " VALID " + v.value() + "\n");
        } else if (r instanceof MachineIdentifier.Refused f) {
            rec.append("V-H account=" + account + " source=" + f.source() + " REFUSED " + f.reason() + "\n");
        }
        System.out.print(rec);
        try {
            java.nio.file.Files.writeString(out, rec, java.nio.charset.StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW,
                    java.nio.file.StandardOpenOption.WRITE, java.nio.file.StandardOpenOption.DSYNC);
        } catch (java.io.IOException e) {
            gateb.identity.PersistentRequests.closeAttempt(admitted, "FAILED");
            System.exit(5);
        }
        gateb.identity.PersistentRequests.closeAttempt(admitted, valid ? "COMPLETE" : "FAILED");
        if (!valid) {
            System.exit(2);
        }
    }
}
