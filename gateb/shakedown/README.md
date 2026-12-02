# D4-38 shakedown requests (TEST-ONLY; non-evidentiary)

`SHAKEDOWN.request` invokes one **HARNESS SHAKEDOWN — NOT GATE B EVIDENCE** run on the disposable GitHub-hosted cells,
and only when a pushed head commit itself changes it (see `gateb/AU-9-GUARD.md`). Each request has a new
`request=` ID. `scope=` lists the plan items to exercise (all items when absent). The file is kept, changed by each
new request; its history is the list of requested shakedowns. Results are observations only, kept under
`test-evidence/gate-b-shakedown/` and listed in `docs/PHASE-4-WP1-GATE-B-PREPARATION-REPORT.md`; none counts toward
Gate B.
