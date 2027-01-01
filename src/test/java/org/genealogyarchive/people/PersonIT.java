package org.genealogyarchive.people;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.PersonService.PersonSummary;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Citation;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.records.VocabularyTerm;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Persons and Names through the product services (plan s.9.1: A-001 to A-003, A-010, P-001, SEC-007, SEC-008, S-002). The
 * tests share one archive; each uses its own Persons.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PersonIT {

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    @Test
    void a001_identitySurvivesNameAndDataChanges() {
        Person p = f.person("Ann Exampel");
        PersonName n = f.names(p).get(0);
        f.persons().correctName(f.editor, p.personId(), n.personNameId(), n.version(),
                new NameInput("Ann Example", "Ann", "Example", null, null, "BIRTH", null, null, ProvenanceInput.NONE), "misread");
        f.persons().correct(f.editor, p.personId(), p.version(), LivingStatus.DECEASED, "buried at Example", null);
        Person now = f.again(p);
        assertThat(now.personId()).isEqualTo(p.personId());
        assertThat(now.friendlyId()).isEqualTo(p.friendlyId()).matches("P\\d{5}");
        assertThat(now.displayName()).isEqualTo("Ann Example");
        assertThat(f.persons().getByFriendlyId(f.viewer, " " + p.friendlyId().toLowerCase() + " ").personId()).isEqualTo(p.personId());
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person SET friendly_number = 99999 WHERE person_id = :p")
                .param("p", p.personId()).update()).hasMessageContaining("Immutable");
    }

    /** There is no merge (D4-09), so a Person that stands for the same individual keeps its identifier like any other. */
    @Test
    void a002_deletedAndMergedIdsNeverReused() {
        Person deleted = f.person("Deleted Example");
        Person same = f.person("Deleted Example");
        f.same(deleted, same);
        f.persons().delete(f.editor, deleted.personId(), deleted.version(), null);
        Person next = f.person("Next Example");
        assertThat(number(next)).isGreaterThan(number(same)).isGreaterThan(number(deleted));
        assertThat(f.persons().getByFriendlyId(f.viewer, deleted.friendlyId()).deleted()).isTrue();
        assertThat(f.persons().getByFriendlyId(f.viewer, same.friendlyId()).personId()).isEqualTo(same.personId());
        assertThatThrownBy(() -> f.sql.sql("DELETE FROM gas.person WHERE person_id = :p").param("p", deleted.personId()).update())
                .hasMessageContaining("cannot be removed");
        assertThat(f.sql.sql("SELECT cycle FROM pg_sequences WHERE schemaname = 'gas' AND sequencename = 'friendly_id_seq_person'")
                .query(Boolean.class).single()).isFalse();
    }

    private static long number(Person p) {
        return Long.parseLong(p.friendlyId().substring(1));
    }

    @Test
    void a003_personWithNothingKnown() {
        Map<String, Long> added = f.added(() -> {
            Person p = f.person(null);
            assertThat(p.displayName()).isNull();
            assertThat(p.livingStatus()).isEqualTo(LivingStatus.UNKNOWN);
            assertThat(p.label()).endsWith("(name not known)");
        });
        assertThat(added).isEqualTo(Map.of("person", 1L, "history person CREATED", 1L));
    }

    @Test
    void p001_birthMarriedNicknameVariantCoexist_preferredChangeKeepsOthers() {
        Person p = f.persons().create(f.editor, null, null, NameInput.of("Mary Example", "BIRTH"));
        f.persons().addName(f.editor, p.personId(), NameInput.of("Mary Sample", "MARRIED"));
        f.persons().addName(f.editor, p.personId(), NameInput.of("Polly", "NICKNAME"));
        f.persons().addName(f.editor, p.personId(), NameInput.of("Marey Exampel", "VARIANT"));
        List<PersonName> before = f.names(p);
        assertThat(before).extracting(PersonName::nameType).containsExactly("BIRTH", "MARRIED", "NICKNAME", "VARIANT");
        assertThat(before).extracting(PersonName::sequenceNumber).containsExactly(1, 2, 3, 4);
        assertThat(f.again(p).displayName()).isEqualTo("Mary Example");

        Person preferred = f.persons().prefer(f.editor, p.personId(), p.version(), before.get(1).personNameId(), null);
        assertThat(preferred.displayName()).isEqualTo("Mary Sample");
        assertThat(f.names(p)).as("no Name changed").isEqualTo(before);
        assertThat(f.historyOf(p)).last().satisfies(c -> assertThat(c.fieldChanges()).containsExactly(
                new FieldChange("preferred_name", org.genealogyarchive.history.FieldClass.CORRECTABLE, "Mary Example", "Mary Sample")));
    }

    @Test
    void a010_twoBirthNamesCoexist() {
        Person p = f.persons().create(f.editor, null, null, NameInput.of("Jane Example", "BIRTH"));
        f.persons().addName(f.editor, p.personId(), NameInput.of("Jane Sample", "BIRTH"));
        assertThat(f.names(p)).extracting(PersonName::nameAsWritten).containsExactly("Jane Example", "Jane Sample");
        assertThat(f.names(p)).extracting(PersonName::nameType).containsOnly("BIRTH");
    }

    @Test
    void sec007_automaticAttribution() {
        Actor other = f.rx.otherEditor();
        Person p = f.person("Attributed Example");
        f.persons().correct(other, p.personId(), p.version(), LivingStatus.DECEASED, null, "seen in the register");
        List<ChangeRecord> h = f.historyOf(p);
        assertThat(h).extracting(ChangeRecord::actorUserId).containsExactlyInAnyOrder(f.editor.userId(), f.editor.userId(), other.userId());
        assertThat(h).last().satisfies(c -> {
            assertThat(c.reason()).isEqualTo("seen in the register");
            assertThat(c.fieldChanges()).singleElement().satisfies(x -> assertThat(x.before() + ">" + x.after()).isEqualTo("UNKNOWN>DECEASED"));
        });
        assertThat(f.column("person", "person_id", p.personId(), "created_by")).isEqualTo(f.editor.userId().toString());
    }

    @Test
    void sec008_staleSaveOfP00127Conflicts() {
        long current = f.sql.sql("SELECT last_value FROM gas.friendly_id_seq_person").query(Long.class).single();
        Person p = null;
        if (current < 126) {
            f.sql.sql("SELECT setval('gas.friendly_id_seq_person', 126)").query(Long.class).single();
            p = f.person("Robert Example");
            assertThat(p.friendlyId()).isEqualTo("P00127");
        }
        assertThat(p).as("P00127 was not taken before").isNotNull();
        UUID id = p.personId();
        long opened = p.version();
        f.persons().correct(f.rx.otherEditor(), id, opened, null, "first", null);
        assertThatThrownBy(() -> f.persons().correct(f.editor, id, opened, null, "second", null)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("Nothing was saved");
        assertThat(f.again(p).note()).isEqualTo("first");
        PersonName n = f.names(p).get(0);
        f.persons().correctName(f.editor, id, n.personNameId(), n.version(), NameInput.of("Robert Sample", null), null);
        assertThatThrownBy(() -> f.persons().correctName(f.editor, id, n.personNameId(), n.version(), NameInput.of("x", null), null))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> f.persons().prefer(f.editor, id, opened, null, null)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> f.persons().delete(f.editor, id, opened, null)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> f.persons().deleteName(f.editor, id, n.personNameId(), n.version(), null)).isInstanceOf(ConflictException.class);
    }

    @Test
    void invalidInputIsRefusedAndNothingIsStored() {
        Person p = f.person("Valid Example");
        PersonName n = f.names(p).get(0);
        Person other = f.person("Other Example");
        Map<String, Long> added = f.added(() -> {
            refused(NameInput.of("  ", null), "The Name as written is needed");
            refused(NameInput.of("x".repeat(501), null), "500");
            refused(NameInput.of("two\nlines", null), "The Name as written");
            refused(NameInput.of("A", "NO_SUCH"), "Unknown name type NO_SUCH");
            refused(new NameInput("A", null, null, null, null, null, "y".repeat(501), null, ProvenanceInput.NONE), "500");
            assertThatThrownBy(() -> f.persons().create(f.editor, null, "z".repeat(8001), null)).isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> f.persons().get(f.editor, UUID.randomUUID())).isInstanceOf(NotFoundException.class);
            for (String id : List.of("", "P", "PL0001", "R00001", "P99999999999999999999", "P0", "Q00001")) {
                assertThatThrownBy(() -> f.persons().getByFriendlyId(f.editor, id)).as(id).isInstanceOf(NotFoundException.class);
            }
            assertThatThrownBy(() -> f.persons().correctName(f.editor, other.personId(), n.personNameId(), n.version(),
                    NameInput.of("A", null), null)).as("another Person's Name").isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> f.persons().prefer(f.editor, other.personId(), other.version(), n.personNameId(), null))
                    .isInstanceOf(NotFoundException.class);
        });
        assertThat(added).isEmpty();
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person SET display_name_id = :n WHERE person_id = :p").param("n", n.personNameId())
                .param("p", other.personId()).update()).as("the database refuses it too").hasMessageContaining("person_display_name_is_own");
    }

    private void refused(NameInput input, String message) {
        assertThatThrownBy(() -> f.persons().create(f.editor, null, null, input)).isInstanceOf(RuleViolationException.class)
                .hasMessageContaining(message);
    }

    @Test
    void aDeletedPersonIsKeptAndCanOnlyBeRestored() {
        Person p = f.person("Mistaken Example");
        PersonName n = f.names(p).get(0);
        Person other = f.person("Neighbour Example");
        PersonRelationship r = f.relate("SIBLING", p, other);
        Person deleted = f.persons().delete(f.editor, p.personId(), p.version(), "entered twice");
        assertThat(deleted.deleted()).isTrue();
        assertThat(deleted.label()).endsWith("(deleted)");
        String refusal = p.friendlyId() + " is deleted";
        assertThatThrownBy(() -> f.persons().correct(f.editor, p.personId(), deleted.version(), null, "x", null)).hasMessageContaining(refusal);
        assertThatThrownBy(() -> f.persons().addName(f.editor, p.personId(), NameInput.of("x", null))).hasMessageContaining(refusal);
        assertThatThrownBy(() -> f.persons().correctName(f.editor, p.personId(), n.personNameId(), n.version(), NameInput.of("x", null), null))
                .hasMessageContaining(refusal);
        assertThatThrownBy(() -> f.relate("SPOUSE", other, p)).hasMessageContaining(refusal);
        assertThatThrownBy(() -> f.same(other, p)).hasMessageContaining(refusal);
        assertThatThrownBy(() -> f.persons().delete(f.editor, p.personId(), deleted.version(), null)).hasMessageContaining("is deleted");
        assertThat(f.names(p)).as("Names stay").containsExactly(n);
        assertThat(f.relationships().get(f.editor, r.relationshipId())).as("relationships stay").isEqualTo(r);
        Person restored = f.persons().restore(f.editor, p.personId(), deleted.version(), null);
        assertThat(restored.deleted()).isFalse();
        assertThat(restored.displayName()).isEqualTo("Mistaken Example");
    }

    @Test
    void aDeletedNameIsKept_isNoLongerPreferred_andNoOtherIsChosen() {
        Person p = f.person("First Example");
        f.persons().addName(f.editor, p.personId(), NameInput.of("Second Example", null));
        PersonName first = f.names(p).get(0);
        PersonName gone = f.persons().deleteName(f.editor, p.personId(), first.personNameId(), first.version(), "wrong Person");
        Person now = f.again(p);
        assertThat(now.displayNameId()).isNull();
        assertThat(now.displayName()).as("a reading aid, not a choice").isEqualTo("Second Example");
        assertThatThrownBy(() -> f.persons().prefer(f.editor, p.personId(), now.version(), first.personNameId(), null))
                .hasMessageContaining("deleted");
        assertThatThrownBy(() -> f.persons().correctName(f.editor, p.personId(), first.personNameId(), gone.version(), NameInput.of("x", null), null))
                .hasMessageContaining("Restore it first");
        assertThat(f.persons().names(f.viewer, p.personId())).hasSize(1);
        assertThat(f.persons().names(f.editor, p.personId())).hasSize(2);
        f.persons().restoreName(f.editor, p.personId(), first.personNameId(), gone.version(), null);
        assertThat(f.persons().names(f.viewer, p.personId())).hasSize(2);
        assertThat(f.again(p).displayNameId()).as("restoring does not choose either").isNull();
    }

    @Test
    void savingWithoutAChangeChangesNothing() {
        Person p = f.person("Same Example");
        PersonName n = f.names(p).get(0);
        assertThat(f.added(() -> {
            f.persons().correct(f.editor, p.personId(), p.version(), LivingStatus.UNKNOWN, " ", "no change");
            f.persons().correctName(f.editor, p.personId(), n.personNameId(), n.version(), NameInput.of(" Same Example ", null), "none");
            f.persons().prefer(f.editor, p.personId(), p.version(), n.personNameId(), null);
        })).isEmpty();
        assertThat(f.again(p)).isEqualTo(p);
    }

    /** S-002: any documented Name finds the Person, in any case; the result is alphabetical and carries no ranking. */
    @Test
    void s002_theListFindsByAnyDocumentedName() {
        Person z = f.person("Zebulon Quillfeather");
        Person a = f.person("Abel Other");
        f.persons().addName(f.editor, a.personId(), new NameInput("Abl Qfthr", "Abel", "Quillfeather", null, "junior", "VARIANT", null, null,
                ProvenanceInput.NONE));
        Person unnamed = f.person(null);
        assertThat(ids("quillFEATHER")).containsExactly(a.personId(), z.personId());
        assertThat(ids("Abel Quillfeather junior")).as("the parts in order").containsExactly(a.personId());
        assertThat(ids("%")).as("a wildcard is a character").isEmpty();
        assertThat(ids("_uill")).isEmpty();
        assertThat(f.persons().list(f.viewer, "qfthr", false, 500)).singleElement()
                .satisfies(s -> assertThat(s.otherNames()).containsExactly("Abl Qfthr"));
        assertThat(ids(null)).last().as("Persons without a Name come last").isEqualTo(unnamed.personId());
        f.persons().delete(f.editor, z.personId(), z.version(), null);
        assertThat(ids("quillfeather")).containsExactly(a.personId());
        assertThat(f.persons().list(f.editor, "quillfeather", true, 500)).hasSize(2);
        assertThat(f.persons().list(f.viewer, "quillfeather", true, 500)).as("a Viewer is not shown deleted ones").hasSize(1);
    }

    private List<UUID> ids(String name) {
        return f.persons().list(f.viewer, name, false, 500).stream().map(PersonSummary::person).map(Person::personId).toList();
    }

    @Test
    void aNameKeepsWhereItWasFound_andHidesARecordThatTheReaderMayNotSee() {
        ArchivalRecord open = f.record(Restriction.NORMAL);
        ArchivalRecord hidden = f.record(Restriction.RESTRICTED);
        Citation cited = f.rx.records().citations().create(f.admin, null, open.recordId(), "p. 1", null, null);
        Citation ofHidden = f.rx.records().citations().create(f.admin, null, hidden.recordId(), "p. 2", null, null);
        Person p = f.persons().create(f.editor, null, null, found("Found Example", open.friendlyId(), cited.friendlyId(), "in the margin"));
        assertThat(f.persons().names(f.viewer, p.personId())).singleElement().satisfies(v -> {
            assertThat(v.provenance().record().recordId()).isEqualTo(open.recordId());
            assertThat(v.provenance().citation().citationId()).isEqualTo(cited.citationId());
            assertThat(v.provenance().note()).isEqualTo("in the margin");
        });
        // For an Editor, a restricted Record and its Citation are as good as absent.
        String absent = message(() -> f.persons().create(f.editor, null, null, found("x", "R99999", null, null)));
        assertThat(message(() -> f.persons().create(f.editor, null, null, found("x", hidden.friendlyId(), null, null)))).isEqualTo(absent);
        String noCitation = message(() -> f.persons().create(f.editor, null, null, found("x", null, "CT99999", null)));
        assertThat(message(() -> f.persons().create(f.editor, null, null, found("x", null, ofHidden.friendlyId(), null)))).isEqualTo(noCitation);

        Person q = f.persons().create(f.admin, null, null, found("Hidden Example", hidden.friendlyId(), ofHidden.friendlyId(), null));
        assertThat(f.persons().names(f.editor, q.personId())).singleElement().satisfies(v -> assertThat(v.provenance().isEmpty()).isTrue());
        // An Editor who corrects the Name could not see the reference, so it is kept.
        PersonName n = f.names(q).get(0);
        f.persons().correctName(f.editor, q.personId(), n.personNameId(), n.version(), NameInput.of("Hidden Sample", null), null);
        assertThat(f.names(q).get(0).provenance().recordId()).isEqualTo(hidden.recordId());
        assertThat(f.names(q).get(0).provenance().citationId()).isEqualTo(ofHidden.citationId());
        assertThat(f.persons().history(f.editor, q.personId(), f.history()).toString()).doesNotContain(hidden.friendlyId(), ofHidden.friendlyId());
        assertThat(f.historyOf(q).toString()).contains(hidden.friendlyId(), ofHidden.friendlyId());
    }

    private static NameInput found(String name, String record, String citation, String note) {
        return new NameInput(name, null, null, null, null, null, null, null, new ProvenanceInput(record, citation, note));
    }

    private static String message(org.assertj.core.api.ThrowableAssert.ThrowingCallable c) {
        Throwable t = org.assertj.core.api.Assertions.catchThrowable(c);
        assertThat(t).isInstanceOf(NotFoundException.class);
        return t.getMessage();
    }

    @Test
    void aRetiredNameTypeStaysWhereItIsUsed_andIsNotUsedAnew() {
        var vocabularies = f.rx.records().vocabularies();
        VocabularyTerm t = vocabularies.add(f.admin, Vocabulary.PERSON_NAME_TYPE, "religious", "Religious name", null);
        Person p = f.persons().create(f.editor, null, null, NameInput.of("Sister Example", "RELIGIOUS"));
        vocabularies.correct(f.admin, Vocabulary.PERSON_NAME_TYPE, t.code(), t.version(), t.label(), null, true);
        PersonName n = f.names(p).get(0);
        f.persons().correctName(f.editor, p.personId(), n.personNameId(), n.version(), NameInput.of("Sister Sample", "RELIGIOUS"), null);
        refused(NameInput.of("x", "RELIGIOUS"), "retired");
        assertThatThrownBy(() -> vocabularies.add(f.editor, Vocabulary.PERSON_NAME_TYPE, "X", "X", null))
                .isInstanceOf(org.genealogyarchive.access.AccessDeniedException.class);
    }
}
