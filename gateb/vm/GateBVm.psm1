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

# D4-41 CP-06 / D4-42 FC-05: the separate persistent-preparation authority (gateb.guard.PersistentGuard), checked by the
# reviewed Java guard for every state-changing host operation. Refuses unless the owner-approved record covers it. The
# approved digest comes only from the owner's repository variable (never from this process's environment); the guard
# binds the clean commit, the gateb/vm tree, the guard's class tree, the JDK and the invoking script (which must be a
# script of the bound gateb/vm tree: copies elsewhere are refused). Returns the approved record values for at-use checks.
function Assert-GateBAuthority {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$Operation, [string]$Schedule = '-', [string]$Guest = '-')
    if ($env:GAS_GATEB_AU9) { throw 'GAS_GATEB_AU9 is set: persistent preparation never runs in an AU-9 context.' }
    if ($env:GAS_GATEB_PV) { throw 'GAS_GATEB_PV is set: the approved digest is never taken from the environment (D4-42 FC-05).' }
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $java)) { throw "JAVA_HOME\bin\java.exe not found ($java)." }
    $invoker = (Get-PSCallStack | Where-Object { $_.ScriptName -and $_.ScriptName -notlike '*GateBVm.psm1' } | Select-Object -First 1).ScriptName
    if (-not $invoker) { throw 'Assert-GateBAuthority must be called from a gateb/vm script.' }
    $classes = Join-Path $Repo 'gateb\target\classes'
    $out = & $java -cp $classes gateb.identity.PersistentGuardMain $Repo $Schedule $Operation $Guest host $invoker
    if ($LASTEXITCODE -ne 0) { throw "Persistent-preparation authority REFUSED operation '$Operation' (exit $LASTEXITCODE). Nothing changed." }
    $approved = @{}
    foreach ($l in $out) { if ($l -match '^APPROVED ([a-z_0-9]+)=(.*)$') { $approved[$Matches[1]] = $Matches[2] } }
    if (-not $approved['record']) { throw 'The guard returned no approved record values. Nothing changed.' }
    $approved
}

# D4-42 FC-05: the approved configuration of one guest from the record ("name:os:vcpu:memoryMB:diskGB:machine").
function Get-GateBApprovedGuest([hashtable]$Approved, [string]$Name) {
    foreach ($g in ($Approved['guests'] -split ',')) {
        $f = $g -split ':'
        if ($f[0] -eq $Name) { return @{ Name = $f[0]; Os = $f[1]; Cpu = [int]$f[2]; MemoryMB = [int64]$f[3]; DiskGB = [int64]$f[4]; Machine = $f[5] } }
    }
    throw "Guest $Name is not named by the approved record."
}

# D4-42 FC-05: an installation medium is attached only if its SHA-256, computed now, is listed by the approved record.
function Assert-GateBApprovedMedium([hashtable]$Approved, [string]$Path) {
    $p = Assert-UnderRoot $Path
    $h = (Get-FileHash -Algorithm SHA256 -LiteralPath $p).Hash.ToLowerInvariant()
    $entry = '{0}:{1}' -f (Split-Path $p -Leaf), $h
    if (($Approved['media'] -split ',') -notcontains $entry) { throw "Medium $entry is not an approved medium of record $($Approved['record']). Nothing attached." }
    "approved medium $entry"
}

# D4-42 FC-05 / FC-07: the actual VM matches the approved configuration at use: CPU, static memory, system disk maximum,
# Generation 2 with Secure Boot, checkpoints DISABLED with none present (checkpoint-free procedure), no automatic
# checkpoints, Guest Service Interface off, and the requested network posture.
function Assert-GateBVmConfiguration([hashtable]$Approved, [string]$Name, [ValidateSet('Offline', 'Setup')][string]$Posture) {
    $g = Get-GateBApprovedGuest $Approved $Name
    $vm = Assert-GateBVm $Name
    $problems = New-Object System.Collections.Generic.List[string]
    if ($vm.ProcessorCount -ne $g.Cpu) { $problems.Add("vCPU $($vm.ProcessorCount), approved $($g.Cpu)") }
    if ($vm.DynamicMemoryEnabled -or $vm.MemoryStartup -ne ($g.MemoryMB * 1MB)) { $problems.Add("memory $($vm.MemoryStartup / 1MB) MB (dynamic $($vm.DynamicMemoryEnabled)), approved $($g.MemoryMB) MB static") }
    $sysDrive = @(Get-VMHardDiskDrive -VMName $Name | Where-Object { (Split-Path $_.Path -Leaf) -eq "$Name.vhdx" })
    if (@($sysDrive).Count -ne 1) { $problems.Add('system disk not identified exactly once') }
    elseif ((Get-VHD -Path $sysDrive.Path).Size -ne ($g.DiskGB * 1GB)) { $problems.Add("system disk maximum $((Get-VHD -Path $sysDrive.Path).Size / 1GB) GB, approved $($g.DiskGB) GB") }
    if ($vm.Generation -ne 2 -or (Get-VMFirmware -VMName $Name).SecureBoot -ne 'On') { $problems.Add('not Generation 2 with Secure Boot on') }
    # Checkpoint-free (D4-42 FC-07): checkpoints disabled and none present. The only exception is ONE Linux checkpoint
    # taken under an approved 'checkpoint' operation (05-Checkpoint.ps1); a Windows checkpoint is never admissible.
    $linuxCheckpoint = $Name -eq 'GAS-GateB-Linux' -and (($Approved['operations'] -split ',') -contains 'checkpoint')
    $snaps = @(Get-VMSnapshot -VMName $Name).Count
    if ($vm.AutomaticCheckpointsEnabled) { $problems.Add('automatic checkpoints enabled') }
    if ($linuxCheckpoint) { if ($snaps -gt 1) { $problems.Add("$snaps checkpoints (at most one approved)") } }
    else {
        if ($vm.CheckpointType -ne 'Disabled') { $problems.Add("checkpoint type $($vm.CheckpointType), approved Disabled (checkpoint-free)") }
        if ($snaps -ne 0) { $problems.Add('a checkpoint exists') }
    }
    if ((Get-VMIntegrationService -VMName $Name -Name 'Guest Service Interface').Enabled) { $problems.Add('Guest Service Interface enabled (host file copy)') }
    if ($problems.Count) { throw "$Name does not match the approved configuration: $($problems -join '; '). Nothing changed; report to the owner." }
    Assert-GateBNetworkPosture $Name $Posture
}

