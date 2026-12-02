package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.fo.FoAnalyzer;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Launched;
import gateb.run.RunMode.Outcome;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY F-O runner (plan §5.9 F-O), case "paths": the O prefix is the first lock of every EDT, in PostgreSQL UUID
 * order, on the prototype paths. The subject W2 runs with the statement timeline ({@code gateb.app.SqlTimeline});
 * {@link FoAnalyzer} decides from the recorded per-transaction statements (evidence rule (b)), never from
 * {@code pg_locks}.
 * <p>
 * Exercised here: receiving with the token set in the inserting transaction and per-operation renewal; INGEST promotion;
 * reclaim after a killed writer and the quarantine move and settlement of its partial copy; the receiver's own cleanup
 * of an incomplete upload and recovery's {@code cleanStaging}. The bounded set also names U release and a
 * destruction-shaped multi-operation prefix: whichever of the set the timeline does not show is listed, and the case is
 * then INCONCLUSIVE, never PASS. The contention schedules (opposite discovery order, EDT versus renewal, EDT versus
 * stale CAS) and the forced late discovery are separate cases, not yet implemented.
 */
public final class FoRunner implements ItemRunner {

    private static final Duration T = Duration.ofSeconds(120);
    private static final int SIZE = 3 * (1 << 20) + 777;

    @Override
    public String item() {
        return "F-O";
    }

