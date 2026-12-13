# Phase 4 WP1 Gate B — D4-45 preparation-control complexity review and design note

**Status:**
- CP-00 design note (D4-45H). The builder wrote it before implementing the affected corrections.
- TEST-ONLY preparation controls. NOT GATE B EVIDENCE.
- It reopens no accepted Architecture C mechanism.

**Basis:**
- The D4-44 independent review (`PHASE-4-WP1-GATE-B-D4-44-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`, SHA-256 `475712c5…11c0d3`).
- D4-45A–K (`PHASE-4-DECISIONS.md`).
- Inspected source: `c92786e` (= D4-44 final executable `d8be341` for every executable file).

## 1. Existing production composition (as inspected)

| Stage | Entry point | Authoritative input | Where a caller or downstream step reinterprets it |
|---|---|---|---|
| Windows installation | `deploy/windows/install-services.ps1` | `-AppDir`, `-DataDir`; native chain rule (`WindowsTrustedChain --mode=application/existing/runtime`) | AppDir is admitted (line 99) **before** the DataDir grants (183–195). The wrapper runs `install` (173) **before** those grants. Nothing relates the AppDir path to the DataDir path. |
| Host preparation | `01-CreateFolders.ps1` (`setup`), `03-CreateVms.ps1` (`provision`) | Record `stage`, `guests`, `operations`, `schedules`; `schedule_sha256` | `PersistentGuard` requires a provision record to have `schedules=none` and unprovisioned guests. `withSchedule` then requires a non-empty schedule of enrolled guests. **No provision record can be admitted** (D4-44-IR-01). |
| Enrolment | `MachineDigestMain` (guest, read-only) | None (an operator transcription) | Nothing binds the observed digest to a VM GUID, boot or witnessed capture (CP-08). |
| Authority admission | `PersistentGuard.evaluate(Path, Request)` → `PersistentGuardMain` → `Assert-GateBAuthority` | Record bytes + owner channel digest + schedule bytes | Every consumer receives a verdict that always assumes a schedule (`PersistentGuardMain` dereferences `v.schedule()`). |
| Guest start | `08-StartGuest.ps1` (`setup`, `record`, `resume`) | Host-side request with schedule `-` | For `record` and `resume`, the guard admits host operations without a schedule only for `media`, `provision`, `setup`, `authority`, `checkpoint`, `export` and `cleanup`. **Starting a guest for `record` or `resume` is therefore always refused** (builder finding, §2.2). A Saved guest is refused only generically, although the procedure describes resume. |
| Attempt registration | `PersistentRequests.openAttempt` (guest) | Guest evidence-volume directories | The only record of an attempt is the guest's own directory. Nothing on the host shows that an attempt was launched, so the newest attempt can vanish (D4-43-IR-02). |
| Recording / resume | `VmIdentityRecord`, `VmVhRecord`, `FreezeCli`, `VhProbe` through `PersistentRequests.admit` | Schedule case, phase, recorder, guest, medium | Accepted (D4-44). |
| Export | `06-ExportEvidence.ps1` → `EvidenceMain export-verify` | Schedule population of the current schedule id only | The admission fields `BUILD_SHA256`, `SCRIPTS_SHA256` and `JDK` are parsed but never compared. Admission-shaped files that are not a phase are skipped. Another schedule's directory on the same volume is ignored (concealment). |
| Retention | `EvidenceMain receipt` / `cleanup-verify` | Receipt (owner digest), the export manifests (`exact` only), Git commit object + **local** `origin` | Retained bytes are verified for `SHA256SUMS-exact.txt` / `exact` only. Git "durability" is a local object plus a URL string. |
| Cleanup | `09-Cleanup.ps1` | Targets from `-OnlyVm` or all names | Java infers the mode from the number of guests (one guest = scoped). PowerShell takes its own branch (`-not $OnlyVm` ⇒ global) and recursively removes `Evidence`, `ISO`, `Authority` and the guest folders: **the deletion population is not the verified population** (D4-44-IR-02). |
| Resource admission | `Assert-GateBStorage` (01, 03, 05, 06, 07, 08, 09) | Effective limits from the admitted record; the inventory | Only attached disks are checked. A Saved guest's state is assumed to be counted. `ExpectedAbsent` is any name absent now. Malformed `vm-ids` lines are skipped. `07` creates `Authority` **before** admission. `09` asks for confirmation **after** admission (a stale admission). The guest is not bound (D4-43-IR-03). |

