# Gate B Preparation-Control Subsystem Design (D4-46 Assignment 3)

> **PROPOSED DESIGN — NOT APPROVED FOR IMPLEMENTATION**
>
> This document proposes a design. It is not an approved implementation specification. It does not authorize
> corrective implementation, persistent operations, live trust verification, credentials, enrolment, recording, export,
> retention, cleanup, cloning or calibration. It has **not** been independently reviewed. The independent review is
> D4-46 Assignment 4, which has not yet been commissioned. Owner design approval is pending. Nothing here changes any
> engineering finding disposition: the register stays at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).

## 0. Identification

| Item | Identity |
|---|---|
| Accepted governing baseline | `b2cbd5836e9a761e9a971c76abb035cea06a5740` (published `origin/phase-4`; owner-accepted, D4-46T) |
| Accepted feasibility administrative baseline | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` (owner-accepted within its reviewed scope, D4-46T) |
| Executable baseline inspected | `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed` (D4-45 final executable baseline). Every change since it to `d36e324` and to this document's parent touches only documentation, `.gitattributes` or one `test-evidence` CSV, so the `gateb/` source inspected at the working tree is byte-identical to the baseline. |
| Assignment 3 authorization | D4-46V (2026-12-14): Concentrated Preparation-Control Subsystem Design Review, **design only** (D4-45H escalation) |
| Acceptance record (parent commit) | [`PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md`](PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md) |
| Targeted findings | D4-43-IR-02 (MAJOR), D4-43-IR-03 (MAJOR), D4-44-IR-02 (BLOCKING at baseline). All three are PARTIALLY CLOSED and remain so. |
| Defining review | [`PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md), CP-02, CP-03, CP-05; "Resource planning and seven deferred mechanisms"; "Readiness, design escalation and next decisions" |

Accepted governing documents (at `b2cbd58`):

| Document | Blob | Bytes | SHA-256 |
|---|---|---:|---|
| `PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`, corrected Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| `PHASE-4-WP1-GATE-B-PLAN.md`, corrected Revision 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| `PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |
| `PHASE-4-DECISIONS.md` (governing register) | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |

**Classification of statements.** Each conclusion here carries one of these tags:

| Tag | Meaning |
|---|---|
| **[FACT]** | Verified current implementation fact, with a source reference at the executable baseline. |
| **[REQ]** | Accepted governing requirement or accepted owner decision. |
| **[PROP]** | Proposed design decision of this document; not approved. |
| **[OWNER]** | Owner decision still required (see §26, SD-DEC-nn). |
| **[SRC-EXP]** | Source-derived expectation: what the source implies would happen. It was not executed. |
| **[EMP]** | A question that needs future empirical evidence. |

Line references are to the files at the executable baseline. `GateBVm.psm1` is `gateb/vm/GateBVm.psm1`; Java
classes are under `gateb/src/gateb/`.

---

## 1. Executive design recommendation

**Recommendation [PROP]: Alternative B, "closed-scope succession".** The current single-schedule mechanisms are kept
and extended into one explicit transition model, which a single host ledger contract records. It has five elements.

1. **Bounded scopes.** Each guest's preparation runs in its own bounded scope. A scope is one schedule under one record
   generation for recording, export, preservation and retirement, preceded by its own provision-stage generation. No
   scope continues, adopts or relabels another scope's attempts or resources. The D4-45D refusal of `supersedes` and of
   foreign launch history remains unchanged.
2. **Scope closure.** After a scope's evidence has been exported, independently preserved and the scope fully retired,
   the scope ends in one new immutable record: **`SCOPE-CLOSURE`**. A successor scope may begin only by naming each
   predecessor's closure digest in its own owner-approved schedule. That is succession by **closure**, not
   continuation. Final closeout is a closure of `kind=final` that covers every scope.
3. **Launch-bound attempts (D4-43-IR-02).** The host's durable `LAUNCHED` registration is carried to the guest on the
   read-only authority medium, which is built **per launch** (`medium_format=2`). Every guest recorder admission then
   requires its attempt and operation to appear in that launch registration, and records the launch digest in its
   admission file. Restart, resume, direct invocation in an already-running guest and every other entry path consume
   the same registration or refuse before any evidence-producing effect.
4. **Committed transitions (D4-43-IR-03).** Every `gateb/vm` transition runs as one **committed transition** under one
   frozen admitted authority identity (record digest, generation, operation, guest, schedule digest, validity end).
   - Java commits the transition and holds a workspace transition lock.
   - Every actual effect is preceded by an adjacent boundary check and followed by a durable settlement line.
   - Storage-increasing effects re-observe resources immediately before they run.
   - Destructive effects run only as an exact committed batch, the confirmed plan, with per-effect settlement.
   - An expired, withdrawn or replaced authority stops the transition at the next effect boundary.
5. **Exact retirement (D4-44-IR-02).** The deletion plan enumerates every direct **and indirect** effect: VM
   unregister, checkpoint, disk-chain, medium, file and directory. The plan has no combined "remove VM" effect. An
   unresolved registered attempt blocks retirement of its source unless the owner-approved preservation receipt carries
   an explicit disposition for it. Interrupted retirement is stopped and then reconciled, with no automatic retry of an
   ambiguous destructive effect. Abandoned provisioning has its own narrow provision-stage retirement operation.

**Principal reason [PROP].** The intended lifecycle cannot keep both guests' resources at once within the 140 GiB
ceiling: modeled coexistence needs 156 GiB (§17.3). So the Linux scope must be retired before the Windows scope is
provisioned. Windows provisioning also needs a provision-stage record of its own, which is a new generation. The
lifecycle is therefore inherently multi-generation. Its predecessor scopes are retired, not continued. Alternative B
handles that shape with:
- one small new record (closure);
- version increments of four existing contracts;
- no general cross-generation continuation, workflow engine, database or service.

Alternative A (one unified campaign) needs either one long-lived broad authority, which weakens narrow authority, or
general cross-generation continuation, which is deferred under D4-45D. Alternative C (a narrower extension under a
single schedule) is infeasible within the resource ceiling and cannot enrol the Windows guest before it exists (§5).

**What this design does not claim.** It is not implementation, and it closes no finding. Every closure criterion in
§25 needs future corrective implementation, independent review and, where stated, actual owner-authorized operational
evidence.

---

## 2. Scope and exclusions

**In scope.** These are the three targeted findings and the preparation-control subsystem they concern:
- the authority guard composition;
- schedule, attempts and recorders;
- authority media;
- host transitions 01–09;
- resource admission;
- export, preservation receipt, retirement plan and cleanup;
- provisioning recovery;
- enrolment receipt binding;
- sequential Linux and Windows lifecycle closure.

**Out of scope.** Any redesign of:
- Architecture C;
- the product (`src/`);
- the installer (`deploy/`);
- formal proof harnesses (Proofs 1–3, AU-9);
- hosted CI;
- trust verification procedures beyond the binding points in §11;
- clone and stalled-copy calibration mechanics, which have their own separate obligations (§16, §18);
- the thirteen broader partial findings, except where §3.3 names a dependency.

**Exclusions honoured [REQ, D4-46V §31].** For this document:
- No source, test, script, workflow or configuration file was changed.
- No test, SQL or CI was executed.
- No VM, medium, credential, enrolment, recording, export, retention or cleanup operation was performed.
- Nothing was purchased.

All arithmetic is modeled. Every scenario in §21 is a walkthrough, not an execution.

---

## 3. Governing requirements and finding traceability

### 3.1 Targeted findings: what each requires (from the D4-45 review)

| Finding | Residual defect stated by the reviewer | Design response (section) |
|---|---|---|
| **D4-43-IR-02** (MAJOR) | (a) The recorder-side admission (`PersistentRequests` admit/openAttempt) does not consume an admitted launch registration. (b) An already-running guest can invoke a recorder independently of host registration. (c) A restart asserts that it continues a registered attempt without checking which one. (d) A batched launch does not bind later phases, direct calls or resume. (e) An interrupted invocation without evidence is invisible. (f) Export refusal comes too late to establish admissibility. (g) A registered tail without evidence is UNRESOLVED and can coexist with export COMPLETE. (h) The receipt carries UNRESOLVED without requiring an explicit disposition before destroying the only source. | Launch-bound attempts §9. Completeness concepts §9.5. Unresolved disposition §13.4. |
| **D4-43-IR-03** (MAJOR) | (a) `Invoke-GateBStartGuest` performs a separately authenticated Java registration, posture and configuration before Start/Restart. (b) `Invoke-GateBCleanup` re-authenticates through `cleanup-start` after the resource admission. (c) No comparison consumes the same `admitted_sha256` at the final mutation. (d) A workflow can span authority expiry or record rollover. (e) Grouped VM removals and implicit merges run under an earlier admission. (f) Define commitment points, freeze the admitted record identity across components, and either re-observe at the effect boundary or prove a bounded reserved batch, including merge effects. | Committed transitions §10. Effect boundaries §10.2. Batch §10.3. Expiry and rollover §10.4. |
| **D4-44-IR-02** (BLOCKING at baseline) | (a) The one-schedule deletion verifier cannot account for an earlier accepted scope in a sequential Linux-to-Windows lifecycle. (b) Preserving the Linux export makes the later full cleanup refuse. (c) A VM entry authorizes stop, checkpoint deletion or merge and unregister through one combined effect. (d) Checkpoint effects are not enumerated or rechecked. (e) Required: an attributable closed lifecycle state for the predecessor scope, independently verifiable receipts, and one exact authorized transition set. (f) Not to be solved by altering history, broad cleanup or handing prior evidence to the current schedule. | Closure §12.5, §16. Exact effects §14. Reconciliation §15. |

The D4-44-IR-01 residual noted in CP-04 also applies: "absence of cleanup under provision still strands an interrupted
or abandoned first stage". The provisioning recovery in §14.6 addresses it.

### 3.2 Governing requirements consumed (summary; full preservation table in §28)

| Ref | Requirement | Where honoured |
|---|---|---|
| R-1 | Named persistent authorization: the owner-approved record with a digest from the owner channel. Results are labelled `PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE`. No AU-9, network-filesystem, Gate C or WP2 authority. | Retained unchanged §7, §10 |
| R-2 | Resource limits: ceiling 140 GiB = 150,323,855,360 B; floor 30 GiB = 32,212,254,720 B; one active guest; 5 GiB = 5,368,709,120 B headroom; stricter authenticated limits apply. | §10, §17 |
| R-3 | Checkpoint-free Windows procedure; at most one Linux checkpoint under `checkpoint` | §14, §17 |
| R-4 | D-8 identity and Linux exclusion schedules; V-H(5); V-H(6) clone lineage (a rebuild is not a clone) | §16 |
| R-5 | D4-45D: cross-generation successor continuation is deferred; `supersedes` refuses | §12.5, §18.1 |
| R-6 | D4-46F trust preparation: Model A for admission-only work; Model B before evidence-bearing work and independently approved retention; Model C deferred | §11 |
| R-7 | Git-backed retention refused (owner-channel receipt only) | §13, §18.4 |
| R-8 | Saved-state resume refused (D4-45 CP-03) | §18.2 |
| R-9 | Architecture C, Gate A, complete-token comparisons, Proof 2(f)/(q), AU-5/6/7/9, OD-R5, OD-R10, B-7 deferral, W16 evidence | §28 (untouched by this subsystem) |

### 3.3 Broader partial findings: dependencies only (none claimed closed)

| Finding | Relationship to this design |
|---|---|
| GB-IR-01, GB-IR-03, GB-IR-06 | The Gate B plan- and contract-level preparation residuals. This design supplies preparation-control mechanisms they depend on; it does not change their criteria. |
| PREP-001, PREP-006, PREP-007, PREP-009, PREP-011 | Persistent-preparation procedure residuals: persistent schedules, evidence classification, identity and preparation sequencing. Their closure depends on actual owner-authorized preparation that this design enables but does not perform. |
| GAS-P4-007 | Evidence and result classification discipline. §9.5 adds distinct completeness statuses, consistent with it. |
| GAS-P4-008 | Installer and operational scope. Untouched. Preserved by I-7. |
| GAS-P4-012, FP-IR-01 | Owner channel and persistent authority trust. §11 preserves the channel. Model B verification remains a prerequisite. |
| GAS-P4-017 | Clone and V-H(6) lineage. §16.4 preserves it. Clone stays deferred. |

---

## 4. Current implementation and authoritative-state inventory (SD-01)

### 4.1 Components traced [FACT]

| Component | Path and principal symbols | Role |
|---|---|---|
| Persistent guard | `guard/PersistentGuard.java`: `Request` :130, `Verdict` :137, `parse` :207, `mediumProblem` :248, pure `evaluate` :281–445, real-path `evaluate` :448/:461–493, `require` :496 | Record admission. Stage contract (:331, :355–362). Host and guest split (:421–440). Executable binding (:394–416). Schedule binding (:481–492). |
| Request builder, admission and attempts | `identity/PersistentRequests.java`: `requestFor` :35, `highWaterFile` :84, `admit` :114–138, `admissionLine` :141, `openAttempt` :206–254, `requireInAttempt` :257, `lastPhase` :268, `closeAttempt` :278/:283 | The single admission entry. Generation high-water. Guest attempt opening. `ADMISSION-<phase>.txt` and `STATUS` (create-new, DSYNC). |
| Schedule and retention contract | `guard/EvidenceSchedule.java`: `parse` :170, `bindingProblem` :347, `parseRecording` :403, `admissionProblem` :420–480, `applicableAttachments` :535, `launchLine` :550, `registered` :562–590, `registrationProblem` :593–637, `population` :653ff (UNRESOLVED branch :717–722), `receiptText` :924, `Plan`/`planText` :937–941, `cleanupLedgerProblem` :957 | The schedule population and attempt rules. Launch registration. Export population. Receipt and plan forms. |
| Host evidence verifier | `identity/EvidenceMain.java`: `run` :78, `admitWithSchedule` :103, `register` :123–147, `exportVerify` :150, `verifyExport` :162, `retention` :202, `verifyRetention` :307 (scoped one-guest :313; export COMPLETE check :343), `plan` :439–541 (scoped evidence check :482; full branch :491; workspace children :518), `walk` :545 | `register`, `export-verify`, `receipt`, `cleanup-plan`, `cleanup-start` |
| Owner channel | `guard/OwnerDigestChannel.java`: `HOST`/`GUEST` :62–63, pinned `GH` :70, medium constants :71–77, `Medium` :96, `Reading` :100, `runBounded` :247, `host()` :381 | The `GAS_GATEB_PV_APPROVED` host channel. The `GASPV` optical guest channel. |
| Host CLI entry | `identity/PersistentGuardMain.java` :29 (calls `PersistentRequests.admit`, host side) | Called by `Assert-GateBAuthority` |
| Read-only identity helpers | `identity/MachineDigestMain.java` (prints `machine_sha256`; needs no authority). `identity/PersistentBindingMain.java` (prints build, scripts and JDK bindings). | Enrolment observation and record preparation |
| Guest recorders (evidence-producing) | `identity/VmIdentityRecord.java` :71 (`D-8-identity`/`record`), :76 `requireInAttempt`, :217 `closeAttempt`. `identity/VmVhRecord.java` :44 (`<schedule>`/`record`), :47, :78/:81. `maint/FreezeCli.java` :31 (`D-8-linux-exclusion`), :62/:73/:77. | Each calls `PersistentRequests.admit(..., hostSide=false, ...)` |
| Host module | `vm/GateBVm.psm1`: limits :7–12; `Get-GateBEffectiveLimits` :52; `Get-GateBInventory` :87–181; `Test-GateBVmIdLines` :185; `Assert-GateBStorage` :213–250; `Test-GateBAdmission` :254; `Assert-GateBVm` :337; `Assert-GateBAuthority` :381–397; `Invoke-GateBEvidenceMain` :401; `ConvertFrom-GateBGuardOutput` :416; `Test-GateBMediumDescriptor` :438; `Add-GateBLedgerLine` :462; `Test-GateBAttachmentProvenance` :655; `Complete-GateBExport` :673; `Get-GateBEffects` :731–752 (`RemoveVm` :743); `Invoke-GateBAdmission` :755; `Invoke-GateBCreateVm` :769–791; `New-GateBGuest` :795–815; `Invoke-GateBAuthorityMedium` :820–896; `Invoke-GateBStartGuest` :903–933; `Invoke-GateBCleanup` :942–1031 | All host transitions |
| Scripts | `vm/00-Preflight.ps1`, `01-CreateFolders.ps1`, `02-VerifyMedia.ps1`, `03-CreateVms.ps1`, `04-Status.ps1`, `05-Checkpoint.ps1` (calls `Assert-GateBAuthority`/`Assert-GateBStorage` directly, :12–26), `06-ExportEvidence.ps1`, `07-AuthorityMedium.ps1`, `08-StartGuest.ps1`, `09-Cleanup.ps1` | 03/07/08/09 are thin wrappers over the module. 05 and 06 contain their own logic. |

### 4.2 As-is lifecycle [FACT unless tagged]

| # | Transition (script) | Initiator → authorizer | Durable records read → written | Identity population | Resource observation | Actual effect | Settlement observation | Refusal and interruption | Recovery path |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Workspace (01) | operator → `provision`-stage authority | → `workspace.id` (written once) | volume UniqueId | planning only | folders | none | throws before creating | none needed |
| 2 | Media (02) | operator → `media` | record `media=` → none | ISO SHA-256 | planning | none (verification) | n/a | refuses | n/a |
| 3 | Create guest (03) | operator → `provision` (stage=provision, `schedule_sha256=none`) | `vm-ids.txt` (lineage) → `vm-ids.txt` lines appended **after** each creation (`New-GateBGuest` :799–800, :809) | name, VM GUID, system/evidence disk ids | `Invoke-GateBAdmission` immediately before (:788): disk max + 2 GiB + RAM | `New-VM`, `Set-VM`, firmware, DVD, `New-VHD`, attach, integration, posture | `Assert-GateBVmConfiguration` at the end (:813) | Refuses before creation. **Interrupted between `New-VM` and the `vm-ids.txt` append: the VM exists unrecorded**, so later inventory reports it as "registered but not recorded" (:153). | **None**: `cleanup` is outside `PROVISION_OPERATIONS` (`PersistentGuard.java:110`) |
| 4 | Setup start (08 `setup`) | → `setup` | none registered | name, GUID | admission with `-StartsGuest` (:922) | posture `Setup`, `Start-VM` | none | refuses Saved (:918) | n/a |
| 5 | Enrolment observation | operator runs `MachineDigestMain` in the guest | → printed digest. The external witnessed receipt is a documented procedure, not a code path. | machine digest | none | none (read-only) | n/a | n/a | n/a |
| 6 | Authority medium (07) | → `authority` (stage=record) | admitted bytes and descriptor → `Authority\attachments.txt` (`BUILD-STARTED`, `BUILD-FAILED`, `ATTACH-FAILED`, `ATTACHED`) and `vm-ids.txt` `-Authority` line | record, generation, guest, machine, descriptor digest | admission 16 MiB immediately before (:837) | ISO build, read-only flag, DVD replace and attach | hash of the attached image (:888); `ATTACHED` | `.partial` kept on failure | none (a partial blocks cleanup) |
| 7 | Record or resume start (08) | → `record`/`resume`; then **a second admission** inside `EvidenceMain register` | ledger → `LAUNCHED` (Java, DSYNC, read-back) | case/attempt list, VM GUID, schedule digest | admission (:922) **before** registration, posture and configuration | `Start-VM` | none | refuses Saved, refuses non-Off | the registered attempt stays visible as UNRESOLVED |
| 8 | Restart (08 `-Restart`) | → `record`/`resume` | **none read**. "Continues the attempt already registered" is asserted, not checked (:909–911). | name | admission (:922) | `Restart-VM` | none | refuses unless Running | none |
| 9 | Guest recording | the guest operator runs a recorder → **guest-side admission** (`PersistentRequests.admit`, `hostSide=false`) | medium (record, descriptor) and evidence volume → `ADMISSION-<phase>.txt`, members, `STATUS` | schedule, case, attempt, phase, recorder class, machine | none | evidence files | `STATUS` (absent means INTERRUPTED) | refuses per `admissionProblem`. **Does not read any launch registration** (:206–254). | the next attempt or a resume |
| 10 | Checkpoint (05, Linux only) | → `checkpoint` | → `vm-ids.txt` `-Checkpoint` lines **after** `Checkpoint-VM` | disk ids | `Assert-GateBStorage` directly (:19) with full virtual sizes | `Set-VM`, `Checkpoint-VM` | configuration re-assert | refuses Windows | none |
| 11 | Export (06) | → `export`; then **a second admission** inside `export-verify` | evidence volume → `Evidence\<label>\` (`INCOMPLETE`, `exact`, `published`, manifest, `VOLUME-ROOT.txt`, `POPULATION.txt`, `COMPLETE`) | schedule label, disk id, volume layout | `Assert-GateBStorage` with 2× disk (:50) | read-only mount, copy, sanitize | manifest re-verification and `export-verify` | stays INCOMPLETE and is preserved | **none**: an existing destination refuses (:48); a retry is impossible without deleting |
| 12 | Receipt (`EvidenceMain receipt`) | → `cleanup` per guest | exports and destination → receipt file for owner review | mode, guests, members | none | writes the receipt | the owner sets `GAS_GATEB_RETENTION_APPROVED` | refuses on any problem | n/a |
| 13 | Cleanup (09) | → `cleanup` per target (:962) **before** the plan; `cleanup-plan` and `cleanup-start` **re-admit** | plan, receipt, ledgers → plan file (create-new) and cleanup ledger (`CLEANUP-STARTED`, `REMOVED-VM`, `DELETED`, `REMOVED-DIR`, `REMOVED-WITH-VM`, `CLEANUP-COMPLETED`) | VM GUIDs, file size and identity, directories | admission **after** confirmation, **before** `cleanup-start` (:973) | **`RemoveVm` = `Remove-VMSnapshot` + merge wait + `Remove-VM`** (:743); file and directory deletes | ledger line per effect, PowerShell `Add-Content` (not write-through) | stops with the ledger open | **none**: an open ledger refuses every later cleanup (`cleanupLedgerProblem` :957) |

### 4.3 Authoritative-state inventory [FACT]

| Fact | Current authoritative source | Producer | Consumers | Defect class |
|---|---|---|---|---|
| Campaign / overall preparation identity | **None** | — | — | Missing |
| Schedule identity | `gateb/PERSISTENT-SCHEDULE.authorization` (`EvidenceSchedule.FILE`), digest-bound by the record key `schedule_sha256` | owner (preparation) | guard, recorders, export, receipt, plan | Sound (single generation) |
| Stage identity | record `stage=` | owner | guard | Sound |
| Attempt identity | **Two sources**: host `LAUNCHED attempts=` (ledger) and guest `ADMISSION-<phase>.txt` and `STATUS`. Joined only at export. | Java `register`; guest `openAttempt` | `population` | **Duplicated**, not joined at the effect |
| Operation identity | record `operations=`; the request | owner; caller | guard | Sound per call; **not frozen across the calls of one transition** |
| Authority generation | record `generation=`; high-water files (host `F:\GAS-GateB\admitted-generations.txt`, guest `.git/gateb-authority-generation`) | owner; `admit` | guard | Sound |
| Admitted authority digest | the owner channel value, then `Verdict.recordSha256`; PowerShell `admitted_sha256` | guard | PowerShell admission (:57) | **Re-derived per Java call**; never compared across calls (IR-03) |
| Guest identity | record `guests=`, schedule `guest=` (with VM GUID), `vm-ids.txt` | owner; 03 | guard, inventory | Sound, but the `vm-ids.txt` line is written after the effect |
| Machine identity | record and schedule guest machine digest | owner (from the witnessed observation) | guard (guest side) | **Enrolment receipt not bound** (deferred) |
| VM identity | `vm-ids.txt` `<name> <GUID>` (last line current) | 03 (PowerShell) | inventory, plan | Written after the effect; `-Retired` handling is ambiguous in PowerShell target derivation (§4.4 G-11) |
| Medium identity | `vm-ids.txt` `-Authority <iso sha> <record sha>`; ledger `ATTACHED ... descriptor_sha256=` | 07 | export provenance, plan | Sound |
| Resource inventory | **None durable**: observed live by `Get-GateBInventory`; printed only | — | admission | An observation, correctly not authoritative; **not bound to the effect** (IR-03) |
| Enrolment receipt | external receipt (procedure); **no repository or guard binding** | witness and owner | none | **Missing** binding (deferral 7) |
| Launch registration | ledger `LAUNCHED` | Java `register` | export (`registered`) | **Not consumed by the guest** (IR-02) |
| Evidence member identity | guest files, then export `SHA256SUMS-exact.txt`, then receipt member lines | recorder; 06; `receipt` | plan | Sound |
| Export population | `POPULATION.txt` (verifier output) and `COMPLETE` | 06 / `export-verify` | `verifyRetention` | **`COMPLETE` conflates** export byte completeness with population; unresolved coexists (IR-02 g) |
| Preservation status | owner-approved receipt digest (`GAS_GATEB_RETENTION_APPROVED`) plus destination re-verification | owner; `verifyRetention` | plan | Sound for one scope; **no cross-scope status** |
| Retirement authorization | operator confirmation of the plan digest plus receipt | operator | `cleanup-start` | Combined VM effect hides indirect effects (D4-44-IR-02) |
| Cleanup effect status | cleanup ledger at the destination | PowerShell (`Add-GateBLedgerLine`) | `cleanupLedgerProblem` | **Not write-through**. No indeterminate classification. Restart refused with no reconciliation. |
| Final closeout status | **None** | — | — | **Missing** |

### 4.4 Gaps identified (inputs to the design) [FACT or SRC-EXP as tagged]

- **G-01 [FACT].** `PersistentRequests.openAttempt` (:206–254) and `EvidenceSchedule.admissionProblem` (:420–480) use only the schedule, the recording identity and the guest's own attempt directories. There is no input from the host registration. (IR-02 a, b, d)
- **G-02 [FACT].** `Invoke-GateBStartGuest -Restart` registers nothing and checks no registration (:909–911, :923).
- **G-03 [FACT].** One host transition performs several independent admissions:
  - 08: `Assert-GateBAuthority` then `EvidenceMain register` → `admitWithSchedule`;
  - 06: `Assert-GateBAuthority` then `export-verify`;
  - 09: per-target `Assert-GateBAuthority`, then `cleanup-plan`, then `cleanup-start`, each re-admitting per guest (`EvidenceMain.java:218–223`).

  No call compares its admitted digest with the first one. (IR-03 c)
- **G-04 [FACT].** Expiry is checked by the guard (`PersistentGuard.java:385`) and by the resource admission (`GateBVm.psm1:82`) at admission time only. No check precedes the later effects of the same transition (`Start-VM` :931, `RemoveVm`, file deletes). (IR-03 d)
- **G-05 [FACT].** `RemoveVm` (:743) composes snapshot removal, an implicit merge, a merge wait loop and `Remove-VM` into one plan line `vm=<name>|<guid>`. (D4-44-IR-02 c, d)
- **G-06 [FACT].** `Add-GateBLedgerLine` (:462) uses `Add-Content`, which has no write-through or flush guarantee. The Java ledger writes use `DSYNC`. Durability is inconsistent across languages.
- **G-07 [FACT].** `vm-ids.txt` lines are appended after the effects they describe: `New-GateBGuest` :799–800, :809; `05-Checkpoint.ps1` :22–24. A crash in between leaves an unattributed resource.
- **G-08 [FACT].** The provision stage admits only `media`, `provision`, `setup` (`PersistentGuard.java:110`). No retirement exists for an abandoned or partial provisioning (the D4-44-IR-01 residual).
- **G-09 [FACT].** An existing export destination refuses (`06-ExportEvidence.ps1:48`: "already exists; evidence is never overwritten"). An INCOMPLETE export cannot be retried or superseded, and a full cleanup refuses it (`EvidenceMain.java:343`, :509).
- **G-10 [FACT].** A scoped plan (`EvidenceMain.java:482–490`) covers the guest folder only. The scope's local export `Evidence\<label>` and its `Authority\*.iso` remain. A later full plan under another schedule treats `Evidence\<other label>` as unexpected and refuses (:509).
- **G-11 [SRC-EXP].** `Invoke-GateBCleanup -Mode full` derives its targets as every name with a current id (:958). `Get-GateBCurrentId` ignores `-Retired` lines (:316–320), so a retired Linux guest is still a full target. Under a Windows-only record, the per-target `cleanup` authority for Linux would then refuse ("guest not named by the record"). That is a second refusal of the sequential final cleanup.
- **G-12 [FACT].** The receipt carries attempt classifications, including UNRESOLVED. No field requires an explicit owner disposition before the source is retired (`EvidenceMain.java:340–361`; IR-02 h).
- **G-13 [FACT].** No closed-scope state, closure record or final closeout record exists.
- **G-14 [FACT].** The enrolment receipt is not bound to the record, schedule or medium (the deferral is documented in the D4-45 review, CP-08).
- **G-15 [FACT, observation].** The class comment of `PersistentGuard.java` at :50–54 (D4-42 FC-05) still says `stage=provision` admits "media, provision, setup, authority, export (enrolment statements) and cleanup". The D4-45 text at :79–91 and the code at :110 and :355 admit only media, provision and setup. This is a source-comment inconsistency, not a behavioural one. It is recorded here and in `issues.md` as a builder observation, without a finding identifier.
- **G-16 [FACT].** `05-Checkpoint.ps1` bypasses the `Get-GateBEffects` composition: it calls `Assert-GateBAuthority` and `Assert-GateBStorage` directly. Its effects therefore have no production-composition seam.

**Producers and consumers by finding.**
- IR-02: `register` and `launchLine` produce; `openAttempt` (does not consume), `population` and `registered` (consume) and the recorders take part.
- IR-03: `Assert-GateBAuthority`, `Invoke-GateBAdmission`, `Assert-GateBStorage`, `EvidenceMain` `admitWithSchedule` and the effect script blocks of `Get-GateBEffects`.
- D4-44-IR-02: `verifyRetention`, `plan`, `cleanup-start`, `Invoke-GateBCleanup`, `RemoveVm`, `cleanupLedgerProblem`, the receipt and `vm-ids.txt`.

---

## 5. Architectural alternatives and evaluation (SD-02)

### 5.1 The three alternatives

**Alternative A: unified preparation campaign with bounded stages.**
- A durable campaign record `CAMPAIGN-<id>`, owner-approved through the owner channel, names the whole Linux and Windows sequence. It also names the stages (Linux provision, Linux record, Linux retire, Windows provision, Windows record, final retire) and the evidence population.
- Each stage's authority record names `campaign=<id>:<sha>`.
- Evidence of every stage belongs to the campaign. Final cleanup is one campaign-scoped operation that can delete every campaign resource after a campaign receipt.
- Attempt identities are `<campaign>/<case>/a<N>`.

**Alternative B: separate scopes with closed-scope succession (recommended).**
- Each scope keeps its own schedule and generation, exactly as today.
- A scope ends only through an immutable `SCOPE-CLOSURE` record. The closure is produced after export, owner-approved preservation and complete scoped retirement. It names the preserved population, the receipt, the retirement plan and ledger, and the append-only host ledger prefix.
- A successor schedule names `predecessor=<scope>|<closure sha256>`. The successor admits nothing of the predecessor's: it only requires the predecessor to be closed.
- Final closeout is a closure of `kind=final` covering every scope closure.

**Alternative C: narrower extension under one schedule and one record generation.**
- Provision both guests, then enrol both.
- Issue one record-stage generation whose schedule names both guests.
- Record Linux, export Linux, record Windows, export Windows, then perform one full receipt and one full cleanup.
- No new record type is needed: the "two-schedule final closeout" problem disappears because there is one schedule.

### 5.2 Evaluation

Ratings: ✔ satisfies; ◐ satisfies with a stated condition; ✘ fails.

| Criterion | A: unified campaign | B: closed-scope succession | C: single schedule |
|---|---|---|---|
| Accepted governing requirements | ◐ The campaign authority must span generations. That is either a long validity window (weaker named authority) or cross-generation continuation (deferred, D4-45D). | ✔ Every scope keeps narrow authority. The D4-45D refusal stays. | ✘ The ceiling is exceeded (§17.3). Enrolment-before-record (`stage=record` requires enrolled guests) is impossible for a guest not yet provisioned. |
| D4-43-IR-02 | ◐ needs the same launch-bound mechanism (§9) | ✔ §9 | ◐ the same as B |
| D4-43-IR-03 | ◐ needs the same commitment model (§10); a longer authority lifetime raises the expiry and rollover exposure | ✔ §10 | ◐ the same as B |
| D4-44-IR-02 | ◐ campaign-scoped deletion is the "broad cleanup" the reviewer warned against | ✔ exact per-scope retirement plus closure (§14, §12.5) | ✘ infeasible resource shape |
| Lifecycle completeness | ✔ | ✔ | ✘ |
| Single authoritative owner per fact | ◐ Campaign and stage records duplicate scope facts unless one is made derived. | ✔ The closure is the only authority for "closed"; the schedule is the only authority for the population. | ✔ |
| Cross-language enforceability | ◐ | ✔ Java validates the closure; PowerShell only invokes it. | ✔ |
| Durable attempt registration | ◐ | ✔ | ◐ |
| Exact authority and resource commitment | ◐ longer exposure | ✔ | ◐ |
| Evidence population completeness | ✔ | ✔ per scope, plus the closure inventory | ✔ |
| Independent preservation | ◐ one campaign receipt at the end means Linux evidence exists only on the workspace until the very end | ✔ each scope is preserved before its retirement | ✘ evidence is held locally until the end |
| Exact direct and indirect retirement | ◐ | ✔ | ✘ |
| Interrupted provisioning and cleanup | ◐ | ✔ §14.6, §15 | ◐ |
| Sequential Linux then Windows | ◐ | ✔ §16 | ✘ |
| Resource limits | ✔ if Linux is retired mid-campaign | ✔ | ✘ 156 GiB modeled |
| Compatibility with accepted mechanisms | ✘ New authority layer above the record; the schedule binding changes. | ✔ Additive: a schedule v2 header line, one new record, ledger line types. | ✔ |
| Testability | ◐ | ✔ The closure is a pure verifier over files. | ✔ |
| Implementation complexity | High: campaign record, channel, binding, cross-stage population | Moderate: one record plus version increments | Low but infeasible |
| Operational complexity | Moderate | Moderate: one extra close step per scope | Low |
| Failure recovery | ◐ campaign-wide failure domain | ✔ the failure domain is one scope | ◐ |
| Migration and compatibility | ✘ every record gains a campaign key | ✔ v1 schedules stay valid for a first scope (`predecessors=none`) | ✔ |
| Security and trust boundary | ◐ the campaign approval is a broad authority | ✔ unchanged trust boundary | ✔ |
| Maintenance burden | High | Moderate | Low |

**Why A is rejected [PROP].**
- A introduces a second authority layer above the record and a campaign-wide deletion scope.
- It is the broad cleanup the reviewer cautioned against: "Do not solve by … broad cleanup".
- To be both narrow and multi-generation it needs either a long validity window or general cross-generation continuation. The owner deferred the latter (D4-45D).
- It also defers independent preservation of the Linux evidence until the end of the campaign.

**Why C is rejected [PROP].**
- Under the governing resource rules the two guests cannot coexist (§17.3).
- `stage=record` needs both guests' machine digests, and the Windows guest does not exist yet.
- C remains a useful baseline: it shows that B's only novelty beyond the single-scope fixes is the closure and successor binding.

**Assumptions needing owner decision or evidence.**
- SD-DEC-02: closed-scope succession is admissible under D4-45D.
- [EMP]: the actual Hyper-V behaviour of `Remove-VM` with checkpoints (§14.3).
- [EMP]: the actual F: free space at admission time.

---

## 6. Recommended architecture

### 6.1 Structure [PROP]

```
Owner channel (unchanged) ──► record (per generation) ──► schedule v2 (per scope; names predecessor closures,
                                                           enrolment receipts, cases, retention)
                                                 │
     ┌───────────────────────────────────────────┼─────────────────────────────────────────────┐
     │ HOST (Windows host, elevated operator)    │                                             │
     │  gateb/vm transition = ONE committed transition:                                        │
     │   Assert-GateBAuthority (PowerShell) ─► Java `transition-commit` (re-admit, compare     │
     │   frozen identity, take TRANSITION.lock, append TRANSITION-COMMITTED)                   │
     │   for each effect: boundary check (frozen identity, expiry, lock, adjacent inventory)   │
     │                    → EFFECT-COMMITTED → effect → EFFECT-SETTLED | -FAILED | -INDETERMINATE│
     │   Java `transition-close` (TRANSITION-CLOSED | -STOPPED; release lock only when settled) │
     │  Host ledger (Authority\attachments.txt → "host ledger"; append-only, write-through)    │
     └──────────────────────────────┬──────────────────────────────────────────────────────────┘
                                    │ per-launch authority medium (medium_format=2) carries the exact
                                    │ LAUNCHED registration (read-only optical; host ATTACHED line)
     ┌──────────────────────────────▼──────────────────────────────────────────────────────────┐
     │ GUEST: recorder → PersistentRequests.admit (guest) → openAttempt requires the medium's   │
     │ launch registration to name this attempt and operation → ADMISSION-<phase> (LAUNCH_SHA256)│
     └─────────────────────────────────────────────────────────────────────────────────────────┘
