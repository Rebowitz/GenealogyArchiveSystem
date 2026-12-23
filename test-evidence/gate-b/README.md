# Gate B raw evidence (TEST-ONLY; D4-37 AU-10)

Layout: `test-evidence/gate-b/<item>/<cell>/<run-id>/` with `events.jsonl`, other `.txt`/`.jsonl` files, and
`MANIFEST.sha256` (verify with `sha256sum -c MANIFEST.sha256`). Large diagnostic data may be compressed
(`.jsonl.gz`).

- Evidence is committed on `phase-4-gate-b-feasibility` after sanitization: no credentials, secrets, personal
  genealogy data or sensitive host information. GitHub workflow artifacts are transport only.
- The repository `.gitignore` excludes `*.log` and `logs/`; the `.gitignore` in this directory re-includes them so
  that no evidence is silently dropped. Prefer `.txt` and `.jsonl` names anyway.
- The branch is retained: no force-push, no deletion. Evidence tagging waits for the independent results review.

## Formal evidence

- `RA-20261223-01/`: formal run 51378048704 attempt 1 (cells L16, L18, W16, W18), committed under AU-10 by
  D4-46 Assignment 49. It keeps the layout in which it was preserved and verified (`run/`, `<cell>/`, `verify-*.txt`),
  not the per-item layout above. Its 311 files are byte-identical to the preserved originals and were not
  sanitized (none needed). Verify with `sha256sum -c MANIFEST-A48.sha256` inside that directory. `.gitattributes`
  here disables line-ending conversion for it. L16 was interrupted: `L16/L16.log` is a GitHub error body, not an
  execution log. Outcomes and conditions: `docs/PHASE-4-WP1-GATE-B-RESULTS.md`. Not reviewed, not accepted.
