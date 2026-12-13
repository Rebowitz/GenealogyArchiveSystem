# TEST-ONLY D4-45 CP-06 PRODUCTION-COMPOSITION CONTROLS (PowerShell side). Runs the PRODUCTION transition functions of
# gateb/vm/GateBVm.psm1 (Invoke-GateBCreateVm, Invoke-GateBStartGuest, Invoke-GateBAuthorityMedium, Invoke-GateBCleanup,
# Assert-GateBStorage, ConvertFrom-GateBGuardOutput) unchanged, with only their external effects replaced (-Effects):
#  * the owner-channel admission: the production guard composition PersistentGuard.evaluate + PersistentGuardMain.output,
#    run by gateb.selfcheck.Cp45Controls over a MANUFACTURED world (synthetic record, owner decision D4-999, never
#    operative) in a temporary directory;
#  * the Java verifier: the production EvidenceMain verbs, run in the same world (the retention approval and the
#    destination's physical location are the world's);
#  * Hyper-V verbs, the workspace volume check, F: free space, operator input and the inventory's VM and disk queries.
# Compositions: B (provision -> guard output -> bound admission -> the 03 boundary), D (receipt -> plan -> confirmation
# -> admission -> cleanup-start -> plan consumption on a manufactured workspace) and E (transitions: inventory ->
# limits -> mutation boundary). No Hyper-V, no VM, no disk, no F:\GAS-GateB, no elevation, no network, no owner
# variable, no credential. NOT GATE B EVIDENCE. Requires gateb/target/classes (gateb/build.ps1).
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File gateb/vm-controls/CP45-ProductionControls.ps1
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1') -Force
$classes = Join-Path $PSScriptRoot '..\target\classes'
$java = if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$script:fail = 0
$script:n = 0
function Check([bool]$ok, [string]$what) { $script:n++; if ($ok) { "ok    CP-45 $what" } else { $script:fail++; "FAIL  CP-45 $what" } }
$GiB = [int64]1073741824
$guid = '11111111-2222-3333-4444-555555555555'
$scripts = @{ provision = 'gateb/vm/03-CreateVms.ps1'; setup = 'gateb/vm/08-StartGuest.ps1'; record = 'gateb/vm/08-StartGuest.ps1'; resume = 'gateb/vm/08-StartGuest.ps1'
              authority = 'gateb/vm/07-AuthorityMedium.ps1'; export = 'gateb/vm/06-ExportEvidence.ps1'; cleanup = 'gateb/vm/09-Cleanup.ps1'; checkpoint = 'gateb/vm/05-Checkpoint.ps1' }

function Fixture([string[]]$Arguments) {
    $ErrorActionPreference = 'Continue'
    $out = & $java -cp $classes gateb.selfcheck.Cp45Controls @Arguments 2>$null
    @{ Exit = $LASTEXITCODE; Lines = @($out | ForEach-Object { "$_" }) }
}

# A manufactured world; the module's workspace root becomes <world>\ws.
function New-World([string]$Variant, [string]$Mode) {
    $dir = Join-Path ([IO.Path]::GetTempPath()) ("gateb-cp45ps-" + [Guid]::NewGuid())
    $a = @('world', $dir, $Variant); if ($Mode) { $a += $Mode }
    $r = Fixture $a
    if ($r.Exit -ne 0) { throw "fixture world $Variant $Mode not built: $($r.Lines -join ' | ')" }
    $dir = (Resolve-Path -LiteralPath $dir).Path
    & (Get-Module GateBVm) { param($p) $script:Root = $p } (Join-Path $dir 'ws')
    $w = @{ Dir = $dir; Repo = (Join-Path $dir 'repo'); Ws = (Join-Path $dir 'ws'); Dest = (Join-Path $dir 'dest'); Log = New-Object System.Collections.Generic.List[string]
            Vms = @{}; VhdIds = @{}; Free = 500 * $GiB; Answer = 'echo' }
    $w
}

