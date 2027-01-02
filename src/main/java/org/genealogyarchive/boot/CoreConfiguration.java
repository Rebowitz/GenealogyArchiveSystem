package org.genealogyarchive.boot;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.jobs.JobQueue;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.places.PlaceServices;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.security.AppUserDetailsService;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.security.UserService;
import org.genealogyarchive.service.OperationalStatusService;
import org.genealogyarchive.service.SystemStatusService;
import org.genealogyarchive.storage.StorageVolumeService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import java.time.Clock;

/**
 * Beans shared by every long-running process (web application and worker). Wiring is explicit
 * (see {@link CoreServices}) so it is obvious what exists.
 * <p>
 * The {@link InstallationConfig} bean is registered by {@link ProcessLauncher} before the context
 * refreshes; it is the single source of installation settings.
 */
@Configuration(proxyBeanMethods = false)
public class CoreConfiguration {

    @Bean(destroyMethod = "close")
    HikariDataSource dataSource(InstallationConfig config, @Value("${gas.process}") String process) {
        return DataSources.create(config.database(), process);
    }

    /** A type of its own, so that nothing can be given this connection by mistake where a DataSource is asked for. */
    record RenewalConnection(HikariDataSource dataSource) implements AutoCloseable {
        @Override
        public void close() {
            dataSource.close();
        }
    }

    @Bean(destroyMethod = "close")
    RenewalConnection renewalConnection(InstallationConfig config, @Value("${gas.process}") String process) {
        return new RenewalConnection(DataSources.createForRenewals(config.database(), process));
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    VolumeRoots volumeRoots(InstallationConfig config) {
        return new VolumeRoots(config.storageRoots());
    }

    @Bean
    PasswordHasher passwordHasher() {
        return new PasswordHasher();
    }

    /**
     * Fault points are {@link FaultPoints#NONE} in production; a test may contribute a
     * {@link FaultPoints} bean to a launched process (for example to stop a real worker mid-copy).
     */
    @Bean
    CoreServices coreServices(DataSource dataSource, RenewalConnection renewals, VolumeRoots roots, Clock clock, PasswordHasher hasher,
                              InstallationConfig config, ObjectProvider<FaultPoints> faults) {
        return CoreServices.create(dataSource, renewals.dataSource(), roots, clock, hasher, config.files(), faults.getIfAvailable(() -> FaultPoints.NONE));
    }

    @Bean
    RecordsServices recordsServices(CoreServices core) {
        return core.records();
    }

    @Bean
    PeopleServices peopleServices(CoreServices core) {
        return core.people();
    }

    @Bean
    PlaceServices placeServices(CoreServices core) {
        return core.places();
    }

    @Bean
    PreservationServices preservationServices(CoreServices core) {
        return core.preservation();
    }

    @Bean
    SystemStatusService systemStatusService(CoreServices core) {
        return core.systemStatus();
    }

    @Bean
    OperationalStatusService operationalStatusService(CoreServices core) {
        return core.operationalStatus();
    }

    @Bean
    ArchiveService archiveService(CoreServices core) {
        return core.archives();
    }

    @Bean
    UserService userService(CoreServices core) {
        return core.users();
    }

    @Bean
    StorageVolumeService storageVolumeService(CoreServices core) {
        return core.volumes();
    }

    @Bean
    HistoryService historyService(CoreServices core) {
        return core.history();
    }

    @Bean
    JobQueue jobQueue(CoreServices core) {
        return core.jobs();
    }

    /** Local accounts only. Also prevents Spring Boot from creating a default user in any process. */
    @Bean
    UserDetailsService userDetailsService(UserService users) {
        return new AppUserDetailsService(users);
    }

    @Bean
    PasswordEncoder passwordEncoder(PasswordHasher hasher) {
        return hasher.encoder();
    }
}
