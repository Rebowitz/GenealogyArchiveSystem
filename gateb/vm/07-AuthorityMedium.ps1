# TEST-ONLY. D4-42 FC-05, corrected under D4-43 CP-04: builds the read-only AUTHORITY MEDIUM for one Gate B guest and
# attaches it to the stopped VM. Guests are offline, so this optical image is their only channel for the owner-approved
# digest of the persistent-preparation record (gateb.guard.OwnerDigestChannel, guest side).
#
# Exact validated-byte handoff (D4-43 23): the medium carries EXACTLY the record bytes the host guard admitted for
# operation 'authority' (verified by the guard against the owner's repository variable; handed over by the guard as
# ADMITTED record_base64 and re-verified against ADMITTED record_sha256 by ConvertFrom-GateBGuardOutput). This script
# never reads the record file, so a record replaced after validation is never transferred. The medium descriptor
# (GASPV/MEDIUM.txt) is produced by the guard and checked: it binds the record identity, generation, stage, guest,
# enrolled machine, record digest and expiry.
#
# Construction: staged under the workspace, written as <name>.iso.partial, verified to carry the exact record,
# descriptor and digest bytes, then renamed. A failed or interrupted construction leaves the .partial file (an
# attributable incomplete attempt, never attached, and it stops cleanup). Attachment: exactly one authority medium,
# whose path and SHA-256 are re-verified after attachment. Every step is written to Authority\attachments.txt
# (BUILD-STARTED, BUILD-FAILED, ATTACH-FAILED, ATTACHED with VM GUID, generation, record, digests); export later
# requires that each guest admission names an ATTACHED medium of that VM. Nothing here runs a recorder.
# ISO 9660 + Joliet via the Windows built-in IMAPI2 file-system image COM component (no new dependency).
# D4-45 CP-03 (adjacency): the resource admission (16 MiB, bound to 'authority' and this guest) precedes the first
# mutation: nothing, not even the Authority folder or a ledger line, is created before it. The body is
# Invoke-GateBAuthorityMedium in GateBVm.psm1.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Invoke-GateBAuthorityMedium -Repo $Repo -VmName $VmName
