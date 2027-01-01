package org.genealogyarchive.people;

import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.people.PersonService.NameDate;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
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

/**
 * What the archive must never conclude by itself (plan s.9.2), for the items of WP2: 1 to 5, 8, 12, 13 and 20, and the
 * persisted parts of 10, 11 and 18. Each test compares everything that an action added to the whole database, rows and
 * Change History, with exactly what the researcher entered. Mentions, Places and the other items follow with WP3 and WP4.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProhibitedInferenceIT {

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private static Map<String, Long> relationships(long n) {
        return Map.of("person_relationship", n, "history person_relationship CREATED", n);
    }

    @Test
    void item1_p002_aSharedChildMakesNoSpouses() {
        Person child = f.person("Child");
        Person one = f.person("Parent One");
        Person two = f.person("Parent Two");
        assertThat(f.added(() -> {
            f.relate("PARENT_CHILD", one, child);
            f.relate("PARENT_CHILD", two, child);
        })).isEqualTo(relationships(2));
    }

    @Test
    void item2_p004_aSpouseMakesNoParentageAndAssignsNoChild() {
        Person child = f.person("Child");
        Person parent = f.person("Parent");
        Person spouse = f.person("New Spouse");
        f.relate("PARENT_CHILD", parent, child);
        assertThat(f.added(() -> f.relate("SPOUSE", parent, spouse))).isEqualTo(relationships(1));
        assertThat(f.relationships().ofPerson(f.viewer, child.personId())).hasSize(1);
    }

    @Test
    void item3_childrenOfTheSameParentsAreNotMadeSiblings() {
        Person one = f.person("Child One");
        Person two = f.person("Child Two");
        Person mother = f.person("Mother");
        Person father = f.person("Father");
        assertThat(f.added(() -> {
            for (Person child : List.of(one, two)) {
                f.relate("PARENT_CHILD", mother, child);
                f.relate("PARENT_CHILD", father, child);
            }
        })).isEqualTo(relationships(4));
    }

    @Test
    void item4_p006_guardianCreatesNoParentage() {
        Person guardian = f.person("Guardian");
        Person ward = f.person("Ward");
        assertThat(f.added(() -> f.relate("GUARDIAN_WARD", guardian, ward))).isEqualTo(relationships(1));
        assertThat(f.relationships().ofPerson(f.viewer, ward.personId())).singleElement()
                .satisfies(v -> assertThat(v.relationship().parentageQualifier()).isNull());
    }

    @Test
    void item4_p007_apprenticeCreatesNoFamilyLinks() {
        Person master = f.person("Master");
        Person apprentice = f.person("Apprentice");
        Person member = f.person("Member of the household");
        assertThat(f.added(() -> f.relate("MASTER_APPRENTICE", master, apprentice))).isEqualTo(relationships(1));
        assertThat(f.added(() -> f.relate("HOUSEHOLD_MEMBER", master, member))).isEqualTo(relationships(1));
        assertThat(f.relationships().ofPerson(f.viewer, apprentice.personId())).hasSize(1);
    }

    @Test
    void item5_p009_aGrandparentMakesNoOneInBetween() {
        Person old = f.person("Grandfather");
        Person young = f.person("Grandchild");
        assertThat(f.added(() -> f.relate("GRANDPARENT_GRANDCHILD", old, young))).isEqualTo(relationships(1));
    }

    @Test
    void item8_p010_identicalNamesAndDatesMakeNoMergeAndNoProposal() {
        NameInput same = new NameInput("John Example", "John", "Example", null, null, "BIRTH", "3 Mar 1801", "1860", ProvenanceInput.NONE);
        assertThat(f.added(() -> {
            f.persons().create(f.editor, LivingStatus.DECEASED, "weaver", same);
            f.persons().create(f.editor, LivingStatus.DECEASED, "weaver", same);
        })).isEqualTo(Map.of("person", 2L, "person_name", 2L, "historical_date", 4L, "history person CREATED", 4L));
    }

    @Test
    void item12_sec006_noLivingInference() {
        Person p = f.persons().create(f.editor, null, null, new NameInput("Old Example", null, null, null, null, "BIRTH", "1700", "1701",
                ProvenanceInput.NONE));
        Person other = f.person("Born Long Ago");
        PersonRelationship r = f.relationships().create(f.editor, "SPOUSE", p.personId(), other.personId(),
                new Details(null, "1720", "until the death of both, 1750", ProvenanceInput.NONE));
        PersonName n = f.names(p).get(0);
        f.persons().interpretNameDate(f.editor, p.personId(), n.personNameId(), n.version(), NameDate.VALID_TO,
                DateInterpretation.of(DateForm.POINT, DatePoint.year(1701)), InterpretationOrigin.RESEARCHER);
        f.same(p, f.persons().create(f.editor, LivingStatus.DECEASED, null, null));
        assertThat(r.withdrawn()).isFalse();
        for (Person x : List.of(p, other)) {
            assertThat(f.again(x).livingStatus()).isEqualTo(LivingStatus.UNKNOWN);
            assertThat(f.again(x).restriction()).isEqualTo(Restriction.NORMAL);
        }
    }

    /** Saving Roles, and naming the Record as where a Name was found, relates nobody to anybody. */
    @Test
    void item13_a009_coRolePartiesGetNoRelationship() {
        ArchivalRecord deed = f.record(Restriction.NORMAL);
        assertThat(f.added(() -> {
            role(deed, "GRANTOR", "Amos Example");
            role(deed, "GRANTEE", "Silas Sample");
        })).containsOnlyKeys("record_role", "history archival_record ROLE_ADDED").containsEntry("record_role", 2L);
        ProvenanceInput found = new ProvenanceInput(deed.friendlyId(), null, null);
        assertThat(f.added(() -> {
            for (String name : List.of("Amos Example", "Silas Sample")) {
                f.persons().create(f.editor, null, null, new NameInput(name, null, null, null, null, null, null, null, found));
            }
        })).isEqualTo(Map.of("person", 2L, "person_name", 2L, "history person CREATED", 4L));
    }

    @Test
    void item13_ev004_witnessRoleCreatesNothing() {
        ArchivalRecord will = f.record(Restriction.NORMAL);
        f.person("Wm. Witness");
        assertThat(f.added(() -> {
            role(will, "WITNESS", "Wm. Witness");
            role(will, "WITNESS", "Jas. Witness");
        })).containsOnlyKeys("record_role", "history archival_record ROLE_ADDED");
    }

    private void role(ArchivalRecord r, String code, String party) {
        long version = f.rx.records().records().get(f.editor, r.recordId()).version();
        f.rx.records().records().addRole(f.editor, r.recordId(), version, code, party, null);
    }

    @Test
    void item20_aResolvedIdentityChangesNothingAndProposesNothing() {
        Person a = f.person("Linked A");
        Person b = f.person("Linked B");
        Person c = f.person("Linked C");
        f.relate("PARENT_CHILD", a, c);
        f.same(a, b);
        Map<String, List<String>> before = f.rows("person", "person_name", "person_relationship", "historical_date");
        assertThat(f.added(() -> f.same(b, c)))
                .isEqualTo(Map.of("person_identity_proposal", 1L, "history person_identity_proposal RESOLVED", 1L));
        assertThat(f.rows("person", "person_name", "person_relationship", "historical_date")).isEqualTo(before);
    }

    /** P-003: the archive compares no date with another object's and refuses or remarks nothing. */
    @Test
    void p003_noCrossObjectDateValidation() {
        Person child = f.persons().create(f.editor, null, null, new NameInput("Early Child", null, null, null, null, "BIRTH", "1700", null,
                ProvenanceInput.NONE));
        Person parent = f.persons().create(f.editor, null, null, new NameInput("Late Parent", null, null, null, null, "BIRTH", "1849", null,
                ProvenanceInput.NONE));
        PersonRelationship r = f.relationships().create(f.editor, "PARENT_CHILD", parent.personId(), child.personId(),
                new Details("BIOLOGICAL", "1852", "1690", ProvenanceInput.NONE));
        r = f.relationships().interpretDate(f.editor, r.relationshipId(), r.version(), RelationshipService.PeriodDate.START,
                DateInterpretation.of(DateForm.POINT, DatePoint.year(1852)), InterpretationOrigin.RESEARCHER);
        r = f.relationships().interpretDate(f.editor, r.relationshipId(), r.version(), RelationshipService.PeriodDate.END,
                DateInterpretation.of(DateForm.POINT, DatePoint.year(1690)), InterpretationOrigin.RESEARCHER);
        assertThat(r.periodEnd().interpretation().first().year()).isEqualTo(1690);
    }

    /** The persisted part of item 10 and of D-001 to D-003: nothing is made more exact by storing it. */
    @Test
    void item10_aConfirmedDateGainsNoPrecision() {
        for (String expression : List.of("March 1847", "abt 1847", "bef 1847", "1845-1849")) {
            DateInterpretation proposed = DateExpressionParser.propose(expression).orElseThrow();
            StoredHistoricalDate d = confirmed(expression, proposed);
            assertThat(d.expression()).isEqualTo(expression);
            assertThat(d.interpretation()).as(expression).isEqualTo(proposed);
            assertThat(d.interpretation().first().day()).as(expression).isNull();
            assertThat(f.sql.sql("SELECT p1_day IS NULL AND p2_day IS NULL AND calendar = 'UNSPECIFIED' AND year_start = 'UNSPECIFIED'"
                    + " AND latest_jdn - coalesce(earliest_jdn, 0) >= 30 FROM gas.historical_date WHERE historical_date_id = :d")
                    .param("d", d.id()).query(Boolean.class).single()).as(expression).isTrue();
        }
        assertThat(confirmed("abt 1847", DateExpressionParser.propose("abt 1847").orElseThrow()).interpretation().first().modifier())
                .isEqualTo(DateModifier.ABOUT);
    }

    /** The persisted part of item 11: the calendar and the dual year are kept, and no conversion replaces them. */
    @Test
    void item11_aJulianDualYearStaysAsItWasRead() {
        DateInterpretation read = new DateInterpretation(DateForm.POINT, CalendarSystem.JULIAN, YearStart.MARCH_25,
                new DatePoint(1720, 2, 12, DateModifier.EXACT, false, 1721), null);
        StoredHistoricalDate d = confirmed("12 Feb 1720/21", read);
        assertThat(d.interpretation()).isEqualTo(read);
        assertThat(d.expression()).isEqualTo("12 Feb 1720/21");
    }

    /** The persisted part of item 18 (HD-7): where a date was found decides nothing about its calendar. */
    @Test
    void item18_noConventionComesFromTheRecordThePeriodOrTheOwner() {
        var catalog = f.rx.records().catalog();
        var source = catalog.createSource(f.admin, new org.genealogyarchive.records.CatalogService.SourceInput("Parish register (invented)", null,
                null, null, null, null, "Example Parish, England", "Julian calendar; the year begins 25 March"));
        ArchivalRecord r = f.rx.records().records().create(f.admin, new org.genealogyarchive.records.RecordService.RecordInput(null, "a baptism",
                source.sourceId(), null, "12 Feb 1720", null, null, null, Restriction.NORMAL));
        Person p = f.persons().create(f.editor, null, null, new NameInput("Baptised Example", null, null, null, null, "BIRTH", "12 Feb 1720",
                null, new ProvenanceInput(r.friendlyId(), null, "Old Style")));
        PersonName n = f.names(p).get(0);
        DateInterpretation proposed = DateExpressionParser.propose("12 Feb 1720").orElseThrow();
        StoredHistoricalDate d = f.persons().interpretNameDate(f.editor, p.personId(), n.personNameId(), n.version(), NameDate.VALID_FROM,
                proposed, InterpretationOrigin.PARSER_CONFIRMED).validFrom();
        assertThat(d.interpretation().calendar()).isEqualTo(CalendarSystem.UNSPECIFIED);
        assertThat(d.interpretation().yearStart()).isEqualTo(YearStart.UNSPECIFIED);
    }

    private StoredHistoricalDate confirmed(String expression, DateInterpretation reading) {
        Person p = f.persons().create(f.editor, null, null, new NameInput("Dated Example", null, null, null, null, null, expression, null,
                ProvenanceInput.NONE));
        PersonName n = f.names(p).get(0);
        return f.persons().interpretNameDate(f.editor, p.personId(), n.personNameId(), n.version(), NameDate.VALID_FROM, reading,
                InterpretationOrigin.PARSER_CONFIRMED).validFrom();
    }
}
