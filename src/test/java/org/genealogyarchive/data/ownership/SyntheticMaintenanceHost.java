package org.genealogyarchive.data.ownership;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Test-only host of offline maintenance: it asserts what a test wants asserted and looks at nothing. Its fields are the
 * host's durable state, so one instance is kept over several maintenance runs. Nothing it says is evidence about a platform.
 */
class SyntheticMaintenanceHost implements MaintenanceHost {

    /** The tool ends here, as far as the database can tell. */
    static final class Killed extends RuntimeException {
        Killed(String at) {
            super("killed at " + at);
        }
    }

    String installationId = "synthetic-test-installation";
    String hostId = "synthetic-test-host";
    UUID expectedArchiveId;
    String fenceProblem;
    String freezeStatement = "synthetic: services frozen";
    String exclusionStatement = "synthetic: no producer; fence held";
    String checkpoint = "synthetic checkpoint";
    String storage;
    Map<UUID, UUID> markers = Map.of();
    final Map<String, String> reports = new HashMap<>();
    final Map<BackendId, String> attempts = new HashMap<>();
    String executable = "synthetic executable 1";
    /** Not null: another process has the attempt record. */
    String recordHeldBy;
    final Map<UUID, Attempted> transitions = new HashMap<>();
    Exit exit;
    /** What is really there now, whatever was noted: "units", "artifacts" and "credential". A test may change it. */
    final Map<String, String> actual = new HashMap<>(Map.of("units", "enabled"));
    /** Those of them that cannot be read. */
    final Set<String> unreadable = new HashSet<>();
    /** Runs before each change of the exit's record, which is not among the {@link #calls}. */
    java.util.function.Consumer<String> beforeNote = name -> { };
    /** Actions, in order; reads are not listed. */
    final List<String> calls = new ArrayList<>();
    /** The last transition whose COMMIT is about to be requested. */
    String transition = "";
    /** Not null: runs before each action of this name. */
    java.util.function.Consumer<String> before = name -> { };

    /** Back to what a completed run leaves, but for the installation's own identity and its recorded sessions. */
    void reset() {
        fenceProblem = null;
        freezeStatement = "synthetic: services frozen";
        exclusionStatement = "synthetic: no producer; fence held";
        storage = null;
        transition = "";
        before = name -> { };
        beforeNote = name -> { };
        executable = "synthetic executable 1";
        recordHeldBy = null;
        unreadable.clear();
        calls.clear();
    }

    /** The effect of an action on the host. */
    void effect(String what, String value) {
        actual.put(what, value);
    }

    private Optional<String> problem(String what, String expected) {
        if (unreadable.contains(what)) {
            return Optional.of("the " + what + " cannot be read");
        }
        return expected.equals(actual.get(what)) ? Optional.empty() : Optional.of("the " + what + " found: " + actual.get(what));
    }

    @Override
    public Optional<String> freezeProblem() {
        return problem("units", "frozen");
    }

    @Override
    public Optional<String> launchArtifactsProblem() {
        return problem("artifacts", executable);
    }

    @Override
    public Optional<String> runtimeCredentialProblem() {
        return problem("credential", "runtime role");
    }

    private void act(String name) {
        before.accept(name);
        calls.add(name);
    }

    @Override
    public void holdRecord() {
        if (recordHeldBy != null) {
            throw new MaintenanceRefused("The attempt record is held by " + recordHeldBy);
        }
    }

    @Override
    public String executable() {
        return executable;
    }

    @Override
    public void recordTransition(Attempted transition) {
        transitions.put(transition.receiptId(), transition);
        if (transition.kind().equals("READY")) {
            exit = new Exit(transition, Set.of());
        }
    }

    @Override
    public Optional<Attempted> recordedTransition(UUID receiptId) {
        return Optional.ofNullable(transitions.get(receiptId));
    }

    @Override
    public Optional<Exit> pendingExit() {
        return Optional.ofNullable(exit);
    }

    @Override
    public void reopened(Reopening action) {
        beforeNote.accept("reopened " + action);
        Set<Reopening> done = new HashSet<>(exit.done());
        done.add(action);
        exit = new Exit(exit.ready(), done);
    }

    @Override
    public void closeExit() {
        beforeNote.accept("closeExit");
        exit = null;
    }

    @Override
    public Configuration configuration() {
        return new Configuration(installationId, Optional.ofNullable(expectedArchiveId));
    }

    @Override
    public String hostId() {
        return hostId;
    }

    @Override
    public String operator() {
        return "test operator O'Brien";
    }

    @Override
    public String freeze() {
        act("freeze");
        effect("units", "frozen");
        return freezeStatement;
    }

    @Override
    public String excludeProducers() {
        act("excludeProducers");
        return exclusionStatement;
    }

    @Override
    public Optional<String> fenceProblem() {
        return Optional.ofNullable(fenceProblem);
    }

    @Override
    public String checkpoint() {
        act("checkpoint");
        return checkpoint;
    }

    @Override
    public Optional<String> storageExclusion() {
        return Optional.ofNullable(storage);
    }

    @Override
    public Map<UUID, UUID> volumeArchives() {
        return markers;
    }

    @Override
    public void configureExpectedArchive(UUID archiveId) {
        act("configureExpectedArchive");
        if (expectedArchiveId != null && !expectedArchiveId.equals(archiveId)) {
            throw new MaintenanceRefused("another expected Archive ID is configured");
        }
        expectedArchiveId = archiveId;
    }

    @Override
    public void keepReport(String text, String sha256) {
        act("keepReport");
        reports.put(sha256, text);
    }

    @Override
    public void recordAttempt(BackendId backend, String name) {
        if (!name.equals("a session of this tool")) {
            act("commit " + name.replaceAll(" (of|to) .*", ""));
            transition = name;
        }
        attempts.put(backend, name);
    }

    @Override
    public Set<BackendId> recordedAttempts() {
        return new HashSet<>(attempts.keySet());
    }

    @Override
    public void installLaunchArtifacts() {
        act("installLaunchArtifacts");
        effect("artifacts", executable);
    }

    @Override
    public void configureRuntimeCredential() {
        act("configureRuntimeCredential");
        effect("credential", "runtime role");
    }

    @Override
    public void unfreeze() {
        act("unfreeze");
        effect("units", "enabled");
    }
}
