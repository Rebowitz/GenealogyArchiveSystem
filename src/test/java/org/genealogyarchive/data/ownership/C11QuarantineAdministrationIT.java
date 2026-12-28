package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileContentRepository;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.data.UnresolvedObjectRepository;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.BlockedReason;
import org.genealogyarchive.preservation.ContentState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.GenerationState;
import org.genealogyarchive.preservation.IntegrityScan;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C11: quarantine moves and their settlement, administration, unresolved objects, integrity and the
 * reconciliation of recorded absence over durable ownership, in the isolated assembly. Every failure is an exception raised in
 * place of a call, or a change made by the test itself; no storage fault, process loss or network fault is exercised.
 */
class C11QuarantineAdministrationIT extends IsolatedPreservationHarness {

    private static final String SETTLEMENT = "the settlement of a quarantine move";

    // ---- helpers ----------------------------------------------------------------------------------------------------------------

    private void crash(Point point, Runnable step) {
        fx.faults.crashAt(point);
        ordinarily(() -> assertThatThrownBy(step::run).isInstanceOf(SimulatedCrash.class));
    }

    /** An operation that the ordinary product left with a part of its copy. */
    private UUID withPartialCopy(boolean repair) throws IOException {
        byte[] bytes = large();
        UUID id;
        if (repair) {
            ArchivalFile f = missing(bytes);
            id = ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                    new java.io.ByteArrayInputStream(bytes))).operationId();
        } else {
            id = ordinarily(() -> fx.receive(fx.editor, "large.tif", bytes)).operationId();
        }
        crash(Point.DURING_COPY, () -> fx.process(id));
        assertThat(Files.size(target(id))).isPositive().isLessThan(bytes.length);
        assertThat(op(id).targetCreated()).isTrue();
        return id;
    }

    private QuarantineRepository.Entry entry(UUID id) {
        return fx.preservation().context().quarantine().forOperation(id).getFirst();
    }

    private Path at(String path) {
        return fx.volumeRoot.resolve(path);
    }

    /** Someone else has an open interval on the operation. */
    private EffectInterval hold(UUID id) {
        return ((Acquired) admitted.acquire(id, owner())).interval();
    }

    /**
     * Data as only a database older than V0015 to V0017 could have it, whose triggers prevent it today: the operation claims an
     * object at {@code path}.
     */
    private void claim(UUID id, String path) {
        sql.sql("ALTER TABLE gas.file_operation DISABLE TRIGGER USER").update();
        outside("UPDATE gas.file_operation SET target_path = '" + path + "', target_created = true WHERE operation_id = :id", id);
        sql.sql("ALTER TABLE gas.file_operation ENABLE TRIGGER USER").update();
    }

    /** Finished operations, which nobody works on. */
    private Deque<UUID> finished(int n) {
        Deque<UUID> ids = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            byte[] bytes = b("finished " + i);
            UUID id = ordinarily(() -> fx.receive(fx.editor, "f.tif", bytes)).operationId();
            ordinarily(() -> fx.process(id));
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
            ids.add(id);
        }
        return ids;
    }

    /** Before each transaction named {@code what}, one more of {@code claimants} claims {@code path}. @return the attempts */
    private List<String> claimBefore(String what, Deque<UUID> claimants, Supplier<String> path) {
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = name -> {
            if (name.startsWith(what)) {
                attempts.add(name);
                if (!claimants.isEmpty()) {
                    claim(claimants.poll(), path.get());
                }
            }
        };
        return attempts;
    }

    private ArchivalFile damaged(byte[] bytes) throws IOException {
        ArchivalFile f = archived(bytes);
        overwrite(fx.storedPath(f), b("something else"));
        ordinarily(() -> fx.scan(fx.services(), "FULL"));
        assertThat(contentState(f)).isEqualTo(ContentState.DAMAGED);
        return f;
    }

    private static void overwrite(Path path, byte[] bytes) throws IOException {
        SafeFiles.clearReadOnly(path);
        Files.write(path, bytes);
        SafeFiles.makeReadOnly(path);
    }

    private static void remove(Path path) throws IOException {
        SafeFiles.clearReadOnly(path);
        Files.delete(path);
    }

    private FileContentRepository.Generation first(ArchivalFile f) {
        return fx.preservation().context().contents().generation(f.contentId(), 1).orElseThrow();
    }

    /** The open record of the damaged copy that a repair has superseded. */
    private UnresolvedObjectRepository.Entry superseded(ArchivalFile f, byte[] good) {
        UUID repair = receiveRepair(f, good).operationId();
        assertThat(process(repair)).isTrue();
        return fx.preservation().context().unresolved().openAt(fx.volumeId, first(f).storagePath()).orElseThrow();
    }

    private UnresolvedObjectRepository.Entry record(UnresolvedObjectRepository.Entry u) {
        return fx.preservation().context().unresolved().find(u.unresolvedId()).orElseThrow();
    }

    private int events(UUID id) {
        return fx.preservation().context().operations().events(id).size();
    }

    private String scan(String kind) {
        IntegrityScan scan = isolated.integrity().requestScan(fx.admin, kind);
        isolated.integrity().run(scan.scanId());
        return isolated.integrity().scan(fx.admin, scan.scanId()).message();
    }

    // ---- quarantine: intent, movement, settlement -------------------------------------------------------------------------------

    /** Wa2 and Wh1b: the part is moved, settled and planned anew as one interval, in the contract's lock order. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c11_qua_aPartialCopyIsQuarantinedAndTheCopyPlannedAnew(boolean repair) throws IOException {
        UUID id = withPartialCopy(repair);
        FileOperation before = op(id);
        long part = Files.size(target(id));
        List<UUID> tokens = new ArrayList<>();
        effects.beforeTransaction = what -> tokens.add(token(id));
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(id).targetPath()).isNotEqualTo(before.targetPath());
        if (repair) {
            assertThat(op(id).targetGeneration()).as("a planned number is never planned again").isGreaterThan(before.targetGeneration());
        }
        QuarantineRepository.Entry e = entry(id);
        assertThat(e.state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
        assertThat(Files.size(at(e.quarantinePath()))).isEqualTo(part);
        assertThat(at(before.targetPath())).doesNotExist();
        assertThat(target(id)).hasBinaryContent(large());
        assertThat(tokens).as("one interval throughout").isNotEmpty().doesNotContainNull().containsOnly(tokens.getFirst());
        assertThat(token(id)).isNull();
        assertThat(locks.stream().map(t -> t.stream().map(a -> a.level()).toList()).filter(t -> t.contains(Level.L1_CONTENT)).toList())
                .isNotEmpty().allSatisfy(t -> assertThat(t.getFirst()).isEqualTo(Level.O_OPERATION));
    }

    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"AFTER_QUARANTINE_INTENT", "AFTER_QUARANTINE_MOVE"})
    void c11_qua_anInterruptedMoveIsReconciledFromWhatWasRecorded(Point interrupted) throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        crash(interrupted, () -> fx.process(id));
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        List<Path> flushed = durability(-1);
        assertThat(isolated.recovery().runOnce().failed()).isZero();
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
        assertThat(flushed).as("both ends, whoever moved it").contains(at(entry(id).quarantinePath()).getParent(), at(source).getParent());
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(id)).isNull();
    }

    /** An object at the destination that is not the one recorded shows no move: its existence alone settles nothing. */
    @Test
    void c11_qua_anObjectAtTheDestinationAloneSettlesNothing() throws IOException {
        UUID id = withPartialCopy(false);
        crash(Point.AFTER_QUARANTINE_MOVE, () -> fx.process(id));
        overwrite(at(entry(id).quarantinePath()), b("not the part"));
        isolated.recovery().runOnce();
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).state()).isNotEqualTo(OperationState.COMPLETED);
        assertThat(op(id).targetCreated()).as("still accounted for").isTrue();
        assertThat(at(entry(id).quarantinePath())).hasBinaryContent(b("not the part"));
    }

    /**
     * GAS-P4-004: a settlement that comes late does not end the claim of another unfinished operation at the source. The
     * accepted settlement, as a control, does.
     */
    @ParameterizedTest
    @CsvSource({"AFTER_QUARANTINE_INTENT,true", "AFTER_QUARANTINE_MOVE,true", "AFTER_QUARANTINE_MOVE,false"})
    void c11_clm_anOlderSettlementLeavesANewerClaim(Point interrupted, boolean owned) throws IOException {
        UUID old = withPartialCopy(false);
        String source = op(old).targetPath();
        crash(interrupted, () -> fx.process(old));
        boolean moved = Files.notExists(at(source));
        UUID newer = ordinarily(() -> fx.receive(fx.editor, "b.tif", b("newer"))).operationId();
        outside("UPDATE gas.file_operation SET target_created = false WHERE operation_id = :id", old);
        claim(newer, source);
        if (!owned) {
            ordinarily(() -> fx.process(old));
            assertThat(op(newer).targetCreated()).as("control").isFalse();
            return;
        }
        for (int i = 0; i < 2; i++) {
            ioProblem(old);
            assertThat(op(newer).targetCreated()).isTrue();
            assertThat(entry(old).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(Files.notExists(at(source))).as("nothing moved for it").isEqualTo(moved);
        }
        assertThat(op(old).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(token(old)).isNull();
        assertThat(token(newer)).isNull();
    }

    /** OD-2: an operation found late makes the settlement roll back and begin again with it; the object is moved once. */
    @Test
    void c11_pre_anOperationFoundLateTakesPartInTheNextAttempt() throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        Deque<UUID> claimants = finished(1);
        UUID other = claimants.peek();
        List<String> attempts = claimBefore(SETTLEMENT, claimants, () -> source);
        assertThat(process(id)).isTrue();
        assertThat(attempts).hasSize(2);
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(other).targetCreated()).as("its claim ended with the location").isFalse();
        assertThat(token(other)).isNull();
    }

    @Test
    void c11_pre_aSettlementWhosePopulationKeepsChangingStaysPending() throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        Deque<UUID> claimants = finished(3);
        List<UUID> others = List.copyOf(claimants);
        List<String> attempts = claimBefore(SETTLEMENT, claimants, () -> source);
        ioProblem(id);
        assertThat(attempts).as("no more than three").hasSize(3);
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(others).allSatisfy(o -> {
            assertThat(op(o).targetCreated()).isTrue();
            assertThat(token(o)).isNull();
        });
        assertThat(at(entry(id).quarantinePath())).exists();
        assertThat(token(id)).as("every attempt is a known rollback, and the move is durable").isNull();
        effects.beforeTransaction = what -> { };
        isolated.recovery().runOnce();
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    /** The attempt ends visibly: a note on the operation, whether or not the worker's job reports a failure too. */
    private void ioProblem(UUID id) {
        int before = events(id);
        try {
            assertThat(process(id)).isFalse();
        } catch (RuntimeException e) {
            assertThat(e.getClass().getSimpleName()).isEqualTo("FileOperationFailedException");
        }
        assertThat(events(id)).isGreaterThan(before);
        assertThat(op(id).state()).isNotEqualTo(OperationState.COMPLETED);
    }

    @Test
    void c11_pre_aBusyClaimantIsWaitedFor() throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        UUID other = finished(1).peek();
        claim(other, source);
        EffectInterval held = hold(other);
        List<String> attempts = claimBefore(SETTLEMENT, new ArrayDeque<>(), () -> source);
        ioProblem(id);
        assertThat(attempts).hasSize(1);
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(other).targetCreated()).isTrue();
        assertThat(token(other)).isEqualTo(held.token().interval());
        admitted.release(held);
        isolated.recovery().runOnce();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    /** The state that a repair before V0019 left behind. */
    private UUID withPendingGeneration(ArchivalFile f, byte[] good) {
        UUID repair = ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", good.length,
                new java.io.ByteArrayInputStream(good))).operationId();
        crash(Point.AFTER_COMMIT_BEFORE_CLEANUP, () -> fx.process(repair));
        org.genealogyarchive.data.Transactions.template(fx.ds).executeWithoutResult(s -> {
            sql.sql("UPDATE gas.unresolved_object SET status = 'RESOLVED', resolution = 'NOT_ARCHIVAL', resolution_detail = "
                    + "'synthetic: before V0019', resolved_at = now() WHERE content_id = :c AND status = 'OPEN'")
                    .param("c", f.contentId()).update();
            sql.sql("UPDATE gas.file_content_generation SET state = 'QUARANTINE_PENDING' WHERE content_id = :c AND generation = 1")
                    .param("c", f.contentId()).update();
        });
        assertThat(op(repair).state()).isEqualTo(OperationState.COMMITTED);
        return repair;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c11_leg_aPendingGenerationIsRetired(boolean present) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UUID repair = withPendingGeneration(f, good);
        Path old = at(first(f).storagePath());
        if (!present) {
            remove(old);
        }
        process(repair);
        assertThat(op(repair).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(first(f).state()).isEqualTo(present ? GenerationState.UNRESOLVED : GenerationState.MISSING);
        assertThat(Files.exists(old)).as("nothing was moved without evidence").isEqualTo(present);
        assertThat(fx.preservation().context().unresolved().openAt(fx.volumeId, first(f).storagePath()).isPresent()).isEqualTo(present);
        assertThat(token(repair)).isNull();
    }

    /** A repair's own interval gives no authority over the move of another operation. */
    @Test
    void c11_own_anotherOperationsMoveIsSettledOnlyUnderItsOwnInterval() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UUID repair = withPendingGeneration(f, good);
        remove(at(first(f).storagePath()));
        UUID other = finished(1).peek();
        sql.sql("""
                INSERT INTO gas.quarantine_object (quarantine_id, volume_id, operation_id, content_id, source_path,
                                                   quarantine_path, reason, state)
                VALUES (gen_random_uuid(), :v, :op, :c, :src, 'quarantine/legacy/damaged-g1', 'DAMAGED_GENERATION', 'INTENDED')""")
                .param("v", fx.volumeId).param("op", other).param("c", f.contentId()).param("src", first(f).storagePath()).update();
        EffectInterval held = hold(other);
        for (int i = 0; i < 2; i++) {
            isolated.recovery().runOnce();
            assertThat(entry(other).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(first(f).state()).isEqualTo(GenerationState.QUARANTINE_PENDING);
            assertThat(op(repair).state()).isEqualTo(OperationState.COMMITTED);
        }
        admitted.release(held);
        process(repair);
        assertThat(entry(other).state()).isEqualTo(QuarantineRepository.State.SOURCE_ABSENT);
        assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
        assertThat(op(repair).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(other)).isNull();
    }

    // ---- quarantine durability (GAS-P4-044) ---------------------------------------------------------------------------------------

    /** After the object has moved, the flush of one of the two directories fails. */
    private void failAfterMove(boolean destination, String source) {
        Path from = at(source).getParent();
        effects.beforeDurability = (id, path) -> {
            if (path.equals(destination ? parentInQuarantine() : from) && Files.notExists(at(source))) {
                throw new IOException("synthetic: not durable");
            }
        };
    }

    private Path parentInQuarantine() {
        try (Stream<Path> s = Files.walk(at("quarantine"))) {
            return s.filter(Files::isRegularFile).findFirst().map(Path::getParent).orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * C-1: without both flushes there is no settlement, whether this attempt moved the object or found it moved. The interval is
     * kept, so nothing that later sees the object at its destination can settle it either.
     */
    @ParameterizedTest
    @CsvSource({"true,false", "false,false", "true,true", "false,true"})
    void c11_dur_withoutBothFlushesNothingIsSettled(boolean destination, boolean alreadyMoved) throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        if (alreadyMoved) {
            crash(Point.AFTER_QUARANTINE_MOVE, () -> fx.process(id));
        }
        failAfterMove(destination, source);
        ioProblemOrStop(id);
        assertThat(at(source)).as("moved").doesNotExist();
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).targetPath()).isEqualTo(source);
        assertThat(op(id).targetCreated()).isTrue();
        assertKept(id, token(id));
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
    }

    private void ioProblemOrStop(UUID id) {
        try {
            process(id);
        } catch (RuntimeException e) {
            assertThat(e.getClass().getSimpleName()).isIn("FileOperationFailedException", "EffectRefusedException");
        }
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
    }

    // ---- administration ---------------------------------------------------------------------------------------------------------

    /** An operation that waits for its volume with a complete copy, which the ordinary product left. */
    private UUID waiting() throws IOException {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "k.tif", b("cancel me"))).operationId();
        crash(Point.AFTER_VERIFY_BEFORE_COMMIT, () -> fx.process(id));
        Path away = temp.resolve("away");
        ordinarily(() -> {
            try {
                return fx.servicesWithRoot(away).preservation().processor().process(id, () -> { });
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        return id;
    }

    @Test
    void c11_adm_aCancellationIsRequestedAnyTimeButDoneOnlyWithOwnership() throws IOException {
        UUID id = waiting();
        Path copy = target(id);
        EffectInterval held = hold(id);
        isolated.operations().cancel(fx.admin, id);
        assertThat(count("background_job WHERE kind = 'file.cancel'")).as("the request needs no ownership").isEqualTo(1);
        FileOperation before = op(id);
        int events = events(id);
        assertThatThrownBy(() -> isolated.operations().performCancel(id, "admin1")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("will be retried");
        assertThat(op(id).state()).isEqualTo(before.state());
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(events(id)).isEqualTo(events);
        assertThat(copy).exists();
        assertThat(count("quarantine_object")).isZero();
        assertThat(token(id)).isEqualTo(held.token().interval());

        admitted.release(held);
        assertThat(isolated.operations().performCancel(id, "admin1")).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(op(id).targetCreated()).isFalse();
        assertThat(copy).doesNotExist();
        assertThat(at(op(id).quarantinePath())).hasBinaryContent(b("cancel me"));
        assertThat(staged(id)).doesNotExist();
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(token(id)).isNull();
    }

    /** An administrator does not get past a move that is not known to be durable. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c11_adm_aCancellationWithoutDurabilityIsNotFinished(boolean destination) throws IOException {
        UUID id = waiting();
        failAfterMove(destination, op(id).targetPath());
        assertThatThrownBy(() -> isolated.operations().performCancel(id, "admin1")).isInstanceOf(RuntimeException.class);
        assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(staged(id)).exists();
        UUID token = token(id);
        assertKept(id, token);
        assertThatThrownBy(() -> isolated.operations().performCancel(id, "admin1")).hasMessageContaining("is busy");
        assertThat(token(id)).isEqualTo(token);
    }

    private UUID blocked() {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "r.tif", b("retry me"))).operationId();
        outside("UPDATE gas.file_operation SET state = 'BLOCKED', blocked_reason = 'PROTECTION' WHERE operation_id = :id", id);
        return id;
    }

    @Test
    void c11_adm_aRetryNeedsOwnership() {
        UUID id = blocked();
        EffectInterval held = hold(id);
        int events = events(id);
        assertThatThrownBy(() -> isolated.operations().retry(fx.admin, id)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("Nothing was changed");
        assertThat(op(id).state()).isEqualTo(OperationState.BLOCKED);
        assertThat(events(id)).isEqualTo(events);
        admitted.release(held);
        assertThat(isolated.operations().retry(fx.admin, id).state()).isEqualTo(OperationState.STAGED);
        assertThat(token(id)).isNull();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    /** OD-2: the next attempt looks at the operation again, and finds that a retry now has nothing to put back. */
    @Test
    void c11_adm_aRetryWhoseOperationChangedLooksAgain() {
        UUID id = blocked();
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the retry") && attempts.isEmpty()) {
                outside("UPDATE gas.file_operation SET state = 'WAITING_FOR_VOLUME', blocked_reason = NULL "
                        + "WHERE operation_id = :id", id);
            }
            attempts.add(what);
        };
        assertThat(isolated.operations().retry(fx.admin, id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        assertThat(attempts).hasSize(2);
        assertThat(token(id)).isNull();
    }

    // ---- unresolved objects -----------------------------------------------------------------------------------------------------

    @Test
    void c11_unr_anAttestedObjectIsMovedUnderTheOperationsInterval() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        assertThat(isolated.unresolved().attest(fx.admin, u.unresolvedId(), "inspected").attested()).isTrue();
        assertThat(token(u.operationId())).isNull();
        assertThat(count("background_job WHERE kind = 'file.quarantine-attested'")).isEqualTo(1);
        assertThat(isolated.unresolved().quarantineAttested(u.unresolvedId())).isTrue();
        assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.QUARANTINED);
        assertThat(first(f).state()).isEqualTo(GenerationState.QUARANTINED);
        assertThat(at(entry(u.operationId()).quarantinePath())).hasBinaryContent(b("something else"));
        assertThat(token(u.operationId())).isNull();
    }

    @Test
    void c11_unr_nothingIsDecidedWhileTheOperationIsOwnedElsewhere() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        EffectInterval held = hold(u.operationId());
        int events = events(u.operationId());
        assertThatThrownBy(() -> isolated.unresolved().release(fx.admin, u.unresolvedId(), "not ours"))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("Nothing was changed");
        assertThatThrownBy(() -> isolated.unresolved().attest(fx.admin, u.unresolvedId(), "ours"))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("Nothing was changed");
        assertThat(record(u)).isEqualTo(u);
        admitted.release(held);
        isolated.unresolved().attest(fx.admin, u.unresolvedId(), "ours");

        // An attestation already made is returned without any authority, and changes nothing.
        EffectInterval again = hold(u.operationId());
        int attested = events(u.operationId());
        assertThat(attested).isGreaterThan(events);
        assertThat(isolated.unresolved().attest(fx.admin, u.unresolvedId(), "again")).isEqualTo(record(u));
        assertThatThrownBy(() -> isolated.unresolved().quarantineAttested(u.unresolvedId())).hasMessageContaining("is busy");
        assertThat(events(u.operationId())).isEqualTo(attested);
        assertThat(at(u.path())).exists();
        assertThat(token(u.operationId())).isEqualTo(again.token().interval());
    }

    @Test
    void c11_unr_aReleaseRetiresTheGeneration() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        locks.clear();
        isolated.unresolved().release(fx.admin, u.unresolvedId(), "not ours");
        assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.NOT_ARCHIVAL);
        assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
        assertThat(at(u.path())).as("left where it is").exists();
        assertThat(locksOfTransactionWith(Level.L1_CONTENT)).startsWith(Level.O_OPERATION, Level.L1_CONTENT);
        assertThat(token(u.operationId())).isNull();
        assertThatThrownBy(() -> isolated.unresolved().release(fx.admin, u.unresolvedId(), "again"))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("already resolved");
    }

    @ParameterizedTest
    @CsvSource({"release,1", "release,3", "attest,1", "attest,3"})
    void c11_unr_aDecisionWhosePopulationChangesIsBounded(String decision, int changes) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        List<String> attempts = claimBefore("the " + (decision.equals("release") ? "release" : "attestation"), finished(changes), u::path);
        Supplier<UnresolvedObjectRepository.Entry> decide = () -> decision.equals("release")
                ? isolated.unresolved().release(fx.admin, u.unresolvedId(), "why") : isolated.unresolved().attest(fx.admin, u.unresolvedId(), "why");
        if (changes == 1) {
            UnresolvedObjectRepository.Entry decided = decide.get();
            assertThat(attempts).hasSize(2);
            assertThat(decision.equals("release") ? !decided.open() : decided.attested()).isTrue();
        } else {
            int events = events(u.operationId());
            assertThatThrownBy(decide::get).isInstanceOf(ConflictException.class).hasMessageContaining("Nothing was changed");
            assertThat(attempts).hasSize(3);
            assertThat(record(u)).isEqualTo(u);
            assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
            assertThat(events(u.operationId())).isEqualTo(events);
        }
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).isZero();
    }

    @Test
    void c11_unr_verifiedAbsenceIsRecordedOnlyWithOwnership() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        remove(at(u.path()));
        EffectInterval held = hold(u.operationId());
        scan("QUICK");
        assertThat(record(u)).isEqualTo(u);
        admitted.release(held);
        scan("QUICK");
        assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.ABSENT);
        assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
    }

    // ---- integrity and recorded absence -----------------------------------------------------------------------------------------

    @Test
    void c11_int_scansAndReverificationRecordWhatTheyFind() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = archived(bytes);
        Path stored = fx.storedPath(f);
        assertThat(scan("FULL")).isEqualTo("No problems found.");
        overwrite(stored, b("ledger"));
        scan("FULL");
        assertThat(contentState(f)).isEqualTo(ContentState.DAMAGED);
        remove(stored);
        scan("QUICK");
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        Files.write(stored, bytes);
        SafeFiles.makeReadOnly(stored);
        scan("FULL");
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        SafeFiles.clearReadOnly(stored);
        assertThat(isolated.integrity().reverify(f.contentId(), "admin1")).isTrue();
        assertThat(SafeFiles.isReadOnly(stored)).isTrue();
    }

    /** An open interval of a repair: nothing is changed beside it, not even the protection. */
    @Test
    void c11_int_nothingIsChangedBesideAnOpenRepair() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = damaged(bytes);
        Path stored = fx.storedPath(f);
        UUID repair = receiveRepair(f, bytes).operationId();
        EffectInterval held = hold(repair);
        SafeFiles.clearReadOnly(stored);
        Files.write(stored, bytes);
        assertThatThrownBy(() -> isolated.integrity().reverify(f.contentId(), "admin1")).isInstanceOf(RefusedException.class);
        assertThat(SafeFiles.isReadOnly(stored)).isFalse();
        assertThat(contentState(f)).isEqualTo(ContentState.DAMAGED);
        Files.delete(stored);
        assertThat(scan("QUICK")).contains("not decided because of other work");
        assertThat(contentState(f)).isEqualTo(ContentState.DAMAGED);
        assertThat(token(repair)).isEqualTo(held.token().interval());
        admitted.release(held);
        scan("QUICK");
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        assertThat(token(repair)).isNull();
    }

    /** A repair received after the look at the content takes part in the next attempt. */
    @Test
    void c11_int_aRepairFoundLateTakesPart() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = damaged(bytes);
        overwrite(fx.storedPath(f), bytes);
        List<UUID> repairs = new ArrayList<>();
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the re-verification")) {
                attempts.add(what);
                if (repairs.isEmpty()) {
                    repairs.add(ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                            new java.io.ByteArrayInputStream(bytes))).operationId());
                }
            }
        };
        assertThat(isolated.integrity().reverify(f.contentId(), "admin1")).isTrue();
        assertThat(attempts).hasSize(2);
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(token(repairs.getFirst())).isNull();
    }

    /** F5-3: a destruction requested, or a change of the object, after the look at it. Destruction itself is Group 4. */
    @ParameterizedTest
    @ValueSource(strings = {"destruction", "object"})
    void c11_int_whatChangedSinceTheExaminationIsNotOverwritten(String change) throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = archived(bytes);
        Path stored = fx.storedPath(f);
        SafeFiles.clearReadOnly(stored);
        effects.beforeTransaction = what -> {
            if (!what.startsWith("the re-verification")) {
                return;
            }
            if (change.equals("destruction")) {
                ordinarily(() -> {
                    ArchivalFile deleted = fx.preservation().files().delete(fx.admin, f.fileId(), f.version(), "test");
                    return fx.preservation().files().destroy(fx.admin, f.fileId(), deleted.version(), "test", null);
                });
            } else {
                try {
                    Files.write(stored, b("another object"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        assertThatThrownBy(() -> isolated.integrity().reverify(f.contentId(), "admin1")).isInstanceOf(RefusedException.class);
        assertThat(SafeFiles.isReadOnly(stored)).isFalse();
        assertThat(contentState(f)).isEqualTo(change.equals("object") ? ContentState.ACTIVE : ContentState.DESTROY_PENDING);
        assertThat(count("file_content WHERE last_verified_at IS NOT NULL AND last_verified_at > created_at + interval '1 hour'")).isZero();
    }

    @Test
    void c11_rec_recordedAbsenceIsReconciledUnlessARepairIsOpen() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        UUID repair = receiveRepair(f, bytes).operationId();
        sql.sql("UPDATE gas.file_content SET state = 'ACTIVE' WHERE content_id = :c").param("c", f.contentId()).update();
        EffectInterval held = hold(repair);
        isolated.recovery().runOnce();
        assertThat(contentState(f)).as("the finding stays open").isEqualTo(ContentState.ACTIVE);
        admitted.release(held);
        List<ContentState> found = new ArrayList<>();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, id -> found.add(contentState(f)));
        isolated.recovery().runOnce();
        assertThat(found).as("recorded before the repair is published, which needs it").containsExactly(ContentState.MISSING);
        assertThat(op(repair).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(generation(f.contentId(), 1)).isEqualTo(GenerationState.MISSING);
    }

    /** F5-3: the finding is resolved by a verification after recovery read it; the content's state alone does not show that. */
    @Test
    void c11_rec_absenceThatWasResolvedMeanwhileIsNotRecorded() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        sql.sql("UPDATE gas.file_content SET state = 'ACTIVE' WHERE content_id = :c").param("c", f.contentId()).update();
        Files.write(fx.storedPath(f), bytes);
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the recorded absence")) {
                attempts.add(what);
                assertThat(ordinarily(() -> fx.preservation().integrity().reverify(f.contentId(), "admin1")).booleanValue()).isTrue();
            }
        };
        isolated.recovery().runOnce();
        assertThat(attempts).hasSize(1);
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
    }

    // ---- evidence after a rollback (finding 86-01) --------------------------------------------------------------------------------

    private static final String CLOSING = "the closing of unresolved object";
    private static final String RETIREMENT = "the retirement of a generation";

    private interface Step {
        void run() throws IOException;
    }

    /**
     * The first transaction named {@code what} finds that {@code late} claims {@code path} too, and rolls back. {@code change}
     * happens before transaction {@code when}: 1, so that the next attempt can see it when it begins; 2, so that only a look
     * under the locks of that attempt can. @return the transactions
     */
    private List<String> lateMember(String what, UUID late, String path, int when, Step change) {
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = name -> {
            if (!name.startsWith(what)) {
                return;
            }
            attempts.add(name);
            if (attempts.size() == 1) {
                claim(late, path);
            }
            if (attempts.size() == when) {
                try {
                    change.run();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        return attempts;
    }

    /** Neither the volume's marker nor anything else shows any more that this is the volume. */
    private void loseVolume() {
        fx.faults.vanish(fx.volumeRoot.resolve(org.genealogyarchive.files.VolumeMarker.FILE_NAME));
    }

    private List<String> details(UUID id) {
        return fx.preservation().context().operations().events(id).stream().map(e -> e.detail() == null ? "" : e.detail()).toList();
    }

    /** Every object that is moved into quarantine, or tried to be. */
    private List<Path> moves() {
        List<Path> moves = new ArrayList<>();
        effects.beforeStorage = (operation, subject) -> {
            if (at("quarantine").equals(subject.getParent())) {
                moves.add(subject);
            }
        };
        return moves;
    }

    private static String sha256(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A. Absence is established again: a record is not closed over an object that is back, or a volume that is not there. */
    @ParameterizedTest
    @CsvSource({"reappears,1", "reappears,2", "unreadable,1", "unreadable,2", "volume,1", "volume,2"})
    void a87_86_01_aRecordIsNotClosedOnAbsenceSeenBeforeARollback(String change, int when) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        UUID late = finished(1).peek();
        remove(at(u.path()));
        List<String> attempts = lateMember(CLOSING, late, u.path(), when, () -> {
            switch (change) {
                case "reappears" -> Files.write(at(u.path()), b("it is back"));
                case "unreadable" -> fx.faults.denyAccess(at(u.path()));
                default -> loseVolume();
            }
        });
        scan("QUICK");
        assertThat(record(u)).as("open, as it was").isEqualTo(u);
        assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
        assertThat(op(late).targetCreated()).as("no claim ended").isTrue();
        assertThat(attempts).hasSize(when);
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).isZero();

        effects.beforeTransaction = what -> { };
        fx.faults.clear();
        if (change.equals("reappears")) {
            assertThat(at(u.path())).hasBinaryContent(b("it is back"));
            scan("QUICK");
            assertThat(record(u)).isEqualTo(u);
            Files.delete(at(u.path()));
        }
        scan("QUICK");
        assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.ABSENT);
        assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void a87_86_01_anUnchangedAbsenceIsRecordedWithinThreeAttempts(int conflicts) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        remove(at(u.path()));
        List<String> attempts = claimBefore(CLOSING, finished(conflicts), u::path);
        scan("QUICK");
        assertThat(attempts).hasSize(conflicts == 1 ? 2 : 3);
        if (conflicts == 1) {
            assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.ABSENT);
            assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
        } else {
            assertThat(record(u)).isEqualTo(u);
            assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
        }
    }

    /**
     * B. The move was made and verified, and its settlement rolled back. What is then found at either end decides, not what was
     * verified before; and the object is not moved a second time.
     */
    @ParameterizedTest
    @CsvSource({"source,1", "source,2", "replaced,1", "replaced,2", "same size and time,1", "gone,1", "gone,2", "unreadable,1",
            "unreadable,2", "volume,1", "volume,2"})
    void a87_86_01_aMoveIsNotSettledOnWhatWasSeenBeforeARollback(String change, int when) throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        UUID late = finished(1).peek();
        List<Path> moves = moves();
        List<String> attempts = lateMember(SETTLEMENT, late, source, when, () -> {
            Path moved = at(entry(id).quarantinePath());
            switch (change) {
                case "source" -> Files.write(at(source), b("it is back"));
                case "replaced" -> overwrite(moved, b("another object"));
                case "same size and time" -> {
                    var time = Files.getLastModifiedTime(moved);
                    SafeFiles.clearReadOnly(moved);
                    Files.write(moved, new byte[(int) Files.size(moved)]);
                    Files.setLastModifiedTime(moved, time);
                }
                case "gone" -> remove(moved);
                case "unreadable" -> fx.faults.denyAccess(moved);
                default -> loseVolume();
            }
        });
        ioProblem(id);
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(op(id).targetPath()).as("not planned anew").isEqualTo(source);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(op(late).targetCreated()).isTrue();
        assertThat(attempts).hasSize(when);
        assertThat(moves).containsExactly(at(entry(id).quarantinePath()));
        assertThat(details(id)).anyMatch(d -> d.contains("the object was moved from " + source) && d.contains("is not settled"))
                .noneMatch(d -> d.contains("nothing was moved") || d.contains("moved nothing"));
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).as("known rollbacks, durable move").isZero();

        effects.beforeTransaction = what -> { };
        fx.faults.clear();
        if (change.equals("gone")) {
            return;
        }
        if (change.equals("source")) {
            isolated.recovery().runOnce();
            assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(at(source)).hasBinaryContent(b("it is back"));
            assertThat(op(id).state()).as("both ends are occupied").isEqualTo(OperationState.BLOCKED);
            assertThat(op(id).message()).contains("This attempt moved nothing");
            Files.delete(at(source));
        }
        isolated.recovery().runOnce();
        boolean replaced = change.equals("replaced") || change.startsWith("same");
        assertThat(entry(id).state()).isEqualTo(replaced ? QuarantineRepository.State.INTENDED : QuarantineRepository.State.QUARANTINED);
        assertThat(op(id).state() == OperationState.COMPLETED).isEqualTo(!replaced && !change.equals("source"));
        assertThat(moves).as("moved once").hasSize(1);
    }

    /** B, for an attested object: its unresolved record and generation stay as they are too. */
    @ParameterizedTest
    @CsvSource({"none,2", "source,1", "source,2", "replaced,1", "replaced,2", "gone,1", "gone,2"})
    void a87_86_01_anAttestedMoveResolvesItsRecordOnlyOnCurrentEvidence(String change, int when) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        UnresolvedObjectRepository.Entry attested = isolated.unresolved().attest(fx.admin, u.unresolvedId(), "inspected");
        UUID late = finished(1).peek();
        List<Path> moves = moves();
        List<String> attempts = lateMember(SETTLEMENT, late, u.path(), when, () -> {
            Path moved = at(entry(u.operationId()).quarantinePath());
            switch (change) {
                case "source" -> Files.write(at(u.path()), b("it is back"));
                case "replaced" -> overwrite(moved, b("another object"));
                case "gone" -> remove(moved);
                default -> { }
            }
        });
        if (change.equals("none")) {
            assertThat(isolated.unresolved().quarantineAttested(u.unresolvedId())).isTrue();
            assertThat(attempts).hasSize(2);
            assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.QUARANTINED);
            assertThat(first(f).state()).isEqualTo(GenerationState.QUARANTINED);
            assertThat(op(late).targetCreated()).isFalse();
        } else {
            assertThatThrownBy(() -> isolated.unresolved().quarantineAttested(u.unresolvedId())).isInstanceOf(IllegalStateException.class);
            assertThat(attempts).hasSize(when);
            assertThat(record(u)).isEqualTo(attested);
            assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
            assertThat(entry(u.operationId()).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(op(late).targetCreated()).isTrue();
            assertThat(details(u.operationId())).anyMatch(d -> d.contains("is not finished") && d.contains("was moved from " + u.path()))
                    .noneMatch(d -> d.contains("could not be moved"));
        }
        assertThat(moves).hasSize(1);
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).isZero();
    }

    /** B, where nothing was found at either end: that too must still be so. */
    @ParameterizedTest
    @CsvSource({"none,2", "source,1", "source,2", "destination,1", "destination,2", "volume,1", "volume,2"})
    void a87_86_01_absenceAtBothEndsIsEstablishedAgain(String change, int when) throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        crash(Point.AFTER_QUARANTINE_INTENT, () -> fx.process(id));
        remove(at(source));
        UUID late = finished(1).peek();
        List<Path> moves = moves();
        List<String> attempts = lateMember(SETTLEMENT, late, source, when, () -> {
            switch (change) {
                case "source" -> Files.write(at(source), b("it is back"));
                case "destination" -> Files.write(at(entry(id).quarantinePath()), b("it is here"));
                case "volume" -> loseVolume();
                default -> { }
            }
        });
        if (change.equals("none")) {
            assertThat(process(id)).isTrue();
            assertThat(attempts).hasSize(2);
            assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.SOURCE_ABSENT);
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        } else {
            ioProblem(id);
            assertThat(attempts).hasSize(when);
            assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(op(id).targetCreated()).isTrue();
            assertThat(op(late).targetCreated()).isTrue();
            assertThat(details(id)).anyMatch(d -> d.contains("this attempt moved nothing"))
                    .noneMatch(d -> d.contains("the object was moved from"));
        }
        assertThat(moves).isEmpty();
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).isZero();
    }

    /**
     * C. A pending generation is retired by what is there now. A change that the next attempt sees decides it; one that it can
     * only see under its locks leaves the generation pending for the next pass.
     */
    @ParameterizedTest
    @CsvSource({"none,2", "reappears,1", "reappears,2", "gone,1", "gone,2", "replaced,1", "replaced,2", "volume,1", "volume,2"})
    void a87_86_01_aPendingGenerationIsRetiredByWhatIsThereNow(String change, int when) throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UUID repair = withPendingGeneration(f, good);
        Path old = at(first(f).storagePath());
        if (change.equals("reappears")) {
            remove(old);
        }
        UUID late = finished(1).peek();
        List<String> attempts = lateMember(RETIREMENT, late, first(f).storagePath(), when, () -> {
            switch (change) {
                case "reappears" -> Files.write(old, b("it is back"));
                case "gone" -> remove(old);
                case "replaced" -> overwrite(old, b("another object"));
                case "volume" -> loseVolume();
                default -> { }
            }
        });
        process(repair);
        boolean pending = change.equals("volume") || !change.equals("none") && when == 2;
        assertThat(attempts).hasSize(change.equals("volume") ? when : 2);
        if (pending) {
            assertThat(first(f).state()).isEqualTo(GenerationState.QUARANTINE_PENDING);
            assertThat(op(repair).state()).isEqualTo(OperationState.COMMITTED);
            assertThat(op(late).targetCreated()).isTrue();
            assertThat(fx.preservation().context().unresolved().openAt(fx.volumeId, first(f).storagePath())).isEmpty();
            effects.beforeTransaction = what -> { };
            fx.faults.clear();
            process(repair);
        }
        assertThat(op(repair).state()).isEqualTo(OperationState.COMPLETED);
        var open = fx.preservation().context().unresolved().openAt(fx.volumeId, first(f).storagePath());
        if (change.equals("gone")) {
            assertThat(first(f).state()).isEqualTo(GenerationState.MISSING);
            assertThat(open).isEmpty();
        } else {
            assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
            assertThat(open.orElseThrow().observedSha256()).as("the object that is there").isEqualTo(sha256(Files.readAllBytes(old)));
        }
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL")).isZero();
    }

    @Test
    void a87_86_01_aRetirementWhosePopulationKeepsChangingStaysPending() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UUID repair = withPendingGeneration(f, good);
        List<String> attempts = claimBefore(RETIREMENT, finished(3), () -> first(f).storagePath());
        process(repair);
        assertThat(attempts).hasSize(3);
        assertThat(first(f).state()).isEqualTo(GenerationState.QUARANTINE_PENDING);
        assertThat(op(repair).state()).isEqualTo(OperationState.COMMITTED);
        assertThat(details(repair)).anyMatch(d -> d.contains("could not be retired yet"));
        assertThat(token(repair)).isNull();
    }

    /** The next attempt flushes again what it sees again. If that fails, the interval is kept (contract s.5.5 C-1). */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a87_86_01_aFailedFlushAfterARollbackKeepsTheInterval(boolean destination) throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        UUID late = finished(1).peek();
        List<Path> moves = moves();
        List<String> attempts = lateMember(SETTLEMENT, late, source, 1, () -> failAfterMove(destination, source));
        ioProblem(id);
        assertThat(attempts).hasSize(1);
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(details(id)).anyMatch(d -> d.contains("the object was moved from " + source));
        effects.beforeTransaction = what -> { };
        assertKept(id, token(id));
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(token(late)).isNull();
        assertThat(moves).hasSize(1);
    }

    /** An unknown COMMIT is no rollback: there is no other attempt, and nobody gets in. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a87_86_01_anUnknownSettlementIsNotRepeated(boolean committed) throws IOException {
        UUID id = withPartialCopy(false);
        List<Path> moves = moves();
        List<String> attempts = new ArrayList<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith(SETTLEMENT)) {
                attempts.add(what);
                loseNextCommitReply(committed);
            }
        };
        assertThatThrownBy(() -> process(id)).isInstanceOf(EffectOutcomeUnknownException.class);
        assertThat(attempts).hasSize(1);
        QuarantineRepository.State state = committed ? QuarantineRepository.State.QUARANTINED : QuarantineRepository.State.INTENDED;
        assertThat(entry(id).state()).isEqualTo(state);
        effects.beforeTransaction = what -> { };
        assertKept(id, token(id));
        assertThat(entry(id).state()).isEqualTo(state);
        assertThat(moves).hasSize(1);
    }

    /** A cancellation that finds the object moved, and cannot make that durable, says so. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a87_86_01_aCancellationAfterAMoveDoesNotSayThatNothingWasMoved(boolean destination) throws IOException {
        UUID id = waiting();
        String source = op(id).targetPath();
        crash(Point.AFTER_QUARANTINE_MOVE, () -> fx.preservation().operations().performCancel(id, "admin1"));
        assertThat(at(source)).doesNotExist();
        failAfterMove(destination, source);
        assertThatThrownBy(() -> isolated.operations().performCancel(id, "admin1")).isInstanceOf(IllegalStateException.class);
        assertThat(details(id)).anyMatch(d -> d.contains("could not be settled") && d.contains("the object was moved from " + source))
                .noneMatch(d -> d.contains("nothing was moved") || d.contains("moved nothing") || d.contains("not establish"));
        assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
        assertKept(id, token(id));
    }

    /** Whether a move that did not return happened is not known, and neither is claimed. */
    @Test
    void a87_86_01_aMoveThatDidNotReturnIsReportedAsNotEstablished() throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        effects.beforeStorage = (operation, subject) -> {
            if (at("quarantine").equals(subject.getParent())) {
                throw new IOException("synthetic: the move did not return");
            }
        };
        ioProblem(id);
        assertThat(details(id)).anyMatch(d -> d.contains("whether the object was moved from " + source) && d.contains("is not established"));
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        effects.beforeStorage = (operation, subject) -> { };
        assertKept(id, token(id));
    }

    /** An object swapped in before the rename that cannot be put back is neither "not moved" nor "returned". */
    @Test
    void a87_86_01_anObjectThatCouldNotBeReturnedIsReportedAsSuch() throws IOException {
        UUID id = withPartialCopy(false);
        String source = op(id).targetPath();
        fx.faults.arm(Point.BEFORE_QUARANTINE_RENAME, operation -> Files.write(at(source), b("swapped in")));
        effects.beforeStorage = (operation, subject) -> {
            if (subject.equals(at(source))) {
                throw new IOException("synthetic: the return did not return");
            }
        };
        ioProblem(id);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(details(id)).anyMatch(d -> d.contains("its return is not established"))
                .noneMatch(d -> d.contains("was not moved") || d.contains("it was returned"));
        assertThat(at(entry(id).quarantinePath())).hasBinaryContent(b("swapped in"));
        assertThat(entry(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        effects.beforeStorage = (operation, subject) -> { };
        assertKept(id, token(id));
    }

    /** The ordinary product has no such rollback, but shares the code: what is there is looked at again in the transaction. */
    @Test
    void a87_86_01_theOrdinaryProductDoesNotCloseARecordOverAnObjectThatIsBack() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = damaged(good);
        UnresolvedObjectRepository.Entry u = superseded(f, good);
        remove(at(u.path()));
        fx.faults.arm(Point.BEFORE_ABSENCE_RECORDED, id -> Files.write(at(u.path()), b("it is back")));
        ordinarily(() -> fx.scan(fx.services(), "QUICK"));
        assertThat(record(u)).isEqualTo(u);
        assertThat(first(f).state()).isEqualTo(GenerationState.UNRESOLVED);
        remove(at(u.path()));
        ordinarily(() -> fx.scan(fx.services(), "QUICK"));
        assertThat(record(u).resolution()).isEqualTo(UnresolvedObjectRepository.Resolution.ABSENT);
    }

    // ---- superseded repairs (GAS-P4-042) ----------------------------------------------------------------------------------------

    /**
     * A repair that stopped just before its commit. Its first copy was interrupted and planned anew, so another repair does not
     * plan the same generation, which the accepted planner otherwise gives to both (GAS-P4-004).
     */
    private UUID verifiedRepair(ArchivalFile f, byte[] bytes) {
        UUID id = ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                new java.io.ByteArrayInputStream(bytes))).operationId();
        crash(Point.DURING_COPY, () -> fx.process(id));
        crash(Point.AFTER_VERIFY_BEFORE_COMMIT, () -> fx.process(id));
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTED);
        return id;
    }

    /** The owner's decision, in the isolated assembly and in the ordinary product. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void c11_042_aSupersededRepairIsBlockedWithItsClaimUntilItIsCancelled(boolean owned) throws IOException {
        byte[] bytes = large();
        ArchivalFile f = missing(bytes);
        UUID late = verifiedRepair(f, bytes);
        UUID other = ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                new java.io.ByteArrayInputStream(bytes))).operationId();
        ordinarily(() -> fx.process(other));
        assertThat(op(other).state()).isEqualTo(OperationState.COMPLETED);
        Path copy = target(late);
        Path original = fx.storedPath(f);
        assertThat(copy).isNotEqualTo(original);
        for (int i = 0; i < 2; i++) {
            if (owned) {
                process(late);
            } else {
                ordinarily(() -> fx.process(late));
            }
            assertThat(op(late).state()).isEqualTo(OperationState.BLOCKED);
            assertThat(op(late).blockedReason()).isEqualTo(BlockedReason.STATE_UNKNOWN);
            assertThat(op(late).message()).contains(other.toString(), op(late).targetPath(), "Cancel");
            assertThat(op(late).targetCreated()).as("still accounted for").isTrue();
            assertThat(copy).hasBinaryContent(bytes);
        }
        assertThat(token(late)).isNull();
        var admin = owned ? isolated.operations() : fx.preservation().operations();
        boolean cancelled = owned ? cancel(admin, late) : ordinarily(() -> cancel(admin, late));
        assertThat(cancelled).isTrue();
        assertThat(op(late).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(op(late).targetCreated()).isFalse();
        assertThat(copy).doesNotExist();
        assertThat(at(op(late).quarantinePath())).hasBinaryContent(bytes);
        assertThat(original).hasBinaryContent(bytes);
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(op(other).state()).isEqualTo(OperationState.COMPLETED);
    }

    private boolean cancel(org.genealogyarchive.preservation.OperationAdminService admin, UUID id) {
        admin.cancel(fx.admin, id);
        return admin.performCancel(id, "admin1");
    }

    /** Content that is healthy again for another reason proves no completed repair: the operation is not blocked as superseded. */
    @Test
    void c11_042_onlyACompletedRepairSupersedes() throws IOException {
        byte[] bytes = large();
        ArchivalFile f = missing(bytes);
        UUID late = verifiedRepair(f, bytes);
        Files.write(fx.storedPath(f), bytes);
        SafeFiles.makeReadOnly(fx.storedPath(f));
        scan("FULL");
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        process(late);
        assertThat(op(late).state()).isEqualTo(OperationState.PROMOTED);
        assertThat(op(late).targetCreated()).isTrue();
    }
}
