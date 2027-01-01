package org.genealogyarchive.people;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.data.ChangeHistoryRepository;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.HistoryVisibility;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Keeps entries about restricted Persons, about relationships and identity decisions that name one, and about restricted
 * identity decisions out of Change History for readers who may not see them (D4-15). It wraps the filters of Files and
 * Records. The full restriction protocol for People, including identifiers inside free text, is WP5's (D4-27).
 */
public final class PeopleHistoryVisibility implements HistoryVisibility {

    private final HistoryVisibility inner;
    private final ChangeHistoryRepository history;

    public PeopleHistoryVisibility(HistoryVisibility inner, ChangeHistoryRepository history) {
        this.inner = inner;
        this.history = history;
    }

    @Override
    public boolean seesEverything(Actor actor) {
        return inner.seesEverything(actor) && PeopleAccess.seesRestrictedPeople(actor);
    }

    @Override
    public List<ChangeRecord> visibleTo(Actor actor, List<ChangeRecord> records) {
        List<ChangeRecord> filtered = inner.visibleTo(actor, records);
        Set<UUID> people = filtered.stream().filter(r -> ChangeHistoryRepository.PEOPLE_TYPES.contains(r.objectType()))
                .map(ChangeRecord::objectId).collect(Collectors.toSet());
        if (people.isEmpty() || PeopleAccess.seesRestrictedPeople(actor)) {
            return filtered;
        }
        Set<UUID> hidden = history.restrictedPeopleObjects(people);
        return filtered.stream().filter(r -> !hidden.contains(r.objectId())).toList();
    }
}