# The world's VM objects as Get-VM would show them (locations inside the workspace).
function Add-WorldVm($w, [string]$Name = 'GAS-GateB-Linux', [string]$State = 'Off', [hashtable]$Loc = @{}) {
    $d = Join-Path $w.Ws ($Name -replace '^GAS-GateB-', '')
    $disks = @("$d\$Name.vhdx", "$d\$Name-Evidence.vhdx") | Where-Object { Test-Path -LiteralPath $_ }
    $o = [pscustomobject]@{ Name = $Name; Id = $guid; State = $State; MemoryStartup = 4 * $GiB; DynamicMemoryEnabled = $false; MemoryMaximum = 4 * $GiB
                            HardDrives = @($disks | ForEach-Object { [pscustomobject]@{ Path = $_ } }); Path = $d; ConfigurationLocation = $d
                            SnapshotFileLocation = (Join-Path $d 'Checkpoints'); SmartPagingFilePath = $d }
    foreach ($k in @($Loc.Keys)) { $o.$k = $Loc[$k] }
    $w.Vms[$Name] = $o
    $w.VhdIds["$Name.vhdx"] = 'aaaaaaaa-0000-0000-0000-000000000001'
    $w.VhdIds["$Name-Evidence.vhdx"] = 'aaaaaaaa-0000-0000-0000-000000000002'
}

# The effects of a world: every call is logged in order.
function Get-WorldEffects($w) {
    $script:W = $w
    @{
        Authority     = { param($Repo, $Operation, $Guest)
                          $script:W.Log.Add("authority:$Operation")
                          $r = Fixture @('guard', $script:W.Dir, $Operation, $(if ($Guest) { $Guest } else { '-' }), $scripts[$Operation])
                          if ($r.Exit -ne 0) { throw "Persistent-preparation authority REFUSED operation '$Operation' (exit $($r.Exit)). Nothing changed." }
                          $a = ConvertFrom-GateBGuardOutput $r.Lines; $a['admitted_operation'] = $Operation; $a['admitted_guest'] = $Guest; $a }
        Java          = { param([string[]]$Arguments) $script:W.Log.Add("java:$($Arguments[0])"); Fixture (@('evidence', $script:W.Dir) + $Arguments) }
        Workspace     = { $script:W.Log.Add('workspace') }
        Vm            = { param($Name) $script:W.Vms[$Name] }
        OneActive     = { param($Name) $o = @($script:W.Vms.Values | Where-Object { $_.Name -ne $Name -and $_.State -ne 'Off' }); if ($o.Count) { throw "Another Gate B guest is not Off ($($o.Name -join ', '))." } }
        Posture       = { param($Name, $P) $script:W.Log.Add("posture:$P") }
        Configuration = { param($A, $Name, $P) $script:W.Log.Add('configuration') }
        StartVm       = { param($Name) $script:W.Log.Add("start:$Name"); $script:W.Vms[$Name].State = 'Running' }
        RestartVm     = { param($Name) $script:W.Log.Add("restart:$Name") }
        StopVm        = { param($Name) $script:W.Log.Add("stop:$Name"); $script:W.Vms[$Name].State = 'Off' }
        RemoveVm      = { param($Name) $script:W.Log.Add("remove-vm:$Name")
                          # Hyper-V deletes the VM's own configuration files with the VM.
                          Get-ChildItem -LiteralPath $script:W.Ws -Recurse -File -Force | Where-Object { $_.Name -like "*$($script:W.Vms[$Name].Id)*" } | Remove-Item -Force
                          $script:W.Vms.Remove($Name) }
        VhdId         = { param($Path) $script:W.Log.Add('vhd-id'); $script:W.VhdIds[(Split-Path $Path -Leaf)] }
        CreateGuest   = { param($Spec, $Approved, $IdsFile) $script:W.Log.Add("create:$($Spec.Name)"); Assert-GateBApprovedMedium $Approved $Spec.Iso | Out-Null }
        Confirm       = { param($Prompt) $script:W.Log.Add('confirm'); if ($script:W.Answer -eq 'echo' -and $Prompt -cmatch 'Type (DELETE [0-9a-f]{12}) ') { $Matches[1] } elseif ($script:W.Answer -is [scriptblock]) { & $script:W.Answer $Prompt } else { $script:W.Answer } }
        Free          = { $script:W.Free }
        StorageSeam   = @{ Root = $script:W.Ws; VmQuery = { @($script:W.Vms.Values) }; Free = { $script:W.Log.Add('admission'); $script:W.Free }
                           VhdQuery = { param($p) $f = Get-Item -LiteralPath $p -Force; [pscustomobject]@{ Path = $p; Size = 40 * $GiB; FileSize = $f.Length; VhdType = 'Dynamic'; ParentPath = '' } } }
    }
}

