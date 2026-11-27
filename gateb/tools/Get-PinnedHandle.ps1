# TEST-ONLY (D4-37 AU-3; GAS-GB-PREP-005). Fetches Sysinternals Handle into a NEW empty directory and verifies it
# against gateb/tools/sysinternals-handle.pin BEFORE it may be used: archive SHA-256, executable SHA-256, file
# version and a valid Authenticode signature from the pinned signer. Any mismatch fails closed (exit 1) and the
# downloaded files are deleted. It never runs the tool. Use only on authorized Windows test hosts.
param(
    [Parameter(Mandatory = $true)][string]$Destination
)
$ErrorActionPreference = 'Stop'
$pin = @{}
Get-Content (Join-Path $PSScriptRoot 'sysinternals-handle.pin') | Where-Object { $_ -match '^[a-z_0-9]+=' } |
    ForEach-Object { $k, $v = $_ -split '=', 2; $pin[$k] = $v }
foreach ($k in 'url', 'zip_sha256', 'exe', 'exe_version', 'exe_sha256', 'exe_signer') {
    if (-not $pin[$k]) { throw "pin file lacks $k" }
}
if (Test-Path $Destination) { throw "destination must not exist: $Destination" }
New-Item -ItemType Directory -Path $Destination | Out-Null
function Fail([string]$why) {
    Remove-Item -Recurse -Force $Destination -ErrorAction SilentlyContinue
    Write-Output "::error::Handle pin verification FAILED: $why"
    exit 1
}
$zip = Join-Path $Destination 'Handle.zip'
$ProgressPreference = 'SilentlyContinue'
Invoke-WebRequest -UseBasicParsing -Uri $pin.url -OutFile $zip
$zh = (Get-FileHash -Algorithm SHA256 $zip).Hash.ToLowerInvariant()
if ($zh -ne $pin.zip_sha256) { Fail "archive sha256 $zh != pinned $($pin.zip_sha256)" }
Expand-Archive -Path $zip -DestinationPath (Join-Path $Destination 'x')
$exe = Join-Path $Destination (Join-Path 'x' $pin.exe)
if (-not (Test-Path $exe)) { Fail "$($pin.exe) missing from the archive" }
$eh = (Get-FileHash -Algorithm SHA256 $exe).Hash.ToLowerInvariant()
if ($eh -ne $pin.exe_sha256) { Fail "executable sha256 $eh != pinned $($pin.exe_sha256)" }
$ver = (Get-Item $exe).VersionInfo.FileVersion
if ($ver -ne $pin.exe_version) { Fail "version $ver != pinned $($pin.exe_version)" }
$sig = Get-AuthenticodeSignature $exe
if ($sig.Status -ne 'Valid' -or $sig.SignerCertificate.Subject -ne $pin.exe_signer) {
    Fail "signature $($sig.Status) by '$($sig.SignerCertificate.Subject)' is not the pinned signer"
}
Write-Output "Handle verified: $($pin.exe) $ver sha256=$eh signer='$($sig.SignerCertificate.Subject)' at $exe"
exit 0
