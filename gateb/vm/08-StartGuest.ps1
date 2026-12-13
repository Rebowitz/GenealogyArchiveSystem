# TEST-ONLY. D4-44 CP-03 (D4-43-IR-03): starts (or restarts) ONE Gate B guest, only under its separately approved
# operation (setup, record or resume) and only after the transition's own admission: the guest is the recorded one,
# no other Gate B guest is active, the network posture is the operation's (Setup only for 'setup', otherwise Offline),
# the configuration is the approved one, and the strict resource admission holds with this guest active (its disks at
# full growth and its saved-state reserve, against the effective limits of the admitted record). Nothing is deleted or
# resized to make room.
# D4-45 CP-02 / CP-03:
#  * Starting a guest is a host step: the guard admits it without a schedule (GAS-P4-034: 'record' and 'resume' starts
#    were never admissible under D4-44).
#  * A 'record' or 'resume' start names the scheduled attempts it launches (-Attempt <case>/a<N>, from the procedure's
#    schedule). Before Start-VM, gateb.identity.EvidenceMain register validates them against the owner-approved schedule
#    and appends a durable LAUNCHED registration to Authority\attachments.txt. Export requires a registration for every
#    attempt with evidence; a registered attempt that left no evidence is preserved as UNRESOLVED-NO-GUEST-EVIDENCE.
#  * A -Restart (the reboot within a registered attempt) registers nothing.
#  * A Saved guest is refused explicitly: Saved-state resume is DEFERRED and UNSUPPORTED.
# The body is Invoke-GateBStartGuest in GateBVm.psm1.
param([Parameter(Mandatory)][string]$Repo,
      [Parameter(Mandatory)][ValidateSet('GAS-GateB-Linux', 'GAS-GateB-Windows')][string]$VmName,
      [Parameter(Mandatory)][ValidateSet('setup', 'record', 'resume')][string]$Operation,
      [ValidatePattern('^[a-z0-9][a-z0-9-]{0,39}/a[1-9][0-9]?$')][string[]]$Attempt = @(),
      [switch]$Restart)
Import-Module (Join-Path $PSScriptRoot 'GateBVm.psm1') -Force
Assert-Elevated
$ErrorActionPreference = 'Stop'
Invoke-GateBStartGuest -Repo $Repo -VmName $VmName -Operation $Operation -Attempt $Attempt -Restart:$Restart -Script $PSCommandPath
