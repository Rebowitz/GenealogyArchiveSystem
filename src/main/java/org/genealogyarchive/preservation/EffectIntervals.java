package org.genealogyarchive.preservation;

import org.genealogyarchive.data.EffectOwnerTokens;
import org.genealogyarchive.data.EffectOwnerTokens.Backend;
import org.genealogyarchive.data.EffectOwnerTokens.Owner;
import org.genealogyarchive.data.EffectOwnerTokens.Reclaim;
import org.genealogyarchive.data.EffectOwnerTokens.Token;
import org.genealogyarchive.data.GatebPrototypeHooks;
import org.genealogyarchive.identity.GlobalIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TEST-ONLY Gate B prototype (D4-37 AU-3; feasibility branch only; never merged). Inactive unless a Gate B harness
 * calls {@link #install}; production code never does, so {@link #enter} then always grants without any token SQL and
 * every accepted path is unchanged.
 * <p>
 * Effect intervals of one writer process (Architecture C contract §5.1, §5.4): T-1 acquisition, T-6 reclaim under E-1
 * and E-2, T-2 resolution of an unknown outcome of the writer's own token transaction, and T-4 release. E-1 (the
 * recorded former process is gone on this host) is decided by an injected {@link FormerProcessCheck}: the harness
 * supplies the P1 classifier. Nothing here infers exclusion from elapsed time, a lost session, contention or a label,
 * and nothing terminates a backend.
 */
public final class EffectIntervals {

    private static final Logger log = LoggerFactory.getLogger(EffectIntervals.class);

    /** E-1: is the recorded former process gone on this host? Supplied by the harness (P1). */
    public interface FormerProcessCheck {
        Exclusion check(Owner recorded);
    }

    /** {@code established} only when the former process is reliably gone; otherwise the reason to refuse. */
    public record Exclusion(boolean established, String reason) {
    }

    /** An interval held by the calling thread, or a visible refusal (contract §5.7). */
    public record Entry(UUID operationId, UUID interval, String refusal) {
        public boolean held() {
            return refusal == null;
        }
    }

    private static volatile EffectOwnerTokens tokens;
    private static volatile Owner self;
    private static volatile FormerProcessCheck formerProcess;
    private static volatile Duration ownBackendBound = Duration.ofSeconds(10);
    private static volatile long reclaimLockTimeoutMillis = 2000;
    /** Intervals active in this JVM (Proof 2 (h)): never reclaimed by this JVM, never cleared while effects run. */
    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

    private EffectIntervals() {
    }

    /** Harness only. */
    public static synchronized void install(EffectOwnerTokens t, Owner owner, FormerProcessCheck e1,
                                            Duration t2Bound, long reclaimLockTimeout) {
        GatebPrototypeHooks.install(t);
        tokens = t;
        self = owner;
        formerProcess = e1;
        ownBackendBound = t2Bound;
        reclaimLockTimeoutMillis = reclaimLockTimeout;
    }

    public static boolean active() {
        return tokens != null;
    }

    public static Owner self() {
        return self;
    }

    public static boolean activeInThisJvm(UUID interval) {
        return ACTIVE.contains(interval);
    }

    /** Binds an interval that was set in an inserting transaction (T-1 for a receiving upload). */
    public static void adopt(UUID operationId, UUID interval) {
        ACTIVE.add(interval);
        GatebPrototypeHooks.bind(operationId, interval);
    }

