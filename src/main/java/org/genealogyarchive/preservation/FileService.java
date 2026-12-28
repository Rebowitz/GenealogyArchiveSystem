package org.genealogyarchive.preservation;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.ArchivalFileRepository;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.OutermostTransactions;
import org.genealogyarchive.files.ManagedVolume;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Viewing, correcting, deleting, restoring, destroying and downloading archival Files.
 * <p>
 * <b>Restriction rule (Phase 2, P2-H/B2):</b> a RESTRICTED File is visible only to actors with
 * {@link Permission#VIEW_RESTRICTED_FILES} (Administrators). For everyone else every route - view,
 * download, thumbnail, derivative and duplicate notices, history, friendly-ID lookup and guessed IDs -
 * behaves exactly as for a File that does not exist ({@link NotFoundException} "The file").
 */
public final class FileService {

    private static final String NOT_FOUND = "The file";

    private final PreservationContext ctx;
    /** Restrictions run in their own READ COMMITTED transactions: each statement must see what committed before it. */
    private final OutermostTransactions restrictions;

    public FileService(PreservationContext ctx) {
        this.ctx = ctx;
        TransactionTemplate readCommitted = new TransactionTemplate(ctx.tx().getTransactionManager());
        readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.restrictions = new OutermostTransactions(readCommitted);
    }

    /** Everything shown on a File's page, already filtered for the actor. */
    public record FileView(ArchivalFile file, FileContent content, Optional<Derivation> derivation,
                           Optional<ArchivalFile> parent, List<ArchivalFile> derivatives,
                           List<ArchivalFile> sharingContent, List<IntegrityFinding> openFindings,
                           List<FileOperation> operations, boolean canSeeRestricted) {
    }

    public static boolean canSee(Actor actor, ArchivalFile file) {
        return AccessPolicy.allows(actor, Permission.VIEW_ARCHIVE)
                && (!file.restricted() || AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_FILES));
    }

    /** The File if the actor may see it; otherwise "not found" (never "forbidden"). */
    public ArchivalFile get(Actor actor, UUID fileId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.files().find(fileId).filter(f -> canSee(actor, f)).orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }

    /** Looks up {@code F00042}-style identifiers, subject to the same visibility rule. */
    public ArchivalFile getByFriendlyId(Actor actor, String friendlyId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        // GAS-P2-R02: the same parsing that Change History authorization uses to recognise references.
        long number = FileIdentifiers.friendlyNumber(friendlyId).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        return ctx.files().findByFriendlyNumber(number).filter(f -> canSee(actor, f))
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }

    public FileView view(Actor actor, UUID fileId) {
        ArchivalFile file = get(actor, fileId);
        FileContent content = ctx.contents().find(file.contentId()).orElseThrow();
        Optional<Derivation> derivation = ctx.files().derivation(fileId);
        Optional<ArchivalFile> parent = derivation.flatMap(d -> ctx.files().find(d.parentFileId())).filter(p -> canSee(actor, p));
        List<ArchivalFile> derivatives = ctx.files().derivativesOf(fileId).stream()
                .map(id -> ctx.files().find(id).orElseThrow()).filter(f -> canSee(actor, f)).toList();
        List<ArchivalFile> sharing = ctx.files().byContent(file.contentId()).stream()
                .filter(f -> !f.fileId().equals(fileId) && f.lifecycle() != FileLifecycle.DESTROYED && canSee(actor, f))
                .toList();
        boolean admin = AccessPolicy.allows(actor, Permission.MANAGE_PRESERVATION);
        List<IntegrityFinding> findings = admin ? ctx.integrity().openFindingsFor(file.contentId()) : List.of();
        List<FileOperation> ops = admin ? ctx.operations().forFile(fileId) : List.of();
        return new FileView(file, content, derivation, parent, derivatives, sharing, findings, ops,
                AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_FILES));
    }

    /** Newest Files the actor may see. Deleted Files are listed for those who can restore them. */
    public List<ArchivalFile> list(Actor actor, boolean includeDeleted, int limit) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        boolean deleted = includeDeleted && AccessPolicy.allows(actor, Permission.EDIT_FILES);
        return ctx.files().list(deleted, AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_FILES), Math.min(limit, 500));
    }

    /** Correctable attributes (A-008: never touches the stored bytes). */
    public ArchivalFile correct(Actor actor, UUID fileId, long expectedVersion, String managedFilename,
                                int displayRotation, Restriction restriction, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_FILES);
        String name = managedFilename == null ? "" : managedFilename.strip();
        if (name.isEmpty() || name.length() > 255 || name.chars().anyMatch(c -> c < 0x20 || c == 0x7F)) {
            throw new RuleViolationException("The display filename must be 1 to 255 characters without control characters.");
        }
        if (displayRotation != 0 && displayRotation != 90 && displayRotation != 180 && displayRotation != 270) {
            throw new RuleViolationException("Display rotation must be 0, 90, 180 or 270 degrees.");
        }
        if (restriction == Restriction.RESTRICTED) {
            return restrict(actor, fileId, expectedVersion, name, displayRotation, reason);
        }
        return ctx.tx().execute(status -> applyCorrection(actor, fileId, ctx.files().lock(fileId), expectedVersion, name,
                displayRotation, restriction, reason));
    }

    /** Times a restriction is tried while derivatives of the File keep being added (owner decision OD-2, D-LP-3). */
    private static final int RESTRICTION_ATTEMPTS = 3;

    /**
     * A correction that asks for RESTRICTED. Restricting a File restricts every derivative below it, so the File and
     * all of them are locked first, in UUID order (contract s.4.1; C6), and not in the order the database's cascade
     * would reach them. A derivative is recorded only under its parent's lock, so once all are held the set can no
     * longer grow. If it grew before that, nothing is kept: the transaction is rolled back and tried again.
     */
    private ArchivalFile restrict(Actor actor, UUID fileId, long expectedVersion, String name, int displayRotation,
                                  String reason) {
        for (int attempt = 0; attempt < RESTRICTION_ATTEMPTS; attempt++) {
            Optional<ArchivalFile> done = restrictions.execute("Restricting a File", status -> {
                ArchivalFile seen = ctx.files().find(fileId).filter(f -> canSee(actor, f))
                        .orElseThrow(() -> new NotFoundException(NOT_FOUND));
                // Nothing changes below a File that is restricted already.
                Set<UUID> found = seen.restricted() ? Set.of(fileId) : ctx.files().withDescendants(fileId);
                reach(FaultPoints.Point.AFTER_DERIVATIVES_FOUND, fileId);
                Optional<ArchivalFile> root = Optional.empty();
                for (UUID id : LockSequence.ordered(found)) {
                    Optional<ArchivalFile> locked = ctx.files().lock(id);
                    if (locked.isEmpty()) {
                        throw new IllegalStateException("File " + id + " is recorded as a derivative but does not exist");
                    }
                    if (id.equals(fileId)) {
                        root = locked;
                    }
                }
                boolean complete = seen.restricted() ? root.orElseThrow().restricted()
                        : ctx.files().withDescendants(fileId).equals(found);
                if (!complete) {
                    status.setRollbackOnly();
                    return Optional.empty();
                }
                return Optional.of(applyCorrection(actor, fileId, root, expectedVersion, name, displayRotation,
                        Restriction.RESTRICTED, reason));
            });
            if (done.isPresent()) {
                return done.get();
            }
        }
        // The usual answers still come first, so this one is given only about a File the actor may see.
        ArchivalFile now = requireCorrectable(actor, ctx.files().find(fileId), expectedVersion);
        throw ConflictException.withMessage("Derivative Files of " + now.friendlyId()
                + " were being added while it was being restricted; nothing was changed. Try again.");
    }

    private void reach(FaultPoints.Point point, UUID id) {
        try {
            ctx.faults().reach(point, id);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static ArchivalFile requireCorrectable(Actor actor, Optional<ArchivalFile> file, long expectedVersion) {
        ArchivalFile current = file.filter(f -> canSee(actor, f)).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        if (current.lifecycle() == FileLifecycle.DESTROYED) {
            throw new RuleViolationException("A destroyed File cannot be changed.");
        }
        if (current.version() != expectedVersion) {
            throw new ConflictException("The file");
        }
        return current;
    }

    /** Applies a correction in the caller's transaction to the File as {@code locked} there. */
    private ArchivalFile applyCorrection(Actor actor, UUID fileId, Optional<ArchivalFile> locked, long expectedVersion,
                                         String name, int displayRotation, Restriction restriction, String reason) {
        ArchivalFile current = requireCorrectable(actor, locked, expectedVersion);
        Restriction target = restriction == null ? current.restriction() : restriction;
        if (current.restricted() && target == Restriction.NORMAL) {
            AccessPolicy.require(actor, Permission.VIEW_RESTRICTED_FILES);
            Optional<Derivation> d = ctx.files().derivation(fileId);
            if (d.isPresent() && ctx.files().selfOrAncestorRestricted(d.get().parentFileId())) {
                throw new RuleViolationException("A File this one was derived from (directly or through other "
                        + "derivatives) is restricted, so this derivative must stay restricted.");
            }
        }
        List<FieldChange> changes = List.of(
                FieldChange.of("managed_filename", FieldClass.CORRECTABLE, current.managedFilename(), name),
                FieldChange.of("display_rotation", FieldClass.CORRECTABLE, current.displayRotation(), displayRotation),
                FieldChange.of("restriction", FieldClass.CORRECTABLE, current.restriction(), target));
        if (changes.stream().noneMatch(FieldChange::changed)) {
            return current;
        }
        boolean restricting = target == Restriction.RESTRICTED && !current.restricted();
        List<UUID> inheriting = restricting ? ctx.files().unrestrictedDescendants(fileId) : List.of();
        if (!ctx.files().updateAttributes(fileId, expectedVersion, name, displayRotation, target)) {
            throw new ConflictException("The file");
        }
        ctx.recorder().record(actor, ArchivalFileRepository.OBJECT_TYPE, fileId, ChangeKinds.CORRECTED, changes, reason);
        if (restricting) {
            recordInheritedRestriction(actor, fileId, inheriting);
        }
        return ctx.files().find(fileId).orElseThrow();
    }

    /**
     * Restriction inheritance (P2-H, GAS-P2-004). The database restricts every derivative below a newly
     * restricted File, at any depth, in the same statement (V0014 triggers), and also restricts a
     * derivative recorded concurrently. This records that inherited change, with its cause, on each
     * derivative that was NORMAL before, and fails visibly if any derivative were left unrestricted.
     */
    private void recordInheritedRestriction(Actor actor, UUID fileId, List<UUID> inheriting) {
        for (UUID d : inheriting) {
            ctx.recorder().record(actor, ArchivalFileRepository.OBJECT_TYPE, d, ChangeKinds.CORRECTED, List.of(
                    FieldChange.of("restriction", FieldClass.CORRECTABLE, Restriction.NORMAL, Restriction.RESTRICTED)),
                    "Inherited: a File it was derived from was restricted.");
        }
        if (!ctx.files().unrestrictedDescendants(fileId).isEmpty()) {
            throw new IllegalStateException("Restriction inheritance left a derivative of File " + fileId + " unrestricted");
        }
    }


    /** Recoverable deletion (BUILD-SPEC s.37): a database state only; the bytes stay in place. */
    public ArchivalFile delete(Actor actor, UUID fileId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_FILES);
        return lifecycle(actor, fileId, expectedVersion, FileLifecycle.ACTIVE, FileLifecycle.DELETED, ChangeKinds.DELETED, reason);
    }

    public ArchivalFile restore(Actor actor, UUID fileId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_FILES);
        return lifecycle(actor, fileId, expectedVersion, FileLifecycle.DELETED, FileLifecycle.ACTIVE, ChangeKinds.RESTORED, reason);
    }

    private ArchivalFile lifecycle(Actor actor, UUID fileId, long expectedVersion, FileLifecycle from, FileLifecycle to,
                                   String kind, String reason) {
        return ctx.tx().execute(status -> {
            ArchivalFile current = ctx.files().lock(fileId).filter(f -> canSee(actor, f))
                    .orElseThrow(() -> new NotFoundException(NOT_FOUND));
            if (current.version() != expectedVersion) {
                throw new ConflictException("The file");
            }
            if (current.lifecycle() != from) {
                throw new RuleViolationException("The File is " + current.lifecycle().name().toLowerCase() + ".");
            }
            Instant now = ctx.clock().instant();
            boolean deleting = to == FileLifecycle.DELETED;
            if (!ctx.files().updateLifecycle(fileId, expectedVersion, from, to, deleting ? now : null,
                    deleting ? actor.userId() : null, null, null, null, null)) {
                throw new ConflictException("The file");
            }
            ctx.recorder().record(actor, ArchivalFileRepository.OBJECT_TYPE, fileId, kind, List.of(
                    FieldChange.of("lifecycle", FieldClass.CORRECTABLE, from, to)), reason);
            return ctx.files().find(fileId).orElseThrow();
        });
    }

    /**
     * Permanent destruction (Administrator-controlled; BUILD-SPEC s.37, F-007). The File must already be
     * in recoverable deletion. In one transaction: the File becomes its own tombstone (identifiers stay
     * retired) and, only if no other File still uses the content, the content is marked DESTROY_PENDING
     * and a DESTROY operation is created; the worker then removes the bytes. Shared content is never
     * removed while referenced (transactional reference check under a row lock).
     */
    public FileOperation destroy(Actor actor, UUID fileId, long expectedVersion, String reason, UUID replacementFileId) {
        AccessPolicy.require(actor, Permission.DESTROY_FILES);
        if (reason == null || reason.isBlank()) {
            throw new RuleViolationException("Give a short reason for permanent destruction; it is kept with the tombstone.");
        }
        String why = reason.strip().length() > 2000 ? reason.strip().substring(0, 2000) : reason.strip();
        UUID operationId = GlobalIds.newId();
        // GAS-P2-IV03: destruction intent is ordered against every repair of the content. Inside the intent
        // transaction - on its own connection, so any number of repairs costs one pooled connection - it first
        // takes each unfinished repair's lock for the transaction (a worker holds the same lock for as long as it
        // works on the operation), waiting only briefly; a repair that is writing makes the request fail visibly.
        // With durable ownership those repairs take part instead, from before the transaction (contract s.5.4.2).
        List<UUID> cancelled = new java.util.ArrayList<>();
        java.util.Set<UUID> takingPart = ctx.effects().owned() ? writingRepairs(actor, fileId) : java.util.Set.of();
        FileOperation op;
        try (OperationEffects.Work work = ctx.effects().beginCreating("the destruction of File " + fileId, operationId, takingPart,
                creation -> destroyHolding(creation, takingPart, actor, fileId, expectedVersion, why, replacementFileId,
                        operationId, cancelled))) {
            op = ctx.operations().find(operationId).orElseThrow();
            // Staged bytes of the repairs stopped by the intent are no longer needed - except where a repair still owns
            // a copy: its staged upload is the evidence that identifies that copy (OperationCopies), kept until removal.
            for (UUID repair : cancelled) {
                if (ctx.operations().find(repair).map(FileOperation::targetCreated).orElse(false)) {
                    continue;
                }
                StagedUploads.removeAfterEnd(ctx, work, repair);
            }
        } catch (OperationEffects.RefusedException e) {
            throw new RuleViolationException("A repair of this File's bytes may be being written right now (" + e.getMessage()
                    + "). Try again when it has finished, or cancel it from Operations first.");
        }
        // Only now can a worker take the operation. If this is not reached, recovery finds it.
        if (op.state() == OperationState.CLEANUP_PENDING) {
            ctx.enqueue(PreservationContext.JOB_DESTROY, operationId);
        }
        return op;
    }

    /** The unfinished repairs of the File's content, except those still being received, which cannot write a copy. */
    private java.util.Set<UUID> writingRepairs(Actor actor, UUID fileId) {
        java.util.Set<UUID> ids = new java.util.HashSet<>();
        for (FileOperation w : ctx.operations().writersOfContent(visibleContent(actor, fileId))) {
            if (w.kind() == OperationKind.REPAIR && !w.state().isFinal() && w.state() != OperationState.RECEIVING) {
                ids.add(w.operationId());
            }
        }
        return ids;
    }

    private UUID visibleContent(Actor actor, UUID fileId) {
        return ctx.files().find(fileId).filter(f -> canSee(actor, f)).map(ArchivalFile::contentId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }

    private static final java.util.Set<OperationState> STOPPED_BY_DESTRUCTION = java.util.EnumSet.of(OperationState.STAGED,
            OperationState.PROMOTING, OperationState.PROMOTED, OperationState.WAITING_FOR_VOLUME, OperationState.BLOCKED);

    private static final java.time.Duration REPAIR_LOCK_WAIT = java.time.Duration.ofSeconds(2);

    /**
     * Within the current transaction, takes the lock of every unfinished repair of the content, waiting at
     * most {@link #REPAIR_LOCK_WAIT} in total. Runs before any row is locked, so the order is always
     * operation lock, then rows - the order the worker uses.
     */
    private java.util.Set<UUID> lockRepairsForTransaction(UUID contentId) {
        java.util.Set<UUID> holding = new java.util.HashSet<>();
        long deadline = System.nanoTime() + REPAIR_LOCK_WAIT.toNanos();
        for (FileOperation w : ctx.operations().writersOfContent(contentId)) {
            if (w.kind() != OperationKind.REPAIR || w.state().isFinal()) {
                continue;
            }
            while (!ctx.operations().tryLockForTransaction(w.operationId())) {
                if (System.nanoTime() > deadline) {
                    throw new RuleViolationException("A repair of this File's bytes is being written right now (operation "
                            + w.operationId() + "). Try again when it has finished, or cancel it from Operations first.");
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuleViolationException("Destruction was interrupted; nothing was changed.");
                }
            }
            holding.add(w.operationId());
        }
        return holding;
    }

    /** The transaction of the intent. The repairs that take part are locked before anything else. */
    private void destroyHolding(OperationEffects.Creation creation, java.util.Set<UUID> takingPart, Actor actor, UUID fileId,
                                long expectedVersion, String why, UUID replacementFileId, UUID operationId, List<UUID> cancelled) {
        UUID contentId = visibleContent(actor, fileId);
        java.util.Set<UUID> holding = ctx.effects().owned() ? takingPart : lockRepairsForTransaction(contentId);
        // Both Files in UUID order, before the content (contract s.4.1; C6): recording the replacement refers to it.
        Optional<ArchivalFile> locked = Optional.empty();
        for (UUID id : LockSequence.ordered(replacementFileId == null ? Set.of(fileId)
                : List.of(fileId, replacementFileId))) {
            if (id.equals(fileId)) {
                locked = ctx.files().lock(id);
            } else {
                ctx.files().lockReferenced(id);
            }
        }
        ArchivalFile file = locked.filter(f -> canSee(actor, f))
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
        if (file.version() != expectedVersion) {
            throw new ConflictException("The file");
        }
        if (file.lifecycle() != FileLifecycle.DELETED) {
            throw new RuleViolationException("Only a File in recoverable deletion can be permanently destroyed.");
        }
        if (replacementFileId != null && (replacementFileId.equals(fileId)
                || ctx.files().find(replacementFileId).filter(f -> f.lifecycle() != FileLifecycle.DESTROYED).isEmpty())) {
            throw new RuleViolationException("The preferred replacement must be another File that still exists.");
        }
        FileContent content = ctx.contents().lock(file.contentId()).orElseThrow();
        // With the content row locked no repair can create a copy (it needs the row in share mode); any
        // unfinished repair that is not held here started after the locks were taken and may be writing.
        for (FileOperation w : ctx.operations().writersOfContent(content.contentId())) {
            if (w.kind() == OperationKind.REPAIR && !w.state().isFinal() && w.state() != OperationState.RECEIVING
                    && !holding.contains(w.operationId())) {
                throw new RuleViolationException("A repair of this File's bytes started just now (operation "
                        + w.operationId() + "). Try again when it has finished, or cancel it from Operations first.");
            }
        }
        Instant now = ctx.clock().instant();
        if (!ctx.files().updateLifecycle(fileId, expectedVersion, FileLifecycle.DELETED, FileLifecycle.DESTROYED,
                file.deletedAt(), null, now, actor.userId(), why, replacementFileId)) {
            throw new ConflictException("The file");
        }
        ctx.recorder().record(actor, ArchivalFileRepository.OBJECT_TYPE, fileId, ChangeKinds.DESTROYED, List.of(
                FieldChange.of("lifecycle", FieldClass.CORRECTABLE, FileLifecycle.DELETED, FileLifecycle.DESTROYED),
                FieldChange.set("replacement_file_id", FieldClass.CORRECTABLE, replacementFileId)), why);
        boolean stillReferenced = ctx.contents().liveFileCount(content.contentId()) > 0;
        boolean removable = !stillReferenced && content.state() != ContentState.DESTROYED
                && content.state() != ContentState.DESTROY_PENDING;
        if (removable) {
            ctx.contents().setState(content.contentId(), content.state(), ContentState.DESTROY_PENDING);
            // Unfinished repairs end with the intent, while their locks are held: none can write afterwards.
            for (FileOperation w : ctx.operations().writersOfContent(content.contentId())) {
                if (w.kind() == OperationKind.REPAIR && holding.contains(w.operationId()) && STOPPED_BY_DESTRUCTION.contains(w.state())) {
                    String message = DestructionProcessor.stoppedRepairMessage(operationId, w);
                    if (ctx.operations().transition(w.operationId(), w.state(), OperationState.CANCELLED, message,
                            java.util.Map.of("message", message))) {
                        cancelled.add(w.operationId());
                    }
                }
            }
        }
        creation.insert(new FileOperationRepository.NewOperation(operationId, OperationKind.DESTROY,
                removable ? OperationState.CLEANUP_PENDING : OperationState.COMPLETED, actor, content.volumeId(),
                null, null, null, fileId, content.contentId(), null, null, null, null, null, null, null),
                removable ? "File retired (tombstone committed); removal of its bytes pending"
                        : "File retired (tombstone committed); its bytes are still used by another File and were kept");
    }

    /** An open download of a File's preservation original. The caller closes the stream. */
    public record Download(ArchivalFile file, long size, InputStream stream) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            stream.close();
        }
    }

    /**
     * Opens the original for download. Requires the File to be visible, ACTIVE (or DELETED for those
     * who may restore it) and its content ACTIVE; the stored size is checked against the authoritative
     * size, and a mismatch is recorded as an integrity finding instead of serving altered bytes.
     */
    public Download download(Actor actor, UUID fileId) {
        ArchivalFile file = get(actor, fileId);
        if (file.lifecycle() == FileLifecycle.DESTROYED
                || (file.lifecycle() == FileLifecycle.DELETED && !AccessPolicy.allows(actor, Permission.EDIT_FILES))) {
            throw new NotFoundException(NOT_FOUND);
        }
        FileContent content = ctx.contents().find(file.contentId()).orElseThrow();
        if (content.state() != ContentState.ACTIVE) {
            throw new RuleViolationException("This File's stored content is " + content.state().name().toLowerCase()
                    + " and is not being served. An Administrator can see the integrity findings and repair it.");
        }
        ManagedVolume volume;
        try {
            volume = ctx.openVolume(content.volumeId());
        } catch (ManagedVolume.VolumeUnavailableException e) {
            throw new RuleViolationException("This File is temporarily unavailable: " + e.getMessage());
        }
        try {
            // V0019 audit: recorded missing only on verified absence; an inaccessible original fails the download
            // (below) without changing anything.
            Presence.Probe probe = Presence.probe(ctx, volume, content.currentPath().value());
            if (!probe.present() && !probe.verifiedAbsent()) {
                throw new RuleViolationException("This File's stored original cannot be read right now. Nothing was "
                        + "changed; try again later or ask an Administrator to check the volume.");
            }
            if (probe.verifiedAbsent()) {
                // GAS-P2-007: a missing directory above the original is missing content too (repairable).
                // V0016: the finding and the content state (which vacates the location) are one transaction.
                ContentChanges.apply(ctx, "the absence of content " + content.contentId() + " found by a download", content,
                        new ContentChanges.Observed(volume, probe), scope -> {
                    ctx.integrity().insertFindingIfNew(null, new org.genealogyarchive.data.IntegrityRepository.NewFinding(
                            FindingKind.MISSING, content.volumeId(), content.contentId(), content.currentGeneration(),
                            content.currentPath().value(), null, null, null, "Stored original not found when a download was requested."));
                    ctx.contents().setState(content.contentId(), ContentState.ACTIVE, ContentState.MISSING);
                    return true;
                });
                throw new RuleViolationException("This File's stored original is missing. The problem has been recorded.");
            }
            Path path = volume.locate(content.currentPath()).orElseThrow(() -> new RuleViolationException(
                    "This File's stored original cannot be read right now. Nothing was changed; try again later."));
            FileChannel channel = SafeFiles.openForRead(path);
            long size = channel.size();
            if (size != content.byteSize()) {
                channel.close();
                ctx.integrity().insertFindingIfNew(null, new org.genealogyarchive.data.IntegrityRepository.NewFinding(
                        FindingKind.SIZE_MISMATCH, content.volumeId(), content.contentId(), content.currentGeneration(),
                        content.currentPath().value(), null, size, null,
                        "Stored size " + size + " differs from the authoritative " + content.byteSize() + " bytes."));
                throw new RuleViolationException("This File's stored original does not match its recorded size and is not being served. "
                        + "The problem has been recorded.");
            }
            return new Download(file, size, Channels.newInputStream(channel));
        } catch (OperationEffects.RefusedException e) {
            throw new RuleViolationException("This File's stored original cannot be read right now, and other work on it is in "
                    + "progress. Nothing was changed; try again later.");
        } catch (IOException e) {
            throw new RuleViolationException("This File could not be read from its volume right now ("
                    + e.getClass().getSimpleName() + ").");
        }
    }

    /** The cached thumbnail of a visible File, if one has been generated. */
    public Optional<Path> thumbnail(Actor actor, UUID fileId) {
        ArchivalFile file = get(actor, fileId);
        if (file.lifecycle() == FileLifecycle.DESTROYED) {
            return Optional.empty();
        }
        return ctx.settings().cacheDirectory().map(dir -> ThumbnailService.location(dir, fileId))
                .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS));
    }

    public List<org.genealogyarchive.history.ChangeRecord> history(Actor actor, UUID fileId,
                                                                   org.genealogyarchive.history.HistoryService history) {
        get(actor, fileId);
        return history.forObject(actor, ArchivalFileRepository.OBJECT_TYPE, fileId);
    }
}
