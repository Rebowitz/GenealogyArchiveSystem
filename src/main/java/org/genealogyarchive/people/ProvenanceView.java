package org.genealogyarchive.people;

import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Citation;

/** Provenance as one reader may see it; what they may not see is absent. */
public record ProvenanceView(ArchivalRecord record, Citation citation, String note) {

    public boolean isEmpty() {
        return record == null && citation == null && note == null;
    }
}
