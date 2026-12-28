package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationKind;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.Restriction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C12: the converted recovery paths continue the work of a former process under a reclaimed interval
 * (contract s.5.5 C-3, s.5.8). The former process is the same assembly under another identity, which stops at a named point
 * without giving anything up ({@link C12Harness#dies}).
 */
class C12RecoveryIT extends C12Harness {

    private UUID received(byte[] bytes) {
        return receive(bytes).operationId();
    }

    private UUID diesProcessing(byte[] bytes, Point point) {
        UUID id = received(bytes);
        dies(point, former -> former.processor().process(id, () -> { }));
        assertThat(token(id)).isNotNull();
        assertThat(advisoryLockIsFree(id)).as("all that the accepted recovery would look at").isTrue();
        return id;
    }

    private QuarantineRepository.Entry move(UUID id) {
        return fx.preservation().context().quarantine().forOperation(id).getFirst();
    }

    /** Every point of a promotion: the operation is finished by the new process, once, and under its own interval. */
    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"BEFORE_TARGET_CREATE", "DURING_COPY", "BEFORE_PROTECT", "AFTER_PROTECT",
            "AFTER_VERIFY_BEFORE_COMMIT", "AFTER_COMMIT_BEFORE_CLEANUP"})
    void c12_rec_anInterruptedPromotionIsFinishedAfterReclaim(Point died) throws IOException {
        byte[] bytes = large();
        UUID id = diesProcessing(bytes, died);
        UUID old = token(id);
        FileOperation before = op(id);
        Path former = target(id);
        byte[] left = Files.exists(former) ? Files.readAllBytes(former) : null;

        formerProcess = FormerProcess.SAME;
        isolated.recovery().runOnce();
        assertThat(token(id)).isEqualTo(old);
        assertThat(op(id).state()).isEqualTo(before.state());

        formerProcess = FormerProcess.ABSENT;
        List<Path> established = durability(-1);
        assertThat(isolated.recovery().runOnce().failed()).isZero();
        FileOperation op = op(id);
        assertThat(op.state()).isEqualTo(OperationState.COMPLETED);
        assertThat(reclaims(id)).hasSize(1);
        assertThat(token(id)).isNull();
        assertThat(count("archival_file")).isEqualTo(1);
        Path stored = fx.storedPath(fx.file(op.fileId()));
        assertThat(stored).hasBinaryContent(bytes);
        assertThat(staged(id)).doesNotExist();
        if (died == Point.DURING_COPY) {
            // Never completed in place: the part is in quarantine as it was, and the copy has another location.
            assertThat(stored).isNotEqualTo(former);
            assertThat(former).doesNotExist();
            assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
            assertThat(at(move(id).quarantinePath())).hasBinaryContent(left);
        } else if (died != Point.BEFORE_TARGET_CREATE && died != Point.AFTER_COMMIT_BEFORE_CLEANUP) {
            assertThat(stored).isEqualTo(former);
            assertThat(established).as("forced and flushed again before it is relied on").contains(former, former.getParent());
        }
    }

    /** The former owner recorded its copy as complete, or even verified. That is a claim, not a finding. */
    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"BEFORE_PROTECT", "AFTER_VERIFY_BEFORE_COMMIT"})
    void c12_rec_aFormerOwnersCopyIsNotBelieved(Point died) throws IOException {
        UUID id = diesProcessing(b("parish register"), died);
        Path copy = target(id);
        SafeFiles.clearReadOnly(copy);
        Files.write(copy, b("Parish register"));
        isolated.recovery().runOnce();
        assertThat(op(id).state()).isNotIn(OperationState.COMPLETED, OperationState.COMMITTED);
        assertThat(count("file_content")).isZero();
        assertThat(copy).as("neither adopted nor overwritten").hasBinaryContent(b("Parish register"));
        assertThat(reclaims(id)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_rec_withoutStorageExclusionNothingIsTakenOver(boolean refusedObservation) throws IOException {
        UUID id = diesProcessing(large(), Point.DURING_COPY);
        UUID old = token(id);
        Path part = target(id);
        byte[] left = Files.readAllBytes(part);
        if (refusedObservation) {
            formerProcess = FormerProcess.REFUSE;
        } else {
            storageSettled = false; // it has ended, but what it had asked of the storage may still happen
        }
        int events = details(id).size();
        for (int i = 0; i < 3; i++) {
            isolated.recovery().runOnce();
        }
        assertThat(token(id)).isEqualTo(old);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(details(id)).hasSize(events);
        assertThat(part).hasBinaryContent(left);
        assertThat(count("quarantine_object")).isZero();
        storageSettled = true;
        formerProcess = FormerProcess.DIFFERENT;
        isolated.recovery().runOnce();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"DURING_COPY", "AFTER_VERIFY_BEFORE_COMMIT"})
    void c12_rec_anInterruptedRepairIsFinishedAfterReclaim(Point died) throws IOException {
        byte[] bytes = large();
        ArchivalFile f = missing(bytes);
        UUID id = receiveRepair(f, bytes).operationId();
        dies(died, former -> former.processor().process(id, () -> { }));
        isolated.recovery().runOnce();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(fx.storedPath(fx.file(f.fileId()))).hasBinaryContent(bytes);
        assertThat(token(id)).isNull();
        assertThat(reclaims(id)).hasSize(1);
    }

    /** Contract s.5.8: the abandonment never touches the token; the cleanup needs an interval of its own. */
    @Test
    void c12_rec_anAbandonedUploadIsCleanedUpOnlyAfterReclaim() throws IOException {
        UUID id = UUID.randomUUID();
        fx.preservation().context().operations().insert(new NewOperation(id, OperationKind.INGEST, OperationState.RECEIVING, fx.editor,
                fx.volumeId, fx.newBatch(fx.editor), fx.nextKey(), id + ".part", null, null, null, "a.tif", null, null,
                Restriction.NORMAL, null, null), "inserted by test");
        UUID old = abandoned(id);
        Files.write(staged(id), b("a"));
        outside("UPDATE gas.file_operation SET last_progress_at = clock_timestamp() - interval '1 day' WHERE operation_id = :id", id);

        formerProcess = FormerProcess.SAME;
        var first = isolated.recovery().runOnce();
        assertThat(first.abandoned()).isEqualTo(1);
        assertThat(first.cleanupPending()).isEqualTo(1);
        assertThat(op(id).state()).isEqualTo(OperationState.ABANDONED);
        assertThat(token(id)).isEqualTo(old);
        assertThat(staged(id)).exists();

        formerProcess = FormerProcess.ABSENT;
        assertThat(isolated.recovery().runOnce().cleanupPending()).isZero();
        assertThat(staged(id)).doesNotExist();
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(token(id)).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"AFTER_QUARANTINE_INTENT", "AFTER_QUARANTINE_MOVE", "AFTER_QUARANTINE_RECORDED"})
    void c12_rec_aPendingMoveIsSettledAfterReclaim(Point died) throws IOException {
        byte[] bytes = large();
        UUID id = diesProcessing(bytes, Point.DURING_COPY);
        Path part = target(id);
        byte[] left = Files.readAllBytes(part);
        dies(SECOND, died, second -> second.processor().process(id, () -> { }));
        formerProcess = FormerProcess.SAME;
        UUID old = token(id);
        isolated.recovery().runOnce();
        assertThat(token(id)).isEqualTo(old);
        assertThat(move(id).state()).isEqualTo(died == Point.AFTER_QUARANTINE_RECORDED ? QuarantineRepository.State.QUARANTINED
                : QuarantineRepository.State.INTENDED);

        formerProcess = FormerProcess.ABSENT;
        List<Path> flushed = durability(-1);
        isolated.recovery().runOnce();
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
        assertThat(at(move(id).quarantinePath())).hasBinaryContent(left);
        if (died == Point.AFTER_QUARANTINE_MOVE) {
            assertThat(flushed).as("both ends again").contains(at(move(id).quarantinePath()).getParent(), part.getParent());
        }
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(id)).isNull();
    }

    /** Trace T-i: a cancellation waits for the interval and is then done entirely within it. */
    @Test
    void c12_rec_aCancellationIsFinishedOnlyAfterReclaim() throws IOException {
        UUID id = diesProcessing(b("cancel me"), Point.AFTER_VERIFY_BEFORE_COMMIT);
        Path copy = target(id);
        outside("UPDATE gas.file_operation SET state = 'WAITING_FOR_VOLUME' WHERE operation_id = :id", id);
        formerProcess = FormerProcess.SAME;
        assertThatThrownBy(() -> isolated.operations().performCancel(id, "admin1")).hasMessageContaining("is busy");
        assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        assertThat(copy).exists();
        formerProcess = FormerProcess.ABSENT;
        assertThat(isolated.operations().performCancel(id, "admin1")).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(copy).doesNotExist();
        assertThat(at(op(id).quarantinePath())).hasBinaryContent(b("cancel me"));
        assertThat(token(id)).isNull();
    }

    /** An operation that takes part in another's transaction is taken over for it alone, and given up after it. */
    @Test
    void c12_rec_anIntegrityCheckTakesOverWhatTakesPart() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = archived(bytes);
        UUID ingest = fx.preservation().context().operations().writersOfContent(f.contentId()).getFirst().operationId();
        UUID old = abandoned(ingest);
        formerProcess = FormerProcess.SAME;
        assertThatThrownBy(() -> isolated.integrity().reverify(f.contentId(), "admin1"))
                .isInstanceOf(org.genealogyarchive.preservation.OperationEffects.RefusedException.class);
        assertThat(token(ingest)).isEqualTo(old);
        formerProcess = FormerProcess.ABSENT;
        assertThat(isolated.integrity().reverify(f.contentId(), "admin1")).isTrue();
        assertThat(token(ingest)).isNull();
        assertThat(reclaims(ingest)).hasSize(1);
    }

    /** What this process left behind itself stays, whatever is said about former ones. */
    @Test
    void c12_rec_ownUnfinishedIntervalsAreNotRecovered() {
        UUID id = received(b("a"));
        EffectInterval own = ((Acquired) admitted.acquire(id, owner())).interval();
        admitted.withdraw(own);
        List<UUID> seen = new ArrayList<>();
        whileObserved = () -> seen.add(id);
        isolated.recovery().runOnce();
        assertThat(token(id)).isEqualTo(own.token().interval());
        assertThat(op(id).state()).isEqualTo(OperationState.STAGED);
        assertThat(seen).as("not even observed").isEmpty();
    }
}
