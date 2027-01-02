package org.genealogyarchive.places;

/** A kind of Place (D4-18, U-1). The category groups and filters lists; nothing is ever inferred from it. */
public record PlaceType(String code, String label, Category category, String description, boolean retired, long version) {

    public enum Category { LOCALITY, JURISDICTIONAL, OTHER }
}
