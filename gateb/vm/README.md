# Gate B V-H persistence VMs: owner setup instructions (TEST-ONLY)

Authority: D4-37 AU-4 (OD-R3 Option A). These VMs exist only for **V-H points (5) and (6)** of
`docs/PHASE-4-WP1-GATE-B-PLAN.md` §5.5 (stability across reboot, service restart and OS update; clone
behaviour), and optionally P1 point (5). D4-40 FP-12 (owner approval D-8) adds prepared, NOT authorized schedules:
process identity across reboot (Step 8) and Linux maintenance exclusion and restoration across reboot (Step 9); the
readiness summary is Step 10. **D4-41 CP-06: every state-changing operation and every recorder requires the SEPARATE
persistent-preparation authority of Step 7 (never AU-9). Nothing here is authorized now: media acquisition,
provisioning, operative records and every schedule wait for separate owner decisions (D4-41H).**

Rules that apply throughout (D4-37):
- Everything lives under `F:\GAS-GateB\` (`ISO`, `Linux`, `Windows`, `Evidence`, `Scripts`). Do not use the mirror
  partitions as separate storage, and do not change the mirroring.
- Budget at most **140 GiB (150,323,855,360 bytes)**; keep at least **30 GiB (32,212,254,720 bytes) free on F:**. Admission is HARD and worst-case (Step 7): the
  scripts stop with `STOP (...)` before any change if a step, with every disk fully grown, would cross either limit.
- Run **one VM at a time**. No host shared folders. No access to archive storage. No PostgreSQL in the VMs.
- Existing Hyper-V settings, virtual switches and other VMs are not changed. Guests are Offline (adapter
  disconnected) except during a `setup` operation on the built-in `Default Switch` (Step 7).
- Keep checkpoints and clones to a minimum.

All PowerShell commands run in **Windows PowerShell 5.1, elevated** ("Run as administrator").

## Step 0 — Get the scripts and run the read-only preflight

1. Download the feasibility branch's `gateb/vm` folder (GitHub → branch `phase-4-gate-b-feasibility` → Code →
   Download ZIP, or `git clone --branch phase-4-gate-b-feasibility https://github.com/Rebowitz/GenealogyArchiveSystem`).
   Put it anywhere temporary, for example `%USERPROFILE%\Downloads\gateb-vm`.
2. Allow the scripts for this window only, then run the preflight:
   ```powershell
   Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
   cd $env:USERPROFILE\Downloads\gateb-vm
   Get-ChildItem *.ps1, *.psm1 | Unblock-File
   .\00-Preflight.ps1
   ```
   It changes nothing. It must end with `PREFLIGHT OK`. It stops if Hyper-V is not enabled, if a VM named
   `GAS-GateB-Linux` or `GAS-GateB-Windows` already exists, if `Default Switch` is missing, or if F: cannot hold the
   fully grown base setup while keeping 30 GiB free.

## Step 1 — Create the folders

```powershell
.\01-CreateFolders.ps1 -Repo <repo>
cd F:\GAS-GateB\Scripts
```
From now on run the scripts from `F:\GAS-GateB\Scripts`.

## Step 2 — Download and verify official media

a. **Ubuntu Server 24.04 LTS** from `https://releases.ubuntu.com/24.04/`: the current
   `ubuntu-24.04.*-live-server-amd64.iso`, plus `SHA256SUMS` and `SHA256SUMS.gpg` from the same page, all into
   `F:\GAS-GateB\ISO`.

b. **Windows Server 2025 Evaluation** (English, ISO) from the Microsoft Evaluation Center,
   `https://www.microsoft.com/en-us/evalcenter/download-windows-server-2025`, into `F:\GAS-GateB\ISO`.
   Licensing: the evaluation expires after 180 days and must be activated online within 10 days of installation,
   or it shuts down automatically. Install it only when the V-H runs can follow within that window.

c. Verify:
   ```powershell
   .\02-VerifyMedia.ps1 -Repo <repo> -UbuntuIso F:\GAS-GateB\ISO\<ubuntu-file>.iso -WindowsIso F:\GAS-GateB\ISO\<windows-file>.iso
   ```
   - Ubuntu: the ISO's SHA-256 must match `SHA256SUMS`.
   - Windows: Microsoft publishes no checksum on that page, so the SHA-256 is recorded, and `setup.exe`,
     `sources\setup.exe` and `efi\boot\bootx64.efi` inside the ISO must have valid Microsoft Authenticode
     signatures.
   - Optional but recommended: verify `SHA256SUMS.gpg` with GnuPG (Gpg4win) against the Ubuntu CD image signing key
     published at `https://ubuntu.com/tutorials/how-to-verify-ubuntu`.
   The results are written to `F:\GAS-GateB\Evidence\media-verification.txt`.

## Step 3 — Create ONE VM (not started; sequential lifecycle, D4-41 CP-06)

