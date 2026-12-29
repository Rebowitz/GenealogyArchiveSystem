-- CANDIDATE provisioning of the two database roles of a new installation (Gate C increment C13, adopted OD-6 grants).
--
-- DEVELOPMENT ONLY. A test resource: not installed, not packaged, not referred to by the installers. Tests run it against
-- throwaway databases. Using it for an installation is an activation step and needs the owner's decision.
--
-- For the DBA, as a superuser, connected to the installation's new, empty database, in one transaction (psql -1):
--   SET gas_provision.admin = '<admin role>'; SET gas_provision.runtime = '<runtime role>';
-- It sets no password: use \password afterwards, so that none appears in a statement or a server log.
--
-- Roles belong to the whole cluster. An existing role is therefore never reused or changed; it may be another installation's.

DO $provision$
DECLARE
    admin   constant text := current_setting('gas_provision.admin');
    runtime constant text := current_setting('gas_provision.runtime');
    db      constant text := current_database();
    owner   text;
BEGIN
    IF NOT (SELECT rolsuper FROM pg_roles WHERE rolname = current_user) THEN
        RAISE EXCEPTION 'Provisioning refused: only the DBA (a superuser) provisions an installation';
    END IF;
    IF admin !~ '^[a-z][a-z0-9_]{0,62}$' OR runtime !~ '^[a-z][a-z0-9_]{0,62}$' OR admin = runtime
            OR admin ~ '^pg_' OR runtime ~ '^pg_' THEN
        RAISE EXCEPTION 'Provisioning refused: two different plain lower-case role names are needed';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname IN (admin, runtime)) THEN
        RAISE EXCEPTION 'Provisioning refused: role % or % already exists in this cluster', admin, runtime;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'gas') THEN
        RAISE EXCEPTION 'Provisioning refused: this database already holds a schema gas';
    END IF;
    SELECT pg_get_userbyid(datdba) INTO STRICT owner FROM pg_database WHERE datname = db;
    IF NOT (SELECT rolsuper FROM pg_roles WHERE rolname = owner) THEN
        RAISE EXCEPTION 'Provisioning refused: database % belongs to %, not to the DBA', db, owner;
    END IF;

    EXECUTE format('CREATE ROLE %I LOGIN NOSUPERUSER CREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS', admin);
    EXECUTE format('CREATE ROLE %I NOLOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS', runtime);
    EXECUTE format('GRANT %I TO %I WITH ADMIN OPTION, INHERIT TRUE, SET FALSE', runtime, admin);
    EXECUTE format('REVOKE ALL ON DATABASE %I FROM PUBLIC', db);
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO %I, %I', db, admin, runtime);
    EXECUTE format('CREATE SCHEMA gas AUTHORIZATION %I', admin);
END
$provision$;
