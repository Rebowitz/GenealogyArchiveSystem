package org.genealogyarchive.candidate;

import org.genealogyarchive.testsupport.TestDatabase;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * One disposable installation of the candidate: a throwaway database with its own two roles, its directories and files, and each of its
 * commands and services in a real process of its own ({@link FixtureMain}) with the real fence, host identifier and process identity.
 */
final class CandidateFixture implements AutoCloseable {

    static final String INSTALLATION = "candidate-test-installation";
    /** This process's own, with its class directories as one file: a process starts several times faster from that. */
    private static final String CLASS_PATH = classPath();
    static final Path PACKAGE = Path.of(CLASS_PATH.substring(0, CLASS_PATH.indexOf(java.io.File.pathSeparator)));

    final TestDatabase db;
    final TestDatabase.Roles roles;
    final Path etc;
    final Path admin;
    final Path config;
    final Path application;
    final Path target;
    final Path fence;
    /** As the server's administrator, who is no part of the installation. */
    final JdbcClient sql;
    private final Path storage;
    /** Where uploads are staged; an existing archive has its own. */
    Path staging;
    private boolean observable;
    private boolean watching;
    private final List<Proc> processes = new ArrayList<>();
    private final String token = DisposableFixture.TOKEN_PREFIX + UUID.randomUUID();

