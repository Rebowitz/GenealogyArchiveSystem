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
#   maintenance-host.sh observe-targets APPLICATION CONFIG
#                                         changes nothing; refuses unless the units, as systemd would start them now, run this
#                                         application with this configuration. Given these two, every other action checks it first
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

# The actions below concern fixed units and paths. That they are those of the maintained installation is asked of systemd.
observe_targets() {
  local unit start command java path
  [ "$1" = "$JAR" ] || refuse "the application $1 is not the one of this host's units, $JAR"
  [ "$2" = "$ETC/installation.yml" ] || refuse "the configuration $2 is not the one of this host's units"
  for path in "$JAR" "$2" "$FENCE"; do
    [ "$(realpath -m "$path")" = "$path" ] || refuse "$path is reached through a link"
  done
  for unit in $UNITS; do
    [ "$(systemctl show -p LoadState --value "$unit")" = loaded ] || refuse "$unit is not installed"
    start="$(systemctl show -p ExecStart --value "$unit")"
    [ "$(grep -o 'argv\[\]=' <<<"$start" | wc -l)" = 1 ] || refuse "$unit does not start exactly one command"
    case "$unit" in *-web) command=serve ;; *) command=worker ;; esac
    # The complete command: an earlier class or -jar would be what runs.
    java="${start#*path=}"
    java="${java%% ;*}"
    case "$start" in *"argv[]=$java -jar $JAR $command ;"*) ;; *) refuse "$unit does not run $JAR: $start" ;; esac
    case " $(systemctl show -p Environment --value "$unit") " in
      *" GAS_CONFIG=$ETC/installation.yml "*) ;; *) refuse "$unit has another configuration" ;; esac
    [ "$(systemctl show -p User --value "$unit")" = "$APP_USER" ] || refuse "$unit runs as another account"
  done
  echo "the units run $JAR with $ETC/installation.yml"
}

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

if [ $# -gt 1 ]; then
  [ $# = 3 ] || refuse "an application and a configuration belong together"
  observe_targets "$2" "$3" >/dev/null
fi
case "${1:-}" in
  observe-targets) [ $# = 3 ] || refuse "observe-targets needs an application and a configuration"; observe_targets "$2" "$3" ;;
  provision-fence) provision_fence ;;
  freeze) freeze ;;
  observe-frozen) observe_frozen ;;
  unfreeze) unfreeze ;;
  *) refuse "usage: maintenance-host.sh provision-fence | freeze | observe-frozen | unfreeze | observe-targets" ;;
esac
