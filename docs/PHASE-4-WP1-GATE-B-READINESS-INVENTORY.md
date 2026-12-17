# Phase 4 WP1 Gate B — readiness inventory (D4-42 corrective implementation and continuation; D4-43 §5; D4-44 §6)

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

## 5. D4-43 corrective work (2026-12-11; builder statuses, pending independent review)

The D4-42 independent review (`PHASE-4-WP1-GATE-B-D4-42-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`, SHA-256
`30880f88…1e072`, 39,291 bytes) and D4-43A–H govern. The baseline is 45 findings: 28 CLOSED, 16 PARTIALLY CLOSED,
1 OPEN. The builder closes nothing. The full report is
`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-43-Consolidated-Corrective-Work-Report.md`.

### 5.1 Findings → D4-43 work → builder status

| Finding (D4-42 disposition) | D4-43 work (commits) | Builder status | Proposed independent closure condition |
|---|---|---|---|
| GAS-P4-026 (partial, MAJOR installer remainder) | CP-01: Administrators-owned, protected descriptors set atomically at creation; existing objects admitted only under the services' rule and never re-owned; completed tree admitted at runtime (`a2a1e31`, `dcf71fc`, `a11af6b`; `a75b7a7`, GAS-P4-028) | BUILDER-VERIFIED (ordinary CI, both Windows cells; see §5.3) | review of the creation and boundary code and the hosted controls |
| GAS-P4-008 (partial, supported-installer prerequisite) | as GAS-P4-026 | BUILDER-VERIFIED | as GAS-P4-026 |
| D4-42-IR-01 (OPEN, MAJOR) | CP-02: `gateb/ci/SafeUnzip.java` under the job's approved JDK on Windows; no external unzip (`9c6c53b`) | BUILDER-VERIFIED (Windows guarded Prepare passed on `9c6c53b` and later heads; see §5.3) | review of the extraction controls and a final guarded preparation on both OSes |
| GAS-P4-027 (partial, W16 observer retirement) | CP-03 targeted W16 `sd-20261211-38` | see §5.3 | independent review of the W16 witnesses |
| GAS-P4-021 (partial, final Windows harness) | CP-03 (Proof 2 (f) and its placement controls under the ADR-0010 identities) | see §5.3 | as GAS-P4-027 |
| GB-IR-01, PREP-009 (partial) | CP-03 (final Windows lifecycle); the persistent obligations are unchanged and deferred | hosted part: see §5.3; persistent part: DEFERRED PENDING AUTHORIZATION | hosted part as GAS-P4-027; persistent part after an authorized persistent execution |
| FP-IR-01 (partial) | CP-04 (`5fdbc64`, `7b2ba47`/GAS-P4-030, `169e4e2`/GAS-P4-029) | PREPARED — NOT EXECUTED; synthetic controls pass | review; actual admission only under separate authority |
| GAS-P4-012 (partial) | CP-04 export and cleanup binding (`5fdbc64`) | PREPARED — NOT EXECUTED | as FP-IR-01 |
| GAS-P4-017 (partial) | CP-05 (`343cc70`; GAS-P4-031, GAS-P4-032) | PREPARED — NOT EXECUTED; the Windows V-H(6) clone is not feasible within the limits (owner resource decision) | review of the accounting and the clone report; owner resource decision |
| PREP-001 (partial) | the D readiness prerequisites (Revision 4, proposed) | proposal only | owner adoption after review |
| GAS-P4-007 | none | PARTIALLY CLOSED, nonblocking, unchanged | reopen only on recurrence |
| GB-IR-02, PREP-010, GAS-P4-019, GAS-P4-020 | none | CLOSED, unchanged | — |

### 5.2 Persistent readiness (D4-43 §32), reported separately

1. **Corrected preparation mechanisms:**
   - exact validated-byte medium handoff and the guard-produced medium descriptor;
   - fixed, origin-checked host GitHub CLI with environment-override refusal, allow-listed child environment, bounded
     observation, retirement and output cap;
   - guest admission of exactly one matching medium;
   - generation high-water marks;
   - stale-compiled-artifact stamp;
   - attachment ledger and provenance cross-check;
   - export membership, volume, destination and COMPLETE publication;
   - cleanup per-guest authority and identity scope;
   - every recorder admitted through `PersistentRequests.admit`;
   - rebuild lineage;
   - saved-state counting;
   - independent ceiling and floor admission.
2. **Builder-verified synthetic controls:**
   - Java self-checks: 603 on Windows locally; hosted results in §5.3;
   - CP-04 PowerShell controls: 53;
   - CP-05 controls: 43;
   - FC-06 controls: 23 (unchanged);
   - bootstrap self-test: 9;
   - `SafeUnzipSelfTest`: 31.

   Synthetic controls are **not** actual host-to-guest verification.
