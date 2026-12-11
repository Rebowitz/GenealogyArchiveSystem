<#
.SYNOPSIS
  Installs or updates the Genealogy Archive System as Windows services (web + worker) using WinSW v2.

.DESCRIPTION
  Run from an elevated PowerShell. WinSW is a small open-source service wrapper; download
  WinSW-x64.exe (v2.12.0) from https://github.com/winsw/winsw/releases once and pass its path.
  No Internet access is needed at runtime.

  Creates:
    -AppDir   (default C:\Program Files\GenealogyArchive)  application jar and service wrappers
    -DataDir  (default C:\ProgramData\GenealogyArchive)    installation.yml, logs, secrets\,
                                                           staging\, cache\, tmp\web, tmp\worker
  Each service runs under its own virtual service account (NT SERVICE\GenealogyArchiveWeb and
  NT SERVICE\GenealogyArchiveWorker; ADR-0010). Permissions are granted to those accounts by SID:
    secrets\  SYSTEM, Administrators: full; both services: read           (inheritance removed)
    staging\  SYSTEM, Administrators: full; both services: modify         (inheritance removed)
    cache\    worker: modify; web: read
    logs\     both services: modify;  tmp\<service>: that service only
  Archival Storage Volume roots are granted separately with grant-volume-access.ps1 (worker: modify;
  web: read with an explicit DENY of every write right). Never overwrites installation.yml.
  Services are installed but not started: configure, migrate, then start.

.EXAMPLE
  .\deploy\windows\install-services.ps1 -JarPath .\target\genealogy-archive.jar -WinSWPath C:\Downloads\WinSW-x64.exe
#>
param(
    [Parameter(Mandatory = $true)][string]$JarPath,
    [Parameter(Mandatory = $true)][string]$WinSWPath,
    [string]$AppDir = "$env:ProgramFiles\GenealogyArchive",
    [string]$DataDir = "$env:ProgramData\GenealogyArchive",
    [string]$JavaExe = "",
    [switch]$PreflightOnly   # D4-42 FC-04: only the supported-DataDir admission; changes nothing
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'service-config.ps1')

$principal = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw "Run this script from an elevated (Administrator) PowerShell."
}
if (-not $JavaExe) {
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")) { $JavaExe = "$env:JAVA_HOME\bin\java.exe" }
    else { $JavaExe = (Get-Command java.exe -ErrorAction Stop).Source }
}
foreach ($p in $JarPath, $WinSWPath, $JavaExe) { if (-not (Test-Path $p)) { throw "Not found: $p" } }
Assert-WinSWIntegrity -Path $WinSWPath

# D4-42 FC-04: supported DataDir admission (before anything is created). The installation-local data root must be on a
# local NTFS volume, every existing ancestor must be an ordinary directory (no reparse point) owned by SYSTEM,
# Administrators or TrustedInstaller, and an existing DataDir must be owned by one of them too. Anything else (for
# example a volume root owned by NETWORK SERVICE) is an unsupported placement: refused, nothing changed.
$trustedOwners = @('S-1-5-18', 'S-1-5-32-544', 'S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464')
$full = [IO.Path]::GetFullPath($DataDir)
$vol = Get-Volume -FilePath ([IO.Path]::GetPathRoot($full)) -ErrorAction Stop
if ($vol.FileSystem -ne 'NTFS' -or $vol.DriveType -ne 'Fixed') { throw "Unsupported DataDir: $full is not on a local fixed NTFS volume." }
$probe = $full
while ($probe) {
    if (Test-Path -LiteralPath $probe) {
        $item = Get-Item -LiteralPath $probe -Force
        if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Unsupported DataDir: $probe is a reparse point." }
        $owner = (Get-Acl -LiteralPath $probe).GetOwner([Security.Principal.SecurityIdentifier]).Value
        if ($trustedOwners -notcontains $owner) { throw "Unsupported DataDir: $probe is owned by $owner, not SYSTEM, Administrators or TrustedInstaller." }
    }
    $parent = [IO.Path]::GetDirectoryName($probe)
    if ($parent -eq $probe) { break }
    $probe = $parent
}

