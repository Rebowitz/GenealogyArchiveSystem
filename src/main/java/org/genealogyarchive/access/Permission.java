package org.genealogyarchive.access;

/** Operations authorized at the service boundary (Phase 1, extended in Phase 2). */
public enum Permission {
    /** Read archive identity, configuration and change history. */
    VIEW_ARCHIVE,
    /** Change one's own password. */
    CHANGE_OWN_PASSWORD,
    /** Correct archive-level configuration (e.g. archive name). */
    CONFIGURE_ARCHIVE,
    /** Create users, change roles, enable/disable, reset passwords. */
    MANAGE_USERS,
    /** Register, correct and retire Storage Volumes. */
    MANAGE_STORAGE_VOLUMES,
    /** See operational status: background jobs, workers, volume availability. */
    VIEW_OPERATIONS,
    /** Re-queue a failed background job. */
    RETRY_JOBS,
    /** Create the Archive Instance. Granted to no role: only the command-line SYSTEM actor. */
    INITIALIZE_ARCHIVE,
    /** Phase 2: upload Files (and derivatives) for ingestion; mark one's uploads Restricted. */
    INGEST_FILES,
    /** Phase 2: correct File attributes (display filename, rotation), raise restriction, delete/restore. */
    EDIT_FILES,
    /** Phase 2: permanently destroy a deleted File (Administrator-controlled, SEC-002). */
    DESTROY_FILES,
    /** Phase 2: integrity scans, re-verification, verified repair, retry/cancel of blocked operations. */
    MANAGE_PRESERVATION,
    /** Phase 2: see and download Restricted Files and lower a restriction (Administrators, decision B2). */
    VIEW_RESTRICTED_FILES,
    /**
     * Phase 3: create and correct Repositories, Sources, Capture Sessions, Archival Records, their File links,
     * Roles and Citations; group courthouse captures.
     */
    EDIT_RECORDS,
    /** Phase 3: see Restricted Archival Records and set or lower a Record's restriction (Administrators, D3-04). */
    VIEW_RESTRICTED_RECORDS,
    /** Phase 3: add, relabel and retire record classifications and Role types (archive configuration, D3-08). */
    MANAGE_VOCABULARIES,
    /**
     * Phase 4: see restricted Persons and restricted Person-identity proposals (Administrators, D4-15). Entering and
     * correcting Persons and Places is {@link #EDIT_RECORDS}. Places themselves are never restricted (D4-16).
     */
    VIEW_RESTRICTED_PEOPLE
}
