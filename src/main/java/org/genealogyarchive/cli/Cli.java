package org.genealogyarchive.cli;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.api.FlywayException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.archive.ArchiveInstance;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.boot.ProcessLauncher;
import org.genealogyarchive.config.ConfigValidationException;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.TransportSecurity;
import org.genealogyarchive.config.JdbcUrls;
import org.genealogyarchive.config.InstallationConfigLoader;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.PostgresServer;
import org.genealogyarchive.migration.PostMigrationValidator;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.jobs.JobState;
import org.genealogyarchive.security.AppUser;
import org.genealogyarchive.service.OperationalStatus;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.service.SystemStatus;
import org.genealogyarchive.service.SystemStatusService;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataAccessException;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.io.Console;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Command-line front end shared by administrators and service definitions. One executable,
 * explicit commands, documented exit codes. Contains no business logic: it delegates.
 */
public final class Cli {

    public static final int EXIT_OK = 0;
    public static final int EXIT_FAILURE = 1;
    public static final int EXIT_CONFIG_INVALID = 2;
    public static final int EXIT_DATABASE_PROBLEM = 3;
    public static final int EXIT_MIGRATION_FAILED = 4;
    public static final int EXIT_REFUSED = 5;
    public static final int EXIT_USAGE = 64;

    static final String USAGE = """
            Usage: genealogy-archive <command> [--config=<installation.yml>]

            Commands:
              serve          Run the web application (browser entry point).
              worker         Run the background worker.
              migrate        Apply pending database schema migrations, then validate.
              init-archive   Create this installation's Archive Instance and Archive ID (once only).
                             --name=<archive name>
              create-admin   Create an Administrator account.
                             --username=<name> [--display-name=<name>]
                             Password: GAS_NEW_ADMIN_PASSWORD environment variable, or prompted.
              register-volume  Register a Storage Volume and print its permanent Volume ID.
                             --name=<name> --purpose=<code> [--required=true|false]
              init-volume    Write this archive's marker to a registered volume's configured root.
                             --volume-id=<id>
              set-ingestion-volume  Choose the volume that receives newly ingested Files.
                             --volume-id=<id>
              status         Report database, schema, archive and operational status.
              check-config   Validate the installation configuration file.
              check-installation-chain  Windows installer admission: evaluate the services' trusted-chain rule
                             (SYSTEM, Administrators, TrustedInstaller and the two ADR-0010 services only; not the
                             calling account). Changes nothing.
                             --path=<directory> [--mode=runtime|existing|application]
                             runtime (default): the rule the services apply to their staging directory.
                             existing: the existing components only, no replacement right (installer preflight).
                             application: the application directory before privileged use (SYSTEM,
                             Administrators and TrustedInstaller only; every existing entry observed).
              version        Print the application version.
              help           Print this help.

            The configuration file may also be given with the GAS_CONFIG environment variable.
            The database password is read from GAS_DB_PASSWORD or database.passwordFile.

            Exit codes: 0 ok, 1 failure, 2 invalid configuration, 3 database unavailable/unsupported/not ready,
                        4 migration failed or refused, 5 refused by an archive rule, 64 usage error.
            """;

    /**
     * Result of running a command.
     *
     * @param exitCode       process exit code when {@code runningProcess} is null
     * @param runningProcess context of a long-running process (serve/worker); the JVM keeps running
     */
    public record Outcome(int exitCode, ConfigurableApplicationContext runningProcess) {
        static Outcome exit(int code) {
            return new Outcome(code, null);
        }
    }

    private final Map<String, String> environment;
    private final PrintStream out;
    private final PrintStream err;

    public Cli(Map<String, String> environment, PrintStream out, PrintStream err) {
        this.environment = Map.copyOf(environment);
        this.out = out;
        this.err = err;
    }

