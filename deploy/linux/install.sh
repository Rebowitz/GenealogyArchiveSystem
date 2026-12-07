#!/usr/bin/env bash
# Installs or updates the Genealogy Archive System as systemd services on Linux. Run as root.
#
#   sudo deploy/linux/install.sh target/genealogy-archive.jar [/path/to/java]
#   sudo deploy/linux/install.sh --rollback        (undo an interrupted, uncommitted unit-layout change)
#
# Creates the 'genealogy-archive' system account, /opt/genealogy-archive (application),
# /etc/genealogy-archive (installation configuration, root:genealogy-archive 0750),
# /var/log/genealogy-archive, and the installation-local upload staging area
# (/var/lib/genealogy-archive/staging, 0700) and thumbnail cache (/var/lib/genealogy-archive/cache). It never overwrites
# an existing installation.yml and never stores a password. A fresh installation leaves the services installed but not
# enabled or started: configure, migrate, then enable.
#
# Unit layout (FEASIBILITY BRANCH, D4-40 FP-04, owner approval D-3): application-supplied units are installed in the
# vendor directory /usr/local/lib/systemd/system, so /etc/systemd/system stays free for administrator overrides
# (drop-ins, which are never touched) and for the maintenance tool's native mask (systemctl mask creates
# /etc/systemd/system/<unit> -> /dev/null, which a regular unit file there would block).
#
# Upgrade from the former layout (/etc/systemd/system): before any change every unit is inspected. A unit file in
# /etc is moved only when it is positively identified as an application-supplied version (byte-identical to a known
# template, deploy/linux/known-units, rendered with this installation's paths; root:root 0644; a regular file);
# anything else (administrator-modified, unknown, a link other than a mask) is REFUSED with nothing changed. The
# transition is journaled in /var/lib/genealogy-archive-installer (root 0700): the captured pre-change state (unit
# file state, active state, restart policy, fragment, drop-ins, the old file's backup and digest) is written once,
# each completed step is appended, and the captured enabled/active state is restored and verified at the end. An
# interrupted run is resumed by running the installer again (every step is idempotent) or undone with --rollback.
# An existing mask (administrator or maintenance) is preserved and reported.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
APP_USER=genealogy-archive
APP_DIR=/opt/genealogy-archive
ETC_DIR=/etc/genealogy-archive
LOG_DIR=/var/log/genealogy-archive
LIB_DIR=/var/lib/genealogy-archive
VENDOR_DIR=/usr/local/lib/systemd/system
OLD_DIR=/etc/systemd/system
STATE_DIR=/var/lib/genealogy-archive-installer
JOURNAL="$STATE_DIR/unit-layout.journal"
UNITS="web worker"

[ "$(id -u)" = 0 ] || { echo "Run as root (sudo)." >&2; exit 1; }

die() { echo "REFUSED: $*" >&2; exit 2; }

# TEST-ONLY seam (feasibility branch; hosted shakedown interruption schedules only): exit right after a named step.
interrupt_point() {
  if [ -n "${GAS_INSTALL_TEST_INTERRUPT_AFTER:-}" ] && [ "$GAS_INSTALL_TEST_INTERRUPT_AFTER" = "$1" ]; then
    echo "TEST-ONLY: interrupted after step $1" >&2
    exit 99
  fi
}

step_done() { [ -f "$JOURNAL" ] && grep -qx "STEP $1" "$JOURNAL"; }
record_step() { echo "STEP $1" >> "$JOURNAL"; sync "$JOURNAL" 2>/dev/null || sync; interrupt_point "$1"; }
captured() { sed -n "s/^CAPTURED $1 $2=//p" "$JOURNAL" | head -1; }

# Renders a template with this installation's paths.
render() { sed -e "s|@JAVA@|$2|g" -e "s|@APP_DIR@|${APP_DIR}|g" "$1"; }

# Is $1 (an existing regular file) byte-identical to a known application template for unit $2? Prints the template.
known_version() {
  local file="$1" unit="$2" java t
  java="$(sed -n "s|^ExecStart=\(.*\) -jar ${APP_DIR}/genealogy-archive.jar .*$|\1|p" "$file" | head -1)"
  [ -n "$java" ] || return 1
  case "$java" in *'|'*|*'&'*|*'\'*) return 1 ;; esac
  for t in "$HERE"/known-units/genealogy-archive-"$unit".service.*; do
    if render "$t" "$java" | cmp -s - "$file"; then
      echo "$(basename "$t")"
      return 0
    fi
  done
  return 1
}

