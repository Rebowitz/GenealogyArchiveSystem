package org.genealogyarchive.candidate;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.platform.installation.FixtureMechanisms;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Findings 100-02 and 100-03 (D4-46 Assignment 101): whatever maintenance would change has to belong to the one disposable installation, before and
 * while it is changed. The unrelated targets are stand-ins inside the test's own directory and database server.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MaintenanceTargetsIT {

    private CandidateFixture c;
    private Path temp;
    private RunningExecutable running;

    interface Change {
        void apply() throws Exception;
    }

    @BeforeAll
    void setUp(@TempDir Path temp) throws Exception {
        this.temp = temp.toRealPath();
        c = CandidateFixture.fresh(temp);
        c.configure(UUID.randomUUID(), c.newRoot());
        running = RunningExecutableTest.runningFrom(CandidateFixture.PACKAGE);
    }

    @AfterAll
    void end() {
        c.close();
    }

    private InstalledMaintenanceHost host() {
        return new InstalledMaintenanceHost(c.config, c.admin, FixtureMechanisms.FIXTURE, running, FixtureActions::new);
    }

    private InstalledMaintenanceHost admitted() {
        InstalledMaintenanceHost host = host();
        try (HikariDataSource admin = DataSources.createOnDemand(host.administrative(), "maintenance")) {
            assertThat(host.admit(admin).name()).isEqualTo(c.db.name());
        }
        return host;
    }

    /** With the file changed, maintenance is not admitted, and nothing but that change is different afterwards. */
    private void refusedWith(Path file, String content, String why) throws Exception {
        byte[] before = Files.readAllBytes(file);
        Files.writeString(file, content);
        try {
            refused(why);
        } finally {
            Files.write(file, before);
        }
    }

    private void refused(String why) throws Exception {
        Map<String, String> before = C14CorrectionsIT.state(c);
        assertThatThrownBy(this::admitted).as(why).isInstanceOf(RuntimeException.class).hasMessageContaining(why);
        assertThat(C14CorrectionsIT.state(c)).isEqualTo(before);
    }

    @Test
    void targets_everyDirectoryNeedsItsOwnMark() throws Exception {
        admitted();
        Map<String, Path> all = new LinkedHashMap<>();
        all.put("settings", c.etc);
        all.put("attempt record", c.admin);
        all.put("application", c.application.getParent());
        all.put("staging directory", c.staging);
        all.put("cache directory", c.staging.resolveSibling("cache"));
        all.put("storage root", c.newRoot());
        for (Map.Entry<String, Path> d : all.entrySet()) {
            refusedWith(DisposableFixture.witness(d.getValue()), DisposableFixture.TOKEN_PREFIX + UUID.randomUUID(), "is not disposable test storage");
        }
        Path elsewhere = Files.createDirectories(temp.resolve("unrelated-fence"));
        String identity = Files.readString(c.etc.resolve(CandidateInstallation.FILE_NAME));
        refusedWith(c.etc.resolve(CandidateInstallation.FILE_NAME), identity.replace("fence=" + c.fence, "fence=" + elsewhere.resolve("installation.fence")),
                "directory of the fence");
    }

    private static Path link(Path link, Path to) throws Exception {
        if (SafeFiles.host() == HostPlatform.WINDOWS) {
            // A junction, which needs no privilege.
            assertThat(new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), to.toString()).inheritIO().start().waitFor()).isZero();
        } else {
            Files.createSymbolicLink(link, to);
        }
        return link;
    }

    /** The mark beside a link says nothing about where the link leads. */
    @Test
    void targets_aLinkIsLookedAtWhereItLeads() throws Exception {
        Path unrelated = Files.createDirectories(temp.resolve("unrelated"));
        Files.writeString(unrelated.resolve(InstalledMaintenanceHost.APPLICATION), "an unrelated application");
        Path link = link(temp.resolve("link"), unrelated);
        try {
            c.mark(link);
            Path settings = c.admin.resolve(InstalledMaintenanceHost.FILE_NAME);
            refusedWith(settings, Files.readString(settings).replace("application=" + c.application, "application=" + link.resolve(InstalledMaintenanceHost.APPLICATION)),
                    "not a canonical absolute path");
            refusedWith(c.config, Files.readString(c.config).replace(c.staging.resolveSibling("cache").toString(), link.toString()),
                    "it leads to " + unrelated);
        } finally {
            Files.delete(link);
        }
    }

    /** Assignment 102: the services start, and the host sets aside, one certain file. Another one beside it, there or not, is not maintained. */
    @Test
    void targets_onlyTheFileThatTheServicesStartIsTheApplication() throws Exception {
        Path settings = c.admin.resolve(InstalledMaintenanceHost.FILE_NAME);
        Path other = c.application.resolveSibling("other.jar");
        String changed = Files.readString(settings).replace("application=" + c.application, "application=" + other);
        refusedWith(settings, changed, "not what the installed services run");
        Files.writeString(other, "another application");
        try {
            refusedWith(settings, changed, "not what the installed services run");
            refusedWith(settings, Files.readString(settings).replace("application=" + c.application, "application="
                    + c.application.resolveSibling(InstalledMaintenanceHost.APPLICATION.toUpperCase(java.util.Locale.ROOT))), "");
        } finally {
            Files.delete(other);
        }
        // Neither in place nor set aside, or both, or not a file: seen before anything is begun.
        Path elsewhere = temp.resolve("moved-away.jar");
        Files.move(c.application, elsewhere);
        try {
            refused("is missing");
            Files.createDirectory(c.application);
            refused("is not a file");
            Files.delete(c.application);
        } finally {
            Files.move(elsewhere, c.application);
        }
        Path aside = Files.writeString(c.application.resolveSibling(InstalledMaintenanceHost.APPLICATION + ".frozen"), "x");
        try {
            refused("both ");
        } finally {
            Files.delete(aside);
        }
        admitted();
    }

    /**
     * Assignment 102: behind a link, {@code ..} leads elsewhere than its text says (on Linux). The marks at the place named by the text
     * would admit what is then changed at the other.
     */
    @Test
    void targets_aPathWithAWayBackIsRefused() throws Exception {
        Path unrelated = Files.createDirectories(temp.resolve("elsewhere").resolve("deep"));
        Path link = link(c.etc.getParent().resolve("way"), unrelated);
        try {
            String identity = Files.readString(c.etc.resolve(CandidateInstallation.FILE_NAME));
            Path back = link.resolve("..");
            if (SafeFiles.host() != HostPlatform.WINDOWS) {
                assertThat(back.toRealPath()).as("not what its text says").isNotEqualTo(back.normalize());
            }
            for (Path way : new Path[] {back, c.etc.resolve("..")}) {
                refusedWith(c.config, Files.readString(c.config).replace(c.staging.resolveSibling("cache").toString(),
                        way.resolve("storage").resolve("cache").toString()), "is not a canonical absolute path");
                refusedWith(c.etc.resolve(CandidateInstallation.FILE_NAME), identity.replace("fence=" + c.fence,
                        "fence=" + way.resolve("etc").resolve("installation.fence")), "fence");
                Path settings = c.admin.resolve(InstalledMaintenanceHost.FILE_NAME);
                for (String key : new String[] {"service.passwordFile", "target", "checkpoint", "application", "admin.passwordFile"}) {
                    String now = Files.readString(settings);
                    String value = now.lines().filter(l -> l.startsWith(key + "=")).findFirst().orElseThrow().substring(key.length() + 1);
                    refusedWith(settings, now.replace(key + "=" + value, key + "=" + way.resolve(c.etc.getParent().relativize(Path.of(value)))), key);
                }
                for (Path[] p : new Path[][] {{way.resolve("etc").resolve(c.config.getFileName()), c.admin}, {c.config, way.resolve("admin")},
                        {Path.of("installation.yml"), c.admin}}) {
                    assertThatThrownBy(() -> new InstalledMaintenanceHost(p[0], p[1], FixtureMechanisms.FIXTURE, running, FixtureActions::new))
                            .isInstanceOf(CandidateRefused.class);
                }
            }
        } finally {
            Files.delete(link);
        }
        admitted();
    }

    @Test
    void targets_rolesAndServicesOfSomethingElseAreRefused() throws Exception {
        for (String role : new String[] {c.roles.runtimeRole(), c.roles.adminRole()}) {
            String mark = c.sql.sql("SELECT shobj_description(oid, 'pg_authid') FROM pg_roles WHERE rolname = :r").param("r", role).query(String.class).single();
            c.sql.sql("COMMENT ON ROLE " + role + " IS 'another installation'").update();
            try {
                refused("Role " + role + " is not a disposable test role");
            } finally {
                c.sql.sql("COMMENT ON ROLE " + role + " IS '" + mark + "'").update();
            }
        }
        refusedWith(c.etc.resolve(FixtureActions.UNITS), temp.resolve("other.jar") + "\n" + c.config + "\n", "the services start");
    }

    @Test
    void targets_nothingIsChangedWithoutAdmission() throws Exception {
        InstalledMaintenanceHost host = host();
        for (Change change : new Change[] {host::holdRecord, host::freeze, host::installLaunchArtifacts, host::configureRuntimeCredential, host::unfreeze}) {
            assertThatThrownBy(change::apply).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not established to be disposable");
        }
        assertThat(c.admin.resolve(AttemptRecord.FILE_NAME)).doesNotExist();
        assertThat(c.application).exists();
        // An admission that failed at its last check is none.
        InstalledMaintenanceHost failed = host();
        try (HikariDataSource admin = DataSources.createOnDemand(failed.administrative(), "maintenance")) {
            changed(c.target, "another application", () -> failed.admit(admin), "maintained only by the package");
        }
        assertThatThrownBy(failed::freeze).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not established to be disposable");
    }

    /** What was admitted is what is changed. */
    @Test
    void targets_aChangeAfterAdmissionIsRefused() throws Exception {
        InstalledMaintenanceHost host = admitted();
        Map<String, String> before = C14CorrectionsIT.state(c);
        changed(c.config, Files.readString(c.config).replace(c.db.name(), "gas_test_another"), host::freeze, "no longer configured");
        changed(DisposableFixture.witness(c.newRoot()), "something else", host::freeze, "is not disposable test storage");
        changed(DisposableFixture.witness(c.application.getParent()), "something else", host::installLaunchArtifacts, "is not disposable test storage");
        changed(c.target, "another application", host::executable, "maintained only by the package");
        changed(c.target, "another application", host::installLaunchArtifacts, "maintained only by the package");
        assertThat(C14CorrectionsIT.state(c)).isEqualTo(before);
    }

    private void changed(Path file, String content, Change use, String why) throws Exception {
        byte[] before = Files.readAllBytes(file);
        Files.writeString(file, content);
        try {
            assertThatThrownBy(use::apply).as(why).isInstanceOf(RuntimeException.class).hasMessageContaining(why);
        } finally {
            Files.write(file, before);
        }
    }

    /** The address leads to another database by the time it is used. */
    @Test
    void targets_everyConnectionIsToTheExaminedDatabase() throws Exception {
        boolean[] moved = {false};
        var source = new DriverManagerDataSource() {
            @Override
            public java.sql.Connection getConnection() throws java.sql.SQLException {
                return java.sql.DriverManager.getConnection(moved[0] ? System.getenv("GAS_TEST_DB_URL") : c.db.url(),
                        System.getenv("GAS_TEST_DB_USER"), System.getenv("GAS_TEST_DB_PASSWORD"));
            }
        };
        DisposableFixture.Database examined = DisposableFixture.database(source);
        var only = DisposableFixture.only(source, examined);
        only.getConnection().close();
        moved[0] = true;
        assertThatThrownBy(only::getConnection).isInstanceOf(CandidateRefused.class).hasMessageContaining("not to the examined");
        assertThatThrownBy(() -> DisposableFixture.database(source)).isInstanceOf(CandidateRefused.class);
    }
}
