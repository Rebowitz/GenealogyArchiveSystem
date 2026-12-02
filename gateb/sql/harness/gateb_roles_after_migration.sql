-- TEST-ONLY. Run as the ADMINISTRATIVE role after the migration chain, with
--   -v schema=gas -v runtime=<role> -v observer=<role>
-- (the application schema is DataSources.APPLICATION_SCHEMA = gas; Flyway's history table lives there too).
-- Grants the runtime role what contract §10.1 allows. The exact DML list is part of the V-R evidence.
\set ON_ERROR_STOP on
GRANT USAGE ON SCHEMA :"schema" TO :"runtime", :"observer";
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA :"schema" TO :"runtime";
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA :"schema" TO :"runtime";
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON :"schema".installation_state, :"schema".gateb_maintenance_receipt, :"schema".flyway_schema_history
    FROM :"runtime";
GRANT SELECT ON :"schema".installation_state TO :"runtime";
-- The observer reads only the named test tables it needs (plan §4.4).
GRANT SELECT ON :"schema".file_operation, :"schema".file_operation_event, :"schema".installation_state,
    :"schema".gateb_maintenance_receipt TO :"observer";
