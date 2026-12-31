package org.genealogyarchive.preservation;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.files.StagingArea;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.storage.StorageVolume;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Receiving side of ingestion (runs in the web process; BUILD-SPEC s.31 steps 1-4, F-001).
 * <p>
 * The web process never writes to an archival Storage Volume. It streams each upload into the
 * installation-local staging area while measuring size and SHA-256, enforces the upload limit as
 * bytes arrive, reports progress so recovery can tell an active upload from an abandoned one, and
 * hands the staged operation to the worker. Success is reported to the user only after the worker
 * has verified and committed the File.
 */
public final class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);
    private static final Pattern ITEM_KEY = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final long HEARTBEAT_MILLIS = 1000;

    private final PreservationContext ctx;
    /** Uploads this process is receiving right now; their receiver leases are renewed on a timer. */
    private final Set<UUID> receiving = ConcurrentHashMap.newKeySet();
    private ScheduledExecutorService leaseRenewer;

    public IngestionService(PreservationContext ctx) {
        this.ctx = ctx;
    }

    /**
     * Pause between two renewal passes: a quarter of the receiving timeout, between 200 ms and 5 s. It begins when a pass has ended,
     * so the time from one renewal of an upload to the next is this pause plus the length of a pass. No number of renewals within the
     * timeout is guaranteed.
     */
    long leaseIntervalMillis() {
        long quarter = ctx.settings().receivingTimeout().toMillis() / 4;
        return Math.max(200, Math.min(5000, quarter));
    }

    /**
     * Bound on one renewal's wait for its operation row (transaction-local {@code lock_timeout}): a quarter of the
     * renewal interval, so 50 ms to 1.25 s. A row held by another transaction then delays the renewal of the other
     * uploads in the same pass by at most this bound, and the bounds of several such rows add up, because one thread
     * renews all uploads one after the other. With the configurable minimum receiving timeout (PT1M) four rows held
     * throughout make the renewals of the others about 10 s apart, and about 44 make them a minute apart (finding
     * 53-01). The statements themselves come on top; a held row is itself not renewed. Renewals have a connection of their
     * own ({@code DataSources.createForRenewals}), so they do not wait for the process's ordinary connections. While the
     * database cannot be reached, nothing is renewed.
     */
    long renewalLockWaitMillis() {
        return leaseIntervalMillis() / 4;
    }

    /**
     * One renewal pass: each upload this process is receiving is renewed in its own outermost single-row
     * transaction (contract s.5.4.1), so a failed or busy renewal neither prevents nor undoes the others. A failure
     * is logged; it is not taken as evidence that any receiver stopped (only the stale-lease predicate in recovery
     * decides that, from the database clock).
     *
     * @param operationIds the uploads this process is receiving, as a snapshot
     * @return how many leases were renewed
     */
    int renewReceiverLeases(List<UUID> operationIds) {
        Duration lockWait = Duration.ofMillis(renewalLockWaitMillis());
        int renewed = 0;
        for (UUID operationId : operationIds) {
            try {
                if (ctx.operations().renewReceiver(operationId, lockWait)) {
                    renewed++;
                }
            } catch (RuntimeException e) {
                log.warn("The receiver lease of upload {} could not be renewed in this pass: {}", operationId, e.getMessage());
            }
        }
        return renewed;
    }

    private synchronized void ensureLeaseRenewer() {
        if (leaseRenewer != null) {
            return;
        }
        leaseRenewer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "gas-upload-receiver-lease");
            t.setDaemon(true);
            return t;
        });
        long interval = leaseIntervalMillis();
        leaseRenewer.scheduleWithFixedDelay(() -> {
            try {
                renewReceiverLeases(List.copyOf(receiving));
            } catch (RuntimeException e) {
                log.warn("Upload receiver leases could not be renewed: {}", e.getMessage());
            }
        }, interval, interval, TimeUnit.MILLISECONDS);
    }

    /** An upload request: provenance captured from the browser at upload time. */
    public record Upload(UUID batchId, String itemKey, String originalFilename, Instant clientLastModified,
                         Restriction restriction, String sourceNote, UUID parentFileId, String derivationMethod) {
    }

    /** Where new uploads would go and whether ingestion is possible right now. */
    public record Readiness(boolean ready, String explanation, StorageVolume volume, long maxUploadBytes) {
    }

    /** Checks whether ingestion can accept uploads (volume set, initialized and present; staging usable). */
    public Readiness readiness(Actor actor) {
        AccessPolicy.require(actor, Permission.INGEST_FILES);
        long max = ctx.settings().maxUploadBytes();
        var volumeId = ctx.archives().ingestionVolume();
        if (volumeId.isEmpty()) {
            return new Readiness(false, "No ingestion volume has been chosen for this archive (Archive settings).", null, max);
        }
        StorageVolume volume = ctx.volumes().findById(volumeId.get()).orElseThrow();
        try {
            ctx.openVolume(volume.volumeId());
            ctx.requireStaging();
        } catch (RuntimeException e) {
            return new Readiness(false, e.getMessage(), volume, max);
        }
        return new Readiness(true, "Uploads are stored on volume '" + volume.name() + "'.", volume, max);
    }

    /** Starts an upload batch. Refuses visibly if ingestion is not possible. */
    public UploadBatch startBatch(Actor actor, String note) {
        Readiness r = readiness(actor);
        if (!r.ready()) {
            throw new RuleViolationException("Files cannot be uploaded right now: " + r.explanation());
        }
        UUID batchId = GlobalIds.newId();
        ctx.operations().insertBatch(batchId, actor.userId(), r.volume().volumeId(), blankToNull(note, 2000));
        return ctx.operations().findBatch(batchId).orElseThrow();
    }

    public UploadBatch batch(Actor actor, UUID batchId) {
        AccessPolicy.require(actor, Permission.INGEST_FILES);
        UploadBatch b = ctx.operations().findBatch(batchId)
                .orElseThrow(() -> new NotFoundException("The upload batch"));
        if (!b.createdBy().equals(actor.userId()) && !AccessPolicy.allows(actor, Permission.MANAGE_PRESERVATION)) {
            throw new NotFoundException("The upload batch");
        }
        return b;
    }

    public List<FileOperation> batchItems(Actor actor, UUID batchId) {
        batch(actor, batchId);
        return ctx.operations().byBatch(batchId).stream().map(op -> shownTo(actor, op)).toList();
    }

    /**
     * GAS-P2-003: an upload whose File is restricted now (restricted by an Administrator after the
     * upload, or inherited from a restricted parent) is shown without its File, content or storage
     * reference to a reader who may not see restricted Files.
     */
    FileOperation shownTo(Actor actor, FileOperation op) {
        if (op.fileId() == null || AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_FILES)) {
            return op;
        }
        boolean hidden = ctx.files().find(op.fileId()).map(ArchivalFile::restricted).orElse(true);
        return hidden ? op.withoutFileReference() : op;
    }

    /** True if this batch already has an operation for the item key (a resent or repeated item). */
    public boolean itemExists(Actor actor, UUID batchId, String itemKey) {
        batch(actor, batchId);
        return ctx.operations().findByBatchItem(batchId, itemKey).isPresent();
    }

    /** The operation, if the actor started it (or may manage preservation). */
    public FileOperation operation(Actor actor, UUID operationId) {
        AccessPolicy.require(actor, Permission.INGEST_FILES);
        FileOperation op = ctx.operations().find(operationId).orElseThrow(() -> new NotFoundException("The upload"));
        if (!actor.userId().equals(op.actorUserId()) && !AccessPolicy.allows(actor, Permission.MANAGE_PRESERVATION)) {
            throw new NotFoundException("The upload");
        }
        return shownTo(actor, op);
    }

    /**
     * Receives one upload into staging. If the batch already has an operation for this item key
     * (a resent request after a network failure), that operation is returned and the body is not
     * read: a retry never creates a second File (BI-008, TX-003).
     *
     * @param declaredLength the request's Content-Length, or -1 if unknown (chunked)
     * @throws UploadTooLargeException if the declared or received size exceeds the limit
     */
    public FileOperation receive(Actor actor, Upload upload, long declaredLength, InputStream body) {
        UploadBatch batch = batch(actor, upload.batchId());
        if (upload.itemKey() == null || !ITEM_KEY.matcher(upload.itemKey()).matches()) {
            throw new RuleViolationException("Each uploaded file needs an item key of letters, digits, '-' or '_'.");
        }
        var existing = ctx.operations().findByBatchItem(batch.batchId(), upload.itemKey());
        if (existing.isPresent()) {
            return shownTo(actor, existing.get());
        }
        long max = ctx.settings().maxUploadBytes();
        if (declaredLength > max) {
            throw new UploadTooLargeException(max);
        }
        String filename = originalFilename(upload.originalFilename());
        Restriction restriction = upload.restriction() == null ? Restriction.NORMAL : upload.restriction();
        String method = null;
        if (upload.parentFileId() != null) {
            var parent = ctx.files().find(upload.parentFileId())
                    .filter(f -> f.lifecycle() != FileLifecycle.DESTROYED)
                    .filter(f -> !f.restricted() || AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_FILES))
                    .orElseThrow(() -> new NotFoundException("The parent file"));
            method = blankToNull(upload.derivationMethod(), 200);
            if (method == null) {
                throw new RuleViolationException("Describe how the derivative was made (for example: cropped in an external editor).");
            }
            if (ctx.files().selfOrAncestorRestricted(parent.fileId())) {
                restriction = Restriction.RESTRICTED;
            }
        }
        StagingArea staging = ctx.requireStaging();
        try {
            ctx.openVolume(batch.volumeId());
        } catch (RuntimeException e) {
            throw new RuleViolationException("Files cannot be uploaded right now: " + e.getMessage());
        }

        UUID operationId = GlobalIds.newId();
        OperationEffects.Work work = ctx.effects().beginReceiving(new FileOperationRepository.NewOperation(operationId, OperationKind.INGEST,
                OperationState.RECEIVING, actor, batch.volumeId(), batch.batchId(), upload.itemKey(),
                staging.nameFor(operationId), null, null, null, filename, upload.clientLastModified(),
                blankToNull(upload.sourceNote(), 2000), restriction, upload.parentFileId(), method),
                "upload started by " + actor.label());
        stage(work, operationId, staging, declaredLength, body, max);
        return shownTo(actor, ctx.operations().find(operationId).orElseThrow());
    }

    /**
     * Streams the body into staging. On any failure the partial temporary is removed and the
     * operation is ABANDONED; the user's source file is never touched. Ends {@code work}, before the
     * worker is told about the staged upload.
     */
    void stage(OperationEffects.Work work, UUID operationId, StagingArea staging, long declaredLength, InputStream body,
               long max) {
        boolean staged;
        try (work) {
            // GAS-P2-001: while the upload is received, the receiver lease is renewed independently of bytes.
            ensureLeaseRenewer();
            receiving.add(operationId);
            staged = receive(work, operationId, staging, declaredLength, body, max);
        } finally {
            receiving.remove(operationId);
        }
        if (staged) {
            boolean repair = ctx.operations().find(operationId).map(o -> o.kind() == OperationKind.REPAIR).orElse(false);
            ctx.enqueue(repair ? PreservationContext.JOB_REPAIR : PreservationContext.JOB_INGEST, operationId);
        }
    }

    /**
     * What was written to staging.
     *
     * @param ended why receiving ended early, if that was not storage: every request to storage had returned; else null
     */
    private record Received(long size, String sha256, Exception ended) {
    }

    private boolean receive(OperationEffects.Work work, UUID operationId, StagingArea staging, long declaredLength,
                            InputStream body, long max) {
        Received received;
        try {
            received = work.storage(staging.fileFor(operationId),
                    () -> write(work, operationId, staging, declaredLength, body, max));
            if (received.ended() instanceof IOException e) {
                throw e;
            }
            if (received.ended() instanceof RuntimeException e) {
                throw e;
            }
        } catch (UploadTooLargeException e) {
            abandon(work, operationId, staging, "The upload exceeded the limit of " + max + " bytes and was discarded.");
            throw e;
        } catch (IOException | RuntimeException e) {
            abandon(work, operationId, staging, readTimedOut(e)
                    ? "The browser sent no data for longer than the server's read timeout, so the upload was ended; "
                            + "nothing was archived and the source file was not touched."
                    : "The upload did not complete (" + e.getMessage() + "); nothing was archived and the source file was not touched.");
            return false;
        }
        try {
            ctx.faults().reach(FaultPoints.Point.AFTER_STAGING_WRITE, operationId);
        } catch (IOException e) {
            abandon(work, operationId, staging, "The upload could not be staged (" + e.getMessage() + ").");
            return false;
        }
        boolean staged = work.apply("the end of receiving operation " + operationId, () -> ctx.operations().transition(
                operationId, OperationState.RECEIVING, OperationState.STAGED, "received " + received.size() + " bytes",
                Map.of("expected_size", received.size(), "expected_sha256", received.sha256(),
                        "received_bytes", received.size())));
        if (!staged) {
            log.warn("Upload {} was abandoned by recovery before it could be staged", operationId);
            StagedUploads.remove(ctx, work, operationId, staging);
        }
        return staged;
    }

    private Received write(OperationEffects.Work work, UUID operationId, StagingArea staging, long declaredLength,
                           InputStream body, long max) throws IOException {
        MessageDigest digest = Sha256.digest();
        long received = 0;
        try (FileChannel out = staging.create(operationId)) {
            byte[] buffer = new byte[ContentIo.CHUNK];
            long lastBeat = System.nanoTime();
            while (true) {
                int n;
                try {
                    if ((System.nanoTime() - lastBeat) / 1_000_000 >= HEARTBEAT_MILLIS) {
                        lastBeat = System.nanoTime();
                        long soFar = received;
                        if (!work.apply("the progress of operation " + operationId,
                                () -> ctx.operations().heartbeat(operationId, soFar))) {
                            throw new IOException("the upload is no longer being received (it was abandoned)");
                        }
                    }
                    n = body.read(buffer);
                    if (n < 0) {
                        if (declaredLength >= 0 && received != declaredLength) {
                            throw new IOException("the upload ended after " + received + " of " + declaredLength + " bytes");
                        }
                        break;
                    }
                    received += n;
                    if (received > max) {
                        throw new UploadTooLargeException(max);
                    }
                } catch (IOException | RuntimeException e) {
                    return new Received(received, null, e); // not from storage, which has done all it was asked
                }
                digest.update(buffer, 0, n);
                ByteBuffer bb = ByteBuffer.wrap(buffer, 0, n);
                while (bb.hasRemaining()) {
                    out.write(bb);
                }
            }
            work.force(staging.fileFor(operationId), out);
        }
        work.flushNames(staging.fileFor(operationId).getParent());
        return new Received(received, Sha256.hex(digest.digest()), null);
    }

    /** The live-request timeout: the server stopped waiting for a client that sent nothing. */
    private static boolean readTimedOut(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof java.net.SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private void abandon(OperationEffects.Work work, UUID operationId, StagingArea staging, String message) {
        work.apply("the abandonment of operation " + operationId, () -> ctx.operations().transition(operationId,
                OperationState.RECEIVING, OperationState.ABANDONED, message, Map.of("message", message)));
        StagedUploads.remove(ctx, work, operationId, staging);
    }

    /** Keeps only the final name component as captured; rejects empty and control characters. */
    static String originalFilename(String raw) {
        if (raw == null) {
            throw new RuleViolationException("The original filename is missing.");
        }
        String name = raw;
        int cut = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (cut >= 0) {
            name = name.substring(cut + 1);
        }
        if (name.isBlank() || name.length() > 1024 || name.chars().anyMatch(c -> c < 0x20 || c == 0x7F)) {
            throw new RuleViolationException("The original filename is empty, too long or contains control characters.");
        }
        return name;
    }

    private static String blankToNull(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.strip();
        if (t.length() > max) {
            throw new RuleViolationException("A text value is longer than " + max + " characters.");
        }
        return t;
    }

    /** The upload is larger than the configured limit. */
    public static final class UploadTooLargeException extends RuleViolationException {
        private final long limit;

        public UploadTooLargeException(long limit) {
            super("The file is larger than this archive's upload limit of " + limit + " bytes (files.maxUploadBytes).");
            this.limit = limit;
        }

        public long limit() {
            return limit;
        }
    }
}
