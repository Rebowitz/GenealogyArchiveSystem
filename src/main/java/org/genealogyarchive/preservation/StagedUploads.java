package org.genealogyarchive.preservation;

import org.genealogyarchive.files.StagingArea;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

/** Removal of an operation's staged upload by whoever works on the operation, and its record. */
final class StagedUploads {

    private static final Logger log = LoggerFactory.getLogger(StagedUploads.class);

    private StagedUploads() {
    }

    static void remove(PreservationContext ctx, OperationEffects.Work work, UUID operationId, StagingArea staging) {
        Path staged = staging.fileFor(operationId);
        try {
            work.storage(staged, () -> {
                if (!staging.delete(operationId)) {
                    throw new IOException("it is still there");
                }
                work.settleNames(staged.getParent());
                return null;
            });
        } catch (IOException e) {
            log.warn("Staged temporary of operation {} could not be removed yet; recovery will retry", operationId);
            return;
        }
        work.apply("the staging cleanup of operation " + operationId, () -> {
            ctx.operations().markStagingCleaned(operationId);
            return true;
        });
    }
}
