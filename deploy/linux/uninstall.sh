#!/usr/bin/env bash
# Stops and removes the Genealogy Archive System systemd services. Run as root.
# Leaves /etc/genealogy-archive (configuration), logs, the database and all Storage Volumes untouched.
#
# FEASIBILITY BRANCH (D4-40 FP-04, D4-41 CP-03, D-3): serialized with install.sh (exclusive lock); refuses while an
# unit-layout change is in progress. Preflight before any change: only supported exact states (UnitFileState enabled,
# disabled, masked or not installed; ActiveState active or inactive; no runtime, control or other-precedence unit or
# drop-in); every unit file at /usr/local/lib/systemd/system or /etc/systemd/system is either a positively identified
# application version (byte-identical to a known template, root:root 0644 regular file) or an /etc mask. An
# administrator link, an unidentified file, or an effective unit that is not one of the identified application files is
# REFUSED with nothing changed. A unit is stopped and disabled only when its EFFECTIVE fragment is an identified
# application file; a masked unit is never stopped or disabled (and must already be inactive). A failed stop, disable or
# daemon-reload stops the run before any file is removed. Each identified file is re-verified (digest) immediately
# before removal. Masks and drop-ins are left in place and reported.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run as root (sudo)." >&2; exit 1; }
HERE="$(cd "$(dirname "$0")" && pwd)"
APP_DIR=/opt/genealogy-archive
STATE_DIR=/var/lib/genealogy-archive-installer
VENDOR_DIR=/usr/local/lib/systemd/system
OLD_DIR=/etc/systemd/system
die() { echo "REFUSED: $*" >&2; exit 2; }

install -d -m 0700 -o root -g root "$STATE_DIR"
exec 9>"$STATE_DIR/lock"
flock -n 9 || die "another install.sh or uninstall.sh run holds $STATE_DIR/lock"
[ -f "$STATE_DIR/unit-layout.journal" ] && ! grep -qx COMMITTED "$STATE_DIR/unit-layout.journal" \
  && die "an unit-layout change is in progress ($STATE_DIR/unit-layout.journal); resume install.sh or --rollback first"

render() { sed -e "s|@JAVA@|$2|g" -e "s|@APP_DIR@|${APP_DIR}|g" "$1"; }
known() { # file unit
  local java t
  [ -f "$1" ] && [ ! -L "$1" ] && [ "$(stat -c '%U:%G:%a' "$1")" = "root:root:644" ] || return 1
  java="$(sed -n "s|^ExecStart=\(.*\) -jar ${APP_DIR}/genealogy-archive.jar .*$|\1|p" "$1" | head -1)"
  [ -n "$java" ] || return 1
  for t in "$HERE"/known-units/genealogy-archive-"$2".service.*; do
    render "$t" "$java" | cmp -s - "$1" && return 0
  done
  return 1
}
show() { systemctl show -p "$2" --value "genealogy-archive-$1.service" 2>/dev/null || true; }
sha() { sha256sum "$1" | cut -d' ' -f1; }

problems=""
declare -A digest=()
declare -A stop_unit=()
for u in web worker; do
  unit="genealogy-archive-$u.service"
  st="$(show "$u" UnitFileState)"; ac="$(show "$u" ActiveState)"; ld="$(show "$u" LoadState)"; fr="$(show "$u" FragmentPath)"
  case "$st" in enabled|disabled|masked|"") ;; *) problems="$problems; $unit UnitFileState '$st' is not supported" ;; esac
  case "$ac" in active|inactive) ;; *) problems="$problems; $unit ActiveState '$ac' is not supported" ;; esac
  for p in /run/systemd/system/$unit /run/systemd/system/$unit.d /run/systemd/transient/$unit /etc/systemd/system.control/$unit \
           /etc/systemd/system.control/$unit.d /run/systemd/system.control/$unit /run/systemd/system.control/$unit.d; do
    if [ -e "$p" ] || [ -L "$p" ]; then problems="$problems; $p exists (runtime or control configuration is not supported)"; fi
  done
  for d in "$VENDOR_DIR" "$OLD_DIR"; do
    f="$d/$unit"
    if [ -L "$f" ]; then
      if [ "$d" = "$OLD_DIR" ] && [ "$(readlink "$f")" = /dev/null ]; then
        echo "Leaving in place: mask $f -> /dev/null"
      else
        problems="$problems; $f is a link to $(readlink "$f") (administrator link; not removed, unit not touched)"
      fi
    elif [ -e "$f" ]; then
      if known "$f" "$u"; then digest["$f"]="$(sha "$f")"; else problems="$problems; $f is not a positively identified application unit"; fi
    fi
  done
  if [ "$ld" = masked ]; then
    [ "$ac" = inactive ] || problems="$problems; $unit is masked but $ac (administrator-controlled state; not stopped)"
  elif [ "$ld" = loaded ]; then
    if [ -n "${digest[$fr]:-}" ]; then stop_unit["$u"]=1
    else problems="$problems; the effective $unit is $fr, not an identified application file (not stopped or disabled)"; fi
  fi
  [ -d "$OLD_DIR/$unit.d" ] && echo "Leaving in place: administrator drop-ins $OLD_DIR/$unit.d"
done
[ -z "$problems" ] || die "nothing changed${problems}"

for u in web worker; do
  [ -n "${stop_unit[$u]:-}" ] || continue
  unit="genealogy-archive-$u.service"
  if [ "$(show "$u" ActiveState)" = active ]; then systemctl stop "$unit" || die "systemctl stop $unit failed; no file removed"; fi
  if [ "$(show "$u" UnitFileState)" = enabled ]; then systemctl disable "$unit" >/dev/null 2>&1 || die "systemctl disable $unit failed; no file removed"; fi
  [ "$(show "$u" ActiveState)" = inactive ] || die "$unit is $(show "$u" ActiveState) after stop; no file removed"
done
for f in "${!digest[@]}"; do
  [ -f "$f" ] && [ ! -L "$f" ] && [ "$(sha "$f")" = "${digest[$f]}" ] || die "$f changed during uninstall; it and any remaining files are left in place"
  rm -f "$f"
  sync "$(dirname "$f")" 2>/dev/null || true
done
systemctl daemon-reload || die "systemctl daemon-reload failed after removing the unit files"
echo "Services removed. Configuration, logs, database and Storage Volumes were not touched."
