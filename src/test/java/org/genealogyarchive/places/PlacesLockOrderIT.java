package org.genealogyarchive.places;

import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.LockSequence.Acquisition;
import org.genealogyarchive.data.LockSequence.Level;
import org.genealogyarchive.data.LockSequence.Mode;
import org.genealogyarchive.data.LockSequence.Outcome;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonService;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PlacesFixture;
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
import java.util.HashSet;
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
 * The lock sequences of the Place writers (clarifications s.5.5.3, W13; LO-1, the WP3 part) and their races on real
 * PostgreSQL: links in opposite directions, changes that meet on a Place, a Name, a link or a Record, and the waits that
 * foreign keys and unique keys cause. The method is that of PeopleLockOrderIT: a controller connection holds one row, who
 * waits for whom is read from {@code pg_blocking_pids}, and only then is it released. A deadlock reaches the test as a failure.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlacesLockOrderIT {

    private static final int WAIT_SECONDS = 30;

    PlacesFixture f;
    ExecutorService pool;
    final List<Connection> controllers = new ArrayList<>();
    final List<List<Acquisition>> sequences = new CopyOnWriteArrayList<>();
    AutoCloseable observer;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException, SQLException {
        f = PlacesFixture.withPoolSize(temp, 10);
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

    private void assertPlacesInUuidOrder() {
        List<UUID> places = sequences.get(0).stream().filter(a -> a.level() == Level.L2_PLACE).map(Acquisition::id).toList();
        assertThat(places).hasSize(2).containsExactlyElementsOf(LockSequence.ordered(places));
    }

    private static final String RECORD = Level.L1_RECORD + " " + Mode.SHARE;
    private static final String SHARE = Level.L2_PLACE + " " + Mode.SHARE;
    private static final String UPDATE = Level.L2_PLACE + " " + Mode.UPDATE;

    @Test
    void lo1_w13_aLinkLocksTheRecordThenBothPlacesInUuidOrder() {
        Place a = f.place("W13 A");
        Place b = f.place("W13 B");
        ArchivalRecord r = f.people.record(Restriction.NORMAL);
        ProvenanceInput found = new ProvenanceInput(r.friendlyId(), null, null);
        for (boolean swapped : new boolean[] {false, true}) {
            JurisdictionLink[] l = new JurisdictionLink[1];
            assertThat(locksOf(() -> l[0] = f.links().create(f.editor, (swapped ? b : a).placeId(), (swapped ? a : b).placeId(),
                    new Details(JurisdictionKind.CIVIL, null, "1838", null, found)))).containsExactly(RECORD, SHARE, SHARE);
            assertPlacesInUuidOrder();
            assertThat(locksOf(() -> l[0] = f.links().correct(f.editor, l[0].linkId(), l[0].version(), new Details(JurisdictionKind.OTHER, null, "1838", null,
                    found), null))).containsExactly(RECORD, SHARE, SHARE);
            assertPlacesInUuidOrder();
            assertThat(locksOf(() -> l[0] = f.interpret(l[0], LinkDate.VALID_FROM, PlacesFixture.year("1838")))).containsExactly(SHARE, SHARE);
            assertPlacesInUuidOrder();
            assertThat(locksOf(() -> f.links().withdraw(f.editor, l[0].linkId(), l[0].version(), null))).containsExactly(SHARE, SHARE);
            assertPlacesInUuidOrder();
        }
    }

    @Test
    void lo1_w13_aNameLocksItsPlaceInTheModeItNeeds() {
        Place p = f.place("W13 Names");
        PlaceName n = f.names(p).get(0);
        ArchivalRecord r = f.people.record(Restriction.NORMAL);
        PlaceName[] c = new PlaceName[1];
        assertThat(locksOf(() -> f.places().addName(f.editor, p.placeId(), new NameInput("W13 Other", null, null, null,
                new ProvenanceInput(r.friendlyId(), null, null))))).containsExactly(RECORD, SHARE);
        assertThat(locksOf(() -> c[0] = f.places().correctName(f.editor, p.placeId(), n.placeNameId(), n.version(), new NameInput("W13 Changed", null, "1838",
                null, ProvenanceInput.NONE), null))).containsExactly(SHARE);
        assertThat(locksOf(() -> c[0] = f.places().interpretNameDate(f.editor, p.placeId(), n.placeNameId(), c[0].version(), NameDate.VALID_FROM,
                PlacesFixture.year("1838"), InterpretationOrigin.RESEARCHER))).containsExactly(SHARE);
        assertThat(locksOf(() -> f.places().prefer(f.editor, p.placeId(), p.version(), null, null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> c[0] = f.places().deleteName(f.editor, p.placeId(), n.placeNameId(), c[0].version(), null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> f.places().restoreName(f.editor, p.placeId(), n.placeNameId(), c[0].version(), null))).containsExactly(SHARE);
    }

    @Test
    void lo1_w13_aPlacesOwnRowIsLockedForUpdateAndANewOneLocksOnlyItsRecord() {
        ArchivalRecord r = f.people.record(Restriction.NORMAL);
        Place[] c = new Place[1];
        assertThat(locksOf(() -> c[0] = f.places().create(f.editor, PlaceInput.NONE, new NameInput("W13 Own", null, null, null,
                new ProvenanceInput(r.friendlyId(), null, null))))).containsExactly(RECORD);
        assertThat(locksOf(() -> c[0] = f.places().correct(f.editor, c[0].placeId(), c[0].version(), PlaceInput.ofType("COUNTY"), null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> c[0] = f.places().delete(f.editor, c[0].placeId(), c[0].version(), null))).containsExactly(UPDATE);
        assertThat(locksOf(() -> f.places().restore(f.editor, c[0].placeId(), c[0].version(), null))).containsExactly(UPDATE);
    }

    // ---- races ----------------------------------------------------------------------------------------

    /** Links in both directions and changes of both Places, all at once. The two opposite links both stay: a cycle is no error. */
    @Test
    void linksInOppositeDirectionsAndCorrectionsDoNotDeadlock() throws Exception {
        for (int round = 0; round < 5; round++) {
            Place a = f.place("Crossing A");
            Place b = f.place("Crossing B");
            Connection gate = hold("SELECT 1 FROM gas.place WHERE place_id IN (:1, :2) ORDER BY place_id FOR UPDATE", a.placeId(), b.placeId());
            List<CompletableFuture<?>> work = List.of(
                    async(() -> f.link(a, b)),
                    async(() -> f.places().correct(f.editor, a.placeId(), a.version(), PlaceInput.ofType("COUNTY"), null)),
                    async(() -> f.link(b, a)),
                    async(() -> f.places().correct(f.editor, b.placeId(), b.version(), PlaceInput.ofType("COUNTY"), null)),
                    async(() -> f.places().addName(f.editor, a.placeId(), NameInput.of("Crossing A II", null))));
            awaitAllWaiting(work.size());
            gate.rollback();
            for (CompletableFuture<?> w : work) {
                assertThat(outcome(w)).isNotInstanceOf(Throwable.class);
            }
            assertThat(f.links().cycles(f.viewer, a.placeId()).cycles()).hasSize(1);
        }
    }

    /** A Place deleted while a link waits for it is not linked any more. */
    @Test
    void aLinkDecidesByTheStateUnderItsLock() throws Exception {
        Place a = f.place("Deleted Meanwhile");
        Place b = f.place("Remaining");
        Connection deleting = hold("UPDATE gas.place SET lifecycle = 'DELETED', deleted_at = now(), row_version = row_version + 1 WHERE place_id = :1", a.placeId());
        var link = async(() -> f.link(b, a));
        awaitWaitersOn(pid(deleting), 1);
        deleting.commit();
        assertThat(outcome(link)).isInstanceOf(RuleViolationException.class).asString().contains("is deleted");
        assertThat(f.within(b)).isEmpty();
    }

    /** A Record deleted while a Place writer waits for it is not named as provenance, and nothing of the new Place is left. */
    @Test
    void provenanceDecidesByTheStateOfTheRecordUnderItsLock() throws Exception {
        ArchivalRecord r = f.people.record(Restriction.NORMAL);
        Connection deleting = hold("UPDATE gas.archival_record SET lifecycle = 'DELETED', deleted_at = now(), row_version = row_version + 1"
                + " WHERE record_id = :1", r.recordId());
        var create = async(() -> f.places().create(f.editor, PlaceInput.NONE, new NameInput("Half Made", null, "1838", null,
                new ProvenanceInput(r.friendlyId(), null, null))));
        awaitWaitersOn(pid(deleting), 1);
        deleting.commit();
        assertThat(outcome(create)).isInstanceOf(RuleViolationException.class).asString().contains("is deleted");
        assertThat(f.places().list(f.admin, "half made", null, true, 50)).isEmpty();
    }

    /**
     * Finding 115-01: what is withheld is judged on the state that is changed. Here the correction waits while the link gets a
     * restricted source; it carries the number of the version that this makes, as only a guess could.
     */
    @Test
    void aSourceThatIsWithheldMeanwhileIsNotErased() throws Exception {
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        Place a = f.place("Sourced Meanwhile");
        Place b = f.place("Sourced Above");
        JurisdictionLink l = f.link(a, b);
        Connection naming = hold("SELECT 1 FROM gas.place WHERE place_id IN (:1, :2) FOR UPDATE", a.placeId(), b.placeId());
        var correction = async(() -> f.links().correct(f.editor, l.linkId(), l.version() + 1, new Details(JurisdictionKind.OTHER, null, null, null,
                ProvenanceInput.NONE), null));
        awaitWaitersOn(pid(naming), 1);
        try (PreparedStatement ps = naming.prepareStatement("UPDATE gas.jurisdiction_link SET record_id = ?, row_version = row_version + 1"
                + " WHERE jurisdiction_link_id = ?")) {
            ps.setObject(1, hidden.recordId());
            ps.setObject(2, l.linkId());
            assertThat(ps.executeUpdate()).isEqualTo(1);
        }
        naming.commit();
        assertThat(outcome(correction)).isInstanceOf(ConflictException.class);
        assertThat(f.stored(l).recordId()).isEqualTo(hidden.recordId());
    }

    /** SEC-008: two researchers change one link, or one Place, at the same moment; the second is told. */
    @Test
    void twoChangesOfOneRowHaveOneWinner() throws Exception {
        Place a = f.place("Twice Changed");
        JurisdictionLink l = f.link(a, f.place("Twice Within"));
        Connection gate = hold("SELECT 1 FROM gas.jurisdiction_link WHERE jurisdiction_link_id = :1 FOR UPDATE", l.linkId());
        var withdraw = async(() -> f.links().withdraw(f.editor, l.linkId(), l.version(), null));
        int first = awaitWaitersOn(pid(gate), 1).get(0);
        var correct = async(() -> f.links().correct(f.admin, l.linkId(), l.version(), Details.of(JurisdictionKind.MILITARY), null));
        awaitWaitersOn(first, 1);
        gate.rollback();
        assertOneWinner(JurisdictionLink.class, withdraw, correct);

        Connection place = hold("SELECT 1 FROM gas.place WHERE place_id = :1 FOR UPDATE", a.placeId());
        var delete = async(() -> f.places().delete(f.editor, a.placeId(), a.version(), null));
        first = awaitWaitersOn(pid(place), 1).get(0);
        var retype = async(() -> f.places().correct(f.admin, a.placeId(), a.version(), PlaceInput.ofType("STATE"), null));
        awaitWaitersOn(first, 1);
        place.rollback();
        assertOneWinner(Place.class, delete, retype);
    }

    private static void assertOneWinner(Class<?> won, CompletableFuture<?> one, CompletableFuture<?> two) throws Exception {
        List<Object> outcomes = List.of(outcome(one), outcome(two));
        assertThat(outcomes).filteredOn(won::isInstance).hasSize(1);
        assertThat(outcomes).filteredOn(ConflictException.class::isInstance).hasSize(1);
    }

    /** Names added side by side may share a place in the list; the row tells them apart (111-01). */
    @Test
    void namesAddedAtOnceAreAllKeptAndToldApart() throws Exception {
        Place p = f.place("Many Names");
        Connection gate = hold("SELECT 1 FROM gas.place_name_type WHERE code IN ('CURRENT', 'HISTORICAL') FOR UPDATE");
        var one = async(() -> f.places().addName(f.editor, p.placeId(), NameInput.of("Twin Wording", "CURRENT")));
        var two = async(() -> f.places().addName(f.admin, p.placeId(), NameInput.of("Twin Wording", "HISTORICAL")));
        awaitWaitersOn(pid(gate), 2);
        gate.rollback();
        PlaceName a = (PlaceName) outcome(one);
        PlaceName b = (PlaceName) outcome(two);
        assertThat(a.sequenceNumber()).as("the places collide").isEqualTo(b.sequenceNumber()).isEqualTo(2);
        Place now = f.places().prefer(f.editor, p.placeId(), p.version(), a.placeNameId(), null);
        now = f.places().prefer(f.editor, p.placeId(), now.version(), b.placeNameId(), null);
        assertThat(now.displayNameId()).isEqualTo(b.placeNameId());
        List<ChangeRecord> history = f.historyOf(p);
        assertThat(history.get(history.size() - 1).fieldChanges()).singleElement().satisfies(x -> {
            assertThat(x.before()).contains(a.placeNameId().toString().substring(24));
            assertThat(x.after()).contains(b.placeNameId().toString().substring(24));
        });
    }

    /** Preferring a Name and deleting it at once leaves no Place that prefers a deleted Name. */
    @Test
    void preferringAndDeletingOneNameDoNotCross() throws Exception {
        Place p = f.place("Crossed Place");
        PlaceName n = f.places().addName(f.editor, p.placeId(), NameInput.of("Crossed Name", null));
        Connection gate = hold("SELECT 1 FROM gas.place WHERE place_id = :1 FOR UPDATE", p.placeId());
        var prefer = async(() -> f.places().prefer(f.editor, p.placeId(), p.version(), n.placeNameId(), null));
        int first = awaitWaitersOn(pid(gate), 1).get(0);
        var delete = async(() -> f.places().deleteName(f.editor, p.placeId(), n.placeNameId(), n.version(), null));
        awaitWaitersOn(first, 1);
        gate.rollback();
        outcome(prefer);
        outcome(delete);
        assertThat(f.sql.sql("SELECT count(*) FROM gas.place p JOIN gas.place_name n ON n.place_name_id = p.display_name_id WHERE n.lifecycle = 'DELETED'")
                .query(Long.class).single()).isZero();
    }

    /** One code for a place type, entered twice at once: the second waits at the key and is refused like any duplicate. */
    @Test
    void oneCodeOfAPlaceTypeHasOneWinner() throws Exception {
        Connection gate = hold("INSERT INTO gas.place_type (code, label, category) VALUES ('RACED', 'Gate', 'OTHER')");
        var one = async(() -> f.all().placeTypes().add(f.admin, "RACED", "One", PlaceType.Category.LOCALITY, null));
        var two = async(() -> f.all().placeTypes().add(f.admin, "RACED", "Two", PlaceType.Category.OTHER, null));
        awaitWaitersOn(pid(gate), 2);
        gate.rollback();
        List<Object> outcomes = List.of(outcome(one), outcome(two));
        assertThat(outcomes).filteredOn(PlaceType.class::isInstance).hasSize(1);
        assertThat(outcomes).filteredOn(RuleViolationException.class::isInstance).hasSize(1);
    }

    /** The foreign key to a type takes KEY SHARE, so a type that is being relabelled holds up nobody who uses it. */
    @Test
    void relabellingATypeHoldsUpNobodyWhoUsesIt() throws Exception {
        Connection relabel = hold("UPDATE gas.place_type SET label = 'County (held)', row_version = row_version + 1 WHERE code = 'COUNTY'");
        assertThat(outcome(async(() -> f.county("Uses The Type")))).isInstanceOf(Place.class);
        relabel.rollback();
    }

    @Test
    void placesCreatedAtOnceGetDifferentIds() throws Exception {
        List<CompletableFuture<?>> work = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            work.add(async(() -> f.county("Side By Side")));
        }
        HashSet<String> ids = new HashSet<>();
        for (CompletableFuture<?> w : work) {
            ids.add(((Place) outcome(w)).friendlyId());
        }
        assertThat(ids).hasSize(8);
    }

    /** People and Places found in one Record are entered side by side; they only share the Record. */
    @Test
    void peopleAndPlacesShareARecordWithoutWaiting() throws Exception {
        ArchivalRecord r = f.people.record(Restriction.NORMAL);
        Connection sharing = hold("SELECT 1 FROM gas.archival_record WHERE record_id = :1 FOR SHARE", r.recordId());
        ProvenanceInput found = new ProvenanceInput(r.friendlyId(), null, null);
        var place = async(() -> f.places().create(f.editor, PlaceInput.NONE, new NameInput("Shared Record Place", null, null, null, found)));
        var person = async(() -> f.people.persons().create(f.editor, null, null, new PersonService.NameInput("Shared Record Person", null, null, null, null, null,
                null, null, found)));
        assertThat(outcome(place)).isInstanceOf(Place.class);
        assertThat(outcome(person)).isInstanceOf(Person.class);
        sharing.rollback();
    }

    /** On a busy machine opening a connection can take seconds; the tests hold up to ten at once and measure waits for rows. */
    private void openAllConnections(int count) throws SQLException {
        List<Connection> open = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                open.add(f.people.rx.fx.ds.getConnection());
            }
        } finally {
            for (Connection c : open) {
                c.close();
            }
        }
    }

    // ---- helpers --------------------------------------------------------------------------------------

    /** Runs one statement in a controller transaction that stays open. {@code :1} and {@code :2} stand for the ids. */
    private Connection hold(String statement, UUID... ids) throws SQLException {
        Connection c = f.people.rx.fx.db.connect();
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