# D4-42 FC-06: the evidence disk of a Gate B VM, by identity: exactly one attached disk named <Name>-Evidence.vhdx, under
# the workspace, whose VHD DiskIdentifier equals the identifier recorded at creation (vm-ids.txt "<Name>-Evidence <id>").
function Assert-GateBEvidenceDisk([string]$Name) {
    Assert-GateBVm $Name | Out-Null
    $drives = @(Get-VMHardDiskDrive -VMName $Name | Where-Object { (Split-Path $_.Path -Leaf) -eq "$Name-Evidence.vhdx" })
    if ($drives.Count -ne 1) { throw "$Name has $($drives.Count) evidence disks attached (exactly one required)." }
    $path = Assert-UnderRoot $drives[0].Path
    $ids = Join-Path $script:Root 'vm-ids.txt'
    $line = Get-Content -LiteralPath $ids | Where-Object { $_ -like "$Name-Evidence *" }
    $have = (Get-VHD -Path $path).DiskIdentifier
    if (@($line).Count -ne 1 -or ($line -split ' ')[1] -ne $have) { throw "The evidence disk of $Name ($have) is not the disk recorded at creation. Stop and report." }
    $path
}

# D4-42 FC-06: problems of a tree before it is exported or removed: reparse points (never followed), alternate data
# stream or device names, unsafe or over-long names, excessive depth or count. Empty when safe. Does not follow links.
function Test-GateBExportTree([string]$Root, [int]$MaxFiles = 20000, [int]$MaxDepth = 16) {
    $problems = New-Object System.Collections.Generic.List[string]
    $count = 0
    $stack = New-Object System.Collections.Generic.Stack[object]
    $stack.Push(@((Get-Item -LiteralPath $Root -Force), 0))
    while ($stack.Count) {
        $item, $depth = $stack.Pop()
        foreach ($c in @(Get-ChildItem -LiteralPath $item.FullName -Force -ErrorAction Stop)) {
            $rel = $c.FullName.Substring($Root.TrimEnd('\').Length).TrimStart('\')
            if ($c.Attributes -band [IO.FileAttributes]::ReparsePoint) { $problems.Add("reparse point: $rel"); continue }
            if ($c.Name -notmatch '^[A-Za-z0-9 ._+=,@()-]{1,120}$' -or $c.Name -match '[. ]$' -or $c.Name -match '^(CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9])(\..*)?$') {
                $problems.Add("unsafe member name: $rel"); continue
            }
            if ($rel.Length -gt 200) { $problems.Add("path too long: $rel"); continue }
            if ($c.PSIsContainer) {
                if ($depth + 1 -gt $MaxDepth) { $problems.Add("too deep: $rel"); continue }
                $stack.Push(@($c, ($depth + 1)))
            } else {
                $count++
                if ($count -gt $MaxFiles) { $problems.Add("more than $MaxFiles files"); return $problems }
            }
        }
    }
    $problems
}

# D4-42 FC-06: an export directory <Base> is complete and exact: COMPLETE marker, no INCOMPLETE marker, its manifest
# lists exactly the files under <Base>\exact (none missing, none extra) and every hash matches. Empty when verified.
function Test-GateBManifest([string]$Base) {
    $problems = New-Object System.Collections.Generic.List[string]
    $m = Join-Path $Base 'SHA256SUMS-exact.txt'
    if (Test-Path -LiteralPath (Join-Path $Base 'INCOMPLETE')) { $problems.Add("$Base is marked INCOMPLETE") }
    if (-not (Test-Path -LiteralPath (Join-Path $Base 'COMPLETE'))) { $problems.Add("$Base has no COMPLETE marker") }
    if (-not (Test-Path -LiteralPath $m)) { $problems.Add("$Base has no manifest"); return $problems }
    $exact = Join-Path $Base 'exact'
    $tree = @(Test-GateBExportTree $exact)
    foreach ($t in $tree) { $problems.Add("exact tree: $t") }
    $listed = @{}
    foreach ($line in Get-Content -LiteralPath $m) {
        if ($line -notmatch '^([0-9a-f]{64})  (exact\\.+)$') { $problems.Add("malformed manifest line: $line"); continue }
        $listed[$Matches[2]] = $Matches[1]
    }
    if ($listed.Count -eq 0) { $problems.Add("$Base manifest lists no file (an empty export is never complete)") }
    $present = @{}
    if (Test-Path -LiteralPath $exact) {
        Get-ChildItem -LiteralPath $exact -Recurse -File -Force | ForEach-Object { $present[$_.FullName.Substring($Base.TrimEnd('\').Length + 1)] = $_.FullName }
    }
    foreach ($k in $listed.Keys) {
        if (-not $present.ContainsKey($k)) { $problems.Add("missing: $k"); continue }
        if ((Get-FileHash -Algorithm SHA256 -LiteralPath $present[$k]).Hash.ToLowerInvariant() -ne $listed[$k]) { $problems.Add("hash differs: $k") }
    }
    foreach ($k in $present.Keys) { if (-not $listed.ContainsKey($k)) { $problems.Add("not in the manifest: $k") } }
    $problems
}

# D4-42 FC-06: cleanup's evidence preconditions; empty when cleanup may proceed. The required list is non-empty; every
# export directory under <Root>\Evidence is required (an unlisted or interrupted attempt stops cleanup); every required
# export verifies exactly; the external copy lies outside <Root>, carries a byte-identical manifest and verifies exactly.
function Test-GateBCleanupEvidence([string]$Root, [string[]]$RequiredExports, [string]$ExternalCopyRoot) {
    $problems = New-Object System.Collections.Generic.List[string]
    $req = @($RequiredExports | Where-Object { $_ })
    if ($req.Count -lt 1) { $problems.Add('no required export named (cleanup never proceeds on an empty list)'); return $problems }
    $ext = [IO.Path]::GetFullPath($ExternalCopyRoot).TrimEnd('\')
    $r = [IO.Path]::GetFullPath($Root).TrimEnd('\')
    if ($ext -eq $r -or $ext.StartsWith($r + '\', [StringComparison]::OrdinalIgnoreCase)) { $problems.Add("the external copy $ext is inside $r"); return $problems }
    $evidence = Join-Path $r 'Evidence'
    foreach ($p in @(Get-ChildItem -LiteralPath $evidence -Directory -Force -ErrorAction SilentlyContinue | ForEach-Object Name)) {
        if ($req -notcontains $p) { $problems.Add("export $p is present but not required (unaccounted or interrupted attempt)") }
    }
    foreach ($label in $req) {
        if ($label -notmatch '^[A-Za-z0-9._-]{3,60}$') { $problems.Add("malformed export label $label"); continue }
        $local = Join-Path $evidence $label
        if (-not (Test-Path -LiteralPath $local)) { $problems.Add("required export $label is missing"); continue }
        foreach ($x in @(Test-GateBManifest $local)) { $problems.Add("local $label`: $x") }
        $copy = Join-Path $ext $label
        if (-not (Test-Path -LiteralPath $copy)) { $problems.Add("external copy of $label is missing"); continue }
        foreach ($x in @(Test-GateBManifest $copy)) { $problems.Add("external $label`: $x") }
        $lm = Join-Path $local 'SHA256SUMS-exact.txt'; $cm = Join-Path $copy 'SHA256SUMS-exact.txt'
        if ((Test-Path -LiteralPath $lm) -and (Test-Path -LiteralPath $cm) -and (Get-FileHash -LiteralPath $lm).Hash -ne (Get-FileHash -LiteralPath $cm).Hash) {
            $problems.Add("external copy of $label carries a different manifest")
        }
    }
    $problems
}

Export-ModuleMember -Function Get-GateBRoot, Get-GateBUsageBytes, Get-FFreeBytes, Get-GateBPossibleGrowthBytes, Assert-GateBStorage,
    Assert-Elevated, Assert-UnderRoot, Assert-GateBWorkspace, Assert-GateBVm, Assert-OneActiveGuest, Set-GateBNetworkPosture,
    Assert-GateBNetworkPosture, Assert-GateBAuthority, Get-GateBApprovedGuest, Assert-GateBApprovedMedium, Assert-GateBVmConfiguration,
    Assert-GateBEvidenceDisk, Test-GateBExportTree, Test-GateBManifest, Test-GateBCleanupEvidence -Variable VmNames
