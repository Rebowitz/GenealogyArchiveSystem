package gateb.fr;

import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/**
 * TEST-ONLY. Issues one identifying readback per committed renewal (plan §5.9 F-R rule (e)) on a fixed set of
 * separate connections in the same JVM (D4-35). Each worker thread owns one {@link ReadbackProbe}; renewals are
 * queued in COMMIT-return order. A readback failure is a harness defect (it is never retried silently).
 * Queueing delay can make a readback late; that yields INCONCLUSIVE, never PASS.
 */
public final class ReadbackDispatcher implements PerOperationRenewer.AfterCommit, AutoCloseable {

    private static final Renewal STOP = new Renewal(-1, null, null, 0, 0, 0, 0, null, 0, 0, null, null,
            FrRecords.CommitOutcome.NOT_COMMITTED);

    private final BlockingQueue<Renewal> queue = new LinkedBlockingQueue<>();
    private final List<Thread> workers = new ArrayList<>();
    private final Consumer<Readback> sink;
    private final Consumer<String> defects;

    public ReadbackDispatcher(List<ReadbackProbe> probes, Consumer<Readback> sink, Consumer<String> defects) {
        this.sink = sink;
        this.defects = defects;
        int i = 0;
        for (ReadbackProbe p : probes) {
            Thread t = new Thread(() -> work(p), "gateb-fr-readback-" + i++);
            t.setDaemon(true);
            workers.add(t);
        }
        workers.forEach(Thread::start);
    }

    @Override
    public void committed(Renewal renewal) {
        queue.add(renewal);
    }

    /** Number of renewals waiting for a readback (diagnostic). */
    public int pending() {
        return queue.size();
    }

    private void work(ReadbackProbe probe) {
        try {
            while (true) {
                Renewal r = queue.take();
                if (r == STOP) {
                    return;
                }
                try {
                    sink.accept(probe.read(r.operationId()));
                } catch (SQLException e) {
                    defects.accept("readback for renewal " + r.seq() + " failed: " + e.getSQLState() + " " + e.getMessage());
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        for (int i = 0; i < workers.size(); i++) {
            queue.add(STOP);
        }
        try {
            for (Thread t : workers) {
                t.join(60_000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
