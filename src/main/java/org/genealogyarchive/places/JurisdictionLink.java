package org.genealogyarchive.places;

import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.people.Provenance;

import java.time.Instant;
import java.util.UUID;

/** {@code placeId} lies within {@code jurisdictionPlaceId}, in one respect and for a time (D4-18). */
public record JurisdictionLink(UUID linkId, UUID placeId, UUID jurisdictionPlaceId, JurisdictionKind kind,
                               JurisdictionBasis basis, StoredHistoricalDate validFrom, StoredHistoricalDate validTo,
                               Provenance provenance, LinkLifecycle lifecycle, Instant createdAt, long version) {

    public boolean withdrawn() {
        return lifecycle == LinkLifecycle.WITHDRAWN;
    }

    public UUID other(UUID of) {
        return of.equals(placeId) ? jurisdictionPlaceId : placeId;
    }
}
