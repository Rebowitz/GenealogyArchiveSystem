package org.genealogyarchive.data.ownership;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * What offline maintenance (contract s.6, s.7) needs from the host. This package reads no fact of the host and changes nothing
 * there, so everything outside the database is supplied here.
 *
 * <p><b>Development only (D4-51).</b> The product has no implementation ({@code ArchitectureTest}), so {@link Maintenance}
 * cannot run in it; there is no setting, default or fallback that would supply one.
 *
 * <p>Every action is idempotent, is repeated after an interruption, and returns only once its effect has been observed.
 * Whatever cannot be established is a {@link MaintenanceRefused}, never a statement. Statements hold no secrets.
 */
public interface MaintenanceHost {

    /** @param expectedArchiveId the configured expected Archive ID, empty if none is configured yet */
    record Configuration(String installationId, Optional<UUID> expectedArchiveId) {
    }

    /** The configuration as it is now. */
    Configuration configuration();

    /** The operating system's machine identifier (OD-8). */
    String hostId();

    /** Who runs the maintenance. */
    String operator();

    /** M-2: keeps every service and supported launch path from starting, across a restart of the host. */
    String freeze();

    /**
     * M-4: the services have ended, legacy processes and former hosts are verified to be excluded, and this process holds the
     * exclusive installation fence from now on until it ends.
     */
    String excludeProducers();

    /** Why this process does not hold the exclusive fence now; empty if it does. */
    Optional<String> fenceProblem();

    /** E-4: names the verified, coherent checkpoint of database and storage from before the migration. */
    String checkpoint();

    /**
     * That no storage request of an ended process of this installation can still take effect (s.5.5 P3); empty if that is not
     * established. That the process has ended does not show it.
     */
    Optional<String> storageExclusion();

    /** The Archive ID in the marker of each configured Storage Volume. A marker that cannot be read is left out. */
    Map<UUID, UUID> volumeArchives();

    /** B-5: records the expected Archive ID in the configuration, which has none, or has this one. */
    void configureExpectedArchive(UUID archiveId);

    /** Keeps the validation report in the protected administrative location. */
    void keepReport(String text, String sha256);

    /** Notes durably, for later runs, each session this tool opens and, before its COMMIT, each {@code transition} attempted there. */
    void recordAttempt(BackendId backend, String transition);

    /** Every session noted so far, also by earlier runs. */
    Set<BackendId> recordedAttempts();

    /** X-3 (a). */
    void installLaunchArtifacts();

    /** X-3 (b): the services' configuration names the runtime role's credential, and no other. */
    void configureRuntimeCredential();

    /** X-3 (d): ends the freeze. The services can take the fence once this process has ended. */
    void unfreeze();
}
