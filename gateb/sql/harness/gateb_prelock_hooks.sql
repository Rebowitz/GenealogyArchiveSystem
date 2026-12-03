-- TEST-ONLY harness seams (D4-37 AU-3; plan §5.8 evidence rule (a); contract §12.1 A-2, A-7, C-2; Proof 2 (d) T-f,
-- (n)). Installed by the harness superuser into the SCRATCH database of the runs that need them only, after
-- gateb_barrier.sql and gateb_barrier_hooks.sql. Never in a migration chain.
--
-- 1. PRE-ACQUISITION barrier (§12.1 A-2 "barrier 1, placed before the statement acquires any operation row"): a
--    RESTRICTIVE row-level-security policy FOR UPDATE on gas.file_operation whose USING expression calls
--    gateb_harness.prelock(operation_id). A security qual is evaluated while the row is being scanned, i.e. BEFORE the
--    UPDATE (or SELECT ... FOR NO KEY UPDATE) locks it. For an ARMED (application_name, operation) pair it waits at the
--    named barrier; every other row and session passes with one indexed lookup. The table owner (the administrative
--    role) is not subject to the policy (no FORCE), so maintenance and the harness are unaffected; a permissive
--    policy keeps every other access as it was.
-- 2. PER-OPERATION ACQUISITION instrumentation (§12.1 A-7 third source, C-2): a BEFORE ROW UPDATE trigger, which
--    PostgreSQL fires after the row is locked, takes a transaction-scoped SHARED advisory lock on
--    gateb_acq_key(operation_id) for INSTRUMENTED application names. While the transaction is open, pg_locks then
--    lists exactly the operation rows that statement has locked so far (advisory locks are listed, unlike tuple
--    locks). It fires before gateb_barrier_hook (trigger order is by name), so a statement held at the barrier hook
--    for B shows whether it had already locked A.

-- query_like (optional): the arming fires only for a statement whose text matches (e.g. '%FOR NO KEY UPDATE%', the
-- O check of an EDT), so an earlier UPDATE of the same row (a T-1 acquire) passes.
CREATE TABLE gateb_harness.prelock_armed (
    app        text NOT NULL,
    op         uuid NOT NULL,
    barrier    text NOT NULL,
    query_like text,
    PRIMARY KEY (app, op)
);

CREATE TABLE gateb_harness.prelock_fired (
    app           text        NOT NULL,
    op            uuid        NOT NULL,
    barrier       text        NOT NULL,
    pid           integer     NOT NULL,
    backend_start timestamptz,
    query         text,
    fired_at      timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE FUNCTION gateb_harness.prelock(target uuid) RETURNS boolean
    LANGUAGE plpgsql
    VOLATILE
    SECURITY DEFINER
    SET search_path = pg_catalog, gateb_harness
    AS $$
DECLARE
    b text;
BEGIN
    DELETE FROM gateb_harness.prelock_armed a WHERE a.app = current_setting('application_name') AND a.op = target
       AND (a.query_like IS NULL OR current_query() LIKE a.query_like)
    RETURNING a.barrier INTO b;
    IF b IS NOT NULL THEN
        INSERT INTO gateb_harness.prelock_fired (app, op, barrier, pid, backend_start, query)
        VALUES (current_setting('application_name'), target, b, pg_backend_pid(),
                (SELECT backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()), current_query());
        PERFORM gateb_harness.gateb_barrier(b);
    END IF;
    RETURN true;
END $$;

ALTER TABLE gas.file_operation ENABLE ROW LEVEL SECURITY;
CREATE POLICY gateb_open ON gas.file_operation USING (true) WITH CHECK (true);
CREATE POLICY gateb_prelock ON gas.file_operation AS RESTRICTIVE FOR UPDATE USING (gateb_harness.prelock(operation_id));

CREATE TABLE gateb_harness.instrumented (
    app text PRIMARY KEY
);

CREATE FUNCTION gateb_harness.gateb_acq_key(op uuid) RETURNS bigint
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    AS $$ SELECT ('x' || substr(md5('gateb-acq:' || op::text), 1, 16))::bit(64)::bigint $$;

CREATE FUNCTION gateb_harness.acq_hook() RETURNS trigger
    LANGUAGE plpgsql
    SECURITY DEFINER
    SET search_path = pg_catalog, gateb_harness
    AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM gateb_harness.instrumented i WHERE i.app = current_setting('application_name')) THEN
        PERFORM pg_advisory_xact_lock_shared(gateb_harness.gateb_acq_key(NEW.operation_id));
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER gateb_acq_hook BEFORE UPDATE ON gas.file_operation
    FOR EACH ROW EXECUTE FUNCTION gateb_harness.acq_hook();
