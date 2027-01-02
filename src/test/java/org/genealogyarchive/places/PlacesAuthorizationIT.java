package org.genealogyarchive.places;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.ProvenanceView;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Citation;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * SEC-002, SEC-003 and SEC-007 for Places. Places themselves have no restriction (D4-16). What may not show is the restricted
 * Record, or its Citation, in which something about a Place was found.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlacesAuthorizationIT {

    PlacesFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private interface Call {
        void as(Actor actor);
    }

    private Map<String, Call> writes(Place p, PlaceName n, JurisdictionLink l, Place other) {
        Map<String, Call> w = new LinkedHashMap<>();
        UUID id = p.placeId();
        Details civil = Details.of(JurisdictionKind.CIVIL);
        w.put("create", a -> f.places().create(a, PlaceInput.NONE, null));
        w.put("correct", a -> f.places().correct(a, id, p.version(), PlaceInput.ofType("STATE"), null));
        w.put("prefer", a -> f.places().prefer(a, id, p.version(), null, null));
        w.put("delete", a -> f.places().delete(a, id, p.version(), null));
        w.put("restore", a -> f.places().restore(a, id, p.version(), null));
        w.put("addName", a -> f.places().addName(a, id, NameInput.of("x", null)));
        w.put("correctName", a -> f.places().correctName(a, id, n.placeNameId(), n.version(), NameInput.of("x", null), null));
        w.put("interpretNameDate", a -> f.places().interpretNameDate(a, id, n.placeNameId(), n.version(), NameDate.VALID_FROM, PlacesFixture.year("1838"),
                InterpretationOrigin.RESEARCHER));
        w.put("deleteName", a -> f.places().deleteName(a, id, n.placeNameId(), n.version(), null));
        w.put("restoreName", a -> f.places().restoreName(a, id, n.placeNameId(), n.version(), null));
        w.put("link", a -> f.links().create(a, id, other.placeId(), civil));
        w.put("link to itself", a -> f.links().create(a, id, id, civil));
        w.put("correct link", a -> f.links().correct(a, l.linkId(), l.version(), civil, null));
        w.put("interpret link", a -> f.links().interpretDate(a, l.linkId(), l.version(), LinkDate.VALID_FROM, PlacesFixture.year("1838"),
                InterpretationOrigin.RESEARCHER));
        w.put("withdraw", a -> f.links().withdraw(a, l.linkId(), l.version(), null));
        return w;
    }

    private Map<String, Call> reads(Place p, JurisdictionLink l) {
        Map<String, Call> m = new LinkedHashMap<>();
        m.put("get", a -> f.places().get(a, p.placeId()));
        m.put("by PL number", a -> f.places().getByFriendlyId(a, p.friendlyId()));
        m.put("list", a -> f.places().list(a, null, null, false, 10));
        m.put("names", a -> f.places().names(a, p.placeId()));
        m.put("history", a -> f.places().history(a, p.placeId(), f.history()));
        m.put("links", a -> f.links().ofPlace(a, p.placeId()));
        m.put("cycles", a -> f.links().cycles(a, p.placeId()));
        m.put("link", a -> f.links().get(a, l.linkId()));
        m.put("link history", a -> f.links().history(a, l.linkId(), f.history()));
        m.put("types", a -> f.all().placeTypes().all(a));
        return m;
    }

    @Test
    void sec002_sec003_viewersReadEditorsWriteAdministratorsManageTypes() {
        Place p = f.places().create(f.editor, PlaceInput.NONE, new NameInput("Seen Place", null, "1838", null, ProvenanceInput.NONE));
        Place other = f.place("Other Seen Place");
        JurisdictionLink l = f.link(p, other, "1838", null);
        PlaceName n = f.names(p).get(0);
        reads(p, l).forEach((what, call) -> {
            assertThat(catchThrowable(() -> call.as(f.viewer))).as(what).isNull();
            assertThatThrownBy(() -> call.as(null)).as(what + ": nobody is signed in").isInstanceOf(AccessDeniedException.class);
        });
        assertThat(f.people.added(() -> {
            writes(p, n, l, other).forEach((what, call) -> {
                assertThatThrownBy(() -> call.as(f.viewer)).as(what).isInstanceOf(AccessDeniedException.class);
                assertThatThrownBy(() -> call.as(null)).as(what).isInstanceOf(AccessDeniedException.class);
            });
            for (Actor a : List.of(f.viewer, f.editor)) {
                assertThatThrownBy(() -> f.all().placeTypes().add(a, "X", "X", PlaceType.Category.OTHER, null)).isInstanceOf(AccessDeniedException.class);
                assertThatThrownBy(() -> f.all().placeTypes().correct(a, "COUNTY", 1, "X", null, true)).isInstanceOf(AccessDeniedException.class);
            }
        })).isEmpty();
        assertThat(f.again(p)).isEqualTo(p);
        assertThat(f.all().placeTypes().add(f.admin, "SEEN", "Seen type", PlaceType.Category.OTHER, null).version()).isEqualTo(1);
    }

    /** A deleted Place stays readable by its ID, and only Editors find it in the list, as for People. */
    @Test
    void deletedPlacesAreListedOnlyForThoseWhoCanRestoreThem() {
        Place p = f.place("Deletedly Listed");
        f.places().delete(f.editor, p.placeId(), p.version(), null);
        assertThat(f.places().list(f.viewer, "deletedly", null, true, 50)).isEmpty();
        assertThat(f.places().list(f.editor, "deletedly", null, true, 50)).hasSize(1);
        assertThat(f.places().get(f.viewer, p.placeId()).deleted()).isTrue();
    }

    /** SEC-007: in a Name, in a link and in the history of both, the restricted Record and its Citation do not show. */
    @Test
    void sec007_aRestrictedRecordBehindAPlaceIsNotDisclosed() {
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        var citation = f.people.rx.records().citations().create(f.admin, null, hidden.recordId(), "p. 9 (hidden)", null, null);
        Place county = f.county("Sourced County");
        for (ProvenanceInput found : List.of(new ProvenanceInput(hidden.friendlyId(), null, "the seal is broken"),
                new ProvenanceInput(null, citation.friendlyId(), "the seal is broken"))) {
            Place p = f.places().create(f.admin, PlaceInput.NONE, new NameInput("Sourced Village", null, null, null, found));
            JurisdictionLink l = f.links().create(f.admin, p.placeId(), county.placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
            for (Actor reader : List.of(f.viewer, f.editor)) {
                ProvenanceView ofName = f.places().names(reader, p.placeId()).get(0).provenance();
                ProvenanceView ofLink = f.links().ofPlace(reader, p.placeId()).within().get(0).provenance();
                ProvenanceView fromAbove = f.links().ofPlace(reader, county.placeId()).contains().get(0).provenance();
                assertThat(List.of(ofName, ofLink, fromAbove)).allSatisfy(v -> assertThat(v.toString()).doesNotContain(hidden.friendlyId(), citation.friendlyId(),
                        hidden.recordId().toString(), citation.citationId().toString(), "p. 9"));
                String history = f.places().history(reader, p.placeId(), f.history()).toString() + f.links().history(reader, l.linkId(), f.history())
                        + f.history().recent(reader, 200);
                assertThat(history).doesNotContain(hidden.friendlyId(), citation.friendlyId(), hidden.recordId().toString(), "p. 9 (hidden)");
            }
            assertThat(f.places().names(f.admin, p.placeId()).get(0).provenance().toString()).containsAnyOf(hidden.friendlyId(), citation.friendlyId());
            assertThat(f.places().history(f.admin, p.placeId(), f.history()).toString()).containsAnyOf(hidden.friendlyId(), citation.friendlyId());
        }
    }

    /** Naming a hidden Record is refused in the same words as naming one that does not exist, and an Editor's correction keeps it. */
    @Test
    void sec007_aRestrictedRecordCannotBeNamedOrLostByAnEditor() {
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        Place p = f.place("Guessing Village");
        Place county = f.county("Guessing County");
        String nothing = "R99998";
        assertThat(f.people.added(() -> {
            sameRefusal(hidden.friendlyId(), nothing, id -> f.places().addName(f.editor, p.placeId(), new NameInput("x", null, null, null,
                    new ProvenanceInput(id, null, null))));
            sameRefusal(hidden.friendlyId(), nothing, id -> f.links().create(f.editor, p.placeId(), county.placeId(), new Details(JurisdictionKind.CIVIL, null,
                    null, null, new ProvenanceInput(id, null, null))));
        })).isEmpty();

        ProvenanceInput found = new ProvenanceInput(hidden.friendlyId(), null, null);
        PlaceName n = f.places().addName(f.admin, p.placeId(), new NameInput("Kept Village", null, null, null, found));
        JurisdictionLink l = f.links().create(f.admin, p.placeId(), county.placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
        ProvenanceView seen = f.places().names(f.editor, p.placeId()).stream().filter(v -> v.name().placeNameId().equals(n.placeNameId())).findFirst()
                .orElseThrow().provenance();
        assertThat(seen.toString()).as("the Editor learns that something is withheld, not what").doesNotContain(hidden.friendlyId());
        // What the Editor's form sends: the fields that they see, so an empty Record field.
        PlaceName c = f.places().correctName(f.editor, p.placeId(), n.placeNameId(), n.version(), NameInput.of("Kept Village II", null), null);
        JurisdictionLink k = f.links().correct(f.editor, l.linkId(), l.version(), new Details(JurisdictionKind.OTHER, null, null, null, ProvenanceInput.NONE), null);
        assertThat(f.stored(c).recordId()).isEqualTo(hidden.recordId());
        assertThat(f.stored(k).recordId()).isEqualTo(hidden.recordId());
    }

    private interface Naming {
        void of(String friendlyId);
    }

    private static void sameRefusal(String hidden, String absent, Naming call) {
        Throwable h = catchThrowable(() -> call.of(hidden));
        Throwable a = catchThrowable(() -> call.of(absent));
        assertThat(a).isNotNull();
        assertThat(h).isExactlyInstanceOf(a.getClass());
        assertThat(h.getMessage().replace(hidden, "ID")).isEqualTo(a.getMessage().replace(absent, "ID"));
    }

    @Test
    void sec005_guessedIdentifiersFindNothing() {
        for (Actor reader : List.of(f.viewer, f.editor, f.admin)) {
            for (Call call : List.<Call>of(a -> f.places().get(a, UUID.randomUUID()), a -> f.places().names(a, UUID.randomUUID()),
                    a -> f.links().ofPlace(a, UUID.randomUUID()), a -> f.links().cycles(a, UUID.randomUUID()), a -> f.links().get(a, UUID.randomUUID()),
                    a -> f.places().getByFriendlyId(a, "PL99999"), a -> f.places().getByFriendlyId(a, "' OR 1=1"))) {
                assertThatThrownBy(() -> call.as(reader)).isInstanceOf(NotFoundException.class);
            }
        }
    }

    /** A Name or a link, with what an Editor may send for it. Only the note and the references differ between its corrections. */
    private interface Owner {
        Provenance stored();

        long version();

        Object correct(Actor actor, long version, ProvenanceInput found);
    }

    private Owner nameFoundIn(Place p, ProvenanceInput found) {
        PlaceName n = f.places().addName(f.admin, p.placeId(), new NameInput("Withheld Village", null, null, null, found));
        return new Owner() {
            @Override
            public Provenance stored() {
                return f.stored(n);
            }

            @Override
            public long version() {
                return f.names(p).stream().filter(x -> x.placeNameId().equals(n.placeNameId())).findFirst().orElseThrow().version();
            }

            @Override
            public Object correct(Actor actor, long version, ProvenanceInput i) {
                return f.places().correctName(actor, p.placeId(), n.placeNameId(), version, new NameInput("Withheld Village", null, null, null, i), null);
            }
        };
    }

    private Owner linkFoundIn(Place p, Place within, ProvenanceInput found) {
        JurisdictionLink l = f.links().create(f.admin, p.placeId(), within.placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
        return new Owner() {
            @Override
            public Provenance stored() {
                return f.stored(l);
            }

            @Override
            public long version() {
                return f.links().get(f.admin, l.linkId()).version();
            }

            @Override
            public Object correct(Actor actor, long version, ProvenanceInput i) {
                return f.links().correct(actor, l.linkId(), version, new Details(JurisdictionKind.CIVIL, null, null, null, i), null);
            }
        };
    }

    /**
     * Finding 115-01, writing: for both owners and both slots, a reference that the Editor may not see survives an empty field,
     * and any entry in its place is refused in one way, whatever was entered. The other slot stays correctable.
     */
    @Test
    void sec007_aWithheldReferenceIsNeitherErasedNorReplacedByAnEditor() {
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        ArchivalRecord open = f.people.record(Restriction.NORMAL);
        ArchivalRecord other = f.people.record(Restriction.NORMAL);
        var citations = f.people.rx.records().citations();
        Citation ofHidden = citations.create(f.admin, null, hidden.recordId(), "p. 1", null, null);
        Citation ofOpen = citations.create(f.admin, null, open.recordId(), "p. 2", null, null);
        Citation ofOther = citations.create(f.admin, null, other.recordId(), "p. 3", null, null);
        String r = open.friendlyId();
        String c = ofOpen.friendlyId();
        record Case(boolean recordWithheld, boolean citationWithheld, boolean otherSlotFilled) { }
        for (Case x : List.of(new Case(true, true, true), new Case(true, false, true), new Case(false, true, true), new Case(true, false, false),
                new Case(false, true, false))) {
            ProvenanceInput found = new ProvenanceInput(x.recordWithheld() ? hidden.friendlyId() : x.otherSlotFilled() ? r : null,
                    x.citationWithheld() ? ofHidden.friendlyId() : x.otherSlotFilled() ? c : null, "first");
            // What the Editor's form holds: an empty field for what is withheld.
            String seenRecord = x.recordWithheld() ? "" : found.record();
            String seenCitation = x.citationWithheld() ? " " : found.citation();
            Place p = f.place("Withheld Place");
            for (Owner o : List.of(nameFoundIn(p, found), linkFoundIn(p, f.county("Withheld County"), found))) {
                String what = x + " " + o.correct(f.admin, o.version(), found).getClass().getSimpleName();
                Provenance before = o.stored();
                assertThat(before.recordId()).as(what).isEqualTo(x.recordWithheld() ? hidden.recordId() : x.otherSlotFilled() ? open.recordId() : null);
                assertThat(before.citationId()).as(what).isEqualTo(x.citationWithheld() ? ofHidden.citationId() : x.otherSlotFilled() ? ofOpen.citationId() : null);

                o.correct(f.editor, o.version(), new ProvenanceInput(seenRecord, seenCitation, "second"));
                Provenance kept = new Provenance(before.recordId(), before.citationId(), "second");
                assertThat(o.stored()).as(what + ": empty fields").isEqualTo(kept);

                long version = o.version();
                assertThat(f.people.added(() -> {
                    Set<String> answers = new HashSet<>();
                    if (x.recordWithheld()) {
                        for (String entry : List.of(other.friendlyId(), r, hidden.friendlyId(), "R99998", "no number")) {
                            for (String beside : List.of(seenCitation == null ? "" : seenCitation, "CT99998")) {
                                answers.add(refused(() -> o.correct(f.editor, version, new ProvenanceInput(entry, beside, "third"))));
                            }
                        }
                    }
                    if (x.citationWithheld()) {
                        for (String entry : List.of(ofOther.friendlyId(), c, ofHidden.friendlyId(), "CT99998", "no number")) {
                            for (String beside : List.of(seenRecord == null ? "" : seenRecord, "R99998")) {
                                answers.add(refused(() -> o.correct(f.editor, version, new ProvenanceInput(beside, entry, "third"))));
                            }
                        }
                    }
                    assertThat(answers).as(what + ": one answer for everything").containsExactly("You do not have permission for this operation.");
                })).as(what + ": no history entry").isEmpty();
                assertThat(o.stored()).as(what).isEqualTo(kept);
                assertThat(o.version()).as(what).isEqualTo(version);

                // The slot that the Editor sees: replaced, then emptied. What is withheld in the other one stays.
                if (!x.recordWithheld()) {
                    o.correct(f.editor, o.version(), new ProvenanceInput(other.friendlyId(), "", "fourth"));
                    assertThat(o.stored()).as(what).isEqualTo(new Provenance(other.recordId(), ofHidden.citationId(), "fourth"));
                    o.correct(f.editor, o.version(), new ProvenanceInput("", "", "fifth"));
                    assertThat(o.stored()).as(what).isEqualTo(new Provenance(null, ofHidden.citationId(), "fifth"));
                }
                if (!x.citationWithheld()) {
                    o.correct(f.editor, o.version(), new ProvenanceInput("", ofOther.friendlyId(), "fourth"));
                    assertThat(o.stored()).as(what).isEqualTo(new Provenance(hidden.recordId(), ofOther.citationId(), "fourth"));
                    o.correct(f.editor, o.version(), new ProvenanceInput("", "", "fifth"));
                    assertThat(o.stored()).as(what).isEqualTo(new Provenance(hidden.recordId(), null, "fifth"));
                }
                Provenance last = o.stored();
                assertThat(f.people.added(() -> assertThatThrownBy(() -> o.correct(f.editor, version - 1, new ProvenanceInput("", "", "late")))
                        .as(what + ": stale").isInstanceOf(ConflictException.class))).isEmpty();
                assertThat(o.stored()).as(what).isEqualTo(last);

                // An Administrator sees it and replaces it; after that the Editor corrects it like any other.
                o.correct(f.admin, o.version(), new ProvenanceInput(r, c, "sixth"));
                assertThat(o.stored()).as(what).isEqualTo(new Provenance(open.recordId(), ofOpen.citationId(), "sixth"));
                o.correct(f.editor, o.version(), new ProvenanceInput(other.friendlyId(), ofOther.friendlyId(), "seventh"));
                assertThat(o.stored()).as(what).isEqualTo(new Provenance(other.recordId(), ofOther.citationId(), "seventh"));
            }
        }
    }

    private static String refused(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        Throwable t = catchThrowable(call);
        assertThat(t).isInstanceOf(AccessDeniedException.class);
        return t.getMessage();
    }

    /** Finding 115-01, reading: nothing that a service returns to a reader, or to an Editor after a change, holds a withheld reference. */
    @Test
    void sec007_noResultHoldsAWithheldReference() {
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        Citation citation = f.people.rx.records().citations().create(f.admin, null, hidden.recordId(), "p. 9", null, null);
        ProvenanceInput found = new ProvenanceInput(hidden.friendlyId(), citation.friendlyId(), null);
        Place p = f.places().create(f.admin, PlaceInput.NONE, new NameInput("Complete Village", null, "1838", null, found));
        Place county = f.county("Complete County");
        JurisdictionLink l = f.links().create(f.admin, p.placeId(), county.placeId(), new Details(JurisdictionKind.CIVIL, null, "1838", null, found));
        f.links().create(f.admin, county.placeId(), p.placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
        UUID id = p.placeId();
        UUID name = f.names(p).get(0).placeNameId();

        Map<String, Object> results = new LinkedHashMap<>();
        for (Actor a : List.of(f.viewer, f.editor)) {
            String who = a.equals(f.viewer) ? "viewer " : "editor ";
            results.put(who + "names", f.places().names(a, id));
            results.put(who + "links", f.links().ofPlace(a, id));
            results.put(who + "link", f.links().get(a, l.linkId()));
            assertThat(f.links().ofPlace(a, id).contains()).as("both directions").hasSize(1);
            JurisdictionCycles cycles = f.links().cycles(a, id);
            assertThat(cycles.cycles()).hasSize(1);
            results.put(who + "cycles", cycles);
            results.put(who + "list", f.places().list(a, "complete", null, false, 50));
            results.put(who + "history", f.places().history(a, id, f.history()));
            results.put(who + "link history", f.links().history(a, l.linkId(), f.history()));
            results.put(who + "recent", f.history().recent(a, 200));
        }
        Actor e = f.editor;
        results.put("correctName", f.places().correctName(e, id, name, 1, new NameInput("Complete Hamlet", null, "1838", null, ProvenanceInput.NONE), null));
        results.put("interpretNameDate", f.places().interpretNameDate(e, id, name, 2, NameDate.VALID_FROM, PlacesFixture.year("1838"), InterpretationOrigin.RESEARCHER));
        results.put("deleteName", f.places().deleteName(e, id, name, 3, null));
        results.put("restoreName", f.places().restoreName(e, id, name, 4, null));
        results.put("prefer", f.places().prefer(e, id, f.again(p).version(), name, null));
        results.put("correct link", f.links().correct(e, l.linkId(), 1, new Details(JurisdictionKind.OTHER, null, "1838", null, ProvenanceInput.NONE), null));
        results.put("correct link, nothing new", f.links().correct(e, l.linkId(), 2, new Details(JurisdictionKind.OTHER, null, "1838", null, ProvenanceInput.NONE), null));
        results.put("interpret link", f.links().interpretDate(e, l.linkId(), 2, LinkDate.VALID_FROM, PlacesFixture.year("1838"), InterpretationOrigin.RESEARCHER));
        results.put("withdraw", f.links().withdraw(e, l.linkId(), 3, null));
        results.put("delete", f.places().delete(e, id, f.again(p).version(), null));
        results.put("restore", f.places().restore(e, id, f.again(p).version(), null));
        results.put("history after", f.places().history(e, id, f.history()).toString() + f.links().history(e, l.linkId(), f.history()));
        results.forEach((what, result) -> assertThat(result.toString()).as(what).doesNotContain(hidden.recordId().toString(), hidden.friendlyId(),
                citation.citationId().toString(), citation.friendlyId()));

        Provenance kept = new Provenance(hidden.recordId(), citation.citationId(), null);
        assertThat(f.stored(l)).as("kept through every change").isEqualTo(kept);
        assertThat(f.stored(f.names(p).get(0))).isEqualTo(kept);
        assertThat(f.places().names(f.admin, id).toString()).as("the control: an Administrator's result does hold it")
                .contains(hidden.recordId().toString(), citation.citationId().toString());
    }
}