### 1.1 Where validation is duplicated or contradictory

| # | Problem | Locations |
|---|---|---|
| 1 | Stage requirements contradict each other. | Guard: provision = no schedules and unprovisioned guests. Schedule: non-empty cases and enrolled guests. |
| 2 | Host-side operation scope is defined twice, inconsistently. | `PROVISION_OPERATIONS` and `RECORD_OPERATIONS` do not match the `scheduleFree` set used by `08`. |
| 3 | Cleanup scope is represented three times. | PowerShell `-OnlyVm` and `$targets`; Java "one guest ⇒ scoped"; the PowerShell recursive-removal branch. |
| 4 | Retained-byte verification exists twice. | PowerShell `Test-GateBManifest` (only `exact`) and Java `manifestProblems` (only `exact`). Neither covers `published`, `POPULATION.txt`, `COMPLETE` or the host ledgers. |
| 5 | Successor continuation is half supported. | The schedule accepts `supersedes`. The guest, export and cleanup paths assume a single schedule root. |
| 6 | Absence has two meanings. | Inventory "expected absent" (caller-named) and the retired-GUID ledger (attributable). |

## 2. Inconsistencies

### 2.1 Identified by the independent reviewer (Codex)

- **D4-43-IR-01 (remaining):**
  - no AppDir/DataDir separation;
  - final AppDir rights are not verified before the wrapper runs;
  - an overlap with `DataDir\logs` receives a service Modify right after admission.
- **D4-43-IR-02 (remaining):**
  - no cross-generation continuation;
  - no durable launch registration (the newest attempt is undetectable);
  - build, scripts and JDK are not compared at export;
  - admission-shaped members are skipped.
- **D4-43-IR-03 (remaining):**
  - Saved state, configuration, checkpoint and paging locations are not established;
  - `ExpectedAbsent` is permissive;
  - malformed ledgers are skipped;
  - `07` creates the directory before admission;
  - `09` takes its admission before confirmation;
  - no guest binding;
  - Saved-state resume is described but not implemented.
- **D4-44-IR-01:** no valid provision-stage combination.
- **D4-44-IR-02:**
  - the cleanup mode is inferred from the guest count;
  - global recursive deletion;
  - `exact`-only receipt;
  - a local Git origin is treated as durability;
  - destination redirection is not refused.

### 2.2 Found by the builder during this review (recorded in `docs/issues.md`, D4-45 section)

- **GAS-P4-034 (builder, MAJOR, same class as D4-44-IR-01).** `08-StartGuest.ps1 -Operation record|resume` calls the host guard with schedule `-`. `PersistentGuard` admits a host request without a schedule only for operations other than `record` and `resume`, so starting a guest for recording or resume can never be admitted. Every recorder start therefore depends on a path that always refuses.

## 3. Simplified composition

The correction uses one authoritative representation per concern. Each is produced once, carried unchanged through execution and consumed without reinterpretation. No new subsystem, dependency, privilege or authority channel is introduced.

