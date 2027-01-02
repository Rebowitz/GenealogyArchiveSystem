package org.genealogyarchive.places;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A Place (BUILD-SPEC s.13). Only its identity is required; it comes from no Name, jurisdiction, location or type. For a
 * jurisdictional Place it is the administrative unit, not a fixed area (C-9). {@code displayName} is the preferred Name, or
 * without one the first Name as a reading aid, or null. Coordinates keep the digits with which they were entered.
 */
public record Place(UUID placeId, String friendlyId, UUID displayNameId, String displayName, String typeCode,
                    String approximateLocation, BigDecimal latitude, BigDecimal longitude, String precisionNote, String note,
                    PlaceLifecycle lifecycle, Instant createdAt, String createdByLabel, long version) {

    public boolean deleted() {
        return lifecycle == PlaceLifecycle.DELETED;
    }

    /** "39.1, -78.2" as entered, or null. */
    public String coordinates() {
        return latitude == null ? null : latitude.toPlainString() + ", " + longitude.toPlainString();
    }

    /** For lists and links: "PL00010 Millbrook", "PL00011 (name not known)". */
    public String label() {
        return friendlyId + " " + (displayName == null ? "(name not known)" : displayName) + (deleted() ? " (deleted)" : "");
    }
}
