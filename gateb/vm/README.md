# Gate B V-H persistence VMs: owner setup instructions (TEST-ONLY)

Authority: D4-37 AU-4 (OD-R3 Option A). These VMs exist only for **V-H points (5) and (6)** of
`docs/PHASE-4-WP1-GATE-B-PLAN.md` §5.5 (stability across reboot, service restart and OS update; clone
behaviour), and optionally P1 point (5). **These steps only prepare the VMs. They run no V-H test and no
destructive action: those wait for AU-9.**

Rules that apply throughout (D4-37):
- Everything lives under `F:\GAS-GateB\` (`ISO`, `Linux`, `Windows`, `Evidence`, `Scripts`). Do not use the mirror
  partitions as separate storage, and do not change the mirroring.
- Budget at most **140 GB**; keep at least **30 GB free on F:**. The scripts stop with `STOP (...)` if a step would
  cross either limit: then stop and report.
- Run **one VM at a time**. No host shared folders. No access to archive storage. No PostgreSQL in the VMs.
- Existing Hyper-V settings, virtual switches and other VMs are not changed. The VMs use the built-in
  `Default Switch` (NAT), so no switch is created.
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
   fully grown base setup while keeping 30 GB free.

## Step 1 — Create the folders

```powershell
.\01-CreateFolders.ps1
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
   .\02-VerifyMedia.ps1 -UbuntuIso F:\GAS-GateB\ISO\<ubuntu-file>.iso -WindowsIso F:\GAS-GateB\ISO\<windows-file>.iso
   ```
   - Ubuntu: the ISO's SHA-256 must match `SHA256SUMS`.
   - Windows: Microsoft publishes no checksum on that page, so the SHA-256 is recorded, and `setup.exe`,
     `sources\setup.exe` and `efi\boot\bootx64.efi` inside the ISO must have valid Microsoft Authenticode
     signatures.
   - Optional but recommended: verify `SHA256SUMS.gpg` with GnuPG (Gpg4win) against the Ubuntu CD image signing key
     published at `https://ubuntu.com/tutorials/how-to-verify-ubuntu`.
   The results are written to `F:\GAS-GateB\Evidence\media-verification.txt`.

## Step 3 — Create both VMs (not started)

```powershell
.\03-CreateVms.ps1 -UbuntuIso F:\GAS-GateB\ISO\<ubuntu-file>.iso -WindowsIso F:\GAS-GateB\ISO\<windows-file>.iso
.\04-Status.ps1
```
| VM | Generation | vCPU | RAM | Disk | Secure Boot template |
|---|---|---|---|---|---|
| `GAS-GateB-Linux` | 2 | 2 | 4 GB static | 40 GB dynamic VHDX in `F:\GAS-GateB\Linux` | Microsoft UEFI Certificate Authority |
| `GAS-GateB-Windows` | 2 | 2 | 6 GB static | 80 GB dynamic VHDX in `F:\GAS-GateB\Windows` | Microsoft Windows |

Checkpoints are enabled (Standard), stored beside each VM. Neither VM starts automatically with the host.

## Step 4 — Install Ubuntu (Linux VM only running)

1. `Start-VM GAS-GateB-Linux; vmconnect localhost GAS-GateB-Linux`
2. Install Ubuntu Server with defaults: whole 40 GB disk, **no LVM encryption**, hostname `gas-gateb-linux`, a local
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

1. Make sure the Linux VM is off. `Start-VM GAS-GateB-Windows; vmconnect localhost GAS-GateB-Windows`; press a
   key to boot from the DVD.
2. Choose **Windows Server 2025 Standard Evaluation (Desktop Experience)**, custom install on the 80 GB disk,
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

## Step 7 — V-H points (5) and (6): run procedure (ONLY after AU-9; not authorized now)

Added 2026-12-01 (D4-38 continuation) so that the VMs can be requested with a complete procedure. **Do not run any
of this before the owner records AU-9.** Each command below is guarded: `VmVhRecord` exits with status 3 unless
AU-9 is recorded in the clone and `GAS_GATEB_AU9` is set in that shell.

