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
        if (args.length == 2 && args[0].equals("--stamp")) {
            // D4-43 CP-04: written by gateb/build.sh|ps1 right after compilation: the gateb/src tree these classes came from.
            Path repo = Path.of(args[1]).toAbsolutePath();
            Path classes = PersistentGuard.loadedClassTree();
            String src = PersistentGuard.treeSha256(repo.resolve("gateb/src"));
            if (classes == null || src.equals("unreadable")) {
                System.err.println("cannot stamp: class tree or gateb/src unreadable");
                System.exit(1);
            }
            try {
                java.nio.file.Files.writeString(classes.resolve(PersistentGuard.SOURCES_STAMP), src + "\n", java.nio.charset.StandardCharsets.US_ASCII);
            } catch (java.io.IOException e) {
                System.err.println("cannot stamp: " + e.getMessage());
                System.exit(1);
            }
            System.out.println("stamped " + PersistentGuard.SOURCES_STAMP + "=" + src);
            return;
        }
        if (args.length != 1) {
            System.err.println("usage: PersistentBindingMain <repo> | --stamp <repo>");
            System.exit(64);
        }
        Path repo = Path.of(args[0]).toAbsolutePath();
        System.out.println("build_sha256=" + PersistentGuard.treeSha256(PersistentGuard.loadedClassTree()));
        System.out.println("scripts_sha256=" + PersistentGuard.treeSha256(repo.resolve("gateb/vm")));
        System.out.println("jdk=" + Runtime.version());
    }
}
