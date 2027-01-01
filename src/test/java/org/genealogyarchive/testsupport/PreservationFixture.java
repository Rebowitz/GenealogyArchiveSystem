package org.genealogyarchive.testsupport;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.security.AppUser;
import org.genealogyarchive.security.PasswordHasher;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A ready Phase 2 archive for tests: migrated database, initialized archive, one registered and
 * initialized Storage Volume chosen as the ingestion destination, staging and cache directories,
 * Administrator/Editor/Viewer actors, and scripted fault points.
 */
public final class PreservationFixture implements AutoCloseable {

    public final TestDatabase db;
    public final HikariDataSource ds;
    /** What the services use: {@link #ds}, unless {@link #deployBy} says otherwise. */
    private final HikariDataSource serviceDs;
    /** As in the product's processes. */
    private final HikariDataSource renewals;
    private static volatile Deployment deployment;

    /**
     * Runs the accepted writers with other privileges (Gate C increment C13).
     *
     * @param database a migrated database without an archive
     * @param services the services' connections to it
     * @param atEnd    looks at the database as the test left it
     * @param assembly how the services are assembled; null for the product's own assembly
     */
    public record Deployment(java.util.function.Supplier<TestDatabase> database, java.util.function.Function<TestDatabase, HikariDataSource> services,
                             java.util.function.Consumer<javax.sql.DataSource> atEnd, Assembly assembly) {
        public Deployment(java.util.function.Supplier<TestDatabase> database, java.util.function.Function<TestDatabase, HikariDataSource> services,
                          java.util.function.Consumer<javax.sql.DataSource> atEnd) {
            this(database, services, atEnd, null);
        }
    }

    /** Services of the fixture's archive, with these roots and settings, over connections of their own (Gate C increment C14). */
    @FunctionalInterface
    public interface Assembly {
        CoreServices assemble(PreservationFixture fixture, Map<UUID, Path> roots, FileSettings settings);
    }

    private CoreServices assemble(Map<UUID, Path> roots) {
        return deployment != null && deployment.assembly() != null ? deployment.assembly().assemble(this, roots, settings)
                : CoreServices.create(serviceDs, renewals, new VolumeRoots(roots), Clock.systemUTC(), new PasswordHasher(4), settings, faults);
    }
    public final Path dir;
    public final Path volumeRoot;
    public final Path staging;
    public final Path cache;
    public final UUID volumeId;
    public final ScriptedFaults faults = new ScriptedFaults();
    public final Actor admin;
    public final Actor editor;
    public final Actor viewer;
    private final AtomicInteger keys = new AtomicInteger();
    private CoreServices services;
    private FileSettings settings;

    /** For the fixtures created from now on; null for the ordinary ones. */
    public static void deployBy(Deployment how) {
        deployment = how;
    }

    /** The services' connections, which may have fewer privileges than {@link #ds}. */
    public HikariDataSource serviceDataSource() {
        return serviceDs;
    }

    /** A ready archive in {@code db}, which is empty and is closed with the fixture. */
    public static PreservationFixture in(TestDatabase db, Path tempDir) throws IOException {
        return new PreservationFixture(db, tempDir, 0);
    }

    private PreservationFixture(Path dir, int poolSize) throws IOException {
        this(deployment == null ? TestDatabase.createFresh() : deployment.database().get(), dir, poolSize);
    }

    private PreservationFixture(TestDatabase db, Path dir, int poolSize) throws IOException {
        // The candidate accepts only the real name of a directory, and Windows may give the temporary one a short name.
        dir = Files.createDirectories(dir).toRealPath();
        this.dir = dir;
        this.db = db;
        HikariDataSource opened = null;
        HikariDataSource openedForServices = null;
        try {
            opened = poolSize > 0 ? DataSources.create(db.settings(), "test", poolSize) : DataSources.create(db.settings(), "test");
            ds = opened;
            if (deployment == null) {
                new SchemaMigrator(ds).migrate();
                serviceDs = ds;
            } else {
                serviceDs = openedForServices = deployment.services().apply(db);
            }
            // A connection is opened only when an upload is renewed.
            renewals = DataSources.createForRenewals(new org.genealogyarchive.config.InstallationConfig.DatabaseSettings(serviceDs.getJdbcUrl(),
                    serviceDs.getUsername(), org.genealogyarchive.config.Secret.of(serviceDs.getPassword()), 1), "test");
            ArchiveFixtures.services(ds).archives().initialize(Actor.commandLine(), "Test Archive");
            CoreServices bootstrap = ArchiveFixtures.services(serviceDs);
            admin = actor(bootstrap, "admin1", Role.ADMINISTRATOR);
            editor = actor(bootstrap, "editor1", Role.EDITOR);
            viewer = actor(bootstrap, "viewer1", Role.VIEWER);
            volumeId = bootstrap.volumes().register(Actor.commandLine(), "Primary", "primary", null, true).volumeId();
            volumeRoot = Files.createDirectories(dir.resolve("volume"));
            staging = dir.resolve("staging");
            cache = dir.resolve("cache");
            settings = new FileSettings(Optional.of(staging), Optional.of(cache), FileSettings.DEFAULT_MAX_UPLOAD_BYTES,
                    Duration.ofMinutes(15));
            rebuild();
            preservation().volumes().initializeVolume(Actor.commandLine(), volumeId);
            long version = services.archives().view(admin).version();
            preservation().volumes().setIngestionVolume(admin, version, volumeId, null);
        } catch (IOException | RuntimeException e) {
            // Never leak connections when set-up fails: one leaked pool per test exhausts the server.
            if (openedForServices != null) {
                openedForServices.close();
            }
            if (opened != null) {
                opened.close();
            }
            db.close();
            throw e;
        }
    }

