-- TEST-ONLY harness seam (D4-37 AU-3; plan §4.2 "Seams", §4.5 "Client death with live backend", §5.8). Installed by
-- the harness superuser into SCRATCH databases only, after gateb_barrier.sql. Never in a migration chain.
--
-- A row-level BEFORE UPDATE trigger on gas.file_operation that, for an ARMED (application_name, operation) pair, calls
-- gateb_harness.gateb_barrier(<name>) and so holds the updating statement INSIDE the server, with the row's lock and
-- every earlier lock of its transaction held, until the harness releases the barrier. Because the wait is server-side,
-- the statement survives the death of its client: the hook placement is exact (this statement, this row, this
-- backend), which is the plan §5.8 evidence rule. Unarmed sessions pay one indexed lookup and are not delayed.
--
--   kind 'token'  fires when effect_interval_id changes (T-1, T-4, T-6 CAS);
--   kind 'state'  fires when state changes (an EDT's transition);
--   kind 'renew'  fires when only receiver_alive_at changes (receiver renewal).
-- Each arming fires once: the row is consumed (DELETE ... RETURNING) by the statement that meets it.

CREATE TABLE gateb_harness.armed (
    app      text NOT NULL,
    op       uuid NOT NULL,
    kind     text NOT NULL CHECK (kind IN ('token', 'state', 'renew')),
    barrier  text NOT NULL,
    PRIMARY KEY (app, op, kind)
);
COMMENT ON TABLE gateb_harness.armed IS 'TEST-ONLY Gate B barrier arming (scratch databases only)';

-- Plan §5.8 evidence rule (a). While a statement waits, its hook placement is established LIVE by the harness from:
-- the arming being unique per (application_name, operation, kind) and consumed by the statement that meets it; and
-- that backend's not-granted advisory lock on exactly gateb_barrier_key(<barrier>) in pg_locks, with its pid and
-- backend_start from pg_stat_activity. This table is the AFTER-THE-FACT record of each firing (exact backend and
-- operation): its row is written by the waiting transaction, so it becomes visible only if that transaction commits.
CREATE TABLE gateb_harness.fired (
    app           text        NOT NULL,
    op            uuid        NOT NULL,
    kind          text        NOT NULL,
    barrier       text        NOT NULL,
    pid           integer     NOT NULL,
    backend_start timestamptz,
    fired_at      timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE FUNCTION gateb_harness.barrier_hook() RETURNS trigger
    LANGUAGE plpgsql
    SECURITY DEFINER
    SET search_path = pg_catalog, gateb_harness
    AS $$
DECLARE
    b text;
    k text;
BEGIN
    k := CASE
        WHEN NEW.effect_interval_id IS DISTINCT FROM OLD.effect_interval_id THEN 'token'
        WHEN NEW.state IS DISTINCT FROM OLD.state THEN 'state'
        WHEN NEW.receiver_alive_at IS DISTINCT FROM OLD.receiver_alive_at THEN 'renew'
        ELSE NULL END;
    IF k IS NULL THEN
        RETURN NEW;
    END IF;
    DELETE FROM gateb_harness.armed a
     WHERE a.app = current_setting('application_name') AND a.op = NEW.operation_id AND a.kind = k
    RETURNING a.barrier INTO b;
    IF b IS NOT NULL THEN
        INSERT INTO gateb_harness.fired (app, op, kind, barrier, pid, backend_start)
        VALUES (current_setting('application_name'), NEW.operation_id, k, b, pg_backend_pid(),
                (SELECT backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()));
        PERFORM gateb_harness.gateb_barrier(b);
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER gateb_barrier_hook BEFORE UPDATE ON gas.file_operation
    FOR EACH ROW EXECUTE FUNCTION gateb_harness.barrier_hook();