    public Outcome run(String[] args) {
        ParsedArgs parsed;
        try {
            parsed = ParsedArgs.parse(args);
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println();
            err.print(USAGE);
            return Outcome.exit(EXIT_USAGE);
        }
        try {
            return switch (parsed.command()) {
                case "help" -> {
                    out.print(USAGE);
                    yield Outcome.exit(EXIT_OK);
                }
                case "version" -> {
                    out.println("Genealogy Archive System " + SystemStatusService.applicationVersion());
                    yield Outcome.exit(EXIT_OK);
                }
                case "check-config" -> checkConfig(loadConfig(parsed));
                case "check-installation-chain" -> checkInstallationChain(parsed);
                case "migrate" -> migrate(loadConfig(parsed));
                case "status" -> status(loadConfig(parsed));
                case "init-archive" -> initArchive(loadConfig(parsed), parsed);
                case "create-admin" -> createAdmin(loadConfig(parsed), parsed);
                case "register-volume", "init-volume", "set-ingestion-volume" -> volumeCommand(loadConfig(parsed), parsed);
                case "serve" -> new Outcome(EXIT_OK, ProcessLauncher.startWeb(loadConfig(parsed), Map.of()));
                case "worker" -> new Outcome(EXIT_OK, ProcessLauncher.startWorker(loadConfig(parsed), Map.of()));
                default -> {
                    err.println("Unknown command: " + parsed.command());
                    err.println();
                    err.print(USAGE);
                    yield Outcome.exit(EXIT_USAGE);
                }
            };
        } catch (ConfigValidationException e) {
            err.println(e.getMessage());
            return Outcome.exit(EXIT_CONFIG_INVALID);
        } catch (RuleViolationException e) {
            err.println("REFUSED: " + e.getMessage());
            return Outcome.exit(EXIT_REFUSED);
        } catch (RuntimeException e) {
            err.println("FAILED: " + e.getMessage());
            return Outcome.exit(EXIT_FAILURE);
        }
    }

    private InstallationConfig loadConfig(ParsedArgs parsed) {
        String location = parsed.configPath() != null ? parsed.configPath()
                : environment.get(InstallationConfigLoader.CONFIG_FILE_ENV);
        if (location == null || location.isBlank()) {
            throw new ConfigValidationException(List.of("No installation configuration file given: use --config=<path> or set "
                    + InstallationConfigLoader.CONFIG_FILE_ENV + "."));
        }
        return InstallationConfigLoader.load(Path.of(location), environment);
    }

    /**
     * D4-43 CP-01 (GAS-P4-026): the installer's admission of a DataDir tree under the services' principal model
     * ({@link org.genealogyarchive.platform.WindowsTrustedChain#checkForServices}). Read-only. Refused (exit 5) with every
     * problem when the services would refuse the chain.
     */
    private Outcome checkInstallationChain(ParsedArgs parsed) {
        String path = parsed.option("path");
        if (path == null || path.isBlank()) {
            err.println("check-installation-chain requires --path=<directory>");
            return Outcome.exit(EXIT_USAGE);
        }
        String mode = parsed.option("mode") == null ? "runtime" : parsed.option("mode");
        if (!mode.equals("runtime") && !mode.equals("existing") && !mode.equals("application") && !mode.equals("separation")) {
            err.println("check-installation-chain --mode must be runtime, existing, application or separation");
            return Outcome.exit(EXIT_USAGE);
        }
        if (org.genealogyarchive.platform.HostPlatform.current() != org.genealogyarchive.platform.HostPlatform.WINDOWS) {
            err.println("REFUSED: check-installation-chain applies to Windows installations only");
            return Outcome.exit(EXIT_REFUSED);
        }
        if (mode.equals("separation")) {
            // D4-45 CP-01 (D4-43-IR-01): --path is AppDir, --data-path is DataDir; decided before the installer changes anything.
            String data = parsed.option("data-path");
            if (data == null || data.isBlank()) {
                err.println("check-installation-chain --mode=separation requires --data-path=<DataDir>");
                return Outcome.exit(EXIT_USAGE);
            }
            var sep = org.genealogyarchive.platform.WindowsTrustedChain.checkSeparation(path, data);
            if (!sep.ok()) {
                err.println("REFUSED: the application and data directories are not separate:");
                sep.problems().forEach(p -> err.println("  " + p));
                return Outcome.exit(EXIT_REFUSED);
            }
            out.println("Application and data directories are disjoint (native identity): " + path + " | " + data);
            sep.identities().forEach((k, v) -> out.println("  " + k + "  " + v));
            return Outcome.exit(EXIT_OK);
        }
        var check = switch (mode) {
            case "existing" -> org.genealogyarchive.platform.WindowsTrustedChain.checkExistingForServices(Path.of(path));
            case "application" -> org.genealogyarchive.platform.WindowsTrustedChain.checkApplication(Path.of(path));
            default -> org.genealogyarchive.platform.WindowsTrustedChain.checkForServices(Path.of(path));
        };
        if (!check.ok()) {
            err.println(mode.equals("application")
                    ? "REFUSED: the application directory is not admitted for privileged use " + path + ":"
                    : "REFUSED: the services would refuse " + path + ":");
            check.problems().forEach(p -> err.println("  " + p));
            return Outcome.exit(EXIT_REFUSED);
        }
        out.println(mode.equals("application")
                ? "Application directory admitted for privileged use (SYSTEM, Administrators, TrustedInstaller): " + path
                : "Installation chain admitted under the services' principal model (" + mode + "): " + path);
        check.identities().forEach((k, v) -> out.println("  " + k + "  " + v));
        return Outcome.exit(EXIT_OK);
    }