Export (custody) → receipt (owner-approved; unresolved dispositions) → retirement plan v2 (direct + indirect
effects) → committed destructive batch → SCOPE-CLOSURE → successor scope … → CLOSURE kind=final
```

### 6.2 Allocation of responsibilities [PROP]

| Concern | Owner component (single) | Other participants |
|---|---|---|
| Authority admission and frozen identity | Java `PersistentGuard`, reached through `PersistentRequests` | PowerShell holds and compares the identity; it never derives it |
| Transition commitment, lock, ledger grammar | Java (new small class, e.g. `gateb.guard.HostLedger`; name illustrative) | PowerShell appends effect lines in the same grammar through one function, and Java validates every line it reads |
| Resource observation | PowerShell `Get-GateBInventory` / `Assert-GateBStorage` (Hyper-V queries live there) | Java records the admitted resource result in the commit line |
| Hyper-V effects | PowerShell | none |
| Attempt admissibility (guest) | Java `EvidenceSchedule.admissionProblem` (extended) | none |
| Population, receipt, plan and closure verification | Java `EvidenceSchedule` and `EvidenceMain` | PowerShell executes plan lines only |

**Principle [PROP].** Java decides and PowerShell executes. Where PowerShell owns an effect (Hyper-V, file
deletion), it re-checks, immediately before that effect, the facts Java decided. It also writes the settlement. Java
later re-validates every settlement line it consumes. Neither language relies on an assertion from the other in place
of its own check at the boundary it owns.

---

## 7. Authoritative records and contracts (SD-03)

### 7.1 Record population [PROP]

The recommended population is **one new record type** plus version increments of existing contracts:

| # | Record | Status | Authoritative for |
|---|---|---|---|
| R1 | Authority record `gateb/PERSISTENT-PREPARATION.authorization` | **retained**; one new provision-stage operation value (§14.6) | generation, stage, operations, guests and machines, limits, validity, executable binding |
| R2 | Schedule `gateb/PERSISTENT-SCHEDULE.authorization` | **v2** (header `schedule_format=2`, `predecessors=`; `guest=` gains the enrolment receipt digest) | scope identity, population, deferrals, retention destination, predecessors, enrolment binding |
| R3 | Host ledger `F:\GAS-GateB\Authority\attachments.txt` | **retained file, extended grammar** (`ledger_format=2` line types) | medium build and attach, launch registrations, transition commitments, effect settlements on the host |
| R4 | Identity registry `F:\GAS-GateB\vm-ids.txt` | **retained grammar**; written only after a committed `EFFECT-COMMITTED` intent line in R3 | current and retired VM, disk and medium identities |
| R5 | Guest attempt files `<schedule>/<case>/a<N>/ADMISSION-<phase>.txt`, `STATUS` | **v2 admission keys** (adds `LAUNCH_SHA256`) | guest-side attempt progress and settlement |
| R6 | Authority medium (`GASPV`) | **`medium_format=2`, per launch** | the launch registration delivered to the guest |
| R7 | Export directory `Evidence\<label>\` | **retained**; `POPULATION.txt` gains explicit status lines (§9.5) | the exported byte population and custody classification |
| R8 | Retention receipt (owner-approved digest) | **v2** (adds `unresolved=` dispositions, `closure_intent=`) | the preserved population and the owner's retirement disposition of unresolved attempts |
| R9 | Retirement plan and cleanup ledger | **plan v2** (indirect effect lines); **ledger v2** (commit, settle, indeterminate, reconcile) | exact retirement population and per-effect outcomes |
| R10 | **`SCOPE-CLOSURE`** (new; `kind=scope` or `kind=final`) | **new** | a scope's closure and, at the end, final closeout |
| — | `F:\GAS-GateB\TRANSITION.lock` | **new exclusion object, not authoritative for any historical fact** | mutual exclusion of Gate B transitions only |

**Not duplicated.**
- The attempt identity is authoritative in R3 (registration) for "may run" and in R5 for "ran and settled". These are distinct facts, joined by `LAUNCH_SHA256`.
- Closure is authoritative only in R10. Every closure fact that duplicates another record (receipt digest, plan digest) is a **reference by digest**, never a second copy of the content.
- Resource inventory remains an observation. The commit and effect lines record the observed values for audit, but no later decision reads them as authority.

### 7.2 Common contract rules (all records) [PROP]

| Concern | Rule |
|---|---|
| Canonical encoding | ASCII or UTF-8 without BOM, LF line ends, no trailing spaces. Key=value tokens separated by single spaces (ledger lines) or one key per line (records). Parsing must reproduce the bytes exactly (round-trip rule already used by `EvidenceSchedule.parse`). |
| Versioning | Every record carries a format key (`schedule_format`, `medium_format`, `ledger_format`, `plan_format`, `receipt_format`, `closure_format`). An unknown or unsupported version is a refusal and is never down-converted. v1 schedules remain admissible only with `predecessors=none` semantics and no enrolment binding (so they cannot admit record-stage authority once SD-DEC-11 is approved). |
| Duplicates | A duplicate key, a duplicate identity line, or a duplicate attempt in registrations refuses. |
| Missing or unexpected | Missing required keys refuse. Unknown keys refuse in records. Ledger lines of unknown type refuse when a verifier reads them (no skip). |
| Malformed values | Strict patterns (GUID, SHA-256 lowercase hex, `<case>/a<N>`, ISO-8601 UTC instants). Malformed refuses. |
| Identity comparison | Exact, case-sensitive string equality on canonical forms. GUIDs are compared lowercase-canonicalized in both languages; the canonicalization is defined once in Java and mirrored in PowerShell (`-ceq` on `.ToLowerInvariant()`). |
| Stale or rolled-over authority | Every line written under a transition carries `record_sha256` and `transition=`. A verifier refuses a line whose record digest differs from its transition's commit line. |
| Conflicts | Two records claiming the same identity (two closures for one scope, two plans committed for one scope with neither settled) refuse. |
| Partial and interrupted writes | Records are written create-new to a temporary name, flushed with write-through, then renamed. A `.partial` or temporary file is never consumed and blocks the operations that would consume it. Ledger appends are single lines written with write-through (Java `DSYNC`; PowerShell `FileStream` with `FileOptions.WriteThrough`). A torn last line (no LF) is a refusal state that needs reconciliation and is never repaired automatically. |
| Durability and visibility | A record or line is **committed** only after write-through completes and a read-back reproduces it as the last line, or as the whole file for records (the existing Java pattern in `register`, `EvidenceMain.java:136–141`). A successful write call alone is not commitment. |
| Concurrent access | Every writer of R3, R4 and R9 runs inside a committed transition holding `TRANSITION.lock` (§10.3). Guests never write host records. |
| Path and resource identity | Workspace paths are relative to the recorded `workspace.id` volume. Disk identity is the VHD `DiskIdentifier` and VM identity the GUID. Medium identity is the ISO SHA-256 plus the descriptor digest. A name alone is never identity (existing rule). |
| Hash and receipt binding | A digest binds bytes, not authority. Authority comes only from the owner channel (record digest, receipt digest) or from inclusion in an owner-approved schedule (closure digests, enrolment receipt digests). |
| Replay and substitution | Each launch has a fresh `launch=` id (UUID) and a digest. Each transition has a fresh `transition=` id. Records name the record digest and generation. A replayed line under another transition, record or VM refuses. |

### 7.3 Record contracts [PROP]

**R2 Schedule v2 (changes only).**
- Header: `schedule_format=2` and `predecessors=none|<scope-id>:<closure-sha256>[,…]`.
- Guest lines: `guest=<name>|<vm guid>|<machine sha256>|<enrolment receipt sha256>`.
- Producer: owner preparation. Writers: the owner (repository). Consumers: the guard (`bindingProblem`), export, receipt and closure.
- Validation: `bindingProblem` additionally requires:
  - each named predecessor closure present at `<retention_destination>\<scope id>\SCOPE-CLOSURE.txt`, with digest equal, `status=CLOSED`, and `kind=scope`;
  - every guest and VM GUID retired by the closure absent from the current guest set;
  - the closure's host-ledger prefix digest reproducible from the current host ledger (append-only continuity);
  - each enrolment receipt present at `F:\GAS-GateB\Enrolment\<name>-<vm guid>.receipt` with that digest, naming the same machine digest and VM GUID (§11).

  All fields are immutable: a change is a new schedule, so a new record digest and a new generation.

**R3 Host ledger, `ledger_format=2` line types.** Every line is
`<UTC> <TYPE> transition=<id> record_sha256=<sha> generation=<n> … `. Types:

| Type | Writer | Fields beyond the common ones | Meaning |
|---|---|---|---|
| `TRANSITION-COMMITTED` | Java | `operation guest schedule_sha256 valid_until effects_sha256 resource=<used>/<add>/<growth>/<free>/<ceiling>/<floor> lock=<sha>` | Authorization frozen and lock held. The declared effect population is fixed by its digest. |
| `EFFECT-COMMITTED` | PowerShell | `effect=<n> kind=<kind> target=<identity>` | Last boundary check passed; the effect is about to start. |
| `EFFECT-SETTLED` / `EFFECT-FAILED` / `EFFECT-INDETERMINATE` | PowerShell | `effect=<n> observed=<identity or absent> reason=<token>` | Outcome observation. |
| `BUILD-STARTED`, `BUILD-FAILED`, `ATTACH-FAILED`, `ATTACHED` | PowerShell | existing fields, plus `transition=` and, for v2 media, `launch=` | Existing medium lines. |
| `LAUNCHED` | Java | existing fields plus `launch=<uuid> phases=<case>/a<N>:<phase>[;…]` (optional explicit phase bound, §9.3) | Durable registration. |
| `RESTARTED` | Java | `launch=<uuid>` | A restart continuing an open launch (§9.2). |
| `ATTEMPT-INTERRUPTED` | Java | `attempt=<case>/a<N> launch=<uuid> cause=<token>` | Host-observed interruption (guest off without `STATUS`). Additive and never deletes. |
| `TRANSITION-CLOSED` / `TRANSITION-STOPPED` | Java | `settled=<n> failed=<n> indeterminate=<n> cause=<expired|withdrawn|refused|fault>` | Transition end. The lock is released only when `indeterminate=0`. |
| `RECONCILED` | Java | `of=<transition> effect=<n> classification=<verified-complete|verified-failed|not-started|ambiguous> evidence=<observation digest>` | Output of a reconciliation transition. |

Consumers: export (`registered`, attachments), receipt, plan, closure and reconciliation. Retention: retained
byte-identically in every receipt (`HOST-<scope>/attachments.txt`, existing rule) and **never deleted while a later
scope exists**. It is the cumulative host history.

**R5 Admission v2.**
- Adds `LAUNCH=<uuid>` and `LAUNCH_SHA256=<sha of the exact LAUNCHED line>` to `ADMISSION_KEYS`.
- A v1 admission file is refused at export of a v2 scope.
- `STATUS` stays unchanged: `COMPLETE | FAILED | INVALID | INCONCLUSIVE`; absence means guest-interrupted.

**R6 Medium v2.** The descriptor keys are:
- `medium_format=2`
- `record`
- `generation`
- `stage`
- `guest`
- `guest_machine`
- `record_sha256`
- `valid_until`
- `launch=<uuid>`
- `operation=<record|resume>`
- `launch_sha256=<sha>`

The medium carries `GASPV/LAUNCH.txt`, the exact `LAUNCHED` line bytes. It is built per launch by the 08 transition
after the registration is committed and before `Start-VM`, and attached as the only `Authority` DVD. Setup starts
attach no v2 medium, and recorders refuse without one.

**R8 Receipt v2 additions.**
- `receipt_format=2`.
- One `unresolved=<case>/a<N>|<disposition>` line per UNRESOLVED or guest-interrupted attempt, where `<disposition>` is `retain-source` or `retire-source-acknowledged` (§13.4).
- `closure_intent=scope|final`.

The owner approves the digest through `GAS_GATEB_RETENTION_APPROVED` (existing channel).

**R9 Plan v2 lines** (complete list in §14.2): `vm-unregister=`, `checkpoint-config=`, `disk=`, `medium=`, `file=`,
`dir=`, and `expect=` post-state lines. Ledger v2 adds `EFFECT-COMMITTED`, `EFFECT-SETTLED`, `EFFECT-FAILED`,
`EFFECT-INDETERMINATE` and `RECONCILED`, with `plan=<sha> line=<n>`.

**R10 `SCOPE-CLOSURE`** (new):

```
closure_format=1
kind=scope|final
scope=<schedule id>|<schedule sha256>
authority=<record>|<generation>|<record sha256>
predecessors=none|<scope>:<closure sha256>[,...]
guest=<name>|<vm guid>|<machine sha256>|<enrolment receipt sha256>
attempt=<case>/a<N>|<COMPLETE|FAILED|INVALID|INCONCLUSIVE|UNRESOLVED|DEFERRED>|<disposition or ->   (one per attempt; final: none)
export=<label>|<manifest sha256>|<population sha256>
receipt_sha256=<owner-approved receipt digest>
destination=<path>|<volume serial>
plan_sha256=<retirement plan digest>
cleanup_ledger_sha256=<digest of the settled cleanup ledger>
host_ledger=<byte length>|<sha256 of that prefix>
vm_ids=<byte length>|<sha256 of that prefix>
retained=<relative path>|<sha256>   (workspace items intentionally retained, e.g. host ledgers; final: none)
obligation=none|<text token>        (continuing retention obligations)
covers=<scope>:<closure sha256>     (final only; one per scope closure)
status=CLOSED
```

| Aspect | Contract |
|---|---|
| Producer | Java `close-scope` / `close-final`, inside a committed transition (operation `cleanup`) |
| Write | Create-new at `<retention_destination>\<scope id>\SCOPE-CLOSURE.txt` (outside the workspace) |
| Preconditions | The cleanup ledger shows `CLEANUP-COMPLETED`, with every plan line `EFFECT-SETTLED` or reconciled `verified-complete`. |
| Content | Immutable. A wrong closure is superseded only by owner decision, never rewritten. |
| Consumers | the successor guard binding; final closeout |
| Authority | The closure is **not self-authorizing**. It becomes operative for succession only when an owner-approved successor schedule names its digest. A final closure is acknowledged by owner decision (SD-DEC-12). |

### 7.4 Ordering and settlement across components [PROP]

No atomicity is assumed across Java, PowerShell, guest processes, Hyper-V or the filesystem. Ordering is always:

1. **Intent before effect.** `EFFECT-COMMITTED` (write-through, read back) precedes the effect.
2. **Effect.**
3. **Observation.** Settlement is a fresh observation of the target, not the cmdlet's return value alone.
4. **Settlement line.**

A crash between steps 1 and 4 leaves a committed-but-unsettled effect. That state is detected (no settlement line for
the last `EFFECT-COMMITTED`), blocks the next transition and needs reconciliation (§15). Identity registry lines (R4)
are appended **after** the settlement observation and are themselves preceded by the intent line naming the expected
identity. A crash after the effect but before the R4 append therefore leaves the resource attributable through the
intent line (name, path, transition), not unattributed (fixes G-07).

---

## 8. Complete lifecycle and transition table (SD-04)

### 8.1 Scope lifecycle states [PROP]

One scope means one guest in its own scope. Final closeout is a separate scope of `kind=final`.

| State | Meaning | Assignment §10 items |
|---|---|---|
| **S00 UNPROVISIONED** | No resource of this guest exists. No current `vm-ids.txt` identity. | 1 |
| **S01 PROVISION-ADMITTED** | Provision-stage record admitted and transition committed (lock held, resource admission passed). | 2 |
| **S02 PROVISIONING** | Creation effects in progress, each committed and then settled. | 3 |
| **S03 PROVISION-PARTIAL** | The transition stopped with some creation effects settled, or one indeterminate. | 4 |
| **S04 PROVISIONED-UNENROLLED** | Every creation effect settled; configuration verified; no enrolment receipt bound. | 5 |
| **S05 ENROLMENT-OBSERVED** | Witnessed read-only `MachineDigestMain` capture done; external receipt exists; owner verified its digest. | 6 |
| **S06 ENROLLED-RECEIPT-BOUND** | An owner-approved record-stage generation and schedule v2 name the guest with its machine digest **and** its receipt digest. | 7, 8 |
| **S07 EXECUTION-ADMITTED** | A record-stage transition committed under that authority. | 9 |
| **S08 ATTEMPT-REGISTERED** | `LAUNCHED` committed for exactly the attempts this launch may run. | 10 |
| **S09 LAUNCHED** | Per-launch medium attached and `Start-VM` settled. | 11 |
| **S10 PHASE-ADMITTED** | Guest `ADMISSION-<phase>` written (consumes the launch). | 12 |
| **S11 CAPTURING** | Recorder producing members inside the attempt directory. | 13 |
| **S12 ATTEMPT-SETTLED** | `STATUS` written (COMPLETE, FAILED, INVALID or INCONCLUSIVE). | 14 |
| **S13 ATTEMPT-UNRESOLVED** | Registered with no `STATUS`: guest interrupted, never entered, or host `ATTEMPT-INTERRUPTED`. | 15 |
| **S14 POPULATION-ESTABLISHED** | Guest Off; `export-verify` classification computed over all scheduled cases and registered attempts. | 16 |
| **S15 EXPORTED** | Export bytes verified; custody classification written (EXPORT-VERIFIED; §9.5). | 17 |
| **S16 PRESERVATION-PENDING** | Receipt written for owner review. | 18 (pending) |
| **S17 PRESERVED** | Owner-approved receipt digest; destination bytes re-verified. | 18 |
| **S18 RETIREMENT-AUTHORIZED** | Plan v2 derived, digest confirmed by the operator, unresolved dispositions satisfied. | 19 |
| **S19 RETIRING** | Destructive batch committed; effects executing and settling one by one. | 20 |
| **S20 RETIREMENT-INTERRUPTED** | Stopped with unsettled or indeterminate effects (recovery pending). | 21 |
| **S21 SCOPE-CLOSED** | `SCOPE-CLOSURE` written (create-new, verified). | 22 |
| **S22 SUCCESSOR-ADMITTED** | Next scope's provision-stage (and later record-stage) schedule names this closure. | 23 |
| **S23 FINAL-CLOSEOUT-PENDING** | Last scope retired; workspace-level shared resources still to retire. | 24 (pending) |
| **S24 CLOSED (final)** | Final closure written covering every scope; workspace empty except the identity marker (SD-DEC-12). | 24 |
| **P1 PROVISION-RECOVERY-ADMITTED** | Provision-stage record with `retire-provision` admitted (from S03 or S04). | §10.3 path |
| **P2 PROVISION-RETIRED** | Every attributable provisioned resource removed; the name returns to S00 (with `-Retired` lineage). | §10.3 path |

### 8.2 Effect-level states (orthogonal; per committed effect) [PROP]

Each named state maps to the ledger:

| State | Ledger evidence |
|---|---|
| Not authorized | No transition commit covers the effect |
| Authorized but not committed | Inside a committed transition's effect population; no `EFFECT-COMMITTED` yet |
| Committed, effect not yet established | `EFFECT-COMMITTED` and no later line |
| Effect in progress | The same as committed; the ledger cannot distinguish them. That is why recovery treats both as possibly started (§15). |
| Effect completed and verified | `EFFECT-SETTLED` |
| Effect failed | `EFFECT-FAILED`: a positive observation that the target is unchanged |
| Effect outcome indeterminate | `EFFECT-INDETERMINATE`, or committed with no settlement after a crash |
| Recovery pending | Lock retained; `TRANSITION-STOPPED` with `indeterminate>0`, or a torn ledger |
| Preservation pending | Scope state S16 |
| Retirement pending | S18 |
| Closed | S21 / S24 |

**Rule [PROP].** No component converts an indeterminate effect into settled, failed or absent. Only a reconciliation
transition (§15) classifies it, and an `ambiguous` classification needs an owner decision.

### 8.3 Transition table [PROP]

Abbreviations:
- **A** = the frozen admitted identity (record digest, generation, operation, guest, schedule digest, valid_until).
- **RA** = an adjacent resource re-observation (`Assert-GateBStorage`) immediately before the effect.
- **CB** = an effect inside a committed batch (§10.3).
- **Lock** = `TRANSITION.lock` held by this transition.

| # | From → To | Requested transition (script) | Actor | Authority A | Resource | Durable preconditions | Validation immediately before commitment | Commitment point | Permitted effects | Records written | Success observation | Failure observation | Interruption → | Recovery or refusal | Prohibited successors |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| T01 | S00 → S01 → S02 | provision (03) | operator | stage=provision, op `provision`, guest | RA per creation effect | lineage: every earlier GUID of the name retired; no lock; no unsettled effect | guard; frozen A; lock acquire; RA | `TRANSITION-COMMITTED` | `New-VM`, disks, firmware, DVD (install ISO), integration, posture | R3 intent and settle per effect; R4 after each settlement | configuration matches the approved one (`Assert-GateBVmConfiguration`) | an effect throws and the observation shows no change | S03 | P1 recovery (separately authorized) | record, export, cleanup |
| T02 | S02 → S04 | close provision | Java | same A | — | all effects settled | ledger check | `TRANSITION-CLOSED` | none | R3 | lock released | — | S03 | P1 | — |
| T03 | S04 → S04 | setup start/stop (08 setup) | operator | op `setup` | RA (StartsGuest) | S04; one active | A, RA, posture | `EFFECT-COMMITTED start` | `Start-VM` (Setup posture) | R3 | Running observed | Off observed | S04 (guest state recorded) | n/a | recorder admission (no v2 medium) |
| T04 | S04 → S05 | witnessed enrolment observation | owner + witness | **none consumed** (read-only; no authority grants it) | — | S04, guest booted under setup | witness procedure | external receipt creation | read-only capture | external receipt (outside the repository) | owner verifies the receipt digest | capture refused (`MachineDigestMain` exit 2) | S04 | repeat observation | — |
| T05 | S05 → S06 | issue the record-stage generation | owner | new record (stage=record) + schedule v2 with receipt digest | — | receipt file present at `Enrolment\` | `bindingProblem` v2 | owner sets the variable | none on the host | R1, R2 (repository); receipt file | guard admits | guard refuses | — | correct and re-issue (new generation) | recording before binding |
| T06 | S06 → S07 → S08 | record/resume start: registration (08) | operator | op `record`/`resume`, guest | RA (StartsGuest) | S06; guest Off; no open launch for the VM | A; `registrationProblem`; RA | `TRANSITION-COMMITTED`, then `LAUNCHED` (Java, DSYNC, read-back) | none yet | R3 | `REGISTERED` line read back | refused: nothing registered | S08 (registered, unlaunched) | becomes UNRESOLVED at export, or the operator closes the launch (`ATTEMPT-INTERRUPTED cause=not-launched`) | recorder without the medium |
| T07 | S08 → S09 | build and attach the per-launch medium, then start | operator | same A | RA before build (16 MiB) and before start | `LAUNCHED` committed | frozen A unchanged; expiry; lock; RA | `EFFECT-COMMITTED build`, `attach`, `start` | ISO build, attach, `Start-VM` | R3 (`ATTACHED launch=`), R4 `-Authority` | attached image digest equals the built one; Running | ATTACH-FAILED; Off | S08 or S09 (indeterminate start) | reconcile: observe the guest state | a second launch while this one is open |
| T08 | S09 → S10 → S11 | guest recorder entry | guest operator | guest-side admission against the medium and the launch | — | v2 medium; attempt in `LAUNCHED`; phase chain | `admissionProblem` v2 (§9.2) | `ADMISSION-<phase>` create-new (DSYNC) | evidence writes inside the attempt directory | R5 | — | refusal: nothing written | S13 (if interrupted) | the next attempt (retry) or a resume | unregistered phase |
| T09 | S11 → S12 | settle the attempt | recorder | — | — | admission of the last phase | — | `STATUS` create-new | none | R5 | STATUS read back | — | S13 | — | a further attempt after COMPLETE |
| T10 | S09 → S09 | restart (08 -Restart) | operator | op of the open launch | RA (no StartsGuest) | an open launch for the VM; the medium attached equals the ledger `launch=` | frozen A; open launch match | `RESTARTED` | `Restart-VM` | R3 | Running | — | S09 | — | registering new attempts |
| T11 | S09 → S14 | stop the guest and close the launch | operator | op of the launch | — | guest Off observed | — | `ATTEMPT-INTERRUPTED` for each registered attempt without `STATUS` (host observation; the evidence volume is mounted read-only to read STATUS) | `Stop-VM` (if needed; graceful first) | R3 | Off | — | S14 | — | — |
| T12 | S14 → S15 | export (06) | operator | op `export` | RA (2 × evidence disk) | Off; lock; no unsettled effect; no prior export attempt for the label, or the prior attempt preserved under a new attempt number (§12.2) | A, RA | `EFFECT-COMMITTED export` | read-only mount, copy, sanitize | R7 | manifest and population verified | INCOMPLETE kept | S15 attempt INCOMPLETE | new export attempt `Evidence\<label>\x<k>` | cleanup of an INCOMPLETE export |
| T13 | S15 → S16 | receipt (`EvidenceMain receipt`) | operator | op `cleanup` | — | EXPORT-VERIFIED | A | receipt write (create-new) | none | receipt file | read back | refused | S15 | repeat | — |
| T14 | S16 → S17 | owner approval | owner | owner channel | — | receipt | owner verification procedure | the owner sets the digest | none | — | the digest is admitted | — | — | — | — |
| T15 | S17 → S18 | plan v2 and confirmation (09) | operator | op `cleanup` | RA (adjacent to confirmation) | receipt approved; unresolved dispositions present; guest Off | A; `verifyRetention`; plan derivation | operator types the digest word | none | plan file (create-new) | read back | refused | S17 | repeat | — |
| T16 | S18 → S19 → S21 | committed destructive batch (09) | operator | op `cleanup` | batch (CB) | plan confirmed; lock; no unsettled effect | frozen A; plan re-derivation byte-identical (existing); expiry margin (SD-DEC-05) | `TRANSITION-COMMITTED effects_sha256=<plan sha>` | exactly the plan lines in order | R9 per effect | each `expect=` post-state observed | target unchanged | S20 | §15 reconciliation | anything outside the plan |
| T17 | S19 → S21 | close the scope | Java | op `cleanup` | — | ledger fully settled | closure preconditions (§12.5) | `SCOPE-CLOSURE` create-new | none | R10 | read back | refused | S19 | repeat close (idempotent: if an identical closure exists it is verified, not rewritten) | — |
| T18 | S21 → S22 | successor admission | owner, then operator | successor record + schedule v2 naming the closure | — | closure present and verified | `bindingProblem` v2 | owner sets the variable | then T01 for the next guest | R1, R2 | — | — | — | — | successor use of predecessor resources |
| T19 | S21 (last) → S23 → S24 | final closeout (09 full, then `close-final`) | operator, then owner | op `cleanup` under the last scope's record | CB | every scope closed; final receipt approved | final plan; all closures verified | `TRANSITION-COMMITTED` | plan v2 (workspace-level ISO, Authority, ledgers after their retention) | R9, R10 final | closure written | — | S20 | §15 | — |
| T20 | S03/S04 → P1 → P2 | provision retirement (09 `-Mode provision`) | operator | stage=provision record with op `retire-provision` | CB | no `LAUNCHED`, `ATTACHED` or admission for the VM in R3; no schedule present | plan derived from R3 intents and R4 | `TRANSITION-COMMITTED` | plan v2 lines of that guest only | R9, R4 `-Retired` | expects observed | — | P1 interrupted → §15 | — | removing any evidence-bearing resource |

### 8.4 Abandoned and interrupted provisioning (summary; detail §14.6) [PROP]

- The provision-recovery path needs **no** schedule, enrolment or attempt.
- It is admitted only under a provision-stage record whose operations include the new value `retire-provision`. That value is admissible only together with `schedules=none`, `schedule_sha256=none` and unprovisioned guests.
- It is restricted to resources that R3 and R4 attribute to provisioning transitions of the named guest.
- It refuses if the host ledger shows any evidence-bearing event for that VM: `ATTACHED`, `LAUNCHED` or `RESTARTED`, or any guest admission found on its evidence volume.
- Provisioned resources (system disk, evidence disk as created, configuration, DVD) are thereby separated from evidence-bearing resources.
- A resource that only an indeterminate intent attributes needs reconciliation first (§15).
- **Unrelated or unclassified resources are never in the plan.** Their presence refuses (no loophole: the operation cannot reach the record stage's scope, other guests or workspace-level resources).

---

## 9. Attempt registration and evidence-producing enforcement (SD-05; D4-43-IR-02)

### 9.1 The durable attempt record [PROP]

The registration is the `LAUNCHED` line, R3 v2:

```
<UTC> LAUNCHED transition=<id> launch=<uuid> vm=<vm guid> guest=<name> generation=<n> record=<PV-nn>
  record_sha256=<sha> schedule=<SC-nn> schedule_sha256=<sha> operation=<record|resume>
  attempts=<case>/a<N>[,…] phases=<case>/a<N>:<phase-from>..<phase-to>[;…] machine=<guest machine sha>
  build_sha256=<sha> scripts_sha256=<sha> jdk=<v>
