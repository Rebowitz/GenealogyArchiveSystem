#!/usr/bin/env bash
# TEST-ONLY: compiles gateb/ with plain javac (JDK 21, no dependencies) and runs the non-proof self-checks.
# The PostgreSQL JDBC driver is needed only at run time of DB-touching harness components, never to compile.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf target && mkdir -p target/classes
find src selfcheck -name '*.java' > target/sources.txt
javac --release 21 -Xlint:all -Werror -d target/classes @target/sources.txt
java -cp target/classes gateb.selfcheck.SelfCheck
