package org.genealogyarchive.boot;

import org.genealogyarchive.candidate.CandidateRuntime;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.genealogyarchive.storage.StorageVolumeService;
import org.genealogyarchive.service.SystemStatusService;
import org.genealogyarchive.service.OperationalStatusService;
import org.genealogyarchive.security.UserService;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.preservation.PreservationServices;
import org.genealogyarchive.jobs.JobQueue;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.TransportSecurity;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.preservation.FaultPoints;
import org.genealogyarchive.security.PasswordHasher;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;

import javax.sql.DataSource;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Test-only (Gate C increment C14): the product's web application and worker, every controller and job handler of them, over the services
 * of a {@link CandidateRuntime}. Apart from the core configuration, everything is as {@link ProcessLauncher} starts it.
 */
public final class CandidateProcesses {

    private CandidateProcesses() {
    }

    /**
     * The beans of {@link CoreConfiguration}, by the same names. They are listed and not inherited, because its own connection pool would be
     * a way around the runtime's admission.
     */
    @Configuration(proxyBeanMethods = false)
    static class CandidateCoreConfiguration {

        private final CoreConfiguration product = new CoreConfiguration();

        @Bean
        DataSource dataSource(CandidateRuntime runtime) {
            return runtime.dataSource();
        }

        @Bean
        CoreServices coreServices(CandidateRuntime runtime, VolumeRoots roots, Clock clock, PasswordHasher hasher, ObjectProvider<FaultPoints> faults) {
            return runtime.services(roots, clock, hasher, faults.getIfAvailable(() -> FaultPoints.NONE));
        }

        @Bean
        Clock clock() {
            return product.clock();
        }

        @Bean
        VolumeRoots volumeRoots(InstallationConfig config) {
            return product.volumeRoots(config);
        }

        @Bean
        PasswordHasher passwordHasher() {
            return product.passwordHasher();
        }

        @Bean
        RecordsServices recordsServices(CoreServices core) {
            return product.recordsServices(core);
        }

        @Bean
        org.genealogyarchive.people.PeopleServices peopleServices(CoreServices core) {
            return product.peopleServices(core);
        }

        @Bean
        org.genealogyarchive.places.PlaceServices placeServices(CoreServices core) {
            return product.placeServices(core);
        }

        @Bean
        PreservationServices preservationServices(CoreServices core) {
            return product.preservationServices(core);
        }

        @Bean
        SystemStatusService systemStatusService(CoreServices core) {
            return product.systemStatusService(core);
        }

        @Bean
        OperationalStatusService operationalStatusService(CoreServices core) {
            return product.operationalStatusService(core);
        }

        @Bean
        ArchiveService archiveService(CoreServices core) {
            return product.archiveService(core);
        }

        @Bean
        UserService userService(CoreServices core) {
            return product.userService(core);
        }

        @Bean
        StorageVolumeService storageVolumeService(CoreServices core) {
            return product.storageVolumeService(core);
        }

        @Bean
        HistoryService historyService(CoreServices core) {
            return product.historyService(core);
        }

        @Bean
        JobQueue jobQueue(CoreServices core) {
            return product.jobQueue(core);
        }

        @Bean
        UserDetailsService userDetailsService(UserService users) {
            return product.userDetailsService(users);
        }

        @Bean
        PasswordEncoder passwordEncoder(PasswordHasher hasher) {
            return product.passwordEncoder(hasher);
        }
    }

    @SpringBootApplication(scanBasePackages = {"org.genealogyarchive.web", "org.genealogyarchive.ops"})
    @Import(CandidateCoreConfiguration.class)
    static class CandidateWeb {
    }

    @SpringBootApplication(scanBasePackages = {"org.genealogyarchive.worker"})
    @Import(CandidateCoreConfiguration.class)
    static class CandidateWorker {
    }

    public static ConfigurableApplicationContext startWeb(CandidateRuntime runtime, Map<String, Object> overrides) {
        InstallationConfig config = runtime.config();
        TransportSecurity.forDeployment(config.server().bindAddress(), config.server().tlsReverseProxyAddresses());
        Map<String, Object> web = new LinkedHashMap<>(ProcessLauncher.WEB_PROPERTIES);
        web.putAll(overrides);
        return start(CandidateWeb.class, WebApplicationType.SERVLET, ProcessLauncher.WEB, runtime, web);
    }

    public static ConfigurableApplicationContext startWorker(CandidateRuntime runtime, Map<String, Object> overrides, Class<?>... additionalSources) {
        return start(CandidateWorker.class, WebApplicationType.NONE, ProcessLauncher.WORKER, runtime, overrides, additionalSources);
    }

    private static ConfigurableApplicationContext start(Class<?> source, WebApplicationType type, String process, CandidateRuntime runtime,
                                                        Map<String, Object> overrides, Class<?>... additionalSources) {
        Map<String, Object> properties = new LinkedHashMap<>(ProcessLauncher.installationProperties(runtime.config(), process));
        properties.putAll(overrides);
        SpringApplication app = new SpringApplication(Stream.concat(Stream.of(source), Stream.of(additionalSources)).toArray(Class<?>[]::new));
        app.setWebApplicationType(type);
        app.addListeners(new First(properties));
        app.addInitializers(ctx -> {
            ctx.getBeanFactory().registerSingleton("installationConfig", runtime.config());
            ctx.getBeanFactory().registerSingleton("candidateRuntime", runtime);
        });
        return app.run();
    }

    /** As the product's launcher: before logging is initialised. */
    private record First(Map<String, Object> properties) implements ApplicationListener<ApplicationEnvironmentPreparedEvent>, Ordered {
        @Override
        public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
            event.getEnvironment().getPropertySources().addFirst(new MapPropertySource("candidateInstallation", properties));
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE;
        }
    }
}
