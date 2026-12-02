#!/usr/bin/env bash
# TEST-ONLY (D4-38). Runs a command, keeps its full output in gateb-step-<label>.txt, and on failure publishes the
# relevant lines (errors, exceptions, the last lines) as error annotations, so a failure can be classified without
# job-log access. Secrets are masked by the runner (::add-mask::) before they reach annotations. Exit status is the
# command's. Usage: run-annotated.sh <label> <command> [args...]
set -uo pipefail
label="$1"; shift
log="gateb-step-${label}.txt"
"$@" 2>&1 | tee "$log"
status=${PIPESTATUS[0]}
if [ "$status" -ne 0 ]; then
  {
    grep -E "ERROR|Exception|Caused by|FAILED|error:|refused|REFUSED" "$log" | grep -v "^\s*at " | head -25
    echo "----- last lines -----"
    tail -15 "$log"
  } > "${log}.excerpt"
  python - "$label" "${log}.excerpt" "$status" <<'PY'
import sys
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
label, path, status = sys.argv[1], sys.argv[2], sys.argv[3]
text = open(path, encoding="utf-8", errors="replace").read()
chunks = [text[i:i + 3500] for i in range(0, len(text), 3500)][:5]
for n, c in enumerate(chunks, 1):
    c = c.replace("%", "%25").replace("\r", "").replace("\n", "%0A")
    print(f"::error title=gateb step {label} exited {status} ({n}/{len(chunks)})::{c}")
PY
fi
exit "$status"
