package org.genealogyarchive.preservation;

import org.genealogyarchive.data.UnresolvedObjectRepository;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;
import org.genealogyarchive.preservation.OperationEffects.Scope;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The operations that a transaction concerns when it makes a location historical: that ends every claim on the location,
 * directly or through the triggers of V0015, and may close the open unresolved record there (contract s.5.4 T-3, GAS-P4-004).
 */
final class LocationClaims {

    private LocationClaims() {
    }

    static Set<UUID> concerned(PreservationContext ctx, UUID volumeId, String path) {
        Set<UUID> ids = new LinkedHashSet<>(ctx.operations().ownersOf(volumeId, path));
        ctx.unresolved().openAt(volumeId, path).map(UnresolvedObjectRepository.Entry::operationId).ifPresent(ids::add);
        return ids;
    }

    /**
     * In the transaction, after the content row is locked. With durable ownership every operation concerned must take part,
     * and nobody but {@code operationId} and finished operations may claim the location.
     */
    static void requireOurs(PreservationContext ctx, Scope scope, UUID volumeId, String path, UUID operationId) {
        if (!ctx.effects().owned()) {
            return;
        }
        requireNoOtherClaim(ctx, volumeId, path, operationId);
        scope.requireTakingPart(() -> concerned(ctx, volumeId, path));
    }

    /** A claim of another unfinished operation is about an object that it created there itself. */
    static void requireNoOtherClaim(PreservationContext ctx, UUID volumeId, String path, UUID operationId) {
        for (UUID owner : ctx.operations().ownersOf(volumeId, path)) {
            Optional<FileOperation> claimant = owner.equals(operationId) ? Optional.empty() : ctx.operations().find(owner);
            if (claimant.isPresent() && !claimant.get().state().isFinal()) {
                throw new RefusedException("Operation " + owner + ", which is not finished, claims the object at " + path
                        + "; its claim was left as it is");
            }
        }
    }
}
