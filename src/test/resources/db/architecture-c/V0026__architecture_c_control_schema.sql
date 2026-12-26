-- V0026 - CANDIDATE first Architecture C control migration (Gate C increment C5, D4-51, OD-5).
--
-- DEVELOPMENT ONLY. This file is a test resource. It is not in the product migration corpus
-- (src/main/resources/db/migration) and must not be copied there before the maintenance entry safeguards of the
-- boundary contract (s.6.4, s.7.1, s.7.4) exist and the owner has released it. Tests apply it, after V0001 to V0025,
-- to throwaway databases only. It grants nothing: the runtime and administrative grants await OD-6.
--
-- One transaction (contract s.7.5 B-3, s.9.2): the schema, the OFFLINE installation state, the SEED receipt and
-- Flyway's own history row are committed together or not at all. Flyway does that only when it migrates on a single
-- connection (flyway.postgresql.transactional.lock=false). By default it writes its history through a second one, which
-- commits separately; the first block below refuses that.
--
-- Input: every gas_... placeholder is the lowercase hexadecimal form of a UTF-8 text, so no value can end a literal.
-- A missing placeholder stops Flyway before any statement runs. An empty archive ID means "none".

DO $single$
BEGIN
    -- On a single connection, this session is the one holding Flyway's advisory lock.
    IF NOT EXISTS (SELECT 1 FROM pg_locks WHERE locktype = 'advisory' AND granted AND pid = pg_backend_pid()
                      AND database = (SELECT oid FROM pg_database WHERE datname = current_database())) THEN
        RAISE EXCEPTION 'Control migration refused: its history row would be committed in another transaction'
            USING ERRCODE = 'object_not_in_prerequisite_state';
    END IF;
END
$single$;

-- ---- Durable effect-owner token (s.5.4): six fields, set together or null together ---------------------------------

ALTER TABLE file_operation
    ADD COLUMN effect_owner_instance    uuid,
    ADD COLUMN effect_owner_host        text,
    ADD COLUMN effect_owner_pid         bigint,
    ADD COLUMN effect_owner_started_at  timestamptz,
    ADD COLUMN effect_owner_process_id  text,
    ADD COLUMN effect_interval_id       uuid,
    ADD CONSTRAINT file_operation_effect_owner_all_or_none CHECK (
        num_nonnulls(effect_owner_instance, effect_owner_host, effect_owner_pid, effect_owner_started_at,
                     effect_owner_process_id, effect_interval_id) IN (0, 6));

CREATE UNIQUE INDEX file_operation_effect_interval_uq
    ON file_operation (effect_interval_id) WHERE effect_interval_id IS NOT NULL;

COMMENT ON COLUMN file_operation.effect_owner_started_at IS 'Attribution only; never evidence about a process.';

-- ---- Installation state (s.6.2): exactly one row, from this migration on -------------------------------------------

CREATE TABLE installation_state (
    singleton               boolean     PRIMARY KEY DEFAULT true CHECK (singleton),
    mode                    text        NOT NULL CHECK (mode IN ('READY', 'OFFLINE')),
    installation_id         text        NOT NULL CHECK (installation_id ~ '^\S(.*\S)?$' AND length(installation_id) <= 200),
    host_id                 text        NOT NULL CHECK (host_id ~ '^\S(.*\S)?$' AND length(host_id) <= 200),
    maintenance_attempt_id  uuid        NOT NULL,
    ready_report_digest     bytea       CHECK (octet_length(ready_report_digest) = 32),
    changed_at              timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT installation_state_ready_has_report CHECK (mode <> 'READY' OR ready_report_digest IS NOT NULL)
);

CREATE TRIGGER installation_state_no_delete
    BEFORE DELETE ON installation_state
    FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER installation_state_no_truncate
    BEFORE TRUNCATE ON installation_state
    FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- ---- Maintenance receipts (s.9.2, OD-5): append-only evidence of administrative transitions ------------------------

