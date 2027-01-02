package org.genealogyarchive.candidate;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.data.ArchiveInstanceRepository;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.PostgresServer;
import org.genealogyarchive.data.SchemaIdentityRepository;
import org.genealogyarchive.data.ownership.AdmittedEffects;
import org.genealogyarchive.data.ownership.ControlStateReader;
import org.genealogyarchive.data.ownership.EffectLifecycle;
import org.genealogyarchive.data.ownership.EffectOwner;
import org.genealogyarchive.data.ownership.InstallationBinding;
import org.genealogyarchive.data.ownership.OwnedOperationEffects;
import org.genealogyarchive.data.ownership.ProcessIdentity;
import org.genealogyarchive.data.ownership.RuntimeAdmission;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.platform.installation.CandidateMechanisms;
import org.genealogyarchive.platform.installation.InstallationFence;
import org.genealogyarchive.platform.installation.NotEstablishedException;
import org.genealogyarchive.platform.installation.OwnProcess;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.preservation.PreservationContext;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.service.SystemStatus;
import org.genealogyarchive.service.SystemStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * One ordinary process of the candidate (web, worker or administrative command) under the runtime identity (contract s.10.3): it holds
 * the shared installation fence from before its first database connection, is admitted only by {@link RuntimeAdmission} over
 * the observed host, process, schema and installation state, and acts on operations only with durable ownership.
 *
 * <p>While it is not admitted, every connection its services get is read only at the server, so pages and status can still say what is
 * wrong but no path, converted or not, can write. After an identity mismatch it ends as soon as no effect is in progress (OD-4).
 * Nothing here can exclude a former owner, so it never reclaims (D4-50B).
 */
