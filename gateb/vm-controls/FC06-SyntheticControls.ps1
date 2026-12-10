# TEST-ONLY D4-42 FC-06 SYNTHETIC CONTROLS. Exercises the export/cleanup verification functions of gateb/vm/GateBVm.psm1
# (Test-GateBExportTree, Test-GateBManifest, Test-GateBCleanupEvidence) on synthetic trees in a temporary directory.
# No Hyper-V, no VM, no authority record, no F:\GAS-GateB, no elevation; nothing outside the temporary directory is
# touched. Not a recorder and not Gate B evidence. Exit 0 when every control holds, 1 otherwise.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File gateb/vm-controls/FC06-SyntheticControls.ps1
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot '..\vm\GateBVm.psm1') -Force
$tmp = Join-Path ([IO.Path]::GetTempPath()) ('gateb-fc06-' + [Guid]::NewGuid())
$script:fail = 0
$script:n = 0
function Check([bool]$ok, [string]$what) { $script:n++; if ($ok) { "ok    $what" } else { $script:fail++; "FAIL  $what" } }
function Refused([object[]]$problems, [string]$what, [string]$expect) {
    $p = @($problems)
    Check ($p.Count -gt 0 -and ($p -join '; ') -match $expect) "$what refused ($($p -join '; '))"
}
function New-Export([string]$Base, [hashtable]$Files) {
    New-Item -ItemType Directory -Force -Path "$Base\exact" | Out-Null
    $lines = foreach ($k in $Files.Keys) {
        $f = Join-Path "$Base\exact" $k
        New-Item -ItemType Directory -Force -Path (Split-Path $f) | Out-Null
        [IO.File]::WriteAllText($f, $Files[$k])
        '{0}  exact\{1}' -f (Get-FileHash -Algorithm SHA256 -LiteralPath $f).Hash.ToLowerInvariant(), $k
    }
    $lines | Set-Content -Encoding ASCII -LiteralPath "$Base\SHA256SUMS-exact.txt"
    'complete' | Set-Content -Encoding ASCII -LiteralPath "$Base\COMPLETE"
}
try {
    $files = @{ 'records.log' = "AT=1 MONO_NS=2 VERDICT=PASS`n"; 'sub\detail.txt' = "detail`n" }
    # ---- Test-GateBManifest
    New-Export "$tmp\m\good" $files
    Check (@(Test-GateBManifest "$tmp\m\good").Count -eq 0) 'complete exact export verifies'
    New-Export "$tmp\m\missing" $files; Remove-Item "$tmp\m\missing\exact\records.log"
    Refused (Test-GateBManifest "$tmp\m\missing") 'missing member' 'missing: exact\\records.log'
    New-Export "$tmp\m\extra" $files; 'x' | Set-Content "$tmp\m\extra\exact\unlisted.txt"
    Refused (Test-GateBManifest "$tmp\m\extra") 'unlisted member' 'not in the manifest'
    New-Export "$tmp\m\changed" $files; 'tampered' | Set-Content "$tmp\m\changed\exact\sub\detail.txt"
    Refused (Test-GateBManifest "$tmp\m\changed") 'changed member' 'hash differs'
    New-Export "$tmp\m\empty" @{ 'a.txt' = 'a' }; Remove-Item "$tmp\m\empty\exact\a.txt"; Set-Content -LiteralPath "$tmp\m\empty\SHA256SUMS-exact.txt" -Value $null
    Refused (Test-GateBManifest "$tmp\m\empty") 'empty manifest (vacuous export)' 'lists no file'
    New-Export "$tmp\m\incomplete" $files; 'interrupted' | Set-Content "$tmp\m\incomplete\INCOMPLETE"
    Refused (Test-GateBManifest "$tmp\m\incomplete") 'INCOMPLETE export' 'INCOMPLETE'
    New-Export "$tmp\m\nocomplete" $files; Remove-Item "$tmp\m\nocomplete\COMPLETE"
    Refused (Test-GateBManifest "$tmp\m\nocomplete") 'export without COMPLETE' 'no COMPLETE'
    New-Export "$tmp\m\malformed" $files; Add-Content "$tmp\m\malformed\SHA256SUMS-exact.txt" 'zz  ..\..\outside.txt'
    Refused (Test-GateBManifest "$tmp\m\malformed") 'malformed or escaping manifest line' 'malformed manifest line'
    # ---- Test-GateBExportTree (reparse points, unsafe names, bounds)
    New-Item -ItemType Directory -Force -Path "$tmp\t\safe\a", "$tmp\t\target" | Out-Null
    'x' | Set-Content "$tmp\t\safe\a\f.txt"
    Check (@(Test-GateBExportTree "$tmp\t\safe").Count -eq 0) 'safe tree admitted'
    New-Item -ItemType Directory -Force -Path "$tmp\t\junction" | Out-Null
    cmd /c mklink /J "$tmp\t\junction\j" "$tmp\t\target" | Out-Null
    Refused (Test-GateBExportTree "$tmp\t\junction") 'junction member (not followed)' 'reparse point: j'
    New-Item -ItemType Directory -Force -Path "$tmp\t\names" | Out-Null
    'x' | Set-Content -LiteralPath "$tmp\t\names\bad`$name.txt"
    Refused (Test-GateBExportTree "$tmp\t\names") 'unsafe member name' 'unsafe member name'
    $deep = "$tmp\t\deep"; $p = $deep; foreach ($i in 1..5) { $p = Join-Path $p "d$i" }; New-Item -ItemType Directory -Force -Path $p | Out-Null
    Refused (Test-GateBExportTree $deep 100 3) 'over-deep tree' 'too deep'
    New-Item -ItemType Directory -Force -Path "$tmp\t\many" | Out-Null
    foreach ($i in 1..6) { 'x' | Set-Content "$tmp\t\many\f$i.txt" }
    Refused (Test-GateBExportTree "$tmp\t\many" 5 8) 'over-count tree' 'more than 5 files'
    # ---- Test-GateBCleanupEvidence
    $root = "$tmp\root"; $ext = "$tmp\external"
    New-Export "$root\Evidence\run-a" $files; New-Export "$ext\run-a" $files
    Check (@(Test-GateBCleanupEvidence $root @('run-a') $ext).Count -eq 0) 'cleanup admitted: required export verified locally and externally'
    Refused (Test-GateBCleanupEvidence $root @() $ext) 'empty required list' 'empty list'
    Refused (Test-GateBCleanupEvidence $root @('run-a') "$root\copy") 'external copy inside the workspace' 'is inside'
    New-Export "$root\Evidence\run-b" $files
    Refused (Test-GateBCleanupEvidence $root @('run-a') $ext) 'unlisted export present' 'run-b is present but not required'
    Refused (Test-GateBCleanupEvidence $root @('run-a', 'run-b') $ext) 'required export without external copy' 'external copy of run-b is missing'
    New-Export "$ext\run-b" @{ 'records.log' = "other`n" }
    Refused (Test-GateBCleanupEvidence $root @('run-a', 'run-b') $ext) 'external copy with a different manifest' 'different manifest'
    Remove-Item -Recurse -Force "$root\Evidence\run-b", "$ext\run-b"
    New-Item -ItemType Directory -Force -Path "$root\Evidence\run-c" | Out-Null; 'interrupted' | Set-Content "$root\Evidence\run-c\INCOMPLETE"
    Refused (Test-GateBCleanupEvidence $root @('run-a') $ext) 'interrupted attempt present' 'run-c is present but not required'
    Refused (Test-GateBCleanupEvidence $root @('run-a', 'run-c') $ext) 'interrupted attempt listed as required' 'local run-c: .*INCOMPLETE'
    Remove-Item -Recurse -Force "$root\Evidence\run-c"
    'tampered' | Set-Content "$ext\run-a\exact\records.log"
    Refused (Test-GateBCleanupEvidence $root @('run-a') $ext) 'tampered external copy' 'external run-a: hash differs'
    Refused (Test-GateBCleanupEvidence $root @('../x') $ext) 'malformed label' 'malformed export label'
} finally {
    if (Test-Path -LiteralPath "$tmp\t\junction\j") { cmd /c rmdir "$tmp\t\junction\j" | Out-Null }
    Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
}
"$($script:n) FC-06 synthetic controls, $($script:fail) failure(s)"
if ($script:fail) { exit 1 } else { exit 0 }
