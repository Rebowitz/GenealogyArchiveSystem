# Pure helpers: dot-sourcing installs nothing.
function ConvertTo-WinSWXml {
    param(
        [Parameter(Mandatory = $true)][string]$Template,
        [Parameter(Mandatory = $true)][string]$JavaExe,
        [Parameter(Mandatory = $true)][string]$AppDir,
        [Parameter(Mandatory = $true)][string]$DataDir
    )
    $document = New-Object System.Xml.XmlDocument
    $document.PreserveWhitespace = $true
    $document.LoadXml($Template)
    foreach ($element in 'executable', 'arguments', 'workingdirectory', 'logpath') {
        $node = $document.SelectSingleNode("/service/$element")
        if ($null -eq $node) { throw "WinSW template is missing $element" }
        $node.InnerText = $node.InnerText.Replace('@JAVA@', $JavaExe).Replace('@APP_DIR@', $AppDir).Replace('@DATA_DIR@', $DataDir)
    }
    return $document.OuterXml
}
function Assert-WinSWIntegrity {
    param([Parameter(Mandatory = $true)][string]$Path)
    $expected = (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'WinSW-x64.exe.sha256') -Raw).Trim()
    if ($expected -notmatch '^[a-f0-9]{64}$') { throw 'Invalid pinned WinSW digest' }
    $actual = (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $expected) { throw 'WinSW SHA-256 mismatch; refusing to execute the service wrapper' }
}

