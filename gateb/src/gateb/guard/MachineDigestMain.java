package gateb.guard;

import gateb.identity.MachineIdentifier;

import java.nio.charset.StandardCharsets;

/**
 * TEST-ONLY D4-41 CP-06, READ-ONLY: prints the SHA-256 of this machine's identifier (Windows MachineGuid; Linux
 * /etc/machine-id), the value a persistent-preparation record names as {@code host_machine_sha256} or as a guest's
 * digest. Never prints the identifier itself and changes nothing; needs no authority.
 */
public final class MachineDigestMain {

    private MachineDigestMain() {
    }

    public static void main(String[] args) {
        MachineIdentifier.Result r = MachineIdentifier.read();
        if (r instanceof MachineIdentifier.Valid v) {
            System.out.println("machine_sha256=" + PersistentGuard.sha256(v.value().getBytes(StandardCharsets.UTF_8)));
        } else {
            System.out.println("machine identifier REFUSED: " + r);
            System.exit(2);
        }
    }
}