    CandidateFixture(Path directory, TestDatabase db, TestDatabase.Roles roles) throws IOException {
        this.db = db;
        this.roles = roles;
        Path dir = directory.toRealPath();
        etc = Files.createDirectories(dir.resolve("etc"));
        admin = Files.createDirectories(dir.resolve("admin"));
        storage = Files.createDirectories(dir.resolve("storage"));
        staging = storage.resolve("staging"); // made by the product itself, closed to other accounts
        config = etc.resolve("installation.yml");
        application = Files.writeString(Files.createDirectories(dir.resolve("app")).resolve(InstalledMaintenanceHost.APPLICATION), "the application as it was before");
        // The package that the processes really run from.
        target = Files.copy(PACKAGE, admin.resolve("target.jar"));
        fence = Files.createFile(etc.resolve("installation.fence"));
        Files.createLink(etc.resolve("installation.fence.anchor"), fence);
        sql = JdbcClient.create(new DriverManagerDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                Connection c = db.connectAsDba();
                c.setSchema("gas"); // the schema's triggers rely on it
                return c;
            }
        });
        sql.sql("COMMENT ON DATABASE " + db.name() + " IS '" + token + "'").update();
        for (String role : List.of(roles.adminRole(), roles.runtimeRole())) {
            sql.sql("COMMENT ON ROLE " + role + " IS '" + token + "'").update();
        }
        Files.writeString(etc.resolve(FixtureActions.UNITS), application + "\n" + config + "\n");
        for (Path marked : List.of(etc, admin, application.getParent())) {
            mark(marked);
        }
        Files.writeString(etc.resolve(CandidateInstallation.FILE_NAME), "installation.id=" + INSTALLATION + "\nfence=" + fence + "\n");
        Files.writeString(etc.resolve("db-password"), "the former password\n");
        Files.writeString(admin.resolve("admin-password"), db.password());
        Files.writeString(admin.resolve("runtime-password"), db.password());
        Files.writeString(admin.resolve("backup"), "a backup of database and storage");
        Files.writeString(admin.resolve(InstalledMaintenanceHost.FILE_NAME), """
                admin.role=%s
                admin.passwordFile=%s
                runtime.role=%s
                runtime.passwordFile=%s
                service.passwordFile=%s
                application=%s
                target=%s
                checkpoint=%s
                exclusion.statement=no other installation was ever connected to this test database
                """.formatted(roles.adminRole(), admin.resolve("admin-password"), roles.runtimeRole(), admin.resolve("runtime-password"),
                etc.resolve("db-password"), application, target, admin.resolve("backup")));
        configure(null, null);
    }

    private static String classPath() {
        List<String> entries = new ArrayList<>(List.of(System.getProperty("java.class.path").split(java.io.File.pathSeparator)));
        try {
            Path jar = Files.createTempFile("gas-candidate-classes", ".jar");
            jar.toFile().deleteOnExit();
            Set<String> names = new HashSet<>();
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(jar))) {
                for (String entry : entries) {
                    Path directory = Path.of(entry);
                    if (!Files.isDirectory(directory)) {
                        continue;
                    }
                    try (Stream<Path> files = Files.walk(directory)) {
                        for (Path f : files.toList()) {
                            // With the directories, by which migrations are found.
                            String name = directory.relativize(f).toString().replace('\\', '/') + (Files.isDirectory(f) ? "/" : "");
                            if (name.length() > 1 && names.add(name)) {
                                out.putNextEntry(new ZipEntry(name));
                                if (Files.isRegularFile(f)) {
                                    Files.copy(f, out);
                                }
                                out.closeEntry();
                            }
                        }
                    }
                }
            }
            entries.removeIf(e -> Files.isDirectory(Path.of(e)));
            entries.add(0, jar.toString());
            return String.join(java.io.File.pathSeparator, entries);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static CandidateFixture fresh(Path directory) throws IOException {
        TestDatabase db = TestDatabase.createFresh();
        try {
            return new CandidateFixture(directory, db, db.provisionNew());
        } catch (IOException | RuntimeException e) {
            db.close();
            throw e;
        }
    }

    /** The installation file as an administrator writes it. @param root null while there is no volume */
    void configure(UUID volume, Path root) throws IOException {
        String user = Files.exists(config) ? CandidateInstallation.load(config, java.util.Map.of()).config().database().username() : "former_role";
        Files.writeString(config, """
                database:
                  url: '%s'
                  username: '%s'
                  passwordFile: '%s'
                server:
                  bindAddress: 127.0.0.1
                  port: 0
                logging:
                  format: text
                files:
                  stagingDirectory: '%s'
                  cacheDirectory: '%s'
                """.formatted(db.url(), user, etc.resolve("db-password"), staging,
                Files.createDirectories(storage.resolve("cache"))) + (root == null ? "" : "storageRoots:\n  '" + volume + "': '" + root + "'\n"));
        mark(staging);
        mark(storage.resolve("cache"));
        if (root != null) {
            mark(root);
        }
    }

    void mark(Path directory) throws IOException {
        Files.writeString(DisposableFixture.witness(directory), token);
    }

    Path newRoot() throws IOException {
        return Files.createDirectories(storage.resolve("volume"));
    }

    // ---- processes ---------------------------------------------------------------------------------------------------------------

    /** @param properties {@code name=value} system properties */
    Proc start(List<String> properties, String... args) throws IOException {
        if (List.of("maintain", "serve", "worker").contains(args[0])) {
            watch(!args[0].equals("maintain"));
        }
        List<String> command = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElseThrow(), "-XX:TieredStopAtLevel=1",
                "-XX:+UseSerialGC", "-Xmx256m", "-Dgas.lockOrderGuard=true", "-Dgas.candidate.identity-interval=PT1S",
                "-Dgas.worker.heartbeat=PT1S",
                "-Dgas.worker.poll-interval=PT0.2S", "-Dgas.worker.recovery-interval=PT1S"));
        properties.forEach(p -> command.add("-D" + p));
        command.addAll(List.of("-cp", CLASS_PATH, FixtureMain.class.getName()));
        command.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(command).redirectErrorStream(true);
        b.environment().keySet().removeIf(k -> k.startsWith("GAS_"));
        b.environment().put("GAS_CONFIG", config.toString());
        b.environment().put("GAS_NEW_ADMIN_PASSWORD", "a long test password 1");
        Proc p = new Proc(b.start());
        processes.add(p);
        return p;
    }

    Proc start(String... args) throws IOException {
        return start(List.of(), args);
    }

    /** Runs a command to its end. */
    Proc run(String... args) throws Exception {
        Proc p = start(args);
        p.end();
        return p;
    }

    /** Runs a command that has to succeed. */
    String done(String... args) throws Exception {
        Proc p = run(args);
        if (p.process.exitValue() != 0) {
            throw new AssertionError(String.join(" ", args) + " ended with " + p.process.exitValue() + ":\n" + p.said());
        }
        return p.said();
    }

    String[] maintain(String... request) {
        List<String> args = new ArrayList<>(List.of("maintain", "--admin=" + admin));
        args.addAll(List.of(request));
        return args.toArray(String[]::new);
    }

    /** A volume, an administrator and an ingestion destination, all by the commands an administrator uses. */
    UUID prepare() throws Exception {
        done("create-admin", "--username=admin1");
        String said = done("register-volume", "--name=Primary", "--purpose=primary");
        UUID volume = UUID.fromString(said.lines().filter(l -> l.startsWith("Volume ID: ")).findFirst().orElseThrow().substring(11));
        configure(volume, newRoot());
        done("init-volume", "--volume-id=" + volume);
        done("set-ingestion-volume", "--volume-id=" + volume);
        return volume;
    }

    /**
     * Observes the operation rows from outside: the runtime role can neither write nor read these tables. Allowed without ownership are
     * only the receiver's renewal and the abandonment of a stopped upload (contract s.5.3).
     */
    void observe() {
        sql.sql("""
                CREATE SCHEMA c14;
                CREATE TABLE c14.taken (operation_id uuid, instance uuid, host text, pid bigint, process text, session_role text);
                CREATE TABLE c14.unowned (operation_id uuid, change text);
                CREATE FUNCTION c14.watch() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog AS $$
                DECLARE
                    token CONSTANT text[] := ARRAY['effect_owner_instance', 'effect_owner_host', 'effect_owner_pid',
                        'effect_owner_started_at', 'effect_owner_process_id', 'effect_interval_id'];
                BEGIN
                    IF NEW.effect_interval_id IS NOT NULL AND NEW.effect_interval_id IS DISTINCT FROM OLD.effect_interval_id THEN
                        INSERT INTO c14.taken VALUES (NEW.operation_id, NEW.effect_owner_instance, NEW.effect_owner_host, NEW.effect_owner_pid,
                            NEW.effect_owner_process_id, session_user);
                    END IF;
                    IF OLD.effect_interval_id IS NULL AND to_jsonb(OLD) - token <> to_jsonb(NEW) - token
                       AND to_jsonb(OLD) - 'receiver_alive_at' <> to_jsonb(NEW) - 'receiver_alive_at'
                       AND NOT (OLD.state = 'RECEIVING' AND NEW.state = 'ABANDONED'
                                AND NEW.message LIKE 'The process receiving this upload stopped%') THEN
                        INSERT INTO c14.unowned VALUES (NEW.operation_id, OLD.state || ' -> ' || NEW.state);
                    END IF;
                    RETURN NULL;
                END
                $$;
                REVOKE EXECUTE ON FUNCTION c14.watch() FROM PUBLIC;
                """).update();
        observable = true;
        watch(true);
    }

    /** Maintenance rightly refuses a trigger that is not its own, so it is there only while services run. */
    private void watch(boolean on) {
        if (observable && on != watching) {
            sql.sql(on ? "CREATE TRIGGER c14_watch AFTER UPDATE ON gas.file_operation FOR EACH ROW EXECUTE FUNCTION c14.watch()"
                    : "DROP TRIGGER c14_watch ON gas.file_operation").update();
            watching = on;
        }
    }

    List<String> unowned() {
        return sql.sql("SELECT operation_id || ' ' || change FROM c14.unowned").query(String.class).list();
    }

    /** Ends what a test left running. */
    void stopAll() {
        processes.forEach(p -> p.process.destroyForcibly());
        processes.forEach(p -> p.process.onExit().orTimeout(30, TimeUnit.SECONDS).join());
        processes.clear();
    }

    String mode() {
        return sql.sql("SELECT mode FROM gas.installation_state").query(String.class).single();
    }

    boolean runtimeOpen() {
        return sql.sql("SELECT rolcanlogin FROM pg_roles WHERE rolname = :r").param("r", roles.runtimeRole()).query(Boolean.class).single();
    }

    List<String> receipts() {
        return sql.sql("SELECT kind FROM gas.maintenance_receipt ORDER BY at").query(String.class).list();
    }

    @Override
    public void close() {
        stopAll();
        db.close();
    }

    static final class Proc {
        final Process process;
        private final List<String> lines = new CopyOnWriteArrayList<>();
        private final Thread reader;

        private Proc(Process process) {
            this.process = process;
            BufferedReader in = process.inputReader(StandardCharsets.UTF_8);
            reader = Thread.ofPlatform().daemon().start(() -> {
                try {
                    for (String line = in.readLine(); line != null; line = in.readLine()) {
                        lines.add(line);
                    }
                } catch (IOException e) {
                    lines.add("(output lost: " + e + ")");
                }
            });
        }

        String said() {
            return String.join("\n", lines);
        }

        /** Waits for a line that begins like this and returns the rest of it. */
        String await(String beginning) throws Exception {
            Predicate<String> found = l -> l.startsWith(beginning);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
            while (lines.stream().noneMatch(found)) {
                if (!process.isAlive() && !reader.isAlive() || System.nanoTime() > deadline) {
                    throw new AssertionError("no '" + beginning + "' from the process:\n" + said());
                }
                Thread.sleep(50);
            }
            return lines.stream().filter(found).findFirst().orElseThrow().substring(beginning.length()).strip();
        }

        int end() throws Exception {
            if (!process.waitFor(120, TimeUnit.SECONDS)) {
                throw new AssertionError("the process did not end:\n" + said());
            }
            reader.join(10_000);
            return process.exitValue();
        }

        void kill() throws Exception {
            process.destroyForcibly();
            end();
        }
    }
}