# D4-43 CP-01 (GAS-P4-026): the installation boundary. Objects are of three kinds and are treated differently:
#   NEW (missing now)          - created by this installer, owned by Administrators with a complete protected
#                                descriptor set atomically at creation, then verified natively;
#   EXISTING installation tree - DataDir and its fixed children from a previous installation: admitted only when the
#                                services' own rule accepts them as they are; never re-owned;
#   EXISTING ancestors         - shared or customer-controlled: observed only, never changed.
# An existing object the services would refuse (individual or other untrusted owner, a replacement right for an
# untrusted principal, a reparse point) is refused here, before anything is created. Changing its ownership is a
# separate owner-authorized remediation, not an installer action.
$children = @('logs', 'logs\service', 'secrets', 'staging', 'cache', 'tmp', 'tmp\web', 'tmp\worker')
$webSid = ConvertTo-GasServiceSid -Name 'GenealogyArchiveWeb'
$workerSid = ConvertTo-GasServiceSid -Name 'GenealogyArchiveWorker'
$missing = @()
for ($q = $full; $q -and -not (Test-Path -LiteralPath $q); $q = [IO.Path]::GetDirectoryName($q)) { $missing = @($q) + $missing }
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath $JarPath -Path $full -Mode existing)
if (Test-Path -LiteralPath $full) {
    foreach ($c in $children) {
        $p = Join-Path $full $c
        if (Test-Path -LiteralPath $p) { Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath $JarPath -Path $p -Mode existing) }
    }
}
if ($PreflightOnly) { Write-Output "Supported DataDir: $full (would create: $(if ($missing) { $missing -join '; ' } else { 'nothing' }))"; return }

# Missing ancestors of DataDir: the protected installer-shaped descriptor, both services may read (traverse and observe
# the chain at run time); nothing inherits from them. DataDir and its children: SYSTEM and Administrators only, the
# service accounts are granted narrow rights below.
$ancestorSddl = "O:BAG:SYD:P(A;;FA;;;SY)(A;;FA;;;BA)(A;;0x1200a9;;;$webSid)(A;;0x1200a9;;;$workerSid)"
$protectedSddl = 'O:BAG:SYD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)'
foreach ($q in $missing) {
    $sddl = New-GasInstallationDirectory -Path $q -Sddl $(if ($q -eq $full) { $protectedSddl } else { $ancestorSddl })
    Write-Output "Created (installation-controlled) $q : $sddl"
}
if ($missing -notcontains $full) {
    # Reinstall over an admitted installation tree: its owner is kept; its DACL is narrowed to SYSTEM and Administrators.
    & icacls $DataDir /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not protect $DataDir" }
}
foreach ($c in $children) {
    $p = Join-Path $full $c
    if (-not (Test-Path -LiteralPath $p)) {
        $sddl = New-GasInstallationDirectory -Path $p -Sddl $protectedSddl
        Write-Output "Created (installation-controlled) $p : $sddl"
    }
}
if (-not (Test-Path -LiteralPath $AppDir)) {
    New-Item -ItemType Directory -Force -Path $AppDir | Out-Null
    Invoke-Icacls $AppDir /setowner "*$GasAdministratorsSid"
}
Copy-Item -Force $JarPath "$AppDir\genealogy-archive.jar"

# Secrets folder: SYSTEM and Administrators only until the service accounts exist (below).
& icacls "$DataDir\secrets" /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not restrict permissions on $DataDir\secrets" }

if (-not (Test-Path "$DataDir\installation.yml")) {
    Copy-Item (Join-Path $PSScriptRoot '..\..\config\installation.example.yml') "$DataDir\installation.yml"
    Invoke-Icacls "$DataDir\installation.yml" /setowner "*$GasAdministratorsSid"   # inside the protected DataDir
    Write-Output "Created $DataDir\installation.yml from the example - edit it before starting services."
}

