package org.genealogyarchive.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.flywaydb.core.api.output.MigrateResult;
import org.flywaydb.core.api.output.ValidateResult;
import org.genealogyarchive.data.DataSources;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Explicit, sequential, versioned schema migration (BUILD-SPEC s.56, UP-004/UP-005).
 * <p>
 * Migrations are plain SQL files {@code db/migration/V####__description.sql}. Each runs in its own
 * PostgreSQL transaction together with its history row, so a failing migration leaves the schema exactly
 * as it was before that migration, and none is applied without being recorded (GAS-P4-037). Applied
 * migrations are checksummed; an edited, missing or unknown migration is reported, never silently
 * accepted. Migration is invoked deliberately by the {@code migrate} command; the web application and
 * worker never migrate on startup.
 * <p>
 * If a migration transaction can be neither committed nor rolled back with certainty, the run stops
 * with {@link MigrationUnresolvedException} and is not repeated ({@link MigrationConnections}).
 * <p>
 * Destructive or consequential migrations in later phases must be preceded by a recoverable
 * pre-upgrade backup (BUILD-SPEC s.56); the backup mechanism itself is Phase 8.
 */
public final class SchemaMigrator {

    public static final String DEFAULT_LOCATION = "classpath:db/migration";
    public static final String HISTORY_TABLE = "flyway_schema_history";

    /** Flyway's supported single-connection path: a session advisory lock instead of a second, locking transaction (D-2). */
    private static final Map<String, String> SINGLE_CONNECTION = Map.of("flyway.postgresql.transactional.lock", "false");

    private static final String[] NEVER_IGNORED = {};

    private final DataSource dataSource;
    private final String targetVersion;
    private final String[] locations;
    /** Not null: only these authenticated files are used, with these values. */
    private final MigrationCorpus corpus;
    private final Map<String, String> values;
    /** For inspection only; every migration run has its own. */
    private final Flyway flyway;
    private boolean unresolved;

    public SchemaMigrator(DataSource dataSource) {
        this(dataSource, DEFAULT_LOCATION);
    }

    /** Additional locations are used by tests only (for example deliberately failing migrations). */
    public SchemaMigrator(DataSource dataSource, String... locations) {
        this(null, dataSource, null, Map.of(), locations);
    }

    /**
     * A migrator that applies migrations only up to {@code targetVersion}. Used to reproduce an
     * earlier accepted schema state (for example Phase 0 = version 0001) when testing upgrades.
     */
    public static SchemaMigrator upTo(DataSource dataSource, String targetVersion) {
        return new SchemaMigrator(targetVersion, dataSource, null, Map.of(), DEFAULT_LOCATION);
    }

    /**
     * A migrator for the offline maintenance boundary (contract s.7.1): it reads no location, only the admitted corpus.
     *
     * @param values exactly the values the corpus names, as hexadecimal text; needed by {@link #migrate} only while the
     *               migration that uses them is pending
     */
    public static SchemaMigrator admitted(DataSource dataSource, MigrationCorpus corpus, Map<String, String> values) {
        corpus.requireValues(values);
        return new SchemaMigrator(null, dataSource, corpus, Map.copyOf(values), DEFAULT_LOCATION);
    }

    private SchemaMigrator(String targetVersion, DataSource dataSource, MigrationCorpus corpus, Map<String, String> values,
                           String... locations) {
        this.dataSource = dataSource;
        this.targetVersion = targetVersion;
        this.locations = locations;
        this.corpus = corpus;
        this.values = values;
        this.flyway = configure(dataSource, NEVER_IGNORED);
    }

    private Flyway configure(DataSource connections, String... ignored) {
        var configuration = Flyway.configure();
        if (targetVersion != null) {
            configuration = configuration.target(targetVersion);
        }
        if (corpus != null) {
            configuration = configuration.resourceProvider(corpus.resources()).javaMigrationClassProvider(List::of)
                    .skipDefaultCallbacks(true).placeholders(values);
        }
        return configuration
                .dataSource(connections)
                .configuration(SINGLE_CONNECTION)
                .schemas(DataSources.APPLICATION_SCHEMA)
                .defaultSchema(DataSources.APPLICATION_SCHEMA)
                .createSchemas(true)
                .table(HISTORY_TABLE)
                .locations(locations)
                .failOnMissingLocations(true)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                // Never ignore unknown ("future"), missing or failed migrations: report them.
                .ignoreMigrationPatterns(ignored)
                .outOfOrder(false)
                .baselineOnMigrate(false)
                .cleanDisabled(true)
                .load();
    }

    /**
     * Applies all pending migrations in order.
     *
     * @throws MigrationUnresolvedException if it is not established whether a transaction took effect; this migrator
     *                                      then refuses to migrate again
     */
    public MigrationReport migrate() {
        if (unresolved) {
            throw new MigrationUnresolvedException(null, List.of());
        }
        SchemaStatus before = status();
        if (before.state() == SchemaStatus.State.AHEAD
                || before.state() == SchemaStatus.State.FAILED
                || before.state() == SchemaStatus.State.INVALID) {
            throw new MigrationRefusedException(before);
        }
        MigrateResult result = run();
        return new MigrationReport(
                before.currentVersion(),
                result.targetSchemaVersion != null ? result.targetSchemaVersion : before.currentVersion(),
                result.migrationsExecuted);
    }

    private MigrateResult run() {
        try (MigrationConnections connections = new MigrationConnections(dataSource)) {
            MigrateResult result = null;
            Throwable failure = null;
            try {
                result = configure(connections, NEVER_IGNORED).migrate();
            } catch (RuntimeException | Error e) {
                failure = e;
            }
            // Flyway only logs some of these failures, so the connections decide, not what Flyway reports.
            Throwable end = connections.unresolved().orElse(null);
            if (end != null) {
                unresolved = true;
                MigrationUnresolvedException stopped = new MigrationUnresolvedException(end, connections.undecided());
                if (failure != null) {
                    stopped.addSuppressed(failure);
                }
                throw stopped;
            }
            if (failure instanceof Error e) {
                throw e;
            } else if (failure != null) {
                throw (RuntimeException) failure;
            }
            return result;
        }
    }

    /** Inspects the database without changing it. */
    public SchemaStatus status() {
        MigrationInfoService info = flyway.info();
        MigrationInfo current = info.current();
        String currentVersion = current != null && current.getVersion() != null ? current.getVersion().getVersion() : null;

        List<String> pending = Arrays.stream(info.pending())
                .map(m -> m.getVersion() != null ? m.getVersion().getVersion() : m.getDescription())
                .toList();
        List<MigrationInfo> applied = Arrays.asList(info.applied());

        List<String> failed = new ArrayList<>();
        List<String> future = new ArrayList<>();
        for (MigrationInfo m : info.all()) {
            MigrationState state = m.getState();
            if (state.isFailed()) {
                failed.add(describe(m));
            }
            if (state == MigrationState.FUTURE_SUCCESS || state == MigrationState.FUTURE_FAILED) {
                future.add(describe(m));
            }
        }

        if (!failed.isEmpty()) {
            return SchemaStatus.of(SchemaStatus.State.FAILED, currentVersion, pending,
                    "A schema migration previously failed: " + String.join(", ", failed)
                            + ". Restore the pre-upgrade backup or repair deliberately before continuing.");
        }
        if (!future.isEmpty()) {
            return SchemaStatus.of(SchemaStatus.State.AHEAD, currentVersion, pending,
                    "The database contains migrations unknown to this application build (" + String.join(", ", future)
                            + "). It was upgraded by a newer version; do not run this older version against it.");
        }
        if (applied.isEmpty()) {
            return SchemaStatus.of(SchemaStatus.State.NOT_INITIALIZED, null, pending,
                    "The database has not been initialised. Run the 'migrate' command.");
        }
        if (!pending.isEmpty()) {
            return SchemaStatus.of(SchemaStatus.State.BEHIND, currentVersion, pending,
                    "The database schema is at version " + currentVersion + "; this build requires "
                            + pending.get(pending.size() - 1) + ". Run the 'migrate' command.");
        }
        ValidateResult validation = flyway.validateWithResult();
        if (!validation.validationSuccessful) {
            return new SchemaStatus(SchemaStatus.State.INVALID, currentVersion, pending,
                    List.of("Applied migrations do not match this build: " + validation.getAllErrorMessages()));
        }
        return SchemaStatus.of(SchemaStatus.State.CURRENT, currentVersion, pending,
                "Schema is current at version " + currentVersion + ".");
    }

    /**
     * As {@link #status}, but a schema that is BEHIND is reported so only if what was applied is exactly the beginning of this
     * build's migrations, in their order and with their checksums (contract s.7.1 E-1, E-2). {@link #status} itself reports
     * BEHIND without having validated anything. Changes nothing.
     */
    public SchemaStatus validatedStatus() {
        SchemaStatus status = status();
        if (status.state() != SchemaStatus.State.BEHIND && status.state() != SchemaStatus.State.CURRENT) {
            return status;
        }
        List<String> problems = new ArrayList<>();
        MigrationInfo[] all = flyway.info().all();
        List<String> known = Arrays.stream(all).filter(m -> m.getVersion() != null).map(MigrationInfo::getVersion).distinct().sorted()
                .map(v -> v.getVersion()).toList();
        // Flyway's own entry for creating the schema comes first and has no version.
        List<String> recorded = Arrays.stream(all).filter(m -> m.getInstalledRank() != null && !(m.getType().isSynthetic()
                        && m.getVersion() == null && m.getInstalledRank() == 0))
                .sorted(Comparator.comparing(MigrationInfo::getInstalledRank))
                .map(m -> m.getVersion() == null || m.getType().isSynthetic() ? m.getType() + " " + m.getDescription() : m.getVersion().getVersion())
                .toList();
        if (recorded.size() > known.size() || !recorded.equals(known.subList(0, recorded.size()))) {
            problems.add("The applied migrations are not, in order, the first ones of this build: " + recorded);
        }
        ValidateResult applied = configure(dataSource, "*:pending").validateWithResult();
        if (!applied.validationSuccessful) {
            problems.add("Applied migrations do not match this build: " + applied.getAllErrorMessages());
        }
        return problems.isEmpty() ? status
                : new SchemaStatus(SchemaStatus.State.INVALID, status.currentVersion(), status.pendingVersions(), problems);
    }

    private static String describe(MigrationInfo m) {
        return (m.getVersion() != null ? "V" + m.getVersion().getVersion() : "R") + " " + m.getDescription();
    }

    /** Summary of a successful migrate run. */
    public record MigrationReport(String fromVersion, String toVersion, int migrationsApplied) {
    }

    /** Migration was refused because the current state must be resolved by an administrator first. */
    public static final class MigrationRefusedException extends RuntimeException {
        private final SchemaStatus status;

        public MigrationRefusedException(SchemaStatus status) {
            super("Migration refused (" + status.state() + "): " + String.join(" ", status.messages()));
            this.status = status;
        }

        public SchemaStatus status() {
            return status;
        }
    }

    /** A migration transaction could not be ended with certainty. Nothing further was attempted. */
    public static final class MigrationUnresolvedException extends RuntimeException {
        private final transient List<Connection> connections;

        /** Those whose sessions must be shown to have ended before the history says what was committed; closed, only for identification. */
        public List<Connection> connections() {
            return connections;
        }

        private MigrationUnresolvedException(Throwable cause, List<Connection> connections) {
            super("It is not established whether the last migration transaction took effect. The migration has stopped and "
                    + "was not repeated.", cause);
            this.connections = connections;
        }
    }
}
