package org.genealogyarchive.preservation;

import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.data.UnresolvedObjectRepository;
import org.genealogyarchive.files.ManagedVolume;
import org.genealogyarchive.files.PortableRelativePath;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;
import org.genealogyarchive.preservation.OperationEffects.Work;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.UUID;

/**
 * Accountable quarantine moves (GAS-P2-008). Every move is recorded in the quarantine ledger as
 * INTENDED and committed before anything is moved, then confirmed. {@link #settle} finishes an entry
 * from what is actually on disk and is idempotent, so a crash at any point - before the move, after
 * the move but before the confirmation - is reconciled on the next attempt or by recovery:
 * <ul>
 *   <li>source present, destination absent: move it, then confirm;</li>
 *   <li>destination present, source absent: the move happened; confirm;</li>
 *   <li>both absent: record SOURCE_ABSENT (nothing to account for);</li>
 *   <li>both present: something unexplained is in the way; fail visibly, touch nothing.</li>
 * </ul>
 * Only an object identified by trusted evidence is ever moved (V0019): the operation's own verified copy or
 * an object an Administrator attested. An intent whose evidence was only an observation is never finished
 * for an object still at its source.
 * Confirming a move also retires the vacated location in the same transaction (GAS-P2-FV01, IV01): every
 * operation's ownership of it ends and a superseded generation stored there becomes QUARANTINED (or
 * MISSING). The copy is then accounted by the ledger alone; the vacated path is only historical, and a
 * copy an operation later creates there is owned again from its exclusive create.
 *
 * <p>A move is made and settled only through the {@link OperationEffects.Work} of the operation its entry names; work on
 * another operation gives no authority over it. Settling needs the flush of both parent directories, also if an earlier
 * attempt already moved the object: finding it at its destination does not show that the move is durable (GAS-P4-044). With
 * durable ownership (Gate C increment C11) both transactions first lock the content and establish again what they rely on,
 * and a settlement never ends the claim of another unfinished operation (GAS-P4-004): the entry then stays INTENDED.
 *
 * <p>Every attempt to settle establishes for itself where the object is, that it is the recorded one and that this is durable
 * (finding 86-01). If that no longer holds, nothing is settled, and the next pass begins from what is on disk. The object is
 * never moved again because a settlement rolled back.
 */
final class QuarantineMoves {

    private static final Logger log = LoggerFactory.getLogger(QuarantineMoves.class);

    private final PreservationContext ctx;

    QuarantineMoves(PreservationContext ctx) {
        this.ctx = ctx;
    }

    /** Evidence, established before this move, of the object it is meant to move (V0018, V0019). */
    record Evidence(long size, String sha256, QuarantineRepository.Basis basis) {
        Evidence {
            if (!basis.trusted()) {
                throw new IllegalArgumentException("a move needs evidence that identifies the archive's object");
            }
        }

        /** The operation's own copy, identified by {@link OperationCopies} or measured while it was written. */
        static Evidence operationCopy(ContentIo.Measurement m) {
            return new Evidence(m.size(), m.sha256(), QuarantineRepository.Basis.OPERATION_COPY_VERIFIED);
        }
    }

