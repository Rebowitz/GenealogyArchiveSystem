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
$fullApp = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($AppDir)   # relative to this session's location
# D4-45 CP-01 (D4-43-IR-01): AppDir and DataDir are disjoint (native identity) before anything is admitted, created,
# stopped, removed, copied, granted or run. An overlapping layout would otherwise pass the application admission and
# later receive service modification rights through the data-directory grants.
Write-Output (Invoke-GasSeparationCheck -JavaExe $JavaExe -JarPath $JarPath -AppDir $fullApp -DataDir $full)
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
# D4-44 CP-01 (D4-43-IR-01): the application directory is admitted before ANY privileged use of it: before a
# directory is created, a service is stopped or removed, a file is copied or replaced, a permission is applied or a
# wrapper is run. Application code is trusted to SYSTEM, Administrators and TrustedInstaller only; the rule covers the
# existing chain from the drive root, AppDir itself and every existing entry below it (an existing wrapper included).
# An existing AppDir the rule refuses is refused here: it is neither re-owned nor repaired, and nothing is changed.
$appMissing = @()
for ($q = $fullApp; $q -and -not (Test-Path -LiteralPath $q); $q = [IO.Path]::GetDirectoryName($q)) { $appMissing = @($q) + $appMissing }
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath $JarPath -Path $fullApp -Mode application)
if ($PreflightOnly) {
    Write-Output "Supported DataDir: $full (would create: $(if ($missing) { $missing -join '; ' } else { 'nothing' }))"
    Write-Output "Supported AppDir: $fullApp (would create: $(if ($appMissing) { $appMissing -join '; ' } else { 'nothing' }))"
    return
}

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
# D4-44 CP-01: missing application directories are created with their protected descriptor from creation (AppDir:
# SYSTEM and Administrators full, both services read and execute; missing ancestors: the installer-shaped descriptor).
$appDirSddl = Get-GasApplicationDirectorySddl -WebSid $webSid -WorkerSid $workerSid
$appFileSddl = Get-GasApplicationFileSddl -WebSid $webSid -WorkerSid $workerSid
foreach ($q in $appMissing) {
    $sddl = New-GasInstallationDirectory -Path $q -Sddl $(if ($q -eq $fullApp) { $appDirSddl } else { $ancestorSddl })
    Write-Output "Created (installation-controlled) $q : $sddl"
}
$AppDir = $fullApp   # the admitted path is the path used from here on

# D4-44 CP-01: an existing installation's services are stopped and removed through the Service Control Manager before
# their files are replaced. No wrapper found in AppDir is ever executed by the installer.
foreach ($name in 'GenealogyArchive-Web', 'GenealogyArchive-Worker') {
    if (Remove-GasService -ServiceId (Get-ServiceId -Name $name)) { Write-Output "Removed the existing service $(Get-ServiceId -Name $name) (SCM)" }
}

# D4-44 CP-01: every application file is written with its protected descriptor from creation and verified natively and
# by digest (the WinSW bytes written are the bytes whose pinned digest was verified).
$winswBytes = [IO.File]::ReadAllBytes((Resolve-Path -LiteralPath $WinSWPath).ProviderPath)
$winswPin = (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'WinSW-x64.exe.sha256') -Raw).Trim()
$sha = [Security.Cryptography.SHA256]::Create()
try { $winswDigest = -join ($sha.ComputeHash($winswBytes) | ForEach-Object { $_.ToString('x2') }) } finally { $sha.Dispose() }
if ($winswDigest -ne $winswPin) { throw 'WinSW SHA-256 mismatch on the bytes read; refusing to install the service wrapper' }
Write-Output "Installed (protected) $AppDir\genealogy-archive.jar : $(Install-GasApplicationFile -Path "$AppDir\genealogy-archive.jar" -Bytes ([IO.File]::ReadAllBytes((Resolve-Path -LiteralPath $JarPath).ProviderPath)) -Sddl $appFileSddl)"
foreach ($name in 'GenealogyArchive-Web', 'GenealogyArchive-Worker') {
    $template = Get-Content -LiteralPath (Join-Path $PSScriptRoot "$name.xml") -Raw
    $content = ConvertTo-WinSWXml -Template $template -JavaExe $JavaExe -AppDir $AppDir -DataDir $DataDir
    Write-Output "Installed (protected) $AppDir\$name.exe : $(Install-GasApplicationFile -Path (Join-Path $AppDir "$name.exe") -Bytes $winswBytes -Sddl $appFileSddl)"
    Write-Output "Installed (protected) $AppDir\$name.xml : $(Install-GasApplicationFile -Path (Join-Path $AppDir "$name.xml") -Bytes ([Text.UTF8Encoding]::new($false).GetBytes($content)) -Sddl $appFileSddl)"
}
# D4-44 CP-01: the completed application tree is admitted again, natively, before any wrapper is run.
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath $JarPath -Path $AppDir -Mode application)

