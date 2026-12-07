package gateb.db;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.flywaydb.core.api.output.ValidateResult;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.migration.SchemaMigrator;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * TEST-ONLY Flyway configuration for Gate B scratch databases (D4-37 AU-3; feasibility branch only).
 * <p>
 * The authentic accepted chain ({@code classpath:db/migration}, V0001…V0025) plus the test-only location
 * {@code gateb/sql/migration} (V9001 token columns; V9002 {@code installation_state} and the OD-5 dedicated-table
 * stand-in, whose SEED is the contract §7.5 B-3 control migration). Settings mirror {@link SchemaMigrator}: one
 * transaction per migration, validate on migrate, no out-of-order, no baseline, clean disabled. D4-40 FP-03: the
 * single-connection configuration (D-2) is the default, behind the managed-transaction admission gate. The test-only range
 * V9xxx cannot collide with production versions, and the location is never on the production classpath.
 * <p>
 * V9002 takes its seed values from placeholders. The production migrations contain no {@code ${…}} sequence (checked
 * 2026-11-27), so enabling placeholder replacement does not alter them.
 */
public final class GatebFlyway {

    /** Seed values for the control migration (contract §7.5 B-3, §9.2 SEED). */
    public record Seed(UUID installationId, String hostId, UUID attemptId, UUID seedReceiptId, String recordedStatements) {
    }

    private GatebFlyway() {
    }

    public static Path testOnlyLocation(Path repositoryRoot) {
        Path p = repositoryRoot.resolve("gateb").resolve("sql").resolve("migration").toAbsolutePath().normalize();
        if (!Files.isDirectory(p)) {
            throw new IllegalStateException("test-only migration location not found: " + p);
        }
        return p;
    }

    /**
     * D4-40 FP-03 (owner approval D-2): SINGLE_CONNECTION is the ADOPTED feasibility-branch configuration
     * ({@code flyway.postgresql.transactional.lock=false}: Flyway 12.4.0's {@code PostgreSQLDatabase.useSingleConnection()}
     * returns true, {@code Database.getMigrationConnection()} is the main connection, the lock is a session advisory
     * lock, and each migration and its history row are written in one {@code ExecutionTemplate} transaction on that
     * connection), with the managed-transaction admission gate of {@link #admission}. BASELINE (Flyway defaults:
     * transactional lock, history row on a second connection in a separate transaction; GAS-GB-PREP-010) remains
     * selectable only as a labelled diagnostic ({@code GATEB_FLYWAY_MODE=baseline-diagnostic} or {@link #mode(Mode)}).
     */
    public enum Mode { BASELINE, SINGLE_CONNECTION }

    private static volatile Mode mode = "baseline-diagnostic".equals(System.getenv("GATEB_FLYWAY_MODE"))
            ? Mode.BASELINE : Mode.SINGLE_CONNECTION;

    /** Approved locations: the authentic chain and the gateb test-only directories (no other location is admitted). */
    private static final java.util.regex.Pattern VERSIONED_SQL = java.util.regex.Pattern.compile("V[0-9]+(_[0-9]+)*__[A-Za-z0-9_]+\\.sql");

    public static Mode mode() {
        return mode;
    }

    public static void mode(Mode m) {
        mode = m;
    }

    /**
     * @param target the highest version to apply, or null for all (Proof 1 (e) and (n) stop at intermediate versions)
     */
    public static Flyway configure(DataSource dataSource, Path repositoryRoot, Seed seed, String target) {
        return configure(dataSource, repositoryRoot, seed, target, new String[0], List.of());
    }

    /** As above, with additional TEST-ONLY locations (Proof 1 (e) and (n): {@link #proof1eLocation}). */
    public static Flyway configure(DataSource dataSource, Path repositoryRoot, Seed seed, String target, List<Path> extra) {
        return configure(dataSource, repositoryRoot, seed, target, new String[0], extra);
    }

    /** The 3-step chain V9003..V9005 used only by Proof 1 (e) and (n) scratch databases. */
    public static Path proof1eLocation(Path repositoryRoot) {
        return repositoryRoot.resolve("gateb").resolve("sql").resolve("migration-proof1e").toAbsolutePath().normalize();
    }

