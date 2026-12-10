package gateb.selfcheck;

import gateb.identity.HelperChannel;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * TEST-ONLY D4-42 FC-01 deterministic lifecycle controls for {@link HelperChannel} (assignment §10). Every control is
 * SYNTHETIC: the "helper" is a scripted {@link Process} stand-in in this JVM, so no OS process is started. The real
 * Windows helper's start-up interruption, deadline and executable-context controls run in the hosted P1 schedule (and
 * the real admission is exercised locally); these controls pin the lifecycle logic deterministically, including stages
 * a real helper cannot be made to stall in on demand (blocked creation, stalled write, refusal to die).
 */
final class HelperLifecycleCheck {

    private static final Object EOF = new Object();

    /** A scripted helper process. */
    static final class FakeProc extends Process {
        final LinkedBlockingQueue<Object> out = new LinkedBlockingQueue<>();
        final LinkedBlockingQueue<String> requests = new LinkedBlockingQueue<>();
        final CountDownLatch exit = new CountDownLatch(1);
        volatile boolean alive = true;
        volatile boolean killable = true;
        volatile boolean destroyed;
        volatile boolean blockWrites;
        final String name;

        FakeProc(String name) {
            this.name = name;
        }

        void emit(String line) {
            out.add((line + "\n").getBytes(StandardCharsets.UTF_8));
        }

        synchronized void die() {
            if (alive) {
                alive = false;
                out.add(EOF);
                exit.countDown();
            }
        }