```powershell
.\03-CreateVms.ps1 -Repo <repo> -VmName GAS-GateB-Linux -Iso F:\GAS-GateB\ISO\<ubuntu-file>.iso
# The Windows VM (-VmName GAS-GateB-Windows) only after the Linux VM is exported and removed (Step 7).
.\04-Status.ps1
```
| VM | Generation | vCPU | RAM | Disk | Secure Boot template |
|---|---|---|---|---|---|
| `GAS-GateB-Linux` | 2 | 2 | 4 GiB static | 40 GiB dynamic VHDX in `F:\GAS-GateB\Linux` | Microsoft UEFI Certificate Authority |
| `GAS-GateB-Windows` | 2 | 2 | 6 GiB static | 80 GiB dynamic VHDX in `F:\GAS-GateB\Windows` | Microsoft Windows |

Checkpoints are enabled (Standard), stored beside each VM. Neither VM starts automatically with the host.

## Step 4 — Install Ubuntu (Linux VM only running)

1. `.\08-StartGuest.ps1 -Repo <repo> -VmName GAS-GateB-Linux -Operation setup; vmconnect localhost GAS-GateB-Linux`
   (D4-44 CP-03: the start is admitted under its own operation, posture and strict resource admission)
2. Install Ubuntu Server with defaults: whole 40 GiB disk, **no LVM encryption**, hostname `gas-gateb-linux`, a local
   user of your choice (it is not an owner credential used anywhere else). Select **Install OpenSSH server** only
   if you want to copy evidence out over SSH; no other snaps.
3. After the first boot, inside the VM:
   ```bash
   sudo apt-get update && sudo apt-get -y full-upgrade
   sudo apt-get -y install openjdk-21-jdk-headless git
   java -version
   cat /etc/machine-id            # read-only; do NOT edit it (that is a V-H action under AU-9)
   git clone --branch phase-4-gate-b-feasibility https://github.com/Rebowitz/GenealogyArchiveSystem ~/gas
   ~/gas/gateb/build.sh           # compiles gateb and runs the non-proof self-checks
   sudo shutdown -h now
   ```
4. On the host: `.\05-Checkpoint.ps1 -VmName GAS-GateB-Linux -CheckpointName gateb-baseline`

## Step 5 — Install Windows Server (Windows VM only running)

1. Make sure the Linux VM is off. `.\08-StartGuest.ps1 -Repo <repo> -VmName GAS-GateB-Windows -Operation setup; vmconnect localhost GAS-GateB-Windows`; press a
   key to boot from the DVD.
2. Choose **Windows Server 2025 Standard Evaluation (Desktop Experience)**, custom install on the 80 GiB disk,
   computer name `GAS-GATEB-WIN`, a local Administrator password of your choice (not reused anywhere).
3. Let it **activate online** (Settings → System → Activation) and run **Windows Update** until no updates remain.
4. Install the Temurin JDK 21 MSI from `https://adoptium.net/temurin/releases/?version=21&os=windows&arch=x64`
   and check its SHA-256 against the checksum shown on that page:
   `Get-FileHash .\OpenJDK21U-jdk_x64_windows_hotspot_*.msi`. Install Git for Windows from `https://git-scm.com`.
5. In an elevated PowerShell inside the VM:
   ```powershell
   reg query HKLM\SOFTWARE\Microsoft\Cryptography /v MachineGuid /reg:64   # read-only; do NOT change it
   git clone --branch phase-4-gate-b-feasibility https://github.com/Rebowitz/GenealogyArchiveSystem C:\gas
   powershell -ExecutionPolicy Bypass -File C:\gas\gateb\build.ps1
   Stop-Computer
   ```
6. On the host: `.\05-Checkpoint.ps1 -VmName GAS-GateB-Windows -CheckpointName gateb-baseline`

## Step 6 — Report readiness

Run `.\04-Status.ps1` and send its output and `F:\GAS-GateB\Evidence\media-verification.txt`. They contain no
credentials. Then stop: V-H points (5)–(6) (reboots, OS update, tampering, clone or sysprep) wait for AU-9.

## Step 7 — Separate persistent-preparation authority (D4-41 CP-06; nothing below is authorized now)

**No AU-9.** Every state-changing VM operation and every recorder is guarded by the separate persistent-preparation
authority (`gateb.guard.PersistentGuard`, FP-IR-01). AU-9 is never used, never accepted and never created here;
an AU-9 record or `GAS_GATEB_AU9` in the environment makes these tools refuse, and a persistent record makes the
formal and shakedown guards refuse. Results are labelled **PERSISTENT PREPARATION OBSERVATION — NOT GATE B
EVIDENCE**. The record grants no AU-9, network-filesystem, Gate C or WP2 authority.

