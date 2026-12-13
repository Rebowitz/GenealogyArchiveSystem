# TEST-ONLY D4-44 CP-03 (D4-43-IR-03) SYNTHETIC CONTROLS. Exercises the ACTUAL admission path, Assert-GateBStorage of
# gateb/vm/GateBVm.psm1 (effective limits from the admitted record bytes, the complete fail-closed inventory, the
# exact [decimal] rule), through its synthetic seams: a temporary workspace with manufactured files, and scripted VM,
# file, disk and free-space queries. No Hyper-V, no VM, no disk, no F:\GAS-GateB, no elevation, no network, no
# operative record. The numbered labels are the D4-44 §34 controls. Exit 0 when every control holds, 1 otherwise.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File gateb/vm-controls/CP03-SyntheticControls.ps1
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1') -Force
$vmDir = Join-Path $PSScriptRoot '..\vm'
$script:fail = 0
$script:n = 0
function Check([bool]$ok, [string]$what) { $script:n++; if ($ok) { "ok    CP-03 $what" } else { $script:fail++; "FAIL  CP-03 $what" } }
$GiB = [int64]1073741824
$guid = '11111111-2222-3333-4444-555555555555'

# A synthetic admitted authority as Assert-GateBAuthority hands it over (exact bytes, digest, operation).
function New-Approved([string]$Resources = 'workspace_gb=140,free_floor_gb=30,active_guests=1', [string]$Operation = 'record',
                      [string]$Until = '2099-01-01T00:00:00Z', [string]$Extra = '') {
    $text = "record=PV-01`ngeneration=3`nresources=$Resources`nvalid_until=$Until`n$Extra"
    $b = [Text.Encoding]::UTF8.GetBytes($text)
    @{ record = 'PV-01'; generation = '3'; resources = $Resources; admitted_bytes = $b; admitted_sha256 = (Get-GateBSha256 $b); admitted_operation = $Operation
       admitted_guest = 'GAS-GateB-Linux' }
}
$tmp = Join-Path ([IO.Path]::GetTempPath()) ("gateb-cp03-" + [Guid]::NewGuid())
# D4-45 CP-03: a guest's VM, configuration, checkpoint and smart-paging locations (inside the workspace unless overridden).
function Vm([string]$Name = 'GAS-GateB-Linux', [string]$State = 'Off', [int64]$Mem = 4 * $GiB, [string[]]$Disks = @(), [hashtable]$Loc = @{}) {
    $d = Join-Path $tmp 'Linux'
    $o = [pscustomobject]@{ Name = $Name; Id = $guid; State = $State; MemoryStartup = $Mem; DynamicMemoryEnabled = $false; MemoryMaximum = $Mem
                       HardDrives = @($Disks | ForEach-Object { [pscustomobject]@{ Path = $_ } }); Path = $d; ConfigurationLocation = $d
                       SnapshotFileLocation = (Join-Path $d 'Checkpoints'); SmartPagingFilePath = $d }
    foreach ($k in @($Loc.Keys)) { $o.$k = $Loc[$k] }
    $o
}
New-Item -ItemType Directory -Path $tmp | Out-Null
$script:vhd = @{}
function New-Disk([string]$Rel, [int64]$Size, [int64]$Alloc, [string]$Type = 'Dynamic', [string]$Parent = '', [switch]$Hidden) {
    $p = Join-Path $tmp $Rel
    New-Item -ItemType Directory -Force -Path (Split-Path $p) | Out-Null
    [IO.File]::WriteAllBytes($p, [byte[]]::new(1024))
    if ($Hidden) { (Get-Item -LiteralPath $p -Force).Attributes = 'Hidden' }
    $script:vhd[$p.ToLowerInvariant()] = [pscustomobject]@{ Path = $p; Size = $Size; FileSize = $Alloc; VhdType = $Type; ParentPath = $Parent }
    $p
}
$vhdQuery = { param($p) $d = $script:vhd[$p.ToLowerInvariant()]; if (-not $d) { throw "synthetic: no such disk $p" }; if ($d.Size -eq -1) { throw 'synthetic: capacity query failed' }; $d }
# Runs the actual admission; returns $null when admitted, else the refusal text. $o: hashtable of overrides.
function Adm([hashtable]$o) {
    $seam = @{ Root = $tmp; VhdQuery = $vhdQuery; VmQuery = { @() }; Free = { 500 * $GiB }; VmIdLines = @(); Now = [datetime]'2026-12-12T00:00:00Z'
              FileQuery = { param($r) @(Get-ChildItem -LiteralPath $r -Recurse -Force -ErrorAction Stop) } }
    foreach ($k in @($o.Keys)) { if ($seam.ContainsKey($k)) { $seam[$k] = $o[$k] } }
    $a = @{ AdditionalBytes = $(if ($o.ContainsKey('Add')) { $o.Add } else { 0 }); Step = 'synthetic'; Seam = $seam }
    if ($o.ContainsKey('PlanningOnly')) { $a.PlanningOnly = $true } else {
        $a.Approved = $(if ($o.ContainsKey('Approved')) { $o.Approved } else { New-Approved })
        $a.Operation = $(if ($o.ContainsKey('Operation')) { $o.Operation } else { 'record' })
        $a.Guest = $(if ($o.ContainsKey('Guest')) { $o.Guest } else { 'GAS-GateB-Linux' })
    }
    if ($o.ContainsKey('StartsGuest')) { $a.StartsGuest = $true }
    if ($o.ContainsKey('AttributedAbsence')) { $a.AttributedAbsence = $o.AttributedAbsence }
    try { $script:last = Assert-GateBStorage @a 6> $null; $null } catch { $_.Exception.Message }
}
function Admitted([hashtable]$o, [string]$what) { $r = Adm $o; Check ($null -eq $r) "$what admitted$(if ($r) { ": $r" })" }
function Refused([hashtable]$o, [string]$what, [string]$expect) { $r = Adm $o; Check ($null -ne $r -and $r -match $expect -and $r -match 'Nothing changed') "$what refused ($r)" }
$h = 5 * $GiB   # the module's headroom

