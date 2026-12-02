-- TEST-ONLY role grant CANDIDATE for V-R (plan §5.4; contract §10.1; D4-34 OD-6 A). Run by the harness superuser
-- in a SCRATCH cluster with psql variables:
--   psql -v db=<database> -v runtime=<role> -v admin=<role> -v observer=<role> -f gateb_roles_candidate.sql
-- Passwords are set by the harness afterwards from per-run random values and never written to evidence.
-- This is the script under test: V-R records what it can and cannot do. It is not a deployment grant.

\set ON_ERROR_STOP on

CREATE ROLE :"admin"    LOGIN NOSUPERUSER CREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS;
CREATE ROLE :"runtime"  NOLOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS;
CREATE ROLE :"observer" LOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS;

-- Administrative: ADMIN OPTION on the runtime role (LOGIN/NOLOGIN changes, PostgreSQL 16 rules) and the
-- runtime role's privileges for terminating its backends (pg_terminate_backend requires privileges of the role).
-- INHERIT TRUE is part of the candidate; V-R point 5 measures the reach (another installation's backends).
GRANT :"runtime" TO :"admin" WITH ADMIN OPTION, INHERIT TRUE, SET FALSE;

-- V-R point 4: enumerating EVERY backend of the database with backend_start and state, including backends of roles
-- the administrative role is not a member of, needs pg_read_all_stats (D4-38 shakedown sd-20261201-01, cell L18:
-- without it those columns were NULL). It is read-only statistics visibility and confers no signalling authority;
-- V-R point 5 keeps measuring the termination reach.
GRANT pg_read_all_stats TO :"admin";

-- Independent observer (plan §4.4 [GB-N2]): read-only observation only.
GRANT pg_monitor TO :"observer";

-- Database and schema ownership (admin owns the schema and runs Flyway).
ALTER DATABASE :"db" OWNER TO :"admin";
GRANT CONNECT ON DATABASE :"db" TO :"runtime", :"observer";
