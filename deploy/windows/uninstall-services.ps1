<#
.SYNOPSIS
  Stops and removes the Genealogy Archive System Windows services. Run elevated.
  Leaves configuration, logs, the database and all Storage Volumes untouched.
.NOTES
  D4-44 CP-01 (D4-43-IR-01): the services are stopped and removed through the Service Control Manager. No wrapper in the
  application directory is executed, so an application directory that is not admitted cannot run code here.
  -AppDir is accepted for compatibility and not used.
#>
param([string]$AppDir = "$env:ProgramFiles\GenealogyArchive")
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'service-config.ps1')
foreach ($name in 'GenealogyArchive-Web', 'GenealogyArchive-Worker') {
    $id = Get-ServiceId -Name $name
    if (Remove-GasService -ServiceId $id) { Write-Output "Removed the service $id (SCM)" }
}
Write-Output "Services removed. Configuration, logs, database and Storage Volumes were not touched."
