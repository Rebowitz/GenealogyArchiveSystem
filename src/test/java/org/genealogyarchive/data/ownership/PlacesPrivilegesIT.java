package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionBasis;
import org.genealogyarchive.places.JurisdictionKind;
import org.genealogyarchive.places.JurisdictionLink;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.Place;
import org.genealogyarchive.places.PlaceName;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.places.PlaceServices;
import org.genealogyarchive.places.PlaceType;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.records.VocabularyTerm;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Phase 4 WP3: the privileges that Places would need beyond the adopted allocation (OD-6) once the archive runs with a
 * separate runtime role. They are a <b>proposal</b> (docs/PHASE-4-WP3-LOCKS-AND-PRIVILEGES.md), to be decided together with
 * that for People. They are granted here to a role of this test's own database only; {@link AdoptedGrants} is unchanged.
 */
class PlacesPrivilegesIT {

    /** Exactly what is proposed for Places. {@code UPDATE historical_date} is in the proposal for People as well. */
    static final Map<String, List<String>> PROPOSED = new TreeMap<>(Map.of(
            "place", List.of("SELECT", "INSERT", "UPDATE"),
            "place_name", List.of("SELECT", "INSERT", "UPDATE"),
            "jurisdiction_link", List.of("SELECT", "INSERT", "UPDATE"),
            "historical_date", List.of("UPDATE"),
            "place_type", List.of("INSERT", "UPDATE"),
            "place_name_type", List.of("INSERT", "UPDATE")));

    PlacesFixture f;
    String role;
    HikariDataSource runtime;
    CoreServices services;
    ArchivalRecord record;
    final AtomicInteger run = new AtomicInteger();

    @BeforeEach
    void setUp(@TempDir Path temp) throws IOException, SQLException {
        f = PlacesFixture.create(temp);
        record = f.people.record(Restriction.NORMAL);
        role = f.people.rx.fx.db.name() + "_rt";
        dba("CREATE ROLE " + role + " LOGIN PASSWORD 'synthetic' NOSUPERUSER NOCREATEDB NOCREATEROLE");
        dba("GRANT USAGE ON SCHEMA gas TO " + role);
        dba("GRANT USAGE ON ALL SEQUENCES IN SCHEMA gas TO " + role);
        for (Map.Entry<String, String> e : AdoptedGrants.TABLES.entrySet()) {
            // The installation state belongs to the control schema, which this database does not have.
            if (f.sql.sql("SELECT to_regclass(:t) IS NOT NULL").param("t", "gas." + e.getKey()).query(Boolean.class).single()) {
                dba("GRANT " + e.getValue() + " ON gas." + e.getKey() + " TO " + role);
            }
        }
        DatabaseSettings own = f.people.rx.fx.db.settings();
        runtime = DataSources.create(new DatabaseSettings(f.people.rx.fx.db.url(), role, org.genealogyarchive.config.Secret.of("synthetic"), 6), "runtime");
        services = CoreServices.create(runtime, TestDatabase.installationConfig(own), Clock.systemUTC());
    }

    @AfterEach
    void tearDown() throws SQLException {
        runtime.close();
        dba("DROP OWNED BY " + role);
        dba("DROP ROLE " + role);
        f.close();
    }

    private void dba(String statement) throws SQLException {
        try (Connection c = f.people.rx.fx.db.connectAsDba(); Statement s = c.createStatement()) {
            s.execute(statement);
        }
    }

    /** The adopted allocation stays as it is, and with it alone Places cannot be used. */
    @Test
    void theAdoptedAllocationGivesPlacesNothing() {
        assertThat(AdoptedGrants.TABLES).doesNotContainKeys("place", "place_name", "jurisdiction_link").containsEntry("place_type", "SELECT")
                .containsEntry("place_name_type", "SELECT");
        assertThat(denied()).isTrue();
    }

