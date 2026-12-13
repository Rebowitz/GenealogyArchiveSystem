# TEST-ONLY. Shared helpers for the Gate B persistent-preparation VMs (D4-37 AU-4, OD-R3 Option A; D4-41 CP-06).
# Read-only except where a calling script says otherwise. Never touches anything outside F:\GAS-GateB, never changes
# host-level Hyper-V settings, virtual switches, other VMs or disk mirroring, and never deletes anything to make room.

Set-StrictMode -Version Latest

$script:Root         = 'F:\GAS-GateB'
# D4-43 CP-05 units: PowerShell's GB suffix is 2^30 bytes, so these limits are GiB (values unchanged):
$script:BudgetBytes  = 140GB     # D4-37: maximum working budget (hard): 140 GiB = 150,323,855,360 bytes
$script:FloorBytes   = 30GB      # D4-37: keep at least this free on F: (hard): 30 GiB = 32,212,254,720 bytes
$script:HeadroomBytes = 5GB      # D4-41 CP-06: safety headroom included in every admission: 5 GiB = 5,368,709,120 bytes
$script:VmNames      = @('GAS-GateB-Linux', 'GAS-GateB-Windows')

function Get-GateBRoot { $script:Root }

# ---- D4-44 CP-03 (D4-43-IR-03): strict, fail-closed resource admission -------------------------------------------------
# Every storage-changing transition is admitted by Assert-GateBStorage immediately before it, against:
#  * the EFFECTIVE limits: ceiling = min(140 GiB governing, the admitted record's workspace_gb), floor = max(30 GiB
#    governing, the admitted record's free_floor_gb), parsed from the exact admitted record bytes (verified against the
#    digest the guard admitted for THIS operation), never from a caller argument or default (Get-GateBEffectiveLimits);
#  * a COMPLETE, attributable inventory (Get-GateBInventory): every workspace file including hidden and system files;
#    every virtual disk including hidden ones, at its remaining dynamic growth (capacity - allocation), with complete
#    parent chains; every registered Gate B guest with its saved-state reserve; the active-guest count. Discovery never
#    suppresses an error: an enumeration or capacity failure, an unsupported disk type, an incomplete parent chain, a
#    reparse point, a disk outside the workspace or an unrecorded or unexpectedly absent guest is a refusal reason.
#  * exact byte arithmetic in [decimal] (no overflow); invalid, negative or non-integer values refuse.
# D4-45 CP-03 (D4-43-IR-03, D4-45E): storage identity and adjacency.
#  * Every Gate B guest's VM location, configuration location, checkpoint (snapshot) location and smart-paging location
#    must be established and inside the workspace, so its configuration, checkpoint, paging and saved-state bytes are in
#    the inventoried bytes; a Saved guest's state file must be an inventoried workspace file named by its GUID.
#  * vm-ids.txt is parsed strictly: a malformed or unknown line refuses (it is never skipped).
#  * Absence is attributable only: a recorded guest is absent only when retired in vm-ids.txt or named with its exact
#    recorded GUID by -AttributedAbsence name=guid (from the exact prior cleanup ledger). The D4-44 -ExpectedAbsent (any
#    name the caller lists) is removed.
#  * The admission is bound to the admitted operation AND guest (-Guest must equal the authority's admitted guest).
#  * Each gateb/vm transition calls the admission immediately before its first mutation and after any confirmation.
# Refusal changes nothing and deletes nothing: resource pressure is never cleanup authority.
# -PlanningOnly (00-Preflight, 04-Status) evaluates the governing limits and admits nothing. -Seam exists only for the
# synthetic and production-composition controls (gateb/vm-controls); no gateb/vm script passes it.

$script:VhdExtensions = @('.vhdx', '.avhdx', '.vhd', '.avhd', '.vhds')

# A non-negative integral byte count as [decimal], or $null (invalid, negative, non-integral, NaN, infinite, too large).
function ConvertTo-GateBBytes([object]$Value) {
    if ($null -eq $Value -or $Value -is [string] -or $Value -is [bool]) { return $null }
    try { $d = [decimal]$Value } catch { return $null }
    if ($d -lt 0 -or $d -ne [decimal]::Truncate($d) -or $d -gt [decimal]4611686018427387904) { return $null }   # <= 2^62
    $d
}

# Effective limits from the admitted authority for this operation. Problems are refusal reasons.
function Get-GateBEffectiveLimits([hashtable]$Approved, [string]$Operation, [datetime]$Now = [datetime]::UtcNow) {
    $problems = New-Object System.Collections.Generic.List[string]
    $r = @{ Ceiling = [decimal]$script:BudgetBytes; Floor = [decimal]$script:FloorBytes; ActiveGuests = 1; RecordSha = $null; Operation = $Operation; Problems = $problems }
    if (-not $Approved -or -not $Operation) { $problems.Add('no admitted authority for this transition (resource admission requires the admitted record and operation)'); return $r }
    $bytes = $Approved['admitted_bytes']
    if (-not ($bytes -is [byte[]]) -or $Approved['admitted_sha256'] -cnotmatch '^[0-9a-f]{64}$' -or (Get-GateBSha256 $bytes) -cne $Approved['admitted_sha256']) {
        $problems.Add('the admitted record bytes do not match the admitted digest (stale or mismatched authority)'); return $r
    }
    if ($Approved['admitted_operation'] -cne $Operation) {
        $problems.Add("the authority was admitted for operation '$($Approved['admitted_operation'])', not '$Operation' (stale or mismatched authority)"); return $r
    }
    $r.RecordSha = $Approved['admitted_sha256']
    $text = [Text.Encoding]::UTF8.GetString($bytes)
    $res = @([regex]::Matches($text, '(?m)^resources=(.*?)\r?$') | ForEach-Object { $_.Groups[1].Value })
    $until = @([regex]::Matches($text, '(?m)^valid_until=(.*?)\r?$') | ForEach-Object { $_.Groups[1].Value })
    if ($res.Count -ne 1 -or $res[0] -cnotmatch '^workspace_gb=([0-9]{1,3}),free_floor_gb=([0-9]{1,3}),active_guests=1$') {
        $problems.Add("missing, duplicated or malformed resources limit in the admitted record ($($res -join ' | '))"); return $r
    }
    $ws = [decimal]$Matches[1]; $fl = [decimal]$Matches[2]
    if ($Approved.ContainsKey('resources') -and [string]$Approved['resources'] -cne $res[0]) {
        $problems.Add('the resources value handed to the transition differs from the admitted record (inconsistent authority)'); return $r
    }
    if ($ws -lt 1) { $problems.Add('the admitted workspace ceiling is zero') }
    $GiB = [decimal]1073741824
    $r.Ceiling = [Math]::Min([decimal]$script:BudgetBytes, $ws * $GiB)
    $r.Floor = [Math]::Max([decimal]$script:FloorBytes, $fl * $GiB)
    $u = [datetime]::MinValue
    if ($until.Count -ne 1 -or -not [datetime]::TryParse($until[0], [Globalization.CultureInfo]::InvariantCulture,
            [Globalization.DateTimeStyles]::AdjustToUniversal -bor [Globalization.DateTimeStyles]::AssumeUniversal, [ref]$u)) {
        $problems.Add('the admitted record has no valid validity end')
    } elseif ($Now -ge $u) { $problems.Add("the admitted authority expired at $($until[0]) (stale authority)") }
    $r
}