    private Outcome checkConfig(InstallationConfig config) {
        List<String> transportProblems = TransportSecurity.problems(config.server());
        if (!transportProblems.isEmpty()) {
            throw new ConfigValidationException(transportProblems);
        }
        out.println("Installation configuration is valid: " + config.sourceFile());
        out.println("  database.url      " + JdbcUrls.diagnostic(config.database().jdbcUrl()));
        out.println("  database.username " + config.database().username());
        out.println("  database.password " + config.database().password()); // masked by Secret.toString()
        out.println("  server            " + config.server().bindAddress() + ":" + config.server().port());
        if (!config.server().tlsReverseProxyAddresses().isEmpty()) {
            out.println("  tlsReverseProxy   " + String.join(", ", config.server().tlsReverseProxyAddresses()));
        }
        out.println("  logging           " + config.logging().format()
                + config.logging().directory().map(d -> " -> " + d).orElse(" -> console only"));
        if (config.storageRoots().isEmpty()) {
            out.println("  storageRoots      (none configured)");
        }
        for (Map.Entry<UUID, Path> e : config.storageRoots().entrySet()) {
            out.println("  storageRoots      " + e.getKey() + " -> " + e.getValue());
        }
        return Outcome.exit(EXIT_OK);
    }

    private Outcome migrate(InstallationConfig config) {
        // Flyway may use a second connection for its lock/history handling.
        try (HikariDataSource ds = DataSources.create(config.database(), "migrate", 2)) {
            new PostgresServer(ds).requireSupportedVersion();
            SchemaMigrator migrator = new SchemaMigrator(ds);
            SchemaStatus before = migrator.status();
            out.println("Schema before: " + before.state()
                    + (before.currentVersion() != null ? " (version " + before.currentVersion() + ")" : ""));
            SchemaMigrator.MigrationReport report = migrator.migrate();
            out.println("Applied " + report.migrationsApplied() + " migration(s); schema version now " + report.toVersion());
            List<String> problems = new PostMigrationValidator(ds, migrator).validate();
            if (!problems.isEmpty()) {
                err.println("Post-migration validation FAILED:");
                problems.forEach(p -> err.println("  - " + p));
                return Outcome.exit(EXIT_MIGRATION_FAILED);
            }
            out.println("Post-migration validation passed.");
            return Outcome.exit(EXIT_OK);
        } catch (PostgresServer.UnsupportedDatabaseException | DataAccessException e) {
            err.println("Database problem: " + e.getMessage());
            return Outcome.exit(EXIT_DATABASE_PROBLEM);
        } catch (SchemaMigrator.MigrationRefusedException | FlywayException e) {
            err.println("Migration FAILED: " + e.getMessage());
            err.println("The schema was left at its last successfully applied version. "
                    + "If a consequential upgrade cannot be completed, restore the pre-upgrade backup.");
            return Outcome.exit(EXIT_MIGRATION_FAILED);
        }
    }

