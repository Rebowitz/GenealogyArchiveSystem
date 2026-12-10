# TEST-ONLY. D4-41 CP-06 / D4-42 FC-06 defined evidence egress (no network, no shared folder, no owner credential).
# With the guest Off, the evidence VHDX IDENTIFIED AT CREATION (vm-ids.txt DiskIdentifier) is mounted READ-ONLY on the
# host; it must hold exactly one partition with one volume (NTFS for the Windows guest, FAT32 for the Linux guest). Only
# the run's own directory <RunLabel> is in scope. The tree is checked BEFORE anything is copied (no reparse point, no
# unsafe member name, bounded depth and count; nothing is followed). Each file is hashed on the source, copied, and
# hashed again on the copy; the exact copy goes to F:\GAS-GateB\Evidence\<RunLabel>\exact with SHA256SUMS-exact.txt,
# and a separate sanitized publication copy to ...\published (raw machine identifiers replaced by their SHA-256).
# The export directory is marked INCOMPLETE first and COMPLETE only after every check; a failed or interrupted export
# stays INCOMPLETE and is preserved (never overwritten, never counted by cleanup). Requires operation 'export'.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9._-]{3,60}$')][string]$RunLabel)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation export -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "$VmName must be Off before its evidence disk is read." }
$ev = Assert-GateBEvidenceDisk $VmName
$fsWanted = if ($VmName -eq 'GAS-GateB-Windows') { 'NTFS' } else { 'FAT32' }
$dest = Assert-UnderRoot (Join-Path (Get-GateBRoot) "Evidence\$RunLabel")
if (Test-Path -LiteralPath $dest) { throw "$dest already exists; evidence is never overwritten." }
Assert-GateBStorage -AdditionalBytes (2 * (Get-VHD -Path $ev).Size) -Step "Export evidence of $VmName"
New-Item -ItemType Directory -Path $dest | Out-Null
"export of $VmName ($($vm.Id.Guid)) evidence disk $((Get-VHD -Path $ev).DiskIdentifier) run $RunLabel started $((Get-Date).ToUniversalTime().ToString('o'))" |
    Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'INCOMPLETE')
$copied = New-Object System.Collections.Generic.List[string]
$img = Mount-VHD -Path $ev -ReadOnly -PassThru
try {
    $parts = @($img | Get-Disk | Get-Partition | Where-Object { $_.Type -ne 'Reserved' })
    $vols = @($parts | Get-Volume)
    if ($parts.Count -ne 1 -or $vols.Count -ne 1) { throw "The evidence disk must hold exactly one partition and volume ($($parts.Count) partitions, $($vols.Count) volumes)." }
    if ($vols[0].FileSystem -ne $fsWanted) { throw "The evidence volume is $($vols[0].FileSystem), expected $fsWanted." }
    if (-not $vols[0].DriveLetter) { throw 'The read-only evidence volume has no drive letter.' }
    $src = "$($vols[0].DriveLetter):\$RunLabel"
    if (-not (Test-Path -LiteralPath $src -PathType Container)) { throw "The evidence volume has no run directory $RunLabel (scope)." }
    if ((Get-Item -LiteralPath $src -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "$src is a reparse point." }
    $problems = @(Test-GateBExportTree $src)
    if ($problems.Count) { throw "Unsafe evidence tree, nothing exported: $($problems -join '; ')" }
    $files = @(Get-ChildItem -LiteralPath $src -Recurse -File -Force)
    if ($files.Count -eq 0) { throw "The run directory $RunLabel is empty; an empty export is never complete." }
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
    if ($_.Extension -notin '.txt', '.log', '.json', '.csv', '.properties') { "not published (binary, kept exact only): $rel" | Add-Content -LiteralPath "$dest\published\NOT-PUBLISHED.txt"; return }
    $text = Get-Content -LiteralPath $_.FullName -Raw
    $text = [regex]::Replace($text, '(VALID )(\S+)', { param($m) $m.Groups[1].Value + 'sha256:' + (($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($m.Groups[2].Value)) | ForEach-Object { $_.ToString('x2') }) -join '') })
    Set-Content -Encoding UTF8 -LiteralPath $out -Value $text
}
# COMPLETE only after the manifest re-verifies the whole exact tree (none missing, none extra, every hash).
"export complete $((Get-Date).ToUniversalTime().ToString('o')); manifest sha256 $((Get-FileHash -Algorithm SHA256 -LiteralPath "$dest\SHA256SUMS-exact.txt").Hash.ToLowerInvariant()); files $($copied.Count); record $($approved['record'])" |
    Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'COMPLETE')
Remove-Item -LiteralPath (Join-Path $dest 'INCOMPLETE')
$verify = @(Test-GateBManifest $dest)
if ($verify.Count) {
    Remove-Item -LiteralPath (Join-Path $dest 'COMPLETE')
    "re-verification failed: $($verify -join '; ')" | Set-Content -Encoding ASCII -LiteralPath (Join-Path $dest 'INCOMPLETE')
    throw "Export of $RunLabel failed re-verification and is kept INCOMPLETE: $($verify -join '; ')"
}
"Evidence of $VmName run $RunLabel exported to $dest ($($copied.Count) files; exact copy with SHA256SUMS-exact.txt; sanitized copy in published; COMPLETE)"
