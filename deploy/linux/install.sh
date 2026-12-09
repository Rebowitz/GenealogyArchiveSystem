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
# Unit layout (FEASIBILITY BRANCH, D4-40 FP-04 / D4-41 CP-03, owner approval D-3): application-supplied units are
# installed in the vendor directory /usr/local/lib/systemd/system, so /etc/systemd/system stays free for administrator
# overrides (drop-ins, which are never touched) and for the maintenance tool's native mask.
#
# D4-41 CP-03 transaction rules (unit layout only):
#  * Serialization: install.sh and uninstall.sh take an exclusive lock ($STATE_DIR/lock, flock) before inspecting
#    anything; a second run is refused.
#  * Preflight (no change before it completes): only supported exact states are accepted - UnitFileState enabled,
#    disabled, masked (an /etc mask) or not installed; ActiveState active or inactive; enablement links exactly the
#    [Install] set (multi-user.target.wants/<unit>) when enabled and none otherwise (a masked unit keeps whatever links
#    it has, untouched); no runtime or higher-precedence unit or drop-in (/run/systemd/..., system.control), no copy in
#    /usr/lib or /lib; unit files in /etc and the vendor directory must be positively identified application versions
#    (byte-identical to a known template rendered with this installation's paths, root:root 0644 regular file) or an
#    /etc mask. Anything else is REFUSED with nothing changed.
#  * Durability ordering: (1) backups are written and fsynced, (2) the capture is written to a temporary file, fsynced,
#    renamed to the journal and the directory fsynced (publication), (3) each step's effect is made durable (file +
#    directory fsync) BEFORE its STEP line is appended and fsynced, (4) COMMITTED is appended and fsynced after the exact
#    verification, (5) the journal is retired by rename + directory fsync, then backups are removed. A rename is atomic
#    but not by itself durable; every rename here is followed by a directory fsync. This is the ordering the script
#    enforces; power-loss behaviour of the storage stack itself is not claimed (verified only on persistent VMs, D-8).
#  * Resume and rollback first validate the complete journal (format, capture, referenced backups and their digests)
#    and then compare every object against the exact journal-owned or captured artifact before replacing or removing
#    it; an unexpected object (administrator change) is REFUSED. A failed stop, disable, enable, start or daemon-reload
#    is never recorded as done.
#  * Scope: --rollback restores the UNIT LAYOUT and the captured enabled/active state. The application JAR replaced in
#    step 3 is outside the journaled transaction and is NOT rolled back.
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
FORMAT="FORMAT gas-unit-layout/2"
UNITS="web worker"

[ "$(id -u)" = 0 ] || { echo "Run as root (sudo)." >&2; exit 1; }

die() { echo "REFUSED: $*" >&2; exit 2; }

# TEST-ONLY seams (feasibility branch; hosted shakedown schedules only): exit right after a named step, or make the
# service command of a named step fail.
interrupt_point() {
  if [ -n "${GAS_INSTALL_TEST_INTERRUPT_AFTER:-}" ] && [ "$GAS_INSTALL_TEST_INTERRUPT_AFTER" = "$1" ]; then
    echo "TEST-ONLY: interrupted after step $1" >&2
    exit 99
  fi
}
svc() { # step systemctl-arguments...: a service command whose failure stops the run (never recorded as done)
  local step="$1"; shift
  if [ -n "${GAS_INSTALL_TEST_FAIL_STEP:-}" ] && [ "$GAS_INSTALL_TEST_FAIL_STEP" = "$step" ]; then
    die "TEST-ONLY: systemctl $* failed (simulated) in step $step; nothing recorded for it (journal kept at $JOURNAL)"
  fi
  systemctl "$@" >/dev/null 2>&1 || die "systemctl $* failed in step $step; nothing recorded for it (journal kept at $JOURNAL)"
}

# ---- serialization ------------------------------------------------------------------------------------------------
install -d -m 0700 -o root -g root "$STATE_DIR"
exec 9>"$STATE_DIR/lock"
flock -n 9 || die "another install.sh or uninstall.sh run holds $STATE_DIR/lock"