function Get-ServiceId {
    param([Parameter(Mandatory = $true)][string]$Name)
    # The WinSW wrapper name maps to the service id in its XML (GenealogyArchive-Web -> GenealogyArchiveWeb).
    return $Name.Replace('-', '')
}
function Invoke-Icacls {
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & icacls $Path @Arguments | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "icacls failed for $Path ($LASTEXITCODE): $($Arguments -join ' ')" }
}
function Grant-GasSidAccess {
    # D4-45 CP-01: grants by SID through the native descriptor API (DACL section only), never by account-name lookup.
    # icacls resolves every trustee and fails ("No mapping between account names and security IDs") for an ADR-0010
    # virtual-account SID whose service is not registered; the grants must precede any wrapper execution, so they are
    # applied here before the services exist. Each grant is "<SID>:<R|RX|M|F>[:OICI]". -Replace sets a protected DACL of
    # exactly the given grants (the icacls "/inheritance:r /grant:r" form); otherwise the grants are added to the
    # existing DACL (the "/grant" form). The result is read back and verified.
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(Mandatory = $true)][string[]]$Grant, [switch]$Replace)
    $rightsOf = @{ 'R' = [Security.AccessControl.FileSystemRights]::Read; 'RX' = [Security.AccessControl.FileSystemRights]::ReadAndExecute
        'M' = [Security.AccessControl.FileSystemRights]::Modify; 'F' = [Security.AccessControl.FileSystemRights]::FullControl }
    $item = Get-Item -LiteralPath $Path -Force
    if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Refused: $Path is a reparse point" }
    # Windows PowerShell 5.1 (.NET Framework) has instance Get/SetAccessControl; PowerShell 7 (.NET) has them only as
    # FileSystemAclExtensions statics.
    $sections = [Security.AccessControl.AccessControlSections]::Access
    $legacy = $null -ne $item.GetType().GetMethod('SetAccessControl')
    $read = { param($i) if ($legacy) { $i.GetAccessControl($sections) } else { [IO.FileSystemAclExtensions]::GetAccessControl($i, $sections) } }
    $write = { param($i, $a) if ($legacy) { $i.SetAccessControl($a) } else { [IO.FileSystemAclExtensions]::SetAccessControl($i, $a) } }
    if ($Replace) {
        $acl = if ($item.PSIsContainer) { New-Object Security.AccessControl.DirectorySecurity } else { New-Object Security.AccessControl.FileSecurity }
        $acl.SetAccessRuleProtection($true, $false)
    } else { $acl = & $read $item }
    $wanted = @()
    foreach ($g in $Grant) {
        $parts = $g.Split(':')
        if ($parts.Count -lt 2 -or $parts.Count -gt 3 -or -not $rightsOf.ContainsKey($parts[1]) -or ($parts.Count -eq 3 -and $parts[2] -ne 'OICI')) { throw "Internal error: malformed grant '$g'" }
        $sid = New-Object Security.Principal.SecurityIdentifier($parts[0])
        $inherit = if ($parts.Count -eq 3) { [Security.AccessControl.InheritanceFlags]'ContainerInherit, ObjectInherit' } else { [Security.AccessControl.InheritanceFlags]::None }
        $rule = New-Object Security.AccessControl.FileSystemAccessRule($sid, $rightsOf[$parts[1]], $inherit, [Security.AccessControl.PropagationFlags]::None, [Security.AccessControl.AccessControlType]::Allow)
        $acl.AddAccessRule($rule)
        $wanted += $rule
    }
    & $write $item $acl
    $now = & $read (Get-Item -LiteralPath $Path -Force)
    $rules = @($now.GetAccessRules($true, $false, [Security.Principal.SecurityIdentifier]))
    foreach ($w in $wanted) {
        $hit = $rules | Where-Object { $_.IdentityReference.Value -eq $w.IdentityReference.Value -and $_.AccessControlType -eq 'Allow' -and
            ($_.FileSystemRights -band $w.FileSystemRights) -eq $w.FileSystemRights -and $_.InheritanceFlags -eq $w.InheritanceFlags }
        if (-not $hit) { throw "The grant of $($w.FileSystemRights) to $($w.IdentityReference.Value) on $Path was not applied" }
    }
    if ($Replace -and $rules.Count -ne $wanted.Count) { throw "The replaced DACL of $Path holds $($rules.Count) explicit entries, expected $($wanted.Count)" }
    if ($Replace -and -not $now.AreAccessRulesProtected) { throw "The replaced DACL of $Path is not protected" }
}
function Set-VirtualServiceAccount {
    # ADR-0010: each service runs as its own virtual account with an unrestricted service SID,
    # so file permissions can be granted to exactly one service.
    param([Parameter(Mandatory = $true)][string]$ServiceId)
    & sc.exe config $ServiceId obj= "NT SERVICE\$ServiceId" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not set the virtual service account for $ServiceId ($LASTEXITCODE)" }
    & sc.exe sidtype $ServiceId unrestricted | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not set the service SID type for $ServiceId ($LASTEXITCODE)" }
}
function Get-ServiceSid {
    param([Parameter(Mandatory = $true)][string]$ServiceId)
    $account = New-Object System.Security.Principal.NTAccount("NT SERVICE", $ServiceId)
    return $account.Translate([System.Security.Principal.SecurityIdentifier]).Value
}

# ---- D4-43 CP-01 (GAS-P4-026): installation-controlled objects ------------------------------------------------------
# A directory the installer creates is owned by BUILTIN\Administrators and carries its complete protected descriptor
# from the moment it exists. Both are set in the one CreateDirectory call (SECURITY_ATTRIBUTES), so no inherited
# CREATOR OWNER entry and no individual-administrator default owner ever applies, and there is no interval in which
# another principal could change it. Preexisting objects are never re-owned: they are admitted or refused.
$GasAdministratorsSid = 'S-1-5-32-544'

function ConvertTo-GasServiceSid {
    # ADR-0010: the SID of NT SERVICE\<name> is S-1-5-80- followed by the SHA-1 of the upper-case UTF-16LE name as five
    # little-endian DWORDs. Computed, so it is available before the service exists (no name lookup).
    param([Parameter(Mandatory = $true)][string]$Name)
    $sha = [Security.Cryptography.SHA1]::Create()
    try { $h = $sha.ComputeHash([Text.Encoding]::Unicode.GetBytes($Name.ToUpperInvariant())) } finally { $sha.Dispose() }
    $parts = for ($i = 0; $i -lt 20; $i += 4) { [BitConverter]::ToUInt32($h, $i) }
    return 'S-1-5-80-' + ($parts -join '-')
}