        @Override
        public OutputStream getOutputStream() {
            return new OutputStream() {
                private final StringBuilder sb = new StringBuilder();

                @Override
                public void write(int b) throws IOException {
                    if (blockWrites) {
                        try {
                            exit.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        throw new IOException("pipe broken");
                    }
                    if (!alive) {
                        throw new IOException("pipe closed");
                    }
                    if (b == '\n') {
                        requests.add(sb.toString());
                        sb.setLength(0);
                    } else {
                        sb.append((char) b);
                    }
                }
            };
        }

        @Override
        public InputStream getInputStream() {
            return new InputStream() {
                private byte[] cur;
                private int pos;

                @Override
                public int read() throws IOException {
                    while (cur == null || pos >= cur.length) {
                        Object o;
                        try {
                            o = out.take();
                        } catch (InterruptedException e) {
                            throw new InterruptedIOException();
                        }
                        if (o == EOF) {
                            out.add(EOF);
                            return -1;
                        }
                        cur = (byte[]) o;
                        pos = 0;
                    }
                    return cur[pos++] & 0xff;
                }

                /** Like a pipe: blocks for the first byte only, then returns what is available. */
                @Override
                public int read(byte[] b, int off, int len) throws IOException {
                    if (len == 0) {
                        return 0;
                    }
                    int first = read();
                    if (first < 0) {
                        return -1;
                    }
                    b[off] = (byte) first;
                    int n = 1;
                    while (n < len && pos < cur.length) {
                        b[off + n++] = cur[pos++];
                    }
                    return n;
                }
            };
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public int waitFor() throws InterruptedException {
            exit.await();
            return 1;
        }

        @Override
        public boolean waitFor(long timeout, TimeUnit unit) throws InterruptedException {
            return exit.await(timeout, unit);
        }

        @Override
        public int exitValue() {
            if (alive) {
                throw new IllegalThreadStateException();
            }
            return 1;
        }

        @Override
        public void destroy() {
            destroyed = true;
            if (killable) {
                die();
            }
        }

        @Override
        public Process destroyForcibly() {
            destroy();
            return this;
        }

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public Stream<ProcessHandle> descendants() {
            return Stream.empty();
        }

        @Override
        public CompletableFuture<Process> onExit() {
            CompletableFuture<Process> f = new CompletableFuture<>();
            Thread t = new Thread(() -> {
                try {
                    exit.await();
                    f.complete(this);
                } catch (InterruptedException e) {
                    f.completeExceptionally(e);
                }
            }, "fake-onexit");
            t.setDaemon(true);
            t.start();
            return f;
        }

        @Override
        public String toString() {
            return "fake " + name;
        }
    }

    /** A scripted launcher: each launch creates a FakeProc, runs {@code script} on it in its own thread. */
    static final class Launcher implements HelperChannel.Launcher {
        volatile long readyDelayMs;
        volatile boolean killable = true;
        volatile boolean blockWrites;
        volatile String admissionRefusal;
        volatile CountDownLatch creationGate;
        volatile BiConsumer<FakeProc, String[]> answer = (p, r) -> p.emit("FAKE " + r[0] + " ok:" + r[1]);
        final List<FakeProc> launched = new ArrayList<>();
        final Set<FakeProc> live = ConcurrentHashMap.newKeySet();
        volatile int maxLive;
        private int n;

        @Override
        public HelperChannel.Launched launch() throws IOException {
            CountDownLatch gate = creationGate;
            if (gate != null) {
                try {
                    gate.await(); // a stalled process creation that Java cannot interrupt (interrupts are ignored)
                } catch (InterruptedException e) {
                    try {
                        gate.await();
                    } catch (InterruptedException ignored) {
                        // keep stalling until released
                    }
                }
            }
            FakeProc p = new FakeProc("#" + (++n));
            p.killable = killable;
            p.blockWrites = blockWrites;
            synchronized (launched) {
                launched.add(p);
            }
            live.add(p);
            maxLive = Math.max(maxLive, live.size());
            p.onExit().thenRun(() -> live.remove(p));
            long delay = readyDelayMs;
            BiConsumer<FakeProc, String[]> a = answer;
            Thread t = new Thread(() -> {
                try {
                    if (delay > 0) {
                        Thread.sleep(delay);
                    }
                    p.emit("FAKE READY self");
                    while (p.alive) {
                        String r = p.requests.poll(20, TimeUnit.MILLISECONDS);
                        if (r != null) {
                            a.accept(p, r.split(" ", 2));
                        }
                    }
                } catch (InterruptedException ignored) {
                    // control ended
                }
            }, "fake-helper-" + p.name);
            t.setDaemon(true);
            t.start();
            String refusal = admissionRefusal;
            return new HelperChannel.Launched(p, (proc, self) -> refusal);
        }

        FakeProc last() {
            synchronized (launched) {
                return launched.get(launched.size() - 1);
            }
        }

        int count() {
            synchronized (launched) {
                return launched.size();
            }
        }
    }

    private HelperLifecycleCheck() {
    }

    interface Check {
        void check(boolean ok, String what);
    }

    private static String failure(HelperChannel c, String payload, long deadlineMs) {
        try {
            return "ANSWER " + c.exchange(payload, Duration.ofMillis(deadlineMs));
        } catch (HelperChannel.Failure f) {
            return "FAILURE " + f.getMessage();
        }
    }

    private static boolean ended(FakeProc p) throws InterruptedException {
        return p.exit.await(3, TimeUnit.SECONDS);
    }

    static void run(Check check) throws Exception {
        String s = "SYNTHETIC FC-01 lifecycle: ";
        long slack = 1500;

        // Positive: one helper, published once, reused.
        Launcher l = new Launcher();
        HelperChannel c = new HelperChannel("FAKE", l);
        check.check(failure(c, "a", 2000).equals("ANSWER ok:a") && failure(c, "b", 2000).equals("ANSWER ok:b") && l.count() == 1,
                s + "positive exchange; the published helper is reused");

        // Response timeout -> retired; the next exchange admits a fresh helper.
        FakeProc silent;
        {
            Launcher l2 = new Launcher();
            l2.answer = (p, r) -> { };
            HelperChannel c2 = new HelperChannel("FAKE", l2);
            long t0 = System.nanoTime();
            String r = failure(c2, "x", 300);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            silent = l2.last();
            check.check(r.startsWith("FAILURE no answer") && ms < 300 + slack, s + "response timeout fails closed within the deadline (" + ms + " ms)");
            check.check(ended(silent) && silent.destroyed && c2.published() == null, s + "response timeout retires the exact helper");
            l2.answer = (p, q) -> p.emit("FAKE " + q[0] + " ok:" + q[1]);
            check.check(failure(c2, "y", 2000).equals("ANSWER ok:y") && l2.count() == 2 && l2.last() != silent,
                    s + "subsequent safe admission after a response timeout (fresh helper)");
        }

        // Delayed start-up beyond the deadline; the helper ignores destruction for a while and then announces READY late:
        // it must never be published, and no new helper is admitted until its retirement is confirmed.
        {
            Launcher l3 = new Launcher();
            l3.readyDelayMs = 600;
            l3.killable = false;
            HelperChannel c3 = new HelperChannel("FAKE", l3);
            long t0 = System.nanoTime();
            String r = failure(c3, "x", 200);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            FakeProc late = l3.last();
            check.check(r.startsWith("FAILURE helper start-up") && ms < 200 + slack,
                    s + "delayed start-up fails closed within the deadline (" + ms + " ms)");
            Thread.sleep(900); // READY has now been emitted late
            check.check(c3.published() == null && late.destroyed, s + "late READY is never published (abandoned attempt retired)");
            l3.readyDelayMs = 0;
            l3.killable = true;
            String refused = failure(c3, "y", 300);
            check.check(refused.startsWith("FAILURE retired helper") && refused.contains("not been confirmed ended"),
                    s + "cleanup failure (retired helper still alive): new helper refused (" + refused + ")");
            check.check(l3.count() == 1, s + "no second helper created while the first is unconfirmed (no accumulation)");
            late.die(); // cleanup finally completes
            check.check(failure(c3, "z", 2000).equals("ANSWER ok:z") && l3.count() == 2 && c3.published() == l3.last(),
                    s + "subsequent safe admission once retirement is confirmed");
            check.check(l3.maxLive <= 2, s + "at most one live helper plus one awaiting retirement (max " + l3.maxLive + ")");
        }

        // Process creation that Java cannot interrupt: the caller returns at its deadline; while creation is still
        // blocked a further call is refused; when creation returns, the process is retired, never published.
        {
            Launcher l4 = new Launcher();
            l4.creationGate = new CountDownLatch(1);
            HelperChannel c4 = new HelperChannel("FAKE", l4);
            long t0 = System.nanoTime();
            String r = failure(c4, "x", 200);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check.check(r.startsWith("FAILURE helper start-up") && ms < 200 + slack,
                    s + "blocked process creation: caller fails closed at its deadline (" + ms + " ms)");
            String again = failure(c4, "y", 200);
            check.check(again.startsWith("FAILURE an earlier helper start-up is still outstanding") && c4.startOutstanding(),
                    s + "blocked process creation: further admission refused while creation is outstanding");
            l4.creationGate.countDown();
            l4.creationGate = null;
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (l4.count() < 1 && System.nanoTime() < until) {
                Thread.sleep(10);
            }
            FakeProc created = l4.count() == 1 ? l4.last() : null;
            check.check(created != null && ended(created) && created.destroyed && c4.published() == null,
                    s + "late-returning creation is retired and never published");
            check.check(failure(c4, "z", 2000).equals("ANSWER ok:z") && c4.published() == l4.last() && l4.last() != created,
                    s + "subsequent safe admission after the blocked creation");
        }

        // Start-up interruption: the caller is interrupted while the helper is starting.
        {
            Launcher l5 = new Launcher();
            l5.readyDelayMs = 2000;
            HelperChannel c5 = new HelperChannel("FAKE", l5);
            AtomicReference<String> res = new AtomicReference<>();
            Thread t = new Thread(() -> res.set(failure(c5, "x", 10_000)));
            t.start();
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (l5.count() < 1 && System.nanoTime() < until) {
                Thread.sleep(5);
            }
            t.interrupt();
            t.join(3000);
            FakeProc p = l5.count() == 1 ? l5.last() : null;
            check.check(res.get() != null && res.get().startsWith("FAILURE") && p != null && ended(p) && c5.published() == null,
                    s + "start-up interruption: fail closed, exact helper retired, nothing published (" + res.get() + ")");
        }

        // Lock contention: another observation holds the helper; a short-deadline caller fails closed in time.
        {
            Launcher l6 = new Launcher();
            CountDownLatch answerGate = new CountDownLatch(1);
            l6.answer = (p, q) -> {
                try {
                    answerGate.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    // control end
                }
                p.emit("FAKE " + q[0] + " ok:" + q[1]);
            };
            HelperChannel c6 = new HelperChannel("FAKE", l6);
            AtomicReference<String> first = new AtomicReference<>();
            Thread a = new Thread(() -> first.set(failure(c6, "slow", 5000)));
            a.start();
            Thread.sleep(300);
            long t0 = System.nanoTime();
            String r = failure(c6, "fast", 150);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            answerGate.countDown();
            a.join(6000);
            check.check(r.contains("lock contention") && ms < 150 + slack,
                    s + "lock contention fails closed within the deadline (" + ms + " ms)");
            check.check("ANSWER ok:slow".equals(first.get()), s + "the holder's own observation is unaffected by contention");
        }

        // Request-write timeout: the helper's input stalls.
        {
            Launcher l7 = new Launcher();
            l7.blockWrites = true;
            HelperChannel c7 = new HelperChannel("FAKE", l7);
            long t0 = System.nanoTime();
            String r = failure(c7, "x", 300);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check.check(r.startsWith("FAILURE request write did not complete") && ms < 300 + slack && ended(l7.last()),
                    s + "request-write timeout fails closed and retires the helper (" + ms + " ms)");
        }

        // Stale response: an answer for another request identifier, and unsolicited output before a request.
        {
            Launcher l8 = new Launcher();
            l8.answer = (p, q) -> p.emit("FAKE " + (Long.parseLong(q[0]) - 1) + " ok:" + q[1]);
            HelperChannel c8 = new HelperChannel("FAKE", l8);
            String r = failure(c8, "x", 1000);
            check.check(r.startsWith("FAILURE answer for another request") && ended(l8.last()) && c8.published() == null,
                    s + "an answer carrying another request id never satisfies the request; helper retired");
            Launcher l9 = new Launcher();
            l9.answer = (p, q) -> {
                p.emit("FAKE " + q[0] + " ok:" + q[1]);
                p.emit("FAKE " + (Long.parseLong(q[0]) + 1) + " ok:forged-future");
            };
            HelperChannel c9 = new HelperChannel("FAKE", l9);
            String ok = failure(c9, "x", 1000);
            Thread.sleep(100);
            String second = failure(c9, "y", 1000);
            check.check(ok.equals("ANSWER ok:x") && second.startsWith("FAILURE unsolicited helper output") && ended(l9.last()),
                    s + "unsolicited output (a pre-emitted answer for the next id) is refused; helper retired");
        }

        // Admission refusal: an executable the JVM does not admit is never published, whatever it reports.
        {
            Launcher l10 = new Launcher();
            l10.admissionRefusal = "running image C:\\Lookalike\\powershell.exe is not the admitted executable";
            HelperChannel c10 = new HelperChannel("FAKE", l10);
            String r = failure(c10, "x", 1000);
            check.check(r.contains("not admitted") && ended(l10.last()) && c10.published() == null,
                    s + "a helper refused by JVM-side admission is retired and never published");
        }

        // A helper that dies between requests is replaced, not reused.
        {
            Launcher l11 = new Launcher();
            HelperChannel c11 = new HelperChannel("FAKE", l11);
            failure(c11, "x", 1000);
            FakeProc first = l11.last();
            first.die();
            check.check(failure(c11, "y", 2000).equals("ANSWER ok:y") && l11.last() != first,
                    s + "a dead helper is never reused; a fresh helper is admitted");
        }
    }
}
