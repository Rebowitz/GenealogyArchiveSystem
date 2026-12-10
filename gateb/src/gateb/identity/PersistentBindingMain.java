package gateb.identity;

import gateb.guard.PersistentGuard;

import java.nio.file.Path;

/**
 * TEST-ONLY D4-42 FC-05, READ-ONLY: prints the executable-binding values a persistent-preparation record must name:
 * {@code build_sha256} (the class tree this program was loaded from, i.e. {@code gateb/target/classes} built by
 * {@code gateb/build.sh} from the pinned clean checkout), {@code scripts_sha256} (the checkout's {@code gateb/vm} tree)
 * and {@code jdk}. Changes nothing and needs no authority. Usage: {@code PersistentBindingMain <repo>}.
 */
public final class PersistentBindingMain {

    private PersistentBindingMain() {
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("usage: PersistentBindingMain <repo>");
            System.exit(64);
        }
        Path repo = Path.of(args[0]).toAbsolutePath();
        System.out.println("build_sha256=" + PersistentGuard.treeSha256(PersistentGuard.loadedClassTree()));
        System.out.println("scripts_sha256=" + PersistentGuard.treeSha256(repo.resolve("gateb/vm")));
        System.out.println("jdk=" + Runtime.version());
    }
}
