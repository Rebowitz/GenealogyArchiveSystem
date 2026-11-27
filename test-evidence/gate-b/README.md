# Gate B raw evidence (TEST-ONLY; D4-37 AU-10)

Layout: `test-evidence/gate-b/<item>/<cell>/<run-id>/` with `events.jsonl`, other `.txt`/`.jsonl` files, and
`MANIFEST.sha256` (verify with `sha256sum -c MANIFEST.sha256`). Large diagnostic data may be compressed
(`.jsonl.gz`).

- Evidence is committed on `phase-4-gate-b-feasibility` after sanitization: no credentials, secrets, personal
  genealogy data or sensitive host information. GitHub workflow artifacts are transport only.
- The repository `.gitignore` excludes `*.log` and `logs/`; the `.gitignore` in this directory re-includes them so
  that no evidence is silently dropped. Prefer `.txt` and `.jsonl` names anyway.
- The branch is retained: no force-push, no deletion. Evidence tagging waits for the independent results review.

No evidence exists yet: no proof has been executed (AU-9 NOT AUTHORIZED).