    /**
     * Acquires (T-1) or reclaims (T-6) an interval for {@code operationId} on the calling thread. When the prototype
     * is inactive it grants a null interval and does nothing.
     */
    public static Entry enter(UUID operationId) {
        if (!active()) {
            return new Entry(operationId, null, null);
        }
        LAST_REFUSAL.remove();
        UUID mine = GlobalIds.newId();
        Boolean acquired = attempt(() -> tokens.acquire(operationId, self, mine).changed(), operationId, mine);
        if (acquired == null) {
            return refused(operationId, "own token transaction outcome unknown; backend still present ("
                    + EffectOwnerTokens.lastAttemptBackend().map(Backend::toString).orElse("not recorded") + ")");
        }
        if (acquired) {
            adopt(operationId, mine);
            return new Entry(operationId, mine, null);
        }
        Optional<Token> current = tokens.token(operationId);
        if (current.isEmpty()) {
            return refused(operationId, "installation not READY for this binding, or the operation does not exist");
        }
        Token t = current.get();
        if (!t.owner().host().equals(self.host())) {
            return refused(operationId, "token names another host (" + t.owner().host() + "); administrative resolution only");
        }
        if (ACTIVE.contains(t.intervalId())) {
            return refused(operationId, "interval active in this JVM");
        }
        Exclusion e1 = formerProcess.check(t.owner());
        if (!e1.established()) {
            return refused(operationId, "former writer not excluded: " + e1.reason());
        }
        Reclaim r;
        try {
            r = tokens.reclaim(operationId, t.intervalId(), self, mine, reclaimLockTimeoutMillis);
        } catch (RuntimeException e) {
            Boolean unknown = resolveOwn(operationId, mine);
            if (Boolean.TRUE.equals(unknown)) {
                adopt(operationId, mine);
                return new Entry(operationId, mine, null);
            }
            return refused(operationId, unknown == null
                    ? "own reclaim outcome unknown; backend still present"
                    : "reclaim failed: " + e.getMessage());
        }
        return switch (r.outcome()) {
            case RECLAIMED -> {
                adopt(operationId, mine);
                yield new Entry(operationId, mine, null);
            }
            case BUSY_55P03 -> refused(operationId, "operation row busy (55P03); retried later, nothing inferred");
            case TOKEN_CHANGED -> refused(operationId, "token changed since it was read; retried later");
        };
    }

    /** T-4 release by the owning thread, then local end of the interval. An unknown release outcome resolves by T-2. */
    public static void exit(Entry entry) {
        if (!active() || entry == null || !entry.held()) {
            return;
        }
        GatebPrototypeHooks.unbind(entry.operationId());
        try {
            Boolean released = attempt(() -> tokens.release(entry.operationId(), entry.interval()).changed(),
                    entry.operationId(), entry.interval());
            if (released == null) {
                log.warn("TEST-ONLY Gate B: release of {} interval {} has unknown outcome; own backend still present",
                        entry.operationId(), entry.interval());
            }
        } finally {
            ACTIVE.remove(entry.interval());
        }
    }

    /**
     * Contract C-1 and §5.1 (b)/(c): after a failed step the interval does NOT end. The token stays and the operation
     * is left to recovery: in another process after this one exits (E-1), never in this JVM (the interval stays in
     * the active set). The calling thread stops issuing EDTs for it.
     */
    public static void leaveOpen(Entry entry, Throwable cause) {
        if (!active() || entry == null || !entry.held()) {
            return;
        }
        GatebPrototypeHooks.unbind(entry.operationId());
        log.warn("TEST-ONLY Gate B: interval {} of operation {} left open after {}; token kept for recovery",
                entry.interval(), entry.operationId(), cause.getClass().getSimpleName());
    }

    /**
     * Runs a token transaction. On an error with possibly unknown outcome, resolves by T-2: wait a bounded time for the
     * exact own backend to be absent, then read. Returns null when the backend is still present (decide nothing).
     */
    private static Boolean attempt(java.util.function.BooleanSupplier tx, UUID operationId, UUID mine) {
        try {
            return tx.getAsBoolean();
        } catch (EffectOwnerTokens.InstallationNotReadyException | org.genealogyarchive.data.OutermostTransactions.NotOutermostException e) {
            throw e;
        } catch (RuntimeException e) {
            return resolveOwn(operationId, mine);
        }
    }

    /** T-2. True: the row shows this interval. False: it does not. Null: own backend still present after the bound. */
    private static Boolean resolveOwn(UUID operationId, UUID mine) {
        Optional<Backend> b = EffectOwnerTokens.lastAttemptBackend();
        if (b.isPresent()) {
            long deadline = System.nanoTime() + ownBackendBound.toNanos();
            while (tokens.backendPresent(b.get())) {
                if (System.nanoTime() - deadline >= 0) {
                    return null;
                }
                try {
                    Thread.sleep(100); // bounded wait only to observe absence (contract T-2)
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }
        return tokens.token(operationId).map(t -> t.intervalId().equals(mine)).orElse(false);
    }

    /** TEST-ONLY harness visibility: the calling thread's most recent refusal reason (cleared by a held entry). */
    private static final ThreadLocal<String> LAST_REFUSAL = new ThreadLocal<>();

    public static Optional<String> lastRefusal() {
        return Optional.ofNullable(LAST_REFUSAL.get());
    }

    private static Entry refused(UUID operationId, String reason) {
        LAST_REFUSAL.set(operationId + ": " + reason);
        log.warn("TEST-ONLY Gate B: no interval for operation {}: {}", operationId, reason);
        return new Entry(operationId, null, reason);
    }
}
