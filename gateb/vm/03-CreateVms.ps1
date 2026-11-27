# TEST-ONLY. Step 3: creates the two Gate B VMs (Generation 2, dynamic VHDX, Default Switch, checkpoints on).
# A new dynamic VHDX starts small; 4 GB is allowed per VM for its first growth. Every path is given explicitly under F:\GAS-GateB; host-level Hyper-V defaults are not changed.
param([Parameter(Mandatory)][string]$UbuntuIso, [Parameter(Mandatory)][string]$WindowsIso)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
$UbuntuIso = Assert-UnderRoot $UbuntuIso
$WindowsIso = Assert-UnderRoot $WindowsIso
$root = Get-GateBRoot

$specs = @(
    @{ Name = 'GAS-GateB-Linux';   Dir = "$root\Linux";   Cpu = 2; Ram = 4GB; Disk = 40GB; Iso = $UbuntuIso;
       Template = 'MicrosoftUEFICertificateAuthority' },
    @{ Name = 'GAS-GateB-Windows'; Dir = "$root\Windows"; Cpu = 2; Ram = 6GB; Disk = 80GB; Iso = $WindowsIso;
       Template = 'MicrosoftWindows' }
)
foreach ($s in $specs) {
    if (Get-VM -Name $s.Name -ErrorAction SilentlyContinue) { throw "$($s.Name) already exists. Stop and report." }
    Assert-GateBStorage -AdditionalBytes 4GB -Step "Create $($s.Name)"
    $vhd = Join-Path $s.Dir "$($s.Name).vhdx"
    New-VM -Name $s.Name -Generation 2 -Path $s.Dir -MemoryStartupBytes $s.Ram `
        -NewVHDPath $vhd -NewVHDSizeBytes $s.Disk -SwitchName 'Default Switch' | Out-Null
    Set-VM -Name $s.Name -ProcessorCount $s.Cpu -StaticMemory -CheckpointType Standard `
        -SnapshotFileLocation (Join-Path $s.Dir 'Checkpoints') -SmartPagingFilePath $s.Dir `
        -AutomaticStartAction Nothing -AutomaticStopAction ShutDown
    Set-VMFirmware -VMName $s.Name -EnableSecureBoot On -SecureBootTemplate $s.Template
    Add-VMDvdDrive -VMName $s.Name -Path $s.Iso
    Set-VMFirmware -VMName $s.Name -FirstBootDevice (Get-VMDvdDrive -VMName $s.Name)
    # No shared folders: Guest Services (file copy) stays disabled; no Enhanced Session redirection is set up.
    Disable-VMIntegrationService -VMName $s.Name -Name 'Guest Service Interface'
    "created $($s.Name): $($s.Cpu) vCPU, $([int]($s.Ram/1GB)) GB, $([int]($s.Disk/1GB)) GB dynamic VHDX at $vhd"
}
'Start ONE VM at a time (D4-37: the VMs operate sequentially).'
