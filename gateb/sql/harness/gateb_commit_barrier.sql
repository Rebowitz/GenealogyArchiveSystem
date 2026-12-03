-- TEST-ONLY harness seam (D4-37 AU-3; plan §4.2 "Seams", §5.6 cases (e), (f), (h), (j), (o)). Installed by the harness
-- superuser into SCRATCH databases only, after gateb_barrier.sql. Never in a migration chain.
--
-- A COMMIT-TIME barrier: a DEFERRABLE INITIALLY DEFERRED constraint trigger runs at COMMIT, after every statement of
-- the transaction and before the commit becomes visible. For an ARMED (table, match) pair it calls
-- gateb_harness.gateb_barrier(<name>), so the committing backend waits INSIDE the server with its transaction still
-- in progress: a fresh snapshot sees the old state, and the client can be lost while the original backend stays alive
-- (contract §12 Proof 1 (e), (f), (j): "unknown COMMIT with the original backend held alive"). The harness then either
-- releases the barrier (the commit completes without a client: COMMITTED) or the classification terminates the
-- backend (the transaction aborts: NOT COMMITTED). No timed sleep is involved.
--
-- match: the value of the column named by the trigger argument (flyway_schema_history.version,
-- gateb_maintenance_receipt.kind), or '*'. Each arming fires once (consumed by the transaction that meets it; if that
-- transaction aborts, the arming is restored with it and the harness disarms it explicitly).

CREATE TABLE gateb_harness.commit_armed (
    tbl     text NOT NULL,
    match   text NOT NULL,
    barrier text NOT NULL,
    PRIMARY KEY (tbl, match)
);

-- After-the-fact record of each firing, written by the waiting transaction (visible only if it commits). The live
-- placement is established by the harness from the backend's not-granted advisory lock on exactly the barrier key.
CREATE TABLE gateb_harness.commit_fired (
    tbl           text        NOT NULL,
    match         text        NOT NULL,
    barrier       text        NOT NULL,
    pid           integer     NOT NULL,
    backend_start timestamptz,
    fired_at      timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE FUNCTION gateb_harness.commit_hook() RETURNS trigger
    LANGUAGE plpgsql
    SECURITY DEFINER
    SET search_path = pg_catalog, gateb_harness
    AS $$
DECLARE
    m text;
    b text;
BEGIN
    m := CASE WHEN TG_NARGS > 0 THEN coalesce(to_jsonb(NEW) ->> TG_ARGV[0], '*') ELSE '*' END;
    DELETE FROM gateb_harness.commit_armed a WHERE a.tbl = TG_TABLE_NAME AND a.match IN (m, '*')
    RETURNING a.barrier INTO b;
    IF b IS NOT NULL THEN
        INSERT INTO gateb_harness.commit_fired (tbl, match, barrier, pid, backend_start)
        VALUES (TG_TABLE_NAME, m, b, pg_backend_pid(), (SELECT backend_start FROM pg_stat_activity WHERE pid = pg_backend_pid()));
        PERFORM gateb_harness.gateb_barrier(b);
    END IF;
    RETURN NULL;
END $$;
