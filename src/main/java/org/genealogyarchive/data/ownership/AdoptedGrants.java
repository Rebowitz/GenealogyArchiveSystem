package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The database authority of an installation, exactly as adopted by the owner (OD-6; PHASE-4-DECISIONS, 2026-12-29, D4-46
 * Assignment 93). The administrative role grants the runtime role these privileges after a migration, and nothing else. What
 * is verified is the <b>effective</b> authority: including privileges through PUBLIC, columns, memberships, defaults and functions
 * that run with their owner's rights. None of it may be passed on, and nothing the runtime role can reach, by calling it or
 * through a trigger or rule of the schema, may lie outside the schema and its owner. Where that is not so, it is refused, not
 * examined further.
 *
 * <p>There is no way to add a privilege here at run time. A writer that needs more is refused by the database, and the
 * allocation is brought to the owner.
 */
final class AdoptedGrants {

    private static final String S = "SELECT";
    private static final String SI = "SELECT, INSERT";
    private static final String SIU = "SELECT, INSERT, UPDATE";
    private static final String SIUD = "SELECT, INSERT, UPDATE, DELETE";

    /** Every table the runtime role may use, with all it may do there. A table that is not listed is not granted. */
    static final Map<String, String> TABLES = tables(Map.of(
            S, "schema_identity friendly_id_series flyway_schema_history installation_state parentage_qualifier person_name_type"
                    + " place_name_type place_type relationship_type archive_instance",
            SI, "capture_session_group change_history file_derivation file_operation_event file_upload_batch grouping_run_group"
                    + " historical_date integrity_finding_observation",
            SIU, "app_user archival_file archival_record background_job capture_session citation file_content"
                    + " file_content_generation file_operation grouping_run integrity_finding integrity_scan quarantine_object"
                    + " record_classification record_role_type repository source storage_volume unresolved_object",
            SIUD, "file_capture_context record_file record_role worker_presence",
            "SELECT, INSERT, DELETE", "physical_location_owner"));

    /** The only column privileges: the archive's name and ingestion destination, never its identity. */
    private static final Set<String> ARCHIVE_UPDATES = Set.of("archive_name", "ingestion_volume_id", "row_version");

    private final JdbcClient jdbc;
    private final String admin;
    private final String runtime;

    AdoptedGrants(JdbcClient jdbc, String admin, String runtime) {
        for (String role : List.of(admin, runtime)) {
            if (!role.matches("[a-z][a-z0-9_]{0,62}")) {
                throw new IllegalArgumentException("Not a plain role name: " + role);
            }
        }
        this.jdbc = jdbc;
        this.admin = admin;
        this.runtime = runtime;
    }

    private static Map<String, String> tables(Map<String, String> byPrivileges) {
        Map<String, String> tables = new TreeMap<>();
        byPrivileges.forEach((privileges, names) -> Arrays.stream(names.split(" ")).forEach(t -> tables.put(t, privileges)));
        return tables;
    }

    /** Replaces whatever the runtime role holds in the schema by the adopted privileges. In the caller's transaction. */
    void grant() {
        for (String what : List.of("ALL TABLES IN SCHEMA gas", "ALL SEQUENCES IN SCHEMA gas", "SCHEMA gas")) {
            execute("REVOKE ALL ON " + what + " FROM " + runtime);
        }
        execute("GRANT USAGE ON SCHEMA gas TO " + runtime);
        TABLES.forEach((table, privileges) -> execute("GRANT " + privileges + " ON gas." + table + " TO " + runtime));
        execute("GRANT UPDATE (" + String.join(", ", new TreeSet<>(ARCHIVE_UPDATES)) + ") ON gas.archive_instance TO " + runtime);
        execute("GRANT USAGE ON ALL SEQUENCES IN SCHEMA gas TO " + runtime);
    }

    /** Opens or closes the runtime role. In the caller's transaction. */
    void allowLogin(boolean allowed) {
        execute("ALTER ROLE " + runtime + (allowed ? " LOGIN" : " NOLOGIN"));
    }

    boolean loginAllowed() {
        return jdbc.sql("SELECT rolcanlogin FROM pg_roles WHERE rolname = :r").param("r", runtime).query(Boolean.class).single();
    }

