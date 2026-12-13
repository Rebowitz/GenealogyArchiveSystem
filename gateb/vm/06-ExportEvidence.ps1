# TEST-ONLY. D4-41 CP-06 / D4-42 FC-06 defined evidence egress (no network, no shared folder, no owner credential).
# With the guest Off, the evidence VHDX IDENTIFIED AT CREATION (vm-ids.txt DiskIdentifier) is mounted READ-ONLY on the
# host; it must hold exactly one partition with one volume (NTFS for the Windows guest, FAT32 for the Linux guest). Only
# the run's own directory <RunLabel> is in scope. The tree is checked BEFORE anything is copied (no reparse point, no
# unsafe member name, bounded depth and count; nothing is followed). Each file is hashed on the source, copied, and
# hashed again on the copy; the exact copy goes to F:\GAS-GateB\Evidence\<RunLabel>\exact with SHA256SUMS-exact.txt,
# and a separate sanitized publication copy to ...\published (raw machine identifiers replaced by their SHA-256).
# The export directory is marked INCOMPLETE first and COMPLETE only after every check; a failed or interrupted export
# stays INCOMPLETE and is preserved (never overwritten, never counted by cleanup). Requires operation 'export'.
# D4-43 CP-04: the authority consumed is the guard's (the record admitted against the owner channel, for this guest);
# the destination must be the record's approved evidence destination; the volume must be the recorded disk with the
# expected layout (Test-GateBEvidenceVolume); the run directory must hold exactly -ExpectedMember (relative paths, from
# the procedure's per-schedule list: none missing, none extra); every guest authority admission recorded in the
# evidence must name a medium the host ATTACHED to this VM (Test-GateBAttachmentProvenance); and COMPLETE is published
# only after all of that and the manifest re-verification (Complete-GateBExport). Every failure after the INCOMPLETE
# marker appends its reason there and keeps the attempt.
# D4-44 CP-02 (D4-43-IR-02): the evidence population is the owner-approved schedule's (gateb/PERSISTENT-SCHEDULE.authorization,
# digest-bound by the admitted record), never a caller argument: -RunLabel and -ExpectedMember are removed. The source is
# the schedule's run directory <schedule id> on the evidence volume; the export label is <schedule id>-<Linux|Windows>.
# Only the cases whose schedule obligation is raw+sanitized are published. Before COMPLETE, gateb.identity.EvidenceMain
# export-verify (which admits its own export authority) checks every scheduled case and attempt of this guest: attempt
# numbering without gaps, every adverse attempt preserved, scheduled recorder, operation, phase, generation, record and
# schedule digest in every admission and member, host attachment provenance for exactly this VM, generation and record,
# deferrals only from the schedule, required raw and sanitized members, and raw/sanitized separation.
# D4-45 CP-02 (D4-43-IR-02): export-verify also requires a durable host LAUNCHED registration (written by 08) for every
# attempt with evidence (a registered attempt without guest evidence is UNRESOLVED-NO-GUEST-EVIDENCE, never erased),
# compares BUILD/SCRIPTS/JDK and every other admission field with the admitted record, refuses admission-shaped
# members outside the admission names, and reads VOLUME-ROOT.txt (the evidence volume root listing written here):
# another schedule's directory on the volume refuses (successor continuation is DEFERRED).
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation export -Guest $VmName
$sched = [string]$approved['schedule_id']
if ($sched -cnotmatch '^SC-[0-9]{2,3}$') { throw 'The guard did not hand over the approved schedule. Nothing changed.' }
$RunLabel = "$sched-$($VmName -replace '^GAS-GateB-', '')"
$sanitized = @(([string]$approved['sanitized_cases']) -split ',' | Where-Object { $_ -and $_ -ne '-' })
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "$VmName must be Off before its evidence disk is read." }
$ev = Assert-GateBEvidenceDisk $VmName
$fsWanted = if ($VmName -eq 'GAS-GateB-Windows') { 'NTFS' } else { 'FAT32' }
$dp = @(Test-GateBExportDestination $approved (Get-GateBRoot) $RunLabel)
if ($dp.Count) { throw "Export refused, nothing changed: $($dp -join '; ')" }
$dest = Assert-UnderRoot (Join-Path (Get-GateBRoot) "Evidence\$RunLabel")
if (Test-Path -LiteralPath $dest) { throw "$dest already exists; evidence is never overwritten." }
$recordedEv = Get-GateBCurrentId @(Get-Content -LiteralPath (Join-Path (Get-GateBRoot) 'vm-ids.txt')) "$VmName-Evidence"
Assert-GateBStorage -AdditionalBytes (2 * (Get-VHD -Path $ev -ErrorAction Stop).Size) -Step "Export evidence of $VmName" -Approved $approved -Operation export -Guest $VmName | Out-Null
New-Item -ItemType Directory -Path $dest | Out-Null
"export of $VmName ($($vm.Id.Guid)) evidence disk $((Get-VHD -Path $ev).DiskIdentifier) run $RunLabel started $((Get-Date).ToUniversalTime().ToString('o'))" |
    Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'INCOMPLETE')
