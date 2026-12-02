package gateb.run;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.Manifest;
import gateb.fr.FrEvaluator;
import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;
import gateb.fr.FrRecords.Run;
import gateb.fr.FrRecords.XidSample;
import gateb.fr.FrT0Rule;
import gateb.fr.PerOperationRenewer;
import gateb.fr.ReadbackDispatcher;
import gateb.fr.ReadbackProbe;
import gateb.db.ScratchWorld;
import gateb.app.ScratchApp;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.data.GatebPrototypeHooks;
import org.genealogyarchive.preservation.IngestionService;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TEST-ONLY F-R proof runner (plan §5.9 F-R; §11.1 Q-A; D4-35; D4-37 OD-R10). <b>Refuses unless AU-9 is recorded.</b>
 * <p>
 * Acceptance-load run: {@code N} = 100 concurrent RECEIVING uploads in this one JVM, made through the accepted
 * {@code IngestionService.receive} path with bodies that block before their first byte (so the receivers write
 * nothing to their rows); receiving timeout PT1M, so the accepted interval is 5 s; the instrumented per-operation
 * renewer replaces the receivers' lease renewal for these uploads and is the only writer of their rows; one
 * identifying readback per committed renewal on separate connections in this JVM; no recovery pass runs. Diagnostic
 * runs use other N or timeouts and are labelled diagnostic.
 * <p>
 * Sequence: initial xid8 sample (rule (d)) before any renewal; uploads started and registered; fixed-rate renewal
 * started; precondition P observed online; t0 by {@link FrT0Rule}; at least 60 intervals; all readbacks drained;
 * final xid8 sample; verdict by {@link FrEvaluator}; evidence and SHA-256 manifest.
 * <p>
 * Disclosures for the results review: the t0 rule (GAS-GB-PREP-002); the warm-up reading and its conditions
 * (GAS-GB-PREP-003); the roles (GAS-GB-PREP-007 limitation 5): the renewal under measurement runs as the scratch
 * world's runtime role (the candidate grant of V-R), readbacks and xid samples as the independent observer role, and the
 * harness superuser only builds the world. Upload bodies block before their first byte, so no receiver heartbeat writes
 * the measured rows and the renewer is their only writer (which the transaction-attribution rules need); the load is
 * the plan's: 100 concurrent RECEIVING uploads in one process.
 * <p>
 * Arguments: cell, upload count, receiving timeout seconds, intervals, readback connections, acceptance|diagnostic.
 * Environment: {@code GAS_TEST_DB_URL/USER/PASSWORD} (scratch cluster), repository root as working directory.
 */
public final class FrRunner {

    public static void main(String[] args) throws Exception {
        Path repo = Path.of("").toAbsolutePath();
        RunMode mode = RunMode.proof(repo);
        String cell = args[0];
        int uploads = Integer.parseInt(args[1]);
        long timeoutSeconds = Long.parseLong(args[2]);
        int intervals = Integer.parseInt(args[3]);
        int readbackConnections = Integer.parseInt(args[4]);
        boolean acceptance = "acceptance".equals(args[5]);
        String runId = "fr-" + cell + "-" + uploads + "-" + System.currentTimeMillis();
        Path dir = mode.runDir("F-R", cell, runId);
        Files.createDirectories(dir);
        FrEvaluator.Verdict v = run(dir, repo, runId, uploads, timeoutSeconds, intervals, readbackConnections, acceptance);
        System.out.println("F-R " + mode.wording(RunMode.Outcome.valueOf(v.outcome().name())) + ": " + v.summary());
        System.exit(0);
    }

