#!/usr/bin/env bash
# TEST-ONLY (D4-37 AU-6). Builds the Proof 1 legacy artifacts from the two authorized commits, each with JDK 21 and
# the commit's OWN pinned Maven wrapper, from a clean export of that commit (git archive), tests skipped. Records the
# commit identity and the JAR SHA-256. Nothing is launched. Usage: build-legacy-artifacts.sh <output-directory>
set -euo pipefail
OUT="${1:?output directory}"
REPO="$(cd "$(dirname "$0")/../.." && pwd)"
declare -A COMMITS=(
  [phase3-accepted]=c494d6ac36e0930d56944d43762b1ffe138a1b6c
  [phase4-legacy]=9eb66ea8dc3595e131efa138258d8bd4288dae0d
)
mkdir -p "$OUT"
: > "$OUT/SHA256SUMS"
java -version 2>&1 | head -1
# D4-39 CW-7: the build JVM's time zone reaches the JARs' NTFS timestamp extra fields (packaging only); record it.
tz="$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *user.timezone = //p' | head -1)"
echo "AU-6 provenance java=$(java -version 2>&1 | head -1 | tr -d '\r') host_zone=$(date +%Z%z) TZ=${TZ:-<unset>} user.timezone=${tz:-<unset-at-startup>} MAVEN_OPTS=${MAVEN_OPTS:-<unset>} os=$(uname -s)"
for name in phase3-accepted phase4-legacy; do
  commit="${COMMITS[$name]}"
  resolved="$(git -C "$REPO" rev-parse --verify "${commit}^{commit}")"
  if [ "$resolved" != "$commit" ]; then echo "commit $commit not present" >&2; exit 1; fi
  work="$(mktemp -d)"
  git -C "$REPO" archive --format=tar "$commit" | tar -x -C "$work"
  bash "$REPO/gateb/ci/bootstrap-maven.sh" "$work" # D4-39 CW-10: bounded, diagnosable wrapper bootstrap
  (cd "$work" && sh ./mvnw -B -q -ntp -DskipTests package)
  jar="$OUT/genealogy-archive-${name}-${commit:0:7}.jar"
  cp "$work/target/genealogy-archive.jar" "$jar"
  wrapper="$(grep -E '^distributionUrl=' "$work/.mvn/wrapper/maven-wrapper.properties" | cut -d= -f2-)"
  (cd "$OUT" && sha256sum "$(basename "$jar")" >> SHA256SUMS)
  echo "AU-6 $name commit=$commit wrapper=$wrapper jar=$(basename "$jar") sha256=$(sha256sum "$jar" | cut -d' ' -f1)"
  rm -rf "$work"
done
