# TEST-ONLY. D4-42 FC-05: builds the read-only AUTHORITY MEDIUM for one Gate B guest and attaches it to the stopped VM.
# Guests are offline, so this optical image is their only channel for the owner-approved digest of the persistent-
# preparation record (gateb.guard.OwnerDigestChannel, guest side). It is built ONLY after the host authority has verified
# the record against the owner's repository variable (operation 'authority'); the digest written is the SHA-256 of the
# record bytes the host guard just admitted, never a caller-supplied value. Contents: GASPV/PV.sha256 and a copy of the
# record (GASPV/PERSISTENT-PREPARATION.authorization). ISO 9660 + Joliet via the Windows built-in IMAPI2 file-system
# image COM component (no new dependency). The image is written under F:\GAS-GateB\Authority and never modified; a new
# record means a new image file. Nothing here runs a recorder.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation authority -Guest $VmName
Assert-GateBWorkspace
$vm = Assert-GateBVm $VmName
if ($vm.State -ne 'Off') { throw "$VmName must be Off before its authority medium is attached." }
$recordPath = Join-Path $Repo 'gateb\PERSISTENT-PREPARATION.authorization'
$bytes = [IO.File]::ReadAllBytes($recordPath)
$digest = (([Security.Cryptography.SHA256]::Create().ComputeHash($bytes)) | ForEach-Object { $_.ToString('x2') }) -join ''
$dir = Assert-UnderRoot (Join-Path (Get-GateBRoot) 'Authority')
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$iso = Join-Path $dir ("{0}-{1}-{2}.iso" -f $VmName, $approved['record'], $digest.Substring(0, 16))
if (Test-Path -LiteralPath $iso) { throw "$iso already exists; an authority medium is never rewritten." }
Assert-GateBStorage -AdditionalBytes 16MB -Step "Authority medium for $VmName"
$stage = Join-Path ([IO.Path]::GetTempPath()) ("gaspv-" + [Guid]::NewGuid())
New-Item -ItemType Directory -Path (Join-Path $stage 'GASPV') | Out-Null
try {
    [IO.File]::WriteAllText((Join-Path $stage 'GASPV\PV.sha256'), "$digest`n", [Text.Encoding]::ASCII)
    [IO.File]::WriteAllBytes((Join-Path $stage 'GASPV\PERSISTENT-PREPARATION.authorization'), $bytes)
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
    [GateB.IsoWriter]::Write($stream, $iso)
} finally {
    Remove-Item -LiteralPath $stage -Recurse -Force
}
Set-ItemProperty -LiteralPath $iso -Name IsReadOnly -Value $true
$isoSha = (Get-FileHash -Algorithm SHA256 -LiteralPath $iso).Hash.ToLowerInvariant()
"$VmName-Authority $isoSha $digest" | Add-Content -Encoding ASCII -LiteralPath (Join-Path (Get-GateBRoot) 'vm-ids.txt')
Get-VMDvdDrive -VMName $VmName | Where-Object { $_.Path -and (Split-Path $_.Path -Leaf) -like "$VmName-*.iso" -and (Split-Path (Split-Path $_.Path) -Leaf) -eq 'Authority' } |
    Remove-VMDvdDrive
Add-VMDvdDrive -VMName $VmName -Path $iso
Assert-GateBVmConfiguration $approved $VmName Offline | Out-Null
"authority medium $iso (sha256 $isoSha) carrying record digest $digest attached to $VmName"
