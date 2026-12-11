#!/usr/bin/env bash
# TEST-ONLY (D4-40 FP-09, GB-IR-10). Non-proof self-test of gateb/ci/bootstrap-maven.sh, run after the real bootstrap
# has placed the verified archive in the distribution cache directory. Downloads are disabled in every case
# (GAS_MAVEN_NO_DOWNLOAD=1), so a case can only pass through the cache path or a fail-closed refusal:
#   W  warm path: verified cached archive, fresh MAVEN_USER_HOME -> ready from "cache";
#   C  corrupt cached archive (one byte changed, same size)      -> CHECKSUM rejection, archive removed, fail closed;
#   P  partial cached archive (truncated)                        -> CHECKSUM rejection, fail closed, nothing installed;
#   M  missing cached archive                                    -> fail closed, nothing installed;
#   V  wrong pinned version/checksum in the wrapper properties   -> CONFIGURATION refusal, nothing installed;
#   R  a pre-existing (unverified) installation under MAVEN_USER_HOME -> CONFIGURATION refusal, its mvn never runs.
#   U  (Windows, D4-43 CP-02) a planted `unzip` first on PATH that would announce itself -> ready from "cache" and the
#      planted tool is never executed: the extraction does not use, and does not need, any external unzip.
#   S  (both OS, D4-43 CP-02) the inner extraction controls of gateb/ci/SafeUnzip.java on inert synthetic archives
#      (tampered, malformed, truncated, trailing data, traversal, absolute/drive/backslash/colon/reserved names,
#      duplicate, case collision, file/directory prefix, symlink and special members, reparse attribute, encryption,
#      unsupported method, local/central mismatch, incomplete layout, pre-existing destination) and on the approved
#      archive itself, plus installed-tree verification (substituted executable, extra file).
# Usage: bootstrap-maven-selftest.sh <verified-cache-directory>
set -uo pipefail
CACHE="${1:?verified cache directory}"
ARCHIVE=apache-maven-3.9.11-bin.zip
REPO="$(cd "$(dirname "$0")/../.." && pwd)"
BOOT="$REPO/gateb/ci/bootstrap-maven.sh"
[ -f "$CACHE/$ARCHIVE" ] || { echo "::error::self-test needs the verified archive in $CACHE"; exit 1; }
base="$(mktemp -d)"
trap 'rm -rf -- "$base"' EXIT
failures=0
n=0

project() { # a copy of the wrapper and its properties (optionally altered)
  local p="$base/project-$1"
  mkdir -p "$p/.mvn/wrapper" && cp "$REPO/mvnw" "$p/" && cp "$REPO/.mvn/wrapper/maven-wrapper.properties" "$p/.mvn/wrapper/"
  echo "$p"
}

run_case() { # id expect(OK|class) cache-dir project-dir user-home [PATH prefix]
  local id="$1" expect="$2" cache="$3" proj="$4" home="$5" prefix="${6:-}" out rc
  n=$((n + 1))
  out="$(cd "$proj" && PATH="${prefix:+$prefix:}$PATH" MAVEN_USER_HOME="$home" GAS_MAVEN_DIST_CACHE="$cache" GAS_MAVEN_NO_DOWNLOAD=1 bash "$BOOT" "$proj" 2>&1)"
  rc=$?
  local result; result="$(printf %s "$out" | grep '^bootstrap-maven: RESULT' | tail -1)"
  local installed=no
  [ -n "$(find "$home/wrapper/dists" -maxdepth 4 -name mvn -path '*/bin/*' 2>/dev/null | grep -v '/fake/' || true)" ] && installed=yes
  local ok=false
  if [ "$expect" = OK ]; then
    [ "$rc" -eq 0 ] && [ "$installed" = yes ] && printf %s "$result" | grep -q 'class=OK source=cache' && ok=true
  else
    [ "$rc" -ne 0 ] && printf %s "$result" | grep -q "class=$expect " && [ "$installed" = no ] && ok=true
  fi
  if [ "$ok" = true ]; then
    echo "SELFTEST $id PASS expect=$expect rc=$rc installed=$installed :: $result"
  else
    failures=$((failures + 1))
    echo "SELFTEST $id FAIL expect=$expect rc=$rc installed=$installed :: $result"
    printf %s "$out" | tail -n 15
  fi
  case "$id" in C|P) printf %s "$out" | grep -q 'cached archive REJECTED' || { failures=$((failures + 1)); echo "SELFTEST $id FAIL: no CHECKSUM rejection of the cached archive was reported"; } ;; esac
  printf %s "$out" | grep -q 'FAKE-MVN-EXECUTED' && { failures=$((failures + 1)); echo "SELFTEST $id FAIL: an unverified pre-existing mvn was executed"; }
  printf %s "$out" | grep -q 'FAKE-UNZIP-EXECUTED' && { failures=$((failures + 1)); echo "SELFTEST $id FAIL: an external unzip was executed"; }
  [ "$id" = U ] && { printf %s "$out" | grep '^SAFE-UNZIP RESULT' | tail -2; }
}

