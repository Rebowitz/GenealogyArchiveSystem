#!/usr/bin/env bash
# CI only (run as root with the CI environment preserved: sudo -E): installs the real systemd units
# with deploy/linux/install.sh, runs the web application and worker under systemd as the dedicated
# service account, checks readiness, stops them and verifies a clean (graceful) stop. Phase 2: registers
# and initializes a Storage Volume, then with both services running proves from inside the sandboxed
# web service that it cannot write archival originals, uploads a file through the browser API, waits
# for the worker to archive it and downloads it byte for byte. Uninstalls.
set -euo pipefail
cd "$(dirname "$0")/../.."

: "${JAVA_HOME:?}" "${GAS_PG_BIN:?}" "${GAS_PG_PORT:?}" "${GAS_TEST_DB_USER:?}" "${GAS_TEST_DB_PASSWORD:?}"
JAVA="$JAVA_HOME/bin/java"
ETC=/etc/genealogy-archive
PORT=18081
fail() { echo "::error::systemd service test: $*"; journalctl -u genealogy-archive-web -u genealogy-archive-worker --no-pager -n 80 || true; exit 1; }

bash deploy/linux/install.sh target/genealogy-archive.jar "$JAVA"
sudo -u genealogy-archive "$JAVA" -version >/dev/null 2>&1 || fail "service account cannot execute $JAVA"

PGPASSWORD="$GAS_TEST_DB_PASSWORD" "$GAS_PG_BIN/psql" -h localhost -p "$GAS_PG_PORT" -U "$GAS_TEST_DB_USER" -d postgres \
  -v ON_ERROR_STOP=1 -c "CREATE ROLE gas_test_service_former LOGIN PASSWORD '$GAS_TEST_DB_PASSWORD'" \
  -c "CREATE DATABASE gas_test_service OWNER gas_test_service_former ENCODING 'UTF8' TEMPLATE template0"

printf '%s\n' "$GAS_TEST_DB_PASSWORD" > "$ETC/db-password"
chown root:genealogy-archive "$ETC/db-password"
chmod 0640 "$ETC/db-password"
VOLUME=/srv/genealogy-archive-ci/primary
install -d -m 0750 -o genealogy-archive -g genealogy-archive "$VOLUME"
cat > "$ETC/installation.yml" <<EOF
database:
  url: 'jdbc:postgresql://localhost:${GAS_PG_PORT}/gas_test_service'
  username: 'gas_test_service_former'
  passwordFile: '${ETC}/db-password'
server:
  bindAddress: 127.0.0.1
  port: ${PORT}
logging:
  format: json
  directory: '/var/log/genealogy-archive'
storageRoots:
  '0192f0c4-1111-7000-8000-000000000001': '${VOLUME}'
EOF
chown root:genealogy-archive "$ETC/installation.yml"
chmod 0640 "$ETC/installation.yml"

sudo -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar check-config --config="$ETC/installation.yml" \
  || fail "check-config as service account"
sudo -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar migrate --config="$ETC/installation.yml" \
  || fail "migrate as service account"
# Phase 1: the archive is created explicitly (never as a migration side effect); the worker and
# readiness require it. The administrator password is passed through the environment, never argv.
sudo -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar init-archive --name="Service Test Archive" \
  --config="$ETC/installation.yml" || fail "init-archive as service account"
GAS_NEW_ADMIN_PASSWORD="svc-$(openssl rand -hex 12)"
export GAS_NEW_ADMIN_PASSWORD
sudo --preserve-env=GAS_NEW_ADMIN_PASSWORD -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar \
  create-admin --username=service-admin --config="$ETC/installation.yml" || fail "create-admin as service account"
SVC_ADMIN_PW="$GAS_NEW_ADMIN_PASSWORD"
unset GAS_NEW_ADMIN_PASSWORD

# Phase 2: register and initialize the volume as the service account (P2-C, P2-D).
VOLUME_ID="$(sudo -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar register-volume \
  --name=Primary --purpose=primary --config="$ETC/installation.yml" | sed -n 's/^ *Volume ID *: *//p')"