3. **Owner trust-boundary prerequisites (not verified by the builder):**
   - who may write the `GAS_GATEB_PV` repository variable (owner account and repository permissions);
   - that the host GitHub CLI is authenticated as the owner login `Rebowitz` on the owner's host account;
   - that only the owner's host operators can run 07 and attach media.

   These are listed in `gateb/vm/README.md` ("Owner verification required").
4. **Actual host and guest admission prerequisites:**
   - provisioning and enrolment by machine digest;
   - the attachment ledger of a real medium;
   - guest admission of a real medium;
   - the executing artifacts at the point of use.

   All of these need separately authorized persistent operations.
5. **Unexecuted persistent behavioural obligations:**
   - V-H 5 and 6;
   - D-8 host and boot identity;
   - old-token classification;
   - affirmative termination;
   - PID reuse;
   - operator and service-account context;
   - durable before/after evidence;
   - Linux mask and unit-layout restoration;
   - interrupted entry and rollback;
   - dependency/manual-start refusal;
   - positive restart;
   - Windows stalled copy.
6. **Required future named authorizations:**
   - provisioning;
   - enrolment;
   - recording;
   - resume;
   - export;
   - cleanup;
   - any clone (also needs the resource decision);
   - calibration;
   - legacy-token reconciliation (if ever).

### 5.3 D4-43 hosted verification (HARNESS SHAKEDOWN and ordinary CI; NOT GATE B EVIDENCE)

| Run | Head | Outcome |
|---|---|---|
| CI 48729493215 | `293b0e6` | all four cells PASS: Linux 466 + 411 per cell, Windows 475 + 411 per cell = **3,526** executions, 0 failures/errors/skips. Both Windows service tests: every CP-01 control. Both Linux systemd tests. |
| Gate B 48729493224 (`sd-20261211-38`) | `293b0e6` | Prepare ubuntu and windows PASS (603 self-checks each; CP-04 53, CP-05 43, FC-06 23; bootstrap 8 or 9, SafeUnzip 31). **W16: P1 1–8, V-R, F-T, Proof 2 (f) and placement controls PASS.** W18 identical. L16/L18 lost (HTTP 429). AU-6 legacy: attempt 1 HTTP 429, attempt 2 complete. GAS-P4-033 bookkeeping INVALID on `(p) backend identity` (out of schedule). |
| Gate B 48729493224 attempt 2 | `293b0e6` | Re-run of the failed AU-6 job (complete). GitHub also re-ran its dependent shakedown jobs on all four cells: W16 and W18 identical to attempt 1; **L16 and L18: P1 1–8, V-R, F-T, Proof 2 (f) PASS**; `(p) backend identity` INVALID everywhere (GAS-P4-033). |
| CI 48735073432 | `4a835c5` (final; includes `b3307f4`) | all four cells PASS: 466/475 + 411 per cell = 3,526. Windows: 8 CP-01 control lines and the worker recovery. Linux: systemd graceful. |
| Gate B 48735073438 | `4a835c5` | Prepare ubuntu and windows PASS (603 self-checks; FC-06 23, CP-04 53, CP-05 43; bootstrap 8 or 9; SafeUnzip 31). AU-6 lost to HTTP 429 (artifact 16498085998, 2,064 bytes; not retried). No shakedown. |
| earlier D4-43 runs | `a2a1e31`…`aca3b0f` | adverse results preserved: CP-01 test-premise failures (CI 48712530854, 48715005262); GAS-P4-028 (CI 48720024725); GAS-P4-029 (Gate B 48724150131); HTTP 429 (48724150131 AU-6, 48729290338 Prepare/ubuntu); CI 48729290352 cancelled by the next push |

Retrieval: `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-43.csv` (16 artifacts, 288,640,585 bytes).

**Owner decisions remaining (D4-43):**
- the V-H(6) Windows clone resource decision (procedure §3.3);
- Revision 4 adoption (separate);
- the persistent-preparation authorities (after independent review);
- whether an independent filtered re-observation of GAS-P4-033 is wanted.

Holds unchanged.

## 6. D4-44 corrective work (2026-12-12; builder statuses, pending independent review)

D4-44 corrects D4-43-IR-01, IR-02 and IR-03 under the owner-approved D4-44A–J. The independent D4-43 dispositions
govern; the builder closes nothing.

### 6.1 Findings → D4-44 work → builder status

