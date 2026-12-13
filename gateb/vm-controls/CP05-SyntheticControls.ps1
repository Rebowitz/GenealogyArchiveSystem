# TEST-ONLY D4-43 CP-05 SYNTHETIC CONTROLS. Exercises the checkpoint-free resource admission and the rebuild lineage of
# gateb/vm/GateBVm.psm1 on synthetic values, and checks the structure of 03/04/05/06/09. No Hyper-V, no VM, no disk, no
# F:\GAS-GateB, no elevation, no network. The admission figures used here are the plan's reviewed planning estimates in
# exact bytes; they are NOT a measured admission, which happens on the host before each transition.
# Exit 0 when every control holds, 1 otherwise.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File gateb/vm-controls/CP05-SyntheticControls.ps1
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1') -Force
$vmDir = Join-Path $PSScriptRoot '..\vm'
$script:fail = 0
$script:n = 0
function Check([bool]$ok, [string]$what) { $script:n++; if ($ok) { "ok    CP-05 $what" } else { $script:fail++; "FAIL  CP-05 $what" } }
function Refused([object[]]$problems, [string]$what, [string]$expect) {
    $p = @($problems)
    Check ($p.Count -gt 0 -and ($p -join '; ') -match $expect) "$what refused ($($p -join '; '))"
}
function Src([string]$name) { Get-Content -Raw -LiteralPath (Join-Path $vmDir $name) }
# D4-45: the bodies of 03, 07, 08 and 09 are GateBVm.psm1 functions (the gateb/vm scripts are thin wrappers).
function Fn([string]$name) { $t = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'GateBVm.psm1'); $m = [regex]::Match($t, "(?ms)^function $name\b.*?(?=^function |^Export-ModuleMember)"); if (-not $m.Success) { throw "no function $name in GateBVm.psm1" }; $m.Value }

$GiB = [int64]1073741824

# --- units: the limits are exact GiB ---------------------------------------------------------------------------------
$m = Get-Module GateBVm
Check ((& $m { $script:BudgetBytes }) -eq 150323855360) 'ceiling is 140 GiB = 150,323,855,360 bytes'
Check ((& $m { $script:FloorBytes }) -eq 32212254720) 'free floor is 30 GiB = 32,212,254,720 bytes'
Check ((& $m { $script:HeadroomBytes }) -eq 5368709120) 'headroom is 5 GiB = 5,368,709,120 bytes'

# --- admission: ceiling and floor refuse independently ---------------------------------------------------------------
# The reviewed conditional peak (W3 -> W4 transition, 118.5 GiB fully grown) with a large free volume is admitted.
$peak = [int64](118.5 * $GiB)
Check (@(Test-GateBAdmission ($peak - 5 * $GiB) 0 0 (500 * $GiB)).Count -eq 0) 'reviewed 118.5 GiB conditional peak (incl. 5 GiB headroom) admitted with a 21.5 GiB margin'
Check (@(Test-GateBAdmission (135 * $GiB) 0 0 (500 * $GiB)).Count -eq 0) 'exactly 140 GiB including headroom is admitted (ceiling inclusive)'
Refused (Test-GateBAdmission (135 * $GiB + 1) 0 0 (500 * $GiB)) 'one byte over the 140 GiB ceiling' '140 GiB ceiling'
Refused (Test-GateBAdmission (40 * $GiB) 0 0 (35 * $GiB - 1)) 'free space under the 30 GiB floor while far under the ceiling' '30 GiB floor'
Check (@(Test-GateBAdmission (40 * $GiB) 0 0 (35 * $GiB)).Count -eq 0) 'exactly 30 GiB left free after headroom is admitted (floor inclusive)'
Refused (Test-GateBAdmission (40 * $GiB) 0 1 (35 * $GiB)) 'one byte of possible growth under the floor' '30 GiB floor'
# Windows checkpoint at the approved 80 GiB disk: base 6+80+2 = 88 GiB, + 82 GiB differencing fully grown = 170 GiB.
Refused (Test-GateBAdmission (88 * $GiB) (82 * $GiB) 0 (500 * $GiB)) 'Windows checkpoint (88 + 82 GiB fully grown)' '140 GiB ceiling'
# V-H(6) clone by cold export/import of the Windows guest: 188 GiB at the 118.5 GiB-peak accounting; never admissible.
Refused (Test-GateBAdmission (118.5 * $GiB) (69.5 * $GiB) 0 (500 * $GiB)) 'V-H(6) clone transition (188 GiB)' '140 GiB ceiling'
$both = @(Test-GateBAdmission (136 * $GiB) 0 0 (34 * $GiB))
Check ($both.Count -eq 2) "ceiling and floor reported separately when both fail ($($both.Count) problems)"

