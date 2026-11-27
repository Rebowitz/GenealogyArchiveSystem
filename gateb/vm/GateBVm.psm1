# TEST-ONLY. Shared helpers for the Gate B V-H persistence VMs (D4-37 AU-4, OD-R3 Option A).
# Read-only except where a calling script says otherwise. Never touches anything outside F:\GAS-GateB,
# never changes host-level Hyper-V settings, virtual switches, other VMs or disk mirroring.

Set-StrictMode -Version Latest

$script:Root        = 'F:\GAS-GateB'
$script:BudgetBytes = 140GB      # D4-37: maximum working budget
$script:FloorBytes  = 30GB       # D4-37: keep at least this free on F:
$script:VmNames     = @('GAS-GateB-Linux', 'GAS-GateB-Windows')

function Get-GateBRoot { $script:Root }

function Get-GateBUsageBytes {
    if (-not (Test-Path -LiteralPath $script:Root)) { return [int64]0 }
    $sum = (Get-ChildItem -LiteralPath $script:Root -Recurse -File -Force -ErrorAction Stop |
            Measure-Object -Property Length -Sum).Sum
    if ($null -eq $sum) { return [int64]0 }
    [int64]$sum
}

function Get-FFreeBytes {
    $v = Get-Volume -DriveLetter F -ErrorAction Stop
    [int64]$v.SizeRemaining
}

# Stops (throws) if adding $AdditionalBytes (bytes this step will write) would take the project past the 140 GB
# budget or leave less than 30 GB free on F:. Usage is measured from the actual files under F:\GAS-GateB.
# Dynamic VHDX files can grow later, so the worst case (every VHDX at its maximum size) is also shown, with a
# WARNING if that worst case would cross a limit; run 04-Status.ps1 before every VM session to re-check.
function Assert-GateBStorage {
    param([Parameter(Mandatory)][int64]$AdditionalBytes, [Parameter(Mandatory)][string]$Step)
    $used = Get-GateBUsageBytes
    $growth = [int64]0
    foreach ($vhd in (Get-ChildItem -LiteralPath $script:Root -Recurse -Include *.vhdx, *.avhdx -ErrorAction SilentlyContinue)) {
        $info = Get-VHD -Path $vhd.FullName -ErrorAction SilentlyContinue
        if ($info -and $vhd.Extension -eq '.vhdx') { $growth += [int64]$info.Size - [int64]$info.FileSize }
    }
    $free = Get-FFreeBytes
    $after = $used + $AdditionalBytes
    $afterFree = $free - $AdditionalBytes
    '{0}: project {1:N1} GB used (+{2:N1} GB this step); F: {3:N1} GB free; possible VHDX growth {4:N1} GB' -f `
        $Step, ($used / 1GB), ($AdditionalBytes / 1GB), ($free / 1GB), ($growth / 1GB) | Write-Host
    if ($after -gt $script:BudgetBytes) {
        throw ("STOP ({0}): project would reach {1:N1} GB, over the 140 GB Gate B budget. Report to the owner." -f $Step, ($after / 1GB))
    }
    if ($afterFree -lt $script:FloorBytes) {
        throw ("STOP ({0}): would leave {1:N1} GB free on F:, under the 30 GB floor. Report to the owner." -f $Step, ($afterFree / 1GB))
    }
    if (($after + $growth) -gt $script:BudgetBytes -or ($afterFree - $growth) -lt $script:FloorBytes) {
        Write-Warning ("{0}: if every VHDX grew to its maximum, a D4-37 storage limit would be crossed. Keep checkpoints and clones to a minimum and re-check with 04-Status.ps1." -f $Step)
    }
}

function Assert-Elevated {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    if (-not ([Security.Principal.WindowsPrincipal]$id).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        throw 'Run this script from an elevated Windows PowerShell (Run as administrator).'
    }
}

function Assert-UnderRoot([string]$Path) {
    $full = [IO.Path]::GetFullPath($Path)
    if (-not $full.StartsWith($script:Root + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing a path outside $($script:Root): $full"
    }
    $full
}

Export-ModuleMember -Function Get-GateBRoot, Get-GateBUsageBytes, Get-FFreeBytes, Assert-GateBStorage,
    Assert-Elevated, Assert-UnderRoot -Variable VmNames
