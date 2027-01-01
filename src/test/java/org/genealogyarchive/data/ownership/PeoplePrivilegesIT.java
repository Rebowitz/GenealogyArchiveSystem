package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.IdentityProposal;
import org.genealogyarchive.people.LivingStatus;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonName;
import org.genealogyarchive.people.PersonRelationship;
import org.genealogyarchive.people.PersonService.NameDate;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.people.RelationshipService.PeriodDate;
import org.genealogyarchive.people.RelationshipType;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.records.VocabularyTerm;
import org.genealogyarchive.testsupport.PeopleFixture;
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
 * Phase 4 WP2: the privileges that People would need beyond the adopted allocation (OD-6) once the archive runs with a
 * separate runtime role. They are a <b>proposal</b> (docs/PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md). They are granted here to a
 * role of this test's own database only; {@link AdoptedGrants}, which the candidate uses, is unchanged.
 */
class PeoplePrivilegesIT {

    /** Exactly what is proposed: table to added privileges. */
    static final Map<String, List<String>> PROPOSED = new TreeMap<>(Map.of(
            "person", List.of("SELECT", "INSERT", "UPDATE"),
            "person_name", List.of("SELECT", "INSERT", "UPDATE"),
            "person_relationship", List.of("SELECT", "INSERT", "UPDATE"),
            "person_identity_proposal", List.of("SELECT", "INSERT", "UPDATE"),
            "historical_date", List.of("UPDATE"),
            "person_name_type", List.of("INSERT", "UPDATE"),
            "relationship_type", List.of("INSERT", "UPDATE")));

    PeopleFixture f;
    String role;
    HikariDataSource runtime;
    CoreServices services;
    ArchivalRecord record;
    final AtomicInteger run = new AtomicInteger();

    @BeforeEach
    void setUp(@TempDir Path temp) throws IOException, SQLException {
        f = PeopleFixture.create(temp);
        record = f.record(Restriction.NORMAL);
        role = f.rx.fx.db.name() + "_rt";
        dba("CREATE ROLE " + role + " LOGIN PASSWORD 'synthetic' NOSUPERUSER NOCREATEDB NOCREATEROLE");
        dba("GRANT USAGE ON SCHEMA gas TO " + role);
        dba("GRANT USAGE ON ALL SEQUENCES IN SCHEMA gas TO " + role);
        for (Map.Entry<String, String> e : AdoptedGrants.TABLES.entrySet()) {
            // The installation state belongs to the control schema, which this database does not have.
            if (f.sql.sql("SELECT to_regclass(:t) IS NOT NULL").param("t", "gas." + e.getKey()).query(Boolean.class).single()) {
                dba("GRANT " + e.getValue() + " ON gas." + e.getKey() + " TO " + role);
            }
        }
        DatabaseSettings own = f.rx.fx.db.settings();
        runtime = DataSources.create(new DatabaseSettings(f.rx.fx.db.url(), role, org.genealogyarchive.config.Secret.of("synthetic"), 6), "runtime");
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
        try (Connection c = f.rx.fx.db.connectAsDba(); Statement s = c.createStatement()) {
            s.execute(statement);
        }
    }

    /** The adopted allocation stays as it is, and with it alone People cannot be used. */
    @Test
    void theAdoptedAllocationGivesPeopleNothing() {
        assertThat(AdoptedGrants.TABLES).doesNotContainKeys("person", "person_name", "person_relationship", "person_identity_proposal");
        assertThat(denied()).isTrue();
    }

    /** With the proposal every People operation works; without any single privilege of it one of them is denied. */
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
        dba("REVOKE USAGE ON SEQUENCE gas.friendly_id_seq_person FROM " + role);
        assertThat(denied()).as("the sequence of the Person IDs, which ALL SEQUENCES covers if it is granted after V0026").isTrue();
        dba("GRANT USAGE ON SEQUENCE gas.friendly_id_seq_person TO " + role);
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

    /** Each operation on People, reading and writing, as the runtime role. */
    private void everything() {
        PeopleServices people = services.people();
        Actor editor = f.editor;
        String n = String.valueOf(run.incrementAndGet());
        DateInterpretation y1847 = DateInterpretation.of(DateForm.POINT, DatePoint.year(1847));
        ProvenanceInput found = new ProvenanceInput(record.friendlyId(), null, null);

        VocabularyTerm term = services.records().vocabularies().add(f.admin, Vocabulary.PERSON_NAME_TYPE, "T" + n, "Type " + n, null);
        services.records().vocabularies().correct(f.admin, Vocabulary.PERSON_NAME_TYPE, term.code(), term.version(), "Type", null, true);
        RelationshipType type = people.relationshipTypes().add(f.admin, "R" + n, "Role " + n, null, false, RelationshipType.Category.OTHER, null);
        people.relationshipTypes().correct(f.admin, type.code(), type.version(), "Role", null, null, true);

        Person a = people.persons().create(editor, null, null, new NameInput("Ann " + n, null, null, null, null, "BIRTH", "1847", null, found));
        Person b = people.persons().create(editor, null, null, null);
        PersonName name = people.persons().names(editor, a.personId()).get(0).name();
        name = people.persons().interpretNameDate(editor, a.personId(), name.personNameId(), name.version(), NameDate.VALID_FROM, y1847,
                InterpretationOrigin.RESEARCHER);
        name = people.persons().correctName(editor, a.personId(), name.personNameId(), name.version(), new NameInput("Anne " + n, null, null, null,
                null, "BIRTH", "1848", "1900", found), null);
        people.persons().addName(editor, a.personId(), NameInput.of("Nan " + n, "NICKNAME"));
        a = people.persons().correct(editor, a.personId(), a.version(), LivingStatus.DECEASED, null, null);
        a = people.persons().prefer(editor, a.personId(), a.version(), null, null);
        name = people.persons().deleteName(editor, a.personId(), name.personNameId(), name.version(), null);
        people.persons().restoreName(editor, a.personId(), name.personNameId(), name.version(), null);
        b = people.persons().delete(editor, b.personId(), b.version(), null);
        b = people.persons().restore(editor, b.personId(), b.version(), null);

        PersonRelationship r = people.relationships().create(editor, "PARENT_CHILD", a.personId(), b.personId(), new Details(null, "1847", null, found));
        r = people.relationships().interpretDate(editor, r.relationshipId(), r.version(), PeriodDate.START, y1847, InterpretationOrigin.RESEARCHER);
        r = people.relationships().correct(editor, r.relationshipId(), r.version(), new Details("STEP", "1849", null, found), null);
        people.relationships().withdraw(editor, r.relationshipId(), r.version(), null);

        IdentityProposal p = people.identity().propose(editor, a.personId(), b.personId(), null);
        p = people.identity().resolve(editor, p.proposalId(), p.version(), null);
        people.identity().reject(editor, p.proposalId(), p.version(), null);
        people.identity().decideSame(editor, a.personId(), b.personId(), "again");

        for (Actor reader : List.of(f.viewer, f.admin)) {
            assertThat(people.persons().list(reader, "Ann", true, 50)).isNotEmpty();
            people.persons().getByFriendlyId(reader, a.friendlyId());
            people.persons().history(reader, a.personId(), services.history());
            people.relationships().ofPerson(reader, a.personId());
            people.identity().ofPerson(reader, a.personId());
            assertThat(services.history().recent(reader, 50)).isNotEmpty();
        }
    }
}
