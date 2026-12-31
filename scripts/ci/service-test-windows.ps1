# CI only: installs the real Windows services with deploy\windows\install-services.ps1 (WinSW v2),
# runs the web application and worker as Windows services, checks readiness, stops them through
# the Service Control Manager and verifies a graceful stop from the application logs. Phase 2: checks
# that each service runs as its own virtual service account, grants the volume with
# grant-volume-access.ps1, proves from inside the web service that it cannot write archival originals,
# uploads a file through the browser API, waits for the worker service to archive it and downloads
# it byte for byte. Uninstalls.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\..')

foreach ($v in 'JAVA_HOME', 'GAS_PG_BIN', 'GAS_PG_PORT', 'GAS_TEST_DB_USER', 'GAS_TEST_DB_PASSWORD') {
    if (-not [Environment]::GetEnvironmentVariable($v)) { throw "Missing environment variable $v" }
}
$Port = 18082
$AppDir = Join-Path $env:RUNNER_TEMP 'Genealogy & Family App'
$DataDir = Join-Path $env:RUNNER_TEMP 'Genealogy & Family Data'
$Java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$WinSW = Join-Path $env:RUNNER_TEMP 'WinSW-x64.exe'

function Fail([string]$Message) {
    Write-Host "::error::Windows service test: $Message"
    Get-ChildItem "$DataDir\logs" -Recurse -File -ErrorAction SilentlyContinue | ForEach-Object {
        Write-Host "----- $($_.FullName)"; Get-Content $_.FullName -Tail 40
    }
    exit 1
}

Invoke-WebRequest -Uri 'https://github.com/winsw/winsw/releases/download/v2.12.0/WinSW-x64.exe' -OutFile $WinSW -UseBasicParsing

$env:PGPASSWORD = $env:GAS_TEST_DB_PASSWORD
& "$env:GAS_PG_BIN\psql.exe" -h localhost -p $env:GAS_PG_PORT -U $env:GAS_TEST_DB_USER -d postgres -v ON_ERROR_STOP=1 `
    -c "CREATE ROLE gas_test_service_former LOGIN PASSWORD '$($env:GAS_TEST_DB_PASSWORD)'" `
    -c "CREATE DATABASE gas_test_service OWNER gas_test_service_former ENCODING 'UTF8' TEMPLATE template0"
if ($LASTEXITCODE -ne 0) { Fail "could not create service test database" }