# The complete attributable inventory. Seams (synthetic controls only): -Root, -VmQuery, -FileQuery, -VhdQuery, -VmIdLines.
function Get-GateBInventory {
    param([string]$Root = $script:Root, [scriptblock]$VmQuery = { @(Get-VM -ErrorAction Stop) },
          [scriptblock]$FileQuery = { param($r) @(Get-ChildItem -LiteralPath $r -Recurse -Force -ErrorAction Stop) },
          [scriptblock]$VhdQuery = { param($p) Get-VHD -Path $p -ErrorAction Stop }, [object]$VmIdLines = $null, [string[]]$AttributedAbsence = @())
    $problems = New-Object System.Collections.Generic.List[string]
    $inv = @{ Used = [decimal]0; Growth = [decimal]0; Reserve = [decimal]0; Active = 0; Disks = @(); Vms = @(); Problems = $problems }
    $files = @()
    if (Test-Path -LiteralPath $Root) {
        try { $files = @(& $FileQuery $Root) }
        catch { $problems.Add("workspace enumeration failed ($($_.Exception.Message)); discovery incomplete") }
        foreach ($f in $files) {
            if ($f.Attributes -band [IO.FileAttributes]::ReparsePoint) { $problems.Add("reparse point in the workspace: $($f.FullName) (ambiguous resource identity)"); continue }
            if (-not $f.PSIsContainer) { $inv.Used += [decimal]$f.Length }
        }
    }
    if ($null -eq $VmIdLines) {
        $idf = Join-Path $Root 'vm-ids.txt'
        $VmIdLines = if (Test-Path -LiteralPath $idf) { @(Get-Content -LiteralPath $idf -ErrorAction Stop) } else { @() }
    }
    # Disks: every supported virtual disk (hidden included: -Force above), remaining growth, complete parent chains.
    $disks = @{}
    foreach ($f in @($files | Where-Object { -not $_.PSIsContainer -and $script:VhdExtensions -contains $_.Extension.ToLowerInvariant() })) {
        if ($f.Extension -notin '.vhdx', '.avhdx') { $problems.Add("unsupported disk type $($f.FullName) (only VHDX/AVHDX are in the approved model)"); continue }
        try { $info = & $VhdQuery $f.FullName } catch { $problems.Add("capacity unreadable for $($f.FullName): $($_.Exception.Message)"); continue }
        $size = ConvertTo-GateBBytes $info.Size; $alloc = ConvertTo-GateBBytes $info.FileSize
        if ($null -eq $size -or $null -eq $alloc) { $problems.Add("capacity unreadable for $($f.FullName) (invalid size values)"); continue }
        $disks[$f.FullName.ToLowerInvariant()] = $info
        $inv.Growth += [Math]::Max([decimal]0, $size - $alloc)
        if ([string]$info.VhdType -notin 'Fixed', 'Dynamic', 'Differencing') { $problems.Add("unsupported disk topology $($info.VhdType) for $($f.FullName)") }
    }
    foreach ($k in @($disks.Keys)) {
        $d = $disks[$k]
        if ([string]$d.VhdType -ne 'Differencing') { continue }
        $parent = [string]$d.ParentPath
        if (-not $parent -or -not $parent.StartsWith($Root + '\', [StringComparison]::OrdinalIgnoreCase) -or -not $disks.ContainsKey($parent.ToLowerInvariant())) {
            $problems.Add("incomplete parent or differencing chain: $($d.Path) -> '$parent' (the parent must be an inventoried disk in the workspace)")
        }
    }
    $inv.Disks = @($disks.Keys)
    # Guests: complete enumeration; the recorded current guests must be present unless the transition expects absence.
    $all = $null
    try { $all = @(& $VmQuery) } catch { $problems.Add("VM enumeration failed ($($_.Exception.Message)); discovery incomplete") }
    if ($null -ne $all) {
        $gate = @($all | Where-Object { $script:VmNames -contains $_.Name })
        $inv.Vms = $gate
        $current = @{}
        foreach ($p in @(Test-GateBVmIdLines @($VmIdLines))) { $problems.Add($p) }
        foreach ($l in @($VmIdLines)) {
            $t = ([string]$l) -split ' '
            if ($t.Count -lt 2) { continue }
            if ($script:VmNames -contains $t[0]) { $current[$t[0]] = $t[1] }
            elseif ($t[0] -like '*-Retired') { $base = ($t[0] -replace '-Retired$', ''); if ($current[$base] -eq $t[1]) { $current.Remove($base) } }
        }
        foreach ($n in @($current.Keys)) {
            if (-not ($gate | Where-Object { $_.Name -eq $n }) -and $AttributedAbsence -cnotcontains "$n=$($current[$n])") {
                $problems.Add("recorded guest $n ($($current[$n])) is not registered (unattributed absence: neither retired nor named with its recorded GUID by the prior cleanup ledger; its reserves cannot be attributed)")
            }
        }
        foreach ($x in @($AttributedAbsence)) {
            $nm = ($x -split '=', 2)[0]
            if ($x -cnotmatch '^GAS-GateB-(Linux|Windows)=[0-9a-fA-F-]{36}$' -or $current[$nm] -ne ($x -split '=', 2)[1]) {
                $problems.Add("attributed absence '$x' does not name a recorded current guest with its exact GUID (refused)")
            } elseif ($gate | Where-Object { $_.Name -eq $nm }) { $problems.Add("attributed absence '$x' names a guest that is registered (not absent)") }
        }
        foreach ($vm in $gate) {
            if ($current.ContainsKey($vm.Name) -and [string]$vm.Id -ne $current[$vm.Name]) { $problems.Add("$($vm.Name) is registered as $($vm.Id), not the recorded $($current[$vm.Name])") }
            elseif (-not $current.ContainsKey($vm.Name)) { $problems.Add("$($vm.Name) ($($vm.Id)) is registered but not recorded (ambiguous resource identity)") }
            $mem = if ($vm.DynamicMemoryEnabled) { ConvertTo-GateBBytes $vm.MemoryMaximum } else { ConvertTo-GateBBytes $vm.MemoryStartup }
            if ($null -eq $mem) { $problems.Add("memory configuration of $($vm.Name) unreadable") }
            # Saved-state reserve: a guest not already Saved may be saved at any time (its static memory); a Saved guest's
            # state file is already in the workspace bytes (not counted twice).
            elseif ([string]$vm.State -ne 'Saved') { $inv.Reserve += $mem }
            if ([string]$vm.State -ne 'Off') { $inv.Active++ }
            # D4-45 CP-03: configuration, checkpoint, paging and VM locations established and inside the workspace.
            foreach ($loc in 'Path', 'ConfigurationLocation', 'SnapshotFileLocation', 'SmartPagingFilePath') {
                $lv = if ($vm.PSObject.Properties[$loc]) { [string]$vm.$loc } else { '' }
                if (-not $lv) { $problems.Add("$($vm.Name) $loc is not established (its bytes cannot be attributed)") }
                elseif (-not ($lv.TrimEnd('\') + '\').StartsWith($Root + '\', [StringComparison]::OrdinalIgnoreCase)) {
                    $problems.Add("$($vm.Name) $loc $lv is outside the workspace (unattributed external storage)")
                }
            }
            if ([string]$vm.State -eq 'Saved') {
                $g = [string]$vm.Id
                $state = @($files | Where-Object { -not $_.PSIsContainer -and $_.Extension -in '.vmrs', '.vsv', '.bin' -and $g -and $_.Name.IndexOf($g, [StringComparison]::OrdinalIgnoreCase) -ge 0 })
                if (-not $state.Count) { $problems.Add("$($vm.Name) is Saved but its saved-state file is not an inventoried workspace file named by its GUID (unattributed saved state)") }
            }
            foreach ($hd in @($vm.HardDrives)) {
                $p = [string]$hd.Path
                if (-not $p.StartsWith($Root + '\', [StringComparison]::OrdinalIgnoreCase)) { $problems.Add("$($vm.Name) uses disk $p outside the workspace (unattributed external storage)") }
                elseif (-not $disks.ContainsKey($p.ToLowerInvariant())) { $problems.Add("$($vm.Name) disk $p is not in the workspace inventory") }
            }
        }
    }
    $inv
}

# D4-45 CP-03: strict vm-ids.txt lines. Each is "<guest> <VM GUID>", "<guest>-System|-Evidence|-Checkpoint <disk id>",
# "<guest>-Retired <VM GUID>" or "<guest>-Authority <iso sha256> <record sha256>". Problems for every other line.
function Test-GateBVmIdLines([string[]]$Lines) {
    $problems = New-Object System.Collections.Generic.List[string]
    $id = '[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}'
    $i = 0
    foreach ($l in @($Lines)) {
        $i++
        $s = [string]$l
        if ($s -cmatch "^GAS-GateB-(Linux|Windows)(-(System|Evidence|Checkpoint|Retired))? $id$") { continue }
        if ($s -cmatch '^GAS-GateB-(Linux|Windows)-Authority [0-9a-f]{64} [0-9a-f]{64}$') { continue }
        $problems.Add("malformed or unknown vm-ids.txt line $i ('$s'): resource identity ambiguous (refused, never skipped)")
    }
    $problems
}

function Get-FFreeBytes {
    $v = Get-Volume -DriveLetter F -ErrorAction Stop
    [int64]$v.SizeRemaining
}

# Kept for callers that report usage: fail closed through the inventory.
function Get-GateBUsageBytes { $i = Get-GateBInventory; if ($i.Problems.Count) { throw "resource discovery incomplete: $($i.Problems -join '; ')" }; $i.Used }
function Get-GateBPossibleGrowthBytes { $i = Get-GateBInventory; if ($i.Problems.Count) { throw "resource discovery incomplete: $($i.Problems -join '; ')" }; $i.Growth + $i.Reserve }

# HARD ADMISSION immediately before a storage-changing transition (no warnings). AdditionalBytes: the worst-case bytes
# this step adds (a new disk at its MAXIMUM size, an export at twice the evidence disk, media, traces, temporary files).
# Used + additional + growth + reserves + headroom <= effective ceiling, and free - (additional + growth + reserves +
# headroom) >= effective floor; at most one active guest (counting a guest this transition starts). Returns the
# admission (record digest, operation, step, bytes) for the caller's record.
function Assert-GateBStorage {
    param([Parameter(Mandatory)][object]$AdditionalBytes, [Parameter(Mandatory)][string]$Step, [hashtable]$Approved, [string]$Operation,
          [string]$Guest, [switch]$PlanningOnly, [switch]$StartsGuest, [string[]]$AttributedAbsence = @(), [hashtable]$Seam)
    if ($PlanningOnly) {
        $limits = @{ Ceiling = [decimal]$script:BudgetBytes; Floor = [decimal]$script:FloorBytes; RecordSha = 'none (planning only; admits nothing)'; Operation = 'planning'; Problems = @() }
    } else {
        $limits = Get-GateBEffectiveLimits $Approved $Operation $(if ($Seam -and $Seam.ContainsKey('Now')) { $Seam.Now } else { [datetime]::UtcNow })
        # D4-45 CP-03: the admission is bound to the guest the authority was admitted for ('-' for a guest-independent step).
        if (-not $Guest -or -not $Approved -or [string]$Approved['admitted_guest'] -cne $Guest) {
            $limits.Problems.Add("the authority was admitted for guest '$(if ($Approved) { $Approved['admitted_guest'] })', not '$Guest' (guest binding; stale or mismatched authority)")
        }
    }
    $ia = @{ AttributedAbsence = $AttributedAbsence }
    if ($Seam) { foreach ($k in 'Root', 'VmQuery', 'FileQuery', 'VhdQuery', 'VmIdLines') { if ($Seam.ContainsKey($k)) { $ia[$k] = $Seam[$k] } } }
    $inv = Get-GateBInventory @ia
    $problems = New-Object System.Collections.Generic.List[string]
    foreach ($x in @($limits.Problems) + @($inv.Problems)) { if ($x) { $problems.Add($x) } }
    $free = $null
    try { $free = ConvertTo-GateBBytes $(if ($Seam -and $Seam.ContainsKey('Free')) { & $Seam.Free } else { Get-FFreeBytes }) }
    catch { $problems.Add("F: free space unreadable ($($_.Exception.Message))") }
    if ($null -eq $free -and -not ($problems | Where-Object { $_ -like 'F: free space unreadable*' })) { $problems.Add('F: free space unreadable (invalid value)') }
    $active = $inv.Active + $(if ($StartsGuest) { 1 } else { 0 })
    if ($active -gt 1) { $problems.Add("$active Gate B guests would be active; at most one may be") }
    $used = $inv.Used
    $growth = $inv.Growth + $inv.Reserve
    if ($null -ne $free -and -not $problems.Count) {
        $p = @(Test-GateBAdmission $used $AdditionalBytes $growth $free $limits.Ceiling $limits.Floor)
        foreach ($x in $p) { $problems.Add($x) }
    }
    $GiB = [decimal]1073741824
    $add = ConvertTo-GateBBytes $AdditionalBytes
    '{0}: used {1:N0} + step {2:N0} + growth {3:N0} + saved-state reserve {4:N0} + headroom {5:N0} bytes vs effective ceiling {6:N0} ({7:N2} GiB); F: free {8:N0}, effective floor {9:N0} ({10:N2} GiB); active after {11}; authority {12} ({13})' -f `
        $Step, $used, $add, $inv.Growth, $inv.Reserve, $script:HeadroomBytes, $limits.Ceiling, ($limits.Ceiling / $GiB), $free, $limits.Floor,
        ($limits.Floor / $GiB), $active, $limits.RecordSha, $limits.Operation | Write-Host
    if ($problems.Count) { throw ("STOP ({0}): {1}. Nothing changed; nothing deleted; report to the owner." -f $Step, ($problems -join '; ')) }
    [pscustomobject]@{ Step = $Step; Operation = $limits.Operation; RecordSha = $limits.RecordSha; Ceiling = $limits.Ceiling; Floor = $limits.Floor
                       Used = $used; Additional = $add; Growth = $growth; Free = $free; Active = $active }
}

# The pure admission rule (exact bytes, [decimal]; no overflow). The ceiling and the floor are separate conditions;
# either refuses alone. Defaults are the governing limits (planning only); transitions pass the effective limits.
function Test-GateBAdmission([object]$Used, [object]$Additional, [object]$Growth, [object]$Free,
                             [object]$CeilingBytes = $script:BudgetBytes, [object]$FloorBytes = $script:FloorBytes) {
    $problems = New-Object System.Collections.Generic.List[string]
    $v = @{}
    foreach ($k in 'Used', 'Additional', 'Growth', 'Free', 'CeilingBytes', 'FloorBytes') {
        $v[$k] = ConvertTo-GateBBytes (Get-Variable -Name $k -ValueOnly)
        if ($null -eq $v[$k]) { $problems.Add("invalid resource value $k ($(Get-Variable -Name $k -ValueOnly)): not a non-negative integral byte count") }
    }
    if ($problems.Count) { return $problems }
    if ($v.CeilingBytes -gt [decimal]$script:BudgetBytes -or $v.FloorBytes -lt [decimal]$script:FloorBytes) {
        $problems.Add('the limits passed are weaker than the governing 140 GiB ceiling and 30 GiB floor'); return $problems
    }
    $GiB = [decimal]1073741824
    $projected = $v.Used + $v.Additional + $v.Growth + [decimal]$script:HeadroomBytes
    $projectedFree = $v.Free - $v.Additional - $v.Growth - [decimal]$script:HeadroomBytes
    if ($projected -gt $v.CeilingBytes) { $problems.Add(('the fully grown projection {0:N0} bytes ({1:N2} GiB) exceeds the {2:0.##} GiB ceiling ({3:N0} bytes)' -f $projected, ($projected / $GiB), ($v.CeilingBytes / $GiB), $v.CeilingBytes)) }
    if ($projectedFree -lt $v.FloorBytes) { $problems.Add(('the fully grown projection leaves {0:N0} bytes ({1:N2} GiB) free on F:, under the {2:0.##} GiB floor ({3:N0} bytes)' -f $projectedFree, ($projectedFree / $GiB), ($v.FloorBytes / $GiB), $v.FloorBytes)) }
    $problems
}

# A VM by name, from a complete enumeration: $null only when the enumeration succeeded and holds no such VM.
function Get-GateBVmOrNull([string]$Name) {
    $all = @(Get-VM -ErrorAction Stop)
    $m = @($all | Where-Object { $_.Name -eq $Name })
    if ($m.Count -gt 1) { throw "More than one VM is named $Name (ambiguous). Stop and report." }
    if ($m.Count) { $m[0] } else { $null }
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

# D4-43 CP-05: the CURRENT recorded identifier of <Key> (the last "<Key> <id>" line of vm-ids.txt), or $null.
function Get-GateBCurrentId([string[]]$Lines, [string]$Key) {
    $vals = @(@($Lines) | Where-Object { $_ -like "$Key *" } | ForEach-Object { ($_ -split ' ')[1] })
    if ($vals.Count -eq 0) { return $null }
    $vals[-1]
}

# D4-43 CP-05: resume vs rebuild. A guest name may be provisioned again (a checkpoint-free REBUILD: a new VM, new GUID,
# new disks, new enrolment by its own machine digest) only after 09-Cleanup removed the previous one and recorded
# "<Name>-Retired <old GUID>". Problems when any earlier GUID of the name is not retired; -ForNewProvision requires
# every recorded GUID of the name to be retired (nothing current). A resume never changes the GUID.
function Test-GateBRebuildLineage([string[]]$Lines, [string]$Name, [switch]$ForNewProvision) {
    $problems = New-Object System.Collections.Generic.List[string]
    $guids = @(@($Lines) | Where-Object { $_ -like "$Name *" } | ForEach-Object { ($_ -split ' ')[1] })
    $retired = @(@($Lines) | Where-Object { $_ -like "$Name-Retired *" } | ForEach-Object { ($_ -split ' ')[1] })
    $mustBeRetired = if ($ForNewProvision) { $guids } elseif ($guids.Count -gt 1) { $guids[0..($guids.Count - 2)] } else { @() }
    foreach ($g in $mustBeRetired) { if ($retired -notcontains $g) { $problems.Add("$Name $g was never retired by 09-Cleanup (a rebuild needs the previous guest removed and recorded)") } }
    $problems
}

# D4-41 CP-06: a Gate B VM is identified by its name AND the VM GUID recorded at creation; its files are under the root.
# D4-43 CP-05: the current GUID is the last recorded one, and every earlier GUID of the name must have been retired.
function Assert-GateBVm([string]$Name) {
    if ($script:VmNames -notcontains $Name) { throw "Not a Gate B VM name: $Name" }
    $vm = Get-VM -Name $Name -ErrorAction Stop
    $ids = Join-Path $script:Root 'vm-ids.txt'
    $lines = if (Test-Path -LiteralPath $ids) { @(Get-Content -LiteralPath $ids) } else { @() }
    $lineage = @(Test-GateBRebuildLineage $lines $Name)
    if ($lineage.Count) { throw "$($lineage -join '; '). Stop and report." }
    if ((Get-GateBCurrentId $lines $Name) -ne $vm.Id.Guid) { throw "$Name is not the VM recorded at creation (GUID $($vm.Id.Guid)). Stop and report." }
    Assert-UnderRoot $vm.Path | Out-Null
    Get-VMHardDiskDrive -VMName $Name | ForEach-Object { Assert-UnderRoot $_.Path | Out-Null }
    $vm
}

# D4-41 CP-06: at most one Gate B guest runs at a time.
function Assert-OneActiveGuest([string]$Starting) {
    # D4-44 CP-03: a complete enumeration (an enumeration error is never "no guest running").
    $running = @(@(Get-VM -ErrorAction Stop) | Where-Object { $script:VmNames -contains $_.Name -and $_.State -ne 'Off' -and $_.Name -ne $Starting })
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
    $a = ConvertFrom-GateBGuardOutput @($out)
    # D4-44 CP-03: the admission is bound to its operation and guest; resource admission refuses another operation's record.
    $a['admitted_operation'] = $Operation
    $a['admitted_guest'] = $Guest
    $a
}

# D4-44 CP-02 / D4-45: runs gateb.identity.EvidenceMain (register, export-verify, receipt, cleanup-plan, cleanup-start) from the checkout's verified
# class tree; the verifier admits its own authority. Returns @{ Exit; Lines }.
function Invoke-GateBEvidenceMain([string[]]$Arguments) {
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $java)) { throw "JAVA_HOME\bin\java.exe not found ($java)." }
    $out = & $java -cp (Join-Path $Arguments[1] 'gateb\target\classes') gateb.identity.EvidenceMain @Arguments
    @{ Exit = $LASTEXITCODE; Lines = @($out) }
}

function Get-GateBSha256([byte[]]$Bytes) {
    (([Security.Cryptography.SHA256]::Create().ComputeHash($Bytes)) | ForEach-Object { $_.ToString('x2') }) -join ''
}

# D4-43 CP-04: the guard's output -> the approved record values plus the EXACT admitted record bytes, verified against
# the digest the guard admitted (which it verified against the owner channel). Callers use admitted_bytes and never
# read the record file again, so a record swapped after validation is never transferred. medium_descriptor: the exact
# descriptor bytes the guard produced for operation 'authority'.
function ConvertFrom-GateBGuardOutput([string[]]$Lines) {
    $approved = @{}; $admitted = @{}
    foreach ($l in @($Lines)) {
        if ($l -cmatch '^APPROVED ([a-z_0-9]+)=(.*)$') { $t = $approved } elseif ($l -cmatch '^ADMITTED ([a-z_0-9]+)=(.*)$') { $t = $admitted } else { continue }
        if ($t.ContainsKey($Matches[1])) { throw "The guard output repeats $($Matches[1]). Nothing changed." }
        $t[$Matches[1]] = $Matches[2]
    }
    if (-not $approved['record']) { throw 'The guard returned no approved record values. Nothing changed.' }
    if ($admitted['record_sha256'] -cnotmatch '^[0-9a-f]{64}$' -or -not $admitted['record_base64']) { throw 'The guard did not hand over the admitted record. Nothing changed.' }
    try { $bytes = [Convert]::FromBase64String($admitted['record_base64']) } catch { throw 'The handed-over record is not valid base64. Nothing changed.' }
    if ((Get-GateBSha256 $bytes) -cne $admitted['record_sha256']) { throw 'The handed-over record bytes do not match the admitted digest. Nothing changed.' }
    $approved['admitted_sha256'] = $admitted['record_sha256']
    $approved['admitted_bytes'] = $bytes
    # D4-44 CP-02: the admitted schedule's identity and the cases with a sanitized publication obligation.
    foreach ($k in 'schedule_id', 'schedule_sha256', 'sanitized_cases') { if ($admitted.ContainsKey($k)) { $approved[$k] = $admitted[$k] } }
    if ($admitted.ContainsKey('medium_descriptor_base64')) {
        try { $approved['medium_descriptor'] = [Convert]::FromBase64String($admitted['medium_descriptor_base64']) } catch { throw 'The medium descriptor is not valid base64. Nothing changed.' }
    }
    $approved
}

# D4-43 CP-04: problems of the medium descriptor against the admitted record and the named guest (empty when exact).
function Test-GateBMediumDescriptor([byte[]]$Descriptor, [hashtable]$Approved, [string]$VmName) {
    $problems = New-Object System.Collections.Generic.List[string]
    $g = $null
    try { $g = Get-GateBApprovedGuest $Approved $VmName } catch { $problems.Add("guest $VmName is not named by the approved record"); return $problems }
    $want = "medium_format=1`nrecord=$($Approved['record'])`ngeneration=$($Approved['generation'])`nstage=$($Approved['stage'])`nguest=$VmName`nguest_machine=$($g.Machine)`nrecord_sha256=$($Approved['admitted_sha256'])`nvalid_until=$($Approved['valid_until'])`n"
    $have = if ($Descriptor) { [Text.Encoding]::ASCII.GetString($Descriptor) } else { '' }
    if ($have -cne $want) { $problems.Add('the medium descriptor does not state exactly this record, generation, stage, guest, enrolled machine, digest and expiry') }
    $problems
}

# D4-43 CP-04: a built image carries each needle as contiguous bytes (ISO 9660 stores file data uncompressed and
# contiguously). Empty when every needle is present; a partially constructed medium is refused.
function Test-GateBIsoCarries([string]$Path, [hashtable]$Needles) {
    $problems = New-Object System.Collections.Generic.List[string]
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { $problems.Add("$Path does not exist"); return $problems }
    $latin = [Text.Encoding]::GetEncoding(28591)
    $hay = $latin.GetString([IO.File]::ReadAllBytes($Path))
    foreach ($k in $Needles.Keys) {
        if ($hay.IndexOf($latin.GetString([byte[]]$Needles[$k]), [StringComparison]::Ordinal) -lt 0) { $problems.Add("the image does not carry the exact $k") }
    }
    $problems
}

# D4-43 CP-04: an attributable ledger line (UTC time first). Ledgers are append-only.
function Add-GateBLedgerLine([string]$Path, [string]$Line) {
    "$((Get-Date).ToUniversalTime().ToString('o')) $Line" | Add-Content -Encoding ASCII -LiteralPath $Path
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
    $have = (Get-VHD -Path $path).DiskIdentifier
    if ((Get-GateBCurrentId @(Get-Content -LiteralPath $ids) "$Name-Evidence") -ne $have) { throw "The evidence disk of $Name ($have) is not the disk recorded at creation of the current guest. Stop and report." }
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
# D4-43 CP-04: -BeforePublication checks the manifest and tree only (the markers are not yet final).
function Test-GateBManifest([string]$Base, [switch]$BeforePublication) {
    $problems = New-Object System.Collections.Generic.List[string]
    $m = Join-Path $Base 'SHA256SUMS-exact.txt'
    if (-not $BeforePublication) {
        if (Test-Path -LiteralPath (Join-Path $Base 'INCOMPLETE')) { $problems.Add("$Base is marked INCOMPLETE") }
        if (-not (Test-Path -LiteralPath (Join-Path $Base 'COMPLETE'))) { $problems.Add("$Base has no COMPLETE marker") }
    }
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
# D4-44 CP-02: SUPERSEDED for cleanup by EvidenceMain cleanup-verify (schedule-derived exports, approved destination,
# owner-approved receipt); no script calls it. Retained only for the D4-42 FC-06 synthetic controls.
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

# D4-43 CP-04 export binding -------------------------------------------------------------------------------------

# The export destination is the approved one: <Root>\Evidence\<RunLabel>, where the record's evidence names exactly
# that directory or the whole <Root>\Evidence tree.
function Test-GateBExportDestination([hashtable]$Approved, [string]$Root, [string]$RunLabel) {
    $problems = New-Object System.Collections.Generic.List[string]
    $dest = Join-Path (Join-Path $Root 'Evidence') $RunLabel
    $ev = [string]$Approved['evidence']
    if (-not ($ev -ieq $dest -or $ev -ieq (Join-Path $Root 'Evidence'))) { $problems.Add("the approved evidence destination $ev does not cover $dest") }
    $problems
}

# The evidence volume is the recorded disk with exactly one partition and one volume of the expected filesystem.
function Test-GateBEvidenceVolume([string]$RecordedId, [string]$ObservedId, [int]$Partitions, [int]$Volumes, [string]$FileSystem, [string]$Wanted, [string]$DriveLetter) {
    $problems = New-Object System.Collections.Generic.List[string]
    if (-not $RecordedId -or $ObservedId -ne $RecordedId) { $problems.Add("foreign evidence disk $ObservedId (recorded $RecordedId)") }
    if ($Partitions -ne 1 -or $Volumes -ne 1) { $problems.Add("unexpected volume layout ($Partitions partitions, $Volumes volumes)") }
    if ($FileSystem -ne $Wanted) { $problems.Add("unexpected filesystem $FileSystem (expected $Wanted)") }
    if (-not $DriveLetter) { $problems.Add('the read-only evidence volume has no drive letter') }
    $problems
}

# Explicit expected membership: the run directory holds exactly the expected relative files (none missing, none extra).
# D4-44 CP-02: SUPERSEDED for export by the schedule population (EvidenceMain export-verify); no script calls it with a
# caller-supplied list. Retained only for the D4-43 CP-04 synthetic controls.
function Test-GateBExpectedMembers([string[]]$Present, [string[]]$Expected) {
    $problems = New-Object System.Collections.Generic.List[string]
    $exp = @($Expected | Where-Object { $_ })
    if ($exp.Count -lt 1) { $problems.Add('no expected evidence member named (an export is never complete without one)'); return $problems }
    $pre = @($Present | Where-Object { $_ })
    foreach ($e in $exp) { if ($pre -notcontains $e) { $problems.Add("missing expected evidence: $e") } }
    foreach ($q in $pre) { if ($exp -notcontains $q) { $problems.Add("unexpected evidence member: $q") } }
    $problems
}

# Attachment provenance: every guest admission recorded in the exported evidence (MEDIUM_DESCRIPTOR_SHA256=..., written
# by each guest recorder) names a medium the HOST attached to this VM (Authority\attachments.txt ATTACHED line). The
# guest's optical contents alone never establish provenance.
function Test-GateBAttachmentProvenance([string]$ExactDir, [string]$Ledger, [string]$VmGuid) {
    $problems = New-Object System.Collections.Generic.List[string]
    $tokens = @{}
    foreach ($f in @(Get-ChildItem -LiteralPath $ExactDir -Recurse -File -Force -ErrorAction SilentlyContinue | Where-Object { $_.Extension -in '.txt', '.log' })) {
        foreach ($m in [regex]::Matches([IO.File]::ReadAllText($f.FullName), 'MEDIUM_DESCRIPTOR_SHA256=(\S+)')) { $tokens[$m.Groups[1].Value] = $true }
    }
    if ($tokens.Count -eq 0) { $problems.Add('unestablished attachment provenance: the evidence records no guest authority admission'); return $problems }
    $attached = if (Test-Path -LiteralPath $Ledger) { @(Get-Content -LiteralPath $Ledger | Where-Object { $_ -match " ATTACHED " -and $_ -match " vm=$([regex]::Escape($VmGuid)) " }) } else { @() }
    foreach ($t in $tokens.Keys) {
        if ($t -notmatch '^[0-9a-f]{64}$' -or -not ($attached | Where-Object { $_ -match " descriptor_sha256=$t( |$)" })) {
            $problems.Add("unestablished attachment provenance: guest admission with medium descriptor $t has no host ATTACHED entry for VM $VmGuid")
        }
    }
    $problems
}

# Publishes COMPLETE only after the manifest re-verifies the whole exact tree and no other problem is outstanding;
# otherwise the reasons are appended to INCOMPLETE and the attempt is preserved.
function Complete-GateBExport([string]$Dest, [string[]]$OtherProblems, [string]$Note) {
    $problems = @(@($OtherProblems | Where-Object { $_ }) + @(Test-GateBManifest $Dest -BeforePublication))
    if ($problems.Count) {
        "not published: $($problems -join '; ')" | Add-Content -Encoding ASCII -LiteralPath (Join-Path $Dest 'INCOMPLETE')
        throw "Export $Dest is kept INCOMPLETE: $($problems -join '; ')"
    }
    $tmp = Join-Path $Dest 'COMPLETE.tmp'
    $Note | Set-Content -Encoding ASCII -LiteralPath $tmp
    Move-Item -LiteralPath $tmp -Destination (Join-Path $Dest 'COMPLETE')
    Remove-Item -LiteralPath (Join-Path $Dest 'INCOMPLETE')
    $final = @(Test-GateBManifest $Dest)
    if ($final.Count) { throw "Export $Dest failed final verification: $($final -join '; ')" }
}

# D4-43 CP-04 cleanup binding ------------------------------------------------------------------------------------

# A guest folder is removed only when every file in it is accounted for: each virtual disk by a DiskIdentifier recorded
# at creation for THIS guest, every other file by the VM's own GUID in its path. Nothing is removed by name alone. An
# absent folder (repeated cleanup) has no problems.
function Test-GateBCleanupScope([string]$Folder, [string]$VmName, [string]$VmGuid, [hashtable]$Recorded, [hashtable]$DiskIds) {
    $problems = New-Object System.Collections.Generic.List[string]
    if (-not (Test-Path -LiteralPath $Folder)) { return $problems }
    foreach ($f in @(Get-ChildItem -LiteralPath $Folder -Recurse -File -Force)) {
        $rel = $f.FullName.Substring($Folder.TrimEnd('\').Length + 1)
        if ($f.Extension -in '.vhdx', '.avhdx') {
            $id = $DiskIds[$f.FullName]
            if (-not $id -or -not $Recorded.ContainsKey($id) -or -not ($Recorded[$id] -like "$VmName*")) { $problems.Add("wrong cleanup resource: disk $rel ($id) was not recorded at creation for $VmName") }
        } elseif (-not $VmGuid -or $rel -notmatch [regex]::Escape($VmGuid)) {
            $problems.Add("wrong cleanup resource: $rel is not identified as $VmName's ($VmGuid); not removed by name alone")
        }
    }
    $problems
}

# The Authority folder: each image is one recorded at construction (vm-ids "<Name>-Authority <iso sha256> ..."); a
# partial image is a preserved incomplete attempt and stops cleanup.
function Test-GateBAuthorityScope([string]$Folder, [string[]]$VmIdLines) {
    $problems = New-Object System.Collections.Generic.List[string]
    if (-not (Test-Path -LiteralPath $Folder)) { return $problems }
    $known = @{}
    foreach ($l in @($VmIdLines)) { $f = $l -split ' '; if ($f.Count -ge 2 -and $f[0] -like '*-Authority') { $known[$f[1]] = $true } }
    foreach ($f in @(Get-ChildItem -LiteralPath $Folder -Recurse -File -Force)) {
        if ($f.Name -eq 'attachments.txt') { continue }
        if ($f.Name -like '*.partial') { $problems.Add("incomplete medium attempt $($f.Name) is preserved; cleanup stops"); continue }
        if ($f.Extension -ne '.iso' -or -not $known.ContainsKey((Get-FileHash -Algorithm SHA256 -LiteralPath $f.FullName).Hash.ToLowerInvariant())) {
            $problems.Add("wrong cleanup resource: $($f.Name) is not a recorded authority medium")
        }
    }
    $problems
}

# ---- D4-45 production transitions (thin gateb/vm scripts call these) ---------------------------------------------------
# The decisions, ordering and scope handling of 03, 07, 08 and 09 live here, unchanged between production and the
# production-composition controls (gateb/vm-controls/CP45-ProductionControls.ps1). -Effects replaces ONLY external
# effects: the owner-channel admission (Authority), the Java verifier process (Java), the workspace volume check, the
# Hyper-V verbs, the F: free-space reading, operator input (Confirm) and the inventory queries (StorageSeam). No gateb/vm
# script passes -Effects.

function Get-GateBEffects([hashtable]$Effects) {
    $fx = @{
        Authority     = { param($Repo, $Operation, $Guest) Assert-GateBAuthority -Repo $Repo -Operation $Operation -Guest $Guest }
        Java          = { param([string[]]$Arguments) Invoke-GateBEvidenceMain $Arguments }
        Workspace     = { Assert-GateBWorkspace }
        Vm            = { param($Name) if (Get-GateBVmOrNull $Name) { Assert-GateBVm $Name } else { $null } }
        OneActive     = { param($Name) Assert-OneActiveGuest $Name }
        Posture       = { param($Name, $Posture) Set-GateBNetworkPosture $Name $Posture | Out-Null }
        Configuration = { param($Approved, $Name, $Posture) Assert-GateBVmConfiguration $Approved $Name $Posture | Out-Null }
        StartVm       = { param($Name) Start-VM -Name $Name }
        RestartVm     = { param($Name) Restart-VM -Name $Name -Force }
        StopVm        = { param($Name) Stop-VM -Name $Name -TurnOff -Force }
        RemoveVm      = { param($Name) Get-VMSnapshot -VMName $Name | Remove-VMSnapshot; while ((Get-VM -Name $Name).Status -match 'Merging') { Start-Sleep -Seconds 5 }; Remove-VM -Name $Name -Force }
        VhdId         = { param($Path) [string](Get-VHD -Path $Path -ErrorAction Stop).DiskIdentifier }
        CreateGuest   = { param($Spec, $Approved, $IdsFile) New-GateBGuest $Spec $Approved $IdsFile }
        Confirm       = { param($Prompt) Read-Host $Prompt }
        Free          = { Get-FFreeBytes }
        StorageSeam   = $null
    }
    if ($Effects) { foreach ($k in @($Effects.Keys)) { if (-not $fx.ContainsKey($k)) { throw "unknown effect $k" }; $fx[$k] = $Effects[$k] } }
    $fx
}

# The resource admission of a transition, bound to its operation and guest, issued immediately before its mutation.
function Invoke-GateBAdmission([hashtable]$Fx, [hashtable]$Approved, [string]$Operation, [string]$Guest, [object]$Add, [string]$Step, [switch]$StartsGuest) {
    $a = @{ AdditionalBytes = $Add; Step = $Step; Approved = $Approved; Operation = $Operation; Guest = $Guest; StartsGuest = $StartsGuest }
    if ($Fx.StorageSeam) { $a.Seam = $Fx.StorageSeam }
    Assert-GateBStorage @a
}

function Get-GateBProblemText($Result) {
    $p = @(@($Result.Lines) | Where-Object { $_ -like 'PROBLEM *' })
    if ($p.Count) { $p -join '; ' } else { "verifier exit $($Result.Exit): $(@($Result.Lines) -join ' | ')" }
}

# 03: creates ONE named guest under 'provision' (D4-45 CP-04: a provision-stage record with the empty evidence
# contract). Order: authority -> workspace -> approved configuration -> absence and rebuild lineage -> admission
# (bound, immediately before) -> creation. -ExpectedAbsent is gone: a new name is simply not yet recorded.
function Invoke-GateBCreateVm {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
          [Parameter(Mandatory)][string]$Iso, [hashtable]$Effects)
    $fx = Get-GateBEffects $Effects
    $approved = & $fx.Authority $Repo 'provision' $VmName
    & $fx.Workspace
    $Iso = Assert-UnderRoot $Iso
    $g = Get-GateBApprovedGuest $approved $VmName
    $root = Get-GateBRoot
    $specs = @(
        @{ Name = 'GAS-GateB-Linux';   Dir = "$root\Linux";   Cpu = 2; Ram = 4GB; Disk = 40GB; Iso = $Iso; Template = 'MicrosoftUEFICertificateAuthority' },
        @{ Name = 'GAS-GateB-Windows'; Dir = "$root\Windows"; Cpu = 2; Ram = 6GB; Disk = 80GB; Iso = $Iso; Template = 'MicrosoftWindows' }
    )
    $s = @($specs | Where-Object { $_.Name -eq $VmName })[0]
    if ($s.Cpu -ne $g.Cpu -or $s.Ram -ne ($g.MemoryMB * 1MB) -or $s.Disk -ne ($g.DiskGB * 1GB)) { throw "The approved configuration of $VmName differs from this script's. Nothing created." }
    if (& $fx.Vm $VmName) { throw "$VmName already exists. Stop and report." }
    $idsFile = Join-Path $root 'vm-ids.txt'
    $prior = @(Test-GateBRebuildLineage @(if (Test-Path -LiteralPath $idsFile) { Get-Content -LiteralPath $idsFile }) $VmName -ForNewProvision)
    if ($prior.Count) { throw "Rebuild refused, nothing created: $($prior -join '; ')" }
    Invoke-GateBAdmission $fx $approved 'provision' $VmName ($s.Disk + 2GB + $s.Ram) "Create $VmName (fully grown, with saved-state allowance)" | Out-Null
    & $fx.CreateGuest $s $approved $idsFile
    'Start ONE VM at a time (Assert-OneActiveGuest); the other guest is provisioned only after this one is exported and removed.'
}

# The 03 mutation itself (Hyper-V): Generation 2, dynamic VHDX, checkpoints disabled, 2 GiB evidence VHDX, adapter
# disconnected; identities recorded in vm-ids.txt as they are created.
function New-GateBGuest([hashtable]$s, [hashtable]$Approved, [string]$IdsFile) {
    $vhd = Join-Path $s.Dir "$($s.Name).vhdx"
    New-VM -Name $s.Name -Generation 2 -Path $s.Dir -MemoryStartupBytes $s.Ram -NewVHDPath $vhd -NewVHDSizeBytes $s.Disk -SwitchName 'Default Switch' | Out-Null
    $vm = Get-VM -Name $s.Name
    "$($s.Name) $($vm.Id.Guid)" | Add-Content -Encoding ASCII -LiteralPath $IdsFile
    "$($s.Name)-System $((Get-VHD -Path $vhd).DiskIdentifier)" | Add-Content -Encoding ASCII -LiteralPath $IdsFile
    Set-VM -Name $s.Name -ProcessorCount $s.Cpu -StaticMemory -CheckpointType Disabled -AutomaticCheckpointsEnabled $false `
        -SnapshotFileLocation (Join-Path $s.Dir 'Checkpoints') -SmartPagingFilePath $s.Dir -AutomaticStartAction Nothing -AutomaticStopAction ShutDown
    Set-VMFirmware -VMName $s.Name -EnableSecureBoot On -SecureBootTemplate $s.Template
    Assert-GateBApprovedMedium $Approved $s.Iso | Out-Null   # SHA-256 computed now, immediately before attachment
    Add-VMDvdDrive -VMName $s.Name -Path $s.Iso
    Set-VMFirmware -VMName $s.Name -FirstBootDevice (Get-VMDvdDrive -VMName $s.Name)
    $ev = Join-Path $s.Dir "$($s.Name)-Evidence.vhdx"
    New-VHD -Path $ev -SizeBytes 2GB -Dynamic | Out-Null
    "$($s.Name)-Evidence $((Get-VHD -Path $ev).DiskIdentifier)" | Add-Content -Encoding ASCII -LiteralPath $IdsFile
    Add-VMHardDiskDrive -VMName $s.Name -Path $ev
    Disable-VMIntegrationService -VMName $s.Name -Name 'Guest Service Interface'   # no host file copy, no shared folders
    Set-GateBNetworkPosture $s.Name Offline | Out-Null
    Assert-GateBVmConfiguration $Approved $s.Name Offline | Out-Null
    "created $($s.Name) ($($vm.Id.Guid)): $($s.Cpu) vCPU, $([int]($s.Ram/1GB)) GiB, $([int]($s.Disk/1GB)) GiB dynamic VHDX, 2 GiB evidence VHDX, adapter disconnected"
}

# 07 (D4-45 CP-03 adjacency): the admission precedes the first mutation; nothing (not even the Authority folder or a
# ledger line) is created before it. Order: authority -> workspace -> guest state -> descriptor -> no prior attempt ->
# admission (16 MiB, guest bound) -> folder, BUILD-STARTED, staging, image, attachment.
function Invoke-GateBAuthorityMedium {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName, [hashtable]$Effects)
    $fx = Get-GateBEffects $Effects
    $approved = & $fx.Authority $Repo 'authority' $VmName
    & $fx.Workspace
    $vm = & $fx.Vm $VmName
    if (-not $vm) { throw "$VmName is not registered. Nothing built." }
    if ([string]$vm.State -ne 'Off') { throw "$VmName must be Off before its authority medium is attached." }
    $bytes = [byte[]]$approved['admitted_bytes']          # the exact admitted bytes (never re-read from the record file)
    $digest = $approved['admitted_sha256']
    $descriptor = [byte[]]$approved['medium_descriptor']
    $dp = @(Test-GateBMediumDescriptor $descriptor $approved $VmName)
    if ($dp.Count) { throw "Medium descriptor refused, nothing built: $($dp -join '; ')" }
    $dir = Assert-UnderRoot (Join-Path (Get-GateBRoot) 'Authority')
    $iso = Join-Path $dir ("{0}-{1}-g{2}-{3}.iso" -f $VmName, $approved['record'], $approved['generation'], $digest.Substring(0, 16))
    $partial = "$iso.partial"
    if ((Test-Path -LiteralPath $iso) -or (Test-Path -LiteralPath $partial)) { throw "$iso (or an incomplete attempt of it) already exists; an authority medium is never rewritten." }
    Invoke-GateBAdmission $fx $approved 'authority' $VmName 16MB "Authority medium for $VmName" | Out-Null
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $ledger = Join-Path $dir 'attachments.txt'
    $descSha = Get-GateBSha256 $descriptor
    $who = "vm=$([string]$vm.Id) guest=$VmName generation=$($approved['generation']) record=$($approved['record']) record_sha256=$digest descriptor_sha256=$descSha"
    Add-GateBLedgerLine $ledger "BUILD-STARTED $who"
    $pvLine = [Text.Encoding]::ASCII.GetBytes("$digest`n")
    $stage = Assert-UnderRoot (Join-Path $dir ("stage-" + [Guid]::NewGuid()))
    New-Item -ItemType Directory -Path (Join-Path $stage 'GASPV') | Out-Null
    try {
        [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\PV.sha256'), $pvLine)
        [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\PERSISTENT-PREPARATION.authorization'), $bytes)
        [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\MEDIUM.txt'), $descriptor)
        $fsi = New-Object -ComObject IMAPI2FS.MsftFileSystemImage
        $fsi.FileSystemsToCreate = 3   # ISO 9660 + Joliet
        $fsi.VolumeName = 'GASPV'
        $fsi.Root.AddTree($stage + '\GASPV', $true)
        $stream = $fsi.CreateResultImage().ImageStream
        if (-not ('GateB.IsoWriter' -as [type])) {
            Add-Type -TypeDefinition @'
namespace GateB {
    using System; using System.IO; using System.Runtime.InteropServices.ComTypes;
    public static class IsoWriter {
        public static void Write(object comStream, string path) {
            IStream s = (IStream)comStream; byte[] buf = new byte[65536]; IntPtr pRead = System.Runtime.InteropServices.Marshal.AllocHGlobal(4);
            try { using (FileStream f = new FileStream(path, FileMode.CreateNew, FileAccess.Write)) {
                while (true) { s.Read(buf, buf.Length, pRead); int n = System.Runtime.InteropServices.Marshal.ReadInt32(pRead); if (n <= 0) break; f.Write(buf, 0, n); } } }
            finally { System.Runtime.InteropServices.Marshal.FreeHGlobal(pRead); }
        }
    }
}
'@
        }
        [GateB.IsoWriter]::Write($stream, $partial)
        $carry = @(Test-GateBIsoCarries $partial @{ 'admitted record' = $bytes; 'medium descriptor' = $descriptor; 'digest line' = $pvLine })
        if ($carry.Count) { throw "the built image is not the admitted medium: $($carry -join '; ')" }
    } catch {
        Add-GateBLedgerLine $ledger "BUILD-FAILED $who reason=$($_.Exception.Message -replace '\s+', '_')"
        throw "Authority medium construction failed; $partial (if any) is kept as an incomplete attempt and never attached: $($_.Exception.Message)"
    } finally {
        Remove-Item -LiteralPath $stage -Recurse -Force
    }
    Move-Item -LiteralPath $partial -Destination $iso
    Set-ItemProperty -LiteralPath $iso -Name IsReadOnly -Value $true
    $isoSha = (Get-FileHash -Algorithm SHA256 -LiteralPath $iso).Hash.ToLowerInvariant()
    "$VmName-Authority $isoSha $digest" | Add-Content -Encoding ASCII -LiteralPath (Join-Path (Get-GateBRoot) 'vm-ids.txt')
    try {
        Get-VMDvdDrive -VMName $VmName | Where-Object { $_.Path -and (Split-Path (Split-Path $_.Path) -Leaf) -eq 'Authority' } | Remove-VMDvdDrive
        Add-VMDvdDrive -VMName $VmName -Path $iso
        $att = @(Get-VMDvdDrive -VMName $VmName | Where-Object { $_.Path -and (Split-Path (Split-Path $_.Path) -Leaf) -eq 'Authority' })
        if ($att.Count -ne 1 -or $att[0].Path -ne $iso) { throw "$($att.Count) authority media attached (exactly $iso required)" }
        if ((Get-FileHash -Algorithm SHA256 -LiteralPath $att[0].Path).Hash.ToLowerInvariant() -ne $isoSha) { throw 'the attached image changed after construction' }
        & $fx.Configuration $approved $VmName 'Offline'
    } catch {
        Add-GateBLedgerLine $ledger "ATTACH-FAILED $who medium_sha256=$isoSha reason=$($_.Exception.Message -replace '\s+', '_')"
        throw "Authority medium attachment failed (recorded; no recorder may rely on it): $($_.Exception.Message)"
    }
    Add-GateBLedgerLine $ledger "ATTACHED $who medium_sha256=$isoSha"
    "authority medium $iso (sha256 $isoSha) carrying record $($approved['record']) generation $($approved['generation']) digest $digest attached to $VmName"
}

# 08 (D4-45 CP-02 / CP-03): authority (a schedule-free host step) -> workspace -> guest -> one active -> state (Saved is
# refused explicitly: Saved-state resume is DEFERRED) -> admission (guest bound, immediately before) -> for record and
# resume, the durable LAUNCHED registration of exactly the scheduled attempts this start may run (EvidenceMain register:
# validated against the schedule, appended with DSYNC to Authority\attachments.txt) -> posture -> configuration -> start.
# A -Restart continues the attempt already registered (it registers nothing).
function Invoke-GateBStartGuest {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
          [Parameter(Mandatory)][ValidateSet('setup', 'record', 'resume')][string]$Operation, [string[]]$Attempt = @(), [switch]$Restart,
          [Parameter(Mandatory)][string]$Script, [hashtable]$Effects)
    $fx = Get-GateBEffects $Effects
    $Attempt = @($Attempt | Where-Object { $_ })
    if ($Operation -eq 'setup' -or $Restart) {
        if ($Attempt.Count) { throw '-Attempt registers new scheduled attempts; it applies only to a record or resume start (a restart continues the registered attempt). Nothing changed.' }
    } elseif (-not $Attempt.Count) { throw "A '$Operation' start must name the scheduled attempts it launches (-Attempt <case>/a<N>); they are registered durably before Start-VM. Nothing changed." }
    $approved = & $fx.Authority $Repo $Operation $VmName
    & $fx.Workspace
    $vm = & $fx.Vm $VmName
    if (-not $vm) { throw "$VmName is not registered. Nothing changed." }
    & $fx.OneActive $VmName
    $state = [string]$vm.State
    if ($state -eq 'Saved') { throw "$VmName is Saved. Saved-state resume is DEFERRED and UNSUPPORTED (D4-45 CP-03): a Saved guest is refused explicitly. Nothing changed; report to the owner." }
    if ($Restart -and $state -ne 'Running') { throw "$VmName is $state; -Restart applies only to a running guest. Nothing changed." }
    if (-not $Restart -and $state -ne 'Off') { throw "$VmName is $state, not Off. Nothing changed." }
    $posture = if ($Operation -eq 'setup') { 'Setup' } else { 'Offline' }
    $admission = Invoke-GateBAdmission $fx $approved $Operation $VmName 0 "Start $VmName ($Operation)" -StartsGuest:(-not $Restart)
    if ($Operation -ne 'setup' -and -not $Restart) {
        $r = & $fx.Java (@('register', $Repo, $VmName, [string]$vm.Id, (Join-Path (Get-GateBRoot) 'Authority\attachments.txt'), $Operation, $Script) + $Attempt)
        $reg = @(@($r.Lines) | Where-Object { $_ -like 'REGISTERED *' })
        if ($r.Exit -ne 0 -or $reg.Count -ne 1) { throw "Launch registration refused; the guest is not started: $(Get-GateBProblemText $r)" }
        $reg[0]
    }
    & $fx.Posture $VmName $posture
    & $fx.Configuration $approved $VmName $posture
    if ($Restart) { & $fx.RestartVm $VmName } else { & $fx.StartVm $VmName }
    "$VmName started for '$Operation' ($posture) under $($approved['record']) generation $($approved['generation']); resource admission: $($admission.Used + $admission.Additional + $admission.Growth) bytes before headroom against the effective ceiling $($admission.Ceiling) bytes"
}

# 09 (D4-45 CP-05): the deletion population is the immutable plan Java derives from the verified, owner-approved
# retention population; PowerShell has no scope logic of its own and no recursive delete. Order: workspace -> explicit
# mode and scope -> authority per guest -> cleanup-plan (verify, print) -> operator confirmation of the plan digest ->
# admission (now, after the confirmation) -> cleanup-start (Java re-derives the plan, refuses unless its digest is the
# confirmed one, preserves it create-new and writes CLEANUP-STARTED) -> each plan line in order, each target's identity
# re-checked immediately before its removal, each outcome appended (plan digest and line) -> CLEANUP-COMPLETED. Any
# deviation stops with the ledger open: the next cleanup is refused with the exact prior plan and outcomes (no retry).
function Invoke-GateBCleanup {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('full', 'scoped')][string]$Mode, [string[]]$VmName = @(),
          [Parameter(Mandatory)][string]$Script, [hashtable]$Effects)
    $fx = Get-GateBEffects $Effects
    $root = Get-GateBRoot
    & $fx.Workspace
    $idFile = Join-Path $root 'vm-ids.txt'
    $vmIdLines = @(if (Test-Path -LiteralPath $idFile) { Get-Content -LiteralPath $idFile })
    $bad = @(Test-GateBVmIdLines $vmIdLines)
    if ($bad.Count) { throw "Cleanup refused, nothing removed: $($bad -join '; ')" }
    $VmName = @($VmName | Where-Object { $_ })
    if ($Mode -eq 'scoped') {
        if ($VmName.Count -ne 1 -or $script:VmNames -cnotcontains $VmName[0]) { throw 'A scoped cleanup names exactly one Gate B guest (-VmName). Nothing removed.' }
        $targets = $VmName
    } else {
        if ($VmName.Count) { throw 'A full cleanup takes no -VmName: its scope is every recorded guest (the mode is never inferred from the guests named). Nothing removed.' }
        $targets = @($script:VmNames | Where-Object { Get-GateBCurrentId $vmIdLines $_ })
    }
    if (-not $targets.Count) { throw 'No recorded guest in the cleanup scope. Nothing removed.' }
    $approved = @{}
    foreach ($t in $targets) { $approved[$t] = & $fx.Authority $Repo 'cleanup' $t }
    $pairs = @(foreach ($t in $targets) { "$t=$(Get-GateBCurrentId $vmIdLines $t)" })
    $p = & $fx.Java (@('cleanup-plan', $Repo, $root, $Script, $Mode) + $pairs)
    if ($p.Exit -ne 0) { throw "Cleanup refused, nothing removed: $(Get-GateBProblemText $p)" }
    $shaLine = @(@($p.Lines) | Where-Object { $_ -cmatch '^PLAN-SHA256 [0-9a-f]{64}$' })
    if ($shaLine.Count -ne 1) { throw 'The verifier returned no plan digest. Nothing removed.' }
    $sha = $shaLine[0].Substring(12)
    @($p.Lines) | Where-Object { $_ -like 'PLAN *' }
    $word = "DELETE $($sha.Substring(0, 12))"
    $answer = & $fx.Confirm "Type $word to remove exactly the plan above ($Mode cleanup of $($targets -join ', '))"
    if ($answer -cne $word) { return 'Cancelled. Nothing removed; no cleanup started.' }
    foreach ($t in $targets) { Invoke-GateBAdmission $fx $approved[$t] 'cleanup' $t 0 "Cleanup ($Mode) of $t" | Out-Null }
    $before = & $fx.Free
    $st = & $fx.Java (@('cleanup-start', $Repo, $root, $Script, $sha, $Mode) + $pairs)
    if ($st.Exit -ne 0) { throw "Cleanup not started, nothing removed: $(Get-GateBProblemText $st)" }
    $planFile = (@(@($st.Lines) | Where-Object { $_ -like 'PLAN-FILE *' })[0]).Substring(10)
    $ledger = (@(@($st.Lines) | Where-Object { $_ -like 'LEDGER *' })[0]).Substring(7)
    $bytes = [IO.File]::ReadAllBytes($planFile)
    if ((Get-GateBSha256 $bytes) -cne $sha) { throw "The preserved plan $planFile is not the confirmed plan $sha. Stopped; the ledger stays open." }
    $lines = ([Text.Encoding]::UTF8.GetString($bytes)) -split "`n"
    $removed = @{}
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $l = $lines[$i]; $n = $i + 1
        if ($l -cmatch '^vm=(GAS-GateB-(Linux|Windows))\|([0-9a-fA-F-]{36})$') {
            $name = $Matches[1]; $guid = $Matches[3]
            $vm = & $fx.Vm $name
            if (-not $vm -or [string]$vm.Id -ne $guid) { throw "Plan line ${n}: $name is not the planned VM $guid (absent or another VM). Stopped; the ledger stays open for owner reconciliation." }
            if ([string]$vm.State -ne 'Off') { & $fx.StopVm $name }
            & $fx.RemoveVm $name
            Add-GateBLedgerLine $ledger "REMOVED-VM plan=$sha line=$n vm=$guid guest=$name"
            $removed[$name] = $guid
            if ($Mode -eq 'scoped') { "$name-Retired $guid" | Add-Content -Encoding ASCII -LiteralPath $idFile }   # rebuild lineage
            "removed VM $name ($guid)"
        } elseif ($l -cmatch '^file=([^|]+)\|([0-9]+)\|(\S+)$') {
            $rel = $Matches[1]; $size = [decimal]$Matches[2]; $ident = $Matches[3]
            $path = Assert-UnderRoot (Join-Path $root ($rel -replace '/', '\'))
            if (-not (Test-Path -LiteralPath $path)) {
                if ($ident -like 'vmfile:*' -and @($removed.Values) -contains $ident.Substring(7)) { Add-GateBLedgerLine $ledger "REMOVED-WITH-VM plan=$sha line=$n"; continue }
                throw "Plan line ${n}: the planned file $rel is missing (unattributed absence). Stopped; the ledger stays open."
            }
            $item = Get-Item -LiteralPath $path -Force
            if ($item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw "Plan line ${n}: $rel is not a plain file. Stopped." }
            $ok = $false
            if ([decimal]$item.Length -ne $size) { $ok = $false }
            elseif ($ident -cmatch '^disk:(.+)$') { $ok = (& $fx.VhdId $path) -eq $Matches[1] }
            elseif ($ident -cmatch '^disk-in:(.+)$') { $ok = @($Matches[1] -split '\+') -contains (& $fx.VhdId $path) }
            elseif ($ident -cmatch '^vmfile:(.+)$') { $ok = $rel.IndexOf($Matches[1], [StringComparison]::OrdinalIgnoreCase) -ge 0 }
            elseif ($ident -cmatch '^sha256:([0-9a-f]{64})$') { $ok = (Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash.ToLowerInvariant() -ceq $Matches[1] }
            if (-not $ok) { throw "Plan line ${n}: $rel no longer has its planned size and identity ($ident). Stopped; the ledger stays open." }
            Remove-Item -LiteralPath $path -Force
            Add-GateBLedgerLine $ledger "DELETED plan=$sha line=$n"
        } elseif ($l -cmatch '^dir=(.+)$') {
            $rel = $Matches[1]
            $path = Assert-UnderRoot (Join-Path $root ($rel -replace '/', '\'))
            if (-not (Test-Path -LiteralPath $path)) {
                $folders = @($removed.Keys | ForEach-Object { $_ -replace '^GAS-GateB-', '' })
                if ($folders | Where-Object { $rel.StartsWith("$_/", [StringComparison]::Ordinal) }) { Add-GateBLedgerLine $ledger "REMOVED-WITH-VM plan=$sha line=$n"; continue }
                throw "Plan line ${n}: the planned directory $rel is missing (unattributed absence). Stopped; the ledger stays open."
            }
            if (@(Get-ChildItem -LiteralPath $path -Force).Count) { throw "Plan line ${n}: $rel is not empty after its planned files were removed (an unplanned entry). Stopped; the ledger stays open." }
            Remove-Item -LiteralPath $path -Force
            Add-GateBLedgerLine $ledger "REMOVED-DIR plan=$sha line=$n"
        } elseif ($n -gt 1 -and $l -and $l -cnotmatch '^(schedule|authority|receipt_sha256|mode|scope|destination|ledger_sha256)=') {
            throw "Plan line ${n} is not a plan entry ('$l'). Stopped; the ledger stays open."
        }
    }
    Add-GateBLedgerLine $ledger "CLEANUP-COMPLETED plan=$sha"
    $after = & $fx.Free
    "Recovered {0:N2} GiB ({1:N0} bytes) on F: ({2} cleanup of {3}; plan {4} consumed; owner-approved retention verified)" -f (($after - $before)/1GB), ($after - $before), $Mode, ($targets -join ', '), $sha
}

Export-ModuleMember -Function Get-GateBRoot, Get-GateBUsageBytes, Get-FFreeBytes, Get-GateBPossibleGrowthBytes, Assert-GateBStorage,
    Assert-Elevated, Assert-UnderRoot, Assert-GateBWorkspace, Assert-GateBVm, Assert-OneActiveGuest, Set-GateBNetworkPosture,
    Assert-GateBNetworkPosture, Assert-GateBAuthority, Get-GateBApprovedGuest, Assert-GateBApprovedMedium, Assert-GateBVmConfiguration,
    Assert-GateBEvidenceDisk, Test-GateBExportTree, Test-GateBManifest, Test-GateBCleanupEvidence, Get-GateBSha256, ConvertFrom-GateBGuardOutput,
    Test-GateBMediumDescriptor, Test-GateBIsoCarries, Add-GateBLedgerLine, Test-GateBExportDestination, Test-GateBEvidenceVolume,
    Test-GateBExpectedMembers, Test-GateBAttachmentProvenance, Complete-GateBExport, Test-GateBCleanupScope, Test-GateBAuthorityScope,
    Get-GateBCurrentId, Test-GateBRebuildLineage, Test-GateBAdmission, Invoke-GateBEvidenceMain, ConvertTo-GateBBytes,
    Get-GateBEffectiveLimits, Get-GateBInventory, Get-GateBVmOrNull, Test-GateBVmIdLines, Get-GateBEffects, Invoke-GateBAdmission,
    Invoke-GateBCreateVm, New-GateBGuest, Invoke-GateBAuthorityMedium, Invoke-GateBStartGuest, Invoke-GateBCleanup -Variable VmNames
