package org.genealogyarchive.people;

import org.genealogyarchive.dates.StoredHistoricalDate;

import java.time.Instant;
import java.util.UUID;

/**
 * A relationship between two Persons as a researcher entered it (D4-08). Person A holds the role that the type's label
 * names: in PARENT_CHILD, A is the parent. The period is the relationship's as entered, never a marriage date (D4-07).
 */
public record PersonRelationship(UUID relationshipId, String typeCode, UUID personAId, UUID personBId,
                                 String parentageQualifier, StoredHistoricalDate periodStart,
                                 StoredHistoricalDate periodEnd, Provenance provenance, RelationshipLifecycle lifecycle,
                                 Instant createdAt, long version) {

    public boolean withdrawn() {
        return lifecycle == RelationshipLifecycle.WITHDRAWN;
    }

    public UUID other(UUID personId) {
        return personAId.equals(personId) ? personBId : personAId;
    }
}
