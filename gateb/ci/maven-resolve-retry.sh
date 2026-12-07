#!/usr/bin/env bash
# TEST-ONLY (D4-40 FP-09 follow-up; sd-20261207-22 L18 and sd-20261207-23 prepare: Maven Central HTTP 429 while
# resolving the PROJECT's plugins and dependencies, after the verified distribution came from the cache). Runs one
# Maven invocation that only builds or resolves (never a test or proof step) and retries it, bounded (4 attempts;
# 60/120/180 s back-off), ONLY when its output shows an artifact transfer failure ("Could not transfer artifact",
# "Could not resolve", HTTP 429/5xx). Any other failure (compile error, plugin failure) fails at once. Each failed attempt
# is a visible ::warning:: with its class (HTTP-429, HTTP-5xx, TRANSFER); exhaustion is an ::error::. No mirror, cache,
# version or checksum change. Usage: maven-resolve-retry.sh <label> <command...>
set -uo pipefail
label="$1"; shift
for attempt in 1 2 3 4; do
  out="$("$@" 2>&1)"; rc=$?
  printf '%s\n' "$out" | tail -n 30
  [ "$rc" -eq 0 ] && { [ "$attempt" -gt 1 ] && echo "::notice title=Maven resolution ($label)::succeeded on attempt $attempt"; exit 0; }
  if printf '%s' "$out" | grep -qE 'Could not transfer artifact|Could not resolve|Non-resolvable parent POM'; then
    cls=TRANSFER
    printf '%s' "$out" | grep -q 'status code: 429' && cls=HTTP-429
    printf '%s' "$out" | grep -qE 'status code: 5[0-9][0-9]' && cls=HTTP-5xx
    echo "::warning title=Maven resolution attempt $attempt failed ($label, $cls)::$(printf '%s' "$out" | grep -m1 -oE 'Could not transfer artifact[^@]{0,200}' | tr -d '\r')"
    [ "$attempt" -lt 4 ] && sleep $(( attempt * 60 ))
    continue
  fi
  echo "::error title=Maven ($label)::failed with a non-transfer error (not retried)"
  exit "$rc"
done
echo "::error title=Maven resolution ($label)::artifact transfer still failing after 4 attempts (no mirror or cache substituted)"
exit 1
