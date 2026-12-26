package org.genealogyarchive.records;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Mode;
import org.genealogyarchive.data.LockSequence.Outcome;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.preservation.FileLifecycle;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.testsupport.RecordsFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Gate C increment C6: the retained records-domain lock order (Architecture C contract s.4.1; GAS-P4-002; the LP
 * numbers are those of lock-protocol proposal s.10), on real PostgreSQL through the product services.
 *
 * <p>In each schedule a controller connection holds one row, so that a service transaction stops at a known lock while
 * holding the ones before it. Who waits for whom is read from {@code pg_blocking_pids}, never assumed from time; only
 * then is the controller released. Every service call must then finish: a deadlock (40P01) reaches the test as a
 * failure, because no code under test retries one. File ids are chosen so that the order asked for, Java's signed
 * order and PostgreSQL's order all differ.
 */
class C6RecordsLockOrderIT {

    private static final int WAIT_SECONDS = 30;
    private static final UUID LOW = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID MID = UUID.fromString("50000000-0000-4000-8000-000000000002");
    /** Last in PostgreSQL's order, first in Java's. */
    private static final UUID TOP = UUID.fromString("f0000000-0000-4000-8000-000000000003");
    private static final byte[] BYTES = "one invented page".getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path temp;
    RecordsFixture rx;
    JdbcClient sql;
    ArchivalFile template;
    final ExecutorService pool = Executors.newCachedThreadPool();
    final List<Connection> controllers = new ArrayList<>();
    final List<List<Acquisition>> sequences = new CopyOnWriteArrayList<>();
    AutoCloseable observer;