function Run($w, [scriptblock]$Block) {
    $w.Log.Clear()
    try { $o = & $Block 6> $null; @{ Ok = $true; Out = @($o); Error = $null } } catch { @{ Ok = $false; Out = @(); Error = $_.Exception.Message } }
}
function Index($w, [string]$Entry) { $w.Log.IndexOf($Entry) }
function Ledger($w) { $p = Join-Path $w.Dest 'SC-01\cleanup-ledger.txt'; if (Test-Path -LiteralPath $p) { @(Get-Content -LiteralPath $p) } else { @() } }
function Remove-World($w) { if ($w -and $w.Dir -and (Test-Path -LiteralPath $w.Dir)) { Get-ChildItem -LiteralPath $w.Dir -Recurse -Force -File | ForEach-Object { $_.IsReadOnly = $false }; Remove-Item -LiteralPath $w.Dir -Recurse -Force } }

$worlds = New-Object System.Collections.Generic.List[object]
try {
    if (-not (Test-Path -LiteralPath (Join-Path $classes 'gateb\selfcheck\Cp45Controls.class'))) { throw "gateb/target/classes is not built (run gateb/build.ps1 first)" }

    # ---- B: provision through the production guard output and the bound admission to the 03 boundary ----------------
    $w = New-World 'provision'; $worlds.Add($w)
    New-Item -ItemType Directory -Force -Path (Join-Path $w.Ws 'ISO') | Out-Null
    [IO.File]::WriteAllText((Join-Path $w.Ws 'ISO\ubuntu.iso'), "synthetic iso`n")
    $fx = Get-WorldEffects $w
    $r = Run $w { Invoke-GateBCreateVm -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Iso (Join-Path $w.Ws 'ISO\ubuntu.iso') -Effects $fx }
    Check ($r.Ok -and (Index $w 'authority:provision') -eq 0 -and (Index $w 'admission') -gt 0 -and (Index $w 'create:GAS-GateB-Linux') -gt (Index $w 'admission')) "B positive: provision authority (empty evidence contract) -> guard output -> admission bound to provision and the guest -> the 03 creation boundary ($($r.Error)) [$($w.Log -join ',')]"
    $r = Run $w { Invoke-GateBCreateVm -Repo $w.Repo -VmName 'GAS-GateB-Windows' -Iso (Join-Path $w.Ws 'ISO\ubuntu.iso') -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'REFUSED' -and (Index $w 'admission') -lt 0 -and -not ($w.Log | Where-Object { $_ -like 'create:*' })) "B unauthorized guest refused at authority; nothing admitted or created ($($r.Error))"
    $w.Free = 40 * $GiB
    $r = Run $w { Invoke-GateBCreateVm -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Iso (Join-Path $w.Ws 'ISO\ubuntu.iso') -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'STOP' -and -not ($w.Log | Where-Object { $_ -like 'create:*' })) "B resource refusal immediately before creation; nothing created ($($r.Error))"
    $w.Free = 500 * $GiB
    foreach ($op in @(@{ Op = 'record'; B = { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'd8-reboot/a1' -Script $scripts.record -Effects $fx } },
                      @{ Op = 'authority'; B = { Invoke-GateBAuthorityMedium -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Effects $fx } },
                      @{ Op = 'cleanup'; B = { Invoke-GateBCleanup -Repo $w.Repo -Mode scoped -VmName 'GAS-GateB-Linux' -Script $scripts.cleanup -Effects $fx } })) {
        Add-WorldVm $w
        "GAS-GateB-Linux $guid" | Set-Content -Encoding ASCII -LiteralPath (Join-Path $w.Ws 'vm-ids.txt')
        $r = Run $w $op.B
        Check (-not $r.Ok -and $r.Error -match 'REFUSED' -and -not ($w.Log | Where-Object { $_ -match '^(start|create|remove-vm|java):' })) "B $($op.Op) under provision authority refused at authority admission; nothing started, built, registered or removed ($($r.Error))"
        $w.Vms.Clear(); Remove-Item -LiteralPath (Join-Path $w.Ws 'vm-ids.txt') -Force
    }
    $a = & $fx.Authority $w.Repo 'provision' 'GAS-GateB-Linux'
    Check ([string]$a['schedule_id'] -eq 'none' -and [string]$a['schedule_sha256'] -eq 'none' -and $a['stage'] -eq 'provision') 'B the guard hands PowerShell no schedule under provision (schedule_id=none, schedule_sha256=none)'
    $adm = try { Invoke-GateBAdmission $fx $a 'provision' 'GAS-GateB-Windows' 0 'synthetic' 6> $null; $null } catch { $_.Exception.Message }
    Check ($adm -match 'guest binding') "B the provision admission is bound to its guest ($adm)"
    $adm = try { Invoke-GateBAdmission $fx $a 'cleanup' 'GAS-GateB-Linux' 0 'synthetic' 6> $null; $null } catch { $_.Exception.Message }
    Check ($adm -match "admitted for operation 'provision'") "B the provision admission is bound to its operation ($adm)"

    # ---- E: transitions (08 start, 07 medium) -------------------------------------------------------------------------
    $w = New-World 'record'; $worlds.Add($w); Add-WorldVm $w
    @("GAS-GateB-Linux $guid", 'GAS-GateB-Linux-System aaaaaaaa-0000-0000-0000-000000000001', 'GAS-GateB-Linux-Evidence aaaaaaaa-0000-0000-0000-000000000002') |
        Set-Content -Encoding ASCII -LiteralPath (Join-Path $w.Ws 'vm-ids.txt')   # as 03 records them
    $fx = Get-WorldEffects $w
    $ledgerFile = Join-Path $w.Ws 'Authority\attachments.txt'
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a2' -Script $scripts.record -Effects $fx }
    $iA = Index $w 'admission'; $iR = Index $w 'java:register'; $iP = Index $w 'posture:Offline'; $iS = Index $w 'start:GAS-GateB-Linux'
    Check ($r.Ok -and $iA -ge 0 -and $iR -gt $iA -and $iP -gt $iR -and $iS -gt $iP -and ((Get-Content -LiteralPath $ledgerFile) -match 'LAUNCHED .*attempts=vh5-initial/a2').Count -eq 1) "E 08 record start: authority (schedule-free host step) -> bound admission -> durable LAUNCHED registration -> posture -> start ($($r.Error)) [$($w.Log -join ',')]"
    $w.Vms['GAS-GateB-Linux'].State = 'Off'
    $before = (Get-Content -LiteralPath $ledgerFile).Count
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a2' -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'registration refused' -and (Index $w 'start:GAS-GateB-Linux') -lt 0 -and (Get-Content -LiteralPath $ledgerFile).Count -eq $before) "E 08 an attempt already registered is refused; the guest is not started ($($r.Error))"
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'must name the scheduled attempts' -and $w.Log.Count -eq 0) "E 08 a record start without -Attempt is refused before anything ($($r.Error))"
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation setup -Attempt 'vh5-initial/a3' -Script $scripts.setup -Effects $fx }
    Check (-not $r.Ok -and $w.Log.Count -eq 0) "E 08 a setup start cannot register attempts ($($r.Error))"
    $w.Vms['GAS-GateB-Linux'].State = 'Saved'
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation resume -Attempt 'vh5-initial/a3' -Script $scripts.resume -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'Saved-state resume is DEFERRED' -and (Index $w 'admission') -lt 0 -and (Index $w 'java:register') -lt 0) "E 08 a Saved guest is refused explicitly (Saved-state resume DEFERRED), before admission or registration ($($r.Error))"
    $w.Vms['GAS-GateB-Linux'].State = 'Off'
    $w.Free = 31 * $GiB
    $before = (Get-Content -LiteralPath $ledgerFile).Count
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a3' -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'STOP' -and (Index $w 'java:register') -lt 0 -and (Get-Content -LiteralPath $ledgerFile).Count -eq $before) "E 08 a resource refusal precedes the registration: nothing registered, nothing started ($($r.Error))"
    $w.Free = 500 * $GiB
    Add-WorldVm $w 'GAS-GateB-Linux' 'Off' @{ SnapshotFileLocation = 'D:\external\checkpoints' }
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a3' -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'SnapshotFileLocation .*outside the workspace' -and (Index $w 'java:register') -lt 0) "E an external checkpoint location refuses the transition (inventory -> limits -> boundary) ($($r.Error))"
    Add-WorldVm $w
    Add-Content -Encoding ASCII -LiteralPath (Join-Path $w.Ws 'vm-ids.txt') -Value 'GAS-GateB-Linux-System not-an-id'
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a3' -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'malformed or unknown vm-ids' -and (Index $w 'java:register') -lt 0) "E a malformed vm-ids.txt line refuses the transition, never skipped ($($r.Error))"
    $ids = @(Get-Content -LiteralPath (Join-Path $w.Ws 'vm-ids.txt')); $ids[0..($ids.Count - 2)] | Set-Content -Encoding ASCII -LiteralPath (Join-Path $w.Ws 'vm-ids.txt')
    $w.Vms['GAS-GateB-Windows'] = [pscustomobject]@{ Name = 'GAS-GateB-Windows'; State = 'Running' }
    $r = Run $w { Invoke-GateBStartGuest -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Operation record -Attempt 'vh5-initial/a3' -Script $scripts.record -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'not Off' -and (Index $w 'java:register') -lt 0) "E another active guest refuses the start ($($r.Error))"
    $w.Vms.Remove('GAS-GateB-Windows')
    # 07: the admission precedes the first mutation (no Authority folder, no ledger line).
    $auth = Join-Path $w.Ws 'Authority'
    Move-Item -LiteralPath $auth -Destination (Join-Path $w.Dir 'authority-aside')
    $w.Free = 31 * $GiB
    $r = Run $w { Invoke-GateBAuthorityMedium -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'STOP' -and -not (Test-Path -LiteralPath $auth)) "E 07 a resource refusal leaves no Authority folder, ledger line or staging (admission before the first mutation) ($($r.Error))"
    $w.Free = 500 * $GiB
    $w.Vms['GAS-GateB-Linux'].State = 'Running'
    $r = Run $w { Invoke-GateBAuthorityMedium -Repo $w.Repo -VmName 'GAS-GateB-Linux' -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'must be Off' -and -not (Test-Path -LiteralPath $auth)) "E 07 a running guest is refused before anything is created ($($r.Error))"
    $w.Vms['GAS-GateB-Linux'].State = 'Off'

    # ---- D: retention, plan, confirmation, admission, start and plan consumption --------------------------------------
    $w = New-World 'record' 'full'; $worlds.Add($w); Add-WorldVm $w
    $fx = Get-WorldEffects $w
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -VmName 'GAS-GateB-Linux' -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'full cleanup takes no -VmName' -and $w.Log.Count -le 1) "D 9 the mode is explicit: a full cleanup never takes a guest list ($($r.Error))"
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode scoped -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'exactly one' ) "D 9 a scoped cleanup names exactly one guest ($($r.Error))"
    $bad = try { Invoke-GateBCleanup -Repo $w.Repo -Mode auto -Script $scripts.cleanup -Effects $fx; $null } catch { $_.Exception.Message }
    Check ($bad -match 'auto') "D 9 an unknown mode is refused by the parameter contract ($bad)"
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode scoped -VmName 'GAS-GateB-Linux' -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'no retention receipt' -and -not (Ledger $w).Count) "D 3 singleton full is not scoped: the full receipt does not authorize a scoped cleanup of the one guest ($($r.Error))"
    $w.Answer = 'no'
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    Check ($r.Ok -and ($r.Out -match 'Cancelled') -and -not (Ledger $w).Count -and (Index $w 'admission') -lt 0 -and (Test-Path -LiteralPath (Join-Path $w.Ws 'Linux\GAS-GateB-Linux.vhdx'))) "D 15 a declined confirmation starts nothing and removes nothing (the plan was shown first) [$($w.Log -join ',')]"
    $w.Answer = 'echo'
    $w.Free = 31 * $GiB
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'STOP' -and (Index $w 'confirm') -ge 0 -and (Index $w 'admission') -gt (Index $w 'confirm') -and (Index $w 'java:cleanup-start') -lt 0 -and -not (Ledger $w).Count) "D adjacency: the admission runs after the confirmation; its refusal starts nothing ($($r.Error))"
    $w.Free = 500 * $GiB
    $stray = Join-Path $w.Ws 'Linux\operator-note.txt'
    $script:stray = $stray
    $w.Answer = { param($p) [IO.File]::WriteAllText($script:stray, 'x'); if ($p -cmatch 'Type (DELETE [0-9a-f]{12}) ') { $Matches[1] } }
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'not started' -and -not (Ledger $w).Count -and (Test-Path -LiteralPath (Join-Path $w.Ws 'Linux\GAS-GateB-Linux.vhdx'))) "D 18 the population changed after confirmation: cleanup-start re-derives and refuses; nothing removed ($($r.Error))"
    Remove-Item -LiteralPath $stray -Force
    $w.Answer = 'echo'
    $w.VhdIds['GAS-GateB-Linux-Evidence.vhdx'] = 'bbbbbbbb-0000-0000-0000-000000000009'
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    $l = Ledger $w
    Check (-not $r.Ok -and $r.Error -match 'planned size and identity' -and ($l -match 'CLEANUP-STARTED').Count -eq 1 -and -not ($l -match 'CLEANUP-COMPLETED') -and (Test-Path -LiteralPath (Join-Path $w.Ws 'Linux\GAS-GateB-Linux-Evidence.vhdx'))) "D the identity of each target is re-checked immediately before its removal; a changed disk stops with the ledger open ($($r.Error))"
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    Check (-not $r.Ok -and $r.Error -match 'started and did not complete' -and $r.Error -match 'recorded outcomes' -and (Index $w 'confirm') -lt 0) "D 16 the interrupted cleanup is refused on the next run with its exact plan and outcomes; no automatic retry ($($r.Error))"

    $w = New-World 'record' 'full'; $worlds.Add($w); Add-WorldVm $w
    $fx = Get-WorldEffects $w
    $retained = @(Get-ChildItem -LiteralPath (Join-Path $w.Dest 'SC-01') -Recurse -File | ForEach-Object { "$($_.FullName)|$((Get-FileHash -Algorithm SHA256 -LiteralPath $_.FullName).Hash)" })
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode full -Script $scripts.cleanup -Effects $fx }
    $l = Ledger $w
    $left = @(Get-ChildItem -LiteralPath $w.Ws -Recurse -Force | ForEach-Object { $_.FullName.Substring($w.Ws.Length + 1) })
    $plan = @(Get-ChildItem -LiteralPath (Join-Path $w.Dest 'SC-01') -Filter 'cleanup-plan-*.txt')
    $sha = if ($plan.Count -eq 1) { $plan[0].BaseName.Substring(13) } else { 'none' }
    $targets = if ($plan.Count -eq 1) { @((Get-Content -LiteralPath $plan[0].FullName) | Where-Object { $_ -match '^(vm|file|dir)=' }).Count } else { -1 }
    Check ($r.Ok -and ($l -match "CLEANUP-STARTED plan=$sha").Count -eq 1 -and ($l -match "CLEANUP-COMPLETED plan=$sha").Count -eq 1 -and @($l | Where-Object { $_ -match ' (DELETED|REMOVED-VM|REMOVED-WITH-VM|REMOVED-DIR) plan=' }).Count -eq $targets) "D positive full: confirmation -> admission -> cleanup-start -> every plan line consumed with its own ledger outcome ($targets targets) ($($r.Error))"
    Check (($left -join ',') -eq 'admitted-generations.txt' -and (Index $w 'remove-vm:GAS-GateB-Linux') -gt (Index $w 'java:cleanup-start')) "D positive full: exactly the plan was removed; the anti-rollback generation record stays [$($left -join ',')]"
    $after = @(Get-ChildItem -LiteralPath (Join-Path $w.Dest 'SC-01') -Recurse -File | Where-Object { $_.Name -notlike 'cleanup-*' } | ForEach-Object { "$($_.FullName)|$((Get-FileHash -Algorithm SHA256 -LiteralPath $_.FullName).Hash)" })
    Check ((($retained | Sort-Object) -join "`n") -eq (($after | Sort-Object) -join "`n")) 'D the retained population at the destination is untouched by the cleanup'

    $w = New-World 'record' 'scoped'; $worlds.Add($w); Add-WorldVm $w
    $fx = Get-WorldEffects $w
    $r = Run $w { Invoke-GateBCleanup -Repo $w.Repo -Mode scoped -VmName 'GAS-GateB-Linux' -Script $scripts.cleanup -Effects $fx }
    Check ($r.Ok -and -not (Test-Path -LiteralPath (Join-Path $w.Ws 'Linux')) -and (Test-Path -LiteralPath (Join-Path $w.Ws 'ISO\ubuntu.iso')) -and (Test-Path -LiteralPath (Join-Path $w.Ws 'Evidence\SC-01-Linux\COMPLETE')) -and (Test-Path -LiteralPath (Join-Path $w.Ws 'Authority\attachments.txt'))) "D 1 positive scoped: only the guest's VM and folder; media, Authority and the export kept ($($r.Error))"
    Check ((Get-Content -LiteralPath (Join-Path $w.Ws 'vm-ids.txt')) -contains "GAS-GateB-Linux-Retired $guid") 'D scoped: the removed guest is recorded as retired (rebuild lineage)'
    $body = (Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1'))
    $fn = [regex]::Match($body, '(?ms)^function Invoke-GateBCleanup\b.*?(?=^Export-ModuleMember)').Value
    $nine = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot '..\vm\09-Cleanup.ps1')
    Check ($fn -and $fn -notmatch '-Recurse' -and $nine -notmatch 'Remove-Item|Remove-VM|-Recurse') 'D 19 no broad recursive delete: PowerShell removes plan targets one by one (files, then directories only when empty)'
} finally {
    foreach ($x in $worlds) { try { Remove-World $x } catch { "cleanup of $($x.Dir) failed: $($_.Exception.Message)" } }
}
"$($script:n) CP-45 production-composition controls, $($script:fail) failure(s)"
if ($script:fail) { exit 1 } else { exit 0 }