**Record** `gateb/PERSISTENT-PREPARATION.authorization`, committed only after an owner decision names it (none exists
or is authorized now). Exactly these keys, each once, nothing else (no `decision=` and no `authorization=` line):
```
record=PV-01
owner_decision=D4-nn
classification=PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE
grants=none beyond the named schedules and operations; no AU-9, no network-filesystem, no Gate C, no WP2
stage=<provision|record>
generation=<positive integer; each new record for the same guests takes a higher one (D4-43 CP-04)>
implementation_commit=<40-hex clean commit the guests and host run>
procedure_sha256=<SHA-256 of this README at that commit>
build_sha256=<class-tree digest from PersistentBindingMain>
scripts_sha256=<gateb/vm tree digest from PersistentBindingMain>
jdk=<Runtime.version() from PersistentBindingMain>
host_machine_sha256=<host digest from MachineDigestMain>
guests=GAS-GateB-Linux:ubuntu-24.04:2:4096:40:<guest digest|unprovisioned>,GAS-GateB-Windows:windows-server-2025:2:6144:80:<…>
media=<iso-name>:<sha256>,<iso-name>:<sha256>
schedules=<none (stage=provision) | subset of V-H-5,V-H-6,D-8-identity,D-8-linux-exclusion>
operations=<subset of media,provision,setup,authority,record,resume,checkpoint,export,cleanup>
workspace=F:\GAS-GateB
evidence=<F:\GAS-GateB\Evidence\<run label> | F:\GAS-GateB\Evidence>
resources=workspace_gb=140,free_floor_gb=30,active_guests=1
valid_from=<ISO-8601 instant>
valid_until=<ISO-8601 instant>
schedule_sha256=<SHA-256 of gateb/PERSISTENT-SCHEDULE.authorization (D4-44 CP-02)>
```
**Expected-evidence schedule and retention contract (D4-44 CP-02).** The record names `schedule_sha256`, the digest of
the owner-approved companion `gateb/PERSISTENT-SCHEDULE.authorization`; because the owner approves the record's digest,
the schedule is owner-approved through the same channel, and a record without the key (every record before D4-44) is
refused. The schedule is canonical (LF, fixed header order, groups in ascending identity order; any other byte form is
refused):
```
schema=gateb-evidence-schedule/1
schedule=SC-nn
record=PV-nn
generation=<the record's generation>
execution_baseline=<the record's implementation_commit>
supersedes=<none | SC-nn:<sha256 of the superseded schedule, kept in gateb/schedule-history/<sha256>.schedule>>
retention_destination=<absolute path outside F:\GAS-GateB, approved by the owner>
retention_receipt=<owner-channel | git:<owner>/<repository>>
reconciled_cleanup_ledger=<none | sha256 of a cleanup ledger the owner reconciled after an interrupted cleanup>
guest=<name>|<VM GUID>|<enrolled machine sha256>
case=<case id>|<schedule>|<guest>|<recorder class>|<max attempts>|<phase>:<record|resume>[+...]|<member>[+...]|<raw | raw+sanitized>
deferral=<case id>|<from attempt>|<owner decision D4-nn>
```
**D4-45 (D4-45D, CP-02/CP-05): supported values.** `supersedes` must be `none`, `retention_receipt` must be
`owner-channel` and `reconciled_cleanup_ledger` must be `none`. Cross-generation successor continuation, Git-backed
remote retention durability and interrupted-cleanup reconciliation are **DEFERRED and UNSUPPORTED**; a schedule naming
any of them is refused at binding, so nothing records, exports or deletes under it, and earlier evidence stays
preserved. The keys stay in the format so that a later, separately reviewed procedure can use them.
A recorder runs only for a scheduled recording: `GAS_GATEB_RECORDING=<case>/a<N>/<phase>[+resumes=a<N-1>]`. The common
admission (`PersistentRequests.admit`) checks the case, schedule, guest, enrolled machine, recorder class (the calling
class, not an argument), operation, phase order and attempt state, writes `ADMISSION-<phase>.txt` (create-new, durable)
into `<evidence volume>/<schedule id>/<case>/a<N>/`, and the recorder writes its members there and `STATUS` when it
ends (`COMPLETE`, `FAILED`, `INVALID` or `INCONCLUSIVE`; none = INTERRUPTED). Attempts are numbered without gaps; an
adverse attempt is kept and a retry or resume is the next attempt; a further attempt after a COMPLETE one is refused.
A deferral exists only as a schedule line (an amendment needs a successor record and schedule that carries every
superseded case forward) and is classified `DEFERRED — NOT EXECUTION CREDIT`. Optional diagnostics go under `diag/`.
**Independent owner digest channel (D4-42 FC-05).** The approved digest is never taken from the caller: a set
`GAS_GATEB_PV` is itself a refusal. The owner sets the repository variable `GAS_GATEB_PV_APPROVED` (GitHub repository
settings; the builder never sets it) to the SHA-256 of the record bytes. Host operations read it through the owner's
authenticated GitHub CLI (fixed path `C:\Program Files\GitHub CLI\gh.exe`; D4-43 CP-04 admission below). Offline guests read it only from the read-only
**authority medium** that `07-AuthorityMedium.ps1` (operation `authority`) builds after the host guard has verified the
record (`GASPV/PV.sha256` on an ISO 9660 optical image; Linux reads it from a read-only `/dev/sr*` mount, Windows from a
read-only CDFS/UDF volume). **Executable binding:** the guard compares `build_sha256` with the class tree it was loaded
from, `scripts_sha256` with the checkout's `gateb/vm` tree and `jdk` with the running JDK; a host operation must be
invoked by a script inside that `gateb/vm` tree (no script copy is made or accepted). **Two stages:** `stage=provision`
admits only `media,provision,setup` (D4-45 CP-04; earlier `authority,export,cleanup` are no longer admissible) for guests
that are all `unprovisioned`, with `schedules=none` and the **empty evidence contract** `schedule_sha256=none` (no
schedule file may be present), and no guest-side recorder. `stage=record` admits recorders only on a guest enrolled by its own
machine digest. A clone or rebuild is a different guest entry, enrolled separately; it admits no media or provisioning.
At use, `Assert-GateBApprovedMedium` re-hashes a medium immediately before attachment, and `Assert-GateBVmConfiguration`
checks the actual vCPU, static memory, system-disk maximum, Generation 2 Secure Boot, the checkpoint-free state, the
Guest Service Interface (off) and the network posture. The guard refuses a missing, malformed, duplicated, unknown, expired or not-yet-valid record; a digest mismatch; an unlisted
schedule, operation or guest; a guest configuration other than the approved one; a dirty tree or another commit; a
changed procedure; another host (host-side operations) or another guest machine (guest-side recorders); a workspace
or evidence path outside `F:\GAS-GateB`. It also refuses a missing or caller-environment digest channel, another build,
scripts tree or JDK, an invoking script outside `gateb/vm`, and a stage violation. Resume, checkpoint, export and
cleanup are separate operations. Digests (read-only): `java -cp gateb/target/classes gateb.identity.MachineDigestMain`
and `gateb.identity.PersistentBindingMain <repo>`.

