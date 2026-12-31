<#
.SYNOPSIS
  CANDIDATE host actions of offline maintenance for an installation made by deploy\windows\install-services.ps1
  (Gate C increment C13).

.DESCRIPTION
  DEVELOPMENT ONLY. A test resource: not installed, not packaged, not referred to by the installer. CI runs it on its disposable
  machine. Using it for an installation is an activation step and needs the owner's decision.

    ProvisionFence   creates the installation fence, if there is none
    Freeze           no service or command of the application can start, also after a restart (M-2)
    ObserveFrozen    changes nothing; refuses unless the freeze is in force and the application is not in use
    Unfreeze         restores exactly what Freeze found (X-3 d)
    ObserveTargets   changes nothing; refuses unless the services, as Windows would start them now, run exactly the file
                     Application, which is the one that Freeze sets aside, with the configuration Config. Given Config, every
                     other action checks it first

  Every action can be repeated after an interruption, and reports success only for what it then observes. It neither touches the
  database nor shows that processes elsewhere have ended. FenceDir must be on a local disk where only SYSTEM and
  Administrators can rename or delete each directory above it.
#>
param(
    [Parameter(Mandatory = $true)][ValidateSet('ProvisionFence', 'Freeze', 'ObserveFrozen', 'Unfreeze', 'ObserveTargets')][string]$Action,
    [string]$AppDir = "$env:ProgramFiles\GenealogyArchive",
    [string]$FenceDir = "$env:ProgramData\GenealogyArchiveFence",
    [string]$Application = '',
    [string]$Config = ''
)
$ErrorActionPreference = 'Stop'
$Jar = Join-Path $AppDir 'genealogy-archive.jar'
$Found = Join-Path $FenceDir 'maintenance-services'   # the services' start modes; exists only while frozen
$Services = 'GenealogyArchiveWeb', 'GenealogyArchiveWorker'

$principal = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { throw 'Refused: run elevated' }

function Get-StartMode([string]$Id) {
    $s = Get-CimInstance Win32_Service -Filter "Name='$Id'"
    if (-not $s) { throw "Refused: service $Id is not installed" }
    return $s
}

