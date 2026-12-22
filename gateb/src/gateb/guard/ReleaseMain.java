package gateb.guard;

import gateb.evidence.JsonParse;
import gateb.evidence.LogLines;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY command line of the hosted release (D4-46 Assignment 40 §2.3–2.5; implemented under Assignment 44).
 * <ul>
 *   <li>{@code guard <repo>}: the pre-approval guard job. Prints the verdict and, when eligible, the release comment the
 *       owner may use only after comparing each value with independently obtained ones. Writes {@code formal-eligible},
 *       {@code control-eligible} and {@code fail-after} to {@code $GITHUB_OUTPUT}. Always exits 0 (a refusal skips the
 *       protected jobs).</li>
 *   <li>{@code check <repo> <cell> formal|control}: the in-job approval check, step 1 of the protected job. Reads this
 *       run's review record with the job's read-only token and decides. Formal mode writes the one-use verdict under
 *       {@code $RUNNER_TEMP} when it admits; control mode never writes one. Exit 0 when (would) admit, 3 otherwise.</li>
 * </ul>
 */
public final class ReleaseMain {

    private ReleaseMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: guard <repo> | check <repo> <cell> formal|control");
            System.exit(2);
        }
        Path root = Path.of(args[1]).toAbsolutePath().normalize();
        Map<String, String> env = System.getenv();
        if (args[0].equals("guard")) {
            guard(root, env);
        } else if (args[0].equals("check") && args.length == 4) {
            ReleaseDecision.Mode mode = switch (args[3]) {
                case "formal" -> ReleaseDecision.Mode.FORMAL;
                case "control" -> ReleaseDecision.Mode.CONTROL;
                default -> null;
            };
            if (mode == null) {
                System.err.println("mode must be formal or control");
                System.exit(2);
            }
            System.exit(check(root, args[2], mode, env));
        } else {
            System.err.println("unknown command");
            System.exit(2);
        }
    }

    public static ReleaseDecision.Facts facts(ReleaseDecision.Stage stage, ReleaseDecision.Mode mode, Path root, String cell,
                                       Map<String, String> env, ReleaseDecision.Approvals ap) {
        byte[] scope = Git.blob(root, "HEAD", ReleaseScope.PATH);
        ReleaseScope.Parsed p = ReleaseScope.parse(scope);
        String e = p.scope() == null ? null : p.scope().executable();
        boolean anc = e != null && Git.isAncestor(root, e, "HEAD");
        List<String> changed = e == null ? null : Git.changed(root, e, "HEAD");
        byte[] partition = p.scope() == null ? null : Git.blob(root, "HEAD", p.scope().partition());
        boolean legacyRecord = Files.exists(root.resolve(Au9Guard.RECORD)) || Git.blob(root, "HEAD", Au9Guard.RECORD) != null;
        boolean persistent = env.get(Au9Guard.PERSISTENT_ENV) != null || Files.exists(root.resolve(Au9Guard.PERSISTENT_RECORD));
        return new ReleaseDecision.Facts(stage, mode, scope, e, anc, changed, partition, Git.head(root), env.get("GITHUB_EVENT_NAME"),
                env.get("GITHUB_REF"), env.get("GITHUB_RUN_ATTEMPT"), env.get("GITHUB_RUN_ID"), env.get("GITHUB_SHA"),
                env.get("GITHUB_REPOSITORY"), env.get("GITHUB_WORKFLOW_REF"), cell, env.get(Au9Guard.ENV), legacyRecord, persistent,
                env.get(ShakedownGuard.ENV) != null, false, ap);
    }

    static void guard(Path root, Map<String, String> env) throws IOException {
        ReleaseDecision.Verdict v = ReleaseDecision.evaluate(facts(ReleaseDecision.Stage.GUARD, null, root, null, env, null));
        boolean formal = v.admit() && "formal".equals(v.kind());
        boolean control = v.admit() && "control".equals(v.kind());
        System.out.println("RELEASE GUARD (pre-approval): " + (v.admit() ? "ELIGIBLE" : "REFUSED") + " — " + v.reason());
        if (v.scope() != null) {
            System.out.println("RELEASE GUARD: scope kind=" + v.scope().kind() + " label=" + v.scope().label() + " executable(E)="
                    + v.scope().executable() + " release(R)=" + env.get("GITHUB_SHA") + " scope-sha256=" + v.scope().sha256()
                    + " partition=" + v.scope().partition() + " partition-sha256=" + v.scope().partitionSha256() + " period="
                    + v.scope().period() + " preserve=" + v.scope().preserve());
        }
        if (v.admit()) {
            System.out.println("RELEASE GUARD: expected approval comment for " + ReleaseDecision.ENVIRONMENT
                    + " (use it only after comparing run, commit and scope digest with independently obtained values):");
            System.out.println(v.expectedComment());
            System.out.println("::notice title=Release guard (" + v.kind() + ")::eligible, awaiting approval of run " + env.get("GITHUB_RUN_ID"));
        } else {
            System.out.println("::notice title=Release guard::refused: " + v.reason().replace("\n", " "));
        }
        String out = env.get("GITHUB_OUTPUT");
        if (out != null) {
            Files.writeString(Path.of(out), "formal-eligible=" + formal + "\ncontrol-eligible=" + control + "\nfail-after="
                    + (control && v.scope().failAfter()) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }

    static int check(Path root, String cell, ReleaseDecision.Mode mode, Map<String, String> env) throws IOException, InterruptedException {
        ReleaseDecision.Approvals ap = null;
        for (int attempt = 1; attempt <= 4; attempt++) {
            ap = fetch(env);
            boolean empty = ap.error() == null && ap.status() == 200 && ap.complete() && ap.body() instanceof List<?> l && l.isEmpty();
            if (!empty) {
                break;
            }
            System.out.println("APPROVAL CHECK: review record empty (read " + attempt + " of 4); re-reading in 15 s (an empty record refuses)");
            Thread.sleep(15_000);
        }
        ReleaseDecision.Verdict v = ReleaseDecision.evaluate(facts(ReleaseDecision.Stage.CHECK, mode, root, cell, env, ap));
        String label = mode == ReleaseDecision.Mode.CONTROL ? "CONTROL VERDICT" : "APPROVAL CHECK";
        System.out.println(label + " (" + mode + ", cell " + cell + ", run " + env.get("GITHUB_RUN_ID") + " attempt "
                + env.get("GITHUB_RUN_ATTEMPT") + "): " + (v.admit() ? "ADMIT" : "REFUSED") + " — " + v.reason());
        if (!v.admit()) {
            System.out.println("::error title=" + label + " refused::" + v.reason().replace("\n", " "));
            return 3;
        }
        if (mode == ReleaseDecision.Mode.FORMAL) {
            String dir = env.get("RUNNER_TEMP");
            if (dir == null) {
                System.out.println("APPROVAL CHECK: REFUSED — RUNNER_TEMP not set, no verdict location");
                return 3;
            }
            Path f = ReleaseVerdict.write(Path.of(dir), env.get("GITHUB_RUN_ID"), env.get("GITHUB_RUN_ATTEMPT"), cell, env.get("GITHUB_SHA"),
                    v.scope().executable(), v.scope().sha256());
            System.out.println("APPROVAL CHECK: one-use verdict written outside the workspace: " + f);
        } else {
            System.out.println("CONTROL VERDICT: no verdict written; the control job has no harness, runner or evidence step");
        }
        return 0;
    }

    /** Reads this run's review record; never follows redirects; any error, truncation or next page refuses. */
    static ReleaseDecision.Approvals fetch(Map<String, String> env) {
        String api = env.getOrDefault("GITHUB_API_URL", "https://api.github.com");
        String url = api + "/repos/" + env.get("GITHUB_REPOSITORY") + "/actions/runs/" + env.get("GITHUB_RUN_ID") + "/approvals";
        String token = env.get("GITHUB_TOKEN");
        try {
            HttpClient c = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(20)).build();
            HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/vnd.github+json").header("X-GitHub-Api-Version", "2022-11-28").GET();
            if (token != null && !token.isEmpty()) {
                rb.header("Authorization", "Bearer " + token);
            }
            HttpResponse<byte[]> r = c.send(rb.build(), HttpResponse.BodyHandlers.ofByteArray());
            String body = new String(r.body(), StandardCharsets.UTF_8);
            boolean next = r.headers().allValues("link").stream().anyMatch(l -> l.contains("rel=\"next\""));
            long declared = r.headers().firstValueAsLong("content-length").orElse(-1);
            boolean truncated = declared >= 0 && declared != r.body().length;
            System.out.println("APPROVAL RECORD: GET " + url + " -> HTTP " + r.statusCode() + ", " + r.body().length + " bytes, sha256 "
                    + LogLines.hex(LogLines.sha256(r.body())) + (next ? ", NEXT PAGE PRESENT" : "") + (truncated ? ", TRUNCATED" : ""));
            System.out.println("APPROVAL RECORD BODY: " + body.replace('\n', ' '));
            if (r.statusCode() != 200) {
                return new ReleaseDecision.Approvals(r.statusCode(), false, null, null);
            }
            Object parsed;
            try {
                parsed = JsonParse.parse(body);
            } catch (IllegalArgumentException e) {
                return new ReleaseDecision.Approvals(200, false, "malformed JSON: " + e.getMessage(), null);
            }
            return new ReleaseDecision.Approvals(200, !next && !truncated, null, parsed);
        } catch (IOException e) {
            return new ReleaseDecision.Approvals(0, false, e.getClass().getSimpleName() + ": " + e.getMessage(), null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ReleaseDecision.Approvals(0, false, "interrupted", null);
        } catch (RuntimeException e) {
            return new ReleaseDecision.Approvals(0, false, e.getClass().getSimpleName() + ": " + e.getMessage(), null);
        }
    }
}