# --- rebuild lineage --------------------------------------------------------------------------------------------------
$L = 'GAS-GateB-Linux'
$one = @("$L 11111111-1111-1111-1111-111111111111", "$L-System a", "$L-Evidence e1")
Check ((Get-GateBCurrentId $one $L) -eq '11111111-1111-1111-1111-111111111111') 'current id of a single provision'
Check ((Get-GateBCurrentId $one "$L-Evidence") -eq 'e1') 'current evidence disk id'
Check ($null -eq (Get-GateBCurrentId $one 'GAS-GateB-Windows')) 'no id for an unprovisioned name'
Check ((Get-GateBCurrentId @("$L-Retired x") $L) -eq $null) "'<Name>-Retired' is not read as the name's id"
Check (@(Test-GateBRebuildLineage $one $L).Count -eq 0) 'resume of the current guest admitted'
Refused (Test-GateBRebuildLineage $one $L -ForNewProvision) 'new provision over a current (unretired) guest' 'never retired'
$retired = $one + @("$L-Retired 11111111-1111-1111-1111-111111111111")
Check (@(Test-GateBRebuildLineage $retired $L -ForNewProvision).Count -eq 0) 'rebuild admitted after 09-Cleanup retired the previous guest'
$rebuilt = $retired + @("$L 22222222-2222-2222-2222-222222222222", "$L-System b", "$L-Evidence e2")
Check ((Get-GateBCurrentId $rebuilt $L) -eq '22222222-2222-2222-2222-222222222222') 'after a rebuild the current id is the NEW guest (not the first recorded)'
Check ((Get-GateBCurrentId $rebuilt "$L-Evidence") -eq 'e2') 'after a rebuild the current evidence disk is the new one'
Check (@(Test-GateBRebuildLineage $rebuilt $L).Count -eq 0) 'rebuilt guest admitted (previous GUID retired)'
$forged = $one + @("$L 22222222-2222-2222-2222-222222222222")
Refused (Test-GateBRebuildLineage $forged $L) 'second GUID without retirement of the first (unrecorded replacement)' '11111111.*never retired'
Check (@(Test-GateBRebuildLineage $rebuilt 'GAS-GateB-Windows' -ForNewProvision).Count -eq 0) 'lineage is per guest name'

# --- structure of the operational scripts -----------------------------------------------------------------------------
$three = (Fn 'Invoke-GateBCreateVm') + (Fn 'New-GateBGuest')
$iLin = $three.IndexOf('Test-GateBRebuildLineage'); $iNew = $three.IndexOf('& $fx.CreateGuest')
Check ($iLin -ge 0 -and $iNew -gt $iLin -and $three -match '-ForNewProvision') '03: rebuild lineage checked before New-VM'
Check ($three -match '-CheckpointType Disabled' -and $three -match '-AutomaticCheckpointsEnabled \$false') '03: checkpoints disabled at creation'
$five = Src '05-Checkpoint.ps1'
$iWin = $five.IndexOf("if (`$VmName -ne 'GAS-GateB-Linux') { throw"); $iCk = $five.IndexOf('Checkpoint-VM')
Check ($iWin -ge 0 -and $iCk -gt $iWin) '05: any Windows checkpoint refused before Checkpoint-VM'
$six = Src '06-ExportEvidence.ps1'
Check ($six -match 'Get-GateBCurrentId [^\r\n]*-Evidence' -and $six -notmatch "Where-Object \{ \`$_ -like `"\`$VmName-Evidence \*`" \}") '06: the evidence disk is the current recorded one'
$nine = Fn 'Invoke-GateBCleanup'
$iRm = $nine.IndexOf('& $fx.RemoveVm'); $iRet = $nine.IndexOf('-Retired ')
Check ($iRm -ge 0 -and $iRet -gt $iRm) '09: <Name>-Retired recorded only after Remove-VM'
Check ($nine -match 'Get-GateBCurrentId \$vmIdLines \$t') '09: cleanup scope uses the current guest GUID'
$four = Src '04-Status.ps1'
Check ($four -match 'STOP CONDITION' -and $four -match 'exit 1' -and $four -notmatch 'Stop-VM|Remove-|Export-VM') '04: growth check reports a STOP condition and changes nothing'
$psm = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'GateBVm.psm1')
Check ($psm -match 'Test-GateBAdmission \$used \$AdditionalBytes \$growth \$free') 'Assert-GateBStorage applies the tested admission rule'
Check ($psm -match 'MemoryStartup' -and $psm -match "elseif \(\[string\]\`$vm.State -ne 'Saved'\) \{ \`$inv.Reserve \+= \`$mem \}" -and $psm -match '\$growth = \$inv.Growth \+ \$inv.Reserve') 'possible growth includes the saved-state allowance of every registered guest at every transition (D4-44 CP-03 inventory)'
$three2 = (Fn 'Invoke-GateBCreateVm') + (Fn 'New-GateBGuest')
Check ($three2 -match "Invoke-GateBAdmission \`$fx \`$approved 'provision' \`$VmName \(\`$s\.Disk \+ 2GB \+ \`$s\.Ram\)" -and $three2 -match 'AutomaticStopAction ShutDown') '03: new disk, evidence disk and saved state counted at maximum; host shutdown never saves state'
foreach ($f in Get-ChildItem -LiteralPath $vmDir -Filter *.ps1) {
    $s = Get-Content -Raw -LiteralPath $f.FullName
    Check ($s -notmatch '(?m)^[^#]*\b(Export-VM|Import-VM|Copy-VMFile|sysprep)\b') "$($f.Name): no clone, export/import or sysprep operation (planning only)"
}
"$($script:n) CP-05 synthetic controls, $($script:fail) failure(s)"
if ($script:fail) { exit 1 } else { exit 0 }
