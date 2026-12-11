#!/usr/bin/env bash
# TEST-ONLY (D4-39 CW-10; D4-40 FP-09, GB-IR-10, owner approval D-7). Verified bootstrap of the PINNED Maven wrapper
# distribution before any Gate B build step uses it.
#
# Trust rule: the wrapper never obtains or reuses a distribution by itself here. This script
#   1. requires the project's .mvn/wrapper/maven-wrapper.properties to name exactly the APPROVED distribution URL and
#      SHA-256 below (Maven 3.9.11; the same pins as the repository and both AU-6 legacy commits) -- otherwise it
#      refuses (no other version, URL, mirror or checksum is ever used);
#   2. takes the archive from the distribution-only cache directory ($GAS_MAVEN_DIST_CACHE, restored by the pinned
#      official actions/cache) when present, or downloads it from the approved URL (bounded: 3 attempts), and in both
#      cases copies it to a private temporary file and verifies its SHA-256 BEFORE extraction; a cache hit with any
#      other digest (corrupt, partial, wrong version) is reported, removed, and replaced only through the verified
#      download path -- or, when downloads are disabled, the bootstrap fails closed;
#   3. extracts the verified private copy into a fresh directory and installs it at the exact location the wrapper
#      computes under a FRESH $MAVEN_USER_HOME (the caller provides an empty one; a pre-existing installation there is
#      refused, so a previously extracted directory can never be reused without verification);
#   4. runs the wrapper once (verbose) and requires both that it used that installation ("found existing MAVEN_HOME")
#      and that it reports Apache Maven 3.9.11; only then is the distribution "ready".
# Failure classes are printed exactly: HTTP-429, HTTP-<status>, TRANSPORT (curl exit), CHECKSUM, EXTRACTION, EXECUTABLE,
# CONFIGURATION, NO-VERIFIED-ARCHIVE (download disabled). Only the distribution bootstrap is retried, never a build, test or safety assertion.
#
# Usage:
#   bootstrap-maven.sh <project-directory>      verified bootstrap (env: MAVEN_USER_HOME required, fresh;
#                                               GAS_MAVEN_DIST_CACHE optional; GAS_MAVEN_NO_DOWNLOAD=1 forbids the
#                                               download path (self-test); GAS_MAVEN_RESULT_FILE receives
#                                               "downloaded=true|false" and "source=cache|download")
#   bootstrap-maven.sh --cache-key              prints "key=<cache key>" (OS, archive format, version, SHA-256, URL)
set -uo pipefail

APPROVED_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip"
APPROVED_SHA256="0d7125e8c91097b36edb990ea5934e6c68b4440eef4ea96510a0f6815e7eeadb"
APPROVED_VERSION="3.9.11"
ARCHIVE_NAME="apache-maven-3.9.11-bin.zip"
DIST_DIR_NAME="apache-maven-3.9.11"

sha256_of() { sha256sum "$1" | cut -d' ' -f1; }
HERE="$(cd "$(dirname "$0")" && pwd)"
# D4-43 CP-02 (D4-42-IR-01): Windows runners extract with the job's own JDK (gateb/ci/SafeUnzip.java), never with an
# external unzip, whether or not one is installed. There is no fallback to another tool. Linux keeps unzip unchanged.
WINDOWS=false
case "$(uname -s)" in MINGW* | MSYS* | CYGWIN*) WINDOWS=true ;; esac
winpath() { if [ "$WINDOWS" = true ]; then cygpath -w "$1"; else printf %s "$1"; fi; }

if [ "${1:-}" = "--cache-key" ]; then
  url_digest="$(printf %s "$APPROVED_URL" | sha256sum | cut -c1-16)"
  echo "key=gas-gateb-maven-dist-v1-${RUNNER_OS:-$(uname -s)}-zip-${APPROVED_VERSION}-sha256-${APPROVED_SHA256}-url-${url_digest}"
  exit 0
fi

fail() { # class, message
  echo "::error title=Maven bootstrap ($1)::$2"
  echo "bootstrap-maven: RESULT class=$1 ready=false"
  exit 1
}

dir="${1:?project directory}"
cd "$dir" || fail CONFIGURATION "no directory $dir"
props=.mvn/wrapper/maven-wrapper.properties
[ -f "$props" ] || fail CONFIGURATION "no $props in $dir"
url="$(sed -n 's/^distributionUrl=//p' "$props" | tr -d '\r[:space:]')"
sum="$(sed -n 's/^distributionSha256Sum=//p' "$props" | tr -d '\r[:space:]')"
echo "bootstrap-maven: $dir distributionUrl=$url distributionSha256Sum=${sum:-<none>} mvnw_sha256=$(sha256_of ./mvnw 2>/dev/null || echo none)"
[ "$url" = "$APPROVED_URL" ] || fail CONFIGURATION "distributionUrl $url is not the approved $APPROVED_URL (refused; no other distribution is used)"
[ "$sum" = "$APPROVED_SHA256" ] || fail CONFIGURATION "distributionSha256Sum ${sum:-<none>} is not the approved $APPROVED_SHA256 (refused)"
[ -n "${MAVEN_USER_HOME:-}" ] || fail CONFIGURATION "MAVEN_USER_HOME must name a fresh directory for this bootstrap"