    /**
     * Moves an object to quarantine (V0019). The caller supplies trusted evidence of which object it means -
     * the operation's verified own copy, or an Administrator's attestation - and the object must still match it:
     * otherwise nothing is recorded or moved and the discrepancy is reported. The intent records that evidence
     * and its basis, never a fresh hash of whatever is at the source.
     */
    QuarantineRepository.Entry move(Work work, ManagedVolume volume, UUID contentId, PortableRelativePath source,
                                    String suffix, Evidence trusted, QuarantineRepository.Reason reason) throws IOException {
        UUID operationId = work.operationId();
        PortableRelativePath q = ManagedVolume.quarantinePath(operationId, suffix);
        QuarantineRepository.Entry entry;
        Optional<QuarantineRepository.Entry> recorded = ctx.quarantine().find(volume.volumeId(), q.value());
        if (recorded.isPresent()) {
            // Already intended: its recorded evidence governs (settle verifies the object against it).
            entry = recorded.get();
        } else if (Presence.exists(ctx, volume, source.value())) {
            Path at = volume.locate(source).orElseThrow(() -> new Presence.InconclusiveException(source.value(),
                    "it vanished while being examined"));
            SafeFiles.requirePlainFile(at);
            BasicFileAttributes seen = Files.readAttributes(at, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            ContentIo.Measurement m = ContentIo.measure(at);
            if (m.size() != trusted.size() || !m.sha256().equals(trusted.sha256())) {
                throw new UnexplainedObjectException("the object at " + source.value() + " is not the object identified "
                        + "earlier (size and SHA-256 differ); it was not moved");
            }
            entry = intend(work, volume, contentId, source.value(), reason, () -> ctx.quarantine().intend(volume.volumeId(),
                    operationId, contentId, source.value(), q.value(), reason, trusted.size(),
                    seen.lastModifiedTime().to(TimeUnit.MICROSECONDS), trusted.sha256(), trusted.basis()));
        } else {
            entry = intend(work, volume, contentId, source.value(), reason, () -> ctx.quarantine().intend(volume.volumeId(),
                    operationId, contentId, source.value(), q.value(), reason, null, null, null, trusted.basis()));
        }
        ctx.faults().reach(FaultPoints.Point.AFTER_QUARANTINE_INTENT, operationId);
        return settle(work, volume, entry);
    }

    /** Commits the intent before anything is moved. */
    private QuarantineRepository.Entry intend(Work work, ManagedVolume volume, UUID contentId, String source,
                                              QuarantineRepository.Reason reason, Supplier<QuarantineRepository.Entry> intent)
            throws IOException {
        QuarantineRepository.Entry[] entry = new QuarantineRepository.Entry[1];
        try {
            work.apply("the intent of a quarantine move by operation " + work.operationId(), () -> {
                if (ctx.effects().owned()) {
                    requireIntentAllowed(work.operationId(), volume.volumeId(), contentId, source, reason);
                }
                entry[0] = intent.get();
                return true;
            });
        } catch (RefusedException e) {
            throw unsettled(false, "", e);
        }
        return entry[0];
    }

    /** What the move rests on, established again in the transaction that records its intent. */
    private void requireIntentAllowed(UUID operationId, UUID volumeId, UUID contentId, String source,
                                      QuarantineRepository.Reason reason) {
        if (contentId != null) {
            ContentState state = ctx.contents().lock(contentId).map(FileContent::state).orElse(null);
            if (state == ContentState.DESTROY_PENDING || state == ContentState.DESTROYED) {
                throw new RefusedException("Content " + contentId + " is being destroyed; its copies are left to the destruction");
            }
        }
        LocationClaims.requireNoOtherClaim(ctx, volumeId, source, operationId);
        boolean authorized;
        if (reason == QuarantineRepository.Reason.ATTESTED_OBJECT) {
            authorized = ctx.unresolved().openAt(volumeId, source).filter(u -> u.operationId().equals(operationId)
                    && u.attested() && u.decisionConfirmed()).isPresent();
        } else {
            FileOperation op = ctx.operations().find(operationId).orElseThrow();
            authorized = op.targetCreated() && volumeId.equals(op.volumeId()) && source.equals(op.targetPath());
        }
        if (!authorized) {
            throw new RefusedException("Nothing authorizes operation " + operationId + " to move the object at " + source
                    + " any more");
        }
    }

    /**
     * The move could not be recorded or settled now; its entry, if there is one, stays INTENDED. The message says what is known
     * about the object: that this attempt moved nothing, that it was moved, or that neither is established.
     */
    static final class UnsettledMoveException extends IOException {
        private UnsettledMoveException(String known, Exception cause) {
            super(known + ": " + (cause instanceof RefusedException ? cause.getMessage() : named(cause)), cause);
        }
    }

    private static UnsettledMoveException unsettled(boolean moved, String fromTo, Exception cause) {
        return new UnsettledMoveException(moved ? "the object was moved" + fromTo + ", but the move is not settled"
                : "this attempt moved nothing, and the move is not settled", cause);
    }

    private static String fromTo(QuarantineRepository.Entry entry) {
        return " from " + entry.sourcePath() + " to " + entry.quarantinePath();
    }

    /** A failure for a note. Unless the failure itself says what became of the object, that is not established. */
    static String describe(Exception e) {
        boolean says = e instanceof UnsettledMoveException || e instanceof UnexplainedObjectException
                || e instanceof FileAlreadyExistsException;
        return named(e) + (says ? "" : "; this does not establish whether the object was moved");
    }

    private static String named(Exception e) {
        return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
    }

    /** Thrown when the object at a move's source or destination is not the one the move was recorded for. */
    static final class UnexplainedObjectException extends IOException {
        UnexplainedObjectException(String message) {
            super(message);
        }
    }

    /**
     * Whether the object at {@code path} is the one recorded when the move was intended: same size and same
     * SHA-256 (V0017). An intent without that evidence - recorded before V0017, or when nothing was at the
     * source - can never vouch for an object: it is unverified, and the move is not finished silently.
     */
    private static boolean isRecordedObject(QuarantineRepository.Entry entry, Path path) throws IOException {
        if (!entry.hasEvidence()) {
            return false;
        }
        SafeFiles.requirePlainFile(path);
        ContentIo.Measurement m = ContentIo.measure(path);
        return m.size() == entry.sourceSize() && m.sha256().equals(entry.sourceSha256());
    }

    private static String unverifiedReason(QuarantineRepository.Entry entry) {
        if (entry.recordedAbsent()) {
            return "nothing was at " + entry.sourcePath() + " when this move was recorded";
        }
        if (!entry.hasEvidence()) {
            return "this move was recorded without content evidence (before V0017); an Administrator must verify it";
        }
        return entry.basis().trusted() ? "it does not have the recorded size and SHA-256"
                : "this move recorded only an observation of whatever was there (before V0019), which does not identify "
                + "the archive's object; an Administrator must verify it";
    }

    /**
     * Why an attested move may not move the object now at its source, or null if it may (V0020 integration). The
     * record at the source must be open and attested, the attestation bound to this move (CONFIRMED, RECORDED evidence
     * equal to the move's), and the object there exactly the attested one: size, SHA-256, both times and file key. A
     * released, LEGACY or unconfirmed decision, or a same-byte replacement, authorises nothing.
     */
    private String attestedSourceUnbound(ManagedVolume volume, QuarantineRepository.Entry entry) throws IOException {
        Optional<UnresolvedObjectRepository.Entry> open = ctx.unresolved().openAt(entry.volumeId(), entry.sourcePath())
                .filter(UnresolvedObjectRepository.Entry::attested);
        if (open.isEmpty()) {
            return "the Administrator's attestation that authorised it is no longer current (it was released or resolved)";
        }
        UnresolvedObjectRepository.Entry u = open.get();
        if (!ObjectIdentity.bindsMove(u, entry)) {
            return u.identityEvidence() == UnresolvedObjectRepository.IdentityEvidence.LEGACY
                    ? "the attestation was made before identity evidence was kept, so it is not bound to an object"
                    : "the attestation is not bound to the object this move was recorded for";
        }
        ObjectIdentity.Observation now = ObjectIdentity.observe(ctx, volume, entry.sourcePath());
        if (now.absent()) {
            throw new Presence.InconclusiveException(entry.sourcePath(), "it vanished while being examined");
        }
        String changed = ObjectIdentity.difference(u.recordedIdentity().orElseThrow(), now.identity());
        return changed == null ? null : "the object there is not the one the Administrator attested (" + changed + ")";
    }

    /** Whether the object at a move's destination is the one it moved: attested moves by the full move evidence. */
    private boolean arrived(ManagedVolume volume, QuarantineRepository.Entry entry, Path destination) throws IOException {
        if (entry.reason() != QuarantineRepository.Reason.ATTESTED_OBJECT) {
            return isRecordedObject(entry, destination);
        }
        ObjectIdentity.Observation there = ObjectIdentity.observe(ctx, volume, entry.quarantinePath());
        return !there.absent() && ObjectIdentity.matchesMove(there.identity(), entry);
    }

    /**
     * With durable ownership: what contradicts settling the entry. Looked at before anything is moved, and again in the
     * settlement, under its locks.
     *
     * @param object whether an object is moved, not only its absence recorded
     */
    private void requireSettleable(QuarantineRepository.Entry entry, boolean object) {
        LocationClaims.requireNoOtherClaim(ctx, entry.volumeId(), entry.sourcePath(), entry.operationId());
        if (entry.contentId() != null && ctx.contents().generations(entry.contentId()).stream().anyMatch(g ->
                g.state() == GenerationState.CURRENT && !g.vacated() && g.volumeId().equals(entry.volumeId())
                        && g.storagePath().equals(entry.sourcePath()))) {
            throw new RefusedException("The stored original of content " + entry.contentId() + " is at " + entry.sourcePath());
        }
        if (!object) {
            return;
        }
        Optional<UnresolvedObjectRepository.Entry> open = ctx.unresolved().openAt(entry.volumeId(), entry.sourcePath());
        boolean consistent = entry.reason() == QuarantineRepository.Reason.ATTESTED_OBJECT
                ? open.filter(u -> ObjectIdentity.bindsMove(u, entry)).isPresent()
                : open.isEmpty() || open.get().recordedIdentity().filter(i -> i.size() == entry.sourceSize()
                && i.sha256().equals(entry.sourceSha256())).isPresent();
        if (!consistent) {
            throw new RefusedException("The unresolved record at " + entry.sourcePath() + " is not about the object that this "
                    + "move was recorded for, or no longer authorizes it");
        }
    }

    /**
     * Finishes an INTENDED entry from the state on disk; other states are returned unchanged.
     *
     * @param work on the operation that the entry names
     * @throws UnsettledMoveException if other work is in the way, or what the settlement rests on is not (or no longer)
     *                                established; the entry stays INTENDED
     */
    QuarantineRepository.Entry settle(Work work, ManagedVolume volume, QuarantineRepository.Entry entry) throws IOException {
        if (entry.state() != QuarantineRepository.State.INTENDED) {
            return entry;
        }
        if (!work.operationId().equals(entry.operationId())) {
            throw new IllegalStateException("Refused: work on operation " + work.operationId() + " cannot settle a move of operation "
                    + entry.operationId());
        }
        PortableRelativePath sourceRel = PortableRelativePath.of(entry.sourcePath());
        // V0019 audit: neither end is "absent" unless verified; an inaccessible end leaves the move unsettled.
        boolean sourcePresent = Presence.exists(ctx, volume, entry.sourcePath());
        Optional<Path> source = sourcePresent ? volume.locate(sourceRel) : Optional.empty();
        if (sourcePresent && source.isEmpty()) {
            throw new Presence.InconclusiveException(entry.sourcePath(), "it vanished while being examined");
        }
        Path destination = OperationProcessor.prepareDirectories(work, volume, PortableRelativePath.of(entry.quarantinePath()));
        boolean destinationPresent = Presence.exists(ctx, volume, destination);
        if (sourcePresent && destinationPresent) {
            throw new FileAlreadyExistsException(entry.quarantinePath(), entry.sourcePath(),
                    "both the object and its quarantine destination exist; this attempt moved nothing");
        }
        // V0019: only a move whose evidence identified the archive's object when it was recorded may move anything.
        if (sourcePresent && (!entry.hasTrustedEvidence() || !isRecordedObject(entry, source.get()))) {
            throw new UnexplainedObjectException("the object now at " + entry.sourcePath() + " is not shown to be the one this "
                    + "move to " + entry.quarantinePath() + " was recorded for (" + unverifiedReason(entry)
                    + "); it was not moved or adopted");
        }
        // An attested move moves bytes only while the Administrator's authorization is current and bound to the object
        // there (V0019 audit, finding 1; V0020 integration): checked here, so every path that settles - the worker, a
        // retry, recovery, repair retirement, destruction, the operations page - applies it. Nothing is moved otherwise;
        // the intent stays as it is and the record stays open.
        if (sourcePresent && entry.reason() == QuarantineRepository.Reason.ATTESTED_OBJECT) {
            String unbound = attestedSourceUnbound(volume, entry);
            if (unbound != null) {
                throw new UnexplainedObjectException("the object at " + entry.sourcePath() + " was not moved to "
                        + entry.quarantinePath() + ": " + unbound + "; it was left untouched");
            }
        }
        if (!sourcePresent && destinationPresent && !arrived(volume, entry, destination)) {
            throw new UnexplainedObjectException("the object at " + entry.quarantinePath() + " is not shown to be the one moved "
                    + "from " + entry.sourcePath() + " (" + unverifiedReason(entry) + "); nothing was confirmed");
        }
        if (ctx.effects().owned()) {
            try {
                requireSettleable(entry, sourcePresent || destinationPresent);
            } catch (RefusedException e) {
                throw unsettled(destinationPresent, fromTo(entry), e);
            }
        }
        boolean object = sourcePresent || destinationPresent;
        String detail;
        if (sourcePresent) {
            SafeFiles.requirePlainFile(source.get());
            ctx.faults().reach(FaultPoints.Point.BEFORE_QUARANTINE_RENAME, entry.operationId());
            relocate(work, volume, entry, source.get(), destination);
            detail = "moved from " + entry.sourcePath();
        } else if (destinationPresent) {
            detail = "an earlier attempt had already moved it from " + entry.sourcePath() + "; confirmed";
        } else {
            detail = "nothing was found at " + entry.sourcePath() + " or in quarantine";
        }
        // GAS-P2-FV01: the object's new location (or its absence) and the end of the operation's ownership of
        // the place it left are recorded together. The operation owns whatever it creates there later.
        QuarantineRepository.State settled = object ? QuarantineRepository.State.QUARANTINED
                : QuarantineRepository.State.SOURCE_ABSENT;
        // GAS-P2-IV01: in the same transaction, the source location becomes historical for every record that
        // claimed it - every operation's ownership and a superseded generation's storage location.
        String what = "the settlement of a quarantine move of operation " + entry.operationId();
        try {
            if (sourcePresent) {
                ctx.faults().reach(FaultPoints.Point.AFTER_QUARANTINE_MOVE, entry.operationId());
            }
            BoundedAttempts.run(what, () -> {
                Presence.Probe arrived = establish(work, volume, entry, destination, object);
                return work.applyWith(what, LocationClaims.concerned(ctx, entry.volumeId(), entry.sourcePath()), () -> {
                    record(work, volume, entry, settled, detail, arrived);
                    return true;
                });
            });
        } catch (RefusedException | IOException e) {
            throw unsettled(object, fromTo(entry), e);
        }
        return ctx.quarantine().find(entry.volumeId(), entry.quarantinePath()).orElseThrow();
    }

    /**
     * What one attempt to settle rests on: the source verifiably absent; at the destination the recorded object, or verified
     * absence there too; and both directories flushed since that was seen. It is only looked at: nothing is moved here.
     *
     * @return what is at the destination
     */
    private Presence.Probe establish(Work work, ManagedVolume volume, QuarantineRepository.Entry entry, Path destination,
                                     boolean object) throws IOException {
        Presence.Probe there = Presence.probe(ctx, volume, destination);
        String contradiction = contradiction(volume, entry, there, object);
        if (contradiction == null && object && !arrived(volume, entry, destination)) {
            contradiction = "the object now at " + entry.quarantinePath() + " is not shown to be the one that was moved there";
        }
        if (contradiction != null) {
            throw new RefusedException(contradiction);
        }
        flushBothEnds(work, volume, entry, destination);
        return there;
    }

    /** Why the two ends of the move do not (or no longer) show its outcome, or null if they do. */
    private String contradiction(ManagedVolume volume, QuarantineRepository.Entry entry, Presence.Probe there, boolean object) {
        Presence.Probe source = Presence.probe(ctx, volume, entry.sourcePath());
        if (!source.verifiedAbsent()) {
            return source.present() ? "an object is at " + entry.sourcePath() + " now"
                    : "whether anything is at " + entry.sourcePath() + " could not be determined (" + source.problem() + ")";
        }
        if (object ? there.present() : there.verifiedAbsent()) {
            return null;
        }
        return there.present() ? "an object is at " + entry.quarantinePath() + " now"
                : there.verifiedAbsent() ? "nothing is at " + entry.quarantinePath() + " any more"
                : "whether anything is at " + entry.quarantinePath() + " could not be determined (" + there.problem() + ")";
    }

    /** The settlement, in one transaction. */
    private void record(Work work, ManagedVolume volume, QuarantineRepository.Entry entry, QuarantineRepository.State settled,
                        String detail, Presence.Probe arrived) {
        if (ctx.effects().owned()) {
            if (entry.contentId() != null) {
                ctx.contents().lock(entry.contentId());
            }
            LocationClaims.requireOurs(ctx, work, entry.volumeId(), entry.sourcePath(), entry.operationId());
            requireSettleable(entry, settled == QuarantineRepository.State.QUARANTINED);
        }
        Presence.Probe there = Presence.probe(ctx, volume, entry.quarantinePath());
        String contradiction = contradiction(volume, entry, there, settled == QuarantineRepository.State.QUARANTINED);
        if (contradiction == null && !arrived.sameAs(there)) {
            contradiction = "the object at " + entry.quarantinePath() + " changed after it was verified";
        }
        if (contradiction != null) {
            throw new RefusedException(contradiction);
        }
        if (ctx.quarantine().setState(entry.quarantineId(), QuarantineRepository.State.INTENDED, settled, detail)) {
            ctx.operations().releaseTargetsAt(entry.volumeId(), entry.sourcePath());
            // V0019: an unresolved record at the source closes with the move: the object it described was
            // identified by trusted evidence and is now in quarantine, or nothing is there any more.
            ctx.unresolved().openAt(entry.volumeId(), entry.sourcePath()).ifPresent(u -> ctx.unresolved().resolve(
                    u.unresolvedId(), settled == QuarantineRepository.State.QUARANTINED
                            ? UnresolvedObjectRepository.Resolution.QUARANTINED : UnresolvedObjectRepository.Resolution.ABSENT,
                    settled == QuarantineRepository.State.QUARANTINED ? "moved to " + entry.quarantinePath()
                            + " (" + entry.basis() + ")" : "nothing was at " + entry.sourcePath() + " any more", null));
            if (entry.contentId() != null) {
                ctx.contents().retireGenerationAt(entry.contentId(), entry.sourcePath(),
                        settled == QuarantineRepository.State.QUARANTINED ? entry.quarantinePath() : null);
            }
        }
    }

    /**
     * Moves the object. It could have been replaced between the check and the rename (no portable API moves "this open file"):
     * what arrived is verified, and put back untouched if it is not the recorded object.
     */
    private void relocate(Work work, ManagedVolume volume, QuarantineRepository.Entry entry, Path from, Path to) throws IOException {
        boolean[] moved = new boolean[1];
        try {
            rename(work, from, to, moved);
        } catch (FileAlreadyExistsException e) {
            throw e; // nothing was done
        } catch (IOException e) {
            throw moved[0] ? unsettled(true, fromTo(entry), e)
                    : new UnsettledMoveException("whether the object was moved" + fromTo(entry) + " is not established", e);
        }
        try {
            if (arrived(volume, entry, to)) {
                return;
            }
        } catch (IOException e) {
            throw new UnsettledMoveException("an object was moved" + fromTo(entry) + ", but whether it is the recorded one is not "
                    + "established", e);
        }
        try {
            rename(work, to, from, new boolean[1]);
        } catch (IOException e) {
            throw new UnsettledMoveException("the object at " + entry.sourcePath() + " changed while it was being moved to "
                    + entry.quarantinePath() + ", and its return is not established", e);
        }
        throw new UnexplainedObjectException("the object at " + entry.sourcePath() + " changed while it was being "
                + "moved; it was returned to where it was and not adopted");
    }

    /** Moves an object and makes both ends of the move durable. {@code moved[0]} tells whether the move itself returned. */
    private static void rename(Work work, Path from, Path to, boolean[] moved) throws IOException {
        // Of both places, because a request that did not return could still act on either.
        work.storage(from, to, () -> {
            SafeFiles.withSharingRetry(() -> Files.move(from, to, LinkOption.NOFOLLOW_LINKS), e -> {
                work.unrecorded(from);
                work.unrecorded(to);
            });
            moved[0] = true;
            work.flushNames(to.getParent());
            work.flushNames(from.getParent());
            return null;
        });
    }

    /**
     * Before each attempt to settle: whoever moved the object may have failed to make that durable (GAS-P4-044), and what is
     * seen now need not be what was flushed then. If the source's directory is gone too, what is flushed is the nearest one
     * that is still there.
     */
    private static void flushBothEnds(Work work, ManagedVolume volume, QuarantineRepository.Entry entry, Path destination)
            throws IOException {
        work.flushNames(destination.getParent());
        flushAbsence(work, volume, entry.sourcePath());
    }

    /**
     * Makes durable that nothing is at {@code location} any more, whoever removed it (GAS-P4-044): seeing it empty does not show
     * that a flush which failed or was never reached has happened since. If its directory is gone too, what is flushed is the
     * nearest one that is still there.
     */
    static void flushAbsence(Work work, ManagedVolume volume, String location) throws IOException {
        work.flushNames(nearestDirectory(volume, location));
    }

    static Path nearestDirectory(ManagedVolume volume, String location) {
        Path root = volume.root();
        Path directory = PortableRelativePath.of(location).toNative(root).getParent();
        while (!directory.equals(root) && Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)) {
            directory = directory.getParent();
        }
        return directory;
    }

    /** Recovery: settles every unconfirmed move whose volume is available. @return entries settled */
    int reconcileAll() {
        int settled = 0;
        for (QuarantineRepository.Entry entry : ctx.quarantine().intended()) {
            // Work on the operation keeps recovery and a worker from settling the same move at once.
            try {
                Optional<Work> begun = ctx.effects().begin(entry.operationId());
                if (begun.isEmpty()) {
                    continue;
                }
                try (Work work = begun.get()) {
                    settle(work, ctx.openVolume(entry.volumeId()),
                            ctx.quarantine().find(entry.volumeId(), entry.quarantinePath()).orElseThrow());
                }
                settled++;
            } catch (ManagedVolume.VolumeUnavailableException e) {
                // reconciled when the volume returns
            } catch (IOException | RuntimeException e) {
                log.warn("Quarantine move {} of operation {} could not be reconciled yet: {}", entry.quarantinePath(),
                        entry.operationId(), e.getMessage());
            }
        }
        return settled;
    }
}