```

The record identifies:

| Element | How it is bound |
|---|---|
| Schedule or stage | schedule id and digest; the stage is implied by the record digest |
| Authority | generation and record digest, equal to the transition's frozen A |
| Guest and machine | name, VM GUID and the schedule's enrolled machine digest, checked by `registrationProblem` against schedule v2 |
| Attempt | `<case>/a<N>`, with the existing numbering and deferral rules |
| Operation | `record` or `resume` |
| Phase | the explicit phase range the launch may run (default: all phases of the case). It bounds multi-phase work to this launch. |
| Executable and input population | `build_sha256`, `scripts_sha256`, `jdk` and the record's implementation commit, all compared at guest admission and at export (existing comparison extended to the launch) |
| Expected evidence scope | the case's members from the schedule; not repeated, referenced |

**Durability and eligibility.** The line is **eligible for consumption** only when all of these hold:
1. It was written with `DSYNC` and read back as the last line (existing behaviour, `EvidenceMain.java:136–141`).
2. Its exact bytes were embedded in the per-launch medium.
3. The host recorded `ATTACHED … launch=<uuid> descriptor_sha256=<sha>` after verifying the attached image's digest.

A registration that never reached a settled `ATTACHED` cannot be consumed by any guest, because no medium carries it.
It still exists and is classified at export (§9.4).

### 9.2 Consumption by every producer [PROP]

| Entry path | Consumption and validation | Result |
|---|---|---|
| Host-initiated launch (08 record/resume) | T06–T07: the registration is committed, then the medium is built from it, then started. Restart checks are below. | The only path that creates a consumable registration. |
| Guest recorder entry (`VmIdentityRecord`, `VmVhRecord`, `FreezeCli` via `PersistentRequests.admit`) | `openAttempt` v2 additionally requires: (1) exactly one v2 medium whose `LAUNCH.txt` digest equals the descriptor's `launch_sha256` and whose `launch`, `record_sha256`, `generation`, `guest`, `guest_machine` and `operation` equal the verdict and the request; (2) the requested `<case>/a<N>` listed in `attempts=` and the phase inside the `phases=` range; (3) the existing `admissionProblem` rules. It writes `LAUNCH` and `LAUNCH_SHA256` into `ADMISSION-<phase>.txt`. | Refuses before any evidence file (`ADMISSION` is the first write). |
| Already-running guest, any later invocation | The same check. The attached medium is the current launch's. An attempt not listed, or a settled one (`STATUS` present), refuses. | No evidence outside the registered launch. |
| Direct phase invocation (a recorder run by hand with `GAS_GATEB_RECORDING`) | The same check. The recording identity must be in the launch and the phase chain must hold. | No bypass: the environment variable chooses among registered attempts only. |
| Restart (08 -Restart) | T10: Java `restart-check` requires an open launch for the VM (a `LAUNCHED` with no later `ATTEMPT-INTERRUPTED` or closure for all its attempts) and the attached `Authority` medium's descriptor `launch=` equal to it. It appends `RESTARTED launch=` and registers nothing. | A restart cannot introduce new attempts or switch to another launch. |
| Resume | A resume is a **new attempt N** naming `resumes=a<N-1>`, registered by a **new launch** (T06) after the previous launch is closed (T11). The existing `admissionProblem` resume rule is kept. | A resume never reuses the interrupted attempt's identity. |
| Retry | The next attempt number under a new launch, with the prior attempt adverse and preserved (existing numbering rule). | — |
| Recovery entry (any path after an interruption) | No special recorder entry exists. Recovery is host-side reconciliation (§15), then a new launch. | Unsupported paths refuse. |
| Multi-phase execution across reboots | The phases continue under the same open launch, with the medium persisting across a guest reboot or host `-Restart`. The next phase requires the earlier phase's admission in the same attempt directory (existing) **and** the same `LAUNCH` value in every phase admission (new). | Cross-launch phase splicing refuses. |
| Setup boot | No v2 medium is attached, so every recorder refuses. | — |

### 9.3 Phase continuity [PROP]

| Risk | Prevention |
|---|---|
| Unregistered evidence production | The admission requires the launch, and the admission file is the first write; `requireInAttempt` confines outputs (existing). |
| Unauthorized phase skipping | Existing earlier-phase rule plus the launch `phases=` range. |
| Cross-attempt substitution | Admission v2 carries attempt and launch; export compares every phase admission's `LAUNCH_SHA256` with the host `LAUNCHED` lines **for that VM** and requires the attempt to be in that line. |
| Duplicate or ambiguous execution | Existing create-new `ADMISSION-<phase>`; one open launch per VM (T06 precondition). |
| Reuse of a settled identity | Existing `STATUS` rule; `registrationProblem` refuses re-registration. |
| Evidence from an unrelated guest or generation | The medium and launch bind VM, machine, generation and record digest; export rechecks them. |
| Silent omission of failed or interrupted attempts | Existing gap-free numbering; registered tails classified (§9.4). |

Retry identity: retry = attempt N+1 under a new launch. The prior adverse attempt stays in place, preserved and
exported (unchanged rule).

### 9.4 Interrupted attempts [PROP]

| Interruption point | Durable trace | Classification at export | Visible in |
|---|---|---|---|
| Before launch (registered, start not committed) | `LAUNCHED`, no `ATTACHED launch=` | `UNRESOLVED-NOT-LAUNCHED` | population, receipt `unresolved=`, closure `attempt=` |
| During launch (medium built or attached; start indeterminate) | `EFFECT-COMMITTED start` without settlement | reconciliation first (§15); then `UNRESOLVED-LAUNCH-INDETERMINATE` | the same |
| Before guest recorder entry | `ATTACHED launch=`, start settled, no admission | `UNRESOLVED-NO-GUEST-EVIDENCE` (existing UNRESOLVED) | the same |
| During recording | admission, no `STATUS` | `INTERRUPTED` (existing; adverse) | the same |
| Between phases | an earlier phase admission, no later one, no `STATUS` | `INTERRUPTED` | the same |
| Before or during evidence settlement (`STATUS` write) | members without `STATUS`, or a torn `STATUS` | `INTERRUPTED`; a torn `STATUS` is `INVALID-SETTLEMENT` (refuses export completeness, never repaired) | the same |
| Before export | any of the above with the guest Off | T11 writes `ATTEMPT-INTERRUPTED` (host observation) | the same |

**Rule [PROP].** A registered attempt **never disappears**. It is classified, carried into the receipt with an explicit
owner disposition (§13.4), and listed in the closure.

### 9.5 Separate completeness concepts [PROP]

| Concept | Defined as | Recorded in | Never implies |
|---|---|---|---|
| Attempt settlement | the attempt has a `STATUS` (COMPLETE, FAILED, INVALID or INCONCLUSIVE) | R5 | proof completion; the case being complete |
| Evidence population completeness (`POPULATION-COMPLETE`) | every scheduled case of the guest has K ≥ 1 attempts or an authorized deferral; every registered attempt is classified; no population problem | `POPULATION.txt` line `population=COMPLETE\|INCOMPLETE` | success of any case |
| Export completeness (`EXPORT-VERIFIED`) | the manifest re-verifies every byte of the exported tree and the tree equals the source schedule directory | `COMPLETE` marker (existing; now **only** this meaning) | population completeness |
| Custody completeness (`CUSTODY-COMPLETE`) | EXPORT-VERIFIED and POPULATION-COMPLETE and the host ledgers captured | `POPULATION.txt` line `custody=COMPLETE\|INCOMPLETE` | proof completeness |
| Proof completeness (per case) | the last attempt COMPLETE. Preparation results are always labelled `NOT GATE B EVIDENCE`; formal proof completeness is outside this subsystem. | `POPULATION.txt` `case=<id>\|COMPLETE…` | formal Gate B credit |
| Independent preservation (`PRESERVED`) | owner-approved receipt digest and destination re-verification immediately before use | receipt plus the cleanup ledger `PRESERVATION-VERIFIED` line | retirement eligibility |
| Retirement eligibility (`RETIREMENT-ELIGIBLE`) | PRESERVED and every UNRESOLVED or INTERRUPTED attempt has a receipt disposition other than `retain-source` | plan header `eligibility=` | closure |

The existing single `COMPLETE` marker is narrowed to export byte completeness. The overloaded "NOT SUCCESSFUL" case
text is kept as a case classification only.

---

## 10. Authority and resource commitment (SD-06; D4-43-IR-03)

### 10.1 Common authority identity (frozen A) [PROP]

A = `(record_sha256, generation, record id, stage, operation, guest, schedule_sha256 | none, valid_until,
build_sha256, scripts_sha256, jdk, implementation_commit, medium descriptor sha | none, resources string)`.

1. PowerShell obtains A once from `Assert-GateBAuthority` (unchanged guard path).
2. Java `transition-commit --expect <record_sha256> --operation <op> --guest <g>` re-admits through the owner channel (fresh reading). It **refuses unless its own verdict's A equals the expected values**: no silent replacement.
3. Java then creates `TRANSITION.lock` create-new, containing A and the transition id, and appends `TRANSITION-COMMITTED`.
4. Every later Java subcommand of the same transition (`register`, `export-verify`, `cleanup-plan`, `cleanup-start`, `close-scope`) is given `--transition <id>`. It refuses unless the lock holds that id and its own admission yields the same A.

PowerShell compares the A echoed by every Java call (`ADMITTED record_sha256=`) with its own before acting on the
result (fixes G-03).

### 10.2 Actual effect boundaries [PROP]

Legend for the "Check" column:
- **RA**: adjacent re-observation.
- **L**: local checks: lock held with this id; frozen A re-read from the lock and equal; `now < valid_until − margin`.
- **OC**: owner-channel reconfirmation (the record digest still equals the owner value).

| Boundary | Owner language | Last authoritative observation (immediately before) | Check | Commitment point | Intervening work that could invalidate an earlier check |
|---|---|---|---|---|---|
| Provisioning (create VM, disks) | PS | inventory and free space; A | L, RA, OC | `EFFECT-COMMITTED create-vm` | other host disk use; a parallel transition (prevented by the lock) |
| Medium build and attach | PS | A; descriptor; inventory | L, RA | `EFFECT-COMMITTED build`/`attach` | expiry |
| Guest start | PS | guest state; one-active count; inventory with saved-state reserve | L, RA, OC | `EFFECT-COMMITTED start` | the registration and medium steps before it (now inside the same transition) |
| Guest stop | PS | guest state | L | `EFFECT-COMMITTED stop` | — |
| Launch registration | Java | ledger (no open launch); schedule | L (Java) | `LAUNCHED` write | — |
| Evidence-producing admission (guest) | Java (guest) | medium and launch; attempt directory | guest-side guard | `ADMISSION-<phase>` write | none on the host. Validity: the guest compares `now < valid_until` from the medium (existing guard window check). |
| Export | PS + Java | guest Off; disk id; inventory | L, RA | `EFFECT-COMMITTED export` | guest started in between (prevented by the lock and the Off re-check) |
| Preservation acknowledgement | owner, then Java | destination bytes | re-verify (Java) | `PRESERVATION-VERIFIED` ledger line inside T16 | destination change (§13) |
| Checkpoint creation (Linux) | PS | inventory with full differencing sizes | L, RA, OC | `EFFECT-COMMITTED checkpoint` | — |
| Checkpoint removal or merge | PS | plan line; disk chain observation | L (CB), OC | `EFFECT-COMMITTED` per enumerated line | §14.3 |
| VM unregister or removal | PS | GUID; state Off; checkpoint set as planned | L (CB), OC | per line | — |
| Disk, file or directory deletion | PS | size, identity and type per line (existing checks) | L (CB) | per line | — |
| Final closeout | Java | all closures; ledger settled | L | `SCOPE-CLOSURE kind=final` | — |

### 10.3 Adjacent re-observation versus bounded committed batch [PROP]

**Storage-increasing effects use adjacent re-observation.** Provisioning, medium build, guest start (saved-state
reserve), checkpoint creation and export are each preceded **immediately** by `Assert-GateBStorage` with the frozen A
and the step's worst-case bytes. No reservation is claimed for them. The reason is that the subsystem cannot prevent
non-Gate B processes on the host from consuming F: space. Re-observation at the boundary is the only enforceable form.

**Destructive retirement effects use one exact committed batch.** Its components:

| Aspect | Rule |
|---|---|
| Reserved effect population | exactly the lines of the confirmed plan v2, identified by `effects_sha256 = plan sha256` |
| Resource population | the plan's targets. Each effect frees storage, except merge, whose transient parent growth is already inside the counted dynamic growth of the parent (`Get-GateBInventory` counts each disk at capacity minus allocation; source-derived, [EMP] to confirm). One RA at batch commit establishes that the starting state satisfies the ceiling and floor. |
| Authority identity | frozen A, operation `cleanup`, the scope's guests |
| Expiry semantics | Commit refuses unless `valid_until − now ≥ batch margin` (SD-DEC-05; proposed default 2 h). No effect **starts** after `valid_until`. An effect in progress at expiry is allowed to finish and is settled (it cannot be safely aborted), then the batch stops with `TRANSITION-STOPPED cause=expired`. |
| Permitted intervening work | none of another transition (lock); within the batch, only the plan's lines in order and their observations |
| Consumption | each line is consumed by its `EFFECT-COMMITTED`; a consumed line is never re-run (an ambiguous one is reconciled, §15) |
| Release | the lock is released by `TRANSITION-CLOSED` (every line settled) or `TRANSITION-STOPPED` with `indeterminate=0`; with `indeterminate>0` the lock is retained |
| Interruption | §15 |
| Exclusion of conflicting effects | **Enforced** against other Gate B transitions by `TRANSITION.lock`: create-new on the workspace volume, checked by every transition before admission, never broken automatically. **Not enforced** against arbitrary host administrators or other software, under the existing accepted trusted-operator quiescence boundary (`OwnerDigestChannel` trust note; D4-45 CP-01). Every destructive line re-checks its target's identity, so an external change shows up as a deviation, not a wrong deletion. |
| Reconfirmation | **OC** before the first effect and before each VM-class effect (unregister, checkpoint, merge); **L** before every effect (SD-DEC-04) |

### 10.4 Expiry, rollover, withdrawal and change [PROP]

| Event | Before commitment | After commitment, before an effect | During an effect |
|---|---|---|---|
| Expiry (`valid_until`) | guard and resource admission refuse (existing) | L refuses: the effect never starts; `TRANSITION-STOPPED cause=expired` | the effect finishes and is settled; nothing further starts |
| Generation rollover (owner issues generation n+1) | the guard admits the newer record; the transition binds to it from the start | the next OC sees a different owner digest and stops (`cause=withdrawn`) | as for expiry |
| Digest replacement (same generation, new bytes) | guard digest mismatch refuses | OC stops | as for expiry |
| Withdrawal (owner clears or changes the variable) | refuses | OC stops at the next OC boundary. Between OC boundaries only L-checked file deletions of the confirmed plan continue; the exposure is bounded by SD-DEC-04. | as for expiry |
| Changed resource inventory | RA refuses | RA (storage-increasing) refuses; for batch lines, a target identity mismatch stops | — |
| Changed guest or machine identity | guard refuses | VM GUID and state re-checked per effect; a mismatch stops | — |
| Changed medium identity | descriptor mismatch refuses | the attached image digest is re-checked before start; a mismatch stops | — |

**Owner-approval note [OWNER, SD-DEC-05].** Two policies let work continue past authority expiry or withdrawal. Both
need explicit owner approval:
- An in-progress effect may finish after expiry. This is unavoidable for Hyper-V and filesystem operations that cannot
  be safely interrupted.
- With the recommended OC granularity, already-committed plan file deletions run between OC boundaries without a fresh
  owner-channel read. The bound is the time between consecutive VM-class lines.

### 10.5 Cross-language consistency [PROP]

- **One grammar.** Java owns the ledger grammar and validation. The PowerShell writer function emits exactly the
  documented fields and is exercised against the Java parser by cross-language contract tests (§22, TM-C*).
- **Validation at the effect owner.** PowerShell performs L, RA and the identity re-checks at the Hyper-V and
  filesystem effects it owns. Java performs A-equality, lock ownership and record validation at the record writes it
  owns. Neither language's output is accepted by the other without re-validation.
- **Durability parity.** PowerShell appends use `FileStream(..., FileOptions.WriteThrough)` with read-back, matching
  Java `DSYNC` (fixes G-06).
- **Production decision boundaries and test seams.** The existing `Get-GateBEffects` seam replaces only external
  effects (Hyper-V verbs, owner channel, free space, confirmation). The L, RA, commit and settle logic stays production
  code under every control. `05-Checkpoint.ps1` moves under the same composition (fixes G-16).

---

## 11. Enrolment and trust boundaries (SD-07)

### 11.1 Trust models (preserved from D4-46F) [REQ]

- **Model A.** Owner-operated, admission-only operation under demonstrated exclusive owner custody.
- **Model B.** Required before evidence-bearing recording, and for independently approved retention unless the owner adopts an equivalent independently established custody model. It needs independently verifiable retention and applicable trust verification.
- **Model C.** Deferred.

Preparing a procedure is not trust establishment. No credential, store, GitHub setting or authority medium was touched
by this assignment.

### 11.2 Noncircular witnessed enrolment [PROP]

1. **Independent observation.** The guest is in S04, under a provision-stage authority that grants no recording. With a witness present, the operator runs the read-only `MachineDigestMain` in the guest booted under a setup start. It needs no authority and changes nothing (`MachineDigestMain.java`).
2. **Witnessed identity evidence.** The witness records the exact output bytes, the operator, the guest name and VM GUID (host `Get-VM` observation), the boot context, the command and executable identity, and the UTC time. This is the format the D4-45 review examined: manufactured receipt 1,229 bytes, SHA-256 `4788a6e745720104e39743c107ae6690ae6f4bdddd1fb196e05642cb92ee03a8`, **manufactured preparation evidence only**.
3. **Receipt creation.** The receipt is created outside the repository and the workspace, on the owner-controlled device.
4. **Receipt verification.** The owner verifies the receipt's SHA-256 on an owner-controlled device.
5. **Immutable association [PROP].** The owner places a copy at `F:\GAS-GateB\Enrolment\<name>-<vm guid>.receipt` (read-only) and names its digest in the schedule v2 `guest=` line, together with the machine digest and VM GUID taken from the receipt. The schedule is digest-bound by the owner-approved record. The association is therefore immutable for that generation.
6. **Required before issue and consumption.**
   - `bindingProblem` v2 refuses a record-stage schedule whose guest lines lack a receipt digest, or whose receipt file is absent, has another digest, or names another machine digest or VM GUID.
   - The guest-side guard requires the medium descriptor's `guest_machine` (existing). Export re-verifies the receipt binding against the schedule.
   - The binding is therefore checked before **issue** (owner preparation), before **consumption** (every host record-stage admission) and at **export**.

**Noncircularity.** The observation in steps 1–2 happens under an authority (provision stage) that neither assumes nor
grants the identity being enrolled. The authority that consumes the identity (record stage) is issued only afterwards
and names the receipt's digest. Neither depends on the other's validity.

### 11.3 Credential separation (preserved) [REQ, PROP]

- The host channel uses `gh.exe` pinned at `C:\Program Files\GitHub CLI\gh.exe`, the repository `Rebowitz/GenealogyArchiveSystem`, `github.com`, and owner-login equality on every use (`OwnerDigestChannel.java:62–92`, :381ff).
- The design adds **no** new channel. It reuses `GAS_GATEB_PV_APPROVED` (record) and `GAS_GATEB_RETENTION_APPROVED` (receipt).
- **Future verification requirements** (owner procedure, not performed) for any owner-associated read-only retrieval credential:
  - repository-scoped Variables-read only;
  - the token's returned login equals the owner;
  - no write capability;
  - supported secure-store access under the guard's minimal environment;
  - no override variables;
  - exclusive custody demonstrated for Model A;
  - for Model B, separation such that an approved host operator acting alone cannot write approvals.

### 11.4 Model A versus Model B [PROP]

| | Model A (admission-only) | Model B (evidence-bearing) |
|---|---|---|
| May establish | provision-stage admission, provisioning effects, setup boots, the witnessed enrolment observation, provision retirement (T20) | recording, export custody, owner-approved preservation, scoped retirement, closure |
| Cannot establish | any recording, export or retention authority; any preservation credit; any closure of an evidence-bearing scope | formal Gate B credit (always `NOT GATE B EVIDENCE`) |
| Additional conditions | engineering blockers for provision-stage work resolved (WP-A and the provision-retirement parts of WP-C, §24); approved host, capacity and media | WP-A, WP-B and WP-C implemented and independently reviewed; trust verification (Model B) completed; destination physical identity verified; enrolment receipt bound |

Model A results never substitute for Model B preservation requirements: [REQ] D4-46F, enforced by the stage split. A
provision-stage record has no schedule, so no export, receipt or closure can be admitted under it.

---

## 12. Evidence custody and export (SD-08)

### 12.1 Authoritative evidence population [PROP]

For one guest of one scope, the population is **derived only** from three authoritative inputs:
1. the owner-approved schedule v2 (cases, members, maximum attempts, deferrals);
2. the host ledger `LAUNCHED`, `ATTACHED` and `ATTEMPT-INTERRUPTED` lines for exactly this VM, record digest and schedule digest;
3. the guest attempt files (R5) on the recorded evidence disk.

Files that merely exist never define it; the existing `population` (`EvidenceSchedule.java:653ff`) already refuses
unexpected paths.

Classification, extended:

| Input condition | Classification |
|---|---|
| Registered, admitted, `STATUS=COMPLETE`, members complete | COMPLETE |
| `STATUS=FAILED`, `INVALID` or `INCONCLUSIVE` | the same (adverse, preserved) |
| Admitted, no `STATUS` | INTERRUPTED |
| Registered, not attached or launched | UNRESOLVED-NOT-LAUNCHED |
| Launched, no admission | UNRESOLVED-NO-GUEST-EVIDENCE |
| Evidence without registration, or admission `LAUNCH_SHA256` not matching a `LAUNCHED` line of this VM | refusal (unregistered evidence) |
| Expected member missing | refusal, **unless** the attempt is adverse and the schedule marks the member as conditional on success (existing member rules unchanged) |
| Duplicate member or attempt | refusal |
| Deferred case | DEFERRED (owner decision recorded in the schedule) |

Provenance is checked per admission: schedule, generation, record digest, guest machine, build, scripts, JDK,
descriptor digest **and launch digest**, against the host ledger.

### 12.2 Export [PROP]

| Aspect | Rule |
|---|---|
| Export request identity | the transition id. The export directory is `Evidence\<label>\x<k>` (new per export attempt; k gap-free), replacing the single fixed directory and fixing G-09. |
| Exact source scope | the schedule directory `<schedule id>` on the recorded evidence volume, mounted read-only (existing); the volume root listing is recorded (existing) |
| Expected manifest | derived from the population: every member file of every classified attempt plus the admission and `STATUS` files |
| Member identity | relative path plus SHA-256 plus size |
| Byte verification | hash on the source, copy, hash on the copy (existing), then re-verify the whole tree |
| Missing member | population refusal, so the export stays INCOMPLETE with the reason |
| Extra member | refusal (existing) |
| Interrupted export | the directory stays with `INCOMPLETE` (existing); the transition is STOPPED; reconciliation classifies it |
| Retry | a new attempt `x<k+1>`. The earlier `x<k>` is preserved and listed in the receipt as an adverse export attempt; it is not deleted before preservation. |
| Duplicate export | a second EXPORT-VERIFIED attempt for the same scope refuses unless the source changed. A changed source is itself a refusal, because the guest must stay Off between export and retirement; the lock and the Off re-check enforce this. |
| Conflicting export | two attempts whose manifests differ for the same source refuse at receipt time (owner investigation) |
| Export settlement | `EFFECT-SETTLED export` plus `COMPLETE` (byte completeness only) plus `POPULATION.txt` with `population=`, `custody=` and per-case lines |

**No relabelling [REQ, PROP].** Export reads only the current scope's schedule directory. Another schedule's directory
on the volume refuses (existing D4-45 behaviour). An earlier scope's evidence is never renamed or adopted into a later
schedule. The closure keeps it attributable (§12.5).

### 12.3 Interaction with custody completeness [PROP]

`CUSTODY-COMPLETE` (§9.5) can hold while cases are NOT SUCCESSFUL or attempts UNRESOLVED. It means only that the
**custody** of everything that exists is complete. Retirement additionally needs the §13.4 disposition.

### 12.4 Unresolved evidence [PROP]

An UNRESOLVED or INTERRUPTED attempt's only remaining source may be the guest's system or evidence disk, for example a
recorder that crashed before writing members. Custody preserves its classification and whatever bytes exist on the
evidence volume. It never declares proof completeness. Destroying that source needs the explicit receipt disposition in
§13.4; a generic custody-complete or export-complete status is never sufficient.

### 12.5 Cross-scope custody: the closure [PROP]

The minimum authoritative record for each fact is:

| Fact | Where |
|---|---|
| Predecessor scope | closure `scope=` (schedule id and digest) |
| Successor scope | successor schedule `predecessors=` (owner-approved) |
| Predecessor closure | closure `status=CLOSED`, written only after a fully settled retirement |
| Preserved evidence population | closure `attempt=` and `export=` lines, plus `receipt_sha256` (the receipt holds every member digest) |
| Independent receipt | `receipt_sha256` and `destination=`; re-verified at successor binding and at final closeout |
| Retirement status | `plan_sha256` and `cleanup_ledger_sha256` |
| Continuing retention obligation | `obligation=` and `retained=` (cumulative host ledgers) |
| Final closeout coverage | final closure `covers=` |

**Admissibility of succession [PROP, OWNER SD-DEC-02].**
- A successor may only **require** a closed predecessor. It never registers, exports, retains or retires predecessor attempts or resources.
- The predecessor's guest identities stay retired (lineage rule: a rebuild of the same name is a new identity; a new provisioning of a retired name is allowed only through the existing `-ForNewProvision` lineage rule).
- The existing D4-45D refusals stay: `supersedes`, `reconciled_cleanup_ledger`, foreign same-VM launch history, and foreign volume schedules.

---

## 13. Independent preservation

### 13.1 Preservation contract [PROP; existing parts FACT]

| Element | Rule |
|---|---|
| Exact preserved byte population | every member of every export attempt of the scope; the host ledgers `HOST-<scope>/attachments.txt` and `vm-ids.txt` (existing `HOST_LEDGERS`); the enrolment receipt copies; the retirement plan (written create-new at the destination before the batch, existing) |
| Independent destination identity | the schedule's `retention_destination`, outside the workspace (existing); no link or junction (existing `destinationProblem`) |
| Physical storage identity | the NTFS volume serial (existing `volumeSerial`), recorded in the receipt and plan header; owner live verification of the physical medium is still required (Model B) |
| Destination integrity | every retained member re-hashed |
| Verified member coverage | the receipt lists every member with its digest and size (existing), plus v2 `unresolved=` dispositions |
| Receipt identity | SHA-256 of the canonical receipt text |
| Receipt authority | the owner sets `GAS_GATEB_RETENTION_APPROVED` to that digest after independently verifying the retained bytes. A builder-written receipt without the owner digest is refused (existing). |
| Receipt-to-source association | the receipt names schedule, record, guests and VM GUIDs, and each member's export path, which encodes the export attempt |
| Receipt-to-export association | the receipt names each export attempt's manifest digest (new in v2) |
| Re-verification immediately before retirement | inside T16, after `TRANSITION-COMMITTED` and before the first destructive line, Java re-verifies the destination bytes and writes `PRESERVATION-VERIFIED` |
| Destination change | a different path or volume serial from the receipt refuses; a new receipt and a new owner approval are needed |
| Receipt substitution | the receipt bytes must hash to the owner value, and the owner value is read fresh at OC |
| Missing or altered retained bytes | refusal; the scope stays at S17 or S16 and the owner investigates |

### 13.2 Owner attestation versus independent verification [REQ, PROP]

- The owner digest is an **attestation** that the owner verified the retained bytes. The pre-retirement re-hash is an **independent verification** that the bytes are still there.
- Neither establishes unattended durability of the destination medium.
- A Git repository, a manifest or a receipt alone is **not** independent preservation. Git-backed receipts stay refused (deferral 4).

### 13.3 Unattended durability [EMP]

Whether the destination provides durable independent preservation, for example a separate physical device kept
offline, is an owner operational fact requiring live verification. It is outside design scope.

### 13.4 Retirement of the only source of unresolved evidence [PROP, OWNER SD-DEC-06]

For every UNRESOLVED or INTERRUPTED attempt, receipt v2 carries one `unresolved=<attempt>|<disposition>` line:

| Disposition | Effect |
|---|---|
| `retain-source` | Retirement of the guest's system and evidence disks refuses. The scope cannot close. The owner must later replace this with another approved receipt. |
| `retire-source-acknowledged` | The owner explicitly accepts permanent loss of any unpreserved state in the source. The receipt digest is the owner's authorization. |

There is no default: a missing line refuses plan derivation. This separates custody completeness, proof completeness
and authority to retire the only source (IR-02 h).

---

## 14. Scoped retirement and exact effects (SD-09; D4-44-IR-02)

### 14.1 Exact retirement population [PROP]

The plan v2 is derived by Java from the approved receipt, `vm-ids.txt`, the host ledger and live observation. Its
header binds:
- operation `cleanup` (or `retire-provision`);
- A (record digest and generation);
- scope (schedule id and digest, or `provision:<guest>`);
- mode (`scoped|final|provision`);
- guests and VM GUIDs;
- receipt digest;
- destination and volume;
- eligibility;
- `expect=` post-state.

Its body lists every effect. The canonical identity is the SHA-256 of the plan text (existing). The operator confirms
the first 12 hex characters (existing). The transition commit carries the full digest as `effects_sha256`. **No line
can be executed that is not in the plan, and every line is executed in order or the batch stops.** Population growth
after confirmation is impossible: `cleanup-start` re-derives the plan and refuses unless it is byte-identical
(existing), and T16 re-checks the derivation once more after commit (new).

### 14.2 Direct and indirect effects enumerated [PROP]

**Precondition:** the guest is **Off** at plan derivation and at each VM line. Retirement has no stop effect; stopping
belongs to T11 and keeps evidence semantics separate.

| Line (plan v2) | Effect | Identity re-checked immediately before | Expected post-state observation |
|---|---|---|---|
| `medium=<vm guid>\|<iso sha256>\|<dvd controller:location>` | detach the authority DVD (`Remove-VMDvdDrive`) | the attached path's ISO digest | no `Authority` DVD attached |
| `checkpoint-config=<vm guid>\|<snapshot id>\|<name>\|<avhdx disk ids>` | (only when a checkpoint exists; see §14.3) | snapshot id, name, child disk ids and chain | per the §14.3 option chosen |
| `vm-unregister=<name>\|<vm guid>\|<config path>` | `Remove-VM` (unregister configuration) | GUID, state Off, snapshot set exactly as planned, disk attachments exactly as planned | `Get-VM` has no such GUID (complete enumeration); the planned disk files are still present (unregister must not delete disks) |
| `disk=<rel>\|<size>\|<disk id>\|<role system\|evidence\|checkpoint>\|<parent disk id or ->` | file deletion of the VHDX/AVHDX | size, `DiskIdentifier`, parent id, not attached to any VM | the file is absent |
| `file=<rel>\|<size>\|<identity>` | file deletion (existing identity kinds) | existing checks | absent |
| `dir=<rel>` | empty directory deletion (existing) | empty | absent |
| `expect=<assertion>` | none (post-state assertion) | — | evaluated after the last line: e.g. `no-vm=<guid>`, `no-file-under=Linux/`, `vm-ids-retired=<name>\|<guid>` |

**No combined effect [PROP].** Authorizing a VM GUID authorizes only `vm-unregister` of that GUID. Each disk, medium,
checkpoint and file effect needs its own line (fixes G-05). The current `RemoveVm` effect (snapshot removal + merge
wait + `Remove-VM`) is retired as obsolete.

**Effects not fully controlled or observable:**
- Hyper-V's internal handling of checkpoint configuration and of the AVHDX chain at unregister.
- Antivirus or indexing holds on files.
- Volume-level allocation after deletion.

Each of these is handled by the observation-based settlement: an effect is settled only when its post-state is
observed, and otherwise it is `EFFECT-FAILED` or `EFFECT-INDETERMINATE`.

### 14.3 Checkpoints and merge [PROP, OWNER SD-DEC-07, EMP]

The Windows guest is checkpoint-free [REQ]: plan derivation refuses any Windows snapshot. For the Linux guest (at most
one checkpoint under `checkpoint`), the design offers two options:

- **Option N, no-merge retirement (recommended).** Because the whole guest is being retired, its disks are deleted, so
  nothing needs merging.
  - `vm-unregister` is planned with the checkpoint still present.
  - The AVHDX and its parent are then deleted as `disk=` lines, child first.
  - No `Remove-VMSnapshot`, and no merge, is ever invoked.
  - [EMP] It must be empirically confirmed, under separate authority, that `Remove-VM` on a VM with one standard
    checkpoint unregisters without merging and leaves both disk files byte-unchanged. Until then the plan refuses a
    guest with a checkpoint (conservative refusal) and Option N is not usable.
- **Option M, enumerated merge.** `checkpoint-config` plus a `merge=<child id>-><parent id>` line, with the expected
  post-state: child absent, parent `DiskIdentifier` unchanged, parent size ≤ its maximum. Under the inventory rule this
  is resource-safe [SRC-EXP], but it mutates the parent bytes before deletion and adds an indeterminate-merge state
  (§15). It is not recommended.

**Owner alternative.** Owner alternative (SD-DEC-07 b): do not authorize the Linux checkpoint in the minimum usable
lifecycle. Then no retirement ever meets a checkpoint, and the 106 GiB Linux peak falls to 64 GiB (§17).

### 14.4 Per-effect commitment and settlement [PROP]

For every plan line:

| Step | What happens |
|---|---|
| Exact identity | the line's identity |
| Required authority | frozen A, with OC for VM-class lines |
| Required resource state | none beyond the batch-commit RA (destructive) |
| Required preservation state | `PRESERVATION-VERIFIED` in this transition |
| Commitment point | `EFFECT-COMMITTED plan=<sha> line=<n>` (write-through, read back) |
| Actual effect | the cmdlet or file operation |
| Success observation | the expected post-state, freshly observed |
| Failure observation | the target observed **unchanged**, so `EFFECT-FAILED`, and the batch stops |
| Indeterminate | any other observation, or an exception after which the state cannot be established, gives `EFFECT-INDETERMINATE` and the batch stops with the lock retained |
| Durable settlement record | the line in the cleanup ledger (R9, at the destination) **and** a mirrored settle line in the host ledger, so both workspace and destination histories hold it |

**Grouping.** The batch is a group, but each member is its own committed and settled line inside the single confirmed
population. No line covers more than one identity-checked target.

### 14.5 Interrupted retirement: see §15.

### 14.6 Provisioning recovery (abandoned or interrupted provisioning) [PROP, OWNER SD-DEC-10]

| Aspect | Rule |
|---|---|
| Authority | a provision-stage record (stage=provision, `schedule_sha256=none`, `schedules=none`, guest `unprovisioned`) whose operations include `retire-provision` (new member of `PROVISION_OPERATIONS`) |
| Applicability | the named guest's current identities in R4, plus R3 provisioning intents (`EFFECT-COMMITTED create-*`) of provisioning transitions for that name |
| Exclusion | refuses if R3 holds any `ATTACHED`, `LAUNCHED`, `RESTARTED`, export or receipt line for the VM GUID; if the evidence volume (mounted read-only) holds any schedule directory; if any workspace entry outside the guest's folder would be affected; or if any resource is attributed only by name |
| Population | VM unregister, the system and evidence disk files by `DiskIdentifier`, the GUID-named configuration files, the installation DVD detachment, and the empty guest directories. The plan v2 has `mode=provision`. |
| Indeterminate creation | a resource whose intent line exists but whose settlement and R4 line do not (crash in T01). The plan includes it only if reconciliation (§15) classified it `verified-complete` by name, path and creation time after the intent, and its GUID or disk id is now recorded through the `RECONCILED` line. Otherwise refusal persists until the owner decides. |
| Result | R4 `-Retired` lineage line, and the name returns to S00 |
| No loophole | the operation cannot be admitted in a record stage. Its plan cannot name ISO, Authority, Evidence, other guests or workspace files. It needs operator confirmation and the same committed batch rules. |

---

## 15. Interruption and recovery [PROP]

### 15.1 Detection

At admission of **any** transition, Java refuses if:
- `TRANSITION.lock` exists;
- the host ledger's last committed transition has unsettled `EFFECT-COMMITTED` lines;
- the last line is torn;
- the cleanup ledger is open (existing `cleanupLedgerProblem`).

The refusal names the transition and the effects. The only admissible transition is then **reconciliation**.

### 15.2 Reconciliation transition (operation of the interrupted transition: `cleanup`, `provision`, `record`, `export`)

1. **Read-only observation.** Java derives the unsettled effect list. PowerShell observes each target exactly as the line's identity requires: VM enumeration, disk identity, file presence, hash and size, guest state. Nothing is mutated.
2. **Classification** per effect:
   - `verified-complete`: the expected post-state is observed, and the target can only have reached it through this effect (for example, a planned file is absent with no other plan or transition able to remove it, the lock having been held).
   - `verified-failed`: the target is observed unchanged.
   - `not-started`: no `EFFECT-COMMITTED` exists for the line.
   - `ambiguous`: any other observation, for example a VM unregistered but its configuration partly present, a disk with a changed identity, or a merge in progress.
3. **Record.** `RECONCILED` lines are appended, then `TRANSITION-STOPPED` for the original transition. The lock is released only if no line is `ambiguous`.
4. **Continuation.**
   - **Destructive batches.** The remainder is a **new plan** (new digest, new confirmation, new commit). It includes the `RECONCILED` lines' digest in its header. Lines `verified-complete` are omitted, and `verified-failed` or `not-started` lines are included again. Nothing is re-run implicitly.
   - **Ambiguous destructive effects.** These are never retried automatically. They need an owner decision recorded as an owner-approved receipt or record amendment (a new generation) naming the effect and the decided handling.
   - **Non-destructive transitions.** For example an indeterminate `Start-VM`, where reconciliation observes Running or Off. They continue under a new transition. If the observation was Running without settlement, the launch's attempts are classified at T11 as usual.

### 15.3 Point-by-point retirement interruption [PROP]

| Interruption point | Ledger state | Classification | Next |
|---|---|---|---|
| Before the first effect | commit, no effect lines | `not-started` for all | new plan (identical), new confirmation |
| After commitment, before the effect | `EFFECT-COMMITTED` without effect | verified-failed (target unchanged) | included again |
| During an effect | committed, no settle | observation-based | as classified |
| After the effect, before settlement | committed, no settle | `verified-complete` if the expected post-state is observed | omitted |
| Between effects | last line settled | `not-started` for the rest | new plan for the rest |
| After a partial batch | mixed | per line | new plan |
| During a checkpoint merge (Option M only) | committed, no settle | `ambiguous` unless child absent, parent id unchanged and the parent's `Get-VHD` is consistent | owner |
| During VM removal | committed, no settle | complete if the GUID is absent and planned disks present unchanged; failed if the VM is present and unchanged; otherwise ambiguous | as classified |
| Before final closeout | plan settled; no closure | — | `close-scope`/`close-final` (idempotent verification) |

### 15.4 Stale lock and Saved guests [PROP]

- **Stale lock.** A crashed transition leaves the lock. Only a reconciliation transition (or, for a torn ledger, an owner-decided correction, SD-DEC-13) releases it. No timeout ever breaks a lock.
- **Saved guest.** A guest found **Saved** is never resumed (deferral 2). It is classified `RECOVERY-PENDING`. A separately authorized `discard-saved-state` effect (SD-DEC-09) may remove the saved state under the attempt's launch; the attempt is then `INTERRUPTED` through `ATTEMPT-INTERRUPTED cause=saved-state-discarded`. Otherwise the guest stays Saved and blocks retirement. `AutomaticStopAction ShutDown` (set at creation, `New-GateBGuest` :801) makes a host shutdown produce Off, not Saved; Saved arises only from an explicit action.

---

## 16. Sequential Linux and Windows lifecycle (SD-10)

### 16.1 Walkthrough (conceptual; not an operational instruction) [PROP]

| Step | Under | States | Result |
|---|---|---|---|
| 1 | G1: provision-stage record naming Linux (unprovisioned), `predecessors` n/a (no schedule) | S00→S04 | Linux provisioned. The workspace holds `Linux\`, ISO and `vm-ids.txt`. |
| 1a | witnessed enrolment | S04→S05 | receipt verified by the owner |
| 1b | G2: record-stage record and schedule v2 `SC-a` naming Linux with machine and receipt digests, `predecessors=none` | S05→S06 | authority to record |
| 2–3 | G2 | S07–S13 repeated per launch | every Linux attempt registered, settled or classified |
| 4 | G2 `export` | S14→S15 | `Evidence\SC-a-Linux\x1` EXPORT-VERIFIED, custody COMPLETE |
| 5 | receipt → owner approval | S16→S17 | preserved at the destination |
| 6 | G2 `cleanup`, mode **scoped** v2 | S18→S19 | **Plan v2 scope:** Linux VM unregister, Linux disks and files, the scope's `Authority\*.iso` media of the Linux VM, the scope's local `Evidence\SC-a-Linux\x*` (preserved and verified), its empty directories. **Retained:** `ISO\` (shared installation media; the Windows ISO is still needed), `Authority\attachments.txt`, `vm-ids.txt`, `admitted-generations.txt`, `workspace.id` and `Enrolment\` receipts (cumulative records). |
| 7 | `close-scope` | S21 | `SCOPE-CLOSURE` for `SC-a` at the destination, naming the host-ledger and `vm-ids.txt` prefix digests |
| 8 | G3: provision-stage record naming Windows (unprovisioned) | S00→S04 (Windows) | provisioning proceeds; the inventory still requires Linux to be recorded as retired (existing `-Retired` handling) |
| 8a–8b | enrolment; G4 record-stage record and schedule v2 `SC-b` naming Windows, `predecessors=SC-a:<closure sha>` | S06 | the guard verifies the closure (§7.3) |
| 9–10 | G4 | S07–S13 | Windows attempts |
| 11 | G4 export and preservation | S15–S17 | `Evidence\SC-b-Windows\x1`, receipt approved |
| 12 | G4 `cleanup` mode **final** v2 | S18–S19 | Plan: Windows VM and disks, Windows authority media, the local Windows export, `ISO\` (approved media), and the cumulative records `Authority\attachments.txt`, `vm-ids.txt`, `admitted-generations.txt`, `Enrolment\` — **only after** the final receipt retains them byte-identically. Then empty directories. `workspace.id` is retained or removed per SD-DEC-12. |
| 13 | `close-scope` (`SC-b`) then `close-final` (`covers=SC-a…, SC-b…`) | S21→S24 | the final closure verifies both closures, both receipts' destination bytes, and an empty workspace (except the SD-DEC-12 marker) |

### 16.2 What prevents the sequence today [FACT, SRC-EXP]

| Blocker | Kind | Addressed by |
|---|---|---|
| G-10: a scoped plan leaves the export and authority media | FACT | the scoped plan v2 includes them after preservation (SD-DEC-08) |
| G-11: full cleanup targets a retired guest (refusal) | SRC-EXP | the final mode derives targets from the current scope's schedule guests only; a retired guest is verified absent through its predecessor closure |
| The full plan refuses unexpected `Evidence\` children (G-10) | FACT | eliminated, because predecessor exports are removed at scoped retirement |
| D4-45D refuses foreign schedules | FACT (preserved) | the closure is a different mechanism: no adoption, no continuation |
| No provision-stage retirement | FACT | §14.6 |
| The enrolment receipt is unbound | FACT | §11.2 |

No governing requirement prevents the sequence once SD-DEC-02 and SD-DEC-08 are decided.

### 16.3 Persistent resource and identity requirements [REQ]

- **D-8.** D-8 identity and Linux exclusion schedules are unchanged; they are cases of the Linux scope (`D-8-identity`, `D-8-linux-exclusion`) and stay outstanding.
- **V-H(6) clone lineage.** It needs a verified source lineage, a distinct guest OS identity, a frozen authenticated parent and measured child growth. **A rebuild is never represented as a clone**: a rebuild gets a new VM GUID, a new machine digest, a new enrolment receipt and a new generation (existing lineage rule plus §11). Clone stays deferred and is not part of this lifecycle.
- **Windows stalled-copy and native-rename.** These remain separate actual-operation schedule obligations with their own limits (the W3 calibration state is future and separately authorized). This design neither satisfies nor weakens them.
- **No action.** This design performs no storage acquisition, VM creation, cloning, calibration or resource mutation.

---

## 17. Resource feasibility (modeled; not actual free space)

### 17.1 Limits [REQ]

| Limit | Value |
|---|---|
| Ceiling | 140 GiB = **150,323,855,360 B** |
| Floor | 30 GiB = **32,212,254,720 B** |
| Active guests | one |
| Headroom | 5 GiB = **5,368,709,120 B**, inside every admission |
| Stricter authenticated limits | apply (min ceiling, max floor; `Get-GateBEffectiveLimits` :52) |

None of these values is evidence of actual available storage.

### 17.2 Prior modeled arithmetic, reconciled [REQ, FACT from `PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`]

| Quantity | GiB | Bytes |
|---|---:|---:|
| Windows conditional peak W4 (6 media/saved-state attribution + 80 + 2 + 18 + 8 + 0.5 + 4) | 118.5 | 127,238,406,144 |
| Additional saved-state reserve when concurrently counted | 6 | 6,442,450,944 |
| Qualified combined peak | 124.5 | 133,680,857,088 |
| Margin under the ceiling | 15.5 | 16,642,998,272 |
| Margin without the extra 6 GiB | 21.5 | 23,085,449,216 |
| Windows peak without W3 calibration | 110.0 | 118,111,600,640 |
| Linux peak (L1–L4) | 64.0 | 68,719,476,736 |
| Linux peak with the optional checkpoint (+42 GiB differencing at full size) | 106.0 | 113,816,633,344 |

**The 15.5 GiB margin is a ceiling margin, not free space on F:.** Each live admission recomputes with actual ISO
bytes, actual reserves and the effective limits.

### 17.3 Why succession is required (Alternative C check) [PROP, modeled]

Coexisting provisioned guests: Linux 40 + 2 + 4 (static-memory reserve, counted for every non-Saved guest,
`GateBVm.psm1:158`) = 46 GiB; Windows 80 + 2 + 6 = 88 GiB; ISOs 9; two exports 4 + 4; headroom 5:

**156 GiB = 167,503,724,544 B**, exceeding the ceiling by 16 GiB (17,179,869,184 B) before any W3 calibration state
(+8.5 GiB = 9,126,805,504 B). Even after deleting the Linux local export (preserved), coexistence needs 152 GiB
(163,208,757,248 B). Therefore the Linux guest must be retired before Windows provisioning: **the closed-scope
succession is resource-necessary, not stylistic.**

### 17.4 Effects of the design on the arithmetic [PROP]

| Change | Effect |
|---|---|
| Per-launch authority media (~16 MiB each, kept until retirement) | Each is a counted workspace file. Ten launches ≈ 160 MiB = 167,772,160 B, inside the existing headroom and well inside the margin; each launch's admission counts it adjacently. |
| Export attempts `x<k>` | each retry adds up to the 2× evidence-disk admission (4 GiB = 4,294,967,296 B); admitted adjacently, so a retry that does not fit refuses |
| Scoped retirement removing the Linux export and media before Windows | the Windows phases start from the "previously counted 18 GiB" term (ISOs 9, Linux export 4, headroom 5) minus the 4 GiB Linux export: a 4 GiB improvement, not relied on |
| Merge | no new transient beyond counted dynamic growth [SRC-EXP]; Option N avoids merge entirely |

### 17.5 Clone estimates (unchanged, not authorized) [REQ]

| Scenario | GiB | Bytes |
|---|---:|---:|
| Full copy | 188.0 | 201,863,462,912 |
| Full copy plus export allowance | 192.0 | 206,158,430,208 |
| Clone alongside the W3/W4 state | 200.5 | 215,285,235,712 |
| Largest modeled method | 268.0 | 287,762,808,832 |

None of these is established feasible within the limits. The conditional frozen-parent child allowance of 19.5 GiB
(20,937,965,568 B) drops to 13.5 GiB (14,495,514,624 B) with the extra 6 GiB in the same phase. It is a planning
assumption only, not authorization or proof. Clone and storage acquisition stay deferred.

---

## 18. Deferred capabilities and minimum usable lifecycle (SD-11)

### 18.1–18.7 Evaluations [PROP]

1. **Cross-generation successor.** General continuation (adopting attempts or resources across generations) stays **deferred** (D4-45D). A narrowly defined **closed-scope succession** (§12.5) is proposed as supported. Its boundary: the predecessor is fully retired, with no shared attempts or resources, only closure verification. Recommended in place of general succession.
2. **Saved-state resume.** **Cold-start only** (recommended). The explicit refusal stays. The recovery path is the SD-DEC-09 discard or leaving the guest Saved (it blocks retirement), with the attempt classified INTERRUPTED.
3. **Interrupted cleanup.** **Stop-and-reconcile** (§15) is sufficient and keeps ordinary interruption recoverable. Automatic retry of an ambiguous destructive effect is excluded.
4. **Git durability.** Remains **deferred and refused**. The owner-channel receipt is the only model.
5. **Provisioning recovery.** **Required before live admission** (§14.6). It is not deferrable.
6. **Two-schedule final closeout.** **Required before beginning a sequence** that retires Linux and then operates Windows (§12.5, §16). It is not deferrable.
7. **Enrolment receipt binding.** **Required before record-stage authority is issued or consumed** (§11.2). It is not deferrable.

### 18.8 Deferral decision table

| Area | Proposed supported behaviour | Proposed deferred behaviour | Governing basis | Required refusal | Recovery path | Operational prerequisites | Owner decision? | Consequence if deferred | Existing or new deferral |
|---|---|---|---|---|---|---|---|---|---|
| 1 Cross-generation successor | closed-scope succession by closure digest | continuation and adoption; `supersedes`; reconciled ledgers | D4-45D | `supersedes≠none`, `reconciled_cleanup_ledger≠none`, foreign same-VM history and foreign volume schedules refuse (existing); a successor naming an invalid or absent closure refuses (new) | close the predecessor properly first | WP-C implemented and reviewed | **Yes** (SD-DEC-02) | without closure, the sequence is impossible (§16.2) | existing deferral narrowed by a new supported mechanism |
| 2 Saved-state resume | cold start only | resume of saved state | D4-45 CP-03 | 08 refuses Saved (existing) | SD-DEC-09 discard under its own authority, or hold | none | Yes (SD-DEC-09) | Saved guests block retirement until decided | existing |
| 3 Interrupted cleanup | stop, reconcile, new plan | automatic retry; ambiguous auto-resolution | D4-45 CP-05 (refuse restart) | an open ledger refuses all but reconciliation | §15 | WP-A, WP-C | Yes (SD-DEC-13 for the torn-ledger case) | without it, an interruption strands the scope (today's state) | existing deferral replaced by supported reconcile |
| 4 Git durability | none | Git-backed receipts | D4-45 CP-05; D4-46F | `git:` receipt model refuses (existing) | owner-channel receipt | — | No | none | existing |
| 5 Provisioning recovery | `retire-provision` (§14.6) | — | D4-44-IR-01 residual; D4-45 review | evidence-bearing VMs refuse | §15 then T20 | WP-A, WP-C | Yes (SD-DEC-10) | live admission-only authority stays blocked | new supported (previously missing) |
| 6 Two-schedule closeout | scoped v2 retirement + closure + final closure | — | D4-44-IR-02 | a successor without a closure refuses; final without all closures refuses | §15 | WP-C | Yes (SD-DEC-02, -08, -12) | the two-guest sequence must not begin | new supported |
| 7 Enrolment receipt binding | schedule v2 receipt digest, file binding, export recheck | — | D4-45 CP-08 | a record-stage schedule without a bound receipt refuses | re-observe, new generation | WP-B; actual witnessed enrolment (Model A or B) | Yes (SD-DEC-11) | no recording authority can be issued | existing deferral ended for record stage |

**Minimum usable lifecycle [PROP]:**
- cold-start only;
- checkpoint-free for both guests (SD-DEC-07 b recommended);
- closed-scope succession;
- stop-and-reconcile;
- owner-channel receipts only;
- provisioning recovery;
- bound enrolment receipts.

---

## 19. Invariants (SD-12)

Every invariant is **proposed**. None is enforced until future implementation establishes it at the named boundary
and an independent review verifies it.

### 19.1 Established invariant families

| ID | Statement | Governing basis | Authoritative state | Enforcing component | Enforcement boundary | Failure behaviour | Recovery | Future verification |
|---|---|---|---|---|---|---|---|---|
| I-1 Stage and lifecycle authority | Every transition occurs within an explicitly authorized lifecycle scope: the stage, operation, schedule or provision scope, and the guest. | R-1; D4-45 CP-04 | R1, R2 | `PersistentGuard`; the transition commit | every admission and every commit | refuse; nothing changed | issue the correct authority | unit and contract tests; actual admission |
| I-2 Confinement | No effect escapes the exact guest, machine, medium, operation, resource or evidence scope. | R-1; FC-05/06 | A; plan; schedule | guard; L checks; plan line identity checks; `requireInAttempt` | each effect | refuse or stop | reconciliation | fault injection; production-composition controls |
| I-3 Immutable execution identity | A (record digest, build, scripts, JDK, commit, medium, launch) cannot be substituted after commitment. | D4-43 CP-04; FC-05 | lock A; `LAUNCHED`; medium v2 | Java commit and subcommand A-equality; PowerShell A comparison; guest launch check | each Java call; each effect; each phase admission | refuse or stop | new transition under the new authority | substitution negatives (TM-N06) |
| I-4 Completeness | Every registered attempt and required member stays attributable, including adverse and interrupted ones. | D4-44 CP-02; D4-45 CP-02 | R3 `LAUNCHED`; R5; POPULATION | `population` v2; receipt v2; closure | export; receipt; closure | refuse export completeness or closure | classify, never erase | TM-N01/N11/N12 |
| I-5 Preservation before deletion | Retiring an evidence-bearing source requires an owner-approved receipt, a re-verified destination and the exact retirement authorization, including the unresolved disposition. | D4-44-IR-02; R-7 | R8; `PRESERVATION-VERIFIED` | `verifyRetention`; T16 | before the first destructive line | refuse | new receipt | TM-N12–N15 |
| I-6 Adjacent resource and authority commitment | Every actual effect runs under a valid committed A and the applicable resource state at its boundary. | D4-43-IR-03; R-2 | lock A; RA observation | L, RA, OC | each effect | stop with settlement | reconciliation and a new transition | TM-N07/N08; actual admission observation |
| I-7 Installer and preparation prerequisites | Accepted installer, distribution, identity, migration, layout, staging and execution prerequisites remain effective. | governing supplement; GAS-P4-008 | governing documents | unchanged components | outside this subsystem | — | — | no change; focused re-verification only where touched (§28) |
| I-8 Interruption and recovery | Interruption never creates an authorized successor, erases unresolved state or converts ambiguity into success. | D4-45 CP-05; D4-46V §15.4 | R3/R9 unsettled lines; lock | admission refusal; reconciliation | every admission | refuse all but reconciliation | §15 | TM-N16/N17 |

### 19.2 Derived invariants

| ID | Statement | Enforcing component and boundary | Failure | Future verification |
|---|---|---|---|---|
| DI-1 One authoritative source per fact | Each fact in §4.3 has exactly one authoritative record (§7.1); every other occurrence is a digest reference. | record validators | conflicting record refuses | contract tests |
| DI-2 Durable attempt before evidence | An `ADMISSION-<phase>` exists only if a consumable `LAUNCHED` (§9.1) lists its attempt and phase. | guest `openAttempt` v2 (before the first write); export (after) | refuse | TM-N01/N02 |
| DI-3 Immutable enrolment receipt association | Record-stage authority names a receipt digest bound to machine and VM GUID; it is checked at issue, consumption and export. | `bindingProblem` v2; export | refuse | TM-N09 |
| DI-4 Exact authority digest continuity | All Java and PowerShell steps of one transition use one A. | commit; subcommands; PowerShell comparison | stop | TM-N06 |
| DI-5 Exact direct and indirect effect population | Only plan v2 lines execute; no combined VM effect. | Java plan; PowerShell executor | stop | TM-N15 |
| DI-6 Closed-scope succession | A successor requires verified predecessor closures and adopts nothing. | `bindingProblem` v2 | refuse | TM-N18/N19 |
| DI-7 Distinct custody, proof and retirement statuses | §9.5 statuses are separate and none implies another. | `POPULATION.txt`; receipt; plan header | — | TM-P05 |
| DI-8 No implicit destructive authority | No destructive effect without a confirmed plan digest under a committed `cleanup`/`retire-provision` transition; resource pressure is never cleanup authority (existing). | executor | refuse | TM-N14 |
| DI-9 No automatic retry of ambiguous destructive effects | An ambiguous classification blocks until an owner decision. | reconciliation | block | TM-N16 |
| DI-10 Single active transition | At most one Gate B transition holds `TRANSITION.lock`; the lock is never broken automatically. | Java commit | refuse | TM-N20 |
| DI-11 Intent before identity | Every created resource has an intent line before creation; R4 identity lines follow settlement. | PowerShell effect wrapper | attributable indeterminate | TM-N21 |

---

## 20. Required diagrams (SD-13)

The diagrams show only transitions defined in §8 and the textual rules. **No diagram implies atomicity.** Every
arrow that crosses Java, PowerShell, Hyper-V or the guest is a separately committed and settled step.

### Diagram A: Provisioning and abandoned-provision recovery

```mermaid
stateDiagram-v2
    [*] --> S00_UNPROVISIONED
    S00_UNPROVISIONED --> S01_PROVISION_ADMITTED: T01 guard(stage=provision, op provision) + commit + lock
    S01_PROVISION_ADMITTED --> S02_PROVISIONING: EFFECT-COMMITTED create-* (RA before each)
    S02_PROVISIONING --> S04_PROVISIONED_UNENROLLED: all effects SETTLED, config verified, T02 close
    S02_PROVISIONING --> S03_PROVISION_PARTIAL: effect FAILED / INDETERMINATE / crash
    S03_PROVISION_PARTIAL --> RECONCILIATION: next admission refuses except reconciliation
    RECONCILIATION --> S03_PROVISION_PARTIAL: RECONCILED (no ambiguity)
    RECONCILIATION --> OWNER_DECISION: ambiguous
    S03_PROVISION_PARTIAL --> P1_PROVISION_RECOVERY_ADMITTED: T20 guard(stage=provision, op retire-provision)
    S04_PROVISIONED_UNENROLLED --> P1_PROVISION_RECOVERY_ADMITTED: abandoned before enrolment
    P1_PROVISION_RECOVERY_ADMITTED --> P2_PROVISION_RETIRED: plan v2 (mode=provision) lines SETTLED
    P1_PROVISION_RECOVERY_ADMITTED --> REFUSED: any ATTACHED/LAUNCHED/evidence for the VM
    P2_PROVISION_RETIRED --> S00_UNPROVISIONED: vm-ids -Retired lineage
    S04_PROVISIONED_UNENROLLED --> S05_ENROLMENT_OBSERVED: witnessed read-only observation
