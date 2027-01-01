package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.people.RelationshipService.RelationshipView;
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

/** Person Relationships through the product services (plan s.9.1: P-002 to P-005, P-009). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RelationshipIT {

    private static final Map<String, Long> ONE = Map.of("person_relationship", 1L, "history person_relationship CREATED", 1L);

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private static Details period(String from, String to) {
        return new Details(null, from, to, ProvenanceInput.NONE);
    }

    private static Details qualified(String qualifier) {
        return new Details(qualifier, null, null, ProvenanceInput.NONE);
    }

    private List<String> seenFrom(Person p) {
        return f.relationships().ofPerson(f.viewer, p.personId()).stream().map(v -> v.role() + " " + v.other().friendlyId()).toList();
    }

    @Test
    void p002_twoParentsNoSpouseNoMarriage() {
        Person child = f.person("Child Example");
        Person mother = f.person("Mother Example");
        Person father = f.person("Father Sample");
        assertThat(f.added(() -> f.relate("PARENT_CHILD", mother, child))).isEqualTo(ONE);
        assertThat(f.added(() -> f.relate("PARENT_CHILD", father, child))).isEqualTo(ONE);
        assertThat(seenFrom(child)).containsExactly("Parent " + mother.friendlyId(), "Parent " + father.friendlyId());
        assertThat(seenFrom(mother)).as("nothing between the parents").containsExactly("Child " + child.friendlyId());
        assertThat(seenFrom(father)).containsExactly("Child " + child.friendlyId());
    }

    /** P-003, the part of Phase 4: no order of dates is checked, and no warning is given. */
    @Test
    void p003_noChronologyWarning() {
        Person child = f.person("Early Example");
        Person mother = f.person("Mother Late");
        Person father = f.person("Father Late");
        f.relationships().create(f.editor, "PARENT_CHILD", mother.personId(), child.personId(), period("1849", null));
        PersonRelationship s = f.relationships().create(f.editor, "SPOUSE", mother.personId(), father.personId(), period("1852", "1840"));
        assertThat(s.periodStart().expression()).isEqualTo("1852");
        assertThat(s.periodEnd().expression()).isEqualTo("1840");
    }

    @Test
    void p004_parentageStaysWithPersons() {
        Person child = f.person("Child of the first marriage");
        Person mother = f.person("Mother First");
        Person father = f.person("Father Remarried");
        Person second = f.person("Second Wife");
        f.relate("PARENT_CHILD", mother, child);
        f.relate("PARENT_CHILD", father, child);
        f.relate("SPOUSE", father, mother);
        List<String> before = seenFrom(child);
        assertThat(f.added(() -> f.relate("SPOUSE", father, second))).isEqualTo(ONE);
        assertThat(seenFrom(child)).isEqualTo(before);
        assertThat(seenFrom(second)).containsExactly("Spouse " + father.friendlyId());
        assertThat(f.sql.sql("SELECT count(*) FROM information_schema.columns WHERE table_schema = 'gas' AND table_name = 'person_relationship'"
                + " AND (column_name LIKE '%marriage%' OR column_name LIKE '%event%')").query(Long.class).single()).isZero();
    }

    @Test
    void p005_twoCandidateFathersCoexist() {
        Person child = f.person("Disputed Child");
        Person one = f.person("First Candidate");
        Person two = f.person("Second Candidate");
        for (Person father : List.of(one, two)) {
            f.relationships().create(f.editor, "PARENT_CHILD", father.personId(), child.personId(), qualified("biological"));
        }
        assertThat(f.relationships().ofPerson(f.viewer, child.personId())).extracting(RelationshipView::qualifierLabel)
                .containsExactly("Biological", "Biological");
        assertThat(seenFrom(child)).containsExactly("Parent " + one.friendlyId(), "Parent " + two.friendlyId());
    }

    @Test
    void p009_grandparentWithoutIntermediate() {
        Person old = f.person("Grandmother Example");
        Person young = f.person("Grandchild Example");
        assertThat(f.added(() -> f.relate("GRANDPARENT_GRANDCHILD", old, young))).isEqualTo(ONE);
        assertThat(seenFrom(young)).containsExactly("Grandparent " + old.friendlyId());
        assertThat(seenFrom(old)).containsExactly("Grandchild " + young.friendlyId());
    }

    @Test
    void theQualifierBelongsToParentageOnly() {
        Person a = f.person("A Example");
        Person b = f.person("B Example");
        PersonRelationship r = f.relate("PARENT_CHILD", a, b);
        assertThat(r.parentageQualifier()).as("nothing is assumed").isEqualTo("UNSPECIFIED");
        r = f.relationships().correct(f.editor, r.relationshipId(), r.version(), qualified("ADOPTIVE"), "the adoption deed");
        assertThat(r.parentageQualifier()).isEqualTo("ADOPTIVE");
        assertThatThrownBy(() -> f.relationships().create(f.editor, "SIBLING", a.personId(), b.personId(), qualified("STEP")))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("apply to parents only");
        assertThatThrownBy(() -> f.relationships().create(f.editor, "PARENT_CHILD", a.personId(), b.personId(), qualified("GODPARENT")))
                .isInstanceOf(RuleViolationException.class);
        assertThat(f.sql.sql("SELECT string_agg(code, ' ' ORDER BY code) FROM gas.parentage_qualifier").query(String.class).single())
                .isEqualTo("ADOPTIVE BIOLOGICAL FOSTER STEP UNSPECIFIED");
        UUID id = r.relationshipId();
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person_relationship SET parentage_qualifier = NULL WHERE relationship_id = :r")
                .param("r", id).update()).as("the database refuses it too").hasMessageContaining("parentage");
    }

    @Test
    void invalidRelationshipsAreRefusedAndNothingIsStored() {
        Person a = f.person("Alone Example");
        Person b = f.person("Beside Example");
        assertThat(f.added(() -> {
            assertThatThrownBy(() -> f.relate("SPOUSE", a, a)).isInstanceOf(RuleViolationException.class).hasMessageContaining("two different");
            assertThatThrownBy(() -> f.relate("NO_SUCH", a, b)).isInstanceOf(RuleViolationException.class).hasMessageContaining("Unknown");
            assertThatThrownBy(() -> f.relate(" ", a, b)).isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> f.relationships().create(f.editor, "SPOUSE", a.personId(), UUID.randomUUID(), Details.NONE))
                    .isInstanceOf(NotFoundException.class);
        })).isEmpty();
        assertThatThrownBy(() -> f.sql.sql("INSERT INTO gas.person_relationship (relationship_id, relationship_type, person_a_id, person_b_id, created_at)"
                + " VALUES (gen_random_uuid(), 'SPOUSE', :a, :a, now())").param("a", a.personId()).update())
                .hasMessageContaining("person_relationship_not_to_self");
    }

    @Test
    void aWithdrawnRelationshipStaysAsItWasAndNeverChangesAgain() {
        Person a = f.person("Mistaken Parent");
        Person b = f.person("Mistaken Child");
        PersonRelationship r = f.relate("PARENT_CHILD", a, b);
        PersonRelationship w = f.relationships().withdraw(f.editor, r.relationshipId(), r.version(), "another John");
        assertThat(w.withdrawn()).isTrue();
        assertThat(seenFrom(a)).as("still shown, as withdrawn").hasSize(1);
        assertThatThrownBy(() -> f.relationships().correct(f.editor, r.relationshipId(), w.version(), Details.NONE, null))
                .isInstanceOf(RuleViolationException.class).hasMessageContaining("withdrawn");
        assertThatThrownBy(() -> f.relationships().withdraw(f.editor, r.relationshipId(), w.version(), null))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person_relationship SET lifecycle = 'ACTIVE', withdrawn_at = NULL, withdrawn_by = NULL"
                + " WHERE relationship_id = :r").param("r", r.relationshipId()).update()).hasMessageContaining("withdrawn");
        assertThat(f.relate("PARENT_CHILD", a, b).withdrawn()).as("the same can be entered again").isFalse();
        assertThat(f.relationships().history(f.viewer, r.relationshipId(), f.history())).last()
                .satisfies(c -> assertThat(c.changeKind() + " " + c.reason()).isEqualTo("WITHDRAWN another John"));
    }

    @Test
    void sec008_aStaleCorrectionConflicts() {
        PersonRelationship r = f.relate("SPOUSE", f.person("X Example"), f.person("Y Example"));
        f.relationships().correct(f.rx.otherEditor(), r.relationshipId(), r.version(), period("1850", null), null);
        assertThatThrownBy(() -> f.relationships().correct(f.editor, r.relationshipId(), r.version(), period("1851", null), null))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> f.relationships().withdraw(f.editor, r.relationshipId(), r.version(), null)).isInstanceOf(ConflictException.class);
        assertThat(f.relationships().get(f.editor, r.relationshipId()).periodStart().expression()).isEqualTo("1850");
    }

    /** D4-11 and D3-08: Administrators add, relabel and retire types; code, direction and category are permanent. */
    @Test
    void relationshipTypesAreAnAdministratorsVocabulary() {
        RelationshipTypeService types = f.people().relationshipTypes();
        RelationshipType t = types.add(f.admin, "godparent", "Godparent", "Godchild", true, RelationshipType.Category.SOCIAL, null);
        assertThat(t.code()).isEqualTo("GODPARENT");
        Person a = f.person("Godmother Example");
        Person b = f.person("Godchild Example");
        f.relate("GODPARENT", a, b);
        assertThat(seenFrom(b)).containsExactly("Godparent " + a.friendlyId());
        RelationshipType retired = types.correct(f.admin, t.code(), t.version(), "Godparent", "Godchild", "at baptism", true);
        assertThat(retired.retired()).isTrue();
        assertThat(seenFrom(b)).as("stays where it is used").containsExactly("Godparent " + a.friendlyId());
        assertThatThrownBy(() -> f.relate("GODPARENT", b, a)).hasMessageContaining("retired");
        assertThatThrownBy(() -> types.correct(f.admin, t.code(), t.version(), "x", "y", null, false)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> types.add(f.admin, "GODPARENT", "x", "y", true, RelationshipType.Category.OTHER, null))
                .hasMessageContaining("already exists");
        assertThatThrownBy(() -> types.add(f.admin, "COUSIN", "Cousin", "Other", false, RelationshipType.Category.OTHER, null))
                .hasMessageContaining("same role");
        assertThatThrownBy(() -> types.add(f.editor, "FRIEND", "Friend", null, false, RelationshipType.Category.SOCIAL, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.relationship_type SET category = 'PARENTAGE' WHERE code = 'GODPARENT'").update())
                .hasMessageContaining("Immutable");
    }
}
