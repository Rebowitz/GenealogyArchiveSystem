# TEST-ONLY. READ-ONLY status: VM state, checkpoints, disk use against the D4-37 limits.
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
foreach ($n in $VmNames) {
    $vm = Get-GateBVmOrNull $n
    if (-not $vm) { "$n : not created"; continue }
    "$n : $($vm.State); checkpoints: " + ((Get-VMSnapshot -VMName $n | ForEach-Object Name) -join ', ')
    Get-VMHardDiskDrive -VMName $n | ForEach-Object {
        $h = Get-VHD -Path $_.Path
        "  {0}: {1:N1} GB on disk of {2:N1} GB maximum" -f $h.Path, ($h.FileSize/1GB), ($h.Size/1GB)
    }
}
$running = @(@(Get-VM -ErrorAction Stop) | Where-Object { $VmNames -contains $_.Name -and $_.State -eq 'Running' })
if ($running.Count -gt 1) { 'WARNING: both Gate B VMs are running; D4-37 requires sequential operation.' }
# D4-43 CP-05 growth check (read-only): the live projection with every disk fully grown. On a STOP condition: shut the
# running guest down cleanly from inside, export nothing new, delete nothing, and report to the owner.
try { Assert-GateBStorage -AdditionalBytes 0 -Step 'Status (growth check)' -PlanningOnly | Out-Null }
catch { "STOP CONDITION: $($_.Exception.Message)"; exit 1 }
