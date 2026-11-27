package gateb.guard;

import java.nio.file.Path;

/**
 * TEST-ONLY command-line form of {@link Au9Guard} for the workflow. Prints the verdict; exit status 0 when AU-9 is
 * recorded, 3 otherwise. Argument: the repository root.
 */
public final class Au9GuardMain {

    private Au9GuardMain() {
    }

    public static void main(String[] args) {
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        Au9Guard.Verdict v = Au9Guard.evaluate(root);
        System.out.println((v.authorized() ? "AUTHORIZED: " : "REFUSED: ") + v.detail());
        System.exit(v.authorized() ? 0 : 3);
    }
}
