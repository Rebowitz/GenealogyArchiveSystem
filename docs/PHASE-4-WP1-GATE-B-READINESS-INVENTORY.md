# Phase 4 WP1 Gate B — readiness inventory (D4-42 corrective implementation and continuation)

**Feasibility branch only. Not Gate B evidence. AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2
HOLD.** This revision supersedes the D4-41 revision (`bbca739`; git history keeps it). It records the builder's D4-42
work (2026-12-09) and the continuation of 2026-12-10, against the independent D4-41 corrective work review
(`PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`, SHA-256 `68da2431…6feb`, accepted by D4-42A).
The builder does not close its own findings. Every builder status is pending independent review (D4-42J).

**Status vocabulary.**

| Term | Meaning |
|---|---|
| INDEPENDENTLY CLOSED | Closed by an independent review. |
| PARTIALLY CLOSED / OPEN | As the independent review recorded them. |
| BUILDER-CORRECTED | Corrective source change made by the builder; not yet observed on the applicable hosted cells. |
| BUILDER-VERIFIED | Corrected, and observed on the applicable hosted cells (D4-38 shakedown or ordinary CI; NOT GATE B EVIDENCE). |
| PREPARED — NOT EXECUTED | Procedure, script or guard prepared and checked synthetically only; nothing executed. |
| DEFERRED BY OWNER | AU-7 network-filesystem work. |
| DEFERRED PENDING AUTHORIZATION | Persistent VM schedules, calibration, representative copy (D4-42H). |
| OWNER DECISION | Requires an owner decision before it can progress. |

## 1. D4-42 findings → corrective work → status → closure condition

| Finding (D4-41 review) | D4-42 work (commits) | Builder status | Closure condition (independent) |
|---|---|---|---|
| FC-01 Windows executable trust, deadlines, helper lifecycle | JVM-side admission of the system PowerShell (product and harness), allowlisted environment, bounded `HelperChannel` lifecycle (`2490bd6`); portability (`e0e6784`, `d769eaf`); windows-host tagging (`cb3dc2d`) | **BUILDER-VERIFIED**: 22 synthetic lifecycle self-checks; 7 product admission tests on Windows; hosted P1 1–8 including the look-alike root control PASS on W16/W18 (sd-35), L16/L18 | Independent review of the trust bootstrap; D-8 persistence (DEFERRED PENDING AUTHORIZATION) |
| FC-02 Flyway execution-resource binding | Authenticated immutable snapshot via Flyway `ResourceProvider`; execution binding; replacement and alternate-provider controls (`16d4193`, `09132db`) | **BUILDER-VERIFIED**: sd-35 L18, W16, W18 (replacement executed only the admitted bytes; alternate provider refused); both connection-loss variants PASS on all four cells across sd-35 (L18, W16, W18) and sd-36 (L16, W16, W18) | Independent review |
| FC-03 native descriptor / object identity | Exact `BY_HANDLE_FILE_INFORMATION` layout; changed-descriptor and replacement controls (`2de5a41`; GAS-P4-022) | **BUILDER-VERIFIED**: WindowsNativeDescriptorControlTest on the ordinary CI Windows cells (941df38, 50041fd) | Independent review; GAS-P4-008 closure |
| FC-04 / GAS-P4-018 supported placement; native-service regression | Installer preflight and protection; CI service test at installer-shaped ProgramData (interim cycle, `0a90c5e`) | **BUILDER-VERIFIED** (ordinary CI W16/W18 WINDOWS SERVICE TEST PASSED, on every D4-42 head since `0a90c5e`) | Independent review |
| GAS-P4-021 harness multi-account staging | Exact ADR-0010 identities, OS-confirmed sequential registration, protected ProgramData placement, placement controls (`d1926ea`, `0dcf7e8`, `9c97cdc`, `50041fd`; GAS-P4-025/026/027); inventory `PHASE-4-WP1-GATE-B-WINDOWS-SCHEDULE-IDENTITY-INVENTORY.md` | **BUILDER-VERIFIED** on W16 (sd-36) and W18 (sd-37, final code): all Windows schedules including the placement controls | Independent review; GAS-P4-026 installer implication (OWNER DECISION) |
| FC-05 persistent authority | Independent owner digest channel, executable binding, two stages, authority medium (`ebd8d59`) | **PREPARED — NOT EXECUTED** (16 synthetic self-checks; no record exists) | Independent review before any persistent authority (D4-42J) |
| FC-06 export and cleanup | Identity-bound export, complete manifests, no vacuous cleanup, `-OnlyVm` (`0e9d504`) | **PREPARED — NOT EXECUTED** (23 synthetic controls locally and in the hosted Windows prepare job) | Independent review |
| FC-07 checkpoint-free Windows procedure; GAS-P4-017 | Checkpoint-free scripts and exact phase budgets (`3440979`; `PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`) | **PREPARED — NOT EXECUTED**; Windows clone infeasible: **OWNER DECISION** OD-D4-42-FC07-CLONE | Owner decision; independent review |
| FC-08 records | Revision 3 of the proposed amendments (SHA-256 `4609ca10…d509`, not adopted); legacy-token procedure for D4-42G (`f64cb3c`); issues; this inventory; affected-case matrix (§2) | BUILDER-CORRECTED | Independent review; separate owner adoption |
| GAS-P4-007 | none (no recurrence) | **PARTIALLY CLOSED, nonblocking (D4-40E)**: preserved unchanged | Reopen only on recurrence |
| GAS-P4-019, GAS-P4-020 | none | INDEPENDENTLY CLOSED (D4-41): unchanged | — |
| GB-IR-04/05/07/08/09/10, PREP-002…005, PREP-008, PREP-007(1)–(5), GAS-P4-006, -009, -011, -013 | preserved | INDEPENDENTLY CLOSED: unchanged | — |
| GB-IR-06 / PREP-006 Windows real stalled copy | none (D4-42H) | **NOT RUN (unmet)**; calibration DEFERRED PENDING AUTHORIZATION; budgeted in FC-07 (8 GB + 512 MB) | Separately authorized calibration, then a representative schedule |

