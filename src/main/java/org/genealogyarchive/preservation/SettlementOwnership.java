package org.genealogyarchive.preservation;

import org.genealogyarchive.data.EffectOwnerTokens;
import org.genealogyarchive.data.GatebPrototypeHooks;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * TEST-ONLY Gate B prototype (feasibility branch only; D4-37 AU-3, GAS-GB-PREP-007 limitations 1 and 2). Inert unless
 * a Gate B harness installed the prototype: {@link #establish} then returns an empty ownership and nothing changes.
 *
 * <p>Contract §5.4.2, {@code QuarantineMoves} row: "Intent and settlement are EDTs under the <b>Q operation's</b>
 * interval. The complete prefix includes every operation whose claim {@code releaseTargetsAt} touches, including
 * qualifying final stale claimants. A repair's own token alone never authorizes another Q operation's settlement."
 * And T-3: before any lock, determine the complete set; hold the interval for every member; on a missing prefix member,
 * roll back and rediscover.
 * <ul>
 *   <li>The Q operation's interval is used only if the calling thread already holds it (the Q operation's own worker,
 *       recovery or cancellation inside that interval). Otherwise it is acquired (T-1) or reclaimed (T-6, E-1/E-2) here,
 *       <b>before</b> any physical effect of the settlement. A caller holding some other operation's interval (a repair
 *       retiring a superseded generation, a destruction) therefore never settles on that token alone.</li>
 *   <li>Every claimant operation whose claim the settlement releases (same volume, {@code target_path} = the move's
 *       source, {@code target_created}) is likewise held or acquired before any effect.</li>
 *   <li>Any refusal releases what was acquired here and throws {@link NotOwnedException}: nothing is moved or
 *       recorded, and the settlement is retried later (contract §5.7).</li>
 *   <li>Inside the settlement transaction, {@link #prefixAndRevalidate} takes the complete O prefix in PostgreSQL UUID
 *       order and then re-reads the claimant set without locking it. A claimant that appeared since discovery is a late
 *       discovery: the transaction rolls back ({@link LateDiscoveryException}) and the caller rediscovers.</li>
 * </ul>
 */
final class SettlementOwnership {

    /** No interval could be established for a member of the settlement's operation set. Nothing was done. */
    static final class NotOwnedException extends IOException {
        NotOwnedException(String message) {
            super(message);
        }
    }

    /** T-3 late discovery: a claimant outside the prefix was found after the prefix; the transaction rolled back. */
    static final class LateDiscoveryException extends RuntimeException {
        LateDiscoveryException(String message) {
            super(message);
        }
    }

    private static final Ownership NONE = new Ownership(null, Set.of(), List.of());

    /** The complete operation set of one settlement, and the intervals entered for it here (released by {@link #end}). */
    record Ownership(UUID quarantineOperation, Set<UUID> members, List<EffectIntervals.Entry> entered) {
        boolean active() {
            return quarantineOperation != null;
        }
    }

    private SettlementOwnership() {
    }

    static Ownership establish(PreservationContext ctx, UUID quarantineOperation, UUID volumeId, String sourcePath)
            throws NotOwnedException {
        if (!EffectIntervals.active()) {
            return NONE;
        }
        Set<UUID> members = new TreeSet<>(EffectOwnerTokens.POSTGRES_UUID_ORDER);
        members.add(quarantineOperation);
        members.addAll(ctx.operations().targetClaimantsAt(volumeId, sourcePath));
        List<EffectIntervals.Entry> entered = new ArrayList<>();
        for (UUID op : members) {
            if (GatebPrototypeHooks.intervalFor(op).isPresent()) {
                continue; // this thread already holds it (e.g. the Q operation's own worker)
            }
            EffectIntervals.Entry e = EffectIntervals.enter(op);
            if (!e.held()) {
                entered.forEach(EffectIntervals::exit);
                throw new NotOwnedException("settlement of the quarantine move of operation " + quarantineOperation
                        + " needs the interval of operation " + op + (op.equals(quarantineOperation) ? " (the Q operation)"
                        : " (a claimant at " + sourcePath + ")") + ": " + e.refusal() + "; nothing was moved or recorded");
            }
            entered.add(e);
        }
        return new Ownership(quarantineOperation, Set.copyOf(members), List.copyOf(entered));
    }

    /**
     * First statements of the settlement EDT: the complete O prefix, then the late-discovery check. Must run inside the
     * settlement transaction, before any other lock or write of it.
     */
    static void prefixAndRevalidate(PreservationContext ctx, Ownership ownership, UUID volumeId, String sourcePath) {
        if (!ownership.active()) {
            return;
        }
        GatebPrototypeHooks.prefixComplete(ownership.members());
        for (UUID claimant : ctx.operations().targetClaimantsAt(volumeId, sourcePath)) {
            if (!ownership.members().contains(claimant)) {
                throw new LateDiscoveryException("claimant " + claimant + " at " + sourcePath
                        + " was not in the settlement's prefix; rolled back to rediscover");
            }
        }
    }

    /** T-4 for the intervals entered here, after the settlement's last effect. */
    static void end(Ownership ownership) {
        ownership.entered().forEach(EffectIntervals::exit);
    }

    /** C-1: a failed step leaves the intervals entered here open for recovery. */
    static void leaveOpen(Ownership ownership, Throwable cause) {
        ownership.entered().forEach(e -> EffectIntervals.leaveOpen(e, cause));
    }
}
