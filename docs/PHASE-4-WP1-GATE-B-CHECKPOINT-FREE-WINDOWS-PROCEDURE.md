# Phase 4 WP1 Gate B — Checkpoint-free sequential VM procedure (D4-42 FC-07)

**Status:** PREPARED — NOT AUTHORIZED TO RUN. Nothing in this document was executed. No VM, VHDX, checkpoint,
clone, medium or authority record was created, and no host or guest infrastructure was modified. Every operation below
needs a separate owner-approved persistent-preparation record (gateb/vm/README.md Step 7). AU-9 is NOT AUTHORIZED.
Classification of any future result: **PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE.**

Addresses D4-41 review findings FC-07 (`docs/PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md` lines
84 and 86) under the D4-42 continuation (2026-12-10). The auditor's finding text is not restated or altered here.

## 1. Fixed parameters (owner assignment)

| Item | Value |
|---|---|
| Host | Windows 10 Pro 10.0.19045, Hyper-V, 16 GB RAM, 4 logical processors |
| Workspace | `F:\GAS-GateB` (absent today; F: NTFS 232.9 GB, 170.5 GB free, observed read-only 2026-12-10) |
| Linux guest | `GAS-GateB-Linux`: Ubuntu 24.04, 2 vCPU, 4096 MB static, 40 GB dynamic system VHDX |
| Windows guest | `GAS-GateB-Windows`: Windows Server 2025, 2 vCPU, 6144 MB static, 80 GB dynamic system VHDX |
| Ceiling / floor | workspace ≤ 140 GB fully grown, plus 5 GB headroom inside it; ≥ 30 GB free on F: after every projection |
| Concurrency | one active guest (`Assert-OneActiveGuest`); guests are provisioned **sequentially** |
| Checkpoints | **Disabled** on both guests (`CheckpointType Disabled`, automatic checkpoints off, none present), verified at use by `Assert-GateBVmConfiguration`. The only exception is ONE Linux checkpoint under an explicit `checkpoint` operation. A Windows checkpoint is never admissible (`05-Checkpoint.ps1` refuses it). |

With 170.5 GB free and the 30 GB floor, F: itself admits at most 140.5 GB of growth, so the 140 GB ceiling and the floor
bind together. Recheck both at use, because the hard admission (`Assert-GateBStorage`) uses the live values.

## 2. Phase budgets (GB = 2^30 bytes; every disk fully grown; worst case)

Components:
- ISO media: Ubuntu 3 and Windows Server 6. These are planning figures; the hard admission uses the actual bytes.
- Evidence VHDX: 2 per guest.
- Saved-state allowance: the guest's static memory, 4 or 6, now counted by `03-CreateVms.ps1`.
- Authority medium: under 0.02.
- Export: 2 × the evidence disk (exact plus published copy), i.e. 4.
- Headroom: 5.

| Phase | Operation (record stage) | Resident | Projected | ≤ 140 | F: free after (from 170.5) |
|---|---|---|---|---|---|
| P0 | setup, media (provision) | ISOs 9 | 14 | yes | 156.5 |
| L1 | provision Linux + authority medium (provision) | 9 + 40 + 2 + 4 + 0.02 | 60.0 | yes | 110.5 |
| L2 | enrol Linux, then record offline (record) | as L1 | 60.0 | yes | 110.5 |
| L2c | optional: ONE Linux checkpoint (record, `checkpoint`) | L1 + 42 | 102.0 | yes | 68.5 |
| L3 | export Linux evidence (`export`) | L1 + 4 | 64.0 (106.0 with L2c) | yes | 106.5 (64.5) |
| L4 | external copy verified, remove Linux only (`cleanup -OnlyVm`) | ISOs 9 + evidence 4 + 0.02 | 18.0 | yes | 152.5 |
| W1 | provision Windows + authority medium (provision) | 13 + 80 + 2 + 6 + 0.02 | 106.0 | yes | 64.5 |
| W2 | enrol Windows, then record offline (record) | as W1 | 106.0 | yes | 64.5 |
| W3 | *(future, separately authorized)* stalled-copy calibration scratch | W1 + 8 + 0.5 | 114.5 | yes | 56.0 |
| W4 | export Windows evidence (`export`) | W3 + 4 | 118.5 | yes | 52.0 |
| W5 | final cleanup after verified external copies (`cleanup`) | 0 | 0 | yes | 170.5 |

