# TEST-ONLY. Takes ONE named checkpoint of a stopped Gate B VM after a storage check (minimise checkpoints).
param([Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9 ._-]{3,60}$')][string]$CheckpointName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$vm = Get-VM -Name $VmName
if ($vm.State -ne 'Off') { throw "Shut $VmName down cleanly first (from inside the guest)." }
# A checkpoint of a stopped VM starts as a small differencing disk; allow 5 GB for its later growth.
Assert-GateBStorage -AdditionalBytes 5GB -Step "Checkpoint $VmName"
Checkpoint-VM -Name $VmName -SnapshotName $CheckpointName
"checkpoint '$CheckpointName' created for $VmName"
