package org.genealogyarchive.candidate;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.boot.CandidateProcesses;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.ConfigValidationException;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.ownership.BackendId;
import org.genealogyarchive.data.ownership.Maintenance;
import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.service.RuleViolationException;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.platform.installation.CandidateMechanisms;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.service.SystemStatus;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Test-only (Gate C increment C14): every way into the development candidate. It takes the product's commands, so that the installed service
 * definitions start it unchanged, and adds offline maintenance, which replaces {@code migrate} and {@code init-archive}.
 */
public final class Candidate {

    public static final int EXIT_OK = 0;
    public static final int EXIT_REFUSED = 5;
    /** The process ended itself after an identity mismatch (OD-4). */
    public static final int EXIT_IDENTITY = 7;
    static final String USAGE = """
            Development candidate; disposable test installations only.
              serve | worker | status | create-admin | register-volume | init-volume | set-ingestion-volume   [--config=<installation.yml>]
              maintain --admin=<directory> --host-script=<file> --request=bootstrap --name=<archive name>
                                                        | transition --archive=<Archive ID> | maintain | reopen
                                                        | rebind --former-installation=<ID> --former-host=<ID>
                                                          --former-host-statement=<text> --restore-statement=<text>
            """;

    private final Map<String, String> environment;
    private final PrintStream out;
    private final CandidateMechanisms mechanisms;
    /** By the application's and the installation file's path. */
    private final BiFunction<Path, Path, HostActions> actions;
    private final Class<?>[] additional;

    Candidate(Map<String, String> environment, PrintStream out, CandidateMechanisms mechanisms, BiFunction<Path, Path, HostActions> actions,
              Class<?>... additional) {
        this.environment = environment;
        this.out = out;
        this.mechanisms = mechanisms;
        this.actions = actions;
        this.additional = additional;
    }

    /** @return the exit code, or null if the process goes on */
    Integer run(String... args) {
        Map<String, String> options = new HashMap<>();
        String command = args.length == 0 ? "help" : args[0];
        for (int i = 1; i < args.length; i++) {
            int eq = args[i].indexOf('=');
            if (!args[i].startsWith("--") || eq < 0) {
                out.println("Unexpected argument: " + args[i]);
                return EXIT_REFUSED;
            }
            options.put(args[i].substring(2, eq), args[i].substring(eq + 1));
        }
        try {
            return switch (command) {
                case "serve" -> serve(options);
                case "worker" -> worker(options);
                case "status", "create-admin", "register-volume", "init-volume", "set-ingestion-volume" -> administer(command, options);
                case "maintain" -> maintain(options);
                case "migrate", "init-archive" -> throw new CandidateRefused("'" + command + "' is not a way into this installation; use 'maintain'");
                default -> {
                    out.print(USAGE);
                    yield EXIT_OK;
                }
            };
        } catch (CandidateRefused | MaintenanceRefused | RuleViolationException | ConfigValidationException e) {
            out.println("REFUSED: " + e.getMessage());
            return EXIT_REFUSED;
        }
    }

    private Path configFile(Map<String, String> options) {
        String file = options.getOrDefault("config", environment.get("GAS_CONFIG"));
        if (file == null) {
            throw new CandidateRefused("No installation configuration file is given");
        }
        return Path.of(file);
    }

    private CandidateRuntime runtime(Map<String, String> options, String purpose) {
        return CandidateRuntime.establish(CandidateInstallation.load(configFile(options), environment), mechanisms, purpose);
    }

    private Integer serve(Map<String, String> options) {
        CandidateRuntime runtime = runtime(options, "web");
        runtime.check();
        // What is only unavailable may come; until then the pages say so and nothing can be written.
        if (runtime.mismatch()) {
            throw new CandidateRefused("Not admitted: " + runtime.problems());
        }
        var app = CandidateProcesses.startWeb(runtime, properties());
        watch(runtime);
        out.println("SERVING " + app.getEnvironment().getProperty("local.server.port"));
        return null;
    }

    private Integer worker(Map<String, String> options) {
        CandidateRuntime runtime = runtime(options, "worker");
        runtime.requireAdmitted();
        CandidateProcesses.startWorker(runtime, properties(), additional);
        watch(runtime);
        out.println("WORKING");
        return null;
    }

    private void watch(CandidateRuntime runtime) {
        runtime.watch(Duration.parse(System.getProperty("gas.candidate.identity-interval", "PT5S")), () -> System.exit(EXIT_IDENTITY));
    }

