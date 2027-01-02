package org.genealogyarchive.places;

import org.genealogyarchive.dates.StoredHistoricalDate;

import java.util.UUID;

/**
 * One documented Name of a Place (s.13). {@code nameAsWritten} is the authority. Where it was found is not part of it: that
 * can be restricted, and is shown only as one reader may see it ({@link PlaceService.NameView}).
 */
public record PlaceName(UUID placeNameId, UUID placeId, String nameAsWritten, String nameType, StoredHistoricalDate validFrom,
                        StoredHistoricalDate validTo, int sequenceNumber, PlaceLifecycle lifecycle, long version) {

    public boolean deleted() {
        return lifecycle == PlaceLifecycle.DELETED;
    }

    /** Names this row in Change History; see {@link #rowLabel}. */
    String rowLabel() {
        return rowLabel(placeNameId, sequenceNumber);
    }

    /** As for a Person's Names: the place in the list, and the last 12 digits of the row's identity (finding 111-01). */
    static String rowLabel(UUID nameId, int sequenceNumber) {
        return "Name " + sequenceNumber + " [n" + nameId.toString().substring(24) + "]";
    }
}
