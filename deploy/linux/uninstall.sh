#!/usr/bin/env bash
# Stops and removes the Genealogy Archive System systemd services. Run as root.
# Leaves /etc/genealogy-archive (configuration), logs, the database and all Storage Volumes untouched.
#
# FEASIBILITY BRANCH (D4-40 FP-04, D-3): removes only unit files positively identified as application versions (in the
# vendor directory /usr/local/lib/systemd/system, or in the former /etc/systemd/system layout). An administrator drop-in
# directory, a mask, or an unidentified unit file is never deleted: the uninstaller refuses before changing anything
# when it finds an unidentified unit file, and reports masks and drop-ins it leaves in place.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run as root (sudo)." >&2; exit 1; }
HERE="$(cd "$(dirname "$0")" && pwd)"
APP_DIR=/opt/genealogy-archive
STATE_DIR=/var/lib/genealogy-archive-installer
[ -f "$STATE_DIR/unit-layout.journal" ] && ! grep -qx COMMITTED "$STATE_DIR/unit-layout.journal" \
  && { echo "REFUSED: an unit-layout change is in progress ($STATE_DIR/unit-layout.journal); resume install.sh or --rollback first" >&2; exit 2; }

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

remove=()
for u in web worker; do
  for d in /usr/local/lib/systemd/system /etc/systemd/system; do
    f="$d/genealogy-archive-$u.service"
    if [ -L "$f" ]; then
      echo "Leaving in place: $f -> $(readlink "$f") (mask or administrator link)"
    elif [ -e "$f" ]; then
      known "$f" "$u" || { echo "REFUSED: $f is not a positively identified application unit; nothing changed" >&2; exit 2; }
      remove+=("$f")
    fi
  done
  [ -d "/etc/systemd/system/genealogy-archive-$u.service.d" ] && echo "Leaving in place: administrator drop-ins /etc/systemd/system/genealogy-archive-$u.service.d"
done
for u in web worker; do
  systemctl disable --now "genealogy-archive-${u}" 2>/dev/null || true
done
for f in "${remove[@]}"; do
  rm -f "$f"
done
systemctl daemon-reload
echo "Services removed. Configuration, logs, database and Storage Volumes were not touched."