sha() { sha256sum "$1" | cut -d' ' -f1; }
fsync_dir() { sync "$1" 2>/dev/null || die "could not fsync directory $1"; }
durable_append() { echo "$1" >> "$JOURNAL"; sync "$JOURNAL" || die "could not fsync $JOURNAL"; }
step_done() { [ -f "$JOURNAL" ] && grep -qx "STEP $1" "$JOURNAL"; }
record_step() { durable_append "STEP $1"; interrupt_point "$1"; }
captured() { sed -n "s/^CAPTURED $1 $2=//p" "$JOURNAL" | head -1; }
# Writes stdin to $1 (root:root 0644) durably: temporary file, fsync, rename, directory fsync.
durable_install() {
  local dst="$1" tmp; tmp="$(dirname "$1")/.$(basename "$1").new"
  cat > "$tmp"; chown root:root "$tmp"; chmod 0644 "$tmp"; sync "$tmp"
  mv -f "$tmp" "$dst"; fsync_dir "$(dirname "$dst")"
}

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
# Enablement link names (sorted) of a unit under /etc/systemd/system.
links() { find "$OLD_DIR" -mindepth 2 -maxdepth 2 \( -path '*.wants/*' -o -path '*.requires/*' \) -name "genealogy-archive-$1.service" 2>/dev/null | sort | tr '\n' ' '; }
# Drop-in paths in force, each with its digest.
dropins() {
  local p out=""
  for p in $(show "$1" DropInPaths); do out="$out$p@$( [ -f "$p" ] && sha "$p" || echo missing) "; done
  echo "$out"
}

