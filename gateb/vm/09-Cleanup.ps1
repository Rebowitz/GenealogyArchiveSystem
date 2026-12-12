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
# evidence verification) and keeps media, Authority and Evidence, so the next guest can be provisioned within 140 GiB.
# D4-43 CP-04: the cleanup authority is checked FOR EACH guest removed (the record must name it; -OnlyVm narrows the
# scope, it never widens or bypasses it). A guest folder is removed only when every file is accounted for by a disk
# identifier recorded for that guest or by the VM's own GUID (Test-GateBCleanupScope); the Authority folder only when
# every image is a recorded medium and no incomplete (.partial) attempt is present (Test-GateBAuthorityScope). Every
# step is appended to <ExternalCopyRoot>\cleanup-ledger.txt (outside the workspace, so it survives the cleanup); a
# repeated or interrupted cleanup re-runs every check and removes only what is still present and accounted for.
# Nothing is ever removed to reclaim storage headroom.
# D4-44 CP-02 (D4-43-IR-02): the caller no longer names the exports (-RequiredExports), the retention destination
# (-ExternalCopyRoot) or a commit checked only for its shape. gateb.identity.EvidenceMain cleanup-verify (which admits
# the cleanup authority for every guest in scope) derives the required exports from the owner-approved schedule,
# re-verifies each export's population and manifest locally and at the schedule's approved retention destination,
# requires the scope's retention receipt to be byte-exact and approved by the owner's digest in the repository variable
# GAS_GATEB_RETENTION_APPROVED (for a git-backed model also present in the named -RetentionCommit object of the named
# repository), and refuses after an earlier cleanup that started and did not complete until a successor schedule names
# the reconciled ledger. -OnlyVm narrows the scope to one guest; that guest's whole population is still required.
# The cleanup ledger is <retention destination>\<schedule id>\cleanup-ledger.txt.
param([Parameter(Mandatory)][string]$Repo, [ValidatePattern('^([0-9a-f]{40})?$')][string]$RetentionCommit = '',
      [switch]$KeepEvidenceFolder, [ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$OnlyVm)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$targets = if ($OnlyVm) { @($OnlyVm) } else { @($VmNames) }
$approved = $null
foreach ($t in $targets) { $approved = Assert-GateBAuthority -Repo $Repo -Operation cleanup -Guest $t }
Assert-GateBWorkspace
$root = Get-GateBRoot
$evidence = Join-Path $root 'Evidence'
$vmIdLines = @(Get-Content -LiteralPath (Join-Path $root 'vm-ids.txt'))
$retiredSuffix = 'Retired'   # a removed guest's GUID stays attributable (repeated cleanup)
$scope = if ($OnlyVm) { @($OnlyVm) } else { @($targets | Where-Object { $n = $_; @($vmIdLines | Where-Object { $_ -like "$n *" -or $_ -like "$n-$retiredSuffix *" }).Count }) }
$pairs = foreach ($n in $scope) {
    $id = @($vmIdLines | Where-Object { $_ -like "$n *" -or $_ -like "$n-$retiredSuffix *" } | ForEach-Object { ($_ -split ' ')[1] })
    if (-not $id.Count) { throw "No recorded VM GUID for $n. Nothing removed." }
    "$n=$($id[-1])"
}
$rc = if ($RetentionCommit) { $RetentionCommit } else { '-' }
$cv = Invoke-GateBEvidenceMain (@('cleanup-verify', $Repo, $root, $PSCommandPath, $rc) + @($pairs))
if ($cv.Exit -ne 0) { throw "Cleanup preconditions not met, nothing removed: $((@($cv.Lines | Where-Object { $_ -like 'PROBLEM *' })) -join '; ')" }
$cleanupLedger = (@($cv.Lines | Where-Object { $_ -like 'LEDGER *' })[0]).Substring(7)
"$(@($cv.Lines | Where-Object { $_ -like 'ELIGIBLE *' })[0])"
Add-GateBLedgerLine $cleanupLedger "CLEANUP-STARTED targets=$($targets -join ',') authority=$($approved['record']) generation=$($approved['generation']) schedule=$($approved['schedule_id']) retention_commit=$rc"
# Identify everything to be removed before removing anything.
$recorded = @{}
foreach ($l in Get-Content -LiteralPath (Join-Path $root 'vm-ids.txt')) { $f = $l -split ' '; $recorded[$f[1]] = $f[0] }
$folders = @($targets | ForEach-Object { $_ -replace '^GAS-GateB-', '' })
foreach ($n in $targets) {
    $p = Join-Path $root ($n -replace '^GAS-GateB-', '')
    if (-not (Test-Path -LiteralPath $p)) { continue }
    $t = @(Test-GateBExportTree $p 2000 8)
    if ($t.Count) { throw "$p is not safe to remove: $($t -join '; '). Nothing removed." }
    $guid = Get-GateBCurrentId $vmIdLines $n   # D4-43 CP-05: the current guest of the name (a rebuild appends a new line)
    $diskIds = @{}
    foreach ($vhd in Get-ChildItem -LiteralPath $p -Recurse -File -Include *.vhdx, *.avhdx -Force) { $diskIds[$vhd.FullName] = (Get-VHD -Path $vhd.FullName).DiskIdentifier }
    $sc = @(Test-GateBCleanupScope $p $n $guid $recorded $diskIds)
    if ($sc.Count) { throw "Cleanup scope refused, nothing removed: $($sc -join '; ')" }
}
if (-not $OnlyVm) {
    $as = @(Test-GateBAuthorityScope (Join-Path $root 'Authority') $vmIdLines)
    if ($as.Count) { throw "Cleanup scope refused, nothing removed: $($as -join '; ')" }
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
foreach ($n in $VmNames) { if (Get-GateBVmOrNull $n) { Assert-GateBVm $n | Out-Null } }
# D4-44 CP-03: removal can grow storage while a checkpoint merges into its parent (counted at its maximum); admitted like
# every transition. Guests already removed by an earlier, completed cleanup are an expected absence.
Assert-GateBStorage -AdditionalBytes 0 -Step "Cleanup of $($targets -join ', ')" -Approved $approved -Operation cleanup `
    -ExpectedAbsent @($targets | Where-Object { -not (Get-GateBVmOrNull $_) }) | Out-Null
$before = Get-FFreeBytes
$answer = Read-Host "Type DELETE GATE B to remove $($targets -join ', ') and $(if ($OnlyVm) { 'its folder' } else { "the verified contents of $root" })"
if ($answer -ne 'DELETE GATE B') { 'Cancelled. Nothing removed.'; return }
foreach ($n in $targets) {
    $vm = Get-GateBVmOrNull $n
    if (-not $vm) { continue }
    Assert-GateBVm $n | Out-Null
    if ($vm.State -ne 'Off') { Stop-VM -Name $n -TurnOff -Force }
    Get-VMSnapshot -VMName $n | Remove-VMSnapshot
    while ((Get-VM -Name $n).Status -match 'Merging') { Start-Sleep -Seconds 5 }
    Remove-VM -Name $n -Force
    Add-GateBLedgerLine $cleanupLedger "REMOVED-VM $n vm=$($vm.Id.Guid)"
    "$n-Retired $($vm.Id.Guid)" | Add-Content -Encoding ASCII -LiteralPath (Join-Path $root 'vm-ids.txt')   # D4-43 CP-05 rebuild lineage
    "removed VM $n ($($vm.Id.Guid))"
}
if ($OnlyVm) {
    $p = Join-Path $root $folders[0]
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; Add-GateBLedgerLine $cleanupLedger "REMOVED-FOLDER $p"; "removed $p" }
    Add-GateBLedgerLine $cleanupLedger "CLEANUP-COMPLETED targets=$OnlyVm"
    $after = Get-FFreeBytes
    "Recovered {0:N2} GiB ({1:N0} bytes) on F: ($OnlyVm only; media, Authority and Evidence kept)" -f (($after - $before)/1GB), ($after - $before)
    return
}
foreach ($d in 'Linux', 'Windows', 'ISO', 'Authority') {
    $p = Join-Path $root $d
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force; "removed $p" }
}
if (-not $KeepEvidenceFolder) {
    if (Test-Path -LiteralPath $evidence) { Remove-Item -LiteralPath $evidence -Recurse -Force; "removed $evidence (retention verified)" }
    foreach ($f in 'workspace.id', 'vm-ids.txt') { $p = Join-Path $root $f; if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Force } }
    if (-not (Get-ChildItem -LiteralPath $root -Force)) { Remove-Item -LiteralPath $root -Force; "removed $root" }
}
Add-GateBLedgerLine $cleanupLedger "CLEANUP-COMPLETED targets=$($targets -join ',')"
$after = Get-FFreeBytes
"Recovered {0:N2} GiB ({1:N0} bytes) on F: (retention receipt owner-approved and preserved bytes verified)" -f (($after - $before)/1GB), ($after - $before)
