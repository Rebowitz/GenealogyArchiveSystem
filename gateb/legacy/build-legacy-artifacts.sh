#!/usr/bin/env bash
# TEST-ONLY (D4-37 AU-6; D4-40 FP-08, owner approval D-6). Builds the Proof 1 legacy artifacts from the two authorized
# commits, each from a clean export of that commit (git archive), with JDK 21 and the commit's OWN pinned Maven wrapper
# (its distribution installed only from verified bytes by gateb/ci/bootstrap-maven.sh, D-7), tests skipped, and the
# build JVM time zone PINNED TO UTC (D-6: the zone reaches the JARs' NTFS timestamp extra fields). Records the exact
# provenance inputs and, at build completion, requires the approved digests of gateb/legacy/AU-6-approved-digests.txt
# (gateb.legacy.ApprovedExecutables): a mismatch fails the build (exit 3) and is never approved silently.
# Nothing is launched. Usage: build-legacy-artifacts.sh <output-directory>
set -euo pipefail
OUT="${1:?output directory}"
REPO="$(cd "$(dirname "$0")/../.." && pwd)"
declare -A COMMITS=(
  [phase3-accepted]=c494d6ac36e0930d56944d43762b1ffe138a1b6c
  [phase4-legacy]=9eb66ea8dc3595e131efa138258d8bd4288dae0d
)
mkdir -p "$OUT"
: > "$OUT/SHA256SUMS"
# D-6: every Maven JVM of this script (the one performing jar packaging and the Spring Boot repackage) runs in UTC.
export MAVEN_OPTS="-Duser.timezone=UTC"
# One job-scoped local repository, initially empty: after each build it holds exactly the resolved plugin and
# dependency inputs, which are recorded (path and SHA-256) as part of the provenance.
M2="$(mktemp -d)"
props="$(java -XshowSettings:properties -version 2>&1)"
prop() { printf %s "$props" | sed -n "s/^ *$1 = //p" | head -1 | tr -d '\r'; }
echo "AU-6 provenance jdk vendor=$(prop java.vendor) runtime=$(prop java.runtime.version) home=$(prop java.home) os=$(uname -s) host_zone=$(date +%Z%z) TZ=${TZ:-<unset>} MAVEN_OPTS=$MAVEN_OPTS"
for name in phase3-accepted phase4-legacy; do
  commit="${COMMITS[$name]}"
  resolved="$(git -C "$REPO" rev-parse --verify "${commit}^{commit}")"
  if [ "$resolved" != "$commit" ]; then echo "commit $commit not present" >&2; exit 1; fi
  tree="$(git -C "$REPO" rev-parse "${commit}^{tree}")"
  work="$(mktemp -d)"
  git -C "$REPO" archive --format=tar "$commit" > "$work.tar"
  tarsum="$(sha256sum "$work.tar" | cut -d' ' -f1)"
  tar -x -C "$work" -f "$work.tar" && rm -f "$work.tar"
  # D-7: a fresh wrapper home per commit; the distribution comes only from verified archive bytes.
  muh="$(mktemp -d)"
  MAVEN_USER_HOME="$muh" bash "$REPO/gateb/ci/bootstrap-maven.sh" "$work" > "$OUT/bootstrap-$name.log" 2>&1 \
    || { cat "$OUT/bootstrap-$name.log"; echo "::error title=AU-6 legacy build::verified Maven bootstrap failed for $name"; exit 1; }
  mvnver="$(grep -m1 '^Apache Maven ' "$OUT/bootstrap-$name.log" | tr -d '\r')"
  (cd "$work" && MAVEN_USER_HOME="$muh" bash "$REPO/gateb/ci/maven-resolve-retry.sh" "legacy-$name" sh ./mvnw -B -q -ntp -Dmaven.repo.local="$M2" -DskipTests package)
  jar="$OUT/genealogy-archive-${name}-${commit:0:7}.jar"
  cp "$work/target/genealogy-archive.jar" "$jar"
  wrapper="$(grep -E '^distributionUrl=' "$work/.mvn/wrapper/maven-wrapper.properties" | cut -d= -f2- | tr -d '\r')"
  # Resolved plugin and dependency inputs present after this build (cumulative for the job's single local repository).
  (cd "$M2" && find . -type f \( -name '*.jar' -o -name '*.pom' \) -print0 | sort -z | xargs -0 sha256sum) > "$OUT/resolved-inputs-$name.txt"
  (cd "$OUT" && sha256sum "$(basename "$jar")" >> SHA256SUMS)
  echo "AU-6 provenance $name commit=$commit tree=$tree source_tar_sha256=$tarsum mvnw_sha256=$(sha256sum "$work/mvnw" | cut -d' ' -f1) wrapper_properties_sha256=$(sha256sum "$work/.mvn/wrapper/maven-wrapper.properties" | cut -d' ' -f1) maven=\"$mvnver\" resolved_inputs=$(wc -l < "$OUT/resolved-inputs-$name.txt") resolved_inputs_sha256=$(sha256sum "$OUT/resolved-inputs-$name.txt" | cut -d' ' -f1)"
  echo "AU-6 $name commit=$commit wrapper=$wrapper jar=$(basename "$jar") size=$(stat -c %s "$jar") sha256=$(sha256sum "$jar" | cut -d' ' -f1)"
  rm -rf "$work"
done
# D-6 build-completion check against the APPROVED map (not against this run's own SHA256SUMS).
chk="$(mktemp -d)"
javac --release 21 -d "$chk" "$REPO/gateb/src/gateb/legacy/ApprovedExecutables.java"
if ! java -cp "$chk" gateb.legacy.ApprovedExecutables "$REPO" "$OUT"; then
  echo "AU-6 RESULT approved=false (the UTC build did not reproduce the approved identity; investigate the reproducibility input; no digest is approved silently)"
  exit 3
fi
echo "AU-6 RESULT approved=true"
