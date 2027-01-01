package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.IdentityProposalRepository;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Decisions whether two Person records are the same individual (D4-09 A, D4-29; clarifications s.3; P-010, A-006). Each is
 * made by a researcher, about one pair, and changes nothing but itself: no Person, Name or relationship is merged, moved or
 * hidden, and nothing follows for a third Person. Nothing in the system proposes or resolves an identity by itself, and a
 * PROPOSED identity becomes RESOLVED only through {@link #resolve}.
 *
 * <p>Locks (W6): both Persons FOR SHARE in UUID order, then the proposal. Two proposals for one pair meet at the unique
 * index; the later one is a conflict.
 *
 * <p>A decision that the actor may not see stands in the way of a new one about the same pair, whatever its state and
 * whatever rationale is given. The refusal is always the same and says nothing about it (SEC-004, D4-15).
 */
public final class PersonIdentityService {

    private static final String DECISION = "The identity decision";
    private static final int MAX_RATIONALE = 4000;

    public record DecisionView(IdentityProposal proposal, Person other) {
    }

    /** A Person reached through more than one resolved decision: navigation, never a decision (C-10). */
    public record LinkedPerson(Person person, List<Person> through) {
    }

    /** Two Persons decided not to be the same, who are nevertheless linked through resolved decisions. Not an error (A-010). */
    public record Contradiction(Person one, Person other, IdentityProposal rejected) {
    }

    public record IdentityView(List<DecisionView> decisions, List<LinkedPerson> linkedThrough, List<Contradiction> contradictions) {
    }

    private final PeopleContext ctx;

    PersonIdentityService(PeopleContext ctx) {
        this.ctx = ctx;
    }

    // ---- reading ---------------------------------------------------------------------------------

    /** The decisions about a Person and what they lead to, as far as the reader may see the Persons and the decisions. */
    public IdentityView ofPerson(Actor actor, UUID personId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        Map<UUID, Person> persons = new HashMap<>(ctx.persons().findAll(List.of(personId)));
        if (persons.values().stream().noneMatch(p -> PeopleAccess.canSee(actor, p))) {
            throw new NotFoundException(PeopleAccess.PERSON);
        }
        Map<UUID, IdentityProposal> seen = new LinkedHashMap<>();
        Map<UUID, List<Person>> through = new LinkedHashMap<>();
        through.put(personId, List.of());
        Set<UUID> frontier = Set.of(personId);
        while (!frontier.isEmpty()) {
            Set<UUID> next = new LinkedHashSet<>();
            for (IdentityProposal p : visible(actor, ctx.proposals().naming(frontier), persons)) {
                seen.put(p.proposalId(), p);
                if (p.state() == IdentityState.RESOLVED) {
                    UUID from = frontier.contains(p.personLowId()) ? p.personLowId() : p.personHighId();
                    if (through.containsKey(p.other(from))) {
                        continue;
                    }
                    List<Person> path = new ArrayList<>(through.get(from));
                    if (!from.equals(personId)) {
                        path.add(persons.get(from));
                    }
                    through.put(p.other(from), path);
                    next.add(p.other(from));
                }
            }
            frontier = next;
        }
        List<DecisionView> decisions = seen.values().stream()
                .filter(p -> p.personLowId().equals(personId) || p.personHighId().equals(personId))
                .map(p -> new DecisionView(p, persons.get(p.other(personId)))).toList();
        List<LinkedPerson> linked = through.entrySet().stream().filter(e -> !e.getValue().isEmpty())
                .map(e -> new LinkedPerson(persons.get(e.getKey()), e.getValue())).toList();
        return new IdentityView(decisions, linked, contradictions(seen.values(), through.keySet(), persons));
    }

    private static List<Contradiction> contradictions(java.util.Collection<IdentityProposal> proposals, Set<UUID> group,
                                                      Map<UUID, Person> persons) {
        Map<List<UUID>, IdentityProposal> latest = new LinkedHashMap<>();
        for (IdentityProposal p : proposals) {
            latest.merge(List.of(p.personLowId(), p.personHighId()), p, (a, b) -> !a.open()
                    && (b.open() || b.closed().at().isAfter(a.closed().at())) ? b : a);
        }
        return latest.values().stream().filter(p -> !p.open() && group.contains(p.personLowId()) && group.contains(p.personHighId()))
                .map(p -> new Contradiction(persons.get(p.personLowId()), persons.get(p.personHighId()), p)).toList();
    }

    /** The proposals the reader may see; {@code persons} gains the Persons they name. */
    private List<IdentityProposal> visible(Actor actor, List<IdentityProposal> proposals, Map<UUID, Person> persons) {
        Set<UUID> missing = new LinkedHashSet<>();
        for (IdentityProposal p : proposals) {
            missing.add(p.personLowId());
            missing.add(p.personHighId());
        }
        missing.removeAll(persons.keySet());
        persons.putAll(ctx.persons().findAll(missing));
        return proposals.stream().filter(p -> PeopleAccess.canSee(actor, p, persons)).toList();
    }

    public IdentityProposal get(Actor actor, UUID proposalId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.proposals().find(proposalId).filter(p -> !visible(actor, List.of(p), new HashMap<>()).isEmpty())
                .orElseThrow(() -> new NotFoundException(DECISION));
    }

    public List<ChangeRecord> history(Actor actor, UUID proposalId, HistoryService history) {
        get(actor, proposalId);
        return history.forObject(actor, IdentityProposalRepository.OBJECT_TYPE, proposalId);
    }

    // ---- deciding --------------------------------------------------------------------------------

    /** Records that two Persons may be the same individual. It stays a question until someone resolves or rejects it. */
    public IdentityProposal propose(Actor actor, UUID personA, UUID personB, String rationale) {
        return open(actor, personA, personB, rationale, IdentityState.PROPOSED);
    }

    /** Records at once, without a proposal before it, that two Persons are the same individual. */
    public IdentityProposal decideSame(Actor actor, UUID personA, UUID personB, String rationale) {
        return open(actor, personA, personB, rationale, IdentityState.RESOLVED);
    }

    private IdentityProposal open(Actor actor, UUID personA, UUID personB, String rationale, IdentityState state) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        String why = Texts.optional(rationale, "The rationale", MAX_RATIONALE, true);
        try {
            return insert(actor, personA, personB, why, state);
        } catch (IdentityProposalRepository.RationaleNeededException e) {
            // Without a rationale, and the pair was rejected after it was read. That rejection is final and is now read:
            // the actor gets the refusal that fits what they may see, and again nothing is stored.
            return insert(actor, personA, personB, why, state);
        }
    }

    private IdentityProposal insert(Actor actor, UUID personA, UUID personB, String why, IdentityState state) {
        return ctx.tx().execute(s -> {
            if (personA.equals(personB)) {
                PeopleAccess.lockShared(ctx, actor, personA);
                throw new RuleViolationException("An identity decision needs two different Person records.");
            }
            Map<UUID, Person> persons = PeopleAccess.lockBoth(ctx, actor, personA, personB);
            persons.values().forEach(PeopleAccess::requireActive);
            boolean ordered = LockSequence.compareUnsigned(personA, personB) < 0;
            UUID low = ordered ? personA : personB;
            UUID high = ordered ? personB : personA;
            requirePossible(actor, persons, ctx.proposals().ofPair(low, high), why);
            UUID id = GlobalIds.newId();
            if (!ctx.proposals().insert(id, low, high, state, why, ctx.clock().instant(), actor.userId())) {
                // Another transaction has decided about the pair meanwhile.
                requirePossible(actor, persons, ctx.proposals().ofPair(low, high), why);
                throw new ConflictException(DECISION);
            }
            // The insert may have waited for a decision that is closed now. From here on no other can arise for the pair.
            requireAllVisible(actor, persons, ctx.proposals().ofPair(low, high));
            ctx.recorder().record(actor, IdentityProposalRepository.OBJECT_TYPE, id,
                    state == IdentityState.PROPOSED ? ChangeKinds.PROPOSED : ChangeKinds.RESOLVED, List.of(
                            FieldChange.set("person_low", FieldClass.IMMUTABLE, persons.get(low).friendlyId()),
                            FieldChange.set("person_high", FieldClass.IMMUTABLE, persons.get(high).friendlyId()),
                            FieldChange.set("state", FieldClass.INTERPRETIVE, state)), why);
            return ctx.proposals().find(id).orElseThrow();
        });
    }

    /** Refuses a new decision because of the pair's earlier ones. Only visible ones are described. */
    private static void requirePossible(Actor actor, Map<UUID, Person> persons, List<IdentityProposal> earlier, String why) {
        if (earlier.stream().anyMatch(p -> p.open() && PeopleAccess.canSee(actor, p, persons))) {
            throw ConflictException.withMessage("These two Persons already have an open identity decision. Nothing was saved; "
                    + "reload the Person's page to see it.");
        }
        requireAllVisible(actor, persons, earlier);
        if (why == null && !earlier.isEmpty()) {
            throw new RuleViolationException(rejected(persons, earlier.get(earlier.size() - 1)));
        }
    }

    /** The general refusal, without a word about why: even the state of a hidden decision is not to be told. */
    private static void requireAllVisible(Actor actor, Map<UUID, Person> persons, List<IdentityProposal> decisions) {
        if (!decisions.stream().allMatch(p -> PeopleAccess.canSee(actor, p, persons))) {
            throw new AccessDeniedException(Permission.VIEW_RESTRICTED_PEOPLE);
        }
    }

    private static String rejected(Map<UUID, Person> persons, IdentityProposal p) {
        return persons.get(p.personLowId()).friendlyId() + " and " + persons.get(p.personHighId()).friendlyId()
                + " were decided not to be the same individual by " + p.closed().byLabel() + " on "
                + p.closed().at().toString().substring(0, 10)
                + Optional.ofNullable(p.closed().rationale()).map(r -> ": \"" + r + "\"").orElse("")
                + ". They can be proposed again with a rationale.";
    }

    /** The only way from PROPOSED to RESOLVED (A-006). */
    public IdentityProposal resolve(Actor actor, UUID proposalId, long expectedVersion, String rationale) {
        return step(actor, proposalId, expectedVersion, rationale, IdentityState.RESOLVED);
    }

    /** Closes a proposal, or takes back a resolved decision. Final for this proposal; the earlier steps stay on record. */
    public IdentityProposal reject(Actor actor, UUID proposalId, long expectedVersion, String rationale) {
        return step(actor, proposalId, expectedVersion, rationale, IdentityState.REJECTED);
    }

    private IdentityProposal step(Actor actor, UUID proposalId, long expectedVersion, String rationale, IdentityState to) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        String why = Texts.optional(rationale, "The rationale", MAX_RATIONALE, true);
        return ctx.tx().execute(s -> {
            IdentityProposal named = get(actor, proposalId);
            PeopleAccess.lockBoth(ctx, actor, named.personLowId(), named.personHighId());
            IdentityProposal p = ctx.proposals().lock(proposalId).orElseThrow();
            if (p.version() != expectedVersion) {
                throw new ConflictException(DECISION);
            }
            if (!p.open() || p.state() == to) {
                throw new RuleViolationException("The identity decision is " + p.state().name().toLowerCase(java.util.Locale.ROOT) + ".");
            }
            boolean done = to == IdentityState.RESOLVED
                    ? ctx.proposals().resolve(proposalId, expectedVersion, why, ctx.clock().instant(), actor.userId())
                    : ctx.proposals().reject(proposalId, expectedVersion, why, ctx.clock().instant(), actor.userId());
            if (!done) {
                throw new ConflictException(DECISION);
            }
            ctx.recorder().record(actor, IdentityProposalRepository.OBJECT_TYPE, proposalId,
                    to == IdentityState.RESOLVED ? ChangeKinds.RESOLVED : ChangeKinds.REJECTED,
                    List.of(FieldChange.of("state", FieldClass.INTERPRETIVE, p.state(), to)), why);
            return ctx.proposals().find(proposalId).orElseThrow();
        });
    }
}
