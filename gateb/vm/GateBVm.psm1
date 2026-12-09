# TEST-ONLY. Shared helpers for the Gate B persistent-preparation VMs (D4-37 AU-4, OD-R3 Option A; D4-41 CP-06).
# Read-only except where a calling script says otherwise. Never touches anything outside F:\GAS-GateB, never changes
# host-level Hyper-V settings, virtual switches, other VMs or disk mirroring, and never deletes anything to make room.

Set-StrictMode -Version Latest

$script:Root         = 'F:\GAS-GateB'
$script:BudgetBytes  = 140GB     # D4-37: maximum working budget (hard)
$script:FloorBytes   = 30GB      # D4-37: keep at least this free on F: (hard)
$script:HeadroomBytes = 5GB      # D4-41 CP-06: safety headroom included in every admission
$script:VmNames      = @('GAS-GateB-Linux', 'GAS-GateB-Windows')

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

# Growth still possible for every virtual disk under the workspace: a dynamic VHDX up to its maximum size, a
# differencing disk (checkpoint AVHDX) up to its virtual size.
function Get-GateBPossibleGrowthBytes {
    $growth = [int64]0
    foreach ($vhd in (Get-ChildItem -LiteralPath $script:Root -Recurse -File -Include *.vhdx, *.avhdx -ErrorAction SilentlyContinue)) {
        $info = Get-VHD -Path $vhd.FullName -ErrorAction Stop
        $growth += [Math]::Max([int64]0, [int64]$info.Size - [int64]$info.FileSize)
    }
    $growth
}

