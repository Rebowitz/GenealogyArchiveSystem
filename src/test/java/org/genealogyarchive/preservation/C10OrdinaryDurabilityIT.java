package org.genealogyarchive.preservation;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.files.PortableRelativePath;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.OperationProcessor.FileOperationFailedException;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GAS-P4-041 and GAS-P4-043 (Gate C increment C10): the ordinary product's receiving, promotion, repair, recovery,
 * cancellation and destruction services over its own {@link AdvisoryEffects}. {@link Observed} stands in front of those
 * effects, sees every force and flush they are asked for, and can let one fail. The failure is an exception raised in place
 * of the call, so no storage fault or power loss is exercised, and the order is the same on hosts where a directory flush
 * does nothing.
 */
class C10OrdinaryDurabilityIT {

    @FunctionalInterface
    private interface Before {
        void at(UUID operationId, Path path) throws IOException;
    }

    private static final class Observed implements OperationEffects {
        private final OperationEffects product;
        private volatile Before before = (id, path) -> { };
        /**
         * Negative control: asks for nothing that the product did not ask for before C10, that is, no flush of the staging
         * directory, none of a directory entry found there, and no renewed force or flush of a copy.
         */
        private volatile boolean asBefore;

        private Observed(OperationEffects product) {
            this.product = product;
        }

        @Override
        public boolean owned() {
            return product.owned();
        }

        @Override
        public Optional<Work> begin(UUID operationId) {
            return product.begin(operationId).map(w -> new ObservedWork(operationId, w));
        }

        @Override
        public Work beginReceiving(NewOperation operation, String detail) {
            return new ObservedWork(operation.operationId(), product.beginReceiving(operation, detail));
        }

        @Override
        public Work beginCreating(String what, UUID operationId, Collection<UUID> others, Consumer<Creation> change) {
            return new ObservedWork(operationId, product.beginCreating(what, operationId, others, change));
        }

        @Override
        public boolean applyToContent(String what, UUID contentId, Collection<UUID> unfinished, Predicate<Scope> change) {
            return product.applyToContent(what, contentId, unfinished, change);
        }

        private final class ObservedWork implements Work {
            private final UUID id;
            private final Work work;
            /** Within an effect that C10 did not add a flush to: a new directory, or the writing of the copy. */
            private boolean flushedBefore;

            private ObservedWork(UUID id, Work work) {
                this.id = id;
                this.work = work;
            }

            @Override
            public UUID operationId() {
                return work.operationId();
            }

            @Override
            public Optional<UUID> alsoTake(Collection<UUID> others) {
                return work.alsoTake(others);
            }

            @Override
            public Work part(UUID operationId) {
                return new ObservedWork(operationId, work.part(operationId));
            }

            @Override
            public boolean applyWith(String what, Collection<UUID> others, BooleanSupplier change) {
                return work.applyWith(what, others, change);
            }

            @Override
            public boolean apply(String what, BooleanSupplier change) {
                return work.apply(what, change);
            }

            @Override
            public void requireTakingPart(Supplier<? extends Collection<UUID>> operations) {
                work.requireTakingPart(operations);
            }

            @Override
            public <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException {
                boolean outer = flushedBefore;
                flushedBefore = !subject.toString().endsWith(".part") && !Files.isDirectory(subject);
                try {
                    return work.storage(subject, action);
                } finally {
                    flushedBefore = outer;
                }
            }

            @Override
            public <T> T storage(Path from, Path to, SafeFiles.IoAction<T> action) throws IOException {
                return storage(to, action);
            }

            @Override
            public void force(Path file, FileChannel channel) throws IOException {
                before.at(id, file);
                work.force(file, channel);
            }

            @Override
            public void flushNames(Path directory) throws IOException {
                if (!asBefore || flushedBefore) {
                    before.at(id, directory);
                    work.flushNames(directory);
                }
            }

            @Override
            public void settleContent(Path file) throws IOException {
                if (!asBefore) {
                    before.at(id, file);
                    work.settleContent(file);
                }
            }

            @Override
            public void protection(SafeFiles.IoAction<?> action) throws IOException {
                work.protection(action);
            }

            @Override
            public void unrecorded(Path subject) {
                work.unrecorded(subject);
            }

