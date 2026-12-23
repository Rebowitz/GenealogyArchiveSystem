# Phase 4 WP1 Architecture C: Gate B feasibility results (TEST-ONLY BRANCH)

| | |
|---|---|
| Status | **One formal hosted run executed (AU-9, run 51378048704 attempt 1). Results NOT REVIEWED and NOT ACCEPTED.** Gate B is unaccepted. The consolidated independent results review (Plan §8.5) and the owner's disposition are pending. This file is the AU-10 results location (Plan §9). |
| Governing | D4-49; Gate B Plan Revision 10; Execution Prerequisites Revision 4 (governing commit `0b714dc69501f1fe014ce87c2e9f6ff6f647bd3a`) |
| Executable E7 | `27222face66ba8d28406c6e076f1b55db163ea8e` |
| Formal release | label `RA-20261223-01`; release commit `69b3a02763f0c6ec353274af0d9ad3bbb25d4990`; scope SHA-256 `1083f8bf58d4556f371f48e109e1b966d781c2043794a68a953f6027949cc2f7`; retired at `a70607dd904b0d374a3d4cc066b251710f9de28a` |
| Partition | `gateb/formal/partition-full.txt` SHA-256 `b8d5635e8f478596613d053efc1bdc1fcc35a4b9962d0e70365bca67ca2fb3f2`; cells L16, L18, W16, W18 |
| Run | https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/51378048704 attempt 1 only, 2026-12-23. Owner approval: one entry, `Rebowitz`, environment `gate-b-formal` |
| Raw evidence | [`test-evidence/gate-b/RA-20261223-01/`](../test-evidence/gate-b/RA-20261223-01/): 311 files, byte-identical to the preserved originals; verify with `sha256sum -c MANIFEST-A48.sha256` in that directory |
| Record of execution | Assignment 48 Formal Execution and Evidence Verification Record (owner workstation; 21,277 bytes, SHA-256 `b54b490477622c9914838e00c2ca2b28f6f1233053d20c332457a924267b1a76`). AU-10 commitment: Assignment 49 |

Nothing in this file accepts a result. "ELIGIBLE FOR CREDIT" is the formal evidence verifier's eligibility
classification, not acceptance. A FAIL, INVALID or NOT RUN outcome leaves the contract's fail-closed route in force.

## 1. Summary by cell (verifier CASE lines)

| Cell | Execution | PASS | Diagnostic FAIL | INVALID | NOT RUN | Evidence verification |
|---|---|---:|---:|---:|---:|---|
| L16 | **Interrupted** (hosted runner lost communication) | Not established | Not established | Not established | Not established | Not verifiable: no log, no artifact |
| L18 | Completed, reconciled | 94 | 1 | 0 | 8 | `VERIFIED mode=FORMAL` |
| W16 | Completed, reconciled | 50 | 1 | 1 | 46 | `VERIFIED mode=FORMAL` |
| W18 | Completed, reconciled | 49 | 1 | 2 | 46 | `VERIFIED mode=FORMAL` |

## 2. Outcomes by item and cell (cases)

"—" = not applicable on that platform. Per-case lines: `verify-<cell>.txt` (`CASE <item> <case> <outcome> <credit>`).

| Item | L16 | L18 | W16 | W18 |
|---|---|---|---|---|
| Prerequisite 8 | not established | — | PASS 1 | PASS 1 |
| V-H | not established | PASS 3 (1, 3, 4); NOT RUN 3 (2 Windows-only; 5, 6 Track P) | PASS 4 (1–4); NOT RUN 2 (5, 6 Track P) | PASS 4 (1–4); NOT RUN 2 (5, 6 Track P) |
| V-R | not established | PASS 6 | PASS 6 | PASS 6 |
| P1 | not established | PASS 10; diagnostic FAIL 1 (5 baseline-java) | PASS 8; diagnostic FAIL 1 (1–3 baseline-java); **INVALID 1 (case 5)** | PASS 8; diagnostic FAIL 1 (1–3 baseline-java); **INVALID 1 (case 5)** |
| P2 | not established | PASS 9 | PASS 9 | PASS 9 |
| F-T | not established | PASS 3 | PASS 3 | PASS 3 |
| F-O | not established | PASS 7 | NOT RUN 6 (dependent) | NOT RUN 6 (dependent) |
| Proof 1 | not established | PASS 31; NOT RUN 1 (NAS) | PASS 19; NOT RUN 13 (12 Linux-scoped installer (g); NAS) | PASS 18; **INVALID 1 ((g))**; NOT RUN 13 (same) |
| Proof 2 | not established | PASS 19; NOT RUN 3 ((b)-NFS, (g)-NFS; (f) ADR-0010 Windows-only) | NOT RUN 20 (dependent; NFS) | NOT RUN 20 (dependent; NFS) |
| §12.1 | not established | PASS 4 | NOT RUN 3 (dependent) | NOT RUN 3 (dependent) |
| F-R | not established | PASS 2 | NOT RUN 1 (dependent) | NOT RUN 1 (dependent) |
| P3 | not established | NOT RUN 1 (NFS, AU-7) | NOT RUN 1 (NFS, AU-7) | NOT RUN 1 (NFS, AU-7) |
| **Total** | **no record** | **103** | **98** | **98** |

## 3. Adverse, invalid, interrupted and missing-evidence conditions

