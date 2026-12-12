# TEST-ONLY. Step 3: creates ONE named Gate B VM (sequential lifecycle, D4-41 CP-06) (Generation 2, dynamic VHDX,
# CHECKPOINTS DISABLED: checkpoint-free procedure, D4-42 FC-07) and a small dynamic
# evidence VHDX for each (the defined evidence egress, D4-41 CP-06). Requires the persistent-preparation authority for
# operation 'provision'. Hard admission counts every new disk at its MAXIMUM size. The network adapter starts
# DISCONNECTED (Offline posture); it is connected to the existing Default Switch only under a 'setup' operation.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][string]$Iso)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$approved = Assert-GateBAuthority -Repo $Repo -Operation provision -Guest $VmName
Assert-GateBWorkspace
$Iso = Assert-UnderRoot $Iso
$g = Get-GateBApprovedGuest $approved $VmName   # D4-42 FC-05: the approved configuration, used below and verified at the end
$root = Get-GateBRoot

$specs = @(
    @{ Name = 'GAS-GateB-Linux';   Dir = "$root\Linux";   Cpu = 2; Ram = 4GB; Disk = 40GB; Iso = $Iso;
       Template = 'MicrosoftUEFICertificateAuthority' },
    @{ Name = 'GAS-GateB-Windows'; Dir = "$root\Windows"; Cpu = 2; Ram = 6GB; Disk = 80GB; Iso = $Iso;
       Template = 'MicrosoftWindows' }
)
$specs = @($specs | Where-Object { $_.Name -eq $VmName })
if ($specs[0].Cpu -ne $g.Cpu -or $specs[0].Ram -ne ($g.MemoryMB * 1MB) -or $specs[0].Disk -ne ($g.DiskGB * 1GB)) {
    throw "The approved configuration of $VmName differs from this script's. Nothing created."
}
foreach ($s in $specs) { if (Get-GateBVmOrNull $s.Name) { throw "$($s.Name) already exists. Stop and report." } }
# D4-43 CP-05: a rebuild (a new guest under a previously used name) only after the previous guest was retired by 09-Cleanup.
$idsFile = Join-Path $root 'vm-ids.txt'
$prior = @(Test-GateBRebuildLineage @(if (Test-Path -LiteralPath $idsFile) { Get-Content -LiteralPath $idsFile }) $VmName -ForNewProvision)
if ($prior.Count) { throw "Rebuild refused, nothing created: $($prior -join '; ')" }
# The system disk and the 2 GiB evidence disk at their maximum sizes, before anything is created.
Assert-GateBStorage -AdditionalBytes ($specs[0].Disk + 2GB + $specs[0].Ram) -Step "Create $VmName (fully grown, with saved-state allowance)" -Approved $approved -Operation provision -ExpectedAbsent $VmName | Out-Null
$ids = Join-Path $root 'vm-ids.txt'
foreach ($s in $specs) {
    $vhd = Join-Path $s.Dir "$($s.Name).vhdx"
    New-VM -Name $s.Name -Generation 2 -Path $s.Dir -MemoryStartupBytes $s.Ram `
        -NewVHDPath $vhd -NewVHDSizeBytes $s.Disk -SwitchName 'Default Switch' | Out-Null
    $vm = Get-VM -Name $s.Name
    "$($s.Name) $($vm.Id.Guid)" | Add-Content -Encoding ASCII -LiteralPath $ids
    "$($s.Name)-System $((Get-VHD -Path $vhd).DiskIdentifier)" | Add-Content -Encoding ASCII -LiteralPath $ids
    Set-VM -Name $s.Name -ProcessorCount $s.Cpu -StaticMemory -CheckpointType Disabled -AutomaticCheckpointsEnabled $false `
        -SnapshotFileLocation (Join-Path $s.Dir 'Checkpoints') -SmartPagingFilePath $s.Dir `
        -AutomaticStartAction Nothing -AutomaticStopAction ShutDown
    Set-VMFirmware -VMName $s.Name -EnableSecureBoot On -SecureBootTemplate $s.Template
    Assert-GateBApprovedMedium $approved $s.Iso   # SHA-256 computed now, immediately before attachment
    Add-VMDvdDrive -VMName $s.Name -Path $s.Iso
    Set-VMFirmware -VMName $s.Name -FirstBootDevice (Get-VMDvdDrive -VMName $s.Name)
    $ev = Join-Path $s.Dir "$($s.Name)-Evidence.vhdx"
    New-VHD -Path $ev -SizeBytes 2GB -Dynamic | Out-Null
    "$($s.Name)-Evidence $((Get-VHD -Path $ev).DiskIdentifier)" | Add-Content -Encoding ASCII -LiteralPath $ids
    Add-VMHardDiskDrive -VMName $s.Name -Path $ev
    # No shared folders: Guest Services (file copy) stays disabled; no Enhanced Session redirection is set up.
    Disable-VMIntegrationService -VMName $s.Name -Name 'Guest Service Interface'
    Set-GateBNetworkPosture $s.Name Offline
    Assert-GateBVmConfiguration $approved $s.Name Offline | Out-Null
    "created $($s.Name) ($($vm.Id.Guid)): $($s.Cpu) vCPU, $([int]($s.Ram/1GB)) GiB, $([int]($s.Disk/1GB)) GiB dynamic VHDX, 2 GiB evidence VHDX, adapter disconnected"
}
'Start ONE VM at a time (Assert-OneActiveGuest); the other guest is provisioned only after this one is exported and removed.'
