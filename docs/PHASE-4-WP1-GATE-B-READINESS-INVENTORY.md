# Phase 4 WP1 — Gate B requirement → mechanism → runner → evidence inventory (D4-40 final preparation)

**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE.** This is a readiness inventory, not a proof-results document: the formal
results register ([`PHASE-4-WP1-GATE-B-RESULTS.md`](PHASE-4-WP1-GATE-B-RESULTS.md)) stays NOT RUN, and **formal
execution status is NOT RUN for every row** (AU-9 NOT AUTHORIZED). Observations are credited only to the commit that
produced them; nothing earlier (sd-01…sd-21, D4-39) is inferred onto the final baseline. Superseded D4-39 CW-12 version:
git history of this file at `edd08a8`.

**Final-preparation shakedowns (D4-40 FP-11; GitHub-hosted, disposable; cells L16/L18 = Ubuntu 24.04 + PostgreSQL 16/18,
W16/W18 = Windows Server 2025 + PostgreSQL 16/18):**

| Request | Run (attempt) | Commit | Scope | Cells with case payload |
|---|---|---|---|---|
| sd-20261207-22 | 47779311245 (1) | `5a31ff9` | V-H, V-R, P1, P2, F-T, F-O, Proof 2 (f)(g)(p), §12.1 | L16, W16, W18 (L18: Maven Central HTTP 429 before any case; NO PAYLOAD) |
| sd-20261207-23 | 47781061604 (1) | `31f3263` | V-H, V-R, P2, Proof 1 | none (Ubuntu prepare: HTTP 429; matrix skipped) |
| sd-20261207-24 | 47785209422 (1) | `6b3c30d` | prerequisites, F-O repair, Proof 1, Proof 2 (f)(g)(p), §12.1, F-R | all four |
| sd-20261207-25 | 47810006871 (2; attempt 1 lost to HTTP 429) | `2f90af9` | prerequisites, F-O repair, Proof 1 | all four |
| sd-20261207-26 | 47817872189 (2; attempt 1 lost to HTTP 429) | `6618ad9` | prerequisites, Proof 1 connection loss, F-O repair | all four (W18: P2 6 FAIL → first observed dependency stop) |
| **sd-20261207-27** | **47824983275 (1)** | **`8eff11f`** (final preparation code) | **V-H, V-R, P1, P2, F-T, F-O, Proof 1, Proof 2, §12.1, F-R — unfiltered** | **all four; every non-diagnostic case PASS except Windows Proof 2 (b) INCONCLUSIVE (OD-R5) and the NOT RUN cases listed below** |

Status classes: **OBS-PASS** (observed on the final-preparation code, all required cells); **OBS-PARTIAL** (some cells or
some controls); **OPEN** (no valid observation); **DEFERRED** (owner-approved deferral); **NOT RUN** (with the reason).

