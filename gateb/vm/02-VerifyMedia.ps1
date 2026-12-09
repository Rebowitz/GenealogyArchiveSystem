# TEST-ONLY. Step 2: verifies installation media in F:\GAS-GateB\ISO. Changes nothing except writing
# F:\GAS-GateB\Evidence\media-verification.txt.
#  Ubuntu: SHA256SUMS and SHA256SUMS.gpg from https://releases.ubuntu.com/24.04/ must be in the ISO folder.
#          The ISO hash must match SHA256SUMS. Verify the GPG signature separately (README step 2c).
#  Windows Server 2025 Evaluation: Microsoft does not publish a checksum on the Evaluation Center page, so the
#          SHA-256 is RECORDED, and the boot and setup files inside the mounted ISO must carry valid Microsoft
#          Authenticode signatures.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$UbuntuIso, [Parameter(Mandatory)][string]$WindowsIso)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation media   # D4-41 CP-06
Assert-GateBWorkspace
$UbuntuIso = Assert-UnderRoot $UbuntuIso
$WindowsIso = Assert-UnderRoot $WindowsIso
$out = New-Object System.Collections.Generic.List[string]

$sums = Join-Path (Split-Path $UbuntuIso) 'SHA256SUMS'
if (-not (Test-Path $sums)) { throw "SHA256SUMS not found beside the Ubuntu ISO." }
$u = (Get-FileHash -Algorithm SHA256 -LiteralPath $UbuntuIso).Hash.ToLowerInvariant()
$name = Split-Path $UbuntuIso -Leaf
$line = Get-Content $sums | Where-Object { $_ -match ('^([0-9a-f]{64}) \*?' + [regex]::Escape($name) + '$') }
if (-not $line) { throw "$name is not listed in SHA256SUMS." }
$expected = ($line -split ' ')[0]
if ($u -ne $expected) { throw "Ubuntu ISO SHA-256 MISMATCH: $u, expected $expected. Delete it and download again." }
$out.Add("Ubuntu ISO $name SHA-256 $u matches SHA256SUMS")

$w = (Get-FileHash -Algorithm SHA256 -LiteralPath $WindowsIso).Hash.ToLowerInvariant()
$out.Add("Windows ISO $(Split-Path $WindowsIso -Leaf) SHA-256 $w (recorded; no published checksum)")
$img = Mount-DiskImage -ImagePath $WindowsIso -PassThru
try {
    $drive = ($img | Get-Volume).DriveLetter + ':'
    foreach ($f in 'setup.exe', 'efi\boot\bootx64.efi', 'sources\setup.exe') {
        $sig = Get-AuthenticodeSignature -FilePath (Join-Path $drive $f)
        $subj = if ($sig.SignerCertificate) { $sig.SignerCertificate.Subject } else { '(none)' }
        if ($sig.Status -ne 'Valid' -or $subj -notmatch 'O=Microsoft Corporation') {
            throw "Windows ISO file $f signature $($sig.Status) by $subj. Stop and report."
        }
        $out.Add("Windows ISO $f Authenticode Valid, $subj")
    }
} finally {
    Dismount-DiskImage -ImagePath $WindowsIso | Out-Null
}
$report = Join-Path (Get-GateBRoot) 'Evidence\media-verification.txt'
$out | Set-Content -Encoding UTF8 $report
$out
"Written $report"