CREATE TABLE maintenance_receipt (
    receipt_id              uuid        PRIMARY KEY,
    -- Deliberately no foreign key to the current attempt: old receipts must never block a later attempt.
    attempt_id              uuid        NOT NULL,
    kind                    text        NOT NULL CHECK (kind IN
                                ('SEED', 'ENTER_OFFLINE', 'MIGRATED', 'ARCHIVE_INITIALIZED', 'REBIND', 'READY')),
    old_mode                text        CHECK (old_mode IN ('READY', 'OFFLINE')),
    new_mode                text        CHECK (new_mode IN ('READY', 'OFFLINE')),
    old_attempt_id          uuid,
    old_installation_id     text        CHECK (old_installation_id ~ '^\S(.*\S)?$' AND length(old_installation_id) <= 200),
    old_host_id             text        CHECK (old_host_id ~ '^\S(.*\S)?$' AND length(old_host_id) <= 200),
    new_installation_id     text        CHECK (new_installation_id ~ '^\S(.*\S)?$' AND length(new_installation_id) <= 200),
    new_host_id             text        CHECK (new_host_id ~ '^\S(.*\S)?$' AND length(new_host_id) <= 200),
    ready_report_digest     bytea       CHECK (octet_length(ready_report_digest) = 32),
    start_version           text        CHECK (start_version ~ '^(none|[0-9]+([._][0-9]+)*)$'),
    final_version           text        CHECK (final_version ~ '^[0-9]+([._][0-9]+)*$'),
    reconciled              boolean,
    archive_state           text        CHECK (archive_state IN ('PRISTINE', 'LEGACY_INITIALIZED')),
    -- Compared values, never changed by a receipt.
    archive_id              uuid,
    database_identity       text        NOT NULL CHECK (database_identity ~ '\S' AND length(database_identity) <= 400),
    -- Who acted and what was verified, as text without secrets. The full validation report stays a file.
    operator_principal      text        NOT NULL CHECK (operator_principal ~ '\S' AND length(operator_principal) <= 200),
    freeze_statement        text        CHECK (freeze_statement ~ '\S' AND length(freeze_statement) <= 20000),
    exclusion_statement     text        CHECK (exclusion_statement ~ '\S' AND length(exclusion_statement) <= 20000),
    former_host_statement   text        CHECK (former_host_statement ~ '\S' AND length(former_host_statement) <= 20000),
    restore_statement       text        CHECK (restore_statement ~ '\S' AND length(restore_statement) <= 20000),
    checkpoint_statement    text        CHECK (checkpoint_statement ~ '\S' AND length(checkpoint_statement) <= 20000),
    at                      timestamptz NOT NULL,

    -- Per kind: what must be recorded, and nothing that belongs to another kind. COALESCE makes an unknown (NULL)
    -- result a violation; a bare CHECK would accept it.
    CONSTRAINT maintenance_receipt_kind_fields CHECK (COALESCE(CASE kind
        WHEN 'SEED' THEN
            new_mode = 'OFFLINE'
            AND num_nonnulls(new_installation_id, new_host_id, start_version, final_version, archive_state,
                             freeze_statement, exclusion_statement, checkpoint_statement) = 8
            AND num_nonnulls(old_mode, old_attempt_id, old_installation_id, old_host_id, ready_report_digest, reconciled) = 0
            AND (archive_state = 'PRISTINE') = (archive_id IS NULL)
        WHEN 'ENTER_OFFLINE' THEN
            old_mode = 'READY' AND new_mode = 'OFFLINE' AND old_attempt_id <> attempt_id
            AND num_nonnulls(archive_id, freeze_statement, exclusion_statement) = 3
            AND num_nonnulls(old_installation_id, old_host_id, new_installation_id, new_host_id, ready_report_digest,
                             start_version, final_version, reconciled, archive_state) = 0
        WHEN 'MIGRATED' THEN
            num_nonnulls(start_version, final_version, reconciled, checkpoint_statement) = 4
            AND num_nonnulls(old_mode, new_mode, old_attempt_id, old_installation_id, old_host_id, new_installation_id,
                             new_host_id, ready_report_digest, archive_state) = 0
        WHEN 'ARCHIVE_INITIALIZED' THEN
            num_nonnulls(archive_id, new_installation_id, new_host_id) = 3
            AND num_nonnulls(old_mode, new_mode, old_attempt_id, old_installation_id, old_host_id, ready_report_digest,
                             start_version, final_version, reconciled, archive_state) = 0
        WHEN 'REBIND' THEN
            num_nonnulls(old_installation_id, old_host_id, new_installation_id, new_host_id, archive_id,
                         freeze_statement, former_host_statement, restore_statement) = 8
            AND (old_installation_id, old_host_id) <> (new_installation_id, new_host_id)
            AND num_nonnulls(old_mode, new_mode, old_attempt_id, ready_report_digest, start_version, final_version,
                             reconciled, archive_state) = 0
        WHEN 'READY' THEN
            old_mode = 'OFFLINE' AND new_mode = 'READY' AND old_attempt_id = attempt_id
            AND num_nonnulls(ready_report_digest, archive_id) = 2
            AND num_nonnulls(old_installation_id, old_host_id, new_installation_id, new_host_id, start_version,
                             final_version, reconciled, archive_state) = 0
    END, false))
);

CREATE UNIQUE INDEX maintenance_receipt_once_per_attempt_uq
    ON maintenance_receipt (attempt_id, kind) WHERE kind IN ('SEED', 'ENTER_OFFLINE', 'ARCHIVE_INITIALIZED', 'READY');
