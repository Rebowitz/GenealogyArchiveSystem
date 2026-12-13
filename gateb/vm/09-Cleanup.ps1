# TEST-ONLY. FINAL OR SCOPED CLEANUP (D4-37 AU-4). Run ONLY after results review, owner acceptance, confirmation that no
# further runs are required, and the owner's approval of the retention receipt (the evidence is permanently preserved).
# Leaves Hyper-V host settings, switches, unrelated VMs and drive mirroring untouched. Nothing is ever removed to
# reclaim storage headroom.
# D4-45 CP-05 (D4-44-IR-02): the deletion population is the verified retention population.
#  * -Mode is explicit: 'full' (every recorded guest, the media, Authority, the exports and the workspace records) or
#    'scoped' (exactly one guest named by -VmName: its VM and guest folder only; media, Authority and Evidence kept).
#    A one-guest full cleanup is never a scoped one, and the mode is never inferred from the number of guests.
#  * gateb.identity.EvidenceMain cleanup-plan admits the cleanup authority for every guest in scope, verifies every
#    retained member (exact, published, manifests, POPULATION.txt, COMPLETE, VOLUME-ROOT.txt and the host ledgers) at the
#    schedule's approved, non-redirected retention destination against the owner-approved receipt
#    (GAS_GATEB_RETENTION_APPROVED; git-backed retention is DEFERRED and refused), refuses an interrupted or conflicting
#    earlier cleanup (reporting its exact plan and outcomes), and derives an immutable, digest-identified deletion plan:
#    the exact VMs (name and GUID), the exact files (path, size and identity) and the directories to remove when empty.
#  * The operator confirms the plan digest; the resource admission runs after that confirmation; cleanup-start
#    re-derives the plan and refuses unless it is byte-identical, then preserves it at the destination and appends
#    CLEANUP-STARTED to <destination>\<schedule>\cleanup-ledger.txt.
#  * This script consumes the preserved plan line by line: each target's identity is re-checked immediately before its
#    removal and each outcome is appended with the plan digest and line. There is no recursive delete and no scope
#    logic of its own; any deviation stops with the ledger open (no automatic retry).
# The body is Invoke-GateBCleanup in GateBVm.psm1.
param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][ValidateSet('full', 'scoped')][string]$Mode,
      [ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Invoke-GateBCleanup -Repo $Repo -Mode $Mode -VmName @($VmName | Where-Object { $_ }) -Script $PSCommandPath
