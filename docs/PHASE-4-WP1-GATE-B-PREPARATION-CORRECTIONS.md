# Phase 4 WP1 — Gate B preparation corrections (D4-39 consolidated corrective work)

Builder responses to the independent preparation review. The review's finding text is the auditor's and is
preserved, unaltered, in its own file; nothing here rewrites it. Builder-found issues are in
[`issues.md`](issues.md) and cross-referenced.

**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE.** Every shakedown observation cited here is non-evidentiary (D4-38).
Gate B preparation: **REVISIONS REQUIRED**. AU-9: **NOT AUTHORIZED**. Gate B: **NOT ACCEPTED**. Gate C: **NOT
AUTHORIZED**. WP2: **HOLD**. Persistent VM work and AU-7 NFS/NAS execution: **DEFERRED**.

- Authorization: D4-39 ([`PHASE-4-DECISIONS.md`](PHASE-4-DECISIONS.md)), 2026-12-04.
- Independent review (preserved unaltered): [`PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md),
  SHA-256 `06c0215380a6bdd1de480ea699d3a61726fd84578b53c32d021112dd9f73b05e`.
- Starting commit: `cf000438416f65b6a90ff85ac89979366820d36f` (verified 2026-12-04: branch `phase-4-gate-b-feasibility`,
  clean, local = remote; `origin/phase-4` = `776af970c506a22314938f1a5397341709d1574f`, `origin/main` =
  `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`).

## 1. Tracking matrix

The status column is the builder's. Independent findings keep their independent severity; only Codex may close them.

| Work package | Findings | Builder status |
|---|---|---|
| CW-1 process identity and exclusion | GB-IR-01, PREP-009 | In progress (see §2) |
| CW-2 migration and history atomicity | GB-IR-02, PREP-010 | Not started |
| CW-3 Linux maintenance exclusion | GB-IR-03, PREP-011 (1) | Not started |
| CW-4 PostgreSQL backend identity | GB-IR-04, PREP-011 (3) | Not started |
| CW-5 cross-operation repair settlement | GB-IR-05, PREP-007 | Not started |
| CW-6 Windows real-kernel stall scope | GB-IR-06, PREP-006 | Not started |
| CW-7 AU-6 legacy provenance | GB-IR-07 | Not started |
| CW-8 PID-reuse assertions and history | GB-IR-08 | Not started |
| CW-9 evidence completeness | GB-IR-09 | Not started |
| CW-10 hosted preparation reliability | GB-IR-10, PREP-001 | Not started |
| CW-11 accepted-baseline regressions | GAS-P4-006, -007, -008 | Not started |
| CW-12 readiness and regression coverage | PREP-001…011, all families | Not started |

## 2. Work-package records

Filled in as each work package progresses.