| Finding | Work | Commit | Builder status |
|---|---|---|---|
| D4-43-IR-01 (with the GAS-P4-008 AppDir remainder) | CP-01: native AppDir admission before privileged use; protected creation; no existing wrapper executed | `d8ed670` | BUILDER-CORRECTED; hosted W16 and W18 controls (§6.3) |
| D4-43-IR-02 (with the FP-IR-01 and GAS-P4-012 parts) | CP-02: owner-approved schedule and retention contract binding recording, export and cleanup | `48b5583` | BUILDER-CORRECTED (synthetic; preparation only) |
| D4-43-IR-03 (with the GAS-P4-017 and GAS-P4-012 parts) | CP-03: effective authenticated limits, a complete fail-closed inventory and admission at every storage transition | `d8be341` | BUILDER-CORRECTED (synthetic; preparation only) |
| PREP-001 | CP-05: Revision 5 D item 8 (PROPOSED — NOT ADOPTED) | `86b77f9` | proposal only |

### 6.2 Persistent readiness (D4-44 §60): six classes

**Admission-only work versus evidence-bearing persistent recording.** These are separate stages:
- *Admission-only* covers the guard's admission of an owner-approved record, the owner trust-boundary observation,
  provisioning and enrolment, an attached authority medium, and the guest's admission of it. It produces no evidence
  bearing on any schedule.
- *Evidence-bearing persistent recording* starts only after the schedule, attempt identities, expected members, VM
  identity and authority generation are frozen (Revision 5 D item 8). Export, retention and cleanup are verified
  against that schedule.

**Neither stage is authorized.**

| Class | Previously accepted elements | D4-44 changes | Builder verification | Remaining independent review | Remaining owner prerequisites | Remaining actual observations | Responsible | Required authority | Stage blocked until satisfied |
|---|---|---|---|---|---|---|---|---|---|
| 1. Corrected preparation mechanisms | Medium handoff and descriptor; host CLI admission; single-medium guest admission; generation high-water marks; attachment ledger; recorder admission; rebuild lineage; saved-state counting (D4-43 review §6) | AppDir admission (CP-01); schedule, attempt, export-coverage, retention-receipt and cleanup-reconciliation binding (CP-02); effective limits, complete inventory, admission at every transition and `08-StartGuest.ps1` (CP-03) | §6.3 | the three corrections | none beyond class 3 | none (preparation) | builder; independent reviewer | none to review | admission-only stage |
| 2. Builder-verified synthetic controls | Self-checks 603; CP-04 53; CP-05 43; FC-06 23; bootstrap 9; SafeUnzip 31 | Self-checks **674** (+71 `Cp02Controls`); **CP-03 75** (new); CP-05 **44** (+1 for the new script `08-StartGuest.ps1`); CP-04 53 and FC-06 23 unchanged | Guarded preparation 48942530758: 674 on both OSes; Windows CP-03 75, CP-04 53, CP-05 44, FC-06 23 | controls' discriminating power | none | Synthetic controls are **not** actual host and guest verification | builder; independent reviewer | none | admission-only stage (independent acceptance needed) |
| 3. Owner trust-boundary prerequisites | Trust model D4-43 §24/§25 (README "Authority trust boundary") | Read-only procedure `docs/PHASE-4-WP1-GATE-B-OWNER-TRUST-BOUNDARY-PROCEDURE.md`: 14 items, commands, expected observations, evidence format, refusals. **Not performed.** | none (procedure only) | the procedure | perform items 1–14; the item-12 credential position | the owner's observation itself | **owner** | none to observe; any change is separate | admission-only stage |
| 4. Actual host/guest admission prerequisites | Synthetic chain only | Admission now also requires the frozen schedule (`schedule_sha256`) and per-transition resource admission under effective limits | none actual | — | approve a record, schedule and media; set the digest | host identity, guest identity, attached medium, execution inputs (Revision 5 D item 8) | owner, then operator | separately authorized admission-only stage | evidence-bearing recording |
| 5. Unexecuted persistent behavioural obligations | Listed in §5.2 item 5 | none executed | none | — | — | all of the §6.4 obligations | owner-authorized operator | separate persistent schedules | formal Gate B |
| 6. Required future named authorizations | §5.2 item 6 | adds the frozen schedule and the retention receipt (`GAS_GATEB_RETENTION_APPROVED`) as owner-approved inputs | — | — | each authorization by name | — | **owner** | each named operation: provisioning, enrolment, admission, recording, resume, export, retention, cleanup; any clone (resource decision); calibration; legacy reconciliation (if ever) | each named stage |

### 6.3 D4-44 hosted verification (ordinary CI and guarded preparation; NOT GATE B EVIDENCE)