```

### Diagram B: Witnessed enrolment and receipt binding

```mermaid
sequenceDiagram
    participant Op as Operator (host)
    participant G as Guest (setup boot, no recording authority)
    participant W as Witness
    participant O as Owner (owner device)
    participant R as Repository (record + schedule v2)
    participant Gd as PersistentGuard
    Op->>G: start under op setup (provision stage)
    G->>G: MachineDigestMain (read-only) -> machine_sha256
    W->>W: record output bytes, operator, guest, VM GUID, boot, executable, UTC
    W->>O: external receipt
    O->>O: verify receipt SHA-256
    O->>R: place receipt copy in Enrolment\ and name its digest + machine + VM GUID in schedule v2 guest line
    O->>R: approve record-stage record (schedule_sha256 binds schedule v2)
    O->>Gd: set GAS_GATEB_PV_APPROVED = record digest
    Gd->>Gd: bindingProblem v2: receipt present, digest, machine, VM GUID equal
    Note over Gd: issue/consumption refuses without the bound receipt, export re-verifies
```

### Diagram C: Attempt registration and evidence-producing lifecycle

```mermaid
sequenceDiagram
    participant PS as PowerShell 08
    participant J as Java (guard, register, commit)
    participant L as Host ledger
    participant HV as Hyper-V
    participant M as Per-launch medium v2
    participant Rc as Guest recorder (admit/openAttempt v2)
    PS->>J: transition-commit --expect A (record/resume)
    J->>L: TRANSITION-COMMITTED (lock held)
    PS->>J: register attempts (A-equal)
    J->>L: LAUNCHED launch=U attempts=... (DSYNC, read back)
    PS->>PS: L + RA
    PS->>L: EFFECT-COMMITTED build/attach
    PS->>M: build ISO with LAUNCH.txt = exact LAUNCHED bytes
    PS->>HV: attach, verify image digest
    PS->>L: ATTACHED launch=U descriptor_sha256=...
    PS->>L: EFFECT-COMMITTED start
    PS->>HV: Start-VM
    PS->>L: EFFECT-SETTLED start (Running observed)
    Rc->>M: read descriptor + LAUNCH.txt
    alt attempt/phase/operation in launch U and chain holds
        Rc->>Rc: ADMISSION-phase (LAUNCH, LAUNCH_SHA256) create-new
        Rc->>Rc: members ... STATUS on last phase
    else direct entry / unregistered / other launch / settled attempt
        Rc-->>Rc: REFUSED before any evidence write
    end
    Note over PS,L: interruption: no STATUS -> T11 ATTEMPT-INTERRUPTED, never erased
