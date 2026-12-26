-- DEVELOPMENT ONLY (D4-51, Gate C increment C4). Not a product migration, and never to be copied into
-- src/main/resources/db/migration: the product schema for Architecture C comes later, in the order fixed by the
-- boundary contract s.7.5, after OD-5 is decided. It is applied only by tests, only to throwaway databases, from a
-- location outside db/migration. It contains no receipt, no grant and no seed row.

-- Contract s.5.4: the durable effect-owner token, set together or null together.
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

-- Contract s.6.2: the durable installation state, at most one row.
CREATE TABLE installation_state (
    singleton               boolean     PRIMARY KEY DEFAULT true CHECK (singleton),
    mode                    text        NOT NULL CHECK (mode IN ('READY', 'OFFLINE')),
    installation_id         text        NOT NULL,
    host_id                 text        NOT NULL,
    maintenance_attempt_id  uuid        NOT NULL,
    ready_report_digest     bytea,
    changed_at              timestamptz NOT NULL DEFAULT clock_timestamp()
);
