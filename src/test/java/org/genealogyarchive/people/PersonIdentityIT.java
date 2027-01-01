package org.genealogyarchive.people;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.people.PersonIdentityService.Contradiction;
import org.genealogyarchive.people.PersonIdentityService.IdentityView;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.testsupport.PeopleFixture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Person-identity decisions (D4-09 A, D4-29; clarifications s.3; P-010, A-006, A-010). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PersonIdentityIT {

    private static final String[] PEOPLE = {"person", "person_name", "person_relationship", "historical_date"};

    PeopleFixture f;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
    }

    @AfterAll
    void tearDown() {
        f.close();
    }

    private IdentityProposal propose(Person a, Person b) {
        return f.identity().propose(f.editor, a.personId(), b.personId(), null);
    }

    private IdentityView view(Person p) {
        return f.identity().ofPerson(f.viewer, p.personId());
    }

    @Test
    void p010_duplicatesCoexist_noAutoMerge_andTheirIdentityIsADecision() {
        Person a = f.person("Robert Example");
        Person b = f.person("Robt. Example");
        assertThat(view(a).decisions()).isEmpty();
        IdentityProposal p = propose(b, a);
        assertThat(p.state()).isEqualTo(IdentityState.PROPOSED);
        assertThat(p.personLowId().toString()).as("the pair has no order").isLessThan(p.personHighId().toString());
        IdentityProposal r = f.identity().resolve(f.rx.otherEditor(), p.proposalId(), p.version(), "same signature");
        assertThat(r.state()).isEqualTo(IdentityState.RESOLVED);
        assertThat(r.proposed()).as("who proposed it stays").isEqualTo(p.proposed());
        assertThat(r.resolved().byLabel()).isEqualTo("editor2");
        assertThat(r.resolved().rationale()).isEqualTo("same signature");
        for (Person x : List.of(a, b)) {
            assertThat(f.again(x)).as("both records stay as they were").isEqualTo(x);
            assertThat(view(x).decisions()).singleElement().satisfies(d -> assertThat(d.proposal()).isEqualTo(r));
        }
    }

    @Test
    void resolvedIdentityChangesNoData() {
        Person a = f.persons().create(f.editor, LivingStatus.DECEASED, null, NameInput.of("Ann Example", "BIRTH"));
        Person b = f.persons().create(f.editor, null, null, NameInput.of("Ann Sample", "MARRIED"));
        f.relate("SPOUSE", b, f.person("Husband Sample"));
        Map<String, List<String>> before = f.rows(PEOPLE);
        Map<String, Long> added = f.added(() -> f.same(a, b));
        assertThat(added).isEqualTo(Map.of("person_identity_proposal", 1L, "history person_identity_proposal RESOLVED", 1L));
        assertThat(f.rows(PEOPLE)).isEqualTo(before);
        assertThat(f.relationships().ofPerson(f.viewer, a.personId())).as("nothing moves from one to the other").isEmpty();
    }

    @Test
    void noTransitiveInference() {
        Person a = f.person("A One");
        Person b = f.person("B Two");
        Person c = f.person("C Three");
        f.same(a, b);
        assertThat(f.added(() -> f.same(b, c)).get("person_identity_proposal")).isEqualTo(1L);
        assertThat(view(a).decisions()).as("A and C: no decision").hasSize(1);
        assertThat(view(a).linkedThrough()).as("only a way to navigate").singleElement().satisfies(l -> {
            assertThat(l.person().personId()).isEqualTo(c.personId());
            assertThat(l.through()).extracting(Person::personId).containsExactly(b.personId());
        });
        assertThat(f.sql.sql("SELECT count(*) FROM gas.person_identity_proposal WHERE :a IN (person_low_id, person_high_id)"
                + " AND :c IN (person_low_id, person_high_id)").param("a", a.personId()).param("c", c.personId()).query(Long.class).single()).isZero();
        // A proposal is no link.
        Person d = f.person("D Four");
        propose(c, d);
        assertThat(view(a).linkedThrough()).hasSize(1);
    }

    @Test
    void contradictionsFlaggedNotBlocked() {
        Person a = f.person("A Contra");
        Person b = f.person("B Contra");
        Person c = f.person("C Contra");
        IdentityProposal ac = propose(a, c);
        ac = f.identity().reject(f.editor, ac.proposalId(), ac.version(), "different parents");
        f.same(a, b);
        assertThat(view(a).contradictions()).isEmpty();
        f.same(b, c);
        UUID rejected = ac.proposalId();
        for (Person x : List.of(a, b, c)) {
            assertThat(view(x).contradictions()).singleElement().extracting(Contradiction::rejected)
                    .extracting(IdentityProposal::proposalId).isEqualTo(rejected);
        }
        // Proposing the rejected pair again takes the place of the rejection.
        f.identity().propose(f.editor, a.personId(), c.personId(), "a second deed");
        assertThat(view(a).contradictions()).isEmpty();
    }

    /** Whatever two Persons have in common, no proposal arises without a researcher (A-006). */
    @Test
    void noAutomaticProposalFromMatchingNamesOrDates() {
        assertThat(f.added(() -> {
            for (int i = 0; i < 2; i++) {
                f.persons().create(f.editor, null, null, new NameInput("Twin Example", "Twin", "Example", null, null, "BIRTH", "12 Mar 1847",
                        "1901", ProvenanceInput.NONE));
            }
            f.persons().list(f.editor, "Twin Example", false, 10);
        })).isEqualTo(Map.of("person", 2L, "person_name", 2L, "historical_date", 4L, "history person CREATED", 4L));
    }

    /** A-006: of all operations on People only {@code resolve} leads from PROPOSED to RESOLVED. */
    @Test
    void transitionsOnlyAsSpecified() {
        TreeSet<String> changing = new TreeSet<>();
        for (Method m : PersonIdentityService.class.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers()) && m.getReturnType() == IdentityProposal.class && !m.getName().equals("get")) {
                changing.add(m.getName());
            }
        }
        assertThat(changing).as("every operation that changes a decision is exercised here").containsExactly("decideSame", "propose", "reject", "resolve");

        Person a = f.person("State One");
        Person b = f.person("State Two");
        IdentityProposal p = propose(a, b);
        assertThatThrownBy(() -> propose(b, a)).isInstanceOf(ConflictException.class).hasMessageContaining("already have an open");
        assertThatThrownBy(() -> f.same(a, b)).as("a decision does not bypass an open proposal").isInstanceOf(ConflictException.class);
        everyOtherOperation(a, b);
        assertThat(f.identity().get(f.viewer, p.proposalId())).as("still a question").isEqualTo(p);

        IdentityProposal r = f.identity().resolve(f.editor, p.proposalId(), p.version(), null);
        assertThatThrownBy(() -> f.identity().resolve(f.editor, p.proposalId(), r.version(), null)).isInstanceOf(RuleViolationException.class);
        IdentityProposal x = f.identity().reject(f.editor, p.proposalId(), r.version(), "mistaken");
        assertThat(x.resolved()).as("the earlier step stays on record").isEqualTo(r.resolved());
        assertThatThrownBy(() -> f.identity().resolve(f.editor, p.proposalId(), x.version(), "again")).as("REJECTED is final")
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> f.identity().reject(f.editor, p.proposalId(), x.version(), null)).isInstanceOf(RuleViolationException.class);

        // The database allows no other transition either.
        refusedByDatabase(p, "state = 'PROPOSED', closed_at = NULL, closed_by = NULL, closing_rationale = NULL, resolved_at = NULL,"
                + " resolved_by = NULL, resolution_rationale = NULL", "cannot change from REJECTED to PROPOSED");
        refusedByDatabase(p, "state = 'RESOLVED', closed_at = NULL, closed_by = NULL, closing_rationale = NULL", "cannot change from REJECTED to RESOLVED");
        IdentityProposal open = propose(f.person("State Three"), a);
        IdentityProposal done = f.identity().resolve(f.editor, open.proposalId(), open.version(), null);
        refusedByDatabase(done, "state = 'PROPOSED', resolved_at = NULL, resolved_by = NULL", "cannot change from RESOLVED to PROPOSED");
    }

    private void everyOtherOperation(Person a, Person b) {
        PersonName n = f.names(a).get(0);
        f.persons().correct(f.editor, a.personId(), a.version(), LivingStatus.DECEASED, "a note", null);
        f.persons().addName(f.editor, a.personId(), NameInput.of("State Two", null));
        f.persons().correctName(f.editor, a.personId(), n.personNameId(), n.version(), NameInput.of("State Two", null), null);
        PersonRelationship r = f.relate("SPOUSE", a, b);
        f.relationships().withdraw(f.editor, r.relationshipId(), r.version(), null);
        Person deleted = f.persons().delete(f.editor, b.personId(), b.version(), null);
        f.persons().restore(f.editor, b.personId(), deleted.version(), null);
        view(a);
    }

    private void refusedByDatabase(IdentityProposal p, String set, String message) {
        assertThatThrownBy(() -> f.sql.sql("UPDATE gas.person_identity_proposal SET " + set + " WHERE proposal_id = :p")
                .param("p", p.proposalId()).update()).as(set).hasMessageContaining(message);
    }

    @Test
    void attributionSetOnce() {
        IdentityProposal p = propose(f.person("Once A"), f.person("Once B"));
        refusedByDatabase(p, "proposed_at = now()", "Immutable");
        refusedByDatabase(p, "proposal_rationale = 'other'", "Immutable");
        IdentityProposal r = f.identity().resolve(f.editor, p.proposalId(), p.version(), "why");
        refusedByDatabase(r, "resolution_rationale = 'other'", "set once");
        refusedByDatabase(r, "resolved_by = NULL", "set once");
        IdentityProposal x = f.identity().reject(f.editor, r.proposalId(), r.version(), "why not");
        refusedByDatabase(x, "closing_rationale = NULL", "set once");
        refusedByDatabase(x, "resolved_at = now()", "set once");
    }

    /** D4-29. */
    @Test
    void aRejectedPairIsProposedAgainOnlyWithARationale_andTheRejectionStays() {
        Person a = f.person("Again A");
        Person b = f.person("Again B");
        IdentityProposal first = propose(a, b);
        IdentityProposal closed = f.identity().reject(f.editor, first.proposalId(), first.version(), "ages differ");
        for (Runnable without : List.<Runnable>of(() -> propose(b, a), () -> f.same(a, b))) {
            assertThatThrownBy(without::run).isInstanceOf(RuleViolationException.class)
                    .hasMessageContaining("ages differ").hasMessageContaining("editor1").hasMessageContaining("with a rationale");
        }
        assertThatThrownBy(() -> f.sql.sql("INSERT INTO gas.person_identity_proposal (proposal_id, person_low_id, person_high_id, state, proposed_at,"
                + " created_at) VALUES (gen_random_uuid(), :l, :h, 'PROPOSED', now(), now())").param("l", first.personLowId())
                .param("h", first.personHighId()).update()).hasMessageContaining("needs a rationale");
        IdentityProposal second = f.identity().propose(f.editor, a.personId(), b.personId(), "the age was misread");
        assertThat(second.proposalId()).isNotEqualTo(first.proposalId());
        assertThat(view(a).decisions()).extracting(d -> d.proposal()).containsExactly(closed, second);
    }

    @Test
    void sec008_aStaleDecisionConflicts() {
        Actor other = f.rx.otherEditor();
        IdentityProposal p = propose(f.person("Stale A"), f.person("Stale B"));
        f.identity().resolve(other, p.proposalId(), p.version(), null);
        assertThatThrownBy(() -> f.identity().reject(f.editor, p.proposalId(), p.version(), null)).isInstanceOf(ConflictException.class);
        assertThat(f.identity().get(f.viewer, p.proposalId()).state()).isEqualTo(IdentityState.RESOLVED);
    }

    @Test
    void invalidDecisionsAreRefused() {
        Person a = f.person("Self Example");
        Person b = f.person("Other Self");
        assertThat(f.added(() -> {
            assertThatThrownBy(() -> propose(a, a)).isInstanceOf(RuleViolationException.class).hasMessageContaining("two different");
            assertThatThrownBy(() -> f.identity().propose(f.editor, a.personId(), b.personId(), "x".repeat(4001))).isInstanceOf(RuleViolationException.class);
        })).isEmpty();
        UUID low = Arrays.stream(new UUID[] {a.personId(), b.personId()}).min(java.util.Comparator.comparing(UUID::toString)).orElseThrow();
        UUID high = low.equals(a.personId()) ? b.personId() : a.personId();
        assertThatThrownBy(() -> f.sql.sql("INSERT INTO gas.person_identity_proposal (proposal_id, person_low_id, person_high_id, state, proposed_at,"
                + " created_at) VALUES (gen_random_uuid(), :l, :h, 'PROPOSED', now(), now())").param("l", high).param("h", low).update())
                .hasMessageContaining("person_identity_pair_order");
    }
}
