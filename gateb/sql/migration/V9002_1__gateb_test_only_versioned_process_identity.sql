-- TEST-ONLY (Gate B feasibility prototype; D4-40 FP-02, owner approval D-1). Never part of a production migration chain.
-- The versioned OS-native process identity of an effect-owner token (gateb.identity.ProcessIdentityToken):
--   gas-pid/1;linux;boot=<boot uuid>;pid=<pid>;ticks=<kernel starttime>
--   gas-pid/1;windows;pid=<pid>;created=<FILETIME>
-- effect_owner_started_at keeps the canonical Java start instant for attribution only; it is never used for the E-1
-- decision by the adopted mechanism and never reinterpreted as a native identity.
-- A token written before this migration has effect_interval_id set and this column NULL: a LEGACY token, refused by
-- the adopted classifier (never reclaimed from); controlled offline maintenance clears such tokens (contract section 7).
-- The whole migration is one transaction (Flyway managed; V9007 is transactional).

ALTER TABLE file_operation
    ADD COLUMN effect_owner_process_identity text
        CONSTRAINT gateb_effect_owner_process_identity_form CHECK (
            effect_owner_process_identity IS NULL
         OR effect_owner_process_identity ~ '^gas-pid/1;linux;boot=[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12};pid=[1-9][0-9]{0,18};ticks=(0|[1-9][0-9]{0,18})$'
         OR effect_owner_process_identity ~ '^gas-pid/1;windows;pid=[1-9][0-9]{0,18};created=[1-9][0-9]{0,18}$');

-- An identity belongs to a held interval and names the token's own PID.
ALTER TABLE file_operation
    ADD CONSTRAINT gateb_effect_owner_process_identity_bound CHECK (
        effect_owner_process_identity IS NULL
     OR (effect_interval_id IS NOT NULL
         AND effect_owner_process_identity LIKE '%;pid=' || effect_owner_pid::text || ';%'));

COMMENT ON COLUMN file_operation.effect_owner_process_identity IS 'TEST-ONLY Gate B prototype (D4-40 FP-02): versioned OS-native process identity';
