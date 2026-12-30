package org.genealogyarchive.data.ownership;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.archive.ArchiveInstance;
import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.data.ArchiveInstanceRepository;
import org.genealogyarchive.data.ChangeHistoryRepository;
import org.genealogyarchive.data.FriendlyIdSeriesRepository;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.data.PostgresServer;
import org.genealogyarchive.data.StorageVolumeRepository;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.data.ownership.MaintenanceHost.Reopening;
import org.genealogyarchive.dates.HistoricalDateIntegrity;
import org.genealogyarchive.history.ChangeRecorder;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.migration.PostMigrationValidator;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The exclusive offline maintenance boundary (contract s.6, s.7): entry, migration, bootstrap of a fresh archive, the one-time
 * transition of an existing one, rebinding, validation and the return to READY.
 *
 * <p>There is no controller state beside {@code installation_state} and its receipts. Every run reads what is actually there and
 * repeats entry (M-1 to M-5) in full, whatever an earlier run had reached; it then continues the attempt that is OFFLINE, or
 * starts a new one. A run that stops leaves the installation OFFLINE, or as it found it.
 *
 * <p><b>Outcomes.</b> Each administrative transaction runs through {@link OwnTransactions}. If its COMMIT was not confirmed, its
 * session is first shown to have ended; then the evidence that is atomic with that transaction decides (s.7.4). A mode or
 * binding that merely looks right decides nothing, and what cannot be decided stops with {@link MaintenanceRefused.Undecided}.
 * What was attempted is noted on the host with every value before its COMMIT, and a receipt counts only if it has exactly
 * those ({@link MaintenanceEvidence}).
 *
 * <p><b>Reopening.</b> READY in the database does not say that reopening is due: an installation that a later maintenance began to
 * close, or that was restored, looks the same. What does is the exit noted on the host for exactly that READY receipt and
 * target. Entering maintenance closes it before anything else; without it, only complete maintenance reopens.
 *
 * <p><b>Development only (D4-51).</b> The product constructs none of this, has no {@link MaintenanceHost} and no corpus with the
 * control migration ({@code ArchitectureTest}, {@code OwnershipIsolationTest}).
 */
public final class Maintenance {

    /** What the administrator asks for. */
    public sealed interface Request {
    }

    /** A fresh installation: creates the one Archive ID, if that has not happened yet. */
    public record Bootstrap(String archiveName) implements Request {
    }

    /** The one-time transition of an archive initialized before the control schema existed. The ID is compared, never assigned. */
    public record Transition(UUID expectedArchiveId) implements Request {
    }

    /** Migration, or validation after a restore on the same host. */
    public record Maintain() implements Request {
    }

    /**
     * Another host or installation ID, after a coherent restore.
     *
     * @param formerHostStatement that the former host is powered off or isolated from database and storage, and its credentials retired
     * @param restoreStatement    that database and storage were restored coherently
     */
    public record Rebind(String formerInstallationId, String formerHostId, String formerHostStatement, String restoreStatement) implements Request {
    }

    /** @param report the validation report whose digest READY records */
    public record Completed(UUID attemptId, UUID archiveId, String schemaVersion, String report) {
    }

    private record State(String mode, String installation, String host, UUID attempt, String digest) {
        boolean ready() {
            return mode.equals("READY");
        }

        /** By column, as in an {@link Attempted}. */
        Map<String, String> texts() {
            Map<String, Object> values = new TreeMap<>();
            values.put("mode", mode);
            values.put("installation_id", installation);
            values.put("host_id", host);
            values.put("maintenance_attempt_id", attempt);
            values.put("ready_report_digest", digest);
            return MaintenanceEvidence.texts(values);
        }
    }

    private enum Outcome { COMMITTED, NOT_COMMITTED }

    private static final Logger LOG = LoggerFactory.getLogger(Maintenance.class);
    private static final int ATTEMPTS = 3;

    private final MaintenanceHost host;
    private final MigrationCorpus corpus;
    private final MaintenanceSessions sessions;
    private final JdbcClient jdbc;
    private final AdoptedGrants grants;
    private final MaintenanceEvidence evidence;
    /** Every change of the database needs the exclusive fence at its start and immediately before its COMMIT. */
    private final OwnTransactions fenced;
    /** For reopening only, which changes nothing but the runtime role and only while the installation is READY. */
    private final OwnTransactions unfenced;
    private String freeze;
    private String exclusion;

    /**
     * @param admin the administrative role's connections ({@link org.genealogyarchive.data.DataSources#createOnDemand}); nothing else may
     *              use them, and one opened in advance would be refused as another's
     * @param limit how long to wait for a session to end
     * @param quiet how long no further session may appear before this database counts as drained
     */
    public Maintenance(MaintenanceHost host, DataSource admin, MigrationCorpus corpus, String adminRole, String runtimeRole,
                       Duration limit, Duration quiet) {
        this.host = Objects.requireNonNull(host);
        this.corpus = Objects.requireNonNull(corpus);
        this.sessions = new MaintenanceSessions(admin, adminRole, runtimeRole,
                backend -> host.recordAttempt(backend, "a session of this tool"), limit, quiet);
        this.jdbc = JdbcClient.create(sessions);
        this.grants = new AdoptedGrants(jdbc, adminRole, runtimeRole);
        this.evidence = new MaintenanceEvidence(jdbc);
        this.fenced = new OwnTransactions(sessions, operation -> requireFence());
        this.unfenced = new OwnTransactions(sessions, CommitPermit.ALWAYS);
    }