```

### Diagram D: Export and evidence population reconciliation

```mermaid
flowchart TD
    A["Guest Off, lock held, A frozen"] --> B["RA: 2 x evidence disk"]
    B --> C["EFFECT-COMMITTED export x_k"]
    C --> D["read-only mount, volume root listing, schedule directory only"]
    D --> E["copy + hash, manifest"]
    E --> F{"population v2: schedule cases,<br/>LAUNCHED / ATTACHED / INTERRUPTED lines,<br/>admissions incl. LAUNCH_SHA256"}
    F -->|"unregistered evidence, foreign launch, unexpected member"| X["INCOMPLETE kept with reasons"]
    F -->|"missing required member"| X
    F -->|"all classified"| G["POPULATION.txt: population and custody status,<br/>per-attempt classes incl. UNRESOLVED-*"]
    G --> H{"manifest re-verifies all bytes?"}
    H -->|no| X
    H -->|yes| I["COMPLETE = EXPORT-VERIFIED only"]
    X --> J["retry = new export attempt x_k+1, x_k preserved"]
    I --> K["EFFECT-SETTLED export"]
```

### Diagram E: Independent preservation and scoped retirement

```mermaid
flowchart TD
    A["EXPORT-VERIFIED + CUSTODY-COMPLETE"] --> B["receipt v2: members, export manifests,<br/>unresolved dispositions, closure_intent"]
    B --> C["owner verifies retained bytes at the independent destination"]
    C --> D["owner sets GAS_GATEB_RETENTION_APPROVED"]
    D --> E["plan v2 derived: medium, vm-unregister, checkpoint-config if any,<br/>disk, file, dir, expect"]
    E --> F{"every unresolved attempt has a<br/>disposition other than retain-source?"}
    F -->|no| R["REFUSED: source retained"]
    F -->|yes| G["operator confirms the plan digest"]
    G --> H["transition-commit with effects_sha256 = plan digest"]
    H --> I["re-verify destination bytes: PRESERVATION-VERIFIED"]
    I --> J["per line: L, plus OC for VM-class lines,<br/>EFFECT-COMMITTED, effect, observe"]
    J -->|"expected post-state"| K["EFFECT-SETTLED"]
    J -->|unchanged| L1["EFFECT-FAILED: stop"]
    J -->|other| M["EFFECT-INDETERMINATE: stop, lock kept"]
    K -->|"more lines"| J
    K -->|"last line and expect lines hold"| N["CLEANUP-COMPLETED, then SCOPE-CLOSURE"]