| Concern | Single authoritative representation (owner-approved bytes unless stated) | Consumers (must not reinterpret) |
|---|---|---|
| **Stage** | The record key `stage`, plus a stage-specific evidence contract, all inside the existing owner-digest-bound record. **`stage=provision`:** `schedule_sha256=none` (the explicit empty evidence contract), `schedules=none`, every guest `unprovisioned`, operations ⊆ {`media`, `provision`, `setup`}. No schedule file may be present (an inserted contract is refused). The verdict carries no schedule, and no export, retention, cleanup, authority-medium or recorder operation exists in that stage. **`stage=record`:** unchanged (an enrolled schedule is required). | Guard; `PersistentGuardMain` (prints `ADMITTED stage=` and `schedule_id=none`); `EvidenceMain` (refuses without a schedule); every `gateb/vm` script. |
| **Host operation scope** | One table, `HOST_OPERATIONS_WITHOUT_SCHEDULE` = every host operation (a host step never records). Recorders always name the schedule through their admitted recording. | Guard. |
| **Evidence population** | The single-generation schedule (supersession **deferred**; a schedule with `supersedes` ≠ `none` is refused). Plus the **host authority ledger** `Authority\attachments.txt`, where `08` appends a durable `LAUNCHED` registration of exactly which scheduled attempts may run, before `Start-VM`. | Guest admission (unchanged), `export-verify`, receipt, cleanup plan. |
| **Retention population** | The receipt (owner digest) lists: the mode; the guests and GUIDs; every file of every export directory in scope (`exact`, `published`, the manifests, `POPULATION.txt`, `COMPLETE`); the host ledgers (`attachments.txt`, `vm-ids.txt`); the destination volume serial. | `cleanup-plan`. |
| **Deletion population** | An immutable **deletion plan** derived by Java from the verified receipt: the exact VMs (name and GUID), the exact files (relative path, size and identity: disk id, SHA-256 or VM GUID) and the directories to remove only when empty. It is digest-identified. Java writes it create-new at the destination with a `CLEANUP-STARTED plan=<sha>` ledger line. | `09-Cleanup.ps1` consumes the plan lines one by one. It has no scope logic of its own. |
| **Transition resource scope** | `Assert-GateBStorage -Operation -Guest`, issued immediately before the mutation, against a complete inventory. The inventory now includes VM configuration, checkpoint and paging locations and Saved-state files. Absence counts only as retirement or attributable removal (`-AttributedAbsence name=guid` from the exact prior cleanup ledger). | 01, 03, 05, 06, 07, 08, 09. |
| **Installer trust** | The native chain rule, applied **after all grants** and **before any wrapper execution**, plus a native AppDir/DataDir separation check before any mutation. | `install-services.ps1`. |

### 3.1 Corrected orderings

- **`install-services.ps1`:**
  1. Separation check; DataDir and AppDir admission.
  2. Creation.
  3. SCM removal; file installation.
  4. **All grants** (by the deterministic ADR-0010 virtual-account SIDs).
  5. Final application and runtime trust check.
  6. Wrapper `install`.
  7. Service SID confirmation; the existing final checks.
- **`07-AuthorityMedium.ps1`:**
  1. Authority and state checks.
  2. **Admission (16 MiB, guest bound).**
  3. Then `New-Item Authority`, the ledger, the stage and the ISO.
- **`08-StartGuest.ps1`:**
  1. Authority (schedule-free host step).
  2. State checks. Saved state is **refused explicitly** (Saved-state resume deferred).
  3. Admission (guest bound).
  4. For `record` and `resume`: a durable `LAUNCHED` registration (Java, append, `DSYNC`) validated against the schedule.
  5. Posture.
  6. `Start-VM`.
- **`09-Cleanup.ps1`:**
  1. Authority.
  2. `cleanup-plan` (verify, print).
  3. **Confirmation.**
  4. **Admission (now).**
  5. `cleanup-start` (re-derive; refuse unless the plan digest is identical; write the plan and STARTED).
  6. Plan-driven deletion, with a per-target identity re-check and a `DELETED` ledger line.
  7. Directories removed only when empty; COMPLETED.

## 4. Invariants

| Invariant | Realised by | Production-path control (composition, §7) |
|---|---|---|
| I-1 Stage compatibility | Provision stage: empty contract, no schedule. Record stage: enrolled schedule. Host steps are schedule-free. | B (positive provision admission up to the `03` boundary); C (record stage still admissible). |
| I-2 Authority confinement | Stage operation sets; guest-side refusal under provision; `Assert-GateBStorage` binds operation **and guest**. | B negatives (13); E guest/operation binding. |
| I-3 Immutable execution identity | Export compares every admission field (build, scripts, JDK, record digest, generation, schedule digest, guest, machine, recorder, operation, phase, attempt, medium descriptor) against the admitted record, schedule and host ledger. | C negatives. |
| I-4 Evidence completeness | Schedule population plus durable host `LAUNCHED` registrations. A registered attempt with no evidence is UNRESOLVED (never erased). An unregistered attempt is a problem. | C. |
| I-5 Preservation/deletion equivalence | Deletion plan ⊆ verified receipt population; explicit mode; plan consumed verbatim. | D. |
| I-6 Adjacent resource admission | Admission immediately before each mutation, after confirmation; complete inventory including VM locations. | E. |
| I-7 Final trust boundary | Final native check after all grants, before wrapper execution. | A (hosted Windows installer CI). |
| I-8 Conservative interruption | Interrupted export stays INCOMPLETE. Registered-but-unpublished attempt is UNRESOLVED. Interrupted cleanup is refused, with its exact prior plan and ledger reported. No automatic retry. | C, D. |

