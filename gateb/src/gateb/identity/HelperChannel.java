package gateb.identity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

/**
 * TEST-ONLY (D4-42 FC-01; GB-IR-01, PREP-009). The lifecycle of one long-lived observation helper process, with the
 * deadline and isolation guarantees the D4-42 assignment §10 requires. It is independent of what the helper observes:
 * {@link WindowsProcessQuery} supplies a real launcher; the self-check supplies scripted synthetic processes.
 * <p>
 * <b>Stages and their bounds.</b> One {@link #exchange} has ONE caller-facing observation deadline covering every stage
 * the caller waits for:
 * <ol>
 *   <li><b>lock acquisition</b> ({@code tryLock}, bounded);</li>
 *   <li><b>confirmation of earlier retirements</b> (bounded wait; see cleanup below);</li>
 *   <li><b>start-up</b>: OS process creation and executable admission run on a dedicated start thread, because neither
 *       {@code CreateProcess} nor a blocked file-attribute read can be interrupted from Java. The caller waits for the
 *       start thread's result for the remaining time only;</li>
 *   <li><b>publication</b>: only the CALLER publishes, under the lock, and only when start-up completed within its
 *       deadline. An attempt the caller has abandoned is never published. Its process is retired when it exists, or at
 *       once when a still-blocked creation eventually returns. A late READY can therefore never publish a helper into
 *       a later request;</li>
 *   <li><b>request transmission</b>: the write runs on its own thread and is awaited for the remaining time; a stuck
 *       write retires the helper, which breaks the pipe and ends the writer;</li>
 *   <li><b>response collection</b>: a bounded poll. Every request carries a fresh identifier, and the answer must
 *       carry it. An answer for another request, or any unsolicited output, is a protocol violation: the helper is
 *       retired and the observation fails closed. A stale response therefore cannot satisfy a later request.</li>
 * </ol>
 * <b>Final cleanup is not inside the caller's deadline.</b> Retirement destroys the exact helper Process object and its
 * descendants at once, then confirms their exit asynchronously. No new helper is admitted while any retired process
 * is unconfirmed or a start attempt is still outstanding. Such a later call waits for the confirmation within its own
 * deadline and otherwise fails closed, naming the outstanding state. At most one start attempt and one live helper
 * exist, plus the processes awaiting confirmed retirement, so helpers cannot accumulate. Every failure is a
 * {@link Failure}, which the observer maps to a refusal; a timed-out or interrupted observation never authorizes
 * reclamation.
 */
public final class HelperChannel {

    /** A created helper process and its JVM-side admission check (run after the READY line). */
    public record Launched(Process process, Admission admission) {
    }

    /** JVM-side admission of a running helper: null when admitted, otherwise the refusal. */
    @FunctionalInterface
    public interface Admission {
        String admit(Process process, String readyDetail);
    }

    /** Creates the helper process; may block (process creation, filesystem admission). Runs on the start thread. */
    @FunctionalInterface
    public interface Launcher {
        Launched launch() throws IOException;
    }

    /** A failed exchange; the observation must be treated as not established. */
    public static final class Failure extends Exception {
        private static final long serialVersionUID = 1L;

        public Failure(String reason) {
            super(reason);
        }
    }

    private record Helper(Process process, BlockingQueue<String> lines, OutputStream input, long generation) {
    }

    private record Retired(String label, CompletableFuture<?> exit) {
    }

    private static final class StartAttempt {
        final CompletableFuture<Helper> result = new CompletableFuture<>();
        final CompletableFuture<Void> ended = new CompletableFuture<>();
        Process process;
        boolean abandoned;
        Thread thread;
    }

    private final String prefix;
    private final Launcher launcher;
    private final ReentrantLock lock = new ReentrantLock();
    private final AtomicReference<StartAttempt> inFlight = new AtomicReference<>();
    private final Set<Retired> retiring = ConcurrentHashMap.newKeySet();
    private final AtomicLong generations = new AtomicLong();
    private final AtomicLong requests = new AtomicLong();
    private final List<String> journal = java.util.Collections.synchronizedList(new ArrayList<>());
    private volatile Helper current;
    /** The last process created by the launcher (published or not), for controls and evidence. */
    private volatile Process lastLaunched;

    /**
     * @param prefix every helper line starts with {@code prefix + " "}; READY is {@code prefix READY detail}, an answer
     *               is {@code prefix <request id> body}
     */
    public HelperChannel(String prefix, Launcher launcher) {
        this.prefix = prefix;
        this.launcher = launcher;
    }