    private void execute(String statement) {
        jdbc.sql(statement).update();
    }

    /**
     * How the roles, their memberships and the database differ from the adopted allocation. Roles are shared by the whole
     * cluster, so this includes whether the runtime role is used anywhere else.
     */
    List<String> roleProblems() {
        List<String> p = new ArrayList<>();
        expect(p, "the administrative role's attributes", "login createrole", attributes(admin));
        String of = attributes(runtime);
        expect(p, "the runtime role's attributes", "", of == null ? null : of.replace("login", "").strip());
        if (!p.isEmpty()) {
            return p;
        }
        expect(p, "this session's role", admin, one("SELECT session_user || CASE WHEN current_user <> session_user THEN ' as ' || current_user ELSE '' END"));
        expect(p, "memberships", List.of(admin + " in " + runtime + " admin inherit"), jdbc.sql("""
                SELECT m.member::regrole || ' in ' || m.roleid::regrole || CASE WHEN bool_or(m.admin_option) THEN ' admin' ELSE '' END
                       || CASE WHEN bool_or(m.inherit_option) THEN ' inherit' ELSE '' END
                       || CASE WHEN bool_or(m.set_option) THEN ' set' ELSE '' END
                  FROM pg_auth_members m
                 WHERE m.member IN (CAST(:a AS regrole), CAST(:r AS regrole)) OR m.roleid IN (CAST(:a AS regrole), CAST(:r AS regrole))
                 GROUP BY m.member, m.roleid ORDER BY 1
                """).param("a", admin).param("r", runtime).query(String.class).list());
        expect(p, "privileges on the database, apart from its owner's",
                List.of(admin + " CONNECT", runtime + " CONNECT").stream().sorted().toList(), jdbc.sql("""
                SELECT CASE WHEN x.grantee = 0 THEN 'PUBLIC' ELSE pg_get_userbyid(x.grantee) END || ' ' || x.privilege_type
                       || CASE WHEN x.is_grantable THEN ' with grant option' ELSE '' END
                  FROM pg_database d CROSS JOIN LATERAL aclexplode(coalesce(d.datacl, acldefault('d', d.datdba))) x
                 WHERE d.datname = current_database() AND x.grantee <> d.datdba
                """).query(String.class).list().stream().sorted().toList());
        expect(p, "whether the database belongs to the DBA", "true", one("""
                SELECT (r.rolsuper)::text FROM pg_database d JOIN pg_roles r ON r.oid = d.datdba WHERE d.datname = current_database()
                """));
        expect(p, "objects of either role in other databases or shared ones", List.of(), jdbc.sql("""
                SELECT DISTINCT s.refobjid::regrole || ' ' || coalesce('in ' || d.datname, 'on a shared object')
                  FROM pg_shdepend s LEFT JOIN pg_database d ON d.oid = s.dbid
                 WHERE s.refclassid = 'pg_authid'::regclass AND s.refobjid IN (CAST(:a AS regrole), CAST(:r AS regrole))
                   AND d.datname IS DISTINCT FROM current_database()
                   AND NOT (s.dbid = 0 AND s.classid = 'pg_database'::regclass
                            AND s.objid = (SELECT oid FROM pg_database WHERE datname = current_database()))
                   AND NOT (s.dbid = 0 AND s.classid = 'pg_auth_members'::regclass)
                """).param("a", admin).param("r", runtime).query(String.class).list());
        expect(p, "the owner of the schema", admin, one("SELECT nspowner::regrole::text FROM pg_namespace WHERE nspname = 'gas'"));
        return p;
    }

