package org.genealogyarchive.people;

/** Provenance as a researcher enters it: a Record ID ("R00012"), a Citation ID ("CT00003") and a note, each optional. */
public record ProvenanceInput(String record, String citation, String note) {

    public static final ProvenanceInput NONE = new ProvenanceInput(null, null, null);
}