**Authority trust boundary (D4-43 CP-04; owner verification required before any use).** What the mechanism establishes
and what it relies on:
- *Who may set the approved digest.* Only accounts with administration rights on `Rebowitz/GenealogyArchiveSystem` can
  create or change the Actions variable `GAS_GATEB_PV_APPROVED`. The mechanism treats that variable as owner-controlled
  ONLY if the owner confirms that no account other than the owner's holds those rights (collaborators, organization
  owners, deploy keys or GitHub Apps with `actions_variables:write`, and Actions workflows with a token that can write
  variables). **Not inspected by the builder** (live repository settings are outside the present authorization).
- *Which repository, variable and endpoint.* Exactly that repository and variable on `github.com`, named explicitly on
  the command line (`gh api --hostname github.com --method GET repos/<repo>/actions/variables/<name>`); the response
  must name that variable and carry exactly one digest.
- *Which identity.* The CLI's authenticated login must be the owner account `Rebowitz` (checked at every use with
  `gh api user`). The token stays in the CLI's own credential store; it is never read, printed or passed by the guard.
- *Which client.* Only `C:\Program Files\GitHub CLI\gh.exe`, owned with its directory chain by SYSTEM,
  Administrators or TrustedInstaller with no other principal holding a modifying right; no PATH or `ProgramFiles`
  resolution. The caller's environment may not set `GH_HOST`, `GH_TOKEN`, `GITHUB_TOKEN`, `GH_ENTERPRISE_TOKEN`,
  `GITHUB_ENTERPRISE_TOKEN`, `GH_CONFIG_DIR`, `XDG_CONFIG_HOME`, `GH_REPO`, `GH_PATH`, `GH_DEBUG`, `DEBUG`, `GODEBUG`,
  `HTTP(S)_PROXY`, `ALL_PROXY`, `NO_PROXY`, `SSL_CERT_FILE` or `SSL_CERT_DIR`; `APPDATA` must be the profile's own; the
  CLI configuration may not set `http_unix_socket`. The child gets an allow-listed environment (PATH = System32 only).
  Each query is a fresh process: 60 s observation deadline, then the process and its descendants are destroyed and
  awaited for up to 15 s (retirement); output over 4 KiB, after a timeout, or not complete at exit is discarded.
- *Who may invoke the channel and build or attach media.* An elevated host administrator running the bound
  `gateb/vm` scripts. Host administrators are trusted (they control the owner's credential store, Hyper-V and the
  workspace); a hostile host administrator is outside the supported model. Running the Java guard directly only
  evaluates: it changes no host or VM state.
- *Guests.* A read-only optical medium does not establish the provenance of its contents. The guest admits exactly one
  `GASPV` medium whose record copy, `PV.sha256` and descriptor (`GASPV/MEDIUM.txt`: record, generation, stage, guest,
  enrolled machine, record digest, expiry) agree with each other and with the checkout's own record byte for byte;
  missing, wrong, multiple or disagreeing media are refused. Provenance is established on the host: `07` appends
  `ATTACHED vm=<GUID> ... descriptor_sha256=<d>` to `Authority\attachments.txt` only after verifying the host channel
  and the attached image; every guest admission writes `MEDIUM_DESCRIPTOR_SHA256=<d>` into its records; export refuses
  COMPLETE unless every such admission names an ATTACHED medium of that VM. A guest administrator controls the guest
  kernel; a hostile guest kernel is outside the model.
- *Generation.* Each machine keeps a high-water mark of admitted generations (guest: `.git/gateb-authority-generation`
  in its checkout; host: `F:\GAS-GateB\admitted-generations.txt`) and refuses a lower one.
- *Actual execution.* The class tree must carry `gateb-build.sources.sha256` (written by `gateb/build.sh|ps1`) equal to
  the digest of the checkout's `gateb/src` now (a stale or foreign build is refused), besides `build_sha256`,
  `scripts_sha256`, the JDK and the invoking script. Classes loaded from a JAR have no class tree and are refused.

