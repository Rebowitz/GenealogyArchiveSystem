# Phase 4 WP1 Architecture C: Gate B feasibility results (TEST-ONLY BRANCH)

| | |
|---|---|
| Status | **NO PROOF EXECUTED.** AU-9 (proof execution) is NOT AUTHORIZED. This file is the AU-10 results location (D4-37). |
| Plan | `PHASE-4-WP1-GATE-B-PLAN.md` Revision 6, accepted under D4-36 at `709da2cc181caf8d3245a29c8bed557a866ebf60` |
| Preparation authority | D4-37 (2026-11-26) |
| Branch | `phase-4-gate-b-feasibility`, created from `5eda5bc4015a50ba2b374b004a42dfbde5f02b7a` |
| Raw evidence | `test-evidence/gate-b/` (none yet) |

## Outcomes by item and cell

Every item is **NOT RUN** until AU-9. Items deferred by D4-37 AU-7 stay **NOT RUN** after AU-9:

| Item | L16 | L18 | W16 | W18 | NFS |
|---|---|---|---|---|---|
| P1, P2, V-H, V-R, F-T | NOT RUN | NOT RUN | NOT RUN | NOT RUN | — |
| Proof 1 (a)–(o) | NOT RUN | NOT RUN | NOT RUN | NOT RUN | NAS-labelled cases: NOT RUN (AU-7) |
| Proof 2 (a)–(q) | NOT RUN | NOT RUN | NOT RUN | NOT RUN | (b), (g): NOT RUN (AU-7) |
| §12.1 A–C, F-O, F-R | NOT RUN | NOT RUN | NOT RUN | NOT RUN | — |
| P3 | — | — | — | — | NOT RUN (AU-7) |

Representation-dependent results (OD-5 dedicated-table stand-in, D4-37 AU-5) will be marked in each Proof 1 entry.

## Runner readiness (preparation status, not an outcome)

Updated 2026-12-03 (D4-38 continuation, second part) from `GateBRunner --readiness` (`gateb/src/gateb/run/Matrix.java`,
the single record). This is **not** a result: every item above remains NOT RUN until AU-9. D4-38 shakedown observations
are not results either; they are kept separately in `test-evidence/gate-b-shakedown/` and never appear in this file.

| Item | Cases with a runner | Cases without a runner | Other |
|---|---|---|---|
| V-H | 1, 2, 3, 4 | — | 5, 6: owner VMs (procedure `gateb/vm/README.md` Step 7, evaluator `VhEvaluatorMain`; installation not authorized) |
| V-R | 1-5, N | — | |
| P1 | 1-6 | — | |
| P2 | 1-9 | — | |
| F-T | nested-tx, nested-edt, outermost | — | |
| F-O | paths, opposite, renewal, stale-cas, late | — | |
| Proof 1 | (a)-(o) | — | NAS-labelled: AU-7 |
| Proof 2 | (a)-(q) local | — | (b) on Windows: labelled Java seam, real-stall claim INCONCLUSIVE (OD-R5). (g) on Windows: real-kernel requirement NOT RUN (no authorized method; OD-R5 does not cover (g) — corrected under D4-39 CW-6, GB-IR-06); a Java-seam diagnostic only. (b)/(g) NFS: AU-7 |
| §12.1 | A, B, C (C characterisation only) | — | |
| F-R | acceptance | — | |
| P3 | — | — | AU-7 |

Every case except V-H 5-6 (owner VMs) and the AU-7 deferrals has a runner. Under AU-9 the dispatcher would still record
the VM and AU-7 cases NOT RUN. Prototype limits and findings: `docs/issues.md` GAS-GB-PREP-007, -009, -010.
