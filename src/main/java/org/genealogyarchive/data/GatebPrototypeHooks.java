package org.genealogyarchive.data;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * TEST-ONLY Gate B prototype switch and per-thread interval binding (D4-37 AU-3; feasibility branch only; never
 * merged).
 * <p>
 * <b>Inactive unless a Gate B harness installs it.</b> Production code never calls {@link #install}; with nothing
 * installed, {@link #active()} is false, no interval is ever bound, and every accepted code path is unchanged (no
 * token SQL, no extra predicate, accepted multi-row renewal). The regular test suite therefore runs the accepted
 * behaviour on this branch.
 * <p>
 * When installed:
 * <ul>
 *   <li>the owning thread binds each operation's interval while it works ({@link #bind}); EDTs are issued
 *       sequentially by that thread (contract T-3 "Sequencing"), so a thread-local binding is exact;</li>
 *   <li>single-statement EDTs on O ({@code FileOperationRepository.transition}, {@code markTargetCreated},
 *       {@code releaseTarget}, {@code markStagingCleaned}) carry {@code AND effect_interval_id = :interval}
 *       (T-3: "A single-statement EDT on O itself may instead carry …");</li>
 *   <li>multi-statement EDTs call {@link #prefix} as their first statement (T-3 O prefix);</li>
 *   <li>receiver renewal is one operation per outermost transaction ({@link #perOperationRenewal}).</li>
 * </ul>
 */
public final class GatebPrototypeHooks {

    private static volatile EffectOwnerTokens tokens;
    private static final ThreadLocal<Map<UUID, UUID>> BOUND = ThreadLocal.withInitial(HashMap::new);

    private GatebPrototypeHooks() {
    }

    /** Harness only. */
    public static synchronized void install(EffectOwnerTokens t) {
        if (tokens != null && tokens != t) {
            throw new IllegalStateException("a different Gate B prototype is already installed in this JVM");
        }
        tokens = t;
    }

    public static boolean active() {
        return tokens != null;
    }

    public static EffectOwnerTokens tokens() {
        EffectOwnerTokens t = tokens;
        if (t == null) {
            throw new IllegalStateException("Gate B prototype not installed");
        }
        return t;
    }

    /**
     * F-R harness only (plan §5.9): an instrumented renewer that takes over receiver renewal for this JVM's receiving
     * uploads, so that it is the only writer of their rows during the measurement window.
     */
    public interface ReceiverRenewalOverride {
        void receivingStarted(UUID operationId);

        void receivingEnded(UUID operationId);
    }

    private static volatile ReceiverRenewalOverride renewalOverride;

    /** Harness only (F-R). */
    public static void installRenewalOverride(ReceiverRenewalOverride o) {
        renewalOverride = o;
    }

    public static ReceiverRenewalOverride renewalOverride() {
        return renewalOverride;
    }

    /** Per-operation receiver renewal (contract §5.4.1) instead of the accepted multi-row statement. */
    public static boolean perOperationRenewal() {
        return active();
    }

    public static void bind(UUID operationId, UUID interval) {
        if (active()) {
            BOUND.get().put(operationId, interval);
        }
    }

    public static void unbind(UUID operationId) {
        BOUND.get().remove(operationId);
    }

    /** The interval this thread holds for the operation, if the prototype is active and one is bound. */
    public static Optional<UUID> intervalFor(UUID operationId) {
        if (!active()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BOUND.get().get(operationId));
    }

    /**
     * T-3 complete O prefix (contract §5.4.2): every listed operation must be held by this thread, otherwise the EDT
     * refuses before any lock ({@link EffectOwnerTokens.OwnershipLostException} with a null interval) and rolls back.
     * No-op when the prototype is inactive.
     */
    public static void prefixComplete(java.util.Collection<UUID> operationIds) {
        if (!active()) {
            return;
        }
        Map<UUID, UUID> held = new HashMap<>();
        for (UUID op : operationIds) {
            UUID interval = BOUND.get().get(op);
            if (interval == null) {
                throw new EffectOwnerTokens.OwnershipLostException(op, null);
            }
            held.put(op, interval);
        }
        tokens().prefix(held);
    }

    /**
     * T-3 O prefix for the listed operations that this thread holds, as the first statement of the current EDT.
     * No-op when the prototype is inactive or nothing is bound.
     */
    public static void prefix(UUID... operationIds) {
        if (!active()) {
            return;
        }
        Map<UUID, UUID> held = new HashMap<>();
        for (UUID op : operationIds) {
            UUID interval = BOUND.get().get(op);
            if (interval != null) {
                held.put(op, interval);
            }
        }
        if (!held.isEmpty()) {
            tokens().prefix(held);
        }
    }
}
