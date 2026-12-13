# Phase 4 WP1 Gate B — Checkpoint-free sequential VM procedure (D4-42 FC-07)

**Status:** PREPARED — NOT AUTHORIZED TO RUN. Nothing in this document was executed. No VM, VHDX, checkpoint,
clone, medium or authority record was created, and no host or guest infrastructure was modified. Every operation below
needs a separate owner-approved persistent-preparation record (gateb/vm/README.md Step 7). AU-9 is NOT AUTHORIZED.
Classification of any future result: **PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE.**

Addresses D4-41 review findings FC-07 (`docs/PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md` lines
84 and 86) under the D4-42 continuation (2026-12-10). The auditor's finding text is not restated or altered here.

## 00. D4-44 CP-03 revision (2026-12-12): strict resource admission (D4-43-IR-03)

Revised under D4-44 CP-03 (§27–37). The checkpoint-free Windows approach is preserved unchanged: automatic Windows
checkpoints stay disabled, unexpected checkpoints are refused, and resume, rebuild and source-state-preserving clone
stay distinct (§2.3, §2.4, §3). Nothing was executed; no VM, disk, checkpoint, clone or medium exists.

**Effective limits.** `Get-GateBEffectiveLimits` (gateb/vm/GateBVm.psm1) derives them from the exact admitted record bytes,
which are verified against the digest the guard admitted for the calling operation:
- ceiling = min(140 GiB = 150,323,855,360 bytes, the record's `workspace_gb`);
- floor = max(30 GiB = 32,212,254,720 bytes, the record's `free_floor_gb`).

The following are refused:
- a missing, duplicated or malformed `resources` value;
- `active_guests` other than 1;
- a zero ceiling;
- another operation's admission;
- bytes that differ from the admitted digest;
- a handed-over value that differs from the record;
- expired authority.

No caller argument can set or weaken a limit. Arithmetic is exact [decimal] bytes; negative, non-integral, non-finite or
oversized values are refused.

**Complete inventory.** `Get-GateBInventory` counts:
- every workspace file, including hidden and system files;
- every VHDX/AVHDX disk, including hidden ones, at its remaining growth (capacity − allocation), with complete
  differencing chains inside the workspace;
- every registered Gate B guest, with its saved-state reserve: static memory (maximum memory if dynamic), or 0 if the
  guest is already Saved, because its state file is then in the workspace bytes);
- the number of active guests.

The following are refusal reasons:
- an enumeration or capacity failure;
- an unsupported disk type;
- a reparse point;
- a guest disk outside the workspace;
- a registered but unrecorded guest;
- a recorded guest that is absent without a recorded retirement or an absence the transition names.

An error is never zero.

**Entry points.** Each of the following admits immediately before it, under its own authority:
- 01 folders;
- 03 provision;
- 05 Linux checkpoint;
- 06 export (twice the evidence disk);
- 07 authority medium;
- the new 08 guest start, restart and resume, which counts the guest as active;
- 09 cleanup.

00 and 04 are planning-only and admit nothing. The guest-side growth inside the guests' disks is already counted at
their maximum. A refusal changes and deletes nothing. Quiescence assumption: nothing else writes F: between the
admission and the transition; admission is re-run at every transition, never reused.

**Qualified conditional Windows peak (§35; planning estimates, not host measurements).** These figures attribute the
Windows media (6 GiB) outside the previously counted 18 GiB (ISOs 9, Linux export 4, headroom 5) and count the Windows
saved-state reserve once, separately:

| Phase | Terms (GiB) | Projected (GiB) | Bytes | Margin to 140 GiB |
|---|---|---|---|---|
| W1/W2 provision, enrol, record offline | 18 + 6 media + 80 base + 2 evidence + 6 saved state | 112.0 | 120,259,084,288 | 28.0 |
| W3 *(future, separately authorized)* calibration | W2 + 8 scratch + 0.5 ETW | 120.5 | 129,385,889,792 | 19.5 |
| W4 export | W3 + 4 export | **124.5** | **133,680,857,088** | **15.5** (16,642,998,272 bytes) |

- Original conditional peak (§2.2): 6 + 80 + 2 + 18 + 8 + 0.5 + 4 = 118.5 GiB.
- Conditional saved-state reservation when concurrently applicable: +6 GiB.
- Qualified combined peak: 124.5 GiB, leaving a 15.5 GiB margin.

The saved-state reserve is counted once. A Saved guest's state is in the workspace bytes, and no reserve is added for
it.

The margin is a workspace-ceiling margin, not available host disk space. The live admission counts the actual
ISO bytes, the actual reserves and the effective limits (an authenticated ceiling under 140 GiB lowers the margin;
under 124.5 GiB it refuses W4). The Linux phases (§2.2, L1–L4, peak 64.0 or 106.0 GiB with the optional checkpoint)
already count the Linux saved state once. Each future authorized transition is recomputed live by its admission.

**Clone (§36).** Unchanged and not executed:
- full-copy estimates: 188 / 192 / 200.5 / 268 GiB, none established feasible within the limits;
- the conditional frozen-parent child-growth bound of 19.5 GiB is a planning assumption only, not a live limit.

Any clone needs separate owner authority, actual admission, verified source lineage and distinct guest OS identity. A
fresh rebuild or a different Hyper-V GUID does not satisfy V-H(6).

## 0. D4-43 CP-05 revision (2026-12-11)

Revised under D4-43F / CP-05 (§33–38). The approved host and guest configuration, the enforced limits and the
one-active-guest rule are **unchanged**. What changed:
- **Units.** Every operative figure is now in exact bytes or GiB (2^30 bytes). The enforced limits were already binary,
  because PowerShell's `GB` suffix is 2^30, so the documented units changed but the limits did not.
- **Admission.** The ceiling and the floor are separate refusals (`Test-GateBAdmission`, synthetic controls
  `gateb/vm-controls/CP05-SyntheticControls.ps1`). The saved-state allowance is now counted at every transition.
- **Rebuild lineage.** Resume and rebuild are distinguished (§2.4).
- **V-H(6) clone.** Investigated at the planning level only (§3).

Nothing was executed.

## 1. Fixed parameters (owner assignment)

| Item | Value |
|---|---|
| Host | Windows 10 Pro 10.0.19045, Hyper-V, 16 GB RAM, 4 logical processors |
| Workspace | `F:\GAS-GateB` (absent today; F: NTFS, 170.5 GiB = 183,072,980,992 bytes free when observed read-only on 2026-12-10; re-read live at every admission) |
| Linux guest | `GAS-GateB-Linux`: Ubuntu 24.04 LTS, 2 vCPU, 4 GiB (4,294,967,296 bytes) static, 40 GiB (42,949,672,960 bytes) dynamic system VHDX |
| Windows guest | `GAS-GateB-Windows`: Windows Server 2025, 2 vCPU, 6 GiB (6,442,450,944 bytes) static, 80 GiB (85,899,345,920 bytes) dynamic system VHDX |
| Ceiling | workspace ≤ **140 GiB = 150,323,855,360 bytes** fully grown, *including* the 5 GiB (5,368,709,120 bytes) headroom |
| Floor | ≥ **30 GiB = 32,212,254,720 bytes** free on F: after every fully grown projection |
| Concurrency | one active guest (`Assert-OneActiveGuest`); guests are provisioned **sequentially** |
| Checkpoints | **Disabled** on both guests (§2.3). A Windows checkpoint is never admissible. |

**Independent enforcement.** `Test-GateBAdmission` checks both conditions:

```
projected     = used + step + possible growth + headroom   must be ≤ 150,323,855,360
projectedFree = F: free − step − possible growth − headroom  must be ≥ 32,212,254,720
```

Each condition refuses on its own, and both problems are reported when both fail.
- With 170.5 GiB free, the floor alone admits at most 140.5 GiB (150,860,726,272 bytes) of growth. That is 0.5 GiB
  more than the ceiling, so today the ceiling binds first.
- If F: loses free space to anything else (other files, or an external evidence copy kept on F:), the floor binds
  first.
- Both inputs are re-read live at every admission (`Get-GateBUsageBytes`, `Get-FFreeBytes`).

## 2. Resource admission

### 2.1 Components (§34)

Every component is admitted at its **maximum**, never at its current allocation.

| Component | Admitted as | Where |
|---|---|---|
| Media (ISOs) | actual bytes on disk. Planning figures: Ubuntu 3 GiB, Windows Server 6 GiB. | used bytes (`Get-GateBUsageBytes`) |
| Base system disks (dynamic VHDX) | the maximum size, at creation: 40 or 80 GiB | 03, step bytes |
| Dynamic disk growth | `Size − FileSize` of every VHDX/AVHDX in the workspace | `Get-GateBPossibleGrowthBytes` |
| Evidence disks | 2 GiB each, at maximum | 03, step bytes; then growth |
| Saved state / memory | the guest's static memory, 4 or 6 GiB. Counted at creation (03) and, from D4-43, at **every** later transition for each registered guest. `AutomaticStopAction ShutDown`, so a host shutdown never saves state; static memory, so no smart paging. | 03; `Get-GateBPossibleGrowthBytes` |
| Authority medium | 16 MiB (16,777,216 bytes) per construction; the actual image is smaller | 07, step bytes |
| Scratch (future calibration only) | 8 GiB VHDX at maximum | future step, separately authorized |
| ETW (future calibration only) | 512 MiB (536,870,912 bytes) | future step, separately authorized |
| Temporary files | Host: the 07 staging directory is inside the workspace and inside the 16 MiB. Guest: temporary files are inside the guest's disk, already counted at its maximum. Nothing is written to F: outside the workspace. | — |
| Export duplication | 2 × the evidence disk's maximum (exact copy plus published copy) = 4 GiB per export | 06, step bytes |
| Import duplication | **none** in this procedure: no import is performed. Only the clone analysis (§3) involves an import. | — |
| External evidence storage | must be outside the workspace (09 refuses one inside it). If it is on F:, it reduces F: free space, so the live floor check counts it. A different physical volume is recommended. | `Get-FFreeBytes` (live) |
| Differencing / merge | The single Linux checkpoint's differencing disks are counted at full virtual size. A merge on removal writes into the parent, which is already counted at its maximum. No Windows differencing disk exists. | 05, step bytes; growth |
| Headroom | 5 GiB, inside the ceiling | every admission |

### 2.2 Phase accounting (GiB; every disk fully grown; worst case; planning estimates)

These figures are **planning estimates**, not a measured host admission. The measured admission is the live
`Assert-GateBStorage` projection, recomputed **immediately before every admitted transition**:
- 00 Preflight, 01 folders, 03 provision, 05 Linux checkpoint, 06 export and 07 authority medium each call
  `Assert-GateBStorage` with the bytes of the step;
- 04 Status is the read-only growth check (§2.5).

| Phase | Operation (record stage) | Resident (fully grown) | Projected incl. 5 headroom | Bytes | F: free after (from 170.5) |
|---|---|---|---|---|---|
| P0 | setup, media (provision) | ISOs 9 | 14.0 | 15,032,385,536 | 156.5 |
| L1 | provision Linux + authority medium (provision) | 9 + 40 + 2 + 4 (saved state) + 0.02 | 60.0 | 64,424,509,440 (+16 MiB) | 110.5 |
| L2 | enrol Linux, then record offline (record) | as L1 | 60.0 | as L1 | 110.5 |
| L2c | optional: ONE Linux checkpoint (record, `checkpoint`) | L1 + 42 | 102.0 | 109,521,666,048 | 68.5 |
| L3 | export Linux evidence (`export`) | L1 + 4 | 64.0 (106.0 with L2c) | 68,719,476,736 | 106.5 (64.5) |
| L4 | external copy verified, remove Linux only (`cleanup -Mode scoped`) | ISOs 9 + Linux export 4 + 0.02 | 18.0 | 19,327,352,832 | 152.5 |
| W1 | provision Windows + authority medium (provision) | 18 + 80 + 2 + 6 (saved state) + 0.02 | 106.0 | 113,816,633,344 (+16 MiB) | 64.5 |
| W2 | enrol Windows, then record offline (record) | as W1 | 106.0 | as W1 | 64.5 |
| W3 | *(future, separately authorized)* calibration scratch + ETW | W1 + 8 + 0.5 | 114.5 | 122,943,438,848 | 56.0 |
| W4 | export Windows evidence (`export`) | W3 + 4 | **118.5** | **127,238,406,144** | **52.0** |
| W5 | final cleanup after verified external copies (`cleanup`) | 0 | 0 | 0 | 170.5 |

**Conditional peak 118.5 GiB (127,238,406,144 bytes)** at W4, and only with the future W3 calibration state.
- Conditional workspace margin: 140 − 118.5 = **21.5 GiB (23,085,449,216 bytes)**.
- Minimum F: free: 52.0 GiB, which is 22.0 GiB above the floor.
- Without W3, the peak is 110.0 GiB at the W4 export.

**Reconciliation with the reviewed arithmetic (§34).** The reviewed list gives the same 118.5 GiB from these terms:

  Windows media 6 + base 80 + evidence 2 + previously counted 18 + scratch 8 + ETW 0.5 + export 4

In this table the Windows ISO is part of "ISOs 9", which is inside the previously counted 18 GiB (ISOs 9, Linux
export 4, headroom 5). The separate 6 GiB term here is the Windows **saved-state allowance**. The totals are identical,
but the attribution of that 6 GiB differs. If both the Windows media and the saved state were counted outside the 18
GiB, the peak would be 124.5 GiB with a 15.5 GiB margin; that is still admissible. The live admission counts the actual
ISO bytes and the saved state separately, so it does not depend on this attribution.

### 2.3 Windows checkpoint prohibition (§35)

| Requirement | Mechanism |
|---|---|
| Disable automatic checkpoints | `03-CreateVms.ps1`: `Set-VM -CheckpointType Disabled -AutomaticCheckpointsEnabled $false` at creation |
| Verify absence of unexpected checkpoints | `Assert-GateBVmConfiguration`, at every use: checkpoint type Disabled, automatic off, `Get-VMSnapshot` count 0. The only exception is one Linux checkpoint under an approved `checkpoint` operation. `04-Status.ps1` lists any checkpoints. |
| Refuse checkpoint-dependent operations | `05-Checkpoint.ps1` refuses `GAS-GateB-Windows` before `Checkpoint-VM`; its fully grown Windows projection would be 170 GiB. No script restores, applies or exports a checkpoint. |
| Preserve incomplete evidence before retirement | 06 keeps `INCOMPLETE` with its reason. 09 refuses cleanup on an unlisted or INCOMPLETE export, a manifest mismatch or a `.partial` authority medium, and never removes evidence for headroom. |
| Distinguish resume from rebuild | §2.4 |
| New identity enrolment for an independent rebuild | A rebuild is a new installation, so it has a new machine digest. The guard admits a guest only by the digest enrolled in a current record, so the old record cannot admit it: it needs a new record (and generation) carrying its own enrolment. |
| Separate operation authority | `provision`, `setup`, `authority`, `record`, `resume`, `export`, `cleanup` and `checkpoint` (Linux only) are separate operations of the record. Every script asks for its own operation. |

Nothing here creates or removes an actual checkpoint. This revision does not authorize a Linux checkpoint.

### 2.4 Resume versus rebuild (§35)

- **Resume** continues the *current* guest of a name, under a `resume` operation of a current record. Its VM GUID and
  disks do not change.
- **Rebuild** is a new guest under a previously used name. It happens only after `09-Cleanup.ps1` has removed the
  previous guest, with its evidence exported and verified externally, and recorded `<Name>-Retired <old GUID>` in
  `vm-ids.txt` after `Remove-VM`.
  - `03-CreateVms.ps1` refuses creation (`Test-GateBRebuildLineage -ForNewProvision`) while any recorded GUID of the
    name is unretired.
  - `Assert-GateBVm`, `Assert-GateBEvidenceDisk`, 06 and 09 use the **current**, last-recorded, identifiers
    (`Get-GateBCurrentId`). Before D4-43 they took the first recorded line, so a rebuilt guest would have been refused,
    or matched against the retired guest's identifiers.
  - A second GUID recorded without retirement of the first is refused as an unrecorded replacement.

### 2.5 Growth checks and safe stop conditions (§34)

- **Before every transition:** `Assert-GateBStorage` recomputes the fully grown projection from the live values. It
  refuses with `STOP (<step>): …`, and nothing has changed at that point.
- **During a guest session:** `04-Status.ps1` is the read-only growth check. It prints the projection and, on either
  violation, `STOP CONDITION: …` with exit 1. It never stops, exports or removes anything.
- **On a STOP condition:**
  1. Shut the running guest down cleanly from inside.
  2. Start no new step.
  3. Export nothing new and delete nothing.
  4. Record the projection, and report to the owner.

  The operator does **not**:
  - delete or move evidence, media or exports to make room;
  - reduce an approved disk capacity;
  - raise the ceiling;
  - lower the floor;
  - take a checkpoint.

  09 removes only after verified external copies, under a separate `cleanup` operation.

## 3. V-H(6) clone feasibility (§36; planning level only, nothing executed)

### 3.1 The remaining requirement

V-H test point (6) (plan §5.5) requires a clone that keeps an **attributable relationship to source-derived guest
state**. Its host and guest identity behaviour is recorded as characterisation; `VhEvaluator.clone()` classifies the
result as RECORDED MATCHES or RECORDED DIFFERS, and a clone may match: that is the C-05 residual.
- A fresh reinstall does **not** satisfy it.
- A new Hyper-V VM GUID alone does not establish the OS machine-identity behaviour.

| Item | Requirement |
|---|---|
| Required source state | The enrolled Windows guest after its stage-2 record run (W2), shut down cleanly (Off, no saved state, no checkpoint). Its evidence is exported and verified externally first. |
| Original identity observations (before cloning, in the source) | Recorded by the V-H recorder into the source's evidence: the machine digest (`MachineDigestMain`), `HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid`, the machine SID, the SMBIOS UUID and the computer name. Host side: the VM GUID, and the DiskIdentifier and SHA-256 of the system VHDX. |
| Required preserved state | The source system disk's bytes are unchanged throughout. The SHA-256 is taken when the source is frozen and again after the clone's run; a mismatch is a stop. The source evidence is kept. |
| Required changed state | The clone is a distinct VM with its own VM GUID, SMBIOS UUID and evidence disk. It has no authority medium of the source and no enrolment of the source. |
| Applicable generalization | `sysprep /generalize /oobe /shutdown`, run **inside the clone only**, never in the source. It is a separately authorized operation. Generalization resets the machine SID. Whether `MachineGuid` and the machine digest change is exactly what V-H(6) records; it is not assumed here. |
| Resulting identity observations | The same set as the original, recorded in the clone after generalization and first boot. |
| Expected classification | Not predicted. RECORDED MATCHES and RECORDED DIFFERS are both valid outcomes (the C-05 residual). |
| Required retained evidence | The source's identity record, the clone's identity record, both evidence exports with manifests, and the lineage record. |
| Required source-to-clone lineage | Source VM GUID and system disk DiskIdentifier and SHA-256 → clone VM GUID, the clone's parent path or copy origin, the clone disk's DiskIdentifier, and the operation's authority record and generation. These go in `vm-ids.txt` and the ledgers. No simultaneous guest activity is needed: the source is Off throughout. |

### 3.2 Methods investigated (transition footprints; worst-case accounting)

The current hard admission counts every dynamic or differencing disk at its maximum. That accounting gives these
footprints:

| Method | Transition behaviour (must be established before any use) | Peak | Over 140 |
|---|---|---|---|
| Full copy / `Export-VM` of the Off source at W2 | The export copies the system VHDX, so the source plus a second disk, both counted at 80 GiB maximum, plus the clone's 2 GiB evidence disk | 106 + 82 = **188.0 GiB** (201,863,462,912 bytes) | 48.0 |
| As above, then the clone records and its evidence is exported | + 4 GiB export allowance | 192.0 GiB (206,158,430,208 bytes) | 52.0 |
| A clone alongside the W3/W4 calibration state | 118.5 + 82 | **200.5 GiB** (215,285,235,712 bytes) | 60.5 |
| `Import-VM -Copy -GenerateNewId` from an export | Export plus import is a **second** duplicate. The export folder can be deleted only after the import; a deleted export is no longer a preserved source state unless the source disk itself is kept. | ≥ 188.0 at the import; transiently source + export + import = 106 + 80 + 82 = 268.0 GiB at maximum | ≥ 48.0 |
| In-place import (`Import-VM -Register`) of an export | Registers the export's own files with the **same** VM ID. It cannot coexist with the registered source, and it turns the exported copy into the live clone. It preserves source state only if the source disk is kept separately, which is the full-copy case again. It avoids no duplicate. | as full copy | ≥ 48.0 |
| Frozen-parent differencing clone | The source VM is removed and its system VHDX is kept read-only as the parent. The clone boots from a differencing child, and sysprep runs in the child, so the parent's bytes stay unchanged. Worst-case accounting counts the child at the 80 GiB virtual size. A frozen, read-only parent cannot grow, so it *could* be counted at its actual bytes P, but the current admission still counts it at its maximum, and changing that is a mechanism change not made here. | worst case as full copy: 188.0 / 200.5. With P counted as actual: 120.5 + P at W4 (also limited by the floor at 170.5 free). | fits only if **P ≤ 19.5 GiB** (20,937,965,568 bytes) |
| Fresh reinstall | Does not satisfy V-H(6). | — | not compliant |
| Smaller Windows disk | Changes the approved guest configuration, which is not permitted. | — | not compliant |

**Conclusion.** No compliant method is established within the existing constraints.
- Every method that preserves source state needs, at some transition, the preserved source disk plus a clone disk that
  can grow. Under the enforced worst-case accounting that is at least 188.0 GiB.
- The frozen-parent differencing clone is the only candidate whose footprint could fit. It needs both of these first:
  1. a measurement of the actual size P of the frozen Windows system disk at W2, which is unknown and needs a separately
     authorized provisioning;
  2. a separately reviewed admission rule that counts a verified read-only parent at its actual bytes.
- A Windows Server 2025 installation with the JDK, PostgreSQL and the build is unlikely to fit in 19.5 GiB, but that
  is not established either way.
- Microsoft's transition behaviour for Hyper-V export, import and differencing (copy, ID, locking and merge) is
  recorded here as planning assumptions. It must be established on the host before any use.

### 3.3 Report for the owner (OD-D4-42-FC07-CLONE, refined)

- **Exact remaining requirement:** V-H(6), as in §3.1. It is not waived and not satisfied.
- **Alternatives investigated:** §3.2.
- **Minimum defensible capacity** (worst-case accounting, clone performed before any calibration state):
  - a workspace ceiling of **192.0 GiB**, covering clone creation at 188.0 GiB and the clone's export at 192.0 GiB;
  - **200.5 GiB** if the clone must coexist with the W3/W4 calibration state.
- **Peak transitions:**
  - clone creation at W2: 188.0 GiB;
  - clone evidence export: 192.0 GiB;
  - with the calibration state: 200.5 GiB;
  - copy-based import, transiently: up to 268.0 GiB.
- **Shortfall:**
  - against the 140 GiB ceiling: 48.0 GiB at clone creation, 52.0 GiB with the clone export, 60.5 GiB with the
    calibration state;
  - against the floor at 170.5 GiB free: any peak above 140.5 GiB on F: violates the 30 GiB floor, so additional
    capacity must be on a separate volume.
- **Evidence-preservation implications:**
  - the frozen source disk is lineage evidence, so it must be retained and hashed, not deleted for space;
  - both identity records and the lineage are kept;
  - no source evidence may be removed to make room.
- **Security implications:**
  - the clone must not inherit the source's authority medium, enrolment or admitted record. It is admitted only by its
    own enrolled digest under a new record and generation; the existing guard refuses an unenrolled clone (FC-05
    self-check "clone not enrolled");
  - generalization runs offline (adapter disconnected);
  - a source disk taken out of the workspace would leave the identity-bound admission, so additional storage must be
    brought under the same identity, ACL and admission rules.
- **Recommended separate owner resource decision**, one of:
  - **(i)** authorize, at a later stage, a measurement of P together with a reviewed frozen-parent admission rule;
  - **(ii)** approve dedicated additional storage of at least 52.0 GiB, or 60.5 GiB if the clone coexists with
    calibration, under the same rules, with no change to F:'s floor;
  - **(iii)** keep V-H(6) open as an unexecuted obligation.

  Nothing in this document chooses among these. No clone is executed, no storage is purchased, and the ceiling is not
  raised.
- **Linux:** a full-copy clone (+42 GiB) remains within the ceiling at L2/L3 without a checkpoint (106.0 GiB). It is a
  different guest with its own record entry and enrolment. It is not admissible while the L2c checkpoint exists
  (148.0 GiB).
- **Windows rebuild for later schedules:** for example, the clean guest for stalled-copy calibration. It is a
  checkpoint-free rebuild under §2.4, a new enrolled guest, and it **does not** satisfy V-H(6).

## 4. Sequential procedure (each step separately authorized; nothing authorized now)

All scripts run from the bound clean checkout's `gateb/vm`. A copy elsewhere is refused (FC-05). Each step calls
`Assert-GateBAuthority`, which reads the approved digest only from the owner's repository variable; a set `GAS_GATEB_PV`
is a refusal.

1. **Stage 1 record** (`stage=provision`, `schedules=none`, guests `unprovisioned`, operations
   `media,provision,setup,authority,export,cleanup`). Then run: `01-CreateFolders.ps1`, `02-VerifyMedia.ps1`,
   `03-CreateVms.ps1 -VmName GAS-GateB-Linux` and `07-AuthorityMedium.ps1 -VmName GAS-GateB-Linux`.
   - 03 refuses a medium whose SHA-256, computed immediately before attachment, is not in the record, and a VM whose
     actual CPU, memory, disk, Secure Boot, checkpoint, Guest Service Interface or network posture differs.
2. **Setup** (adapter on the Default Switch only for `setup`; OS, JDK and `git clone` of the pinned commit, then build).
   Then disconnect. In the guest, read the machine digest with `MachineDigestMain` (read-only). No recorder runs in
   stage 1: the guard refuses guest-side requests under `stage=provision`.
3. **Stage 2 record** (`stage=record`):
   - the Linux guest entry carries its enrolled machine digest;
   - the named schedules, `build_sha256`, `scripts_sha256` and `jdk` (from `PersistentBindingMain`);
   - a new authority medium (`07-AuthorityMedium.ps1`).
   Recorders run Offline and read the digest from the medium only.
4. **Export** (`06-ExportEvidence.ps1`, guest Off):
   - the identity-bound evidence disk;
   - one volume, FAT32 for Linux and NTFS for Windows;
   - the run directory only;
   - tree checks before any copy;
   - per-file source and copy hashes;
   - manifest, then COMPLETE (otherwise INCOMPLETE is kept);
   - a separate sanitized `published` copy.
   Copy the export to owner-held external storage. The owner verifies it there.
5. **Remove Linux only** (D4-45 CP-05: `09-Cleanup.ps1 -Mode scoped -VmName GAS-GateB-Linux`; the D4-42 form
   `-OnlyVm … -RequiredExports … -ExternalCopyRoot …` no longer exists). It refuses on any of these:
   - no owner-approved scoped retention receipt (`RETENTION-RECEIPT-scoped-Linux.txt`), or a full receipt;
   - an INCOMPLETE export or another export of the same guest that the receipt does not cover;
   - any retained member missing, altered or extra at the non-redirected destination;
   - an unattributable file in the guest folder (not a recorded disk or the VM's own file);
   - an interrupted or conflicting earlier cleanup.
   It removes only the planned VM, files and (when empty) directories; media, Authority and Evidence stay.
6. **Windows**: repeat steps 1–5 with `GAS-GateB-Windows` (W1–W4). Checkpoints stay disabled throughout.
7. **Final cleanup** (`09-Cleanup.ps1 -Mode full`) only after owner acceptance and the owner's approval of the full
   retention receipt.
   **D4-45 limitation (recorded, not resolved here).** Provisioning the Windows guest after the Linux record stage needs
   a new generation, so its evidence runs under a new, independent schedule (successor continuation is DEFERRED). A
   full cleanup is verified per schedule and refuses while an export of another schedule (the Linux export) remains in
   `Evidence`: that evidence is preserved, never deleted. How the final cleanup of a two-schedule lifecycle is
   authorized is an owner decision.

Resume after an interruption is a separate `resume` operation under a current record. An expired record ends
authority. It authorizes neither cleanup nor export.

## 5. Preserved obligations (§37, §38)

- **Persistent preparation** (D4-41 CP-06/FP-IR-01, D4-43 CP-04): separate authority, never AU-9, results never Gate B
  evidence.
- **Outstanding persistent obligations (§37)** remain future, unexecuted requirements:
  - V-H host and guest identity;
  - D-8 host and boot identity;
  - old-token classification;
  - affirmative termination;
  - PID reuse;
  - the exact operator and service-account context;
  - durable before/after evidence;
  - Linux persistent mask and unit-layout restoration;
  - interrupted entry and rollback;
  - dependency/manual-start refusal;
  - positive restart.

  The accepted rollback boundary is unit-layout only; no JAR or database rollback obligation is added. No hosted or
  synthetic observation is claimed as actual persistent verification.
- **Windows stalled-copy and rename (§38)**
  (`docs/PHASE-4-WP1-GATE-B-WINDOWS-STALLED-COPY-CALIBRATION-PROCEDURE.md`):
  - a dedicated local NTFS scratch VHDX, provisionally at most 8 GiB, and a provisional 512 MiB ETW allowance,
    budgeted at W3;
  - actual MaximumIOPS capability and cap-enforcement verification, with off/on controls;
  - an attributable pending product write:
    - file, offset and length;
    - process and thread identity;
    - write start, end and status;
  - live-owner refusal;
  - a termination request during the pending write, then affirmative process termination;
  - post-release bytes and namespace;
  - recovery;
  - bounded attempts and stop conditions.

  The calibration runs in a clean, disposable Windows guest (a checkpoint-free rebuild, §2.4). Slow throughput,
  buffering, an artificial user-mode delay or an isolated native unbuffered write is **not** a substitute for the
  pending product-path observation. The accepted bounded native rename preparation witness is preserved. Calibration
  stays **deferred and NOT AUTHORIZED**.
- **OD-R5** is retained unchanged. It applies only to Windows Proof 2(b): if no valid Windows real-kernel stall method
  is identified, Proof 2(b) on Windows runs as a labelled Java-seam test, and the real-kernel claim is reported
  INCONCLUSIVE or NOT RUN. Nothing here extends OD-R5 or waives the real stalled-copy obligation.

## 6. Status

- FC-07: BUILDER-CORRECTED under D4-42 (procedure prepared, scripts made checkpoint-free).
- D4-43 CP-05: units normalized; admission independence, saved-state counting and rebuild lineage corrected; synthetic
  controls added. Nothing executed.
- The V-H(6) clone is **not feasible** within the existing constraints under the enforced accounting. It needs a
  separate owner resource decision (§3.3); V-H(6) is not waived.
- Provisioning and execution remain NOT AUTHORIZED. Gate B is UNACCEPTED.
