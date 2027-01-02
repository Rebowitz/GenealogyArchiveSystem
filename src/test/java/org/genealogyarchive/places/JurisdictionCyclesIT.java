package org.genealogyarchive.places;

import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cycles of jurisdiction links (D4-18, clarifications s.1.4): reported with the periods that conflict, never refused, and only
 * if the periods can overlap. What the dates do not tell is not taken to exclude an overlap.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class JurisdictionCyclesIT {

    PlacesFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private List<JurisdictionCycles.Cycle> cycles(Place p) {
        JurisdictionCycles c = f.links().cycles(f.viewer, p.placeId());
        assertThat(c.complete()).isTrue();
        return c.cycles();
    }

    @Test
    void aCycleIsStoredAndReportedWithItsPeriods() {
        Place a = f.place("Cycle A");
        Place b = f.place("Cycle B");
        Place c = f.place("Cycle C");
        f.link(a, b, "1800", "1850");
        f.link(b, c, "1840", null);
        assertThat(cycles(a)).isEmpty();
        assertThat(f.people.added(() -> f.links().create(f.editor, c.placeId(), a.placeId(), Details.of(JurisdictionKind.CIVIL))))
                .as("nothing refuses it, and the warning is not stored").isEqualTo(Map.of("jurisdiction_link", 1L, "history jurisdiction_link CREATED", 1L));
        for (Place p : List.of(a, b, c)) {
            assertThat(cycles(p)).as(p.label()).singleElement().satisfies(x -> {
                assertThat(x.steps()).hasSize(3);
                assertThat(x.steps().get(0).place().placeId()).isEqualTo(p.placeId());
                assertThat(x.steps().get(2).within().placeId()).isEqualTo(p.placeId());
            });
        }
        assertThat(cycles(a).get(0).steps()).extracting(s -> s.link().validFrom() == null ? null : s.link().validFrom().expression())
                .containsExactly("1800", "1840", null);
    }

    /** Each pair of periods can overlap, and all three together cannot. */
    @Test
    void periodsThatExcludeEachOtherMakeNoCycle() {
        Place a = f.place("Apart A");
        Place b = f.place("Apart B");
        f.link(a, b, null, "1800");
        f.link(b, a, "1803", null);
        assertThat(cycles(a)).isEmpty();
        f.link(b, a, "1801", null);
        assertThat(cycles(a)).as("neighbouring years can share days while the calendar and the start of the year are not stated").hasSize(1);
        Place c = f.place("Apart C");
        Place d = f.place("Apart D");
        Place e = f.place("Apart E");
        f.link(c, d, "1800", "1820");
        f.link(d, e, "1815", "1840");
        f.link(e, c, "1830", "1850");
        assertThat(cycles(c)).as("no day is common to all three").isEmpty();
    }

    /** "Until 1838" and "from 1838": the dates leave it open, so the researcher is told. */
    @Test
    void periodsThatMeetInOneYearAreReported() {
        Place a = f.place("Meeting A");
        Place b = f.place("Meeting B");
        f.link(a, b, null, "1838");
        f.link(b, a, "1838", null);
        assertThat(cycles(a)).hasSize(1);
    }

    @Test
    void whatTheDatesDoNotTellExcludesNothing() {
        DateInterpretation y1800 = PlacesFixture.year("1800");
        record Case(String what, String until, DateInterpretation reading, boolean warned) { }
        for (Case c : List.of(
                new Case("confirmed", "1800", y1800, false),
                new Case("not read by anybody", "1800", null, true),
                new Case("about", "abt 1800", DateInterpretation.of(DateForm.POINT, DatePoint.year(1800).withModifier(DateModifier.ABOUT)), true),
                new Case("uncertain", "1800?", DateInterpretation.of(DateForm.POINT, new DatePoint(1800, null, null, DateModifier.EXACT, true, null)), true),
                new Case("after", "after 1800", DateInterpretation.of(DateForm.AFTER, DatePoint.year(1800)), true),
                new Case("said to be unknown", "not known", DateInterpretation.of(DateForm.UNKNOWN, null), true))) {
            Place a = f.place("Open " + c.what() + " A");
            Place b = f.place("Open " + c.what() + " B");
            f.link(b, a, "1900", null);
            JurisdictionLink l = f.links().create(f.editor, a.placeId(), b.placeId(), new Details(JurisdictionKind.CIVIL, null, null, c.until(),
                    ProvenanceInput.NONE));
            if (c.reading() != null) {
                l = f.interpret(l, LinkDate.VALID_TO, c.reading());
            }
            assertThat(cycles(a)).as(c.what()).hasSize(c.warned() ? 1 : 0);
            if (!c.warned()) {
                f.links().correct(f.editor, l.linkId(), l.version(), new Details(JurisdictionKind.CIVIL, null, null, "1890 or 1900", ProvenanceInput.NONE), null);
                assertThat(cycles(a)).as("read from an earlier wording").hasSize(1);
            }
        }
        Place a = f.place("Reversed A");
        Place b = f.place("Reversed B");
        f.link(a, b, "1850", "1800");
        f.link(b, a, "1900", null);
        assertThat(cycles(a)).as("a period that ends before it begins tells nothing").hasSize(1);
    }

    @Test
    void withdrawnLinksAndDeletedPlacesAreNoPartOfACycle() {
        Place a = f.place("Gone A");
        Place b = f.place("Gone B");
        f.link(a, b);
        JurisdictionLink back = f.link(b, a);
        assertThat(cycles(a)).hasSize(1);
        Place deleted = f.places().delete(f.editor, b.placeId(), b.version(), null);
        assertThat(cycles(a)).isEmpty();
        f.places().restore(f.editor, b.placeId(), deleted.version(), null);
        assertThat(cycles(a)).hasSize(1);
        f.links().withdraw(f.editor, back.linkId(), back.version(), null);
        assertThat(cycles(a)).isEmpty();
    }

    /** An ordinary hierarchy, with a Place above reached on two ways, is no cycle. A cycle above a Place is not its own. */
    @Test
    void onlyAWayBackToThePlaceItselfIsReported() {
        Place farm = f.place("Tree Farm");
        Place parish = f.place("Tree Parish");
        Place county = f.place("Tree County");
        Place state = f.place("Tree State");
        f.link(farm, parish);
        f.link(farm, county);
        f.link(parish, state);
        f.link(county, state);
        assertThat(cycles(farm)).isEmpty();
        f.link(state, county);
        assertThat(cycles(farm)).isEmpty();
        assertThat(cycles(state)).hasSize(1);
    }

    /** Too many ways to list end the search, and the page says so. */
    @Test
    void aSearchThatEndsAtItsLimitSaysSo() {
        Place a = f.place("Many A");
        Place b = f.place("Many B");
        for (int i = 0; i < 5; i++) {
            f.link(a, b);
            f.link(b, a);
        }
        JurisdictionCycles c = f.links().cycles(f.viewer, a.placeId());
        assertThat(c.cycles()).hasSize(JurisdictionCycles.MOST_CYCLES);
        assertThat(c.complete()).isFalse();
    }

    /**
     * Finding 115-02: 15 hops of two links each, from 1900 on, and the way back ended in 1800. None of the 32,768 ways can hold at
     * one time, and there are too many to try them all: no cycle is claimed, and none is excluded.
     */
    @Test
    void aSearchThatEndsWithoutFindingAnythingClaimsNothing() {
        Place first = f.manyWays("Undecided", 15, "1800");
        JurisdictionCycles c = f.links().cycles(f.viewer, first.placeId());
        assertThat(c.cycles()).isEmpty();
        assertThat(c.complete()).isFalse();
        assertThat(c.undecided()).isTrue();

        // The same with few enough ways is decided, and with a way back in 1900 it is found.
        JurisdictionCycles fewer = f.links().cycles(f.viewer, f.manyWays("Decided", 3, "1800").placeId());
        assertThat(fewer).isEqualTo(new JurisdictionCycles(List.of(), true));
        assertThat(fewer.undecided()).isFalse();
        JurisdictionCycles found = f.links().cycles(f.viewer, f.manyWays("Found", 3, "1950").placeId());
        assertThat(found.cycles()).hasSize(8);
        assertThat(found.complete()).isTrue();
        assertThat(found.undecided()).isFalse();
        JurisdictionCycles some = f.links().cycles(f.viewer, f.manyWays("Some", 15, "1950").placeId());
        assertThat(some.cycles()).hasSize(JurisdictionCycles.MOST_CYCLES);
        assertThat(some.complete()).isFalse();
        assertThat(some.undecided()).isFalse();
    }
}