| Requirement | Mechanism (adopted on the feasibility branch) | Runner / assertion | Positive / negative controls | Platforms, PG | Latest observation | Remaining hosted | Remaining persistent | Status |
|---|---|---|---|---|---|---|---|---|
| V-H 1–4 | machine identifier reader | `VhRunner`: each account same value; format; refusals | missing/empty/malformed refuse | 4 cells | sd-24, sd-25 PASS (V-H 2 is the Windows reg.exe path; NOT RUN on Linux by design) | — | — | OBS-PASS |
| V-H 5–6 | VM procedure | `VmVhRecord`, `VhEvaluatorMain` | reboot/restart/update; clone | VMs | none | — | Step 7 | DEFERRED (D4-37/D4-40H) |
| V-R 1–5, N | role grants | `VrRunner` | runtime negatives incl. signalling | 4 cells | sd-24, sd-25 PASS | — | — | OBS-PASS |
| P1 1–3 | OS-native identity (D-1, FP-02) | `P1Runner` per account pair; FAIL on live ABSENT/DIFFERENT | live/dead per pair; baseline as labelled diagnostic | 4 cells | sd-22 (3 cells), sd-24, sd-25 PASS | — | Step 8 (reboot) | OBS-PASS |
| P1 4 | versioned token round trip | `P1Runner` | parse/format/text column | 4 cells | PASS | — | — | OBS-PASS |
| P1 5 | kernel ticks / handle creation time | `P1Runner` ±90 s wall-clock step | Windows administrator series | 4 cells | PASS (baseline diagnostic FAILs as historically) | — | Step 8 | OBS-PASS |
| P1 6 | as P1 1–3 | real and SIMULATED reuse | simulated labelled | 4 cells | PASS (real reuse achieved) | — | Step 8 (reuse after reboot) | OBS-PASS |
| P1 7 (new) | trusted Linux context; Windows deadline | namespace, hidepid, overmount (+ wrapper SAME control); legacy/v2/malformed/other-platform tokens; SYNTHETIC deadline | all REFUSE; wrapper SAME | 4 cells | PASS | — | — | OBS-PASS |
| P1 8 (new) | as above | exit race bracketed by OS oracle | monotonic, never excluded while listed | 4 cells | PASS | — | — | OBS-PASS |
| P2 1–9 | installation fence | `P2Runner` | second-channel negative control, links | 4 cells | PASS | — | — | OBS-PASS |
| F-T | outermost guard | `FtRunner` | nested refusal before SQL | 4 cells | PASS | — | — | OBS-PASS |
| F-O paths/opposite/renewal/stale-cas/late | T-3 prefix | `FoRunner` + `FoAnalyzer` | late-discovery rollback ("late") | 4 cells | sd-22 (3 cells), sd-27 PASS all four | — | — | OBS-PASS |
| F-O cross-operation repair | settlement under the Q operation's interval with the complete set (FP-06) | `FoRunner.crossOperationRepair` + `RepairSettlementCheck` hard gates | first-attempt contention gate; window, xmin, watch, hash witnesses; in-run detector controls; 21 self-check negatives | 4 cells | sd-22/24/25/26 INVALID or FAIL (fixture defects 5–9 and a mis-aimed control; no unsafe observation; sd-26: every hard gate held); **sd-27 PASS all four** | — | — | OBS-PASS |
| F-R (D4-35, OD-R10) | per-operation renewer | `FrRunner`, `FrEvaluator`, `FrT0Rule` | warm-up, timebase, committed readback | 4 cells | sd-24 and sd-27 PASS all cells (prerequisite P1 PASS on each) | — | — | OBS-PASS |
| Proof 1 (a), (k) | AU-6 approved digests (D-6, FP-08) | `Proof1Services` | tamper/swap/missing refusal (self-checks; hosted legacy-job controls) | 4 cells | sd-25 PASS | — | — | OBS-PASS |
| Proof 1 (b), (c), (d), (f), (i), (j), (l), (m) | fence, receipts (AU-5 stand-in, labelled) | `Proof1Runner`, `Proof1Recovery` | per case | 4 cells | sd-25 PASS | — | — | OBS-PASS |
| Proof 1 (e), (h), (n), (o) + admission probe | single-connection Flyway + admission gate (D-2, FP-03) | `Proof1Recovery`; xmin membership | baseline diagnostic; 4 admission controls; nontx refusal | 4 cells | sd-25 PASS (sd-24 failed closed on the admission gate's schema-marker defect) | — | — | OBS-PASS |
| Proof 1 (e) connection loss / lost ack + fence | B-6 | `Proof1Recovery.connectionLoss` | separate-process legitimate maintainer; diagnostic competitor | 4 cells | sd-25 INVALID (barrier not installed); sd-26 PASS L16, L18, W16 (W18 dependency stop); **sd-27 PASS all four** | — | — | OBS-PASS |
| Proof 1 (g) Windows | exact SCM restoration | `Proof1Services` | negative control | W16, W18 | sd-25 PASS | — | — | OBS-PASS |
| Proof 1 (g) Linux + installer (6 cases) | vendor layout, journaled installer, exact restoration (D-3, FP-04) | `Proof1Services`, `Proof1Installer` | refusals, interruption resume/rollback, masks/drop-ins | L16, L18 | sd-25 PASS | — | Step 9 (reboot, interrupted restoration across reboot) | OBS-PASS (non-persistent) |
| Proof 1 NAS | — | — | — | — | NOT RUN | — | — | DEFERRED (AU-7) |
| Proof 2 (f) | adopted identity in the token flow | `Proof2Extra.caseFAdopted` | simulated reuse, rejection, legacy and v2 tokens | 4 cells | sd-24 PASS all cells (handle-held refusal recorded) | — | Step 8 | OBS-PASS |
| Proof 2 (p) + backend identity | null-safe T-2, same-login-role (FP-05) | `Proof2Extra` probe | census revoked; query-failure; other-role hidden row | 4 cells | sd-22, sd-24 PASS | — | — | OBS-PASS |
| Proof 2 (g) Linux | device-mapper stall | `Proof2Extra` | kernel state D | L16, L18 | sd-22 L16, sd-24 PASS | — | — | OBS-PASS |
| Proof 2 (g) Windows rename | D-5 oplock experiment (FP-07) | `WinOplockExperiment` | no-oplock control; owner termination | W16, W18 | sd-22, sd-24 PASS (witness established; kernel stack not observable) | — | — | OBS-PASS (experiment) |
| Proof 2 (g) Windows copy | none available | — | — | W16, W18 | NOT RUN | requires a new mechanism decision | — | NOT RUN (unmet requirement) |
| Proof 2 (b) Windows | OD-R5 Java seam | `Proof2Extra` | labelled | W16, W18 | not re-run in D4-40 | — | — | per OD-R5 (INCONCLUSIVE real-kernel claim) |
| Proof 2 other (a), (c)–(e), (h)–(o), (q) | unchanged | `Proof2Runner`, `Proof2Extra` | per case | 4 cells | sd-27 PASS all four (Windows (b) per OD-R5 INCONCLUSIVE) | — | — | OBS-PASS |
| Proof 2 (b)/(g) NFS, P3 | — | — | — | — | NOT RUN | — | — | DEFERRED (AU-7) |
| §12.1 A, B, C | staging protected parent (FP-10) | `S121Runner` | C characterisation | 4 cells | sd-22, sd-24 PASS | — | — | OBS-PASS |
| q refusal | conservative refusal | Proof 2 (q), P1 7 | wrong host, unreadable identity, unsupported topology | 4 cells | P1 7 and Proof 2 (q) PASS (sd-27) | — | — | OBS-PASS |
| Prerequisite routing (plan §7) | dispatcher dependency stops (GAS-P4-010) | `Dispatcher` | — | 4 cells | "prerequisites" records observed; an actual stop observed in sd-26 W18 (P2 6 FAIL → Proof 1 NOT RUN with the reason) | — | — | OBS-PASS |
| Maven bootstrap (D-7, FP-09) | verified distribution-only cache | `bootstrap-maven.sh` + self-test | cold, warm, corrupt/partial/missing, wrong pins | both OSs | observed (runs 47770392755, 47773423014, all later runs) | dependency resolution still exposed to HTTP 429 (owner decision) | — | OBS-PASS (distribution); dependency limitation open |
| AU-6 provenance (D-6, FP-08) | UTC build + approved digest map | legacy job + `ApprovedExecutables` | hosted tamper/swap/missing refusal | Ubuntu | every run since `1611b95` approved=true | — | — | OBS-PASS |
