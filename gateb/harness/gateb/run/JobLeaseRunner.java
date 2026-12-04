package gateb.run;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.run.RunMode.Outcome;
import org.genealogyarchive.data.BackgroundJobRepository;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.jobs.Job;
import org.genealogyarchive.jobs.JobExecution;
import org.genealogyarchive.jobs.JobHandler;
import org.genealogyarchive.jobs.JobQueue;
import org.genealogyarchive.jobs.JobRunner;
import org.genealogyarchive.jobs.JobState;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TEST-ONLY bounded, instrumented investigation of GAS-P4-007 (D4-39 H, CW-11; NOT a Gate B plan item and never a
 * proof): the accepted {@code BackgroundJobIT.leaseIsRenewedWhileAHealthyWorkerRunsAHandlerLongerThanTheLease} once ended
 * with the job RUNNING after a healthy worker's {@code runOne()} returned true (W18, run 47056132985).
 * <p>
 * The same schedule (2 s lease, 250 ms renewal, handler held past twice the lease) runs {@code GATEB_JOB_ITERATIONS}
 * times (default 30) against the accepted {@link JobRunner} and {@link BackgroundJobRepository}, unchanged, with:
 * <ul>
 *   <li>an independent observer connection sampling the job row every 50 ms (state, attempts, lease token,
 *       lease_until, server clock), from which each committed renewal (a lease_until advance), the largest gap between
 *       committed renewals and the observer's own scheduling gaps are derived;</li>
 *   <li>a competing worker attempting {@code runOne()} every 200 ms while the owner runs: any claim is an overlapping
 *       owner (FAIL);</li>
 *   <li>the runner's own warnings (local lease loss, refused renewal, refused completion, renewal error), captured;</li>
 *   <li>a deliberate expiry control: an owner that never renews, a competitor that must reclaim only after expiry, and
 *       exactly one terminal success, by the competitor, with the original attempt recording nothing.</li>
 * </ul>
 * Per iteration the classification is: SUCCEEDED-ONCE (expected), or one of LOCAL-LEASE-LOSS, RENEWAL-REFUSED,
 * COMPLETION-REFUSED, RENEWAL-ERROR, OVERLAPPING-OWNER, OTHER — with the timing that distinguishes a scheduling or
 * database stall (no committed renewal for at least the lease) from a defect (lease loss without such a gap).
 */
public final class JobLeaseRunner implements ItemRunner {

    public static final String ITEM = "GAS-P4-007";
    private static final Duration LEASE = Duration.ofSeconds(2);
    private static final Duration RENEW = Duration.ofMillis(250);

    @Override
    public String item() {
        return ITEM;
    }