    /** With the proposal every Places operation works; without any single privilege of it one of them is denied. */
    @Test
    void theProposalIsSufficientAndEachPartOfItIsNeeded() throws SQLException {
        for (Map.Entry<String, List<String>> e : PROPOSED.entrySet()) {
            dba("GRANT " + String.join(", ", e.getValue()) + " ON gas." + e.getKey() + " TO " + role);
        }
        everything();
        List<String> needless = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : PROPOSED.entrySet()) {
            for (String privilege : e.getValue()) {
                dba("REVOKE " + privilege + " ON gas." + e.getKey() + " FROM " + role);
                if (!denied()) {
                    needless.add(privilege + " " + e.getKey());
                }
                dba("GRANT " + privilege + " ON gas." + e.getKey() + " TO " + role);
            }
        }
        dba("REVOKE USAGE ON SEQUENCE gas.friendly_id_seq_place FROM " + role);
        assertThat(denied()).as("the sequence of the Place IDs, which ALL SEQUENCES covers if it is granted after V0027").isTrue();
        dba("GRANT USAGE ON SEQUENCE gas.friendly_id_seq_place TO " + role);
        assertThat(needless).isEmpty();
        everything();
    }

    private boolean denied() {
        Throwable t = catchThrowable(this::everything);
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException s && "42501".equals(s.getSQLState())) {
                return true;
            }
        }
        assertThat(t).as("either everything works, or a privilege is missing").isNull();
        return false;
    }

    /** Each operation on Places, reading and writing, as the runtime role. */
    private void everything() {
        PlaceServices places = services.places();
        Actor editor = f.editor;
        String n = String.valueOf(run.incrementAndGet());
        DateInterpretation y1838 = PlacesFixture.year("1838");
        ProvenanceInput found = new ProvenanceInput(record.friendlyId(), null, null);

        VocabularyTerm term = services.records().vocabularies().add(f.admin, Vocabulary.PLACE_NAME_TYPE, "T" + n, "Type " + n, null);
        services.records().vocabularies().correct(f.admin, Vocabulary.PLACE_NAME_TYPE, term.code(), term.version(), "Type", null, true);
        PlaceType type = places.placeTypes().add(f.admin, "K" + n, "Kind " + n, PlaceType.Category.LOCALITY, null);
        places.placeTypes().correct(f.admin, type.code(), type.version(), "Kind", null, true);

        Place a = places.places().create(editor, PlaceInput.ofType("COUNTY"), new NameInput("Ann County " + n, "HISTORICAL", "1838", null, found));
        Place b = places.places().create(editor, PlaceInput.NONE, null);
        PlaceName name = places.places().names(editor, a.placeId()).get(0).name();
        name = places.places().interpretNameDate(editor, a.placeId(), name.placeNameId(), name.version(), NameDate.VALID_FROM, y1838,
                InterpretationOrigin.RESEARCHER);
        name = places.places().correctName(editor, a.placeId(), name.placeNameId(), name.version(), new NameInput("Anne County " + n, "HISTORICAL",
                "1839", "1900", found), null);
        places.places().addName(editor, a.placeId(), NameInput.of("Nan County " + n, "VARIANT"));
        a = places.places().correct(editor, a.placeId(), a.version(), new PlaceInput("STATE", "in the hills", "39.1", "-78.2", null, null), null);
        a = places.places().prefer(editor, a.placeId(), a.version(), null, null);
        name = places.places().deleteName(editor, a.placeId(), name.placeNameId(), name.version(), null);
        places.places().restoreName(editor, a.placeId(), name.placeNameId(), name.version(), null);
        b = places.places().delete(editor, b.placeId(), b.version(), null);
        b = places.places().restore(editor, b.placeId(), b.version(), null);

        JurisdictionLink l = places.jurisdictions().create(editor, b.placeId(), a.placeId(), new Details(JurisdictionKind.CIVIL, null, "1838", null, found));
        l = places.jurisdictions().interpretDate(editor, l.linkId(), l.version(), LinkDate.VALID_FROM, y1838, InterpretationOrigin.RESEARCHER);
        l = places.jurisdictions().correct(editor, l.linkId(), l.version(), new Details(JurisdictionKind.CIVIL, JurisdictionBasis.DISPUTED, "1839", null,
                found), null);
        places.jurisdictions().withdraw(editor, l.linkId(), l.version(), null);

        for (Actor reader : List.of(f.viewer, f.admin)) {
            assertThat(places.places().list(reader, "County " + n, PlaceType.Category.JURISDICTIONAL, true, 50)).isNotEmpty();
            places.places().getByFriendlyId(reader, a.friendlyId());
            places.places().history(reader, a.placeId(), services.history());
            places.jurisdictions().ofPlace(reader, a.placeId());
            places.jurisdictions().cycles(reader, b.placeId());
            places.jurisdictions().history(reader, l.linkId(), services.history());
        }
    }
}
