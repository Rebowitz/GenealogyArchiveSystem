package org.genealogyarchive.candidate;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.preservation.OperationEffects;
import org.genealogyarchive.service.RuleViolationException;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Owned effects, counting for each thread the works it has open.
 *
 * <p>With durable ownership a receiving upload keeps a database connection for its lock until it ends; without it, none. So that uploads can
 * never take all connections from the rest of the process, their number is limited, and one too many is refused before anything is recorded.
 */
final class EffectsInProgress implements OperationEffects {

    /** Connections that uploads leave to everything else, their own renewal included. */
    static final int RESERVED = 4;

    private final OperationEffects effects;
    private final ThreadLocal<Integer> open;
    private final Receivers receivers;

    /** @param receivers of the pool that these effects use */
    EffectsInProgress(OperationEffects effects, ThreadLocal<Integer> open, Receivers receivers) {
        this.effects = effects;
        this.open = open;
        this.receivers = receivers;
    }

    /**
     * How many uploads the process may receive at once over one pool: one object for each pool, however often services are made over it, and
     * for uploads and repairs together. If the reserve would not be left, there are none (finding 100-04). The reserve is headroom in this
     * pool, no guarantee for any one use of it, and says nothing about other processes.
     */
    record Receivers(int capacity, Semaphore free) {
        static Receivers of(int connections) {
            int capacity = Math.max(0, connections - RESERVED);
            return new Receivers(capacity, new Semaphore(capacity));
        }
    }

    private Work counted(Work work, Runnable afterwards) {
        open.set(open.get() + 1);
        boolean[] ended = {false};
        return Proxies.on(Work.class, work, "close", close -> {
            try {
                close.run();
            } finally {
                if (!ended[0]) {
                    ended[0] = true;
                    open.set(open.get() - 1);
                    afterwards.run();
                }
            }
        });
    }

    @Override
    public boolean owned() {
        return effects.owned();
    }

    @Override
    public Optional<Work> begin(UUID operationId) {
        return effects.begin(operationId).map(w -> counted(w, () -> { }));
    }

    @Override
    public Work beginReceiving(NewOperation operation, String detail) {
        if (receivers.capacity == 0) {
            throw new RuleViolationException("This installation has too few database connections to receive uploads (database.maxPoolSize has to be at least "
                    + (RESERVED + 1) + "). Nothing was archived.");
        }
        if (!receivers.free.tryAcquire()) {
            throw new RuleViolationException("Too many uploads are being received at the moment. Nothing was archived; try again when one has finished.");
        }
        Work work = null;
        try {
            return work = counted(effects.beginReceiving(operation, detail), receivers.free::release);
        } finally {
            if (work == null) {
                receivers.free.release();
            }
        }
    }

    @Override
    public Work beginCreating(String what, UUID operationId, Collection<UUID> others, Consumer<Creation> change) {
        return counted(effects.beginCreating(what, operationId, others, change), () -> { });
    }

    @Override
    public boolean applyToContent(String what, UUID contentId, Collection<UUID> unfinished, Predicate<Scope> change) {
        return effects.applyToContent(what, contentId, unfinished, change);
    }
}