    public static PreservationFixture create(Path tempDir) throws IOException {
        return new PreservationFixture(tempDir, 0);
    }

    /** A fixture whose services share a deliberately small connection pool. */
    public static PreservationFixture withPoolSize(Path tempDir, int poolSize) throws IOException {
        return new PreservationFixture(tempDir, poolSize);
    }

    private static Actor actor(CoreServices s, String name, Role role) {
        AppUser u = s.users().create(Actor.commandLine(), name, name, role, ArchiveFixtures.PASSWORD);
        return Actor.user(u.userId(), u.username(), role);
    }

    /** Re-assembles services (for example after changing settings or the volume roots). */
    public CoreServices rebuild() {
        services = assemble(Map.of(volumeId, volumeRoot));
        return services;
    }

    public CoreServices withSettings(FileSettings newSettings) {
        settings = newSettings;
        return rebuild();
    }

    /** Services whose volume root is configured elsewhere (simulates a disconnected or wrong mount). */
    public CoreServices servicesWithRoot(Path root) {
        try {
            return assemble(Map.of(volumeId, root.getParent().toRealPath().resolve(root.getFileName()))); // as in the constructor
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Services with several configured volume roots (the fixture volume plus others). */
    public CoreServices servicesWithRoots(Map<UUID, Path> roots) {
        return assemble(roots);
    }

    /** Runs a scan of the given kind with these services and returns what it observed. */
    public java.util.List<org.genealogyarchive.preservation.IntegrityFinding> scan(CoreServices with, String kind) {
        var s = with.preservation().integrity().requestScan(admin, kind);
        with.preservation().integrity().run(s.scanId());
        return with.preservation().integrity().findingsOfScan(admin, s.scanId());
    }

    public FileSettings settings() {
        return settings;
    }

    public CoreServices services() {
        return services;
    }

    public PreservationServices preservation() {
        return services.preservation();
    }

    public UUID newBatch(Actor actor) {
        return preservation().ingestion().startBatch(actor, null).batchId();
    }

    public String nextKey() {
        return "item-" + keys.incrementAndGet();
    }

    /** Receives one upload into staging (web side only; the worker has not run yet). */
    public FileOperation receive(Actor actor, String name, byte[] bytes) {
        return receive(actor, newBatch(actor), nextKey(), name, bytes, Restriction.NORMAL, null, null);
    }

    public FileOperation receive(Actor actor, UUID batch, String key, String name, byte[] bytes, Restriction restriction,
                                 UUID parent, String method) {
        return preservation().ingestion().receive(actor, new IngestionService.Upload(batch, key, name,
                        Instant.parse("2020-01-02T03:04:05Z"), restriction, "test source", parent, method),
                bytes.length, new ByteArrayInputStream(bytes));
    }

    /** Runs the worker side for one operation. */
    public FileOperation process(UUID operationId) {
        preservation().processor().process(operationId, () -> { });
        return operation(operationId);
    }

    public FileOperation operation(UUID operationId) {
        return preservation().context().operations().find(operationId).orElseThrow();
    }

    /** Receive and archive: returns the committed File. */
    public ArchivalFile ingest(Actor actor, String name, byte[] bytes) {
        FileOperation op = process(receive(actor, name, bytes).operationId());
        if (op.fileId() == null) {
            throw new IllegalStateException("not archived: " + op.state() + " " + op.message());
        }
        return preservation().context().files().find(op.fileId()).orElseThrow();
    }

    public ArchivalFile file(UUID fileId) {
        return preservation().context().files().find(fileId).orElseThrow();
    }

    /** Absolute path of the current stored original of a File. */
    public Path storedPath(ArchivalFile file) {
        var content = preservation().context().contents().find(file.contentId()).orElseThrow();
        return content.currentPath().toNative(volumeRoot);
    }

    /**
     * Ends the use of the database by this fixture and leaves the database. {@link #ds} alone is not enough: the connection that
     * renews uploads is opened only if one takes long enough, and then stays (GAS-P4-047).
     */
    public void closeConnections() {
        renewals.close();
        serviceDs.close();
        ds.close();
    }

    @Override
    public void close() {
        if (deployment != null && !ds.isClosed()) {
            deployment.atEnd().accept(ds);
        }
        closeConnections();
        db.close();
    }
}
