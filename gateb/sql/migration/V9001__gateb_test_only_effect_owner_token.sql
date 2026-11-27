-- TEST-ONLY (Gate B feasibility prototype, D4-37 AU-3). Never part of a production migration chain.
-- Architecture C contract §5.4: durable effect-owner token on file_operation.
-- The five fields are set together or null together. effect_owner_started_at is stored as timestamptz
-- (microsecond); P1 tests whether the canonicalised OS start instant round-trips exactly.

ALTER TABLE file_operation
    ADD COLUMN effect_owner_instance   uuid,
    ADD COLUMN effect_owner_host       text CHECK (effect_owner_host IS NULL OR length(effect_owner_host) BETWEEN 1 AND 200),
    ADD COLUMN effect_owner_pid        bigint CHECK (effect_owner_pid IS NULL OR effect_owner_pid > 0),
    ADD COLUMN effect_owner_started_at timestamptz,
    ADD COLUMN effect_interval_id      uuid;

ALTER TABLE file_operation
    ADD CONSTRAINT gateb_effect_owner_token_all_or_none CHECK (
        (effect_owner_instance IS NULL AND effect_owner_host IS NULL AND effect_owner_pid IS NULL
             AND effect_owner_started_at IS NULL AND effect_interval_id IS NULL)
     OR (effect_owner_instance IS NOT NULL AND effect_owner_host IS NOT NULL AND effect_owner_pid IS NOT NULL
             AND effect_owner_started_at IS NOT NULL AND effect_interval_id IS NOT NULL));

CREATE UNIQUE INDEX gateb_file_operation_effect_interval_uq
    ON file_operation (effect_interval_id) WHERE effect_interval_id IS NOT NULL;

COMMENT ON COLUMN file_operation.effect_interval_id IS 'TEST-ONLY Gate B prototype (contract §5.4)';
