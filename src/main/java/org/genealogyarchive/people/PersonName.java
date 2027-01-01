package org.genealogyarchive.people;

import org.genealogyarchive.dates.StoredHistoricalDate;

import java.util.UUID;

/** One documented Name of a Person (D4-10). {@code nameAsWritten} is the authority; the parts are optional. */
public record PersonName(UUID personNameId, UUID personId, String nameAsWritten, String given, String surname,
                         String prefix, String suffix, String nameType, StoredHistoricalDate validFrom,
                         StoredHistoricalDate validTo, Provenance provenance, int sequenceNumber,
                         PersonLifecycle lifecycle, long version) {

    public boolean deleted() {
        return lifecycle == PersonLifecycle.DELETED;
    }
}
