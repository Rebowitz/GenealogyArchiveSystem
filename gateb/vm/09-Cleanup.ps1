# TEST-ONLY. FINAL CLEANUP (D4-37 AU-4). Run ONLY after results review, owner acceptance, confirmation that no
# further runs are required, and verification that the evidence is permanently preserved in the repository.
# Removes ONLY the two Gate B VMs and F:\GAS-GateB (VMs, disks, checkpoints, clones, media, temporary files).
# Leaves Hyper-V host settings, switches, unrelated VMs and drive mirroring untouched. Reports recovered space.
# D4-41 CP-06: requires the persistent-preparation authority for operation 'cleanup'; every exported evidence manifest
# is re-verified before anything is removed; nothing is ever deleted automatically to make room.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$ConfirmEvidencePreservedAtCommit,
      [switch]$KeepEvidenceFolder)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation cleanup
Assert-GateBWorkspace
foreach ($m in (Get-ChildItem -LiteralPath (Join-Path (Get-GateBRoot) 'Evidence') -Recurse -Filter 'SHA256SUMS-exact.txt' -ErrorAction SilentlyContinue)) {
    $base = Split-Path $m.FullName
    foreach ($line in Get-Content -LiteralPath $m.FullName) {
        $h, $rel = $line -split '  ', 2
        if ((Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $base $rel)).Hash.ToLowerInvariant() -ne $h) {
            throw "Evidence $rel does not match its manifest; nothing removed. Stop and report."
        }
    }
    "verified evidence manifest $($m.FullName)"
}
foreach ($n in $VmNames) { if (Get-VM -Name $n -ErrorAction SilentlyContinue) { Assert-GateBVm $n | Out-Null } }
if ($ConfirmEvidencePreservedAtCommit -notmatch '^[0-9a-f]{40}$') { throw 'Give the 40-hex evidence commit SHA.' }
$root = Get-GateBRoot
$before = Get-FFreeBytes
$answer = Read-Host "Type DELETE GATE B to remove GAS-GateB-Linux, GAS-GateB-Windows and $root"
if ($answer -ne 'DELETE GATE B') { 'Cancelled. Nothing removed.'; return }
foreach ($n in $VmNames) {
    $vm = Get-VM -Name $n -ErrorAction SilentlyContinue
    if (-not $vm) { continue }
    if ($vm.State -ne 'Off') { Stop-VM -Name $n -TurnOff -Force }
    Get-VMSnapshot -VMName $n | Remove-VMSnapshot
    while ((Get-VM -Name $n).Status -match 'Merging') { Start-Sleep -Seconds 5 }
    Remove-VM -Name $n -Force
    "removed VM $n"
}
foreach ($d in 'Linux', 'Windows', 'ISO', 'Scripts') {
    $p = Join-Path $root $d
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; "removed $p" }
}
if (-not $KeepEvidenceFolder) {
    $p = Join-Path $root 'Evidence'
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; "removed $p" }
    if (-not (Get-ChildItem -LiteralPath $root -Force)) { Remove-Item -LiteralPath $root -Force; "removed $root" }
}
$after = Get-FFreeBytes
"Recovered {0:N1} GB on F: (evidence preserved at commit {1})" -f (($after - $before)/1GB), $ConfirmEvidencePreservedAtCommit
