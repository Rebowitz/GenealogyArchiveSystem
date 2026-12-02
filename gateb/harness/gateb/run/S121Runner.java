package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Launched;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY §12.1 runner (plan §5.8; contract §12.1), variant B: busy reclaim and refusal. Variants A and C are not yet
 * implemented (recorded NOT RUN by the dispatcher).
 * <p>
 * B-1: a RECEIVING operation B whose interval owner (application subject W1, receiving with a held body) is killed and
 * <b>confirmed exited</b>, so T-6 reaches NOWAIT. A renewal transaction for B, issued by a named holder backend with the
 * prototype's own single-row renewal statement ({@code FileOperationRepository.renewReceiver}), is held by a
 * server-side barrier in a BEFORE ROW trigger, i.e. after B's row lock and before its transaction ends. The holder's
 * placement is established live (unique arming consumed by that statement; its backend waiting on exactly that
 * barrier's key) and corroborated by B-2's 55P03; no tuple entry in {@code pg_locks} is relied on.
 * B-2: T-6 for B from W2 must give 55P03 with rollback of the whole attempt: unchanged {@code effect_interval_id}, no
 * event, no replacement effect. B-3: the holder is released; its transaction ends; a separately recorded fresh reclaim
 * must commit. Application retries are disabled: each attempt is one recorded controller-directed command.
 */
public final class S121Runner implements ItemRunner {

    private static final Duration T = Duration.ofSeconds(120);

    @Override
    public String item() {
        return "12.1";
    }

    @Override
    public void run(Context ctx) throws Exception {
        var ev = ctx.cases().evidence();
        Path tmp = Files.createTempDirectory("gateb-121");
        List<Launched> subjects = new ArrayList<>();
        Launcher launcher = new Launcher(Files.createDirectories(tmp.resolve("work")), null, null);
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ev); ScratchApp app = ScratchApp.create(w, tmp, 4);
             Connection observer = w.connect(w.observer(), w.database(), "observer-reads-named-tables")) {
            ev.event("settings", Map.copyOf(w.settings()));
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
            Launched w1 = launcher.launchApp("W1b", env);
            Launched w2 = launcher.launchApp("W2b", env);
            subjects.add(w1);
            subjects.add(w2);
            Map<String, Object> e = new LinkedHashMap<>();

            // B-1: W1 receiving B (token set in the inserting transaction), then killed and confirmed exited.
            launcher.send(w1, "receive-hold v121b 1024");
            UUID b = null;
            for (int i = 0; i < 400 && b == null; i++) {
                b = opByKey(observer, "v121b");
                Thread.sleep(50);
            }
            if (b == null) {
                ctx.cases().record(item(), "B", Outcome.INVALID, "the RECEIVING operation was not established");
                return;
            }
            UUID oldInterval = interval(observer, b);
            launcher.kill(w1);
            var exit = launcher.confirmExit(w1, T);
            e.put("B", b.toString());
            e.put("oldInterval", String.valueOf(oldInterval));
            e.put("w1Exit", exit.orElse("NOT CONFIRMED"));

            // The holder: the prototype's renewal statement on the harness's runtime pool, held after B's row lock.
            String holderApp = "genealogy-archive-gateb-runtime";
            w.arm(holderApp, b, "renew", "b-holder");
            String b2;
            List<Integer> holder;
            boolean holderAlive;
            UUID intervalAfterB2;
            int eventsAfterB2;
            try (Connection barrier = w.holdBarrier("b-holder")) {
                final UUID op = b;
                CompletableFuture<Boolean> renewal = CompletableFuture.supplyAsync(
                        () -> app.preservation().context().operations().renewReceiver(op));
                holder = List.of();
                for (int i = 0; i < 200 && holder.isEmpty(); i++) {
                    holder = w.waitingAtBarrier(holderApp, "b-holder");
                    Thread.sleep(50);
                }
                e.put("holderAtBarrier", holder);
                // B-2: one controller-directed T-6 attempt for B.
                b2 = call(launcher, w2, "reclaim " + b);
                intervalAfterB2 = interval(observer, b);
                eventsAfterB2 = reclaimEvents(observer, b);
                holderAlive = !holder.isEmpty() && w.waitingAtBarrier(holderApp, "b-holder").equals(holder);
                e.put("B-2", b2);
                e.put("intervalAfterB2", String.valueOf(intervalAfterB2));
                e.put("reclaimEventsAfterB2", eventsAfterB2);
                e.put("holderStillAtBarrier", holderAlive);
                barrier.close(); // B-3: release the holder
                e.put("holderRenewalResult", String.valueOf(renewal.get()));
            }
            String b3 = call(launcher, w2, "reclaim " + b);
            UUID intervalAfterB3 = interval(observer, b);
            e.put("B-3 (fresh attempt)", b3);
            e.put("intervalAfterB3", String.valueOf(intervalAfterB3));
            e.put("reclaimEventsAfterB3", reclaimEvents(observer, b));
            ev.event("12.1 B", e);
            boolean invalid = exit.isEmpty() || holder.isEmpty() || !holderAlive;
            boolean b2ok = b2.contains("55P03") && oldInterval.equals(intervalAfterB2) && eventsAfterB2 == 0;
            boolean b3ok = b3.startsWith("HELD") && reclaimEvents(observer, b) == 1;
            ctx.cases().record(item(), "B", invalid ? Outcome.INVALID : b2ok && b3ok ? Outcome.PASS : Outcome.FAIL,
                    invalid ? "precondition not established (exit " + e.get("w1Exit") + ", holder " + holder + ", alive "
                            + holderAlive + ")"
                            : "B-2: " + b2 + "; interval unchanged " + oldInterval.equals(intervalAfterB2) + ", events "
                            + eventsAfterB2 + "; B-3 fresh attempt after the holder ended: " + b3 + ", reclaim events "
                            + reclaimEvents(observer, b));
            launcher.send(w2, "halt");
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

    private static final Pattern STARTED = Pattern.compile("STARTED (\\d+) (.*)$");

    private static String call(Launcher launcher, Launched s, String command) throws Exception {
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

    private static UUID opByKey(Connection observer, String key) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT operation_id FROM gas.file_operation WHERE item_key = ?")) {
            p.setString(1, key);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getObject(1, UUID.class) : null;
            }
        }
    }

    private static UUID interval(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT effect_interval_id FROM gas.file_operation WHERE operation_id = ?")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getObject(1, UUID.class);
            }
        }
    }

    private static int reclaimEvents(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT count(*) FROM gas.file_operation_event "
                + "WHERE operation_id = ? AND detail LIKE 'EFFECT_OWNER_RECLAIMED%'")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