| Run | Head | Outcome |
|---|---|---|
| CI 48938912739 | `d8ed670` (CP-01) | All four cells PASS: Linux 466 + 411 per cell and Windows **476** + 411 per cell, **3,528** executions with 0 failures, errors or skips. W16 (job 150518862331) and W18 (job 150518862671) each show 17 CONTROL lines, including the previous AppDir primitive refused, 8 AppDir refusals before any privileged use (no change, no service, no wrapper run), fresh AppDir protected, and reinstall with SCM removal and no wrapper run. |
| Gate B 48938912742 | `d8ed670` | Prepare ubuntu and windows PASS (603 self-checks each; FC-06 23, CP-04 53, CP-05 43); AU-6 legacy complete. No shakedown. |
| CI 48942530740 | `d8be341` (final executable) | All four cells PASS with the same counts, **3,528**. W16 (job 150530657005) and W18 (job 150530656945) each show 17 CONTROL lines. |
| Gate B 48942530758 | `d8be341` | Prepare windows (job 150530657049) and ubuntu (job 150530657170) PASS: **674** self-checks each. Windows also: FC-06 23, CP-04 53, CP-05 44, **CP-03 75**. AU-6 legacy complete (artifact 16603680294). AU-9 guard PASS. Proofs and shakedown skipped. |

Count changes:
- Ordinary CI: 3,526 → 3,528 (+2): `WindowsInstallerChainAdmissionTest.applicationDirectoryTrustsNeitherTheCallingAccountNorItsEntriesOwners`, one per Windows cell.
- Guarded self-checks: 603 → 674 (+71): `Cp02Controls`.
- PowerShell controls: CP-03 75 (new); CP-05 43 → 44 (the per-script structural check now also covers `08-StartGuest.ps1`).

Retrieval: `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-44.csv` (10 artifacts, 121,374,936 bytes). Owner-side preservation of these
artifacts has **not** occurred. Runs on the records head after this commit are reported in the consolidated report.

No hosted shakedown was dispatched in D4-44 (none authorized). There was no W16 repeat and no GAS-P4-033 run.

### 6.4 Remaining persistent and formal obligations (D4-44 §61; preserved)

The following remain outstanding:
- V-H(5) and V-H(6);
- D-8 and actual host and boot identity;
- old-token classification;
- affirmative process termination;
- applicable PID reuse;
- Linux persistent mask and unit-layout restoration;
- interrupted entry and rollback;
- manual and dependency-start refusal;
- positive restart;
- B-7 persistent evidence;
- actual host/guest authority-medium admission;
- actual executing artifact and configuration binding;
- recording and resume;
- evidence completeness;
- export and retention;
- scoped cleanup;
- Windows native rename;
- Windows stalled-copy calibration;
- applicable formal proof;
- AU-7 deferred NFS obligations.

The Windows real-kernel copy requirements are preserved:
- an actual product-path pending write;
- an attributable file, offset and length;
- the actual process and thread identity;
- the start, end and status;
- live-owner refusal;
- a termination request during the pending write;
- affirmative termination;
- the post-release bytes and namespace;
- recovery.

Artificial delay, slow throughput, buffering or native-only I/O does not substitute for these. No calibration is
authorized.

**Owner decisions remaining (D4-44):**
- independent review of D4-44;
- the V-H(6) Windows clone resource decision (procedure §3.3, §00);
- Revision 5 adoption (separate);
- performing the trust-boundary procedure;
- the admission-only stage authorization;
- whether enrolment output becomes a scheduled case (issues.md, D4-44 builder notes).

Holds unchanged.

## 7. D4-45 corrective work (2026-12-13; builder statuses, pending independent review)

D4-45 (owner-approved D4-45A–K) corrects the five engineering findings of the D4-44 independent review. The
independent D4-44 dispositions govern; the builder closes nothing. Each correction below is **BUILDER-CORRECTED,
PENDING INDEPENDENT REVIEW**.

### 7.1 Findings → D4-45 work → builder status

| Finding (independent status) | Work | Commits | Builder status |
|---|---|---|---|
| D4-43-IR-01 (PARTIALLY CLOSED, MAJOR) | CP-01: native AppDir/DataDir separation before any mutation; all grants by deterministic SIDs, then the final application trust check, then the first wrapper execution | `b07ad80`, `66ed40c`, `a0d4577`, `2408533` | builder-corrected, pending independent review (hosted Windows controls, §7.3) |
| D4-43-IR-02 (PARTIALLY CLOSED, MAJOR) | CP-02: durable host `LAUNCHED` registration; export provenance against the record, schedule and ledger; registered-without-evidence is UNRESOLVED; successor continuation refused (deferred) | `c740017`, `dce5060` | builder-corrected, pending independent review (composition C) |
| D4-43-IR-03 (PARTIALLY CLOSED, MAJOR) | CP-03: complete inventory including VM configuration, checkpoint and paging locations and Saved-state files; attributed absence only from the prior cleanup ledger; admission bound to operation and guest, immediately before each mutation | `dce5060` | builder-corrected, pending independent review (composition E) |
| D4-44-IR-01 (OPEN, BLOCKING) | CP-04: `stage=provision` with the explicit empty evidence contract (`schedule_sha256=none`), operations media, provision and setup only, zero recorder privilege | `c740017`, `dce5060` | builder-corrected, pending independent review (composition B) |
| D4-44-IR-02 (OPEN, BLOCKING) | CP-05: an immutable, digest-identified deletion plan derived from the verified receipt, consumed line by line; mode explicit; identity re-check per target | `c740017`, `dce5060` | builder-corrected, pending independent review (composition D) |
| GAS-P4-034 (builder, MAJOR) | `08-StartGuest.ps1` record/resume admission | `c740017`, `dce5060` | builder-corrected, pending independent review |
| GAS-P4-035 (builder, MAJOR) | `--data-path` parse failure and stale assertion in the first CP-01 commit (fail-closed) | `66ed40c`, `a0d4577` | builder-corrected; hosted result in §7.3 |
| GAS-P4-036 (builder, MAJOR) | `icacls` cannot grant to unregistered service SIDs once grants precede registration (fail-closed) | `2408533` | builder-corrected; hosted result in §7.3 |

