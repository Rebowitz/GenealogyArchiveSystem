# TEST-ONLY. Step 1: creates the approved directory structure on F: only.
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
foreach ($d in 'ISO', 'Linux', 'Windows', 'Evidence', 'Scripts') {
    $p = Join-Path (Get-GateBRoot) $d
    New-Item -ItemType Directory -Force -Path $p | Out-Null
    "ok $p"
}
Copy-Item -Path (Join-Path $PSScriptRoot '*') -Destination (Join-Path (Get-GateBRoot) 'Scripts') -Force
'Scripts copied to F:\GAS-GateB\Scripts'
