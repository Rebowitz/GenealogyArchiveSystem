package org.genealogyarchive.people;

import org.genealogyarchive.preservation.Restriction;

import java.time.Instant;
import java.util.UUID;

/**
 * A Person (BUILD-SPEC s.8, s.11). Only its identity is required (A-003). {@code displayName} is the preferred Name, or
 * without one the first Name as a reading aid, or null for a Person whose Name is not known; it is never identity.
 */
public record Person(UUID personId, String friendlyId, UUID displayNameId, String displayName, LivingStatus livingStatus,
                     String note, Restriction restriction, PersonLifecycle lifecycle, Instant createdAt,
                     String createdByLabel, long version) {

    public boolean restricted() {
        return restriction == Restriction.RESTRICTED;
    }

    public boolean deleted() {
        return lifecycle == PersonLifecycle.DELETED;
    }

    /** For lists and links: "P00127 Ann Example", "P00128 (name not known)". */
    public String label() {
        return friendlyId + " " + (displayName == null ? "(name not known)" : displayName) + (deleted() ? " (deleted)" : "");
    }
}
