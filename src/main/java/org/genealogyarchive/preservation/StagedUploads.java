package org.genealogyarchive.preservation;

import org.genealogyarchive.files.StagingArea;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

/**
 * The one removal of an operation's staged upload, and its record. It is recorded only once the file is gone and its
 * directory was flushed; until then recovery repeats both, also if the file is already gone (GAS-P4-041).
 */
final class StagedUploads {

    private static final Logger log = LoggerFactory.getLogger(StagedUploads.class);

    private StagedUploads() {
    }

    /** Removal by administration or destruction, which has just ended the operation. */
    static void removeAfterEnd(PreservationContext ctx, UUID operationId) {
        ctx.staging().ifPresent(staging -> {
            try (OperationEffects.Work work = ctx.effects().cleanupOf(operationId)) {
                remove(ctx, work, operationId, staging);
            }
        });
    }

    /** @return false if the removal is not established, so nothing was recorded and it is still pending */
    static boolean remove(PreservationContext ctx, OperationEffects.Work work, UUID operationId, StagingArea staging) {
        Path staged = staging.fileFor(operationId);
        try {
            work.storage(staged, () -> {
                if (!staging.delete(operationId)) {
                    throw new IOException("it is still there");
                }
                work.flushNames(staged.getParent());
                return null;
            });
        } catch (IOException e) {
            log.warn("Staged temporary of operation {} could not be removed yet; recovery will retry", operationId);
            return false;
        }
        work.apply("the staging cleanup of operation " + operationId, () -> {
            ctx.operations().markStagingCleaned(operationId);
            return true;
        });
        return true;
    }
}
