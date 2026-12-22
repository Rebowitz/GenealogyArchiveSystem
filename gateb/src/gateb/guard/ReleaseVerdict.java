package gateb.guard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

/**
 * TEST-ONLY. The admitted in-job check's verdict and its <b>one-use</b> in-process consumption (D4-46 Assignment 40 §2.5;
 * Assignment 41 K-10 conditions; implemented under Assignment 44).
 * <p>
 * The formal in-job approval check, and only it, writes {@value #VERDICT} under {@code $RUNNER_TEMP} (outside the
 * workspace) when it admits. {@link #consume} is called by the formal entry point before any proof effect. It re-checks
 * the run, attempt, cell, release commit, executable and the recomputed scope digest against the verdict, then
 * <b>consumes</b> it by creating the marker {@value #CONSUMED} exclusively ({@code CREATE_NEW}): exactly one consumer
 * can create it, and while it exists every further consumption refuses, whatever its content. A missing, foreign, stale
 * or restored verdict, a racing consumer, a second invocation in the job, a control scope, or any retired or mixed
 * authority refuses with exit 3. One verdict therefore authorizes one execution only.
 */
public final class ReleaseVerdict {

    public static final String VERDICT = "gateb-release.verdict";
    public static final String CONSUMED = "gateb-release.consumed";
    public static final String HEADER = "GAS-GATEB-VERDICT v1";

    private ReleaseVerdict() {
    }

    /** What one consumed verdict authorizes. */
    public record Binding(String run, String attempt, String cell, String release, String executable, String scopeSha256,
                          ReleaseScope.Scope scope) {
        public String runTag() {
            return run + "-" + attempt;
        }
    }

    public static final class Refused extends Exception {
        private static final long serialVersionUID = 1L;

        public Refused(String why) {
            super(why);
        }
    }

    static String render(String run, String attempt, String cell, String release, String executable, String scopeSha) {
        return HEADER + "\nrun=" + run + "\nattempt=" + attempt + "\ncell=" + cell + "\nrelease=" + release + "\nexecutable="
                + executable + "\nscope-sha256=" + scopeSha + "\n";
    }

    /** Written by the admitting formal check only (exclusive creation; never by control mode). */
    public static Path write(Path dir, String run, String attempt, String cell, String release, String executable, String scopeSha)
            throws IOException {
        Path f = dir.resolve(VERDICT);
        Files.writeString(f, render(run, attempt, cell, release, executable, scopeSha), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return f;
    }

    /**
     * Consumes the verdict in {@code dir} for this process. {@code scopeBytes} and {@code head} are read from the job's own
     * checkout (git blob at HEAD; {@code git rev-parse HEAD}).
     */
    public static Binding consume(Path dir, String cell, Map<String, String> env, byte[] scopeBytes, String head, boolean legacyRecord,
                                  boolean persistentRecord) throws Refused {
        if (env.get(Au9Guard.ENV) != null && !env.get(Au9Guard.ENV).isEmpty()) {
            throw new Refused(Au9Guard.ENV + " is set: retired authority present (DA-3)");
        }
        if (legacyRecord) {
            throw new Refused(Au9Guard.RECORD + " exists: retired authority present (DA-3)");
        }
        if (persistentRecord || env.get(Au9Guard.PERSISTENT_ENV) != null) {
            throw new Refused("a persistent-preparation context is present");
        }
        if (env.get(ShakedownGuard.ENV) != null) {
            throw new Refused(ShakedownGuard.ENV + " is set: proof and shakedown never mix");
        }
        ReleaseScope.Parsed p = ReleaseScope.parse(scopeBytes);
        if (p.scope() == null) {
            throw new Refused("release scope refused at the point of use: " + p.refusal());
        }
        ReleaseScope.Scope s = p.scope();
        if (!s.formal()) {
            throw new Refused("kind=control never executes proofs (DA-7 barrier)");
        }
        if (dir == null) {
            throw new Refused("RUNNER_TEMP is not set: no verdict location");
        }
        Path v = dir.resolve(VERDICT);
        if (!Files.isRegularFile(v, LinkOption.NOFOLLOW_LINKS)) {
            throw new Refused("no admitted verdict for this job (" + v + "): the in-job approval check did not admit this run");
        }
        String text;
        try {
            text = Files.readString(v, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new Refused("verdict unreadable: " + e.getClass().getSimpleName());
        }
        String run = env.get("GITHUB_RUN_ID");
        String attempt = env.get("GITHUB_RUN_ATTEMPT");
        String sha = env.get("GITHUB_SHA");
        if (!"1".equals(attempt)) {
            throw new Refused("run attempt " + attempt + " is not 1 (replay refuses)");
        }
        if (sha == null || !sha.equals(head)) {
            throw new Refused("the checked-out head " + head + " is not the run's commit " + sha);
        }
        String expected = render(run, attempt, cell, sha, s.executable(), s.sha256());
        if (!text.equals(expected)) {
            throw new Refused("verdict does not match this run, attempt, cell, release commit, executable and recomputed scope digest "
                    + "(copied, stale or foreign verdict)");
        }
        Path marker = dir.resolve(CONSUMED);
        try {
            Files.writeString(marker, expected, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException e) {
            throw new Refused("the verdict has already been consumed in this job (" + marker + "): one verdict, one execution");
        } catch (IOException e) {
            throw new Refused("consumption marker could not be created: " + e.getClass().getSimpleName());
        }
        try {
            Files.delete(v);
        } catch (IOException e) {
            throw new Refused("the consumed verdict could not be removed: " + e.getClass().getSimpleName());
        }
        return new Binding(run, attempt, cell, sha, s.executable(), s.sha256(), s);
    }
}
