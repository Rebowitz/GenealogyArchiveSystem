# TEST-ONLY. Step 1: creates the approved directory structure on F: only, and records the workspace volume identity
# (D4-41 CP-06). Requires the persistent-preparation authority for operation 'setup'.
param([Parameter(Mandatory)][string]$Repo)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation setup
Assert-GateBStorage -AdditionalBytes 0 -Step 'Create folders' -Approved $approved -Operation setup -Guest '-' | Out-Null
foreach ($d in 'ISO', 'Linux', 'Windows', 'Evidence', 'Authority') {
    $p = Join-Path (Get-GateBRoot) $d
    New-Item -ItemType Directory -Force -Path $p | Out-Null
    "ok $p"
}
$idFile = Join-Path (Get-GateBRoot) 'workspace.id'
if (-not (Test-Path -LiteralPath $idFile)) { (Get-Volume -DriveLetter F).UniqueId | Set-Content -Encoding ASCII -LiteralPath $idFile }
Assert-GateBWorkspace
# D4-42 FC-05: no script copy is made. The scripts run only from the bound checkout's gateb/vm tree; a copy elsewhere is
# refused by the authority (invoking-script binding).