    /** Sends {@code payload} (one ASCII line) and returns the answer body, all within {@code deadline}. */
    public String exchange(String payload, Duration deadline) throws Failure {
        if (payload.indexOf('\n') >= 0 || payload.indexOf('\r') >= 0) {
            throw new Failure("request is not one line");
        }
        long end = System.nanoTime() + deadline.toNanos();
        try {
            if (!lock.tryLock(remaining(end), TimeUnit.NANOSECONDS)) {
                throw new Failure("deadline " + deadline.toMillis() + " ms passed waiting for another observation (lock contention)");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Failure("interrupted waiting for the observation lock");
        }
        try {
            Helper h = current;
            if (h != null && !h.process().isAlive()) {
                retireCurrent("helper ended unexpectedly");
                h = null;
            }
            if (h == null) {
                h = start(end, deadline);
            }
            long id = requests.incrementAndGet();
            String unsolicited = h.lines().poll();
            if (unsolicited != null) {
                retireCurrent("unsolicited output before request " + id);
                throw new Failure("unsolicited helper output before the request (" + clip(unsolicited) + "); helper retired");
            }
            write(h, id + " " + payload, end, deadline);
            String line = h.lines().poll(remaining(end), TimeUnit.NANOSECONDS);
            if (line == null) {
                retireCurrent("no answer to request " + id);
                throw new Failure("no answer within the " + deadline.toMillis() + " ms deadline (helper retired)");
            }
            String expected = prefix + " " + id + " ";
            if (!line.startsWith(expected)) {
                retireCurrent("answer not for request " + id);
                throw new Failure("answer for another request or unsolicited (" + clip(line) + "; expected request " + id
                        + "); helper retired");
            }
            return line.substring(expected.length());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            retireCurrent("interrupted");
            throw new Failure("interrupted");
        } finally {
            lock.unlock();
        }
    }

    private void write(Helper h, String line, long end, Duration deadline) throws Failure, InterruptedException {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Thread w = new Thread(() -> {
            try {
                h.input().write((line + "\n").getBytes(StandardCharsets.US_ASCII));
                h.input().flush();
                done.complete(null);
            } catch (IOException | RuntimeException e) {
                done.completeExceptionally(e);
            }
        }, "gateb-helper-write");
        w.setDaemon(true);
        w.start();
        try {
            done.get(remaining(end), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            retireCurrent("request write stalled");
            throw new Failure("request write did not complete within the " + deadline.toMillis() + " ms deadline (helper retired)");
        } catch (ExecutionException e) {
            retireCurrent("request write failed");
            throw new Failure("helper I/O: " + e.getCause().getClass().getSimpleName() + " (helper retired)");
        }
    }

    private Helper start(long end, Duration deadline) throws Failure, InterruptedException {
        StartAttempt earlier = inFlight.get();
        if (earlier != null) {
            try {
                earlier.ended.get(remaining(end), TimeUnit.NANOSECONDS);
            } catch (TimeoutException | ExecutionException e) {
                // reported below
            }
        }
        awaitRetired(end);
        StartAttempt a = new StartAttempt();
        if (!inFlight.compareAndSet(null, a)) {
            throw new Failure("an earlier helper start-up is still outstanding (abandoned at its deadline); a new helper is "
                    + "refused until it has ended");
        }
        Thread t = new Thread(() -> runStart(a), "gateb-helper-start");
        t.setDaemon(true);
        a.thread = t;
        t.start();
        try {
            Helper h = a.result.get(remaining(end), TimeUnit.NANOSECONDS);
            current = h; // publication: caller thread, under the lock, within the deadline only
            journal.add("published generation " + h.generation() + " " + describe(h.process()));
            return h;
        } catch (TimeoutException e) {
            abandon(a, "start-up deadline");
            throw new Failure("helper start-up (process creation, executable admission or READY) did not complete within the "
                    + deadline.toMillis() + " ms deadline; the attempt is abandoned and its process retired");
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            throw new Failure(c instanceof InterruptedException ? "start-up interrupted" : String.valueOf(c.getMessage()));
        } catch (InterruptedException e) {
            abandon(a, "caller interrupted during start-up");
            throw e;
        }
    }

    private void runStart(StartAttempt a) {
        Process p = null;
        try {
            Launched l = launcher.launch();
            p = l.process();
            lastLaunched = p;
            synchronized (a) {
                if (a.abandoned) {
                    retire(p, "start abandoned before creation returned");
                    a.result.completeExceptionally(new IOException("abandoned"));
                    return;
                }
                a.process = p;
            }
            BlockingQueue<String> q = new LinkedBlockingQueue<>();
            Process proc = p;
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    for (String s; (s = r.readLine()) != null; ) {
                        if (s.startsWith(prefix + " ")) {
                            q.add(s.strip());
                        }
                    }
                } catch (IOException ignored) {
                    // the helper ended or was retired; the caller's deadline reports it
                }
            }, "gateb-helper-read");
            reader.setDaemon(true);
            reader.start();
            String ready = null;
            while (ready == null) {
                synchronized (a) {
                    if (a.abandoned) {
                        a.result.completeExceptionally(new IOException("abandoned"));
                        return;
                    }
                }
                ready = q.poll(20, TimeUnit.MILLISECONDS);
                if (ready == null && !p.isAlive()) {
                    throw new IOException("helper ended before announcing READY");
                }
            }
            String readyPrefix = prefix + " READY";
            if (!ready.equals(readyPrefix) && !ready.startsWith(readyPrefix + " ")) {
                throw new IOException("helper did not announce READY (" + clip(ready) + ")");
            }
            String detail = ready.length() > readyPrefix.length() ? ready.substring(readyPrefix.length() + 1) : "";
            String refusal = l.admission().admit(p, detail);
            if (refusal != null) {
                throw new IOException("helper executable not admitted: " + refusal);
            }
            Helper h = new Helper(p, q, p.getOutputStream(), generations.incrementAndGet());
            synchronized (a) {
                if (a.abandoned) {
                    retire(p, "admitted after the caller's deadline (never published)");
                    a.result.completeExceptionally(new IOException("abandoned"));
                    return;
                }
                a.result.complete(h);
            }
        } catch (IOException | RuntimeException e) {
            if (p != null) {
                retire(p, "start-up failed");
            }
            a.result.completeExceptionally(e instanceof IOException ? e : new IOException(e.toString(), e));
        } catch (InterruptedException e) {
            if (p != null) {
                retire(p, "start-up interrupted");
            }
            a.result.completeExceptionally(e);
        } finally {
            inFlight.compareAndSet(a, null);
            a.ended.complete(null);
        }
    }

    private void abandon(StartAttempt a, String why) {
        synchronized (a) {
            a.abandoned = true;
            if (a.process != null) {
                retire(a.process, "abandoned: " + why);
            }
        }
        a.thread.interrupt();
    }

    private void awaitRetired(long end) throws Failure, InterruptedException {
        for (Retired r : List.copyOf(retiring)) {
            try {
                r.exit().get(remaining(end), TimeUnit.NANOSECONDS);
            } catch (TimeoutException e) {
                throw new Failure("retired helper " + r.label() + " has not been confirmed ended (cleanup outstanding); a new "
                        + "helper is refused until it is retired");
            } catch (ExecutionException e) {
                throw new Failure("retirement of " + r.label() + " could not be confirmed: " + e.getCause());
            }
        }
    }

    private void retireCurrent(String why) {
        Helper h = current;
        current = null;
        if (h != null) {
            retire(h.process(), why);
        }
    }

    /** Destroys the exact process and its descendants now; their exit is confirmed asynchronously. */
    private void retire(Process p, String why) {
        List<ProcessHandle> descendants;
        try {
            descendants = p.descendants().toList();
        } catch (UnsupportedOperationException e) {
            descendants = List.of();
        }
        descendants.forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
        journal.add("retired " + describe(p) + " (" + why + ")");
        track(new Retired(describe(p), p.onExit()));
        for (ProcessHandle d : descendants) {
            track(new Retired("descendant " + d.pid() + " of " + describe(p), d.onExit()));
        }
    }

    private void track(Retired r) {
        retiring.add(r);
        r.exit().whenComplete((x, e) -> retiring.remove(r));
    }

    /** Ends the current helper (tests and shutdown). Retirement confirmation remains asynchronous. */
    public void close() {
        lock.lock();
        try {
            retireCurrent("closed");
        } finally {
            lock.unlock();
        }
    }

    /** The current published helper, or null. For controls and evidence. */
    public Process published() {
        Helper h = current; // volatile read; never waits for an exchange in progress
        return h == null ? null : h.process();
    }

    public Process lastLaunched() {
        return lastLaunched;
    }

    public void forgetLastLaunched() {
        lastLaunched = null;
    }

    /** Retired processes whose exit is not yet confirmed (count), and whether a start attempt is outstanding. */
    public String state() {
        return "published=" + (current != null) + " retiring-unconfirmed=" + retiring.size() + " start-outstanding="
                + (inFlight.get() != null);
    }

    public int unconfirmedRetirements() {
        return retiring.size();
    }

    public boolean startOutstanding() {
        return inFlight.get() != null;
    }

    public List<String> journal() {
        synchronized (journal) {
            return List.copyOf(journal);
        }
    }

    private static String describe(Process p) {
        try {
            return "pid " + p.pid();
        } catch (UnsupportedOperationException e) {
            return p.toString();
        }
    }

    private static long remaining(long end) {
        return Math.max(0, end - System.nanoTime());
    }

    private static String clip(String s) {
        return s.length() > 120 ? s.substring(0, 120) : s;
    }
}
