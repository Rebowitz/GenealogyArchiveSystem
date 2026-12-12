# TEST-ONLY. Step 0: READ-ONLY preflight. Changes nothing. Run elevated.
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'

$os = Get-CimInstance Win32_OperatingSystem
"Host OS: {0} build {1}" -f $os.Caption, $os.BuildNumber
$hv = Get-WindowsOptionalFeature -Online -FeatureName Microsoft-Hyper-V-All
"Hyper-V feature: $($hv.State)"
if ($hv.State -ne 'Enabled') { throw 'Hyper-V is not enabled. Stop and report.' }
if (-not (Get-Command Get-VM -ErrorAction SilentlyContinue)) { throw 'Hyper-V PowerShell module missing. Stop and report.' }

"Existing VMs (left untouched):"
Get-VM | Select-Object Name, State, Generation | Format-Table -AutoSize | Out-String | Write-Host
foreach ($n in $VmNames) {
    if (Get-GateBVmOrNull $n) { throw "A VM named $n already exists. Stop and report." }
}
"Virtual switches (left untouched):"
Get-VMSwitch | Select-Object Name, SwitchType | Format-Table -AutoSize | Out-String | Write-Host
if (-not (Get-VMSwitch -Name 'Default Switch' -ErrorAction SilentlyContinue)) {
    throw "'Default Switch' not found. The VMs use it so that no switch is created. Stop and report."
}
$f = Get-Volume -DriveLetter F
"F: {0} ({1}), {2:N2} GiB free of {3:N2} GiB" -f $f.FileSystemLabel, $f.FileSystem, ($f.SizeRemaining/1GB), ($f.Size/1GB)
$dyn = Get-Disk | Where-Object { $_.IsBoot -or $_.IsSystem } | Select-Object Number, FriendlyName, PartitionStyle
"Boot/system disks (informational):"; $dyn | Format-Table -AutoSize | Out-String | Write-Host
# D4-41 CP-06 hard worst-case admission (every disk at its maximum, 5 GiB headroom). The two guests are provisioned and
# run ONE AT A TIME (03-CreateVms.ps1 -VmName); both fully grown together (ISOs ~12 GiB + 120 GiB + evidence disks) do not
# fit the 140 GiB budget, and a checkpoint counts its differencing disks at their full virtual size.
'Worst cases (GiB, fully grown, before headroom): Linux base 3+40+2=45, with one checkpoint +42=87; Windows base 6+80+2=88, with one checkpoint +82=170 (exceeds 140: no Windows checkpoint is admissible at the approved 80 GiB disk)'
Assert-GateBStorage -AdditionalBytes (3GB + 40GB + 2GB) -Step 'Preflight (Linux guest base, fully grown)' -PlanningOnly | Out-Null   # D4-44 CP-03: admits nothing
'PREFLIGHT OK (read-only; nothing changed)'