    @Override
    public void run(Context ctx) throws Exception {
        int iterations = Integer.parseInt(System.getenv().getOrDefault("GATEB_JOB_ITERATIONS", "30"));
        Logger runnerLog = (Logger) LoggerFactory.getLogger(JobRunner.class);
        ListAppender<ILoggingEvent> warnings = new ListAppender<>();
        warnings.start();
        runnerLog.addAppender(warnings);
        Path dir = Files.createTempDirectory("gateb-job-lease");
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ctx.cases().evidence());
             ScratchApp app = ScratchApp.create(w, dir, 8)) {
            BackgroundJobRepository repo = new BackgroundJobRepository(app.ds);
            JobQueue queue = new JobQueue(repo, Clock.systemUTC());
            Map<String, Integer> classes = new LinkedHashMap<>();
            List<String> anomalies = new ArrayList<>();
            List<Map<String, Object>> runs = new ArrayList<>();
            for (int i = 0; i < iterations; i++) {
                warnings.list.clear();
                Map<String, Object> r = healthy(w, repo, queue, i, warnings);
                runs.add(r);
                String cls = String.valueOf(r.get("class"));
                classes.merge(cls, 1, Integer::sum);
                if (!cls.equals("SUCCEEDED-ONCE")) {
                    anomalies.add("iteration " + i + ": " + r);
                }
            }
            ctx.cases().evidence().event("GAS-P4-007 healthy", Map.of("runs", runs));
            boolean overlap = classes.containsKey("OVERLAPPING-OWNER");
            ctx.cases().record(ITEM, "healthy", overlap ? Outcome.FAIL : anomalies.isEmpty() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                    iterations + " iterations of the healthy-worker schedule (2 s lease, 250 ms renewal, handler held 4 s): "
                            + classes + (anomalies.isEmpty() ? "" : "; NON-SUCCESS (timeline per iteration): " + anomalies));
            warnings.list.clear();
            Map<String, Object> ctl = expiryControl(w, repo, queue, warnings);
            ctx.cases().evidence().event("GAS-P4-007 expiry control", ctl);
            ctx.cases().record(ITEM, "expiry-control", Boolean.TRUE.equals(ctl.get("ok")) ? Outcome.PASS : Outcome.FAIL,
                    "deliberate expiry (owner never renews): " + ctl);
        } finally {
            runnerLog.detachAppender(warnings);
        }
    }

    /** One healthy-worker iteration with the observer and the competitor. */
    private Map<String, Object> healthy(ScratchWorld w, BackgroundJobRepository repo, JobQueue queue, int i,
                                        ListAppender<ILoggingEvent> warnings) throws Exception {
        String kind = "gateb.p4007.long." + i;
        UUID id = queue.enqueue(kind, "{}", 3);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean heldAtEnd = new AtomicBoolean();
        AtomicInteger handlerRuns = new AtomicInteger();
        JobRunner owner = new JobRunner(repo, Clock.systemUTC(), GlobalIds.newId(), LEASE, RENEW, List.of(handler(kind, e -> {
            handlerRuns.incrementAndGet();
            release.await(1, TimeUnit.MINUTES);
            heldAtEnd.set(e.leaseHeld());
        })));
        AtomicInteger competitorRuns = new AtomicInteger();
        JobRunner competitor = new JobRunner(repo, Clock.systemUTC(), GlobalIds.newId(), LEASE, RENEW,
                List.of(handler(kind, e -> competitorRuns.incrementAndGet())));
        List<String> samples = new CopyOnWriteArrayList<>();
        AtomicBoolean stop = new AtomicBoolean();
        ExecutorService pool = Executors.newFixedThreadPool(3);
        Map<String, Object> r = new LinkedHashMap<>();
        try (Connection obs = w.connect(w.admin(), w.database(), "gateb-p4007-observer")) {
            Future<?> observer = pool.submit(() -> {
                try (Statement s = obs.createStatement()) {
                    while (!stop.get()) {
                        try (ResultSet rs = s.executeQuery("SELECT state, attempts, lease_token::text, "
                                + "floor(extract(epoch FROM lease_until) * 1000)::bigint, floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint "
                                + "FROM gas.background_job WHERE job_id = '" + id + "'")) {
                            if (rs.next()) {
                                samples.add(System.nanoTime() / 1_000_000 + " " + rs.getString(1) + " " + rs.getInt(2) + " "
                                        + rs.getString(3) + " " + rs.getString(4) + " " + rs.getString(5));
                            }
                        }
                        Thread.sleep(50);
                    }
                }
                return null;
            });
            Future<Boolean> run = pool.submit(owner::runOne);
            long t0 = System.nanoTime();
            while (handlerRuns.get() == 0 && System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(30)) {
                Thread.sleep(20);
            }
            // The competitor tries throughout the owner's handler (twice the lease).
            long until = System.nanoTime() + LEASE.multipliedBy(2).toNanos();
            int competitorClaims = 0;
            while (System.nanoTime() - until < 0) {
                if (competitor.runOne()) {
                    competitorClaims++;
                }
                Thread.sleep(200);
            }
            release.countDown();
            boolean returned = run.get(1, TimeUnit.MINUTES);
            stop.set(true);
            observer.get(30, TimeUnit.SECONDS);
            Job fin = repo.findById(id).orElseThrow();
            List<String> warn = warnings.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
            long[] gaps = gaps(samples);
            String cls;
            if (competitorClaims > 0 || competitorRuns.get() > 0) {
                cls = "OVERLAPPING-OWNER";
            } else if (fin.state() == JobState.SUCCEEDED && fin.attempts() == 1 && handlerRuns.get() == 1) {
                cls = "SUCCEEDED-ONCE";
            } else if (warn.stream().anyMatch(x -> x.contains("lost its lease before finishing"))) {
                cls = "LOCAL-LEASE-LOSS";
            } else if (warn.stream().anyMatch(x -> x.contains("could not be renewed"))) {
                cls = "RENEWAL-REFUSED";
            } else if (warn.stream().anyMatch(x -> x.contains("finished after its lease was lost"))) {
                cls = "COMPLETION-REFUSED";
            } else if (warn.stream().anyMatch(x -> x.contains("lease renewal failed"))) {
                cls = "RENEWAL-ERROR";
            } else {
                cls = "OTHER";
            }
            r.put("class", cls);
            r.put("runOneReturned", returned);
            r.put("handlerRuns", handlerRuns.get());
            r.put("leaseHeldAtHandlerEnd", heldAtEnd.get());
            r.put("final", fin.state() + " attempts=" + fin.attempts());
            r.put("competitorClaims", competitorClaims);
            r.put("committedRenewals", gaps[0]);
            r.put("maxGapBetweenCommittedRenewalsMs", gaps[1]);
            r.put("maxObserverSchedulingGapMs", gaps[2]);
            r.put("runnerWarnings", warn);
            if (!cls.equals("SUCCEEDED-ONCE")) {
                r.put("stallBeyondLease", gaps[1] >= LEASE.toMillis());
                r.put("samples", samples.size() > 400 ? samples.subList(samples.size() - 400, samples.size()) : samples);
            }
        } finally {
            release.countDown();
            stop.set(true);
            pool.shutdownNow();
            owner.close();
            competitor.close();
        }
        return r;
    }

    /** [committed renewals, max ms between lease_until advances while RUNNING, max observer sampling gap ms]. */
    static long[] gaps(List<String> samples) {
        long renewals = 0;
        long maxGap = 0;
        long maxObs = 0;
        String lastLease = null;
        long lastAdvance = -1;
        long lastSample = -1;
        for (String s : samples) {
            String[] f = s.split(" ");
            long t = Long.parseLong(f[0]);
            if (lastSample >= 0) {
                maxObs = Math.max(maxObs, t - lastSample);
            }
            lastSample = t;
            if (!f[1].equals("RUNNING") || f[4].equals("null")) {
                continue;
            }
            if (lastLease == null || !lastLease.equals(f[4])) {
                if (lastLease != null) {
                    renewals++;
                    maxGap = Math.max(maxGap, t - lastAdvance);
                }
                lastLease = f[4];
                lastAdvance = t;
            }
        }
        return new long[] {renewals, maxGap, maxObs};
    }

    /** Owner never renews (renewal interval far beyond the lease); the competitor must reclaim only after expiry. */
    private Map<String, Object> expiryControl(ScratchWorld w, BackgroundJobRepository repo, JobQueue queue,
                                              ListAppender<ILoggingEvent> warnings) throws Exception {
        String kind = "gateb.p4007.expiry";
        UUID id = queue.enqueue(kind, "{}", 3);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger ownerRuns = new AtomicInteger();
        AtomicInteger competitorRuns = new AtomicInteger();
        JobRunner owner = new JobRunner(repo, Clock.systemUTC(), GlobalIds.newId(), LEASE, Duration.ofHours(1),
                List.of(handler(kind, e -> {
                    ownerRuns.incrementAndGet();
                    release.await(1, TimeUnit.MINUTES);
                })));
        JobRunner competitor = new JobRunner(repo, Clock.systemUTC(), GlobalIds.newId(), LEASE, RENEW,
                List.of(handler(kind, e -> competitorRuns.incrementAndGet())));
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            Future<Boolean> run = pool.submit(owner::runOne);
            long t0 = System.nanoTime();
            while (ownerRuns.get() == 0 && System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(30)) {
                Thread.sleep(20);
            }
            boolean beforeExpiry = competitor.runOne(); // lease still current: must not claim
            Thread.sleep(LEASE.toMillis() + 500);
            boolean afterExpiry = competitor.runOne(); // lease expired: reclaims and succeeds
            release.countDown();
            run.get(1, TimeUnit.MINUTES);
            Job fin = repo.findById(id).orElseThrow();
            List<String> warn = warnings.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
            m.put("competitorClaimedBeforeExpiry", beforeExpiry);
            m.put("competitorClaimedAfterExpiry", afterExpiry);
            m.put("ownerHandlerRuns", ownerRuns.get());
            m.put("competitorHandlerRuns", competitorRuns.get());
            m.put("final", fin.state() + " attempts=" + fin.attempts());
            m.put("runnerWarnings", warn);
            m.put("ok", !beforeExpiry && afterExpiry && ownerRuns.get() == 1 && competitorRuns.get() == 1
                    && fin.state() == JobState.SUCCEEDED && fin.attempts() == 2
                    && warn.stream().anyMatch(x -> x.contains("lost its lease before finishing")));
        } finally {
            release.countDown();
            pool.shutdownNow();
            owner.close();
            competitor.close();
        }
        return m;
    }

    @FunctionalInterface
    private interface Body {
        void run(JobExecution e) throws Exception;
    }

    private static JobHandler handler(String kind, Body body) {
        return new JobHandler() {
            @Override
            public String kind() {
                return kind;
            }

            @Override
            public void run(JobExecution execution) throws Exception {
                body.run(execution);
            }
        };
    }
}