& .\deploy\windows\install-services.ps1 -JarPath target\genealogy-archive.jar -WinSWPath $WinSW `
    -AppDir $AppDir -DataDir $DataDir -JavaExe $Java

$Volume = Join-Path $env:RUNNER_TEMP 'GenealogyArchiveVolumes\primary'
New-Item -ItemType Directory -Force -Path $Volume | Out-Null
Set-Content -Path "$DataDir\secrets\db-password" -Value $env:GAS_TEST_DB_PASSWORD -NoNewline -Encoding utf8
@"
database:
  url: 'jdbc:postgresql://localhost:$($env:GAS_PG_PORT)/gas_test_service'
  username: 'gas_test_service_former'
  passwordFile: '$DataDir\secrets\db-password'
server:
  bindAddress: 127.0.0.1
  port: $Port
logging:
  format: json
  directory: '$DataDir\logs'
storageRoots:
  '0192f0c4-1111-7000-8000-000000000001': '$Volume'
"@ | Set-Content -Path "$DataDir\installation.yml" -Encoding utf8

& $Java -jar "$AppDir\genealogy-archive.jar" check-config "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "check-config" }
& $Java -jar "$AppDir\genealogy-archive.jar" migrate "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "migrate" }
# Phase 1: the archive is created explicitly (never as a migration side effect); the worker and
# readiness require it. The administrator password is passed through the environment, never argv.
& $Java -jar "$AppDir\genealogy-archive.jar" init-archive "--name=Service Test Archive" "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "init-archive" }
$SvcAdminPw = 'svc-' + (-join ((1..24) | ForEach-Object { '{0:x}' -f (Get-Random -Maximum 16) }))
$env:GAS_NEW_ADMIN_PASSWORD = $SvcAdminPw
& $Java -jar "$AppDir\genealogy-archive.jar" create-admin "--username=service-admin" "--config=$DataDir\installation.yml"
$createAdminExit = $LASTEXITCODE
Remove-Item Env:GAS_NEW_ADMIN_PASSWORD
if ($createAdminExit -ne 0) { Fail "create-admin" }

# Phase 2 (ADR-0010): virtual service accounts; the volume is granted by SID.
foreach ($id in 'GenealogyArchiveWeb', 'GenealogyArchiveWorker') {
    $startName = (Get-CimInstance Win32_Service -Filter "Name='$id'").StartName
    if ($startName -ne "NT SERVICE\$id") { Fail "$id runs as '$startName', expected NT SERVICE\$id" }
}
Write-Output "ok: each service runs as its own virtual service account"
$registered = & $Java -jar "$AppDir\genealogy-archive.jar" register-volume '--name=Primary' '--purpose=primary' "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "register-volume" }
$VolumeId = ($registered | Select-String -Pattern 'Volume ID\s*:\s*([0-9a-f-]{36})').Matches[0].Groups[1].Value
(Get-Content "$DataDir\installation.yml" -Raw).Replace('0192f0c4-1111-7000-8000-000000000001', $VolumeId) + @"
files:
  stagingDirectory: '$DataDir\staging'
  cacheDirectory: '$DataDir\cache'
"@ | Set-Content -Path "$DataDir\installation.yml" -Encoding utf8
& .\deploy\windows\grant-volume-access.ps1 -VolumeRoot $Volume
& $Java -jar "$AppDir\genealogy-archive.jar" init-volume "--volume-id=$VolumeId" "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "init-volume" }
Write-Output "Volume permissions after grant-volume-access.ps1 and init-volume:"
& icacls $Volume
& icacls (Join-Path $Volume '.genealogy-archive-volume')
& $Java -jar "$AppDir\genealogy-archive.jar" set-ingestion-volume "--volume-id=$VolumeId" "--config=$DataDir\installation.yml"
if ($LASTEXITCODE -ne 0) { Fail "set-ingestion-volume" }

Start-Service GenealogyArchiveWeb
$ready = $false
for ($i = 0; $i -lt 120; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/actuator/health/readiness" -UseBasicParsing -TimeoutSec 5
        if ($r.StatusCode -eq 200) { $ready = $true; break }
    } catch { }
    if ((Get-Service GenealogyArchiveWeb).Status -eq 'Stopped') { Fail "web service stopped during startup" }
    Start-Sleep -Seconds 1
}
if (-not $ready) { Fail "web service not ready" }
Stop-Service GenealogyArchiveWeb
if ((Get-Service GenealogyArchiveWeb).Status -ne 'Stopped') { Fail "web service did not stop" }
Start-Sleep -Seconds 2
if (-not (Select-String -Path "$DataDir\logs\genealogy-archive-web.log" -Pattern 'graceful shutdown' -Quiet)) {
    Fail "web service stop was not graceful (no graceful shutdown logged)"
}
Write-Output "ok: Windows web service started, ready, stopped gracefully"

Start-Service GenealogyArchiveWorker
Start-Sleep -Seconds 10
if ((Get-Service GenealogyArchiveWorker).Status -ne 'Running') { Fail "worker service not running" }
Stop-Service GenealogyArchiveWorker
Start-Sleep -Seconds 2
if (-not (Select-String -Path "$DataDir\logs\genealogy-archive-worker.log" -Pattern 'Worker stopped' -Quiet)) {
    Fail "worker stop was not graceful"
}
if (-not (Select-String -Path "$DataDir\logs\genealogy-archive-worker.log" -Pattern 'started for archive' -Quiet)) {
    Fail "worker did not start for the archive"
}
if (Select-String -Path "$DataDir\logs\*.log" -SimpleMatch -Pattern $SvcAdminPw -Quiet) { Fail "administrator password found in service logs" }
Write-Output "ok: Windows worker service started and stopped gracefully"

# ---- Phase 2 under the real services -------------------------------------------------------------
Start-Service GenealogyArchiveWorker, GenealogyArchiveWeb
$ready = $false
for ($i = 0; $i -lt 120; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/actuator/health/readiness" -UseBasicParsing -TimeoutSec 5
        if ($r.StatusCode -eq 200) { $ready = $true; break }
    } catch { }
    Start-Sleep -Seconds 1
}
if (-not $ready) { Fail "web service not ready for Phase 2 checks" }
function Connect-Browser {
$login = Invoke-WebRequest -Uri "$base/login" -UseBasicParsing -SessionVariable session
$t = [regex]::Match($login.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$signIn = Invoke-WebRequest -Uri "$base/login" -Method Post -WebSession $session -UseBasicParsing `
    -Body @{ _csrf = $t; username = 'service-admin'; password = $SvcAdminPw } -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