    private Outcome status(InstallationConfig config) {
        try (HikariDataSource ds = DataSources.create(config.database(), "status", 2)) {
            CoreServices core = CoreServices.create(ds, config, Clock.systemUTC());
            SystemStatus s = core.systemStatus().check();
            out.println("Application : " + s.applicationVersion());
            out.println("Host        : " + s.host() + " (" + s.host().serviceManager() + ")");
            out.println("Database    : " + (s.databaseReachable() ? "PostgreSQL " + s.databaseVersion() : "UNAVAILABLE")
                    + (s.databaseReachable() && !s.databaseSupported() ? " (UNSUPPORTED)" : ""));
            out.println("Schema      : " + s.schema().state()
                    + (s.schema().currentVersion() != null ? " at version " + s.schema().currentVersion() : ""));
            out.println("Archive     : " + s.archive().state()
                    + (s.archive().archiveId() != null ? " (Archive ID " + s.archive().archiveId() + ")" : ""));
            s.messages().forEach(m -> out.println("              " + m));
            if (s.ready()) {
                OperationalStatus ops = core.operationalStatus().snapshot();
                out.println("Worker      : " + (ops.anyWorkerAlive() ? "running" : "NOT running (queued work waits)"));
                out.println("Jobs        : " + ops.jobs(JobState.QUEUED) + " queued, " + ops.jobs(JobState.RUNNING)
                        + " running, " + ops.jobs(JobState.FAILED) + " failed");
                ops.volumes().forEach(v -> out.println("Volume      : " + v.volume().name() + " [" + v.volume().purpose()
                        + (v.volume().required() ? ", required" : "") + "] " + v.availability()
                        + (v.problem() ? "  <-- REQUIRED VOLUME NOT AVAILABLE" : "")));
                ops.unregisteredConfiguredVolumes().forEach(id ->
                        out.println("Volume      : " + id + " is in installation configuration but not registered in this archive"));
                var p = core.preservation().operations().snapshot(core.preservation().volumes());
                out.println("Ingestion   : " + p.ingestion());
                p.volumes().forEach(v -> out.println("Storage     : " + v.volume().name() + " marker " + v.markerStatus()
                        + (v.usableBytes() == null ? "" : ", " + (v.usableBytes() / (1024 * 1024)) + " MiB free")));
                out.println("File ops    : " + p.operations(org.genealogyarchive.preservation.OperationState.BLOCKED) + " blocked, "
                        + p.operations(org.genealogyarchive.preservation.OperationState.WAITING_FOR_VOLUME) + " waiting for a volume, "
                        + p.operations(org.genealogyarchive.preservation.OperationState.CLEANUP_INCOMPLETE) + " cleanup incomplete");
                out.println("Integrity   : " + p.openFindings() + " open finding(s), " + p.unresolvedObjects()
                        + " unresolved object(s); last completed scan "
                        + p.lastScan().map(sc -> sc.kind() + " at " + sc.finishedAt()).orElse("never"));
            }
            out.println("Ready       : " + (s.ready() ? "yes" : "NO"));
            return Outcome.exit(s.ready() ? EXIT_OK : EXIT_DATABASE_PROBLEM);
        }
    }

    private Outcome initArchive(InstallationConfig config, ParsedArgs parsed) {
        String name = parsed.option("name");
        if (name == null || name.isBlank()) {
            err.println("init-archive requires --name=<archive name>");
            return Outcome.exit(EXIT_USAGE);
        }
        try (HikariDataSource ds = DataSources.create(config.database(), "init-archive", 2)) {
            CoreServices core = CoreServices.create(ds, config, Clock.systemUTC());
            SystemStatus s = core.systemStatus().check();
            if (!s.databaseReachable() || !s.databaseSupported() || !s.schema().isCurrent()) {
                err.println("The archive cannot be initialized yet: " + String.join(" ", s.messages()));
                return Outcome.exit(EXIT_DATABASE_PROBLEM);
            }
            ArchiveInstance archive = core.archives().initialize(Actor.commandLine(), name);
            out.println("Archive initialized.");
            out.println("  Archive name : " + archive.archiveName());
            out.println("  Archive ID   : " + archive.archiveId());
            out.println("The Archive ID is permanent. Restoring a backup of this archive keeps it; do not copy this");
            out.println("database to start an unrelated archive (that would duplicate the Archive ID).");
            return Outcome.exit(EXIT_OK);
        }
    }

    /** Storage Volume preparation from the server's command line (SYSTEM actor). */
    private Outcome volumeCommand(InstallationConfig config, ParsedArgs parsed) {
        try (HikariDataSource ds = DataSources.create(config.database(), parsed.command(), 2)) {
            CoreServices core = CoreServices.create(ds, config, Clock.systemUTC());
            if (!core.systemStatus().check().ready()) {
                err.println("The archive is not ready (migrate, then init-archive).");
                return Outcome.exit(EXIT_DATABASE_PROBLEM);
            }
            Actor actor = Actor.commandLine();
            switch (parsed.command()) {
                case "register-volume" -> {
                    String name = parsed.option("name");
                    String purpose = parsed.option("purpose");
                    if (name == null || purpose == null) {
                        err.println("register-volume requires --name=<name> --purpose=<code>");
                        return Outcome.exit(EXIT_USAGE);
                    }
                    boolean required = !"false".equalsIgnoreCase(parsed.option("required") == null ? "true" : parsed.option("required"));
                    var v = core.volumes().register(actor, name, purpose, null, required);
                    out.println("Storage Volume registered.");
                    out.println("  Volume ID    : " + v.volumeId());
                    out.println("Add it to storageRoots in the installation configuration, then run init-volume.");
                }
                case "init-volume" -> {
                    UUID id = volumeIdOption(parsed);
                    if (id == null) {
                        return Outcome.exit(EXIT_USAGE);
                    }
                    core.preservation().volumes().initializeVolume(actor, id);
                    out.println("Volume " + id + " initialized: marker written to " + config.storageRoots().get(id));
                }
                default -> {
                    UUID id = volumeIdOption(parsed);
                    if (id == null) {
                        return Outcome.exit(EXIT_USAGE);
                    }
                    long version = core.archives().current().orElseThrow().version();
                    core.preservation().volumes().setIngestionVolume(actor, version, id, null);
                    out.println("New Files will be stored on volume " + id + ".");
                }
            }
            return Outcome.exit(EXIT_OK);
        }
    }

