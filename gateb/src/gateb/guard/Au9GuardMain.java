package gateb.guard;

import java.nio.file.Path;

/**
 * TEST-ONLY command-line form of {@link Au9Guard}. The decision-level AU-9 authority is retired (D4-46 Assignment 40
 * DA-3; Assignment 44): it always refuses, with exit status 3, and states why. Formal release uses {@link ReleaseMain}.
 * Argument: the repository root.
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
