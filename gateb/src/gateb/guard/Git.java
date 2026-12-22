package gateb.guard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * TEST-ONLY read-only git facts for the release decision (D4-46 Assignment 44). Digests are always taken over git
 * blobs ({@code git cat-file blob <rev>:<path>}), never over working-tree bytes, so Windows line-ending conversion cannot
 * change them. Any git failure yields "unknown" (null), which the decision treats as a refusal.
 */
public final class Git {

    private Git() {
    }

    record Result(int exit, byte[] out) {
    }

    static Result run(Path root, String... args) {
        List<String> cmd = new ArrayList<>(List.of("git", "-C", root.toString()));
        cmd.addAll(Arrays.asList(args));
        try {
            Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream in = p.getInputStream()) {
                in.transferTo(o);
            }
            if (!p.waitFor(120, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Result(-1, new byte[0]);
            }
            return new Result(p.exitValue(), o.toByteArray());
        } catch (IOException e) {
            return new Result(-2, new byte[0]);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-3, new byte[0]);
        }
    }

    /** The blob bytes of {@code path} at {@code rev}, or null when absent or unreadable. */
    public static byte[] blob(Path root, String rev, String path) {
        Result r = run(root, "cat-file", "blob", rev + ":" + path);
        return r.exit() == 0 ? r.out() : null;
    }

    public static String head(Path root) {
        Result r = run(root, "rev-parse", "--verify", "HEAD");
        return r.exit() == 0 ? new String(r.out(), StandardCharsets.US_ASCII).strip() : null;
    }

    /** True or false when git answers; false when it cannot (unknown history refuses). */
    public static boolean isAncestor(Path root, String ancestor, String rev) {
        return run(root, "merge-base", "--is-ancestor", ancestor, rev).exit() == 0;
    }

    /** Paths changed between two commits, or null when git cannot say. */
    public static List<String> changed(Path root, String from, String to) {
        Result r = run(root, "diff", "--name-only", "--no-renames", from, to);
        if (r.exit() != 0) {
            return null;
        }
        String s = new String(r.out(), StandardCharsets.UTF_8);
        List<String> l = new ArrayList<>();
        for (String line : s.split("\n")) {
            if (!line.isBlank()) {
                l.add(line.strip());
            }
        }
        return l;
    }
}
