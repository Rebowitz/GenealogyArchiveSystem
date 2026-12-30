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

    /**
     * One transition exactly as it is attempted (s.7.4 step 1, s.9.2). All values are text, bytes as hexadecimal text; a value that is
     * not set is absent.
     *
     * @param receiptId generated before the transaction
     * @param before    the installation state expected before; empty if there is none
     * @param after     the installation state expected afterwards
     * @param receipt   every column of the receipt, but for its time, which is the database's
     * @param target    what the installation is maintained to: database, schema, migrations and executable
     */
    record Attempted(UUID receiptId, UUID attemptId, String kind, Map<String, String> before, Map<String, String> after,
                      Map<String, String> receipt, Map<String, String> target) {
        public Attempted {
            before = Map.copyOf(before);
            after = Map.copyOf(after);
            receipt = Map.copyOf(receipt);
            target = Map.copyOf(target);
        }
    }

    /** The actions of X-3, in order. The last one, ending the freeze, also ends the exit. */
    enum Reopening { ARTIFACTS, CREDENTIAL, LOGIN }

    /**
     * An exit that was begun and is not known to have been finished.
     *
     * @param ready the READY transition it follows; that this committed must still be established
     * @param done  the actions noted as done; that a result is still there must be observed again before it is relied on
     */
    record Exit(Attempted ready, Set<Reopening> done) {
        public Exit {
            done = Set.copyOf(done);
        }
    }

    /**
     * Takes the protected attempt record for this process alone, from now on until the process ends; refuses if another process
     * has it. Whatever enters maintenance or reopens does this first, so that no two of them act at the same time, on the host
     * or in the database.
     */
    void holdRecord();

    /** The configuration as it is now. */
    Configuration configuration();

    /** The operating system's machine identifier (OD-8). */
    String hostId();

    /** Identifies this executable, whose launch artifacts {@link #installLaunchArtifacts} installs, by its content. */
    String executable();

    /** Who runs the maintenance. */
    String operator();

    /** M-2: keeps every service and supported launch path from starting, across a restart of the host. */
    String freeze();

    /**
     * Looks at the units and launch paths as they are now: why the freeze is not established to be in force; empty if it is. What
     * {@link #freeze} did or said earlier does not answer this.
     */
    Optional<String> freezeProblem();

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

    /**
     * Notes durably a transition about to be committed. A READY transition also begins an exit, with nothing done, in place of
     * any other.
     */
    void recordTransition(Attempted transition);

    /** The transition noted with this receipt, if this host has noted it. */
    Optional<Attempted> recordedTransition(UUID receiptId);

    /**
     * The exit begun last, unless it was closed. This record belongs to the host and is not part of a checkpoint of database and
     * storage, so a restored database does not bring an exit back.
     */
    Optional<Exit> pendingExit();

    /** Notes durably that this action of the pending exit is done. */
    void reopened(Reopening action);

    /** Durably ends the pending exit, if there is one: it is finished, or maintenance is entered again. */
    void closeExit();

    /** X-3 (a). */
    void installLaunchArtifacts();

    /** X-3 (b): the services' configuration names the runtime role's credential, and no other. */
    void configureRuntimeCredential();

    /**
     * Looks at the installed launch artifacts as they are now (s.6.6): why they are not established to be exactly those of
     * {@link #executable}; empty if they are. That they were installed earlier does not answer this.
     */
    Optional<String> launchArtifactsProblem();

    /**
     * Looks at the services' configuration as it is now (s.6.6): why it is not established to name the runtime role's credential, and
     * no other; empty if it does. No secret is part of the answer.
     */
    Optional<String> runtimeCredentialProblem();

    /** X-3 (d): ends the freeze. The services can take the fence once this process has ended. */
    void unfreeze();
}