# Classifies a unit path: absent | mask | known:<template> | unknown:<reason>
classify() {
  local path="$1" unit="$2" v
  if [ ! -e "$path" ] && [ ! -L "$path" ]; then echo absent; return; fi
  if [ -L "$path" ]; then
    [ "$(readlink "$path")" = /dev/null ] && { echo mask; return; }
    echo "unknown:link-to-$(readlink "$path")"; return
  fi
  [ -f "$path" ] || { echo "unknown:not-a-regular-file"; return; }
  [ "$(stat -c '%U:%G:%a' "$path")" = "root:root:644" ] || { echo "unknown:owner-mode-$(stat -c '%U:%G:%a' "$path")"; return; }
  if v="$(known_version "$path" "$unit")"; then echo "known:$v"; else echo "unknown:content-not-an-application-version"; fi
}

show() { systemctl show -p "$2" --value "genealogy-archive-$1.service" 2>/dev/null || true; }

verify_restored() { # unit: the captured enabled/active state is back
  local u="$1" want_state want_active now_state now_active
  want_state="$(captured "$u" UnitFileState)"; want_active="$(captured "$u" ActiveState)"
  now_state="$(show "$u" UnitFileState)"; now_active="$(show "$u" ActiveState)"
  case "$want_state" in
    enabled|disabled|masked) [ "$now_state" = "$want_state" ] || return 1 ;;
    *) [ "$now_state" = disabled ] || [ "$now_state" = "$want_state" ] || return 1 ;;
  esac
  if [ "$want_active" = active ]; then [ "$now_active" = active ] || return 1; else [ "$now_active" != active ] || return 1; fi
}

restore_state() { # unit: re-apply the captured enabled/active state (never a generic enable-and-start)
  local u="$1" s a
  s="$(captured "$u" UnitFileState)"; a="$(captured "$u" ActiveState)"
  [ "$s" = enabled ] && systemctl enable "genealogy-archive-$u.service" >/dev/null 2>&1 || true
  [ "$a" = active ] && [ "$(show "$u" UnitFileState)" != masked ] && systemctl start "genealogy-archive-$u.service" || true
}

# ---- rollback of an uncommitted unit-layout change -----------------------------------------------------------------
if [ "${1:-}" = "--rollback" ]; then
  [ -f "$JOURNAL" ] || die "no unit-layout journal at $JOURNAL; nothing to roll back"
  grep -qx COMMITTED "$JOURNAL" && die "the last unit-layout change is committed; nothing to roll back"
  for u in $UNITS; do
    systemctl stop "genealogy-archive-$u.service" 2>/dev/null || true
    systemctl disable "genealogy-archive-$u.service" >/dev/null 2>&1 || true
    old="$(captured "$u" old)"; vend="$(captured "$u" vendor)"
    if [ "${old%%:*}" = known ] && [ -f "$STATE_DIR/backup-$u.service" ] && [ ! -L "$OLD_DIR/genealogy-archive-$u.service" ]; then
      install -m 0644 -o root -g root "$STATE_DIR/backup-$u.service" "$OLD_DIR/genealogy-archive-$u.service"
    fi
    if [ "$vend" = absent ]; then
      rm -f "$VENDOR_DIR/genealogy-archive-$u.service"
    elif [ -f "$STATE_DIR/backup-vendor-$u.service" ]; then
      install -m 0644 -o root -g root "$STATE_DIR/backup-vendor-$u.service" "$VENDOR_DIR/genealogy-archive-$u.service"
    fi
  done
  systemctl daemon-reload
  bad=""
  for u in $UNITS; do restore_state "$u"; verify_restored "$u" || bad="$bad $u"; done
  [ -z "$bad" ] || die "rollback did not restore the captured state of:$bad (journal kept at $JOURNAL)"
  echo ROLLED-BACK >> "$JOURNAL"
  mv "$JOURNAL" "$JOURNAL.rolled-back-$(date +%s)"
  echo "Unit-layout change rolled back; the captured state is restored."
  exit 0
fi

JAR="${1:?usage: install.sh <genealogy-archive.jar> [java-executable] | --rollback}"
JAVA="${2:-$(command -v java || true)}"
[ -f "$JAR" ] || { echo "Jar not found: $JAR" >&2; exit 1; }
[ -n "$JAVA" ] && [ -x "$JAVA" ] || { echo "Java 21+ not found; pass its path as the second argument." >&2; exit 1; }
case "$JAVA" in *'|'*|*'&'*|*'\'*) die "unsupported characters in the Java path $JAVA" ;; esac