            @Override
            public void close() {
                work.close();
            }
        }
    }

    @TempDir
    Path temp;
    private PreservationFixture fx;
    private Observed effects;
    private PreservationServices product;
    private JdbcClient sql;

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.create(temp);
        sql = JdbcClient.create(fx.ds);
        PreservationContext c = fx.preservation().context();
        assertThat(c.effects()).as("the product's own effects").isInstanceOf(AdvisoryEffects.class);
        effects = new Observed(c.effects());
        product = PreservationServices.create(new PreservationContext(c.operations(), c.contents(), c.files(), c.integrity(),
                c.quarantine(), c.unresolved(), c.archives(), c.volumes(), c.friendlyIds(), c.locks(), c.tx(), c.recorder(),
                c.jobs(), c.roots(), c.settings(), c.clock(), c.faults(), effects));
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------------------

    private static final byte[] BYTES = "parish register of 1788".getBytes(StandardCharsets.UTF_8);

    private FileOperation op(UUID id) {
        return fx.operation(id);
    }

    private FileOperation receive(long declared, byte[] bytes) {
        return product.ingestion().receive(fx.editor, new IngestionService.Upload(fx.newBatch(fx.editor), fx.nextKey(), "a.tif",
                null, Restriction.NORMAL, null, null, null), declared, new ByteArrayInputStream(bytes));
    }

    private FileOperation receiveRepair(ArchivalFile f, byte[] bytes) {
        return product.repair().receive(fx.admin, f.contentId(), "good.tif", bytes.length, new ByteArrayInputStream(bytes));
    }

    /** An archived File whose original was lost, and recorded as lost. */
    private ArchivalFile missing() throws IOException {
        ArchivalFile f = fx.ingest(fx.editor, "lost.tif", BYTES);
        SafeFiles.clearReadOnly(fx.storedPath(f));
        Files.delete(fx.storedPath(f));
        fx.scan(fx.services(), "QUICK");
        assertThat(contentState(f)).isEqualTo(ContentState.MISSING);
        return f;
    }

    private ContentState contentState(ArchivalFile f) {
        return fx.preservation().context().contents().find(f.contentId()).orElseThrow().state();
    }

    /** An upload, or a repair upload for {@code f}, that is STAGED. */
    private UUID staged(ArchivalFile f) {
        FileOperation op = f == null ? receive(BYTES.length, BYTES) : receiveRepair(f, BYTES);
        assertThat(op.state()).isEqualTo(OperationState.STAGED);
        return op.operationId();
    }

    private Path stagedFile(UUID id) {
        return fx.staging.resolve(id + ".part");
    }

    private Path target(UUID id) {
        return PortableRelativePath.of(op(id).targetPath()).toNative(fx.volumeRoot);
    }

    private List<Path> originals() throws IOException {
        try (Stream<Path> s = Files.walk(fx.volumeRoot.resolve("originals"))) {
            return s.filter(Files::isRegularFile).toList();
        }
    }

    private boolean process(UUID id) {
        return product.processor().process(id, () -> { });
    }

    /** What is forced (the file) or flushed (the directory), in order; the one numbered {@code failing}, from 0, fails. */
    private List<Path> durability(int failing) {
        List<Path> seen = new CopyOnWriteArrayList<>();
        effects.before = (id, path) -> {
            seen.add(path);
            if (seen.size() == failing + 1) {
                throw new IOException("synthetic: not durable");
            }
        };
        return seen;
    }

    private List<Path> healthy() {
        return durability(-1);
    }

    private void neverDurable(Path which) {
        effects.before = (id, path) -> {
            if (path.equals(which)) {
                throw new IOException("synthetic: still not durable");
            }
        };
    }

    // ---- GAS-P4-041 -------------------------------------------------------------------------------------------------------------

