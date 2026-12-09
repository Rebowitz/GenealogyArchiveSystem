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
 * 2026-11-27), so enabling placeholder replacement does not alter them. D4-41 CP-02: admission is bound to the exact
 * authenticated corpus ({@link MigrationCorpus}) and the effective inputs (see {@link #admission}).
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

    /**
     * SYNTHETIC unsafe-configuration controls only (D4-41 CP-02): the adopted configuration with one override applied,
     * for {@link #admission} to refuse. Never used to migrate.
     */
    public static Flyway configureOverriddenForControl(DataSource dataSource, Path repositoryRoot, Seed seed, List<Path> extra,
            java.util.function.UnaryOperator<org.flywaydb.core.api.configuration.FluentConfiguration> override) {
        OVERRIDE_FOR_CONTROL.set(override);
        try {
            return configure(dataSource, repositoryRoot, seed, null, new String[0], extra);
        } finally {
            OVERRIDE_FOR_CONTROL.remove();
        }
    }

    private static final ThreadLocal<java.util.function.UnaryOperator<org.flywaydb.core.api.configuration.FluentConfiguration>>
            OVERRIDE_FOR_CONTROL = new ThreadLocal<>();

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
        var override = OVERRIDE_FOR_CONTROL.get();
        if (override != null) {
            c = override.apply(c);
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
                throw new org.flywaydb.core.api.FlywayException("TEST-ONLY D4-41 CP-02 / FP-03 admission: refusing to migrate; "
                        + "nothing applied: " + refused);
            }
            Runnable hook = AFTER_ADMISSION_FOR_TEST.get();
            if (hook != null) {
                hook.run(); // SYNTHETIC admission-to-execution mismatch control only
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

    // ---- D4-41 CP-02: exact admission ---------------------------------------------------------------------------

    /**
     * The approval admission is bound to: the repository root holding the approved filesystem roots, the manifest and
     * its expected digest. {@link #real()} is derived from the location of this reviewed code; a SYNTHETIC approval
     * (scratch root and manifest) exists only for labelled negative controls and never changes the classpath root,
     * which is always bound to the reviewed checkout.
     */
    public record Approval(Path repositoryRoot, Path manifest, String manifestSha256, boolean synthetic) {
        public static Approval real() {
            Path code;
            try {
                code = Path.of(GatebFlyway.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            } catch (java.net.URISyntaxException | RuntimeException e) {
                return new Approval(null, null, MigrationCorpus.APPROVED_MANIFEST_SHA256, false);
            }
            Path root = MigrationCorpus.locateRepositoryRoot(code);
            return new Approval(root, root == null ? null : root.resolve(MigrationCorpus.MANIFEST),
                    MigrationCorpus.APPROVED_MANIFEST_SHA256, false);
        }
    }

    private static final ThreadLocal<Approval> SYNTHETIC_APPROVAL = new ThreadLocal<>();
    private static final ThreadLocal<Runnable> AFTER_ADMISSION_FOR_TEST = new ThreadLocal<>();

    /** Runs {@code body} under a SYNTHETIC approval (negative and positive controls only; labelled in evidence). */
    public static <T> T withSyntheticApproval(Approval approval, Runnable afterAdmission, java.util.concurrent.Callable<T> body)
            throws Exception {
        if (!approval.synthetic()) {
            throw new IllegalArgumentException("only a synthetic approval may be injected");
        }
        SYNTHETIC_APPROVAL.set(approval);
        AFTER_ADMISSION_FOR_TEST.set(afterAdmission);
        try {
            return body.call();
        } finally {
            SYNTHETIC_APPROVAL.remove();
            AFTER_ADMISSION_FOR_TEST.remove();
        }
    }

    /** What admission authenticated, by the physical identity Flyway will execute: sha256 and Flyway checksum. */
    private record Admitted(String sha256, Integer checksum) {
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Admitted> ADMITTED = new java.util.concurrent.ConcurrentHashMap<>();

    private static final java.util.regex.Pattern UUID_TEXT =
            java.util.regex.Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    /** Approved placeholders and their types (UUID or quoted text, inserted only inside standard string literals). */
    private static final Map<String, String> PLACEHOLDER_TYPES = Map.of("gateb_installation_id", "uuid", "gateb_attempt_id", "uuid",
            "gateb_seed_receipt_id", "uuid", "gateb_host_id", "text", "gateb_recorded_statements", "text");

    /**
     * D4-41 CP-02 exact migration admission (GB-IR-02, PREP-010, E-5; proposed B-5), evaluated before anything is
     * applied. Admission is bound to:
     * <ul>
     *   <li>the approved corpus manifest, authenticated by its pinned digest ({@link MigrationCorpus});</li>
     *   <li>approved roots: {@code classpath:db/migration} resolving to exactly one root inside the reviewed checkout,
     *       and filesystem locations whose REAL path is an approved root (a directory named {@code sql} is not enough);</li>
     *   <li>the exact corpus: every file of an admitted filesystem root and every resolved migration is an approved
     *       script with its approved SHA-256 (no extra, missing, linked or modified script);</li>
     *   <li>the effective configuration: transactional lock false, no mixed/group, executeInTransaction, only the guard
     *       callback, SQL callbacks skipped, no init SQL, no Java migrations or custom resolvers, default naming,
     *       UTF-8 without detection, placeholders with default delimiters and exactly the approved typed values, no
     *       out-of-order, baseline, cherry-pick or skipped execution, validate on migrate;</li>
     *   <li>placeholder contexts: each placeholder occurrence is approved and lies in a standard string literal; the
     *       EFFECTIVE text (after Flyway's substitution) is scanned as well as the raw text;</li>
     *   <li>supported lexical settings on the migration database ({@code standard_conforming_strings = on}, UTF8
     *       server and client encoding); scripts may not change lexical or session settings;</li>
     *   <li>the {@link MigrationScriptScanner} transaction-control and non-transactional refusals, with Flyway's own
     *       parser transactionality checked separately before migrate and the transaction-boundary guard at execution.</li>
     * </ul>
     * What is admitted is recorded by physical identity; {@link TransactionBoundaryGuard} re-verifies the bytes and the
     * Flyway checksum of each migration immediately before it executes (admission-to-execution mismatch refused).
     */
    public static List<String> admission(Flyway f) {
        Approval approval = SYNTHETIC_APPROVAL.get() != null ? SYNTHETIC_APPROVAL.get() : Approval.real();
        Approval codeApproval = Approval.real();
        List<String> problems = new ArrayList<>();
        var cfg = f.getConfiguration();
        configurationProblems(cfg, problems);
        if (approval.repositoryRoot() == null || codeApproval.repositoryRoot() == null) {
            problems.add("approved repository root not established from the reviewed code location");
            return problems;
        }
        MigrationCorpus.Corpus corpus = MigrationCorpus.load(approval.manifest(), approval.manifestSha256());
        if (corpus.problem() != null) {
            problems.add(corpus.problem());
            return problems;
        }
        // Locations and the exact files of each filesystem root.
        Map<String, String> rootOfRealDir = new java.util.HashMap<>();
        boolean classpathSeen = false;
        for (var loc : cfg.getLocations()) {
            String d = loc.getDescriptor();
            if (d.equals(SchemaMigrator.DEFAULT_LOCATION)) {
                classpathSeen = true;
                problems.addAll(classpathRootProblems(cfg.getClassLoader(), codeApproval.repositoryRoot()));
                continue;
            }
            if (!d.startsWith("filesystem:")) {
                problems.add("location not admitted: " + d);
                continue;
            }
            Path dir = Path.of(d.substring("filesystem:".length()));
            String[] root = new String[1];
            problems.addAll(MigrationCorpus.checkDirectory(corpus, approval.repositoryRoot(), dir, root));
            if (root[0] != null) {
                try {
                    rootOfRealDir.put(dir.toRealPath().toString(), root[0]);
                } catch (java.io.IOException e) {
                    problems.add("location unreadable: " + d);
                }
            }
        }
        if (!classpathSeen) {
            problems.add("the authentic chain location " + SchemaMigrator.DEFAULT_LOCATION + " is not configured");
        }
        String effectiveProblem = lexicalProblems(cfg.getDataSource());
        if (effectiveProblem != null) {
            problems.add(effectiveProblem);
        }
        // Every resolved migration: approved, authenticated, scanned raw and effective.
        Map<String, String> placeholderValues = cfg.getPlaceholders();
        java.util.Set<String> classpathScripts = new java.util.TreeSet<>();
        Map<String, Admitted> admittedHere = new java.util.HashMap<>();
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
            Resolved r = resolve(m, cfg.getClassLoader(), rootOfRealDir);
            if (r.problem() != null) {
                problems.add(id + ": " + r.problem());
                continue;
            }
            MigrationCorpus.Entry entry = corpus.entry(r.root(), r.script());
            if (entry == null) {
                problems.add(id + ": not in the approved corpus under " + r.root());
                continue;
            }
            String digest = MigrationCorpus.sha256(r.bytes());
            if (!digest.equals(entry.sha256())) {
                problems.add(id + ": bytes differ from the approved corpus (sha256 " + digest + ")");
                continue;
            }
            if (r.root().equals(MigrationCorpus.CLASSPATH_ROOT)) {
                classpathScripts.add(r.script());
            }
            String text = new String(r.bytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String pr : MigrationScriptScanner.problems(text)) {
                problems.add(id + ": " + pr);
            }
            if (text.contains("FP__")) {
                problems.add(id + ": script placeholder syntax (FP__) not admitted");
            }
            String effective = text;
            for (MigrationScriptScanner.Placeholder ph : MigrationScriptScanner.placeholders(text)) {
                if (!PLACEHOLDER_TYPES.containsKey(ph.name()) || !placeholderValues.containsKey(ph.name())) {
                    problems.add(id + ": placeholder ${" + ph.name() + "} not approved");
                } else if (!ph.context().equals(MigrationScriptScanner.STRING)) {
                    problems.add(id + ": placeholder ${" + ph.name() + "} in an unapproved context (" + ph.context() + ")");
                }
            }
            for (var e : placeholderValues.entrySet()) {
                effective = effective.replace("${" + e.getKey() + "}", e.getValue());
            }
            if (!effective.equals(text)) {
                for (String pr : MigrationScriptScanner.problems(effective)) {
                    problems.add(id + " (effective text after substitution): " + pr);
                }
            }
            admittedHere.put(r.key(), new Admitted(digest, m.getChecksum()));
            if (r.root().equals(MigrationCorpus.CLASSPATH_ROOT)) {
                // The guard re-resolves by physical location; register the on-disk identity of an exploded classpath root.
                try {
                    String phys = m.getPhysicalLocation();
                    if (phys != null && !phys.isEmpty() && Files.isRegularFile(Path.of(phys), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                        Path real = Path.of(phys).toRealPath();
                        if (MigrationCorpus.sha256(Files.readAllBytes(real)).equals(digest)) {
                            admittedHere.put("file:" + real, new Admitted(digest, m.getChecksum()));
                        }
                    }
                } catch (java.io.IOException | RuntimeException ignored) {
                    // the classpath key alone; the guard then refuses an on-disk lookup it cannot match
                }
            }
        }
        java.util.Set<String> approvedClasspath = corpus.byRoot().getOrDefault(MigrationCorpus.CLASSPATH_ROOT, Map.of()).keySet();
        if (classpathSeen && !classpathScripts.equals(new java.util.TreeSet<>(approvedClasspath))) {
            problems.add("resolved authentic chain differs from the approved corpus: resolved " + classpathScripts.size()
                    + ", approved " + approvedClasspath.size());
        }
        if (problems.isEmpty()) {
            ADMITTED.putAll(admittedHere);
        }
        return problems;
    }

    private static void configurationProblems(org.flywaydb.core.api.configuration.Configuration cfg, List<String> problems) {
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
        if (cfg.getInitSql() != null && !cfg.getInitSql().isBlank()) {
            problems.add("init SQL is configured (unapproved statements on every connection)");
        }
        if (cfg.getResolvers().length != 0 || cfg.getJavaMigrations().length != 0) {
            problems.add("custom resolvers or Java migrations are configured");
        }
        if (!"V".equals(cfg.getSqlMigrationPrefix()) || !"__".equals(cfg.getSqlMigrationSeparator())
                || !java.util.Arrays.equals(cfg.getSqlMigrationSuffixes(), new String[] {".sql"})) {
            problems.add("migration naming differs from the approved V<version>__<name>.sql");
        }
        if (!java.nio.charset.StandardCharsets.UTF_8.equals(cfg.getEncoding()) || cfg.isDetectEncoding()) {
            problems.add("script encoding is not fixed UTF-8");
        }
        if (!cfg.isPlaceholderReplacement() || !"${".equals(cfg.getPlaceholderPrefix()) || !"}".equals(cfg.getPlaceholderSuffix())
                || !":".equals(cfg.getPlaceholderSeparator()) || !"FP__".equals(cfg.getScriptPlaceholderPrefix())
                || !"__".equals(cfg.getScriptPlaceholderSuffix())) {
            problems.add("placeholder delimiters differ from the approved defaults");
        }
        Map<String, String> ph = cfg.getPlaceholders();
        if (!ph.keySet().equals(PLACEHOLDER_TYPES.keySet())) {
            problems.add("placeholder set differs from the approved set: " + new java.util.TreeSet<>(ph.keySet()));
        } else {
            for (var e : ph.entrySet()) {
                String v = e.getValue();
                boolean ok = v != null && (PLACEHOLDER_TYPES.get(e.getKey()).equals("uuid") ? UUID_TEXT.matcher(v).matches()
                        : !v.replace("''", "").contains("'") && v.chars().noneMatch(ch -> ch < 0x20 && ch != '\n' && ch != '\t'));
                if (!ok) {
                    problems.add("placeholder " + e.getKey() + " value is not an approved " + PLACEHOLDER_TYPES.get(e.getKey()));
                }
            }
        }
        if (cfg.isOutOfOrder() || cfg.isBaselineOnMigrate() || cfg.isSkipExecutingMigrations() || !cfg.isValidateOnMigrate()
                || (cfg.getCherryPick() != null && cfg.getCherryPick().length > 0)) {
            problems.add("unapproved execution options (out of order, baseline, skip execution, cherry-pick or no validation)");
        }
    }

    /** The one {@code db/migration} classpath root must be inside the reviewed checkout. */
    private static List<String> classpathRootProblems(ClassLoader cl, Path approvedRoot) {
        List<String> problems = new ArrayList<>();
        try {
            List<java.net.URL> roots = java.util.Collections.list(cl.getResources("db/migration"));
            if (roots.size() != 1) {
                problems.add("classpath:db/migration resolves to " + roots.size() + " roots (exactly one required): " + roots);
                return problems;
            }
            java.net.URL u = roots.get(0);
            Path where;
            if (u.getProtocol().equals("file")) {
                where = Path.of(u.toURI()).toRealPath();
            } else if (u.getProtocol().equals("jar")) {
                String s = u.toString();
                where = Path.of(new java.net.URI(s.substring(4, s.indexOf("!/")))).toRealPath();
            } else {
                problems.add("classpath:db/migration root has an unapproved protocol: " + u);
                return problems;
            }
            if (!where.startsWith(approvedRoot)) {
                problems.add("classpath:db/migration root is outside the reviewed checkout: " + where);
            }
        } catch (java.io.IOException | java.net.URISyntaxException | RuntimeException e) {
            problems.add("classpath:db/migration root not established: " + e.getClass().getSimpleName());
        }
        return problems;
    }

    /** Null when the migration database uses the lexical settings the scanner and Flyway's parser assume. */
    static String lexicalProblems(DataSource ds) {
        if (ds == null) {
            return "migration data source unavailable for the lexical-settings check";
        }
        try (var c = ds.getConnection(); var st = c.createStatement(); var rs = st.executeQuery(
                "SELECT current_setting('standard_conforming_strings'), current_setting('server_encoding'), "
                        + "current_setting('client_encoding')")) {
            rs.next();
            if (!"on".equals(rs.getString(1)) || !"UTF8".equals(rs.getString(2)) || !"UTF8".equals(rs.getString(3))) {
                return "unsupported lexical settings: standard_conforming_strings=" + rs.getString(1) + " server_encoding="
                        + rs.getString(2) + " client_encoding=" + rs.getString(3);
            }
            return null;
        } catch (java.sql.SQLException e) {
            return "lexical settings unreadable: " + e.getSQLState();
        }
    }

    private record Resolved(String root, String script, byte[] bytes, String key, String problem) {
        static Resolved bad(String problem) {
            return new Resolved(null, null, null, null, problem);
        }
    }

    /** The approved root, script name and exact bytes of a resolved migration, as Flyway locates it. */
    private static Resolved resolve(org.flywaydb.core.api.MigrationInfo m, ClassLoader cl, Map<String, String> rootOfRealDir) {
        String script = Path.of(m.getScript()).getFileName().toString();
        try {
            String phys = m.getPhysicalLocation();
            if (phys != null && !phys.isEmpty() && Files.isRegularFile(Path.of(phys), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                Path real = Path.of(phys).toRealPath();
                String root = rootOfRealDir.get(real.getParent().toString());
                if (root != null) {
                    return new Resolved(root, script, Files.readAllBytes(real), "file:" + real, null);
                }
            }
            java.net.URL u = cl.getResource("db/migration/" + m.getScript());
            if (u != null && m.getScript().equals(script)) {
                try (var in = u.openStream()) {
                    return new Resolved(MigrationCorpus.CLASSPATH_ROOT, script, in.readAllBytes(), "classpath:" + script, null);
                }
            }
            return Resolved.bad("resolved from an unapproved location (" + phys + ")");
        } catch (java.io.IOException | RuntimeException e) {
            return Resolved.bad("script unreadable for admission: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Called by {@link TransactionBoundaryGuard} immediately before a migration executes: its current bytes and Flyway
     * checksum must be those admitted. Throws when they are not (the migration's transaction is rolled back).
     */
    static void verifyAdmitted(org.flywaydb.core.api.MigrationInfo m, ClassLoader cl) {
        String id = m.getVersion() + " " + m.getScript();
        Map<String, String> anyRoot = new java.util.HashMap<>();
        try {
            String phys = m.getPhysicalLocation();
            if (phys != null && !phys.isEmpty()) {
                Path real = Path.of(phys).toRealPath();
                anyRoot.put(real.getParent().toString(), "admitted");
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // resolved below as a classpath script or refused
        }
        Resolved r = resolve(m, cl, anyRoot);
        if (r.problem() != null) {
            throw new org.flywaydb.core.api.FlywayException("TEST-ONLY D4-41 CP-02: migration " + id + " cannot be re-verified "
                    + "before execution: " + r.problem());
        }
        Admitted a = ADMITTED.get(r.key());
        String digest = MigrationCorpus.sha256(r.bytes());
        if (a == null || !a.sha256().equals(digest) || !java.util.Objects.equals(a.checksum(), m.getChecksum())) {
            throw new org.flywaydb.core.api.FlywayException("TEST-ONLY D4-41 CP-02: admission-to-execution mismatch for " + id
                    + " (admitted " + a + ", executing sha256 " + digest + " checksum " + m.getChecksum() + "); refused");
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
