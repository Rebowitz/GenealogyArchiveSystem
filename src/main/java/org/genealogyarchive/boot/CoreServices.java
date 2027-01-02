package org.genealogyarchive.boot;

import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.data.AppUserRepository;
import org.genealogyarchive.data.ArchivalFileRepository;
import org.genealogyarchive.data.FileContentRepository;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.IntegrityRepository;
import org.genealogyarchive.data.JurisdictionLinkRepository;
import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.data.GroupingRunRepository;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.ArchiveInstanceRepository;
import org.genealogyarchive.data.BackgroundJobRepository;
import org.genealogyarchive.data.ChangeHistoryRepository;
import org.genealogyarchive.data.FriendlyIdSeriesRepository;
import org.genealogyarchive.data.PostgresServer;
import org.genealogyarchive.data.SchemaIdentityRepository;
import org.genealogyarchive.data.StorageVolumeRepository;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.data.WorkerPresenceRepository;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.history.ChangeRecorder;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.jobs.JobQueue;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.preservation.AdvisoryEffects;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.preservation.PreservationContext;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.preservation.RestrictedFileHistory;
import org.genealogyarchive.data.ArchivalRecordRepository;
import org.genealogyarchive.data.CaptureSessionRepository;
import org.genealogyarchive.data.CatalogRepository;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.data.IdentityProposalRepository;
import org.genealogyarchive.data.PersonRelationshipRepository;
import org.genealogyarchive.data.PersonRepository;
import org.genealogyarchive.data.PlaceRepository;
import org.genealogyarchive.data.VocabularyRepository;
import org.genealogyarchive.people.PeopleContext;
import org.genealogyarchive.people.PeopleHistoryVisibility;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.places.PlaceContext;
import org.genealogyarchive.places.PlaceServices;
import org.genealogyarchive.records.RecordsContext;
import org.genealogyarchive.records.RecordsHistoryVisibility;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.security.UserService;
import org.genealogyarchive.service.OperationalStatusService;
import org.genealogyarchive.service.SystemStatusService;
import org.genealogyarchive.storage.StorageVolumeService;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Clock;

/**
 * Explicit assembly of the core services, shared by the Spring processes (via
 * {@link CoreConfiguration}) and the command line, so both use identical wiring.
 */