# The actions below concern fixed services. That they are those of the maintained installation is asked of Windows and their wrapper.
function Show-Targets {
    if (-not $Config -or -not $Application) { throw 'Refused: an application and a configuration belong together' }
    if ($Application -cne $Jar) { throw "Refused: the application $Application is not the one of this host's services, $Jar" }
    foreach ($path in $Application, $Config, $FenceDir) {
        if ([IO.Path]::GetFullPath($path) -cne $path) { throw "Refused: $path is not a canonical absolute path" }
    }
    foreach ($id in $Services) {
        $command = (Get-StartMode $id).PathName.Trim('"')
        $wrapper = [IO.Path]::GetFullPath($command)
        if ($wrapper -ne $command -or [IO.Path]::GetDirectoryName($wrapper) -ne [IO.Path]::GetDirectoryName($Jar)) { throw "Refused: $id runs $command, not from $AppDir" }
        [xml]$xml = Get-Content -LiteralPath ([IO.Path]::ChangeExtension($wrapper, '.xml')) -Raw
        $arguments = "$($xml.service.arguments)"
        $kind = if ($id -eq 'GenealogyArchiveWeb') { 'serve' } else { 'worker' }
        # Completely, as the installer writes it: an earlier class or -jar would be what runs, and startarguments replace arguments.
        $expected = '^-Djava\.io\.tmpdir="[^"]*" ' + [regex]::Escape("-jar `"$Jar`" $kind --config=`"$Config`"") + '$'
        if ($xml.service.id -ne $id -or $xml.SelectSingleNode('/service/startarguments') -or $arguments -notmatch $expected) {
            throw "Refused: $id does not run $Jar with $Config`: $arguments"
        }
    }
    Write-Output "the services run $Jar with $Config"
}

function Invoke-Tool([string]$Exe) {
    & $Exe @args | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Refused: $Exe $args failed ($LASTEXITCODE)" }
}

function New-Fence {
    $fence = Join-Path $FenceDir 'installation.fence'
    $anchor = "$fence.anchor"
    New-Item -ItemType Directory -Force -Path $FenceDir | Out-Null
    $sids = $Services | ForEach-Object {
        Get-StartMode $_ | Out-Null
        ([Security.Principal.NTAccount]"NT SERVICE\$_").Translate([Security.Principal.SecurityIdentifier]).Value
    }
    # Closed to everyone else before the fence exists in it.
    Invoke-Tool icacls $FenceDir /setowner '*S-1-5-32-544'
    Invoke-Tool icacls $FenceDir /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' "*$($sids[0]):(OI)(CI)RX" "*$($sids[1]):(OI)(CI)RX"
    # An existing fence is never replaced: a process could hold the old one.
    if (-not (Test-Path -LiteralPath $fence)) {
        if (Test-Path -LiteralPath $anchor) { throw 'Refused: the fence is gone but its anchor exists' }
        New-Item -ItemType File -Path $fence | Out-Null
    }
    Invoke-Tool icacls $fence /setowner '*S-1-5-32-544'
    if (-not (Test-Path -LiteralPath $anchor)) { New-Item -ItemType HardLink -Path $anchor -Target $fence | Out-Null }
    $ids = $fence, $anchor | ForEach-Object { (& fsutil file queryfileid $_) -replace '.*(0x[0-9a-fA-F]+).*', '$1' }
    if (-not $ids[0] -or $ids[0] -ne $ids[1]) { throw 'Refused: the fence and its anchor are different files' }
    Write-Output "fence $fence"
}

function Test-Service([string]$Id) {
    $s = Get-StartMode $Id
    if ($s.State -ne 'Stopped' -or $s.StartMode -ne 'Disabled' -or $s.ProcessId -ne 0) { throw "Refused: $Id is $($s.State), $($s.StartMode)" }
}

function Stop-Application {
    if (-not (Test-Path -LiteralPath $Found)) {
        if (-not (Test-Path -LiteralPath $FenceDir)) { throw 'Refused: provision the fence first' }
        if (-not (Test-Path -LiteralPath $Jar)) { throw "Refused: $Jar is missing" }
        $modes = $Services | ForEach-Object { "$_ $((Get-StartMode $_).StartMode)" }
        Set-Content -LiteralPath "$Found.new" -Value $modes -Encoding ascii
        Move-Item -LiteralPath "$Found.new" -Destination $Found
    }
    foreach ($id in $Services) {
        Set-Service -Name $id -StartupType Disabled
        Stop-Service -Name $id
        (Get-Service -Name $id).WaitForStatus('Stopped', [TimeSpan]::FromSeconds(60))
        Test-Service $id
    }
    if (Test-Path -LiteralPath $Jar) {
        if (Test-Path -LiteralPath "$Jar.frozen") { throw "Refused: both $Jar and $Jar.frozen exist" }
        # Fails while any process, however it was started, still runs from the file.
        for ($i = 0; ; $i++) {
            try { Move-Item -LiteralPath $Jar -Destination "$Jar.frozen"; break }
            catch { if ($i -ge 20) { throw "Refused: the application is still in use: $_" }; Start-Sleep -Milliseconds 500 }
        }
    }
    Show-Frozen
}

function Show-Frozen {
    if (-not (Test-Path -LiteralPath $Found)) { throw 'Refused: nothing is recorded as frozen' }
    foreach ($id in $Services) { Test-Service $id }
    if ((Test-Path -LiteralPath $Jar) -or -not (Test-Path -LiteralPath "$Jar.frozen")) { throw 'Refused: the application is still in place' }
    # No process has it open: one that runs from it does.
    # A scanner may hold it briefly, so it is tried for ten seconds.
    for ($i = 1; ; $i++) {
        try { [IO.File]::Open("$Jar.frozen", 'Open', 'Read', 'None').Close(); break } catch {
            if ($i -ge 20) { throw "Refused: the application is in use: $_" }
            Start-Sleep -Milliseconds 500
        }
    }
    Write-Output 'frozen: services stopped and disabled, application moved aside and not in use'
}

function Restore-Application {
    if (-not (Test-Path -LiteralPath $Found)) {
        if (-not (Test-Path -LiteralPath $Jar) -or (Test-Path -LiteralPath "$Jar.frozen")) {
            throw 'Refused: nothing is recorded as frozen, but the application is not in place'
        }
        Write-Output 'not frozen'
        return
    }
    if (Test-Path -LiteralPath "$Jar.frozen") {
        if (Test-Path -LiteralPath $Jar) { throw "Refused: both $Jar and $Jar.frozen exist" }
        Move-Item -LiteralPath "$Jar.frozen" -Destination $Jar
    }
    if (-not (Test-Path -LiteralPath $Jar)) { throw "Refused: $Jar is missing" }
    foreach ($line in Get-Content -LiteralPath $Found) {
        $id, $mode = $line -split ' '
        $type = @{ Auto = 'Automatic'; Manual = 'Manual'; Disabled = 'Disabled' }[$mode]
        if ($Services -notcontains $id -or -not $type) { throw "Refused: unexpected record '$line'" }
        Set-Service -Name $id -StartupType $type
        if ((Get-StartMode $id).StartMode -ne $mode) { throw "Refused: $id could not be set to $mode" }
    }
    Remove-Item -LiteralPath $Found
    Write-Output 'unfrozen: start modes as before'
}

if ($Config -or $Application) { Show-Targets | Out-Null }
switch ($Action) {
    'ObserveTargets' { Show-Targets }
    'ProvisionFence' { New-Fence }
    'Freeze' { Stop-Application }
    'ObserveFrozen' { Show-Frozen }
    'Unfreeze' { Restore-Application }
}
