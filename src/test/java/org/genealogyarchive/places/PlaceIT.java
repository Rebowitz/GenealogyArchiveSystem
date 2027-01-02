package org.genealogyarchive.places;

import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkView;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.places.PlaceService.PlaceSummary;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Vocabulary;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Places, their Names and jurisdictions (BUILD-SPEC s.13; L-001, L-002, L-004; A-001 to A-003, A-010; D4-18 to D4-21, D4-30). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlaceIT {

    PlacesFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private static Details civil(JurisdictionBasis basis, String from, String to, String note) {
        return new Details(JurisdictionKind.CIVIL, basis, from, to, new ProvenanceInput(null, null, note));
    }

    // ---- identity --------------------------------------------------------------------------------

    @Test
    void a001_identitySurvivesEveryChange() {
        Place p = f.place("Millbrook");
        Place county = f.county("Identity County");
        PlaceName n = f.places().addName(f.editor, p.placeId(), NameInput.of("Mill Brook", "VARIANT"));
        f.places().prefer(f.editor, p.placeId(), p.version(), n.placeNameId(), null);
        f.places().correct(f.editor, p.placeId(), 2, new PlaceInput("STATE", "elsewhere", "39.1", "-78.2", "a guess", "another note"), "misread");
        f.link(p, county);
        Place d = f.places().delete(f.editor, p.placeId(), 3, null);
        Place r = f.places().restore(f.editor, p.placeId(), d.version(), null);
        assertThat(r.placeId()).isEqualTo(p.placeId());
        assertThat(r.friendlyId()).isEqualTo(p.friendlyId()).matches("PL\\d{5}");
        assertThat(r.createdAt()).isEqualTo(p.createdAt());
        assertThat(r.displayName()).isEqualTo("Mill Brook");
        assertThat(f.places().getByFriendlyId(f.viewer, " " + p.friendlyId().toLowerCase() + " ")).isEqualTo(r);
        assertThat(f.historyOf(p)).extracting(ChangeRecord::changeKind).containsExactly(ChangeKinds.CREATED, ChangeKinds.CREATED, ChangeKinds.CREATED,
                ChangeKinds.CORRECTED, ChangeKinds.CORRECTED, ChangeKinds.DELETED, ChangeKinds.RESTORED);
    }

    @Test
    void a002_numbersAreNeverReused() {
        Place a = f.place("First Number");
        f.places().delete(f.editor, a.placeId(), a.version(), null);
        Place b = f.place("Second Number");
        assertThat(Long.parseLong(b.friendlyId().substring(2))).isGreaterThan(Long.parseLong(a.friendlyId().substring(2)));
        assertThat(f.places().getByFriendlyId(f.viewer, a.friendlyId()).label()).isEqualTo(a.friendlyId() + " First Number (deleted)");
    }

    /** A-003, U-1: neither a Name nor a type is needed. */
    @Test
    void a003_aPlaceNeedsNothing() {
        Place p = f.places().create(f.editor, PlaceInput.NONE, null);
        assertThat(p.typeCode()).isNull();
        assertThat(p.coordinates()).isNull();
        assertThat(p.label()).isEqualTo(p.friendlyId() + " (name not known)");
        assertThat(f.names(p)).isEmpty();
    }

    /** Two Places of one name, type and location are two Places; nothing compares them. */
    @Test
    void identicalValuesAreNotOnePlace() {
        PlaceInput same = new PlaceInput("COUNTY", "in the valley", "39.1", "-78.2", null, null);
        assertThat(f.people.added(() -> {
            f.places().create(f.editor, same, NameInput.of("Twofold County", null));
            f.places().create(f.editor, same, NameInput.of("Twofold County", null));
        })).isEqualTo(Map.of("place", 2L, "place_name", 2L, "history place CREATED", 4L));
        assertThat(f.places().list(f.viewer, "twofold", null, false, 50)).hasSize(2);
    }

    // ---- Names -----------------------------------------------------------------------------------

    @Test
    void l001_namesOverTimeSameIdentity() {
        Place p = f.places().create(f.editor, PlaceInput.NONE, new NameInput("Opequon Settlement", "HISTORICAL", "abt 1740", "1785", ProvenanceInput.NONE));
        f.places().addName(f.editor, p.placeId(), new NameInput("Millbrook Town", "CURRENT", "1785", null, ProvenanceInput.NONE));
        f.places().addName(f.editor, p.placeId(), NameInput.of("Opeckon Settlemt.", "VARIANT"));
        List<PlaceName> names = f.names(p);
        assertThat(names).extracting(PlaceName::nameAsWritten).containsExactly("Opequon Settlement", "Millbrook Town", "Opeckon Settlemt.");
        assertThat(names).extracting(n -> n.validFrom() == null ? null : n.validFrom().expression()).containsExactly("abt 1740", "1785", null);
        Place renamed = f.places().prefer(f.editor, p.placeId(), p.version(), names.get(1).placeNameId(), "the present name");
        assertThat(renamed.placeId()).isEqualTo(p.placeId());
        assertThat(renamed.displayName()).isEqualTo("Millbrook Town");
        assertThat(f.names(p)).as("no Name is changed by preferring another").isEqualTo(names);
        for (String any : List.of("opequon", "MILLBROOK T", "opeckon settl")) {
            assertThat(f.places().list(f.viewer, any, null, false, 50)).as(any).extracting(s -> s.place().placeId()).contains(p.placeId());
        }
    }

    @Test
    void historicalAndModernNames() {
        Place county = f.county("Dunmore County");
        PlaceName modern = f.places().addName(f.editor, county.placeId(), new NameInput("Shenandoah County (invented)", "CURRENT", "1778", null,
                new ProvenanceInput(null, null, "renamed by an Act")));
        List<PlaceService.NameView> shown = f.places().names(f.viewer, county.placeId());
        assertThat(shown).extracting(PlaceService.NameView::typeLabel).containsExactly(null, "Current name");
        assertThat(shown).extracting(PlaceService.NameView::preferred).containsExactly(true, false);
        assertThat(shown.get(1).provenance().note()).isEqualTo("renamed by an Act");
        assertThat(modern.placeId()).isEqualTo(county.placeId());
    }

    /** Any wording is kept exactly as it was entered. */
    @Test
    void s13_sourceWordingIsPreserved() {
        String written = "ye Mannor of Græn-Håmlet,  commonly call'd \"Long Marſh\"";
        Place p = f.place(written);
        assertThat(f.names(p).get(0).nameAsWritten()).isEqualTo(written);
        assertThat(f.people.column("place_name", "place_id", p.placeId(), "name_as_written")).isEqualTo(written);
    }

    /** Finding 111-01 for Places: the row decides which Name is preferred, and the history tells the rows apart. */
    @Test
    void l001_thePreferredNameIsARow() {
        Place p = f.places().create(f.editor, PlaceInput.NONE, NameInput.of("Twin Ford", "HISTORICAL"));
        f.places().addName(f.editor, p.placeId(), new NameInput("Twin Ford", "VARIANT", null, null, new ProvenanceInput(null, null, "a map")));
        f.sql.sql("UPDATE gas.place_name SET sequence_number = 1 WHERE place_id = :p").param("p", p.placeId()).update();
        List<PlaceName> names = f.names(p);
        Place now = p;
        for (PlaceName n : List.of(names.get(1), names.get(0))) {
            long version = now.version();
            now = f.places().prefer(f.editor, p.placeId(), version, n.placeNameId(), null);
            assertThat(f.people.column("place", "place_id", p.placeId(), "display_name_id")).isEqualTo(n.placeNameId().toString());
            assertThat(now.version()).isEqualTo(version + 1);
            assertThat(f.historyOf(p)).last().satisfies(c -> assertThat(c.fieldChanges()).singleElement().satisfies(x ->
                    assertThat(x.after()).isEqualTo("Twin Ford (Name 1 [n" + n.placeNameId().toString().substring(24) + "])")));
            Place current = now;
            assertThat(f.people.added(() -> assertThat(f.places().prefer(f.editor, p.placeId(), current.version(), n.placeNameId(), null))
                    .isEqualTo(current))).as("the same row: nothing changes").isEmpty();
            assertThatThrownBy(() -> f.places().prefer(f.editor, p.placeId(), version, n.placeNameId(), null)).isInstanceOf(ConflictException.class);
        }
    }

    @Test
    void aDeletedNameIsNoLongerPreferredAndCanBeRestored() {
        Place p = f.place("Former Ferry");
        PlaceName other = f.places().addName(f.editor, p.placeId(), NameInput.of("Later Ferry", null));
        PlaceName n = f.names(p).get(0);
        PlaceName d = f.places().deleteName(f.editor, p.placeId(), n.placeNameId(), n.version(), "not this ferry");
        assertThat(f.again(p).displayNameId()).as("no other Name is chosen").isNull();
        assertThat(f.again(p).displayName()).as("a reading aid").isEqualTo("Later Ferry");
        assertThat(f.places().names(f.viewer, p.placeId())).hasSize(1);
        assertThat(f.places().names(f.editor, p.placeId())).hasSize(2);
        assertThat(f.places().list(f.viewer, "former ferry", null, true, 50)).isEmpty();
        assertThatThrownBy(() -> f.places().correctName(f.editor, p.placeId(), n.placeNameId(), d.version(), NameInput.of("x", null), null))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> f.places().prefer(f.editor, p.placeId(), f.again(p).version(), n.placeNameId(), null)).isInstanceOf(RuleViolationException.class);
        assertThat(f.places().restoreName(f.editor, p.placeId(), n.placeNameId(), d.version(), null).deleted()).isFalse();
        assertThat(f.names(p)).extracting(PlaceName::placeNameId).containsExactly(n.placeNameId(), other.placeNameId());
    }

    // ---- type, location and note -----------------------------------------------------------------

    /** D4-20: the digits stay as entered, and nothing makes them more exact. */
    @Test
    void approximateLocationAndCoordinatesAreKeptAsEntered() {
        Place p = f.places().create(f.editor, new PlaceInput(null, "near the fork,\nabout 3 miles above the mill", "39.10", "-078.2", "within a mile", null), null);
        assertThat(p.approximateLocation()).isEqualTo("near the fork,\nabout 3 miles above the mill");
        assertThat(p.coordinates()).isEqualTo("39.10, -78.2");
        assertThat(p.precisionNote()).isEqualTo("within a mile");
        assertThat(f.sql.sql("SELECT latitude::text || ' ' || longitude::text FROM gas.place WHERE place_id = :p").param("p", p.placeId())
                .query(String.class).single()).isEqualTo("39.10 -78.2");
        Place finer = f.places().correct(f.editor, p.placeId(), p.version(), new PlaceInput(null, null, "39.1", "-78.2", "within a mile", null), null);
        assertThat(finer.coordinates()).as("fewer digits is a change too").isEqualTo("39.1, -78.2");
        assertThat(finer.approximateLocation()).isNull();
    }

    @Test
    void coordinatesThatAreNoneAreRefused() {
        assertThat(f.people.added(() -> {
            for (String[] c : new String[][] {{"91", "0", null}, {"-90.01", "0", null}, {"0", "180.5", null}, {"0", "-181", null}, {"39,1", "-78,2", null},
                    {"39N", "78W", null}, {"1e1", "0", null}, {"39.123456789", "0", null}, {"39.1", "", null}, {null, "-78.2", null}, {"NaN", "0", null},
                    {null, null, "within a mile"}}) {
                assertThatThrownBy(() -> f.places().create(f.editor, new PlaceInput(null, null, c[0], c[1], c[2], null), null)).as(String.join("/", Arrays.asList(c)))
                        .isInstanceOf(RuleViolationException.class);
            }
        })).isEmpty();
        assertThat(f.places().create(f.editor, new PlaceInput(null, null, "-90", "180", null, null), null).coordinates()).as("the limits themselves")
                .isEqualTo("-90, 180");
    }

    @Test
    void invalidInputIsRefusedAndNothingIsStored() {
        Place p = f.place("Steady Place");
        Place deleted = f.place("Deleted Place");
        f.places().delete(f.editor, deleted.placeId(), deleted.version(), null);
        PlaceName n = f.names(p).get(0);
        Place other = f.place("Other Place");
        assertThat(f.people.added(() -> {
            for (Runnable r : List.<Runnable>of(
                    () -> f.places().create(f.editor, PlaceInput.ofType("VILLAGE_UNKNOWN"), null),
                    () -> f.places().create(f.editor, PlaceInput.NONE, NameInput.of("  ", null)),
                    () -> f.places().create(f.editor, PlaceInput.NONE, NameInput.of("x".repeat(501), null)),
                    () -> f.places().addName(f.editor, p.placeId(), NameInput.of("X", "BIRTH")),
                    () -> f.places().addName(f.editor, deleted.placeId(), NameInput.of("X", null)),
                    () -> f.places().delete(f.editor, deleted.placeId(), 2, null),
                    () -> f.links().create(f.editor, p.placeId(), p.placeId(), Details.of(JurisdictionKind.CIVIL)),
                    () -> f.links().create(f.editor, p.placeId(), deleted.placeId(), Details.of(JurisdictionKind.CIVIL)),
                    () -> f.links().create(f.editor, deleted.placeId(), p.placeId(), Details.of(JurisdictionKind.CIVIL)),
                    () -> f.links().create(f.editor, p.placeId(), other.placeId(), Details.of(null)))) {
                assertThatThrownBy(r::run).isInstanceOf(RuleViolationException.class);
            }
            for (Runnable r : List.<Runnable>of(
                    () -> f.places().get(f.editor, UUID.randomUUID()),
                    () -> f.places().getByFriendlyId(f.editor, "P00001"),
                    () -> f.places().getByFriendlyId(f.editor, "PL99999"),
                    () -> f.places().deleteName(f.editor, other.placeId(), n.placeNameId(), n.version(), null),
                    () -> f.places().prefer(f.editor, other.placeId(), other.version(), n.placeNameId(), null),
                    () -> f.links().create(f.editor, p.placeId(), UUID.randomUUID(), Details.of(JurisdictionKind.CIVIL)))) {
                assertThatThrownBy(r::run).isInstanceOf(NotFoundException.class);
            }
        })).isEmpty();
    }

    @Test
    void sec008_aStaleSaveConflicts() {
        Place p = f.place("Contested Place");
        PlaceName n = f.names(p).get(0);
        JurisdictionLink l = f.link(p, f.place("Contested County"));
        f.places().correct(f.people.rx.otherEditor(), p.placeId(), p.version(), PlaceInput.ofType("COUNTY"), null);
        f.places().correctName(f.people.rx.otherEditor(), p.placeId(), n.placeNameId(), n.version(), NameInput.of("Contested Place II", null), null);
        f.links().correct(f.people.rx.otherEditor(), l.linkId(), l.version(), civil(JurisdictionBasis.DISPUTED, null, null, null), null);
        assertThat(f.people.added(() -> {
            for (Runnable r : List.<Runnable>of(
                    () -> f.places().correct(f.editor, p.placeId(), p.version(), PlaceInput.NONE, null),
                    () -> f.places().delete(f.editor, p.placeId(), p.version(), null),
                    () -> f.places().correctName(f.editor, p.placeId(), n.placeNameId(), n.version(), NameInput.of("x", null), null),
                    () -> f.places().deleteName(f.editor, p.placeId(), n.placeNameId(), n.version(), null),
                    () -> f.links().correct(f.editor, l.linkId(), l.version(), Details.of(JurisdictionKind.OTHER), null),
                    () -> f.links().withdraw(f.editor, l.linkId(), l.version(), null))) {
                assertThatThrownBy(r::run).isInstanceOf(ConflictException.class);
            }
        })).isEmpty();
    }

    /** The category groups and filters; the same name in any category is found without it. */
    @Test
    void d4_18_theTypeFiltersListsAndDecidesNothing() {
        f.all().placeTypes().add(f.admin, "HAMLET", "Hamlet", PlaceType.Category.LOCALITY, null);
        Place hamlet = f.places().create(f.editor, PlaceInput.ofType("hamlet"), NameInput.of("Filterford", null));
        Place county = f.places().create(f.editor, PlaceInput.ofType("COUNTY"), NameInput.of("Filterford County", null));
        Place untyped = f.place("Filterford Mill");
        assertThat(ids(f.places().list(f.viewer, "filterford", null, false, 50))).containsExactly(hamlet.placeId(), county.placeId(), untyped.placeId());
        assertThat(ids(f.places().list(f.viewer, "filterford", PlaceType.Category.LOCALITY, false, 50))).containsExactly(hamlet.placeId());
        assertThat(ids(f.places().list(f.viewer, "filterford", PlaceType.Category.JURISDICTIONAL, false, 50))).containsExactly(county.placeId());
        // A locality may contain a county and a county may lie within a locality: types restrict no link.
        assertThat(f.link(county, hamlet).withdrawn()).isFalse();
        PlaceType t = f.all().placeTypes().all(f.viewer).stream().filter(x -> x.code().equals("HAMLET")).findFirst().orElseThrow();
        f.all().placeTypes().correct(f.admin, "HAMLET", t.version(), "Small hamlet", null, true);
        assertThat(f.places().correct(f.editor, hamlet.placeId(), hamlet.version(), new PlaceInput("HAMLET", null, null, null, null, "kept"), null)
                .typeCode()).as("a retired type stays where it is used").isEqualTo("HAMLET");
        assertThatThrownBy(() -> f.places().create(f.editor, PlaceInput.ofType("HAMLET"), null)).isInstanceOf(RuleViolationException.class);
        f.people.rx.records().vocabularies().add(f.admin, Vocabulary.PLACE_NAME_TYPE, "NICK", "Nickname of a Place", null);
        assertThat(f.places().addName(f.editor, hamlet.placeId(), NameInput.of("The Corners", "nick")).nameType()).isEqualTo("NICK");
    }

    private static List<UUID> ids(List<PlaceSummary> found) {
        return found.stream().map(s -> s.place().placeId()).toList();
    }

    /** D4-21: alphabetical, in any case, without ranking; what a Place lay within tells namesakes apart. */
    @Test
    void sr008_theListIsAlphabeticalAndSuggestsNothing() {
        Place b = f.place("Lookup bend");
        Place a = f.place("lookup Alder");
        Place va = f.place("Lookup State East");
        f.link(a, va);
        List<PlaceSummary> found = f.places().list(f.viewer, "LOOKUP", null, false, 50);
        assertThat(ids(found)).containsExactly(a.placeId(), b.placeId(), va.placeId());
        assertThat(found.get(0).within()).containsExactly(va.label());
        assertThat(f.places().list(f.viewer, "lokup", null, false, 50)).as("no similarity").isEmpty();
        assertThat(f.places().list(f.viewer, "%", null, false, 50)).as("no wildcard").isEmpty();
    }

    // ---- jurisdictions ---------------------------------------------------------------------------

    @Test
    void l002_countyChangeKeepsPlaceIdentity() {
        Place village = f.place("Changing Village");
        Place frederick = f.county("Old County");
        Place clarke = f.county("New County");
        JurisdictionLink before = f.link(village, frederick, null, "1838");
        Map<String, List<String>> rows = f.people.rows("place", "place_name");
        assertThat(f.people.added(() -> f.links().create(f.editor, village.placeId(), clarke.placeId(), civil(JurisdictionBasis.RECOGNISED, "1838", null, null))))
                .isEqualTo(Map.of("jurisdiction_link", 1L, "historical_date", 1L, "history jurisdiction_link CREATED", 1L));
        assertThat(f.people.rows("place", "place_name")).as("no Place and no Name changed").isEqualTo(rows);
        assertThat(f.within(village)).hasSize(2).contains(before);
        assertThat(f.links().cycles(f.viewer, village.placeId()).cycles()).isEmpty();
    }

    /** Clarifications s.1.2 (a). */
    @Test
    void localityChangesCounty() {
        Place village = f.place("Moving Millbrook");
        Place first = f.county("First County");
        Place second = f.county("Second County");
        f.link(village, second, "1838", null);
        f.link(village, first, null, "1838");
        assertThat(f.links().ofPlace(f.viewer, village.placeId()).within()).extracting(v -> v.other().label())
                .as("in the order of the confirmed dates, whichever was entered first").containsExactly(first.label(), second.label());
        assertThat(f.links().ofPlace(f.viewer, second.placeId()).contains()).extracting(v -> v.other().placeId()).containsExactly(village.placeId());
        assertThat(f.again(village)).isEqualTo(village);
    }

    /** Clarifications s.1.2 (b): the county stays the same unit while its extent changes. */
    @Test
    void countyBoundaryChangeKeepsIdentity() {
        Place county = f.county("Shrinking County");
        Place newer = f.county("Eastern County");
        Place east = f.place("Eastern Village");
        Place west = f.place("Western Village");
        f.link(west, county);
        f.link(east, county, null, "1838");
        f.link(east, newer, "1838", null);
        Place noted = f.places().correct(f.editor, county.placeId(), county.version(), new PlaceInput("COUNTY", null, null, null, null,
                "lost its eastern part in 1838 (Acts of Assembly, invented)"), null);
        assertThat(noted.placeId()).isEqualTo(county.placeId());
        assertThat(noted.friendlyId()).isEqualTo(county.friendlyId());
        assertThat(f.links().ofPlace(f.viewer, county.placeId()).contains()).extracting(v -> v.other().placeId())
                .containsExactlyInAnyOrder(west.placeId(), east.placeId());
    }

    /** Clarifications s.1.2 (c): overlapping by kind, and claimed by two at once. */
    @Test
    void overlappingAndDisputedJurisdictionsCoexist() {
        Place farm = f.place("Disputed Farm");
        Place parish = f.place("Overlap Parish");
        Place one = f.county("Claimant County One");
        Place two = f.county("Claimant County Two");
        f.links().create(f.editor, farm.placeId(), parish.placeId(), new Details(JurisdictionKind.ECCLESIASTICAL, null, null, null, ProvenanceInput.NONE));
        f.links().create(f.editor, farm.placeId(), one.placeId(), civil(JurisdictionBasis.CLAIMED, "1774", "1780", "a petition"));
        f.links().create(f.editor, farm.placeId(), two.placeId(), civil(JurisdictionBasis.DISPUTED, "1774", "1780", "a survey"));
        List<LinkView> shown = f.links().ofPlace(f.viewer, farm.placeId()).within();
        assertThat(shown).extracting(v -> v.link().basis()).containsExactly(JurisdictionBasis.UNKNOWN, JurisdictionBasis.CLAIMED, JurisdictionBasis.DISPUTED);
        assertThat(shown).extracting(v -> v.link().kind()).containsExactly(JurisdictionKind.ECCLESIASTICAL, JurisdictionKind.CIVIL, JurisdictionKind.CIVIL);
        assertThat(shown).extracting(v -> v.provenance().note()).containsExactly(null, "a petition", "a survey");
        assertThat(shown).noneMatch(v -> v.link().withdrawn());
    }

    /** A-010: even two links that say the opposite about the same Places stay, each with its own source. */
    @Test
    void a010_conflictingJurisdictionLinks() {
        Place p = f.place("Contradicted Village");
        Place q = f.county("Contradicted County");
        ArchivalRecord deed = f.people.record(Restriction.NORMAL);
        f.links().create(f.editor, p.placeId(), q.placeId(), new Details(JurisdictionKind.CIVIL, JurisdictionBasis.RECOGNISED, "1800", "1820",
                new ProvenanceInput(deed.friendlyId(), null, null)));
        f.links().create(f.editor, p.placeId(), q.placeId(), civil(JurisdictionBasis.DISPUTED, "1830", "1810", "the other deed"));
        List<JurisdictionLink> links = f.within(p);
        assertThat(links).hasSize(2);
        assertThat(links.get(0).provenance().recordId()).isEqualTo(deed.recordId());
        assertThat(links.get(1).validTo().expression()).as("no date is held against another").isEqualTo("1810");
    }

    /** D4-30 B: formation is told by dated links and a sourced note, and by nothing else. */
    @Test
    void countyFormationExpressedByContainmentAndNote() {
        Place parent = f.county("Parent County");
        Place village = f.place("Formation Village");
        f.link(village, parent, null, "1836");
        Map<String, Long> added = f.people.added(() -> {
            Place formed = f.places().create(f.editor, new PlaceInput("COUNTY", null, null, null, null,
                    "Formed 1836 from part of Parent County (Acts of Assembly, 1836, ch. 61; invented)"), NameInput.of("Formed County", null));
            f.links().create(f.editor, village.placeId(), formed.placeId(), civil(JurisdictionBasis.RECOGNISED, "1836", null, null));
        });
        assertThat(added).isEqualTo(Map.of("place", 1L, "place_name", 1L, "jurisdiction_link", 1L, "historical_date", 1L,
                "history place CREATED", 2L, "history jurisdiction_link CREATED", 1L));
        assertThat(f.sql.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas' AND (table_name LIKE '%formation%'"
                + " OR table_name LIKE '%jurisdiction%' OR table_name LIKE '%boundary%')").query(String.class).list()).containsExactly("jurisdiction_link");
    }

    /** L-004: no column of a Place says anything about Property or Structure. */
    @Test
    void l004_placeHasNoPropertyColumns() {
        assertThat(f.sql.sql("SELECT column_name FROM information_schema.columns WHERE table_schema = 'gas' AND table_name = 'place' ORDER BY ordinal_position")
                .query(String.class).list()).containsExactly("place_id", "friendly_number", "display_name_id", "place_type", "approximate_location", "latitude",
                "longitude", "precision_note", "note", "lifecycle", "deleted_at", "deleted_by", "created_at", "created_by", "row_version");
        assertThat(f.sql.sql("SELECT count(*) FROM information_schema.columns WHERE table_schema = 'gas' AND table_name IN ('place', 'place_name',"
                + " 'jurisdiction_link') AND (column_name LIKE '%property%' OR column_name LIKE '%structure%' OR column_name LIKE '%owner%'"
                + " OR column_name LIKE '%restrict%')").query(Long.class).single()).isZero();
    }

    /** A Place that is both a locality and a unit is two Places only because the researcher says so (clarifications s.1.4). */
    @Test
    void twoPlacesWhenHistoriesDiverge() {
        Place town = f.place("Diverging Town");
        Place municipality = f.place("Town of Diverging");
        JurisdictionLink l = f.links().create(f.editor, town.placeId(), municipality.placeId(), civil(null, "1850", null, "incorporated 1850"));
        assertThat(l.kind()).isEqualTo(JurisdictionKind.CIVIL);
        assertThat(l.basis()).as("not assumed").isEqualTo(JurisdictionBasis.UNKNOWN);
        assertThat(f.places().list(f.viewer, "diverging", null, false, 50)).hasSize(2);
    }

    @Test
    void aLinkIsCorrectedOrWithdrawnAndItsPlacesStay() {
        Place p = f.place("Corrected Village");
        Place q = f.county("Corrected County");
        JurisdictionLink l = f.link(p, q);
        JurisdictionLink c = f.links().correct(f.editor, l.linkId(), l.version(), new Details(JurisdictionKind.JUDICIAL, JurisdictionBasis.RECOGNISED, "1801",
                null, new ProvenanceInput(null, null, "the order book")), "misread");
        assertThat(c.placeId()).isEqualTo(l.placeId());
        assertThat(c.jurisdictionPlaceId()).isEqualTo(l.jurisdictionPlaceId());
        assertThat(c.kind()).isEqualTo(JurisdictionKind.JUDICIAL);
        assertThat(f.people.added(() -> assertThat(f.links().correct(f.editor, c.linkId(), c.version(), new Details(JurisdictionKind.JUDICIAL,
                JurisdictionBasis.RECOGNISED, "1801", null, new ProvenanceInput(null, null, "the order book")), null)).isEqualTo(c))).isEmpty();
        JurisdictionLink w = f.links().withdraw(f.editor, c.linkId(), c.version(), "another village");
        assertThat(w.withdrawn()).isTrue();
        for (Runnable r : List.<Runnable>of(
                () -> f.links().correct(f.editor, w.linkId(), w.version(), Details.of(JurisdictionKind.CIVIL), null),
                () -> f.links().withdraw(f.editor, w.linkId(), w.version(), null))) {
            assertThatThrownBy(r::run).isInstanceOf(RuleViolationException.class).hasMessageContaining("withdrawn");
        }
        assertThat(f.within(p)).as("still shown").containsExactly(w);
        assertThat(f.links().history(f.viewer, l.linkId(), f.history())).extracting(ChangeRecord::changeKind)
                .containsExactly(ChangeKinds.CREATED, ChangeKinds.CORRECTED, ChangeKinds.WITHDRAWN);
        assertThat(f.links().history(f.viewer, l.linkId(), f.history())).last().extracting(ChangeRecord::reason).isEqualTo("another village");
    }
}
