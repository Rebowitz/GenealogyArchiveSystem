#!/usr/bin/env bash
# CANDIDATE host actions of offline maintenance for an installation made by deploy/linux/install.sh (Gate C increment C13).
#
# DEVELOPMENT ONLY. A test resource: not installed, not packaged, not referred to by the installer. CI runs it on its
# disposable machine. Using it for an installation is an activation step and needs the owner's decision.
#
#   maintenance-host.sh provision-fence   creates the installation fence, if there is none
#   maintenance-host.sh freeze            no service or command of the application can start, also after a restart (M-2)
#   maintenance-host.sh observe-frozen    changes nothing; refuses unless the freeze is in force and no process is left
#   maintenance-host.sh unfreeze          restores exactly what freeze found (X-3 d)
#
# Every action can be repeated after an interruption, and reports success only for what it then observes. It neither touches the
# database nor shows that processes elsewhere have ended.
set -euo pipefail

APP_USER=genealogy-archive
JAR=/opt/genealogy-archive/genealogy-archive.jar
ETC=/etc/genealogy-archive
FENCE=$ETC/fence/installation.fence
FOUND=$ETC/maintenance-units      # the units that were enabled; exists only while frozen
UNITS="genealogy-archive-web genealogy-archive-worker"
refuse() { echo "Refused: $*" >&2; exit 1; }

[ "$(id -u)" = 0 ] || refuse "run as root"
id -u "$APP_USER" >/dev/null 2>&1 && [ -d "$ETC" ] || refuse "there is no installation"

provision_fence() {
  install -d -m 0750 -o root -g "$APP_USER" "$ETC/fence"
  # An existing fence is never replaced: a process could hold the old one.
  if [ ! -e "$FENCE" ]; then
    [ ! -e "$FENCE.anchor" ] || refuse "the fence is gone but its anchor exists"
    (umask 077; set -o noclobber; : > "$FENCE")
  fi
  chown "root:$APP_USER" "$FENCE"
  chmod 0640 "$FENCE"
  [ -e "$FENCE.anchor" ] || ln "$FENCE" "$FENCE.anchor"
  [ "$FENCE" -ef "$FENCE.anchor" ] || refuse "the fence and its anchor are different files"
  echo "fence $FENCE"
}

freeze() {
  local unit enabled=""
  if [ ! -e "$FOUND" ]; then
    for unit in $UNITS; do
      [ "$(systemctl show -p LoadState --value "$unit")" = loaded ] || refuse "$unit is not installed"
      if [ "$(systemctl is-enabled "$unit" || true)" = enabled ]; then enabled="$enabled $unit"; fi
    done
    [ -f "$JAR" ] || refuse "$JAR is missing"
    printf '%s\n' "$enabled" > "$FOUND.new"
    chmod 0600 "$FOUND.new"
    sync "$FOUND.new"
    mv "$FOUND.new" "$FOUND"
  fi
  for unit in $UNITS; do
    # Masking is not possible for a unit file in /etc. Without this, a manual start would try and restart in vain.
    install -d -m 0755 "/etc/systemd/system/$unit.service.d"
    printf '[Unit]\nAssertPathExists=%s\n[Service]\nRestart=no\n' "$JAR" > "/etc/systemd/system/$unit.service.d/maintenance.conf"
  done
  if [ -e "$JAR" ]; then
    [ ! -e "$JAR.frozen" ] || refuse "both $JAR and $JAR.frozen exist"
    mv "$JAR" "$JAR.frozen"
  fi
  systemctl daemon-reload
  # shellcheck disable=SC2086
  systemctl disable $UNITS 2>/dev/null
  # shellcheck disable=SC2086
  systemctl stop $UNITS
  observe_frozen
}

observe_frozen() {
  local unit
  [ -e "$FOUND" ] || refuse "nothing is recorded as frozen"
  for unit in $UNITS; do
    [ -f "/etc/systemd/system/$unit.service.d/maintenance.conf" ] || refuse "$unit can be started"
    [ "$(systemctl show -p MainPID --value "$unit")" = 0 ] || refuse "$unit still has a process"
    [ "$(systemctl is-enabled "$unit" || true)" = disabled ] || refuse "$unit is still enabled"
  done
  [ ! -e "$JAR" ] && [ -f "$JAR.frozen" ] || refuse "the application is still in place"
  # The service account runs nothing else (deploy/linux/install.sh), however it was started.
  if pgrep -u "$APP_USER" >/dev/null; then refuse "processes of $APP_USER are running: $(pgrep -u "$APP_USER" | tr '\n' ' ')"; fi
  echo "frozen: services stopped and disabled, application moved aside, no process of $APP_USER"
}

unfreeze() {
  local unit enabled
  [ -e "$FOUND" ] || { [ -f "$JAR" ] && [ ! -e "$JAR.frozen" ] || refuse "nothing is recorded as frozen, but the application is not in place"; echo "not frozen"; return; }
  enabled="$(cat "$FOUND")"
  if [ -e "$JAR.frozen" ]; then
    [ ! -e "$JAR" ] || refuse "both $JAR and $JAR.frozen exist"
    mv "$JAR.frozen" "$JAR"
  fi
  [ -f "$JAR" ] || refuse "$JAR is missing"
  for unit in $UNITS; do
    rm -f "/etc/systemd/system/$unit.service.d/maintenance.conf"
    rmdir --ignore-fail-on-non-empty "/etc/systemd/system/$unit.service.d" 2>/dev/null || true
  done
  systemctl daemon-reload
  for unit in $enabled; do
    systemctl enable "$unit" 2>/dev/null
    [ "$(systemctl is-enabled "$unit")" = enabled ] || refuse "$unit could not be enabled"
  done
  rm "$FOUND"
  echo "unfrozen: enabled as before:${enabled:- none}"
}

case "${1:-}" in
  provision-fence) provision_fence ;;
  freeze) freeze ;;
  observe-frozen) observe_frozen ;;
  unfreeze) unfreeze ;;
  *) refuse "usage: maintenance-host.sh provision-fence | freeze | observe-frozen | unfreeze" ;;
esac
