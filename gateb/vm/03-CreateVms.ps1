# TEST-ONLY. Step 3: creates ONE named Gate B VM (sequential lifecycle, D4-41 CP-06) (Generation 2, dynamic VHDX,
# CHECKPOINTS DISABLED: checkpoint-free procedure, D4-42 FC-07) and a small dynamic evidence VHDX (the defined evidence
# egress, D4-41 CP-06). Requires the persistent-preparation authority for operation 'provision': under D4-45 CP-04 a
# provision-stage record with the empty evidence contract (schedule_sha256=none, schedules=none, operations within
# media/provision/setup, every guest unprovisioned). Hard admission counts every new disk at its MAXIMUM size, bound to
# operation 'provision' and this guest, immediately before creation. The network adapter starts DISCONNECTED.
# D4-45: the body is Invoke-GateBCreateVm in GateBVm.psm1 (the function the production-composition controls exercise).
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][string]$Iso)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Invoke-GateBCreateVm -Repo $Repo -VmName $VmName -Iso $Iso