# The wrapper's installation directory: ${MAVEN_USER_HOME}/wrapper/dists/<name>/<hash of the URL>, where the hash is
# the wrapper's own (Java String.hashCode, unsigned, hex). Step 4 confirms the wrapper agrees.
hash_string() {
  local str="$1" h=0 i c
  for ((i = 0; i < ${#str}; i++)); do
    c=$(LC_CTYPE=C printf %d "'${str:i:1}")
    h=$(((h * 31 + c) % 4294967296))
  done
  printf %x "$h"
}
maven_home="${MAVEN_USER_HOME}/wrapper/dists/${DIST_DIR_NAME}/$(hash_string "$APPROVED_URL")"
[ ! -e "${MAVEN_USER_HOME}/wrapper/dists/${DIST_DIR_NAME}" ] \
  || fail CONFIGURATION "MAVEN_USER_HOME already holds a $DIST_DIR_NAME installation ($maven_home); a fresh one is required"

private="$(mktemp -d)" || fail CONFIGURATION "cannot create a private directory"
trap 'rm -rf -- "$private"' EXIT
copy="$private/$ARCHIVE_NAME"
source=""

# --- 2. obtain verified archive bytes ---------------------------------------------------------------------------------
cache="${GAS_MAVEN_DIST_CACHE:-}"
if [ -n "$cache" ] && [ -e "$cache/$ARCHIVE_NAME" ]; then
  if cp -- "$cache/$ARCHIVE_NAME" "$copy" 2>/dev/null && [ "$(sha256_of "$copy")" = "$APPROVED_SHA256" ]; then
    source=cache
    echo "::notice title=Maven bootstrap::cache hit verified (SHA-256 $APPROVED_SHA256) before extraction"
  else
    got="$( [ -f "$copy" ] && sha256_of "$copy" || echo unreadable)"
    echo "::warning title=Maven bootstrap (CHECKSUM)::cached archive REJECTED: SHA-256 $got is not $APPROVED_SHA256 (corrupt, partial or wrong); removed; verified download path only"
    rm -f -- "$copy" "$cache/$ARCHIVE_NAME"
  fi
elif [ -n "$cache" ]; then
  echo "bootstrap-maven: cache miss ($cache/$ARCHIVE_NAME absent)"
fi

if [ -z "$source" ]; then
  [ "${GAS_MAVEN_NO_DOWNLOAD:-}" = "1" ] && fail NO-VERIFIED-ARCHIVE "no verified cached archive and downloads are disabled (GAS_MAVEN_NO_DOWNLOAD=1): fail closed"
  class=""
  for attempt in 1 2 3; do
    start=$(date +%s)
    rm -f -- "$copy"
    out="$(curl -sS -L --max-time 300 --connect-timeout 30 -o "$copy" -w 'http=%{http_code} final=%{url_effective} ip=%{remote_ip} bytes=%{size_download}' "$APPROVED_URL" 2>&1)"
    rc=$?
    http="$(printf %s "$out" | sed -n 's/.*http=\([0-9]*\).*/\1/p' | tail -1)"
    if [ "$rc" -ne 0 ]; then
      class="TRANSPORT"; detail="curl exit $rc; $out"
    elif [ "$http" = "429" ]; then
      class="HTTP-429"; detail="$out"
    elif [ "$http" != "200" ]; then
      class="HTTP-${http:-unknown}"; detail="$out"
    elif [ "$(sha256_of "$copy")" != "$APPROVED_SHA256" ]; then
      class="CHECKSUM"; detail="downloaded SHA-256 $(sha256_of "$copy") is not $APPROVED_SHA256; $out"
    else
      source=download
      echo "::notice title=Maven bootstrap::download verified on attempt $attempt ($(( $(date +%s) - start )) s; $out)"
      break
    fi
    echo "::warning title=Maven bootstrap attempt $attempt failed ($class)::$(printf %s "$detail" | tr '\n' ' ' | cut -c1-400) ($(( $(date +%s) - start )) s)"
    [ "$attempt" -lt 3 ] && sleep $(( attempt * 30 ))
  done
  [ -n "$source" ] || fail "$class" "the approved distribution could not be obtained and verified in 3 attempts: $APPROVED_URL"
  if [ -n "$cache" ]; then
    mkdir -p -- "$cache" && cp -- "$copy" "$cache/$ARCHIVE_NAME.part" && mv -f -- "$cache/$ARCHIVE_NAME.part" "$cache/$ARCHIVE_NAME" \
      && [ "$(sha256_of "$cache/$ARCHIVE_NAME")" = "$APPROVED_SHA256" ] \
      || { rm -f -- "$cache/$ARCHIVE_NAME" "$cache/$ARCHIVE_NAME.part"; echo "::warning::verified archive not stored in the cache directory (cache only; bootstrap continues from the verified private copy)"; }
  fi
fi

# --- 3. extract the verified private copy into a fresh directory ------------------------------------------------------
[ "$(sha256_of "$copy")" = "$APPROVED_SHA256" ] || fail CHECKSUM "private copy changed before extraction"
if [ "$WINDOWS" = true ]; then
  # The extractor re-authenticates the exact bytes it reads (one read into memory) against the approved digest, admits
  # the archive structure before writing (safe names under the expected top directory, regular files and directories
  # only, unique exactly and case-insensitively, central and local headers agreeing), writes into a destination that
  # must not exist with CREATE_NEW, checks CRC and size, requires the distribution layout and writes a manifest of
  # every extracted file. Its JDK is the job's approved JDK (actions/setup-java, Temurin 21).
  [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] && [ -x "$JAVA_HOME/bin/javac" ] \
    || fail CONFIGURATION "JAVA_HOME must name the job's approved JDK (needed for extraction on Windows)"
  echo "bootstrap-maven: extractor JDK $("$JAVA_HOME/bin/java" -version 2>&1 | head -1) at $JAVA_HOME"
  "$JAVA_HOME/bin/javac" -d "$(winpath "$private/su")" "$(winpath "$HERE/SafeUnzip.java")" \
    || fail EXTRACTION "the extractor could not be compiled with the approved JDK"
  xout="$("$JAVA_HOME/bin/java" -cp "$(winpath "$private/su")" SafeUnzip extract "$(winpath "$copy")" "$APPROVED_SHA256" \
    "$(winpath "$private/x")" "$DIST_DIR_NAME" "$(winpath "$private/manifest.sha256")" bin/mvn bin/mvn.cmd boot lib conf/settings.xml 2>&1)"
  echo "$xout" | tail -n 3
  printf %s "$xout" | grep -q '^SAFE-UNZIP RESULT class=OK ' \
    || fail EXTRACTION "safe extraction of the verified archive refused: $(printf %s "$xout" | grep '^SAFE-UNZIP RESULT' | tail -1)"
else
  command -v unzip >/dev/null || fail EXTRACTION "unzip is not available (the approved archive is a .zip)"
  mkdir -p -- "$private/x" && unzip -q "$copy" -d "$private/x" || fail EXTRACTION "unzip of the verified archive failed"
fi
[ -f "$private/x/$DIST_DIR_NAME/bin/mvn" ] || fail EXTRACTION "the verified archive has no $DIST_DIR_NAME/bin/mvn"
mkdir -p -- "${maven_home%/*}" || fail EXTRACTION "cannot create ${maven_home%/*}"
printf %s\\n "$APPROVED_URL" >"$private/x/$DIST_DIR_NAME/mvnw.url"
mv -- "$private/x/$DIST_DIR_NAME" "$maven_home" || fail EXTRACTION "cannot install into $maven_home"
if [ "$WINDOWS" = true ]; then
  # The installed tree must be exactly the admitted archive's files before the wrapper runs any of them.
  vout="$("$JAVA_HOME/bin/java" -cp "$(winpath "$private/su")" SafeUnzip verify "$(winpath "$maven_home")" "$(winpath "$private/manifest.sha256")" 2>&1)"
  echo "$vout" | tail -n 1
  printf %s "$vout" | grep -q '^SAFE-UNZIP RESULT class=OK ' || fail EXTRACTION "the installed distribution does not match the admitted archive: $vout"
fi

# --- 4. the wrapper must use exactly this installation and report the approved version ---------------------------------
if ! out="$(MVNW_VERBOSE=true sh ./mvnw -B -ntp --version 2>&1)"; then
  echo "$out" | tail -n 20
  fail EXECUTABLE "the wrapper failed with the verified installation"
fi
echo "$out" | tail -n 8
printf %s "$out" | grep -qF "found existing MAVEN_HOME at $maven_home" \
  || fail EXECUTABLE "the wrapper did not use the verified installation $maven_home"
printf %s "$out" | grep -q "^Apache Maven ${APPROVED_VERSION//./\\.} " \
  || fail EXECUTABLE "the wrapper did not report Apache Maven $APPROVED_VERSION"
if [ -n "${GAS_MAVEN_RESULT_FILE:-}" ]; then
  { echo "downloaded=$([ "$source" = download ] && echo true || echo false)"; echo "source=$source"; } >>"$GAS_MAVEN_RESULT_FILE"
fi
echo "::notice title=Maven bootstrap::Apache Maven $APPROVED_VERSION ready from verified $source bytes (SHA-256 $APPROVED_SHA256) at $maven_home"
echo "bootstrap-maven: RESULT class=OK source=$source ready=true"
exit 0