## 5. Deferred functionality (documented as UNSUPPORTED and UNEXECUTED; no readiness credit)

| Deferred | Conservative behavior now |
|---|---|
| Cross-generation successor continuation (D4-45D) | A schedule with `supersedes` ≠ `none` is refused at binding, so no recording, export or cleanup runs under it. Export also refuses an evidence volume holding another schedule's directory, and a host ledger with registrations under another schedule digest. Earlier evidence therefore stays preserved and cannot be concealed or deleted. |
| Saved-state VM resume (§21) | `08-StartGuest.ps1` refuses a Saved guest explicitly. The procedure no longer describes it as supported. |
| Interrupted-cleanup reconciliation | Refused. `cleanup-verify` reports the exact prior plan and per-target outcomes from the ledger. A conflicting ledger is refused as conflicting. `reconciled_cleanup_ledger` must be `none` (reconciliation is an owner procedure, not implemented). |
| Git-backed remote retention durability | The `git:` receipt model is refused: "remote durability not verifiable by this verifier". Only the owner-channel model with byte verification at a non-redirected destination is supported. Physical durability is attested by the owner's approval of the receipt digest, which names the destination volume serial. |
| Cleanup under provision authority | None. A failed provisioning is preserved until a separately authorized record-stage cleanup. |

## 6. Trusted-administration assumptions (unchanged, now stated)

- The host is quiescent apart from the procedure, and its administrators are within the trusted boundary. They can edit host ledgers, and nothing here detects that.
- A privileged guest operator can delete guest-side directories. The host `LAUNCHED` registration makes the loss **visible** (UNRESOLVED); it cannot recover the content.
- Durability of the retention destination is owner-attested.
- Each is an operating prerequisite established by owner verification, not by arithmetic or software.

## 7. Production-path acceptance controls

Seams replace only the external effects: the owner digest channel, the Hyper-V cmdlets, the F: volume and operator input. Production decisions, ordering and scope handling are executed unchanged.

| Composition | Path | Where |
|---|---|---|
| A — installer | Admission → separation → protected install → all grants → final trust → permitted wrapper execution. Overlap negatives with the witness marker. | Hosted Windows ordinary CI (`scripts/ci/service-test-windows.ps1`). |
| B — provision | Authenticated provision record (`PersistentGuard.evaluate(repository, request, reading)`, the same function production uses after reading the owner channel) → `PersistentGuardMain` output → PowerShell `ConvertFrom-GateBGuardOutput` → `Assert-GateBStorage` (bound) → the `03` boundary. | Java selfcheck plus a PowerShell control. |
| C — recording / export | Record authority → `register` (LAUNCHED) → guest `openAttempt` / `closeAttempt` on a manufactured mount → recorder-shaped members → export `verifyExport`. | Java selfcheck. |
| D — retention / cleanup | Receipt → full-member verification → plan → confirmation → admission → `cleanup-start` → plan consumption on a manufactured workspace. | Java selfcheck plus a PowerShell control (`Invoke-GateBCleanup` with effects seams). |
| E — transitions | Inventory (manufactured VM objects with external or Saved locations, malformed ledgers) → limits → mutation boundary. | PowerShell controls through the module functions that the thin `gateb/vm` scripts call. |

**Negative-control comparison.** Each finding has a control that is refused or classified after the correction and that the D4-44 source admits (or mis-scopes). The D4-44 behavior is shown from the source, not by re-running the defective path destructively.

## 8. Expected effect on complexity

**Removed:**
- the guest-count scope inference;
- the PowerShell recursive cleanup branch;
- `Test-GateBCleanupEvidence` and `Test-GateBCleanupScope` (scope now comes from the plan);
- the permissive `ExpectedAbsent`;
- the half-supported supersession path (now one explicit refusal);
- Git origin "durability".

**Added (necessary):**
- the empty provision contract (a few guard lines);
- the `LAUNCHED` registration (one ledger line type and one Java verb);
- the deletion plan (one canonical text and one PowerShell consumer loop);
- inventory location checks;
- the reordering of the installer grants.

**Net effect:** fewer contradictory states (one stage rule, one host-operation rule, one deletion population), with roughly equal code. The thin-script refactor (scripts call module functions) exists so that production orchestration can be executed by controls without copying it.
