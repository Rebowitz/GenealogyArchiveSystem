# TEST-ONLY. Step 3: creates ONE named Gate B VM (sequential lifecycle, D4-41 CP-06) (Generation 2, dynamic VHDX, checkpoints on) and a small dynamic
# evidence VHDX for each (the defined evidence egress, D4-41 CP-06). Requires the persistent-preparation authority for
# operation 'provision'. Hard admission counts every new disk at its MAXIMUM size. The network adapter starts
# DISCONNECTED (Offline posture); it is connected to the existing Default Switch only under a 'setup' operation.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][string]$Iso)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Assert-GateBAuthority -Repo $Repo -Operation provision -Guest $VmName
Assert-GateBWorkspace
$Iso = Assert-UnderRoot $Iso
$root = Get-GateBRoot

$specs = @(
    @{ Name = 'GAS-GateB-Linux';   Dir = "$root\Linux";   Cpu = 2; Ram = 4GB; Disk = 40GB; Iso = $Iso;
       Template = 'MicrosoftUEFICertificateAuthority' },
    @{ Name = 'GAS-GateB-Windows'; Dir = "$root\Windows"; Cpu = 2; Ram = 6GB; Disk = 80GB; Iso = $Iso;
       Template = 'MicrosoftWindows' }
)
$specs = @($specs | Where-Object { $_.Name -eq $VmName })
foreach ($s in $specs) { if (Get-VM -Name $s.Name -ErrorAction SilentlyContinue) { throw "$($s.Name) already exists. Stop and report." } }
# The system disk and the 2 GB evidence disk at their maximum sizes, before anything is created.
Assert-GateBStorage -AdditionalBytes ($specs[0].Disk + 2GB) -Step "Create $VmName (fully grown)"
$ids = Join-Path $root 'vm-ids.txt'
foreach ($s in $specs) {
    $vhd = Join-Path $s.Dir "$($s.Name).vhdx"
    New-VM -Name $s.Name -Generation 2 -Path $s.Dir -MemoryStartupBytes $s.Ram `
        -NewVHDPath $vhd -NewVHDSizeBytes $s.Disk -SwitchName 'Default Switch' | Out-Null
    $vm = Get-VM -Name $s.Name
    "$($s.Name) $($vm.Id.Guid)" | Add-Content -Encoding ASCII -LiteralPath $ids
    Set-VM -Name $s.Name -ProcessorCount $s.Cpu -StaticMemory -CheckpointType Standard `
        -SnapshotFileLocation (Join-Path $s.Dir 'Checkpoints') -SmartPagingFilePath $s.Dir `
        -AutomaticStartAction Nothing -AutomaticStopAction ShutDown
    Set-VMFirmware -VMName $s.Name -EnableSecureBoot On -SecureBootTemplate $s.Template
    Add-VMDvdDrive -VMName $s.Name -Path $s.Iso
    Set-VMFirmware -VMName $s.Name -FirstBootDevice (Get-VMDvdDrive -VMName $s.Name)
    $ev = Join-Path $s.Dir "$($s.Name)-Evidence.vhdx"
    New-VHD -Path $ev -SizeBytes 2GB -Dynamic | Out-Null
    Add-VMHardDiskDrive -VMName $s.Name -Path $ev
    # No shared folders: Guest Services (file copy) stays disabled; no Enhanced Session redirection is set up.
    Disable-VMIntegrationService -VMName $s.Name -Name 'Guest Service Interface'
    Set-GateBNetworkPosture $s.Name Offline
    "created $($s.Name) ($($vm.Id.Guid)): $($s.Cpu) vCPU, $([int]($s.Ram/1GB)) GB, $([int]($s.Disk/1GB)) GB dynamic VHDX, 2 GB evidence VHDX, adapter disconnected"
}
'Start ONE VM at a time (Assert-OneActiveGuest); the other guest is provisioned only after this one is exported and removed.'
