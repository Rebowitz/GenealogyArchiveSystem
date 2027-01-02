package org.genealogyarchive.places;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.ProvenanceView;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        assertThat(c.provenance().recordId()).isEqualTo(hidden.recordId());
        assertThat(k.provenance().recordId()).isEqualTo(hidden.recordId());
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
}