    /** The file is forced first, then its directory flushed. Without either there is no STAGED, and nothing to work on. */
    @ParameterizedTest
    @CsvSource({"0,false", "1,false", "0,true", "1,true"})
    void a83_041_withoutStagingDurabilityNothingIsStaged(int failing, boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        List<Path> seen = durability(failing);
        FileOperation op = repair ? receiveRepair(f, BYTES) : receive(BYTES.length, BYTES);
        UUID id = op.operationId();
        assertThat(seen.subList(0, failing + 1)).containsExactlyElementsOf(List.of(stagedFile(id), fx.staging).subList(0, failing + 1));
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.message()).contains("nothing was archived");
        assertThat(fx.preservation().context().operations().events(id)).noneMatch(e -> "STAGED".equals(e.toState()));
        assertThat(stagedFile(id)).doesNotExist();
        assertThat(op.stagingCleaned()).as("the removal was made durable").isTrue();

        assertThat(healthy()).isEmpty();
        UUID again = staged(f);
        assertThat(process(again)).isTrue();
        assertThat(op(again).state()).isEqualTo(OperationState.COMPLETED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a83_041_aHealthyUploadIsDurableBeforeItIsStaged(boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        List<String> states = new CopyOnWriteArrayList<>();
        List<Path> seen = new CopyOnWriteArrayList<>();
        effects.before = (id, path) -> {
            seen.add(path);
            states.add(op(id).state().name());
        };
        UUID id = staged(f);
        assertThat(seen).containsExactly(stagedFile(id), fx.staging);
        assertThat(states).containsOnly("RECEIVING");
        assertThat(stagedFile(id)).hasBinaryContent(BYTES);
    }

    /** Every way in which the product removes a staged upload. */
    enum Removal { SHORT_UPLOAD, ARCHIVED, REPAIRED, REPAIR_REJECTED, CANCELLED, DESTRUCTION_REQUESTED, DESTRUCTION_STOPS_REPAIR,
        DESTRUCTION_REMOVED_COPY }

    private UUID remove(Removal how) throws IOException {
        switch (how) {
            case SHORT_UPLOAD -> {
                return receive(100, BYTES).operationId();
            }
            case ARCHIVED -> {
                UUID id = staged(null);
                process(id);
                return id;
            }
            case REPAIRED -> {
                UUID id = staged(missing());
                process(id);
                return id;
            }
            case REPAIR_REJECTED -> {
                UUID id = receiveRepair(missing(), "other bytes".getBytes(StandardCharsets.UTF_8)).operationId();
                process(id);
                return id;
            }
            case CANCELLED -> {
                UUID id = staged(null);
                Path elsewhere = temp.resolve("not-mounted");
                fx.servicesWithRoot(elsewhere).preservation().processor().process(id, () -> { });
                assertThat(op(id).state()).isEqualTo(OperationState.WAITING_FOR_VOLUME);
                assertThat(product.operations().performCancel(id, "test")).isTrue();
                return id;
            }
            case DESTRUCTION_REQUESTED -> {
                ArchivalFile f = missing();
                UUID id = staged(f);
                destroy(f);
                return id;
            }
            case DESTRUCTION_STOPS_REPAIR -> {
                // A repair that the request did not see: only its removal of the bytes stops it.
                ArchivalFile f = missing();
                UUID id = staged(f);
                sql.sql("ALTER TABLE gas.file_operation DISABLE TRIGGER USER").update();
                sql.sql("UPDATE gas.file_operation SET state = 'CANCELLED', completed_at = clock_timestamp() WHERE operation_id = :id")
                        .param("id", id).update();
                FileOperation destruction = destroy(f);
                sql.sql("UPDATE gas.file_operation SET state = 'STAGED', completed_at = NULL WHERE operation_id = :id")
                        .param("id", id).update();
                sql.sql("ALTER TABLE gas.file_operation ENABLE TRIGGER USER").update();
                product.destruction().process(destruction.operationId());
                assertThat(op(destruction.operationId()).state()).isEqualTo(OperationState.COMPLETED);
                return id;
            }
            default -> {
                ArchivalFile f = missing();
                UUID id = staged(f);
                fx.faults.crashAt(FaultPoints.Point.BEFORE_PROTECT);
                assertThatThrownBy(() -> process(id)).isInstanceOf(SimulatedCrash.class);
                FileOperation destruction = destroy(f);
                assertThat(stagedFile(id)).as("the evidence of its copy").exists();
                product.destruction().process(destruction.operationId());
                assertThat(op(destruction.operationId()).state()).isEqualTo(OperationState.COMPLETED);
                assertThat(originals()).isEmpty();
                return id;
            }
        }
    }

    private FileOperation destroy(ArchivalFile f) {
        ArchivalFile deleted = product.files().delete(fx.editor, f.fileId(), fx.file(f.fileId()).version(), null);
        return product.files().destroy(fx.admin, f.fileId(), deleted.version(), "uploaded in error", null);
    }

    private static OperationState endOf(Removal how) {
        return switch (how) {
            case SHORT_UPLOAD -> OperationState.ABANDONED;
            case ARCHIVED, REPAIRED -> OperationState.COMPLETED;
            case REPAIR_REJECTED -> OperationState.REJECTED;
            default -> OperationState.CANCELLED;
        };
    }

    /** Only the flush that follows the removal fails: the file is already gone when it is tried again. */
    private void removalNotDurable() {
        effects.before = (id, path) -> {
            if (path.equals(fx.staging) && !Files.exists(stagedFile(id))) {
                throw new IOException("synthetic: not durable");
            }
        };
    }

    @ParameterizedTest
    @EnumSource(Removal.class)
    void a83_041_aRemovalIsRecordedOnlyOnceItIsDurable(Removal how) throws IOException {
        removalNotDurable();
        UUID id = remove(how);
        assertThat(op(id).state()).isEqualTo(endOf(how));
        assertThat(stagedFile(id)).as("removed, but not durably").doesNotExist();
        assertThat(op(id).stagingCleaned()).isFalse();

        RecoveryService.Result pending = product.recovery().runOnce();
        assertThat(pending.cleanupPending()).isEqualTo(1);
        assertThat(op(id).stagingCleaned()).isFalse();

        List<Path> seen = healthy();
        RecoveryService.Result done = product.recovery().runOnce();
        assertThat(seen).as("flushed although nothing was left to remove").containsExactly(fx.staging);
        assertThat(done.cleanupPending()).isZero();
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(op(id).state()).isEqualTo(endOf(how));

        seen.clear();
        product.recovery().runOnce();
        assertThat(seen).as("nothing is pending any more").isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Removal.class)
    void a83_041_aHealthyRemovalIsRecordedAtOnce(Removal how) throws IOException {
        List<Path> seen = healthy();
        UUID id = remove(how);
        if (how == Removal.DESTRUCTION_STOPS_REPAIR) {
            // The destruction goes on and flushes what else it relies on, on the volume (GAS-P4-044).
            assertThat(seen).contains(fx.staging);
            seen.removeIf(p -> p.startsWith(fx.volumeRoot));
        }
        assertThat(seen.get(seen.size() - 1)).isEqualTo(fx.staging);
        assertThat(op(id).state()).isEqualTo(endOf(how));
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(stagedFile(id)).doesNotExist();
    }

    /** Negative control: before C10 an upload was staged, and its removal recorded, while the directory could not be flushed. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a83_041_control_theFormerBehaviourTakesCreditWithoutTheFlush(boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        effects.asBefore = true;
        neverDurable(fx.staging);
        UUID id = staged(f);
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(id).stagingCleaned()).isTrue();
    }

    // ---- GAS-P4-043 -------------------------------------------------------------------------------------------------------------

    /** Numbers of outcomes in {@link #promotion}: the claim precedes the first, the PROMOTED record the second. */
    private static final int TARGET_BYTES = 3;
    private static final int BEFORE_PUBLICATION = 5;

    /** What is made durable before a copy is relied on, whoever wrote it. */
    private List<Path> settling(UUID id) {
        Path target = target(id);
        Path second = target.getParent();
        Path first = second.getParent();
        return List.of(target, second, first, first.getParent(), fx.volumeRoot);
    }

    private List<Path> directories(UUID id) {
        Path first = target(id).getParent().getParent();
        return List.of(fx.volumeRoot, first.getParent(), first);
    }

    /** What a promotion makes durable, in order, up to its publication. */
    private List<Path> promotion(UUID id) {
        List<Path> all = new ArrayList<>(directories(id));
        all.add(target(id));
        all.add(target(id).getParent());
        all.addAll(settling(id));
        return all;
    }

    private void assertPublishedOnce(UUID id, ArchivalFile repaired) throws IOException {
        FileOperation op = op(id);
        assertThat(op.state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op.stagingCleaned()).isTrue();
        assertThat(stagedFile(id)).doesNotExist();
        assertThat(op.quarantinePath()).isNull();
        ArchivalFile f = repaired == null ? fx.file(op.fileId()) : fx.file(repaired.fileId());
        assertThat(contentState(f)).isEqualTo(ContentState.ACTIVE);
        assertThat(originals()).containsExactly(fx.storedPath(f));
        assertThat(fx.storedPath(f)).hasBinaryContent(BYTES);
        assertThat(SafeFiles.isReadOnly(fx.storedPath(f))).isTrue();
    }

    private void assertNotPublished(UUID id, ArchivalFile repaired) throws IOException {
        assertThat(op(id).state()).isIn(OperationState.PROMOTING, OperationState.PROMOTED);
        assertThat(op(id).fileId()).isNull();
        assertThat(stagedFile(id)).as("the upload is kept").hasBinaryContent(BYTES);
        assertThat(op(id).stagingCleaned()).isFalse();
        if (repaired == null) {
            assertThat(fx.preservation().context().contents().find(op(id).contentId())).isEmpty();
        } else {
            assertThat(contentState(repaired)).isEqualTo(ContentState.MISSING);
        }
        assertThat(Files.exists(target(id))).as("an object at the target is accounted for").isEqualTo(op(id).targetCreated());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a83_043_aHealthyPromotionIsDurableBeforeItsRecords(boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        UUID id = staged(f);
        List<Path> paths = new CopyOnWriteArrayList<>();
        List<String> states = new CopyOnWriteArrayList<>();
        effects.before = (operation, path) -> {
            paths.add(path);
            states.add(op(id).state() + (op(id).targetCreated() ? " claimed" : ""));
        };
        assertThat(process(id)).isTrue();
        List<Path> expected = promotion(id);
        expected.add(fx.staging);
        assertThat(paths).containsExactlyElementsOf(expected);
        assertThat(states.subList(0, TARGET_BYTES)).containsOnly("PROMOTING");
        assertThat(states.subList(TARGET_BYTES, BEFORE_PUBLICATION)).containsOnly("PROMOTING claimed");
        assertThat(states.subList(BEFORE_PUBLICATION, states.size() - 1)).containsOnly("PROMOTED claimed");
        assertThat(states.get(states.size() - 1)).as("staging goes last").isEqualTo("COMMITTED");
        assertPublishedOnce(id, f);
    }

    /**
     * Each required outcome fails in turn; then it fails again, in recovery, where the directory or the complete copy of the
     * first attempt is found; then nothing fails. Only the last attempt publishes, after it repeated what was missing.
     */
    @ParameterizedTest
    @CsvSource({"0,false", "1,false", "2,false", "3,false", "4,false", "5,false", "6,false", "7,false", "8,false", "9,false",
            "0,true", "1,true", "2,true", "3,true", "4,true", "5,true", "6,true", "9,true"})
    void a83_043_aRetryEstablishesWhatAnEarlierAttemptDidNot(int failing, boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        UUID id = staged(f);
        List<Path> seen = durability(failing);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(seen).containsExactlyElementsOf(promotion(id).subList(0, failing + 1));
        OperationState reached = failing < BEFORE_PUBLICATION ? OperationState.PROMOTING : OperationState.PROMOTED;
        boolean copied = failing >= TARGET_BYTES;
        assertThat(op(id).state()).isEqualTo(reached);
        assertThat(op(id).targetCreated()).isEqualTo(copied);
        assertNotPublished(id, f);
        String planned = op(id).targetPath();

        neverDurable(promotion(id).get(failing));
        assertThat(product.recovery().runOnce().failed()).isEqualTo(1);
        assertThat(op(id).state()).isEqualTo(reached);
        assertNotPublished(id, f);

        List<Path> expected = new ArrayList<>();
        if (reached == OperationState.PROMOTING) {
            expected.addAll(directories(id));
            expected.addAll(copied ? settling(id) : List.of(target(id), target(id).getParent()));
        }
        expected.addAll(settling(id));
        expected.add(fx.staging);
        List<Path> last = healthy();
        assertThat(process(id)).isTrue();
        assertThat(last).containsExactlyElementsOf(expected);
        assertThat(op(id).targetPath()).as("the same copy").isEqualTo(planned);
        assertPublishedOnce(id, f);
    }

    /** Negative control: before C10 the next attempt published without repeating the flush or force that had failed. */
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "false,true", "true,true"})
    void a83_043_control_theFormerBehaviourPublishesWithoutRepeatingIt(boolean force, boolean repair) throws IOException {
        ArchivalFile f = repair ? missing() : null;
        UUID id = staged(f);
        effects.asBefore = true;
        List<Path> failed = new CopyOnWriteArrayList<>();
        effects.before = (operation, path) -> {
            if (path.equals(target(id)) == force && !path.equals(fx.staging)) {
                failed.add(path);
                throw new IOException("synthetic: not durable");
            }
        };
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(failed).hasSize(1);
        List<Path> seen = healthy();
        assertThat(process(id)).isTrue();
        assertThat(seen).as("what failed was never established").doesNotContain(failed.get(0));
        assertPublishedOnce(id, f);
    }