```

### Diagram F: Authority and resource commitment

```mermaid
sequenceDiagram
    participant PS as PowerShell (effect owner: Hyper-V, files)
    participant J as Java (decision owner: guard, ledger, plan)
    participant OC as Owner channel
    participant FS as Workspace / ledger / lock
    PS->>J: Assert-GateBAuthority (operation, guest)
    J->>OC: read approved digest
    J-->>PS: A (record_sha256, gen, op, guest, schedule, valid_until, ...)
    PS->>J: transition-commit --expect A
    J->>OC: fresh read, require equal A
    J->>FS: TRANSITION.lock create-new, TRANSITION-COMMITTED
    loop each effect
        PS->>FS: L: lock id + A equal, now < valid_until - margin
        opt storage-increasing
            PS->>PS: RA: Get-GateBInventory + free space vs effective limits
        end
        opt VM-class or first effect
            PS->>J: reconfirm --expect A
            J->>OC: fresh read, equal?
        end
        PS->>FS: EFFECT-COMMITTED (write-through, read back)
        PS->>PS: actual effect
        PS->>FS: EFFECT-SETTLED | FAILED | INDETERMINATE (observed)
    end
    PS->>J: transition-close
    J->>FS: TRANSITION-CLOSED / STOPPED, release lock iff indeterminate=0
