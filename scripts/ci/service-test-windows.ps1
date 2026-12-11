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
# D4-42 FC-04: an installer-shaped, run-specific installation root under ProgramData (supported placement; the
# installer verifies its chain). The former RUNNER_TEMP placement on D: is retained below as a negative control.
$DataDir = Join-Path $env:ProgramData "GenealogyArchive\GateB-$($env:GITHUB_RUN_ID)-$($env:GITHUB_RUN_ATTEMPT)-$($env:GAS_PG_PORT)\Genealogy & Family Data"
$RejectedDataDir = Join-Path $env:RUNNER_TEMP 'Genealogy & Family Data'
$Java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$WinSW = Join-Path $env:RUNNER_TEMP 'WinSW-x64.exe'

function Fail([string]$Message) {
    Write-Output "::error::Windows service test: $Message"
    Get-ChildItem "$DataDir\logs" -Recurse -File -ErrorAction SilentlyContinue | ForEach-Object {
        Write-Output "----- $($_.FullName)"; Get-Content $_.FullName -Tail 40
    }
    exit 1
}

Invoke-WebRequest -Uri 'https://github.com/winsw/winsw/releases/download/v2.12.0/WinSW-x64.exe' -OutFile $WinSW -UseBasicParsing

$env:PGPASSWORD = $env:GAS_TEST_DB_PASSWORD
& "$env:GAS_PG_BIN\psql.exe" -h localhost -p $env:GAS_PG_PORT -U $env:GAS_TEST_DB_USER -d postgres -v ON_ERROR_STOP=1 `
    -c "CREATE DATABASE gas_service ENCODING 'UTF8' TEMPLATE template0"
if ($LASTEXITCODE -ne 0) { Fail "could not create service test database" }

# Negative control (GAS-P4-018): the installer must refuse the RUNNER_TEMP placement before changing anything when its
# chain is unsupported (on the hosted runner D:\ is owned by NETWORK SERVICE).
$negative = $null
try { & .\deploy\windows\install-services.ps1 -PreflightOnly -JarPath target\genealogy-archive.jar -WinSWPath $WinSW -AppDir "$AppDir-rejected" `
        -DataDir $RejectedDataDir -JavaExe $Java | Out-Null; $negative = 'NOT REFUSED (preflight only; nothing changed)' } catch { $negative = $_.Exception.Message }
$rootOwner = (Get-Acl -LiteralPath ([IO.Path]::GetPathRoot($RejectedDataDir))).GetOwner([Security.Principal.SecurityIdentifier]).Value
Write-Output "NEGATIVE CONTROL unsupported DataDir ($RejectedDataDir; volume root owner $rootOwner): $negative"
if ($rootOwner -notin @('S-1-5-18', 'S-1-5-32-544', 'S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464')) {
    if ($negative -notlike 'Unsupported DataDir*' -or (Test-Path -LiteralPath "$AppDir-rejected")) { Fail "unsupported DataDir not refused before any change: $negative" }
}
else { Write-Output "NEGATIVE CONTROL NOT APPLICABLE on this runner image: the D: volume root owner $rootOwner is trusted (placement supported here)" }