    /**
     * Runs maintenance to READY and reopens the installation. The services can start once this process has ended, because it
     * keeps the fence until then.
     *
     * @throws MaintenanceRefused if anything is missing, contradictory or undecided
     */
    public Completed run(Request request) {
        host.holdRecord();
        bind(request);
        // From here on nothing may complete an earlier exit; if this run stops, only another complete one reopens.
        host.closeExit();
        enter();
        // Nothing read before the producers were excluded is relied on.
        Optional<State> found = bind(request);
        UUID attempt;
        if (found.isPresent()) {
            attempt = found.get().ready() ? goOffline(found.get()) : found.get().attempt;
            migrate(Map.of());
        } else {
            attempt = seed(request);
        }
        requireOffline(attempt);
        if (request instanceof Bootstrap b) {
            initializeArchive(attempt, b.archiveName);
        } else if (request instanceof Rebind r) {
            rebind(attempt, r);
        }
        settleTokens(attempt);
        applyGrants();
        String report = validate(attempt);
        Completed completed = new Completed(attempt, archive().orElseThrow(), corpus.lastVersion(), report);
        becomeReady(completed);
        completeExit();
        return completed;
    }

    // ---- entry (s.6.4) ------------------------------------------------------------------------------------------------------

    /** M-1: refuses, without any effect, unless configuration, host, archive, roles and schema are what the request needs. */
    private Optional<State> bind(Request request) {
        new PostgresServer(sessions).requireSupportedVersion();
        if (!"on".equals(jdbc.sql("SHOW standard_conforming_strings").query(String.class).single())) {
            throw new MaintenanceRefused("The server does not use standard_conforming_strings");
        }
        refuseIfAny("The roles are not those adopted", grants.roleProblems());
        sessions.requireRuntimeRoleIsOnlyOurs();
        MaintenanceHost.Configuration configured = configuration();
        validatedSchema();
        Optional<UUID> archive = archive();
        Optional<State> state = state();
        state.ifPresent(s -> requireAgreement(s, archive));
        switch (request) {
            case Bootstrap b -> {
                if (state.isEmpty() ? archive.isPresent() || configured.expectedArchiveId().isPresent() 
                        : state.get().ready() || !pristine(state.get().attempt)) {
                    throw new MaintenanceRefused("This is not a fresh installation; an archive is initialized only once");
                }
            }
            case Transition t -> {
                if (state.isEmpty() ? archive.isEmpty() : state.get().ready()) {
                    throw new MaintenanceRefused(state.isEmpty() ? "There is no archive to take over" : "The transition is complete already");
                }
                requireSame("Archive ID", t.expectedArchiveId, archive.orElse(null));
            }
            case Maintain m -> requireArchive(state, configured, archive);
            case Rebind r -> requireArchive(state, configured, archive);
        }
        // A configured ID always equals the stored one; only a bootstrap or transition may still have none.
        configured.expectedArchiveId().ifPresent(id -> requireSame("Archive ID", id, archive.orElse(null)));
        state.ifPresent(s -> requireBinding(s, request, configured));
        return state;
    }

    /** E-1, E-2: what is applied is validated, also if more is pending; that is all a migration may be added to. */
    private SchemaStatus validatedSchema() {
        SchemaStatus schema = migrator(Map.of()).validatedStatus();
        if (schema.state() == SchemaStatus.State.AHEAD || schema.state() == SchemaStatus.State.FAILED
                || schema.state() == SchemaStatus.State.INVALID || schema.state() == SchemaStatus.State.UNAVAILABLE) {
            throw new MaintenanceRefused("The schema is " + schema.state() + ": " + String.join(" ", schema.messages()));
        }
        return schema;
    }

    private void requireAgreement(State state, Optional<UUID> archive) {
        refuseIfAny("Contradictory evidence about earlier maintenance", evidence.problems(state.texts(), archive, host::recordedTransition));
    }

    private void requireArchive(Optional<State> state, MaintenanceHost.Configuration configured, Optional<UUID> archive) {
        if (state.isEmpty() || archive.isEmpty() || configured.expectedArchiveId().isEmpty()) {
            throw new MaintenanceRefused("An initialized archive, its installation state and the configured expected Archive ID are needed");
        }
    }

    private void requireBinding(State state, Request request, MaintenanceHost.Configuration configured) {
        boolean ours = state.installation.equals(configured.installationId()) && state.host.equals(host.hostId());
        if (request instanceof Rebind r) {
            boolean former = state.installation.equals(r.formerInstallationId) && state.host.equals(r.formerHostId);
            if (r.formerInstallationId.equals(configured.installationId()) && r.formerHostId.equals(host.hostId())) {
                throw new MaintenanceRefused("The former and the present installation and host are the same");
            }
            // Rebound but not READY yet: continued. READY: complete, apart from reopening.
            if (!former && !(ours && !state.ready() && rebound(state.attempt, r))) {
                throw new MaintenanceRefused("The database is bound to neither the former installation and host nor, by this attempt, to this one");
            }
        } else if (!ours) {
            throw new MaintenanceRefused("The database is bound to installation " + state.installation + " on another host or by another name");
        }
    }

    /** M-2 to M-5, always in full. */
    private void enter() {
        freeze = statement("freeze", host.freeze());
        closeRuntimeRole();
        exclusion = statement("exclusion", host.excludeProducers());
        requireFence();
        exclusion += "; " + sessions.drain(host.recordedAttempts());
        // An interrupted reopening whose session was still there may have opened it again until just now.
        if (grants.loginAllowed()) {
            throw new MaintenanceRefused("The runtime role was opened again by another run; repeat the maintenance");
        }
        LOG.info("Maintenance entered: {}; {}", freeze, exclusion);
    }