# ---- 1. inspection (no change before this completes) ----------------------------------------------------------------
install -d -m 0700 -o root -g root "$STATE_DIR"
resume=false
if [ -f "$JOURNAL" ] && ! grep -qx COMMITTED "$JOURNAL"; then
  resume=true
  echo "Resuming an interrupted unit-layout change (journal $JOURNAL)."
  [ "$(sed -n 's/^JAVA=//p' "$JOURNAL")" = "$JAVA" ] || die "the interrupted change used another Java path; resume with it or --rollback"
fi
if [ "$resume" = false ]; then
  problems=""
  for u in $UNITS; do
    o="$(classify "$OLD_DIR/genealogy-archive-$u.service" "$u")"
    v="$(classify "$VENDOR_DIR/genealogy-archive-$u.service" "$u")"
    [ "${o%%:*}" = unknown ] && problems="$problems; $OLD_DIR/genealogy-archive-$u.service: ${o#unknown:}"
    [ "${v%%:*}" = unknown ] && problems="$problems; $VENDOR_DIR/genealogy-archive-$u.service: ${v#unknown:}"
    [ "$v" = mask ] && problems="$problems; $VENDOR_DIR/genealogy-archive-$u.service is a mask link in the vendor directory"
  done
  [ -z "$problems" ] || die "unit files that are not positively identified application versions (nothing changed)${problems}"
  # ---- 2. capture (written once, before any change) -----------------------------------------------------------------
  tmp="$JOURNAL.tmp"
  {
    echo "# Genealogy Archive System unit-layout change, $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "JAVA=$JAVA"
    for u in $UNITS; do
      for p in UnitFileState ActiveState Restart FragmentPath DropInPaths LoadState; do
        echo "CAPTURED $u $p=$(show "$u" "$p")"
      done
      echo "CAPTURED $u old=$(classify "$OLD_DIR/genealogy-archive-$u.service" "$u")"
      echo "CAPTURED $u vendor=$(classify "$VENDOR_DIR/genealogy-archive-$u.service" "$u")"
      echo "CAPTURED $u wants=$(find /etc/systemd/system -path '*.wants/*' -name "genealogy-archive-$u.service" 2>/dev/null | sort | tr '\n' ' ')"
      if [ -f "$OLD_DIR/genealogy-archive-$u.service" ] && [ ! -L "$OLD_DIR/genealogy-archive-$u.service" ]; then
        cp -p "$OLD_DIR/genealogy-archive-$u.service" "$STATE_DIR/backup-$u.service"
        echo "CAPTURED $u old_sha256=$(sha256sum "$OLD_DIR/genealogy-archive-$u.service" | cut -d' ' -f1)"
      fi
      if [ -f "$VENDOR_DIR/genealogy-archive-$u.service" ]; then
        cp -p "$VENDOR_DIR/genealogy-archive-$u.service" "$STATE_DIR/backup-vendor-$u.service"
      fi
    done
    echo "CAPTURE-COMPLETE"
  } > "$tmp"
  sync "$tmp" 2>/dev/null || sync
  mv "$tmp" "$JOURNAL"
  interrupt_point capture
else
  grep -qx CAPTURE-COMPLETE "$JOURNAL" || die "the journal's capture is incomplete; refusing to guess (inspect $JOURNAL)"
fi

# ---- 3. application files (idempotent) -------------------------------------------------------------------------------
if ! id -u "$APP_USER" >/dev/null 2>&1; then
  useradd --system --home-dir "$LIB_DIR" --create-home --shell /usr/sbin/nologin "$APP_USER"
fi
install -d -m 0755 "$APP_DIR"
install -m 0644 "$JAR" "$APP_DIR/genealogy-archive.jar.new" && mv -f "$APP_DIR/genealogy-archive.jar.new" "$APP_DIR/genealogy-archive.jar"
install -d -m 0750 -o root -g "$APP_USER" "$ETC_DIR"
install -d -m 0750 -o "$APP_USER" -g "$APP_USER" "$LOG_DIR"
install -d -m 0750 -o "$APP_USER" -g "$APP_USER" "$LIB_DIR"
install -d -m 0700 -o "$APP_USER" -g "$APP_USER" "$LIB_DIR/staging"
install -d -m 0750 -o "$APP_USER" -g "$APP_USER" "$LIB_DIR/cache"
if [ ! -f "$ETC_DIR/installation.yml" ]; then
  install -m 0640 -o root -g "$APP_USER" "$HERE/../../config/installation.example.yml" "$ETC_DIR/installation.yml"
  echo "Created $ETC_DIR/installation.yml from the example - edit it before starting services."