[ -n "$VOLUME_ID" ] || fail "register-volume printed no Volume ID"
sed -i "s|'0192f0c4-1111-7000-8000-000000000001'|'${VOLUME_ID}'|" "$ETC/installation.yml"
cat >> "$ETC/installation.yml" <<YAML
files:
  stagingDirectory: '/var/lib/genealogy-archive/staging'
  cacheDirectory: '/var/lib/genealogy-archive/cache'
YAML
for cmd in "init-volume --volume-id=$VOLUME_ID" "set-ingestion-volume --volume-id=$VOLUME_ID"; do
  # shellcheck disable=SC2086
  sudo -u genealogy-archive "$JAVA" -jar /opt/genealogy-archive/genealogy-archive.jar $cmd --config="$ETC/installation.yml" \
    || fail "$cmd as service account"
done
[ "$(systemctl show -p User --value genealogy-archive-web)" = genealogy-archive ] || fail "web unit does not run as the service account"
[ "$(systemctl show -p ProtectSystem --value genealogy-archive-web)" = strict ] || fail "web unit is not ProtectSystem=strict"
[ "$(systemctl show -p ProtectSystem --value genealogy-archive-worker)" = full ] || fail "worker unit ProtectSystem changed"

systemctl start genealogy-archive-web
code=000
for _ in $(seq 1 90); do
  code="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:${PORT}/actuator/health/readiness" || true)"
  [ "$code" = 200 ] && break
  systemctl is-failed --quiet genealogy-archive-web && fail "web service failed during startup"
  sleep 1
done
[ "$code" = 200 ] || fail "web service not ready (HTTP $code)"
systemctl stop genealogy-archive-web
[ "$(systemctl show -p Result --value genealogy-archive-web)" = success ] || fail "web service did not stop cleanly"
grep -q 'graceful shutdown' /var/log/genealogy-archive/genealogy-archive-web.log || fail "web service stop was not graceful"
echo "ok: systemd web service started, ready, stopped gracefully"

systemctl start genealogy-archive-worker
sleep 10
systemctl is-active --quiet genealogy-archive-worker || fail "worker service not active"
systemctl stop genealogy-archive-worker
[ "$(systemctl show -p Result --value genealogy-archive-worker)" = success ] || fail "worker service did not stop cleanly"
grep -q 'Worker stopped' /var/log/genealogy-archive/genealogy-archive-worker.log || fail "worker stop was not graceful"
grep -q 'started for archive' /var/log/genealogy-archive/genealogy-archive-worker.log || fail "worker did not start for the archive"
if grep -rq -- "$SVC_ADMIN_PW" /var/log/genealogy-archive; then fail "administrator password found in service logs"; fi
echo "ok: systemd worker service started and stopped gracefully"

# ---- Phase 2 under the real units --------------------------------------------------------------
systemctl start genealogy-archive-worker genealogy-archive-web
code=000
for _ in $(seq 1 90); do
  code="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:${PORT}/actuator/health/readiness" || true)"
  [ "$code" = 200 ] && break
  sleep 1
done
[ "$code" = 200 ] || fail "web service not ready for Phase 2 checks (HTTP $code)"
JAR_COOKIES="$(mktemp)"
sign_in() {
base="http://127.0.0.1:${PORT}"
tok() { sed -n 's/.*name="_csrf" value="\([^"]*\)".*/\1/p' | head -1; }
t="$(curl -fsS -c "$JAR_COOKIES" -b "$JAR_COOKIES" "$base/login" | tok)"
loc="$(curl -s -o /dev/null -w '%{redirect_url}' -c "$JAR_COOKIES" -b "$JAR_COOKIES" --data-urlencode "_csrf=$t" \
  --data-urlencode "username=service-admin" --data-urlencode "password=$SVC_ADMIN_PW" "$base/login")"
case "$loc" in *error*|"") fail "sign-in failed";; esac
}
sign_in
ops="$(curl -fsS -b "$JAR_COOKIES" "$base/operations")"
printf '%s' "$ops" | grep -q 'Web service write access to archival originals: denied' \
  || { printf '%s' "$ops" | grep -o '<li>[^<]*</li>' | head -5; fail "web service could write (or could not confirm) archival originals"; }
