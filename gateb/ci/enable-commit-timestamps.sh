#!/usr/bin/env bash
# TEST-ONLY (plan §4.4: track_commit_timestamp = on in every cluster that runs F-R; recorded by the runner). Runs only
# inside the AU-9-gated proofs job, against the scratch cluster created by scripts/ci/setup-postgres-*.
set -euo pipefail
: "${GAS_TEST_DB_USER:?}" "${GAS_TEST_DB_PASSWORD:?}" "${GAS_PG_PORT:?}"
PSQL="psql"; PGCTL="pg_ctl"
if [ -n "${GAS_PG_BIN:-}" ]; then PSQL="$GAS_PG_BIN/psql"; PGCTL="$GAS_PG_BIN/pg_ctl"; fi
export PGPASSWORD="$GAS_TEST_DB_PASSWORD"
q() { "$PSQL" -h localhost -p "$GAS_PG_PORT" -U "$GAS_TEST_DB_USER" -d postgres -v ON_ERROR_STOP=1 -tAc "$1"; }
q "ALTER SYSTEM SET track_commit_timestamp = on"
# Plan §4.4: max_prepared_transactions non-zero for Proof 1 (d) (a prepared transaction must be creatable).
q "ALTER SYSTEM SET max_prepared_transactions = 8"
DATA="$(q 'SHOW data_directory')"
VERSION="$(q 'SHOW server_version_num' | cut -c1-2)"
if [ "${RUNNER_OS:-Linux}" = "Windows" ]; then
  powershell -NoProfile -Command "Restart-Service -Name postgresql-x64-${VERSION} -Force"
else
  "$PGCTL" -D "$DATA" -w restart -m fast >/dev/null
fi
for i in $(seq 1 30); do q 'SELECT 1' >/dev/null 2>&1 && break; sleep 1; done
echo "track_commit_timestamp=$(q 'SHOW track_commit_timestamp') max_prepared_transactions=$(q 'SHOW max_prepared_transactions')"
[ "$(q 'SHOW track_commit_timestamp')" = "on" ]