- **L16 interrupted.** Job 158741461828 failed at 18:58:56Z with the annotation "The hosted runner lost
  communication with the server". The formal execution step never completed and the evidence upload step never
  ran. There is **no execution log and no evidence artifact**. `L16/L16.log` is the 215-byte HTTP 404 `BlobNotFound`
  error body returned by the GitHub log endpoint; **it is not an execution log**. Preserved for L16: `job.json`,
  `annotations.json`, `run.json`, `artifacts.json`, `approvals.json`, `RELEASE.scope`, `partition.txt`, `au6.txt`.
  L16 has no outcome and no credit, and it was not resumed (Prerequisites C.4).
- **Windows P1 case 5 harness defect (W16, W18), INVALID.** Producer text: `harness defect: case aborted:
  java.io.IOException: service identity GenealogyArchiveWeb is still in use by registration #13 (subject
  p1-observer-37 alive) …` (W18; W16 the same with `registration #63 (subject p1-observer-237 alive)`). Not
  diagnosed or corrected.
- **W18 Proof 1 (g) harness defect, INVALID.** Producer text: `harness defect: case aborted: java.io.IOException:
  taskkill exited 1: ERROR: The process with PID 0 could not be terminated. …`. W16 Proof 1 (g) PASS. Not diagnosed
  or corrected.
- **Diagnostic baseline-java FAILs** (L18 P1 5; W16 and W18 P1 1–3): labelled `DIAGNOSTIC ONLY (not the selected
  mechanism)` by the producer; the adopted mechanism's cases on those cells are PASS. The results review is asked to
  confirm this treatment.
- **Dependent NOT RUN (W16, W18).** Because P1 was not established (`[P1=INVALID [5=INVALID]]`, Plan §7), F-O, Proof 2,
  §12.1 and F-R were not executed on either Windows cell. There is no Windows evidence for those items.
- **Governing deferrals.** Track P (D4-49D, Part C.7): V-H 5 and 6 on every cell; hosted observations do not credit
  V-H as complete. NFS/NAS (D4-37 AU-7): Proof 1 NAS, Proof 2 (b)-NFS and (g)-NFS, P3. Platform-scoped: V-H 2 on
  Linux, Proof 2 (f) on Linux, the Linux installer cases of Proof 1 (g) on Windows.
- **Original verifier refusals.** The first verification of each completed cell extracted the artifact into `child/`
  as procedure §5 says. The verifier at E7 requires the directory name `51378048704-1-<cell>`, so it returned
  `result=DEFECTS mode=FORMAL` with that single run-level defect, and every case was reported INVALID FOR CREDIT on that
  basis. These reports are preserved as `verify-<cell>-childname-attempt.txt`. The procedure text was not changed.
- **Subsequent FORMAL verifier determinations.** The same artifact was extracted again into
  `51378048704-1-<cell>/` (identical to `child/`). With no other change, the verifier returned
  `result=VERIFIED mode=FORMAL` with exit 0 for L18, W16 and W18 (`verify-<cell>.txt`).

## 4. Per-cell evidence references

All paths are relative to `test-evidence/gate-b/RA-20261223-01/`. Run-level records: `run/` (`run.json`,
`jobs-attempt1.json`, `artifacts.json`, `approvals.json`, `approvals-observed.json`,
`pending_deployments-preapproval.json`, `release-guard.log`, `run-attempt1-logs.zip`, `run-logs.err`).

| Cell | Job | Job log | Artifact (SHA-256 = platform digest) | Run-record manifest (`GATEB-COMPLETE`) = artifact `MANIFEST.sha256` | Verifier |
|---|---|---|---|---|---|
| L16 | 158741461828 | none (`L16/L16.log` is an error body) | none | none | not verifiable |
| L18 | 158741461930 | `L18/L18.log` | `L18/evidence.zip` `444ae60c67f616872cd69a0a5b759af8b9b858dea3dfd13b198f86c5433687cd` | `51d6990fe0ce5906b58153dc6c5bdb92e4fd74093770e06a7a780231326b04cf` | `verify-L18.txt` |
| W16 | 158741461936 | `W16/W16.log` | `W16/evidence.zip` `7f0ca48a052052236e316161ec7699b913d5a759060d2bdca897f1b743d9509e` | `59ffb0019883eae37fc859aaa392c9758137ed7b00e3ee84b5b6fba56c17e3ad` | `verify-W16.txt` |
| W18 | 158741461752 | `W18/W18.log` | `W18/evidence.zip` `1078e171aeff62c9803839ef0bb350dc46a70ed1666d7c6f2c0faf4f72a93b46` | `da43e72b56898e251c59d0dd4f686bc721a92994767f2908aa643df607a0ae54` | `verify-W18.txt` |

`<cell>/child/` and `<cell>/51378048704-1-<cell>/` are two identical extractions of `<cell>/evidence.zip`, and both
are retained so that the original 311-file population is complete. No file was sanitized, excluded or modified.

## Pre-execution runner readiness (historical record, unchanged; not an outcome)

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

**D4-39 (2026-12-04):** preparation is REVISIONS REQUIRED (independent review). The per-case requirement → runner →
assertion → evidence inventory, with status classes, is
[`PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`](PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md); candidates for the four
blocking findings and the owner decisions are in
[`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md). New case rows: F-O
"cross-operation repair"; candidate variants (P1 "os-candidate", Proof 2 "(f) os-candidate", Proof 1 "single-connection",
"(g) CW-3 …", Proof 2 "(p) backend identity"); "GAS-P4-007" (investigation, not a plan item). This register stays NOT RUN.

Every case except V-H 5-6 (owner VMs) and the AU-7 deferrals has a runner. Under AU-9 the dispatcher would still record
the VM and AU-7 cases NOT RUN. Prototype limits and findings: `docs/issues.md` GAS-GB-PREP-007, -009, -010.