echo "ok: sandboxed web service is denied write access to the archival volume (requirement 5)"
archive_one() { # uploads a new file and downloads what the worker archived
page="$(curl -fsS -b "$JAR_COOKIES" -c "$JAR_COOKIES" "$base/files/upload")"
t="$(printf '%s' "$page" | tok)"
loc="$(curl -s -o /dev/null -w '%{redirect_url}' -b "$JAR_COOKIES" -c "$JAR_COOKIES" --data-urlencode "_csrf=$t" "$base/files/batches")"
BATCH="$(printf '%s' "$loc" | sed -n 's|.*/files/batches/\([0-9a-f-]\{36\}\).*|\1|p')"
[ -n "$BATCH" ] || fail "no upload batch (redirect: $loc)"
head -c 2097155 /dev/urandom > /tmp/gas-svc-scan.bin
put="$(curl -sS -b "$JAR_COOKIES" -X PUT -H "X-CSRF-TOKEN: $t" -H "Content-Type: application/octet-stream" \
  -H "X-File-Name: service%20scan.tif" --data-binary @/tmp/gas-svc-scan.bin "$base/files/batches/$BATCH/items/svc-1")"
OP="$(printf '%s' "$put" | sed -n 's/.*"operationId":"\([0-9a-f-]*\)".*/\1/p')"
[ -n "$OP" ] || fail "upload not accepted: $put"
FILE_ID=""
for _ in $(seq 1 60); do
  st="$(curl -fsS -b "$JAR_COOKIES" "$base/files/operations/$OP/status")"
  if printf '%s' "$st" | grep -q '"archived":true'; then
    FILE_ID="$(printf '%s' "$st" | sed -n 's/.*"fileId":"\([0-9a-f-]*\)".*/\1/p')"; break
  fi
  sleep 1
done
[ -n "$FILE_ID" ] || fail "upload not archived by the worker service (last status: $st)"
curl -fsS -b "$JAR_COOKIES" -o /tmp/gas-svc-down.bin "$base/files/$FILE_ID/download"
cmp -s /tmp/gas-svc-scan.bin /tmp/gas-svc-down.bin || fail "downloaded original differs"
}
archive_one
FIRST_FILE_ID="$FILE_ID"
cp /tmp/gas-svc-scan.bin /tmp/gas-svc-first.bin
stored="$(find "$VOLUME/originals" -type f | head -1)"
[ "$(stat -c '%U %a' "$stored")" = "genealogy-archive 440" ] || fail "stored original is not owner-read-only ($(stat -c '%U %a' "$stored"))"
echo "ok: browser upload archived by the worker service, protected and downloaded byte for byte"
systemctl stop genealogy-archive-web genealogy-archive-worker

# ---- Gate C increment C13: candidate host actions of offline maintenance (development only) -----
# A test resource, used here only because this machine is disposable. No maintenance runs, and nothing is installed by it.
HOST=src/test/resources/deployment/maintenance-host.sh
FENCE=$ETC/fence/installation.fence
APP=/opt/genealogy-archive/genealogy-archive.jar
PROBE=/opt/gas-ci-probe
install -d -m 0755 "$PROBE"
cp -r target/classes target/test-classes "$PROBE/"
chmod -R a+rX "$PROBE"
probe() { # user mode: takes the fence under the product's own protection rule, and lets go by ending
  sudo -u "$1" "$JAVA" -cp "$PROBE/classes:$PROBE/test-classes" org.genealogyarchive.platform.installation.FenceProbe "$FENCE" "$2" </dev/null
}
expect() { # text command...
  local want="$1" got; shift
  got="$("$@" 2>&1 || true)"
  case "$got" in "$want"*) ;; *) fail "expected '$want' from '$*', got: $got" ;; esac
}
bash "$HOST" provision-fence || fail "fence provisioning"
before="$(stat -c %i "$FENCE")"
bash "$HOST" provision-fence || fail "repeated fence provisioning"
[ "$(stat -c %i "$FENCE")" = "$before" ] || fail "the fence was replaced"
expect "HELD without a problem" probe root EXCLUSIVE
expect "HELD without a problem" probe genealogy-archive SHARED
expect "REFUSED" probe genealogy-archive EXCLUSIVE
mkfifo /tmp/gas-fence-hold
sudo -u genealogy-archive "$JAVA" -cp "$PROBE/classes:$PROBE/test-classes" org.genealogyarchive.platform.installation.FenceProbe \
  "$FENCE" SHARED < /tmp/gas-fence-hold > /tmp/gas-fence-held &