    @BeforeEach
    void setUp() throws Exception {
        // Three services at once, two of which also hold an advisory lock on a second connection.
        rx = RecordsFixture.withPoolSize(temp, 10);
        sql = JdbcClient.create(rx.fx.ds);
        template = rx.fx.ingest(rx.editor, "template.tif", BYTES);
        rx.syntheticFiles(template, List.of(LOW, MID, TOP));
        observer = LockSequence.observe(s -> {
            if (!s.isEmpty()) {
                sequences.add(s);
            }
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        observer.close();
        for (Connection c : controllers) {
            c.close();
        }
        pool.shutdownNow();
        pool.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS);
        rx.close();
    }

    // ---- A: adding Files to sessions ------------------------------------------------------------------

    /** LP-2: two sessions are given the same Files in opposite orders. */
    @Test
    void lp2_opposingAddsToTwoSessionsDoNotDeadlock() throws Exception {
        UUID a = session();
        UUID b = session();
        Connection gate = hold("INSERT INTO gas.file_capture_context (file_id, capture_session_id, sequence_number, added_at)"
                + " VALUES (?, '" + session() + "', 1, now())", MID);
        var first = async(() -> sessions().addFiles(rx.admin, a, List.of(LOW, MID, TOP)));
        int firstPid = awaitWaiterOn(pid(gate));
        var second = async(() -> sessions().addFiles(rx.admin, b, List.of(TOP, LOW)));
        awaitWaiterOn(firstPid);
        gate.rollback();
        assertThat(get(first)).isEqualTo(new CaptureSessionService.AddResult(3, 0, 0));
        assertThat(get(second)).isEqualTo(new CaptureSessionService.AddResult(0, 2, 0));
        assertThat(order(a)).containsExactly(LOW, MID, TOP);
        assertThat(order(b)).isEmpty();
    }

    /** LP-3: locks follow UUID order, the worksheet and the history follow the request, without gaps. */
    @Test
    void lp3_addKeepsTheRequestedOrderWithoutGaps() {
        UUID other = session();
        sessions().addFiles(rx.admin, other, List.of(MID));
        UUID s = session();
        ArchivalFile existing = rx.file();
        ArchivalFile last = rx.file();
        sessions().addFiles(rx.admin, s, List.of(existing.fileId()));
        sequences.clear();
        var result = sessions().addFiles(rx.admin, s, List.of(TOP, MID, LOW, TOP, existing.fileId(), last.fileId()));
        assertThat(result).isEqualTo(new CaptureSessionService.AddResult(3, 2, 0));
        assertThat(order(s)).containsExactly(existing.fileId(), TOP, LOW, last.fileId());
        assertThat(sql.sql("SELECT sequence_number FROM gas.file_capture_context WHERE capture_session_id = :s ORDER BY 1")
                .param("s", s).query(Integer.class).list()).containsExactly(1, 2, 3, 4);
        assertThat(rx.row(LOW).version()).as("closing a gap is not a correction").isEqualTo(1);
        List<Acquisition> locks = sequences.get(0);
        assertThat(tables(locks)).startsWith("capture_session").containsSubsequence("archival_file", "file_capture_context")
                .doesNotContainSubsequence("file_capture_context", "archival_file");
        assertUuidOrder(locks, "archival_file", Mode.SHARE);
        assertUuidOrder(locks, "file_capture_context", Mode.UPDATE);
        assertThat(locks).as("a row of another session is never held").anyMatch(l -> l.id().equals(MID)
                && l.table().equals("file_capture_context") && l.outcome() == Outcome.NOT_HELD);
    }

    /** LP-3b: a File restricted while the add waits is not added, and is counted like one that does not exist. */
    @Test
    void lp3b_addDecidesByTheStateUnderItsLock() throws Exception {
        UUID s = session();
        Connection restricting = hold("UPDATE gas.archival_file SET restriction = 'RESTRICTED', row_version = row_version + 1"
                + " WHERE file_id = ?", MID);
        var add = async(() -> sessions().addFiles(rx.editor, s, List.of(TOP, MID)));
        awaitWaiterOn(pid(restricting));
        restricting.commit();
        assertThat(get(add)).isEqualTo(new CaptureSessionService.AddResult(1, 0, 1));
        assertThat(order(s)).containsExactly(TOP);
    }

    // ---- M: worksheet marks ---------------------------------------------------------------------------

    @Test
    void lp7_marksLockRowsInUuidOrderAndApplyEditsAsSubmitted() {
        UUID s = session();
        sessions().addFiles(rx.admin, s, List.of(LOW, MID, TOP));
        sequences.clear();
        int saved = sessions().saveMarks(rx.admin, s, List.of(page(TOP, 1, "1"), page(LOW, 1, "2"), page(TOP, 2, "3")));
        assertThat(saved).isEqualTo(3);
        assertThat(rx.row(TOP).pageDesignation()).as("the second edit of a row builds on the first").isEqualTo("3");
        assertThat(rx.row(TOP).version()).isEqualTo(3);
        assertThat(tables(sequences.get(0))).containsExactly("capture_session", "file_capture_context", "file_capture_context");
        assertUuidOrder(sequences.get(0), "file_capture_context", Mode.UPDATE);
        assertThatThrownBy(() -> sessions().saveMarks(rx.admin, s, List.of(page(LOW, 2, "9"), page(TOP, 1, "9"))))
                .isInstanceOf(ConflictException.class);
        assertThat(rx.row(LOW).pageDesignation()).as("one stale edit rejects the request").isEqualTo("2");
    }

    /** Another session's row is neither locked nor waited for: the answer comes while that row is locked. */
    @Test
    void c6_marksNeverWaitForAnotherSessionsRow() throws Exception {
        UUID mine = session();
        UUID other = session();
        sessions().addFiles(rx.admin, mine, List.of(TOP));
        sessions().addFiles(rx.admin, other, List.of(LOW));
        hold("SELECT 1 FROM gas.file_capture_context WHERE file_id = ? FOR UPDATE", LOW);
        var marks = async(() -> sessions().saveMarks(rx.admin, mine, List.of(page(TOP, 1, "1"), page(LOW, 1, "1"))));
        assertThat(failure(marks)).isInstanceOf(NotFoundException.class).hasMessageContaining("session entry");
        assertThat(rx.row(TOP).pageDesignation()).isNull();
    }

    // ---- G: grouping ----------------------------------------------------------------------------------

    /** Grouping a derivative before its parent, against a restriction of the parent (audit Scenario B). */
    @Test
    void lp7_groupingAndRestrictionOfAParentDoNotDeadlock() throws Exception {
        derive(TOP, LOW);
        UUID s = session();
        sessions().addFiles(rx.admin, s, List.of(TOP, MID, LOW));
        start(s, TOP);
        Connection gate = hold("SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE", MID);
        var grouping = async(() -> rx.records().grouping().apply(rx.admin, s));
        int groupingPid = awaitWaiterOn(pid(gate));
        var restriction = async(() -> restrict(LOW));
        awaitWaiterOn(groupingPid);
        gate.rollback();
        assertThat(get(grouping).state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(get(restriction).restricted()).isTrue();
        assertThat(rx.fx.file(TOP).restricted()).isTrue();
        assertThat(linked(rx.row(TOP).appliedRecordId())).containsExactly(TOP, MID, LOW);
    }

    /**
     * SA-R1, the protocol counterpart of Lp6LockBehaviourIT's reproduction: grouping holds a derivative and next needs
     * the Record; a restriction holds the parent and waits for the derivative; a link of the parent to that Record
     * waits for the restriction. The link must not hold the Record while it waits.
     */
    @Test
    void lp7_groupingRestrictionAndLinkDoNotFormACycle() throws Exception {
        derive(MID, LOW);
        ArchivalFile first = rx.file();
        UUID s = session();
        sessions().addFiles(rx.admin, s, List.of(first.fileId(), MID, TOP));
        start(s, first.fileId());
        rx.records().grouping().apply(rx.admin, s, first.fileId());
        UUID record = rx.row(first.fileId()).appliedRecordId();
        Connection gate = hold("SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE", TOP);
        var grouping = async(() -> rx.records().grouping().apply(rx.admin, s));
        int groupingPid = awaitWaiterOn(pid(gate));
        var restriction = async(() -> restrict(LOW));
        int restrictionPid = awaitWaiterOn(groupingPid);
        long version = version(record);
        var link = async(() -> rx.records().records().linkFile(rx.admin, record, version, LOW, null, null));
        awaitWaiterOn(restrictionPid);
        gate.rollback();
        assertThat(get(grouping).state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(get(restriction).restricted()).isTrue();
        assertThat(failure(link)).as("grouping changed the Record first").isInstanceOf(ConflictException.class);
        assertThat(linked(record)).containsExactly(first.fileId(), MID, TOP);
    }

    /** LP-4a: a new Record depends on its classification row; extending a Record does not. */
    @Test
    void lp4a_onlyANewRecordLocksItsClassificationSource() {
        List<UUID> files = rx.syntheticFiles(GroupingService.CHUNK_ROWS + 1);
        UUID s = session();
        sessions().addFiles(rx.admin, s, files);
        start(s, files.get(0));
        UUID source = files.get(GroupingService.CHUNK_ROWS);
        sessions().saveMarks(rx.admin, s, List.of(new CaptureSessionService.MarkEdit(source, 1, false, null, null, "DEED")));
        sequences.clear();
        rx.records().grouping().apply(rx.admin, s);
        List<List<Acquisition>> chunks = sequences.stream().filter(q -> tables(q).contains("file_capture_context")).toList();
        assertThat(chunks).hasSize(2);
        for (List<Acquisition> chunk : chunks) {
            assertUuidOrder(chunk, "archival_file", Mode.SHARE);
            assertUuidOrder(chunk, "file_capture_context", Mode.UPDATE);
        }
        assertThat(ids(chunks.get(0), "archival_file")).hasSize(GroupingService.CHUNK_ROWS + 1).contains(source);
        assertThat(ids(chunks.get(0), "file_capture_context")).hasSize(GroupingService.CHUNK_ROWS + 1).contains(source);
        assertThat(ids(chunks.get(1), "archival_file")).containsExactly(source);
        assertThat(ids(chunks.get(1), "archival_record")).hasSize(1);
    }

    // ---- L: linking -----------------------------------------------------------------------------------

    @Test
    void lp7_linkLocksTheFileFirstAndReportsTheRecordFirst() {
        ArchivalRecord r = record();
        sequences.clear();
        rx.records().records().linkFile(rx.admin, r.recordId(), r.version(), LOW, "1", null);
        assertThat(tables(sequences.get(0))).containsExactly("archival_file", "archival_record");
        assertThat(sequences.get(0).get(0).mode()).isEqualTo(Mode.SHARE);
        assertThat(catchThrowable(() -> rx.records().records().linkFile(rx.admin, r.recordId(), r.version(),
                UUID.randomUUID(), null, null))).as("a stale Record is reported before a missing File")
                .isInstanceOf(ConflictException.class);
        assertThat(catchThrowable(() -> rx.records().records().linkFile(rx.admin, r.recordId(), version(r.recordId()),
                UUID.randomUUID(), null, null))).isInstanceOf(NotFoundException.class).hasMessageContaining("The file");
    }

    @Test
    void lp7_linkDecidesByTheFilesStateUnderItsLock() throws Exception {
        ArchivalRecord r = record();
        Connection restricting = hold("UPDATE gas.archival_file SET restriction = 'RESTRICTED', row_version = row_version + 1"
                + " WHERE file_id = ?", LOW);
        var link = async(() -> rx.records().records().linkFile(rx.editor, r.recordId(), r.version(), LOW, null, null));
        awaitWaiterOn(pid(restricting));
        restricting.commit();
        assertThat(failure(link)).isInstanceOf(NotFoundException.class).hasMessageContaining("The file");
        assertThat(linked(r.recordId())).isEmpty();
        assertThat(version(r.recordId())).isEqualTo(r.version());
    }

    // ---- FC: restricting a File and its derivatives (OD-2, D-LP-3) --------------------------------------

    /** LP-11: a derivative recorded after the set was read is found, and the restriction starts again. */
    @Test
    void lp11_aDerivativeAddedMeanwhileIsRestrictedByASecondAttempt() throws Exception {
        derive(TOP, MID);
        derive(LOW, TOP);
        AtomicInteger attempts = new AtomicInteger();
        List<UUID> added = new ArrayList<>();
        rx.fx.faults.armSticky(FaultPoints.Point.AFTER_DERIVATIVES_FOUND, id -> {
            if (attempts.incrementAndGet() == 1) {
                added.add(get(async(() -> ingestDerivative(LOW))));
            }
        });
        sequences.clear();
        assertThat(restrict(MID).restricted()).isTrue();
        assertThat(attempts).hasValue(2);
        for (UUID f : List.of(MID, TOP, LOW, added.get(0))) {
            assertThat(rx.fx.file(f).restricted()).isTrue();
            assertThat(corrections(f)).as("one restriction in the history of each File").isEqualTo(1);
        }
        List<Acquisition> last = sequences.get(sequences.size() - 1);
        assertThat(ids(last, "archival_file")).containsExactlyInAnyOrder(MID, TOP, LOW, added.get(0));
        assertUuidOrder(last, "archival_file", Mode.UPDATE);
    }

    @Test
    void lp11_afterThreeAttemptsNothingIsChangedAndTheConflictIsExplained() {
        AtomicInteger attempts = new AtomicInteger();
        rx.fx.faults.armSticky(FaultPoints.Point.AFTER_DERIVATIVES_FOUND, id -> {
            attempts.incrementAndGet();
            get(async(() -> ingestDerivative(MID)));
        });
        ArchivalFile before = rx.fx.file(MID);
        assertThatThrownBy(() -> restrict(MID)).isInstanceOf(ConflictException.class).hasMessage("Derivative Files of "
                + before.friendlyId() + " were being added while it was being restricted; nothing was changed. Try again.");
        assertThat(attempts).hasValue(3);
        assertThat(rx.fx.file(MID)).isEqualTo(before);
        assertThat(corrections(MID)).isZero();
        assertThat(sql.sql("SELECT count(*) FROM gas.archival_file WHERE restriction = 'RESTRICTED'").query(Long.class).single())
                .isZero();
    }

    /** The explanation names the File, so it must not reach an actor who may no longer see it. */
    @Test
    void lp11_aFileHiddenMeanwhileIsNotFoundEvenAfterThreeAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        rx.fx.faults.armSticky(FaultPoints.Point.AFTER_DERIVATIVES_FOUND, id -> {
            get(async(() -> ingestDerivative(MID)));
            if (attempts.incrementAndGet() == 3) {
                // On another thread: this one is inside the transaction under test.
                get(async(() -> sql.sql("UPDATE gas.archival_file SET restriction = 'RESTRICTED', row_version = row_version + 1"
                        + " WHERE file_id = :f").param("f", MID).update()));
            }
        });
        ArchivalFile f = rx.fx.file(MID);
        assertThatThrownBy(() -> rx.fx.preservation().files().correct(rx.editor, MID, f.version(), f.managedFilename(), 0,
                Restriction.RESTRICTED, null)).isInstanceOf(NotFoundException.class).hasMessageNotContaining(f.friendlyId());
        assertThat(attempts).hasValue(3);
    }

    /** LP-12: once the set is locked, a new derivative waits for the restriction and inherits it. */
    @Test
    void lp12_aDerivativePublishedDuringTheRestrictionInheritsIt() throws Exception {
        derive(TOP, LOW);
        FileOperation upload = receiveDerivative(LOW, "a different invented page".getBytes(StandardCharsets.UTF_8));
        Connection gate = hold("SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE", TOP);
        var restriction = async(() -> restrict(LOW));
        int restrictionPid = awaitWaiterOn(pid(gate));
        var publication = async(() -> rx.fx.process(upload.operationId()));
        awaitWaiterOn(restrictionPid);
        gate.rollback();
        assertThat(get(restriction).restricted()).isTrue();
        assertThat(rx.fx.file(get(publication).fileId()).restricted()).isTrue();
    }

    /** Other corrections keep their single lock; a File that is already restricted locks nothing below it. */
    @Test
    void c6_onlyANewRestrictionLocksDerivatives() {
        derive(TOP, LOW);
        ArchivalFile f = rx.fx.file(LOW);
        sequences.clear();
        f = rx.fx.preservation().files().correct(rx.admin, LOW, f.version(), "renamed.tif", 0, Restriction.NORMAL, null);
        assertThat(ids(sequences.get(0), "archival_file")).containsExactly(LOW);
        f = restrict(LOW);
        assertThat(ids(sequences.get(1), "archival_file")).containsExactly(LOW, TOP);
        rx.fx.preservation().files().correct(rx.admin, LOW, f.version(), "again.tif", 0, Restriction.RESTRICTED, null);
        assertThat(ids(sequences.get(2), "archival_file")).containsExactly(LOW);
        assertThat(rx.fx.file(LOW).managedFilename()).isEqualTo("again.tif");
    }

    // ---- D-LP-6a, D-LP-6b: Files before content ---------------------------------------------------------

    /** D-LP-6a: destroying a derivative in favour of its parent, against a restriction of that parent. */
    @Test
    void lp6a_destructionAndRestrictionOfTheReplacementDoNotDeadlock() throws Exception {
        derive(LOW, TOP);
        ArchivalFile deleted = delete(LOW);
        Connection gate = hold("SELECT 1 FROM gas.file_content WHERE content_id = ? FOR UPDATE", template.contentId());
        var destruction = async(() -> rx.fx.preservation().files().destroy(rx.admin, LOW, deleted.version(), "duplicate", TOP));
        int destructionPid = awaitWaiterOn(pid(gate));
        var restriction = async(() -> restrict(TOP));
        awaitWaiterOn(destructionPid);
        gate.rollback();
        get(destruction);
        assertThat(get(restriction).restricted()).isTrue();
        assertThat(rx.fx.file(LOW).lifecycle()).isEqualTo(FileLifecycle.DESTROYED);
        assertThat(rx.fx.file(LOW).restricted()).isTrue();
    }

    /**
     * D-LP-6b: sharing stored content with a derivative's upload, destruction of another File of that content, and
     * grouping. Sharing must not hold the content while it waits for the parent File that grouping holds.
     */
    @Test
    void lp6b_sharingContentDestructionAndGroupingDoNotFormACycle() throws Exception {
        UUID s = session();
        sessions().addFiles(rx.admin, s, List.of(TOP, LOW, MID));
        start(s, TOP);
        rx.records().grouping().apply(rx.admin, s, TOP);
        ArchivalFile deleted = delete(TOP);
        FileOperation upload = receiveDerivative(LOW, BYTES);
        Connection gate = hold("SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE", MID);
        var grouping = async(() -> rx.records().grouping().apply(rx.admin, s));
        int groupingPid = awaitWaiterOn(pid(gate));
        var sharing = async(() -> rx.fx.process(upload.operationId()));
        int sharingPid = awaitWaiterOn(groupingPid);
        var destruction = async(() -> rx.fx.preservation().files().destroy(rx.admin, TOP, deleted.version(), "duplicate", null));
        awaitDoneOrWaitingOn(destruction, sharingPid);
        gate.rollback();
        assertThat(get(grouping).state()).isEqualTo(GroupingRun.State.COMPLETED);
        assertThat(get(sharing).outcome()).isEqualTo("SHARED_CONTENT");
        get(destruction);
        assertThat(rx.fx.file(TOP).lifecycle()).isEqualTo(FileLifecycle.DESTROYED);
    }

    // ---- terminal references and tracking -----------------------------------------------------------------

    /** Catalog corrections and Record corrections form a chain through their foreign keys, never a cycle. */
    @Test
    void c6_catalogCorrectionsAreTerminalReferences() throws Exception {
        CatalogService catalog = rx.records().catalog();
        Repository repository = catalog.createRepository(rx.admin, "Invented courthouse", null, null);
        Source source = catalog.createSource(rx.admin, sourceInput("Deed Book Q (invented)", null));
        ArchivalRecord r = record();
        Connection gate = hold("SELECT 1 FROM gas.repository WHERE repository_id = ? FOR UPDATE", repository.repositoryId());
        var sourceCorrection = async(() -> catalog.correctSource(rx.admin, source.sourceId(), source.version(),
                sourceInput("Deed Book Q", repository.repositoryId()), null));
        int sourcePid = awaitWaiterOn(pid(gate));
        var recordCorrection = async(() -> rx.records().records().correct(rx.admin, r.recordId(), r.version(),
                new RecordService.RecordInput(null, null, source.sourceId(), null, null, null, null, null, null), null));
        awaitWaiterOn(sourcePid);
        gate.rollback();
        assertThat(get(sourceCorrection).repositoryId()).isEqualTo(repository.repositoryId());
        assertThat(get(recordCorrection).sourceId()).isEqualTo(source.sourceId());
    }

    /** B-2: a lock that was asked for and refused by PostgreSQL is never reported as held. */
    @Test
    void c6_aFailedLockIsRecordedAsAttemptedOnly() throws Exception {
        hold("SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE", MID);
        var ctx = rx.records().context();
        UUID missing = UUID.fromString("40000000-0000-4000-8000-000000000000");
        sequences.clear();
        assertThat(catchThrowable(() -> ctx.tx().executeWithoutResult(status -> {
            sql.sql("SET LOCAL lock_timeout = '200ms'").update();
            ctx.files().lockShared(LOW);
            ctx.files().lockShared(missing);
            ctx.files().lockShared(MID);
        }))).isNotNull();
        assertThat(sequences).hasSize(1);
        assertThat(sequences.get(0)).extracting(Acquisition::outcome)
                .containsExactly(Outcome.HELD, Outcome.NOT_HELD, Outcome.ATTEMPTED);
    }

    /**
     * The control for the schedules above: the statement orders that the services used before C6, as plain SQL, do
     * end in 40P01. (The three-party cycle of the original link order is Lp6LockBehaviourIT's saR1.)
     */
    @Test
    void c6_theOriginalStatementOrdersDeadlock() throws Exception {
        derive(TOP, LOW);
        String add = "INSERT INTO gas.file_capture_context (file_id, capture_session_id, sequence_number, added_at)"
                + " VALUES (?, '%s', %d, now())";
        String a = session().toString();
        String b = session().toString();
        String share = "SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR SHARE";
        String update = "SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR UPDATE";
        String cascade = "UPDATE gas.archival_file SET restriction = 'RESTRICTED', row_version = row_version + 1 WHERE file_id = ?";
        assertDeadlock("two adds in request order", add.formatted(a, 1), LOW, add.formatted(b, 1), TOP,
                add.formatted(b, 2), LOW, add.formatted(a, 2), TOP);
        assertDeadlock("grouping in plan order, and a restriction", share, TOP, update, LOW, cascade, LOW, share, LOW);
        assertDeadlock("destruction naming its replacement late, and a restriction", update, TOP, update, LOW, cascade, LOW,
                "SELECT 1 FROM gas.archival_file WHERE file_id = ? FOR KEY SHARE", LOW);
    }

    /** One session takes its first row, the other takes its first and waits for that; the first then closes the cycle. */
    private void assertDeadlock(String what, String first, UUID r1, String second, UUID r2, String waiting, UUID r3,
                                String closing, UUID r4) throws Exception {
        Connection one = hold(first, r1);
        Connection two = hold(second, r2);
        int onePid = pid(one);
        var waiter = async(() -> execute(two, waiting, r3));
        awaitWaiterOn(onePid);
        var closer = async(() -> execute(one, closing, r4));
        // Whichever session PostgreSQL chooses fails; the other goes on once the victim has rolled back.
        SQLException waiterError = get(waiter);
        SQLException closerError = get(closer);
        SQLException victim = waiterError == null ? closerError : waiterError;
        assertThat((Object) victim).as(what).isNotNull();
        assertThat(victim.getSQLState()).as(what).isEqualTo("40P01");
        assertThat(waiterError == null || closerError == null).as("only one victim").isTrue();
        one.rollback();
        two.rollback();
    }

    /** Runs a statement; returns its error, if any, after rolling back (which releases the other session). */
    private static SQLException execute(Connection c, String statement, UUID id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(statement)) {
            ps.setObject(1, id);
            ps.execute();
            return null;
        } catch (SQLException e) {
            c.rollback();
            return e;
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    private CaptureSessionService sessions() {
        return rx.records().sessions();
    }

    private UUID session() {
        return rx.session("Courthouse visit (invented)").captureSessionId();
    }

    private void start(UUID session, UUID file) {
        sessions().saveMarks(rx.admin, session, List.of(new CaptureSessionService.MarkEdit(file, rx.row(file).version(),
                true, null, null, null)));
    }

    private static CaptureSessionService.MarkEdit page(UUID file, long version, String page) {
        return new CaptureSessionService.MarkEdit(file, version, false, null, page, null);
    }

    private ArchivalRecord record() {
        return rx.records().records().create(rx.admin, new RecordService.RecordInput(null, "Invented", null, null, null,
                null, null, null, null));
    }

    private long version(UUID record) {
        return rx.records().records().get(rx.admin, record).version();
    }

    private static CatalogService.SourceInput sourceInput(String title, UUID repository) {
        return new CatalogService.SourceInput(title, repository, null, null, null, null, null, null);
    }

    private void derive(UUID child, UUID parent) {
        rx.fx.preservation().context().files().insertDerivation(child, parent, "crop");
    }

    private FileOperation receiveDerivative(UUID parent, byte[] bytes) {
        return rx.fx.receive(rx.admin, rx.fx.newBatch(rx.admin), rx.fx.nextKey(), "derivative.tif", bytes, Restriction.NORMAL,
                parent, "crop");
    }

    private UUID ingestDerivative(UUID parent) {
        byte[] bytes = ("derivative " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
        return rx.fx.process(receiveDerivative(parent, bytes).operationId()).fileId();
    }

    private ArchivalFile restrict(UUID file) {
        ArchivalFile f = rx.fx.file(file);
        return rx.fx.preservation().files().correct(rx.admin, file, f.version(), f.managedFilename(), 0,
                Restriction.RESTRICTED, "a living person");
    }

    private ArchivalFile delete(UUID file) {
        return rx.fx.preservation().files().delete(rx.admin, file, rx.fx.file(file).version(), "duplicate");
    }

    private long corrections(UUID file) {
        return sql.sql("SELECT count(*) FROM gas.change_history WHERE object_id = :f AND change_kind = 'CORRECTED'")
                .param("f", file).query(Long.class).single();
    }

    private List<UUID> order(UUID session) {
        return rx.records().context().sessions().rows(session).stream().map(CaptureRow::fileId).toList();
    }

    private List<UUID> linked(UUID record) {
        return rx.records().context().records().links(record).stream().map(RecordFileLink::fileId).toList();
    }

    private static List<String> tables(List<Acquisition> locks) {
        return locks.stream().map(Acquisition::table).toList();
    }

    private static List<UUID> ids(List<Acquisition> locks, String table) {
        return locks.stream().filter(l -> l.table().equals(table)).map(Acquisition::id).toList();
    }

    private static void assertUuidOrder(List<Acquisition> locks, String table, Mode mode) {
        assertThat(ids(locks, table)).isNotEmpty().isSortedAccordingTo(LockSequence::compareUnsigned);
        assertThat(locks).filteredOn(l -> l.table().equals(table)).allMatch(l -> l.mode() == mode);
    }

    /** Runs one statement in a controller transaction that stays open, holding its row. */
    private Connection hold(String statement, UUID id) throws SQLException {
        Connection c = rx.fx.db.connect();
        controllers.add(c);
        // As the application's own connections: the restriction triggers name their tables without a schema.
        try (Statement st = c.createStatement()) {
            st.execute("SET search_path = gas");
        }
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement(statement)) {
            ps.setObject(1, id);
            ps.execute();
        }
        return c;
    }

    private static int pid(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private List<Integer> waitersOn(int blocker) {
        return sql.sql("""
                SELECT pid FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock'
                   AND CAST(:b AS integer) = ANY(pg_blocking_pids(pid))
                """).param("b", blocker).query(Integer.class).list();
    }

    /** Waits until a backend is blocked by {@code blocker}; returns that backend. */
    private int awaitWaiterOn(int blocker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (System.nanoTime() < deadline) {
            List<Integer> waiting = waitersOn(blocker);
            if (!waiting.isEmpty()) {
                return waiting.get(0);
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no backend waited on " + blocker);
    }

    private void awaitDoneOrWaitingOn(CompletableFuture<?> work, int blocker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (!work.isDone() && waitersOn(blocker).isEmpty()) {
            assertThat(System.nanoTime()).as("finished, or blocked by " + blocker).isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private <T> CompletableFuture<T> async(Callable<T> body) {
        CompletableFuture<T> f = new CompletableFuture<>();
        pool.execute(() -> {
            try {
                f.complete(body.call());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    private static <T> T get(CompletableFuture<T> f) {
        try {
            return f.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError("did not succeed: " + (e instanceof ExecutionException ? e.getCause() : e), e);
        }
    }

    private static Throwable failure(CompletableFuture<?> f) throws Exception {
        try {
            f.get(WAIT_SECONDS, TimeUnit.SECONDS);
            throw new AssertionError("succeeded");
        } catch (ExecutionException e) {
            return e.getCause();
        }
    }
}
