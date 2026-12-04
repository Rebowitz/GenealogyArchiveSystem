#!/usr/bin/env bash
# TEST-ONLY (D4-39 CW-10, GB-IR-10). Bounded, diagnosable bootstrap of a Maven wrapper's PINNED distribution before any
# build step uses it. The wrapper itself downloads the distributionUrl of .mvn/wrapper/maven-wrapper.properties and
# verifies its distributionSha256Sum (unchanged here: no checksum is disabled, no version or mirror is changed). A
# failed attempt is reported as a visible ::warning:: with the wrapper's verbose download output, and retried at most
# three times with growing delays; only the download/verification of the distribution is retried, never a build, test
# or safety assertion. A final failure is an ::error:: and fails the step.
# Usage: bootstrap-maven.sh [project-directory]
set -uo pipefail
dir="${1:-.}"
cd "$dir" || { echo "::error::bootstrap-maven: no directory $dir"; exit 1; }
props=.mvn/wrapper/maven-wrapper.properties
url="$(sed -n 's/^distributionUrl=//p' "$props" | tr -d '\r')"
sum="$(sed -n 's/^distributionSha256Sum=//p' "$props" | tr -d '\r')"
echo "bootstrap-maven: $dir distributionUrl=$url distributionSha256Sum=${sum:-<none>}"
for attempt in 1 2 3; do
  start=$(date +%s)
  if out="$(MVNW_VERBOSE=true sh ./mvnw -B -ntp --version 2>&1)"; then
    echo "$out" | tail -n 8
    echo "::notice title=Maven bootstrap::pinned distribution ready on attempt $attempt ($(( $(date +%s) - start )) s): $url"
    exit 0
  fi
  echo "$out" | tail -n 40
  echo "::warning title=Maven bootstrap attempt $attempt failed::download or SHA-256 verification of $url failed after $(( $(date +%s) - start )) s (wrapper output above; cause not inferred)"
  [ "$attempt" -lt 3 ] && sleep $(( attempt * 30 ))
done
echo "::error title=Maven bootstrap::the pinned distribution could not be obtained and verified in 3 attempts: $url"
exit 1
