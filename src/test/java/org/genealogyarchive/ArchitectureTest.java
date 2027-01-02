package org.genealogyarchive;

import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.properties.HasOwner;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.ownership.AdmittedEffects;
import org.genealogyarchive.data.ownership.EffectOwner;
import org.genealogyarchive.data.ownership.EffectOwnership;
import org.genealogyarchive.data.ownership.EffectTransactions;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion;
import org.genealogyarchive.data.ownership.InstallationBinding;
import org.genealogyarchive.data.ownership.Maintenance;
import org.genealogyarchive.data.ownership.MaintenanceHost;
import org.genealogyarchive.data.ownership.ProcessIdentity;
import org.genealogyarchive.files.ManagedVolume;
import org.genealogyarchive.files.PortableRelativePath;
import org.genealogyarchive.files.StagingArea;
import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.AdvisoryEffects;
import org.genealogyarchive.preservation.OperationEffects;
import org.genealogyarchive.preservation.PreservationContext;

import java.io.File;
import java.net.URL;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Module boundaries of the modular monolith (PHASE-0 "clean application/domain/service/data/
 * file-service boundaries"; BUILD-SPEC s.57, s.60, s.67).
 */
@AnalyzeClasses(packages = "org.genealogyarchive", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String BASE = "org.genealogyarchive";

    /** Historical domain code stays free of frameworks, persistence, web and OS concerns. */
    @ArchTest
    static final ArchRule domainIsIndependent = noClasses()
            .that().resideInAPackage(BASE + ".domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "java.sql..", "javax.sql..", "org.flywaydb..",
                    BASE + ".data..", BASE + ".migration..", BASE + ".web..", BASE + ".ops..",
                    BASE + ".files..", BASE + ".platform..", BASE + ".boot..", BASE + ".cli..", BASE + ".worker..")
            .allowEmptyShould(true);

    /** SQL and JDBC live only in the data layer and the migration runner. */
    @ArchTest
    static final ArchRule sqlOnlyInDataLayer = noClasses()
            .that().resideOutsideOfPackages(BASE + ".data..", BASE + ".migration..")
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "org.springframework.jdbc..");

    /** Browser/UI code goes through services; it never mutates or queries the database directly. */
    @ArchTest
    static final ArchRule webUsesServicesOnly = noClasses()
            .that().resideInAnyPackage(BASE + ".web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    BASE + ".data..", BASE + ".migration..", "java.sql..", "javax.sql..", "org.flywaydb..");

    /** Lower layers never depend on process assembly, web or CLI. */
    @ArchTest
    static final ArchRule layersPointInward = noClasses()
            .that().resideInAnyPackage(BASE + ".service..", BASE + ".data..", BASE + ".migration..",
                    BASE + ".files..", BASE + ".platform..", BASE + ".config..", BASE + ".domain..",
                    BASE + ".identity..", BASE + ".access..", BASE + ".history..", BASE + ".archive..",
                    BASE + ".security..", BASE + ".storage..", BASE + ".jobs..", BASE + ".preservation..",
                    BASE + ".records..", BASE + ".dates..", BASE + ".people..", BASE + ".places..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    BASE + ".web..", BASE + ".ops..", BASE + ".boot..", BASE + ".cli..", BASE + ".worker..");

    /**
     * Phase 4: the Historical Date model, calendar arithmetic, envelope, validation and parser are plain Java
     * (ADR-0012 s.2): no framework, no persistence, no I/O concerns, so their meaning cannot depend on the host.
     */
    @ArchTest
    static final ArchRule historicalDatesArePlainJava = noClasses()
            .that().resideInAnyPackage(BASE + ".dates..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "java.sql..", "javax.sql..",
                    BASE + ".data..", BASE + ".web..", BASE + ".platform..", BASE + ".config..", BASE + ".files..");

    /** Path, file-service, platform and configuration code is plain Java: testable without Spring. */
    @ArchTest
    static final ArchRule portableCoreHasNoFramework = noClasses()
            .that().resideInAnyPackage(BASE + ".files..", BASE + ".platform..", BASE + ".config..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..");

    /** Phase 1: identity and access rules are plain Java, independent of frameworks and persistence. */
    @ArchTest
    static final ArchRule identityAndAccessArePlainJava = noClasses()
            .that().resideInAnyPackage(BASE + ".identity..", BASE + ".access..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "java.sql..", "javax.sql..",
                    BASE + ".data..", BASE + ".web..", BASE + ".platform..");

    /** Phase 1: Spring Security is confined to the account adapter, web sign-in and process wiring. */
    @ArchTest
    static final ArchRule springSecurityConfined = noClasses()
            .that().resideOutsideOfPackages(BASE + ".security..", BASE + ".web..", BASE + ".boot..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.security..");

    /** Phase 1: archive identity never depends on host facts (platform adapter, native paths, configuration). */
    @ArchTest
    static final ArchRule archiveIdentityIndependentOfHost = noClasses()
            .that().resideInAnyPackage(BASE + ".archive..", BASE + ".identity..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + ".platform..", BASE + ".config..", "java.net..");

    /** Only the platform adapter may inspect host properties such as os.name. */
    @ArchTest
    static final ArchRule onlyPlatformInspectsHost = noClasses()
            .that().resideOutsideOfPackage(BASE + ".platform..")
            .should().callMethod(System.class, "getProperty", String.class)
            .orShould().callMethod(System.class, "getProperty", String.class, String.class);

    /** Separators are never concatenated by hand; java.nio.file.Path does host path handling. */
    @ArchTest
    static final ArchRule noHandBuiltSeparators = noClasses()
            .should().accessField(File.class, "separator")
            .orShould().accessField(File.class, "separatorChar")
            .orShould().accessField(File.class, "pathSeparator")
            .orShould().accessField(File.class, "pathSeparatorChar");

    /** No normal-runtime Internet/cloud dependency: application code opens no outbound HTTP connections. */
    @ArchTest
    static final ArchRule noOutboundNetworkClients = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "java.net.http..", "org.springframework.web.client..", "org.springframework.web.reactive.function.client..")
            .orShould().callMethod(URL.class, "openConnection")
            .orShould().callMethod(URL.class, "openStream");

    /** Prohibited v1 infrastructure (BUILD-SPEC s.60, NF-001) is not referenced by application code. */
    @ArchTest
    static final ArchRule noProhibitedInfrastructure = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "jakarta.persistence..", "org.hibernate..", "redis..", "io.lettuce..", "org.apache.kafka..",
                    "com.rabbitmq..", "org.elasticsearch..", "org.opensearch..", "software.amazon..",
                    "com.amazonaws..", "com.azure..", "com.google.cloud..");

    /**
     * D4-51D, Gate C increment C4: effect ownership is development-only. Nothing in the product outside its package
     * depends on it, so no wiring and no configuration setting can reach it. Removing this rule is an activation step
     * and needs the owner's decision.
     */
    @ArchTest
    static final ArchRule effectOwnershipIsNotWired = noClasses()
            .that().resideOutsideOfPackage(BASE + ".data.ownership..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + ".data.ownership..");

    /**
     * D4-51D, Gate C increment C13: offline maintenance cannot run in the product. What it needs from the host has no
     * implementation there, so no setting, default or credential can supply it, and nothing constructs the maintenance itself.
     */
    @ArchTest
    static final ArchRule maintenanceHasNoHost = noClasses().should().implement(MaintenanceHost.class);

    @ArchTest
    static final ArchRule maintenanceIsNotStarted = noClasses().should().callConstructorWhere(
            target(owner(equivalentTo(Maintenance.class))));

    /** Gate C increment C13: only maintenance may open the migrator on an admitted corpus, whose approval the product lacks. */
    @ArchTest
    static final ArchRule admittedCorpusIsForMaintenanceOnly = noClasses()
            .that().resideOutsideOfPackage(BASE + ".data.ownership..").and().doNotHaveFullyQualifiedName(MigrationCorpus.class.getName())
            .and().haveNameNotMatching(".*MigrationCorpus\\$.*").and().doNotHaveFullyQualifiedName(SchemaMigrator.class.getName())
            .should().dependOnClassesThat().belongToAnyOf(MigrationCorpus.class);

    @ArchTest
    static final ArchRule noProductCorpusIsApproved = noClasses().should().callMethod(MigrationCorpus.class, "read",
            Map.class, ClassLoader.class, String[].class);

    /**
     * D4-51D, Gate C increment C9: the product acts on file operations only as accepted in Phase 2. The implementation with
     * durable ownership is a test source; a second one in the product would be an activation step.
     */
    @ArchTest
    static final ArchRule onlyTheAcceptedOperationEffectsAreInTheProduct = noClasses()
            .that().doNotBelongToAnyOf(AdvisoryEffects.class)
            .should().implement(OperationEffects.class)
            .orShould().implement(OperationEffects.Work.class);

    /** Everything over {@link OperationEffects}. Of the File service only the intent of a destruction is converted (C12). */
    private static final String CONVERTED = "OperationProcessor|OperationCopies|ContentIo|IngestionService|RepairService"
            + "|RecoveryService|StagedUploads|QuarantineMoves|UnresolvedObjects|OperationAdminService|IntegrityService"
            + "|LocationClaims|ContentChanges|BoundedAttempts|DestructionProcessor";

    /** Gate C increment C11: converted code has no way around its effects to the advisory lock or an ordinary transaction. */
    @ArchTest
    static final ArchRule convertedWorkIsCoordinatedOnlyThroughItsEffects = noClasses()
            .that().haveNameMatching(".*\\.preservation\\.(" + CONVERTED + ")(\\$.*)?")
            .should().callMethod(PreservationContext.class, "locks")
            .orShould().callMethod(PreservationContext.class, "tx");

    /**
     * Contract s.5.5 C-1 (findings 80-01, 80-02, GAS-P4-044): the converted code forces, flushes and creates directories
     * only through {@link OperationEffects.Work}, which remembers a failure until the work ends.
     */
    @ArchTest
    static final ArchRule convertedWorkSettlesStorageOnlyThroughItsEffects = noClasses()
            .that().haveNameMatching(".*\\.preservation\\.(" + CONVERTED + ")(\\$.*)?")
            .should().callMethod(FileChannel.class, "force", boolean.class)
            .orShould().callMethod(SafeFiles.class, "flushDirectory", Path.class)
            .orShould().callMethod(SafeFiles.class, "forceExisting", Path.class, Consumer.class)
            .orShould().callMethod(SafeFiles.class, "ensurePlainDirectory", Path.class)
            .orShould().callMethod(ManagedVolume.class, "prepare", PortableRelativePath.class);

    /** GAS-P4-041: a staged upload is removed, and its removal recorded, in one place, which flushes the directory in between. */
    @ArchTest
    static final ArchRule stagedUploadsAreRemovedInOnePlace = noClasses()
            .that().haveNameNotMatching(".*\\.preservation\\.StagedUploads")
            .should().callMethod(StagingArea.class, "delete", UUID.class, Consumer.class)
            .orShould().callMethod(FileOperationRepository.class, "markStagingCleaned", UUID.class);

    /** The effects of the product are chosen in one place, which has no choice. */
    @ArchTest
    static final ArchRule preservationIsAssembledOnlyWithTheAcceptedEffects = noClasses()
            .that().doNotHaveFullyQualifiedName(BASE + ".boot.CoreServices")
            .should().callConstructorWhere(JavaCall.Predicates.target(HasOwner.Predicates.With.owner(
                    JavaClass.Predicates.equivalentTo(PreservationContext.class)
                            .or(JavaClass.Predicates.equivalentTo(AdvisoryEffects.class)))));

    /** GAS-P4-038: Spring's own managers commit an open transaction when they restore auto-commit after a failed rollback. */
    @ArchTest
    static final ArchRule transactionsAreEndedOnlyByTheContainedManager = noClasses()
            .that().doNotHaveFullyQualifiedName(BASE + ".data.ContainedTransactionManager")
            .should().dependOnClassesThat().haveFullyQualifiedName("org.springframework.jdbc.support.JdbcTransactionManager")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                    "org.springframework.jdbc.datasource.DataSourceTransactionManager")
            .orShould().dependOnClassesThat().resideInAPackage("org.springframework.transaction.annotation..");

    /** GAS-P4-037, GAS-P4-040: only the migrator starts Flyway, on one connection and with connections it can stop. */
    @ArchTest
    static final ArchRule flywayIsStartedOnlyByTheMigrator = noClasses()
            .that().doNotHaveFullyQualifiedName(BASE + ".migration.SchemaMigrator")
            .should().dependOnClassesThat().haveFullyQualifiedName("org.flywaydb.core.Flyway");

    /**
     * D4-51D: the product has no source of a host binding or process identity: nothing constructs one, and only the recorded
     * token of another process is parsed, to compare it.
     */
    @ArchTest
    static final ArchRule noProductSourceOfAnOwnerIdentity = noClasses()
            .should().callConstructor(InstallationBinding.class, String.class, String.class, ProcessIdentity.Platform.class)
            .orShould().callConstructor(EffectOwner.class, InstallationBinding.class, UUID.class, Instant.class,
                    ProcessIdentity.class);

    @ArchTest
    static final ArchRule onlyARecordedIdentityIsParsed = noClasses()
            .that().haveNameNotMatching(".*\\.data\\.ownership\\.OwnerToken(\\$.*)?")
            .should().callMethod(ProcessIdentity.class, "parse", String.class);

    /** D4-51D: effect ownership takes its identities as arguments; it reads no configuration, host or process fact. */
    @ArchTest
    static final ArchRule effectOwnershipReadsNoHostFact = noClasses()
            .that().resideInAPackage(BASE + ".data.ownership..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + ".platform..", BASE + ".config..", "java.net..",
                    "java.nio.file..", "java.io..", "java.lang.management..")
            .orShould().dependOnClassesThat().areAssignableTo(ProcessHandle.class)
            .orShould().dependOnClassesThat().areAssignableTo(ProcessBuilder.class)
            .orShould().callMethod(System.class, "getenv", String.class)
            .orShould().callMethod(System.class, "getenv");

    /**
     * D4-51D, Gate C increment C5: the host identifier, native process identity and installation fence are not qualified and
     * not wired. Nothing in the product outside their package depends on them, including effect ownership, so no value
     * they produce can reach an admission, and no setting can change that. Removing this rule is an activation step.
     */
    @ArchTest
    static final ArchRule installationMechanismsAreNotWired = noClasses()
            .that().resideOutsideOfPackage(BASE + ".platform.installation..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + ".platform.installation..");

    /** OD-4: ownership is used only behind the runtime identity, so a mismatch stops every new effect. */
    @ArchTest
    static final ArchRule ownershipOnlyBehindTheRuntimeIdentity = noClasses()
            .that().doNotBelongToAnyOf(AdmittedEffects.class)
            .should().callMethod(EffectOwnership.class, "acquire", UUID.class, EffectOwner.class)
            .orShould().callMethod(EffectOwnership.class, "acquire", OperationLocks.LockingSession.class, UUID.class,
                    EffectOwner.class)
            .orShould().callMethod(EffectOwnership.class, "acquireInserting", OperationLocks.LockingSession.class,
                    FileOperationRepository.NewOperation.class, String.class, EffectOwner.class)
            .orShould().callMethod(EffectOwnership.class, "acquireInserting", FileOperationRepository.NewOperation.class,
                    String.class, EffectOwner.class)
            .orShould().callMethod(EffectOwnership.class, "reclaim", OperationLocks.LockingSession.class, UUID.class,
                    EffectOwner.class, FormerOwnerExclusion.class)
            .orShould().callMethod(EffectTransactions.class, "run", String.class, Collection.class, Function.class);

    /** D4-51, Gate C increment C12: the product has nothing that could exclude a former owner, so it can reclaim nothing. */
    @ArchTest
    static final ArchRule theProductExcludesNoFormerOwner = noClasses()
            .that().haveNameNotMatching(".*\\.FormerOwnerExclusion\\$1")
            .should().implement(FormerOwnerExclusion.class);
}