public final class CandidateRuntime implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(CandidateRuntime.class);
    private static final Duration BACKEND_ABSENCE = Duration.ofSeconds(20);

    private final CandidateInstallation installation;
    private final EffectLifecycle lifecycle = new EffectLifecycle();
    private final HikariDataSource pool;
    /** The same database, and every transaction read only. */
    private final HikariDataSource diagnostic;
    /** The receivers' renewals have it to themselves (finding 53-01). */
    private final HikariDataSource renewal;
    private final EffectsInProgress.Receivers receivers;
    private final GatedConnections connections;
    private final RuntimeAdmission admission;
    private final EffectOwner owner;
    private volatile RuntimeAdmission.Decision last;

    /**
     * Takes the fence and establishes who this process is. The database is not used yet.
     *
     * @throws CandidateRefused if any of that, or the configured expected Archive ID, is missing
     */
    static CandidateRuntime establish(CandidateInstallation installation, CandidateMechanisms host, String purpose) {
        try {
            host.requireProtected(installation.file());
            Supplier<Optional<String>> fence = host.hold(installation.fence(), InstallationFence.Mode.SHARED);
            OwnProcess self = host.process();
            return new CandidateRuntime(installation, purpose, self, new RuntimeAdmission.HostFacts() {
                @Override
                public Optional<String> fenceProblem() {
                    return fence.get();
                }

                @Override
                public String hostId() throws Exception {
                    return host.hostId();
                }

                @Override
                public String processIdentity() throws Exception {
                    return host.process().identity();
                }
            });
        } catch (NotEstablishedException e) {
            throw new CandidateRefused("This process may not run", e);
        }
    }

    CandidateRuntime(CandidateInstallation installation, String purpose, OwnProcess self, RuntimeAdmission.HostFacts host) {
        this.installation = installation;
        UUID archive = installation.expectedArchiveId().orElseThrow(
                () -> new CandidateRefused("No expected Archive ID is configured; only maintenance can bootstrap or take over an archive"));
        InstallationConfig config = installation.config();
        ProcessIdentity identity = ProcessIdentity.parse(self.identity());
        try {
            owner = new EffectOwner(new InstallationBinding(installation.installationId(), host.hostId(), identity.platform()),
                    UUID.randomUUID(), self.startedAt(), identity);
        } catch (Exception e) {
            throw new CandidateRefused("The host is not identified", e);
        }
        this.pool = DataSources.create(config.database(), purpose);
        this.diagnostic = readOnly(config.database(), purpose + "-diagnostic");
        this.renewal = DataSources.createForRenewals(config.database(), purpose);
        this.receivers = EffectsInProgress.Receivers.of(pool.getMaximumPoolSize());
        this.connections = new GatedConnections(pool);
        SchemaMigrator schema = CandidateCorpus.inspector(diagnostic);
        this.admission = new RuntimeAdmission(new RuntimeAdmission.Expected(installation.installationId(), archive), host, () -> {
            DisposableFixture.require(diagnostic, DisposableFixture.directories(config));
            return schema.status();
        }, new ControlStateReader(diagnostic)::read);
    }

    /** As {@link DataSources#create}, and the server refuses every write in these sessions. */
    private static HikariDataSource readOnly(DatabaseSettings settings, String purpose) {
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(settings.jdbcUrl());
        c.setUsername(settings.username());
        c.setPassword(settings.password().reveal());
        c.setMaximumPoolSize(3);
        c.setMinimumIdle(0);
        c.setPoolName("gas-" + purpose);
        c.setSchema(DataSources.APPLICATION_SCHEMA);
        c.setConnectionTimeout(10_000);
        c.setInitializationFailTimeout(-1);
        c.setConnectionInitSql("SET default_transaction_read_only = on");
        c.addDataSourceProperty("ApplicationName", "genealogy-archive-" + purpose);
        return new HikariDataSource(c);
    }

    /** Checks everything now. */
    RuntimeAdmission.Decision check() {
        return last = lifecycle.check(admission);
    }

    boolean admitted() {
        return last instanceof RuntimeAdmission.Admitted && !lifecycle.stopped();
    }

    /** @throws CandidateRefused unless everything is established and agrees */
    void requireAdmitted() {
        check();
        if (!admitted()) {
            throw new CandidateRefused("Not admitted: " + problems());
        }
    }

    /** What is wrong is established. That something could not be established may pass, for example while the database is down. */
    boolean mismatch() {
        return lifecycle.stopped();
    }

    List<String> problems() {
        return last instanceof RuntimeAdmission.NotAdmitted n ? n.problems().stream().map(p -> p.check() + ": " + p.detail()).toList()
                : lifecycle.stopped() ? List.of("an identity mismatch was found earlier") : List.of();
    }

    EffectLifecycle lifecycle() {
        return lifecycle;
    }

    /** Repeats the check until the process ends; after a mismatch, ends it with {@code exit} once no effect is in progress. */
    void watch(Duration interval, Runnable exit) {
        Thread t = new Thread(() -> {
            try {
                while (!lifecycle.stopped()) {
                    Thread.sleep(interval.toMillis());
                    check();
                }
                while (!lifecycle.exitWhenQuiet(Duration.ofSeconds(30), exit)) {
                    LOG.warn("Waiting for effects in progress before ending this process");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "gas-identity");
        t.setDaemon(true);
        t.start();
    }

    public DataSource dataSource() {
        return connections;
    }

    public InstallationConfig config() {
        return installation.config();
    }

    /**
     * The product's own services and wiring, except that work on operations needs ownership, and the archive is ready only for an admitted
     * process.
     */
    public CoreServices services(VolumeRoots roots, Clock clock, PasswordHasher hasher, FaultPoints faults) {
        CoreServices p = CoreServices.create(connections, new GatedConnections(renewal), roots, clock, hasher, config().files(), faults);
        PreservationContext c = p.preservation().context();
        OwnedOperationEffects owned = new OwnedOperationEffects(AdmittedEffects.establishingOutcomes(lifecycle, connections, BACKEND_ABSENCE), lifecycle, owner,
                connections);
        PreservationContext ctx = new PreservationContext(c.operations(), c.contents(), c.files(), c.integrity(), c.quarantine(), c.unresolved(),
                c.archives(), c.volumes(), c.friendlyIds(), new OperationLocks(new Unavailable()), c.tx(), c.recorder(), c.jobs(), c.roots(),
                c.settings(), c.clock(), c.faults(), new EffectsInProgress(owned, connections.inWork, receivers));
        return new CoreServices(new AdmittedStatus(clock), p.operationalStatus(), p.archives(), p.users(), p.volumes(), p.history(), p.jobs(),
                p.jobRepository(), p.workerPresence(), p.friendlyIds(), p.passwordHasher(), p.clock(), PreservationServices.create(ctx), p.records(), p.people(), p.places());
    }

    @Override
    public void close() {
        renewal.close();
        pool.close();
        diagnostic.close();
    }

    /** The product's status by the candidate's migrations; without admission the archive is not ready. */
    private final class AdmittedStatus extends SystemStatusService {
        private AdmittedStatus(Clock clock) {
            super(new PostgresServer(diagnostic), CandidateCorpus.inspector(diagnostic), clock, new SchemaIdentityRepository(diagnostic),
                    new ArchiveInstanceRepository(diagnostic));
        }

        @Override
        public SystemStatus check() {
            SystemStatus s = super.check();
            if (admitted() || !s.ready()) {
                return s;
            }
            return new SystemStatus(s.applicationVersion(), s.host(), s.databaseReachable(), s.databaseVersion(), s.databaseSupported(),
                    new SchemaStatus(SchemaStatus.State.INVALID, s.schema().currentVersion(), List.of(),
                            List.of("This process is not admitted to the installation: " + String.join("; ", problems()))), s.archive(), s.checkedAt());
        }
    }

    /**
     * The connections of all services. A thread whose work on an operation is open keeps the ordinary ones, so that it can come to its
     * end; {@link EffectLifecycle} decides what that work may still commit. Everything else is read only without admission, and a
     * transaction begun before a mismatch does not commit after it.
     */
    private final class GatedConnections extends AbstractDataSource {
        private final ThreadLocal<Integer> inWork = ThreadLocal.withInitial(() -> 0);
        private final DataSource pool;

        private GatedConnections(DataSource pool) {
            this.pool = pool;
        }

        @Override
        public Connection getConnection() throws SQLException {
            if (inWork.get() > 0) {
                return pool.getConnection();
            }
            if (!admitted()) {
                return diagnostic.getConnection();
            }
            return Proxies.on(Connection.class, pool.getConnection(), "commit", commit -> {
                if (lifecycle.stopped() && inWork.get() == 0) {
                    throw new SQLException("Refused: this process is no longer admitted to the installation", "25006");
                }
                commit.run();
            });
        }

        @Override
        public Connection getConnection(String username, String password) {
            throw new UnsupportedOperationException();
        }
    }

    /** Where the product would take an advisory lock instead of ownership. Converted work never does ({@code ArchitectureTest}). */
    private static final class Unavailable extends AbstractDataSource {
        @Override
        public Connection getConnection() {
            throw new IllegalStateException("Refused: work on an operation needs durable ownership; nothing was done");
        }

        @Override
        public Connection getConnection(String username, String password) {
            return getConnection();
        }
    }
}
