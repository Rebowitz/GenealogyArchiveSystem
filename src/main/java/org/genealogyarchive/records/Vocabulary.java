package org.genealogyarchive.records;

/** Controlled vocabularies whose terms are a code, a label and a description (archive configuration, D3-08, D4-11). */
public enum Vocabulary {
    /** Record classification, e.g. DEED, DTRUST. */
    CLASSIFICATION("classification", "classification", "Record classification"),
    /** Record Role type, e.g. GRANTOR, WITNESS. */
    ROLE_TYPE("record_role", "role", "Record role"),
    /** Person name type, e.g. BIRTH, MARRIED (Phase 4, D4-11). */
    PERSON_NAME_TYPE("person_name_type", "name type", "Person name type"),
    /** Place name type, e.g. HISTORICAL, CURRENT (Phase 4, U-2). */
    PLACE_NAME_TYPE("place_name_type", "place name type", "Place name type");

    private final String historyPrefix;
    private final String singular;
    private final String title;

    Vocabulary(String historyPrefix, String singular, String title) {
        this.historyPrefix = historyPrefix;
        this.singular = singular;
        this.title = title;
    }

    /** What one term is called in a sentence. */
    public String singular() {
        return singular;
    }

    /** What one term is called in Change History and headings. */
    public String title() {
        return title;
    }

    /** Prefix of the Change History field names that record changes to this vocabulary's terms. */
    public String historyPrefix() {
        return historyPrefix;
    }
}
