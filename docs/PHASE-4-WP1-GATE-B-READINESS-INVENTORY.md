# Phase 4 WP1 Gate B — readiness inventory (D4-41 consolidated corrective package)

**Feasibility branch only. Not Gate B evidence. AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2
HOLD.** This revision supersedes the D4-40 revision (git history keeps it). It records the independent dispositions of
the final preparation review (preserved as `PHASE-4-WP1-GATE-B-INDEPENDENT-FINAL-PREPARATION-REVIEW.md`, SHA-256
`3b46ee7f…`, accepted by D4-41A) and the builder's D4-41 corrective work. The builder does not close its own findings
independently.

**Status vocabulary.**

| Term | Meaning |
|---|---|
| INDEPENDENTLY CLOSED | Closed by the independent review. |
| PARTIALLY CLOSED / OPEN | As the independent review recorded them. |
| BUILDER-CORRECTED | Corrective source change made by the builder; not yet verified on hosted cells. |
| BUILDER-VERIFIED | Corrected, and observed on the hosted preparation cells (shakedown, NOT GATE B EVIDENCE). |
| DEFERRED BY OWNER | AU-7 network-filesystem work. |
| DEFERRED PENDING AUTHORIZATION | Persistent VM schedules and calibration. |

Every builder status is pending independent verification (D4-41J).

## 1. Independent findings → D4-41 corrective work → closure conditions

| Finding | Independent status (D4-41A) | D4-41 work (source) | Builder status | Closure condition (independent) |
|---|---|---|---|---|
| GB-IR-01 / PREP-009 | OPEN, BLOCKING | CP-01: Linux resolved-path, mount-parent and `st_dev` binding, ancestor overmounts, same-context recheck after ABSENT/DIFFERENT/ended boot (`OsProcessIdentity.java`); Windows enumeration-primary absence with corroboration, same-handle termination, end-to-end deadline, start-up interruption cleanup, trusted executable chain (`WindowsProcessQuery.java`) | BUILDER-CORRECTED → see §3 for hosted result | Supported absence rule and negative controls verified; Linux context corrected; D-8 persistence witnessed (DEFERRED PENDING AUTHORIZATION) |
| GB-IR-02 / PREP-010 | PARTIALLY CLOSED, BLOCKING remainder | CP-02: authenticated corpus, real-root binding, effective-input checks, execution-time re-verification (`MigrationCorpus.java`, `GatebFlyway.java`, `TransactionBoundaryGuard.java`) | BUILDER-CORRECTED → §3 | Exact admission corpus and effective inputs bound; connection-loss and membership reverified |
| GB-IR-03 / PREP-011(1) / PREP-007(6) | OPEN, BLOCKING / PARTIALLY CLOSED | CP-03: serialized journaled installer, durable ordering, compare-before-write, checked commands, exact verification; uninstall protection; ServiceFreeze drift and retryable restore (`deploy/linux/*.sh`, `ServiceFreeze.java`, `ServiceConfig.java`) | BUILDER-CORRECTED → §3 | No-reboot controls verified; then persistent reboot schedules (DEFERRED PENDING AUTHORIZATION) |
| GAS-P4-008 | PARTIALLY CLOSED, MAJOR | CP-04: Windows trusted-chain rule by SID (`WindowsTrustedChain.java`, `StagingArea.java`) | BUILDER-CORRECTED → §3 | Windows parent chain protected under the supported account model; negative controls; no transfer before closure |
| GAS-P4-010 | PARTIALLY CLOSED, MAJOR | CP-05: fail-closed formal eligibility (`Eligibility.java`, `Dispatcher.java`, `ItemRunner.java`) | BUILDER-CORRECTED (synthetic self-check) | Formal path refuses unevaluated/unknown prerequisites |
| FP-IR-01 | OPEN, MAJOR (new) | CP-06: separate persistent authority (`PersistentGuard.java`), corrected recorders, hard admission, VM procedures | BUILDER-CORRECTED (synthetic self-check; nothing executed) | Dedicated fail-closed authority and verified completion checks; reviewed before any execution authority |
| GAS-P4-012 | PARTIALLY CLOSED, MAJOR | CP-06 procedures (`gateb/vm/README.md` Steps 7–10) | BUILDER-CORRECTED | Procedures reviewed |
| GB-IR-06 / PREP-006 | PARTIALLY CLOSED, MAJOR | D4-41C (rename witness accepted); D4-41D calibration direction; procedure `PHASE-4-WP1-GATE-B-WINDOWS-STALLED-COPY-CALIBRATION-PROCEDURE.md` | Windows real stalled copy **NOT RUN (unmet)** | Separately authorized calibration, then a representative product-path schedule |
| PREP-001 | PARTIALLY CLOSED, MAJOR | readiness remainder (persistent V-H, Windows copy, prerequisites, adoption) | unchanged | as listed |
| GB-IR-04, GB-IR-05, GB-IR-07, GB-IR-08, GB-IR-09, GB-IR-10 | INDEPENDENTLY CLOSED | preserved; not repeated without an affected source | — | formal cases retained |
| PREP-002…005, PREP-008, PREP-007(1)–(5) | INDEPENDENTLY CLOSED | preserved | — | formal cases retained |
| GAS-P4-006 | INDEPENDENTLY CLOSED | untransferred (D4-41J) | — | separate transfer authority |
| GAS-P4-007 | PARTIALLY CLOSED, nonblocking (D4-40E) | none (no recurrence) | — | reopen only on recurrence |
| GAS-P4-009 | INDEPENDENTLY CLOSED (spelling defect) | broader guarantee is GAS-P4-008 | — | — |
| GAS-P4-011 | INDEPENDENTLY CLOSED | new CP-03 installer cases registered | — | — |
| GAS-P4-013 | INDEPENDENTLY CLOSED (the row the D4-40 report omitted) | preserved | — | — |