The thirteen broader partial findings are unchanged and keep their outstanding operational obligations:
- GB-IR-01, GB-IR-03, GB-IR-06;
- PREP-001, PREP-006, PREP-007, PREP-009, PREP-011;
- GAS-P4-007 (the nonblocking historical residual), GAS-P4-008, GAS-P4-012, GAS-P4-017;
- FP-IR-01.

The 38 closed findings remain protected by the unchanged regression suites (§7.3).

### 7.2 Persistent readiness: six classes (D4-45 §47)

Admission-only readiness does not imply evidence-bearing readiness. **No stage is authorized.**

| Class | Established condition | Supporting evidence | Remaining condition | Responsible | Required authorization | Blocked or affected stage |
|---|---|---|---|---|---|---|
| 1. Corrected mechanisms | Five engineering corrections and GAS-P4-034/035, implemented on one authoritative representation per concern (design note §3) | Commits above; design note | Independent review of the corrections; deferred mechanisms (§7.4) stay unsupported | builder; independent reviewer | none to review | admission-only stage |
| 2. Synthetic and hosted controls | Compositions A–E executed through the production functions with only external effects seamed; ordinary CI and guarded preparation (§7.3) | Self-checks 760 per OS (`Cp45Controls` included); PowerShell CP-45 35, CP-03 90, CP-05 44, CP-04 53, FC-06 23; hosted installer controls | Manufactured and hosted observations are not actual host, Hyper-V, guest, medium, export, retention or cleanup behavior. Seams replace the owner channel, Hyper-V cmdlets, volume and operator input. | builder; independent reviewer | none | admission-only stage (independent acceptance) |
| 3. Owner trust boundary | Procedure refined for all 14 independent observations; credential decision note (A, B, C); enrolment procedure | `docs/PHASE-4-WP1-GATE-B-OWNER-TRUST-BOUNDARY-PROCEDURE.md`, `…-CREDENTIAL-SEPARATION-DECISION-NOTE.md`, `…-ENROLMENT-EVIDENCE-PROCEDURE.md` | Perform items 1–14; decide option A, B or C; establish writer and operator populations (UNRESOLVED otherwise); verify credential custody | **owner** | none to observe; any credential or permission change is separate | admission-only stage; independent retention approval |
| 4. Actual host and guest admission | none (synthetic chain only) | — | Host capacity and identity; resource inventory; VM GUID; guest identity; boot; witnessed enrolment receipt; approved media; attached authority medium; execution inputs at point of use | owner, then operator | separately authorized admission-only stage | evidence-bearing recording |
| 5. Persistent behavior | none executed | — | Every obligation of §7.4 | owner-authorized operator | separate persistent schedules | formal Gate B |
| 6. Named authorization | none granted | — | Each by name: admission-only (provisioning, media, enrolment, medium admission); recording; resume; export; retention approval; cleanup (full or scoped); any clone (resource decision); calibration; legacy reconciliation (if ever); formal proofs (AU-9) | **owner** | each named operation | each named stage |

### 7.3 D4-45 hosted verification (ordinary CI and guarded preparation; NOT GATE B EVIDENCE)

Recorded in the D4-45 consolidated report and in
`test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-45.csv` (classification: CI AND GUARDED PREPARATION — NOT GATE
B EVIDENCE). Adverse runs are retained:
- CI 49082207132 on `b07ad80`: a stale assertion. The guarded AU-6 job hit HTTP 429.
- CI 49083520694 on `1a42467`: the unregistered `--data-path` option.
- CI 49085881681 on `cb2bbdb`: `icacls` cannot grant to the unregistered service SIDs. The guarded AU-6 job on that head hit HTTP 429 again.

No shakedown was dispatched (none authorized). There was no W16 repeat and no GAS-P4-033 run.

**Final results (head `ff6196f`; executable content identical to `f87ff5f`, the final executable commit).**