if (-not $signIn.Headers.Location -or [string]$signIn.Headers.Location -match 'error') { Fail "sign-in failed" }
    $script:browser = $session
}
$base = "http://127.0.0.1:$Port"
Connect-Browser
$ops = (Invoke-WebRequest -Uri "$base/operations" -WebSession $browser -UseBasicParsing).Content
if ($ops -notmatch 'Web service write access to archival originals: denied') {
    [regex]::Matches($ops, '<li>[^<]*</li>') | Select-Object -First 5 | ForEach-Object { Write-Output $_.Value }
    Fail "web service could write (or could not confirm) archival originals"
}
Write-Output "ok: web service account is denied write access to the archival volume (requirement 5)"
$page = Invoke-WebRequest -Uri "$base/files/upload" -WebSession $browser -UseBasicParsing
if ($page.Content -notmatch 'Uploads are stored on volume') {
    $why = [regex]::Match($page.Content, '<section class="status problem">\s*<p>([^<]*)</p>').Groups[1].Value
    & icacls "$DataDir\staging"
    & icacls $Volume
    & icacls (Join-Path $Volume '.genealogy-archive-volume')
    & icacls (Split-Path $Volume -Parent)
    Fail "uploads are not ready under the service accounts: $why"
}
function Submit-NewFile {
    # Uploads a new file and downloads what the worker archived.
$t = [regex]::Match($page.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$b = Invoke-WebRequest -Uri "$base/files/batches" -Method Post -WebSession $browser -UseBasicParsing -Body @{ _csrf = $t } `
    -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
$batch = [regex]::Match([string]$b.Headers.Location, '/files/batches/([0-9a-f-]{36})').Groups[1].Value
if (-not $batch) { Fail "no upload batch (HTTP $($b.StatusCode), redirect: $($b.Headers.Location))" }
$bytes = New-Object byte[] 2097155
[Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[IO.File]::WriteAllBytes($scan, $bytes)
$put = Invoke-WebRequest -Uri "$base/files/batches/$batch/items/svc-1" -Method Put -WebSession $browser -UseBasicParsing `
    -InFile $scan -ContentType 'application/octet-stream' -SkipHttpErrorCheck -Headers @{ 'X-CSRF-TOKEN' = $t; 'X-File-Name' = 'service%20scan.tif' }
$op = [regex]::Match($put.Content, '"operationId":"([0-9a-f-]{36})"').Groups[1].Value
if (-not $op) { Fail "upload not accepted: HTTP $($put.StatusCode) $($put.Content)" }
$fileId = $null
$st = ''
for ($i = 0; $i -lt 60; $i++) {
    $st = (Invoke-WebRequest -Uri "$base/files/operations/$op/status" -WebSession $browser -UseBasicParsing).Content
    if ($st -match '"archived":true') { $fileId = [regex]::Match($st, '"fileId":"([0-9a-f-]{36})"').Groups[1].Value; break }
    Start-Sleep -Seconds 1
}
if (-not $fileId) { Fail "upload not archived by the worker service (last status: $st)" }
Invoke-WebRequest -Uri "$base/files/$fileId/download" -WebSession $browser -UseBasicParsing -OutFile $down
if ((Get-FileHash $scan).Hash -ne (Get-FileHash $down).Hash) { Fail "downloaded original differs" }
    $script:fileId = $fileId
}
$scan = Join-Path $env:RUNNER_TEMP 'gas-svc-scan.bin'
$down = Join-Path $env:RUNNER_TEMP 'gas-svc-down.bin'
Submit-NewFile
$FirstFileId = $fileId
$first = Join-Path $env:RUNNER_TEMP 'gas-svc-first.bin'
Copy-Item $scan $first
$stored = Get-ChildItem "$Volume\originals" -Recurse -File | Select-Object -First 1
if (-not $stored.IsReadOnly) { Fail "stored original is not read-only" }
Write-Output "ok: browser upload archived by the worker service, protected and downloaded byte for byte"
Stop-Service GenealogyArchiveWeb, GenealogyArchiveWorker

# ---- Gate C increment C13: candidate host actions of offline maintenance (development only) -----
# A test resource, used here only because this machine is disposable. No maintenance runs, and nothing is installed by it.
$HostScript = 'src\test\resources\deployment\maintenance-host.ps1'
$FenceDir = Join-Path $env:ProgramData 'GenealogyArchiveFence'
$Fence = Join-Path $FenceDir 'installation.fence'
$App = "$AppDir\genealogy-archive.jar"
function Start-Probe([string]$Mode) {
    # Takes the fence under the product's own protection rule, and lets go by ending.
    $i = [Diagnostics.ProcessStartInfo]::new($Java)
    foreach ($a in '-cp', 'target\classes;target\test-classes', 'org.genealogyarchive.platform.installation.FenceProbe', $Fence, $Mode) { $i.ArgumentList.Add($a) }
    $i.WorkingDirectory = (Get-Location).Path
    $i.RedirectStandardInput = $true
    $i.RedirectStandardOutput = $true
    $i.UseShellExecute = $false
    $process = [Diagnostics.Process]::Start($i)
    return @{ Process = $process; Answer = $process.StandardOutput.ReadLine() }
}
function Stop-Probe($Probe) { $Probe.Process.StandardInput.Close(); $Probe.Process.WaitForExit() }
function Assert-Probe([string]$Mode, [string]$Expected) {
    $probe = Start-Probe $Mode
    Stop-Probe $probe
    if (-not "$($probe.Answer)".StartsWith($Expected)) { Fail "fence probe $Mode answered '$($probe.Answer)', expected $Expected" }
}
function Assert-Refused([scriptblock]$Action, [string]$What) {
    try { & $Action | Out-Null } catch { return }
    Fail "$What was not refused"
}
Set-Service GenealogyArchiveWorker -StartupType Manual
& $HostScript -Action ProvisionFence -AppDir $AppDir
$id = & fsutil file queryfileid $Fence
& $HostScript -Action ProvisionFence -AppDir $AppDir
if ("$(& fsutil file queryfileid $Fence)" -ne "$id") { Fail 'the fence was replaced' }
Assert-Probe EXCLUSIVE 'HELD without a problem'
Assert-Probe SHARED 'HELD without a problem'
$producer = Start-Probe SHARED
if (-not "$($producer.Answer)".StartsWith('HELD')) { Fail "a producer could not hold the fence: $($producer.Answer)" }
Assert-Probe EXCLUSIVE 'REFUSED'
Stop-Probe $producer
& icacls $Fence /grant '*S-1-5-32-545:(M)' | Out-Null
Assert-Probe EXCLUSIVE 'REFUSED'
& icacls $Fence /remove:g '*S-1-5-32-545' | Out-Null
Assert-Probe EXCLUSIVE 'HELD without a problem'
Write-Output "ok: the provisioned fence is protected, and a producer's hold excludes maintenance"

Start-Service GenealogyArchiveWorker, GenealogyArchiveWeb
& $HostScript -Action Freeze -AppDir $AppDir
& $HostScript -Action Freeze -AppDir $AppDir
foreach ($name in 'GenealogyArchiveWeb', 'GenealogyArchiveWorker') {
    Assert-Refused { Start-Service $name -ErrorAction Stop } "starting $name while frozen"
    if ((Get-Service $name).Status -ne 'Stopped') { Fail "$name runs while frozen" }
}
& $Java -jar $App check-config "--config=$DataDir\installation.yml" 2>$null | Out-Null
if ($LASTEXITCODE -eq 0) { Fail 'the application runs while frozen' }
& $HostScript -Action Unfreeze -AppDir $AppDir
if ((& $HostScript -Action Unfreeze -AppDir $AppDir) -ne 'not frozen') { Fail 'repeated unfreeze' }
if ((Get-CimInstance Win32_Service -Filter "Name='GenealogyArchiveWeb'").StartMode -ne 'Auto') { Fail 'web is not started automatically as before' }
if ((Get-CimInstance Win32_Service -Filter "Name='GenealogyArchiveWorker'").StartMode -ne 'Manual') { Fail 'worker does not have its former start mode' }
Start-Service GenealogyArchiveWorker
Start-Sleep -Seconds 5
if ((Get-Service GenealogyArchiveWorker).Status -ne 'Running') { Fail 'worker does not start after unfreeze' }
Stop-Service GenealogyArchiveWorker
# A command that still runs from the application keeps the freeze from succeeding.
$busy = [IO.File]::Open($App, 'Open', 'Read', 'Read')
Assert-Refused { & $HostScript -Action Freeze -AppDir $AppDir } 'freezing an application that is in use'
$busy.Close()
& $HostScript -Action Unfreeze -AppDir $AppDir
Remove-Item -Recurse -Force $FenceDir
Write-Output 'ok: freeze keeps services and commands from starting until unfreeze restores them'

# ---- Gate C increment C14: the integrated candidate on this disposable machine (development only) -----
# The archive that the ordinary services above made and filled is taken over by the candidate's offline maintenance and then used
# by services of the same definitions. They are installed anew below Program Files and ProgramData, because the runner's temporary
# directory is not protected against other accounts, which the candidate rightly refuses.
& .\deploy\windows\uninstall-services.ps1 -AppDir $AppDir
$AppDir = Join-Path $env:ProgramFiles 'Genealogy & Family Candidate'
$OldData = $DataDir
$DataDir = Join-Path $env:ProgramData 'Genealogy & Family Candidate'
$Admin = Join-Path $env:ProgramData 'GasCandidateMaintenance'
$App = "$AppDir\genealogy-archive.jar"
$Config = "$DataDir\installation.yml"
$Services = 'GenealogyArchiveWeb', 'GenealogyArchiveWorker'
& .\deploy\windows\install-services.ps1 -JarPath target\genealogy-archive.jar -WinSWPath $WinSW -AppDir $AppDir -DataDir $DataDir -JavaExe $Java
# Only the archive's data goes along; staging and cache have been emptied by the completed work.
(Get-Content "$OldData\installation.yml" -Raw).Replace($OldData, $DataDir) | Set-Content -Path $Config -Encoding utf8
Set-Content -Path "$DataDir\secrets\db-password" -Value $env:GAS_TEST_DB_PASSWORD -NoNewline -Encoding utf8

function Invoke-Checked([string]$Exe) {
    & $Exe @args | Out-Null
    if ($LASTEXITCODE -ne 0) { Fail "$Exe failed ($LASTEXITCODE)" }
}
function Invoke-Sql {
    $answer = & "$env:GAS_PG_BIN\psql.exe" -h localhost -p $env:GAS_PG_PORT -U $env:GAS_TEST_DB_USER -d gas_test_service -v ON_ERROR_STOP=1 -qtA @args
    if ($LASTEXITCODE -ne 0) { Fail 'psql failed' }
    return "$answer"
}
$Sids = $Services | ForEach-Object { ([Security.Principal.NTAccount]"NT SERVICE\$_").Translate([Security.Principal.SecurityIdentifier]).Value }
# What the ordinary installer leaves open to the installing account is closed: an activation requirement of its own.
New-Item -ItemType Directory -Force -Path $Admin | Out-Null
Invoke-Checked icacls $Admin /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F'
Invoke-Checked icacls $AppDir /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' "*$($Sids[0]):(OI)(CI)RX" "*$($Sids[1]):(OI)(CI)RX"
Invoke-Checked icacls "$AppDir\*" /reset /T
Invoke-Checked icacls $DataDir /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' "*$($Sids[0]):RX" "*$($Sids[1]):RX"
$candidate = "$Admin\candidate.jar"
& $Java -cp 'target\classes;target\test-classes' org.genealogyarchive.candidate.CandidatePackage target\genealogy-archive.jar target\test-classes $candidate
if ($LASTEXITCODE -ne 0) { Fail 'candidate package' }
$token = "gas-disposable-fixture:$([guid]::NewGuid())"
Invoke-Sql -c "COMMENT ON DATABASE gas_test_service IS '$token'" | Out-Null
$archive = Invoke-Sql -c 'SELECT archive_id FROM gas.archive_instance'
Invoke-Sql -1 -c "SET gas_provision.admin = 'gas_test_service_admin'; SET gas_provision.runtime = 'gas_test_service_runtime'; SET gas_provision.former = 'gas_test_service_former'" `
    -f 'src\test\resources\deployment\provision-existing.sql' | Out-Null
foreach ($role in 'admin', 'runtime') {
    $secret = -join ((1..48) | ForEach-Object { '{0:x}' -f (Get-Random -Maximum 16) })
    Set-Content -Path "$Admin\$role-password" -Value $secret -NoNewline -Encoding ascii
    Invoke-Sql -c "ALTER ROLE gas_test_service_$role PASSWORD '$secret'" | Out-Null
    Invoke-Sql -c "COMMENT ON ROLE gas_test_service_$role IS '$token'" | Out-Null
}
& "$env:GAS_PG_BIN\pg_dump.exe" -h localhost -p $env:GAS_PG_PORT -U $env:GAS_TEST_DB_USER -Fc -f "$Admin\backup" gas_test_service
if ($LASTEXITCODE -ne 0) { Fail 'pg_dump' }
& $HostScript -Action ProvisionFence -AppDir $AppDir
[IO.File]::WriteAllText("$DataDir\candidate.properties", "installation.id=ci-disposable-windows`nfence=$Fence`n")
[IO.File]::WriteAllText("$Admin\maintenance.properties", @"
admin.role=gas_test_service_admin
admin.passwordFile=$Admin\admin-password
runtime.role=gas_test_service_runtime
runtime.passwordFile=$Admin\runtime-password
service.passwordFile=$DataDir\secrets\db-password
application=$App
target=$candidate
checkpoint=$Admin\backup
exclusion.statement=CI machine: nothing else was ever connected to this database or storage
"@)
Invoke-Checked icacls "$DataDir\candidate.properties" /grant "*$($Sids[0]):R" "*$($Sids[1]):R"
foreach ($d in $Admin, $AppDir) { Invoke-Checked icacls $d /setowner '*S-1-5-32-544' /T }
foreach ($f in $DataDir, $Config, "$DataDir\candidate.properties", "$DataDir\secrets", "$DataDir\secrets\db-password") { Invoke-Checked icacls $f /setowner '*S-1-5-32-544' }

function Invoke-Maintenance {
    $said = & $Java -jar $candidate maintain "--config=$Config" "--admin=$Admin" "--host-script=$((Resolve-Path $HostScript).Path)" @args 2>&1
    return @{ Code = $LASTEXITCODE; Said = ($said | Out-String) }
}
function Assert-Maintained { $m = Invoke-Maintenance @args; if ($m.Code -ne 0) { Fail "maintenance $args`: $($m.Said)" } }
function Assert-MaintenanceRefused([string]$Expected) {
    $m = Invoke-Maintenance @args
    if ($m.Code -eq 0 -or -not $m.Said.Contains($Expected)) { Fail "expected the refusal '$Expected' of $args, got ($($m.Code)): $($m.Said)" }
}
function Set-Mark([string]$Directory) {
    [IO.File]::WriteAllText("$Directory.gas-disposable-fixture", $token)
    Invoke-Checked icacls "$Directory.gas-disposable-fixture" /grant "*$($Sids[0]):R" "*$($Sids[1]):R"
}
# Provisioning leaves the runtime role closed, so that it stays closed shows nothing. Every ALTER ROLE writes its row again.
function Get-RuntimeRole { Invoke-Sql -c "SELECT rolcanlogin, xmin FROM pg_authid WHERE rolname = 'gas_test_service_runtime'" }
$roleBefore = Get-RuntimeRole
if (-not $roleBefore) { Fail 'the runtime role is not there' }
function Assert-Untouched([string]$What) { # nothing was frozen, noted or closed by the refused attempt
    if (-not (Test-Path -LiteralPath $App) -or (Test-Path "$Admin\attempts") -or (Test-Path "$DataDir\maintenance-exit") `
            -or (Test-Path "$FenceDir\maintenance-services") -or (Get-RuntimeRole) -ne $roleBefore) { Fail "touched although refused: $What" }
}
$marked = $Admin, $DataDir, $FenceDir, $AppDir, "$DataDir\secrets", "$DataDir\staging", "$DataDir\cache"
foreach ($d in $marked) { Set-Mark $d }
Assert-MaintenanceRefused 'is not disposable test storage' '--request=transition' "--archive=$archive"
Assert-Untouched 'storage'
Set-Mark $Volume
# 100-02: each other target of a disposable installation that belongs to something else.
foreach ($d in $marked) {
    Remove-Item -LiteralPath "$d.gas-disposable-fixture"
    Assert-MaintenanceRefused 'is not disposable test storage' '--request=transition' "--archive=$archive"
    Assert-Untouched $d
    Set-Mark $d
}
Invoke-Sql -c 'COMMENT ON ROLE gas_test_service_runtime IS NULL' | Out-Null
Assert-MaintenanceRefused 'is not a disposable test role' '--request=transition' "--archive=$archive"
Assert-Untouched 'the runtime role'
Invoke-Sql -c "COMMENT ON ROLE gas_test_service_runtime IS '$token'" | Out-Null
$wrapper = "$AppDir\GenealogyArchive-Worker.xml"
$xml = [IO.File]::ReadAllText($wrapper)
[IO.File]::WriteAllText($wrapper, $xml.Replace('\installation.yml"', '\another.yml"'))
if ([IO.File]::ReadAllText($wrapper) -eq $xml) { Fail 'the wrapper does not name the configuration as expected' }
Assert-MaintenanceRefused 'GenealogyArchiveWorker does not run' '--request=transition' "--archive=$archive"
Assert-Untouched 'a service of another installation'
[IO.File]::WriteAllText($wrapper, $xml)
# 100-03: the tool that runs is not the package that is to be installed.
$settings = [IO.File]::ReadAllText("$Admin\maintenance.properties")
[IO.File]::WriteAllBytes("$Admin\other.jar", [byte[]]([IO.File]::ReadAllBytes($candidate) + [byte]120))
Invoke-Checked icacls "$Admin\other.jar" /setowner '*S-1-5-32-544'
[IO.File]::WriteAllText("$Admin\maintenance.properties", $settings.Replace("target=$candidate", "target=$Admin\other.jar"))
Assert-MaintenanceRefused 'maintained only by the package it is maintained to' '--request=transition' "--archive=$archive"
Assert-Untouched 'another target'
# Assignment 102: a file beside the application that the services do not start, missing and then there.
$other = "$AppDir\other.jar"
[IO.File]::WriteAllText("$Admin\maintenance.properties", $settings.Replace("application=$App", "application=$other"))
Assert-MaintenanceRefused 'not what the installed services run' '--request=transition' "--archive=$archive"
Assert-Untouched 'a missing file beside the application'
Copy-Item -LiteralPath $App -Destination $other
Invoke-Checked icacls $other /setowner '*S-1-5-32-544'
$before = (Get-FileHash -LiteralPath $App).Hash
Assert-MaintenanceRefused 'not what the installed services run' '--request=transition' "--archive=$archive"
Assert-Untouched 'a file beside the application'
function Assert-HostRefused([string]$Expected, [scriptblock]$Action) {
    $said = ''
    try { & $Action | Out-Null } catch { $said = "$_" }
    if (-not $said.Contains($Expected)) { Fail "expected the host's refusal '$Expected', got '$said'" }
}
foreach ($step in 'ObserveTargets', 'Freeze') {
    Assert-HostRefused "is not the one of this host's services" { & $HostScript -Action $step -AppDir $AppDir -Application $other -Config $Config -FenceDir $FenceDir }
    Assert-Untouched "the host's $step for another file"
}
& $HostScript -Action ObserveTargets -AppDir $AppDir -Application $App -Config $Config -FenceDir $FenceDir
foreach ($f in $App, $other) { if ((Get-FileHash -LiteralPath $f).Hash -ne $before) { Fail "$f was changed" } }
Remove-Item -LiteralPath $other
[IO.File]::WriteAllText("$Admin\maintenance.properties", $settings)
# A wrapper that names the application, but runs another file: an earlier -jar, and arguments used only when the service starts.
foreach ($changed in $xml.Replace(' -jar "', ' -jar "C:\other.jar" -jar "'), $xml.Replace('</arguments>', '</arguments><startarguments>-jar "C:\other.jar"</startarguments>')) {
    if ($changed -eq $xml) { Fail 'the wrapper is not written as expected' }
    [IO.File]::WriteAllText($wrapper, $changed)
    Assert-MaintenanceRefused 'GenealogyArchiveWorker does not run' '--request=transition' "--archive=$archive"
    Assert-Untouched 'a service that runs something else'
}
[IO.File]::WriteAllText($wrapper, $xml)
# A path through a junction and back again.
$elsewhere = Join-Path $env:ProgramData 'GasElsewhere'
New-Item -ItemType Directory -Force -Path "$elsewhere\deep" | Out-Null
New-Item -ItemType Junction -Path "$DataDir\way" -Target "$elsewhere\deep" | Out-Null
foreach ($path in "$DataDir\way\..\secrets\db-password", "$DataDir\secrets\..\secrets\db-password") {
    [IO.File]::WriteAllText("$Admin\maintenance.properties", $settings.Replace("service.passwordFile=$DataDir\secrets\db-password", "service.passwordFile=$path"))
    Assert-MaintenanceRefused 'is not a canonical absolute path' '--request=transition' "--archive=$archive"
    Assert-Untouched 'a path with a way back'
}
[IO.Directory]::Delete("$DataDir\way") # the junction only
Remove-Item -Recurse -Force $elsewhere
[IO.File]::WriteAllText("$Admin\maintenance.properties", $settings)
Write-Output "ok: targets that are not this disposable installation's are refused before anything is changed"
# A process that still uses the application keeps maintenance out, and the installation closed.
$busy = [IO.File]::Open($App, 'Open', 'Read', 'Read')
Assert-MaintenanceRefused 'the application is still in use' '--request=transition' "--archive=$archive"
$busy.Close()
if (Invoke-Sql -c "SELECT to_regclass('gas.installation_state')") { Fail 'migrated although the application was in use' }
Assert-Refused { Start-Service GenealogyArchiveWeb -ErrorAction Stop } 'starting web during interrupted maintenance'
Assert-Maintained '--request=transition' "--archive=$archive"
if ((Get-FileHash -LiteralPath $App).Hash -ne (Get-FileHash -LiteralPath $candidate).Hash) { Fail 'the candidate is not the installed application' }
Assert-MaintenanceRefused 'REFUSED' '--request=transition' "--archive=$archive"
Assert-Maintained '--request=maintain'
Write-Output "ok: candidate maintenance took the installation over with the installed host's real fence, services and files"

function Wait-Ready {
    for ($i = 0; $i -lt 120; $i++) {
        try { if ((Invoke-WebRequest -Uri "$base/actuator/health/readiness" -UseBasicParsing -TimeoutSec 5).StatusCode -eq 200) { return } } catch { }
        Start-Sleep -Seconds 1
    }
    Fail 'candidate web service not admitted'
}
Start-Service GenealogyArchiveWorker, GenealogyArchiveWeb
Wait-Ready
$roles = Invoke-Sql -c "SELECT DISTINCT usename FROM pg_stat_activity WHERE datname = 'gas_test_service' AND pid <> pg_backend_pid()"
if ($roles -ne 'gas_test_service_runtime') { Fail "the candidate services connect as '$roles'" }
Connect-Browser
$page = Invoke-WebRequest -Uri "$base/files/upload" -WebSession $browser -UseBasicParsing
Submit-NewFile
Invoke-WebRequest -Uri "$base/files/$FirstFileId/download" -WebSession $browser -UseBasicParsing -OutFile $down
if ((Get-FileHash $first).Hash -ne (Get-FileHash $down).Hash) { Fail 'the original of before the transition differs' }
if ((Invoke-Sql -c 'SELECT count(*) FROM gas.file_operation WHERE effect_interval_id IS NOT NULL') -ne '0') { Fail 'ownership was left behind' }
Write-Output "ok: the candidate's installed services are admitted, archive under ownership and serve what was there before"

# Running services are stopped by the freeze; they come back only when somebody starts them.
Assert-Maintained '--request=maintain'
if ((Get-Service GenealogyArchiveWeb).Status -ne 'Stopped') { Fail 'web runs after maintenance without being started' }
Invoke-Sql -c "UPDATE gas.installation_state SET host_id = 'another-host'" | Out-Null
try { Start-Service GenealogyArchiveWorker -ErrorAction Stop } catch { }
# Counted: with several files, a quiet search answers once for each of them, and any two answers count as true.
$refusals = @()
for ($i = 0; $i -lt 60 -and $refusals.Count -eq 0; $i++) {
    Start-Sleep -Seconds 1
    $refusals = @(Get-ChildItem "$DataDir\logs" -Recurse -File | Select-String -Pattern 'REFUSED: Not admitted: .*HOST_BINDING')
}
if ($refusals.Count -eq 0) { Fail 'the binding refusal is not in the service log' }
Start-Sleep -Seconds 10 # the service is started again only 30 seconds after it failed
if (Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" | Where-Object { $_.CommandLine -match 'genealogy-archive\.jar"? worker' }) {
    Fail "a worker of another host's installation keeps running"
}
if (Invoke-Sql -c "SELECT pid FROM pg_stat_activity WHERE datname = 'gas_test_service' AND application_name LIKE 'genealogy-archive-worker%' AND pid <> pg_backend_pid() AND state_change < now() - interval '14 seconds'") {
    Fail "a worker of another host's installation keeps running"
}
Write-Output "ok: the candidate's installed worker refuses an installation bound to another host"
Stop-Service $Services
Remove-Item -Recurse -Force $Admin, $FenceDir, "$Volume.gas-disposable-fixture"
foreach ($d in $Admin, $DataDir, $FenceDir, $AppDir) { Remove-Item -Force "$d.gas-disposable-fixture" }

& .\deploy\windows\uninstall-services.ps1 -AppDir $AppDir
Write-Output "WINDOWS SERVICE TEST PASSED"
exit 0
