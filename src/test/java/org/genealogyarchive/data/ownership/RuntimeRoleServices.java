package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Test-only (Gate C increment C13): the services of {@link PreservationFixture} connect as the runtime role with exactly the
 * adopted privileges, to a database that the administrative role migrated. A test's own statements stay the DBA's.
 */
public final class RuntimeRoleServices implements BeforeAllCallback, AfterAllCallback {

    /** Migrated once and copied for each test. The copies share its roles, as no installation may, and are dropped before it. */
    private static TestDatabase template;
    private static TestDatabase.Roles roles;

    @Override
    public void beforeAll(ExtensionContext context) {
        install(null);
    }

    @Override
    public void afterAll(ExtensionContext context) {
        uninstall();
    }

    public static void uninstall() {
        PreservationFixture.deployBy(null);
        template.close();
    }

    /** @param assembly see {@link PreservationFixture.Deployment} */
    public static void install(PreservationFixture.Assembly assembly) {
        template = TestDatabase.createFresh();
        roles = template.provisionNew();
        try (HikariDataSource admin = DataSources.create(roles.admin(), "admin", 2)) {
            CandidateControlMigration.migrate(admin, "synthetic-test-installation", "synthetic-test-host");
            AdoptedGrants grants = new AdoptedGrants(JdbcClient.create(admin), roles.adminRole(), roles.runtimeRole());
            Transactions.template(admin).executeWithoutResult(s -> {
                grants.grant();
                grants.allowLogin(true);
            });
            if (!grants.privilegeProblems().isEmpty()) {
                throw new IllegalStateException(grants.privilegeProblems().toString());
            }
        }
        PreservationFixture.deployBy(new PreservationFixture.Deployment(RuntimeRoleServices::database, RuntimeRoleServices::connect,
                RuntimeRoleServices::examine, assembly));
    }

    /** A copy does not carry the privileges on the database itself. */
    private static TestDatabase database() {
        TestDatabase db = template.copy();
        try (Connection c = db.connectAsDba(); var s = c.createStatement()) {
            s.execute("REVOKE ALL ON DATABASE " + db.name() + " FROM PUBLIC");
            s.execute("GRANT CONNECT ON DATABASE " + db.name() + " TO " + roles.adminRole() + ", " + roles.runtimeRole());
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return db;
    }

    private static HikariDataSource connect(TestDatabase db) {
        return DataSources.create(new DatabaseSettings(db.url(), roles.runtimeRole(), roles.runtime().password(), 12), "runtime");
    }

    /** For the reader of a local run: many tests leave records that no accepted writer produces, and should be refused. */
    private static void examine(DataSource ds) {
        HistoricalAdmission.examine(JdbcClient.create(ds)).findings().forEach(f -> System.out.println("ADMISSION " + f));
    }
}
