package org.genealogyarchive.people;

import java.util.UUID;

/**
 * Where a Name or relationship was found: an Archival Record, a Citation, both or neither, and a note (D4-10). The
 * reference to a Mention comes with the Mentions themselves (V0028).
 */
public record Provenance(UUID recordId, UUID citationId, String note) {

    public static final Provenance NONE = new Provenance(null, null, null);
}