    // ---- GAS-P4-044, quarantine moves (Gate C increment C11) ----------------------------------------------------------------------

    /** An upload whose copy was interrupted in the middle, and where that part is. */
    private UUID withPartialCopy() {
        byte[] large = new byte[5 * 1024 * 1024];
        java.util.Arrays.fill(large, (byte) 7);
        UUID id = receive(large.length, large).operationId();
        fx.faults.crashAt(FaultPoints.Point.DURING_COPY);
        assertThatThrownBy(() -> process(id)).isInstanceOf(ScriptedFaults.SimulatedCrash.class);
        return id;
    }

    private QuarantineRepository.Entry move(UUID id) {
        return fx.preservation().context().quarantine().forOperation(id).getFirst();
    }

    /** Once the object has left {@code source}, one of the two directories cannot be flushed. */
    private void failAfterMove(UUID id, Path source, boolean destination) {
        effects.before = (operation, path) -> {
            if (Files.notExists(source) && !fx.preservation().context().quarantine().forOperation(id).isEmpty()
                    && path.equals(destination ? inQuarantine(move(id)).getParent() : source.getParent())) {
                throw new IOException("synthetic: not durable");
            }
        };
    }

    private Path inQuarantine(QuarantineRepository.Entry e) {
        return PortableRelativePath.of(e.quarantinePath()).toNative(fx.volumeRoot);
    }

