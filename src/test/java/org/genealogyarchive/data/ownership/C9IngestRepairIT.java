package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.UnresolvedObjectRepository;
import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.data.ownership.EffectTransactions.LateOperationException;
import org.genealogyarchive.data.ownership.EffectTransactions.OwnershipLostException;
import org.genealogyarchive.data.ownership.OwnedOperationEffects.EffectRefusedException;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.BlockedReason;
import org.genealogyarchive.preservation.ContentState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.GenerationState;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.data.ownership.IsolatedPreservation.UnconvertedPathException;
import org.genealogyarchive.preservation.OperationProcessor.FileOperationFailedException;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.RecoveryService;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.testsupport.FormerGenerationRule;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C9: receiving, staging cleanup, promotion, verification, publication and repair over durable ownership,
 * in the isolated assembly ({@link IsolatedPreservation}), on throwaway databases and storage. The host and process are
 * synthetic. The ownership core itself is tested by {@code C4EffectOwnershipIT} and {@code C5AdmittedEffectsIT}.
 *
 * <p>For every test, a trigger records each change of an operation row that is made without a recorded token and is not one
 * of the token-free transitions of contract s.5.1; none may be left at the end.
 */
class C9IngestRepairIT extends IsolatedPreservationHarness {

    // ---- structural isolation, admission --------------------------------------------------------------------------------------

