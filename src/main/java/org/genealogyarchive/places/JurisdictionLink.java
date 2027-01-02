package org.genealogyarchive.places;

import org.genealogyarchive.dates.StoredHistoricalDate;

import java.time.Instant;
import java.util.UUID;

/**
 * {@code placeId} lies within {@code jurisdictionPlaceId}, in one respect and for a time (D4-18). Where it was found is not
 * part of it, as for a {@link PlaceName}.
 */
public record JurisdictionLink(UUID linkId, UUID placeId, UUID jurisdictionPlaceId, JurisdictionKind kind,
                               JurisdictionBasis basis, StoredHistoricalDate validFrom, StoredHistoricalDate validTo,
                               LinkLifecycle lifecycle, Instant createdAt, long version) {

    public boolean withdrawn() {
        return lifecycle == LinkLifecycle.WITHDRAWN;
    }

    public UUID other(UUID of) {
        return of.equals(placeId) ? jurisdictionPlaceId : placeId;
    }
}
