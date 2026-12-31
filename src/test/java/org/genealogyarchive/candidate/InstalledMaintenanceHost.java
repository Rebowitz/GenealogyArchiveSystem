package org.genealogyarchive.candidate;

import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.InstallationConfigLoader;
import org.genealogyarchive.config.Secret;
import org.genealogyarchive.data.ownership.BackendId;
import org.genealogyarchive.data.ownership.MaintenanceHost;
import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.files.VolumeMarker;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.platform.installation.CandidateMechanisms;
import org.genealogyarchive.platform.installation.InstallationFence;
import org.genealogyarchive.platform.installation.NotEstablishedException;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@link MaintenanceHost} for an installation made by the product's installers, on Linux and Windows. What the two have in common is here;
 * what the service manager does or knows comes from {@link HostActions}. Development only: test sources, for disposable installations.
 *
 * <p>The administrator's settings are in {@value #FILE_NAME} in a directory of the administrators' own, with the attempt record, the
 * reports and both passwords. No service can read there, and nothing there is copied out but the runtime role's password.
 *
 * <p>That storage requests of an ended process are settled is never established here: {@link #storageExclusion} stays empty, so
 * its tokens stay (D4-50B).
 */
public final class InstalledMaintenanceHost implements MaintenanceHost {

    public static final String FILE_NAME = "maintenance.properties";
    /** The one file that the installed services start, and that {@link HostActions} set aside and put back; the installers use no other. */
    static final String APPLICATION = "genealogy-archive.jar";
    private static final Set<String> KEYS = Set.of("admin.role", "admin.passwordFile", "runtime.role", "runtime.passwordFile", "service.passwordFile",
            "application", "target", "checkpoint", "exclusion.statement");
    private static final List<String> PATHS = List.of("admin.passwordFile", "runtime.passwordFile", "service.passwordFile", "application", "target", "checkpoint");
    private static final Pattern USERNAME = Pattern.compile("(?m)^([ \\t]+username:[ \\t]*)(\\S.*?)[ \\t]*$");
    private static final Pattern PASSWORD_FILE = Pattern.compile("(?m)^[ \\t]+passwordFile:[ \\t]*(\\S.*?)[ \\t]*$");
    /** The product's loader shortens such a path by its text alone, so what the file says would not be what is examined. */
    private static final Pattern WAY_BACK = Pattern.compile("(?m)[\\\\/]\\.\\.?(?:[\\\\/'\"\\s]|$)");

    private final Path configFile;
    private final Path directory;
    private final CandidateMechanisms mechanisms;
    private final HostActions actions;
    private final Properties settings;
    private final RunningExecutable running;
    private final Path application;
    /** What was established to belong to the disposable installation; null until {@link #admit}. */
    private Admitted admitted;
    private AttemptRecord record;
    private Supplier<Optional<String>> fence = () -> Optional.of("it was not taken");

    /** @param config as it was read; everything in it that decides what is changed has to stay so */
    private record Admitted(DisposableFixture.Database database, String url, Map<String, Path> directories) {
    }

    InstalledMaintenanceHost(Path configFile, Path directory, CandidateMechanisms mechanisms, RunningExecutable running,
                             BiFunction<Path, Path, HostActions> actions) {
        this.running = running;
        this.configFile = DisposableFixture.exact("installation file", configFile);
        this.directory = DisposableFixture.exact("directory of the attempt record", directory);
        this.mechanisms = mechanisms;
        requirePrivate(directory);
        Path file = directory.resolve(FILE_NAME);
        requirePrivate(file);
        this.settings = CandidateInstallation.properties(file, KEYS);
        PATHS.forEach(this::path); // also those that are used only later
        this.application = path("application");
        if (!application.getFileName().toString().equals(APPLICATION)) {
            throw new MaintenanceRefused("The application " + application + " is not what the installed services run; that is always named "
                    + APPLICATION);
        }
        // Looked at before anything is touched: an application that others could replace is not installed at the end either.
        try {
            mechanisms.requireProtected(application.getParent());
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused(e.getMessage(), e);
        }
        this.actions = actions.apply(application, this.configFile);
    }

    /**
     * Finding 100-02: establishes, by looking only, that everything this maintenance would change belongs to one disposable installation. Until
     * then nothing is changed, not even the attempt record.
     *
     * @param admin the administrative role's connections to where the configuration leads now
     * @return the database that was examined; no other may be used
     * @throws CandidateRefused if any target is not established as disposable
     * @throws MaintenanceRefused if this process, the target and the services do not belong together
     */
    DisposableFixture.Database admit(DataSource admin) {
        CandidateInstallation i = CandidateInstallation.load(configFile, Map.of());
        DisposableFixture.Database database = DisposableFixture.database(admin);
        DisposableFixture.requireRoles(admin, database, Set.of(adminRole(), runtimeRole()));
        admitted = new Admitted(database, i.config().database().jdbcUrl(), DisposableFixture.requireMarked(database, directories(i)));
        boolean established = false;
        try {
            requireTargets(i);
            if (!Files.isRegularFile(installedApplication(), LinkOption.NOFOLLOW_LINKS)) {
                throw new MaintenanceRefused(application + " is not a file");
            }
            actions.observeTargets();
            executable();
            established = true;
        } finally {
            if (!established) {
                admitted = null;
            }
        }
        return database;
    }

    /** Every directory in which maintenance, or a service it lets start again, changes something. */
    private Map<String, Path> directories(CandidateInstallation i) {
        Map<String, Path> all = new HashMap<>(DisposableFixture.directories(i.config()));
        all.put("directory of the installation's settings", configFile.getParent());
        all.put("directory of the fence", DisposableFixture.exact("fence", i.fence()).getParent());
        all.put("directory of the attempt record", directory);
        all.put("directory of the application", application.getParent());
        all.put("directory of the services' password", path("service.passwordFile").getParent());
        return all;
    }

    private void requireTargets(CandidateInstallation i) {
        if (admitted == null) {
            throw new MaintenanceRefused("What is to be maintained was not established to be disposable");
        }
        if (WAY_BACK.matcher(read(configFile)).find()) {
            throw new CandidateRefused("A path in " + configFile + " is not a canonical absolute path ('.' or '..')");
        }
        if (!i.config().database().jdbcUrl().equals(admitted.url)
                || !DisposableFixture.requireMarked(admitted.database, directories(i)).equals(admitted.directories)) {
            throw new MaintenanceRefused("The installation is no longer configured for what was established to be disposable");
        }
        for (Path file : List.of(configFile, i.file(), i.fence(), application, frozenApplication(), path("service.passwordFile"),
                directory.resolve(AttemptRecord.FILE_NAME), configFile.resolveSibling(ExitWitness.FILE_NAME))) {
            DisposableFixture.exact("file", file);
        }
    }

    /** Before each change on the host. */
    private void requireTargets() {
        installation();
    }

    private void requirePrivate(Path object) {
        try {
            mechanisms.requirePrivate(object);
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused(e.getMessage(), e);
        }
    }

    private String setting(String key) {
        return CandidateInstallation.required(settings, key, directory.resolve(FILE_NAME));
    }

    private Path path(String key) {
        return DisposableFixture.exact(key, Path.of(setting(key)));
    }

    String adminRole() {
        return setting("admin.role");
    }

    String runtimeRole() {
        return setting("runtime.role");
    }

    /** The installation's database, as the administrative role. */
    DatabaseSettings administrative() {
        String url = admitted != null ? admitted.url : CandidateInstallation.load(configFile, Map.of()).config().database().jdbcUrl();
        return new DatabaseSettings(url, adminRole(), secret("admin.passwordFile"), 4);
    }

    private Secret secret(String key) {
        Path file = path(key);
        requirePrivate(file);
        try {
            return Secret.of(Files.readString(file, StandardCharsets.UTF_8).strip());
        } catch (IOException e) {
            throw new MaintenanceRefused(file + " cannot be read", e);
        }
    }

    /** Without the environment, so that a password can only come from the file that the services read. */
    CandidateInstallation installation() {
        CandidateInstallation i = CandidateInstallation.load(configFile, Map.of());
        requireTargets(i);
        return i;
    }

    // ---- the record ------------------------------------------------------------------------------------------------------------

    @Override
    public void holdRecord() {
        if (record == null) {
            requireTargets();
            record = AttemptRecord.hold(directory, new ExitWitness(configFile.getParent()));
        }
    }

    private AttemptRecord record() {
        if (record == null) {
            throw new MaintenanceRefused("The attempt record was not taken");
        }
        return record;
    }

    @Override
    public void recordAttempt(BackendId backend, String transition) {
        record().session(backend);
    }

    @Override
    public Set<BackendId> recordedAttempts() {
        return record().sessions();
    }

    @Override
    public void recordTransition(Attempted transition) {
        record().transition(transition);
    }

    @Override
    public Optional<Attempted> recordedTransition(UUID receiptId) {
        return record().transition(receiptId);
    }

    @Override
    public Optional<Exit> pendingExit() {
        return record().exit();
    }

    @Override
    public void reopened(Reopening action) {
        record().reopened(action);
    }

    @Override
    public void closeExit() {
        record().closeExit();
    }

    // ---- facts -----------------------------------------------------------------------------------------------------------------

    @Override
    public Configuration configuration() {
        CandidateInstallation i = installation();
        try {
            mechanisms.requireProtected(i.file());
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused(e.getMessage(), e);
        }
        return new Configuration(i.installationId(), i.expectedArchiveId());
    }

    @Override
    public String hostId() {
        try {
            return mechanisms.hostId();
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused("The host is not identified: " + e.getMessage(), e);
        }
    }

    @Override
    public String executable() {
        return "sha256:" + target();
    }

    /**
     * Finding 100-03: what this process runs, found from itself. The authorized target has to be the same package; that it is named in the
     * settings says nothing about which tool this is.
     */
    private String target() {
        try {
            mechanisms.requireProtected(running.file());
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused("The executable of this process is not identified: " + e.getMessage(), e);
        }
        String own = running.sha256();
        String target = digest(path("target"));
        if (!target.equals(own)) {
            throw new MaintenanceRefused("This tool is sha256:" + own + " (" + running.file() + "), the target " + path("target") + " is sha256:" + target
                    + "; an installation is maintained only by the package it is maintained to");
        }
        return own;
    }

    private static String digest(Path file) {
        try {
            return ProtectedFiles.sha256(file);
        } catch (IOException e) {
            throw new MaintenanceRefused(file + " cannot be read", e);
        }
    }

    @Override
    public String operator() {
        String behind = System.getenv("SUDO_USER");
        return System.getProperty("user.name") + (behind == null ? "" : " for " + behind);
    }

    /** The administrator names a file that a coherent backup of database and storage produced; it is identified, not examined. */
    @Override
    public String checkpoint() {
        Path file = path("checkpoint");
        return "checkpoint " + file.getFileName() + ", sha256 " + digest(file);
    }

    @Override
    public Optional<String> storageExclusion() {
        return Optional.empty();
    }

    @Override
    public Map<UUID, UUID> volumeArchives() {
        Map<UUID, UUID> found = new HashMap<>();
        installation().config().storageRoots().forEach((volume, root) -> {
            try {
                VolumeMarker marker = VolumeMarker.readFrom(root);
                if (marker.volumeId().equals(volume)) {
                    found.put(volume, marker.archiveId());
                }
            } catch (IOException e) {
                // Left out: whoever needs it refuses.
            }
        });
        return found;
    }

    // ---- entry -----------------------------------------------------------------------------------------------------------------

    @Override
    public String freeze() {
        requireTargets();
        return actions.freeze();
    }

    @Override
    public Optional<String> freezeProblem() {
        return problem(actions::observeFrozen);
    }

    private static Optional<String> problem(Runnable observation) {
        try {
            observation.run();
            return Optional.empty();
        } catch (RuntimeException e) {
            return Optional.of(String.valueOf(e.getMessage()));
        }
    }

    @Override
    public String excludeProducers() {
        String services = actions.observeFrozen();
        if (fence.get().isPresent()) {
            try {
                fence = mechanisms.hold(installation().fence(), InstallationFence.Mode.EXCLUSIVE);
            } catch (NotEstablishedException e) {
                throw new MaintenanceRefused("The installation fence is not free: " + e.getMessage(), e);
            }
        }
        return services + "; exclusive fence held; operator: " + setting("exclusion.statement");
    }

    @Override
    public Optional<String> fenceProblem() {
        return fence.get();
    }

    // ---- what is written ---------------------------------------------------------------------------------------------------------

    @Override
    public void configureExpectedArchive(UUID archiveId) {
        CandidateInstallation i = installation();
        if (i.expectedArchiveId().isPresent()) {
            if (!i.expectedArchiveId().get().equals(archiveId)) {
                throw new MaintenanceRefused("Another expected Archive ID is configured");
            }
            return;
        }
        write(i.file(), read(i.file()).stripTrailing() + "\n" + CandidateInstallation.EXPECTED_ARCHIVE + "=" + archiveId + "\n");
    }

    @Override
    public void keepReport(String text, String sha256) {
        requireTargets();
        Path file = directory.resolve("report-" + sha256 + ".txt");
        try {
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS) && digest(file).equals(sha256)) {
                return;
            }
            Files.deleteIfExists(file); // incomplete, from an interrupted run
            try (FileChannel out = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                ProtectedFiles.write(out, ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
                out.force(true);
            }
            SafeFiles.flushDirectory(directory);
        } catch (IOException e) {
            throw new MaintenanceRefused("The report could not be kept", e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new MaintenanceRefused(file + " cannot be read", e);
        }
    }

    private static void write(Path file, String text) {
        try {
            ProtectedFiles.replace(file, text);
        } catch (IOException e) {
            throw new MaintenanceRefused(file + " could not be replaced", e);
        }
    }

    // ---- exit --------------------------------------------------------------------------------------------------------------------

    private Path frozenApplication() {
        return application.resolveSibling(application.getFileName() + ".frozen");
    }

    /** While frozen, the application is kept aside under another name; ending the freeze puts it in place. */
    private Path installedApplication() {
        Path frozen = frozenApplication();
        boolean inPlace = Files.exists(application, LinkOption.NOFOLLOW_LINKS);
        if (inPlace == Files.exists(frozen, LinkOption.NOFOLLOW_LINKS)) {
            throw new MaintenanceRefused(inPlace ? "both " + application + " and " + frozen + " exist" : application + " is missing");
        }
        return inPlace ? application : frozen;
    }

    @Override
    public void installLaunchArtifacts() {
        requireTargets();
        String expected = target();
        Path installed = installedApplication();
        if (launchArtifactsProblem().isPresent()) {
            try (InputStream target = Files.newInputStream(path("target"))) {
                ProtectedFiles.replace(installed, target, expected);
            } catch (IOException e) {
                throw new MaintenanceRefused("The application could not be installed", e);
            }
        }
        refuse(launchArtifactsProblem());
    }

    @Override
    public Optional<String> launchArtifactsProblem() {
        return problem(() -> {
            Path installed = installedApplication();
            try {
                mechanisms.requireProtected(installed);
            } catch (NotEstablishedException e) {
                throw new MaintenanceRefused(e.getMessage(), e);
            }
            String found = "sha256:" + digest(installed);
            if (!found.equals(executable())) {
                throw new MaintenanceRefused(installed + " is " + found + ", not " + executable());
            }
        });
    }

    @Override
    public void configureRuntimeCredential() {
        requireTargets();
        if (runtimeCredentialProblem().isPresent()) {
            write(path("service.passwordFile"), secret("runtime.passwordFile").reveal() + "\n");
            String text = read(configFile);
            Matcher m = USERNAME.matcher(text);
            if (m.results().count() != 1) {
                throw new MaintenanceRefused(configFile + " does not have exactly one line with the database user");
            }
            write(configFile, USERNAME.matcher(text).replaceFirst("$1'" + Matcher.quoteReplacement(runtimeRole()) + "'"));
        }
        refuse(runtimeCredentialProblem());
    }

    @Override
    public Optional<String> runtimeCredentialProblem() {
        return problem(() -> {
            InstallationConfig now = installation().config();
            if (!now.database().username().equals(runtimeRole())) {
                throw new MaintenanceRefused("the services are configured for role " + now.database().username());
            }
            var named = PASSWORD_FILE.matcher(read(configFile)).results().map(r -> r.group(1).replaceAll("^['\"]|['\"]$", "")).toList();
            if (named.size() != 1 || !Path.of(named.get(0)).equals(path("service.passwordFile"))) {
                throw new MaintenanceRefused("the services read their password from " + named);
            }
            if (!now.database().password().reveal().equals(secret("runtime.passwordFile").reveal())) {
                throw new MaintenanceRefused("the services do not have the password of the runtime role");
            }
            secret("admin.passwordFile"); // still private
        });
    }

    private static void refuse(Optional<String> problem) {
        problem.ifPresent(p -> {
            throw new MaintenanceRefused(p);
        });
    }

    @Override
    public void unfreeze() {
        requireTargets();
        actions.unfreeze();
    }
}
