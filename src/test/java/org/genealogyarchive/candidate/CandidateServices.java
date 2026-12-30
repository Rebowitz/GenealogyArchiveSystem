package org.genealogyarchive.candidate;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.config.Secret;
import org.genealogyarchive.data.ownership.RuntimeAdmission.HostFacts;
import org.genealogyarchive.data.ownership.RuntimeRoleServices;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.platform.installation.OwnProcess;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * Test-only (Gate C increment C14): the services of {@link PreservationFixture} are those of the integrated candidate, connected as the
 * runtime role and admitted to a READY installation, so an accepted suite runs over durable ownership. The process identity is this
 * JVM's; fence and host are synthetic, because one process can take the fence only once.
 */
public final class CandidateServices implements BeforeAllCallback, AfterEachCallback, AfterAllCallback {

    private static final String INSTALLATION = "synthetic-test-installation";
    private static final String HOST = "synthetic-test-host";
    private static final List<CandidateRuntime> OPEN = new CopyOnWriteArrayList<>();
    /** Of the services made from now on. */
    static final int DEFAULT_POOL = 12;
    public static volatile int POOL = DEFAULT_POOL;
    private static OwnProcess self;

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        self = OwnProcess.capture();
        RuntimeRoleServices.install((fx, roots, settings) -> runtime(fx, roots, settings).services(new VolumeRoots(roots), Clock.systemUTC(),
                new PasswordHasher(4), fx.faults));
    }

    @Override
    public void afterEach(ExtensionContext context) {
        OPEN.forEach(CandidateRuntime::close);
        OPEN.clear();
        POOL = DEFAULT_POOL;
    }

    @Override
    public void afterAll(ExtensionContext context) {
        RuntimeRoleServices.uninstall();
    }

    /** The connections of the services made last. */
    public static javax.sql.DataSource connections() {
        return OPEN.get(OPEN.size() - 1).dataSource();
    }

    /** An admitted runtime for the fixture's archive. It is closed after the test. */
    public static CandidateRuntime runtime(PreservationFixture fx, Map<UUID, Path> roots, FileSettings settings) {
        JdbcClient dba = JdbcClient.create(fx.ds);
        String token = DisposableFixture.TOKEN_PREFIX + new UUID(0, fx.db.name().hashCode());
        dba.sql("COMMENT ON DATABASE " + fx.db.name() + " IS '" + token + "'").update();
        dba.sql("UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = sha256('synthetic report') WHERE mode = 'OFFLINE'").update();
        try {
            Stream<Path> files = Stream.of(settings.stagingDirectory(), settings.cacheDirectory()).flatMap(Optional::stream);
            for (Path directory : Stream.concat(roots.values().stream(), files).toList()) {
                Files.createDirectories(directory.getParent());
                Files.writeString(DisposableFixture.witness(directory), token);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        HikariDataSource services = fx.serviceDataSource();
        InstallationConfig base = TestDatabase.installationConfig(new DatabaseSettings(services.getJdbcUrl(), services.getUsername(),
                Secret.of(services.getPassword()), POOL));
        InstallationConfig config = new InstallationConfig(base.sourceFile(), base.database(), base.server(), base.logging(), roots, settings);
        UUID archive = dba.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();
        CandidateRuntime runtime = new CandidateRuntime(new CandidateInstallation(config, fx.dir, INSTALLATION, Optional.of(archive), fx.dir), "candidate",
                self, new HostFacts() {
                    @Override
                    public Optional<String> fenceProblem() {
                        return Optional.empty();
                    }

                    @Override
                    public String hostId() {
                        return HOST;
                    }

                    @Override
                    public String processIdentity() {
                        return self.identity();
                    }
                });
        OPEN.add(runtime);
        runtime.requireAdmitted();
        return runtime;
    }
}