function New-GasInstallationDirectory {
    # Creates ONE new directory with the exact descriptor $Sddl (owner, group and a protected DACL), then verifies the
    # created object natively. Refuses when anything exists at the path. Returns the observed SDDL.
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(Mandatory = $true)][string]$Sddl)
    if ($Sddl -notmatch '^O:BAG:SYD:P\(') { throw "Internal error: installation descriptor must set owner BA and a protected DACL: $Sddl" }
    if (Test-Path -LiteralPath $Path) { throw "Refused: $Path already exists (an installation-created object must be new)" }
    $sec = New-Object System.Security.AccessControl.DirectorySecurity
    $sec.SetSecurityDescriptorSddlForm($Sddl)
    $legacy = [IO.Directory].GetMethod('CreateDirectory', [type[]]@([string], [Security.AccessControl.DirectorySecurity]))
    if ($legacy) { [void][IO.Directory]::CreateDirectory($Path, $sec) }                         # Windows PowerShell 5.1
    else { [IO.FileSystemAclExtensions]::Create([IO.DirectoryInfo]::new($Path), $sec) }          # PowerShell 7 (.NET)
    return (Assert-GasInstallationObject -Path $Path -ExpectedSddl $Sddl)
}

function Assert-GasInstallationObject {
    # Native verification of an object the installer created: an ordinary directory (no reparse point), owner
    # Administrators, and exactly the expected protected DACL. Get-Acl reads owner and DACL from one security descriptor.
    # A command's success is not taken as evidence. Anything else, for example an object planted at the path between the
    # existence test and creation, is refused.
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(Mandatory = $true)][string]$ExpectedSddl)
    $item = Get-Item -LiteralPath $Path -Force
    if (-not $item.PSIsContainer) { throw "Refused: $Path is not a directory" }
    if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Refused: $Path is a reparse point" }
    $acl = Get-Acl -LiteralPath $Path
    $owner = $acl.GetOwner([Security.Principal.SecurityIdentifier]).Value
    if ($owner -ne $GasAdministratorsSid) { throw "Refused: $Path is owned by $owner, not BUILTIN\Administrators" }
    if (-not $acl.AreAccessRulesProtected) { throw "Refused: $Path does not carry a protected DACL" }
    $expected = New-Object System.Security.AccessControl.DirectorySecurity
    $expected.SetSecurityDescriptorSddlForm($ExpectedSddl)
    $want = $expected.GetSecurityDescriptorSddlForm([Security.AccessControl.AccessControlSections]::Access)
    $have = $acl.GetSecurityDescriptorSddlForm([Security.AccessControl.AccessControlSections]::Access)
    if ($have -ne $want) { throw "Refused: $Path DACL is $have, expected $want" }
    return $acl.Sddl
}

function Invoke-GasChainCheck {
    # The services' own trusted-chain rule (SYSTEM, Administrators, TrustedInstaller and the two ADR-0010 services; not
    # the installing account), evaluated by the product being installed. Read-only. Throws when the services would refuse.
    param([Parameter(Mandatory = $true)][string]$JavaExe, [Parameter(Mandatory = $true)][string]$JarPath,
        [Parameter(Mandatory = $true)][string]$Path, [ValidateSet('existing', 'runtime', 'application')][string]$Mode = 'runtime')
    # Windows PowerShell 5.1 turns native stderr into terminating errors under 'Stop'; the exit code decides here.
    $eap = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { $out = & $JavaExe -jar $JarPath check-installation-chain "--path=$Path" "--mode=$Mode" 2>&1; $code = $LASTEXITCODE }
    finally { $ErrorActionPreference = $eap }
    $text = ($out | ForEach-Object { "$_" }) -join "`n"
    if ($code -ne 0) {
        if ($Mode -eq 'application') { throw "Unsupported AppDir: ${Path} is not admitted for privileged use (exit ${code}):`n$text" }
        throw "Unsupported DataDir: the services would refuse ${Path} (mode ${Mode}, exit ${code}):`n$text"
    }
    return $text
}