# ---- D4-43 CP-01 (GAS-P4-026): installer ownership controls -----------------------------------------------------------
. .\deploy\windows\service-config.ps1   # the installer's own verification helpers
Add-Type -TypeDefinition (Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'GasTokenOwner.cs'))
$Jar = 'target\genealogy-archive.jar'
$Tag = "$($env:GITHUB_RUN_ID)-$($env:GITHUB_RUN_ATTEMPT)-$($env:GAS_PG_PORT)"
function Get-OwnerSid([string]$Path) { (Get-Acl -LiteralPath $Path).GetOwner([Security.Principal.SecurityIdentifier]).Value }
function Get-Sddl([string]$Path) { (Get-Acl -LiteralPath $Path).Sddl }
function Assert-PreflightRefused([string]$Label, [string]$Candidate, [string]$Expect) {
    $r = $null
    try { & .\deploy\windows\install-services.ps1 -PreflightOnly -JarPath $Jar -WinSWPath $WinSW -AppDir "$AppDir-$Label" `
            -DataDir $Candidate -JavaExe $Java | Out-Null; $r = 'NOT REFUSED' } catch { $r = $_.Exception.Message }
    if ($r -notmatch $Expect) { Fail "$Label not refused as required: $r" }
    if ((Test-Path -LiteralPath $Candidate) -or (Test-Path -LiteralPath "$AppDir-$Label")) { Fail "$Label refusal changed something" }
    Write-Output "CONTROL $Label REFUSED (preflight only, nothing changed): $(($r -split "`n" | Select-Object -First 3) -join ' | ')"
}
# (1) The installer token reproduces an individual elevated administrator whose objects are owned by the individual
# account. The condition is established by observation, not assumed from elevation.
$me = [Security.Principal.WindowsIdentity]::GetCurrent()
$runnerDefaultOwner = $me.Owner.Value
[GasTokenOwner]::Set($me.User.Value)
$probe = Join-Path $env:ProgramData "GasCp01Probe-$Tag"
New-Item -ItemType Directory -Path $probe | Out-Null    # the previous installer's creation primitive
$probeOwner = Get-OwnerSid $probe
if ($probeOwner -ne $me.User.Value -or $probeOwner -eq $GasAdministratorsSid) { Fail "individual-owner condition not established (owner $probeOwner)" }
Write-Output "CONTROL individual administrator token: user $($me.User.Value) elevated, default owner now $([Security.Principal.WindowsIdentity]::GetCurrent().Owner.Value) (runner default $runnerDefaultOwner); New-Item creates objects owned by $probeOwner"
# The previous installer created DataDir and its children with New-Item: under this token the services' rule refuses them.
try { Invoke-GasChainCheck -JavaExe $Java -JarPath $Jar -Path $probe -Mode existing | Out-Null; Fail "an individual-owned directory was admitted" }
catch { if ($_.Exception.Message -notmatch 'is not a trusted principal') { throw }; Write-Output "CONTROL previous-installer primitive refused by the services' rule: owner $probeOwner is not a trusted principal" }
# (6) unsafe preexisting owner, (7) unsafe preexisting descriptor, (9) reparse point: preflight-only refusals.
Assert-PreflightRefused 'unsafe-owner' "$probe\Data" "is owned by $([regex]::Escape($probeOwner))|is not a trusted principal"
$unsafe = Join-Path $env:ProgramData "GasCp01Unsafe-$Tag"
[void](New-GasInstallationDirectory -Path $unsafe -Sddl 'O:BAG:SYD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)')
Invoke-Icacls $unsafe /grant '*S-1-5-32-545:(D)'
Assert-PreflightRefused 'unsafe-descriptor' "$unsafe\Data" 'S-1-5-32-545 holds delete'
$junction = Join-Path $env:ProgramData "GasCp01Junction-$Tag"
New-Item -ItemType Junction -Path $junction -Target $unsafe | Out-Null
Assert-PreflightRefused 'reparse-point' "$junction\Data" 'reparse point'
if ((Get-OwnerSid $probe) -ne $probeOwner) { Fail "the refused individual-owned directory was re-owned" }
[IO.Directory]::Delete($junction)   # removes the junction itself, never its target
Remove-Item -LiteralPath $unsafe, $probe -Recurse -Force
# (2)-(5), (8) Fresh installation under that token, then a supported reinstall over the same tree.
$shared = @{}
foreach ($a in [IO.Path]::GetPathRoot($DataDir), $env:ProgramData) { $shared[$a] = "$(Get-Sddl $a)" }
$willCreate = @()
for ($q = $DataDir; -not (Test-Path -LiteralPath $q); $q = [IO.Path]::GetDirectoryName($q)) { $willCreate = @($q) + $willCreate }
& .\deploy\windows\install-services.ps1 -JarPath $Jar -WinSWPath $WinSW -AppDir $AppDir -DataDir $DataDir -JavaExe $Java
$created = $willCreate + @('logs', 'logs\service', 'secrets', 'staging', 'cache', 'tmp', 'tmp\web', 'tmp\worker' | ForEach-Object { Join-Path $DataDir $_ })
foreach ($c in $created) {
    $o = Get-OwnerSid $c
    if ($o -ne $GasAdministratorsSid -or -not (Get-Acl -LiteralPath $c).AreAccessRulesProtected) { Fail "installation-created $c has owner $o / unprotected DACL" }
    Write-Output "CREATED $c : $(Get-Sddl $c)"
}
foreach ($a in $shared.Keys) { if ("$(Get-Sddl $a)" -ne $shared[$a]) { Fail "the existing shared ancestor $a was changed" } }
Write-Output "CONTROL fresh install by an individual administrator: $($created.Count) created objects owned by Administrators with protected DACLs; shared ancestors unchanged ($($shared.Keys -join ', '))"
& .\deploy\windows\install-services.ps1 -JarPath $Jar -WinSWPath $WinSW -AppDir $AppDir -DataDir $DataDir -JavaExe $Java | Tee-Object -Variable reinstall | Out-Null
if (($reinstall -join "`n") -match 'Created \(installation-controlled\)') { Fail "reinstall re-created installation objects" }
foreach ($c in $created) { if ((Get-OwnerSid $c) -ne $GasAdministratorsSid) { Fail "reinstall changed the owner of $c" } }
Write-Output "CONTROL supported reinstall over the existing installation tree: admitted, nothing re-created or re-owned"
[GasTokenOwner]::Set($runnerDefaultOwner)

$Volume = Join-Path $env:RUNNER_TEMP 'GenealogyArchiveVolumes\primary'
New-Item -ItemType Directory -Force -Path $Volume | Out-Null
Set-Content -Path "$DataDir\secrets\db-password" -Value $env:GAS_TEST_DB_PASSWORD -NoNewline -Encoding utf8
@"
database:
  url: 'jdbc:postgresql://localhost:$($env:GAS_PG_PORT)/gas_service'
  username: '$($env:GAS_TEST_DB_USER)'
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
$base = "http://127.0.0.1:$Port"
$login = Invoke-WebRequest -Uri "$base/login" -UseBasicParsing -SessionVariable browser
$t = [regex]::Match($login.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$signIn = Invoke-WebRequest -Uri "$base/login" -Method Post -WebSession $browser -UseBasicParsing `
    -Body @{ _csrf = $t; username = 'service-admin'; password = $SvcAdminPw } -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
if (-not $signIn.Headers.Location -or [string]$signIn.Headers.Location -match 'error') { Fail "sign-in failed" }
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
$t = [regex]::Match($page.Content, 'name="_csrf" value="([^"]+)"').Groups[1].Value
$b = Invoke-WebRequest -Uri "$base/files/batches" -Method Post -WebSession $browser -UseBasicParsing -Body @{ _csrf = $t } `
    -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
$batch = [regex]::Match([string]$b.Headers.Location, '/files/batches/([0-9a-f-]{36})').Groups[1].Value
if (-not $batch) { Fail "no upload batch (HTTP $($b.StatusCode), redirect: $($b.Headers.Location))" }
$scan = Join-Path $env:RUNNER_TEMP 'gas-svc-scan.bin'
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
$down = Join-Path $env:RUNNER_TEMP 'gas-svc-down.bin'
Invoke-WebRequest -Uri "$base/files/$fileId/download" -WebSession $browser -UseBasicParsing -OutFile $down
if ((Get-FileHash $scan).Hash -ne (Get-FileHash $down).Hash) { Fail "downloaded original differs" }
$stored = Get-ChildItem "$Volume\originals" -Recurse -File | Select-Object -First 1
if (-not $stored.IsReadOnly) { Fail "stored original is not read-only" }
Write-Output "ok: browser upload archived by the worker service, protected and downloaded byte for byte"

# D4-43 CP-01 (10)-(11): both services' actual identities, then worker kill, restart and recovery of queued work.
function Get-ServiceJava([string]$Id) {
    $wrapper = (Get-CimInstance Win32_Service -Filter "Name='$Id'").ProcessId
    $j = Get-CimInstance Win32_Process -Filter "ParentProcessId=$wrapper" | Where-Object Name -eq 'java.exe' | Select-Object -First 1
    if (-not $j) { Fail "$Id has no java child of its wrapper $wrapper" }
    $o = Invoke-CimMethod -InputObject $j -MethodName GetOwner
    return [pscustomobject]@{ Pid = [int]$j.ProcessId; Account = "$($o.Domain)\$($o.User)"; Created = $j.CreationDate }
}
foreach ($id in 'GenealogyArchiveWeb', 'GenealogyArchiveWorker') {
    $sj = Get-ServiceJava $id
    if ($sj.Account -ne "NT SERVICE\$id") { Fail "$id java runs as $($sj.Account)" }
    Write-Output "IDENTITY $id java pid $($sj.Pid) runs as $($sj.Account)"
}
$victim = Get-ServiceJava 'GenealogyArchiveWorker'
Stop-Process -Id $victim.Pid -Force
$h = Get-Process -Id $victim.Pid -ErrorAction SilentlyContinue
if ($h) { $h.WaitForExit(30000) | Out-Null; if (-not $h.HasExited) { Fail "worker java $($victim.Pid) did not terminate" } }
Write-Output "KILL worker java pid $($victim.Pid) terminated (affirmatively observed)"
$scan2 = Join-Path $env:RUNNER_TEMP 'gas-svc-scan2.bin'
[Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[IO.File]::WriteAllBytes($scan2, $bytes)
$b2 = Invoke-WebRequest -Uri "$base/files/batches" -Method Post -WebSession $browser -UseBasicParsing -Body @{ _csrf = $t } `
    -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
$batch2 = [regex]::Match([string]$b2.Headers.Location, '/files/batches/([0-9a-f-]{36})').Groups[1].Value
if (-not $batch2) { Fail "no second upload batch while the worker was down (HTTP $($b2.StatusCode))" }
$put2 = Invoke-WebRequest -Uri "$base/files/batches/$batch2/items/svc-2" -Method Put -WebSession $browser -UseBasicParsing `
    -InFile $scan2 -ContentType 'application/octet-stream' -SkipHttpErrorCheck -Headers @{ 'X-CSRF-TOKEN' = $t; 'X-File-Name' = 'service%20scan%202.tif' }
$op2 = [regex]::Match($put2.Content, '"operationId":"([0-9a-f-]{36})"').Groups[1].Value
if (-not $op2) { Fail "upload while the worker was down not accepted: HTTP $($put2.StatusCode) $($put2.Content)" }
$restartedBy = 'SCM failure action'
$next = $null
for ($i = 0; $i -lt 120 -and -not $next; $i++) {
    Start-Sleep -Seconds 1
    $svc = Get-CimInstance Win32_Service -Filter "Name='GenealogyArchiveWorker'"
    if ($svc.State -eq 'Running' -and $svc.ProcessId) {
        $c = Get-CimInstance Win32_Process -Filter "ParentProcessId=$($svc.ProcessId)" | Where-Object Name -eq 'java.exe' | Select-Object -First 1
        if ($c -and [int]$c.ProcessId -ne $victim.Pid) { $next = Get-ServiceJava 'GenealogyArchiveWorker' }
    }
    if ($i -eq 90 -and -not $next -and (Get-Service GenealogyArchiveWorker).Status -eq 'Stopped') { $restartedBy = 'Start-Service (no SCM restart within 90 s)'; Start-Service GenealogyArchiveWorker }
}
if (-not $next) { Fail "worker did not restart after the kill" }
if ($next.Account -ne 'NT SERVICE\GenealogyArchiveWorker') { Fail "restarted worker runs as $($next.Account)" }
Write-Output "RESTART worker java pid $($next.Pid) as $($next.Account) (by $restartedBy)"
$fileId2 = $null
for ($i = 0; $i -lt 120; $i++) {
    $st = (Invoke-WebRequest -Uri "$base/files/operations/$op2/status" -WebSession $browser -UseBasicParsing).Content
    if ($st -match '"archived":true') { $fileId2 = [regex]::Match($st, '"fileId":"([0-9a-f-]{36})"').Groups[1].Value; break }
    Start-Sleep -Seconds 1
}
if (-not $fileId2) { Fail "the upload staged while the worker was killed was not archived after restart (last status: $st)" }
$down2 = Join-Path $env:RUNNER_TEMP 'gas-svc-down2.bin'
Invoke-WebRequest -Uri "$base/files/$fileId2/download" -WebSession $browser -UseBasicParsing -OutFile $down2
if ((Get-FileHash $scan2).Hash -ne (Get-FileHash $down2).Hash) { Fail "the recovered original differs" }
Write-Output "ok: worker killed, restarted and recovered: the upload staged while it was down was archived and downloads byte for byte"
Stop-Service GenealogyArchiveWeb, GenealogyArchiveWorker

& .\deploy\windows\uninstall-services.ps1 -AppDir $AppDir
Write-Output "WINDOWS SERVICE TEST PASSED"
exit 0
