# TEST-ONLY. Takes ONE named checkpoint of the stopped LINUX Gate B VM, only under an explicitly approved 'checkpoint'
# operation. D4-42 FC-07: the procedure is checkpoint-free; a Windows checkpoint is never admissible at the approved
# 80 GiB disk (88 + 82 GiB fully grown exceeds 140 GiB), so this script refuses the Windows guest outright. Hard admission
# counts the new differencing disks at the full virtual size of the disks they difference.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9 ._-]{3,60}$')][string]$CheckpointName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
if ($VmName -ne 'GAS-GateB-Linux') { throw 'Checkpoint-free procedure: no Windows checkpoint is admissible. Nothing changed.' }
$approved = Assert-GateBAuthority -Repo $Repo -Operation checkpoint -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if (@(Get-VMSnapshot -VMName $VmName).Count -ne 0) { throw 'A checkpoint already exists; at most one is approved. Nothing changed.' }
if ($vm.State -ne 'Off') { throw "Shut $VmName down cleanly first (from inside the guest)." }
$full = [int64]0
Get-VMHardDiskDrive -VMName $VmName | ForEach-Object { $full += [int64](Get-VHD -Path $_.Path).Size }
Assert-GateBStorage -AdditionalBytes $full -Step "Checkpoint $VmName (differencing disks fully grown)" -Approved $approved -Operation checkpoint -Guest $VmName | Out-Null
Set-VM -Name $VmName -CheckpointType Standard -AutomaticCheckpointsEnabled $false
Checkpoint-VM -Name $VmName -SnapshotName $CheckpointName
foreach ($d in Get-VMHardDiskDrive -VMName $VmName) {   # D4-42 FC-06: differencing disks recorded for identity-bound cleanup
    "$VmName-Checkpoint $((Get-VHD -Path $d.Path).DiskIdentifier)" | Add-Content -Encoding ASCII -LiteralPath (Join-Path (Get-GateBRoot) 'vm-ids.txt')
}
Set-VM -Name $VmName -CheckpointType Disabled
Assert-GateBVmConfiguration $approved $VmName Offline | Out-Null
"checkpoint '$CheckpointName' created for $VmName"
