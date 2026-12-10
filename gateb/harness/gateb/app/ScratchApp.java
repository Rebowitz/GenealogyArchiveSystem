package gateb.app;

import com.zaxxer.hikari.HikariDataSource;
import gateb.db.ScratchWorld;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.config.Secret;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.EffectOwnerTokens;
import org.genealogyarchive.data.EffectOwnerTokens.Owner;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.preservation.EffectIntervals;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.security.AppUser;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.ScriptedFaults;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * TEST-ONLY. The accepted application, assembled in the harness JVM as the scratch world's <b>runtime role</b>, with
 * the Gate B prototype installable (plan §4.2). Fixture records (archive, users, volume) are created through the
 * accepted services as the runtime role. The installation is put into READY by the administrative role
 * ({@link #ready}), which is harness setup, not a Proof 1 step.
 */
public final class ScratchApp implements AutoCloseable {

    public static final String PASSWORD = "gateb-scratch-user-password";

    private final ScratchWorld world;
    public final HikariDataSource ds;
    public final Path volumeRoot;
    public final Path staging;
    public final Path cache;
    public final UUID volumeId;
    public final ScriptedFaults faults = new ScriptedFaults();
    public final Actor admin;
    public final Actor editor;
    private CoreServices services;
    private FileSettings settings;
    /** Windows only: the installer-shaped protected placement of volume, staging and cache (GAS-P4-021). */
    private final gateb.harness.HostSetup host;

    private ScratchApp(ScratchWorld world, Path dir, int poolSize) throws IOException, SQLException {
        this.world = world;
        ready(world);
        ds = DataSources.create(new DatabaseSettings(world.jdbcUrl(world.database()), world.runtime().name(),
                Secret.of(world.runtime().password()), poolSize), "gateb-runtime", poolSize);
        try {
            CoreServices bootstrap = CoreServices.create(ds, new VolumeRoots(Map.of()), Clock.systemUTC(), new PasswordHasher(4));
            bootstrap.archives().initialize(Actor.commandLine(), "Gate B scratch archive (manufactured data)");
            admin = actor(bootstrap, "gateb-admin", Role.ADMINISTRATOR);
            editor = actor(bootstrap, "gateb-editor", Role.EDITOR);
            volumeId = bootstrap.volumes().register(Actor.commandLine(), "Scratch", "scratch", null, true).volumeId();
            if (gateb.harness.ProcessOracle.windows()) {
                // D4-42 Decision 2 (GAS-P4-021): on Windows the scratch installation's volume, staging and cache are in the
                // accepted installer's shape under %ProgramData%\GenealogyArchive (never under a profile temp directory or
                // a directory shared with other accounts), so the product's trusted-chain rule decides them as it would a
                // supported installation, for the harness account and for the two ADR-0010 service identities alike.
                host = new gateb.harness.HostSetup();
                Path appData = host.windowsAppData();
                volumeRoot = appData.resolve("volume");
                staging = appData.resolve("staging");
                cache = appData.resolve("cache");
            } else {
                host = null;
                volumeRoot = Files.createDirectories(dir.resolve("volume"));
                staging = dir.resolve("staging");
                cache = dir.resolve("cache");
            }
            settings = new FileSettings(Optional.of(staging), Optional.of(cache), FileSettings.DEFAULT_MAX_UPLOAD_BYTES,
                    Duration.ofMinutes(15));
            rebuild();
            preservation().volumes().initializeVolume(Actor.commandLine(), volumeId);
            long version = services.archives().view(admin).version();
            preservation().volumes().setIngestionVolume(admin, version, volumeId, null);
        } catch (RuntimeException | IOException e) {
            ds.close();
            throw e;
        }
    }

    public static ScratchApp create(ScratchWorld world, Path dir, int poolSize) throws IOException, SQLException {
        return new ScratchApp(world, dir, poolSize);
    }

    /** Harness setup by the administrative role: runtime LOGIN, installation_state READY with a READY receipt. */
    public static void ready(ScratchWorld world) throws SQLException {
        try (Connection c = world.connect(world.admin(), world.database(), "harness-setup-as-admin")) {
            c.setAutoCommit(false);
            try (var s = c.createStatement()) {
                s.execute("ALTER ROLE \"" + world.runtime().name() + "\" LOGIN");
            }
            byte[] digest = sha256("gateb scratch READY (harness setup)");
            UUID attempt;
            try (var s = c.createStatement(); var rs = s.executeQuery("SELECT maintenance_attempt_id, mode FROM gas.installation_state")) {
                rs.next();
                attempt = rs.getObject(1, UUID.class);
                if ("READY".equals(rs.getString(2))) {
                    c.commit();
                    return;
                }
            }
            try (PreparedStatement p = c.prepareStatement("UPDATE gas.installation_state SET mode = 'READY', "
                    + "ready_report_digest = ?, changed_at = clock_timestamp()")) {
                p.setBytes(1, digest);
                p.executeUpdate();
            }
            try (PreparedStatement p = c.prepareStatement("""
                    INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, old_mode, new_mode,
                           ready_report_digest, database_identity, operator_principal, recorded_statements)
                    VALUES (gen_random_uuid(), ?, 'READY', 'OFFLINE', 'READY', ?, current_database(), current_user,
                            'harness setup: scratch world made READY (not a Proof 1 step)')""")) {
                p.setObject(1, attempt);
                p.setBytes(2, digest);
                p.executeUpdate();
            }
            c.commit();
        }
    }

    private static Actor actor(CoreServices s, String name, Role role) {
        AppUser u = s.users().create(Actor.commandLine(), name, name, role, PASSWORD);
        return Actor.user(u.userId(), u.username(), role);
    }

    public CoreServices rebuild() {
        services = CoreServices.create(ds, new VolumeRoots(Map.of(volumeId, volumeRoot)), Clock.systemUTC(),
                new PasswordHasher(4), settings, faults);
        return services;
    }

    public CoreServices withSettings(FileSettings newSettings) {
        settings = newSettings;
        return rebuild();
    }

    public FileSettings settings() {
        return settings;
    }

    public PreservationServices preservation() {
        return services.preservation();
    }

    public ScratchWorld world() {
        return world;
    }

    /** This JVM as an effect owner (contract §5.4 fields), with its OS start instant canonicalised (P1 rule). */
    public Owner selfOwner() {
        return IdentityMode.owner(UUID.randomUUID(), world.seed().hostId()); // D4-40 FP-02: adopted OS-native identity
    }

    /** The prototype's token component, as the runtime role, bound to the scratch installation and host. */
    public EffectOwnerTokens tokens() {
        return new EffectOwnerTokens(ds, preservation().context().operations(), world.seed().installationId(),
                world.seed().hostId());
    }

    /**
     * Installs the prototype in this JVM (EffectIntervals and the hooks). E-1 uses the P1 classifier over
     * {@code ProcessHandle}: only ABSENT or DIFFERENT establishes exclusion; SAME and REFUSE refuse.
     */
    public EffectOwnerTokens installPrototype(Duration t2Bound, long reclaimLockTimeoutMillis) {
        EffectOwnerTokens t = tokens();
        EffectIntervals.install(t, selfOwner(), IdentityMode::exclusion,
                t2Bound, reclaimLockTimeoutMillis);
        return t;
    }

    public UUID newBatch() {
        return preservation().ingestion().startBatch(editor, null).batchId();
    }

    /** Receives one upload of manufactured bytes. */
    public FileOperation receive(String key, byte[] bytes) {
        return preservation().ingestion().receive(editor, new IngestionService.Upload(newBatch(), key, key + ".bin",
                Instant.parse("2020-01-02T03:04:05Z"), Restriction.NORMAL, "Gate B manufactured test data", null, null),
                bytes.length, new ByteArrayInputStream(bytes));
    }

    public FileOperation operation(UUID id) {
        return preservation().context().operations().find(id).orElseThrow();
    }

    static byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        ds.close();
        if (host != null) {
            host.cleanup();
        }
    }
}