exec 9> /tmp/gas-fence-hold
for _ in $(seq 1 60); do grep -q . /tmp/gas-fence-held && break; sleep 0.5; done
grep -q '^HELD' /tmp/gas-fence-held || fail "the service account could not hold the fence"
expect "REFUSED" probe root EXCLUSIVE
exec 9>&-
wait
chmod g+w "$FENCE"
expect "REFUSED" probe root EXCLUSIVE
chmod g-w "$FENCE"
echo "ok: the provisioned fence is protected, and a producer's hold excludes maintenance"

systemctl enable genealogy-archive-web 2>/dev/null
systemctl start genealogy-archive-web genealogy-archive-worker
sudo -u genealogy-archive sleep 300 &
sleep 1
expect "Refused: processes of genealogy-archive are running" bash "$HOST" freeze
pkill -u genealogy-archive sleep || fail "the stray process was ended by the freeze"
wait || true
bash "$HOST" freeze || fail "freeze"
bash "$HOST" freeze || fail "repeated freeze"
for unit in web worker; do
  if systemctl start "genealogy-archive-$unit" 2>/dev/null; then fail "$unit could be started while frozen"; fi
  [ "$(systemctl show -p MainPID --value "genealogy-archive-$unit")" = 0 ] || fail "$unit runs while frozen"
done
if sudo -u genealogy-archive "$JAVA" -jar "$APP" check-config --config="$ETC/installation.yml" >/dev/null 2>&1; then fail "the application runs while frozen"; fi
bash "$HOST" unfreeze || fail "unfreeze"
expect "not frozen" bash "$HOST" unfreeze
[ "$(systemctl is-enabled genealogy-archive-web || true)" = enabled ] || fail "web is not enabled as before"
[ "$(systemctl is-enabled genealogy-archive-worker || true)" = disabled ] || fail "worker is enabled, which it was not"
systemctl start genealogy-archive-worker
sleep 5
systemctl is-active --quiet genealogy-archive-worker || fail "worker does not start after unfreeze"
systemctl stop genealogy-archive-worker
systemctl disable genealogy-archive-web 2>/dev/null
rm -rf "$PROBE" /tmp/gas-fence-hold /tmp/gas-fence-held
echo "ok: freeze keeps services and commands from starting until unfreeze restores them"

# ---- Gate C increment C14: the integrated candidate on this disposable installation (development only) -----
# The archive that the ordinary services above made and filled is taken over by the candidate's offline maintenance and then
# used by the same units. Only marked test databases and storage are accepted by it, and its package is made here from test classes.
DBNAME=gas_test_service
sql() { PGPASSWORD="$GAS_TEST_DB_PASSWORD" "$GAS_PG_BIN/psql" -h localhost -p "$GAS_PG_PORT" -U "$GAS_TEST_DB_USER" -d "$DBNAME" -v ON_ERROR_STOP=1 -qtA "$@"; }
ADMIN=/etc/gas-candidate-maintenance
CANDIDATE=$ADMIN/candidate.jar
install -d -m 0700 -o root -g root "$ADMIN"
"$JAVA" -cp target/classes:target/test-classes org.genealogyarchive.candidate.CandidatePackage target/genealogy-archive.jar target/test-classes "$CANDIDATE"
TOKEN="gas-disposable-fixture:$(cat /proc/sys/kernel/random/uuid)"
sql -c "COMMENT ON DATABASE $DBNAME IS '$TOKEN'"
mark() { local d; for d in "$@"; do printf '%s\n' "$TOKEN" > "$d.gas-disposable-fixture"; chmod 0644 "$d.gas-disposable-fixture"; done; }
mark "$ADMIN" "$ETC" "$ETC/fence" /opt/genealogy-archive /var/lib/genealogy-archive/staging /var/lib/genealogy-archive/cache
ARCHIVE="$(sql -c "SELECT archive_id FROM gas.archive_instance")"
sql -1 -c "SET gas_provision.admin = 'gas_test_service_admin'; SET gas_provision.runtime = 'gas_test_service_runtime'; SET gas_provision.former = 'gas_test_service_former'" \
  -f src/test/resources/deployment/provision-existing.sql