fi

# ---- 4. unit-layout transition (journaled steps) ---------------------------------------------------------------------
for u in $UNITS; do
  unit="genealogy-archive-$u.service"
  old="$(captured "$u" old)"
  if [ "${old%%:*}" = known ]; then
    step_done "stop-$u" || { [ "$(captured "$u" ActiveState)" = active ] && systemctl stop "$unit" || true; record_step "stop-$u"; }
    step_done "disable-$u" || { [ "$(captured "$u" UnitFileState)" = enabled ] && systemctl disable "$unit" >/dev/null 2>&1 || true; record_step "disable-$u"; }
    if ! step_done "remove-old-$u"; then
      if [ -f "$OLD_DIR/$unit" ] && [ ! -L "$OLD_DIR/$unit" ]; then
        [ "$(sha256sum "$OLD_DIR/$unit" | cut -d' ' -f1)" = "$(captured "$u" old_sha256)" ] \
          || die "$OLD_DIR/$unit changed since it was inspected; nothing more changed (resume after inspection, or --rollback)"
        rm -f "$OLD_DIR/$unit"
      fi
      record_step "remove-old-$u"
    fi
  fi
  if ! step_done "vendor-$u"; then
    install -d -m 0755 "$VENDOR_DIR"
    render "$HERE/genealogy-archive-$u.service" "$JAVA" > "$VENDOR_DIR/.$unit.new"
    chown root:root "$VENDOR_DIR/.$unit.new"; chmod 0644 "$VENDOR_DIR/.$unit.new"
    mv -f "$VENDOR_DIR/.$unit.new" "$VENDOR_DIR/$unit"
    record_step "vendor-$u"
  fi
done
step_done reload || { systemctl daemon-reload; record_step reload; }

# ---- 5. verification of the effective units, then exact restoration of the captured state -----------------------------
for u in $UNITS; do
  unit="genealogy-archive-$u.service"
  if [ -L "$OLD_DIR/$unit" ]; then
    [ "$(show "$u" LoadState)" = masked ] || die "$unit: the mask in $OLD_DIR is not in force after daemon-reload"
    echo "Preserved existing mask: $OLD_DIR/$unit -> /dev/null (administrator or maintenance)."
  else
    [ "$(show "$u" FragmentPath)" = "$VENDOR_DIR/$unit" ] || die "$unit: effective fragment is $(show "$u" FragmentPath), not $VENDOR_DIR/$unit"
  fi
  systemd-analyze verify "$VENDOR_DIR/$unit"
done
for u in $UNITS; do
  if ! step_done "restore-$u"; then
    restore_state "$u"
    record_step "restore-$u"
  fi
  verify_restored "$u" || die "genealogy-archive-$u.service: the captured state ($(captured "$u" UnitFileState)/$(captured "$u" ActiveState)) is not back (now $(show "$u" UnitFileState)/$(show "$u" ActiveState)); journal kept at $JOURNAL"
done
echo COMMITTED >> "$JOURNAL"
mv "$JOURNAL" "$JOURNAL.committed-$(date +%s)"
rm -f "$STATE_DIR"/backup-*.service

cat <<EOF

Installed (units in $VENDOR_DIR; $OLD_DIR is left for administrator drop-ins and masks). Next steps:
  1. Edit $ETC_DIR/installation.yml (database, storageRoots, logging.directory: $LOG_DIR,
     files.stagingDirectory: $LIB_DIR/staging, files.cacheDirectory: $LIB_DIR/cache).
     Storage Volume roots: owned by $APP_USER, mode 0750, outside /home, /usr, /boot and /etc.
  2. Put the database password in $ETC_DIR/db-password (one line) and protect it:
       chown root:$APP_USER $ETC_DIR/db-password && chmod 0640 $ETC_DIR/db-password
     and set database.passwordFile: $ETC_DIR/db-password
  3. Validate and migrate as the service account:
       sudo -u $APP_USER $JAVA -jar $APP_DIR/genealogy-archive.jar check-config --config=$ETC_DIR/installation.yml
       sudo -u $APP_USER $JAVA -jar $APP_DIR/genealogy-archive.jar migrate --config=$ETC_DIR/installation.yml
  4. Enable and start (a fresh installation; an upgrade restored the previous enabled/active state):
       systemctl enable --now genealogy-archive-web genealogy-archive-worker
EOF
