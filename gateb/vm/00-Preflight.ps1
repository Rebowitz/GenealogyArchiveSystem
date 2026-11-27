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
    if (Get-VM -Name $n -ErrorAction SilentlyContinue) { throw "A VM named $n already exists. Stop and report." }
}
"Virtual switches (left untouched):"
Get-VMSwitch | Select-Object Name, SwitchType | Format-Table -AutoSize | Out-String | Write-Host
if (-not (Get-VMSwitch -Name 'Default Switch' -ErrorAction SilentlyContinue)) {
    throw "'Default Switch' not found. The VMs use it so that no switch is created. Stop and report."
}
$f = Get-Volume -DriveLetter F
"F: {0} ({1}), {2:N1} GB free of {3:N1} GB" -f $f.FileSystemLabel, $f.FileSystem, ($f.SizeRemaining/1GB), ($f.Size/1GB)
$dyn = Get-Disk | Where-Object { $_.IsBoot -or $_.IsSystem } | Select-Object Number, FriendlyName, PartitionStyle
"Boot/system disks (informational):"; $dyn | Format-Table -AutoSize | Out-String | Write-Host
# Worst case of the base setup: ISOs (about 12 GB) + both VHDX at maximum (120 GB) = about 132 GB.
Assert-GateBStorage -AdditionalBytes (12GB + 40GB + 80GB) -Step 'Preflight (base setup fully grown)'
'PREFLIGHT OK'
