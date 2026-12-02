package gateb.guard;

import java.nio.file.Path;

/**
 * TEST-ONLY command-line form of {@link ShakedownGuard} for the workflow. Prints the verdict; exit status 0 when a
 * shakedown is invoked, 4 otherwise. Argument: the repository root.
 */
public final class ShakedownGuardMain {

    private ShakedownGuardMain() {
    }

    public static void main(String[] args) {
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        ShakedownGuard.Verdict v = ShakedownGuard.evaluate(root);
        System.out.println((v.authorized() ? "INVOKED: " : "REFUSED: ") + v.detail());
        System.exit(v.authorized() ? 0 : 4);
    }
}
