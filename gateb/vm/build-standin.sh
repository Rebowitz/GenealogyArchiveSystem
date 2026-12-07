#!/usr/bin/env bash
# TEST-ONLY (D4-40 FP-12, Step 9): builds the MANUFACTURED stand-in application JAR (a class that only sleeps) used to
# make the installed units active in the persistent Linux VM schedules. Usage: build-standin.sh <output.jar>
set -euo pipefail
out="${1:?output jar}"
d="$(mktemp -d)"
cat > "$d/GatebStandIn.java" <<'J'
public class GatebStandIn { public static void main(String[] a) throws Exception {
  System.out.println("MANUFACTURED stand-in application (Gate B D-8 VM schedule); args " + String.join(" ", a));
  Thread.sleep(Long.MAX_VALUE); } }
J
javac -d "$d" "$d/GatebStandIn.java"
printf 'Main-Class: GatebStandIn\n' > "$d/manifest.txt"
jar --create --file "$out" --manifest "$d/manifest.txt" -C "$d" GatebStandIn.class
chmod 0644 "$out"
sha256sum "$out"
