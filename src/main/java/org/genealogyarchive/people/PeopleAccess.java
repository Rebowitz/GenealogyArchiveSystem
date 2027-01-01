package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who sees which Person (D4-15, SEC-004, SEC-005). A RESTRICTED Person or identity proposal is visible only with
 * {@link Permission#VIEW_RESTRICTED_PEOPLE}; for anyone else every route, read or write, answers exactly as for one that
 * does not exist. A relationship or proposal is visible only if both of its Persons are. Setting a restriction belongs
 * to WP5; no operation here does.
 */
public final class PeopleAccess {

    static final String PERSON = "The Person";

    private PeopleAccess() {
    }

    public static boolean seesRestrictedPeople(Actor actor) {
        return AccessPolicy.allows(actor, Permission.VIEW_RESTRICTED_PEOPLE);
    }

    public static boolean canSee(Actor actor, Person person) {
        return AccessPolicy.allows(actor, Permission.VIEW_ARCHIVE) && (!person.restricted() || seesRestrictedPeople(actor));
    }

    static boolean canSee(Actor actor, IdentityProposal p, Map<UUID, Person> persons) {
        return (!p.restricted() || seesRestrictedPeople(actor))
                && canSee(actor, persons.get(p.personLowId())) && canSee(actor, persons.get(p.personHighId()));
    }

    /** Locks a Person whose own row changes. */
    static Person lock(PeopleContext ctx, Actor actor, UUID personId) {
        return ctx.persons().lock(personId).filter(p -> canSee(actor, p)).orElseThrow(() -> new NotFoundException(PERSON));
    }

    /** Locks a Person that a change depends on, without changing its row. */
    static Person lockShared(PeopleContext ctx, Actor actor, UUID personId) {
        return ctx.persons().lockShared(personId).filter(p -> canSee(actor, p))
                .orElseThrow(() -> new NotFoundException(PERSON));
    }

    /** Locks both Persons, in UUID order (contract s.4.1). */
    static Map<UUID, Person> lockBoth(PeopleContext ctx, Actor actor, UUID a, UUID b) {
        Map<UUID, Person> locked = new HashMap<>();
        for (UUID id : LockSequence.ordered(List.of(a, b))) {
            locked.put(id, lockShared(ctx, actor, id));
        }
        return locked;
    }

    static void requireActive(Person person) {
        if (person.deleted()) {
            throw new RuleViolationException(person.friendlyId() + " is deleted. Restore the Person first.");
        }
    }
}
