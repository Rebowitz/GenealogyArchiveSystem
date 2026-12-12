# TEST-ONLY. D4-44 CP-03 (D4-43-IR-03): starts (or restarts) ONE Gate B guest, only under its separately approved
# operation (setup, record or resume) and only after the transition's own admission: the guest is the recorded one,
# no other Gate B guest is active, the network posture is the operation's (Setup only for 'setup', otherwise Offline),
# the configuration is the approved one, and the strict resource admission holds with this guest active (its disks at
# full growth and its saved-state reserve, against the effective limits of the admitted record). Guest start-up was a
# manual Start-VM / Restart-VM step before D4-44; this script replaces it. Nothing is deleted or resized to make room.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidateSet('setup', 'record', 'resume')][string]$Operation,
      [switch]$Restart)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation $Operation -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
Assert-OneActiveGuest $VmName
$posture = if ($Operation -eq 'setup') { 'Setup' } else { 'Offline' }
if ($Restart -and $vm.State -ne 'Running') { throw "$VmName is $($vm.State); -Restart applies only to a running guest. Nothing changed." }
if (-not $Restart -and $vm.State -ne 'Off') { throw "$VmName is $($vm.State), not Off. Nothing changed." }
# Every refusal above and here happens before anything changes; the admission is re-run immediately before Start-VM.
$admission = Assert-GateBStorage -AdditionalBytes 0 -Step "Start $VmName ($Operation)" -Approved $approved -Operation $Operation -StartsGuest:(-not $Restart)
Set-GateBNetworkPosture $VmName $posture | Out-Null
Assert-GateBVmConfiguration $approved $VmName $posture | Out-Null
if ($Restart) { Restart-VM -Name $VmName -Force } else { Start-VM -Name $VmName }
"$VmName started for '$Operation' ($posture) under $($approved['record']) generation $($approved['generation']); resource admission: $($admission.Used + $admission.Additional + $admission.Growth) bytes before headroom against the effective ceiling $($admission.Ceiling) bytes"