CREATE UNIQUE INDEX maintenance_receipt_migrated_uq
    ON maintenance_receipt (attempt_id, final_version) WHERE kind = 'MIGRATED';
CREATE UNIQUE INDEX maintenance_receipt_rebind_uq
    ON maintenance_receipt (attempt_id, old_installation_id, old_host_id, new_installation_id, new_host_id)
    WHERE kind = 'REBIND';

-- The time is the database's, whatever the writer supplies.
CREATE FUNCTION maintenance_receipt_database_time() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.at := clock_timestamp();
    RETURN NEW;
END;
$$;

CREATE TRIGGER maintenance_receipt_at
    BEFORE INSERT ON maintenance_receipt
    FOR EACH ROW EXECUTE FUNCTION maintenance_receipt_database_time();
CREATE TRIGGER maintenance_receipt_append_only
    BEFORE UPDATE OR DELETE ON maintenance_receipt
    FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER maintenance_receipt_no_truncate
    BEFORE TRUNCATE ON maintenance_receipt
    FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- ---- OFFLINE and SEED ----------------------------------------------------------------------------------------------
-- What the caller established beforehand (M-1) is compared with the database. Any contradiction raises, and the whole
-- migration rolls back. Nothing here creates or changes an Archive ID.

DO $seed$
DECLARE
    attempt        constant uuid := convert_from(decode('${gas_attempt_id}', 'hex'), 'UTF8')::uuid;
    receipt        constant uuid := convert_from(decode('${gas_receipt_id}', 'hex'), 'UTF8')::uuid;
    installation   constant text := convert_from(decode('${gas_installation_id}', 'hex'), 'UTF8');
    host           constant text := convert_from(decode('${gas_host_id}', 'hex'), 'UTF8');
    archive_class  constant text := convert_from(decode('${gas_archive_state}', 'hex'), 'UTF8');
    expected       constant uuid := NULLIF(convert_from(decode('${gas_archive_id}', 'hex'), 'UTF8'), '')::uuid;
    db_identity    constant text := convert_from(decode('${gas_database_identity}', 'hex'), 'UTF8');
    start_from     constant text := convert_from(decode('${gas_start_version}', 'hex'), 'UTF8');
    principal      constant text := convert_from(decode('${gas_operator}', 'hex'), 'UTF8');
    freeze_text    constant text := convert_from(decode('${gas_freeze_statement}', 'hex'), 'UTF8');
    exclusion_text constant text := convert_from(decode('${gas_exclusion_statement}', 'hex'), 'UTF8');
    check_text     constant text := convert_from(decode('${gas_checkpoint_statement}', 'hex'), 'UTF8');
    actual_identity text;
    actual_archive  uuid;
BEGIN
    SELECT current_database() || '@' || system_identifier INTO STRICT actual_identity FROM pg_control_system();
    IF db_identity IS DISTINCT FROM actual_identity THEN
        RAISE EXCEPTION 'Control migration refused: this database is %, not the expected %', actual_identity, db_identity
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;

    -- The lock ArchiveService.initialize takes: the classification cannot change before this commits.
    LOCK TABLE archive_instance IN SHARE ROW EXCLUSIVE MODE;
    SELECT archive_id INTO actual_archive FROM archive_instance;
    IF archive_class IS DISTINCT FROM (CASE WHEN actual_archive IS NULL THEN 'PRISTINE' ELSE 'LEGACY_INITIALIZED' END)
            OR expected IS DISTINCT FROM actual_archive THEN
        RAISE EXCEPTION 'Control migration refused: expected archive state % with Archive ID %, found Archive ID %',
            archive_class, expected, actual_archive USING ERRCODE = 'integrity_constraint_violation';
    END IF;

    IF start_from = 'none' THEN
        IF actual_archive IS NOT NULL THEN
            RAISE EXCEPTION 'Control migration refused: an initialized archive has a starting version'
                USING ERRCODE = 'integrity_constraint_violation';
        END IF;
    ELSIF NOT EXISTS (SELECT 1 FROM flyway_schema_history WHERE version = start_from AND success) THEN
        RAISE EXCEPTION 'Control migration refused: starting version % is not in the history', start_from
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;

    INSERT INTO installation_state (mode, installation_id, host_id, maintenance_attempt_id)
    VALUES ('OFFLINE', installation, host, attempt);

    INSERT INTO maintenance_receipt (receipt_id, attempt_id, kind, new_mode, new_installation_id, new_host_id,
                                     start_version, final_version, archive_state, archive_id, database_identity,
                                     operator_principal, freeze_statement, exclusion_statement, checkpoint_statement)
    VALUES (receipt, attempt, 'SEED', 'OFFLINE', installation, host, start_from, '0026', archive_class, actual_archive,
            actual_identity, principal, freeze_text, exclusion_text, check_text);
END
$seed$;