| Run | Outcome |
|---|---|
| CI 49091443956 | All four cells PASS with 0 failures, errors or skips: Linux 882 per cell (471 product + 411), Windows 892 per cell (481 + 411), **3,548** in total. The +20 over D4-44's 3,528 is `WindowsInstallerSeparationTest` (5 per cell). W16 (job 151008662601) and W18 (job 151008662623) each show 29 CONTROL lines (D4-44: 17). The 12 new lines cover: separation (equal; AppDir in DataDir; DataDir in AppDir; AppDir in logs; case, trailing-dot, 8.3 and subst aliases), all refused before any mutation, with no service and no wrapper run; disjoint admission; the overlapped tree admitted before the service grant and refused natively after it (naming the service SID); installer order. Fresh install and reinstall are unchanged. |
| Gate B 49091443915 | Prepare windows (job 151008662313) and ubuntu (job 151008662291) PASS: **760** self-checks each (D4-44: 674). Windows also: FC-06 23, CP-04 53, CP-05 44, **CP-03 90** (75), **CP-45 35** (new). AU-6 legacy complete (artifact 16667011018). AU-9 and shakedown guards PASS; proofs and shakedown skipped. |

Count changes from D4-44:
- **Self-checks +86 (674 → 760).** `Cp45Controls` (compositions B, C and D), plus FC-05 provision negatives, less the retention tests moved from `Cp02Controls`.
- **CP-03 +15 (75 → 90).** VM locations, attributed absence, malformed lines, Saved files, external locations, guest binding and the module-function admission checks.
- **CP-45 35 (new).**
- **Ordinary CI +20 (3,528 → 3,548).**

### 7.4 Deferred mechanisms and preserved obligations (D4-45 §48)

**Deferred by D4-45.** Each is unsupported and refused conservatively, with no readiness credit:
- cross-generation successor continuation (a `supersedes` other than `none` is refused);
- Saved-state VM resume (`08` refuses a Saved guest);
- interrupted-cleanup reconciliation (refused, reporting the exact prior plan and outcomes; `reconciled_cleanup_ledger` must be `none`);
- Git-backed remote retention durability (refused);
- cleanup under provision authority (none exists);
- the final cleanup of a two-schedule Linux→Windows lifecycle (owner decision);
- binding of the enrolment receipt digest inside the record or schedule format (procedural index only).

**Preserved obligations** (all outstanding):
- V-H(5) and V-H(6);
- D-8 host and boot identity;
- old-token classification;
- affirmative process termination;
- PID reuse;
- persistent Linux mask and exact unit-layout restoration;
- interrupted entry and rollback;
- manual and dependency-start refusal;
- positive restart;
- B-7;
- actual authority-medium admission;
- actual execution-input binding;
- persistent recording and resume;
- evidence completeness;
- export;
- durable retention;
- scoped cleanup;
- Windows native rename;
- Windows real stalled-copy calibration (the real-kernel requirements of §6.4 unchanged);
- formal Gate B proof execution;
- the deferred AU-7 NFS obligations.

**Revision 5 incorporation (CP-07): not performed.** It stopped before publication; see
`docs/PHASE-4-WP1-GATE-B-D4-45-CP07-INCORPORATION-STATUS.md`.

Holds unchanged:
- AU-9 NOT AUTHORIZED;
- Gate B UNACCEPTED;
- Gate C NOT AUTHORIZED;
- WP2 HOLD;
- persistent operations NOT AUTHORIZED.

## 8. D4-45 independent dispositions (D4-46, 2026-12-13; independent review governs)

