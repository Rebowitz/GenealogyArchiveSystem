-- TEST-ONLY harness objects (D4-37 AU-3; plan §4.2 "Seams"). Installed by the harness superuser into SCRATCH
-- databases only, after the migration chain. Never in a migration chain, never in a production database.
--
-- Server-side barrier (plan §5.8, contract §12.1 common rules): a statement calling gateb_barrier(name) blocks
-- inside the server until the harness releases the named advisory lock. The statement therefore survives the
-- death of its client while the harness holds the barrier. The harness holds the lock on its own connection:
--   SELECT pg_advisory_lock(gateb_harness.gateb_barrier_key('<name>'));   -- arm
--   SELECT pg_advisory_unlock(gateb_harness.gateb_barrier_key('<name>')); -- release
-- Arrival at the barrier is observed by the independent observer through pg_stat_activity
-- (wait_event_type = 'Lock', wait_event = 'advisory') and pg_locks (locktype = 'advisory') for the barrier key,
-- together with the hook placement recorded by the harness (plan §5.8 evidence rule).

CREATE SCHEMA IF NOT EXISTS gateb_harness;

CREATE FUNCTION gateb_harness.gateb_barrier_key(name text) RETURNS bigint
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    AS $$ SELECT ('x' || substr(md5('gateb-barrier:' || name), 1, 16))::bit(64)::bigint $$;

CREATE FUNCTION gateb_harness.gateb_barrier(name text) RETURNS boolean
    LANGUAGE plpgsql VOLATILE
    AS $$
BEGIN
    -- Shared lock: blocks while the harness holds the exclusive lock; several subjects may pass together.
    PERFORM pg_advisory_lock_shared(gateb_harness.gateb_barrier_key(name));
    PERFORM pg_advisory_unlock_shared(gateb_harness.gateb_barrier_key(name));
    RETURN true;
END $$;

COMMENT ON SCHEMA gateb_harness IS 'TEST-ONLY Gate B harness seams (scratch databases only)';

-- Subjects (runtime and administrative roles) call the barrier from hooks.
GRANT USAGE ON SCHEMA gateb_harness TO PUBLIC;