try {
    # 1-4: effective limits
    Admitted @{} '1 governing limits (no stricter authenticated restriction)'
    Check ($script:last.Ceiling -eq 150323855360 -and $script:last.Floor -eq 32212254720 -and $script:last.RecordSha -eq (New-Approved).admitted_sha256) '1 governing effective limits are exactly 150,323,855,360 / 32,212,254,720 bytes, bound to the admitted record digest'
    Admitted @{ Approved = (New-Approved 'workspace_gb=100,free_floor_gb=30,active_guests=1') } '2 authenticated ceiling 100 GiB'
    Check ($script:last.Ceiling -eq 100 * $GiB -and $script:last.Floor -eq 30 * $GiB) '2 effective ceiling = min(140, 100) GiB'
    Admitted @{ Approved = (New-Approved 'workspace_gb=140,free_floor_gb=50,active_guests=1') } '3 authenticated floor 50 GiB'
    Check ($script:last.Ceiling -eq 140 * $GiB -and $script:last.Floor -eq 50 * $GiB) '3 effective floor = max(30, 50) GiB'
    Admitted @{ Approved = (New-Approved 'workspace_gb=90,free_floor_gb=60,active_guests=1') } '4 both authenticated restrictions stricter'
    Check ($script:last.Ceiling -eq 90 * $GiB -and $script:last.Floor -eq 60 * $GiB) '4 effective limits 90 GiB / 60 GiB'
    # 5, 6: a transition passing the governing limits fails the authenticated ones (same transition, same inventory)
    Admitted @{ Add = 110 * $GiB } '5 a 110 GiB step under the governing ceiling'
    Refused @{ Add = 110 * $GiB; Approved = (New-Approved 'workspace_gb=100,free_floor_gb=30,active_guests=1') } '5 the same step under an authenticated 100 GiB ceiling' '100 GiB ceiling'
    Admitted @{ Add = 10 * $GiB; Free = { 60 * $GiB } } '6 a step leaving 45 GiB free under the governing floor'
    Refused @{ Add = 10 * $GiB; Free = { 60 * $GiB }; Approved = (New-Approved 'workspace_gb=140,free_floor_gb=50,active_guests=1') } '6 the same step under an authenticated 50 GiB floor' '50 GiB floor'
    # 7: the caller cannot weaken effective limits
    $weak = New-Approved 'workspace_gb=100,free_floor_gb=30,active_guests=1'; $weak['resources'] = 'workspace_gb=140,free_floor_gb=30,active_guests=1'
    Refused @{ Add = 110 * $GiB; Approved = $weak } '7 a handed-over resources value weaker than the admitted record bytes' 'inconsistent authority'
    $tw = @(Test-GateBAdmission 0 0 0 (500 * $GiB) (200 * $GiB) (30 * $GiB))
    Check ($tw.Count -gt 0 -and ($tw -join ';') -match 'weaker than the governing') "7 the rule refuses limits weaker than the governing ones ($($tw -join ';'))"
    $params = (Get-Command Assert-GateBStorage).Parameters.Keys
    Check (-not ($params | Where-Object { $_ -match 'Ceiling|Floor|Budget|Limit' })) '7 Assert-GateBStorage takes no caller limit argument'
    # 8: stale or mismatched authority
    Refused @{ Operation = 'provision' } '8 authority admitted for another operation' 'stale or mismatched authority'
    $t = New-Approved; $t['admitted_bytes'] = [Text.Encoding]::UTF8.GetBytes('record=PV-02')
    Refused @{ Approved = $t } '8 record bytes not those admitted' 'stale or mismatched authority'
    Refused @{ Approved = (New-Approved -Until '2026-12-01T00:00:00Z') } '8 expired authority' 'stale authority'
    Refused @{ Approved = $null } '8 no admitted authority (an alternate caller without the guard)' 'no admitted authority'
    # 9: missing or malformed required limits
    $nr = New-Approved; $nb = [Text.Encoding]::UTF8.GetBytes("record=PV-01`nvalid_until=2099-01-01T00:00:00Z`n"); $nr['admitted_bytes'] = $nb; $nr['admitted_sha256'] = Get-GateBSha256 $nb; $nr.Remove('resources')
    Refused @{ Approved = $nr } '9 missing resources limit' 'missing, duplicated or malformed resources'
    Refused @{ Approved = (New-Approved 'workspace_gb=abc,free_floor_gb=30,active_guests=1') } '9 malformed resources limit' 'malformed resources'
    Refused @{ Approved = (New-Approved -Extra "resources=workspace_gb=140,free_floor_gb=30,active_guests=1`n") } '9 duplicated resources limit' 'duplicated'
    Refused @{ Approved = (New-Approved 'workspace_gb=140,free_floor_gb=30,active_guests=2') } '9 more than one active guest authorised' 'malformed resources'
    Refused @{ Approved = (New-Approved 'workspace_gb=0,free_floor_gb=30,active_guests=1') } '9 zero ceiling' 'ceiling is zero'
    # 10: exact byte boundaries through the actual path (empty workspace: used 0, growth 0)
    Admitted @{ Add = (140 * $GiB - $h) } '10 exactly the 140 GiB ceiling (including headroom)'
    Refused @{ Add = (140 * $GiB - $h + 1) } '10 one byte over the 140 GiB ceiling' '140 GiB ceiling'
    Admitted @{ Add = 0; Free = { 30 * $GiB + $h } } '10 exactly the 30 GiB floor left free'
    Refused @{ Add = 1; Free = { 30 * $GiB + $h } } '10 one byte under the 30 GiB floor' '30 GiB floor'
    Admitted @{ Add = (90 * $GiB - $h); Approved = (New-Approved 'workspace_gb=90,free_floor_gb=30,active_guests=1') } '10 exactly an authenticated 90 GiB ceiling'
    Refused @{ Add = (90 * $GiB - $h + 1); Approved = (New-Approved 'workspace_gb=90,free_floor_gb=30,active_guests=1') } '10 one byte over an authenticated 90 GiB ceiling' '90 GiB ceiling'
    # 11: overflow and invalid values
    Refused @{ Add = [decimal]::MaxValue } '11 overflowing step size' 'invalid resource value'
    Refused @{ Add = -1 } '11 negative step size' 'invalid resource value'
    Refused @{ Add = 1.5 } '11 non-integral step size' 'invalid resource value'
    Refused @{ Add = [double]::NaN } '11 NaN step size' 'invalid resource value'
    Refused @{ Add = 0; Free = { [int64]-5 } } '11 negative free space' 'free space unreadable'
    Refused @{ Add = 0; Free = { throw 'synthetic: volume query failed' } } '11 unreadable free space' 'free space unreadable'
    # 12, 13: complete empty inventory; expected absence
    Admitted @{} '12 complete empty inventory (no file, no guest; enumeration succeeded)'
    Check ($script:last.Used -eq 0 -and $script:last.Growth -eq 0) '12 the empty inventory is attributable zero'
    Refused @{ VmIdLines = @("GAS-GateB-Linux $guid") } '13 recorded guest absent without an attributable absence' 'unattributed absence'
    Admitted @{ VmIdLines = @("GAS-GateB-Linux $guid"); AttributedAbsence = @("GAS-GateB-Linux=$guid") } '13 D4-45 absence attributed with the exact recorded GUID (prior cleanup ledger)'
    Refused @{ VmIdLines = @("GAS-GateB-Linux $guid"); AttributedAbsence = @('GAS-GateB-Linux') } '13 D4-45 a caller-named absence without its GUID (the D4-44 -ExpectedAbsent shape)' 'attributed absence'
    Refused @{ VmIdLines = @("GAS-GateB-Linux $guid"); AttributedAbsence = @('GAS-GateB-Linux=99999999-2222-3333-4444-555555555555') } '13 D4-45 an absence attributed with another GUID' 'attributed absence'
    Refused @{ VmIdLines = @("GAS-GateB-Linux $guid", 'GAS-GateB-Linux-System') } '13 D4-45 a malformed vm-ids line is refused, never skipped' 'malformed or unknown vm-ids'
    Refused @{ VmIdLines = @("GAS-GateB-Linux $guid", "GAS-GateB-Clone $guid") } '13 D4-45 an unknown vm-ids line is refused' 'malformed or unknown vm-ids'
    Admitted @{ VmIdLines = @("GAS-GateB-Linux $guid", "GAS-GateB-Linux-Retired $guid") } '13 retired guest absent (recorded retirement)'
    # 14, 15: enumeration failures
    Refused @{ VmQuery = { throw 'synthetic: Hyper-V service unavailable' } } '14 VM enumeration failure' 'VM enumeration failed'
    Refused @{ FileQuery = { param($r) throw 'synthetic: access denied' } } '15 workspace and disk enumeration failure' 'workspace enumeration failed'
    # 16, 17, 18, 21: disks
    $hidden = New-Disk 'Linux\hidden.vhdx' (40 * $GiB) (1 * $GiB) -Hidden
    Refused @{ Add = (100 * $GiB) } '16 hidden dynamic disk: its 39 GiB remaining growth is counted' '140 GiB ceiling'
    Check (@((Get-GateBInventory -Root $tmp -VmQuery { @() } -VhdQuery $vhdQuery -VmIdLines @()).Disks) -contains $hidden.ToLowerInvariant()) '16 the hidden disk is in the inventory'
    Remove-Item -LiteralPath $hidden -Force; $script:vhd.Remove($hidden.ToLowerInvariant())
    $bad = New-Disk 'Linux\unreadable.vhdx' -1 0
    Refused @{} '17 unreadable virtual disk capacity' 'capacity unreadable'
    Remove-Item -LiteralPath $bad -Force; $script:vhd.Remove($bad.ToLowerInvariant())
    $vhd1 = New-Disk 'Linux\old.vhd' 1 1
    Refused @{} '17 unsupported disk type' 'unsupported disk type'
    Remove-Item -LiteralPath $vhd1 -Force; $script:vhd.Remove($vhd1.ToLowerInvariant())
    $child = New-Disk 'Linux\child.avhdx' (40 * $GiB) (1 * $GiB) 'Differencing' 'C:\elsewhere\parent.vhdx'
    Refused @{} '18 incomplete parent or differencing chain' 'incomplete parent'
    $parent = New-Disk 'Linux\parent.vhdx' (40 * $GiB) (40 * $GiB) 'Dynamic'
    $script:vhd[$child.ToLowerInvariant()].ParentPath = $parent
    Admitted @{} '18 complete parent chain inside the workspace'
    Remove-Item -LiteralPath $child, $parent -Force; $script:vhd.Remove($child.ToLowerInvariant()); $script:vhd.Remove($parent.ToLowerInvariant())
    $dyn = New-Disk 'Windows\sys.vhdx' (80 * $GiB) (10 * $GiB)
    Admitted @{ Add = (70 * $GiB - $h - 1024) } '21 transient growth: exactly 140 GiB with the 70 GiB remaining dynamic growth counted'
    Check ($script:last.Growth -eq 70 * $GiB -and $script:last.Used -eq 1024) '21 remaining dynamic growth counted exactly (capacity - allocation)'
    Refused @{ Add = (70 * $GiB - $h - 1024 + 1) } '21 current allocation alone would fit; full growth does not' '140 GiB ceiling'
    Remove-Item -LiteralPath $dyn -Force; $script:vhd.Remove($dyn.ToLowerInvariant())
    # 19: registered saved-state reserve (counted once)
    $off = { @(Vm 'GAS-GateB-Linux' 'Off' (6 * $GiB)) }
    Admitted @{ VmQuery = $off; VmIdLines = @("GAS-GateB-Linux $guid") } '19 registered guest'
    Check ($script:last.Growth -eq 6 * $GiB) '19 registered saved-state reserve 6 GiB counted'
    Refused @{ VmQuery = $off; VmIdLines = @("GAS-GateB-Linux $guid"); Add = (140 * $GiB - $h - 6 * $GiB + 1) } '19 a step that fits only without the saved-state reserve' '140 GiB ceiling'
    Refused @{ VmQuery = { @(Vm 'GAS-GateB-Linux' 'Saved' (6 * $GiB)) }; VmIdLines = @("GAS-GateB-Linux $guid") } '19 D4-45 a Saved guest without an attributable saved-state file' 'unattributed saved state'
    $state = Join-Path $tmp "Linux\Virtual Machines\$guid.vmrs"
    New-Item -ItemType Directory -Force -Path (Split-Path $state) | Out-Null
    [IO.File]::WriteAllBytes($state, [byte[]]::new(4096))
    Admitted @{ VmQuery = { @(Vm 'GAS-GateB-Linux' 'Saved' (6 * $GiB)) }; VmIdLines = @("GAS-GateB-Linux $guid") } '19 a Saved guest with its saved-state file in the workspace inventory'
    Check ($script:last.Growth -eq 0 -and $script:last.Used -eq 4096) '19 a Saved guest''s state is in the workspace bytes (counted once, not twice)'
    Remove-Item -LiteralPath (Split-Path $state) -Recurse -Force
    foreach ($loc in 'ConfigurationLocation', 'SnapshotFileLocation', 'SmartPagingFilePath', 'Path') {
        Refused @{ VmQuery = [scriptblock]::Create("@(Vm 'GAS-GateB-Linux' 'Off' (6 * `$GiB) @() @{ $loc = 'D:\external\gas' })"); VmIdLines = @("GAS-GateB-Linux $guid") } "19 D4-45 $loc outside the workspace" 'outside the workspace'
        Refused @{ VmQuery = [scriptblock]::Create("@(Vm 'GAS-GateB-Linux' 'Off' (6 * `$GiB) @() @{ $loc = '' })"); VmIdLines = @("GAS-GateB-Linux $guid") } "19 D4-45 $loc not established" 'not established'
    }
    Refused @{ Guest = 'GAS-GateB-Windows' } '19 D4-45 admission for another guest than the authority was admitted for (guest binding)' 'guest binding'
    $unbound = New-Approved; $unbound.Remove('admitted_guest')
    Refused @{ Approved = $unbound } '19 D4-45 an authority without its admitted guest' 'guest binding'
    Refused @{ VmQuery = { @(Vm 'GAS-GateB-Linux' 'Off' (6 * $GiB) @('D:\outside\x.vhdx')) }; VmIdLines = @("GAS-GateB-Linux $guid") } '19 a guest disk outside the workspace' 'outside the workspace'
    Refused @{ VmQuery = $off } '19 a registered but unrecorded guest' 'not recorded'
    # 20: export / import duplication
    $six = Get-Content -Raw -LiteralPath (Join-Path $vmDir '06-ExportEvidence.ps1')
    Check ($six -match 'Assert-GateBStorage -AdditionalBytes \(2 \* \(Get-VHD -Path \$ev -ErrorAction Stop\)\.Size\)[^\r\n]*-Approved \$approved -Operation export') '20 export admits twice the evidence disk (exact + published copies) under its own authority'
    Refused @{ Add = (2 * 2 * $GiB); Free = { 30 * $GiB + $h + 4 * $GiB - 1 } } '20 export duplication under the floor by one byte' '30 GiB floor'
    $imports = @(Get-ChildItem -LiteralPath $vmDir -Filter *.ps1 | Where-Object { (Get-Content -Raw -LiteralPath $_.FullName) -match '(?m)^[^#]*\bImport-VM\b' })
    Check ($imports.Count -eq 0) '20 no script imports a VM (import duplication does not arise; a clone needs separate authority and admission)'
    # 22: one active guest
    Refused @{ VmQuery = { @(Vm 'GAS-GateB-Linux' 'Running') }; VmIdLines = @("GAS-GateB-Linux $guid"); StartsGuest = $true } '22 starting a guest while another is active' 'at most one'
    # 23: resource change between planning and transition
    $script:freeNow = 200 * $GiB
    Admitted @{ PlanningOnly = $true; Add = 40 * $GiB; Free = { $script:freeNow } } '23 planning estimate'
    $script:freeNow = 70 * $GiB
    Refused @{ Add = 40 * $GiB; Free = { $script:freeNow } } '23 the transition re-admits against the live inventory after free space changed' '30 GiB floor'
    # 24: every storage-changing entry point is admitted under its own authority; no seam or planning mode in production
    $ops = 'New-VM', 'New-VHD', 'Add-VMHardDiskDrive', 'Checkpoint-VM', 'Start-VM', 'Restart-VM', 'Copy-Item', 'Add-VMDvdDrive', 'Remove-VMSnapshot', '\[IO.File\]::WriteAllBytes', 'GateB.IsoWriter'
    foreach ($f in Get-ChildItem -LiteralPath $vmDir -Filter *.ps1) {
        $s = Get-Content -Raw -LiteralPath $f.FullName
        $first = -1
        foreach ($op in $ops) { $m = [regex]::Match($s, "(?m)^[^#\r\n]*\b$op\b"); if ($m.Success -and ($first -lt 0 -or $m.Index -lt $first)) { $first = $m.Index } }
        if ($first -lt 0) { continue }
        $adm = [regex]::Match($s, '(?m)^[^#\r\n]*Assert-GateBStorage [^\r\n]*-Approved \$approved -Operation')
        Check ($adm.Success -and $adm.Index -lt $first) "24 $($f.Name): admitted under its own authority before its first storage-changing operation"
    }
    # D4-45: the transitions moved into GateBVm.psm1 functions; each admits (bound) before its first mutation.
    $psmText = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'GateBVm.psm1')
    $mut = 'New-Item', 'Add-GateBLedgerLine', '\$fx\.CreateGuest', '\$fx\.StartVm', '\$fx\.RestartVm', '\$fx\.RemoveVm', '\$fx\.StopVm', '\$fx\.Posture', 'Remove-Item', "'register'", "'cleanup-start'"
    foreach ($fn in 'Invoke-GateBCreateVm', 'Invoke-GateBAuthorityMedium', 'Invoke-GateBStartGuest', 'Invoke-GateBCleanup') {
        $mm = [regex]::Match($psmText, "(?ms)^function $fn\b.*?(?=^function |^Export-ModuleMember)"); $i0 = $(if ($mm.Success) { 0 } else { -1 }); $body = $mm.Value
        $first = -1
        foreach ($op in $mut) { $m = [regex]::Match($body, "(?m)^[^#\r\n]*$op"); if ($m.Success -and ($first -lt 0 -or $m.Index -lt $first)) { $first = $m.Index } }
        $adm = [regex]::Match($body, '(?m)^[^#\r\n]*Invoke-GateBAdmission \$fx \$approved')
        Check ($i0 -ge 0 -and $first -ge 0 -and $adm.Success -and $adm.Index -lt $first) "24 D4-45 $fn admits under its own authority, bound to its guest, before its first mutation"
    }
    $seamUse = @(Get-ChildItem -LiteralPath $vmDir -Filter *.ps1 | Where-Object { (Get-Content -Raw -LiteralPath $_.FullName) -match '-Seam\b' })
    $planning = @(Get-ChildItem -LiteralPath $vmDir -Filter *.ps1 | Where-Object { (Get-Content -Raw -LiteralPath $_.FullName) -match '-PlanningOnly' } | ForEach-Object Name)
    Check ($seamUse.Count -eq 0 -and (@($planning | Sort-Object) -join ',') -eq '00-Preflight.ps1,04-Status.ps1') "24 no script passes -Seam; only 00/04 use -PlanningOnly ($($planning -join ','))"
    $readme = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'README.md')
    Check ($readme -notmatch '(?m)^\d+\. `Start-VM ' -and $readme -match '08-StartGuest\.ps1') '24 the procedure starts guests only through 08-StartGuest.ps1'
    # 25: refusal deletes nothing
    $ev = Join-Path $tmp 'Evidence\SC-01-Linux'; New-Item -ItemType Directory -Force -Path $ev | Out-Null
    'evidence' | Set-Content -LiteralPath (Join-Path $ev 'record.txt')
    New-Item -ItemType File -Path (Join-Path $tmp 'Evidence\SC-01-Windows\INCOMPLETE') -Force | Out-Null
    $before = (Get-ChildItem -LiteralPath $tmp -Recurse -Force | ForEach-Object { "$($_.FullName)|$($_.Length)" }) -join "`n"
    Refused @{ Add = 200 * $GiB } '25 an oversized transition' '140 GiB ceiling'
    $after = (Get-ChildItem -LiteralPath $tmp -Recurse -Force | ForEach-Object { "$($_.FullName)|$($_.Length)" }) -join "`n"
    $psm = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'GateBVm.psm1')
    $body = $psm.Substring($psm.IndexOf('# ---- D4-44 CP-03'), $psm.IndexOf('function Get-GateBVmOrNull') - $psm.IndexOf('# ---- D4-44 CP-03'))
    Check ($before -eq $after -and $body -notmatch 'Remove-Item|Remove-VM|Resize-VHD|Optimize-VHD') '25 a refusal leaves evidence and incomplete attempts untouched; the admission code removes or resizes nothing'
} finally {
    Remove-Item -LiteralPath $tmp -Recurse -Force
}
"$($script:n) CP-03 synthetic controls, $($script:fail) failure(s)"
if ($script:fail) { exit 1 } else { exit 0 }
