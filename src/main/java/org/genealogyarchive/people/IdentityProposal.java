package org.genealogyarchive.people;

import org.genealogyarchive.preservation.Restriction;

import java.time.Instant;
import java.util.UUID;

/**
 * Whether two Person records are the same individual (D4-09 A). The pair has no order. A decision changes neither
 * Person, and says nothing about a third.
 */
public record IdentityProposal(UUID proposalId, UUID personLowId, UUID personHighId, IdentityState state, Step proposed,
                               Step resolved, Step closed, Restriction restriction, Instant createdAt, long version) {

    /** Who took a step, when and why; the rationale is optional. */
    public record Step(Instant at, String byLabel, String rationale) {
    }

    public boolean open() {
        return state != IdentityState.REJECTED;
    }

    public boolean restricted() {
        return restriction == Restriction.RESTRICTED;
    }

    public UUID other(UUID personId) {
        return personLowId.equals(personId) ? personHighId : personLowId;
    }
}
