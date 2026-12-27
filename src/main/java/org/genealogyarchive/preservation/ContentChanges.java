package org.genealogyarchive.preservation;

import org.genealogyarchive.preservation.OperationEffects.RefusedException;
import org.genealogyarchive.preservation.OperationEffects.Scope;

import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Changes of stored content decided from an observation, on behalf of no operation: integrity checks and recovery. The product
 * makes them as accepted. With durable ownership (contract s.5.4.2, s.5.8; F5-3) the content row is locked, every unfinished
 * operation on the content takes part, and nothing is changed unless the content and the object are still as observed.
 *
 * <p>An unfinished destruction always refuses: whether its removal tolerates such a change is settled only with the conversion
 * of destruction (Group 4).
 */
final class ContentChanges {

    private ContentChanges() {
    }

    /**
     * @param seen   the content as it was when the object was examined
     * @param object what was found at its current location then; null if the change does not rest on that
     * @return what {@code change} returned; the transaction committed only if that is true
     * @throws RefusedException if nothing could be decided now; nothing was changed
     */
    static boolean apply(PreservationContext ctx, String what, FileContent seen, Observed object, Predicate<Scope> change) {
        UUID id = seen.contentId();
        if (!ctx.effects().owned()) {
            return ctx.effects().applyToContent(what, id, List.of(), change);
        }
        return BoundedAttempts.run(what, () -> ctx.effects().applyToContent(what, id, unfinished(ctx, id), scope -> {
            FileContent now = ctx.contents().lock(id).orElse(null);
            scope.requireTakingPart(() -> unfinished(ctx, id));
            if (now == null || now.state() != seen.state() || now.currentGeneration() != seen.currentGeneration()
                    || !now.volumeId().equals(seen.volumeId()) || !Objects.equals(now.currentPath(), seen.currentPath())) {
                throw new RefusedException("Content " + id + " is no longer as it was when it was examined");
            }
            if (now.currentPath() != null && !ctx.operations().ownersOf(now.volumeId(), now.currentPath().value()).isEmpty()) {
                throw new RefusedException("An operation claims the location of the stored original of content " + id);
            }
            if (object != null && !object.sameAs(object.again(ctx, now))) {
                throw new RefusedException("The object at the location of content " + id + " changed while it was examined");
            }
            return change.test(scope);
        }));
    }

    private static List<UUID> unfinished(PreservationContext ctx, UUID contentId) {
        List<FileOperation> operations = ctx.operations().unfinishedOn(contentId);
        for (FileOperation op : operations) {
            if (op.kind() == OperationKind.DESTROY) {
                throw new RefusedException("Destruction " + op.operationId() + " of content " + contentId + " is not finished; "
                        + "changes beside it are not yet shown to be safe (Group 4)");
            }
        }
        return operations.stream().map(FileOperation::operationId).toList();
    }

    /** What an examination found at the current location: verified absence, or an object with these attributes. */
    record Observed(org.genealogyarchive.files.ManagedVolume volume, Presence.Probe probe) {

        private Presence.Probe again(PreservationContext ctx, FileContent content) {
            return Presence.probe(ctx, volume, content.currentPath().value());
        }

        private boolean sameAs(Presence.Probe now) {
            if (probe.verifiedAbsent()) {
                return now.verifiedAbsent();
            }
            if (!now.present()) {
                return false;
            }
            BasicFileAttributes a = probe.attributes();
            BasicFileAttributes b = now.attributes();
            return a.size() == b.size() && a.lastModifiedTime().equals(b.lastModifiedTime())
                    && a.creationTime().equals(b.creationTime()) && Objects.equals(a.fileKey(), b.fileKey())
                    && a.isRegularFile() == b.isRegularFile();
        }
    }
}
