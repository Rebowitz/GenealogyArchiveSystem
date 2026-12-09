# TEST-ONLY. Takes ONE named checkpoint of a stopped Gate B VM (minimise checkpoints). Requires the persistent-
# preparation authority for operation 'checkpoint'. Hard admission counts the new differencing disks at the full virtual
# size of the disks they difference.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9 ._-]{3,60}$')][string]$CheckpointName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation checkpoint -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "Shut $VmName down cleanly first (from inside the guest)." }
$full = [int64]0
Get-VMHardDiskDrive -VMName $VmName | ForEach-Object { $full += [int64](Get-VHD -Path $_.Path).Size }
Assert-GateBStorage -AdditionalBytes $full -Step "Checkpoint $VmName (differencing disks fully grown)"
Checkpoint-VM -Name $VmName -SnapshotName $CheckpointName
"checkpoint '$CheckpointName' created for $VmName"
