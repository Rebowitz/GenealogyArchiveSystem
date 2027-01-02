package org.genealogyarchive.places;

import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.people.PersonName;
import org.genealogyarchive.people.PersonService;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.CatalogService.SourceInput;
import org.genealogyarchive.records.RecordService.RecordInput;
import org.genealogyarchive.records.Source;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the archive must never conclude by itself (plan s.9.2), for the items of WP3: 15, 19 and the persisted part of 18.
 * Each test compares everything that an action added to the whole database, rows and Change History, with exactly what the
 * researcher entered.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlacesProhibitedInferenceIT {

    PlacesFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    @Test
    void item15_aChangeOfNameOrJurisdictionMakesNoOtherPlace() {
        Place p = f.place("Renamed Village");
        Place one = f.county("County Before");
        Place two = f.county("County After");
        JurisdictionLink l = f.link(p, one);
        assertThat(f.people.added(() -> {
            f.places().addName(f.editor, p.placeId(), new NameInput("Renamed Town", "CURRENT", "1838", null, ProvenanceInput.NONE));
            f.links().create(f.editor, p.placeId(), two.placeId(), new Details(JurisdictionKind.CIVIL, null, "1838", null, ProvenanceInput.NONE));
        })).isEqualTo(Map.of("place_name", 1L, "jurisdiction_link", 1L, "historical_date", 2L, "history place CREATED", 1L,
                "history jurisdiction_link CREATED", 1L));
        assertThat(f.again(p)).isEqualTo(p);
        assertThat(f.links().get(f.viewer, l.linkId())).as("the earlier link is neither ended nor withdrawn").isEqualTo(l);
        assertThat(f.people.added(() -> f.places().correct(f.editor, p.placeId(), p.version(), PlaceInput.ofType("COUNTY"), null)))
                .as("nor does another type make another Place").isEqualTo(Map.of("history place CORRECTED", 1L));
    }

    /** D4-30: whatever a note says, it stays a note. */
    @Test
    void item19_noFormationAssertionFromNoteOrLinks() {
        Place parent = f.county("Noted Parent County");
        ArchivalRecord act = f.people.record(Restriction.NORMAL);
        String note = "Formed in 1836 from Noted Parent County and part of Other County; within Virginia; 39.1, -78.2; see " + act.friendlyId();
        Map<String, List<String>> before = f.people.rows("historical_date", "jurisdiction_link");
        Place[] formed = new Place[1];
        assertThat(f.people.added(() -> formed[0] = f.places().create(f.editor, new PlaceInput("COUNTY", "cut from Noted Parent County", null, null, null, note),
                new NameInput("Noted New County", null, null, null, new ProvenanceInput(act.friendlyId(), null, "formed from Noted Parent County")))))
                .isEqualTo(Map.of("place", 1L, "place_name", 1L, "history place CREATED", 2L));
        assertThat(f.people.added(() -> f.places().correct(f.editor, formed[0].placeId(), formed[0].version(), new PlaceInput("COUNTY", null, null, null, null,
                note + " (an Act of 1836)"), null))).isEqualTo(Map.of("history place CORRECTED", 1L));
        assertThat(f.people.rows("historical_date", "jurisdiction_link")).isEqualTo(before);
        assertThat(f.again(formed[0]).coordinates()).isNull();
        assertThat(f.links().ofPlace(f.viewer, parent.placeId())).isEqualTo(new JurisdictionService.LinksView(List.of(), List.of()));
    }

    /** A link says what was entered: nothing follows from two of them, and no way up is filled in. */
    @Test
    void linksImplyNoOtherLinks() {
        Place farm = f.place("Implied Farm");
        Place county = f.county("Implied County");
        Place state = f.places().create(f.editor, PlaceInput.ofType("STATE"), NameInput.of("Implied State", null));
        assertThat(f.people.added(() -> {
            f.link(farm, county);
            f.link(county, state);
        })).isEqualTo(Map.of("jurisdiction_link", 2L, "history jurisdiction_link CREATED", 2L));
        assertThat(f.within(farm)).hasSize(1);
        assertThat(f.links().ofPlace(f.viewer, state.placeId()).contains()).hasSize(1);
    }

    /** D4-19: the jurisdiction of a Source is text, before and after a Place of that name exists. */
    @Test
    void d4_19_aSourcesJurisdictionStaysText() {
        Source[] s = new Source[1];
        assertThat(f.people.added(() -> s[0] = f.people.rx.records().catalog().createSource(f.admin, new SourceInput("Deed Book (invented)", null, null, null, null, null,
                "County of Textonly", null)))).doesNotContainKeys("place", "place_name", "jurisdiction_link");
        Map<String, List<String>> before = f.people.rows("source");
        f.county("County of Textonly");
        assertThat(f.people.rows("source")).isEqualTo(before);
        assertThat(f.sql.sql("SELECT count(*) FROM information_schema.columns WHERE table_schema = 'gas' AND table_name = 'source' AND column_name LIKE '%place%'")
                .query(Long.class).single()).isZero();
    }

    /**
     * The persisted part of item 18 (HD-7): one expression, confirmed as proposed, on owners that differ in Place, type,
     * jurisdiction, Record, Source and period, is read in exactly one way. No convention comes from any of them.
     */
    @Test
    void item18_noConventionComesFromPlaceJurisdictionRecordOrPeriod() {
        String expression = "12 Feb 1720";
        DateInterpretation proposed = DateExpressionParser.propose(expression).orElseThrow();
        Place england = f.place("England");
        Place virginia = f.places().create(f.editor, PlaceInput.ofType("STATE"), NameInput.of("Virginia", null));
        Source register = f.people.rx.records().catalog().createSource(f.admin, new SourceInput("Parish register (invented)", null, null, null, null, null,
                "England", "Julian calendar; the year begins 25 March"));
        ArchivalRecord baptism = f.people.rx.records().records().create(f.admin, new RecordInput(null, "a baptism", register.sourceId(), null, expression, null,
                null, null, Restriction.NORMAL));
        List<StoredHistoricalDate> read = new ArrayList<>();
        for (Place within : List.of(england, virginia)) {
            for (ProvenanceInput found : List.of(ProvenanceInput.NONE, new ProvenanceInput(baptism.friendlyId(), null, "Old Style"))) {
                for (String until : new String[] {null, "1700", "1900"}) {
                    Place p = f.places().create(f.editor, new PlaceInput(null, "in " + within.displayName(), null, null, null, "before the calendar act"),
                            new NameInput("Conventional Parish", null, expression, until, found));
                    JurisdictionLink l = f.links().create(f.editor, p.placeId(), within.placeId(), new Details(JurisdictionKind.ECCLESIASTICAL,
                            JurisdictionBasis.RECOGNISED, expression, until, found));
                    PlaceName n = f.names(p).get(0);
                    read.add(f.places().interpretNameDate(f.editor, p.placeId(), n.placeNameId(), n.version(), NameDate.VALID_FROM, proposed,
                            InterpretationOrigin.PARSER_CONFIRMED).validFrom());
                    read.add(f.links().interpretDate(f.editor, l.linkId(), l.version(), LinkDate.VALID_FROM, proposed, InterpretationOrigin.PARSER_CONFIRMED)
                            .validFrom());
                }
            }
        }
        // And a date of a Person, found in the same Record.
        var person = f.people.persons().create(f.editor, null, null, new PersonService.NameInput("Baptised Example", null, null, null, null, null, expression,
                null, new ProvenanceInput(baptism.friendlyId(), null, null)));
        PersonName pn = f.people.names(person).get(0);
        read.add(f.people.persons().interpretNameDate(f.editor, person.personId(), pn.personNameId(), pn.version(), PersonService.NameDate.VALID_FROM, proposed,
                InterpretationOrigin.PARSER_CONFIRMED).validFrom());
        assertThat(read).hasSize(25).allSatisfy(d -> {
            assertThat(d.interpretation().calendar()).isEqualTo(CalendarSystem.UNSPECIFIED);
            assertThat(d.interpretation().yearStart()).isEqualTo(YearStart.UNSPECIFIED);
            assertThat(d.interpretation()).isEqualTo(proposed);
            assertThat(d.envelope()).isEqualTo(read.get(0).envelope());
        });
        // Confirming a link's date changed nothing about the Places, and placing them changed no date.
        assertThat(f.again(england)).isEqualTo(england);
        assertThat(f.again(virginia)).isEqualTo(virginia);
    }
}
