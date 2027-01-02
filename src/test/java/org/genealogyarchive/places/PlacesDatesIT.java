package org.genealogyarchive.places;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Historical Dates as Place Names and jurisdiction links store them: the WP3 part of HD-7 (authenticated attribution,
 * ownership, validated persistence, version checks and history), A-004 and A-006 for dates.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlacesDatesIT {

    private static final DateInterpretation ABOUT_1838 = DateInterpretation.of(DateForm.POINT, DatePoint.year(1838).withModifier(DateModifier.ABOUT));

    PlacesFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private static NameInput dated(String from, String to) {
        return new NameInput("Dated Place", null, from, to, ProvenanceInput.NONE);
    }

    private PlaceName name(String from, String to) {
        return f.names(f.places().create(f.editor, PlaceInput.NONE, dated(from, to))).get(0);
    }

    private PlaceName interpret(PlaceName n, NameDate which, DateInterpretation reading) {
        return f.places().interpretNameDate(f.editor, n.placeId(), n.placeNameId(), n.version(), which, reading, InterpretationOrigin.RESEARCHER);
    }

    private PlaceName now(PlaceName n) {
        return f.names(f.places().get(f.admin, n.placeId())).stream().filter(x -> x.placeNameId().equals(n.placeNameId())).findFirst().orElseThrow();
    }

    private JurisdictionLink link(String from, String to) {
        return f.links().create(f.editor, f.place("Dated Village").placeId(), f.county("Dated County").placeId(), new Details(JurisdictionKind.CIVIL, null,
                from, to, ProvenanceInput.NONE));
    }

    @Test
    void a006_a004_nothingIsInterpretedUntilTheResearcherDoesAndTheWordingStays() {
        assertThat(DateExpressionParser.propose("abt 1838")).isPresent();
        PlaceName n = name("abt 1838", "1850");
        JurisdictionLink l = link("abt 1838", "1850");
        for (StoredHistoricalDate d : List.of(n.validFrom(), n.validTo(), l.validFrom(), l.validTo())) {
            assertThat(d.interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
            assertThat(d.confirmedBy()).isNull();
            assertThat(d.envelope().earliestJdn()).isNull();
        }
        StoredHistoricalDate read = interpret(n, NameDate.VALID_FROM, ABOUT_1838).validFrom();
        assertThat(read.expression()).isEqualTo("abt 1838").isEqualTo(read.interpretedExpression());
        assertThat(read.interpretation()).isEqualTo(ABOUT_1838);
        assertThat(read.envelope().approximate()).isTrue();
        assertThat(now(n).validTo()).as("the other date is left alone").isEqualTo(n.validTo());
    }

    @Test
    void hd7_theConfirmationIsAttributedToTheSignedInResearcher() {
        var other = f.people.rx.otherEditor();
        PlaceName n = name("abt 1838", null);
        JurisdictionLink l = link(null, "abt 1838");
        StoredHistoricalDate ofName = f.places().interpretNameDate(other, n.placeId(), n.placeNameId(), n.version(), NameDate.VALID_FROM, ABOUT_1838,
                InterpretationOrigin.PARSER_CONFIRMED).validFrom();
        StoredHistoricalDate ofLink = f.links().interpretDate(other, l.linkId(), l.version(), LinkDate.VALID_TO, ABOUT_1838,
                InterpretationOrigin.PARSER_CONFIRMED).validTo();
        for (StoredHistoricalDate d : List.of(ofName, ofLink)) {
            assertThat(d.confirmedBy()).isEqualTo(other.userId());
            assertThat(d.confirmedAt()).isNotNull();
            assertThat(d.origin()).isEqualTo(InterpretationOrigin.PARSER_CONFIRMED);
            assertThat(d.createdBy()).isEqualTo(f.editor.userId());
        }
        String read = "about 1838 (year precision, calendar not stated, start of the year not stated), read from \"abt 1838\"";
        assertThat(f.places().history(f.viewer, n.placeId(), f.history())).last().satisfies(c -> {
            assertThat(c.changeKind()).isEqualTo(ChangeKinds.INTERPRETED);
            assertThat(c.actorUserId()).isEqualTo(other.userId());
            assertThat(c.fieldChanges()).singleElement().satisfies(x -> {
                assertThat(x.field()).isEqualTo("valid_from_interpretation");
                assertThat(x.after()).isEqualTo(read);
            });
        });
        assertThat(f.links().history(f.viewer, l.linkId(), f.history())).last().satisfies(c -> assertThat(c.fieldChanges()).singleElement()
                .satisfies(x -> assertThat(x.after()).isEqualTo(read)));
        assertThatThrownBy(() -> f.places().interpretNameDate(f.viewer, n.placeId(), n.placeNameId(), n.version() + 1, NameDate.VALID_FROM, null,
                InterpretationOrigin.RESEARCHER)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void hd7_aCorrectedExpressionKeepsTheReadingAsStale() {
        PlaceName n = interpret(name("1838", null), NameDate.VALID_FROM, PlacesFixture.year("1838"));
        PlaceName c = f.places().correctName(f.editor, n.placeId(), n.placeNameId(), n.version(), dated("1833", null), "misread");
        JurisdictionLink l = f.interpret(link("1838", null), LinkDate.VALID_FROM, PlacesFixture.year("1838"));
        JurisdictionLink k = f.links().correct(f.editor, l.linkId(), l.version(), new Details(JurisdictionKind.CIVIL, null, "1833", null,
                ProvenanceInput.NONE), "misread");
        assertThat(c.validFrom().id()).isEqualTo(n.validFrom().id());
        assertThat(k.validFrom().id()).isEqualTo(l.validFrom().id());
        for (StoredHistoricalDate d : List.of(c.validFrom(), k.validFrom())) {
            assertThat(d.expression()).isEqualTo("1833");
            assertThat(d.interpretedExpression()).isEqualTo("1838");
            assertThat(d.interpretation()).as("kept, and not guessed anew").isEqualTo(PlacesFixture.year("1838"));
            assertThat(d.interpretationStale()).isTrue();
        }
        assertThat(interpret(c, NameDate.VALID_FROM, PlacesFixture.year("1833")).validFrom().interpretationStale()).isFalse();
        JurisdictionLink cleared = f.interpret(k, LinkDate.VALID_FROM, null);
        assertThat(cleared.validFrom().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
        assertThat(cleared.validFrom().expression()).isEqualTo("1833");
    }

    @Test
    void hd7_aDateBelongsToItsOwner() {
        PlaceName n = name("1838", null);
        PlaceName other = name("1900", null);
        JurisdictionLink l = link("1838", null);
        assertThatThrownBy(() -> f.places().interpretNameDate(f.editor, other.placeId(), n.placeNameId(), n.version(), NameDate.VALID_FROM, ABOUT_1838,
                InterpretationOrigin.RESEARCHER)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> interpret(n, NameDate.VALID_TO, ABOUT_1838)).as("there is no such date").isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> f.interpret(l, LinkDate.VALID_TO, ABOUT_1838)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.place_name SET valid_from_date_id = :d WHERE place_name_id = :n")
                .param("d", n.validFrom().id()).param("n", other.placeNameId()).update()).hasMessageContaining("place_name_valid_from_date_id_key");
        assertThat(f.people.added(() -> interpret(n, NameDate.VALID_FROM, ABOUT_1838))).as("changed, not copied")
                .isEqualTo(Map.of("history place INTERPRETED", 1L));
        assertThat(f.people.added(() -> f.interpret(l, LinkDate.VALID_FROM, ABOUT_1838))).isEqualTo(Map.of("history jurisdiction_link INTERPRETED", 1L));
    }

    @Test
    void hd7_invalidAndStaleConfirmationsAreRefusedAndNothingIsStored() {
        PlaceName n = name("30 Feb 1838", null);
        JurisdictionLink l = link("30 Feb 1838", null);
        for (DateInterpretation i : List.of(DateInterpretation.of(DateForm.POINT, DatePoint.day(1838, 2, 30)),
                DateInterpretation.of(DateForm.BETWEEN, DatePoint.year(1849), DatePoint.year(1845)),
                new DateInterpretation(DateForm.POINT, CalendarSystem.GREGORIAN, YearStart.UNSPECIFIED, DatePoint.day(1900, 2, 29), null))) {
            assertThatThrownBy(() -> interpret(n, NameDate.VALID_FROM, i)).isInstanceOf(RuleViolationException.class).hasMessageContaining("not saved");
            assertThatThrownBy(() -> f.interpret(l, LinkDate.VALID_FROM, i)).isInstanceOf(RuleViolationException.class).hasMessageContaining("not saved");
        }
        assertThat(now(n)).isEqualTo(n);
        assertThat(f.links().get(f.admin, l.linkId())).isEqualTo(l);
        f.places().correctName(f.people.rx.otherEditor(), n.placeId(), n.placeNameId(), n.version(), dated("1839", null), null);
        f.links().correct(f.people.rx.otherEditor(), l.linkId(), l.version(), new Details(JurisdictionKind.CIVIL, null, "1839", null, ProvenanceInput.NONE), null);
        assertThatThrownBy(() -> interpret(n, NameDate.VALID_FROM, ABOUT_1838)).as("confirmed against wording that is gone").isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> f.interpret(l, LinkDate.VALID_FROM, ABOUT_1838)).isInstanceOf(ConflictException.class);
        assertThat(now(n).validFrom().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
    }

    /** Approximation, uncertainty, precision, calendar and dual year come back as they were confirmed. */
    @Test
    void hd7_everyPartOfAReadingIsKept() {
        for (DateInterpretation i : List.of(ABOUT_1838,
                DateInterpretation.of(DateForm.POINT, new DatePoint(1838, 3, null, DateModifier.EXACT, true, null)),
                DateInterpretation.of(DateForm.BETWEEN, DatePoint.year(1836), DatePoint.year(1838)),
                DateInterpretation.of(DateForm.BEFORE, DatePoint.year(1838)),
                new DateInterpretation(DateForm.POINT, CalendarSystem.JULIAN, YearStart.MARCH_25, new DatePoint(1720, 2, 12, DateModifier.EXACT, false, 1721), null))) {
            assertThat(interpret(name("as written", null), NameDate.VALID_FROM, i).validFrom().interpretation()).isEqualTo(i);
            assertThat(f.interpret(link("as written", null), LinkDate.VALID_FROM, i).validFrom().interpretation()).isEqualTo(i);
        }
    }
}