foreach ($name in 'GenealogyArchive-Web', 'GenealogyArchive-Worker') {
    $exe = Join-Path $AppDir "$name.exe"
    $xml = Join-Path $AppDir "$name.xml"
    if (Test-Path $exe) { & $exe stop 2>$null | Out-Null; & $exe uninstall 2>$null | Out-Null }
    Copy-Item -Force $WinSWPath $exe
    $template = Get-Content -LiteralPath (Join-Path $PSScriptRoot "$name.xml") -Raw
    $content = ConvertTo-WinSWXml -Template $template -JavaExe $JavaExe -AppDir $AppDir -DataDir $DataDir
    Set-Content -LiteralPath $xml -Value $content -Encoding UTF8
    & $exe install
    if ($LASTEXITCODE -ne 0) { throw "WinSW install failed for $name ($LASTEXITCODE)" }
    $serviceId = Get-ServiceId -Name $name
    Set-VirtualServiceAccount -ServiceId $serviceId
}

# Grant the installation-local directories to the virtual accounts, by SID.
$web = Get-ServiceSid -ServiceId 'GenealogyArchiveWeb'
$worker = Get-ServiceSid -ServiceId 'GenealogyArchiveWorker'
if ($web -ne $webSid -or $worker -ne $workerSid) { throw "Service SIDs differ from the ADR-0010 derivation ($web, $worker)" }
Invoke-Icacls $AppDir /grant "*${web}:(OI)(CI)RX" "*${worker}:(OI)(CI)RX"
Invoke-Icacls $DataDir /grant "*${web}:RX" "*${worker}:RX"
Invoke-Icacls "$DataDir\installation.yml" /grant "*${web}:R" "*${worker}:R"
Invoke-Icacls "$DataDir\logs" /grant "*${web}:(OI)(CI)M" "*${worker}:(OI)(CI)M"
# D4-43 CP-01: logs\service is created with its own protected descriptor, so it no longer inherits the grant above; the
# WinSW wrappers run as the virtual accounts and write their logs here (the rights it had before CP-01, now explicit).
Invoke-Icacls "$DataDir\logs\service" /grant "*${web}:(OI)(CI)M" "*${worker}:(OI)(CI)M"
Invoke-Icacls "$DataDir\secrets" /grant "*${web}:(OI)(CI)R" "*${worker}:(OI)(CI)R"
Invoke-Icacls "$DataDir\staging" /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" `
    "*${web}:(OI)(CI)M" "*${worker}:(OI)(CI)M"
Invoke-Icacls "$DataDir\cache" /grant "*${worker}:(OI)(CI)M" "*${web}:(OI)(CI)RX"
Invoke-Icacls "$DataDir\tmp\web" /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" "*${web}:(OI)(CI)M"
Invoke-Icacls "$DataDir\tmp\worker" /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" "*${worker}:(OI)(CI)M"

# D4-43 CP-01: admission of the completed tree under the services' principal model, before any service starts. This is
# the same native rule the services apply to their staging directory at run time.
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath "$AppDir\genealogy-archive.jar" -Path "$DataDir\staging" -Mode runtime)

Write-Output @"

Installed. Next steps:
  1. Edit $DataDir\installation.yml (database, storageRoots, logging.directory: $DataDir\logs,
     files.stagingDirectory: $DataDir\staging, files.cacheDirectory: $DataDir\cache).
  2. Put the database password (one line) in $DataDir\secrets\db-password
     and set database.passwordFile to that path.
  3. Validate and migrate:
       & '$JavaExe' -jar '$AppDir\genealogy-archive.jar' check-config --config='$DataDir\installation.yml'
       & '$JavaExe' -jar '$AppDir\genealogy-archive.jar' migrate --config='$DataDir\installation.yml'
  4. For each archival Storage Volume root (after register-volume):
       .\deploy\windows\grant-volume-access.ps1 -VolumeRoot 'D:\Archive\Primary'
     then init-volume and set-ingestion-volume.
  5. Start:
       Start-Service GenealogyArchiveWeb, GenealogyArchiveWorker
"@