# W
mkdir -p "$base/c-warm" && cp "$CACHE/$ARCHIVE" "$base/c-warm/"
run_case W OK "$base/c-warm" "$(project w)" "$base/home-w"
# C: one byte changed in the middle, same size
mkdir -p "$base/c-corrupt" && cp "$CACHE/$ARCHIVE" "$base/c-corrupt/"
size=$(stat -c %s "$base/c-corrupt/$ARCHIVE")
printf '\x5a' | dd of="$base/c-corrupt/$ARCHIVE" bs=1 seek=$((size / 2)) count=1 conv=notrunc status=none
run_case C NO-VERIFIED-ARCHIVE "$base/c-corrupt" "$(project c)" "$base/home-c"
if [ -e "$base/c-corrupt/$ARCHIVE" ]; then failures=$((failures + 1)); echo "SELFTEST C FAIL: the rejected archive was not removed"; fi
# P: truncated
mkdir -p "$base/c-partial" && head -c $((size / 3)) "$CACHE/$ARCHIVE" >"$base/c-partial/$ARCHIVE"
run_case P NO-VERIFIED-ARCHIVE "$base/c-partial" "$(project p)" "$base/home-p"
# M: missing
mkdir -p "$base/c-missing"
run_case M NO-VERIFIED-ARCHIVE "$base/c-missing" "$(project m)" "$base/home-m"
# V: a different pinned checksum (and, separately, version) in the properties
pv="$(project v)"
sed -i 's/^distributionSha256Sum=.*/distributionSha256Sum=0000000000000000000000000000000000000000000000000000000000000000/' "$pv/.mvn/wrapper/maven-wrapper.properties"
run_case V-sha CONFIGURATION "$base/c-warm" "$pv" "$base/home-v1"
pv2="$(project v2)"
sed -i 's/3\.9\.11/3.9.10/g' "$pv2/.mvn/wrapper/maven-wrapper.properties"
run_case V-version CONFIGURATION "$base/c-warm" "$pv2" "$base/home-v2"
# R: a pre-existing installation (a fake mvn that would announce itself) must be refused, never executed
home_r="$base/home-r"; fake="$home_r/wrapper/dists/apache-maven-3.9.11/fake/bin"
mkdir -p "$fake" && printf '#!/bin/sh\necho FAKE-MVN-EXECUTED\n' >"$fake/mvn" && chmod +x "$fake/mvn"
run_case R CONFIGURATION "$base/c-warm" "$(project r)" "$home_r"

# U (Windows only): a planted unzip must never run
case "$(uname -s)" in
  MINGW* | MSYS* | CYGWIN*)
    fakebin="$base/fake-unzip-bin"; mkdir -p "$fakebin"
    printf '#!/bin/sh\necho FAKE-UNZIP-EXECUTED\nexit 0\n' >"$fakebin/unzip" && chmod +x "$fakebin/unzip"
    echo "SELFTEST U: unzip now resolves to $(PATH="$fakebin:$PATH" command -v unzip)"
    run_case U OK "$base/c-warm" "$(project u)" "$base/home-u" "$fakebin"
    ;;
  *) echo "SELFTEST U not applicable on $(uname -s) (Linux extraction keeps unzip)" ;;
esac
# S (both OS): inner extraction controls of the JDK extractor
n=$((n + 1))
[ -n "${JAVA_HOME:-}" ] || { failures=$((failures + 1)); echo "SELFTEST S FAIL: JAVA_HOME is not set"; }
wp() { case "$(uname -s)" in MINGW* | MSYS* | CYGWIN*) cygpath -w "$1" ;; *) printf %s "$1" ;; esac; }
if "$JAVA_HOME/bin/javac" -d "$(wp "$base/su")" "$(wp "$REPO/gateb/ci/SafeUnzip.java")" "$(wp "$REPO/gateb/ci/SafeUnzipSelfTest.java")"; then
  sout="$("$JAVA_HOME/bin/java" -cp "$(wp "$base/su")" SafeUnzipSelfTest "$(wp "$base/s")" "$(wp "$CACHE/$ARCHIVE")" \
    0d7125e8c91097b36edb990ea5934e6c68b4440eef4ea96510a0f6815e7eeadb 2>&1)"
  src=$?
  printf '%s\n' "$sout" | sed 's/^/  /'
  if [ "$src" -eq 0 ] && printf %s "$sout" | grep -q 'SAFE-UNZIP-SELFTEST [0-9]* cases, 0 failure'; then
    echo "SELFTEST S PASS :: $(printf %s "$sout" | tail -1)"
  else
    failures=$((failures + 1)); echo "SELFTEST S FAIL :: $(printf %s "$sout" | tail -1)"
  fi
else
  failures=$((failures + 1)); echo "SELFTEST S FAIL: the extractor self-test could not be compiled"
fi

echo "SELFTEST bootstrap-maven: $n cases, $failures failure(s)"
[ "$failures" -eq 0 ] || { echo "::error title=Maven bootstrap self-test::$failures failure(s)"; exit 1; }
echo "::notice title=Maven bootstrap self-test::$n cases passed (warm cache path; corrupt, partial and missing archive refused; wrong pins refused; unverified pre-existing installation refused and never executed; Windows: no external unzip used; inner extraction controls)"