    private UUID volumeIdOption(ParsedArgs parsed) {
        try {
            return UUID.fromString(String.valueOf(parsed.option("volume-id")));
        } catch (IllegalArgumentException e) {
            err.println(parsed.command() + " requires --volume-id=<Volume ID>");
            return null;
        }
    }

    private Outcome createAdmin(InstallationConfig config, ParsedArgs parsed) {
        String username = parsed.option("username");
        if (username == null || username.isBlank()) {
            err.println("create-admin requires --username=<name>");
            return Outcome.exit(EXIT_USAGE);
        }
        String displayName = parsed.option("display-name") != null ? parsed.option("display-name") : username;
        String password = environment.get(NEW_ADMIN_PASSWORD_ENV);
        if (password == null || password.isEmpty()) {
            password = promptPassword();
            if (password == null) {
                err.println("No password: set " + NEW_ADMIN_PASSWORD_ENV + " or run interactively to be prompted.");
                return Outcome.exit(EXIT_USAGE);
            }
        }
        try (HikariDataSource ds = DataSources.create(config.database(), "create-admin", 2)) {
            CoreServices core = CoreServices.create(ds, config, Clock.systemUTC());
            if (!core.systemStatus().check().ready()) {
                err.println("Initialize the archive first (migrate, then init-archive).");
                return Outcome.exit(EXIT_DATABASE_PROBLEM);
            }
            AppUser user = core.users().create(Actor.commandLine(), username, displayName, Role.ADMINISTRATOR, password);
            out.println("Administrator '" + user.username() + "' created.");
            return Outcome.exit(EXIT_OK);
        }
    }

    private static String promptPassword() {
        Console console = System.console();
        if (console == null) {
            return null;
        }
        char[] first = console.readPassword("New administrator password: ");
        char[] second = console.readPassword("Repeat password: ");
        try {
            if (first == null || second == null || !Arrays.equals(first, second)) {
                throw new RuleViolationException("The passwords did not match.");
            }
            return new String(first);
        } finally {
            if (first != null) {
                Arrays.fill(first, ' ');
            }
            if (second != null) {
                Arrays.fill(second, ' ');
            }
        }
    }

    /** Environment variable for the new administrator's password (create-admin). */
    public static final String NEW_ADMIN_PASSWORD_ENV = "GAS_NEW_ADMIN_PASSWORD";

    /** Parsed command line: one command, an optional --config and command options. */
    record ParsedArgs(String command, String configPath, Map<String, String> options) {

        private static final Set<String> OPTIONS = Set.of("name", "username", "display-name", "volume-id", "purpose", "required", "path", "mode", "data-path");

        String option(String name) {
            return options.get(name);
        }

        static ParsedArgs parse(String[] args) {
            String command = null;
            String config = null;
            Map<String, String> options = new LinkedHashMap<>();
            List<String> rest = new ArrayList<>(List.of(args));
            for (int i = 0; i < rest.size(); i++) {
                String a = rest.get(i);
                if (a.startsWith("--config=")) {
                    config = a.substring("--config=".length());
                } else if (a.equals("--config")) {
                    if (i + 1 >= rest.size()) {
                        throw new IllegalArgumentException("--config requires a file path");
                    }
                    config = rest.get(++i);
                } else if (a.equals("--help") || a.equals("-h")) {
                    command = "help";
                } else if (a.startsWith("--") && OPTIONS.contains(optionName(a))) {
                    String key = optionName(a);
                    if (a.contains("=")) {
                        options.put(key, a.substring(a.indexOf('=') + 1));
                    } else {
                        if (i + 1 >= rest.size()) {
                            throw new IllegalArgumentException("--" + key + " requires a value");
                        }
                        options.put(key, rest.get(++i));
                    }
                } else if (a.startsWith("-")) {
                    throw new IllegalArgumentException("Unknown option: " + a);
                } else if (command == null) {
                    command = a;
                } else {
                    throw new IllegalArgumentException("Unexpected argument: " + a);
                }
            }
            if (config != null && config.isBlank()) {
                throw new IllegalArgumentException("--config requires a file path");
            }
            return new ParsedArgs(command == null ? "help" : command, config, Map.copyOf(options));
        }

        private static String optionName(String arg) {
            String body = arg.substring(2);
            int eq = body.indexOf('=');
            return eq < 0 ? body : body.substring(0, eq);
        }
    }
}