## 2. Corrected descriptions (CP-07)

- **Proof 2 (d) and (k):** observed PASS on all four cells in sd-20261207-27 on the D4-40 final code. The D4-40
  disposition table's statement that they were not rerun on final code is superseded.
- **Connection loss / fence:** both variants observed PASS on all four cells in sd-27. The three-cell narrative refers to
  the intermediate sd-26 (L16, L18, W16; W18 stopped by the P2 dependency stop).
- **F-R:** the final observation is sd-27 (all four cells: 100 uploads, 60 contiguous intervals). The sd-24
  observations are intermediate.
- **Windows rename versus product path:** the D-5 native rename experiment is an accepted *preparation witness*
  (D4-41C). The formal product-path schedule (actual product refusal while the operation remains pending, target
  identity, termination witness, recovery observations) is still owed.
- **Windows real stalled copy:** NOT RUN and unmet. No mechanism is authorized.
- **Persistent verification authority:** formerly the AU-9 guard (FP-IR-01). Now the separate persistent-preparation
  guard; no record exists or is authorized.

## 3. D4-41 hosted verification (NOT GATE B EVIDENCE)

| Request | Run / attempt | Commit | Scope | Outcome |
|---|---|---|---|---|
| sd-20261209-28 | 48284167441 / 2 (attempt 1 lost to HTTP 429 in Ubuntu prepare) | `6266f65` | full, unfiltered | **L16/L18:** P1 1–8, Proof 1 (e) admission probe and both connection-loss variants, Proof 2 (f)(g)(p), F-O cross-operation repair, F-R, §12.1 A–C PASS; 8 of 12 installer cases PASS; FAIL: Proof 1 (a), (g) and four installer cases (GAS-P4-019). **W16/W18:** P1 1–6 and 8, Proof 1 (e) admission and both connection-loss variants PASS; P1 7 FAIL (harness, GAS-P4-019); Proof 2, F-O, §12.1 and F-R held **NOT RUN by the CP-05 diagnostic dependency stop** (P1 FAIL). |
| sd-20261209-29 | 48293477308 / 1 | `908943f` | P1 7, Proof 1 (a), (g) | L16/L18: (a) and all 12 installer cases PASS; (g) INVALID (harness abort, refusal hidden). W16/W18: P1 7 FAIL (assertion text only; the control read REFUSE). |
| sd-20261209-30 | 48299566954 / 1 | `285a7f0` | P1 7, Proof 1 (g) | W16/W18: P1 7 PASS. L16/L18: (g) FAIL, revealing GAS-P4-020. |
| **sd-20261209-31** | **48305798696 / 1** | **`de131ad`** (final code) | Proof 1 (a), (g) incl. 12 installer cases | **PASS on all four cells** ((a), (g); L16/L18 all 12 installer cases); no FAIL/INVALID anywhere. |

Not observed on the final code on Windows: Proof 2, F-O, §12.1, F-R (held by the dependency stop in sd-28; the
harness's shared Windows staging is refused under the new rule, GAS-P4-018). Not re-run on the final code after sd-28:
the Linux upload-dependent items (their sd-28 PASS predates only the GAS-P4-019/020 maintenance-tool corrections).
Retrieval inventory: `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-41.csv` (20 artifacts; expire 2027-03-09).

## 4. Remaining obligations

- **Hosted:** Windows Proof 2 (g) real stalled copy (calibration not authorized); Windows Proof 2 (b) real-kernel claim
  (OD-R5, unchanged).
- **Persistent (DEFERRED PENDING AUTHORIZATION):** V-H 5–6; D-8 identity across restart (Step 8); D-8 Linux exclusion and
  restoration across reboot (Step 9).
- **Network (DEFERRED BY OWNER, AU-7):** P3; NAS-labelled Proof 1; Proof 2 (b)/(g) NFS.
- **Owner decisions:** Windows staging placement for the CI service test and the harness (GAS-P4-018, blocking CP-04 closure); the Windows checkpoint under hard admission (GAS-P4-017); governing amendments Revision 2
  approval; persistent-preparation record; calibration authority; transfers.
- **Formal execution:** NOT RUN for every item (AU-9 NOT AUTHORIZED). Formal eligibility (CP-05) requires every
  applicable prerequisite PASS on the same cell.
