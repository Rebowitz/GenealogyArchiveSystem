package org.genealogyarchive.history;

/** Change kinds used in Phase 1. Later phases add their own; values are stable stored codes. */
public final class ChangeKinds {
    public static final String CREATED = "CREATED";
    public static final String CORRECTED = "CORRECTED";
    public static final String RETIRED = "RETIRED";
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String PASSWORD_RESET = "PASSWORD_RESET";
    public static final String DELETED = "DELETED";
    public static final String RESTORED = "RESTORED";
    public static final String DESTROYED = "DESTROYED";
    public static final String REPAIRED = "REPAIRED";
    public static final String INITIALIZED = "INITIALIZED";
    /** Phase 4: a researcher confirmed or cleared the interpretation of a Historical Date (D4-06). */
    public static final String INTERPRETED = "INTERPRETED";
    /** Phase 4: a mistaken Person Relationship was withdrawn (D4-08). */
    public static final String WITHDRAWN = "WITHDRAWN";
    /** Phase 4: the steps of a Person-identity proposal (D4-09). */
    public static final String PROPOSED = "PROPOSED";
    public static final String RESOLVED = "RESOLVED";
    public static final String REJECTED = "REJECTED";

    private ChangeKinds() {
    }
}
