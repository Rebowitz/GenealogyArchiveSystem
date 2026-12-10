# TEST-ONLY. FINAL CLEANUP (D4-37 AU-4). Run ONLY after results review, owner acceptance, confirmation that no
# further runs are required, and verification that the evidence is permanently preserved.
# Removes ONLY the two Gate B VMs (by recorded GUID) and the identified contents of F:\GAS-GateB. Leaves Hyper-V host
# settings, switches, unrelated VMs and drive mirroring untouched. Reports recovered space.
# D4-41 CP-06 / D4-42 FC-06: requires the persistent-preparation authority for operation 'cleanup' (separate from
# export, resume and expiry). Before anything is removed, all of the following must hold:
#  * -RequiredExports names every export the owner requires. The list may not be empty, and EVERY export directory under
#    Evidence must be listed. An unlisted export, or an INCOMPLETE one (an interrupted attempt), stops cleanup: such
#    attempts are preserved for the owner, never removed by default.
#  * Each required export is COMPLETE and its manifest re-verifies exactly (Test-GateBManifest).
#  * The external copy under -ExternalCopyRoot (outside the workspace) has a byte-identical manifest and also
#    re-verifies exactly.
#  * Every disk to be removed is a disk recorded at creation (vm-ids.txt DiskIdentifier), and every medium in ISO is an
#    approved medium (by SHA-256) or its checksum file. Nothing is removed by name alone.
# D4-42 FC-07 sequential lifecycle: -OnlyVm removes ONE guest (its VM by recorded GUID and its folder, after the same
# evidence verification) and keeps media, Authority and Evidence, so the next guest can be provisioned within 140 GB.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$ConfirmEvidencePreservedAtCommit,
      [Parameter(Mandatory)][string[]]$RequiredExports, [Parameter(Mandatory)][string]$ExternalCopyRoot,
      [switch]$KeepEvidenceFolder, [ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$OnlyVm)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation cleanup
Assert-GateBWorkspace
if ($ConfirmEvidencePreservedAtCommit -notmatch '^[0-9a-f]{40}$') { throw 'Give the 40-hex evidence commit SHA.' }
$root = Get-GateBRoot
$evidence = Join-Path $root 'Evidence'
$ext = [IO.Path]::GetFullPath($ExternalCopyRoot)
$pre = @(Test-GateBCleanupEvidence -Root $root -RequiredExports $RequiredExports -ExternalCopyRoot $ext)
if ($pre.Count) { throw "Cleanup preconditions not met, nothing removed: $($pre -join '; ')" }
"verified exports $($RequiredExports -join ', ') locally and at $ext"
# Identify everything to be removed before removing anything.
$recorded = @{}
foreach ($l in Get-Content -LiteralPath (Join-Path $root 'vm-ids.txt')) { $f = $l -split ' '; $recorded[$f[1]] = $f[0] }
$targets = if ($OnlyVm) { @($OnlyVm) } else { @($VmNames) }
$folders = @($targets | ForEach-Object { $_ -replace '^GAS-GateB-', '' })
foreach ($d in $folders) {
    $p = Join-Path $root $d
    if (-not (Test-Path -LiteralPath $p)) { continue }
    $t = @(Test-GateBExportTree $p 2000 8)
    if ($t.Count) { throw "$p is not safe to remove: $($t -join '; '). Nothing removed." }
    foreach ($vhd in Get-ChildItem -LiteralPath $p -Recurse -File -Include *.vhdx, *.avhdx -Force) {
        $id = (Get-VHD -Path $vhd.FullName).DiskIdentifier
        if (-not $recorded.ContainsKey($id)) { throw "$($vhd.FullName) (disk $id) was not recorded at creation. Nothing removed." }
    }
}
$media = @($approved['media'] -split ',')
$isoDir = Join-Path $root 'ISO'
if (Test-Path -LiteralPath $isoDir) {
    foreach ($m in Get-ChildItem -LiteralPath $isoDir -File -Force) {
        if ($m.Name -in 'SHA256SUMS', 'SHA256SUMS.gpg') { continue }
        $entry = '{0}:{1}' -f $m.Name, (Get-FileHash -Algorithm SHA256 -LiteralPath $m.FullName).Hash.ToLowerInvariant()
        if ($media -notcontains $entry) { throw "$($m.FullName) is not an approved medium. Nothing removed." }
    }
}
foreach ($n in $VmNames) { if (Get-VM -Name $n -ErrorAction SilentlyContinue) { Assert-GateBVm $n | Out-Null } }
$before = Get-FFreeBytes
$answer = Read-Host "Type DELETE GATE B to remove $($targets -join ', ') and $(if ($OnlyVm) { 'its folder' } else { "the verified contents of $root" })"
if ($answer -ne 'DELETE GATE B') { 'Cancelled. Nothing removed.'; return }
foreach ($n in $targets) {
    $vm = Get-VM -Name $n -ErrorAction SilentlyContinue
    if (-not $vm) { continue }
    Assert-GateBVm $n | Out-Null
    if ($vm.State -ne 'Off') { Stop-VM -Name $n -TurnOff -Force }
    Get-VMSnapshot -VMName $n | Remove-VMSnapshot
    while ((Get-VM -Name $n).Status -match 'Merging') { Start-Sleep -Seconds 5 }
    Remove-VM -Name $n -Force
    "removed VM $n ($($vm.Id.Guid))"
}
if ($OnlyVm) {
    $p = Join-Path $root $folders[0]
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; "removed $p" }
    $after = Get-FFreeBytes
    "Recovered {0:N1} GB on F: ($OnlyVm only; media, Authority and Evidence kept)" -f (($after - $before)/1GB)
    return
}
foreach ($d in 'Linux', 'Windows', 'ISO', 'Authority') {
    $p = Join-Path $root $d
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; "removed $p" }
}
if (-not $KeepEvidenceFolder) {
    if (Test-Path -LiteralPath $evidence) { Remove-Item -LiteralPath $evidence -Recurse -Force; "removed $evidence (verified at $ext)" }
    foreach ($f in 'workspace.id', 'vm-ids.txt') { $p = Join-Path $root $f; if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Force } }
    if (-not (Get-ChildItem -LiteralPath $root -Force)) { Remove-Item -LiteralPath $root -Force; "removed $root" }
}
$after = Get-FFreeBytes
"Recovered {0:N1} GB on F: (evidence preserved at commit {1} and verified at {2})" -f (($after - $before)/1GB), $ConfirmEvidencePreservedAtCommit, $ext