# D4-41 CP-06 HARD ADMISSION (no warnings): throws unless the step fits with every virtual disk fully grown.
#   AdditionalBytes: the worst-case bytes this step adds (a new disk at its MAXIMUM size, a clone or import at the full
#   size of what it copies, a checkpoint at the full virtual size of the disks it differences, an export at the size of
#   what it exports, media, traces, temporary files). Current allocation below the ceiling is never enough.
# Used + additional + possible growth + headroom <= 140 GB, and free - (additional + growth + headroom) >= 30 GB.
function Assert-GateBStorage {
    param([Parameter(Mandatory)][int64]$AdditionalBytes, [Parameter(Mandatory)][string]$Step)
    $used = Get-GateBUsageBytes
    $growth = Get-GateBPossibleGrowthBytes
    $free = Get-FFreeBytes
    $projected = $used + $AdditionalBytes + $growth + $script:HeadroomBytes
    $projectedFree = $free - $AdditionalBytes - $growth - $script:HeadroomBytes
    '{0}: used {1:N1} GB + step {2:N1} GB + possible growth {3:N1} GB + headroom {4:N1} GB = {5:N1} GB of 140 GB; F: {6:N1} GB free -> {7:N1} GB' -f `
        $Step, ($used / 1GB), ($AdditionalBytes / 1GB), ($growth / 1GB), ($script:HeadroomBytes / 1GB), ($projected / 1GB),
        ($free / 1GB), ($projectedFree / 1GB) | Write-Host
    if ($projected -gt $script:BudgetBytes) {
        throw ("STOP ({0}): the fully grown projection {1:N1} GB exceeds the 140 GB budget. Nothing changed; report to the owner." -f $Step, ($projected / 1GB))
    }
    if ($projectedFree -lt $script:FloorBytes) {
        throw ("STOP ({0}): the fully grown projection leaves {1:N1} GB free on F:, under the 30 GB floor. Nothing changed; report to the owner." -f $Step, ($projectedFree / 1GB))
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
    # No component under the workspace may be a reparse point (junction or link out of the workspace).
    $p = $full
    while ($p.Length -gt $script:Root.Length) {
        if ((Test-Path -LiteralPath $p) -and ((Get-Item -LiteralPath $p -Force).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
            throw "Refusing a path through a reparse point: $p"
        }
        $p = Split-Path $p -Parent
    }
    $full
}

# D4-41 CP-06: the workspace is the recorded volume and directory (written once by 01-CreateFolders.ps1).
function Assert-GateBWorkspace {
    $idFile = Join-Path $script:Root 'workspace.id'
    if (-not (Test-Path -LiteralPath $idFile)) { throw "workspace.id missing: run 01-CreateFolders.ps1 under its authority first." }
    if ((Get-Item -LiteralPath $script:Root -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "$($script:Root) is a reparse point." }
    $want = (Get-Content -LiteralPath $idFile -Raw).Trim()
    $have = (Get-Volume -DriveLetter F).UniqueId
    if ($want -ne $have) { throw "F: is not the recorded workspace volume ($have, recorded $want). Stop and report." }
}

# D4-41 CP-06: a Gate B VM is identified by its name AND the VM GUID recorded at creation; its files are under the root.
function Assert-GateBVm([string]$Name) {
    if ($script:VmNames -notcontains $Name) { throw "Not a Gate B VM name: $Name" }
    $vm = Get-VM -Name $Name -ErrorAction Stop
    $ids = Join-Path $script:Root 'vm-ids.txt'
    $line = if (Test-Path -LiteralPath $ids) { Get-Content -LiteralPath $ids | Where-Object { $_ -like "$Name *" } } else { $null }
    if (-not $line -or ($line -split ' ')[1] -ne $vm.Id.Guid) { throw "$Name is not the VM recorded at creation (GUID $($vm.Id.Guid)). Stop and report." }
    Assert-UnderRoot $vm.Path | Out-Null
    Get-VMHardDiskDrive -VMName $Name | ForEach-Object { Assert-UnderRoot $_.Path | Out-Null }
    $vm
}

# D4-41 CP-06: at most one Gate B guest runs at a time.
function Assert-OneActiveGuest([string]$Starting) {
    $running = @(Get-VM -Name $script:VmNames -ErrorAction SilentlyContinue | Where-Object { $_.State -ne 'Off' -and $_.Name -ne $Starting })
    if ($running.Count -gt 0) { throw "Another Gate B guest is not Off ($($running.Name -join ', ')). Only one guest may be active." }
}

# D4-41 CP-06 network posture. Offline: the guest's adapter is disconnected (every recorded schedule). Setup: connected
# to the existing Default Switch only while the named setup operation installs packages (NAT; no isolation from the host
# or LAN is claimed, so no owner credential, archive storage or host share is ever used in a guest).
function Set-GateBNetworkPosture([string]$Name, [ValidateSet('Offline', 'Setup')][string]$Posture) {
    Assert-GateBVm $Name | Out-Null
    if ($Posture -eq 'Offline') { Get-VMNetworkAdapter -VMName $Name | Disconnect-VMNetworkAdapter }
    else { Get-VMNetworkAdapter -VMName $Name | Connect-VMNetworkAdapter -SwitchName 'Default Switch' }
    Assert-GateBNetworkPosture $Name $Posture
}

function Assert-GateBNetworkPosture([string]$Name, [ValidateSet('Offline', 'Setup')][string]$Posture) {
    $adapters = @(Get-VMNetworkAdapter -VMName $Name)
    foreach ($a in $adapters) {
        if ($Posture -eq 'Offline' -and $a.SwitchName) { throw "$Name adapter is connected to '$($a.SwitchName)'; the schedule requires Offline." }
        if ($Posture -eq 'Setup' -and $a.SwitchName -ne 'Default Switch') { throw "$Name adapter is on '$($a.SwitchName)', not the Default Switch." }
    }
    "$Name network posture: $Posture"
}

# D4-41 CP-06: the separate persistent-preparation authority (gateb.guard.PersistentGuard), checked by the reviewed
# Java guard for every state-changing host operation. Refuses unless the owner-approved record covers it.
function Assert-GateBAuthority {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$Operation, [string]$Schedule = '-', [string]$Guest = '-')
    if ($env:GAS_GATEB_AU9) { throw 'GAS_GATEB_AU9 is set: persistent preparation never runs in an AU-9 context.' }
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $java)) { throw "JAVA_HOME\bin\java.exe not found ($java)." }
    $classes = Join-Path $Repo 'gateb\target\classes'
    & $java -cp $classes gateb.identity.PersistentGuardMain $Repo $Schedule $Operation $Guest host
    if ($LASTEXITCODE -ne 0) { throw "Persistent-preparation authority REFUSED operation '$Operation' (exit $LASTEXITCODE). Nothing changed." }
}

Export-ModuleMember -Function Get-GateBRoot, Get-GateBUsageBytes, Get-FFreeBytes, Get-GateBPossibleGrowthBytes, Assert-GateBStorage,
    Assert-Elevated, Assert-UnderRoot, Assert-GateBWorkspace, Assert-GateBVm, Assert-OneActiveGuest, Set-GateBNetworkPosture,
    Assert-GateBNetworkPosture, Assert-GateBAuthority -Variable VmNames