    /** Only how often things are looked at; for tests. */
    private static Map<String, Object> properties() {
        Map<String, Object> p = new HashMap<>();
        for (String name : new String[] {"gas.worker.heartbeat", "gas.worker.poll-interval", "gas.worker.recovery-interval"}) {
            if (System.getProperty(name) != null) {
                p.put(name, System.getProperty(name));
            }
        }
        return p;
    }

    /** The product's administrative commands: ordinary producers, not maintenance (contract s.6.1). */
    private Integer administer(String command, Map<String, String> options) {
        try (CandidateRuntime runtime = runtime(options, command)) {
            runtime.check();
            CoreServices core = runtime.services(new VolumeRoots(runtime.config().storageRoots()), Clock.systemUTC(), new PasswordHasher(), FaultPoints.NONE);
            SystemStatus status = core.systemStatus().check();
            if (command.equals("status")) {
                out.println("Schema " + status.schema().state() + " " + status.schema().currentVersion() + "; ready: " + status.ready());
                status.messages().forEach(out::println);
                return status.ready() ? EXIT_OK : EXIT_REFUSED;
            }
            if (!status.ready()) {
                throw new CandidateRefused("The archive is not ready: " + status.messages());
            }
            Actor actor = Actor.commandLine();
            switch (command) {
                case "create-admin" -> {
                    String name = option(options, "username");
                    String password = environment.get("GAS_NEW_ADMIN_PASSWORD");
                    if (password == null || password.isEmpty()) {
                        throw new CandidateRefused("GAS_NEW_ADMIN_PASSWORD is not set");
                    }
                    core.users().create(actor, name, name, Role.ADMINISTRATOR, password);
                }
                case "register-volume" -> out.println("Volume ID: " + core.volumes().register(actor, option(options, "name"), option(options, "purpose"),
                        null, true).volumeId());
                case "init-volume" -> core.preservation().volumes().initializeVolume(actor, id(options, "volume-id"));
                default -> core.preservation().volumes().setIngestionVolume(actor, core.archives().current().orElseThrow().version(),
                        id(options, "volume-id"), null);
            }
            out.println("DONE");
            return EXIT_OK;
        }
    }

    private Integer maintain(Map<String, String> options) {
        InstalledMaintenanceHost host = new InstalledMaintenanceHost(configFile(options), Path.of(option(options, "admin")), mechanisms, RunningExecutable.capture(),
                (application, config) -> actions != null ? actions.apply(application, config)
                        : new HostActions.Scripted(Path.of(option(options, "host-script")).toAbsolutePath(), application, config,
                                CandidateInstallation.load(config, Map.of()).fence().toAbsolutePath().getParent()));
        // Nothing is changed before this, not even the attempt record (finding 100-02).
        DisposableFixture.Database database;
        try (HikariDataSource admin = DataSources.createOnDemand(host.administrative(), "maintenance")) {
            database = host.admit(admin);
            // Alone from here on. The session that looked is noted like every other one of this tool's.
            host.holdRecord();
            host.recordAttempt(JdbcClient.create(admin).sql("SELECT pid, backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()")
                    .query((rs, n) -> new BackendId(rs.getInt(1), rs.getObject(2, OffsetDateTime.class).toInstant())).single(), "the look at the fixture");
        }
        try (HikariDataSource admin = DataSources.createOnDemand(host.administrative(), "maintenance")) {
            Maintenance tool = new Maintenance(host, DisposableFixture.only(admin, database), CandidateCorpus.read(), host.adminRole(), host.runtimeRole(), Duration.ofSeconds(30),
                    Duration.ofSeconds(1));
            Maintenance.Request request = switch (option(options, "request")) {
                case "bootstrap" -> new Maintenance.Bootstrap(option(options, "name"));
                case "transition" -> new Maintenance.Transition(id(options, "archive"));
                case "maintain" -> new Maintenance.Maintain();
                case "rebind" -> new Maintenance.Rebind(option(options, "former-installation"), option(options, "former-host"),
                        option(options, "former-host-statement"), option(options, "restore-statement"));
                case "reopen" -> null;
                default -> throw new CandidateRefused("Unknown request");
            };
            if (request == null) {
                tool.reopen();
                out.println("DONE reopened");
            } else {
                Maintenance.Completed c = tool.run(request);
                out.println("DONE attempt " + c.attemptId() + " archive " + c.archiveId() + " schema " + c.schemaVersion());
            }
            return EXIT_OK;
        }
    }

    private static String option(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw new CandidateRefused("--" + name + "=<value> is needed");
        }
        return value;
    }

    private static UUID id(Map<String, String> options, String name) {
        try {
            return UUID.fromString(option(options, name));
        } catch (IllegalArgumentException e) {
            throw new CandidateRefused("--" + name + " is not an ID");
        }
    }
}
