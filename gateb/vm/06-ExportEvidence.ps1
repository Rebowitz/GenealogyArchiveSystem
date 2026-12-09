# TEST-ONLY. D4-41 CP-06 defined evidence egress (no network, no shared folder, no owner credential): with the guest
# Off, its evidence VHDX is mounted READ-ONLY on the host, copied to F:\GAS-GateB\Evidence\<RunLabel>\exact, hashed
# (SHA-256 manifest), and a sanitized publication copy is produced in ...\<RunLabel>\published in which every raw machine
# identifier value is replaced by its SHA-256 (the exact binding stays local). Requires operation 'export'.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9._-]{3,60}$')][string]$RunLabel)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation export -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "$VmName must be Off before its evidence disk is read." }
$ev = (Get-VMHardDiskDrive -VMName $VmName | Where-Object { $_.Path -like '*-Evidence.vhdx' }).Path
if (-not $ev) { throw "$VmName has no evidence VHDX." }
$dest = Assert-UnderRoot (Join-Path (Get-GateBRoot) "Evidence\$RunLabel")
if (Test-Path -LiteralPath $dest) { throw "$dest already exists; evidence is never overwritten." }
Assert-GateBStorage -AdditionalBytes (2 * (Get-VHD -Path $ev).Size) -Step "Export evidence of $VmName"
$img = Mount-VHD -Path $ev -ReadOnly -PassThru
try {
    $vol = $img | Get-Disk | Get-Partition | Get-Volume | Where-Object DriveLetter | Select-Object -First 1
    if (-not $vol) { throw 'The evidence disk has no readable volume with a drive letter.' }
    New-Item -ItemType Directory -Path "$dest\exact", "$dest\published" | Out-Null
    Copy-Item -Path "$($vol.DriveLetter):\*" -Destination "$dest\exact" -Recurse
} finally {
    Dismount-VHD -Path $ev
}
$manifest = Get-ChildItem -LiteralPath "$dest\exact" -Recurse -File | ForEach-Object {
    '{0}  {1}' -f (Get-FileHash -Algorithm SHA256 -LiteralPath $_.FullName).Hash.ToLowerInvariant(), $_.FullName.Substring($dest.Length + 1)
}
$manifest | Set-Content -Encoding ASCII -LiteralPath "$dest\SHA256SUMS-exact.txt"
Get-ChildItem -LiteralPath "$dest\exact" -Recurse -File | ForEach-Object {
    $rel = $_.FullName.Substring("$dest\exact".Length + 1)
    $out = Join-Path "$dest\published" $rel
    New-Item -ItemType Directory -Force -Path (Split-Path $out) | Out-Null
    $text = Get-Content -LiteralPath $_.FullName -Raw
    $sha = [Security.Cryptography.SHA256]::Create()
    $text = [regex]::Replace($text, '(VALID )(\S+)', { param($m) $m.Groups[1].Value + 'sha256:' + (($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($m.Groups[2].Value)) | ForEach-Object { $_.ToString('x2') }) -join '') })
    Set-Content -Encoding UTF8 -LiteralPath $out -Value $text
}
"Evidence of $VmName exported to $dest (exact copy with SHA256SUMS-exact.txt; sanitized publication copy in published)"