    /**
     * The move happened and a flush failed. Every later attempt finds the object at its destination, which does not stand in for
     * the flush; only an attempt that flushes both directories settles the move. Negative control: without the flushes that this
     * correction added, the second attempt settles a move that was never made durable.
     */
    @ParameterizedTest
    @CsvSource({"true,false", "false,false", "true,true", "false,true"})
    void a85_044_aMoveIsSettledOnlyOnceBothDirectoriesAreFlushed(boolean destination, boolean control) throws IOException {
        UUID id = withPartialCopy();
        Path source = target(id);
        failAfterMove(id, source, destination);
        assertThatThrownBy(() -> process(id)).isInstanceOf(OperationProcessor.FileOperationFailedException.class);
        assertThat(source).doesNotExist();
        assertThat(inQuarantine(move(id))).exists();
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).targetCreated()).isTrue();
        if (control) {
            effects.asBefore = true;
            product.recovery().runOnce();
            assertThat(move(id).state()).as("the defect").isEqualTo(QuarantineRepository.State.QUARANTINED);
            return;
        }
        for (int i = 0; i < 3; i++) {
            product.recovery().runOnce();
            assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
            assertThat(op(id).targetCreated()).isTrue();
            assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        }
        List<Path> flushed = healthy();
        product.recovery().runOnce();
        assertThat(flushed).contains(inQuarantine(move(id)).getParent(), source.getParent());
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
    }

    /** Work on one operation does not settle the move of another. */
    @Test
    void a85_004_workOnOneOperationSettlesNoOtherMove() throws IOException {
        UUID id = withPartialCopy();
        fx.faults.crashAt(FaultPoints.Point.AFTER_QUARANTINE_INTENT);
        assertThatThrownBy(() -> process(id)).isInstanceOf(ScriptedFaults.SimulatedCrash.class);
        UUID other = staged(null);
        PreservationContext c = fx.preservation().context();
        try (OperationEffects.Work work = effects.begin(other).orElseThrow()) {
            assertThatThrownBy(() -> new QuarantineMoves(c).settle(work, c.openVolume(fx.volumeId), move(id)))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("cannot settle a move of operation " + id);
        }
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(target(id)).exists();
    }

    // ---- GAS-P4-044: destruction ------------------------------------------------------------------------------------------------

    private void assertNotReportedDestroyed(ArchivalFile f, UUID destruction) {
        assertThat(op(destruction).state()).isEqualTo(OperationState.CLEANUP_INCOMPLETE);
        assertThat(op(destruction).outcome()).isNull();
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROY_PENDING);
        assertThat(fx.preservation().context().contents().generation(f.contentId(), 1).orElseThrow().state())
                .isNotEqualTo(GenerationState.DESTROYED);
    }

    /**
     * The original was deleted and the flush of its directory failed. Every later attempt finds nothing there, which does not
     * stand in for the flush. Negative control: without the flushes that this correction added, the second attempt reports the
     * bytes as removed.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a89_044_aDeletionIsReportedOnlyOnceItIsDurable(boolean control) throws IOException {
        ArchivalFile f = fx.ingest(fx.editor, "a.tif", BYTES);
        Path stored = fx.storedPath(f);
        UUID destruction = destroy(f).operationId();
        neverDurable(stored.getParent());
        assertThat(product.destruction().process(destruction)).isTrue();
        assertThat(stored).doesNotExist();
        assertNotReportedDestroyed(f, destruction);
        if (control) {
            effects.asBefore = true;
            product.destruction().process(destruction);
            assertThat(op(destruction).state()).as("the defect").isEqualTo(OperationState.COMPLETED);
            assertThat(contentState(f)).isEqualTo(ContentState.DESTROYED);
            return;
        }
        for (int i = 0; i < 3; i++) {
            product.destruction().process(destruction);
            product.recovery().runOnce();
            assertNotReportedDestroyed(f, destruction);
        }
        List<Path> flushed = healthy();
        product.destruction().process(destruction);
        assertThat(flushed).contains(stored.getParent());
        assertThat(op(destruction).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(destruction).outcome()).isEqualTo("BYTES_REMOVED");
        assertThat(contentState(f)).isEqualTo(ContentState.DESTROYED);
    }

    /** The process ended between the deletion and its flush; or something else removed the original and nobody ever flushed. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a89_044_anAbsenceFoundIsMadeDurableBeforeItIsReported(boolean directoryGone) throws IOException {
        ArchivalFile f = fx.ingest(fx.editor, "a.tif", BYTES);
        Path stored = fx.storedPath(f);
        UUID destruction = destroy(f).operationId();
        SafeFiles.clearReadOnly(stored);
        Files.delete(stored);
        Path nearest = stored.getParent();
        if (directoryGone) {
            Files.delete(nearest);
            nearest = nearest.getParent();
        }
        neverDurable(nearest);
        product.destruction().process(destruction);
        assertNotReportedDestroyed(f, destruction);
        List<Path> flushed = healthy();
        product.destruction().process(destruction);
        assertThat(flushed).contains(nearest);
        assertThat(op(destruction).state()).isEqualTo(OperationState.COMPLETED);
    }

    /**
     * An unresolved object that is gone. Its record is closed only once that is durable, by a scan or by a destruction; and a
     * destruction whose flush failed there does not go on because the next flush succeeds.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a89_044_aRecordIsClosedOnlyOverADurableAbsence(boolean destroyed) throws IOException {
        ArchivalFile f = fx.ingest(fx.editor, "a.tif", BYTES);
        Path stored = fx.storedPath(f);
        SafeFiles.clearReadOnly(stored);
        Files.write(stored, "something else".getBytes(StandardCharsets.UTF_8));
        fx.scan(fx.services(), "FULL");
        UUID repair = receiveRepair(f, BYTES).operationId();
        assertThat(process(repair)).isTrue();
        PreservationContext c = fx.preservation().context();
        UUID unresolved = c.unresolved().openForContent(f.contentId()).getFirst().unresolvedId();
        SafeFiles.clearReadOnly(stored);
        Files.delete(stored);
        UUID destruction = destroyed ? destroy(f).operationId() : null;
        boolean[] failed = {false};
        effects.before = (id, path) -> {
            if (path.equals(stored.getParent()) && !failed[0]) {
                failed[0] = true;
                throw new IOException("synthetic: not durable, once");
            }
        };
        run(destruction);
        assertThat(failed[0]).isTrue();
        assertThat(c.unresolved().find(unresolved).orElseThrow().open()).isTrue();
        if (destroyed) {
            assertNotReportedDestroyed(f, destruction);
        }
        List<Path> flushed = healthy();
        run(destruction);
        assertThat(flushed).contains(stored.getParent());
        assertThat(c.unresolved().find(unresolved).orElseThrow().resolution())
                .isEqualTo(org.genealogyarchive.data.UnresolvedObjectRepository.Resolution.ABSENT);
        if (destroyed) {
            assertThat(op(destruction).state()).isEqualTo(OperationState.COMPLETED);
        }
    }

    /** One pass of a destruction, or a scan. */
    private void run(UUID destruction) {
        if (destruction != null) {
            product.destruction().process(destruction);
        } else {
            product.integrity().run(product.integrity().requestScan(fx.admin, "QUICK").scanId());
        }
    }

    // ---- finding 86-01: evidence of a settlement --------------------------------------------------------------------------------

    /**
     * What a settlement rests on is looked at again in its transaction, and a failure says that the object was moved. What
     * changes here changes at the last flush, after the ends of the move were examined.
     */
    @ParameterizedTest
    @ValueSource(strings = {"source", "replaced", "gone"})
    void a87_86_01_aMoveIsNotSettledOverAChangeAfterItWasExamined(String change) throws IOException {
        UUID id = withPartialCopy();
        Path source = target(id);
        fx.faults.crashAt(FaultPoints.Point.AFTER_QUARANTINE_MOVE);
        assertThatThrownBy(() -> process(id)).isInstanceOf(SimulatedCrash.class);
        Path moved = inQuarantine(move(id));
        effects.before = (operation, path) -> {
            // The directory of the source is flushed for the promotion too, before the move is looked at; quarantine's is not.
            if (path.equals(moved.getParent())) {
                switch (change) {
                    case "source" -> Files.write(source, BYTES);
                    case "replaced" -> Files.write(moved, BYTES);
                    default -> Files.deleteIfExists(moved);
                }
            }
        };
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.INTENDED);
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTING);
        assertThat(fx.preservation().context().operations().events(id)).anyMatch(e -> e.detail() != null
                && e.detail().contains("the object was moved from " + op(id).targetPath()));
    }

    /** The reviewed message said "nothing was moved" about an object that was in quarantine already. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a87_86_01_aCancellationSaysWhatBecameOfTheObject(boolean destination) throws IOException {
        UUID id = withPartialCopy();
        Path source = target(id);
        failAfterMove(id, source, destination);
        assertThatThrownBy(() -> process(id)).isInstanceOf(FileOperationFailedException.class);
        sql.sql("UPDATE gas.file_operation SET state = 'BLOCKED', blocked_reason = 'STATE_UNKNOWN' WHERE operation_id = :id")
                .param("id", id).update();
        assertThatThrownBy(() -> product.operations().performCancel(id, "test")).isInstanceOf(IllegalStateException.class);
        assertThat(source).doesNotExist();
        assertThat(inQuarantine(move(id))).exists();
        assertThat(fx.preservation().context().operations().events(id)).anyMatch(e -> e.detail() != null
                        && e.detail().contains("cancellation by test is waiting")
                        && e.detail().contains("the object was moved from " + op(id).targetPath()))
                .noneMatch(e -> e.detail() != null && e.detail().contains("nothing was moved"));
        healthy();
        assertThat(product.operations().performCancel(id, "test")).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.CANCELLED);
        assertThat(move(id).state()).isEqualTo(QuarantineRepository.State.QUARANTINED);
    }
}
