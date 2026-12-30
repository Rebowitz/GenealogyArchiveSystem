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
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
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
    private static final Set<String> KEYS = Set.of("admin.role", "admin.passwordFile", "runtime.role", "runtime.passwordFile", "service.passwordFile",
            "application", "target", "checkpoint", "exclusion.statement");
    private static final Pattern USERNAME = Pattern.compile("(?m)^([ \\t]+username:[ \\t]*)(\\S.*?)[ \\t]*$");
    private static final Pattern PASSWORD_FILE = Pattern.compile("(?m)^[ \\t]+passwordFile:[ \\t]*(\\S.*?)[ \\t]*$");

    private final Path configFile;
    private final Path directory;
    private final CandidateMechanisms mechanisms;
    private final HostActions actions;
    private final Properties settings;
    private AttemptRecord record;
    private Supplier<Optional<String>> fence = () -> Optional.of("it was not taken");

    InstalledMaintenanceHost(Path configFile, Path directory, CandidateMechanisms mechanisms, java.util.function.Function<Path, HostActions> actions) {
        this.configFile = configFile.toAbsolutePath();
        this.directory = directory;
        this.mechanisms = mechanisms;
        requirePrivate(directory);
        Path file = directory.resolve(FILE_NAME);
        requirePrivate(file);
        this.settings = CandidateInstallation.properties(file, KEYS);
        // Looked at before anything is touched: an application that others could replace is not installed at the end either.
        try {
            mechanisms.requireProtected(path("application").getParent());
        } catch (NotEstablishedException e) {
            throw new MaintenanceRefused(e.getMessage(), e);
        }
        this.actions = actions.apply(path("application"));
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
        return Path.of(setting(key));
    }

    String adminRole() {
        return setting("admin.role");
    }

    String runtimeRole() {
        return setting("runtime.role");
    }

    /** The installation's database, as the administrative role. */
    DatabaseSettings administrative() {
        return new DatabaseSettings(installation().config().database().jdbcUrl(), adminRole(), secret("admin.passwordFile"), 4);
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
        return CandidateInstallation.load(configFile, Map.of());
    }

    // ---- the record ------------------------------------------------------------------------------------------------------------

    @Override
    public void holdRecord() {
        if (record == null) {
            record = AttemptRecord.hold(directory);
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
        return "sha256:" + digest(path("target"));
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

    /** While frozen, the application is kept aside under another name; ending the freeze puts it in place. */
    private Path installedApplication() {
        Path application = path("application");
        Path frozen = application.resolveSibling(application.getFileName() + ".frozen");
        boolean inPlace = Files.exists(application, LinkOption.NOFOLLOW_LINKS);
        if (inPlace == Files.exists(frozen, LinkOption.NOFOLLOW_LINKS)) {
            throw new MaintenanceRefused(inPlace ? "both " + application + " and " + frozen + " exist" : application + " is missing");
        }
        return inPlace ? application : frozen;
    }

    @Override
    public void installLaunchArtifacts() {
        Path installed = installedApplication();
        if (launchArtifactsProblem().isPresent()) {
            try (InputStream target = Files.newInputStream(path("target"))) {
                ProtectedFiles.replace(installed, target);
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
        actions.unfreeze();
    }
}
