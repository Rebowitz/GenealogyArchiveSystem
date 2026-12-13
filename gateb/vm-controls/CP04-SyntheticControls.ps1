# TEST-ONLY D4-43 CP-04 SYNTHETIC CONTROLS. Exercises the authority handoff, medium, export and cleanup binding
# functions of gateb/vm/GateBVm.psm1 on synthetic values and trees in a temporary directory, and checks the binding
# structure of 06/07/09. No Hyper-V, no VM, no authority record (synthetic records are built in memory and never
# committed), no F:\GAS-GateB, no elevation, no network. Not a recorder, not an actual host-to-guest verification and
# not Gate B evidence. The FC-06 controls (gateb/vm-controls/FC06-SyntheticControls.ps1) are unchanged and still run.
# Exit 0 when every control holds, 1 otherwise.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File gateb/vm-controls/CP04-SyntheticControls.ps1
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1') -Force
$vmDir = Join-Path $PSScriptRoot '..\vm'
$tmp = Join-Path ([IO.Path]::GetTempPath()) ('gateb-cp04-' + [Guid]::NewGuid())
$script:fail = 0
$script:n = 0
function Check([bool]$ok, [string]$what) { $script:n++; if ($ok) { "ok    CP-04 $what" } else { $script:fail++; "FAIL  CP-04 $what" } }
function Refused([object[]]$problems, [string]$what, [string]$expect) {
    $p = @($problems)
    Check ($p.Count -gt 0 -and ($p -join '; ') -match $expect) "$what refused ($($p -join '; '))"
}
# D4-45: the bodies of 03, 07, 08 and 09 are GateBVm.psm1 functions (the gateb/vm scripts are thin wrappers).
function Fn([string]$name) { $t = Get-Content -Raw -LiteralPath (Join-Path $vmDir 'GateBVm.psm1'); $m = [regex]::Match($t, "(?ms)^function $name\b.*?(?=^function |^Export-ModuleMember)"); if (-not $m.Success) { throw "no function $name in GateBVm.psm1" }; $m.Value }
function Throws([scriptblock]$Block, [string]$what, [string]$expect) {
    try { & $Block | Out-Null; Check $false "$what refused (no refusal)" } catch { Check ($_.Exception.Message -match $expect) "$what refused ($($_.Exception.Message))" }
}
function GuardOutput([byte[]]$Record, [string]$ShaOverride, [string]$B64Override) {
    $sha = if ($ShaOverride) { $ShaOverride } else { Get-GateBSha256 $Record }
    $b64 = if ($B64Override) { $B64Override } else { [Convert]::ToBase64String($Record) }
    @('APPROVED record=PV-02', 'APPROVED generation=3', 'APPROVED stage=record', 'APPROVED valid_until=2026-12-31T00:00:00Z',
      "APPROVED guests=GAS-GateB-Linux:ubuntu-24.04:2:4096:40:$('d' * 64)", "ADMITTED record_sha256=$sha", "ADMITTED record_base64=$b64")
}
function Mut([byte[]]$Bytes, [string]$Pattern, [string]$With) { [Text.Encoding]::ASCII.GetBytes(([Text.Encoding]::ASCII.GetString($Bytes) -replace $Pattern, $With)) }
function New-Export([string]$Base, [hashtable]$Files) {
    New-Item -ItemType Directory -Force -Path "$Base\exact" | Out-Null
    $lines = foreach ($k in $Files.Keys) {
        $f = Join-Path "$Base\exact" $k
        New-Item -ItemType Directory -Force -Path (Split-Path $f) | Out-Null
        [IO.File]::WriteAllText($f, $Files[$k])
        '{0}  exact\{1}' -f (Get-FileHash -Algorithm SHA256 -LiteralPath $f).Hash.ToLowerInvariant(), $k
    }
    $lines | Set-Content -Encoding ASCII -LiteralPath "$Base\SHA256SUMS-exact.txt"
    'started' | Set-Content -Encoding ASCII -LiteralPath "$Base\INCOMPLETE"
}
try {
    New-Item -ItemType Directory -Force -Path $tmp | Out-Null
    # ---- exact validated-byte handoff (07-AuthorityMedium.ps1)
    $recA = [Text.Encoding]::UTF8.GetBytes("# SYNTHETIC record A (never committed)`nrecord=PV-02`ngeneration=3`n")
    $recB = [Text.Encoding]::UTF8.GetBytes("# SYNTHETIC record B (substituted after validation)`nrecord=PV-02`ngeneration=3`n")
    $file = Join-Path $tmp 'PERSISTENT-PREPARATION.authorization'
    [IO.File]::WriteAllBytes($file, $recA)
    $out = GuardOutput $recA                       # the guard admitted A
    [IO.File]::WriteAllBytes($file, $recB)         # the record file is swapped after validation
    $a = ConvertFrom-GateBGuardOutput $out
    Check ((Get-GateBSha256 $a['admitted_bytes']) -eq (Get-GateBSha256 $recA) -and (Get-GateBSha256 $a['admitted_bytes']) -ne (Get-GateBSha256 $recB)) 'record swap after validation: the handed-over bytes are the validated A, not the swapped file'
    Check ($a['admitted_sha256'] -eq (Get-GateBSha256 $recA) -and $a['record'] -eq 'PV-02') 'exact validated-byte handoff: bytes, digest and approved values'
    Throws { ConvertFrom-GateBGuardOutput (GuardOutput $recA -B64Override ([Convert]::ToBase64String($recB))) } 'handed-over bytes differing from the admitted digest' 'do not match the admitted digest'
    Throws { ConvertFrom-GateBGuardOutput (GuardOutput $recA -B64Override '***not base64***') } 'malformed handed-over bytes' 'not valid base64'
    Throws { ConvertFrom-GateBGuardOutput (GuardOutput $recA | Where-Object { $_ -notlike 'ADMITTED*' }) } 'guard output without the admitted bytes (pre-CP-04 guard)' 'did not hand over'
    Throws { ConvertFrom-GateBGuardOutput (@(GuardOutput $recA) + 'APPROVED record=PV-09') } 'guard output repeating a value' 'repeats record'
    $seven = (Get-Content -Raw -LiteralPath (Join-Path $vmDir '07-AuthorityMedium.ps1')) + (Fn 'Invoke-GateBAuthorityMedium')
    Check ($seven -notmatch 'ReadAllBytes|Get-Content|ReadAllText|\$recordPath' -and $seven -match "\`$approved\['admitted_bytes'\]") '07 transfers the admitted bytes and never reads the record file'
    Check ($seven -match '\.partial' -and $seven -match 'Test-GateBIsoCarries' -and $seven -match 'ATTACH-FAILED' -and $seven -match 'Test-GateBMediumDescriptor') '07 verifies the image before use, records failed construction and attachment'
    # ---- medium descriptor
    $d = [Text.Encoding]::ASCII.GetBytes("medium_format=1`nrecord=PV-02`ngeneration=3`nstage=record`nguest=GAS-GateB-Linux`nguest_machine=$('d' * 64)`nrecord_sha256=$(Get-GateBSha256 $recA)`nvalid_until=2026-12-31T00:00:00Z`n")
    Check (@(Test-GateBMediumDescriptor $d $a 'GAS-GateB-Linux').Count -eq 0) 'exact medium descriptor admitted'
    Refused (Test-GateBMediumDescriptor $d $a 'GAS-GateB-Windows') 'medium descriptor for an unnamed guest' 'not named'
    Refused (Test-GateBMediumDescriptor (Mut $d 'generation=3' 'generation=2') $a 'GAS-GateB-Linux') 'stale generation in the descriptor' 'does not state exactly'
    Refused (Test-GateBMediumDescriptor (Mut $d 'guest=GAS-GateB-Linux' 'guest=GAS-GateB-Windows') $a 'GAS-GateB-Linux') 'descriptor naming another guest' 'does not state exactly'
    Refused (Test-GateBMediumDescriptor (Mut $d 'record_sha256=[0-9a-f]+' "record_sha256=$('0' * 64)") $a 'GAS-GateB-Linux') 'descriptor with a wrong record digest' 'does not state exactly'
    Refused (Test-GateBMediumDescriptor $null $a 'GAS-GateB-Linux') 'missing descriptor' 'does not state exactly'
    # ---- image carries the exact bytes (partial construction)
    $pv = [Text.Encoding]::ASCII.GetBytes("$(Get-GateBSha256 $recA)`n")
    $img = Join-Path $tmp 'synthetic.iso.partial'
    [IO.File]::WriteAllBytes($img, [byte[]](@(0) * 2048 + $recA + @(0) * 100 + $d + @(0) * 50 + $pv + @(0) * 2048))
    $needles = @{ 'admitted record' = $recA; 'medium descriptor' = $d; 'digest line' = $pv }
    Check (@(Test-GateBIsoCarries $img $needles).Count -eq 0) 'an image carrying the exact record, descriptor and digest is admitted'
    [IO.File]::WriteAllBytes($img, [byte[]](@(0) * 2048 + $recA + @(0) * 2048))
    Refused (Test-GateBIsoCarries $img $needles) 'partial medium construction' 'medium descriptor'
    [IO.File]::WriteAllBytes($img, [byte[]](@(0) * 2048 + $recB + $d + $pv))
    Refused (Test-GateBIsoCarries $img $needles) 'record-to-medium substitution in the image' 'admitted record'
    Refused (Test-GateBIsoCarries (Join-Path $tmp 'absent.iso') $needles) 'missing image' 'does not exist'
    # ---- export binding
    $root = Join-Path $tmp 'root'
    Check (@(Test-GateBExportDestination @{ evidence = "$root\Evidence\run-a" } $root 'run-a').Count -eq 0 -and
           @(Test-GateBExportDestination @{ evidence = "$root\Evidence" } $root 'run-a').Count -eq 0) 'approved export destination admitted'
    Refused (Test-GateBExportDestination @{ evidence = "$root\Evidence\run-b" } $root 'run-a') 'export outside the approved destination' 'does not cover'
    Check (@(Test-GateBEvidenceVolume 'id-1' 'id-1' 1 1 'NTFS' 'NTFS' 'G').Count -eq 0) 'recorded evidence disk with the expected volume admitted'
    Refused (Test-GateBEvidenceVolume 'id-1' 'id-2' 1 1 'NTFS' 'NTFS' 'G') 'foreign evidence disk' 'foreign evidence disk'
    Refused (Test-GateBEvidenceVolume $null 'id-2' 1 1 'NTFS' 'NTFS' 'G') 'evidence disk not recorded at creation' 'foreign evidence disk'
    Refused (Test-GateBEvidenceVolume 'id-1' 'id-1' 2 2 'NTFS' 'NTFS' 'G') 'unexpected evidence volume layout' 'unexpected volume layout'
    Refused (Test-GateBEvidenceVolume 'id-1' 'id-1' 1 1 'FAT32' 'NTFS' 'G') 'unexpected evidence filesystem' 'unexpected filesystem'
    $expected = @('records.log', 'state\identity-tokens.txt')
    Check (@(Test-GateBExpectedMembers @('records.log', 'state\identity-tokens.txt') $expected).Count -eq 0) 'exact expected evidence membership admitted'
    Refused (Test-GateBExpectedMembers @('records.log') $expected) 'missing expected evidence' 'missing expected evidence: state'
    Refused (Test-GateBExpectedMembers @('records.log', 'state\identity-tokens.txt', 'payload.exe') $expected) 'unexpected evidence member' 'unexpected evidence member: payload.exe'
    Refused (Test-GateBExpectedMembers @('records.log') @()) 'no expected membership named' 'no expected evidence member'
    $guid = '11111111-2222-3333-4444-555555555555'
    $ledger = Join-Path $tmp 'attachments.txt'
    $descSha = Get-GateBSha256 $d
    Add-GateBLedgerLine $ledger "BUILD-STARTED vm=$guid guest=GAS-GateB-Linux generation=3 record=PV-02 record_sha256=x descriptor_sha256=$descSha"
    Add-GateBLedgerLine $ledger "ATTACHED vm=$guid guest=GAS-GateB-Linux generation=3 record=PV-02 record_sha256=x descriptor_sha256=$descSha medium_sha256=y"
    $ex = Join-Path $tmp 'prov\exact'; New-Item -ItemType Directory -Force -Path $ex | Out-Null
    "EVENT=before-reboot-authority AUTHORITY=PV-02 GENERATION=3 MEDIUM_DESCRIPTOR_SHA256=$descSha`nEVENT=before-reboot" | Set-Content -LiteralPath "$ex\records.log"
    Check (@(Test-GateBAttachmentProvenance $ex $ledger $guid).Count -eq 0) 'guest admission naming a host-ATTACHED medium of this VM admitted'
    Refused (Test-GateBAttachmentProvenance $ex $ledger '99999999-2222-3333-4444-555555555555') 'unestablished attachment provenance (medium attached to another VM)' 'no host ATTACHED entry'
    "MEDIUM_DESCRIPTOR_SHA256=$('e' * 64)" | Add-Content -LiteralPath "$ex\records.log"
    Refused (Test-GateBAttachmentProvenance $ex $ledger $guid) 'unestablished attachment provenance (guest-only medium)' 'no host ATTACHED entry'
    'EVENT=x' | Set-Content -LiteralPath "$ex\records.log"
    Refused (Test-GateBAttachmentProvenance $ex $ledger $guid) 'evidence without any guest authority admission' 'records no guest authority admission'
    'MEDIUM_DESCRIPTOR_SHA256=none' | Set-Content -LiteralPath "$ex\records.log"
    Refused (Test-GateBAttachmentProvenance $ex $ledger $guid) 'admission recorded without a medium' 'no host ATTACHED entry'
    $files = @{ 'records.log' = "AT=1 VERDICT=PASS`n"; 'state\identity-tokens.txt' = "t`n" }
    New-Export "$tmp\e\good" $files
    Complete-GateBExport "$tmp\e\good" @() 'complete'
    Check ((Test-Path "$tmp\e\good\COMPLETE") -and -not (Test-Path "$tmp\e\good\INCOMPLETE") -and @(Test-GateBManifest "$tmp\e\good").Count -eq 0) 'COMPLETE published after verification'
    New-Export "$tmp\e\tampered" $files; 'tampered' | Set-Content "$tmp\e\tampered\exact\records.log"
    Throws { Complete-GateBExport "$tmp\e\tampered" @() 'complete' } 'premature COMPLETE publication (hash differs)' 'kept INCOMPLETE'
    Check (-not (Test-Path "$tmp\e\tampered\COMPLETE") -and (Get-Content -Raw "$tmp\e\tampered\INCOMPLETE") -match 'hash differs') 'refused publication keeps the attempt INCOMPLETE with its reason'
    New-Export "$tmp\e\partial" $files; Remove-Item "$tmp\e\partial\exact\state\identity-tokens.txt"
    Throws { Complete-GateBExport "$tmp\e\partial" @() 'complete' } 'partial export' 'missing'
    Check (-not (Test-Path "$tmp\e\partial\COMPLETE")) 'partial export never COMPLETE'
    New-Export "$tmp\e\noprov" $files
    Throws { Complete-GateBExport "$tmp\e\noprov" @('unestablished attachment provenance: synthetic') 'complete' } 'publication with an outstanding provenance problem' 'unestablished attachment provenance'
    Check (-not (Test-Path "$tmp\e\noprov\COMPLETE") -and (Test-Path "$tmp\e\noprov\INCOMPLETE")) 'provenance failure keeps the export INCOMPLETE'
    $six = Get-Content -Raw -LiteralPath (Join-Path $vmDir '06-ExportEvidence.ps1')
    Check ($six -match 'Complete-GateBExport' -and $six -notmatch "Set-Content[^\r\n]*'COMPLETE'" -and $six -match 'EvidenceMain export-verify|export-verify' -and
           $six -notmatch '\$ExpectedMember' -and $six -match 'Test-GateBExportDestination' -and $six -match 'Test-GateBEvidenceVolume') '06 consumes the guard authority and publishes only through Complete-GateBExport'
    # ---- cleanup binding
    $f = Join-Path $tmp 'Linux'
    New-Item -ItemType Directory -Force -Path "$f\Virtual Machines" | Out-Null
    'x' | Set-Content "$f\GAS-GateB-Linux.vhdx"; 'x' | Set-Content "$f\GAS-GateB-Linux-Evidence.vhdx"; 'x' | Set-Content "$f\Virtual Machines\$guid.vmcx"
    $recorded = @{ 'disk-sys' = 'GAS-GateB-Linux-System'; 'disk-ev' = 'GAS-GateB-Linux-Evidence'; 'disk-win' = 'GAS-GateB-Windows-System'; $guid = 'GAS-GateB-Linux' }
    $ids = @{ "$f\GAS-GateB-Linux.vhdx" = 'disk-sys'; "$f\GAS-GateB-Linux-Evidence.vhdx" = 'disk-ev' }
    Check (@(Test-GateBCleanupScope $f 'GAS-GateB-Linux' $guid $recorded $ids).Count -eq 0) 'cleanup scope: every file accounted for by recorded disk or VM GUID'
    Refused (Test-GateBCleanupScope $f 'GAS-GateB-Linux' $guid $recorded @{ "$f\GAS-GateB-Linux.vhdx" = 'disk-unknown'; "$f\GAS-GateB-Linux-Evidence.vhdx" = 'disk-ev' }) 'wrong cleanup resource (unrecorded disk with a matching name)' 'not recorded at creation'
    Refused (Test-GateBCleanupScope $f 'GAS-GateB-Linux' $guid $recorded @{ "$f\GAS-GateB-Linux.vhdx" = 'disk-win'; "$f\GAS-GateB-Linux-Evidence.vhdx" = 'disk-ev' }) 'wrong cleanup resource (disk recorded for the other guest)' 'not recorded at creation for GAS-GateB-Linux'
    'x' | Set-Content "$f\notes.txt"
    Refused (Test-GateBCleanupScope $f 'GAS-GateB-Linux' $guid $recorded $ids) 'wrong cleanup resource (unaccounted file)' 'not removed by name alone'
    Remove-Item "$f\notes.txt"
    Refused (Test-GateBCleanupScope $f 'GAS-GateB-Linux' '99999999-2222-3333-4444-555555555555' $recorded $ids) 'wrong cleanup resource (another VM GUID)' 'not identified'
    Check (@(Test-GateBCleanupScope (Join-Path $tmp 'already-removed') 'GAS-GateB-Linux' $guid $recorded @{}).Count -eq 0) 'repeated scoped cleanup: an already removed folder has nothing to remove and no problem'
    $au = Join-Path $tmp 'Authority'; New-Item -ItemType Directory -Force -Path $au | Out-Null
    'medium' | Set-Content "$au\GAS-GateB-Linux-PV-02-g3-abc.iso"; Copy-Item $ledger "$au\attachments.txt"
    $isoSha = (Get-FileHash -Algorithm SHA256 -LiteralPath "$au\GAS-GateB-Linux-PV-02-g3-abc.iso").Hash.ToLowerInvariant()
    Check (@(Test-GateBAuthorityScope $au @("GAS-GateB-Linux-Authority $isoSha x")).Count -eq 0) 'authority scope: recorded medium admitted for removal'
    Refused (Test-GateBAuthorityScope $au @()) 'wrong cleanup resource (unrecorded authority medium)' 'not a recorded authority medium'
    'partial' | Set-Content "$au\GAS-GateB-Linux-PV-03-g4-def.iso.partial"
    Refused (Test-GateBAuthorityScope $au @("GAS-GateB-Linux-Authority $isoSha x")) 'incomplete medium attempt preserved' 'preserved; cleanup stops'
    $nine = (Get-Content -Raw -LiteralPath (Join-Path $vmDir '09-Cleanup.ps1')) + (Fn 'Invoke-GateBCleanup')
    # D4-45 CP-05: the identity scope is the plan's per-target identity (disk id, VM GUID, SHA-256), re-checked before each removal.
    $iAuth = $nine.IndexOf("& `$fx.Authority `$Repo 'cleanup' `$t"); $iEv = $nine.IndexOf("@('cleanup-plan'"); $iRm = $nine.IndexOf('& $fx.RemoveVm')
    Check ($iAuth -ge 0 -and $iEv -gt $iAuth -and $iRm -gt $iEv -and $nine -match "'\^disk:" -and $nine -match "'\^sha256:") '09: per-guest cleanup authority, then evidence, then identity scope, before any removal (scoped included)'
    Check ($nine -notmatch 'Remove-Item[^\r\n]*Evidence[^\r\n]*headroom') '09 never removes evidence for headroom'
} finally {
    Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
}
"$($script:n) CP-04 synthetic controls, $($script:fail) failure(s)"
if ($script:fail) { exit 1 } else { exit 0 }