# Secrets folder: SYSTEM and Administrators only until the service accounts exist (below).
& icacls "$DataDir\secrets" /inheritance:r /grant:r "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-544:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not restrict permissions on $DataDir\secrets" }

if (-not (Test-Path "$DataDir\installation.yml")) {
    Copy-Item (Join-Path $PSScriptRoot '..\..\config\installation.example.yml') "$DataDir\installation.yml"
    Invoke-Icacls "$DataDir\installation.yml" /setowner "*$GasAdministratorsSid"   # inside the protected DataDir
    Write-Output "Created $DataDir\installation.yml from the example - edit it before starting services."
}

# D4-45 CP-01 (D4-43-IR-01): every grant is applied BEFORE any wrapper runs, by the deterministic ADR-0010 virtual-account
# SIDs (a service SID is derived from the service name; it does not need the service to exist). The final trust check
# below then sees the application tree exactly as the services will, and only after it holds is a wrapper executed.
# The grants go through the SID-based native API (Grant-GasSidAccess): icacls cannot resolve a virtual-account SID
# whose service is not registered yet.
$web = $webSid
$worker = $workerSid
Grant-GasSidAccess -Path $AppDir -Grant "${web}:RX:OICI", "${worker}:RX:OICI"
Grant-GasSidAccess -Path $DataDir -Grant "${web}:RX", "${worker}:RX"
Grant-GasSidAccess -Path "$DataDir\installation.yml" -Grant "${web}:R", "${worker}:R"
Grant-GasSidAccess -Path "$DataDir\logs" -Grant "${web}:M:OICI", "${worker}:M:OICI"
# D4-43 CP-01: logs\service is created with its own protected descriptor, so it no longer inherits the grant above; the
# WinSW wrappers run as the virtual accounts and write their logs here (the rights it had before CP-01, now explicit).
Grant-GasSidAccess -Path "$DataDir\logs\service" -Grant "${web}:M:OICI", "${worker}:M:OICI"
Grant-GasSidAccess -Path "$DataDir\secrets" -Grant "${web}:R:OICI", "${worker}:R:OICI"
Grant-GasSidAccess -Path "$DataDir\staging" -Replace -Grant 'S-1-5-18:F:OICI', 'S-1-5-32-544:F:OICI', "${web}:M:OICI", "${worker}:M:OICI"
Grant-GasSidAccess -Path "$DataDir\cache" -Grant "${worker}:M:OICI", "${web}:RX:OICI"
Grant-GasSidAccess -Path "$DataDir\tmp\web" -Replace -Grant 'S-1-5-18:F:OICI', 'S-1-5-32-544:F:OICI', "${web}:M:OICI"
Grant-GasSidAccess -Path "$DataDir\tmp\worker" -Replace -Grant 'S-1-5-18:F:OICI', 'S-1-5-32-544:F:OICI', "${worker}:M:OICI"

# D4-43 CP-01: admission of the completed tree under the services' principal model, before any service starts. This is
# the same native rule the services apply to their staging directory at run time.
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath "$AppDir\genealogy-archive.jar" -Path "$DataDir\staging" -Mode runtime)
# D4-44 CP-01: and the application tree as the services will use it (both services read and execute only).
# D4-45 CP-01: this is the FINAL application trust check: after all grants and installation changes, before any wrapper
# is executed (the application directory, its ancestors from the drive root and every executable and configuration file).
Write-Output (Invoke-GasChainCheck -JavaExe $JavaExe -JarPath "$AppDir\genealogy-archive.jar" -Path $AppDir -Mode application)

# Only now: each wrapper (written and verified in this run, re-verified here) registers its service; then the service
# SIDs are confirmed against the ADR-0010 derivation the grants used.
foreach ($name in 'GenealogyArchive-Web', 'GenealogyArchive-Worker') {
    $exe = Join-Path $AppDir "$name.exe"
    [void](Assert-GasApplicationFile -Path $exe -ExpectedSddl $appFileSddl -Sha256 $winswPin)   # the wrapper written above
    & $exe install
    if ($LASTEXITCODE -ne 0) { throw "WinSW install failed for $name ($LASTEXITCODE)" }
    $serviceId = Get-ServiceId -Name $name
    Set-VirtualServiceAccount -ServiceId $serviceId
}
$webObserved = Get-ServiceSid -ServiceId 'GenealogyArchiveWeb'
$workerObserved = Get-ServiceSid -ServiceId 'GenealogyArchiveWorker'
if ($webObserved -ne $webSid -or $workerObserved -ne $workerSid) { throw "Service SIDs differ from the ADR-0010 derivation ($webObserved, $workerObserved)" }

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