The independent D4-45 review ([`PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md); 44,352 bytes, SHA-256 `db38538c…5471f`) and the owner's D4-46 decisions
(`PHASE-4-DECISIONS.md`) supersede the builder statuses of §7.1 and §7.2, which are retained as history.

### 8.1 Package and finding dispositions

| Package | Independent disposition | Finding | Independent status |
|---|---|---|---|
| CP-00 | ACCEPT WITH NONBLOCKING FINDINGS; realized composition requires D4-45H escalation | — | — |
| CP-01 | ACCEPT | D4-43-IR-01 | CLOSED |
| CP-02 | REVISIONS REQUIRED | D4-43-IR-02 | PARTIALLY CLOSED |
| CP-03 | REVISIONS REQUIRED | D4-43-IR-03 | PARTIALLY CLOSED |
| CP-04 | ACCEPT (stage incompatibility correction and manufactured provision boundary) | D4-44-IR-01 | CLOSED |
| CP-05 | REVISIONS REQUIRED (overall lifecycle composition) | D4-44-IR-02 | PARTIALLY CLOSED |
| CP-06 | ACCEPT WITH NONBLOCKING FINDINGS | — | — |
| CP-07 | ACCEPT the stop | — | — |
| CP-08 | ACCEPT WITH NONBLOCKING FINDINGS (prepared procedures) | — | — |
| CP-09 | ACCEPT (records and independently verified original archive) | — | — |

Builder findings GAS-P4-034, -035 and -036: CLOSED. Register: **59 total — 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN**
(`docs/issues.md`, D4-46 section).

### 8.2 Hosted and archive results accepted (D4-46B)
- Ordinary CI: 3,548 (L16 882, L18 882, W16 892, W18 892), zero failures, errors or skips, at executable-equivalent
  run 49091443956 and published-head run 49094502403.
- Guarded preparation: run 49091443915 (executable-equivalent) fully passes. Published-head run 49094502309 is **not
  entirely green**: Linux preparation completed 760 Java checks, then failed Maven dependency resolution on Maven Central
  HTTP 429; Windows, AU-6 and the AU-9 guard passed. Its classification is preserved.
- Archive: 214 original ZIPs, 2,650,646,912 bytes; D4-45 addition 30 originals, 246,646,466 bytes
  (`F:\Claude\GenealogyArchiveSystem\RETRIEVAL-INVENTORY-D4-45-COMPLETE.csv`). Adverse classifications preserved.

### 8.3 Readiness (independent six-class assessment)

| Class | Status |
|---|---|
| 1 Mechanisms | Installer and stage representation corrected. Attempt admission, immediate-effect authority and lifecycle closure require the D4-46C subsystem design. |
| 2 Controls | Hosted installer and Java/PowerShell composition fixtures; no live credit. |
| 3 Owner boundary | Procedures prepared; credential models A and B adopted as direction (D4-46F); no actual verification. |
| 4 Actual admission | **Blocked**: requires a safe interrupted/abandoned-provision retirement path, adjacent resource design and approved host, capacity, media and trust prerequisites. |
| 5 Persistent behavior | **Blocked** for evidence-bearing work; nothing exercised. Obligations of §7.4 unchanged. |
| 6 Authorization | All holds preserved (D4-46H). |

No admission-only or evidence-bearing readiness is claimed. Corrective implementation is not authorized until the
D4-46C design is independently reviewed and accepted (D4-46C, D4-46G).

## 9. D4-46 Assignment 2 governing documentation review (2026-12-14; independent review governs)

- Independent review: [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md), **REVISIONS REQUIRED**, accepted by the owner (D4-46O).
- Feasibility administrative record `d135192779c055346f86524c59bc54898d6741cc`: **ACCEPTED within its reviewed scope** (D4-46O).
- Governing incorporation `4aae551b05fb1edaa5f9cbb87c39328835c43353`: acceptance **withheld**. Builder corrections of
  DOC-01 to DOC-03 are in `b2cbd5836e9a761e9a971c76abb035cea06a5740`; focused independent re-verification (D4-46S) and owner acceptance are pending.
- Documentation findings (DOC-01 to DOC-05) are tracked separately in `issues.md` and are not engineering findings.
  The engineering register is unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).
- The §8.3 readiness classes are unchanged. No admission-only or evidence-bearing readiness is claimed.

## 10. D4-46 Assignment 2 conclusion and Assignment 3 release (2026-12-14)

- Focused independent re-verification: **ACCEPT** (preserved, blob `10a7686d`). DOC-01 to DOC-03 independently closed.
- Owner-accepted: governing `b2cbd5836e9a761e9a971c76abb035cea06a5740`; feasibility administrative
  `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` (D4-46U). See
  [`PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md`](PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md).
- Assignment 3 (concentrated preparation-control subsystem design review) **released, design only** (D4-46V).
- Readiness classes (§8.3) are unchanged. No readiness credit is taken. The engineering register is unchanged at
  43 / 16 / 0 (59).

## 11. D4-46 Assignment 3 design completion (2026-12-14)

- The proposed concentrated preparation-control subsystem design is complete:
  [`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md)
  (blob `1c8b8ab3bdde3abe3c59c45997da580603e5b86d`, 183,205 bytes, SHA-256
  `ceddc264e3f0c21a2e43011392233d5a7b83f17713d1024c9b2b6e08167ed1e7`).
- Status: **PROPOSED — NOT APPROVED FOR IMPLEMENTATION**; not independently reviewed. Assignment 4 (independent
  design review) PENDING, not yet commissioned. Owner design approval PENDING. Corrective implementation NOT
  AUTHORIZED.
- Recommendation: Alternative B (closed-scope succession), with three proposed packages (WP-A, WP-B, WP-C) and
  fourteen provisional owner decisions (SD-DEC-01 to SD-DEC-14). No governing amendment is proposed.
- Readiness classes (§8.3) are unchanged. Design completion grants no readiness credit. Operational authority statuses
  are unchanged. The engineering register is unchanged at 43 / 16 / 0 (59); D4-43-IR-02, D4-43-IR-03 and D4-44-IR-02
  remain PARTIALLY CLOSED.

## 12. D4-46 Assignment 4 conclusion and Assignment 5 release (2026-12-16)

- Assignment 4 independent subsystem design review: verdict **REVISIONS REQUIRED**, owner-accepted (D4-46W).
  Preserved byte-identically at
  [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md)
  (blob `9907758acca85eac1cf1da27e3adbb3bb50aa4f6`, 61,561 bytes, SHA-256
  `934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`).
- Seven design findings, D4-46-SD-IR-01 to SD-IR-07 (5 BLOCKING, 2 MAJOR), are tracked in `issues.md` as a design
  population separate from the 59 engineering findings.
- The original proposed design (blob `1c8b8ab3`) is **not accepted for implementation**. The Assignment 3
  administrative and deliverable population is accepted within its reviewed scope.
- D4-46W to D4-46AH approved. Assignment 5 (concentrated design revision, design only) **released** (D4-46AG). Its
  commission is preserved at
  [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md)
  (blob `5a0aca8c05addf212d956d732d12c10a7e54a2f5`). Assignment 6 (focused independent re-verification, D4-46AH):
  HOLD PENDING EXPLICIT RELEASE.
- Readiness classes (§8.3) are unchanged. No readiness credit is taken. Provision recovery remains a prerequisite
  before live admission-only authority (D4-46AC); no evidence-bearing authority while the enrolment association is
  unverified (D4-46AD). The engineering register is unchanged at 43 / 16 / 0 (59).

## 13. D4-46 Assignment 5 design revision (2026-12-16)

- The preparation-control subsystem design is revised to **Revision 2** (PROPOSED — NOT APPROVED FOR IMPLEMENTATION),
  with a non-normative traceability document
  ([`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md)).
- Proposed corrections for SD-IR-01 to SD-IR-07 await focused independent re-verification (Assignment 6, on hold). No
  finding is closed.
- Readiness classes (§8.3) are unchanged; no readiness credit is taken. The revision names eighteen empirical
  prerequisites (design §32.2, E-1 to E-18), none observed, each with a fail-closed consequence.
- Owner decisions RD-01 to RD-14 are pending. Corrective implementation, persistent operations, trust verification,
  enrolment, recording, export, retention and cleanup remain NOT AUTHORIZED. The engineering register is unchanged at
  43 / 16 / 0 (59).

## 14. D4-46 Assignment 6 conclusion and Assignment 7 release (2026-12-16)

- The Assignment 6 focused independent re-verification
  ([`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md))
  returned **REVISIONS REQUIRED**, which the owner accepted (D4-46AI). The seven design findings are PARTIALLY
  CLOSED (5 BLOCKING, 2 MAJOR). Revision 2 is not accepted for implementation.
- D4-46AJ–AR set the Revision 3 directions (consolidation, authenticated epoch commitment, eliminated delegation,
  earliest controlling deadline, fresh owner pin per transition, two-failure-domain custody, enduring journal,
  planning envelope, one conditional schema). D4-46AS authorizes Assignment 7 (documentation only). D4-46AT approves
  Assignment 8 as the next stage; it is **not released**.
- Readiness classes (§8.3) are unchanged. E-1 to E-18 remain UNVERIFIED. No empirical, operational or Gate B credit
  is taken. Engineering register unchanged: 43 / 16 / 0 (59).

## 15. D4-46 Assignment 7: proposed Revision 3 (2026-12-16; builder record)

- The subsystem design is now **Revision 3**: **PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT
  RE-VERIFICATION**. Traceability is in
  [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md).
  Revision 3 consolidates Revision 2:
  - one writable history with no transfer;
  - one mutation delegation path;
  - one guest activation fact;
  - one controlling deadline;
  - 14 record families.

  It adds a second retention destination and one pinned authority per transition, as the owner directed.
- **Design findings.** SD-IR-01 to SD-IR-07 remain **PARTIALLY CLOSED** (independent, Assignment 6). Builder
  disposition: PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION.
- **Minimum lifecycle, builder determination:** completable *conditionally* (Trace A, design §22).
  - Feasibility-limiting empirical outcomes: E-3 for interruption finality and E-8 for guest clock assurance.
  - Availability prerequisites: two independent retention destinations (E-7, E-19).
- **Readiness classes (§8.3) are unchanged.** Specifically:
  - E-1 to E-19 remain UNVERIFIED, and RD-01 to RD-14 remain owner selections;
  - no empirical, operational or Gate B credit is taken;
  - corrective implementation, persistent operations, trust verification, enrolment, recording, export, retention,
    cleanup and storage acquisition remain NOT AUTHORIZED;
  - Assignment 8 is approved but **not released**;
  - the engineering register is unchanged: 43 / 16 / 0 (59).