    @Override
    public void run(Context ctx) throws Exception {
        var ev = ctx.cases().evidence();
        Path tmp = Files.createTempDirectory("gateb-fo");
        Path work = Files.createDirectories(tmp.resolve("work"));
        Launcher launcher = new Launcher(work, null, null);
        List<Launched> subjects = new ArrayList<>();
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ev); ScratchApp app = ScratchApp.create(w, tmp, 4)) {
            Map<String, String> env = new LinkedHashMap<>();
            env.put("GATEB_DB_URL", w.jdbcUrl(w.database()));
            env.put("GATEB_DB_USER", w.runtime().name());
            env.put("GATEB_DB_PASSWORD", w.runtime().password());
            env.put("GATEB_INSTALLATION_ID", w.seed().installationId().toString());
            env.put("GATEB_HOST_ID", w.seed().hostId());
            env.put("GATEB_VOLUME_ID", app.volumeId.toString());
            env.put("GATEB_VOLUME_ROOT", app.volumeRoot.toString());
            env.put("GATEB_STAGING", app.staging.toString());
            env.put("GATEB_CACHE", app.cache.toString());
            env.put("GATEB_ACTOR_ID", app.editor.userId().toString());
            env.put("GATEB_ACTOR_NAME", app.editor.label());
            env.put("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"); // accepted minimum PT1M: renewal every 5 s
            Launched w1 = launcher.launchApp("W1fo", env);
            subjects.add(w1);
            Map<String, String> env2 = new LinkedHashMap<>(env);
            Path timeline = work.resolve("W2fo.timeline");
            env2.put("GATEB_TIMELINE", timeline.toString());
            Launched w2 = launcher.launchApp("W2fo", env2);
            subjects.add(w2);
            Map<String, Object> e = new LinkedHashMap<>();

            // A killed writer leaves a partial copy: W2 reclaims, quarantines and settles it, and completes.
            UUID op1 = staged(launcher, w1, "fo-1");
            call(launcher, w1, "block DURING_COPY");
            launcher.send(w1, "process " + op1);
            launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op1), T);
            launcher.kill(w1);
            e.put("w1Exit", launcher.confirmExit(w1, T).orElse("NOT CONFIRMED"));
            String r1 = "";
            for (int i = 0; i < 20 && !r1.contains("COMPLETED"); i++) {
                r1 = call(launcher, w2, "process " + op1);
                Thread.sleep(500);
            }
            e.put("reclaimAndSettle", r1);
            // An ordinary receive and promotion by W2.
            UUID op2 = staged(launcher, w2, "fo-2");
            e.put("promotion", call(launcher, w2, "process " + op2));
            // A held receiving upload across at least two renewal periods, then an incomplete body: receiver cleanup.
            launcher.send(w2, "receive-hold fo-3 64");
            Thread.sleep(11_000);
            Files.writeString(work.resolve("W2fo.release-BODY"), "release");
            Thread.sleep(2000);
            e.put("recovery", call(launcher, w2, "recover"));
            launcher.send(w2, "halt");
            launcher.confirmExit(w2, T);

            List<String> lines = Files.readAllLines(timeline, StandardCharsets.UTF_8);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(lines);
            String all = String.join("\n", lines);
            Map<String, Boolean> paths = new LinkedHashMap<>();
            paths.put("receiving (token in the inserting transaction)", all.contains("INSERT INTO gas.file_operation"));
            paths.put("per-operation renewal", all.contains("SET receiver_alive_at = clock_timestamp() WHERE state = 'RECEIVING' AND operation_id = ?"));
            paths.put("INGEST promotion", all.contains("'PROMOTING'") || all.contains("PROMOTING"));
            paths.put("quarantine move with settlement", all.contains("gas.quarantine"));
            paths.put("cleanStaging", all.toLowerCase().contains("staging_cleaned"));
            paths.put("U release", all.contains("gas.unresolved_object") && all.contains("RELEASED"));
            paths.put("destruction-shaped multi-operation prefix", v.classes().keySet().stream().anyMatch(k -> !k.contains("(1 row)")
                    && k.startsWith("EDT")));
            List<String> missing = paths.entrySet().stream().filter(x -> !x.getValue()).map(Map.Entry::getKey).toList();
            e.put("timelineLines", lines.size());
            e.put("edts", v.edts());
            e.put("classes", v.classes());
            e.put("violations", v.violations());
            e.put("unclassified", v.unclassified().size() > 20 ? v.unclassified().subList(0, 20) : v.unclassified());
            e.put("pathsExercised", paths);
            ev.event("F-O paths", e);
            Files.copy(timeline, ctx.cases().runDir().resolve("W2fo-timeline.tsv"));
            Outcome o = Outcome.valueOf(v.outcome());
            if (o == Outcome.PASS && !missing.isEmpty()) {
                o = Outcome.INCONCLUSIVE;
            }
            ctx.cases().record(item(), "paths", o, v.edts() + " EDTs; prefix-first/order violations " + v.violations().size()
                    + (v.violations().isEmpty() ? "" : " " + v.violations()) + "; unclassified O writes " + v.unclassified().size() + (v.unclassified().isEmpty() ? "" : " e.g. "
                    + v.unclassified().stream().limit(3).map(u -> u.length() > 300 ? u.substring(0, 300) + "..." : u).toList())
                    + "; classes " + v.classes() + "; paths not exercised: " + (missing.isEmpty() ? "none" : missing));
        } finally {
            for (Launched s : subjects) {
                try {
                    if (launcher.aliveByOs(s)) {
                        launcher.kill(s);
                    }
                } catch (Exception ignored) {
                    // cleanup
                }
            }
        }
    }

    private static UUID staged(Launcher launcher, Launched s, String key) throws Exception {
        String r = call(launcher, s, "receive " + key + " " + SIZE);
        Matcher m = Pattern.compile("op=(\\S+) state=STAGED").matcher(r);
        if (!m.find()) {
            throw new IllegalStateException("not staged: " + r);
        }
        return UUID.fromString(m.group(1));
    }

    private static final Pattern STARTED = Pattern.compile("STARTED (\\d+) (.*)$");

    static String call(Launcher launcher, Launched s, String command) throws Exception {
        int before = launcher.lines(s.name).size();
        launcher.send(s, command);
        int n = -1;
        long deadline = System.nanoTime() + T.toNanos();
        while (n < 0 && System.nanoTime() - deadline < 0) {
            List<String> l = launcher.lines(s.name);
            for (int i = before; i < l.size(); i++) {
                Matcher m = STARTED.matcher(l.get(i));
                if (m.find() && m.group(2).equals(command)) {
                    n = Integer.parseInt(m.group(1));
                }
            }
            Thread.sleep(20);
        }
        return launcher.awaitLine(s.name, Pattern.compile("DONE " + n + " \\S+ (.*)$"), T).group(1);
    }
}
