-- CANDIDATE transfer of an existing single-role installation to the two adopted roles (Gate C increment C13, OD-6).
--
-- DEVELOPMENT ONLY. A test resource; see provision-new.sql. Tests run it against throwaway databases.
--
-- For the DBA, as a superuser, connected to the installation's database, with its services stopped and a verified backup, in
-- one transaction (psql -1):
--   SET gas_provision.admin = '<admin role>'; SET gas_provision.runtime = '<runtime role>';
--   SET gas_provision.former = '<the installation''s present single role>';
--
-- It changes ownership and roles only, no row and no migration history. Everything is checked first; any refusal leaves
-- the cluster as it was. The former role is refused if it is used for anything else, because retiring it would affect that.
-- A session of the former role that begins while this runs is not excluded here: maintenance refuses such a session.

DO $transfer$
DECLARE
    admin   constant text := current_setting('gas_provision.admin');
    runtime constant text := current_setting('gas_provision.runtime');
    former  constant text := current_setting('gas_provision.former');
    db      constant text := current_database();
    this_db constant oid  := (SELECT oid FROM pg_database WHERE datname = current_database());
    old     oid;
    found   text;
BEGIN
    IF NOT (SELECT rolsuper FROM pg_roles WHERE rolname = current_user) THEN
        RAISE EXCEPTION 'Transfer refused: only the DBA (a superuser) transfers an installation';
    END IF;
    IF admin !~ '^[a-z][a-z0-9_]{0,62}$' OR runtime !~ '^[a-z][a-z0-9_]{0,62}$' OR admin = runtime
            OR admin ~ '^pg_' OR runtime ~ '^pg_' THEN
        RAISE EXCEPTION 'Transfer refused: two different plain lower-case role names are needed';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname IN (admin, runtime)) THEN
        RAISE EXCEPTION 'Transfer refused: role % or % already exists in this cluster', admin, runtime;
    END IF;
    SELECT oid INTO old FROM pg_roles WHERE rolname = former;
    IF old IS NULL THEN
        RAISE EXCEPTION 'Transfer refused: there is no role %', former;
    END IF;
    IF (SELECT rolsuper FROM pg_roles WHERE oid = old) THEN
        RAISE EXCEPTION 'Transfer refused: % is a superuser and cannot be retired', former;
    END IF;
    IF to_regclass('gas.flyway_schema_history') IS NULL OR to_regclass('gas.archive_instance') IS NULL
            OR (SELECT nspowner FROM pg_namespace WHERE nspname = 'gas') <> old THEN
        RAISE EXCEPTION 'Transfer refused: % does not own an installed schema gas in this database', former;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_stat_activity WHERE usesysid = old) THEN
        RAISE EXCEPTION 'Transfer refused: % still has a session', former;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_prepared_xacts WHERE database = db OR owner = former) THEN
        RAISE EXCEPTION 'Transfer refused: there is a prepared transaction; it is never resolved automatically';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_auth_members WHERE member = old OR roleid = old OR grantor = old) THEN
        RAISE EXCEPTION 'Transfer refused: % is a member of another role, has members or granted a membership', former;
    END IF;
    -- Owned or granted anywhere else in the cluster, except this database itself.
    SELECT string_agg(DISTINCT coalesce(d.datname, 'a shared object'), ', ') INTO found
      FROM pg_shdepend s LEFT JOIN pg_database d ON d.oid = s.dbid
     WHERE s.refclassid = 'pg_authid'::regclass AND s.refobjid = old AND s.dbid <> this_db
       AND NOT (s.dbid = 0 AND s.classid = 'pg_database'::regclass AND s.objid = this_db);
    IF found IS NOT NULL THEN
        RAISE EXCEPTION 'Transfer refused: % also owns objects or holds privileges elsewhere (%)', former, found;
    END IF;
    SELECT string_agg(pg_describe_object(s.classid, s.objid, s.objsubid), ', ') INTO found
      FROM pg_shdepend s CROSS JOIN LATERAL pg_identify_object(s.classid, s.objid, s.objsubid) i
     WHERE s.refclassid = 'pg_authid'::regclass AND s.refobjid = old AND s.dbid = this_db AND s.deptype = 'o'
       AND i.schema IS DISTINCT FROM 'gas' AND NOT (i.type = 'schema' AND i.name = 'gas');
    IF found IS NOT NULL THEN
        RAISE EXCEPTION 'Transfer refused: % owns objects outside schema gas: %', former, found;
    END IF;
    SELECT string_agg(c.relname, ', ') INTO found FROM pg_class c
     WHERE c.relnamespace = 'gas'::regnamespace AND c.relowner <> old;
    IF found IS NOT NULL THEN
        RAISE EXCEPTION 'Transfer refused: % does not own all of schema gas: %', former, found;
    END IF;

    EXECUTE format('CREATE ROLE %I LOGIN NOSUPERUSER CREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS', admin);
    EXECUTE format('CREATE ROLE %I NOLOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS', runtime);
    EXECUTE format('GRANT %I TO %I WITH ADMIN OPTION, INHERIT TRUE, SET FALSE', runtime, admin);

    -- The database first: REASSIGN OWNED would hand it to the administrative role as well.
    EXECUTE format('ALTER DATABASE %I OWNER TO %I', db, current_user);
    EXECUTE format('REASSIGN OWNED BY %I TO %I', former, admin);
    -- Nothing is owned any more, so this only takes away what was granted to it, here and on the database.
    IF EXISTS (SELECT 1 FROM pg_shdepend WHERE refclassid = 'pg_authid'::regclass AND refobjid = old AND deptype = 'o') THEN
        RAISE EXCEPTION 'Transfer refused: % still owns something after the transfer', former;
    END IF;
    EXECUTE format('DROP OWNED BY %I', former);
    EXECUTE format('REVOKE ALL ON DATABASE %I FROM PUBLIC', db);
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO %I, %I', db, admin, runtime);
    EXECUTE format('ALTER ROLE %I NOLOGIN NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS PASSWORD NULL', former);
END
$transfer$;
