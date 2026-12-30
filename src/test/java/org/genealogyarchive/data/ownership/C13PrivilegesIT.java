package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.Maintenance.Maintain;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C13: the adopted allocation (OD-6) as it takes effect in a disposable database, and what departs from it. */
class C13PrivilegesIT {

    private C13Harness h;

    @BeforeEach
    void setUp() {
        h = C13Harness.ready();
    }

    @AfterAll
    static void closeShared() {
        C13Harness.closeShared();
    }

    private void dba(String statement) {
        h.sql.sql(statement).update();
    }

    private List<String> problems() throws SQLException {
        try (Connection c = h.connectAsAdmin()) {
            return new AdoptedGrants(JdbcClient.create(new SingleConnectionDataSource(c, true)), h.roles.adminRole(), h.roles.runtimeRole()).privilegeProblems();
        }
    }

    @Test
    void c13_20_theRuntimeRoleCannotDoWhatWasNotAdopted() throws Exception {
        try (Connection c = h.connectAsRuntime(); var s = c.createStatement()) {
            s.execute("SELECT * FROM gas.installation_state");
            s.execute("UPDATE gas.archive_instance SET archive_name = archive_name");
            for (String forbidden : List.of("SELECT * FROM gas.maintenance_receipt", "INSERT INTO gas.maintenance_receipt DEFAULT VALUES",
                    "UPDATE gas.installation_state SET mode = 'OFFLINE'", "UPDATE gas.archive_instance SET archive_id = gen_random_uuid()",
                    "INSERT INTO gas.archive_instance DEFAULT VALUES", "DELETE FROM gas.archive_instance",
                    "DELETE FROM gas.file_content", "DELETE FROM gas.file_operation", "DELETE FROM gas.app_user", "UPDATE gas.change_history SET actor_kind = 'x'",
                    "DELETE FROM gas.change_history", "UPDATE gas.file_operation_event SET detail = 'x'", "DELETE FROM gas.quarantine_object",
                    "UPDATE gas.flyway_schema_history SET success = true", "TRUNCATE gas.file_operation", "TRUNCATE gas.worker_presence",
                    "ALTER TABLE gas.file_content DISABLE TRIGGER ALL", "DROP TABLE gas.worker_presence", "CREATE TABLE gas.x (a int)",
                    "CREATE TABLE public.x (a int)", "CREATE TEMPORARY TABLE x (a int)", "CREATE SCHEMA x", "CREATE FUNCTION gas.f() RETURNS int LANGUAGE sql AS 'SELECT 1'",
                    "SELECT setval(oid::regclass, 1) FROM pg_class WHERE relkind = 'S' AND relnamespace = 'gas'::regnamespace",
                    "CREATE ROLE x", "ALTER ROLE " + h.roles.adminRole() + " NOLOGIN", "SET ROLE " + h.roles.adminRole(), "SET session_replication_role = 'replica'", "COPY gas.app_user TO PROGRAM 'x'")) {
                assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> s.execute(forbidden))).as(forbidden).isInstanceOf(SQLException.class)
                        .satisfies(e -> assertThat(((SQLException) e).getSQLState()).as(forbidden + ": " + e.getMessage()).isEqualTo("42501"));
            }
        }
        // This only warns that nothing was granted.
        try (Connection c = h.connectAsRuntime(); var s = c.createStatement()) {
            s.execute("GRANT SELECT ON gas.app_user TO PUBLIC");
        }
        assertThat(problems()).isEmpty();
        // Each statement is refused for lack of privilege, not because it is wrong: the DBA's would get further.
        try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            s.execute("CREATE TEMPORARY TABLE x (a int)");
            s.execute("CREATE TABLE gas.x (a int)");
            c.rollback();
        }
    }

    /** Every way in which the effective authority can depart from the adopted one is found, whatever grants it. */
    @Test
    void c13_21_anyDepartureInEffectiveAuthorityIsFound() throws Exception {
        String r = h.roles.runtimeRole();
        String a = h.roles.adminRole();
        String db = h.db.name();
        String other = db + "_former";
        Map<String, String> departures = new LinkedHashMap<>();
        departures.put("GRANT DELETE ON gas.file_content TO " + r, "REVOKE DELETE ON gas.file_content FROM " + r);
        departures.put("REVOKE INSERT ON gas.citation FROM " + r, "GRANT INSERT ON gas.citation TO " + r);
        departures.put("GRANT SELECT ON gas.maintenance_receipt TO PUBLIC", "REVOKE SELECT ON gas.maintenance_receipt FROM PUBLIC");
        departures.put("GRANT UPDATE (archive_id) ON gas.archive_instance TO " + r, "REVOKE UPDATE (archive_id) ON gas.archive_instance FROM " + r);
        departures.put("GRANT UPDATE (actor_kind) ON gas.change_history TO PUBLIC", "REVOKE UPDATE (actor_kind) ON gas.change_history FROM PUBLIC");
        departures.put("GRANT TRUNCATE ON gas.worker_presence TO " + r, "REVOKE TRUNCATE ON gas.worker_presence FROM " + r);
        departures.put("GRANT SELECT ON gas.citation TO " + r + " WITH GRANT OPTION", "REVOKE GRANT OPTION FOR SELECT ON gas.citation FROM " + r + " CASCADE");
        departures.put("GRANT UPDATE ON ALL SEQUENCES IN SCHEMA gas TO " + r, "REVOKE UPDATE ON ALL SEQUENCES IN SCHEMA gas FROM " + r);
        departures.put("GRANT CREATE ON SCHEMA gas TO " + r, "REVOKE CREATE ON SCHEMA gas FROM " + r);
        departures.put("GRANT CREATE ON SCHEMA public TO PUBLIC", "REVOKE CREATE ON SCHEMA public FROM PUBLIC");
        departures.put("GRANT TEMPORARY ON DATABASE " + db + " TO PUBLIC", "REVOKE TEMPORARY ON DATABASE " + db + " FROM PUBLIC");
        departures.put("GRANT pg_read_all_data TO " + r, "REVOKE pg_read_all_data FROM " + r);
        departures.put("ALTER ROLE " + r + " CREATEDB", "ALTER ROLE " + r + " NOCREATEDB");
        departures.put("ALTER ROLE " + a + " SUPERUSER", "ALTER ROLE " + a + " NOSUPERUSER");
        departures.put("GRANT " + r + " TO " + a + " WITH SET TRUE", "GRANT " + r + " TO " + a + " WITH SET FALSE");
        departures.put("ALTER TABLE gas.worker_presence OWNER TO " + r, "ALTER TABLE gas.worker_presence OWNER TO " + a);
        departures.put("ALTER FUNCTION gas.reject_removal() SECURITY DEFINER", "ALTER FUNCTION gas.reject_removal() SECURITY INVOKER");
        departures.put("ALTER DEFAULT PRIVILEGES IN SCHEMA gas GRANT SELECT ON TABLES TO " + r, "ALTER DEFAULT PRIVILEGES IN SCHEMA gas REVOKE SELECT ON TABLES FROM " + r);
        departures.put("ALTER DATABASE " + db + " OWNER TO " + a, "ALTER DATABASE " + db + " OWNER TO CURRENT_USER");
        departures.put("GRANT SET ON PARAMETER session_replication_role TO " + r, "REVOKE SET ON PARAMETER session_replication_role FROM " + r);
        departures.put("GRANT CONNECT ON DATABASE postgres TO " + r, "REVOKE CONNECT ON DATABASE postgres FROM " + r);
        assertThat(problems()).isEmpty();
        dba("CREATE ROLE " + other);
        departures.put("GRANT SELECT ON gas.app_user TO " + other, "REVOKE SELECT ON gas.app_user FROM " + other);
        departures.put("GRANT " + r + " TO " + other, "REVOKE " + r + " FROM " + other);
        eachIsFound(departures);
    }

    private void eachIsFound(Map<String, String> departures) throws SQLException {
        String r = h.roles.runtimeRole();
        String a = h.roles.adminRole();
        String db = h.db.name();
        for (var d : departures.entrySet()) {
            dba(d.getKey());
            assertThat(problems()).as(d.getKey()).isNotEmpty();
            dba(d.getValue());
            if (d.getKey().contains("OWNER TO " + r)) {
                // Taking the table back does not restore what its owner's grants were.
                dba("GRANT SELECT, INSERT, UPDATE, DELETE ON gas.worker_presence TO " + r);
            } else if (d.getKey().contains("OWNER TO " + a)) {
                dba("GRANT CONNECT ON DATABASE " + db + " TO " + a);
            }
            assertThat(problems()).as("undone by " + d.getValue()).isEmpty();
        }
    }

    /** Finding 94-04: the names of the privileges are those adopted, but they may be passed on, or reach further than they say. */
    @Test
    void a95_04_grantOptionsAndIndirectAuthorityAreFound() throws Exception {
        String r = h.roles.runtimeRole();
        String a = h.roles.adminRole();
        String db = h.db.name();
        assertThat(problems()).isEmpty();
        Map<String, String> departures = new LinkedHashMap<>();
        for (String granted : List.of("CONNECT ON DATABASE " + db, "USAGE ON SCHEMA gas", "SELECT ON gas.citation", "UPDATE (archive_name) ON gas.archive_instance",
                "USAGE ON ALL SEQUENCES IN SCHEMA gas")) {
            departures.put("GRANT " + granted + " TO " + r + " WITH GRANT OPTION", "REVOKE GRANT OPTION FOR " + granted + " FROM " + r);
        }
        departures.put("GRANT CONNECT ON DATABASE " + db + " TO " + a + " WITH GRANT OPTION", "REVOKE GRANT OPTION FOR CONNECT ON DATABASE " + db + " FROM " + a);
        departures.put("GRANT EXECUTE ON FUNCTION gas.reject_removal() TO " + r + " WITH GRANT OPTION", "REVOKE EXECUTE ON FUNCTION gas.reject_removal() FROM " + r);
        departures.put("GRANT USAGE ON SCHEMA public TO " + r, "REVOKE USAGE ON SCHEMA public FROM " + r);
        departures.put("GRANT EXECUTE ON FUNCTION pg_catalog.pg_read_file(text) TO PUBLIC", "REVOKE EXECUTE ON FUNCTION pg_catalog.pg_read_file(text) FROM PUBLIC");
        departures.put("CREATE FUNCTION public.elevated() RETURNS bigint LANGUAGE sql SECURITY DEFINER AS 'SELECT count(*) FROM gas.maintenance_receipt'",
                "DROP FUNCTION public.elevated()");
        departures.put("CREATE VIEW public.elevated AS SELECT * FROM gas.maintenance_receipt; GRANT SELECT ON public.elevated TO PUBLIC", "DROP VIEW public.elevated");
        departures.put("CREATE RULE elevated AS ON DELETE TO gas.worker_presence DO ALSO DELETE FROM gas.app_user", "DROP RULE elevated ON gas.worker_presence");
        // The runtime role may not call them, and they run all the same.
        for (String rights : List.of("SECURITY DEFINER", "SECURITY INVOKER")) {
            departures.put("CREATE FUNCTION public.elevated() RETURNS trigger LANGUAGE plpgsql " + rights + " AS 'BEGIN RETURN NULL; END';"
                            + " REVOKE EXECUTE ON FUNCTION public.elevated() FROM PUBLIC;"
                            + " CREATE TRIGGER elevated AFTER INSERT ON gas.worker_presence FOR EACH ROW EXECUTE FUNCTION public.elevated()",
                    "DROP TRIGGER elevated ON gas.worker_presence; DROP FUNCTION public.elevated()");
        }
        eachIsFound(departures);
        // A function that gives nobody any right is no departure, nor is one that the runtime role cannot call.
        dba("CREATE FUNCTION public.harmless() RETURNS int LANGUAGE sql AS 'SELECT 1'");
        dba("CREATE FUNCTION public.of_the_dba() RETURNS int LANGUAGE sql SECURITY DEFINER AS 'SELECT 1'; REVOKE EXECUTE ON FUNCTION public.of_the_dba() FROM PUBLIC");
        assertThat(problems()).isEmpty();
        dba("DROP FUNCTION public.harmless(); DROP FUNCTION public.of_the_dba()");
    }

    /** Finding 94-04, through the whole maintenance: what it grants itself it puts right; anything else keeps the installation closed. */
    @Test
    void a95_04_unresolvedAuthorityPreventsReadyAndReopening() {
        String r = h.roles.runtimeRole();
        dba("GRANT USAGE ON SCHEMA gas TO " + r + " WITH GRANT OPTION");
        dba("GRANT UPDATE (archive_name) ON gas.archive_instance TO " + r + " WITH GRANT OPTION");
        h.run(new Maintain());
        assertThat(h.sql.sql("SELECT has_schema_privilege(:r, 'gas', 'USAGE WITH GRANT OPTION')"
                        + " OR has_column_privilege(:r, 'gas.archive_instance', 'archive_name', 'UPDATE WITH GRANT OPTION')")
                .param("r", r).query(Boolean.class).single()).isFalse();
        h.host.calls.clear();
        dba("GRANT CONNECT ON DATABASE " + h.db.name() + " TO " + r + " WITH GRANT OPTION");
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("with grant option");
        assertThat(h.host.calls).as("before any effect").isEmpty();
        dba("REVOKE GRANT OPTION FOR CONNECT ON DATABASE " + h.db.name() + " FROM " + r);

        String external = "CREATE FUNCTION public.elevated() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER AS 'BEGIN RETURN NULL; END';"
                + " CREATE TRIGGER elevated AFTER INSERT ON gas.worker_presence FOR EACH ROW EXECUTE FUNCTION public.elevated()";
        String remove = "DROP TRIGGER elevated ON gas.worker_presence; DROP FUNCTION public.elevated()";
        dba(external);
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("elevated");
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(h.runtimeOpen()).isFalse();
        dba(remove);

        h.host.before = name -> {
            if (name.equals("commit opening the runtime role")) {
                throw new SyntheticMaintenanceHost.Killed(name);
            }
        };
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(SyntheticMaintenanceHost.Killed.class);
        h.host.before = name -> { };
        dba(external);
        assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("elevated");
        assertThat(h.runtimeOpen()).isFalse();
        dba(remove);
        h.reopen();
        assertThat(h.runtimeOpen()).isTrue();
    }

    private boolean maintainIsSupported() {
        return h.sql.sql("SELECT current_setting('server_version_num')::int >= 170000").query(Boolean.class).single();
    }

    /** Residual of finding 94-04: sequences and every operation on relations outside the schema, whoever was granted them. */
    @Test
    void a97_04_everyPrivilegeOnSequencesAndRelationsElsewhereIsFound() throws Exception {
        String r = h.roles.runtimeRole();
        dba("CREATE SEQUENCE public.outside; CREATE TABLE public.outside_table (a int)");
        assertThat(problems()).as("they give the runtime role nothing").isEmpty();
        Map<String, String> departures = new LinkedHashMap<>();
        List<String> granted = new java.util.ArrayList<>(List.of("UPDATE ON SEQUENCE public.outside", "SELECT ON SEQUENCE public.outside",
                "USAGE ON SEQUENCE public.outside", "TRUNCATE ON public.outside_table", "UPDATE (a) ON public.outside_table",
                "UPDATE ON pg_catalog.pg_proc", "SELECT (rolpassword) ON pg_catalog.pg_authid"));
        if (maintainIsSupported()) {
            granted.addAll(List.of("MAINTAIN ON public.outside_table", "MAINTAIN ON gas.citation", "MAINTAIN ON pg_catalog.pg_proc"));
        }
        for (String g : granted) {
            for (String to : List.of("PUBLIC", r)) {
                departures.put("GRANT " + g + " TO " + to, "REVOKE " + g + " FROM " + to);
            }
        }
        eachIsFound(departures);
        // It is real: the names and privileges adopted for the schema are all unchanged, and the runtime role sets the sequence.
        dba("GRANT UPDATE ON SEQUENCE public.outside TO PUBLIC");
        try (Connection c = h.connectAsRuntime(); var s = c.createStatement()) {
            s.execute("SELECT setval('public.outside', 42)");
        }
        assertThat(problems()).singleElement().asString().contains("access to sequence").contains("outside");
        dba("DROP SEQUENCE public.outside; DROP TABLE public.outside_table");
        assertThat(problems()).isEmpty();
    }

    @Test
    void a97_04_theyPreventReadyAndReopening() {
        Map<String, String> external = new LinkedHashMap<>();
        external.put("CREATE SEQUENCE public.outside; GRANT UPDATE ON SEQUENCE public.outside TO PUBLIC", "DROP SEQUENCE public.outside");
        if (maintainIsSupported()) {
            external.put("CREATE TABLE public.outside (a int); GRANT MAINTAIN ON public.outside TO PUBLIC", "DROP TABLE public.outside");
        }
        for (var e : external.entrySet()) {
            dba(e.getKey());
            h.host.calls.clear();
            assertThatThrownBy(() -> h.run(new Maintain())).as(e.getKey()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("outside");
            assertThat(h.mode()).isEqualTo("OFFLINE");
            assertThat(h.runtimeOpen()).isFalse();
            assertThat(h.host.calls).doesNotContain("commit READY", "unfreeze");
            dba(e.getValue());

            h.host.before = name -> {
                if (name.equals("commit opening the runtime role")) {
                    throw new SyntheticMaintenanceHost.Killed(name);
                }
            };
            assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(SyntheticMaintenanceHost.Killed.class);
            h.host.before = name -> { };
            h.host.calls.clear();
            dba(e.getKey());
            assertThatThrownBy(() -> h.reopen()).as(e.getKey()).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("outside");
            assertThat(h.host.calls).isEmpty();
            assertThat(h.runtimeOpen()).isFalse();
            dba(e.getValue());
            h.reopen();
            assertThat(h.runtimeOpen()).isTrue();
        }
    }

    @Test
    void c13_22_maintenanceRestoresTheAdoptedPrivilegesAndRefusesOtherRoles() {
        String r = h.roles.runtimeRole();
        dba("GRANT DELETE ON gas.file_content TO " + r);
        dba("REVOKE SELECT ON gas.app_user FROM " + r);
        h.run(new Maintain());
        assertThat(h.sql.sql("SELECT has_table_privilege(:r, 'gas.file_content', 'DELETE') OR NOT has_table_privilege(:r, 'gas.app_user', 'SELECT')")
                .param("r", r).query(Boolean.class).single()).isFalse();
        // What it does not grant itself, it does not take away either: it refuses, before any effect or at validation.
        int calls = h.host.calls.size();
        dba("GRANT pg_read_all_data TO " + r);
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("memberships");
        assertThat(h.host.calls).hasSize(calls);
        dba("REVOKE pg_read_all_data FROM " + r);
        dba("GRANT SELECT ON gas.maintenance_receipt TO PUBLIC");
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class);
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(h.runtimeOpen()).isFalse();
        dba("REVOKE SELECT ON gas.maintenance_receipt FROM PUBLIC");
    }
}