public record CoreServices(
        SystemStatusService systemStatus,
        OperationalStatusService operationalStatus,
        ArchiveService archives,
        UserService users,
        StorageVolumeService volumes,
        HistoryService history,
        JobQueue jobs,
        BackgroundJobRepository jobRepository,
        WorkerPresenceRepository workerPresence,
        FriendlyIdSeriesRepository friendlyIds,
        PasswordHasher passwordHasher,
        Clock clock,
        PreservationServices preservation,
        RecordsServices records,
        PeopleServices people,
        PlaceServices places) {

    public static CoreServices create(DataSource dataSource, InstallationConfig config, Clock clock) {
        return create(dataSource, new VolumeRoots(config.storageRoots()), clock, new PasswordHasher(), config.files(),
                FaultPoints.NONE);
    }

    public static CoreServices create(DataSource dataSource, VolumeRoots roots, Clock clock, PasswordHasher hasher) {
        return create(dataSource, roots, clock, hasher, InstallationConfig.FileSettings.defaults(), FaultPoints.NONE);
    }

    /** Full assembly; tests pass file settings and fault points (production uses {@link FaultPoints#NONE}). */
    public static CoreServices create(DataSource dataSource, VolumeRoots roots, Clock clock, PasswordHasher hasher,
                                      InstallationConfig.FileSettings fileSettings, FaultPoints faults) {
        return create(dataSource, dataSource, roots, clock, hasher, fileSettings, faults);
    }

    /**
     * @param renewals the connection for renewing the receivers of uploads, apart from all others (finding 53-01). Commands, which receive
     *                 none, have no such connection.
     */
    public static CoreServices create(DataSource dataSource, DataSource renewals, VolumeRoots roots, Clock clock, PasswordHasher hasher,
                                      InstallationConfig.FileSettings fileSettings, FaultPoints faults) {
        TransactionTemplate tx = Transactions.template(dataSource);
        ChangeHistoryRepository historyRepository = new ChangeHistoryRepository(dataSource);
        ChangeRecorder recorder = new ChangeRecorder(historyRepository, clock);
        ArchivalFileRepository archivalFiles = new ArchivalFileRepository(dataSource);
        ArchivalRecordRepository archivalRecords = new ArchivalRecordRepository(dataSource);
        // Restricted Files never appear in Change History for readers who may not see them (GAS-P2-003, FV02),
        // and neither do restricted Archival Records (Phase 3, D3-04) or Persons (Phase 4, D4-15).
        HistoryService history = new HistoryService(historyRepository, new PeopleHistoryVisibility(new RecordsHistoryVisibility(
                new RestrictedFileHistory(archivalFiles, historyRepository), archivalRecords), historyRepository));
        ArchiveInstanceRepository archiveRepository = new ArchiveInstanceRepository(dataSource);
        StorageVolumeRepository volumeRepository = new StorageVolumeRepository(dataSource);
        FriendlyIdSeriesRepository friendlyIds = new FriendlyIdSeriesRepository(dataSource);
        BackgroundJobRepository jobRepository = new BackgroundJobRepository(dataSource);
        WorkerPresenceRepository presence = new WorkerPresenceRepository(dataSource);

        SystemStatusService systemStatus = new SystemStatusService(new PostgresServer(dataSource),
                new SchemaMigrator(dataSource), clock, new SchemaIdentityRepository(dataSource), archiveRepository);
        StorageVolumeService volumes = new StorageVolumeService(volumeRepository, recorder, tx, clock, roots);
        JobQueue jobs = new JobQueue(jobRepository, clock);
        FileOperationRepository operations = new FileOperationRepository(dataSource, renewals);
        OperationLocks operationLocks = new OperationLocks(dataSource);
        PreservationContext preservationContext = new PreservationContext(operations,
                new FileContentRepository(dataSource), archivalFiles,
                new IntegrityRepository(dataSource), new QuarantineRepository(dataSource),
                new org.genealogyarchive.data.UnresolvedObjectRepository(dataSource), archiveRepository, volumeRepository, friendlyIds,
                operationLocks, tx, recorder, jobs, roots, fileSettings, clock, faults,
                new AdvisoryEffects(operationLocks, tx, operations));
        RecordsServices records = RecordsServices.create(new RecordsContext(new CatalogRepository(dataSource),
                new CaptureSessionRepository(dataSource), archivalRecords, new VocabularyRepository(dataSource),
                new GroupingRunRepository(dataSource), archivalFiles, archiveRepository, friendlyIds, tx,
                recorder, new OperationLocks(dataSource), clock));
        HistoricalDateRepository dates = new HistoricalDateRepository(dataSource);
        return new CoreServices(
                systemStatus,
                new OperationalStatusService(volumes, jobs, presence, clock),
                new ArchiveService(archiveRepository, volumeRepository, friendlyIds, recorder, history, tx),
                new UserService(new AppUserRepository(dataSource), recorder, hasher, tx, clock),
                volumes,
                history,
                jobs,
                jobRepository,
                presence,
                friendlyIds,
                hasher,
                clock,
                PreservationServices.create(preservationContext),
                records,
                PeopleServices.create(new PeopleContext(new PersonRepository(dataSource, dates),
                        new PersonRelationshipRepository(dataSource, dates), new IdentityProposalRepository(dataSource), dates,
                        archivalRecords, records.vocabularies(), friendlyIds, tx, recorder, clock)),
                PlaceServices.create(new PlaceContext(new PlaceRepository(dataSource, dates),
                        new JurisdictionLinkRepository(dataSource, dates), dates, archivalRecords, records.vocabularies(),
                        friendlyIds, tx, recorder, clock)));
    }
}