# Unsupported exact states and higher-precedence configuration: prints problems (empty when supported).
unsupported() {
  local u="$1" unit="genealogy-archive-$1.service" st ac p
  st="$(show "$u" UnitFileState)"; ac="$(show "$u" ActiveState)"
  case "$st" in enabled|disabled|masked|"") ;; *) echo "; $unit: UnitFileState '$st' is not supported (enabled, disabled, masked or not installed)" ;; esac
  case "$ac" in active|inactive) ;; *) echo "; $unit: ActiveState '$ac' is not supported (active or inactive)" ;; esac
  for p in /run/systemd/system/$unit /run/systemd/system/$unit.d /run/systemd/transient/$unit /run/systemd/generator/$unit \
           /run/systemd/generator.early/$unit /run/systemd/generator.late/$unit /etc/systemd/system.control/$unit \
           /etc/systemd/system.control/$unit.d /run/systemd/system.control/$unit /run/systemd/system.control/$unit.d \
           /usr/lib/systemd/system/$unit /lib/systemd/system/$unit; do
    if [ -e "$p" ] || [ -L "$p" ]; then echo "; $p exists (runtime, control or other-precedence configuration is not supported)"; fi
  done
  for p in $(show "$u" DropInPaths); do
    case "$p" in /run/*) echo "; runtime drop-in $p is not supported" ;; esac
  done
  local l; l="$(links "$u")"
  if [ "$st" = enabled ]; then
    [ "$l" = "$OLD_DIR/multi-user.target.wants/$unit " ] || echo "; $unit: enablement links '$l' are not exactly the [Install] set"
  elif [ "$st" != masked ] && [ -n "$l" ]; then
    echo "; $unit: enablement links '$l' exist although the unit is $st"
  fi
}

# Runtime, control or other-precedence configuration (also checked again on resume).
unsupported_runtime() {
  local unit="genealogy-archive-$1.service" p
  for p in /run/systemd/system/$unit /run/systemd/system/$unit.d /run/systemd/transient/$unit /run/systemd/generator/$unit \
           /run/systemd/generator.early/$unit /run/systemd/generator.late/$unit /etc/systemd/system.control/$unit \
           /etc/systemd/system.control/$unit.d /run/systemd/system.control/$unit /run/systemd/system.control/$unit.d \
           /usr/lib/systemd/system/$unit /lib/systemd/system/$unit; do
    if [ -e "$p" ] || [ -L "$p" ]; then echo "; $p exists (runtime, control or other-precedence configuration is not supported)"; fi
  done
}

# Exact verification against the captured state. $2: expected fragment path; $3: install | rollback (a unit that was
# not installed is expected disabled after an install and not installed after a rollback). Prints differences.
differences() {
  local u="$1" want_frag="$2" mode="$3" unit="genealogy-archive-$1.service" ws wa now
  ws="$(captured "$u" UnitFileState)"; [ -n "$ws" ] || [ "$mode" = rollback ] || ws=disabled
  wa="$(captured "$u" ActiveState)"
  now="$(show "$u" UnitFileState)"; [ "$now" = "$ws" ] || echo "; $unit UnitFileState $now (captured $ws)"
  now="$(show "$u" ActiveState)"; [ "$now" = "$wa" ] || echo "; $unit ActiveState $now (captured $wa)"
  if [ "$ws" = masked ]; then
    [ "$(show "$u" LoadState)" = masked ] || echo "; $unit is not masked"
  else
    now="$(show "$u" FragmentPath)"; [ "$now" = "$want_frag" ] || echo "; $unit FragmentPath $now (expected $want_frag)"
  fi
  if [ "$(captured "$u" LoadState)" != not-found ]; then
    now="$(dropins "$u")"; [ "$now" = "$(captured "$u" dropins)" ] || echo "; $unit drop-ins '$now' (captured '$(captured "$u" dropins)')"
  fi
  now="$(links "$u")"; [ "$now" = "$(captured "$u" links)" ] || echo "; $unit enablement links '$now' (captured '$(captured "$u" links)')"
  if [ -n "$(captured "$u" UnitFileState)" ] && [ "$ws" != masked ]; then
    now="$(show "$u" Restart)"; [ "$now" = "$(captured "$u" Restart)" ] || echo "; $unit Restart $now (captured $(captured "$u" Restart))"
  fi
}

# Re-applies the captured enablement and active state (never a generic enable-and-start). $2: step name.
reapply() {
  local u="$1" step="$2" unit="genealogy-archive-$1.service"
  [ "$(captured "$u" UnitFileState)" = enabled ] && [ "$(show "$u" UnitFileState)" != enabled ] && svc "$step" enable "$unit"
  [ "$(captured "$u" ActiveState)" = active ] && [ "$(show "$u" LoadState)" != masked ] && [ "$(show "$u" ActiveState)" != active ] && svc "$step" start "$unit"
  return 0
}

# Validates a journal before any resume or rollback mutation: format, completeness and referenced backups.
validate_journal() {
  grep -qx "$FORMAT" "$JOURNAL" || die "the journal $JOURNAL is not in format '$FORMAT' (an older or foreign journal); inspect it manually"
  grep -qx CAPTURE-COMPLETE "$JOURNAL" || die "the journal's capture is incomplete; refusing to guess (inspect $JOURNAL)"
  local u k b
  for u in $UNITS; do
    for k in UnitFileState ActiveState Restart FragmentPath LoadState old vendor links dropins new_sha256; do
      grep -q "^CAPTURED $u $k=" "$JOURNAL" || die "the journal lacks CAPTURED $u $k; refusing to guess"
    done
    for b in old vendor; do
      if [ "$(captured "$u" "${b}_backup_sha256")" != "" ]; then
        [ -f "$STATE_DIR/backup-$b-$u.service" ] && [ "$(sha "$STATE_DIR/backup-$b-$u.service")" = "$(captured "$u" "${b}_backup_sha256")" ] \
          || die "backup $STATE_DIR/backup-$b-$u.service is missing or altered; refusing to continue"
      fi
    done
  done
}

# Resume preflight: every object a pending step will replace or remove is still the captured or journal-owned one.
resume_preflight() {
  local u unit problems="" cur
  for u in $UNITS; do
    unit="genealogy-archive-$u.service"
    if [ "$(captured "$u" old | cut -d: -f1)" = known ] && ! step_done "remove-old-$u"; then
      if [ -L "$OLD_DIR/$unit" ]; then problems="$problems; $OLD_DIR/$unit became a link"
      elif [ -e "$OLD_DIR/$unit" ] && [ "$(sha "$OLD_DIR/$unit")" != "$(captured "$u" old_backup_sha256)" ]; then
        problems="$problems; $OLD_DIR/$unit changed since it was captured"
      fi
    fi
    if [ "$(captured "$u" old | cut -d: -f1)" = known ] && step_done "remove-old-$u" && { [ -e "$OLD_DIR/$unit" ] || [ -L "$OLD_DIR/$unit" ]; }; then
      problems="$problems; $OLD_DIR/$unit appeared after the installer removed it (administrator object)"
    fi
    problems="$problems$(unsupported_runtime "$u")"
    if ! step_done "vendor-$u"; then
      if [ -L "$VENDOR_DIR/$unit" ]; then problems="$problems; $VENDOR_DIR/$unit is a link"
      elif [ -e "$VENDOR_DIR/$unit" ]; then
        cur="$(sha "$VENDOR_DIR/$unit")"
        [ "$cur" = "$(captured "$u" new_sha256)" ] || [ "$cur" = "$(captured "$u" vendor_backup_sha256)" ]           || problems="$problems; $VENDOR_DIR/$unit is neither the captured nor the new version"
      elif [ "$(captured "$u" vendor)" != absent ]; then problems="$problems; $VENDOR_DIR/$unit was removed"
      fi
    fi
  done
  [ -z "$problems" ] || die "resume preflight found administrator changes since the interruption (nothing changed)${problems}"
}

retire() { # suffix
  local dest; dest="$JOURNAL.$1-$(date +%s)"
  mv "$JOURNAL" "$dest"; fsync_dir "$STATE_DIR"
  rm -f "$STATE_DIR"/backup-*.service; fsync_dir "$STATE_DIR"
}

# ---- rollback of an uncommitted unit-layout change -----------------------------------------------------------------
if [ "${1:-}" = "--rollback" ]; then
  [ -f "$JOURNAL" ] || die "no unit-layout journal at $JOURNAL; nothing to roll back"
  grep -qx COMMITTED "$JOURNAL" && die "the last unit-layout change is committed; nothing to roll back"
  validate_journal
  # Preflight: every object is the journal-owned artifact or the captured one; the effective unit is ours.
  problems=""
  for u in $UNITS; do
    unit="genealogy-archive-$u.service"
    v="$VENDOR_DIR/$unit"; o="$OLD_DIR/$unit"
    if [ -e "$v" ] || [ -L "$v" ]; then
      if [ -L "$v" ] || [ ! -f "$v" ]; then problems="$problems; $v is not a regular file"
      else
        s="$(sha "$v")"
        [ "$s" = "$(captured "$u" new_sha256)" ] || [ "$s" = "$(captured "$u" vendor_backup_sha256)" ] \
          || problems="$problems; $v is neither the installed nor the captured version (changed by an administrator?)"
      fi
    fi
    oc="$(captured "$u" old)"
    if [ -L "$o" ]; then
      [ "$oc" = mask ] && [ "$(readlink "$o")" = /dev/null ] || problems="$problems; $o is a link that was not captured"
    elif [ -e "$o" ]; then
      [ "${oc%%:*}" = known ] && [ "$(sha "$o")" = "$(captured "$u" old_backup_sha256)" ] || problems="$problems; $o is not the captured file"
    fi
    f="$(show "$u" FragmentPath)"; l="$(show "$u" LoadState)"
    case "$l" in masked|not-found) ;; *) [ "$f" = "$v" ] || [ "$f" = "$o" ] || problems="$problems; the effective $unit is $f, not a journal-owned file" ;; esac
  done
  [ -z "$problems" ] || die "rollback preflight found unexpected objects (nothing changed)${problems}"
  for u in $UNITS; do
    unit="genealogy-archive-$u.service"
    step_done "rb-stop-$u" || { [ "$(show "$u" ActiveState)" = active ] && svc "rb-stop-$u" stop "$unit"; record_step "rb-stop-$u"; }
    step_done "rb-disable-$u" || { [ "$(show "$u" UnitFileState)" = enabled ] && svc "rb-disable-$u" disable "$unit"; record_step "rb-disable-$u"; }
    if ! step_done "rb-old-$u"; then
      if [ "$(captured "$u" old_backup_sha256)" != "" ] && [ ! -e "$OLD_DIR/$unit" ] && [ ! -L "$OLD_DIR/$unit" ]; then
        durable_install "$OLD_DIR/$unit" < "$STATE_DIR/backup-old-$u.service"
      fi
      record_step "rb-old-$u"
    fi
    if ! step_done "rb-vendor-$u"; then
      if [ "$(captured "$u" vendor)" = absent ]; then
        if [ -f "$VENDOR_DIR/$unit" ]; then
          [ "$(sha "$VENDOR_DIR/$unit")" = "$(captured "$u" new_sha256)" ] || die "$VENDOR_DIR/$unit changed during rollback"
          rm -f "$VENDOR_DIR/$unit"; fsync_dir "$VENDOR_DIR"
        fi
      elif [ "$(captured "$u" vendor_backup_sha256)" != "" ]; then
        durable_install "$VENDOR_DIR/$unit" < "$STATE_DIR/backup-vendor-$u.service"
      fi
      record_step "rb-vendor-$u"
    fi
  done
  step_done rb-reload || { svc rb-reload daemon-reload; record_step rb-reload; }
  bad=""
  for u in $UNITS; do
    step_done "rb-restore-$u" || { reapply "$u" "rb-restore-$u"; record_step "rb-restore-$u"; }
    d="$(differences "$u" "$(captured "$u" FragmentPath)" rollback)"; [ -z "$d" ] || bad="$bad$d"
  done
  [ -z "$bad" ] || die "rollback did not restore the captured state exactly${bad} (journal kept at $JOURNAL; re-run --rollback after correcting)"
  durable_append ROLLED-BACK
  retire rolled-back
  echo "Unit-layout change rolled back; the captured unit layout and state are restored (the application JAR is not rolled back)."
  exit 0
fi

JAR="${1:?usage: install.sh <genealogy-archive.jar> [java-executable] | --rollback}"
JAVA="${2:-$(command -v java || true)}"
[ -f "$JAR" ] || { echo "Jar not found: $JAR" >&2; exit 1; }
[ -n "$JAVA" ] && [ -x "$JAVA" ] || { echo "Java 21+ not found; pass its path as the second argument." >&2; exit 1; }
case "$JAVA" in *'|'*|*'&'*|*'\'*) die "unsupported characters in the Java path $JAVA" ;; esac

# ---- 1. inspection (no change before this completes) ----------------------------------------------------------------
resume=false
if [ -f "$JOURNAL" ] && ! grep -qx COMMITTED "$JOURNAL"; then
  resume=true
  echo "Resuming an interrupted unit-layout change (journal $JOURNAL)."
  validate_journal
  [ "$(sed -n 's/^JAVA=//p' "$JOURNAL")" = "$JAVA" ] || die "the interrupted change used another Java path; resume with it or --rollback"
  resume_preflight
fi
if [ "$resume" = false ]; then
  problems=""
  for u in $UNITS; do
    o="$(classify "$OLD_DIR/genealogy-archive-$u.service" "$u")"
    v="$(classify "$VENDOR_DIR/genealogy-archive-$u.service" "$u")"
    [ "${o%%:*}" = unknown ] && problems="$problems; $OLD_DIR/genealogy-archive-$u.service: ${o#unknown:}"
    [ "${v%%:*}" = unknown ] && problems="$problems; $VENDOR_DIR/genealogy-archive-$u.service: ${v#unknown:}"
    [ "$v" = mask ] && problems="$problems; $VENDOR_DIR/genealogy-archive-$u.service is a mask link in the vendor directory"
    problems="$problems$(unsupported "$u")"
  done
  [ -z "$problems" ] || die "unsupported or unidentified unit configuration (nothing changed)${problems}"
  # ---- 2. capture: backups durable first, then the journal published atomically and durably ------------------------
  rm -f "$STATE_DIR"/backup-*.service
  tmp="$JOURNAL.tmp"
  {
    echo "$FORMAT"
    echo "# Genealogy Archive System unit-layout change, $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "JAVA=$JAVA"
    for u in $UNITS; do
      unit="genealogy-archive-$u.service"
      for p in UnitFileState ActiveState Restart FragmentPath LoadState; do
        echo "CAPTURED $u $p=$(show "$u" "$p")"
      done
      echo "CAPTURED $u dropins=$(dropins "$u")"
      echo "CAPTURED $u links=$(links "$u")"
      echo "CAPTURED $u old=$(classify "$OLD_DIR/$unit" "$u")"
      echo "CAPTURED $u vendor=$(classify "$VENDOR_DIR/$unit" "$u")"
      echo "CAPTURED $u new_sha256=$(render "$HERE/$unit" "$JAVA" | sha256sum | cut -d' ' -f1)"
      if [ -f "$OLD_DIR/$unit" ] && [ ! -L "$OLD_DIR/$unit" ]; then
        cp -p "$OLD_DIR/$unit" "$STATE_DIR/backup-old-$u.service"; sync "$STATE_DIR/backup-old-$u.service"
        echo "CAPTURED $u old_backup_sha256=$(sha "$STATE_DIR/backup-old-$u.service")"
      fi
      if [ -f "$VENDOR_DIR/$unit" ] && [ ! -L "$VENDOR_DIR/$unit" ]; then
        cp -p "$VENDOR_DIR/$unit" "$STATE_DIR/backup-vendor-$u.service"; sync "$STATE_DIR/backup-vendor-$u.service"
        echo "CAPTURED $u vendor_backup_sha256=$(sha "$STATE_DIR/backup-vendor-$u.service")"
      fi
    done
    echo "CAPTURE-COMPLETE"
  } > "$tmp"
  fsync_dir "$STATE_DIR"
  sync "$tmp"
  mv "$tmp" "$JOURNAL"
  fsync_dir "$STATE_DIR"
  interrupt_point capture
fi

# ---- 3. application files (idempotent; OUTSIDE the journaled unit-layout transaction) -------------------------------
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

# ---- 4. unit-layout transition (journaled steps; compare before every write) -----------------------------------------
for u in $UNITS; do
  unit="genealogy-archive-$u.service"
  old="$(captured "$u" old)"
  if [ "${old%%:*}" = known ]; then
    if ! step_done "stop-$u"; then
      if [ "$(show "$u" ActiveState)" = active ]; then
        [ "$(show "$u" FragmentPath)" = "$OLD_DIR/$unit" ] || die "the active $unit is not the captured application unit; nothing more changed"
        svc "stop-$u" stop "$unit"
      fi
      record_step "stop-$u"
    fi
    if ! step_done "disable-$u"; then
      [ "$(show "$u" UnitFileState)" = enabled ] && svc "disable-$u" disable "$unit"
      [ -z "$(links "$u")" ] || die "$unit still has enablement links after disable: $(links "$u")"
      record_step "disable-$u"
    fi
    if ! step_done "remove-old-$u"; then
      if [ -L "$OLD_DIR/$unit" ]; then
        die "$OLD_DIR/$unit became a link since it was inspected; nothing more changed (resume after inspection, or --rollback)"
      elif [ -e "$OLD_DIR/$unit" ]; then
        [ "$(sha "$OLD_DIR/$unit")" = "$(captured "$u" old_backup_sha256)" ] \
          || die "$OLD_DIR/$unit changed since it was inspected; nothing more changed (resume after inspection, or --rollback)"
        rm -f "$OLD_DIR/$unit"; fsync_dir "$OLD_DIR"
      fi
      record_step "remove-old-$u"
    fi
  fi
  if ! step_done "vendor-$u"; then
    install -d -m 0755 "$VENDOR_DIR"
    if [ -L "$VENDOR_DIR/$unit" ]; then
      die "$VENDOR_DIR/$unit is a link (not captured); nothing more changed"
    elif [ -e "$VENDOR_DIR/$unit" ]; then
      cur="$(sha "$VENDOR_DIR/$unit")"
      [ "$cur" = "$(captured "$u" new_sha256)" ] || [ "$cur" = "$(captured "$u" vendor_backup_sha256)" ] \
        || die "$VENDOR_DIR/$unit is neither the captured nor the new version (administrator change); nothing more changed"
    elif [ "$(captured "$u" vendor)" != absent ]; then
      die "$VENDOR_DIR/$unit was removed since it was inspected; nothing more changed"
    fi
    render "$HERE/$unit" "$JAVA" | durable_install "$VENDOR_DIR/$unit"
    [ "$(sha "$VENDOR_DIR/$unit")" = "$(captured "$u" new_sha256)" ] || die "$VENDOR_DIR/$unit does not read back as the new version"
    record_step "vendor-$u"
  fi
done
step_done reload || { svc reload daemon-reload; record_step reload; }

# ---- 5. verification of the effective units, then exact restoration of the captured state -----------------------------
for u in $UNITS; do
  unit="genealogy-archive-$u.service"
  if [ -L "$OLD_DIR/$unit" ]; then
    [ "$(show "$u" LoadState)" = masked ] || die "$unit: the mask in $OLD_DIR is not in force after daemon-reload"
    echo "Preserved existing mask: $OLD_DIR/$unit -> /dev/null (administrator or maintenance)."
  else
    [ "$(show "$u" FragmentPath)" = "$VENDOR_DIR/$unit" ] || die "$unit: effective fragment is $(show "$u" FragmentPath), not $VENDOR_DIR/$unit"
  fi
  [ "$(stat -c '%U:%G:%a:%F' "$VENDOR_DIR/$unit")" = "root:root:644:regular file" ] || die "$VENDOR_DIR/$unit owner, mode or type is wrong"
  [ "$(sha "$VENDOR_DIR/$unit")" = "$(captured "$u" new_sha256)" ] || die "$VENDOR_DIR/$unit is not the installed version (changed by an administrator?); journal kept at $JOURNAL"
  systemd-analyze verify "$VENDOR_DIR/$unit"
done
bad=""
for u in $UNITS; do
  if ! step_done "restore-$u"; then
    reapply "$u" "restore-$u"
    record_step "restore-$u"
  fi
  d="$(differences "$u" "$VENDOR_DIR/genealogy-archive-$u.service" install)"; [ -z "$d" ] || bad="$bad$d"
done
[ -z "$bad" ] || die "the captured state is not exactly back${bad}; journal kept at $JOURNAL"
durable_append COMMITTED
retire committed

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