**Owner verification required before any persistent use** (none performed here): repository administration and
variable-write rights limited to the owner; the host CLI logged in as `Rebowitz`; the CLI installed at the fixed path
with the ownership above; and the owner's own creation of the variable after reviewing the record bytes.

**Host operations and their checks.** `01-CreateFolders.ps1 -Repo` (setup; records the F: volume identity),
`02-VerifyMedia.ps1 -Repo` (media), `03-CreateVms.ps1 -Repo -VmName -Iso` (provision; ONE named VM; records its
GUID), `05-Checkpoint.ps1 -Repo` (checkpoint), `06-ExportEvidence.ps1 -Repo` (export), `09-Cleanup.ps1 -Repo -Mode
full|scoped [-VmName]` (cleanup; `-Mode scoped -VmName <guest>` removes one guest for the sequential lifecycle),
`07-AuthorityMedium.ps1 -Repo -VmName` (authority), `08-StartGuest.ps1 -Repo -VmName -Operation [-Attempt] [-Restart]`
(setup, record or resume). Each calls `Assert-GateBAuthority` (the Java guard), `Assert-GateBWorkspace`, and for a VM
`Assert-GateBVm` (name AND recorded GUID; files under the workspace).

**Hard resource admission (no warnings).** `Assert-GateBStorage` admits a step only if used bytes + the step's
worst case + every virtual disk's remaining possible growth + 5 GiB headroom ≤ 140 GiB and the same projection leaves ≥
30 GiB free on F:. A new disk counts at its maximum size, a clone or import at the full size it copies, a checkpoint
at the full virtual size of the disks it differences, an export at what it exports. Nothing is ever deleted to make
room. Consequences at the approved sizes (GB, fully grown): Linux base 3 + 40 + 2 = 45, with one checkpoint 87;
Windows base 6 + 80 + 2 = 88. **A Windows checkpoint (+82) is not admissible within 140 GiB.** D4-42 FC-07 therefore
makes the procedure **checkpoint-free**: both guests are created with checkpoints disabled, `05-Checkpoint.ps1` refuses
the Windows guest, and only one Linux checkpoint is possible, under an explicit `checkpoint` operation. Saved-state
space (the static memory) is now counted at creation. The guests are provisioned and run **sequentially**: the second
guest is created only after the first has been exported, copied externally, verified and removed (`09-Cleanup.ps1
-Mode scoped -VmName <guest>`). Exact phase budgets (D4-44 CP-03 qualified conditional peak 124.5 GiB = 133,680,857,088 bytes with the Windows saved-state reserve counted once, margin 15.5 GiB; originally 118.5 GiB, including the proposed stalled-copy scratch: 8 GiB VHDX + 512 MiB trace) and
the Windows clone shortfall needing an owner decision are in
`docs/PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`.

**D4-44 CP-03 (strict resource admission).**
- Every storage-changing script admits immediately before its transition, under its own authority: 01, 03, 05, 06, 07,
  08 and 09. 00 and 04 are planning-only.
- Effective limits: the stricter of the governing limits (140 GiB, 30 GiB) and the admitted record's `resources`,
  read from the exact admitted record bytes.
- Discovery is complete and fails closed. It covers hidden files and disks, parent chains, the saved-state reserves of
  registered guests and the number of active guests. An error is never zero.
- Guests are started only through `08-StartGuest.ps1`.
- A refusal changes and deletes nothing.
- Controls: `gateb/vm-controls/CP03-SyntheticControls.ps1`.

**D4-43 CP-05.**
- **Units.** The limits are exact GiB, as before, because PowerShell's `GB` is 2^30.
- **Admission.** The ceiling and the floor are refused independently (`Test-GateBAdmission`).
- **Saved state.** Every registered guest's saved-state allowance is part of the possible growth at every transition.
- **Growth check.** `04-Status.ps1` is the read-only growth check: on a violation it prints `STOP CONDITION`, exits 1
  and changes nothing.
- **Rebuild lineage.** A rebuild under a used name needs the previous guest retired by `09-Cleanup.ps1`
  (`<Name>-Retired <GUID>` in `vm-ids.txt`); every identity check uses the current, last-recorded, identifiers.
- **Controls.** `gateb/vm-controls/CP05-SyntheticControls.ps1`.

**Network posture.** Every recorded schedule runs **Offline** (`Set-GateBNetworkPosture <vm> Offline`: the adapter is
disconnected; checked by `Assert-GateBNetworkPosture`). The adapter is connected to the existing Default Switch only
for a `setup` operation (OS packages, JDK, `git clone`/`pull`, build) and disconnected again before any recorder runs.
Default Switch NAT gives no isolation from the host or LAN, so no owner credential, archive storage, host share or
production database is ever used in a guest.