## 2. Affected-case matrix (D4-42 changes → schedules re-observed)

| Change | Affected cases (cells) | Re-observed in | Result |
|---|---|---|---|
| FC-01 admission and helper lifecycle (Windows identity helper) | P1 1–8, P2, every Windows E-1 decision (Proof 2 (f), F-O, §12.1) (W16, W18) | sd-35, sd-36, sd-37 | P1 7 look-alike control REFUSE as required; P1 PASS (sd-35 W16/W18) |
| FC-01 portability | Linux prepare and ordinary CI | sd-33 Prepare; CI 48502535397, 48588794884 | PASS |
| FC-02 snapshot and binding | Proof 1 (e) admission probe, both connection-loss variants, (h), (o) (all cells) | sd-35, sd-36 | PASS (L16 via sd-36, L18 via sd-35, W16/W18 both) |
| FC-03 native descriptor | Product staging (ordinary CI Windows), harness staging (Windows Proof 2, F-O, §12.1, F-R) | CI on every head; sd-35/36 | PASS |
| GAS-P4-021 identities and placement | All Windows schedules; new Proof 2 "(f) ADR-0010 placement controls" | sd-35 (identities), sd-36 (placement), sd-37 | PASS: W16 (sd-36), W18 (sd-37) |
| FC-05/06/07 | none hosted (persistent; nothing executed) | synthetic only | 16 + 23 controls PASS |
| Linux-only items (installer (g), V-H Linux, P1 Linux) | not affected by D4-42 code; re-observed incidentally | sd-35 L18, sd-36 L16 | PASS |

Final ordinary CI on the final code (`50041fd`, run 48602771339): W16 and W18 883 tests each, L16 and L18 876 each
(the 7 windows-host tests are excluded there), 0 failures, 0 errors, 0 skipped, so 3,518 executions. WINDOWS SERVICE
TEST PASSED on W16/W18, with the D: negative control refused; SYSTEMD SERVICE TEST PASSED on L16/L18.

Not affected and not repeated: the persistent schedules (V-H 5–6, D-8; DEFERRED PENDING AUTHORIZATION), NFS (AU-7),
Windows Proof 2 (b) real kernel (OD-R5, INCONCLUSIVE as labelled) and Windows (g) real copy (NOT RUN).

## 3. D4-42 hosted verification (HARNESS SHAKEDOWN — NOT GATE B EVIDENCE)

See `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-42.csv` and the consolidated report for every run, attempt
and artifact, including those lost to infrastructure.

| Request | Run | Head | Outcome |
|---|---|---|---|
| sd-20261210-32 | 48491820255 | `d80a005` | Prepare/ubuntu failed (GAS-P4-023); no cell ran |
| sd-20261210-33 | 48494695805 (attempts 1–2) | `b4f9161` | L16/L18: Proof 1 (e) admission probe FAIL (GAS-P4-024). W16, and W18 attempt 2: P1 5 INVALID / P1 7 FAIL (GAS-P4-025), dependents NOT RUN. W18 attempt 1 lost (runner without unzip) |
| sd-20261210-34 | 48501515984 | `54ed540` | cancelled while pending; no observation |
| sd-20261210-35 | 48502535496 | `cc4ea52` | L18, W16, W18: FC-02 controls and both connection-loss variants PASS; Windows P1, F-O, §12.1, F-R PASS; Windows placement positives FAIL (GAS-P4-026). L16 lost (HTTP 429) |
| sd-20261210-36 | 48588794848 | `941df38` | W16: everything corrected PASS, including the placement controls. L16 PASS. W18: P1 5 INVALID (GAS-P4-027), dependents NOT RUN. L18 lost (runner lost communication); AU-6 legacy lost (HTTP 429) |
| sd-20261210-37 | 48602771369 (attempt 2; attempt 1 Windows prepare lost: unzip) | `50041fd` (final code) | **L18 and W18 complete, no FAIL/INVALID outside labelled diagnostics** (W18: P1 5/7, placement controls, F-O, §12.1, F-R, FC-02 and both connection-loss variants PASS). W16 lost (unzip), L16 lost (HTTP 429): no observation |

## 4. Remaining obligations

- **Hosted:** Windows Proof 2 (g) real stalled copy (calibration not authorized); Windows Proof 2 (b) real-kernel claim
  (OD-R5, unchanged).
- **Persistent (DEFERRED PENDING AUTHORIZATION):** V-H 5–6; D-8 identity across restart; D-8 Linux exclusion and
  restoration across reboot; B-7 reboot and interrupted-restore verification.
- **Network (DEFERRED BY OWNER, AU-7):** P3; NAS-labelled Proof 1; Proof 2 (b)/(g) NFS.
- **Owner decisions:**
  - OD-D4-42-FC07-CLONE: Windows clone infeasible; checkpoint-free rebuild recommended.
  - GAS-P4-026 installer implication: set the DataDir chain owner to Administrators.
  - Revision 3 adoption (separate).
  - Persistent-preparation record and calibration authority, after independent review (D4-42J).
  - Transfers.
- **Formal execution:** NOT RUN for every item (AU-9 NOT AUTHORIZED).