    private static Flyway configure(DataSource dataSource, Path repositoryRoot, Seed seed, String target,
                                    String[] ignorePatterns, List<Path> extra) {
        List<String> locations = new ArrayList<>(List.of(SchemaMigrator.DEFAULT_LOCATION, "filesystem:" + testOnlyLocation(repositoryRoot)));
        extra.forEach(x -> locations.add("filesystem:" + x));
        var c = Flyway.configure();
        if (mode == Mode.SINGLE_CONNECTION) {
            // D-2 configuration; SQL callback scripts in the locations are never run (skipDefaultCallbacks); the only
            // callback is the transaction-boundary guard; no mixed or grouped transactions.
            c = c.configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                    .callbacks(new TransactionBoundaryGuard())
                    .skipDefaultCallbacks(true)
                    .mixed(false)
                    .group(false);
        }
        c = c
                .dataSource(dataSource)
                .schemas(DataSources.APPLICATION_SCHEMA)
                .defaultSchema(DataSources.APPLICATION_SCHEMA)
                .createSchemas(true)
                .table(SchemaMigrator.HISTORY_TABLE)
                .locations(locations.toArray(String[]::new))
                .failOnMissingLocations(true)
                .validateMigrationNaming(true)
                .validateOnMigrate(true)
                .ignoreMigrationPatterns(ignorePatterns)
                .outOfOrder(false)
                .baselineOnMigrate(false)
                .cleanDisabled(true)
                .placeholderReplacement(true)
                .placeholders(Map.of(
                        "gateb_installation_id", seed.installationId().toString(),
                        "gateb_host_id", sqlText(seed.hostId()),
                        "gateb_attempt_id", seed.attemptId().toString(),
                        "gateb_seed_receipt_id", seed.seedReceiptId().toString(),
                        "gateb_recorded_statements", sqlText(seed.recordedStatements())));
        if (target != null) {
            c = c.target(target);
        }
        return c.load();
    }

    public static MigrateResult migrate(DataSource dataSource, Path repositoryRoot, Seed seed, String target) {
        return migrate(configure(dataSource, repositoryRoot, seed, target));
    }

    public static MigrateResult migrate(DataSource dataSource, Path repositoryRoot, Seed seed, String target, List<Path> extra) {
        return migrate(configure(dataSource, repositoryRoot, seed, target, extra));
    }

    /**
     * CW-2 candidate: before anything is applied, refuse when a pending migration cannot run inside a transaction (for
     * example {@code CREATE INDEX CONCURRENTLY}): its effects and its history row could not share one commit (E-5).
     */
    private static MigrateResult migrate(Flyway f) {
        if (mode == Mode.SINGLE_CONNECTION) {
            List<String> refused = admission(f);
            if (!refused.isEmpty()) {
                throw new org.flywaydb.core.api.FlywayException("TEST-ONLY D4-40 FP-03 admission: refusing to migrate; nothing "
                        + "applied: " + refused);
            }
            List<String> nonTx = new ArrayList<>();
            for (var m : f.info().pending()) {
                if (m instanceof org.flywaydb.core.internal.info.MigrationInfoImpl impl && !impl.canExecuteInTransaction()) {
                    nonTx.add(m.getVersion() + " " + m.getDescription());
                } else if (!(m instanceof org.flywaydb.core.internal.info.MigrationInfoImpl)) {
                    nonTx.add(m.getVersion() + " (transactionality not determinable)");
                }
            }
            if (!nonTx.isEmpty()) {
                throw new org.flywaydb.core.api.FlywayException("TEST-ONLY CW-2: refusing to migrate: pending migration(s) "
                        + nonTx + " cannot run inside a transaction with their history row (E-5); nothing applied");
            }
        }
        return f.migrate();
    }

