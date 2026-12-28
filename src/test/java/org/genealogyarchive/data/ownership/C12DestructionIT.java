package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.data.UnresolvedObjectRepository;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.data.ownership.EffectTransactions.NotCommittedException;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.ContentState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileLifecycle;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.GenerationState;
import org.genealogyarchive.preservation.OperationEffects.RefusedException;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.service.RuleViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C12: the intent, the removal and the recovery of a destruction under durable ownership (contract s.5.4.2,
 * s.5.8), with the operations of others on the same content.
 */
class C12DestructionIT extends C12Harness {

    // ---- helpers ----------------------------------------------------------------------------------------------------------------

    private ArchivalFile deleted(ArchivalFile f) {
        return ordinarily(() -> fx.preservation().files().delete(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "test"));
    }

    private FileOperation destroy(ArchivalFile f) {
        return destroy(isolated, f);
    }

    private FileOperation destroy(IsolatedPreservation by, ArchivalFile f) {
        return by.files().destroy(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "uploaded in error", null);
    }

    /** An archived original whose destruction was requested, and not begun. */
    private UUID requested(ArchivalFile f) {
        deleted(f);
        UUID id = destroy(f).operationId();
        assertThat(op(id).state()).isEqualTo(OperationState.CLEANUP_PENDING);
        assertThat(token(id)).isNull();
        return id;
    }

    private boolean remove(UUID destruction) {
        return isolated.destruction().process(destruction);
    }

    private void assertNothingRequested(ArchivalFile f, long operations) {
        assertThat(count("file_operation")).isEqualTo(operations);
        assertThat(fx.file(f.fileId()).lifecycle()).isEqualTo(FileLifecycle.DELETED);
        assertThat(contentState(f)).isNotIn(ContentState.DESTROY_PENDING, ContentState.DESTROYED);
        assertThat(count("background_job WHERE kind = 'file.destroy'")).isZero();
    }

    private void assertNothingRemoved(ArchivalFile f, UUID destruction, Path stored) {
        assertThat(op(destruction).state()).isIn(OperationState.CLEANUP_PENDING, OperationState.CLEANUP_INCOMPLETE);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(stored).exists();
        assertThat(generation(f.contentId(), 1)).isEqualTo(GenerationState.CURRENT);
    }

