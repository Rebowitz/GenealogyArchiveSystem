package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateEnvelope;
import org.genealogyarchive.dates.DateEnvelopes;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.people.PersonService.NameDate;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.people.RelationshipService.PeriodDate;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PeopleFixture;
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
 * Historical Dates as Names and relationships store them: the WP2 part of HD-7 (authenticated attribution, ownership,
 * validated persistence, version checks and history), A-004, A-006 for dates and D-004.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PeopleDatesIT {

    private static final DateInterpretation ABOUT_1847 = DateInterpretation.of(DateForm.POINT, DatePoint.year(1847).withModifier(DateModifier.ABOUT));

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private static NameInput dated(String name, String from, String to) {
        return new NameInput(name, null, null, null, null, null, from, to, ProvenanceInput.NONE);
    }

    private PersonName name(String from, String to) {
        return f.names(f.persons().create(f.editor, null, null, dated("Dated Example", from, to))).get(0);
    }

    private PersonName interpret(PersonName n, NameDate which, DateInterpretation reading) {
        return f.persons().interpretNameDate(f.editor, n.personId(), n.personNameId(), n.version(), which, reading, InterpretationOrigin.RESEARCHER);
    }

    private PersonName now(PersonName n) {
        return f.persons().names(f.editor, n.personId()).stream().map(PersonService.NameView::name)
                .filter(x -> x.personNameId().equals(n.personNameId())).findFirst().orElseThrow();
    }

    @Test
    void a004_expressionKeptBesideInterpretation() {
        PersonName n = interpret(name("abt. 1847, or soon after", null), NameDate.VALID_FROM, ABOUT_1847);
        StoredHistoricalDate d = n.validFrom();
        assertThat(d.expression()).isEqualTo("abt. 1847, or soon after");
        assertThat(d.interpretedExpression()).isEqualTo(d.expression());
        assertThat(d.interpretation()).isEqualTo(ABOUT_1847);
        assertThat(d.envelope()).isEqualTo(DateEnvelopes.of(ABOUT_1847));
        assertThat(d.interpretationStale()).isFalse();
    }

    /** A-006: storing an expression that the parser understands stores no interpretation. */
    @Test
    void parserProposalNotStoredUntilConfirmed() {
        assertThat(DateExpressionParser.propose("March 1847")).isPresent();
        PersonName n = name("March 1847", "abt 1850");
        for (StoredHistoricalDate d : List.of(n.validFrom(), n.validTo())) {
            assertThat(d.interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
            assertThat(d.envelope()).isEqualTo(DateEnvelope.NONE);
            assertThat(d.confirmedBy()).isNull();
        }
        assertThat(f.persons().history(f.viewer, n.personId(), f.history())).noneMatch(c -> c.changeKind().equals(ChangeKinds.INTERPRETED));
    }

    @Test
    void correctedExpressionMarksInterpretationStale() {
        PersonName n = interpret(name("1847", null), NameDate.VALID_FROM, DateInterpretation.of(DateForm.POINT, DatePoint.year(1847)));
        PersonName c = f.persons().correctName(f.editor, n.personId(), n.personNameId(), n.version(), dated("Dated Example", "1841", null), "misread");
        assertThat(c.validFrom().id()).isEqualTo(n.validFrom().id());
        assertThat(c.validFrom().expression()).isEqualTo("1841");
        assertThat(c.validFrom().interpretedExpression()).isEqualTo("1847");
        assertThat(c.validFrom().interpretation()).as("kept, and not guessed anew").isEqualTo(n.validFrom().interpretation());
        assertThat(c.validFrom().interpretationStale()).isTrue();
        PersonName again = interpret(c, NameDate.VALID_FROM, DateInterpretation.of(DateForm.POINT, DatePoint.year(1841)));
        assertThat(again.validFrom().interpretationStale()).isFalse();
        PersonName cleared = interpret(again, NameDate.VALID_FROM, null);
        assertThat(cleared.validFrom().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
        assertThat(cleared.validFrom().expression()).isEqualTo("1841");
        assertThatThrownBy(() -> interpret(cleared, NameDate.VALID_FROM, null)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void d004_conflictingDatesCoexist() {
        Person p = f.persons().create(f.editor, null, null, dated("Jane Example", "1847", null));
        f.persons().addName(f.editor, p.personId(), dated("Jane Example", "1851", "1840"));
        assertThat(f.names(p)).extracting(n -> n.validFrom().expression()).containsExactly("1847", "1851");
        assertThat(f.names(p).get(1).validTo().expression()).as("no date is held against another").isEqualTo("1840");
    }

    /** Attribution: by whoever is signed in, with the time and the origin; the creator of the date stays. */
    @Test
    void hd7_theConfirmationIsAttributedToTheSignedInResearcher() {
        PersonName n = name("abt 1847", null);
        var other = f.rx.otherEditor();
        StoredHistoricalDate d = f.persons().interpretNameDate(other, n.personId(), n.personNameId(), n.version(), NameDate.VALID_FROM, ABOUT_1847,
                InterpretationOrigin.PARSER_CONFIRMED).validFrom();
        assertThat(d.confirmedBy()).isEqualTo(other.userId());
        assertThat(d.confirmedAt()).isNotNull();
        assertThat(d.origin()).isEqualTo(InterpretationOrigin.PARSER_CONFIRMED);
        assertThat(d.createdBy()).isEqualTo(f.editor.userId());
        assertThat(d.createdAt()).isEqualTo(n.validFrom().createdAt());
        assertThat(f.persons().history(f.viewer, n.personId(), f.history())).last().satisfies(c -> {
            assertThat(c.changeKind()).isEqualTo(ChangeKinds.INTERPRETED);
            assertThat(c.actorUserId()).isEqualTo(other.userId());
            assertThat(c.fieldChanges()).singleElement().satisfies(x -> {
                assertThat(x.field()).isEqualTo("valid_from_interpretation");
                assertThat(x.after()).isEqualTo("about 1847 (year precision, calendar not stated, start of the year not stated), read from \"abt 1847\"");
            });
        });
        assertThatThrownBy(() -> f.persons().interpretNameDate(f.viewer, n.personId(), n.personNameId(), n.version() + 1, NameDate.VALID_FROM, null,
                InterpretationOrigin.RESEARCHER)).isInstanceOf(AccessDeniedException.class);
    }

    /** Ownership: a date is reached only through its own Name or relationship, and belongs to one only. */
    @Test
    void hd7_aDateBelongsToItsOwner() {
        PersonName n = name("1847", null);
        PersonName other = name("1900", null);
        assertThatThrownBy(() -> f.persons().interpretNameDate(f.editor, other.personId(), n.personNameId(), n.version(), NameDate.VALID_FROM, ABOUT_1847,
                InterpretationOrigin.RESEARCHER)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> interpret(n, NameDate.VALID_TO, ABOUT_1847)).as("there is no such date").isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person_name SET valid_from_date_id = :d WHERE person_name_id = :n")
                .param("d", n.validFrom().id()).param("n", other.personNameId()).update()).hasMessageContaining("person_name_valid_from_date_id_key");
        assertThat(f.added(() -> interpret(n, NameDate.VALID_FROM, ABOUT_1847))).as("the date is changed, not copied")
                .isEqualTo(Map.of("history person INTERPRETED", 1L));
    }

    @Test
    void hd7_anInvalidInterpretationIsRefusedAndNothingIsStored() {
        PersonName n = name("30 Feb 1847", null);
        List<DateInterpretation> invalid = List.of(
                DateInterpretation.of(DateForm.POINT, DatePoint.day(1847, 2, 30)),
                DateInterpretation.of(DateForm.POINT, new DatePoint(1847, null, 3, DateModifier.EXACT, false, null)),
                DateInterpretation.of(DateForm.POINT, new DatePoint(null, null, null, DateModifier.EXACT, false, null)),
                DateInterpretation.of(DateForm.POINT, null),
                DateInterpretation.of(DateForm.BETWEEN, DatePoint.year(1847)),
                DateInterpretation.of(DateForm.POINT, DatePoint.year(1847), DatePoint.year(1848)),
                DateInterpretation.of(DateForm.BETWEEN, DatePoint.year(1849), DatePoint.year(1845)),
                DateInterpretation.of(DateForm.POINT, new DatePoint(1720, null, null, DateModifier.EXACT, false, 1722)),
                new DateInterpretation(DateForm.POINT, CalendarSystem.GREGORIAN, YearStart.UNSPECIFIED, DatePoint.day(1900, 2, 29), null));
        for (DateInterpretation i : invalid) {
            assertThatThrownBy(() -> interpret(n, NameDate.VALID_FROM, i)).as(i.toString()).isInstanceOf(RuleViolationException.class)
                    .hasMessageContaining("not saved");
        }
        assertThat(now(n)).isEqualTo(n);
    }

    @Test
    void hd7_aStaleConfirmationConflicts() {
        PersonName n = name("1847", null);
        f.persons().correctName(f.rx.otherEditor(), n.personId(), n.personNameId(), n.version(), dated("Dated Example", "1874", null), null);
        assertThatThrownBy(() -> interpret(n, NameDate.VALID_FROM, ABOUT_1847)).as("confirmed against wording that is gone")
                .isInstanceOf(ConflictException.class);
        assertThat(now(n).validFrom().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
    }

    /** Interpreting one date touches neither the Name's wording, nor its other date, nor anything else. */
    @Test
    void hd7_nothingIsDerivedFromTheOwnerOrTheOtherDate() {
        PersonName n = name("1847", "1847");
        PersonName i = interpret(n, NameDate.VALID_FROM, ABOUT_1847);
        assertThat(i.validTo()).isEqualTo(n.validTo());
        assertThat(i.nameAsWritten()).isEqualTo(n.nameAsWritten());
        assertThat(f.persons().get(f.viewer, n.personId()).livingStatus()).isEqualTo(LivingStatus.UNKNOWN);
    }

    @Test
    void hd7_thePeriodOfARelationshipFollowsTheSameRules() {
        PersonRelationship r = f.relationships().create(f.editor, "SPOUSE", f.person("One").personId(), f.person("Two").personId(),
                new Details(null, "abt 1847", "1860", ProvenanceInput.NONE));
        assertThat(r.periodStart().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
        PersonRelationship i = f.relationships().interpretDate(f.editor, r.relationshipId(), r.version(), PeriodDate.START, ABOUT_1847,
                InterpretationOrigin.PARSER_CONFIRMED);
        assertThat(i.periodStart().interpretation()).isEqualTo(ABOUT_1847);
        assertThat(i.periodEnd()).isEqualTo(r.periodEnd());
        assertThatThrownBy(() -> f.relationships().interpretDate(f.editor, r.relationshipId(), r.version(), PeriodDate.END, ABOUT_1847,
                InterpretationOrigin.RESEARCHER)).isInstanceOf(ConflictException.class);
        assertThat(f.relationships().history(f.viewer, r.relationshipId(), f.history())).last()
                .satisfies(c -> assertThat(c.changeKind()).isEqualTo(ChangeKinds.INTERPRETED));
        PersonRelationship c = f.relationships().correct(f.editor, r.relationshipId(), i.version(), new Details(null, "abt 1848", "1860",
                ProvenanceInput.NONE), null);
        assertThat(c.periodStart().interpretationStale()).isTrue();
    }

    /** Without an expression there is no date; what was stored is not deleted. */
    @Test
    void aRemovedExpressionLeavesTheNameWithoutADate() {
        PersonName n = name("1847", null);
        PersonName c = f.persons().correctName(f.editor, n.personId(), n.personNameId(), n.version(), dated("Dated Example", " ", null), null);
        assertThat(c.validFrom()).isNull();
        assertThat(f.sql.sql("SELECT expression FROM gas.historical_date WHERE historical_date_id = :d").param("d", n.validFrom().id())
                .query(String.class).single()).isEqualTo("1847");
    }
}