    /**
     * D4-40 FP-03 managed-transaction admission (GB-IR-02, E-5), evaluated before anything is applied. Refuses:
     * <ul>
     *   <li>a configuration other than the adopted one: transactional lock not false, mixed or grouped transactions,
     *       {@code executeInTransaction=false}, SQL callbacks not skipped, any callback other than the guard;</li>
     *   <li>a location other than the authentic chain and the gateb test-only directories, and any file in a filesystem
     *       location that is not a versioned SQL migration (repeatable, undo, callback or {@code .conf} files);</li>
     *   <li>a resolved migration that is not a versioned SQL migration (Java/JDBC, script, repeatable);</li>
     *   <li>a script that {@link gateb.db.MigrationScriptScanner} refuses (transaction control, non-transactional
     *       statements, Flyway directives), for every resolved migration, applied or pending.</li>
     * </ul>
     */
    public static List<String> admission(Flyway f) {
        List<String> problems = new ArrayList<>();
        var cfg = f.getConfiguration();
        try {
            var pg = cfg.getPluginRegister().getPlugin(org.flywaydb.database.postgresql.PostgreSQLConfigurationExtension.class);
            if (pg == null || pg.isTransactionalLock()) {
                problems.add("flyway.postgresql.transactional.lock is not false");
            }
        } catch (RuntimeException e) {
            problems.add("PostgreSQL configuration extension unreadable: " + e.getClass().getSimpleName());
        }
        if (cfg.isMixed() || cfg.isGroup() || !cfg.isExecuteInTransaction()) {
            problems.add("mixed=" + cfg.isMixed() + " group=" + cfg.isGroup() + " executeInTransaction=" + cfg.isExecuteInTransaction());
        }
        if (!cfg.isSkipDefaultCallbacks()) {
            problems.add("SQL callback scripts are not skipped");
        }
        var cbs = cfg.getCallbacks();
        if (cbs.length != 1 || !(cbs[0] instanceof TransactionBoundaryGuard)) {
            problems.add("callbacks other than the transaction-boundary guard: " + java.util.Arrays.toString(cbs));
        }
        for (var loc : cfg.getLocations()) {
            String d = loc.getDescriptor();
            if (d.equals(SchemaMigrator.DEFAULT_LOCATION)) {
                continue;
            }
            if (!d.startsWith("filesystem:") || !java.nio.file.Path.of(d.substring("filesystem:".length())).getParent()
                    .getFileName().toString().equals("sql")) {
                problems.add("location not admitted: " + d);
                continue;
            }
            try (var st = Files.list(Path.of(d.substring("filesystem:".length())))) {
                for (Path file : st.toList()) {
                    if (!Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                            || !VERSIONED_SQL.matcher(file.getFileName().toString()).matches()) {
                        problems.add("not a versioned SQL migration in an admitted location: " + file);
                    }
                }
            } catch (java.io.IOException e) {
                problems.add("location unreadable: " + d);
            }
        }
        for (var m : f.info().all()) {
            // sd-20261207-24: Flyway's own schema-creation marker (type SCHEMA, no version, no script) is not a migration.
            if (m.getType() == org.flywaydb.core.api.CoreMigrationType.SCHEMA) {
                continue;
            }
            String id = m.getVersion() + " " + m.getScript();
            if (m.getType() != org.flywaydb.core.api.CoreMigrationType.SQL || m.getVersion() == null) {
                problems.add("not a versioned SQL migration: " + id + " (" + m.getType() + ")");
                continue;
            }
            String text = scriptText(m);
            if (text == null) {
                problems.add("script unreadable for admission: " + id);
                continue;
            }
            for (String pr : gateb.db.MigrationScriptScanner.problems(text)) {
                problems.add(id + ": " + pr);
            }
        }
        return problems;
    }

    private static String scriptText(org.flywaydb.core.api.MigrationInfo m) {
        try {
            String phys = m.getPhysicalLocation();
            if (phys != null && !phys.isEmpty() && Files.isRegularFile(Path.of(phys))) {
                return Files.readString(Path.of(phys));
            }
            try (var in = GatebFlyway.class.getClassLoader().getResourceAsStream("db/migration/" + m.getScript())) {
                return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * D4-40 FP-03 connection-loss schedule: a DIAGNOSTIC competing Flyway session (adopted configuration, target
     * {@code current}, so it applies nothing) that waits for the session advisory lock with a long retry bound. It
     * demonstrates serialization on the database lock only; it is not a maintainer and never bypasses the fence.
     */
    public static MigrateResult migrateDiagnosticCompetitor(DataSource dataSource, Path repositoryRoot, Seed seed, List<Path> extra) {
        Flyway base = configure(dataSource, repositoryRoot, seed, "current", new String[0], extra);
        Flyway f = Flyway.configure().configuration(base.getConfiguration()).lockRetryCount(600).load();
        return migrate(f);
    }

    /** Contract §7.1 E-1/E-2: the history is a validated prefix of the target chain. */
    public static ValidateResult validate(DataSource dataSource, Path repositoryRoot, Seed seed) {
        return configure(dataSource, repositoryRoot, seed, null).validateWithResult();
    }

    public static ValidateResult validate(DataSource dataSource, Path repositoryRoot, Seed seed, List<Path> extra) {
        return configure(dataSource, repositoryRoot, seed, null, extra).validateWithResult();
    }

    /**
     * Contract §7.1 E-1/E-2 before migrating: the applied history matches the target chain (names, checksums, order)
     * and is a prefix of it. Only not-yet-applied (pending) migrations are tolerated; failed, missing or future ones are
     * not.
     */
    public static ValidateResult validatePrefix(DataSource dataSource, Path repositoryRoot, Seed seed) {
        return validatePrefix(dataSource, repositoryRoot, seed, List.of());
    }

    public static ValidateResult validatePrefix(DataSource dataSource, Path repositoryRoot, Seed seed, List<Path> extra) {
        return configure(dataSource, repositoryRoot, seed, null, new String[] {"*:pending"}, extra).validateWithResult();
    }

    /** Placeholder values are inserted inside single-quoted SQL literals: quotes are doubled, control characters refused. */
    static String sqlText(String value) {
        if (value == null) {
            throw new IllegalArgumentException("placeholder value missing");
        }
        if (value.chars().anyMatch(ch -> ch < 0x20 && ch != '\n' && ch != '\t')) {
            throw new IllegalArgumentException("placeholder value contains control characters");
        }
        return value.replace("'", "''");
    }
}
