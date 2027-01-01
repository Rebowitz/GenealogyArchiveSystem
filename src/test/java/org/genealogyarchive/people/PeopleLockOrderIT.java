package org.genealogyarchive.people;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.LockSequence.Mode;
import org.genealogyarchive.data.LockSequence.Outcome;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PeopleFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The lock sequences of the People writers (clarifications s.5.5.3, W6 to W9; LO-1, the WP2 part) and their races on real
 * PostgreSQL: one open decision per pair (CR-7), opposite argument orders, and changes that meet on a Person, a Name or a
 * Record. As in C6RecordsLockOrderIT, a controller connection holds one row, who waits for whom is read from
 * {@code pg_blocking_pids}, and only then is it released. A deadlock reaches the test as a failure.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PeopleLockOrderIT {

    private static final int WAIT_SECONDS = 30;

    PeopleFixture f;
    ExecutorService pool;
    final List<Connection> controllers = new ArrayList<>();
    final List<List<Acquisition>> sequences = new CopyOnWriteArrayList<>();
    AutoCloseable observer;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException, SQLException {
        f = PeopleFixture.withPoolSize(temp, 10);
        pool = Executors.newCachedThreadPool();
        openAllConnections(10);
        observer = LockSequence.observe(s -> {
            if (!s.isEmpty()) {
                sequences.add(s);
            }
        });
    }

    @BeforeEach
    void clear() {
        sequences.clear();
    }

    @AfterEach
    void releaseControllers() throws SQLException {
        for (Connection c : controllers) {
            c.close();
        }
        controllers.clear();
    }

    @AfterAll
    void tearDown() throws Exception {
        observer.close();
        pool.shutdownNow();
        pool.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS);
        f.close();
    }

    // ---- LO-1: recorded sequences --------------------------------------------------------------------

    private List<String> locksOf(Runnable action) {
        sequences.clear();
        action.run();
        assertThat(sequences).as("one transaction").hasSize(1);
        return sequences.get(0).stream().map(a -> a.level() + " " + a.mode() + (a.outcome() == Outcome.HELD ? "" : " " + a.outcome())).toList();
    }

    private void assertPersonsInUuidOrder() {
        List<UUID> persons = sequences.get(0).stream().filter(a -> a.level() == Level.L2_PERSON).map(Acquisition::id).toList();
        assertThat(persons).hasSize(2).containsExactlyElementsOf(LockSequence.ordered(persons));
    }

    private static final String SHARE = Level.L2_PERSON + " " + Mode.SHARE;
    private static final String UPDATE = Level.L2_PERSON + " " + Mode.UPDATE;
    private static final String PROPOSAL = Level.L5_IDENTITY_PROPOSAL + " " + Mode.UPDATE;

    @Test
    void lo1_w6_anIdentityDecisionLocksBothPersonsThenTheProposal() {
        Person a = f.person("W6 A");
        Person b = f.person("W6 B");
        for (boolean swapped : new boolean[] {false, true}) {
            Person x = swapped ? b : a;
            Person y = swapped ? a : b;
            IdentityProposal[] p = new IdentityProposal[1];
            assertThat(locksOf(() -> p[0] = f.identity().propose(f.editor, x.personId(), y.personId(), "why"))).containsExactly(SHARE, SHARE, PROPOSAL);
            assertPersonsInUuidOrder();
            assertThat(locksOf(() -> p[0] = f.identity().resolve(f.editor, p[0].proposalId(), p[0].version(), null))).containsExactly(SHARE, SHARE, PROPOSAL);
            assertPersonsInUuidOrder();
            assertThat(locksOf(() -> f.identity().reject(f.editor, p[0].proposalId(), p[0].version(), null))).containsExactly(SHARE, SHARE, PROPOSAL);
        }
    }

    @Test
    void lo1_w7_aRelationshipLocksTheRecordThenBothPersons() {
        Person a = f.person("W7 A");
        Person b = f.person("W7 B");
        ArchivalRecord r = f.record(Restriction.NORMAL);
        Details found = new Details(null, null, null, new ProvenanceInput(r.friendlyId(), null, null));
        String record = Level.L1_RECORD + " " + Mode.SHARE;
        for (boolean swapped : new boolean[] {false, true}) {
            PersonRelationship[] x = new PersonRelationship[1];
            assertThat(locksOf(() -> x[0] = f.relationships().create(f.editor, "SPOUSE", (swapped ? b : a).personId(), (swapped ? a : b).personId(), found)))
                    .containsExactly(record, SHARE, SHARE);
            assertPersonsInUuidOrder();
            assertThat(locksOf(() -> x[0] = f.relationships().correct(f.editor, x[0].relationshipId(), x[0].version(),
                    new Details(null, "1847", null, found.provenance()), null))).containsExactly(record, SHARE, SHARE);
            assertThat(locksOf(() -> f.relationships().withdraw(f.editor, x[0].relationshipId(), x[0].version(), null))).containsExactly(SHARE, SHARE);
            assertPersonsInUuidOrder();
        }
    }

    @Test
    void lo1_w8_aNameLocksItsPersonInTheModeItNeeds() {
        Person p = f.person("W8 Example");
        PersonName n = f.names(p).get(0);
        ArchivalRecord r = f.record(Restriction.NORMAL);
        assertThat(locksOf(() -> f.persons().addName(f.editor, p.personId(), new NameInput("W8 Sample", null, null, null, null, null, null, null,
                new ProvenanceInput(r.friendlyId(), null, null))))).containsExactly(Level.L1_RECORD + " " + Mode.SHARE, SHARE);
        PersonName[] c = new PersonName[1];
        assertThat(locksOf(() -> c[0] = f.persons().correctName(f.editor, p.personId(), n.personNameId(), n.version(), NameInput.of("W8 Changed", null),
                null))).containsExactly(SHARE);
        assertThat(locksOf(() -> f.persons().prefer(f.editor, p.personId(), p.version(), null, null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> c[0] = f.persons().deleteName(f.editor, p.personId(), n.personNameId(), c[0].version(), null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> f.persons().restoreName(f.editor, p.personId(), n.personNameId(), c[0].version(), null))).containsExactly(SHARE);
    }

    @Test
    void lo1_w9_aPersonsOwnRowIsLockedForUpdate() {
        Person p = f.person("W9 Example");
        Person[] c = new Person[1];
        assertThat(locksOf(() -> c[0] = f.persons().correct(f.editor, p.personId(), p.version(), LivingStatus.LIVING, null, null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> c[0] = f.persons().delete(f.editor, p.personId(), c[0].version(), null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> f.persons().restore(f.editor, p.personId(), c[0].version(), null))).containsExactly(UPDATE);
    }

    // ---- races ----------------------------------------------------------------------------------------

    /** CR-7 for identities: of two decisions about one pair, entered in opposite orders at once, one is stored. */
    @Test
    void cr7_twoDecisionsAboutOnePairHaveOneWinner() throws Exception {
        Person a = f.person("Pair A");
        Person b = f.person("Pair B");
        // The controller has inserted an open proposal for the pair; both services wait at the unique index.
        Connection gate = hold("INSERT INTO gas.person_identity_proposal (proposal_id, person_low_id, person_high_id, state, proposed_at, created_at)"
                + " SELECT gen_random_uuid(), least(:1, :2), greatest(:1, :2), 'PROPOSED', now(), now()", a.personId(), b.personId());
        var one = async(() -> f.identity().propose(f.editor, a.personId(), b.personId(), null));
        var two = async(() -> f.identity().decideSame(f.rx.admin, b.personId(), a.personId(), null));
        awaitWaitersOn(pid(gate), 2);
        gate.rollback();
        List<Object> outcomes = List.of(outcome(one), outcome(two));
        assertThat(outcomes).filteredOn(IdentityProposal.class::isInstance).hasSize(1);
        assertThat(outcomes).filteredOn(ConflictException.class::isInstance).hasSize(1);
        assertThat(f.identity().ofPerson(f.viewer, a.personId()).decisions()).hasSize(1);
        assertThat(f.sql.sql("SELECT count(*) FROM gas.change_history WHERE object_type = 'person_identity_proposal'"
                + " AND field_changes::text LIKE :p").param("p", "%" + a.friendlyId() + "%").query(Long.class).single()).as("the loser left nothing").isEqualTo(1);
    }

    /** SEC-008: two researchers decide one proposal at the same moment; the second is told. */
    @Test
    void twoStepsOfOneProposalHaveOneWinner() throws Exception {
        Person a = f.person("Step A");
        IdentityProposal p = f.identity().propose(f.editor, a.personId(), f.person("Step B").personId(), null);
        Connection gate = hold("SELECT 1 FROM gas.person_identity_proposal WHERE proposal_id = :1 FOR UPDATE", p.proposalId());
        var resolve = async(() -> f.identity().resolve(f.editor, p.proposalId(), p.version(), null));
        int first = awaitWaitersOn(pid(gate), 1).get(0);
        var reject = async(() -> f.identity().reject(f.admin, p.proposalId(), p.version(), null));
        awaitWaitersOn(first, 1);
        gate.rollback();
        List<Object> outcomes = List.of(outcome(resolve), outcome(reject));
        assertThat(outcomes).filteredOn(IdentityProposal.class::isInstance).hasSize(1);
        assertThat(outcomes).filteredOn(ConflictException.class::isInstance).hasSize(1);
    }

    /** On a busy machine opening a connection can take seconds; the tests hold up to ten at once and measure waits for rows. */
    private void openAllConnections(int count) throws SQLException {
        List<Connection> open = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                open.add(f.rx.fx.ds.getConnection());
            }
        } finally {
            for (Connection c : open) {
                c.close();
            }
        }
    }

    /** W6 and W7 on one pair, each with the Persons in opposite orders, together with changes of both Persons (W9). */
    @Test
    void decisionsRelationshipsAndCorrectionsOfOnePairDoNotDeadlock() throws Exception {
        for (int round = 0; round < 5; round++) {
            Person a = f.person("Crossing A");
            Person b = f.person("Crossing B");
            Connection gate = hold("SELECT 1 FROM gas.person WHERE person_id IN (:1, :2) ORDER BY person_id FOR UPDATE", a.personId(), b.personId());
            List<CompletableFuture<?>> work = List.of(
                    async(() -> f.relationships().create(f.editor, "SPOUSE", a.personId(), b.personId(), Details.NONE)),
                    async(() -> f.persons().correct(f.editor, a.personId(), a.version(), LivingStatus.LIVING, null, null)),
                    async(() -> f.relationships().create(f.editor, "SIBLING", b.personId(), a.personId(), Details.NONE)),
                    async(() -> f.persons().correct(f.editor, b.personId(), b.version(), LivingStatus.LIVING, null, null)),
                    async(() -> f.identity().propose(f.editor, b.personId(), a.personId(), null)),
                    async(() -> f.identity().decideSame(f.editor, a.personId(), b.personId(), null)));
            awaitAllWaiting(work.size());
            gate.rollback();
            List<Object> outcomes = new ArrayList<>();
            for (CompletableFuture<?> w : work) {
                outcomes.add(outcome(w));
            }
            assertThat(outcomes).filteredOn(Throwable.class::isInstance).as("only the second decision is refused").singleElement()
                    .isInstanceOf(ConflictException.class);
            assertThat(f.relationships().ofPerson(f.viewer, a.personId())).hasSize(2);
        }
    }

    /** A Person deleted while a relationship waits for them is not related any more. */
    @Test
    void aRelationshipDecidesByTheStateUnderItsLock() throws Exception {
        Person a = f.person("Deleted Meanwhile");
        Person b = f.person("Remaining");
        Connection deleting = hold("UPDATE gas.person SET lifecycle = 'DELETED', deleted_at = now(), row_version = row_version + 1 WHERE person_id = :1",
                a.personId());
        var relate = async(() -> f.relate("SPOUSE", b, a));
        awaitWaitersOn(pid(deleting), 1);
        deleting.commit();
        assertThat(outcome(relate)).isInstanceOf(RuleViolationException.class).asString().contains("is deleted");
        assertThat(f.relationships().ofPerson(f.viewer, b.personId())).isEmpty();
    }

    /** A Record deleted while a Name waits for it is not named as its provenance. */
    @Test
    void provenanceDecidesByTheStateOfTheRecordUnderItsLock() throws Exception {
        ArchivalRecord r = f.record(Restriction.NORMAL);
        Person p = f.person("Provenance Example");
        Connection deleting = hold("UPDATE gas.archival_record SET lifecycle = 'DELETED', deleted_at = now(), row_version = row_version + 1"
                + " WHERE record_id = :1", r.recordId());
        var add = async(() -> f.persons().addName(f.editor, p.personId(), new NameInput("Other", null, null, null, null, null, null, null,
                new ProvenanceInput(r.friendlyId(), null, null))));
        awaitWaitersOn(pid(deleting), 1);
        deleting.commit();
        assertThat(outcome(add)).isInstanceOf(RuleViolationException.class).asString().contains("is deleted");
        assertThat(f.names(p)).hasSize(1);
    }

    /** Names are added side by side; they share the Person and may share a place in the list, which then goes by time. */
    @Test
    void namesAddedAtOnceAreAllKept() throws Exception {
        Person p = f.person("Many Names");
        Connection gate = hold("SELECT 1 FROM gas.person WHERE person_id = :1 FOR UPDATE", p.personId());
        List<CompletableFuture<?>> work = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String name = "Name " + i;
            work.add(async(() -> f.persons().addName(f.editor, p.personId(), NameInput.of(name, null))));
        }
        awaitAllWaiting(4);
        gate.rollback();
        for (CompletableFuture<?> w : work) {
            assertThat(outcome(w)).isInstanceOf(PersonName.class);
        }
        assertThat(f.names(p)).extracting(PersonName::nameAsWritten).hasSize(5).contains("Name 0", "Name 1", "Name 2", "Name 3");
        assertThat(f.names(p)).as("the same order each time").isEqualTo(f.names(p));
    }

    /** Preferring a Name and deleting it at once leaves no Person who prefers a deleted Name. */
    @Test
    void preferringAndDeletingOneNameDoNotCross() throws Exception {
        Person p = f.person("Crossed Example");
        PersonName n = f.persons().addName(f.editor, p.personId(), NameInput.of("Crossed Sample", null));
        Connection gate = hold("SELECT 1 FROM gas.person WHERE person_id = :1 FOR UPDATE", p.personId());
        var prefer = async(() -> f.persons().prefer(f.editor, p.personId(), p.version(), n.personNameId(), null));
        int first = awaitWaitersOn(pid(gate), 1).get(0);
        var delete = async(() -> f.persons().deleteName(f.editor, p.personId(), n.personNameId(), n.version(), null));
        awaitWaitersOn(first, 1);
        gate.rollback();
        outcome(prefer);
        outcome(delete);
        assertThat(f.sql.sql("SELECT count(*) FROM gas.person p JOIN gas.person_name n ON n.person_name_id = p.display_name_id"
                + " WHERE n.lifecycle = 'DELETED'").query(Long.class).single()).isZero();
    }

    // ---- helpers --------------------------------------------------------------------------------------

    /** Runs one statement in a controller transaction that stays open. {@code :1} and {@code :2} stand for the ids. */
    private Connection hold(String statement, UUID... ids) throws SQLException {
        Connection c = f.rx.fx.db.connect();
        controllers.add(c);
        try (Statement st = c.createStatement()) {
            st.execute("SET search_path = gas");
        }
        c.setAutoCommit(false);
        String text = statement;
        for (int i = 0; i < ids.length; i++) {
            text = text.replace(":" + (i + 1), "'" + ids[i] + "'::uuid");
        }
        try (PreparedStatement ps = c.prepareStatement(text)) {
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

    private List<Integer> awaitWaitersOn(int blocker, int count) throws Exception {
        return await(count, "pid IN (SELECT a.pid FROM pg_stat_activity a WHERE " + blocker + " = ANY(pg_blocking_pids(a.pid)))");
    }

    private void awaitAllWaiting(int count) throws Exception {
        await(count, "true");
    }

    private List<Integer> await(int count, String which) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        List<Integer> waiting = List.of();
        while (System.nanoTime() < deadline) {
            waiting = f.sql.sql("SELECT pid FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock' AND " + which)
                    .query(Integer.class).list();
            if (waiting.size() >= count) {
                return waiting;
            }
            Thread.sleep(20);
        }
        throw new AssertionError(waiting.size() + " of " + count + " waited");
    }

    private <T> CompletableFuture<T> async(Callable<T> body) {
        CompletableFuture<T> future = new CompletableFuture<>();
        pool.execute(() -> {
            try {
                future.complete(body.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future;
    }

    /** The result, or the refusal. Anything but a refusal by the rules, a deadlock above all, fails the test. */
    private static Object outcome(CompletableFuture<?> work) throws Exception {
        try {
            return work.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            assertThat(e.getCause()).isInstanceOfAny(ConflictException.class, RuleViolationException.class);
            return e.getCause();
        }
    }
}
