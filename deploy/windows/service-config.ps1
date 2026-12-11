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
        [Parameter(Mandatory = $true)][string]$Path, [ValidateSet('existing', 'runtime')][string]$Mode = 'runtime')
    # Windows PowerShell 5.1 turns native stderr into terminating errors under 'Stop'; the exit code decides here.
    $eap = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { $out = & $JavaExe -jar $JarPath check-installation-chain "--path=$Path" "--mode=$Mode" 2>&1; $code = $LASTEXITCODE }
    finally { $ErrorActionPreference = $eap }
    $text = ($out | ForEach-Object { "$_" }) -join "`n"
    if ($code -ne 0) { throw "Unsupported DataDir: the services would refuse ${Path} (mode ${Mode}, exit ${code}):`n$text" }
    return $text
}