    /** The product's assembly keeps the accepted effects even on a database that has the control schema and is READY. */
    @Test
    void c9_iso_theProductAssemblyNeverUsesDurableOwnership() {
        assertThat(count("installation_state WHERE mode = 'READY'")).isEqualTo(1);
        assertThat(fx.preservation().context().effects().owned()).isFalse();
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        fx.process(id);
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(id)).isNull();
        assertThat(unowned()).as("positive control of the watch").contains("STAGED -> PROMOTING", "PROMOTING -> PROMOTING",
                "PROMOTING -> PROMOTED", "PROMOTED -> COMMITTED", "COMMITTED -> COMPLETED");
        sql.sql("DELETE FROM gas.c9_unowned").update();
        assertThat(isolated.context().effects().owned()).isTrue();
    }

    @Test
    void c9_iso_withoutTheControlSchemaNothingHappens() throws IOException {
        try (PreservationFixture plain = PreservationFixture.withPoolSize(temp.resolve("plain"), 6)) {
            UUID id = plain.receive(plain.editor, "a.tif", b("a")).operationId();
            long rows = JdbcClient.create(plain.ds).sql("SELECT count(*) FROM gas.file_operation").query(Long.class).single();
            IsolatedPreservation without = assemble(plain.ds, plain, lifecycle);
            assertThatThrownBy(() -> without.processor().process(id, () -> { })).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> without.ingestion().receive(plain.editor, new IngestionService.Upload(
                    plain.newBatch(plain.editor), "k", "b.tif", null, Restriction.NORMAL, null, null, null), 1,
                    new ByteArrayInputStream(b("b")))).isInstanceOf(RuntimeException.class);
            assertThat(plain.operation(id).state()).isEqualTo(OperationState.STAGED);
            assertThat(JdbcClient.create(plain.ds).sql("SELECT count(*) FROM gas.file_operation").query(Long.class).single())
                    .isEqualTo(rows);
            try (Stream<Path> s = Files.list(plain.staging)) {
                assertThat(s).containsExactly(plain.staging.resolve(id + ".part"));
            }
            try (Stream<Path> s = Files.walk(plain.volumeRoot.resolve("originals"))) {
                assertThat(s.filter(Files::isRegularFile)).isEmpty();
            }
        }
    }

    /** Neither a process that is not admitted nor an installation that is not READY changes anything. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_iso_withoutAdmissionNothingHappens(boolean installationOffline) throws IOException {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        IsolatedPreservation refused = isolated;
        if (installationOffline) {
            sql.sql("UPDATE gas.installation_state SET mode = 'OFFLINE'").update();
        } else {
            refused = assemble(ds, fx, new EffectLifecycle());
        }
        Class<? extends RuntimeException> reason = installationOffline ? EffectRefusedException.class : EffectsStoppedException.class;
        IsolatedPreservation by = refused;
        long rows = count("file_operation");
        assertThatThrownBy(() -> by.processor().process(id, () -> { })).isInstanceOf(reason);
        assertThatThrownBy(() -> by.ingestion().receive(fx.editor, upload("b.tif", null), 1, new ByteArrayInputStream(b("b"))))
                .isInstanceOf(reason);
        assertThat(count("file_operation")).isEqualTo(rows);
        assertThat(op(id).state()).isEqualTo(OperationState.STAGED);
        try (Stream<Path> s = Files.list(fx.staging)) {
            assertThat(s).containsExactly(staged(id));
        }
        assertThat(originals()).isEmpty();
    }

    /**
     * What works without ownership refuses here. Until C12 destruction was such a path too, and until C11 the quarantine of a
     * partial copy: see {@code C12DestructionIT} and {@code C11QuarantineAdministrationIT}.
     */
    @Test
    void c9_iso_unconvertedPathsRefuseBeforeAnyEffect() throws IOException {
        ArchivalFile f = archived(b("to be deleted"));
        assertThatThrownBy(() -> isolated.files().delete(fx.admin, f.fileId(), f.version(), "test"))
                .hasStackTraceContaining(UnconvertedPathException.class.getName());
        assertThat(fx.file(f.fileId()).lifecycle()).isEqualTo(f.lifecycle());
        assertThatThrownBy(() -> isolated.context().locks().tryLock("file-operation", f.fileId()))
                .isInstanceOf(UnconvertedPathException.class);
        assertThat(fx.storedPath(f)).exists();
    }

    // ---- receiving ------------------------------------------------------------------------------------------------------------

    @Test
    void c9_rcv_theOperationAndItsTokenAreCommittedBeforeTheStagedFileExists() {
        AtomicReference<UUID> seen = new AtomicReference<>();
        AtomicReference<UUID> during = new AtomicReference<>();
        effects.beforeStorage = (id, subject) -> {
            if (seen.compareAndSet(null, id)) {
                assertThat(op(id).state()).isEqualTo(OperationState.RECEIVING);
                during.set(token(id));
                assertThat(subject).isEqualTo(staged(id)).doesNotExist();
            }
        };
        FileOperation op = receive(b("letter"));
        assertThat(seen).hasValue(op.operationId());
        assertThat(during.get()).as("token committed").isNotNull();
        assertThat(op.state()).isEqualTo(OperationState.STAGED);
        assertThat(token(op.operationId())).as("released").isNull();
        assertThat(staged(op.operationId())).hasBinaryContent(b("letter"));
        assertThat(count("background_job WHERE kind = 'file.ingest'")).isEqualTo(1);
    }

    /**
     * Trace T-h: the upload is abandoned while its receiver still works. Recovery does not remove the file under it, although
     * the operation is final and its advisory lock says nothing about files; the receiver cannot finish it and cleans up.
     */
    @Test
    void c9_rcv_aLateReceiverCannotFinishAnAbandonedUploadAndNobodyCleansUpUnderIt() {
        AtomicReference<UUID> receiving = new AtomicReference<>();
        effects.beforeStorage = (id, subject) -> receiving.set(id);
        AtomicReference<RecoveryService.Result> recovery = new AtomicReference<>();
        InputStream body = new InputStream() {
            private boolean sent;

            @Override
            public int read() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int read(byte[] buffer) {
                if (sent) {
                    return -1;
                }
                sent = true;
                UUID id = receiving.get();
                UUID token = token(id);
                assertThat(token).isNotNull();
                assertThat(fx.preservation().context().operations().renewReceiver(id, Duration.ofSeconds(5))).isTrue();
                assertThat(CompletableFuture.supplyAsync(() -> isolated.recovery().runOnce()).join().abandoned())
                        .as("a renewed lease").isZero();
                // The lease timer may renew in between; then once more.
                for (int i = 0; i < 5 && op(id).state() == OperationState.RECEIVING; i++) {
                    outside("UPDATE gas.file_operation SET last_progress_at = clock_timestamp() - interval '1 day', "
                            + "receiver_alive_at = clock_timestamp() - interval '1 day' WHERE operation_id = :id", id);
                    recovery.set(CompletableFuture.supplyAsync(() -> isolated.recovery().runOnce()).join());
                }
                assertThat(op(id).state()).isEqualTo(OperationState.ABANDONED);
                assertThat(token(id)).as("the abandonment does not touch the token").isEqualTo(token);
                assertThat(staged(id)).exists();
                assertThat(op(id).stagingCleaned()).isFalse();
                buffer[0] = 'x';
                return 1;
            }
        };
        FileOperation op = receive(1, body);
        assertThat(recovery.get()).isEqualTo(new RecoveryService.Result(1, 1, 0, 1));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).as("by the receiver").isTrue();
        assertThat(staged(op.operationId())).doesNotExist();
        assertThat(token(op.operationId())).isNull();
        assertThat(count("background_job WHERE kind = 'file.ingest'")).isZero();
    }

    /** Control: the accepted recovery does not notice the receiver and cleans up under it (contract s.5.8). */
    @Test
    void c9_rcv_control_theAcceptedRecoveryCleansUpUnderALiveReceiver() {
        AtomicReference<RecoveryService.Result> recovery = new AtomicReference<>();
        InputStream body = new InputStream() {
            @Override
            public int read() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int read(byte[] buffer) {
                UUID id = sql.sql("SELECT operation_id FROM gas.file_operation WHERE state = 'RECEIVING'").query(UUID.class).single();
                assertThat(staged(id)).exists();
                for (int i = 0; i < 5 && op(id).state() == OperationState.RECEIVING; i++) {
                    outside("UPDATE gas.file_operation SET last_progress_at = clock_timestamp() - interval '1 day', "
                            + "receiver_alive_at = clock_timestamp() - interval '1 day' WHERE operation_id = :id", id);
                    recovery.set(CompletableFuture.supplyAsync(() -> fx.preservation().recovery().runOnce()).join());
                }
                if (HostPlatform.current() != HostPlatform.WINDOWS) { // where an open file may only be marked for deletion
                    assertThat(staged(id)).as("removed while it is being received").doesNotExist();
                }
                return -1;
            }
        };
        ordinarily(() -> fx.preservation().ingestion().receive(fx.editor, upload("scan.tif", null), 0, body));
        assertThat(recovery.get().abandoned()).isEqualTo(1);
        assertThat(recovery.get().cleanupPending()).as("the receiver is not noticed").isZero();
    }

    @Test
    void c9_rcv_aFailedUploadIsRemovedAndReleased() {
        FileOperation op = receive(100, new ByteArrayInputStream(b("too short")));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).isTrue();
        assertThat(staged(op.operationId())).doesNotExist();
        assertThat(token(op.operationId())).isNull();
    }

    /** The staged file could not be removed: the interval has not ended, and no one else takes the cleanup over. */
    @Test
    void c9_rcv_aFailedRemovalKeepsTheTokenAndTheCleanupPending() {
        AtomicReference<Integer> calls = new AtomicReference<>(0);
        effects.beforeStorage = (id, subject) -> {
            if (calls.updateAndGet(n -> n + 1) == 2) {
                throw new IOException("synthetic: not removed");
            }
        };
        FileOperation op = receive(100, new ByteArrayInputStream(b("too short")));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        UUID token = token(op.operationId());
        assertThat(token).isNotNull();
        assertThat(advisoryLockIsFree(op.operationId())).isTrue();
        assertThat(isolated.recovery().runOnce()).isEqualTo(new RecoveryService.Result(0, 1, 0, 1));
        assertThat(staged(op.operationId())).exists();
        assertThat(op(op.operationId()).stagingCleaned()).isFalse();
        assertThat(token(op.operationId())).isEqualTo(token);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_rcv_anUncertainEndOfReceivingKeepsEverything(boolean committed) throws IOException {
        AtomicReference<UUID> id = new AtomicReference<>();
        fx.faults.arm(Point.AFTER_STAGING_WRITE, operation -> {
            id.set(operation);
            loseNextCommitReply(committed);
        });
        assertThatThrownBy(() -> receive(b("letter"))).isInstanceOf(EffectOutcomeUnknownException.class);
        assertThat(op(id.get()).state()).isEqualTo(committed ? OperationState.STAGED : OperationState.RECEIVING);
        assertThat(token(id.get())).isNotNull();
        assertThat(staged(id.get())).hasBinaryContent(b("letter"));
        assertThat(process(id.get())).as("an unresolved token is never taken over").isFalse();
        assertThat(op(id.get()).state()).isEqualTo(committed ? OperationState.STAGED : OperationState.RECEIVING);
        assertThat(originals()).isEmpty();
    }

    // ---- staging cleanup ------------------------------------------------------------------------------------------------------

    @Test
    void c9_cln_cleanupWaitsForTheOtherIntervalAndThenOwnsItsOwn() {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        outside("UPDATE gas.file_operation SET state = 'ABANDONED', completed_at = clock_timestamp() WHERE operation_id = :id", id);
        EffectInterval other = ((Acquired) admitted.acquire(id, owner())).interval();
        assertThat(CompletableFuture.supplyAsync(() -> isolated.recovery().runOnce()).join().cleanupPending()).isEqualTo(1);
        assertThat(staged(id)).exists();
        assertThat(admitted.release(other)).isEqualTo(new Released());

        AtomicReference<UUID> during = new AtomicReference<>();
        effects.beforeStorage = (operation, subject) -> during.set(token(operation));
        assertThat(isolated.recovery().runOnce().cleanupPending()).isZero();
        assertThat(during.get()).as("owned before the removal").isNotNull();
        assertThat(staged(id)).doesNotExist();
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(token(id)).isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_cln_anUncertainRecordOfTheCleanupKeepsTheToken(boolean committed) {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        outside("UPDATE gas.file_operation SET state = 'ABANDONED', completed_at = clock_timestamp() WHERE operation_id = :id", id);
        effects.beforeStorage = (operation, subject) -> loseNextCommitReply(committed);
        assertThat(isolated.recovery().runOnce().failed()).isEqualTo(1);
        assertThat(op(id).stagingCleaned()).isEqualTo(committed);
        assertThat(token(id)).isNotNull();
    }

    // ---- promotion, verification, publication -----------------------------------------------------------------------------------

    @Test
    void c9_pub_newContentIsPublishedUnderOneIntervalAndReleased() throws IOException {
        byte[] bytes = large();
        UUID id = receive(bytes).operationId();
        AtomicReference<UUID> token = new AtomicReference<>();
        fx.faults.arm(Point.BEFORE_TARGET_CREATE, operation -> token.set(token(operation)));
        AtomicReference<UUID> atCommit = new AtomicReference<>();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> atCommit.set(token(operation)));
        assertThat(process(id)).isTrue();
        FileOperation op = op(id);
        assertThat(op.state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op.outcome()).isEqualTo("NEW_CONTENT");
        assertThat(token.get()).isNotNull().isEqualTo(atCommit.get());
        assertThat(token(id)).isNull();
        ArchivalFile file = fx.file(op.fileId());
        assertThat(fx.storedPath(file)).hasBinaryContent(bytes);
        assertThat(SafeFiles.isReadOnly(fx.storedPath(file))).isTrue();
        assertThat(generation(file.contentId(), 1)).isEqualTo(GenerationState.CURRENT);
        assertThat(op.targetCreated()).as("one owner: the generation").isFalse();
        assertThat(op.stagingCleaned()).isTrue();
        assertThat(staged(id)).doesNotExist();
        assertThat(count("physical_location_owner WHERE owner_kind = 'OPERATION'")).isZero();
        assertThat(locks).isNotEmpty().allSatisfy(t -> assertThat(t.get(0).level()).isEqualTo(Level.O_OPERATION));
    }

    /** C6: File before content, both behind the operation row (contract s.5.4 T-3). */
    @Test
    void c9_pub_sharedContentIsPublishedInTheContractOrder() throws IOException {
        byte[] bytes = b("the same bytes");
        ArchivalFile parent = archived(bytes);
        UUID id = isolated.ingestion().receive(fx.editor, upload("again.tif", parent.fileId()), bytes.length,
                new ByteArrayInputStream(bytes)).operationId();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(id).outcome()).isEqualTo("SHARED_CONTENT");
        assertThat(fx.file(op(id).fileId()).contentId()).isEqualTo(parent.contentId());
        assertThat(originals()).hasSize(1);
        assertThat(locksOfTransactionWith(Level.L1_CONTENT)).containsExactly(Level.O_OPERATION, Level.L1_FILE, Level.L1_CONTENT);
        assertThat(token(id)).isNull();
    }

    /** The token excludes others although the advisory lock is free, which is all the accepted worker would look at. */
    @Test
    void c9_own_anOperationOwnedElsewhereIsLeftAlone() throws IOException {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        EffectInterval other = ((Acquired) admitted.acquire(id, owner())).interval();
        admitted.withdraw(other);
        assertThat(advisoryLockIsFree(id)).isTrue();
        assertThat(process(id)).isFalse();
        assertThat(op(id).state()).isEqualTo(OperationState.STAGED);
        assertThat(op(id).attempts()).isZero();
        assertThat(originals()).isEmpty();
        assertThat(token(id)).isEqualTo(other.token().interval());
    }

    @Test
    void c9_own_aFormerHolderRecordsNothingMore() {
        UUID id = receive(b("a")).operationId();
        UUID successor = UUID.randomUUID();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> outside(
                "UPDATE gas.file_operation SET effect_interval_id = '" + successor + "' WHERE operation_id = :id", operation));
        assertThatThrownBy(() -> process(id)).isInstanceOf(OwnershipLostException.class);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTED);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(count("file_content")).isZero();
        assertThat(token(id)).as("the successor's token is not touched").isEqualTo(successor);
    }

    /** OD-4: after a mismatch nothing further is written, protected or recorded. */
    @Test
    void c9_own_aMismatchStopsTheWork() throws IOException {
        UUID id = receive(b("a")).operationId();
        fx.faults.arm(Point.BEFORE_PROTECT, operation -> lifecycle.apply(
                new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host")))));
        assertThatThrownBy(() -> process(id)).isInstanceOf(EffectRefusedException.class);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(SafeFiles.isReadOnly(target(id))).isFalse();
        assertThat(count("file_content")).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_unk_anUncertainPublicationIsNeitherRepeatedNorUndone(boolean committed) throws IOException {
        UUID id = receive(b("a")).operationId();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> loseNextCommitReply(committed));
        assertThatThrownBy(() -> process(id)).isInstanceOf(EffectOutcomeUnknownException.class);
        assertThat(op(id).state()).isEqualTo(committed ? OperationState.COMMITTED : OperationState.PROMOTED);
        assertThat(op(id).targetCreated()).as("exactly one owner of the copy").isEqualTo(!committed);
        assertThat(count("file_content")).isEqualTo(committed ? 1 : 0);
        assertThat(token(id)).isNotNull();
        assertThat(staged(id)).exists();
        assertThat(originals()).hasSize(1);
        assertThat(process(id)).isFalse();
        assertThat(count("archival_file")).isEqualTo(committed ? 1 : 0);
    }

    /** The object exists; whether it was recorded is unknown, or known not to be. Either way it stays someone's. */
    @ParameterizedTest
    @ValueSource(strings = {"committed", "not committed", "rejected"})
    void c9_unk_aCopyWhoseCreationIsNotKnownToBeRecordedKeepsTheToken(String outcome) throws IOException {
        UUID id = receive(b("a")).operationId();
        if (outcome.equals("rejected")) {
            rejectAtCommit("NEW.target_created AND NOT OLD.target_created");
        } else {
            fx.faults.arm(Point.BEFORE_TARGET_CREATE, operation -> loseNextCommitReply(outcome.equals("committed")));
        }
        assertThatThrownBy(() -> process(id)).satisfies(e -> assertThat(e instanceof EffectOutcomeUnknownException)
                .isEqualTo(!outcome.equals("rejected")));
        assertThat(target(id)).exists().isEmptyFile();
        assertThat(op(id).targetCreated()).isEqualTo(outcome.equals("committed"));
        assertThat(token(id)).isNotNull();
        assertThat(process(id)).isFalse();
        assertThat(op(id).state()).as("not misreported as someone else's object").isEqualTo(OperationState.PROMOTING);
    }

    /** The server rejected the COMMIT, so nothing is unknown: the token is given up and a later attempt succeeds. */
    @Test
    void c9_rej_aRejectedPublicationIsAKnownRollback() throws IOException {
        UUID id = receive(b("a")).operationId();
        rejectAtCommit("NEW.state = 'COMMITTED'");
        assertThatThrownBy(() -> process(id)).isNotInstanceOf(EffectOutcomeUnknownException.class)
                .hasStackTraceContaining("synthetic: rejected at COMMIT");
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTED);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(count("file_content")).isZero();
        assertThat(token(id)).as("not stranded").isNull();
        sql.sql("DROP TRIGGER c9_reject ON gas.file_operation").update();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(originals()).hasSize(1);
    }

    /** Contract s.5.5 C-1: the bytes were not forced to storage, so the interval has not ended. */
    @Test
    void c9_sto_aFailedCopyKeepsTheToken() {
        UUID id = receive(b("a")).operationId();
        fx.faults.ioFailureAt(Point.DURING_COPY);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(token(id)).isNotNull();
        assertThat(process(id)).isFalse();
    }

    /** A copy that a former worker finished is used only after its bytes were compared again (C-3). */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_sto_aFormerWorkersCopyIsVerifiedAgain(boolean altered) throws IOException {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("genuine"))).operationId();
        fx.faults.crashAt(Point.BEFORE_PROTECT);
        ordinarily(() -> assertThatThrownBy(() -> fx.process(id)).isInstanceOf(SimulatedCrash.class));
        Path target = target(id);
        if (altered) {
            Files.write(target, b("changed"));
        }
        assertThat(process(id)).isTrue();
        assertThat(token(id)).isNull();
        if (altered) {
            assertThat(op(id).state()).isEqualTo(OperationState.BLOCKED);
            assertThat(op(id).blockedReason()).isEqualTo(BlockedReason.STATE_UNKNOWN);
            assertThat(op(id).targetCreated()).isFalse();
            assertThat(fx.preservation().context().unresolved().openAt(fx.volumeId, op(id).targetPath())).isPresent();
            assertThat(target).hasBinaryContent(b("changed"));
            assertThat(locksOfTransactionWith(Level.L1_CONTENT)).startsWith(Level.O_OPERATION);
        } else {
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        }
    }

    // ---- required durability (contract s.5.5 C-1; Assignment 80, findings 80-01 and 80-02) ------------------------------------------

    /** 80-01: the file is forced first, then its directory flushed. Either fails; the removal that follows succeeds. */
    @ParameterizedTest
    @CsvSource({"0,false", "1,false", "0,true", "1,true"})
    void a81_80_01_aSuccessfulCleanupDoesNotExcuseFailedStagingDurability(int failing, boolean repair) throws IOException {
        ArchivalFile f = repair ? missing(b("parish register")) : null;
        List<Path> seen = durability(failing);
        FileOperation op = repair ? receiveRepair(f, b("parish register")) : receive(b("letter"));
        UUID id = op.operationId();
        assertThat(seen).as("the last is the flush of the removal").containsExactlyElementsOf(failing == 0
                ? List.of(staged(id), fx.staging) : List.of(staged(id), fx.staging, fx.staging));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).as("the removal itself is established").isTrue();
        assertThat(staged(id)).doesNotExist();
        assertKept(id, token(id));
    }

    /** Negative control: as reviewed, the same schedules give the token up and anyone can take the operation over. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void a81_80_01_control_theReviewedRuleReleases(int failing) {
        effects.forgetsFailedDurability = true;
        durability(failing);
        FileOperation op = receive(b("letter"));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).isTrue();
        assertThat(token(op.operationId())).isNull();
        assertThat(admitted.acquire(op.operationId(), owner())).isInstanceOf(Acquired.class);
    }

    /** The upload was only too short, so nothing had to be durable; the removal was not made durable. */
    @Test
    void a81_80_01_aRemovalThatIsNotDurableIsNotRecorded() {
        List<Path> seen = durability(0);
        FileOperation op = receive(100, new ByteArrayInputStream(b("too short")));
        assertThat(seen).containsExactly(fx.staging);
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).isFalse();
        assertKept(op.operationId(), token(op.operationId()));
    }

    private static final int TARGET_NAME = 3;
    private static final int TARGET_BYTES = 4;
    private static final int BEFORE_PUBLICATION = 6;

    /** What a promotion makes durable, in order, up to its publication. */
    private List<Path> promotionDurability(UUID id) {
        Path target = target(id);
        Path second = target.getParent();
        Path first = second.getParent();
        Path originals = first.getParent();
        return List.of(fx.volumeRoot, originals, first, second, target, second,
                target, second, first, originals, fx.volumeRoot);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a81_80_02_aHealthyPromotionEstablishesEverythingBeforeItsRecords(boolean repair) throws IOException {
        ArchivalFile f = repair ? missing(b("parish register")) : null;
        FileOperation op = repair ? receiveRepair(f, b("parish register")) : receive(b("letter"));
        UUID id = op.operationId();
        List<String> seen = new CopyOnWriteArrayList<>();
        List<Path> paths = new CopyOnWriteArrayList<>();
        effects.beforeDurability = (operation, path) -> {
            paths.add(path);
            seen.add(op(id).state() + (op(id).targetCreated() ? " claimed" : ""));
        };
        assertThat(process(id)).isTrue();
        List<Path> expected = new ArrayList<>(promotionDurability(id));
        expected.add(fx.staging);
        assertThat(paths).containsExactlyElementsOf(expected);
        assertThat(seen.subList(0, TARGET_BYTES)).as("before the claim").containsOnly("PROMOTING");
        assertThat(seen.subList(TARGET_BYTES, BEFORE_PUBLICATION)).containsOnly("PROMOTING claimed");
        assertThat(seen.subList(BEFORE_PUBLICATION, seen.size() - 1)).as("before the publication").containsOnly("PROMOTED claimed");
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(id)).isNull();
    }

    /** 80-02: each required outcome of a promotion fails in turn. Nothing that relies on it is recorded. */
    @ParameterizedTest
    @CsvSource({"0,false", "1,false", "2,false", "3,false", "4,false", "5,false", "6,false", "7,false", "8,false", "9,false",
            "10,false", "2,true", "3,true", "5,true", "8,true"})
    void a81_80_02_aPromotionWithoutARequiredOutcomeKeepsTheToken(int failing, boolean repair) throws IOException {
        ArchivalFile f = repair ? missing(b("parish register")) : null;
        UUID id = (repair ? receiveRepair(f, b("parish register")) : receive(b("letter"))).operationId();
        List<Path> seen = durability(failing);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(seen).containsExactlyElementsOf(promotionDurability(id).subList(0, failing + 1));
        assertThat(op(id).state()).isEqualTo(failing < BEFORE_PUBLICATION ? OperationState.PROMOTING : OperationState.PROMOTED);
        assertThat(op(id).targetCreated()).as("claimed only with a durable name").isEqualTo(failing > TARGET_NAME);
        if (failing < TARGET_NAME) {
            assertThat(originals()).isEmpty();
        } else {
            assertThat(target(id)).exists();
        }
        assertThat(count("file_content")).isEqualTo(repair ? 1 : 0);
        if (repair) {
            assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        }
        assertKept(id, token(id));
    }

    /** Negative control: as reviewed, a fresh worker finds the directory and publishes. */
    @Test
    void a81_80_02_control_theReviewedRuleReleasesAndPublishes() throws IOException {
        UUID id = receive(b("letter")).operationId();
        effects.forgetsFailedDurability = true;
        durability(1);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(target(id).getParent().getParent()).as("created, its entry not flushed").isDirectory();
        assertThat(token(id)).isNull();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    /** The volume is gone as well: the operation waits for it, which ends the attempt normally and still releases nothing. */
    @Test
    void a81_80_02_waitingForTheVolumeDoesNotExcuseIt() throws IOException {
        UUID id = receive(b("letter")).operationId();
        Path marker;
        try (Stream<Path> s = Files.list(fx.volumeRoot)) {
            marker = s.filter(Files::isRegularFile).findFirst().orElseThrow();
        }
        Path aside = temp.resolve("marker-aside");
        effects.beforeDurability = (operation, path) -> {
            Files.move(marker, aside);
            throw new IOException("synthetic: not durable");
        };
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        Files.move(aside, marker);
        assertKept(id, token(id));
    }

    /** Directories that an earlier attempt left are not taken to be durable because they are there. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void a81_80_02_directoriesFoundThereAreEstablishedToo(int failing) {
        UUID id = receive(b("letter")).operationId();
        fx.faults.crashAt(Point.BEFORE_TARGET_CREATE);
        assertThatThrownBy(() -> process(id)).isInstanceOf(SimulatedCrash.class);
        assertThat(target(id).getParent()).isDirectory();
        assertThat(token(id)).as("nothing was left unfinished").isNull();
        List<Path> seen = durability(failing);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(seen).containsExactlyElementsOf(promotionDurability(id).subList(0, failing + 1));
        assertThat(target(id)).doesNotExist();
        assertKept(id, token(id));
    }

    /** A complete copy that a former worker left is adopted only once its bytes and names are durable. */
    @ParameterizedTest
    @CsvSource({"BEFORE_PROTECT,3", "BEFORE_PROTECT,4", "BEFORE_PROTECT,7", "AFTER_VERIFY_BEFORE_COMMIT,0",
            "AFTER_VERIFY_BEFORE_COMMIT,1", "AFTER_VERIFY_BEFORE_COMMIT,4"})
    void a81_80_02_aFormerWorkersCopyIsEstablishedBeforeItIsReliedOn(Point crash, int failing) throws IOException {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("genuine"))).operationId();
        fx.faults.crashAt(crash);
        ordinarily(() -> assertThatThrownBy(() -> fx.process(id)).isInstanceOf(SimulatedCrash.class));
        OperationState found = op(id).state();
        List<Path> all = promotionDurability(id);
        List<Path> settling = all.subList(BEFORE_PUBLICATION, all.size());
        List<Path> expected = new ArrayList<>();
        if (found == OperationState.PROMOTING) {
            expected.addAll(all.subList(0, TARGET_NAME));
        }
        expected.addAll(settling);
        List<Path> seen = durability(failing);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(seen).containsExactlyElementsOf(expected.subList(0, failing + 1));
        assertThat(op(id).state()).isEqualTo(found);
        assertThat(count("file_content")).isZero();
        assertThat(target(id)).hasBinaryContent(b("genuine"));
        assertKept(id, token(id));
    }

    // ---- repair -----------------------------------------------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c9_rep_aRepairIsPublishedInTheContractOrder(boolean damaged) throws IOException {
        byte[] bytes = b("parish register");
        ArchivalFile f;
        if (damaged) {
            f = archived(bytes);
            SafeFiles.clearReadOnly(fx.storedPath(f));
            Files.write(fx.storedPath(f), b("parish_register"));
            ordinarily(() -> fx.scan(fx.services(), "FULL"));
        } else {
            f = missing(bytes);
        }
        Path superseded = fx.storedPath(f);
        UUID id = receiveRepair(f, bytes).operationId();
        locks.clear();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(generation(f.contentId(), 1)).isEqualTo(damaged ? GenerationState.UNRESOLVED : GenerationState.MISSING);
        assertThat(generation(f.contentId(), 2)).isEqualTo(GenerationState.CURRENT);
        assertThat(fx.storedPath(f)).hasBinaryContent(bytes);
        if (damaged) {
            assertThat(superseded).as("left untouched").hasBinaryContent(b("parish_register"));
        }
        assertThat(token(id)).isNull();
        // Planning, creation and publication each lock the operation, then the content.
        assertThat(locks.stream().map(t -> t.stream().map(Acquisition::level).toList())
                .filter(t -> t.contains(Level.L1_CONTENT)).toList())
                .hasSize(3).allSatisfy(t -> assertThat(t).containsExactly(Level.O_OPERATION, Level.L1_CONTENT));
    }

    /** GAS-P4-004: a planned number is never planned again, by the ordinary product or with durable ownership. */
    @Test
    void c9_gen_aPlannedGenerationIsNeverPlannedAgain() throws IOException {
        planThreeTimes(false);
    }

    /** Control: the numbering accepted in Phase 2 plans it again. */
    @Test
    void p004_control_theFormerRulePlansItAgain() throws IOException {
        planThreeTimes(true);
    }

    private void planThreeTimes(boolean formerRule) throws IOException {
        if (formerRule) {
            FormerGenerationRule.install(ds);
        }
        byte[] bytes = b("parish register");
        ArchivalFile f = missing(bytes);
        fx.faults.armSticky(Point.BEFORE_TARGET_CREATE, operation -> {
            throw new SimulatedCrash(Point.BEFORE_TARGET_CREATE);
        });
        UUID[] accepted = new UUID[2];
        ordinarily(() -> {
            for (int i = 0; i < 2; i++) {
                accepted[i] = fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                        new ByteArrayInputStream(bytes)).operationId();
                UUID id = accepted[i];
                assertThatThrownBy(() -> fx.process(id)).isInstanceOf(SimulatedCrash.class);
            }
            return null;
        });
        assertThat(op(accepted[0]).targetGeneration()).isEqualTo(2);
        assertThat(op(accepted[1]).targetGeneration()).isEqualTo(formerRule ? 2 : 3);
        // Whatever becomes of the operation that planned it.
        for (UUID id : accepted) {
            outside("UPDATE gas.file_operation SET state = 'CANCELLED', completed_at = clock_timestamp() WHERE operation_id = :id", id);
        }
        UUID id = receiveRepair(f, bytes).operationId();
        assertThatThrownBy(() -> process(id)).isInstanceOf(SimulatedCrash.class);
        assertThat(op(id).targetGeneration()).isEqualTo(formerRule ? 2 : 4);
    }

    @Test
    void c9_gen_concurrentPlannersGetDifferentGenerations() throws Exception {
        byte[] bytes = b("parish register");
        ArchivalFile f = missing(bytes);
        List<UUID> ids = List.of(receiveRepair(f, bytes).operationId(), receiveRepair(f, bytes).operationId());
        fx.faults.armSticky(Point.BEFORE_TARGET_CREATE, operation -> {
            throw new SimulatedCrash(Point.BEFORE_TARGET_CREATE);
        });
        List<CompletableFuture<Boolean>> planners;
        try (Connection blocker = fx.db.connect(); Statement s = blocker.createStatement()) {
            blocker.setAutoCommit(false);
            s.executeQuery("SELECT 1 FROM gas.file_content WHERE content_id = '" + f.contentId() + "' FOR UPDATE");
            planners = ids.stream().map(id -> CompletableFuture.supplyAsync(() -> process(id))).toList();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            while (sql.sql("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()")
                    .query(Long.class).single() < 2) {
                assertThat(System.nanoTime()).as("both planners wait for the content").isLessThan(deadline);
                Thread.sleep(20);
            }
            blocker.rollback();
        }
        for (CompletableFuture<Boolean> p : planners) {
            assertThatThrownBy(() -> p.get(60, TimeUnit.SECONDS)).hasRootCauseInstanceOf(SimulatedCrash.class);
        }
        assertThat(ids.stream().map(id -> op(id).targetGeneration())).containsExactlyInAnyOrder(2, 3);
    }

    @Test
    void c9_gen_exhaustedNumberingBlocks() throws IOException {
        byte[] bytes = b("parish register");
        ArchivalFile f = missing(bytes);
        UUID last = receiveRepair(f, bytes).operationId();
        outside("UPDATE gas.file_operation SET target_generation = 2147483647 WHERE operation_id = :id", last);
        UUID id = receiveRepair(f, bytes).operationId();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.BLOCKED);
        assertThat(op(id).blockedReason()).isEqualTo(BlockedReason.STATE_UNKNOWN);
        assertThat(op(id).message()).contains("exhausted");
        assertThat(op(id).targetPath()).isNull();
        assertThat(originals()).isEmpty();
        assertThat(token(id)).isNull();
    }

    /** Wh2: what became known about the location, or the plan, between planning and creation. */
    @ParameterizedTest
    @ValueSource(strings = {"unresolved record", "other plan", "destruction"})
    void c9_gen_nothingIsCreatedAtALocationThatIsNoLongerFree(String change) throws IOException {
        byte[] bytes = b("parish register");
        ArchivalFile f = missing(bytes);
        UUID id = receiveRepair(f, bytes).operationId();
        fx.faults.arm(Point.BEFORE_TARGET_CREATE, operation -> {
            switch (change) {
                case "unresolved record" -> fx.preservation().context().unresolved().recordIfAbsent(
                        new UnresolvedObjectRepository.NewEntry(fx.volumeId, op(id).targetPath(), f.contentId(), null, id,
                                UnresolvedObjectRepository.Kind.OPERATION_COPY, null, "synthetic"));
                case "other plan" -> outside("UPDATE gas.file_operation SET target_generation = 9 WHERE operation_id = :id", id);
                default -> assertThat(fx.preservation().context().contents().setState(f.contentId(), ContentState.MISSING,
                        ContentState.DESTROY_PENDING)).isTrue();
            }
        });
        assertThat(process(id)).isTrue();
        if (change.equals("destruction")) {
            assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        } else {
            assertThat(op(id).state()).isEqualTo(OperationState.BLOCKED);
            assertThat(op(id).blockedReason()).isEqualTo(BlockedReason.COLLISION);
        }
        assertThat(op(id).targetCreated()).isFalse();
        assertThat(originals()).isEmpty();
        assertThat(locksOfTransactionWith(Level.L1_CONTENT)).containsExactly(Level.O_OPERATION, Level.L1_CONTENT);
        assertThat(token(id)).isNull();
    }

    /** T-3: retiring the location would change another operation's row, which this transaction has not locked. */
    @Test
    void c9_pre_anotherOperationsClaimIsNotChangedWithoutItsOwnership() throws IOException {
        byte[] bytes = b("parish register");
        ArchivalFile f = missing(bytes);
        String retired = fx.preservation().context().contents().generation(f.contentId(), 1).orElseThrow().storagePath();
        UUID other = ordinarily(() -> fx.receive(fx.editor, "other.tif", b("other"))).operationId();
        // V0015 and V0017 prevent such a claim today; only data older than they are could have one.
        sql.sql("ALTER TABLE gas.file_operation DISABLE TRIGGER USER").update();
        outside("UPDATE gas.file_operation SET target_path = '" + retired + "', target_created = true WHERE operation_id = :id", other);
        sql.sql("ALTER TABLE gas.file_operation ENABLE TRIGGER USER").update();
        UUID id = receiveRepair(f, bytes).operationId();
        assertThatThrownBy(() -> process(id)).isInstanceOfSatisfying(LateOperationException.class,
                e -> assertThat(e.missing()).containsExactly(other));
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTED);
        assertThat(op(other).targetCreated()).isTrue();
        assertThat(generation(f.contentId(), 1)).isEqualTo(GenerationState.CURRENT);
        assertThat(token(id)).as("a known rollback").isNull();
    }

    // ---- lock strength ----------------------------------------------------------------------------------------------------------

    /** A note takes no stronger lock than the operation prefix, so a foreign-key check on the row does not hold it up. */
    @Test
    void c9_lck_aNoteIsNotBlockedByAForeignKeyCheck() throws Exception {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "a.tif", b("a"))).operationId();
        try (Connection c = fx.db.connect(); Statement s = c.createStatement()) {
            c.setAutoCommit(false);
            s.executeQuery("SELECT 1 FROM gas.file_operation WHERE operation_id = '" + id + "' FOR KEY SHARE");
            CompletableFuture.runAsync(() -> fx.preservation().context().operations().note(id, "noted"))
                    .get(20, TimeUnit.SECONDS);
            c.rollback();
        }
        assertThat(fx.preservation().context().operations().events(id)).anySatisfy(e -> assertThat(e.detail()).isEqualTo("noted"));
    }
}
