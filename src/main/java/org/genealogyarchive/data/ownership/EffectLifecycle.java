package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Decision;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * OD-4 (contract s.10.3): whether this process may start effects, and its orderly end after an identity mismatch.
 * <ul>
 *   <li>Nothing may start before a check was admitted, or while the last one could not be completed.</li>
 *   <li>A mismatch is final for the process. Nothing starts any more, and no later check lifts it.</li>
 *   <li>Every thread that can cause an effect is registered here while it can. The process exits, which is the only thing
 *       that releases the installation fence, only when none is left ({@link #exitWhenQuiet}).</li>
 * </ul>
 * One instance serves the process. Development only (D4-51): no product code creates one.
 */
public final class EffectLifecycle {

    /** Refused: this process may not do this (any more). Nothing was started. */
    public static final class EffectsStoppedException extends IllegalStateException {
        EffectsStoppedException(String message) {
            super(message);
        }
    }

    /** The registration of one effect-capable thread. It ends when closed, or when its thread has ended. */
    public final class Registration implements AutoCloseable {
        private final String purpose;
        private final Thread thread = Thread.currentThread();
        private final Admitted admitted;

        private Registration(String purpose, Admitted admitted) {
            this.purpose = purpose;
            this.admitted = admitted;
        }

        Admitted admitted() {
            return admitted;
        }

        /** The thread declares that it causes no further effect under this registration. */
        @Override
        public void close() {
            synchronized (EffectLifecycle.this) {
                registrations.remove(this);
                EffectLifecycle.this.notifyAll();
            }
        }

        @Override
        public String toString() {
            return purpose + " (" + thread.getName() + ")";
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(EffectLifecycle.class);
    /** The end of a registered thread sends no notification, so waiting looks again at this interval. */
    private static final long LOOK_AGAIN_MILLIS = 50;

    private final Set<Registration> registrations = new HashSet<>();
    /** The COMMIT calls under way, each with what cuts its connection. */
    private final Map<Object, Runnable> commits = new HashMap<>();
    /** The first admission. Later ones must equal it. */
    private Admitted admitted;
    private boolean current;
    private String mismatch;

    /** Records the result of a check, at startup and whenever it is repeated. */
    public synchronized void apply(Decision decision) {
        switch (decision) {
            case Admitted a when admitted != null && !admitted.equals(a) ->
                    latch("The identity changed while the process was running: " + admitted + " became " + a);
            case Admitted a -> {
                admitted = a;
                current = true;
            }
            case NotAdmitted n -> {
                current = false;
                if (n.mismatch()) {
                    latch("Identity mismatch: " + n.problems());
                } else if (admitted != null) {
                    // An incomplete check can still establish that this is no longer the admitted identity (finding 66-02).
                    n.observed().contradictionOf(admitted).ifPresent(this::latch);
                }
            }
        }
    }

    private void latch(String reason) {
        current = false;
        if (mismatch == null) {
            mismatch = reason;
            LOG.error("No further effects in this process. {}", reason);
            for (Runnable cutConnection : commits.values()) {
                try {
                    cutConnection.run();
                } catch (RuntimeException e) {
                    LOG.error("Could not cut the connection of a COMMIT under way", e);
                }
            }
        }
        notifyAll();
    }

    public synchronized boolean stopped() {
        return mismatch != null;
    }

    /** Registers the calling thread for a new interval. Refused unless the last check was admitted. */
    synchronized Registration start(String purpose) {
        requireNotStopped(purpose);
        if (!current) {
            throw new EffectsStoppedException("Refused: " + purpose + ". The runtime identity is not established");
        }
        return register(purpose);
    }

    /**
     * Registers the calling thread as a helper that performs filesystem work for an interval open in another thread. To be
     * closed when the thread can cause no further effect. Refused after a mismatch, or before any admission.
     */
    public synchronized Registration helper(String purpose) {
        requireNotStopped(purpose);
        if (admitted == null) {
            throw new EffectsStoppedException("Refused: " + purpose + ". The runtime identity was never established");
        }
        return register(purpose);
    }

    private Registration register(String purpose) {
        Registration r = new Registration(purpose, admitted);
        registrations.add(r);
        return r;
    }

    /**
     * {@link CommitPermit#decideCommit}: refused after a mismatch. If a mismatch is found before the COMMIT call has ended,
     * the connection is cut before {@link #apply} returns, so no COMMIT is sent from then on. The mismatch never waits for
     * the COMMIT.
     */
    synchronized Runnable decideCommit(String purpose, Runnable cutConnection) {
        requireNotStopped(purpose);
        Object commit = new Object();
        commits.put(commit, cutConnection);
        return () -> {
            synchronized (this) {
                commits.remove(commit);
            }
        };
    }

    synchronized void requireNotStopped(String purpose) {
        if (mismatch != null) {
            throw new EffectsStoppedException("Refused: " + purpose + ". " + mismatch);
        }
    }

    /**
     * After a mismatch, waits until no registered thread is left and then runs {@code exit}, which must end the process.
     * No registration can be added after a mismatch, so none can appear in between. If threads remain after
     * {@code atMost}, nothing is run: the process stays, stopped and holding its fence, and the caller may wait again. A
     * thread blocked in storage I/O can delay this without limit; that is intended (contract s.5.5 C-2).
     *
     * @return false if effect-capable threads remain
     */
    public boolean exitWhenQuiet(Duration atMost, Runnable exit) throws InterruptedException {
        Objects.requireNonNull(exit);
        long deadline = System.nanoTime() + atMost.toNanos();
        synchronized (this) {
            if (mismatch == null) {
                throw new IllegalStateException("There is no identity mismatch to exit for");
            }
            while (!quiet()) {
                long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (left <= 0) {
                    LOG.warn("Not exiting: effects may still be in progress in {}", registrations);
                    return false;
                }
                wait(Math.min(left, LOOK_AGAIN_MILLIS));
            }
        }
        LOG.info("No effect-capable thread is left; exiting. {}", mismatch);
        exit.run();
        return true;
    }

    private boolean quiet() {
        registrations.removeIf(r -> !r.thread.isAlive());
        return registrations.isEmpty();
    }
}