    /** M-3. */
    private void closeRuntimeRole() {
        for (int i = 0; i < ATTEMPTS && grants.loginAllowed(); i++) {
            // Nothing depends on which of several attempts closed it, only that none is still pending and it is closed.
            attempted(unfenced, "closing the runtime role", () -> {
                requireNotReopenedMeanwhile();
                grants.allowLogin(false);
            });
        }
        if (grants.loginAllowed()) {
            throw new MaintenanceRefused("The runtime role could not be closed");
        }
    }

    private void requireNotReopenedMeanwhile() {
        // Orders this against a concurrent reopening, which holds the same lock while it opens the role.
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended('gas maintenance runtime role', 0))").query((rs, n) -> 1).list();
    }

    // ---- transitions (s.9.2) --------------------------------------------------------------------------------------------------

    /** M-6. */
    private UUID goOffline(State from) {
        UUID attempt = UUID.randomUUID();
        UUID receipt = UUID.randomUUID();
        State to = new State("OFFLINE", from.installation, from.host, attempt, null);
        transition("ENTER_OFFLINE of attempt " + attempt, () -> {
            sessions.requireAlone();
            change("mode = 'OFFLINE', maintenance_attempt_id = :attempt, ready_report_digest = NULL", from, attempt, from.installation, from.host, null);
            return receipt(receipt, attempt, "ENTER_OFFLINE").with("old_mode", "READY").with("new_mode", "OFFLINE").with("old_attempt_id", from.attempt)
                    .with("freeze_statement", freeze).with("exclusion_statement", exclusion).between(from, to);
        });
        return attempt;
    }

    private void rebind(UUID attempt, Rebind r) {
        State from = state().orElseThrow();
        if (rebound(attempt, r)) {
            LOG.info("This attempt has rebound the installation already");
            return;
        }
        if (!from.installation.equals(r.formerInstallationId) || !from.host.equals(r.formerHostId)) {
            throw new MaintenanceRefused("The installation is no longer bound to the former host");
        }
        MaintenanceHost.Configuration to = configuration();
        UUID receipt = UUID.randomUUID();
        String newHost = host.hostId();
        State bound = new State("OFFLINE", to.installationId(), newHost, attempt, null);
        transition("REBIND of attempt " + attempt, () -> {
            change("installation_id = :installation, host_id = :host", from, attempt, to.installationId(), newHost, null);
            return receipt(receipt, attempt, "REBIND").with("old_installation_id", r.formerInstallationId).with("old_host_id", r.formerHostId)
                    .with("new_installation_id", to.installationId()).with("new_host_id", newHost).with("freeze_statement", freeze)
                    .with("exclusion_statement", exclusion).with("former_host_statement", statement("former-host", r.formerHostStatement))
                    .with("restore_statement", statement("restore", r.restoreStatement)).between(from, bound);
        });
    }

    /** X-2. */
    private void becomeReady(Completed c) {
        String digest = MigrationCorpus.sha256(c.report.getBytes(StandardCharsets.UTF_8));
        host.keepReport(c.report, digest);
        State from = requireOffline(c.attemptId);
        UUID receipt = UUID.randomUUID();
        transition("READY of attempt " + c.attemptId, () -> {
            sessions.requireAlone();
            change("mode = 'READY', ready_report_digest = decode(:digest, 'hex')", from, c.attemptId, from.installation, from.host, digest);
            return receipt(receipt, c.attemptId, "READY").with("old_mode", "OFFLINE").with("new_mode", "READY").with("old_attempt_id", c.attemptId)
                    .with("ready_report_digest", HexFormat.of().parseHex(digest)).with("exclusion_statement", exclusion)
                    .between(from, new State("READY", from.installation, from.host, c.attemptId, digest));
        });
    }

    /** The CAS of the singleton. Whatever it does not find as expected rolls the transaction back. */
    private void change(String assignment, State from, UUID attempt, String installation, String hostId, String digest) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("attempt", attempt);
        values.put("installation", installation);
        values.put("host", hostId);
        values.put("digest", digest);
        String set = "UPDATE gas.installation_state SET " + assignment + ", changed_at = clock_timestamp() WHERE mode = :oldMode"
                + " AND installation_id = :oldInstallation AND host_id = :oldHost AND maintenance_attempt_id = :oldAttempt";
        var sql = jdbc.sql(set).param("oldMode", from.mode).param("oldInstallation", from.installation).param("oldHost", from.host)
                .param("oldAttempt", from.attempt);
        for (var v : values.entrySet()) {
            if (assignment.contains(":" + v.getKey())) {
                sql = sql.param(v.getKey(), v.getValue());
            }
        }
        if (sql.update() != 1) {
            throw new MaintenanceRefused("The installation state is no longer " + from);
        }
    }

    /**
     * s.7.4 for a transition with a receipt: exactly the receipt that was attempted, value by value, together with the new state and
     * whatever else belongs to the same transaction; or nothing of it and the state as before. The receipt's ID alone, or a state
     * that looks right, is a contradiction like any other.
     */
    private Outcome decided(Attempted t) {
        Map<String, String> now = state().map(State::texts).orElse(Map.of());
        Map<String, String> received = evidence.receipt(t.receiptId());
        boolean initialization = t.kind().equals("ARCHIVE_INITIALIZED");
        Optional<UUID> archive = archive();
        if (received.equals(t.receipt()) && now.equals(t.after()) && (!initialization
                || archive.isPresent() && archive.get().toString().equals(t.receipt().get("archive_id")) && evidence.initializationRecorded(archive.get()))) {
            return Outcome.COMMITTED;
        } else if (received.isEmpty() && now.equals(t.before()) && !evidence.otherReceiptFor(t) && !(initialization && archive.isPresent())) {
            return Outcome.NOT_COMMITTED;
        }
        throw new MaintenanceRefused("Contradictory evidence about " + t.kind() + " of attempt " + t.attemptId() + ": attempted " + t.receipt()
                + " with state " + t.after() + "; found " + received + " with state " + now);
    }

    /** Runs one transition that has a receipt. {@code body} changes what there is to change and says what the receipt is. */
    private void transition(String name, Supplier<Attempted> body) {
        Attempted[] attempted = new Attempted[1];
        transition(name, () -> {
            attempted[0] = body.get();
            insert(attempted[0]);
            host.recordTransition(attempted[0]);
        }, () -> decided(attempted[0]));
    }

    /** Runs one transition until it is decided. It is repeated only when it is established that it did not commit. */
    private void transition(String name, Runnable body, Supplier<Outcome> evidence) {
        for (int i = 0; i < ATTEMPTS; i++) {
            if (attempted(fenced, name, body) || evidence.get() == Outcome.COMMITTED) {
                return;
            }
        }
        throw new MaintenanceRefused(name + " did not commit in " + ATTEMPTS + " attempts");
    }

    /** @return true if the COMMIT was confirmed; false if it was not, and the session that attempted it has ended */
    private boolean attempted(OwnTransactions transactions, String name, Runnable body) {
        try {
            transactions.execute(name, status -> {
                body.run();
                // Last, so that everything attempted is known; nothing takes effect before the COMMIT that follows.
                host.recordAttempt(ownBackend(), name);
                return null;
            });
            return true;
        } catch (OwnTransactions.CommitUnknown e) {
            sessions.confirmEnded(e.backend(), name, e);
            return false;
        }
    }

    // ---- migration (s.7.1, s.7.3) --------------------------------------------------------------------------------------------

    /** The first control migration, with everything before it, brings the state into being: OFFLINE, with its SEED receipt. */
    private UUID seed(Request request) {
        SchemaStatus before = migrator(Map.of()).status();
        Optional<UUID> archive = archive();
        if (request instanceof Transition t) {
            requireVolumeMarkers(t.expectedArchiveId);
            host.configureExpectedArchive(t.expectedArchiveId);
            requireSame("configured Archive ID", t.expectedArchiveId, configuration().expectedArchiveId().orElse(null));
        }
        UUID attempt = UUID.randomUUID();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("gas_attempt_id", attempt.toString());
        UUID receipt = UUID.randomUUID();
        values.put("gas_receipt_id", receipt.toString());
        values.put("gas_installation_id", configuration().installationId());
        values.put("gas_host_id", host.hostId());
        values.put("gas_archive_state", archive.isEmpty() ? "PRISTINE" : "LEGACY_INITIALIZED");
        values.put("gas_archive_id", archive.map(UUID::toString).orElse(""));
        values.put("gas_database_identity", databaseIdentity());
        values.put("gas_start_version", before.currentVersion() == null ? "none" : before.currentVersion());
        values.put("gas_operator", host.operator());
        values.put("gas_freeze_statement", freeze);
        values.put("gas_exclusion_statement", exclusion);
        values.put("gas_checkpoint_statement", statement("checkpoint", host.checkpoint()));
        // What the control migration has to leave, noted before it runs. Each session it may run in is noted when it opens.
        Map<String, String> expected = new TreeMap<>(Map.of("kind", "SEED", "new_mode", "OFFLINE", "final_version", corpus.versionUsing("gas_receipt_id")));
        SEED_COLUMNS.forEach((value, column) -> {
            if (!values.get(value).isEmpty()) {
                expected.put(column, values.get(value));
            }
        });
        Attempted seed = new Attempted(receipt, attempt, "SEED", Map.of(),
                new State("OFFLINE", values.get("gas_installation_id"), values.get("gas_host_id"), attempt, null).texts(), expected, target());
        host.recordTransition(seed);
        migrate(values);
        if (decided(seed) != Outcome.COMMITTED) {
            throw new MaintenanceRefused("The control migration left no SEED receipt");
        }
        return attempt;
    }

    /**
     * Applies what is pending. The history is the evidence: after an unconfirmed end, it is read once every session whose
     * transaction may still be open has ended, and the run is repeated from there.
     */
    private void migrate(Map<String, String> values) {
        boolean interrupted = false;
        String start = migrator(Map.of()).status().currentVersion();
        for (int i = 0; i < ATTEMPTS; i++) {
            if (validatedSchema().isCurrent()) {
                break;
            }
            sessions.requireAlone();
            requireFence();
            statement("checkpoint", host.checkpoint());
            try {
                migrator(values).migrate();
            } catch (SchemaMigrator.MigrationUnresolvedException e) {
                interrupted = true;
                e.connections().forEach(c -> sessions.confirmEnded(sessions.of(c), "a migration", e));
            }
        }
        SchemaStatus after = validatedSchema();
        if (!after.isCurrent()) {
            throw new MaintenanceRefused("The migration did not complete; the schema is " + after.state());
        }
        recordMigrated(!values.isEmpty() ? null : start, interrupted);
    }

    /**
     * The aggregate checkpoint after a run of migrations. It proves none of them; it is written from the validated history.
     *
     * @param start where this run started; null if it started before the control schema, so that all later receipts are its own
     */
    private void recordMigrated(String start, boolean interrupted) {
        State state = state().orElseThrow(() -> new MaintenanceRefused("The schema has no installation state"));
        // Only receipts that follow from the history count, so what they do not account for is a gap in them and not in it.
        requireAgreement(state, archive());
        String last = evidence.accountedVersion();
        String actual = corpus.lastVersion();
        if (last.equals(actual)) {
            return;
        }
        // More than this run applied, or not known to be exactly that: the receipt is written after the fact.
        boolean reconciled = interrupted || start != null && !last.equals(start);
        UUID receipt = UUID.randomUUID();
        transition("MIGRATED to " + actual, () -> receipt(receipt, state.attempt, "MIGRATED").with("start_version", last)
                .with("final_version", actual).with("reconciled", reconciled)
                .with("checkpoint_statement", statement("checkpoint", host.checkpoint())).between(state, state));
    }

    private SchemaMigrator migrator(Map<String, String> values) {
        Map<String, String> hex = new LinkedHashMap<>();
        // Only the seed names values; when it is applied already, they are not used, and an empty attempt could not commit.
        SEED_VALUES.forEach(name -> hex.put(name, HexFormat.of().formatHex(values.getOrDefault(name, "").getBytes(StandardCharsets.UTF_8))));
        return SchemaMigrator.admitted(sessions, corpus, hex);
    }

    private static final List<String> SEED_VALUES = List.of("gas_attempt_id", "gas_receipt_id", "gas_installation_id", "gas_host_id",
            "gas_archive_state", "gas_archive_id", "gas_database_identity", "gas_start_version", "gas_operator", "gas_freeze_statement",
            "gas_exclusion_statement", "gas_checkpoint_statement");

    /** The column of the SEED receipt that each of them ends up in. */
    private static final Map<String, String> SEED_COLUMNS = Map.ofEntries(Map.entry("gas_attempt_id", "attempt_id"),
            Map.entry("gas_receipt_id", "receipt_id"), Map.entry("gas_installation_id", "new_installation_id"), Map.entry("gas_host_id", "new_host_id"),
            Map.entry("gas_archive_state", "archive_state"), Map.entry("gas_archive_id", "archive_id"),
            Map.entry("gas_database_identity", "database_identity"), Map.entry("gas_start_version", "start_version"),
            Map.entry("gas_operator", "operator_principal"), Map.entry("gas_freeze_statement", "freeze_statement"),
            Map.entry("gas_exclusion_statement", "exclusion_statement"), Map.entry("gas_checkpoint_statement", "checkpoint_statement"));

    // ---- bootstrap (s.7.5) ---------------------------------------------------------------------------------------------------

    /** B-4 and B-5. The only place where an Archive ID comes into being, and only in the attempt whose SEED found none. */
    private void initializeArchive(UUID attempt, String name) {
        if (archive().isEmpty()) {
            State from = requireOffline(attempt);
            UUID receipt = UUID.randomUUID();
            transition("ARCHIVE_INITIALIZED of attempt " + attempt, () -> {
                if (!pristine(attempt) || configuration().expectedArchiveId().isPresent()) {
                    throw new MaintenanceRefused("An archive may be created only in the attempt that found none, with none configured");
                }
                change("mode = mode", from, attempt, from.installation, from.host, null);
                ArchiveInstance created = archiveService().initialize(Actor.commandLine(), name);
                return receipt(receipt, attempt, "ARCHIVE_INITIALIZED").with("archive_id", created.archiveId())
                        .with("new_installation_id", from.installation).with("new_host_id", from.host).between(from, from);
            });
        }
        UUID created = archive().orElseThrow();
        // Also for one that an earlier run created: the archive, its receipt and its change history, or a refusal.
        requireAgreement(requireOffline(attempt), Optional.of(created));
        requireSame("Archive ID", created, initializedBy(attempt).orElse(null));
        if (configuration().expectedArchiveId().isEmpty()) {
            host.configureExpectedArchive(created);
        }
        requireSame("configured Archive ID", created, configuration().expectedArchiveId().orElse(null));
    }

    private ArchiveService archiveService() {
        ChangeHistoryRepository history = new ChangeHistoryRepository(sessions);
        return new ArchiveService(new ArchiveInstanceRepository(sessions), new StorageVolumeRepository(sessions),
                new FriendlyIdSeriesRepository(sessions), new ChangeRecorder(history, Clock.systemUTC()), new HistoryService(history),
                Transactions.template(sessions));
    }

    private boolean pristine(UUID attempt) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM gas.maintenance_receipt WHERE attempt_id = :a AND kind = 'SEED' AND archive_state = 'PRISTINE')")
                .param("a", attempt).query(Boolean.class).single();
    }

    /** The Archive ID this attempt created, for the installation and host it is bound to. */
    private Optional<UUID> initializedBy(UUID attempt) {
        return jdbc.sql("""
                SELECT r.archive_id FROM gas.maintenance_receipt r
                  JOIN gas.installation_state s ON s.maintenance_attempt_id = r.attempt_id AND s.installation_id = r.new_installation_id
                                               AND s.host_id = r.new_host_id
                 WHERE r.attempt_id = :a AND r.kind = 'ARCHIVE_INITIALIZED'
                """).param("a", attempt).query(UUID.class).optional();
    }

    private void requireVolumeMarkers(UUID expected) {
        Map<UUID, UUID> markers = host.volumeArchives();
        for (UUID volume : jdbc.sql("SELECT volume_id FROM gas.storage_volume WHERE retired_at IS NULL AND marker_initialized_at IS NOT NULL")
                .query(UUID.class).list()) {
            requireSame("Archive ID in the marker of volume " + volume, expected, markers.get(volume));
        }
    }

    // ---- former owners (s.5.7, s.7.6) -----------------------------------------------------------------------------------------

    /**
     * Releases the tokens of owners that are excluded here and that the runtime may not or cannot reclaim: of a former host, by
     * the statement in this attempt's REBIND receipt; of an ended process of this installation, only if its storage requests are
     * established to be settled. Each is released by its exact value and noted on its operation, whose ordinary recovery then
     * examines everything again. A token of anyone else, or one that cannot be read, refuses READY.
     */
    private void settleTokens(UUID attempt) {
        String thisHost = host.hostId();
        Optional<String> storage = host.storageExclusion();
        List<String> open = new ArrayList<>();
        for (UUID operation : jdbc.sql("SELECT operation_id FROM gas.file_operation WHERE NOT (" + OwnerToken.IS_FREE + ") ORDER BY operation_id")
                .query(UUID.class).list()) {
            OwnerToken token;
            try {
                token = OwnerToken.recordedOn(jdbc, operation).orElseThrow();
            } catch (IllegalArgumentException e) {
                open.add("operation " + operation + " has a token that cannot be attributed: " + e.getMessage());
                continue;
            }
            Optional<String> grounds = token.host().equals(thisHost) ? storage
                    : jdbc.sql("SELECT former_host_statement FROM gas.maintenance_receipt WHERE attempt_id = :a AND kind = 'REBIND' AND old_host_id = :h")
                            .param("a", attempt).param("h", token.host()).query(String.class).optional();
            if (grounds.isPresent()) {
                release(attempt, operation, token, grounds.get());
            } else if (!token.host().equals(thisHost)) {
                open.add("operation " + operation + " is owned by a process of another host, whose exclusion this attempt did not record");
            }
            // Otherwise it stays: the runtime decides under T-6, and refuses what it cannot establish.
        }
        refuseIfAny("Operations are still owned", open);
    }

    private void release(UUID attempt, UUID operation, OwnerToken token, String grounds) {
        String detail = "EFFECT_OWNER_RELEASED_OFFLINE: attempt " + attempt + ", from instance " + token.instance() + ", interval "
                + token.interval() + " (" + token.processId() + "); " + grounds;
        transition("the release of operation " + operation, () -> {
            requireOffline(attempt);
            if (token.bind(jdbc.sql("UPDATE gas.file_operation SET " + OwnerToken.SET_FREE + " WHERE operation_id = :op AND " + OwnerToken.IS_THIS))
                    .param("op", operation).update() != 1) {
                throw new MaintenanceRefused("The token of operation " + operation + " has changed");
            }
            jdbc.sql("""
                    INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail)
                    SELECT o.operation_id, 1 + coalesce((SELECT max(seq) FROM gas.file_operation_event e WHERE e.operation_id = o.operation_id), 0),
                           o.state, o.state, left(:detail, 4000) FROM gas.file_operation o WHERE o.operation_id = :op
                    """).param("op", operation).param("detail", detail).update();
        }, () -> {
            Optional<OwnerToken> now = OwnerToken.recordedOn(jdbc, operation);
            boolean noted = jdbc.sql("SELECT EXISTS (SELECT 1 FROM gas.file_operation_event WHERE operation_id = :op AND detail = left(:detail, 4000))")
                    .param("op", operation).param("detail", detail).query(Boolean.class).single();
            if (now.isEmpty() && noted) {
                return Outcome.COMMITTED;
            } else if (now.equals(Optional.of(token)) && !noted) {
                return Outcome.NOT_COMMITTED;
            }
            throw new MaintenanceRefused("Contradictory evidence about the release of operation " + operation + ": token " + now
                    + ", event " + (noted ? "present" : "absent"));
        });
    }

    // ---- validation and reopening (s.6.5, s.7.2) ---------------------------------------------------------------------------------

    private void applyGrants() {
        if (!grants.privilegeProblems().isEmpty()) {
            transition("granting the adopted privileges", grants::grant,
                    () -> grants.privilegeProblems().isEmpty() ? Outcome.COMMITTED : Outcome.NOT_COMMITTED);
        }
    }

    /** X-1. Read only. Any problem refuses READY; none can be waived. */
    private String validate(UUID attempt) {
        State state = requireOffline(attempt);
        MaintenanceHost.Configuration configured = configuration();
        List<String> problems = new ArrayList<>(new PostMigrationValidator(sessions, migrator(Map.of())).validate());
        grants.privilegeProblems().forEach(p -> problems.add("Privileges: " + p));
        evidence.problems(state.texts(), archive(), host::recordedTransition).forEach(p -> problems.add("Maintenance receipts: " + p));
        if (grants.loginAllowed()) {
            problems.add("The runtime role is open");
        }
        if (!state.installation.equals(configured.installationId()) || !state.host.equals(host.hostId())) {
            problems.add("The installation is bound to another installation ID or host");
        }
        Optional<UUID> archive = archive();
        if (archive.isEmpty() || !archive.equals(configured.expectedArchiveId())) {
            problems.add("The Archive ID is " + archive + ", the configured one " + configured.expectedArchiveId());
        }
        host.volumeArchives().forEach((volume, marked) -> {
            if (!archive.equals(Optional.of(marked))) {
                problems.add("The marker of volume " + volume + " names archive " + marked);
            }
        });
        HistoricalDateIntegrity.check(new HistoricalDateRepository(sessions).all())
                .forEach(f -> problems.add("Historical date " + f.historicalDateId() + ": " + f.problem()));
        TransactionTemplate snapshot = Transactions.template(sessions);
        snapshot.setReadOnly(true);
        snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        HistoricalAdmission.Result admission = snapshot.execute(s -> HistoricalAdmission.examine(jdbc));
        admission.findings().forEach(f -> problems.add("Historical admission: " + f.kind() + " " + f.subject() + ": " + f.detail()));
        long owned = jdbc.sql("SELECT count(*) FROM gas.file_operation WHERE NOT (" + OwnerToken.IS_FREE + ")").query(Long.class).single();
        String report = String.join("\n", "Validation of attempt " + attempt, "database " + databaseIdentity(),
                "installation " + state.installation + " on host " + state.host, "archive " + archive.map(UUID::toString).orElse("none"),
                "target " + target(), "classified " + admission.rows(), "operations still owned by a process of this host: " + owned,
                "exclusion: " + exclusion, problems.isEmpty() ? "no problem" : "problems:\n" + String.join("\n", problems), "");
        if (!problems.isEmpty()) {
            host.keepReport(report, MigrationCorpus.sha256(report.getBytes(StandardCharsets.UTF_8)));
            throw new MaintenanceRefused("The installation stays OFFLINE:\n" + String.join("\n", problems));
        }
        return report;
    }

    /**
     * Completes X-3 if it was interrupted (s.6.6): only the exit that this host noted for exactly the READY receipt the database
     * has, and only by the target it was validated for. The validation is not repeated, READY is not written again, and an action
     * that is noted as done is not repeated if its result is observed to be still there. In every other case, complete
     * maintenance is needed: whoever changed a result meanwhile, it is not put back here.
     */
    public void reopen() {
        host.holdRecord();
        completeExit();
    }

    private void completeExit() {
        requireReopenable();
        if (!validatedSchema().isCurrent()) {
            throw new MaintenanceRefused("The schema is not that of this tool");
        }
        reopening(Reopening.ARTIFACTS, host::installLaunchArtifacts);
        reopening(Reopening.CREDENTIAL, host::configureRuntimeCredential);
        reopening(Reopening.LOGIN, this::openRuntimeRole);
        requireReopenable();
        host.unfreeze();
        host.closeExit();
    }

    private void reopening(Reopening action, Runnable effect) {
        if (!requireReopenable().done().contains(action)) {
            effect.run();
            host.reopened(action);
        }
    }

    private void openRuntimeRole() {
        for (int i = 0; i < ATTEMPTS && !grants.loginAllowed(); i++) {
            attempted(unfenced, "opening the runtime role", () -> {
                requireNotReopenedMeanwhile();
                // The row stays as it is until this commits, so no maintenance can have gone OFFLINE meanwhile.
                jdbc.sql("SELECT 1 FROM gas.installation_state FOR SHARE").query(Integer.class).single();
                requireReopenable();
                grants.allowLogin(true);
            });
        }
        if (!grants.loginAllowed()) {
            throw new MaintenanceRefused("The runtime role could not be opened");
        }
    }

    /** The pending exit, if it is that of the validated state which is there now, for this target, configuration and host. */
    private MaintenanceHost.Exit requireReopenable() {
        State s = state().orElseThrow(() -> new MaintenanceRefused("There is no installation state"));
        MaintenanceHost.Configuration c = configuration();
        MaintenanceHost.Exit exit = host.pendingExit().orElse(null);
        List<String> problems = new ArrayList<>();
        if (exit == null) {
            problems.add("no exit is pending on this host");
        } else {
            if (!exit.ready().kind().equals("READY") || !s.texts().equals(exit.ready().after())
                    || !evidence.receipt(exit.ready().receiptId()).equals(exit.ready().receipt())) {
                problems.add("the pending exit is of another READY transition than the state found, or of one that did not commit");
            }
            if (!exit.ready().target().equals(target())) {
                problems.add("the pending exit is to " + exit.ready().target() + ", this tool and database are " + target());
            }
        }
        if (!s.ready() || !s.installation.equals(c.installationId()) || !s.host.equals(host.hostId()) || !archive().equals(c.expectedArchiveId())) {
            problems.add("the state is " + s);
        }
        refuseIfAny("The installation is not READY by a validated exit that is still to be completed for this configuration, host and target;"
                + " complete maintenance is needed", problems);
        requireAgreement(s, archive());
        refuseIfAny("The roles or privileges are not those adopted", grants.privilegeProblems());
        requireResults(exit.done());
        return exit;
    }

    /**
     * s.6.6: a note that an action was done says nothing about now. Everything the next action relies on is observed again, before
     * each of them and, for the opening of the role, in the transaction that opens it.
     */
    private void requireResults(Set<Reopening> done) {
        List<String> problems = new ArrayList<>();
        for (Reopening action : Reopening.values()) {
            if (!done.contains(action)) {
                // They are done in their order, so nothing later can have been noted.
                done.stream().filter(later -> later.compareTo(action) > 0).forEach(later -> problems.add(later + " is noted as done, but not " + action));
                continue;
            }
            switch (action) {
                case ARTIFACTS -> host.launchArtifactsProblem().ifPresent(p -> problems.add("the launch artifacts: " + p));
                case CREDENTIAL -> host.runtimeCredentialProblem().ifPresent(p -> problems.add("the runtime credential: " + p));
                case LOGIN -> {
                    if (!grants.loginAllowed()) {
                        problems.add("the runtime role was closed again");
                    }
                }
            }
        }
        if (!done.contains(Reopening.LOGIN)) {
            // Afterwards the last action may have begun, and the units may be in either state.
            host.freezeProblem().ifPresent(p -> problems.add("the freeze: " + p));
            if (!done.contains(Reopening.CREDENTIAL) && grants.loginAllowed()) {
                problems.add("the runtime role is open, although this exit had not come to that");
            }
        }
        refuseIfAny("What this exit had done is no longer established; repeat the maintenance", problems);
    }

    // ---- helpers -----------------------------------------------------------------------------------------------------------------

    private State requireOffline(UUID attempt) {
        return state().filter(s -> !s.ready() && s.attempt.equals(attempt))
                .orElseThrow(() -> new MaintenanceRefused("The installation is not OFFLINE in attempt " + attempt));
    }

    private void requireFence() {
        host.fenceProblem().ifPresent(p -> {
            throw new MaintenanceRefused("This process does not hold the exclusive installation fence: " + p);
        });
    }

    private Optional<State> state() {
        if (!exists("installation_state")) {
            return Optional.empty();
        }
        return Optional.of(jdbc.sql("SELECT mode, installation_id, host_id, maintenance_attempt_id, encode(ready_report_digest, 'hex') FROM gas.installation_state")
                .query((rs, n) -> new State(rs.getString(1), rs.getString(2), rs.getString(3), rs.getObject(4, UUID.class), rs.getString(5)))
                .optional().orElseThrow(() -> new MaintenanceRefused("The control schema has no installation state")));
    }

    private boolean rebound(UUID attempt, Rebind r) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM gas.maintenance_receipt WHERE attempt_id = :a AND kind = 'REBIND' AND old_installation_id = :oi
                                  AND old_host_id = :oh AND new_installation_id = :ni AND new_host_id = :nh)
                """).param("a", attempt).param("oi", r.formerInstallationId).param("oh", r.formerHostId)
                .param("ni", configuration().installationId()).param("nh", host.hostId()).query(Boolean.class).single();
    }

    private Optional<UUID> archive() {
        return exists("archive_instance") ? jdbc.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).optional() : Optional.empty();
    }

    private boolean exists(String table) {
        return jdbc.sql("SELECT to_regclass(:t) IS NOT NULL").param("t", "gas." + table).query(Boolean.class).single();
    }

    /**
     * What an exit is valid for (s.10.2). The OID tells a database that was restored under its old name from the one that was
     * validated.
     */
    private Map<String, String> target() {
        return new TreeMap<>(Map.of("schema", corpus.lastVersion(), "migrations", corpus.digest(), "executable", statement("executable", host.executable()),
                "database", databaseIdentity() + "/" + jdbc.sql("SELECT oid::text FROM pg_database WHERE datname = current_database()").query(String.class).single()));
    }

    private String databaseIdentity() {
        return jdbc.sql("SELECT current_database() || '@' || system_identifier FROM pg_control_system()").query(String.class).single();
    }

    private BackendId ownBackend() {
        return jdbc.sql("SELECT pid, backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()")
                .query((rs, n) -> new BackendId(rs.getInt(1), rs.getObject(2, OffsetDateTime.class).toInstant())).single();
    }

    private MaintenanceHost.Configuration configuration() {
        MaintenanceHost.Configuration c = host.configuration();
        statement("installation ID", c.installationId());
        return c;
    }

    private static String statement(String what, String text) {
        if (text == null || text.isBlank()) {
            throw new MaintenanceRefused("There is no " + what + " statement");
        }
        return text;
    }

    private static void requireSame(String what, UUID expected, UUID actual) {
        if (!expected.equals(actual)) {
            throw new MaintenanceRefused("The " + what + " is " + actual + ", not the expected " + expected);
        }
    }

    private static void refuseIfAny(String what, List<String> problems) {
        if (!problems.isEmpty()) {
            throw new MaintenanceRefused(what + ": " + String.join("; ", problems));
        }
    }

    private void insert(Attempted t) {
        List<String> values = new ArrayList<>();
        List<String> columns = List.copyOf(t.receipt().keySet());
        for (String c : columns) {
            values.add(switch (c) {
                case "receipt_id", "attempt_id", "old_attempt_id", "archive_id" -> "CAST(:" + c + " AS uuid)";
                case "ready_report_digest" -> "decode(:" + c + ", 'hex')";
                case "reconciled" -> "CAST(:" + c + " AS boolean)";
                default -> ":" + c;
            });
        }
        var sql = jdbc.sql("INSERT INTO gas.maintenance_receipt (" + String.join(", ", columns) + ") VALUES (" + String.join(", ", values) + ")");
        for (String c : columns) {
            sql = sql.param(c, t.receipt().get(c));
        }
        sql.update();
    }

    private Receipt receipt(UUID id, UUID attempt, String kind) {
        return new Receipt(id, attempt, kind);
    }

    private final class Receipt {
        private final Map<String, Object> fields = new LinkedHashMap<>();

        private Receipt(UUID id, UUID attempt, String kind) {
            with("receipt_id", id).with("attempt_id", attempt).with("kind", kind).with("database_identity", databaseIdentity())
                    .with("operator_principal", host.operator());
            archive().ifPresent(a -> with("archive_id", a));
        }

        private Receipt with(String column, Object value) {
            fields.put(column, value);
            return this;
        }

        private Attempted between(State before, State after) {
            return new Attempted((UUID) fields.get("receipt_id"), (UUID) fields.get("attempt_id"), (String) fields.get("kind"), before.texts(),
                    after.texts(), MaintenanceEvidence.texts(fields), target());
        }
    }
}