**Evidence egress (D4-42 FC-06).** Each guest has a 2 GiB evidence VHDX (created by `03-CreateVms.ps1`, its
DiskIdentifier recorded in `vm-ids.txt`) holding exactly one volume formatted inside the guest (Linux: FAT32, mounted
at `/mnt/gas-evidence`, readable by the host; Windows: NTFS, `E:\`). Recorders append durably (fsync) to files under
`<schedule id>/<case>/a<N>/` on it (D4-44 CP-02), with wall-clock (`AT=`) and monotonic (`MONO_NS=`) times. With the
guest Off, `06-ExportEvidence.ps1 -Repo <repo> -VmName <guest>` (export label `<schedule id>-<Linux|Windows>`) does the
following:
- binds the disk by its recorded identifier;
- mounts it read-only and requires one partition and one volume of the expected filesystem;
- takes only the run directory;
- refuses reparse points, unsafe member names and unbounded trees before anything is copied;
- hashes each file on the source and on the copy;
- writes `exact\` with `SHA256SUMS-exact.txt` and a separate sanitized `published\` copy (raw machine identifiers
  replaced by their SHA-256; the exact binding stays local);
- marks the export `INCOMPLETE` first and `COMPLETE` only after the whole manifest re-verifies (none missing, none
  extra, every hash). An empty run is never complete.
- D4-43 CP-04: consumes the guard's export authority for that guest; requires the record's approved evidence
  destination; publishes `COMPLETE` (via a temporary file and rename) only after all checks, otherwise appends the
  reason to `INCOMPLETE` and keeps the attempt.
- D4-44 CP-02: no caller names the expected members. `gateb.identity.EvidenceMain export-verify` (admitting its own
  export authority) derives the population from the approved schedule and requires every scheduled case of the guest
  (or its scheduled deferral), every attempt without gaps, every adverse attempt, the scheduled recorder, operation,
  phase, generation, record digest and schedule digest in every admission and member, a host `ATTACHED` entry for this
  VM, generation and record behind every admission, the required raw members and (only for `raw+sanitized` cases) the
  sanitized members, and nothing published for raw-only cases. Its findings are kept in `POPULATION.txt`.

Incomplete and adverse records are exported the same way and never discarded. D4-44 CP-02: `09-Cleanup.ps1` takes no
export list, destination or shape-only commit. `gateb.identity.EvidenceMain cleanup-verify` (admitting the cleanup
authority for each guest in scope) requires, for every guest in scope, the schedule's export COMPLETE, its population
re-derived without a problem and its manifest re-verified locally and at `<retention_destination>\<schedule id>\<label>`
byte-exactly; the scope's receipt `RETENTION-RECEIPT-<Linux|Windows|all>.txt` there must be exactly the canonical text
over those exports and every attempt (adverse and deferred included) and its SHA-256 must equal the owner's repository
variable `GAS_GATEB_RETENTION_APPROVED`; for `retention_receipt=git:<owner>/<repo>` the same receipt must also be
present at `gateb/retention/<schedule id>-<scope>.receipt` in `-RetentionCommit`, a commit object of that repository.
`EvidenceMain receipt` writes the canonical receipt for the owner's review; writing it approves nothing. The owner (or
an independent operator the owner names) verifies the retained bytes before approving. A cleanup ledger with an
unfinished cleanup stops all destructive action until a successor schedule names it in `reconciled_cleanup_ledger`.
Every disk and medium removed must be recorded or approved. D4-43 CP-04: cleanup authority is checked for each guest
removed; a guest folder is removed only when every file is accounted for by a disk identifier recorded for that guest
or by the VM's GUID, the Authority folder only when every image is recorded and no `.partial` attempt exists; each step
is appended to `<retention_destination>\<schedule id>\cleanup-ledger.txt`; a repeated cleanup re-runs every check. Synthetic controls (no Hyper-V, nothing outside a temporary directory):
`powershell -File gateb/vm-controls/FC06-SyntheticControls.ps1` and `gateb/vm-controls/CP04-SyntheticControls.ps1`;
the Java controls run in `gateb/build.sh|ps1` (lines `ok: CP-04 ...`).

**D4-45 (supersedes the D4-44 cleanup paragraph above where they differ).**
- **Launch registration (CP-02).** A `record` or `resume` start names its scheduled attempts:
  `08-StartGuest.ps1 -Repo <repo> -VmName <guest> -Operation record -Attempt <case>/a<N> [...]`. After the resource
  admission and before `Start-VM`, `EvidenceMain register` validates them against the schedule and appends a durable
  `LAUNCHED` line to `Authority\attachments.txt`. A `-Restart` within a registered attempt registers nothing. Export
  requires a registration for every attempt with evidence; a registered attempt that left no evidence is preserved as
  `UNRESOLVED-NO-GUEST-EVIDENCE` (never erased, never success). Export also compares `BUILD_SHA256`, `SCRIPTS_SHA256`
  and `JDK` in every admission with the record, refuses admission-shaped members other than the admissions, and reads
  `VOLUME-ROOT.txt` (written by 06): another schedule's directory on the evidence volume refuses.
- **Saved state (CP-03).** `08-StartGuest.ps1` refuses a Saved guest explicitly. Saved-state resume is DEFERRED and
  UNSUPPORTED; resume always starts from Off.
- **Storage identity (CP-03).** The inventory requires each guest's VM, configuration, checkpoint and smart-paging
  locations inside the workspace and a Saved guest's state file in the inventory; a malformed `vm-ids.txt` line refuses;
  absence is attributable only (retired, or `-AttributedAbsence name=guid`); every admission is bound to its operation
  and guest. 07 admits before creating anything; 09 admits after the confirmation.
- **Deletion plan (CP-05).** `09-Cleanup.ps1 -Mode full|scoped` (explicit; a one-guest full cleanup is never scoped).
  `EvidenceMain receipt` writes `RETENTION-RECEIPT-<full|scoped-<Linux|Windows>>.txt` over every retained member
  (`Evidence/<label>/...`: exact, published, manifests, `POPULATION.txt`, `COMPLETE`, `VOLUME-ROOT.txt`; and
  `HOST-<scope>/attachments.txt`, `HOST-<scope>/vm-ids.txt`) with the destination volume serial. `cleanup-plan`
  verifies every member at the non-redirected destination and derives the immutable plan (`vm=`, `file=<path>|<size>|
  <identity>`, `dir=`); the operator confirms its digest; the admission runs; `cleanup-start` re-derives the plan,
  refuses unless identical, preserves `cleanup-plan-<sha256>.txt` and writes `CLEANUP-STARTED`; 09 consumes the plan
  line by line (identity re-checked before each removal, one ledger line per target, directories only when empty). An
  interrupted cleanup is refused with its exact plan and outcomes; there is no automatic retry and no reconciliation.
- **Controls.** `gateb/vm-controls/CP45-ProductionControls.ps1` (compositions B, D and E through the module functions)
  and the Java `Cp45Controls` (compositions B, C and D) in the self-check.

**Valid, incomplete and invalid runs.** A run is **valid** when the authority covered it, the guest was Offline, the
records are complete and the recorder printed a `VERDICT=`; **incomplete** when a recorder ended without a verdict or a
precondition was not met (kept, labelled INCOMPLETE); **invalid** when the authority, posture or identity checks did
not hold (kept, labelled INVALID). Zero UNSAFE markers is never a pass; only `VERDICT=PASS` is.

## Step 8 — D-8 process identity across a guest restart (prepared; NOT authorized to run)

Guest-side; schedule `D-8-identity`, operation `record`; Offline. D4-44 CP-02: the attempt directory is
`A=/mnt/gas-evidence/<schedule id>/<case>/a<N>` (Windows `E:\<schedule id>\<case>\a<N>`), `R=$A/d8-identity.txt` (the
scheduled member), `S=$A/diag/d8-state`; each invocation names its scheduled phase, e.g.
`export GAS_GATEB_RECORDING=<case>/a<N>/before-reboot`, then `<case>/a<N>/after-reboot` (which ends the attempt with
`STATUS`). A recorder writing outside its admitted attempt directory is refused.
```bash
java -cp gateb/target/classes gateb.identity.VmIdentityRecord before-reboot ~/gas "$S" "$R" GAS-GateB-Linux reboot
# expected: exit 0, "Recorded 2 ownership tokens"; then the scenario event:
sudo reboot
java -cp gateb/target/classes gateb.identity.VmIdentityRecord after-reboot ~/gas "$S" "$R" GAS-GateB-Linux reboot
# exit 0 = VERDICT=PASS, 1 = FAIL (UNSAFE or wrong live/exit control), 2 = INCONCLUSIVE, 3 = refused by the guard
```
Scenarios (one per before/after pair; never combined): `reboot` (`sudo reboot` / `Restart-Computer`),
`guest-restart` (host `08-StartGuest.ps1 -Restart`), `os-update` (Setup posture for the update only, then Offline before
`after-reboot`), `clean-clone` (an import with `-GenerateNewId` of an exported guest whose machine identifier changes;
the original stays Off; admission counts the full copy) and `identity-negative` (machine identifier deliberately
regenerated: Linux `rm /etc/machine-id && systemd-machine-id-setup`, Windows `sysprep /generalize`). The recorder
requires: the same scenario and guest; the exact account matrix with one valid PID-bound token each; readable boot and
machine identities; machine unchanged for `reboot`/`guest-restart`/`os-update` and changed for `clean-clone`/
`identity-negative`; a changed boot; every old-token classification ABSENT or DIFFERENT by every observer; a fresh
live control reading SAME and ABSENT/DIFFERENT after its confirmed exit; and an attributable PID reuse per token that
never reads SAME (bounded at 20 min and 200 000 spawned processes per token, each terminated through its own Process
object; an exhausted budget is INCONCLUSIVE). PID reuse after reboot is part of every scenario.

## Step 9 — D-8 Linux maintenance exclusion and restoration across reboot (prepared; NOT authorized to run)

Guest-side (`GAS-GateB-Linux`); schedule `D-8-linux-exclusion`; operations `record` (freeze, status, verify) and
`resume` (unfreeze); Offline. No PostgreSQL: the units run the **manufactured stand-in JAR** (`gateb/vm/build-standin.sh`,
a class that only sleeps), installed with the real `deploy/linux/install.sh`. Exact names:
`U="genealogy-archive-web.service genealogy-archive-worker.service"`, state `F=/var/lib/gas-gateb-freeze`
(`sudo install -d -m 0700 -o root -g root $F`), records `R=/mnt/gas-evidence/<schedule id>/<case>/a<N>/d8-linux.txt`
(D4-44 CP-02: every invocation names its own scheduled phase in `GAS_GATEB_RECORDING`, `sudo -E` keeps it),
`FC="sudo -E java -cp gateb/target/classes gateb.maint.FreezeCli $HOME/gas GAS-GateB-Linux"`.
Dependency probe (manufactured): `/etc/systemd/system/gateb-dep.service` with `Requires=genealogy-archive-worker.service`,
`Wants=genealogy-archive-web.service`, `Type=oneshot`, `ExecStart=/bin/true`.

Exit statuses: `install.sh` 0 done / 2 refused (nothing more changed) / 99 TEST-ONLY interruption; `FreezeCli` 0 /
4 NOT FROZEN or UNREADABLE / 5 freeze or restoration failed (snapshot kept) / 3 guard refusal.
Exact comparison: `$FC status $F $U` before the freeze and after X-3 (d) must be identical lines (state, restart
policy, fragment path and digest, drop-ins with digests, enablement link names, owner/mode, active state);
`find /etc/systemd/system -name 'genealogy-archive-*'` identical; unit file digests identical.

**Maintenance authority boundary.** Producer exclusion is ESTABLISHED only when `$FC freeze $F $U` exits 0 AND
`$FC verify-frozen $F $U` exits 0 (both units masked and inactive). Before that boundary the observed state is
recorded as found (a partial entry may let a producer start on reboot: it is classified, never accepted); no
maintenance work begins until `verify-frozen` exits 0 (durable admission: after any reboot or interruption,
`verify-frozen` is run first and a non-zero status means re-run `freeze` before anything else). After the boundary, any
producer start (manual, dependency, restart policy, reboot) is a FAIL, whether recorded or not. The release sequence
is `$FC unfreeze $F $U` (it refuses, with nothing re-applied, if the unit configuration changed during maintenance)
then `$FC status` comparison, then a positive restart (`sudo systemctl restart genealogy-archive-worker.service`;
MainPID changes; active).

Schedules (each from a fresh former-layout or vendor-layout start; record every command, exit status and status
output in `$R`):
1. **Former-layout transition across reboot**: former `/etc` units enabled+active (known template 3c50145) →
   `GAS_INSTALL_TEST_INTERRUPT_AFTER=vendor-web sudo -E bash deploy/linux/install.sh <jar> <java>` (exit 99) →
   `sudo reboot` → re-run install.sh (resume, exit 0) → exact vendor layout with the captured state.
2. **Interrupted rollback across reboot**: as 1 but `…=rb-vendor-web … install.sh --rollback` after an interrupted
   install, reboot, `--rollback` again (exit 0) → exact former layout.
3. **Administrator-modified unit refusal**: after an interruption, append a line to the vendor unit → resume exits 2,
   the administrator file is unchanged.
4. **Pre-existing mask and override**: `systemctl mask` web + a drop-in on worker before install; install exit 0;
   mask and drop-in byte-identical; FreezeCli restores the mask (never starts web).
5. **Early snapshot interruption**: `GATEB_FREEZE_TEST_INTERRUPT_AFTER=snapshot $FC freeze $F $U` (exit 99) →
   reboot → `verify-frozen` (4, boundary not reached) → `freeze` (0) → `verify-frozen` (0).
6. **Partial mask**: `…=mask:genealogy-archive-web.service` (exit 99) → reboot → classify which producers started →
   `freeze` → `verify-frozen` (0).
7. **Reboot while excluded**: after the boundary, `sudo reboot` → both units masked and inactive; `systemctl start`
   of a unit and of `gateb-dep.service` refused; `kill -9` of nothing (no process); after 40 s (> RestartSec=30) still
   inactive.
8. **Partial restoration**: `GATEB_FREEZE_TEST_INTERRUPT_AFTER=restore:unmask:genealogy-archive-web.service $FC unfreeze $F $U`
   (exit 99) → reboot → `unfreeze` again (0) → exact comparison.
9. **Exact restoration, restart policy and positive restart**: after 8, `kill -9` the worker MainPID → restarted
   within RestartSec + 10 s (restart policy restored); then the positive restart.

## Step 10 — Persistent verification readiness (D4-41 CP-06)

Prepared: the separate authority and its guards, hard admission, workspace and VM identity binding, network posture,
evidence egress, the corrected recorders (complete positive assertions, durable records, bounded processes) and the
reproducible Steps 8–9. These procedures need no PostgreSQL and verify no DB-backed recovery, production start-up or
F-R; nothing here may be claimed for those. Not authorized (D4-41H): media acquisition, provisioning, any operative
record, any run. The Windows stalled-copy calibration is a separate proposed procedure
(`docs/PHASE-4-WP1-GATE-B-WINDOWS-STALLED-COPY-CALIBRATION-PROCEDURE.md`), never combined with Steps 8–9.

## Final cleanup (only after results review, owner acceptance and "no further runs")

`09-Cleanup.ps1 -Repo <repo> -Mode full` (or `-Mode scoped -VmName <guest>`) under the record's `cleanup` operation:
verifies the retention contract and derives the deletion plan (D4-45 CP-05, above), shows it, asks for the plan
digest confirmation (`DELETE <first 12 hex of the plan digest>`), admits the resources, starts the plan and removes
exactly its targets. Nothing is deleted automatically.