**Peak 118.5 GB**, at W4 with the calibration scratch. The minimum free space on F: is 52.0 GB. Every phase is
admissible.

Inadmissible configurations. The hard admission refuses all of these, and no procedure uses them:

| Configuration | Projected | Shortfall |
|---|---|---|
| A Windows checkpoint at W2 (+82 differencing) | 188.0 | 48.0 over 140 |
| Linux retained (L3 state) while Windows is provisioned | 9 + 4 + 46 + 88 + 5 = 152.0 | 12.0 over 140 |
| A Windows clone (full copy +82) at W2 | 188.0 | 48.0 over 140 |
| A Windows clone at W4 | 200.5 | 60.5 over 140 |

## 3. Clone feasibility and owner decision

- **Linux:** a clone (full copy, +42) is admissible at L2/L3 without a checkpoint (106.0). It is a different guest: it
  gets its own record guest entry and its own enrolment by machine digest (the guard refuses an unenrolled clone; FC-05
  self-check "clone not enrolled"). With the L2c checkpoint present it is not admissible (148.0).
- **Windows:** a clone is **not feasible** within the 140 GB ceiling at the approved 80 GB disk. The shortfall is
  48.0 GB at W2 and 60.5 GB at W4.

**Owner decision required (OD-D4-42-FC07-CLONE)**. This is the builder's proposal; it is not adopted.
- **(a) Recommended:** no Windows clone. A clean Windows guest for a later schedule (for example stalled-copy
  calibration) is a **checkpoint-free rebuild**. Export and verify the evidence externally, remove the guest
  (`-OnlyVm`), then provision again from the approved medium. The rebuild is a new guest entry, enrolled separately.
  This matches the D4-41 review's "checkpoint-free rebuild or separately admitted clean guest".
- **(b)** Reduce the Windows system disk. A clone alongside the original fits only at ≤ 48 GB. That is above the Server
  2025 installation minimum (32 GB), but it leaves little room for the JDK, PostgreSQL, the build and the scratch, and it
  changes the approved guest configuration.
- **(c)** Raise the ceiling. This is not possible on F: at the 30 GB floor (at most 140.5 GB of growth), so it would need
  other storage, which is a host modification and not authorized.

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
5. **Remove Linux only** (`09-Cleanup.ps1 -OnlyVm GAS-GateB-Linux -RequiredExports … -ExternalCopyRoot …`). It refuses
   on any of these:
   - an empty required list;
   - an unlisted or INCOMPLETE export;
   - a local or external manifest mismatch;
   - an external copy inside the workspace;
   - an unrecorded disk or an unapproved medium.
6. **Windows**: repeat steps 1–5 with `GAS-GateB-Windows` (W1–W4). Checkpoints stay disabled throughout.
7. **Final cleanup** (`09-Cleanup.ps1` without `-OnlyVm`) only after owner acceptance and verified external copies of
   every required export.

Resume after an interruption is a separate `resume` operation under a current record. An expired record ends
authority. It authorizes neither cleanup nor export.

## 5. Preserved obligations

- **Persistent preparation** (D4-41 CP-06/FP-IR-01): separate authority, never AU-9, results never Gate B evidence.
- **Windows stalled-copy calibration** (`docs/PHASE-4-WP1-GATE-B-WINDOWS-STALLED-COPY-CALIBRATION-PROCEDURE.md`):
  - the dedicated 8 GB scratch VHDX and the 512 MB ETW trace are budgeted at W3;
  - it runs in a clean, disposable Windows guest: the checkpoint-free rebuild of option (a);
  - all attribution, stop and teardown conditions of the D4-41 review are retained;
  - calibration stays **deferred and NOT AUTHORIZED**.
- **OD-R5** is retained unchanged. It applies only to Windows Proof 2(b): if no valid Windows real-kernel stall method
  is identified, Proof 2(b) on Windows runs as a labelled Java-seam test, and the real-kernel claim is reported
  INCONCLUSIVE or NOT RUN. Nothing here extends OD-R5 or waives the real stalled-copy obligation.

## 6. Status

FC-07: BUILDER-CORRECTED (procedure prepared, scripts made checkpoint-free; nothing executed). The Windows clone
shortfall needs an owner decision (§3). Gate B is UNACCEPTED.