Records: one file per VM, inside the VM, `vh-records.txt` (Linux: `~/gas-evidence/`; Windows:
`C:\gas-evidence\`). Each line records an event, an account and the identifier's SHA-256 prefix (never the
identifier). One VM runs at a time.

**Linux VM (`GAS-GateB-Linux`).** In `~/gas` after `git pull` and `gateb/build.sh`:
```bash
export GAS_GATEB_AU9=D4-nn   # the owner's AU-9 decision; the committed record must name the same
R=~/gas-evidence/vh-records.txt; mkdir -p ~/gas-evidence
java -cp gateb/target/classes gateb.identity.VmVhRecord ~/gas initial "$R"
sudo systemctl restart systemd-journald && java -cp gateb/target/classes gateb.identity.VmVhRecord ~/gas after-service-restart "$R"
sudo reboot            # then, after logging in again:
java -cp gateb/target/classes gateb.identity.VmVhRecord ~/gas after-reboot "$R"
sudo apt-get update && sudo apt-get -y full-upgrade && sudo reboot   # then:
java -cp gateb/target/classes gateb.identity.VmVhRecord ~/gas after-os-update "$R"
java -cp gateb/target/classes gateb.identity.VhEvaluatorMain "$R" initial after-service-restart after-reboot after-os-update
```
The service-restart event restarts a system service while the probe accounts' processes are re-created; the
recorder always uses fresh JVMs.

**Windows VM (`GAS-GateB-Windows`).** In an elevated PowerShell in `C:\gas` after `git pull` and `build.ps1`; the
virtual-account probes use the pinned WinSW (`deploy\windows\WinSW-x64.exe.sha256`): download
`https://github.com/winsw/winsw/releases/download/v2.12.0/WinSW-x64.exe` and check `Get-FileHash` against that file
before use, then `$env:GATEB_WINSW = '<path>'`. Events: `initial`, `after-service-restart`
(`Restart-Service W32Time`), `after-reboot`, `after-os-update` (Windows Update to completion, reboot), each recorded with
`java -cp gateb	arget\classes gateb.identity.VmVhRecord C:\gas <event> C:\gas-evidenceh-records.txt`, then
`VhEvaluatorMain` as on Linux.

**Point (6), clone characterisation (one clone at a time; counts against the 140 GB budget).** On the host, with the
VM shut down: `Export-VM -Name <vm> -Path F:\GAS-GateB\<Linux|Windows>\export`, then
`Import-VM -Path <exported .vmcx> -Copy -GenerateNewId -VhdDestinationPath F:\GAS-GateB\<..>\clone -VirtualMachinePath F:\GAS-GateB\<..>\clone`,
rename the clone `<vm>-clone`, start **only the clone**, record event `clone` (and on Windows, separately, a second
clone after `sysprep /generalize /oobe /shutdown`, event `clone-sysprep`), copy its records out, then delete the clone
and the export (`Remove-VM` and the folders) before starting anything else. Evaluate with
`VhEvaluatorMain <records> initial after-service-restart after-reboot after-os-update --clone clone`.

**Getting evidence out (no host shared folders).** Windows: PowerShell Direct from the host,
`$s = New-PSSession -VMName GAS-GateB-Windows; Copy-Item -FromSession $s C:\gas-evidence\* F:\GAS-GateB\Evidence\windows\`.
Linux: `scp` over the Default Switch if OpenSSH was installed (Step 4), otherwise `cat` the file in the console and
save it on the host. Then on the host `Get-FileHash F:\GAS-GateB\Evidence\*\*` and send the files and hashes; they
are committed under `test-evidence/gate-b/V-H/` after review (AU-10).

**Memory and order.** Linux 4 GB and Windows 6 GB are never running together; a clone runs only while its source is
off. `04-Status.ps1` before each start.

## Final cleanup (only after results review, owner acceptance and "no further runs")

1. Confirm the Gate B evidence is committed on `phase-4-gate-b-feasibility` and note that commit's SHA.
2. ```powershell
   .\09-Cleanup.ps1 -ConfirmEvidencePreservedAtCommit <40-hex SHA>
   ```
   It asks you to type `DELETE GATE B`, then removes only the two Gate B VMs, their disks, checkpoints and clones,
   the media, the scripts and the evidence copies under `F:\GAS-GateB` (use `-KeepEvidenceFolder` to keep the local
   evidence copy), and reports the space recovered. Hyper-V settings, switches, other VMs and mirroring are not
   touched.