    /** How the effective privileges in the database differ from the adopted ones. For a migrated schema. */
    List<String> privilegeProblems() {
        List<String> p = new ArrayList<>(roleProblems());
        if (!p.isEmpty()) {
            return p;
        }
        expect(p, "objects of the schema not owned by the administrative role", List.of(), jdbc.sql("""
                SELECT c.relname::text FROM pg_class c WHERE c.relnamespace = 'gas'::regnamespace AND c.relowner <> CAST(:a AS regrole)
                UNION ALL
                SELECT f.proname::text FROM pg_proc f WHERE f.pronamespace = 'gas'::regnamespace AND f.proowner <> CAST(:a AS regrole)
                """).param("a", admin).query(String.class).list());
        expect(p, "objects owned by the runtime role", "0", one("SELECT count(*)::text FROM pg_shdepend WHERE refclassid ="
                + " 'pg_authid'::regclass AND refobjid = CAST('" + runtime + "' AS regrole) AND deptype = 'o'"));
        // Privileges by relation and column, as they take effect, whatever they come from.
        boolean maintain = jdbc.sql("SELECT current_setting('server_version_num')::int >= 170000").query(Boolean.class).single();
        String relationPrivileges = "SELECT INSERT UPDATE DELETE TRUNCATE REFERENCES TRIGGER" + (maintain ? " MAINTAIN" : "");
        Map<String, Set<String>> actual = new TreeMap<>();
        jdbc.sql("""
                SELECT c.relname, x.p FROM pg_class c CROSS JOIN unnest(string_to_array(:privileges, ' ')) x(p)
                 WHERE c.relnamespace = 'gas'::regnamespace AND c.relkind IN ('r', 'v', 'm', 'p', 'f')
                   AND has_table_privilege(:r, c.oid, x.p)
                UNION ALL
                SELECT c.relname || '.' || a.attname, x.p
                  FROM pg_class c JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
                 CROSS JOIN unnest(ARRAY['SELECT', 'INSERT', 'UPDATE', 'REFERENCES']) x(p)
                 WHERE c.relnamespace = 'gas'::regnamespace AND c.relkind IN ('r', 'v', 'm', 'p', 'f')
                   AND has_column_privilege(:r, c.oid, a.attnum, x.p) AND NOT has_table_privilege(:r, c.oid, x.p)
                """).param("r", runtime).param("privileges", relationPrivileges)
                .query((rs, n) -> actual.computeIfAbsent(rs.getString(1), t -> new TreeSet<>()).add(rs.getString(2))).list();
        Map<String, Set<String>> expected = new TreeMap<>();
        TABLES.forEach((t, privileges) -> expected.put(t, new TreeSet<>(List.of(privileges.split(", ")))));
        ARCHIVE_UPDATES.forEach(c -> expected.put("archive_instance." + c, Set.of("UPDATE")));
        Set<String> names = new TreeSet<>(actual.keySet());
        names.addAll(expected.keySet());
        for (String name : names) {
            expect(p, "the runtime role's privileges on " + name, expected.getOrDefault(name, Set.of()), actual.getOrDefault(name, Set.of()));
        }
        expect(p, "sequences with other privileges than USAGE", List.of(), jdbc.sql("""
                SELECT c.relname::text FROM pg_class c WHERE c.relnamespace = 'gas'::regnamespace AND c.relkind = 'S'
                   AND NOT (has_sequence_privilege(:r, c.oid, 'USAGE') AND NOT has_sequence_privilege(:r, c.oid, 'UPDATE')
                            AND NOT has_sequence_privilege(:r, c.oid, 'SELECT'))
                """).param("r", runtime).query(String.class).list());
        expect(p, "other grantees in the schema", List.of(), jdbc.sql("""
                SELECT DISTINCT o.name || ': ' || CASE WHEN x.grantee = 0 THEN 'PUBLIC' ELSE pg_get_userbyid(x.grantee) END
                  FROM (SELECT relname::text AS name, relacl AS acl FROM pg_class WHERE relnamespace = 'gas'::regnamespace
                        UNION ALL SELECT c.relname || '.' || a.attname, a.attacl FROM pg_class c JOIN pg_attribute a ON a.attrelid = c.oid
                                   WHERE c.relnamespace = 'gas'::regnamespace
                        -- Anyone may execute a function by default. It gives no right: it runs with its caller's.
                        UNION ALL SELECT f.proname || '()', (SELECT array_agg(i) FROM unnest(f.proacl) i WHERE i::text NOT LIKE '=%')
                                    FROM pg_proc f WHERE f.pronamespace = 'gas'::regnamespace
                        UNION ALL SELECT 'the schema', nspacl FROM pg_namespace WHERE nspname = 'gas') o
                 CROSS JOIN LATERAL aclexplode(o.acl) x
                 WHERE x.grantee NOT IN (CAST(:a AS regrole), CAST(:r AS regrole))
                """).param("a", admin).param("r", runtime).query(String.class).list());
        expect(p, "privileges the runtime role holds beyond the schema", List.of(), jdbc.sql("""
                SELECT 'CREATE in schema ' || nspname FROM pg_namespace WHERE has_schema_privilege(:r, oid, 'CREATE')
                UNION ALL SELECT 'CREATE or TEMPORARY on the database' WHERE has_database_privilege(:r, current_database(), 'CREATE, TEMPORARY')
                UNION ALL SELECT 'granting ' || x.privilege_type || ' on ' || o.name
                            FROM (SELECT oid::regclass::text AS name, relacl AS acl FROM pg_class
                                  UNION ALL SELECT attrelid::regclass || '.' || attname, attacl FROM pg_attribute WHERE attacl IS NOT NULL
                                  UNION ALL SELECT oid::regprocedure::text, proacl FROM pg_proc
                                  UNION ALL SELECT 'schema ' || nspname, nspacl FROM pg_namespace) o
                           CROSS JOIN LATERAL aclexplode(o.acl) x
                           WHERE x.grantee = CAST(:r AS regrole) AND x.is_grantable
                -- Whatever kind of object it is: only the schema and its relations and functions were granted anything.
                UNION ALL SELECT 'a privilege on ' || pg_describe_object(s.classid, s.objid, s.objsubid) FROM pg_shdepend s
                           WHERE s.refclassid = 'pg_authid'::regclass AND s.refobjid = CAST(:r AS regrole) AND s.deptype = 'a'
                             AND s.dbid = (SELECT oid FROM pg_database WHERE datname = current_database())
                             AND NOT (s.classid = 'pg_namespace'::regclass AND s.objid = 'gas'::regnamespace)
                             AND NOT EXISTS (SELECT 1 FROM pg_class c WHERE s.classid = 'pg_class'::regclass AND c.oid = s.objid
                                                AND c.relnamespace = 'gas'::regnamespace)
                             AND NOT EXISTS (SELECT 1 FROM pg_proc f WHERE s.classid = 'pg_proc'::regclass AND f.oid = s.objid
                                                AND f.pronamespace = 'gas'::regnamespace)
                -- Through PUBLIC. A view runs with its owner's rights. OIDs below 16384 are the server's own objects.
                UNION ALL SELECT 'access to ' || c.oid::regclass FROM pg_class c
                           WHERE c.oid >= 16384 AND c.relkind IN ('r', 'v', 'm', 'p', 'f') AND c.relnamespace <> 'gas'::regnamespace
                             AND c.relnamespace <> 'pg_toast'::regnamespace
                             AND (has_table_privilege(:r, c.oid, replace(:privileges, ' ', ', '))
                                  OR has_any_column_privilege(:r, c.oid, 'SELECT, INSERT, UPDATE, REFERENCES'))
                UNION ALL SELECT 'access to sequence ' || c.oid::regclass FROM pg_class c
                           WHERE c.oid >= 16384 AND c.relnamespace <> 'gas'::regnamespace
                             -- In this order; asked about anything but a sequence, the function fails.
                             AND CASE WHEN c.relkind = 'S' THEN has_sequence_privilege(:r, c.oid, 'USAGE, SELECT, UPDATE') ELSE false END
                -- The server's own relations: what everyone may do there beyond what the server set up itself. It keeps no record
                -- of that for the information schema, whose views everyone may read; they show each role only what is its own.
                UNION ALL SELECT x.privilege_type || ' for everyone on ' || o.id::regclass
                            FROM (SELECT oid AS id, 0 AS part, relacl AS acl FROM pg_class
                                  UNION ALL SELECT attrelid, attnum, attacl FROM pg_attribute WHERE attacl IS NOT NULL) o
                           CROSS JOIN LATERAL aclexplode(o.acl) x
                           WHERE o.id < 16384 AND x.grantee = 0 AND NOT (x.privilege_type = 'SELECT' AND o.part = 0
                                 AND EXISTS (SELECT 1 FROM pg_class c WHERE c.oid = o.id AND c.relnamespace = 'information_schema'::regnamespace))
                             AND NOT EXISTS (
                                 SELECT 1 FROM pg_init_privs i CROSS JOIN LATERAL aclexplode(i.initprivs) y
                                  WHERE i.classoid = 'pg_class'::regclass AND i.objoid = o.id AND i.objsubid = o.part
                                    AND y.grantee = 0 AND y.privilege_type = x.privilege_type)
                UNION ALL SELECT 'server parameter ' || parname FROM pg_parameter_acl WHERE has_parameter_privilege(:r, parname, 'SET, ALTER SYSTEM')
                """).param("r", runtime).param("privileges", relationPrivileges).query(String.class).list());
        expect(p, "routines outside the schema that give the runtime role other rights", List.of(), jdbc.sql("""
                SELECT f.oid::regprocedure::text FROM pg_proc f
                 WHERE f.oid >= 16384 AND f.prosecdef AND f.pronamespace <> 'gas'::regnamespace AND has_function_privilege(:r, f.oid, 'EXECUTE')
                UNION ALL
                -- The server's own, which it reserves for administrators or its predefined roles.
                SELECT f.oid::regprocedure::text FROM pg_init_privs i JOIN pg_proc f ON f.oid = i.objoid
                 WHERE i.classoid = 'pg_proc'::regclass AND i.privtype = 'i' AND has_function_privilege(:r, f.oid, 'EXECUTE')
                   AND NOT EXISTS (SELECT 1 FROM aclexplode(i.initprivs) x WHERE x.grantee = 0 AND x.privilege_type = 'EXECUTE')
                """).param("r", runtime).query(String.class).list());
        // These run without anyone's EXECUTE privilege being asked, a rule even with the rights of the table's owner.
        expect(p, "triggers that run a function outside the schema, and rules", List.of(), jdbc.sql("""
                SELECT t.tgname || ' on ' || c.relname || ' runs ' || f.oid::regprocedure
                  FROM pg_trigger t JOIN pg_class c ON c.oid = t.tgrelid JOIN pg_proc f ON f.oid = t.tgfoid
                 WHERE c.relnamespace = 'gas'::regnamespace AND NOT t.tgisinternal
                   AND (f.pronamespace <> 'gas'::regnamespace OR f.proowner <> CAST(:a AS regrole))
                UNION ALL
                SELECT w.rulename || ' on ' || c.relname FROM pg_rewrite w JOIN pg_class c ON c.oid = w.ev_class
                 WHERE c.relnamespace = 'gas'::regnamespace AND w.rulename <> '_RETURN'
                """).param("a", admin).query(String.class).list());
        // A trigger or function runs with its caller's rights unless it is one of these.
        expect(p, "functions running with their owner's rights", List.of(), jdbc.sql(
                "SELECT proname::text FROM pg_proc WHERE pronamespace = 'gas'::regnamespace AND prosecdef").query(String.class).list());
        expect(p, "default privileges", "0", one("SELECT count(*)::text FROM pg_default_acl"));
        return p;
    }

    private String attributes(String role) {
        return jdbc.sql("""
                SELECT concat_ws(' ', CASE WHEN rolsuper THEN 'superuser' END, CASE WHEN rolcanlogin THEN 'login' END,
                                 CASE WHEN rolcreaterole THEN 'createrole' END, CASE WHEN rolcreatedb THEN 'createdb' END,
                                 CASE WHEN rolreplication THEN 'replication' END, CASE WHEN rolbypassrls THEN 'bypassrls' END)
                  FROM pg_roles WHERE rolname = :r
                """).param("r", role).query(String.class).optional().orElse(null);
    }

    private String one(String sql) {
        return jdbc.sql(sql).query(String.class).optional().orElse(null);
    }

    private static void expect(List<String> problems, String what, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            problems.add(what + ": expected " + text(expected) + ", found " + text(actual));
        }
    }

    private static String text(Object o) {
        return o instanceof Iterable<?> i ? java.util.stream.StreamSupport.stream(i.spliterator(), false).map(String::valueOf)
                .collect(Collectors.joining(", ", "[", "]")) : String.valueOf(o);
    }
}
