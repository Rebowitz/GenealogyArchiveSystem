# TEST-ONLY. D4-42 FC-05, corrected under D4-43 CP-04: builds the read-only AUTHORITY MEDIUM for one Gate B guest and
# attaches it to the stopped VM. Guests are offline, so this optical image is their only channel for the owner-approved
# digest of the persistent-preparation record (gateb.guard.OwnerDigestChannel, guest side).
#
# Exact validated-byte handoff (D4-43 §23): the medium carries EXACTLY the record bytes the host guard admitted for
# operation 'authority' (verified by the guard against the owner's repository variable; handed over by the guard as
# ADMITTED record_base64 and re-verified against ADMITTED record_sha256 by ConvertFrom-GateBGuardOutput). This script
# never reads the record file, so a record replaced after validation is never transferred. The medium descriptor
# (GASPV/MEDIUM.txt) is produced by the guard and checked here: it binds the record identity, generation, stage, guest,
# enrolled machine, record digest and expiry.
#
# Construction: staged under the workspace, written as <name>.iso.partial, verified to carry the exact record,
# descriptor and digest bytes, then renamed. A failed or interrupted construction leaves the .partial file (an
# attributable incomplete attempt, never attached, and it stops cleanup). Attachment: exactly one authority medium,
# whose path and SHA-256 are re-verified after attachment. Every step is written to Authority\attachments.txt
# (BUILD-STARTED, BUILD-FAILED, ATTACH-FAILED, ATTACHED with VM GUID, generation, record, digests); export later
# requires that each guest admission names an ATTACHED medium of that VM. Nothing here runs a recorder.
# ISO 9660 + Joliet via the Windows built-in IMAPI2 file-system image COM component (no new dependency).
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation authority -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "$VmName must be Off before its authority medium is attached." }
$bytes = [byte[]]$approved['admitted_bytes']          # the exact admitted bytes (never re-read from the record file)
$digest = $approved['admitted_sha256']
$descriptor = [byte[]]$approved['medium_descriptor']
$dp = @(Test-GateBMediumDescriptor $descriptor $approved $VmName)
if ($dp.Count) { throw "Medium descriptor refused, nothing built: $($dp -join '; ')" }
$dir = Assert-UnderRoot (Join-Path (Get-GateBRoot) 'Authority')
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$ledger = Join-Path $dir 'attachments.txt'
$descSha = Get-GateBSha256 $descriptor
$who = "vm=$($vm.Id.Guid) guest=$VmName generation=$($approved['generation']) record=$($approved['record']) record_sha256=$digest descriptor_sha256=$descSha"
$iso = Join-Path $dir ("{0}-{1}-g{2}-{3}.iso" -f $VmName, $approved['record'], $approved['generation'], $digest.Substring(0, 16))
$partial = "$iso.partial"
if ((Test-Path -LiteralPath $iso) -or (Test-Path -LiteralPath $partial)) { throw "$iso (or an incomplete attempt of it) already exists; an authority medium is never rewritten." }
Assert-GateBStorage -AdditionalBytes 16MB -Step "Authority medium for $VmName" -Approved $approved -Operation authority | Out-Null
Add-GateBLedgerLine $ledger "BUILD-STARTED $who"
$pvLine = [Text.Encoding]::ASCII.GetBytes("$digest`n")
$stage = Assert-UnderRoot (Join-Path $dir ("stage-" + [Guid]::NewGuid()))
New-Item -ItemType Directory -Path (Join-Path $stage 'GASPV') | Out-Null
try {
    [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\PV.sha256'), $pvLine)
    [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\PERSISTENT-PREPARATION.authorization'), $bytes)
    [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\MEDIUM.txt'), $descriptor)
    $fsi = New-Object -ComObject IMAPI2FS.MsftFileSystemImage
    $fsi.FileSystemsToCreate = 3   # ISO 9660 + Joliet
    $fsi.VolumeName = 'GASPV'
    $fsi.Root.AddTree($stage + '\GASPV', $true)
    $stream = $fsi.CreateResultImage().ImageStream
    if (-not ('GateB.IsoWriter' -as [type])) {
        Add-Type -TypeDefinition @'
namespace GateB {
    using System; using System.IO; using System.Runtime.InteropServices.ComTypes;
    public static class IsoWriter {
        public static void Write(object comStream, string path) {
            IStream s = (IStream)comStream; byte[] buf = new byte[65536]; IntPtr pRead = System.Runtime.InteropServices.Marshal.AllocHGlobal(4);
            try { using (FileStream f = new FileStream(path, FileMode.CreateNew, FileAccess.Write)) {
                while (true) { s.Read(buf, buf.Length, pRead); int n = System.Runtime.InteropServices.Marshal.ReadInt32(pRead); if (n <= 0) break; f.Write(buf, 0, n); } } }
            finally { System.Runtime.InteropServices.Marshal.FreeHGlobal(pRead); }
        }
    }
}
'@
    }
    [GateB.IsoWriter]::Write($stream, $partial)
    $carry = @(Test-GateBIsoCarries $partial @{ 'admitted record' = $bytes; 'medium descriptor' = $descriptor; 'digest line' = $pvLine })
    if ($carry.Count) { throw "the built image is not the admitted medium: $($carry -join '; ')" }
} catch {
    Add-GateBLedgerLine $ledger "BUILD-FAILED $who reason=$($_.Exception.Message -replace '\s+', '_')"
    throw "Authority medium construction failed; $partial (if any) is kept as an incomplete attempt and never attached: $($_.Exception.Message)"
} finally {
    Remove-Item -LiteralPath $stage -Recurse -Force
}
Move-Item -LiteralPath $partial -Destination $iso
Set-ItemProperty -LiteralPath $iso -Name IsReadOnly -Value $true
$isoSha = (Get-FileHash -Algorithm SHA256 -LiteralPath $iso).Hash.ToLowerInvariant()
"$VmName-Authority $isoSha $digest" | Add-Content -Encoding ASCII -LiteralPath (Join-Path (Get-GateBRoot) 'vm-ids.txt')
try {
    Get-VMDvdDrive -VMName $VmName | Where-Object { $_.Path -and (Split-Path (Split-Path $_.Path) -Leaf) -eq 'Authority' } | Remove-VMDvdDrive
    Add-VMDvdDrive -VMName $VmName -Path $iso
    $att = @(Get-VMDvdDrive -VMName $VmName | Where-Object { $_.Path -and (Split-Path (Split-Path $_.Path) -Leaf) -eq 'Authority' })
    if ($att.Count -ne 1 -or $att[0].Path -ne $iso) { throw "$($att.Count) authority media attached (exactly $iso required)" }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $att[0].Path).Hash.ToLowerInvariant() -ne $isoSha) { throw 'the attached image changed after construction' }
    Assert-GateBVmConfiguration $approved $VmName Offline | Out-Null
} catch {
    Add-GateBLedgerLine $ledger "ATTACH-FAILED $who medium_sha256=$isoSha reason=$($_.Exception.Message -replace '\s+', '_')"
    throw "Authority medium attachment failed (recorded; no recorder may rely on it): $($_.Exception.Message)"
}
Add-GateBLedgerLine $ledger "ATTACHED $who medium_sha256=$isoSha"
"authority medium $iso (sha256 $isoSha) carrying record $($approved['record']) generation $($approved['generation']) digest $digest attached to $VmName"