for role in admin runtime; do
  (umask 077; openssl rand -hex 24 > "$ADMIN/$role-password")
  sql -c "ALTER ROLE gas_test_service_$role PASSWORD '$(cat "$ADMIN/$role-password")'"
  sql -c "COMMENT ON ROLE gas_test_service_$role IS '$TOKEN'"
done
PGPASSWORD="$GAS_TEST_DB_PASSWORD" "$GAS_PG_BIN/pg_dump" -h localhost -p "$GAS_PG_PORT" -U "$GAS_TEST_DB_USER" -Fc -f "$ADMIN/backup" "$DBNAME"
printf 'installation.id=ci-disposable-linux\nfence=%s\n' "$FENCE" > "$ETC/candidate.properties"
chown root:genealogy-archive "$ETC/candidate.properties"
chmod 0640 "$ETC/candidate.properties"
cat > "$ADMIN/maintenance.properties" <<EOF
admin.role=gas_test_service_admin
admin.passwordFile=$ADMIN/admin-password
runtime.role=gas_test_service_runtime
runtime.passwordFile=$ADMIN/runtime-password
service.passwordFile=$ETC/db-password
application=$APP
target=$CANDIDATE
checkpoint=$ADMIN/backup
exclusion.statement=CI machine: nothing else was ever connected to this database or storage
EOF
chmod 0600 "$ADMIN"/*
maintain() { "$JAVA" -jar "$CANDIDATE" maintain --config="$ETC/installation.yml" --admin="$ADMIN" --host-script="$PWD/$HOST" "$@"; }
says() { # text command...: the command has to fail and say so
  local want="$1" got; shift
  if got="$("$@" 2>&1)"; then fail "not refused: $*: $got"; fi
  case "$got" in *"$want"*) ;; *) fail "expected '$want' from '$*', got: $got" ;; esac
}
# Provisioning leaves the runtime role closed, so that it stays closed shows nothing. Every ALTER ROLE writes its row again.
runtime_role() { sql -c "SELECT rolcanlogin, xmin FROM pg_authid WHERE rolname = 'gas_test_service_runtime'"; }
ROLE_BEFORE="$(runtime_role)"
[ -n "$ROLE_BEFORE" ] || fail "the runtime role is not there"
# Whoever can write the directory above the application could replace it. Some CI images leave /opt open to everybody.
OPT_MODE="$(stat -c %a /opt)"
chmod o+w /opt
says "/opt can be changed by accounts other than root" maintain --request=transition --archive="$ARCHIVE"
[ -f "$APP" ] || fail "an unprotected installation was touched"
chmod go-w /opt
says "is not disposable test storage" maintain --request=transition --archive="$ARCHIVE"
untouched() { # what: nothing was frozen, noted or closed by the refused attempt
  [ -f "$APP" ] && [ ! -e "$ADMIN/attempts" ] && [ ! -e "$ETC/maintenance-exit" ] && [ ! -e "$ETC/maintenance-units" ] \
    && [ "$(runtime_role)" = "$ROLE_BEFORE" ] || fail "touched although refused: $1"
}
untouched "storage"
mark "$VOLUME"
# 100-02: each other target of a disposable installation that belongs to something else.
for d in "$ADMIN" "$ETC" "$ETC/fence" /opt/genealogy-archive; do
  rm "$d.gas-disposable-fixture"
  says "is not disposable test storage" maintain --request=transition --archive="$ARCHIVE"
  untouched "$d"
  mark "$d"
done
sql -c "COMMENT ON ROLE gas_test_service_runtime IS NULL"
says "is not a disposable test role" maintain --request=transition --archive="$ARCHIVE"
untouched "the runtime role"
sql -c "COMMENT ON ROLE gas_test_service_runtime IS '$TOKEN'"
install -d /etc/systemd/system/genealogy-archive-worker.service.d
printf '[Service]\nEnvironment=GAS_CONFIG=/etc/another/installation.yml\n' > /etc/systemd/system/genealogy-archive-worker.service.d/other.conf
systemctl daemon-reload
says "has another configuration" maintain --request=transition --archive="$ARCHIVE"
untouched "a unit of another installation"
rm -r /etc/systemd/system/genealogy-archive-worker.service.d
systemctl daemon-reload
# 100-03: the tool that runs is not the package that is to be installed.
cp "$CANDIDATE" "$ADMIN/other.jar"
printf 'x' >> "$ADMIN/other.jar"
chmod 0600 "$ADMIN/other.jar"
sed -i "s|^target=.*|target=$ADMIN/other.jar|" "$ADMIN/maintenance.properties"
says "maintained only by the package it is maintained to" maintain --request=transition --archive="$ARCHIVE"
untouched "another target"
sed -i "s|^target=.*|target=$CANDIDATE|" "$ADMIN/maintenance.properties"
# Assignment 102: a file beside the application that the units do not start, missing and then there.
OTHER=/opt/genealogy-archive/other.jar
sed -i "s|^application=.*|application=$OTHER|" "$ADMIN/maintenance.properties"
says "not what the installed services run" maintain --request=transition --archive="$ARCHIVE"
untouched "a missing file beside the application"
install -m 0644 "$APP" "$OTHER"
says "not what the installed services run" maintain --request=transition --archive="$ARCHIVE"
untouched "a file beside the application"
cmp -s "$APP" "$OTHER" || fail "a file beside the application was changed"
says "is not the one of this host's units" bash "$HOST" observe-targets "$OTHER" "$ETC/installation.yml"
says "is not the one of this host's units" bash "$HOST" freeze "$OTHER" "$ETC/installation.yml"
untouched "the host's freeze for another file"
bash "$HOST" observe-targets "$APP" "$ETC/installation.yml" >/dev/null || fail "the installed application is not recognised"
rm "$OTHER"
sed -i "s|^application=.*|application=$APP|" "$ADMIN/maintenance.properties"
# A unit whose command names the application, but runs another class before it.
install -d /etc/systemd/system/genealogy-archive-worker.service.d
printf '[Service]\nExecStart=\nExecStart=%s -cp /opt/other.jar other.Main -jar %s worker\n' "$JAVA" "$APP" \
  > /etc/systemd/system/genealogy-archive-worker.service.d/other.conf
systemctl daemon-reload
says "genealogy-archive-worker does not run" maintain --request=transition --archive="$ARCHIVE"
untouched "a unit that runs something else"
rm -r /etc/systemd/system/genealogy-archive-worker.service.d
systemctl daemon-reload
# Behind a link, ".." leads elsewhere than its text says: here to a file that no mark covers.
install -d -m 0755 /etc/gas-elsewhere/deep
printf 'unrelated\n' > /etc/gas-elsewhere/db-password
ln -s /etc/gas-elsewhere/deep "$ETC/way"
[ "$(cat "$ETC/way/../db-password")" = unrelated ] || fail "the way back does not lead elsewhere"
sed -i "s|^service.passwordFile=.*|service.passwordFile=$ETC/way/../db-password|" "$ADMIN/maintenance.properties"
says "is not a canonical absolute path" maintain --request=transition --archive="$ARCHIVE"
untouched "a path with a way back"
[ "$(cat /etc/gas-elsewhere/db-password)" = unrelated ] || fail "an unrelated file was changed"
sed -i "s|^service.passwordFile=.*|service.passwordFile=$ETC/db-password|" "$ADMIN/maintenance.properties"
rm -r "$ETC/way" /etc/gas-elsewhere
echo "ok: targets that are not this disposable installation's are refused before anything is changed"

sudo -u genealogy-archive sleep 300 &
sleep 1
says "processes of genealogy-archive are running" maintain --request=transition --archive="$ARCHIVE"
[ -z "$(sql -c "SELECT to_regclass('gas.installation_state')")" ] || fail "migrated although a process was left"
systemctl start genealogy-archive-web 2>/dev/null && fail "web could be started during interrupted maintenance"
pkill -u genealogy-archive sleep || true
wait || true
maintain --request=transition --archive="$ARCHIVE" || fail "transition by the candidate"
cmp -s "$APP" "$CANDIDATE" || fail "the candidate is not the installed application"
says "REFUSED" maintain --request=transition --archive="$ARCHIVE"
maintain --request=maintain || fail "maintenance after the refused transition"
echo "ok: candidate maintenance took the installation over with the installed host's real fence, units and files"

for f in "$ADMIN/admin-password" "$ADMIN/attempts"; do
  if sudo -u genealogy-archive cat "$f" >/dev/null 2>&1; then fail "the service account can read $f"; fi
done
systemctl start genealogy-archive-worker genealogy-archive-web
code=000
for _ in $(seq 1 90); do
  code="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:${PORT}/actuator/health/readiness" || true)"
  [ "$code" = 200 ] && break
  sleep 1
done
[ "$code" = 200 ] || fail "candidate web service not admitted (HTTP $code)"
[ "$(sql -c "SELECT DISTINCT usename FROM pg_stat_activity WHERE datname = '$DBNAME' AND pid <> pg_backend_pid()")" = gas_test_service_runtime ] \
  || fail "the candidate services do not connect as the runtime role only"
sign_in
archive_one
curl -fsS -b "$JAR_COOKIES" -o /tmp/gas-svc-down.bin "$base/files/$FIRST_FILE_ID/download"
cmp -s /tmp/gas-svc-first.bin /tmp/gas-svc-down.bin || fail "the original of before the transition differs"
[ "$(sql -c "SELECT count(*) FROM gas.file_operation WHERE effect_interval_id IS NOT NULL")" = 0 ] || fail "ownership was left behind"
echo "ok: the candidate's installed services are admitted, archive under ownership and serve what was there before"

# Running services are stopped by the freeze; they come back only when somebody starts them.
maintain --request=maintain || fail "maintenance of the running installation"
systemctl is-active --quiet genealogy-archive-web && fail "web runs after maintenance without being started"
sql -c "UPDATE gas.installation_state SET host_id = 'another-host'"
systemctl start genealogy-archive-worker || true
sleep 15
[ "$(systemctl show -p MainPID --value genealogy-archive-worker)" = 0 ] || fail "a worker of another host's installation keeps running"
systemctl stop genealogy-archive-worker
grep -q 'REFUSED: Not admitted: .*HOST_BINDING' <(journalctl -u genealogy-archive-worker --no-pager -n 40) || fail "the binding refusal is not in the journal"
echo "ok: the candidate's installed worker refuses an installation bound to another host"
chmod "$OPT_MODE" /opt
rm -rf "$ADMIN" "$ETC/fence" "$ETC/candidate.properties" "$ETC/maintenance-exit"
for d in "$VOLUME" "$ADMIN" "$ETC" "$ETC/fence" /opt/genealogy-archive /var/lib/genealogy-archive/staging /var/lib/genealogy-archive/cache; do
  rm -f "$d.gas-disposable-fixture"
done
rm -f /tmp/gas-svc-scan.bin /tmp/gas-svc-down.bin /tmp/gas-svc-first.bin "$JAR_COOKIES"

bash deploy/linux/uninstall.sh
echo "SYSTEMD SERVICE TEST PASSED"