function Invoke-GasSeparationCheck {
    # D4-45 CP-01 (D4-43-IR-01): AppDir and DataDir are disjoint on their native identity (equal, AppDir inside DataDir
    # including a writable data child such as logs, and DataDir inside AppDir are refused; aliases, links, junctions,
    # substituted drives and unsupported path syntax refuse). Evaluated by the product being installed. Read-only.
    param([Parameter(Mandatory = $true)][string]$JavaExe, [Parameter(Mandatory = $true)][string]$JarPath,
        [Parameter(Mandatory = $true)][string]$AppDir, [Parameter(Mandatory = $true)][string]$DataDir)
    $eap = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { $out = & $JavaExe -jar $JarPath check-installation-chain "--path=$AppDir" "--data-path=$DataDir" '--mode=separation' 2>&1; $code = $LASTEXITCODE }
    finally { $ErrorActionPreference = $eap }
    $text = ($out | ForEach-Object { "$_" }) -join "`n"
    if ($code -ne 0) { throw "Unsupported AppDir/DataDir layout: the application and data directories are not separate (exit ${code}):`n$text" }
    return $text
}

# ---- D4-44 CP-01 (D4-43-IR-01): the application directory ------------------------------------------------------------
# Application code (the JAR, the WinSW wrappers and their XML) is trusted to SYSTEM, Administrators and TrustedInstaller
# only. The installer admits AppDir with `check-installation-chain --mode=application` (native observation, before any
# privileged use), creates missing application directories and every application file with a protected descriptor
# set at creation, and never executes a wrapper it did not write and verify in this run.

function Get-GasApplicationDirectorySddl([string]$WebSid, [string]$WorkerSid) {
    # AppDir: SYSTEM and Administrators full, both services read and execute (no write), inheritable.
    return "O:BAG:SYD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICI;0x1200a9;;;$WebSid)(A;OICI;0x1200a9;;;$WorkerSid)"
}
function Get-GasApplicationFileSddl([string]$WebSid, [string]$WorkerSid) {
    # One application file: SYSTEM and Administrators full, both services read and execute (no write).
    return "O:BAG:SYD:P(A;;FA;;;SY)(A;;FA;;;BA)(A;;0x1200a9;;;$WebSid)(A;;0x1200a9;;;$WorkerSid)"
}

function Assert-GasApplicationFile {
    # Native verification of an application file the installer wrote: an ordinary file (no reparse point), owner
    # Administrators, exactly the expected protected DACL and, when given, exactly the expected SHA-256 of its bytes.
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(Mandatory = $true)][string]$ExpectedSddl, [string]$Sha256)
    $item = Get-Item -LiteralPath $Path -Force
    if ($item.PSIsContainer) { throw "Refused: $Path is a directory" }
    if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Refused: $Path is a reparse point" }
    $acl = Get-Acl -LiteralPath $Path
    $owner = $acl.GetOwner([Security.Principal.SecurityIdentifier]).Value
    if ($owner -ne $GasAdministratorsSid) { throw "Refused: $Path is owned by $owner, not BUILTIN\Administrators" }
    if (-not $acl.AreAccessRulesProtected) { throw "Refused: $Path does not carry a protected DACL" }
    $expected = New-Object System.Security.AccessControl.FileSecurity
    $expected.SetSecurityDescriptorSddlForm($ExpectedSddl)
    $want = $expected.GetSecurityDescriptorSddlForm([Security.AccessControl.AccessControlSections]::Access)
    $have = $acl.GetSecurityDescriptorSddlForm([Security.AccessControl.AccessControlSections]::Access)
    if ($have -ne $want) { throw "Refused: $Path DACL is $have, expected $want" }
    if ($Sha256) {
        $actual = (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($actual -ne $Sha256) { throw "Refused: $Path SHA-256 is $actual, expected $Sha256" }
    }
    return $acl.Sddl
}

