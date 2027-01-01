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

    /** Names this row in Change History; see {@link #rowLabel}. */
    String rowLabel() {
        return rowLabel(personNameId, sequenceNumber);
    }

    /**
     * The place in the list, which Names added at the same moment may share, and the last 12 digits of the row's identity,
     * which they do not. Not the whole UUID: history withholds a UUID that names no object of its own.
     */
    static String rowLabel(UUID nameId, int sequenceNumber) {
        return "Name " + sequenceNumber + " [n" + nameId.toString().substring(24) + "]";
    }
}
