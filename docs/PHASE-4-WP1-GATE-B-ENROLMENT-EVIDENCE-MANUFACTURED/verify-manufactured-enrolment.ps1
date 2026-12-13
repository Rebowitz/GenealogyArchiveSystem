# D4-45 CP-08: manufactured-data verification of the enrolment receipt checks (docs/PHASE-4-WP1-GATE-B-ENROLMENT-EVIDENCE-PROCEDURE.md §7).
# Invented values only; reads no live identifier, VM or credential. Writes the receipt to the temp directory.
$ErrorActionPreference = 'Stop'
function Get-Sha([byte[]]$b) { -join ([Security.Cryptography.SHA256]::Create().ComputeHash($b) | ForEach-Object { $_.ToString('x2') }) }
$utf8 = New-Object Text.UTF8Encoding $false
# Manufactured values only.
$machine = Get-Sha ($utf8.GetBytes('MANUFACTURED-MACHINE-IDENTIFIER-0001'))
$guid = '00000000-0000-4000-8000-00000000d445'
$output = "machine_sha256=$machine`n"
$outSha = Get-Sha ($utf8.GetBytes($output))
$receipt = @"
GATEB-ENROLMENT-RECEIPT/1
authorization=D4-999|$('0'*64)
owner_trust_observation_sha256=$('1'*64)
host=MANUFACTURED-HOST|00000000-0000-0000-0000-000000000001
vm=gas-w-manufactured|$guid|2
vm_media=none
guest_identity=00000000-0000-0000-0000-000000000002
guest_name=MANUFACTURED-GUEST
boot=2026-12-13T00:00:00Z|2026-12-13T00:00:00Z
executable=$('2'*64)|$('3'*64)|0000000
command=java -cp <class tree> gateb.identity.MachineDigestMain
captured_start_utc=2026-12-13T00:01:00Z
captured_end_utc=2026-12-13T00:01:02Z
captured_output_sha256=$outSha
captured_output=$($output.TrimEnd("`n"))
machine_sha256=$machine
operator=manufactured|S-1-5-21-0-0-0-1001
witness=manufactured
result=ESTABLISHED
classification=ENROLMENT RECEIPT — ADMISSION OBSERVATION — NOT GATE B EVIDENCE — AUTHORIZES NOTHING
"@ -replace "`r`n", "`n"
$receipt += "`n"
$rBytes = $utf8.GetBytes($receipt)
$fields = @{}
foreach ($l in ($receipt -split "`n")) { if ($l -match '^([a-z0-9_]+)=(.*)$') { $fields[$matches[1]] = $matches[2] } }
function Test-Receipt($f, [string]$out) {
    if ((Get-Sha ($utf8.GetBytes($out))) -ne $f['captured_output_sha256']) { return 'REFUSED captured output digest' }
    if ($out.TrimEnd("`n") -ne $f['captured_output'] -or $f['captured_output'] -ne "machine_sha256=$($f['machine_sha256'])") { return 'REFUSED output/machine mismatch' }
    'OK'
}
function Test-Binding($f, [string]$guestLine) {
    $p = $guestLine.Split('|')
    if ($p.Count -ne 3) { return 'REFUSED malformed' }
    if ($p[1] -ne $f['vm'].Split('|')[1]) { return 'REFUSED VM GUID differs from the receipt' }
    if ($p[2] -ne $f['machine_sha256']) { return 'REFUSED machine digest differs from the receipt' }
    'OK'
}
$bad = $machine.Substring(0, 63) + $(if ($machine[63] -eq 'a') { 'b' } else { 'a' })
"receipt_bytes=$($rBytes.Length) receipt_sha256=$(Get-Sha $rBytes)"
"positive receipt: $(Test-Receipt $fields $output)"
"positive binding: $(Test-Binding $fields "gas-w-manufactured|$guid|$machine")"
"mismatched digest: $(Test-Binding $fields "gas-w-manufactured|$guid|$bad")"
"mismatched GUID: $(Test-Binding $fields "gas-w-manufactured|00000000-0000-4000-8000-000000000bad|$machine")"
"tampered output: $(Test-Receipt $fields ($output.Replace('machine_sha256=', 'machine_sha256 ')))"
"tampered digest char: $(Test-Receipt $fields "machine_sha256=$bad`n")"
$outFile = Join-Path ([IO.Path]::GetTempPath()) "ENROLMENT-RECEIPT-MANUFACTURED.txt"; [IO.File]::WriteAllBytes($outFile, $rBytes); "written=$outFile"
