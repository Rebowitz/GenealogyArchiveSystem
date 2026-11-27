-- TEST-ONLY (Gate B feasibility prototype, D4-37 AU-3 and AU-5). Never part of a production migration chain.
--
-- Contract §6.2: installation_state singleton. Contract §9.2: maintenance receipt data contract.
-- *** OD-5 DEDICATED-TABLE STAND-IN *** (D4-37 AU-5). The receipt representation (dedicated table versus
-- admin-only typed history entries) is OPEN (OD-5). This table is a labelled stand-in that does not select OD-5.
-- Every result that depends on the representation must be reported as representation-dependent.
--
-- Contract §9.2 "SEED: atomic with the first Architecture C control migration: schema, history row,
-- installation_state insert and SEED receipt, in one transaction". Flyway runs this file in one transaction;
-- the seed values come from placeholders supplied by the maintenance-tool prototype.

CREATE TABLE installation_state (
    singleton              boolean     PRIMARY KEY DEFAULT true CHECK (singleton),
    mode                   text        NOT NULL CHECK (mode IN ('READY', 'OFFLINE')),
    installation_id        uuid        NOT NULL,
    host_id                text        NOT NULL CHECK (length(host_id) BETWEEN 1 AND 200),
    maintenance_attempt_id uuid        NOT NULL,
    ready_report_digest    bytea       CHECK (ready_report_digest IS NULL OR octet_length(ready_report_digest) = 32),
    changed_at             timestamptz NOT NULL DEFAULT clock_timestamp()
);
COMMENT ON TABLE installation_state IS 'TEST-ONLY Gate B prototype (contract §6.2)';

CREATE TABLE gateb_maintenance_receipt (
    receipt_id              uuid        PRIMARY KEY,
    attempt_id              uuid        NOT NULL,            -- no foreign key (contract §9.2)
    kind                    text        NOT NULL CHECK (kind IN
                                ('SEED', 'ENTER_OFFLINE', 'MIGRATED', 'ARCHIVE_INITIALIZED', 'REBIND', 'READY')),
    reconciled              boolean,
    old_mode                text        CHECK (old_mode IS NULL OR old_mode IN ('READY', 'OFFLINE')),
    new_mode                text        CHECK (new_mode IS NULL OR new_mode IN ('READY', 'OFFLINE')),
    old_attempt_id          uuid,
    old_installation_id     uuid,
    new_installation_id     uuid,
    old_host_id             text,
    new_host_id             text,
    ready_report_digest     bytea       CHECK (ready_report_digest IS NULL OR octet_length(ready_report_digest) = 32),
    start_version           text,
    final_version           text,
    archive_state           text        CHECK (archive_state IS NULL OR archive_state IN ('PRISTINE', 'LEGACY_INITIALIZED')),
    archive_id              uuid,
    database_identity       text        NOT NULL CHECK (length(database_identity) BETWEEN 1 AND 400),
    operator_principal      text        NOT NULL CHECK (length(operator_principal) BETWEEN 1 AND 200),
    recorded_statements     text        NOT NULL CHECK (length(recorded_statements) <= 20000),
    validation_report_digest bytea      CHECK (validation_report_digest IS NULL OR octet_length(validation_report_digest) = 32),
    at                      timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT gateb_receipt_reconciled_only_migrated CHECK ((kind = 'MIGRATED') = (reconciled IS NOT NULL)),
    CONSTRAINT gateb_receipt_kind_fields CHECK (CASE kind
        WHEN 'ENTER_OFFLINE' THEN old_mode = 'READY' AND new_mode = 'OFFLINE' AND old_attempt_id IS NOT NULL
        WHEN 'READY'         THEN old_mode = 'OFFLINE' AND new_mode = 'READY' AND ready_report_digest IS NOT NULL
        WHEN 'REBIND'        THEN old_installation_id IS NOT NULL AND new_installation_id IS NOT NULL
                                  AND old_host_id IS NOT NULL AND new_host_id IS NOT NULL
        WHEN 'MIGRATED'      THEN start_version IS NOT NULL AND final_version IS NOT NULL
        WHEN 'SEED'          THEN archive_state IS NOT NULL
                                  AND ((archive_state = 'LEGACY_INITIALIZED') = (archive_id IS NOT NULL))
        WHEN 'ARCHIVE_INITIALIZED' THEN archive_id IS NOT NULL
    END)
);
COMMENT ON TABLE gateb_maintenance_receipt IS
    'TEST-ONLY Gate B prototype. OD-5 DEDICATED-TABLE STAND-IN (D4-37 AU-5); does not select OD-5 (contract §9.2)';

CREATE UNIQUE INDEX gateb_receipt_once_per_attempt_uq ON gateb_maintenance_receipt (attempt_id, kind)
    WHERE kind IN ('SEED', 'ENTER_OFFLINE', 'ARCHIVE_INITIALIZED', 'READY');
CREATE UNIQUE INDEX gateb_receipt_migrated_uq ON gateb_maintenance_receipt (attempt_id, kind, final_version)
    WHERE kind = 'MIGRATED';
CREATE UNIQUE INDEX gateb_receipt_rebind_uq ON gateb_maintenance_receipt
    (attempt_id, old_installation_id, old_host_id, new_installation_id, new_host_id) WHERE kind = 'REBIND';

CREATE TRIGGER gateb_receipt_append_only
    BEFORE UPDATE OR DELETE ON gateb_maintenance_receipt FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER gateb_receipt_no_truncate
    BEFORE TRUNCATE ON gateb_maintenance_receipt FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- Seed (contract §9.2 SEED atomic target). Placeholders are supplied by the maintenance-tool prototype.
INSERT INTO installation_state (mode, installation_id, host_id, maintenance_attempt_id)
VALUES ('OFFLINE', '${gateb_installation_id}'::uuid, '${gateb_host_id}', '${gateb_attempt_id}'::uuid);

INSERT INTO gateb_maintenance_receipt (receipt_id, attempt_id, kind, new_mode, new_installation_id, new_host_id,
                                       archive_state, archive_id, database_identity, operator_principal,
                                       recorded_statements)
SELECT '${gateb_seed_receipt_id}'::uuid, '${gateb_attempt_id}'::uuid, 'SEED', 'OFFLINE',
       '${gateb_installation_id}'::uuid, '${gateb_host_id}',
       CASE WHEN EXISTS (SELECT 1 FROM archive_instance) THEN 'LEGACY_INITIALIZED' ELSE 'PRISTINE' END,
       (SELECT archive_id FROM archive_instance),
       current_database() || '@' || (SELECT system_identifier::text FROM pg_control_system()),
       session_user, '${gateb_recorded_statements}';
