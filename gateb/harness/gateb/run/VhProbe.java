package gateb.run;

import gateb.guard.Au9Guard;
import gateb.identity.MachineIdentifier;

import java.nio.file.Path;

/**
 * TEST-ONLY V-H probe (plan §5.5 test points 1–4). <b>Refuses unless AU-9 is recorded.</b> Run once under each
 * service account and the administrative account (the account launch is part of the VM procedure). Prints one line:
 * {@code account, source, VALID value | REFUSED reason}. No fallback source is consulted (D4-34).
 */
public final class VhProbe {

    public static void main(String[] args) {
        Au9Guard.requireAuthorized(Path.of("").toAbsolutePath());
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
