# TEST-ONLY. Step 1: creates the approved directory structure on F: only, and records the workspace volume identity
# (D4-41 CP-06). Requires the persistent-preparation authority for operation 'setup'.
param([Parameter(Mandatory)][string]$Repo)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation setup
Assert-GateBStorage -AdditionalBytes 0 -Step 'Create folders'
foreach ($d in 'ISO', 'Linux', 'Windows', 'Evidence', 'Scripts') {
    $p = Join-Path (Get-GateBRoot) $d
    New-Item -ItemType Directory -Force -Path $p | Out-Null
    "ok $p"
}
$idFile = Join-Path (Get-GateBRoot) 'workspace.id'
if (-not (Test-Path -LiteralPath $idFile)) { (Get-Volume -DriveLetter F).UniqueId | Set-Content -Encoding ASCII -LiteralPath $idFile }
Assert-GateBWorkspace
Copy-Item -Path (Join-Path $PSScriptRoot '*') -Destination (Join-Path (Get-GateBRoot) 'Scripts') -Force
'Scripts copied to F:\GAS-GateB\Scripts'