    static FrEvaluator.Verdict run(Path dir, Path repo, String runId, int uploads, long timeoutSeconds, int intervals, int readbackConnections,
                   boolean acceptance) throws Exception {
        List<Renewal> renewals = new CopyOnWriteArrayList<>();
        List<Readback> readbacks = new CopyOnWriteArrayList<>();
        List<String> defects = new CopyOnWriteArrayList<>();
        Path temp = Files.createTempDirectory("gateb-fr");
        try (EvidenceWriter ev = new EvidenceWriter(dir); ScratchWorld w = ScratchWorld.create(repo, ev);
             ScratchApp fx = ScratchApp.create(w, temp, 10)) {
            ev.event("run", Map.of("runId", runId, "acceptance", acceptance, "uploads", uploads,
                    "receivingTimeoutSeconds", timeoutSeconds, "intervals", intervals, "jvmPid", ProcessHandle.current().pid(),
                    "javaVersion", System.getProperty("java.version"), "os", System.getProperty("os.name") + " "
                            + System.getProperty("os.version")));
            fx.withSettings(new FileSettings(Optional.of(fx.staging), Optional.of(fx.cache), 1L << 30,
                    Duration.ofSeconds(timeoutSeconds)));
            // GAS-GB-PREP-007 limitation 5: the measured renewal runs as the RUNTIME role; readbacks and xid samples as
            // the independent OBSERVER role; uploads are received through the accepted path as the runtime role. The
            // harness superuser only builds the scratch world (plan §4.4).
            ev.event("roles", Map.of("renewer", w.runtime().name(), "readbacks", w.observer().name(),
                    "receivers", w.runtime().name(), "setupOnly", "harness superuser"));
            long periodMillis = PerOperationRenewer.acceptedIntervalMillis(timeoutSeconds * 1000);
            long intervalNs = periodMillis * 1_000_000L;
            boolean trackCommit;
            Map<String, String> settings = new LinkedHashMap<>(w.settings());
            trackCommit = "on".equals(settings.get("track_commit_timestamp"));
            ev.event("settings", Map.copyOf(settings));

            AtomicLong seq = new AtomicLong();
            List<Connection> conns = new ArrayList<>();
            Connection sampler = w.connect(w.observer(), w.database(), "xid-sampler");
            conns.add(sampler);
            ReadbackProbe samplerProbe = new ReadbackProbe(sampler, seq);
            List<ReadbackProbe> probes = new ArrayList<>();
            for (int i = 0; i < readbackConnections; i++) {
                Connection c = w.connect(w.observer(), w.database(), "readback");
                conns.add(c);
                probes.add(new ReadbackProbe(c, seq));
            }
            Connection renewConn = w.connect(w.runtime(), w.database(), "renewer-under-test");
            conns.add(renewConn);

            // (d) initial sample before any renewal that may earn credit, including warm-up renewals.
            XidSample initial = samplerProbe.sampleXid();
            ev.event("xid-initial", Map.of("xid8", initial.xid8(), "sendNs", initial.sendNs(), "receiptNs", initial.receiptNs()));

            ReadbackDispatcher dispatcher = new ReadbackDispatcher(probes, readbacks::add, defects::add);
            PerOperationRenewer renewer = new PerOperationRenewer(renewConn, renewals::add, dispatcher, defects::add, seq);
            ev.event("renewer", Map.of("backendPid", renewer.backendPid(), "backendStart", renewer.backendStart()));
            List<UUID> ops = Collections.synchronizedList(new ArrayList<>());
            GatebPrototypeHooks.installRenewalOverride(new GatebPrototypeHooks.ReceiverRenewalOverride() {
                @Override
                public void receivingStarted(UUID operationId) {
                    ops.add(operationId);
                    renewer.add(operationId);
                }

                @Override
                public void receivingEnded(UUID operationId) {
                    renewer.remove(operationId);
                }
            });

            CountDownLatch release = new CountDownLatch(1);
            ExecutorService receivers = Executors.newFixedThreadPool(uploads);
            UUID batch = fx.newBatch();
            for (int i = 0; i < uploads; i++) {
                String key = "fr" + i;
                receivers.submit(() -> fx.preservation().ingestion().receive(fx.editor,
                        new IngestionService.Upload(batch, key, key + ".bin", null, null, null, null, null), 1,
                        blockedBody(release)));
            }
            long registerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
            while (renewer.size() < uploads && System.nanoTime() - registerDeadline < 0) {
                Thread.sleep(50); // bounded wait to observe a named state: all uploads RECEIVING and registered
            }
            if (renewer.size() != uploads) {
                defects.add("only " + renewer.size() + " of " + uploads + " uploads reached RECEIVING");
            }
            renewer.start(periodMillis);
            long origin = renewer.scheduleOriginNs();
            ev.event("schedule", Map.of("originNs", origin, "periodNs", intervalNs, "operations", List.copyOf(ops).toString()));

            // (b) precondition and t0, by the shared rule.
            long t0 = Long.MIN_VALUE;
            long preDeadline = System.nanoTime() + 6 * intervalNs;
            while (System.nanoTime() - preDeadline < 0) {
                OptionalLong p = FrT0Rule.preconditionNs(List.copyOf(ops), List.copyOf(renewals), List.copyOf(readbacks),
                        initial.xid8());
                if (p.isPresent()) {
                    t0 = FrT0Rule.t0(origin, intervalNs, p.getAsLong());
                    ev.event("t0", Map.of("preconditionNs", p.getAsLong(), "t0Ns", t0, "rule", "first scheduled cycle start at or after P"));
                    break;
                }
                Thread.sleep(20);
            }
            if (t0 == Long.MIN_VALUE) {
                defects.add("window precondition not established within 6 intervals");
                t0 = origin;
            }
            long end = t0 + intervals * intervalNs;
            while (System.nanoTime() - end < 0) {
                Thread.sleep(Math.max(1, Math.min(1000, (end - System.nanoTime()) / 1_000_000)));
            }
            renewer.close();
            dispatcher.close();
            XidSample fin = samplerProbe.sampleXid();
            ev.event("xid-final", Map.of("xid8", fin.xid8(), "sendNs", fin.sendNs(), "receiptNs", fin.receiptNs()));

            release.countDown();
            receivers.shutdown();
            receivers.awaitTermination(60, TimeUnit.SECONDS);
            GatebPrototypeHooks.installRenewalOverride(null);
            for (Connection c : conns) {
                c.close();
            }

            for (Renewal rn : renewals) {
                ev.event("renewal", recordMap(rn));
            }
            for (Readback r : readbacks) {
                ev.event("readback", recordMap(r));
            }
            Run run = new Run(runId, acceptance, uploads, List.copyOf(ops), origin, intervalNs, t0, intervalNs, intervals,
                    initial, fin, trackCommit, true, List.copyOf(renewals), List.copyOf(readbacks), List.copyOf(defects));
            FrEvaluator.Verdict v = FrEvaluator.evaluate(run);
            ev.event("verdict", Map.of("outcome", v.outcome().name(), "summary", v.summary(),
                    "invalidReasons", v.invalidReasons().toString(), "gaps", v.gaps().size(),
                    "disclosures", "t0 rule GAS-GB-PREP-002; warm-up reading GAS-GB-PREP-003; renewal as runtime role, readbacks as "
                            + "observer (GAS-GB-PREP-007 5); upload bodies block before their first byte, so the renewer is "
                            + "the only writer of the measured rows"));
            System.out.println("F-R " + (acceptance ? "ACCEPTANCE" : "DIAGNOSTIC") + " " + v.summary());
            return v;
        } finally {
            Manifest.write(dir);
        }
    }

    private static Map<String, Object> recordMap(Record r) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (var c : r.getClass().getRecordComponents()) {
            try {
                Object v = c.getAccessor().invoke(r);
                m.put(c.getName(), v == null ? "null" : v.toString());
            } catch (ReflectiveOperationException e) {
                m.put(c.getName(), "unreadable");
            }
        }
        return m;
    }

    /** A request body that delivers nothing until released, then ends early (the upload is then abandoned). */
    private static InputStream blockedBody(CountDownLatch release) {
        return new InputStream() {
            @Override
            public int read() throws IOException {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return -1;
            }
        };
    }
}