```

### Diagram G: Sequential Linux and Windows lifecycle

```mermaid
flowchart LR
    subgraph LinuxScope["Linux scope"]
      L1["G1 provision Linux"] --> L2["witnessed enrolment"] --> L3["G2 record SC-a,<br/>predecessors=none"] --> L4["attempts"] --> L5["export"] --> L6["receipt approved,<br/>independent destination"] --> L7["scoped retirement v2:<br/>VM, disks, media, local export"] --> L8["SCOPE-CLOSURE SC-a"]
    end
    subgraph WindowsScope["Windows scope"]
      W1["G3 provision Windows"] --> W2["witnessed enrolment"] --> W3["G4 record SC-b,<br/>predecessors=SC-a closure"] --> W4["attempts"] --> W5["export"] --> W6["final receipt incl.<br/>cumulative host records"] --> W7["final retirement v2"] --> W8["SCOPE-CLOSURE SC-b"]
    end
    L8 -->|"closure digest named in the successor schedule,<br/>no adoption of attempts or resources"| W1
    W8 --> F["CLOSURE kind=final covers SC-a and SC-b,<br/>verifies both destinations and an empty workspace"]
```

### Diagram H: Interruption and reconciliation

```mermaid
stateDiagram-v2
    [*] --> Committed: EFFECT-COMMITTED written
    Committed --> Settled: expected post-state observed
    Committed --> Failed: target observed unchanged
    Committed --> Indeterminate: other observation / exception
    Committed --> Unsettled: crash (no settlement line)
    Settled --> [*]
    Failed --> Stopped: batch stops
    Indeterminate --> RecoveryPending: lock retained
    Unsettled --> RecoveryPending: next admission refuses
    RecoveryPending --> Reconciling: reconciliation transition (read-only observation)
    Reconciling --> VerifiedComplete: post-state attributable to this effect
    Reconciling --> VerifiedFailed: unchanged
    Reconciling --> NotStarted: no EFFECT-COMMITTED
    Reconciling --> Ambiguous: anything else
    VerifiedComplete --> NewPlan: omitted from remainder
    VerifiedFailed --> NewPlan: included again
    NotStarted --> NewPlan: included again
    NewPlan --> [*]: new digest, new confirmation, new commit
    Ambiguous --> OwnerDecision: never retried automatically
    Stopped --> NewPlan
