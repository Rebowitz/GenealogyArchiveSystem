package org.genealogyarchive.people;

/**
 * A relationship type (D4-11). {@code label} names the role of Person A and {@code inverseLabel} that of Person B; for an
 * undirected type they are the same. The category decides only whether a parentage qualifier applies (s.61).
 */
public record RelationshipType(String code, String label, String inverseLabel, boolean directed, Category category,
                               String description, boolean retired, long version) {

    public enum Category { PARENTAGE, SPOUSE, SIBLING, GUARDIANSHIP, DIRECT_ANCESTRY, SOCIAL, OTHER }

    public boolean parentage() {
        return category == Category.PARENTAGE;
    }
}