    private void assertDestroyed(ArchivalFile f, UUID destruction) throws IOException {
        FileOperation op = op(destruction);
        assertThat(op.state()).as(op.message()).isEqualTo(OperationState.COMPLETED);
        assertThat(op.outcome()).isEqualTo("BYTES_REMOVED");
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROYED);
        assertThat(originals()).isEmpty();
        assertThat(sql.sql("SELECT count(*) FROM gas.file_operation WHERE effect_interval_id IS NOT NULL").query(Long.class).single())
                .as("every interval ended").isZero();
        assertThat(sql.sql("SELECT count(*) FROM gas.file_operation WHERE target_created").query(Long.class).single()).isZero();
        assertThat(fx.file(f.fileId()).lifecycle()).isEqualTo(FileLifecycle.DESTROYED);
    }

    private UUID stagedRepair(ArchivalFile f, byte[] bytes) {
        return ordinarily(() -> fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length,
                new ByteArrayInputStream(bytes))).operationId();
    }

    private UUID ingestOf(ArchivalFile f) {
        return fx.preservation().context().operations().writersOfContent(f.contentId()).getFirst().operationId();
    }

    private List<Acquisition> lastTransactionWith(Level level) {
        return locks.stream().filter(t -> t.stream().anyMatch(a -> a.level() == level)).reduce((x, y) -> y).orElseThrow();
    }

    private static List<UUID> operationsOf(List<Acquisition> transaction) {
        return transaction.stream().filter(a -> a.level() == Level.O_OPERATION).map(Acquisition::id).toList();
    }

    // ---- the intent -------------------------------------------------------------------------------------------------------------

    @Test
    void c12_int_theIntentAndItsOperationAreOwnedFromTheStart() throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        deleted(f);
        // Only in the inserting transaction can the row be seen without a token.
        sql.sql("CREATE TABLE gas.c12_destroy (operation_id uuid, owned boolean)").update();
        sql.sql("CREATE FUNCTION gas.c12_seen() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN "
                + "INSERT INTO gas.c12_destroy SELECT operation_id, effect_interval_id IS NOT NULL FROM gas.file_operation "
                + "WHERE operation_id = NEW.operation_id; RETURN NULL; END $$").update();
        sql.sql("CREATE CONSTRAINT TRIGGER c12_seen AFTER INSERT ON gas.file_operation DEFERRABLE INITIALLY DEFERRED "
                + "FOR EACH ROW EXECUTE FUNCTION gas.c12_seen()").update();
        FileOperation op = destroy(f);
        assertThat(sql.sql("SELECT owned FROM gas.c12_destroy WHERE operation_id = :id").param("id", op.operationId())
                .query(Boolean.class).list()).as("at its COMMIT").containsExactly(true);
        assertThat(token(op.operationId())).as("given up, so that a worker can take it").isNull();
        assertThat(count("background_job WHERE kind = 'file.destroy'")).isEqualTo(1);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(fx.file(f.fileId()).destructionReason()).isEqualTo("uploaded in error");
        assertThat(stored).exists();
        assertThat(locksOfTransactionWith(Level.L1_FILE)).as("no existing operation is concerned")
                .containsExactly(Level.L1_FILE, Level.L1_CONTENT);

        List<Path> flushed = durability(-1);
        assertThat(remove(op.operationId())).isTrue();
        assertDestroyed(f, op.operationId());
        assertThat(flushed).contains(stored.getParent());
        assertThat(generation(f.contentId(), 1)).isEqualTo(GenerationState.DESTROYED);
        assertThat(locks).filteredOn(t -> !operationsOf(t).isEmpty()).allSatisfy(t -> assertThat(t.getFirst().level())
                .isEqualTo(Level.O_OPERATION));
        assertThat(operationsOf(lastTransactionWith(Level.L1_CONTENT))).containsExactlyInAnyOrder(op.operationId(), ingestOf(f));
    }

    @Test
    void c12_int_sharedContentIsKept() throws IOException {
        ArchivalFile f = archived(b("shared"));
        ArchivalFile g = archived(b("shared"));
        assertThat(g.contentId()).isEqualTo(f.contentId());
        Path stored = fx.storedPath(f);
        deleted(f);
        FileOperation op = destroy(f);
        assertThat(op.state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(op.operationId())).isNull();
        assertThat(stored).exists();
        assertThat(contentState(g)).isEqualTo(ContentState.ACTIVE);
        UUID last = requested(g);
        assertThat(remove(last)).isTrue();
        assertDestroyed(g, last);
    }

    /** Several repairs take part, are locked first and in order, and end with the intent, with their uploads. */
    @Test
    void c12_int_unfinishedRepairsTakePartAndEndWithIt() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        List<UUID> repairs = List.of(stagedRepair(f, bytes), stagedRepair(f, bytes), stagedRepair(f, bytes));
        deleted(f);
        FileOperation op = destroy(f);
        List<Acquisition> intent = lastTransactionWith(Level.L1_FILE);
        assertThat(operationsOf(intent)).containsExactlyElementsOf(LockSequence.ordered(repairs));
        assertThat(intent.stream().map(Acquisition::level).distinct()).containsExactly(Level.O_OPERATION, Level.L1_FILE, Level.L1_CONTENT);
        for (UUID repair : repairs) {
            assertThat(op(repair).state()).isEqualTo(OperationState.CANCELLED);
            assertThat(op(repair).message()).contains(op.operationId().toString());
            assertThat(staged(repair)).doesNotExist();
            assertThat(op(repair).stagingCleaned()).isTrue();
            assertThat(token(repair)).isNull();
        }
        assertThat(remove(op.operationId())).isTrue();
        assertDestroyed(f, op.operationId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SAME", "REFUSE", "unsettled storage"})
    void c12_int_aRepairThatMayBeWritingRefusesTheRequest(String former) throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        UUID free = stagedRepair(f, bytes);
        UUID repair = stagedRepair(f, bytes);
        UUID old = abandoned(repair);
        deleted(f);
        long operations = count("file_operation");
        formerProcess = former.startsWith("un") ? FormerProcess.ABSENT : FormerProcess.valueOf(former);
        storageSettled = !former.startsWith("un");
        assertThatThrownBy(() -> destroy(f)).isInstanceOf(RuleViolationException.class).hasMessageContaining("Try again")
                .hasMessageContaining(repair.toString());
        assertNothingRequested(f, operations);
        assertThat(token(repair)).isEqualTo(old);
        assertThat(token(free)).as("given up again").isNull();
        assertThat(op(free).state()).isEqualTo(OperationState.STAGED);

        formerProcess = FormerProcess.ABSENT;
        storageSettled = true;
        FileOperation op = destroy(f);
        assertThat(op(repair).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(reclaims(repair)).hasSize(1);
        assertThat(token(repair)).isNull();
        assertThat(remove(op.operationId())).isTrue();
        assertDestroyed(f, op.operationId());
    }

    @Test
    void c12_int_aRepairThatAppearsLateRefusesTheRequest() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        deleted(f);
        AtomicReference<UUID> late = new AtomicReference<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the destruction of File")) {
                late.set(stagedRepair(f, bytes));
            }
        };
        assertThatThrownBy(() -> destroy(f)).isInstanceOf(RuleViolationException.class).hasMessageContaining("started just now");
        assertNothingRequested(f, count("file_operation"));
        assertThat(op(late.get()).state()).isEqualTo(OperationState.STAGED);
    }

    @Test
    void c12_int_aRejectedIntentLeavesNothing() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        UUID repair = stagedRepair(f, bytes);
        deleted(f);
        long operations = count("file_operation");
        rejectAtCommit("NEW.state = 'CANCELLED'");
        assertThatThrownBy(() -> destroy(f)).hasStackTraceContaining("synthetic: rejected at COMMIT");
        assertNothingRequested(f, operations);
        assertThat(op(repair).state()).isEqualTo(OperationState.STAGED);
        assertThat(token(repair)).isNull();
        assertThat(staged(repair)).exists();
    }

    /** T-2 decides by the token of the new operation, which is recorded with everything else or not at all. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_int_anUnconfirmedIntentIsSettled(boolean committed) throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        UUID repair = stagedRepair(f, bytes);
        deleted(f);
        long operations = count("file_operation");
        effects.duringCreation = () -> loseNextCommitReply(committed);
        if (committed) {
            FileOperation op = destroy(f);
            assertThat(op.state()).isEqualTo(OperationState.CLEANUP_PENDING);
            assertThat(op(repair).state()).isEqualTo(OperationState.CANCELLED);
            assertThat(token(op.operationId())).isNull();
            assertThat(remove(op.operationId())).isTrue();
            assertDestroyed(f, op.operationId());
        } else {
            assertThatThrownBy(() -> destroy(f)).isInstanceOf(NotCommittedException.class);
            assertNothingRequested(f, operations);
            assertThat(op(repair).state()).isEqualTo(OperationState.STAGED);
            assertThat(token(repair)).as("known not to have changed anything").isNull();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_int_withoutAdmissionNothingIsRequested(boolean offline) {
        ArchivalFile f = archived(b("letter"));
        deleted(f);
        IsolatedPreservation by = isolated;
        if (offline) {
            sql.sql("UPDATE gas.installation_state SET mode = 'OFFLINE'").update();
        } else {
            by = assemble(ds, fx, new EffectLifecycle());
        }
        IsolatedPreservation refused = by;
        long operations = count("file_operation");
        assertThatThrownBy(() -> destroy(refused, f)).isInstanceOf(IllegalStateException.class);
        assertNothingRequested(f, operations);
    }

    // ---- the removal and other writers ------------------------------------------------------------------------------------------

    /** Finished or not, whoever may still touch the content's bytes must be excluded before any of them is deleted. */
    @ParameterizedTest
    @ValueSource(strings = {"SAME", "REFUSE", "unsettled storage"})
    void c12_dst_anOpenIntervalOnTheContentStopsTheRemoval(String former) throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        UUID writer = ingestOf(f);
        UUID destruction = requested(f);
        UUID old = abandoned(writer);
        assertThat(op(writer).state()).isEqualTo(OperationState.COMPLETED);
        formerProcess = former.startsWith("un") ? FormerProcess.ABSENT : FormerProcess.valueOf(former);
        storageSettled = !former.startsWith("un");
        assertThat(remove(destruction)).isTrue();
        assertNothingRemoved(f, destruction, stored);
        assertThat(op(destruction).message()).contains("waits for operation " + writer);
        assertThat(token(writer)).isEqualTo(old);
        assertThat(token(destruction)).as("nothing was left unfinished").isNull();

        formerProcess = FormerProcess.DIFFERENT;
        storageSettled = true;
        assertThat(isolated.recovery().runOnce().failed()).isZero();
        assertDestroyed(f, destruction);
        assertThat(reclaims(writer)).hasSize(1);
    }

    /** A free advisory lock says nothing: the receiver of a repair holds none, but has an interval. */
    @Test
    void c12_dst_aRepairBeingReceivedStopsTheRemoval() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = missing(bytes);
        AtomicReference<UUID> destruction = new AtomicReference<>();
        fx.faults.arm(Point.AFTER_STAGING_WRITE, repair -> {
            // Requested and tried while the repair is still being received.
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                destruction.set(requested(f));
                assertThat(remove(destruction.get())).isTrue();
            }).join();
            assertThat(op(destruction.get()).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
            assertThat(op(destruction.get()).message()).contains("waits for operation " + repair);
            assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        });
        UUID repair = receiveRepair(f, bytes).operationId();
        assertThat(remove(destruction.get())).isTrue();
        assertDestroyed(f, destruction.get());
        assertThat(op(repair).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(staged(repair)).doesNotExist();
    }

    /** An operation that appears after the others were taken stops the pass before the next deletion. */
    @Test
    void c12_dst_anOperationFoundLateStopsTheRemovalBeforeAnyDeletion() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = archived(bytes);
        Path stored = fx.storedPath(f);
        UUID destruction = requested(f);
        AtomicReference<UUID> late = new AtomicReference<>();
        effects.beforeTransaction = what -> {
            if (what.startsWith("the deletion of an object") && late.get() == null) {
                UUID id = UUID.randomUUID();
                late.set(id);
                ordinarily(() -> {
                    fx.preservation().context().operations().insert(new org.genealogyarchive.data.FileOperationRepository.NewOperation(id,
                            org.genealogyarchive.preservation.OperationKind.REPAIR, OperationState.RECEIVING, fx.admin, fx.volumeId, null,
                            null, id + ".part", null, f.contentId(), null, "late.tif", null, null, null, null, null), "inserted by test");
                    return id;
                });
            }
        };
        assertThat(remove(destruction)).isTrue();
        assertThat(late.get()).isNotNull();
        assertNothingRemoved(f, destruction, stored);
        assertThat(token(destruction)).isNull();
        assertThat(token(ingestOf(f))).isNull();
        outside("UPDATE gas.file_operation SET state = 'ABANDONED', completed_at = clock_timestamp(), staging_cleaned = true "
                + "WHERE operation_id = :id", late.get());
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
        assertThat(operationsOf(lastTransactionWith(Level.L1_CONTENT)))
                .containsExactlyElementsOf(LockSequence.ordered(List.of(destruction, ingestOf(f), late.get())));
    }

    /** Before the deletion the destruction must still be pending; an administrator's or a database's change ends its authority. */
    @Test
    void c12_dst_aWithdrawnDestructionDeletesNothing() throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        UUID destruction = requested(f);
        effects.beforeTransaction = what -> {
            if (what.startsWith("the deletion of an object")) {
                sql.sql("ALTER TABLE gas.file_content DISABLE TRIGGER USER").update();
                sql.sql("UPDATE gas.file_content SET state = 'ACTIVE' WHERE content_id = :c").param("c", f.contentId()).update();
                sql.sql("ALTER TABLE gas.file_content ENABLE TRIGGER USER").update();
            }
        };
        assertThat(remove(destruction)).isTrue();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(op(destruction).message()).contains("no longer pending destruction");
        assertThat(stored).exists();
    }

    /** What an unfinished repair left is removed only as its verified copy, under its interval. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_dst_aFormerRepairsCopyIsRemovedOnlyIfItIsThatCopy(boolean altered) throws IOException {
        byte[] bytes = large();
        ArchivalFile f = missing(bytes);
        UUID repair = receiveRepair(f, bytes).operationId();
        dies(Point.DURING_COPY, former -> former.processor().process(repair, () -> { }));
        Path part = target(repair);
        if (altered) {
            Files.write(part, b("not that copy"));
        }
        UUID destruction = requested(f);
        assertThat(op(repair).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(staged(repair)).as("kept: it identifies the copy").exists();
        assertThat(remove(destruction)).isTrue();
        if (altered) {
            assertThat(part).hasBinaryContent(b("not that copy"));
            assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
            UnresolvedObjectRepository.Entry u = fx.preservation().context().unresolved().openForContent(f.contentId()).getFirst();
            assertThat(u.operationId()).isEqualTo(repair);
            assertThat(op(repair).targetCreated()).isFalse();
            assertThat(token(repair)).isNull();
            assertThat(token(destruction)).isNull();
        } else {
            assertDestroyed(f, destruction);
            assertThat(staged(repair)).doesNotExist();
        }
    }

    /** A move that a former process left is settled under the interval of its own operation, which takes part. */
    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"AFTER_QUARANTINE_INTENT", "AFTER_QUARANTINE_MOVE"})
    void c12_dst_aPendingMoveIsSettledFirst(Point died) throws IOException {
        byte[] bytes = large();
        ArchivalFile f = missing(bytes);
        UUID repair = receiveRepair(f, bytes).operationId();
        dies(Point.DURING_COPY, former -> former.processor().process(repair, () -> { }));
        dies(SECOND, died, former -> former.processor().process(repair, () -> { }));
        UUID destruction = requested(f);
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
        QuarantineRepository.Entry entry = fx.preservation().context().quarantine().forOperation(repair).getFirst();
        assertThat(entry.state()).isEqualTo(QuarantineRepository.State.REMOVED);
        assertThat(at(entry.quarantinePath())).doesNotExist();
    }

    /** An attested object belongs to another operation's record; its owner takes part, and the record says what happened. */
    @Test
    void c12_dst_anAttestedObjectIsRemovedUnderItsOperationsInterval() throws IOException {
        byte[] good = b("parish register");
        ArchivalFile f = archived(good);
        Path stored = fx.storedPath(f);
        SafeFiles.clearReadOnly(stored);
        Files.write(stored, b("something else"));
        SafeFiles.makeReadOnly(stored);
        ordinarily(() -> fx.scan(fx.services(), "FULL"));
        UUID repair = receiveRepair(f, good).operationId();
        assertThat(process(repair)).isTrue();
        UnresolvedObjectRepository.Entry u = fx.preservation().context().unresolved().openForContent(f.contentId()).getFirst();
        UUID destruction = requested(f);
        assertThat(remove(destruction)).isTrue();
        assertThat(op(destruction).state()).as("not identified").isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(stored).exists();
        isolated.unresolved().attest(fx.admin, u.unresolvedId(), "inspected");
        UUID old = abandoned(u.operationId());
        formerProcess = FormerProcess.SAME;
        assertThat(remove(destruction)).isTrue();
        assertThat(stored).exists();
        assertThat(token(u.operationId())).isEqualTo(old);
        formerProcess = FormerProcess.ABSENT;
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
        assertThat(fx.preservation().context().unresolved().find(u.unresolvedId()).orElseThrow().resolution())
                .isEqualTo(UnresolvedObjectRepository.Resolution.DESTROYED);
    }

    // ---- durability and unknown outcomes ----------------------------------------------------------------------------------------

    /**
     * GAS-P4-044: the object is deleted, but not durably. Neither this pass nor any later work of this process may report it, and
     * no interval is given up; the next process flushes before it relies on the absence.
     */
    @Test
    void c12_044_aDeletionThatIsNotDurableIsNotReported() throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        UUID writer = ingestOf(f);
        UUID destruction = requested(f);
        effects.beforeDurability = (id, path) -> {
            if (path.equals(stored.getParent())) {
                throw new IOException("synthetic: not durable");
            }
        };
        assertThat(remove(destruction)).isTrue();
        assertThat(stored).doesNotExist();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        UUID kept = token(destruction);
        UUID keptOfWriter = token(writer);
        assertThat(kept).isNotNull();
        assertThat(keptOfWriter).as("whose bytes they were").isNotNull();
        effects.beforeDurability = (id, path) -> { };
        assertThat(remove(destruction)).as("a later healthy storage does not excuse it here").isFalse();
        isolated.recovery().runOnce();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(token(destruction)).isEqualTo(kept);

        // Another process, once this one has ended.
        Peer next = peer(FORMER);
        next.effects().beforeDurability = (id, path) -> {
            throw new IOException("synthetic: still not durable");
        };
        assertThat(next.services().destruction().process(destruction)).isTrue();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(token(destruction)).isNotNull().isNotEqualTo(kept);
        assertThat(token(writer)).isNotNull().isNotEqualTo(keptOfWriter);

        Peer last = peer(SECOND);
        List<Path> flushed = new ArrayList<>();
        last.effects().beforeDurability = (id, path) -> {
            flushed.add(path);
            assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        };
        assertThat(last.services().destruction().process(destruction)).isTrue();
        assertThat(flushed).contains(stored.getParent());
        assertDestroyed(f, destruction);
    }

    @ParameterizedTest
    @EnumSource(value = Point.class, names = {"BEFORE_PHYSICAL_DELETE", "AFTER_INVENTORY", "DURING_PHYSICAL_DELETE",
            "BEFORE_RECONCILIATION"})
    void c12_dst_anInterruptedRemovalIsFinishedAfterReclaim(Point died) throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        UUID destruction = requested(f);
        dies(died, former -> former.destruction().process(destruction));
        boolean removed = died == Point.DURING_PHYSICAL_DELETE || died == Point.BEFORE_RECONCILIATION;
        assertThat(Files.exists(stored)).isEqualTo(!removed);
        formerProcess = FormerProcess.SAME;
        isolated.recovery().runOnce();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_PENDING);
        assertThat(Files.exists(stored)).isEqualTo(!removed);
        formerProcess = FormerProcess.ABSENT;
        List<Path> flushed = durability(-1);
        isolated.recovery().runOnce();
        assertDestroyed(f, destruction);
        assertThat(flushed).as("whether or not something was left to delete").contains(stored.getParent());
        assertThat(reclaims(destruction)).hasSize(1);
        assertThat(details(destruction)).filteredOn(d -> d.contains(removed ? "0 object(s) deleted" : "1 object(s) deleted")).hasSize(1);
    }

    /** Whether the completion was recorded is unknown: it is neither repeated nor taken for granted, and nothing is given up. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void c12_dst_anUnconfirmedCompletionKeepsEverything(boolean committed) throws IOException {
        ArchivalFile f = archived(b("letter"));
        UUID writer = ingestOf(f);
        UUID destruction = requested(f);
        effects.beforeTransaction = what -> {
            if (what.startsWith("the completion")) {
                loseNextCommitReply(committed);
            }
        };
        assertThatThrownBy(() -> remove(destruction)).isInstanceOf(EffectOutcomeUnknownException.class);
        assertThat(op(destruction).state()).isEqualTo(committed ? OperationState.COMPLETED : OperationState.CLEANUP_PENDING);
        assertThat(contentState(f)).isEqualTo(committed ? ContentState.DESTROYED : ContentState.DESTROY_PENDING);
        assertThat(generation(f.contentId(), 1)).isEqualTo(committed ? GenerationState.DESTROYED : GenerationState.CURRENT);
        assertThat(token(destruction)).isNotNull();
        assertThat(token(writer)).isNotNull();
        effects.beforeTransaction = what -> { };
        assertThat(remove(destruction)).isFalse();
        Peer next = peer(FORMER);
        assertThat(next.services().destruction().process(destruction)).isTrue();
        assertThat(op(destruction).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROYED);
        assertThat(details(destruction)).filteredOn(d -> d.startsWith("every known copy removed")).hasSize(1);
        assertThat(token(destruction)).isNull();
    }

    /** All of the completion or none of it. */
    @Test
    void c12_dst_aRejectedCompletionChangesNothing() throws IOException {
        ArchivalFile f = archived(b("letter"));
        UUID destruction = requested(f);
        rejectAtCommit("NEW.state = 'COMPLETED'");
        assertThatThrownBy(() -> remove(destruction)).hasStackTraceContaining("synthetic: rejected at COMMIT");
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_PENDING);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(generation(f.contentId(), 1)).isEqualTo(GenerationState.CURRENT);
        sql.sql("DROP TRIGGER c9_reject ON gas.file_operation").update();
        assertThat(token(destruction)).as("a known rollback").isNull();
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
    }

    /** An object that comes back after the reconciliation, for instance while the completion waits for its locks. */
    @Test
    void c12_dst_absenceIsEstablishedAgainInTheCompletion() throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        UUID destruction = requested(f);
        AtomicReference<Boolean> once = new AtomicReference<>(true);
        effects.beforeTransaction = what -> {
            if (what.startsWith("the completion") && once.getAndSet(false)) {
                try {
                    Files.write(stored, b("another object"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        assertThat(remove(destruction)).isTrue();
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(stored).hasBinaryContent(b("another object"));
        assertThat(remove(destruction)).isTrue();
        assertThat(stored).as("not this content's: unresolved").hasBinaryContent(b("another object"));
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
    }

    // ---- integrity, recovery and download beside a destruction ------------------------------------------------------------------

    @Test
    void c12_cmp_nothingElseIsChangedBesideAnUnfinishedDestruction() throws IOException {
        byte[] bytes = b("letter");
        ArchivalFile f = archived(bytes);
        Path stored = fx.storedPath(f);
        UUID destruction = requested(f);
        SafeFiles.clearReadOnly(stored);
        assertThatThrownBy(() -> isolated.integrity().reverify(f.contentId(), "admin1")).isInstanceOf(RuntimeException.class);
        assertThat(SafeFiles.isReadOnly(stored)).as("its protection is the destruction's").isFalse();
        // A recorded absence is not turned into MISSING under the destruction, which reconciles it itself.
        sql.sql("""
                INSERT INTO gas.integrity_finding (finding_id, kind, volume_id, content_id, generation, storage_path, detail)
                SELECT gen_random_uuid(), 'MISSING', volume_id, content_id, generation, storage_path, 'by test'
                  FROM gas.file_content_generation WHERE content_id = :c
                """).param("c", f.contentId()).update();
        Files.delete(stored);
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        isolated.recovery().runOnce();
        assertDestroyed(f, destruction);
    }

    /** The opposite order: the integrity change commits first, and the request sees its result. */
    @Test
    void c12_cmp_aRequestAfterAnIntegrityChangeSeesIt() throws IOException {
        ArchivalFile f = archived(b("letter"));
        Path stored = fx.storedPath(f);
        SafeFiles.clearReadOnly(stored);
        Files.delete(stored);
        ArchivalFile active = fx.file(f.fileId());
        assertThatThrownBy(() -> isolated.files().download(fx.admin, active.fileId())).isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("is missing");
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        UUID destruction = requested(f);
        assertThat(remove(destruction)).isTrue();
        assertDestroyed(f, destruction);
    }

    /** A download that finds nothing while a repair is being written records nothing. */
    @Test
    void c12_cmp_aDownloadRecordsNoAbsenceBesideAnOpenInterval() throws IOException {
        ArchivalFile f = archived(b("letter"));
        SafeFiles.clearReadOnly(fx.storedPath(f));
        Files.delete(fx.storedPath(f));
        abandoned(ingestOf(f));
        formerProcess = FormerProcess.SAME;
        assertThatThrownBy(() -> isolated.files().download(fx.admin, f.fileId())).isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Nothing was changed");
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(count("integrity_finding")).isZero();
    }
}
