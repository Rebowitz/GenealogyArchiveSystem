# TEST-ONLY. READ-ONLY status: VM state, checkpoints, disk use against the D4-37 limits.
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
foreach ($n in $VmNames) {
    $vm = Get-VM -Name $n -ErrorAction SilentlyContinue
    if (-not $vm) { "$n : not created"; continue }
    "$n : $($vm.State); checkpoints: " + ((Get-VMSnapshot -VMName $n | ForEach-Object Name) -join ', ')
    Get-VMHardDiskDrive -VMName $n | ForEach-Object {
        $h = Get-VHD -Path $_.Path
        "  {0}: {1:N1} GB on disk of {2:N1} GB maximum" -f $h.Path, ($h.FileSize/1GB), ($h.Size/1GB)
    }
}
$running = @(Get-VM -Name $VmNames -ErrorAction SilentlyContinue | Where-Object State -eq 'Running')
if ($running.Count -gt 1) { 'WARNING: both Gate B VMs are running; D4-37 requires sequential operation.' }
Assert-GateBStorage -AdditionalBytes 0 -Step 'Status'
