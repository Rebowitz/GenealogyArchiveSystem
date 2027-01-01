package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.history.ChangeRecord;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Who may do what with People (SEC-002, SEC-003), and that a restricted Person, already supported by the schema, is as good
 * as absent for everyone but Administrators on each read and write of WP2 (SEC-004, D4-15). Restricting Persons, its
 * previewed protocol and the full comparison of an archive with and without the restricted object belong to WP5.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PeopleAuthorizationIT {

    private static final DateInterpretation Y1847 = DateInterpretation.of(DateForm.POINT, DatePoint.year(1847));

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private interface Call {
        void as(Actor actor);
    }

    /** Every operation that writes, on a Person {@code p} with Name {@code n}, relationship {@code r} and proposal {@code i}. */
    private Map<String, Call> writes(Person p, PersonName n, PersonRelationship r, IdentityProposal i, Person other) {
        Map<String, Call> w = new LinkedHashMap<>();
        UUID id = p.personId();
        NameInput name = NameInput.of("Changed", null);
        w.put("correct", a -> f.persons().correct(a, id, p.version(), null, "x", null));
        w.put("prefer", a -> f.persons().prefer(a, id, p.version(), null, null));
        w.put("delete", a -> f.persons().delete(a, id, p.version(), null));
        w.put("restore", a -> f.persons().restore(a, id, p.version(), null));
        w.put("addName", a -> f.persons().addName(a, id, name));
        w.put("correctName", a -> f.persons().correctName(a, id, n.personNameId(), n.version(), name, null));
        w.put("interpretNameDate", a -> f.persons().interpretNameDate(a, id, n.personNameId(), n.version(), NameDate.VALID_FROM, Y1847,
                InterpretationOrigin.RESEARCHER));
        w.put("deleteName", a -> f.persons().deleteName(a, id, n.personNameId(), n.version(), null));
        w.put("restoreName", a -> f.persons().restoreName(a, id, n.personNameId(), n.version(), null));
        w.put("relate", a -> f.relationships().create(a, "SPOUSE", id, other.personId(), Details.NONE));
        w.put("relate, as the other", a -> f.relationships().create(a, "SPOUSE", other.personId(), id, Details.NONE));
        w.put("relate to itself", a -> f.relationships().create(a, "SPOUSE", id, id, Details.NONE));
        w.put("correct relationship", a -> f.relationships().correct(a, r.relationshipId(), r.version(), Details.NONE, null));
        w.put("interpret period", a -> f.relationships().interpretDate(a, r.relationshipId(), r.version(), PeriodDate.START, Y1847,
                InterpretationOrigin.RESEARCHER));
        w.put("withdraw", a -> f.relationships().withdraw(a, r.relationshipId(), r.version(), null));
        w.put("propose", a -> f.identity().propose(a, id, other.personId(), "x"));
        w.put("propose with itself", a -> f.identity().propose(a, id, id, "x"));
        w.put("decideSame", a -> f.identity().decideSame(a, other.personId(), id, "x"));
        w.put("resolve", a -> f.identity().resolve(a, i.proposalId(), i.version(), null));
        w.put("reject", a -> f.identity().reject(a, i.proposalId(), i.version(), null));
        return w;
    }

    private Map<String, Call> reads(Person p, PersonRelationship r, IdentityProposal i) {
        Map<String, Call> m = new LinkedHashMap<>();
        m.put("get", a -> f.persons().get(a, p.personId()));
        m.put("by P number", a -> f.persons().getByFriendlyId(a, p.friendlyId()));
        m.put("names", a -> f.persons().names(a, p.personId()));
        m.put("history", a -> f.persons().history(a, p.personId(), f.history()));
        m.put("relationships", a -> f.relationships().ofPerson(a, p.personId()));
        m.put("identity", a -> f.identity().ofPerson(a, p.personId()));
        m.put("relationship", a -> f.relationships().get(a, r.relationshipId()));
        m.put("relationship history", a -> f.relationships().history(a, r.relationshipId(), f.history()));
        m.put("decision", a -> f.identity().get(a, i.proposalId()));
        m.put("decision history", a -> f.identity().history(a, i.proposalId(), f.history()));
        return m;
    }

    @Test
    void sec003_aViewerReadsAndChangesNothing() {
        Person p = f.persons().create(f.editor, null, null, new NameInput("Seen Example", null, null, null, null, null, "1847", null, ProvenanceInput.NONE));
        Person other = f.person("Other Example");
        PersonRelationship r = f.relate("SPOUSE", p, other);
        IdentityProposal i = f.identity().propose(f.editor, p.personId(), f.person("Third Example").personId(), null);
        reads(p, r, i).forEach((what, call) -> assertThat(catchThrowable(() -> call.as(f.viewer))).as(what).isNull());
        assertThat(f.added(() -> {
            writes(p, f.names(p).get(0), r, i, other).forEach((what, call) -> assertThatThrownBy(() -> call.as(f.viewer)).as(what)
                    .isInstanceOf(AccessDeniedException.class));
            assertThatThrownBy(() -> f.persons().create(f.viewer, null, null, null)).isInstanceOf(AccessDeniedException.class);
        })).isEmpty();
        assertThat(f.again(p)).isEqualTo(p);
    }

    @Test
    void sec002_anEditorEntersAndCorrectsPeople() {
        Person p = f.person("Edited Example");
        assertThat(f.persons().correct(f.editor, p.personId(), p.version(), LivingStatus.LIVING, null, null).livingStatus()).isEqualTo(LivingStatus.LIVING);
        assertThatThrownBy(() -> f.people().relationshipTypes().add(f.editor, "X", "X", null, false, RelationshipType.Category.OTHER, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> f.persons().get(null, p.personId())).as("nobody is signed in").isInstanceOf(AccessDeniedException.class);
    }

    /** The same answer as for a Person that never existed, on every path. */
    @Test
    void sec004_aRestrictedPersonIsAsGoodAsAbsent() {
        Person p = f.persons().create(f.editor, null, null, new NameInput("Secret Zzyzx", null, null, null, null, null, "1847", null, ProvenanceInput.NONE));
        PersonName n = f.names(p).get(0);
        Person other = f.person("Open Neighbour");
        PersonRelationship r = f.relationships().create(f.editor, "SPOUSE", p.personId(), other.personId(), new Details(null, "1870", null, ProvenanceInput.NONE));
        IdentityProposal i = f.identity().propose(f.editor, p.personId(), other.personId(), null);
        f.restrict(p);

        Person absent = new Person(UUID.randomUUID(), "P99998", null, null, LivingStatus.UNKNOWN, null, p.restriction(), PersonLifecycle.ACTIVE,
                p.createdAt(), "x", p.version());
        PersonName noName = new PersonName(UUID.randomUUID(), absent.personId(), "x", null, null, null, null, null, null, null, Provenance.NONE, 1,
                PersonLifecycle.ACTIVE, 1);
        PersonRelationship noRelationship = new PersonRelationship(UUID.randomUUID(), "SPOUSE", absent.personId(), other.personId(), null, null, null,
                Provenance.NONE, RelationshipLifecycle.ACTIVE, p.createdAt(), 1);
        IdentityProposal noDecision = new IdentityProposal(UUID.randomUUID(), absent.personId(), other.personId(), IdentityState.PROPOSED, null, null,
                null, p.restriction(), p.createdAt(), 1);

        for (Actor reader : List.of(f.viewer, f.editor)) {
            Map<String, Call> expected = reads(absent, noRelationship, noDecision);
            reads(p, r, i).forEach((what, call) -> sameRefusal(what, () -> call.as(reader), () -> expected.get(what).as(reader)));
            assertThat(f.persons().list(reader, "zzyzx", true, 500)).isEmpty();
            assertThat(f.persons().list(reader, null, true, 500)).noneMatch(s -> s.person().personId().equals(p.personId()));
            assertThat(f.relationships().ofPerson(reader, other.personId())).as("the other Person's page does not mention it").isEmpty();
            assertThat(f.identity().ofPerson(reader, other.personId())).isEqualTo(new PersonIdentityService.IdentityView(List.of(), List.of(), List.of()));
            List<ChangeRecord> recent = f.history().recent(reader, 200);
            assertThat(recent).isNotEmpty().noneMatch(c -> List.of(p.personId(), r.relationshipId(), i.proposalId()).contains(c.objectId()));
            assertThat(recent.toString()).doesNotContain("Zzyzx");
        }
        Map<String, Call> expected = writes(absent, noName, noRelationship, noDecision, other);
        assertThat(f.added(() -> writes(p, n, r, i, other).forEach((what, call) ->
                sameRefusal(what, () -> call.as(f.editor), () -> expected.get(what).as(f.editor))))).isEmpty();

        // An Administrator sees and corrects all of it.
        reads(p, r, i).forEach((what, call) -> assertThat(catchThrowable(() -> call.as(f.admin))).as(what).isNull());
        assertThat(f.persons().list(f.admin, "zzyzx", false, 500)).hasSize(1);
        assertThat(f.history().recent(f.admin, 200)).anyMatch(c -> c.objectId().equals(p.personId()));
        assertThat(f.persons().correctName(f.admin, p.personId(), n.personNameId(), n.version(), NameInput.of("Secret Zzyzx II", null), null)
                .nameAsWritten()).isEqualTo("Secret Zzyzx II");
    }

    /** A page of recent history is filled from what the reader may see, so it has no telling gaps. */
    @Test
    void sec004_recentHistoryIsFullDespiteRestrictedPersons() {
        for (int k = 0; k < 6; k++) {
            f.person("Filler " + k);
        }
        Person hidden = f.person("Last Hidden");
        f.restrict(hidden);
        assertThat(f.history().recent(f.viewer, 5)).hasSize(5).noneMatch(c -> c.objectId().equals(hidden.personId()));
    }

    /** A restricted decision between two visible Persons is hidden too, and links nobody. */
    @Test
    void sec004_aRestrictedIdentityDecisionIsHidden() {
        Person a = f.person("Decided A");
        Person b = f.person("Decided B");
        IdentityProposal i = f.same(a, b);
        f.sql.sql("UPDATE gas.person_identity_proposal SET restriction = 'RESTRICTED', row_version = row_version + 1 WHERE proposal_id = :p")
                .param("p", i.proposalId()).update();
        assertThat(f.identity().ofPerson(f.editor, a.personId()).decisions()).isEmpty();
        sameRefusal("get", () -> f.identity().get(f.editor, i.proposalId()), () -> f.identity().get(f.editor, UUID.randomUUID()));
        sameRefusal("reject", () -> f.identity().reject(f.editor, i.proposalId(), 2, null), () -> f.identity().reject(f.editor, UUID.randomUUID(), 2, null));
        assertThat(f.history().recent(f.editor, 200)).noneMatch(c -> c.objectId().equals(i.proposalId()));
        assertThat(f.identity().ofPerson(f.admin, a.personId()).decisions()).hasSize(1);
    }

    private static final String SECRET = "Zyzzogeton";

    /** A decision by the Administrator, with a rationale at each step, that only Administrators may see. */
    private IdentityProposal hiddenDecision(Person a, Person b, IdentityState state) {
        IdentityProposal i = f.identity().propose(f.admin, a.personId(), b.personId(), SECRET + " proposed");
        if (state != IdentityState.PROPOSED) {
            i = f.identity().resolve(f.admin, i.proposalId(), i.version(), SECRET + " resolved");
        }
        if (state == IdentityState.REJECTED) {
            i = f.identity().reject(f.admin, i.proposalId(), i.version(), SECRET + " rejected");
        }
        f.sql.sql("UPDATE gas.person_identity_proposal SET restriction = 'RESTRICTED', row_version = row_version + 1 WHERE proposal_id = :p")
                .param("p", i.proposalId()).update();
        return f.identity().get(f.admin, i.proposalId());
    }

    private void decide(Actor actor, Person a, Person b, boolean propose, String rationale) {
        if (propose) {
            f.identity().propose(actor, a.personId(), b.personId(), rationale);
        } else {
            f.identity().decideSame(actor, a.personId(), b.personId(), rationale);
        }
    }

    /** 111-02: whoever decides about the pair again learns nothing of the hidden decision, changes nothing and adds nothing beside it. */
    @Test
    void sec004_decidingAboutAPairDoesNotDiscloseItsRestrictedDecision() {
        for (IdentityState state : IdentityState.values()) {
            Person a = f.person("Unaware A");
            Person b = f.person("Unaware B");
            IdentityProposal hidden = hiddenDecision(a, b, state);
            Map<String, List<String>> rows = f.rows("person_identity_proposal", "person", "change_history");
            for (boolean propose : new boolean[] {true, false}) {
                for (boolean swapped : new boolean[] {false, true}) {
                    for (String rationale : new String[] {null, "  ", "a second deed"}) {
                        String what = state + (propose ? " propose " : " same ") + swapped + " " + rationale;
                        Throwable t = catchThrowable(() -> decide(f.editor, swapped ? b : a, swapped ? a : b, propose, rationale));
                        // The same words in every case, so that they do not tell one state from another either.
                        assertThat(t).as(what).isInstanceOf(AccessDeniedException.class).hasMessage("You do not have permission for this operation.")
                                .hasNoCause();
                        assertThat(t.getSuppressed()).as(what).isEmpty();
                    }
                }
            }
            assertThat(f.rows("person_identity_proposal", "person", "change_history")).as(state + ": nothing changed, nothing added").isEqualTo(rows);
            assertThat(f.identity().ofPerson(f.editor, a.personId()).decisions()).isEmpty();

            // The Administrator sees it, and the rules for the pair are the ordinary ones.
            if (hidden.open()) {
                for (String rationale : new String[] {null, "a second deed"}) {
                    assertThatThrownBy(() -> decide(f.admin, b, a, true, rationale)).isInstanceOf(ConflictException.class).hasMessageContaining("already have an open");
                }
            } else {
                assertThatThrownBy(() -> decide(f.admin, b, a, false, null)).isInstanceOf(RuleViolationException.class)
                        .hasMessageContaining("admin1").hasMessageContaining(SECRET + " rejected");
                decide(f.admin, b, a, true, "a second deed");
                assertThat(f.identity().ofPerson(f.admin, a.personId()).decisions()).hasSize(2).first()
                        .satisfies(d -> assertThat(d.proposal()).isEqualTo(hidden));
            }
        }
    }

    /** Beside a hidden rejection, a visible rejection is not explained with advice that would not help, and a visible open decision is. */
    @Test
    void sec004_visibleDecisionsOfAPairThatHasAHiddenOne() {
        Person a = f.person("Both Kinds A");
        Person b = f.person("Both Kinds B");
        hiddenDecision(a, b, IdentityState.REJECTED);
        IdentityProposal open = f.identity().propose(f.admin, a.personId(), b.personId(), "open to all");
        assertThat(f.added(() -> assertThatThrownBy(() -> decide(f.editor, a, b, false, "x")).isInstanceOf(ConflictException.class)
                .hasMessageContaining("already have an open").hasMessageNotContaining(SECRET))).isEmpty();
        f.identity().reject(f.editor, open.proposalId(), open.version(), "closed for all to see");
        for (String rationale : new String[] {null, "x"}) {
            assertThat(f.added(() -> assertThatThrownBy(() -> decide(f.editor, a, b, true, rationale)).isInstanceOf(AccessDeniedException.class)
                    .hasMessage("You do not have permission for this operation."))).isEmpty();
        }
    }

    private static void sameRefusal(String what, Runnable hidden, Runnable absent) {
        Throwable h = catchThrowable(hidden::run);
        Throwable a = catchThrowable(absent::run);
        assertThat(a).as(what + " of nothing").isInstanceOf(NotFoundException.class);
        assertThat(h).as(what).isInstanceOf(NotFoundException.class).hasMessage(a.getMessage());
    }
}