function Install-GasApplicationFile {
    # Writes $Bytes as $Path inside the admitted AppDir. The bytes go to a NEW temporary file that carries the protected
    # descriptor $Sddl (owner Administrators) from creation (CreateNew; an existing name is refused), which is verified
    # natively and by digest, then renamed into place (a rename keeps that descriptor). A previous file of the same name
    # is removed only after the new one is verified. No individual-administrator default owner and no inherited entry
    # ever applies to an application file. Returns the observed SDDL.
    param([Parameter(Mandatory = $true)][string]$Path, [Parameter(Mandatory = $true)][byte[]]$Bytes,
        [Parameter(Mandatory = $true)][string]$Sddl)
    if ($Sddl -notmatch '^O:BAG:SYD:P\(') { throw "Internal error: application file descriptor must set owner BA and a protected DACL: $Sddl" }
    $sha = [Security.Cryptography.SHA256]::Create()
    try { $digest = -join ($sha.ComputeHash($Bytes) | ForEach-Object { $_.ToString('x2') }) } finally { $sha.Dispose() }
    $tmp = "$Path.install-$([guid]::NewGuid().ToString('N'))"
    $sec = New-Object System.Security.AccessControl.FileSecurity
    $sec.SetSecurityDescriptorSddlForm($Sddl)
    $rights = [Security.AccessControl.FileSystemRights]'ReadData, WriteData, Synchronize'
    $legacy = [IO.FileStream].GetConstructor([type[]]@([string], [IO.FileMode], [Security.AccessControl.FileSystemRights],
            [IO.FileShare], [int], [IO.FileOptions], [Security.AccessControl.FileSecurity]))
    if ($legacy) { $fs = New-Object IO.FileStream($tmp, [IO.FileMode]::CreateNew, $rights, [IO.FileShare]::None, 65536, [IO.FileOptions]::None, $sec) }   # Windows PowerShell 5.1
    else { $fs = [IO.FileSystemAclExtensions]::Create([IO.FileInfo]::new($tmp), [IO.FileMode]::CreateNew, $rights, [IO.FileShare]::None, 65536, [IO.FileOptions]::None, $sec) }   # PowerShell 7 (.NET)
    try { $fs.Write($Bytes, 0, $Bytes.Length); $fs.Flush($true) } finally { $fs.Dispose() }
    [void](Assert-GasApplicationFile -Path $tmp -ExpectedSddl $Sddl -Sha256 $digest)
    if (Test-Path -LiteralPath $Path) {
        $old = Get-Item -LiteralPath $Path -Force
        if ($old.PSIsContainer -or ($old.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw "Refused: $Path is not an ordinary file" }
        [IO.File]::Delete($Path)
    }
    [IO.File]::Move($tmp, $Path)
    return (Assert-GasApplicationFile -Path $Path -ExpectedSddl $Sddl -Sha256 $digest)
}

function Remove-GasService {
    # Stops and removes a registered service through the Service Control Manager, never by executing a wrapper from an
    # application directory. "Service does not exist" (1060) is the only accepted absence; any other query failure is
    # refused. Waits until the SCM no longer lists the service.
    param([Parameter(Mandatory = $true)][string]$ServiceId)
    $null = & sc.exe query $ServiceId
    if ($LASTEXITCODE -eq 1060) { return $false }
    if ($LASTEXITCODE -ne 0) { throw "Could not query the service $ServiceId ($LASTEXITCODE)" }
    $svc = Get-Service -Name $ServiceId
    if ($svc.Status -ne 'Stopped') {
        Stop-Service -Name $ServiceId -Force
        $svc.WaitForStatus('Stopped', [TimeSpan]::FromMinutes(2))
    }
    $null = & sc.exe delete $ServiceId
    if ($LASTEXITCODE -ne 0) { throw "Could not remove the service $ServiceId ($LASTEXITCODE)" }
    for ($i = 0; $i -lt 120; $i++) {
        $null = & sc.exe query $ServiceId
        if ($LASTEXITCODE -eq 1060) { return $true }
        Start-Sleep -Milliseconds 500
    }
    throw "The service $ServiceId is still registered (marked for deletion); close its handles and retry"
}