```

---

## 21. Scenario walkthroughs (SD-14)

These are design walkthroughs only; none was executed. "Inv" lists the invariants covered.

| # | Scenario | Initial state | Authority | Durable records | Permitted transitions | Effect boundary | Expected result | Refusal or recovery | Inv |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Successful initial provisioning and admission | S00, no lock | G1 provision | R3 commit, intents and settles; R4 | T01, T02 | each create effect (L, RA, OC) | S04, lock released | — | I-1, I-6, DI-11 |
| 2 | Abandoned provisioning before enrolment | S04 | provision record with `retire-provision` | R3 shows no evidence events | T20 | per plan line | P2 → S00, `-Retired` lineage | a VM with any `ATTACHED` or `LAUNCHED` refuses | I-2, I-5 (n/a evidence), DI-8 |
| 3 | Interrupted provisioning after partial resource creation | S02, crash after `New-VM` before settle | — | intent `create-vm` without settle; no R4 line | reconciliation, then T20 | observation only | VM attributable by name, path and creation after the intent: `verified-complete` + `RECONCILED` with the GUID; then T20 can retire it | VM absent: `verified-failed`; VM present with a different path or creation time: ambiguous → owner | I-8, DI-11 |
| 4 | Authority expiry before operational commitment | admission done, slow confirmation | A expired | none | none | L at commit | `transition-commit` refuses (expired); nothing committed | re-issue authority | I-6 |
| 5 | Direct guest recorder invocation without valid registration | guest Running under a setup start (no v2 medium) or a launch not listing the attempt | guest-side guard | none written | none | guest `openAttempt` v2 | REFUSED before `ADMISSION` | — | DI-2, I-2 |
| 6 | Duplicate or replayed registration | `LAUNCHED` exists for `c/a1` | record op | R3 | T06 | Java `registrationProblem` | refuses "already registered"; a replayed `LAUNCHED` copied into another medium fails `launch_sha256`/descriptor and `ATTACHED` correlation at the guest and at export | — | I-3, I-4 |
| 7 | Interruption after durable registration, before launch | S08 | — | `LAUNCHED`, no `ATTACHED launch=` | reconciliation → T11 equivalent | — | attempt `UNRESOLVED-NOT-LAUNCHED`, carried to the receipt and closure | owner disposition needed before retirement | I-4, I-8 |
| 8 | Interruption during an evidence-producing phase | S11 | — | `ADMISSION` without `STATUS` | T11, then export | — | INTERRUPTED (adverse, preserved); retry = a<N+1> under a new launch; resume = a<N+1> `resumes=a<N>` | — | I-4 |
| 9 | Authority generation rollover between validation and effect | committed T16 batch | owner issues generation n+1 | lock A = n | — | next OC (VM-class line) | `TRANSITION-STOPPED cause=withdrawn`; lines already settled stay; the rest remain in a new plan under the new authority | file lines between OC boundaries may complete (SD-DEC-04 bound) | I-3, I-6 |
| 10 | Resource inventory change between admission and effect | T07 committed, another process fills F: | — | — | — | RA before build and before start | RA refuses; `TRANSITION-STOPPED cause=refused`; attempts registered but unlaunched become UNRESOLVED-NOT-LAUNCHED | free space, then a new launch with new attempts | I-6 |
| 11 | Successful complete export | S14 | export | R7 x1 | T12 | export effect | EXPORT-VERIFIED, CUSTODY-COMPLETE; cases classified | — | I-4, DI-7 |
| 12 | Export with a registered attempt or expected member missing | S14 | export | — | T12 | population | registered without evidence: UNRESOLVED (custody can still be complete); required member missing: INCOMPLETE (export stays INCOMPLETE) | retry x2 after the cause is resolved (the source is unchanged, so a missing member stays missing: the attempt is adverse and the owner decides) | I-4 |
| 13 | Failed or incomplete independent preservation | S16 | — | receipt not approved, or a destination byte mismatch | — | T15/T16 preservation re-verification | plan derivation refuses, or the batch stops before the first destructive line | re-copy, new receipt, new owner approval | I-5 |
| 14 | Proposed retirement of the only source of unresolved evidence | S17 with UNRESOLVED a2 | cleanup | receipt `unresolved=a2\|retain-source` or no line | T15 | plan derivation | refuses | the owner issues a receipt with `retire-source-acknowledged`, or keeps the source | I-5, DI-7 |
| 15 | Retention destination change after receipt issuance | S17 | cleanup | receipt names destination D/serial s | T16 | `PRESERVATION-VERIFIED` | refuses (path or serial differs) | new receipt + owner approval | I-5 |
| 16 | Successful Linux scoped retirement | S17 (Linux) | G2 cleanup | plan v2 scoped | T15–T17 | each line | S21 `SCOPE-CLOSURE` SC-a | — | I-5, DI-5 |
| 17 | Windows successor admission after verified Linux closure | S21 (Linux) | G3, then G4 with `predecessors=SC-a:<sha>` | closure | T18, T01… | `bindingProblem` v2 | admitted; Linux resources absent, closure verified, host ledger prefix continuous | an absent, altered or non-closed closure refuses | DI-6 |
| 18 | Successful final closeout across both scopes | S21 (Windows) | G4 cleanup | final receipt; plan v2 final | T19 | each line | final closure covering both; workspace empty (except the SD-DEC-12 marker) | — | I-5, DI-6 |
| 19 | Checkpoint removal or merge with indirect effects | Linux with a checkpoint at retirement | cleanup | plan v2 | T16 | per line | Option N: `vm-unregister` then child and parent `disk=` deletes, no merge (only after [EMP] confirmation); otherwise plan refusal; Option M: enumerated merge line with expected post-state | merge interrupted: ambiguous → owner | DI-5, I-8 |
| 20 | Interrupted cleanup after some effects completed | S19, crash after line 7 settled and line 8 committed | — | R9 | reconciliation | observation | line 8 classified; new plan with the remainder; new confirmation | ambiguous line 8 → owner | I-8, DI-9 |
| 21 | Resource reported absent without attributable absence evidence | a planned file absent before its line | — | no `EFFECT-COMMITTED` for it | — | line identity check | stop: unattributed absence (existing behaviour kept); reconciliation classifies it `ambiguous` (no committed effect explains it) | owner investigation | I-2, I-8 |
| 22 | Unsupported saved-state resume attempt | guest Saved | record | — | — | 08 state check | refused explicitly; classified RECOVERY-PENDING | SD-DEC-09 discard or hold | I-8 |
| 23 | Authority cancellation or withdrawal during a committed operation | T16 batch running | owner clears the variable | lock A | — | next OC | stop (`withdrawn`) at the next OC; settled lines stay; nothing else starts | new authority, then reconcile | I-6 |
| 24 | Concealment, relabelling or omission of an earlier adverse attempt | a1 FAILED exported, an attempt to present only a2 | — | R5, R3, receipt, closure | — | export, receipt, closure | refused: gap-free numbering, registration list, receipt member list and closure `attempt=` lines; relabelling into another schedule is refused (foreign directory, foreign launch) | — | I-4 |
| 25 *(added)* | Stale transition lock after a host crash | lock present, no process | — | lock; unsettled lines | reconciliation only | — | every other transition refuses | reconciliation releases the lock when nothing is ambiguous | DI-10, I-8 |
| 26 *(added)* | A recorder phase in a different launch than its earlier phase | a1 phase 1 under launch U1; host restarted under launch U2 (new start, not `-Restart`) | — | admission `LAUNCH=U1` | — | guest admission of phase 2 | refused: a new launch cannot list a1 (`registrationProblem`: already registered), and phase 2 requires the same `LAUNCH` | close a1 as INTERRUPTED; a2 | DI-2, I-3 |
| 27 *(added)* | Medium for one VM attached to another VM | medium of VM X attached to VM Y | — | `ATTACHED vm=X` | — | guest admission on Y; export of Y | the guest refuses (descriptor guest and machine differ); export provenance refuses | — | I-2 |
| 28 *(added)* | Torn host-ledger line (power loss mid-append) | last line lacks LF | — | R3 | — | any admission | refuse; no automatic repair | SD-DEC-13 owner-decided correction | I-8 |

**Unresolved within the design.**
- Scenario 19 Option N depends on [EMP].
- Scenarios 9 and 23 depend on SD-DEC-04 (the OC bound).
- Scenario 28 depends on SD-DEC-13.
- Scenario 3's attribution of a VM without a settled GUID depends on the name, path and creation-time observation being accepted as attribution (SD-DEC-10).

---

## 22. Acceptance-test matrix (SD-15; proposed, not implemented, not executed)

### 22.1 Conventions

**Evidence class:**

| Code | Class |
|---|---|
| U | deterministic unit (pure Java, `EvidenceSchedule`/`PersistentGuard`/ledger and plan parsers) |
| C | cross-language contract (PowerShell writer ↔ Java parser; Java output ↔ PowerShell consumer) |
| I | integration through the production composition with replaced external effects only (`Get-GateBEffects` seams; Java `Effects`) |
| F | fault injection (crash points, torn lines, observation mismatches) |
| H | hosted feasibility (CI on Windows/Linux runners) |
| O | actual persistent operational verification (owner-authorized host) |
| P | formal Gate B proof: **never** credited by this subsystem |

**Platform:**
- **X**: cross-platform Java (Windows and Linux).
- **W**: Windows host PowerShell 5.1 and 7 with the JDK.
- **G**: inside a guest (Linux or Windows) for recorder paths.

**Production decision rule.** Seams may replace only Hyper-V verbs, the owner channel reading, free-space readings,
confirmation input, the clock, and the physical destination identity. Every authorization, commitment, classification
and plan decision runs through production code. A parallel test-only decision implementation is prohibited.

**Classification criterion (all rows).**
- **PASS** only if both of these hold:
  - the expected refusal or transition and the expected durable records are exactly observed;
  - no effect outside the expected effect population occurred, verified by a recorded effect log from the seams.
- **FAIL** on any extra effect, missing record or differing classification.
- **No credit beyond the evidence class.** Manufactured or hosted evidence earns no persistent (O) or formal (P) credit.

### 22.2 Positive and transition tests

| ID | Requirement / invariant | Finding | Production path | Initial state and inputs (authority, resource) | Controlled fault | Expected transition and records | Expected effects / absence | Recovery | Class / platform | Needs operational authorization |
|---|---|---|---|---|---|---|---|---|---|---|
| TM-P01 | T01/T02, I-6, DI-11 | IR-03 | `Invoke-GateBCreateVm` → commit → per-effect L/RA/OC | S00; manufactured provision record; free space ample | none | S04; R3 commit, 8+ intent/settle pairs, close; R4 after settles | exactly the creation effects; no evidence effect | — | I / W | no |
| TM-P02 | T06–T07, DI-2 | IR-02, IR-03 | `Invoke-GateBStartGuest` record → register → medium v2 → start | S06; attempts `c/a1` | none | `LAUNCHED`, `ATTACHED launch=`, start settled | build, attach and start only | — | I / W | no |
| TM-P03 | §9.2 guest entry | IR-02 | `PersistentRequests.admit` (guest) → `openAttempt` v2 | manufactured v2 medium listing `c/a1` | none | `ADMISSION-p1` with `LAUNCH_SHA256` | writes only inside the attempt directory | — | U+I / X | no |
| TM-P04 | multi-phase continuity | IR-02 | `openAttempt` v2 phases 1..n under one launch | the same launch across a manufactured reboot | none | all phases admitted, then `STATUS` | — | — | U / X | no |
| TM-P05 | §9.5, DI-7 | IR-02 | `population` v2 → `POPULATION.txt` | mixed COMPLETE, FAILED, UNRESOLVED | none | distinct population, custody, export and per-case lines; COMPLETE marker = bytes only | — | — | U / X | no |
| TM-P06 | T12 export retry | D4-44-IR-02 | 06 → `x1` INCOMPLETE → `x2` | `x1` interrupted | crash in the copy | `x1` preserved INCOMPLETE; `x2` verified; receipt lists both | — | — | I+F / W | no |
| TM-P07 | T15–T17 scoped retirement + closure | D4-44-IR-02 | `cleanup-plan` v2 → commit → executor → `close-scope` | S17 Linux, approved manufactured receipt | none | every line settled; `CLEANUP-COMPLETED`; `SCOPE-CLOSURE` | exactly the plan lines; no `Remove-VMSnapshot`; no combined VM effect | — | I / W | no |
| TM-P08 | T18 successor | D4-44-IR-02 | `bindingProblem` v2 with `predecessors=` | valid closure at the manufactured destination | none | admitted | — | — | U / X | no |
| TM-P09 | T19 final closeout | D4-44-IR-02 | final plan + `close-final` | two closures | none | final closure `covers=` both | workspace empty except the marker | — | I / W | no |
| TM-P10 | T20 provision recovery | D4-44-IR-01 residual, IR-03 | `retire-provision` plan → executor | S04, no evidence events | none | P2, `-Retired` | the guest's resources only | — | I / W | no |
| TM-P11 | §15 reconciliation | IR-03, D4-44-IR-02 | reconciliation transition | committed, unsettled line | crash after the effect | `RECONCILED verified-complete`; new plan without the line | observation only during reconciliation | new plan | F / W | no |
| TM-P12 | §11.2 enrolment binding | (deferral 7) | `bindingProblem` v2 | schedule v2 with a manufactured receipt | none | admitted | — | — | U / X | no |

### 22.3 Mandatory negative tests

| ID | Mandatory negative | Finding | Production path | Initial state and inputs | Fault | Expected refusal (record) | Absence assertion | Class / platform | Op. auth |
|---|---|---|---|---|---|---|---|---|---|
| TM-N01 | Missing registration | IR-02 | guest `openAttempt` v2 | no v2 medium (setup boot) | — | REFUSED; no `ADMISSION` | no evidence file | U+I / X,G | no |
| TM-N02 | Mismatched registration | IR-02 | `openAttempt` v2; export | launch lists `c/a1`, request `c/a2`; or `LAUNCH_SHA256` differs; or a medium from another VM | — | REFUSED (guest); export refusal for a planted admission | no evidence | U / X | no |
| TM-N03 | Unsupported version | all | all parsers | `schedule_format=3`, `medium_format=1` in a v2 scope, `ledger_format` unknown, `plan_format` unknown | — | refusal naming the version | — | U+C / X,W | no |
| TM-N04 | Malformed identity | all | parsers | bad GUID, uppercase SHA, `c/a0`, duplicate keys | — | refusal | — | U+C / X,W | no |
| TM-N05 | Duplicate attempt | IR-02 | `registrationProblem`; `openAttempt` | `c/a1` already registered or admitted | — | refusal | — | U / X | no |
| TM-N06 | Authority substitution | IR-03 | `transition-commit`; Java subcommand A-equality; PowerShell A comparison | the owner value changed between `Assert-GateBAuthority` and commit; a different record file swapped mid-transition | — | refusal or STOPPED `withdrawn` | no effect after the substitution | I+F / W | no |
| TM-N07 | Expired authority | IR-03 | L check before an effect; commit margin | clock seam crosses `valid_until` between effects | — | STOPPED `expired`; the in-progress effect settled | no effect starts after expiry | F / W | no |
| TM-N08 | Resource drift | IR-03 | RA before a storage-increasing effect | the free-space seam drops below the floor after commit | — | STOPPED `refused`; registered attempts become UNRESOLVED-NOT-LAUNCHED | no start | F / W | no |
| TM-N09 | Unbound enrolment receipt | deferral 7 | `bindingProblem` v2 | receipt missing, digest differs, machine or VM GUID differs | — | refusal | — | U / X | no |
| TM-N10 | Incomplete export | IR-02, D4-44-IR-02 | `verifyRetention`; plan | `x1` INCOMPLETE only | — | refusal | — | U+I / X,W | no |
| TM-N11 | Missing evidence | IR-02 | `population` v2 | required member missing; registered attempt without evidence | — | INCOMPLETE vs UNRESOLVED classified correctly | — | U / X | no |
| TM-N12 | Changed retained bytes | D4-44-IR-02 | `PRESERVATION-VERIFIED` in T16 | destination byte altered after approval | — | STOPPED before the first destructive line | no destructive effect | I+F / W | no |
| TM-N13 | Wrong retention destination | D4-44-IR-02 | `verifyRetention` | path or volume serial differs | — | refusal | — | U+I / W | no |
| TM-N14 | Unauthorized retirement | D4-44-IR-02, DI-8 | executor | no confirmed plan; plan digest mismatch; `retain-source` disposition; no disposition | — | refusal | no deletion | I / W | no |
| TM-N15 | Unlisted indirect effect | D4-44-IR-02 | plan derivation; executor | a checkpoint present but unplanned; a disk attached to another VM; a snapshot under Windows | — | refusal or STOP | no `Remove-VMSnapshot`, no merge | I / W | no |
| TM-N16 | Interrupted destructive effect | D4-44-IR-02, IR-03 | reconciliation | an unregister half-observed | crash mid-effect | `ambiguous` → blocked; no retry | no repeat effect | F / W | no |
| TM-N17 | Ambiguous absence | D4-44-IR-02 | executor; reconciliation | a planned file absent with no committed line | — | STOP; `ambiguous` | — | F / W | no |
| TM-N18 | Invalid predecessor closure | D4-44-IR-02 | `bindingProblem` v2 | closure digest differs; `status` not CLOSED; host-ledger prefix mismatch; predecessor VM still registered | — | refusal | — | U / X | no |
| TM-N19 | Unsupported successor | D4-45D | `bindingProblem` | `supersedes≠none`; a successor adopting predecessor attempts; foreign same-VM history | — | refusal (existing plus new) | — | U / X | no |
| TM-N20 | Concurrent transition / stale lock | DI-10 | commit | lock present | — | refusal | — | U+I / W | no |
| TM-N21 | Intent without identity | DI-11 | reconciliation | crash between `New-VM` and the R4 append | crash | attributable indeterminate, then reconciled | — | F / W | no |
| TM-N22 | Unsupported resume | R-8 | 08 | guest Saved | — | explicit refusal; RECOVERY-PENDING | no start | I / W | no |
| TM-N23 | Unresolved final closeout | D4-44-IR-02 | `close-final` | one scope not closed; an indeterminate line; a destination mismatch | — | refusal | — | U+I / W | no |
| TM-N24 | Provision recovery on an evidence-bearing VM | §14.6 | `retire-provision` plan | `ATTACHED` or `LAUNCHED` present for the VM | — | refusal | no deletion | I / W | no |
| TM-N25 | Torn ledger line | I-8 | any admission | last line without LF | — | refusal; no repair | — | F / X,W | no |
| TM-N26 | Restart into another launch | IR-02 | `restart-check` | the attached medium's launch differs from the open launch | — | refusal | no restart | I / W | no |

### 22.4 Cross-language contract tests

| ID | Contract | Path | Class / platform |
|---|---|---|---|
| TM-C01 | Host ledger v2 grammar: every PowerShell-written type parses identically in Java; Java refuses malformed PowerShell output | PS writer ↔ Java parser | C / W |
| TM-C02 | Frozen A echo: PowerShell refuses a differing `ADMITTED record_sha256` from any Java subcommand | Java ↔ PS | C / W |
| TM-C03 | Plan v2 lines: Java derivation ↔ PowerShell executor recognise the identical line set; an unknown line refuses in PowerShell | Java ↔ PS | C / W |
| TM-C04 | Write-through durability: PowerShell append read-back equals the Java read | PS ↔ Java | C+F / W |
| TM-C05 | GUID and hash canonicalization identical in both languages | both | C / W |

### 22.5 Operational verification (requires separate owner authorization; not design-closable)

| ID | Purpose | Class |
|---|---|---|
| TM-O01 | Actual Hyper-V behaviour of `Remove-VM` with one checkpoint (Option N) on owner-authorized disposable resources | O |
| TM-O02 | Actual commit-to-effect timings, OC latency and the SD-DEC-04 bound | O |
| TM-O03 | Actual admission-only provisioning and `retire-provision` under Model A | O |
| TM-O04 | Actual evidence-bearing launch, recording, export, preservation, scoped retirement and closure under Model B | O |
| TM-O05 | Actual destination physical identity and unattended durability (owner procedure) | O |

**Totals.** 12 positive + 26 negative + 5 contract + 5 operational = **48** proposed rows. 21 of the negative rows map
one-to-one to the mandatory list in D4-46V §21.2. The other five (TM-N20, N21, N24, N25, N26) cover failure modes the
design introduces.

### 22.6 Existing tests to preserve

Preserve all of these unchanged:
- the existing `gateb` selfchecks;
- `gateb/vm-controls` (CP45 production-composition controls);
- the D4-42 FC-06 and D4-43 CP-04 synthetic controls;
- the hosted CI and guarded counts recorded at D4-45 CP-09 (CI 3,548; guarded 760 per OS; W16/W18 29 installer controls).

They must keep passing, or be changed only where a contract version legitimately changes, with the change recorded.

---

## 23. Implementation impact (SD-16)

| Aspect | Assessment [PROP] |
|---|---|
| Retain unchanged | owner channel; guard core evaluation; executable binding; resource arithmetic (`Test-GateBAdmission`, inventory); export copy and sanitize; receipt owner approval; plan identity checks for files; `vm-ids.txt` grammar; Saved refusal |
| Modify | `PersistentGuard` (provision operation `retire-provision`; v2 schedule binding hook); `EvidenceSchedule` (schedule v2, admission v2, `registrationProblem`/`registered` with `launch`, `population` v2, receipt v2, plan v2, closure parser); `PersistentRequests.openAttempt` (launch consumption); `EvidenceMain` (`transition-commit`, `reconfirm`, `transition-close`, `restart-check`, `reconcile`, `close-scope`, `close-final`; A-equality on every subcommand); `GateBVm.psm1` (effect wrapper with L/RA/OC and settle; write-through ledger writer; per-launch medium; no combined `RemoveVm`; final/scoped/provision modes; targets from the schedule); `05-Checkpoint.ps1` and `06-ExportEvidence.ps1` (move under the composition; export attempts `x<k>`) |
| Consolidate | several admissions per transition into one commit plus A-equality; `Add-GateBLedgerLine` and Java ledger writes into one grammar; the medium build moves from 07 into the launch (07 becomes obsolete for v2 scopes, or is kept only to refuse) |
| New records | `SCOPE-CLOSURE` (R10); `TRANSITION.lock` (exclusion object) |
| New components | at most one small Java class for the host ledger and transition (name illustrative). No service, database, workflow engine or daemon. |
| Obsolete | `RemoveVm` combined effect; the single-directory export; the v1 medium for v2 scopes; `Test-GateBCleanupEvidence` and `Test-GateBExpectedMembers` (already superseded; keep for their historical synthetic controls) |
| Compatibility | v1 schedules and records stay parseable; a v1 schedule cannot carry a predecessor or enrolment binding, so it can admit only a first-scope provision stage once SD-DEC-11 is approved; no existing real records exist (no persistent operation has occurred) |
| Existing tests to preserve | §22.6 |
| Future tests | §22 |
| Cross-language contract changes | ledger v2, plan v2, A echo, medium v2, admission v2 |
| Security-sensitive changes | guest admission (launch), guard binding (closure, receipt), lock handling, destructive executor |
| Operational procedure changes | `gateb/vm/README.md` procedure (bound by `procedure_sha256`; any change needs a new record) |
| Migration / existing records | none to migrate (no live records); manufactured fixtures are regenerated |
| Dependencies | WP-A before WP-B and WP-C |
| Risks | §27 |
| Rollback | packages are additive per contract version; reverting to v1 contracts restores today's (blocked) behaviour; no live state depends on them |

---

## 24. Proposed corrective implementation packages

No package is authorized by being listed here.

| | WP-A Commitment and host-ledger contract | WP-B Launch-bound attempts and enrolment binding | WP-C Custody, exact retirement, recovery and closure |
|---|---|---|---|
| Purpose | one frozen authority, the lock, intent→effect→settle, durability parity, reconfirmation | the guest consumes the host registration; restart and resume rules; receipt binding | completeness statuses, export attempts, receipt v2, plan v2 with indirect effects, reconciliation, `retire-provision`, closure and final closeout |
| Scope | `EvidenceMain` (commit, reconfirm, close), new ledger class, `GateBVm.psm1` effect wrapper and writer, 03/05/07/08 composition | `EvidenceSchedule` (admission v2, registration with `launch`), `PersistentRequests.openAttempt`, medium v2 build in 08, `restart-check`, schedule v2 guest binding | `EvidenceSchedule` (population, receipt, plan, closure), `EvidenceMain` (retention, plan, reconcile, close), 06, 09, `PersistentGuard` (`retire-provision`, closure binding) |
| Dependencies | — | WP-A | WP-A (WP-B's admission v2 for population) |
| Expected changed population | `gateb/src/gateb/identity/EvidenceMain.java`, new `gateb/src/gateb/guard/<Ledger>.java`, `gateb/vm/GateBVm.psm1`, `gateb/vm/03,05,07,08*.ps1`, selfchecks, `gateb/vm-controls/*` | `gateb/src/gateb/guard/EvidenceSchedule.java`, `gateb/src/gateb/identity/PersistentRequests.java`, `gateb/vm/GateBVm.psm1`, recorder classes (no logic change beyond the admission), selfchecks and controls | `EvidenceSchedule.java`, `EvidenceMain.java`, `PersistentGuard.java`, `gateb/vm/06,09*.ps1`, `GateBVm.psm1`, `gateb/vm/README.md`, selfchecks and controls |
| Governing requirements | R-1, R-2, I-6 | R-1, DI-2, DI-3 | R-5, R-7, I-4, I-5, DI-5, DI-6 |
| Target findings | D4-43-IR-03 | D4-43-IR-02 (recorder side) | D4-44-IR-02; D4-43-IR-02 (custody side); D4-44-IR-01 residual |
| Required tests | TM-P01, P11; N06–N08, N20, N21, N25; C01, C02, C04, C05 | TM-P02–P04, P12; N01, N02, N05, N09, N22, N26 | TM-P05–P10; N03, N04 (its parsers), N10–N19, N23, N24; C03 |
| Completion criteria | all listed tests pass on Windows (and X for Java); hosted regression unchanged except declared contract changes | as listed | as listed; manufactured two-scope sequence end-to-end through production composition |
| Independent review boundary | see the granularity recommendation below | | |
| Operational prerequisites | none for implementation; TM-O02 later | none; TM-O04 later | none; TM-O01, O03, O04, O05 later |

**Granularity recommendation [PROP, OWNER SD-DEC-14].** Implement WP-A, WP-B and WP-C in **one** corrective assignment,
in that internal order, with **one** independent review of the combined result plus a focused hosted regression. The
packages share the ledger, A and plan contracts. Separate review rounds would recreate the D4-43/44/45
patch-and-reconverge cycle that D4-45H identified. The alternative is a review after WP-A alone. It is smaller per
review but risks contract churn when WP-B and WP-C land.

**Safe before operational authorization.** All three packages and every U/C/I/F/H test can be done before any
persistent authorization. **Not safe before it.** Every TM-O row, any closure credit for D4-44-IR-02 that depends on
actual Hyper-V or destination behaviour, and Option N's empirical premise.

---

## 25. Finding-specific future closure criteria

Design adequacy (this document, after independent review) is **not** closure. Closure needs implementation, the tests
below, an independent engineering review, and the listed operational evidence where marked.

| Finding | Implementation required | Independent evidence required | Needs actual operational evidence? |
|---|---|---|---|
| **D4-43-IR-02** | WP-B, plus the WP-C population and receipt parts: every recorder entry consumes a consumable `LAUNCHED` through the medium v2 before its first write; restart, resume, direct and already-running paths refuse unless registered; admission v2 `LAUNCH_SHA256`; export rejects cross-launch evidence; distinct completeness statuses; receipt `unresolved=` dispositions enforced before retirement | TM-P02–P05, N01, N02, N05, N11, N14 (disposition), N26 passing through production paths on Windows plus Java X; reviewer traces every recorder class (`VmIdentityRecord`, `VmVhRecord`, `FreezeCli`) and every 08 path | **Yes, for operational closure**: one Model B-authorized launch whose guest-side refusal of an unregistered entry and acceptance of a registered one are observed (TM-O04). Manufactured or hosted evidence can support **engineering** closure of the mechanism only, as the owner and reviewer decide. |
| **D4-43-IR-03** | WP-A: single A across every Java and PowerShell step; lock; L/RA/OC at the §10.2 boundaries; write-through settlement; expiry and withdrawal stop semantics; destructive batch bound to the plan digest | TM-P01, P11; N06–N08, N16, N20, N21, N25; C01–C05; reviewer verifies no effect lacks an adjacent check | Partially: the TM-O02 timing and OC-bound observation validates SD-DEC-04 in practice. Mechanism correctness is design- and fault-test-verifiable. |
| **D4-44-IR-02** | WP-C: plan v2 with every direct and indirect effect; no combined VM effect; receipt v2; reconciliation; closure and successor binding; final closeout; `retire-provision` | TM-P06–P10, N10, N12–N19, N23, N24; a manufactured two-scope end-to-end run through the production composition (Linux scoped → closure → Windows successor → final) | **Yes**: TM-O01 (Option N premise or Option M behaviour), TM-O04/O05 (actual preservation and retirement). Without them, closure is limited to the mechanism. |

---

## 26. Owner decisions (SD-18)

These are provisional identifiers. **None is approved. None is a D4 number.** Builder recommendations are marked as
such.

### 26.1 Classification of open questions

| Class | Items |
|---|---|
| Settled by accepted governing documents (no decision) | resource limits; checkpoint-free Windows; one active guest; owner-channel authority; D4-45D refusal of continuation; Git receipt refusal; Saved refusal; Model A/B/C split; classification label |
| Design choices made within this assignment (reviewable in Assignment 4) | record grammar details; ledger line types; per-effect settle protocol; reconciliation classes; test matrix |
| Need explicit owner approval | SD-DEC-01 … SD-DEC-14 |
| Need independent review before owner resolution | SD-DEC-01, 02, 03, 04, 05, 13 |
| Need future empirical evidence | Option N premise (SD-DEC-07), OC latency and bound (SD-DEC-04), destination durability |

### 26.2 Decisions

**SD-DEC-01: Design basis.**

| Aspect | Content |
|---|---|
| Question | Adopt Alternative B (closed-scope succession), as specified here, as the basis for corrective implementation? |
| Context | D4-45H; §5 |
| Alternatives | A (unified campaign); B; C (single schedule) |
| Advantages of B | narrow per-scope authority; additive contracts; resource-feasible |
| Disadvantages of B | one new record; one extra close step per scope |
| Safety and integrity | B preserves D4-45D and every existing refusal |
| Operational | one more owner action per scope (approve the successor schedule naming the closure) |
| Implementation | WP-A, WP-B, WP-C |
| Recommendation | **B** |
| Rationale | A needs broad or continuing authority; C is infeasible (156 GiB) |
| If deferred | no corrective implementation can be commissioned coherently |
| Independent review first | **Yes** (Assignment 4) |

**SD-DEC-02: Closed-scope succession boundary.**

| Aspect | Content |
|---|---|
| Question | Is succession that **only requires** a verified closure of a fully retired predecessor admissible alongside the D4-45D deferral of continuation? |
| Alternatives | (a) admit closed-scope succession (recommended); (b) keep every succession deferred (the two-guest sequence then stays impossible); (c) authorize general continuation (larger, not recommended) |
| Safety | (a) adopts nothing, so the earlier evidence identity is untouched |
| If deferred | the sequential lifecycle cannot begin (§16.2) |
| Independent review first | **Yes** |

**SD-DEC-03: Delivering the registration to the guest.**

| Aspect | Content |
|---|---|
| Question | How is the registration delivered? |
| Alternatives | (a) the authority medium becomes per-launch (`medium_format=2`, carries `LAUNCH.txt`) (recommended); (b) a second, separate launch medium alongside the per-record authority medium; (c) the host writes the registration onto the evidence disk while the guest is Off (rejected: the host would write into the evidence source) |
| Advantages of (a) | one medium, one `ATTACHED` correlation, no second DVD slot |
| Disadvantages of (a) | about 16 MiB per launch; 07 becomes obsolete for v2 |
| Recommendation | **(a)** |
| Independent review first | **Yes** |

**SD-DEC-04: Owner-channel reconfirmation granularity.**

| Aspect | Content |
|---|---|
| Question | Where is the owner channel re-read? |
| Alternatives | (a) at commit, before each storage-increasing effect and before each VM-class destructive line (recommended); (b) before every effect including each file deletion; (c) at commit only |
| Trade-off | (b) gives the tightest withdrawal latency, at one bounded `gh` query per file (slower; more network dependence); (c) the weakest |
| Recommendation | **(a)** |
| Empirical | **[EMP]** TM-O02 to measure the bound |
| Independent review first | **Yes** |

**SD-DEC-05: Expiry policy.**

| Aspect | Content |
|---|---|
| Question | (1) May an effect already in progress at `valid_until` finish and be settled? (2) What batch margin does a destructive commit require? |
| Recommendation | (1) **yes**, as unavoidable, but no new effect starts after expiry; (2) commit only if `valid_until − now ≥ 2 h` (builder value; the owner sets it) |
| Disadvantage | a long batch may stop mid-way and need a new authority plus reconciliation |
| Independent review first | **Yes** |

**SD-DEC-06: Unresolved-source disposition.**

| Aspect | Content |
|---|---|
| Question | Require receipt v2 `unresolved=` lines with no default, where `retain-source` blocks retirement? |
| Alternatives | (a) yes (recommended); (b) a separate owner decision record per unresolved attempt (more records); (c) treat custody-complete as sufficient (rejected by the reviewer) |
| Recommendation | **(a)** |

**SD-DEC-07: Checkpoints at retirement.**

| Aspect | Content |
|---|---|
| Alternatives | (a) Option N after empirical confirmation; (b) **authorize no Linux checkpoint in the minimum usable lifecycle** (recommended; removes merge and checkpoint handling from the critical path and lowers the Linux peak from 106 to 64 GiB); (c) Option M enumerated merge |
| Empirical | (a) needs TM-O01 |
| Recommendation | **(b)**, with (a) as the later path if a checkpoint is ever required |

**SD-DEC-08: Scoped retirement population.**

| Aspect | Content |
|---|---|
| Question | Does a scoped v2 retirement remove the scope's local export directories and its authority media after independent preservation is re-verified? |
| Alternatives | (a) yes (recommended; avoids cross-scope leftovers); (b) keep them locally until final closeout (the final plan must then account for predecessor exports through closures: more coupling and more local exposure) |
| Recommendation | **(a)** |

**SD-DEC-09: Saved guests.**

| Aspect | Content |
|---|---|
| Alternatives | (a) a separately authorized `discard-saved-state` effect that classifies the attempt INTERRUPTED; (b) hold indefinitely and resolve by an owner manual procedure |
| Recommendation | **(a)**, narrowly scoped |
| Safety | discarding destroys in-memory state, so the owner must accept it explicitly |

**SD-DEC-10: Provision recovery and attribution by observation.**

| Aspect | Content |
|---|---|
| Question | Approve the `retire-provision` operation (§14.6), and allow an indeterminate creation to be attributed by the intent line plus the observed name, path and creation time after reconciliation? |
| Alternative | require an owner manual procedure for every indeterminate creation |
| Recommendation | approve both, with an `ambiguous` result still going to the owner |

**SD-DEC-11: Enrolment receipt binding.**

| Aspect | Content |
|---|---|
| Question | Bind the receipt by digest in the schedule v2 `guest=` line, with a read-only copy at `F:\GAS-GateB\Enrolment\`? |
| Alternative | a new record key, which changes the record contract and every record |
| Recommendation | the schedule v2 binding |

**SD-DEC-12: Final closeout.**

| Aspect | Content |
|---|---|
| Question | (1) Is the final closure acknowledged by an owner register entry, or by setting the retention variable to its digest? (2) Is `workspace.id` retained after final closeout? |
| Recommendation | (1) an owner register entry, since no new channel use is needed; (2) remove it in the final plan after the final receipt retains it |

**SD-DEC-13: Stale lock and torn ledger.**

| Aspect | Content |
|---|---|
| Question | What procedure applies when reconciliation cannot proceed: a torn last line, or a lock without a commit line? |
| Recommendation | an owner-approved **correction record**, named by digest in the next record or schedule, that states the observed bytes and the decided handling. The tool never repairs automatically. |
| Independent review first | **Yes** |

**SD-DEC-14: Package and review granularity.**

| Aspect | Content |
|---|---|
| Question | Commission WP-A, WP-B and WP-C as one assignment with one independent review, or WP-A separately first? |
| Recommendation | **one assignment** (§24) |

**Governing amendment proposals.** **None.** The recommended design needs no change to the accepted governing
documents at `b2cbd58`. SD-DEC-02 concerns the scope of a feasibility-level owner deferral (D4-45D), not governing
text. If the owner or the independent reviewer concludes otherwise, the wording would be proposed separately and
would not be incorporated here.

---

## 27. Risks and unresolved limitations

| Risk / limitation | Effect | Mitigation | Tag |
|---|---|---|---|
| Trusted-operator quiescence remains the boundary for non-Gate B host activity | An external process can change resources between RA and the effect | adjacent RA; identity re-check per destructive line; deviations stop | [REQ] existing boundary |
| Hostile guest kernel outside the model | A guest administrator could forge guest files | export provenance against host records; launch digest correlation | [REQ] existing boundary |
| Option N premise unverified | Checkpointed retirement is refused until verified | SD-DEC-07 (b) | [EMP] |
| OC latency, `gh` availability | a stopped transition needs reconciliation | SD-DEC-04; stop semantics | [EMP] |
| Lock adds a single point of blockage | a crash blocks all transitions until reconciliation | intentional (I-8); SD-DEC-13 | [PROP] |
| Per-launch media accumulate until retirement | small storage use | counted and admitted adjacently | [PROP] |
| Contract version churn across WP-A/B/C | rework | one-assignment granularity | [PROP] |
| Destination physical durability | preservation claim limited to owner attestation plus re-hash | Model B procedure; TM-O05 | [EMP] |
| Design not yet independently reviewed | latent design defects | Assignment 4 | — |
| G-11 is source-derived | the actual refusal is unobserved | covered by the final-mode redesign; TM-P09 | [SRC-EXP] |
| Thirteen broader partial findings remain | readiness is not implied | no claim made | [REQ] |

---

## 28. Governing preservation and authorization status

| Requirement | Preservation |
|---|---|
| Architecture C (retained with specified conditions) | untouched: this subsystem is test-only Gate B preparation tooling; no product, worker or publication semantics change |
| Historical Gate A acceptance | unchanged |
| Complete-token comparisons (six-field token; T-1/T-4/T-6 row `IS NOT DISTINCT FROM`; T-3 unchanged) | untouched: product and proof mechanisms are out of scope |
| Conservative process-identity refusal | untouched; this design adds no process-identity decision |
| Installation fencing; transaction and locking requirements | untouched; `TRANSITION.lock` is a Gate B preparation exclusion object, unrelated to product fencing or database locking |
| Automatic-takeover protection | untouched |
| Proof 2(f), Proof 2(q) | untouched; preparation results remain `NOT GATE B EVIDENCE` |
| AU-5 (limited), AU-6, AU-7 (deferred NFS), AU-9 (not authorized) | untouched; `PersistentGuard` still refuses AU-9 and shakedown contexts and grants no AU-9 or NFS authority |
| OD-R5, OD-R10 | untouched |
| D-8 | preserved as Linux-scope cases; outstanding |
| B-7 deferral | preserved |
| Named persistent authorization | preserved and strengthened (frozen A, lock, closure binding) |
| Execution prerequisites (supplement) | preserved; I-7 |
| Actual Windows stalled-copy and native-rename | separate obligations; unchanged; not satisfied by this design |
| Clone lineage (V-H(6)) | preserved; a rebuild is never a clone; clone deferred |
| Independent retention | strengthened (§13) |
| Formal proof eligibility conditions | unchanged; nothing here is eligibility |
| W16 hosted Windows lifecycle evidence | **preserved and not repeated.** WP-A/B/C would change `gateb/` preparation tooling only, not `deploy/` or the installer controls that W16/W18 evidence. Future implementation needs a **focused** hosted regression of the `gateb` selfchecks and `gateb/vm-controls`, not a repeat of W16. A re-verification of installer evidence is needed only if a future package touches `deploy/` (none proposed). |

**Authorization status at this document's creation.**

| Item | Status |
|---|---|
| Gate A | ACCEPTED |
| Architecture C | RETAINED WITH SPECIFIED CONDITIONS |
| Governing `b2cbd58` | OWNER ACCEPTED |
| Feasibility `d36e324` | OWNER ACCEPTED WITHIN REVIEWED SCOPE |
| D4-45 engineering | REVISIONS REQUIRED |
| Engineering register | 43 CLOSED / 16 PARTIALLY CLOSED / 0 OPEN (59) |
| **This design** | PROPOSED — NOT APPROVED FOR IMPLEMENTATION; not independently reviewed |
| Assignment 4 (independent design review) | NOT YET COMMISSIONED (pending) |
| Owner design approval | PENDING |
| Corrective implementation | NOT AUTHORIZED |
| Implementation transfer | DEFERRED |
| AU-9 | NOT AUTHORIZED |
| Gate B | UNACCEPTED |
| Gate C | NOT AUTHORIZED |
| WP2 | HOLD |
| Persistent operations | NOT AUTHORIZED |
| Actual trust verification, credentials and enrolment | NOT AUTHORIZED |
| Actual recording, export, retention and cleanup | NOT AUTHORIZED |
| Clone and real stalled-copy calibration | DEFERRED |
| Additional paid expenditure | NOT AUTHORIZED |

---

## Appendix A. Builder observation (no finding identifier)

G-15 is recorded only as a documentation observation in `issues.md`: the stale D4-42 class comment in
`PersistentGuard.java:50–54` about provision-stage operations, superseded by :79–91 and :110. It does not change the
59-finding register. Any source-comment correction would belong to a future authorized implementation package (WP-C
touches `PersistentGuard`).

*End of proposed design.*