$copied = New-Object System.Collections.Generic.List[string]
try {
$img = Mount-VHD -Path $ev -ReadOnly -PassThru
try {
    $parts = @($img | Get-Disk | Get-Partition | Where-Object { $_.Type -ne 'Reserved' })
    $vols = @($parts | Get-Volume)
    $vp = @(Test-GateBEvidenceVolume $recordedEv $img.DiskIdentifier $parts.Count $vols.Count $(if ($vols.Count) { $vols[0].FileSystem }) $fsWanted $(if ($vols.Count) { $vols[0].DriveLetter }))
    if ($vp.Count) { throw "Evidence volume refused: $($vp -join '; ')" }
    # D4-45 CP-02: the volume root listing (unsupported continuation is visible: another schedule's directory refuses).
    @(Get-ChildItem -LiteralPath "$($vols[0].DriveLetter):\" -Force | ForEach-Object Name | Sort-Object) | Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'VOLUME-ROOT.txt')
    $src = "$($vols[0].DriveLetter):\$sched"
    if (-not (Test-Path -LiteralPath $src -PathType Container)) { throw "The evidence volume has no schedule directory $sched (scope)." }
    if ((Get-Item -LiteralPath $src -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "$src is a reparse point." }
    $problems = @(Test-GateBExportTree $src)
    if ($problems.Count) { throw "Unsafe evidence tree, nothing exported: $($problems -join '; ')" }
    $files = @(Get-ChildItem -LiteralPath $src -Recurse -File -Force)
    if ($files.Count -eq 0) { throw "The schedule directory $sched is empty; an empty export is never complete." }
    New-Item -ItemType Directory -Path "$dest\exact", "$dest\published" | Out-Null
    foreach ($f in $files) {
        $rel = $f.FullName.Substring($src.Length + 1)
        $before = (Get-FileHash -Algorithm SHA256 -LiteralPath $f.FullName).Hash.ToLowerInvariant()
        $out = Join-Path "$dest\exact" $rel
        New-Item -ItemType Directory -Force -Path (Split-Path $out) | Out-Null
        Copy-Item -LiteralPath $f.FullName -Destination $out
        $after = (Get-FileHash -Algorithm SHA256 -LiteralPath $out).Hash.ToLowerInvariant()
        if ($before -ne $after) { throw "Copy of $rel differs from its source; export incomplete." }
        $copied.Add(('{0}  exact\{1}' -f $after, $rel))
    }
} finally {
    Dismount-VHD -Path $ev
}
$copied | Set-Content -Encoding ASCII -LiteralPath "$dest\SHA256SUMS-exact.txt"
$sha = [Security.Cryptography.SHA256]::Create()
Get-ChildItem -LiteralPath "$dest\exact" -Recurse -File | ForEach-Object {
    $rel = $_.FullName.Substring("$dest\exact".Length + 1)
    $out = Join-Path "$dest\published" $rel
    New-Item -ItemType Directory -Force -Path (Split-Path $out) | Out-Null
    if (($rel -split '\\')[0] -notin $sanitized) { return }   # D4-44 CP-02: raw-only obligation, never published
    if ($_.Extension -notin '.txt', '.log', '.json', '.csv', '.properties') { "not published (binary, kept exact only): $rel" | Add-Content -LiteralPath "$dest\published\NOT-PUBLISHED.txt"; return }
    $text = Get-Content -LiteralPath $_.FullName -Raw
    $text = [regex]::Replace($text, '(VALID )(\S+)', { param($m) $m.Groups[1].Value + 'sha256:' + (($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($m.Groups[2].Value)) | ForEach-Object { $_.ToString('x2') }) -join '') })
    Set-Content -Encoding UTF8 -LiteralPath $out -Value $text
}
# COMPLETE only after the schedule population (with per-attempt attachment provenance) and the manifest re-verification
# of the whole exact tree hold.
$pv = Invoke-GateBEvidenceMain @('export-verify', $Repo, $VmName, $vm.Id.Guid, $dest, (Join-Path (Get-GateBRoot) 'Authority\attachments.txt'), $PSCommandPath)
$pv.Lines | Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'POPULATION.txt')
$prov = @($pv.Lines | Where-Object { $_ -like 'PROBLEM *' })
if ($pv.Exit -ne 0 -and -not $prov.Count) { $prov = @("evidence verification exited $($pv.Exit)") }
Complete-GateBExport $dest $prov ("export complete $((Get-Date).ToUniversalTime().ToString('o')); manifest sha256 $((Get-FileHash -Algorithm SHA256 -LiteralPath "$dest\SHA256SUMS-exact.txt").Hash.ToLowerInvariant()); files $($copied.Count); schedule $sched sha256 $($approved['schedule_sha256']); export authority $($approved['record']) generation $($approved['generation']) record sha256 $($approved['admitted_sha256'])")
} catch {
    if (Test-Path -LiteralPath (Join-Path $dest 'INCOMPLETE')) { "failed: $($_.Exception.Message)" | Add-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'INCOMPLETE') }
    throw
}
"Evidence of $VmName run $RunLabel exported to $dest ($($copied.Count) files; exact copy with SHA256SUMS-exact.txt; sanitized copy in published; COMPLETE)"
