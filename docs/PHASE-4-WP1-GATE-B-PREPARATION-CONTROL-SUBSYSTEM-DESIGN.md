# Gate B Preparation-Control Subsystem Design — Revision 2 (D4-46 Assignment 5)

> **PROPOSED DESIGN — NOT APPROVED FOR IMPLEMENTATION**
>
> This is Revision 2 of the proposed preparation-control subsystem design. It replaces Revision 1 as a complete,
> integrated normative proposal; it is not a correction addendum. It is not an approved implementation
> specification and authorizes nothing: no corrective implementation, persistent operation, live trust
> verification, credential use, enrolment, recording, export, retention, cleanup, cloning or calibration.
>
> It was written under D4-46AG (Assignment 5) to correct the seven design findings of the Assignment 4 independent
> review, D4-46-SD-IR-01 to SD-IR-07. It has **not** been independently re-verified: that is Assignment 6
> (D4-46AH), which is on hold pending explicit owner release. No design finding is closed by this document, and no
> engineering finding disposition changes: the register stays at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).

## Revision history

| Revision | Commit | Blob | Bytes | SHA-256 | Status |
|---|---|---|---:|---|---|
| 1 (D4-46 Assignment 3) | `bbbf2099f5756959a3be36acaf9ee559a6db3f4e` | `1c8b8ab3bdde3abe3c59c45997da580603e5b86d` | 183,205 (1,983 lines) | `ceddc264e3f0c21a2e43011392233d5a7b83f17713d1024c9b2b6e08167ed1e7` | Independently reviewed (Assignment 4): REVISIONS REQUIRED. Not accepted for implementation (D4-46W). Retained in Git history. |
| 2 (D4-46 Assignment 5) | this document | — | — | — | PROPOSED — NOT APPROVED FOR IMPLEMENTATION; pending focused independent re-verification (Assignment 6, on hold) |

The Revision 1 → Revision 2 contract mapping, finding by finding, is in
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md).
That document is traceability only. Where it and this design differ, this design is the proposal.

---

## 0. Identification and statement classes

| Item | Identity |
|---|---|
| Accepted governing baseline | `b2cbd5836e9a761e9a971c76abb035cea06a5740` (`origin/phase-4`; owner-accepted, D4-46U) |
| Accepted feasibility administrative baseline | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` (owner-accepted within its reviewed scope, D4-46U) |
| Assignment 3 commits | `cb6faed71f384a71cb12e0594edc79bfbd2f4f01` (A), `bbbf2099f5756959a3be36acaf9ee559a6db3f4e` (B); population accepted within reviewed scope (D4-46W) |
| Executable baseline inspected | `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed` (D4-45 final executable baseline). The `gateb/` source is unchanged since it. |
| Authorization of this revision | D4-46AG (2026-12-16): Assignment 5, design revision only |
| Independent review being answered | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md) (blob `9907758a`, 61,561 bytes, SHA-256 `934a00e1…904c0a8`) |
| Governing commission | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md) |
| Engineering findings addressed (future closure only) | D4-43-IR-02, D4-43-IR-03, D4-44-IR-02 (all PARTIALLY CLOSED; unchanged) |
| Design findings addressed | D4-46-SD-IR-01 to SD-IR-05 (BLOCKING), SD-IR-06 and SD-IR-07 (MAJOR); all OPEN pending independent re-verification |

Accepted governing documents (at `b2cbd58`; unchanged by this revision):

| Document | Blob | Bytes | SHA-256 |
|---|---|---:|---|
| `PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`, Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| `PHASE-4-WP1-GATE-B-PLAN.md`, Revision 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| `PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |
| `PHASE-4-DECISIONS.md` (governing register) | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |

**Statement classes.** The commission (§6) requires eight distinctions. Every normative statement carries one tag:

| Tag | Class | Meaning |
|---|---|---|
| **[REQ]** | Accepted governing requirement | A governing-document requirement or an accepted owner decision earlier than D4-46W |
| **[DIR]** | Approved design direction | Owner-approved D4-46W–AH direction this design must satisfy |
| **[PROP]** | Proposed normative mechanism | A mechanism this document proposes; not approved |
| **[FACT]** | Verified source behaviour | Source fact at the executable baseline, with a reference |
| **[SRC-EXP]** | Source-derived failure sequence | What the source or a proposed contract implies would happen; not executed |
| **[EMP]** | Empirical assumption | Depends on behaviour that needs future observation (§32.2); no credit is taken |
| **[IMPL]** | Future implementation | Work a future authorized implementation must do |
| **[OPV]** | Future operational verification | Evidence only a separately authorized persistent operation can supply |

Sections carried over from Revision 1 keep their original `[OWNER]` tags. These now refer to §30, where every
Revision 1 decision is mapped to its D4-46W–AH disposition.

Line references are to files at the executable baseline. `GateBVm.psm1` is `gateb/vm/GateBVm.psm1`; Java classes
are under `gateb/src/gateb/`.

---

## 1. Executive summary

### 1.1 What is retained from Revision 1

Revision 2 keeps the parts of Revision 1 that Assignment 4 accepted or supported:

- **Closed-scope succession** (Alternative B) as the candidate basis [DIR D4-46X]. The resource arithmetic that
  rejects co-resident guests is unchanged (§27).
- The baseline inventory G-01 to G-16. Revision 2 extends it with the alternate and implicit effect paths that
  Assignment 4 IR-02 named (§4.4).
- The separation of completeness concepts, extended from seven to nine (§15.1).
- The explicit retirement plan with no combined VM effect, extended with indirect effects and custody bindings (§17).
- The noncircular witnessed enrolment procedure (§14.2).
- Stop-and-reconcile recovery with no automatic retry of an ambiguous destructive effect (§12).
- The Model A / Model B trust split and the credential separation (§14.1, §14.5).

### 1.2 What Revision 2 changes

The seven findings share interfaces, so Revision 2 corrects them as one design. Six coordinated mechanisms replace
the Revision 1 constructs that Assignment 4 found inadequate. Each is proposed [PROP] and none is approved.

1. **One authoritative host journal (SD-IR-06, SD-IR-04).**
   - Format: a hash-chained, sequence-numbered, append-only journal in segment files.
   - It replaces the R3 host ledger, the R9 cleanup ledger and the `vm-ids.txt` registry as authorities. Those
     files survive only as non-authoritative projections (§8).
   - It is also the single authoritative **scope index**: scope opening, abandonment, closure, supersession and
     final closeout are journal records. The owner pins its head (sequence and chain digest) into every
     owner-approved authority record. That pin is the independently established completeness boundary for scope
     history (§18).
2. **Live executor ownership separated from durable history (SD-IR-02).**
   - One executor process per transition holds an operating-system exclusive lock for the transition's lifetime.
     The OS releases the lock only when the process exits. The lock lives at a host-configuration path outside the
     workspace (§9).
   - Each PowerShell or Java child that performs an effect is a *delegate*. It must present a per-effect secret
     whose digest is in a committed intent record. Knowing a transition identifier is not enough.
   - Recovery runs under fresh owner authority that names the original transition by digest. It must first
     establish the finality of the prior executor, its delegates and any Hyper-V job (§12).
3. **Canonical authority A with point-of-effect commitment (SD-IR-03).**
   - A is a complete canonical tuple with immutable base fields and enumerated derived fields, including observed
     medium identities. It is recomputed from fresh sources and compared field by field (§10).
   - Every effect follows one commitment sequence (§11.2): ownership → A → target and resource observation →
     freshness → durable intent → final initiation eligibility within a 30-second initiation deadline → initiation
     → outcome observation → settlement.
   - If final eligibility fails after the intent is written, an ABANDONED record follows, and the delegate is never
     spawned.
   - Authority freshness is finite and enforced for every effect, including the final non-VM deletion tail. The
     proposed bounds (not approved) are a 10-minute ordinary freshness window, 2-minute designated reconfirmation
     and per-class maximum effect durations (§10.4).
4. **Two-medium launch activation with epoch preimages (SD-IR-01).** This is Alternative A of D4-46Y.
   - A per-launch *launch medium* carries the owner-approved authority, the schedule, the exact enrolment receipt
     and the exact launch registration. The registration commits to the digests of per-epoch secrets.
   - A separate *activation medium* is built only after the launch medium's attachment settlement is durably
     journaled and an EPOCH-COMMITTED record is durable. It carries the exact settlement and epoch record bytes and
     the epoch secret.
   - The guest refuses evidence-producing activity unless it holds both media, verifies the chain and the secret's
     preimage, claims the epoch for its current boot in a durable guest register, and is inside the epoch's bounded
     validity window.
   - Phase ownership is a durable create-new claim, made under a guest OS lock, before any directory, log, freeze
     or unit effect (§13).
5. **Continuing independent custody (SD-IR-05).**
   - An entire-population custody manifest covers every registered attempt, export attempt, adverse member and
     retained host record (§15.3).
   - Retirement verifies the destination adjacent to **each** source-removal effect: physical identity, retention
     marker and exact member digests, at most 30 seconds before initiation. It refuses otherwise (§16).
   - An unresolved source is retained by default. Retiring one needs an exact owner-approved acknowledgement (§16.4).
6. **External final survivor (SD-IR-04).**
   - Final closeout preserves the complete journal and every verification input at the independent destination
     first.
   - It then hands the authoritative journal over to a destination continuation segment and retires workspace
     objects in a fixed order.
   - Last, it writes a FINAL-CLOSEOUT survivor that can be verified from retained bytes alone after the workspace is
     gone.
   - `workspace.id` is removed as the final workspace effect, after its exact bytes are preserved (§19).

The enrolment receipt is carried byte-exactly on the launch medium and verified by the guest against its own observed
machine digest and SMBIOS UUID. The host verifies the VM GUID (§14).

### 1.3 Principal remaining limits

- **Empirical prerequisites (§32.2) [EMP].** The design depends on several host behaviours not yet observed:
  - OS lock release on process exit;
  - Hyper-V job observability and finality;
  - WMI creation with an atomic attribution tag;
  - read-only mount side effects;
  - guest raw clock behaviour;
  - flush and namespace durability on the actual devices;
  - destination identity and custody.

  No credit is taken for any of them. Each has a defined fail-closed refusal if it is not established.
- **Trusted-operator boundary [REQ].** Arbitrary activity by host administrators outside Gate B tooling is not
  excluded. The design detects some of it (unattributed resources, unauthorized VM state changes, register
  rollback) but does not claim to prevent it (§6.3).
- **Pending owner decisions (§30).** D4-46Y and D4-46AE deferred the mechanism selections, and D4-46Z deferred the
  numerical policies. §30 sets out decision-ready proposals. None is approved.

---

## 2. Scope and exclusions

**In scope.** The preparation-control subsystem of Gate B feasibility tooling under `gateb/`:
- the authority guard composition;
- schedule, attempts and recorders;
- authority and activation media;
- host transitions;
- live execution ownership and recovery;
- resource admission;
- export, custody, preservation, retirement and closure;
- provisioning recovery;
- enrolment receipt binding;
- scope history;
- sequential Linux and Windows lifecycle closure;
- final closeout.

**Out of scope.** Any redesign of the following:
- Architecture C;
- the product (`src/`);
- the installer (`deploy/`);
- the formal proof harnesses (Proofs 1–3, AU-9);
- hosted CI;
- trust verification procedures beyond the binding points in §14;
- clone and stalled-copy calibration mechanics;
- the thirteen broader partial findings, except where §3.4 names a dependency.

**Exclusions honoured [REQ, commission §28].** No source, test, script, workflow or configuration file was changed.
No build, test, SQL or CI was executed. No VM, medium, credential, enrolment, recording, export, retention or cleanup
operation was performed. Nothing was purchased.

Every trace (§23) and scenario (§26) is a design walkthrough. All arithmetic is modeled. Every identity in §21 and §23
is manufactured and illustrative.

---

## 3. Governing requirements, owner directions and finding traceability

### 3.1 Engineering findings targeted (future closure only)

| Finding | Residual defect (D4-45 review) | Revision 2 response |
|---|---|---|
| **D4-43-IR-02** (MAJOR) | Recorder admission does not consume an admitted launch registration. Running-guest, direct, restart and resume paths bypass it. Interrupted invocations are invisible. Export refusal is too late. A registered tail without evidence coexists with export COMPLETE. Unresolved attempts reach the receipt without an explicit disposition. | §13 activation, epochs and phase claims; §15 population and manifest; §16.4 unresolved-source acknowledgement |
| **D4-43-IR-03** (MAJOR) | Separate admissions inside one host transition are never compared. Expiry and rollover span workflows. Grouped removals and merges run under an earlier admission. Commitment points are undefined. | §9 executor ownership; §10 canonical A and freshness; §11 effect inventory and commitment sequence |
| **D4-44-IR-02** (BLOCKING at baseline) | The one-schedule deletion verifier cannot account for an earlier closed scope. Preserved Linux exports block full cleanup. The combined VM effect hides checkpoint and merge effects. | §17 exact plan; §18 scope history and closure; §19 final closeout |

The D4-44-IR-01 residual (an abandoned first stage strands the workspace) is addressed by the provision-only
retirement authority (§12.6). D4-44-IR-01 itself remains CLOSED within its accepted historical scope.

### 3.2 Design findings answered (Assignment 4)

| Finding | Class | Revision 2 primary sections | Correction matrix |
|---|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | §13, §14.4, §22.3 | §31 |
| D4-46-SD-IR-02 | BLOCKING | §9, §11.4, §12 | §31 |
| D4-46-SD-IR-03 | BLOCKING | §10, §11 | §31 |
| D4-46-SD-IR-04 | BLOCKING | §18, §19 | §31 |
| D4-46-SD-IR-05 | BLOCKING | §15, §16, §17 | §31 |
| D4-46-SD-IR-06 | MAJOR | §8 | §31 |
| D4-46-SD-IR-07 | MAJOR | §7, §20, §21, §14.4 | §31 |

### 3.3 Governing requirements and approved directions consumed

| Ref | Requirement or direction | Where honoured |
|---|---|---|
| R-1 [REQ] | Named persistent authorization: the owner-approved record whose digest comes from the owner channel. Results labelled `PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE`. No AU-9, network-filesystem, Gate C or WP2 authority. | §10, §20.1 |
| R-2 [REQ] | Ceiling 140 GiB = 150,323,855,360 B; floor 30 GiB = 32,212,254,720 B; one active guest; 5 GiB = 5,368,709,120 B headroom; stricter authenticated limits apply. | §11.6, §27 |
| R-3 [REQ] | Checkpoint-free Windows procedure | §17.6, §27 |
| R-4 [REQ] | D-8 identity and Linux exclusion schedules; V-H(5); V-H(6) clone lineage (a rebuild is not a clone) | §27.6 |
| R-5 [REQ] | D4-45D: cross-generation continuation deferred; `supersedes` refuses | §18.6 |
| R-6 [REQ] | D4-46F: Model A for admission-only work; Model B before evidence-bearing work and independently approved retention; Model C deferred | §14.1 |
| R-7 [REQ] | Git-backed retention refused (owner-channel receipt only) | §16.1 |
| R-8 [REQ] | Saved-state resume refused (D4-45 CP-03) | §13.7, §17.6 |
| R-9 [REQ] | Architecture C, Gate A, complete-token comparisons, Proof 2(f)/(q), AU-5/6/7/9, OD-R5, OD-R10, B-7, W16 evidence | §32.1 |
| X [DIR D4-46X] | One discoverable, durable, authoritative scope history; complete predecessor validation before any successor provisioning effect; no adoption; continuing custody; one scope index using existing mechanisms | §18 |
| Y [DIR D4-46Y] | Evaluate activation A and B; recommend one complete mechanism; per-launch medium only a candidate | §13.1–§13.2, §30 RD-01 |
| Z [DIR D4-46Z] | Reconfirmation before designated effects and a finite, enforced freshness deadline for all remaining effects. No new effect after expiry, withdrawal, indeterminate owner state or verification failure. In-flight effects may only be observed to settlement. Numbers deferred; the 2-hour margin is not approved. | §10.4, §30 RD-02–RD-04 |
| AA [DIR D4-46AA] | Retain unresolved sources by default; exact acknowledgement; retire enumerated local exports and media only after continuing custody through each source-removal boundary; preserve shared history until verified final closeout | §16 |
| AB [DIR D4-46AB] | Checkpoint-free minimum; Saved resume prohibited; unexpected Saved refuses; Saved discard deferred | §13.7, §17.6 |
| AC [DIR D4-46AC] | Separate provision-only retirement authority; positive attribution; exclusive recovery; affirmative settlement; ambiguous resources preserved; prerequisite before live admission-only authority | §12.5–§12.6 |
| AD [DIR D4-46AD] | Bind the exact witnessed receipt and VM/machine identity into owner-approved recording authority before issuance; verify at host admission, guest admission and export; preserve exact receipt bytes independently | §14 |
| AE [DIR D4-46AE] | Independently durable final-closeout record; exact ordering; one `workspace.id` policy; exclusive recovery; one journal commitment contract; additive correction | §8, §12, §19 |
| AF [DIR D4-46AF] | One coordinated future implementation assignment with internal milestones and a whole-composition independent review | §29 |

### 3.4 Broader partial findings: dependencies only (none claimed closed)

These are unchanged from Revision 1. GB-IR-01, GB-IR-03 and GB-IR-06 depend on preparation-control mechanisms. The
same holds for PREP-001, PREP-006, PREP-007, PREP-009 and PREP-011. GAS-P4-007 (classification discipline) is consistent
with §15.1. GAS-P4-008 (installer) is untouched (I-7). GAS-P4-012 and FP-IR-01 (owner channel trust) are preserved
(§14.5). GAS-P4-017 (clone lineage) is preserved (§27.6). None changes disposition.

---

## 4. Current implementation and authoritative-state inventory

§4.1–§4.4 are retained from Revision 1 without change of substance. They describe the executable baseline
`f87ff5fb` [FACT]. Revision 1 section references inside them (for example "§4.4 G-11") refer to this section.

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

### 4.5 Additional inventory from Assignment 4 IR-02 (alternate and implicit effect paths) [FACT or SRC-EXP as tagged]

Revision 1 §4.4 (above) is retained as the baseline inventory. Assignment 4 accepted it with qualifications and named
the paths below as missing. Revision 2's effect inventory (§11.1) covers each of them.

- **G-17 [FACT].** `Invoke-GateBStartGuest` setup mode starts a guest. No stop is an inventoried effect: shutdown
  happens either inside the guest or through an operator `Stop-VM` outside the module. Neither path writes a ledger
  line.
- **G-18 [FACT].** The first writes of workspace bootstrap precede any ledger:
  - `01-CreateFolders.ps1` creates the workspace folders and `workspace.id`;
  - the first `Add-GateBLedgerLine` creates `Authority\attachments.txt`.

  A crash between them leaves workspace state with no history.
- **G-19 [FACT].** Some writes happen before their consuming decision has committed:
  - `EvidenceMain receipt` writes the receipt;
  - `cleanup-plan` writes the plan file (create-new) at the destination before the operator confirms it.

  These preflight writes are effects in their own right.
- **G-20 [FACT].** `06-ExportEvidence.ps1:56` runs `Mount-VHD -ReadOnly -PassThru` and later dismounts. The mount
  attaches a host volume and can assign a drive letter. Mount and unmount are host effects with indirect
  consequences, and the ledger does not record them.
- **G-21 [FACT].** The scripts under `gateb/vm` can be invoked in any order by an elevated operator:
  - `05-Checkpoint.ps1` calls `Assert-GateBAuthority` and `Assert-GateBStorage` directly (G-16);
  - `07-AuthorityMedium.ps1` builds and attaches media independently of a launch.

  The baseline has no transition-level exclusion, so two such invocations can overlap.
- **G-22 [SRC-EXP].** Hyper-V cmdlets run through the Virtual Machine Management Service (VMMS). Operations such as
  VM creation, VHD creation, merge and VM removal are carried out by VMMS jobs. The caller's return, exception or
  death does not by itself establish that the job ended. An unchanged observation taken after the caller has died is
  therefore not proof of non-effect.
- **G-23 [FACT].** Recorder first writes:
  - `VmIdentityRecord:71/77`, `VmVhRecord:44/50`, `FreezeCli:31/36–37` and `VhProbe:24/39` call admission
    immediately before their named outputs;
  - the admission itself (`PersistentRequests.openAttempt` :206–254) creates the attempt directory and writes
    `ADMISSION-<phase>.txt`.

  Nothing stops two concurrent invocations of different phases or attempts from both passing the existence checks
  before either writes. No process identity is recorded.
- **G-24 [FACT].** `FreezeCli` changes freeze/unit state in the Linux guest, an operational effect, after admission.
  An interruption between admission and the freeze leaves an admission with no outcome and an unknown freeze state.
- **G-25 [FACT].** `New-GateBGuest` sets `-AutomaticStartAction Nothing -AutomaticStopAction ShutDown` (:802). It
  does not set `CheckpointType`, so an operator can create a checkpoint through Hyper-V Manager. It does not re-assert
  these settings before later starts.
- **G-26 [SRC-EXP].** `vm-ids.txt` lines and ledger lines carry no sequence or chain. Losing or truncating a prefix
  cannot be detected from the file alone.

---

## 5. Architectural alternatives and evaluation

Revision 1 evaluated three alternatives: A, a unified campaign; B, closed-scope succession; and C, a single schedule
for both guests. Assignment 4 (IR-03) found B viable. It noted that B's superiority to a *narrowly staged campaign* is
conditional on a complete scope history and effect model. D4-46X approves independently closed scopes as the
candidate basis. It requires a single authoritative scope index using existing mechanisms where practical, and allows
a bounded staged campaign index if one is necessary. Revision 2 therefore re-evaluates four alternatives.

### 5.1 Alternatives

| Id | Alternative | Shape |
|---|---|---|
| A | Unified campaign | One campaign authority spans the generations. Campaign-wide evidence and deletion. |
| A′ | Bounded staged campaign index | A separate owner-approved campaign index record lists the stages (Linux provision, Linux record, …). Each stage keeps its own narrow authority, its own immediate preservation and its own retirement. |
| **B** | **Closed-scope succession with the journal as scope index** | Each scope keeps its own narrow authorities. Scope opening, closure and abandonment are records in the single authoritative host journal (§8). Every owner-approved authority pins the journal head (§18.3). The successor provision authority binds the exact head and the derived predecessor closures, with no schedule. |
| C | Single schedule for both guests | Both guests provisioned and enrolled together under one record-stage generation |

### 5.2 Evaluation

Ratings: ✔ satisfies; ◐ satisfies with the stated condition; ✘ fails.

| Criterion | A | A′ | B | C |
|---|---|---|---|---|
| Narrow per-stage authority [REQ R-1] | ✘ needs a broad or long-lived authority, or continuation (deferred) | ✔ | ✔ | ◐ |
| D4-45D: no continuation [REQ, DIR X] | ✘ | ✔ | ✔ | ✔ |
| Complete, discoverable scope history [DIR X] | ✔ | ✔ through its index record | ✔ through journal scope records and owner pins (§18) | ✔ trivially |
| Single authority per fact | ◐ campaign and stage duplicate facts | ◐ the index and the journal both describe stage progress unless one is derived | ✔ the journal is the only authority; the index view is a projection | ✔ |
| Resource feasibility [REQ R-2] | ✔ only with mid-campaign retirement | ✔ | ✔ | ✘ 156 GiB modeled coexistence (§27.3) |
| Enrolment before record [REQ] | ◐ | ✔ | ✔ | ✘ the Windows guest does not exist when the record stage is issued |
| Independent preservation per scope | ✘ deferred to campaign end | ✔ | ✔ | ✘ |
| New authority layer | yes | yes (index record and channel binding) | no: pins are fields of the existing record | no |
| New infrastructure | campaign record and channel | index record | none beyond the journal (which replaces three files) | none |
| Implementation and operational complexity | high | moderate-high | moderate | low but infeasible |

### 5.3 Conclusion [PROP, under DIR X]

**B is recommended.** The journal (§8) is needed anyway as the single authoritative commit history (SD-IR-06). Making
its scope-level records the authoritative scope index adds no new authority layer or file: the "single authoritative
scope index using existing mechanisms" of D4-46X *is* the journal, and its index view is a read-only projection.

The owner's head pin in every authority record supplies the independent completeness boundary that a separate
campaign index would otherwise provide (§18.3). A′ would add an index record whose content duplicates journal facts,
creating a second authority for the same facts (DI-1), so it is not proposed. It remains a fallback if the owner
rejects head pinning (§30 RD-12). A and C remain rejected for the reasons in the table.

---

## 6. Recommended architecture

### 6.1 Structure [PROP]

```
Owner channel (unchanged: GAS_GATEB_PV_APPROVED, GAS_GATEB_RETENTION_APPROVED)
   │  owner-approved authority record (record_format=3): stage, operation set, history id, journal HEAD PIN,
   │  scope, guest/VM/machine/receipt binding, limits, freshness policy, validity, optional recovers=/plan=
   ▼
HOST (Windows, elevated operator)
   ┌────────────────────────────────────────────────────────────────────────────────────────────────┐
   │ Transition EXECUTOR (one Java process per transition)                                         │
   │  • holds the OS exclusive lock  %ProgramData%\GAS-GateB\executor.lock  for its whole lifetime │
   │  • recomputes canonical A from fresh owner-channel reads (freshness clock, §10.4)              │
   │  • sole writer of the authoritative HOST JOURNAL  <workspace>\journal\NNNNNN.gj  (§8)          │
   │  • per effect: observe → INTENT (durable) → final eligibility → spawn DELEGATE → observe →     │
   │    SETTLED / NO-EFFECT / OUTSTANDING                                                           │
   │      DELEGATE = PowerShell (Hyper-V, files) or Java child; authenticated by a per-effect      │
   │      secret whose SHA-256 is in the INTENT record; refuses without it (§9.3)                   │
   │  • projections (non-authoritative): vm-ids.txt, attachments view, history index view          │
   └──────────────┬─────────────────────────────────────────────────────────────────────────────────┘
                  │ launch medium (GASPV, per launch): record, schedule, ENROLMENT receipt, LAUNCHED frame
                  │ activation medium (GASPA, per epoch): ATTACHED + EPOCH frames, epoch secret
   ┌──────────────▼─────────────────────────────────────────────────────────────────────────────────┐
   │ GUEST: recorder → common guard: guest OS lock → verify both media, preimage, receipt vs own    │
   │ machine digest + SMBIOS UUID, epoch window, boot register → durable PHASE CLAIM (create-new)   │
   │ → evidence → OUTCOME → STATUS                                                                  │
   └────────────────────────────────────────────────────────────────────────────────────────────────┘
Independent retention destination (Model B): preserved exports, custody manifests, journal prefix snapshots,
closure documents, enrolment receipts; FINAL journal continuation and FINAL-CLOSEOUT survivor (§19)
```

### 6.2 Allocation of responsibilities [PROP]

| Concern | Single owner | Other participants (never authoritative) |
|---|---|---|
| Authority admission, canonical A, freshness | Java executor (`PersistentGuard` reached through the executor) | PowerShell delegates re-verify only their delegation token and deadline |
| Live exclusion | The OS lock held by the executor process (§9) | — |
| Journal grammar, append, validation | Java executor (one writer) | Delegates report observations on stdout; the executor validates and journals them |
| Hyper-V and filesystem effects | PowerShell delegates (one effect each) | The executor decides and observes |
| Resource observation | PowerShell delegate (`Get-GateBInventory`, volume free space) as a read-only observation effect | The executor evaluates it against the limits and records it |
| Guest phase ownership | Guest common guard (Java, in the guest) | Export and the host CLAIM-SNAPSHOT corroborate |
| Population, custody manifest, receipt, plan, closure, final survivor | Java executor | Owner approval through the existing channel |
| Scope history | The journal's scope records, pinned by the owner | The history index view is a projection |

**Principle [PROP].** Java decides and journals; PowerShell performs one authenticated effect at a time. No delegate
can act without a committed intent. No component accepts another component's claim in place of its own check at the
boundary it owns.

### 6.3 Trust and failure model [REQ boundary, PROP statement]

| Actor or failure | Model |
|---|---|
| Owner | Trusted. The owner channel is authoritative for approvals. The owner performs independent verification on an owner-controlled device. |
| Host operator (Gate B tooling user) | Trusted-operator quiescence boundary [REQ, D4-45 CP-01]. The operator runs only Gate B entry points during a transition and performs no Hyper-V or F: volume mutation outside them. The design **detects** some violations: unattributed resources, unauthorized VM state changes, guest register rollback, custody drift. It does **not prevent** them. |
| Other host software | Not excluded. It may consume free space or hold files. The design re-observes adjacently and fails closed. It never assumes a reservation. |
| Guest kernel and administrator | Outside the model as an adversary [REQ]. Guest-side checks defend against stale, replayed and misordered invocation, not a hostile kernel. |
| Process crash | Supported. OS lock release and journal recovery apply (§8, §9, §12). |
| OS crash, power loss | Supported only to the extent the durability assumptions of §8.6 hold [EMP]. Otherwise the result is detected refusal, never silent continuation. |
| Destination loss | A single failure is supported: refusal before any source removal (§16). A simultaneous destination and source failure inside the 30-second adjacency window is outside the supported model (§16.3). |

---

## 7. Canonical encoding foundations (SD-IR-07) [PROP]

Every record in §20 uses these rules. One Java class (illustratively `gateb.record.Canon`) implements them. It is used
by the host executor and by the guest guard, which run the same jar. PowerShell never produces or parses
authoritative record bytes: it emits only the delegate observation lines of §9.4, which the executor parses strictly.
Cross-language parity is therefore reduced to two contracts, each tested by the vectors of §21:
- delegate observation lines (PowerShell → Java);
- the delegation token exchange (Java → PowerShell).

| Concern | Rule |
|---|---|
| Character set | Record bytes are ASCII 0x21–0x7E, plus LF (0x0A) as the only line terminator. No BOM, no CR, no TAB, no space and no other control byte. A record containing any other byte is refused. |
| Unreserved value bytes | `U` = `A–Z a–z 0–9` and `- . _ ~ : / @ +`. |
| Escaping | Each value byte outside `U` is written as `%HH`, with uppercase hex. Text is converted to Unicode NFC, then encoded as UTF-8, then each byte outside `U` is percent-encoded. A `%HH` that encodes a byte in `U`, lowercase hex, a malformed escape or non-NFC text is **noncanonical** and refused. Separators that must be encoded inside components: `|` (%7C), `,` (%2C), `=` (%3D), `%` (%25), space (%20). |
| Composite values | In key=value documents, sub-fields are separated by `|`; the catalog fixes their order and cardinality. In single-line records (journal lines, delegate observation lines), `|` separates fields, so composites are **flattened** into separately named keys (for example `executor_pid`, `executor_start`). |
| Lists | Elements are separated by `,`, in the order the catalog fixes (ascending bytewise unless stated). An empty list is the literal `none`. |
| Key=value documents | The first line is `<kind>_format=<n>`. Each further line is `key=value`, and keys appear in the catalog's canonical order. A key appears exactly once unless the catalog marks it *repeated*. Repeated keys are contiguous and ordered by the catalog's sort rule, normally ascending bytewise. The file ends with exactly one LF after the last line. Unknown, missing, duplicated or reordered keys are refused. |
| Digest | SHA-256, lowercase hex, 64 characters. The catalog states each record's digest range. The default is the whole file's bytes. |
| Identifiers | GUIDs and UUIDs are lowercase `8-4-4-4-12`. Identifiers this subsystem generates are random UUIDv4. Secrets and nonces are 32 random bytes from the OS CSPRNG, written as 64 lowercase hex. |
| Integers | Decimal, with no sign and no leading zero (except `0` itself), at most 2^63−1. |
| Time | UTC `YYYY-MM-DDTHH:MM:SS.mmmZ`, exactly 24 characters, with millisecond precision. Durations are integer seconds in fields named `*_s`. |
| Enumerations | Closed. An unknown value is refused. |
| Absence | A required field that may be empty carries the literal `none`. An optional field is either absent, with the meaning the catalog states, or present with a value. `none` is never a valid optional value. |
| Workspace paths | Relative to the workspace root, which is identified by `workspace.id` and never by a drive letter [REQ, CLAUDE.md storage rule]. The separator is `/`. These are refused: empty segments, `.`, `..`, a leading `/`, `:` in a segment, and a segment ending in `.` or space. At most 240 bytes after encoding. Two paths in one record that are equal under Unicode case folding are refused (Windows collision). Comparison is exact on the encoded form. |
| Destination paths | Relative to the destination root identified by its volume identity (§16.2), under the same rules |
| Versioning | Every record carries its own format key. An unknown or older format is **refused for operative use**. It is never down-converted and has no fallback. Historical bytes can be read only by a read-only `inspect` command that never admits, authorizes or classifies. |

### 7.1 Legacy handling (removes the Revision 1 contradiction) [PROP]

Revision 1 said v1 schedules remain admissible with `predecessors=none` semantics. Assignment 4 found this
unusable, because provision admits no schedule. Revision 2 replaces it:

- **Provision-stage authority has its own shape.** `stage=provision` carries `schedule=none` and **no** schedule key
  or file. That shape is defined only in authority `record_format=3` (§20.1). No schedule of any version is
  admissible at the provision stage.
- **Record-stage authority** admits only `schedule_format=3` (§20.2).
- **Every earlier format is refused for operative use:** schedule formats 1 and 2, `record_format` 1 and 2, ledger
  v1/v2 lines, `medium_format` 1 and 2, admission v1/v2, receipt v1/v2 and plan v1/v2. There is no compatibility
  bypass for launch, enrolment or predecessor validation.
- No persistent operation has occurred [FACT, readiness inventory], so no real legacy operative record exists to
  migrate. Manufactured fixtures under the old formats are regenerated by future implementation [IMPL]. Historical
  bytes (preserved reviews, test evidence) stay readable for inspection only.

---

## 8. The authoritative host journal (SD-IR-06; also the scope index, SD-IR-04) [PROP]

### 8.1 Authority and scope

There is **one authoritative commit history** per workspace history (§18.1): the host journal. It records every
host-side fact that authorizes, commits, settles, reconciles, corrects or closes anything:
- transitions;
- effect intents and settlements;
- identity registrations, which replace `vm-ids.txt` as an authority;
- launch, epoch and claim-snapshot facts, which replace `Authority\attachments.txt` as an authority;
- export and custody facts;
- retirement execution, which replaces the R9 cleanup ledger as an authority;
- recovery, correction, scope history and final closeout.

Guest attempt records (§13.5) are the only other authoritative event records. They are guest facts, corroborated by
the host CLAIM-SNAPSHOT, and never written by the host.

| Property | Contract |
|---|---|
| Location | `<workspace>/journal/NNNNNN.gj` (six-digit segment number). After final handoff, the continuation lives at the destination (§19). |
| Writer | Only the transition executor holding the executor lock (§9). A delegate never writes it. |
| Readers | Executor, recovery executor, `inspect`, projections |
| Resolution of the Revision 1 R3/R9 mirror | The R9 cleanup ledger is no longer an authority, so there is no mirrored write. The destination receives **snapshots** (projections) of journal prefixes (§8.9). A snapshot never authorizes and is never appended to. |

### 8.2 Framing [PROP]

Each record is one line:

```
body  = "GJ1" "|" seq "|" prev "|" type *( "|" key "=" value )
line  = body "|c=" chain LF
chain = SHA-256( bytes of body )          ; lowercase hex
```

- `GJ1` is the record version. Any other prefix is an unknown version and refused; it is never skipped.
- `seq` is the record sequence number. GENESIS has seq 1, and every committed record is exactly the previous plus 1,
  across segments.
- `prev` is the previous committed record's `chain`. GENESIS uses 64 zeros.
- `type` is a closed enumeration (§20.3). Fields follow in the order the catalog fixes for that type.
- A line is at most 16,384 bytes. An over-length line is refused.
- The digest range of `chain` is the body exactly, from `G` up to the byte before `|c=`.
- A record's unique identity is `(history_id, seq)` and its `chain`. `history_id` is in GENESIS and in every
  SEGMENT-OPEN.
- **Duplicate detection.** Every type has a uniqueness key in the catalog, for example `(transition, slot, try)` for
  INTENT. A second committed record with the same uniqueness key is a **conflict** and refused (§8.7). It can never
  be ignored as a duplicate.

### 8.3 Segments [PROP]

- Every segment's first record is `SEGMENT-OPEN`. It carries:
  - `segment=<n>`, `history=<history_id>`;
  - `prev_segment=<n-1>`, `prev_length=<byte length>` and `prev_sha256=<SHA-256 of the whole previous segment
    file>` (segment 1 has no SEGMENT-OPEN: its first record is GENESIS);
  - `torn_offset`, `torn_length` and `torn_sha256` of the torn bytes, or `torn=none` (§8.7).
- A segment is rotated at 16 MiB, on a torn tail, and at final handoff.
- **Pre-creation [PROP, EMP §32.2 E-6].** When the executor opens segment n, it also creates segment n+1 as an
  empty file and flushes it. That gives the new file's directory entry the longest possible time to become durable
  before the file is needed. A pre-created segment that is non-empty without a valid SEGMENT-OPEN is refused.

### 8.4 Commit semantics and writer protocol [PROP]

**Committed.** A record is *committed* if and only if all of these hold:
- its line is complete and LF-terminated;
- it parses under its type's grammar;
- its `chain` verifies;
- its `prev` equals the previous committed record's `chain`;
- its `seq` is the previous plus 1;
- every byte before it in the history is part of committed records.

Commitment is a property of the bytes alone. **A reader never needs to know whether the writer acknowledged the
record.**

**Writer protocol (executor only):**

| Step | Action |
|---|---|
| W1 | Verify that the segment's current byte length equals the executor's cached end offset. A mismatch means a conflicting append: stop all initiation and journal nothing more. Recovery is required (§8.7). |
| W2 | Encode the line (§7) and write it in one positioned write at the cached end offset |
| W3 | `FileChannel.force(true)` (FlushFileBuffers on Windows) [EMP §32.2 E-5] |
| W4 | Read back the written range and verify the bytes and chain |
| W5 | Acknowledge: update the cached end offset and chain. Only now may anything that depends on the record start (§11.2). |

### 8.5 Complete but unacknowledged records [PROP]

Case: a complete valid record reaches storage, and the writer fails before W4/W5.

| Question | Answer |
|---|---|
| Is the record authoritative? | **Yes.** It is committed by the §8.4 definition. |
| What can be inferred? | Only that the executor decided to write it. For an INTENT this means the effect was authorized for initiation. **It does not mean the effect was initiated.** The executor spawns the delegate only after W5, but a reader cannot tell whether the crash came before or after W5. So an INTENT with no later record for its slot is treated as **possibly initiated**. |
| May an effect have begun? | Yes, for any INTENT with no ABANDONED or settlement record. |
| Required recovery observations | Finality of the executor, of every delegate carrying the transition marker and of any Hyper-V job (§11.4). Then an observation of the slot's target. |
| Can a later record be appended? | Only by a recovery executor holding the executor lock, after RECOVERY-OPEN (§12.2). It chains from this record, which stays in place. |
| Is a retry permitted? | Never under the same intent. A retry is a new INTENT with `try+1`, under a new transition and authority, and only after the earlier try is classified with established finality as NO-EFFECT or RECONCILED-NO-EFFECT (§12.3). |

### 8.6 Durability model [PROP; assumptions EMP]

| Failure | What survives | Mechanism and dependency | Status |
|---|---|---|---|
| Executor process crash | Every byte written by W2 (OS cache) | The OS keeps written data. A complete line written in one write is either wholly present or, after an OS failure, a torn tail. | Design-sound [PROP]; the single-write atomicity assumption against concurrent readers is covered by W1 and the single writer |
| Delegate crash | The journal is unaffected; the effect is possibly partial | Finality and observation (§11.4) | [PROP] |
| OS crash or power loss after W3 | The record, **if** FlushFileBuffers persists file data and the metadata needed to read it | NTFS journaling of metadata plus a device write cache that honours flush | **[EMP E-5]** Must be observed on the actual F: device and controller. Without it, records acknowledged before a power loss may be lost, and recovery treats the history as possibly truncated (§8.8). |
| OS crash or power loss after W2 but before W3 | Undefined: the line may be absent, complete or torn | — | Covered by torn and lost-tail handling (§8.7) |
| New file namespace (segment, receipt, plan, closure, manifest) | The directory entry may be lost after power loss even when the file's data was flushed | Segments are pre-created (§8.3). Every other file's digest is journaled, and the file is re-verified before any use. **A missing or different file is refused, never assumed.** Rename is used nowhere as a commitment step. | **[EMP E-6]** NTFS directory-entry durability after FlushFileBuffers on the file handle. The design does not depend on it for correctness, only for availability. |
| Storage-device failure | Nothing on that device | Independent external retention (§16) | [REQ] Model B |
| Independent external retention | Snapshots, closure documents, final journal continuation and survivor | Separate device; owner verification | [EMP E-7], [OPV] |

**What the design does not claim.** It does not treat file-content flushing, rename or read-back as proof of durable
namespace publication. Read-back proves only that the bytes are visible in this boot.

### 8.7 Torn, missing and conflicting history: refusal and recovery [PROP]

| Condition | Detection | Immediate behaviour | Recovery (§12) | Never |
|---|---|---|---|---|
| Torn record (tail bytes after the last committed record that do not form a committed record) | The validator finds trailing bytes | Every transition refuses, except `reconcile` | The recovery executor opens a new segment. Its SEGMENT-OPEN `torn_offset`, `torn_length` and `torn_sha256` fields bind the torn bytes, which stay in the old segment untouched. The torn bytes are **not** a committed record. Interpretation, including whether they suggest a possibly initiated effect, follows §8.10 (`TORN-TAIL`). | Truncate, rewrite or repair the old segment |
| Complete but unacknowledged record | Indistinguishable from committed; it is committed | Normal: it counts | §8.5 | — |
| Missing committed prefix (a segment file missing, shortened, or failing its SEGMENT-OPEN binding) | Segment chain broken; the owner's head pin is not reproducible; a closure snapshot does not match | Refuse everything except `reconcile`, `inspect` and preservation of what remains | CORRECTION `LOST-PREFIX` (§8.10). The history becomes **QUARANTINED**: no new scope, launch or export, only preservation and (owner-decided) retirement. A lost prefix is never reconstructed from projections, because projections do not authorize. | Rebuild from `vm-ids.txt` or snapshots as authority |
| Missing final record(s): a tail lost after an acknowledged write, from power loss with non-durable flush | Not detectable from the journal alone. Detected through:<br>(a) a host boot-epoch change since the last committed record, which forces full reconciliation;<br>(b) owner pins or snapshots beyond the end;<br>(c) observed resources with no committing record (unattributed);<br>(d) guest claims with no registering launch. | (a): refuse all but `reconcile` until a full inventory reconciliation completes. (b)–(d): QUARANTINE. | CORRECTION `LOST-TAIL-SUSPECTED`. Any unattributed resource is preserved (never deleted) pending owner-decided resolution. | Assume the tail is complete because nothing contradicts it |
| Conflicting append (W1 offset mismatch; or two records with the same seq or uniqueness key; or a fork between the workspace and a snapshot) | W1; validator; snapshot comparison | Stop. Refuse all but `reconcile`. | CORRECTION `CONFLICTING-APPEND`; the history is QUARANTINED | Pick one branch |
| Duplicate settlement (two settlements for one intent) | Uniqueness key | Refuse | CORRECTION `CONFLICTING-APPEND` | Ignore one |
| Partial projection (snapshot or `vm-ids.txt` shorter than, or different from, the journal) | The projection check (§8.9) | Projection marked stale; no authority impact | Regenerate: write a new snapshot or projection file create-new. The partial file is kept for audit until retirement. | Use a projection to authorize |
| Unknown version or type | Parser | Refuse | CORRECTION `UNKNOWN-RECORD` if found in a committed position | Skip |
| Outstanding external task (a delegate or Hyper-V job possibly still acting) | INTENT without settlement; delegate process or job alive; no finality | Refuse everything except read-only `reconcile` observation | Wait for finality (§11.4). Only then classify. | Classify from an unchanged observation alone |
| Lost or replaced executor lock file | The lock is a host-configuration path. Missing means the executor refuses to start; the file is never re-created by the tooling. | Refuse | Owner or operator restores the host configuration. Durable history is unaffected, because the lock carries no history. | Treat the lock file as history |

### 8.8 Independent prefix anchoring and completeness evidence [PROP]

The committed population is established as complete **only up to the most recent independent anchor**:

1. **Owner head pins.** Every owner-approved authority record (§20.1) carries `history_head=<seq>|<chain>`. The owner
   takes the head from the read-only `history-report` output and checks it against the latest destination snapshot
   on an owner-controlled device (§18.3, owner procedure). Each pin is therefore an owner-attested prefix.
2. **Destination snapshots.** At each scope closure, each final preservation and each final handoff, an exact copy of
   the journal prefix up to a named record is written to the destination and verified (§8.9).
3. **Media frames.** Launch and activation media carry exact journal frames. Their chains must appear in the journal,
   or the launch is refused or marked ambiguous.

Beyond the latest anchor, completeness rests on:
- the single-writer protocol;
- the host boot-epoch rule: any boot change since the last record forces full reconciliation;
- unattributed-resource refusal.

The design states this limit explicitly. It does not claim completeness beyond the independently anchored prefix.

### 8.9 Projections [PROP]

| Projection | Content | Order | Consistency check | Partial projection | Authority |
|---|---|---|---|---|---|
| `vm-ids.txt` (identity view) | The existing grammar, derived from IDENTITY records | Written after the IDENTITY record is acknowledged | On every read: each line must correspond, in order, to an IDENTITY record | A new file is written create-new as `vm-ids.<seq>.txt`; the stale one is kept until retirement | **None.** The guard and inventory read the journal. |
| History index view | Scope list, states and pins | Computed on demand; never stored as authority | — | — | None |
| Destination journal snapshot `journal-<from>-<to>.gj` | An exact byte copy of the committed records in a seq range | Written create-new **after** the range is committed; then a SNAPSHOT-VERIFIED record is appended to the journal | Byte equality with the journal range; chains | A new snapshot is written create-new; the partial one is preserved and named in the next SNAPSHOT-VERIFIED | None. It is evidence for preservation and verification only. |

### 8.10 Additive correction contract [PROP]

A correction never edits, truncates or deletes a journal byte. It is a two-step, owner-approved addition. Its record
grammar is in §20.3.

1. **CORRECTION-PROPOSED.** Written by a recovery executor that holds the executor lock under a `reconcile` authority
   (§12.2). It binds:
   - `subject`: the damaged object, such as a segment and offset range, seq range or record chain;
   - `condition`, from a closed enumeration: `TORN-TAIL`, `LOST-PREFIX`, `LOST-TAIL-SUSPECTED`,
     `CONFLICTING-APPEND`, `UNKNOWN-RECORD`, `PROJECTION-DIVERGENCE`, `CLOSURE-SUPERSESSION`;
   - `observed`: the observation record seqs;
   - `preserved`: the path and SHA-256 of the exact original bytes, kept in place or copied to the destination;
   - `recovery`: the recovery transition and the authority record digest;
   - `finality`: the FINALITY record seq covering every executor, delegate and job of the affected transitions;
   - `interpretation`, from a closed enumeration: `NOT-A-COMMITTED-RECORD`, `HISTORY-QUARANTINED`,
     `TAIL-UNVERIFIABLE`, `PROJECTION-REGENERATED`, `CLOSURE-SUPERSEDED-BY`;
   - `evidence`: the seqs of the observations supporting the interpretation;
   - `result_state`, from a closed enumeration: `CONTINUE`, `QUARANTINED`, `SUPERSEDED`.
2. **Owner approval.** The owner issues an authority record whose `adopts_correction=<chain of CORRECTION-PROPOSED>`
   names it exactly.
3. **CORRECTION-ADOPTED.** Written under that authority. It binds the proposal's chain and the owner record digest. It
   takes effect only from its own seq onward.

**Hard rules.**
- A correction never classifies an effect's outcome. Only RECONCILED records do that, and only with established
  finality (§12.3).
- `NOT-A-COMMITTED-RECORD` for a torn tail means only that the bytes are not a record. If the torn bytes are the
  prefix of a would-be INTENT, the corresponding slot is still treated as possibly initiated until finality and
  observation classify it.
- No correction can turn an OUTSTANDING or possibly-initiated effect into a terminal outcome.

### 8.11 Recommendation [PROP; owner decision RD-09, §30]

Adopt the GJ1 journal: one authoritative, hash-chained, single-writer journal with owner head pins and destination
snapshots, as both the commit history and the scope index. Adopt the two-step additive correction contract. Not
approved.

---

## 9. Live execution ownership and delegation (SD-IR-02) [PROP]

### 9.1 Distinct mechanisms

Revision 1's `TRANSITION.lock` mixed live exclusion with durable recovery state. Assignment 4 found this
inadequate: a persistent marker does not exclude a live second caller, and a marker-holding recovery path dead-ends.
Revision 2 uses a separate mechanism for each concern:

| Concern | Mechanism | Lifetime | Authority |
|---|---|---|---|
| Exclusive live executor ownership | OS exclusive lock on `%ProgramData%\GAS-GateB\executor.lock`, held by the executor process (§9.2) | From before the first observation of a transition until the process exits. The OS releases it on handle close or process termination. | Live exclusion only; carries **no** history |
| Durable transition identity | Journal `TRANSITION-OPEN` record. It carries the transition id (UUIDv4), the canonical A text and digest, the TPLAN digest and the executor identity: pid, process start instant, host boot epoch and executable digest. | Permanent | Authoritative history |
| Durable recovery marker | An **open transition**: a TRANSITION-OPEN with no TRANSITION-CLOSED, TRANSITION-STOPPED or TRANSITION-RESOLVED for it. This is derived from the journal; there is no separate marker file. | Until closed or resolved | Authoritative, from the journal |
| Delegated execution | A per-effect delegate authenticated by a secret whose digest is in the INTENT (§9.3) | One effect | Bounded by the INTENT |
| Authoritative effect intent | Journal `INTENT` record (§11.2) | Permanent | Authoritative |
| Outstanding external task ownership | Journal `OUTSTANDING` record (delegate process and job identity), then a FINALITY record from a recovery executor (§11.4, §12.3) | Until finality is established | Authoritative |
| Recovery eligibility | All three: the executor lock is acquired (so no live executor exists); an open transition exists; and a `reconcile` authority names that transition's TRANSITION-OPEN chain (§12.2) | — | Derived |
| Unique reconciler ownership | The executor lock plus a journal `RECOVERY-OPEN` record. Only the lock holder can append it, and an open RECOVERY-OPEN for the same original must itself be recovered first (§12.4). | The recovery transition | Authoritative |
| Conditional release | The OS releases the live lock on exit, unconditionally. **The durable state is released conditionally**: a transition leaves the "open" state only through TRANSITION-CLOSED (every TPLAN slot settled or never intended), TRANSITION-STOPPED (no intent unsettled, no OUTSTANDING) or TRANSITION-RESOLVED (written by recovery). While a transition is open, every new transition is refused except `reconcile`. | — | Journal |

### 9.2 The exclusion primitive [PROP; EMP E-1]

- **Primitive.** The executor opens the lock file with Java `FileChannel.open(path, READ, WRITE)` and then calls
  `tryLock()` for an exclusive lock on the whole file. On Windows this is a `LockFileEx` exclusive byte-range lock.
  The OS releases it when the handle is closed or the process terminates, including abnormal termination [EMP E-1:
  release on `TerminateProcess` and on crash must be observed on the host JDK].
- **Location.** `%ProgramData%\GAS-GateB\executor.lock` is host configuration, outside the workspace. It must exist
  before any Gate B transition; the owner's host-setup procedure creates it, and the executor never creates it.
  Because the lock exists before the workspace, bootstrap can take the lock before creating any workspace state. This
  fixes the Revision 1 lock-before-workspace gap (IR-05 S00–S02). Final closeout also never has to delete it (§19).
- **Refusal.** If `tryLock()` fails, the executor refuses with "another Gate B executor is live" and writes nothing.
- **Contents.** None. The file stays empty and is never read as history.
- **Cross-language use.** Only the Java executor takes the lock.
  - The `gateb/vm/*.ps1` entry scripts become thin launchers of the executor [IMPL]. They perform no effect
    themselves; this removes the independent-invocation paths G-16 and G-21.
  - Every effect-performing PowerShell function is reachable only through the delegate runner, which requires a
    delegation token (§9.3).
  - A PowerShell process that is not a delegate cannot obtain effect authority by knowing a transition id or by
    reading the journal.
- **Process exit.** When the executor exits, normally or not, its live ownership ends. Its open transition, if any,
  becomes recoverable only through §12.
- **Host interruption.** A host reboot ends every process. The new host boot epoch is a finality fact for every
  delegate and Hyper-V job that predates it [EMP E-3: VMMS jobs do not survive a host reboot].
- **Ownership transfer.** **Not supported.** A transition never changes executor. Continuing interrupted work always
  needs a new recovery transition and then a new ordinary transition (§12).

### 9.3 Delegation [PROP; EMP E-2]

For each effect slot the executor:

1. generates a secret `k` (32 random bytes);
2. writes the INTENT with `delegate=<sha256(k)>`, the delegate's allowed `kind`, the `target`, the
   `initiate_before` UTC deadline and the executor identity (`executor_pid`, `executor_start`; §11.2), and
   acknowledges it (W5);
3. performs the final eligibility check (§11.2 C7);
4. spawns the delegate:
   `powershell.exe -NoProfile -NonInteractive -File gateb\vm\Invoke-GateBDelegate.ps1 --gateb-delegate <history>/<transition>/<slot>.<try>`.
   The marker argument is not secret; recovery uses it to enumerate live delegates. The executor passes on **stdin
   only**: `k`, the exact INTENT line bytes, the segment path and byte offset of the INTENT, and the effect
   parameters.

Before initiating anything, the delegate checks all of the following and refuses with no effect if any fails:

| Check | How |
|---|---|
| Parent is the executor | `Win32_Process` ParentProcessId and the parent's creation time equal the INTENT's `executor_pid` and `executor_start` |
| Intent committed | The exact INTENT line bytes are present at the stated offset of the stated segment file (a byte comparison, no grammar parsing). The line is LF-terminated, and the file length is at least the offset plus the line length. |
| Delegation secret | SHA-256(`k`) equals the INTENT's `delegate=` value |
| Effect identity | The `kind=` and `target=` substrings of the INTENT line equal the requested effect |
| Deadline | The delegate's UTC clock is at most `initiate_before` (§10.4 F5) |

It then initiates **exactly one** effect, prints observation lines (§9.4) and exits.

| Aspect | Contract |
|---|---|
| Child identity | `(pid, creation time)`, reported in the delegate's first observation line and journaled by the executor in an `INITIATED` record |
| Allowed operations | Exactly the INTENT's `kind` on the INTENT's `target`. A read-only `observe` kind exists for recovery and resource observation. |
| Revocation | A delegate past `initiate_before` refuses. The executor never re-sends `k`. A delegate that has not yet initiated when the executor dies sees its parent gone and refuses. |
| Two independent callers | A second process lacks `k`, cannot fake the executor's parent identity, and cannot append the INTENT (it cannot take the lock). It refuses. |
| Stdin secrecy | [EMP E-2] Another non-administrative process must not be able to read the pipe. An elevated administrator could; that is inside the trusted-operator boundary (§6.3). |

### 9.4 Delegate observation lines [PROP]

The delegate writes `OBS1|slot=<n>|try=<t>|kind=<kind>|phase=<phase>|<fields>` lines to stdout, where `phase` is
one of `pre`, `initiated`, `job`, `post` or `error`. Each kind's fields are fixed in §20.4. The executor validates each line under §7 and journals the relevant
facts. Unknown kinds, unknown phases, extra fields, missing fields and out-of-order phases are refused, and refusal
makes the slot OUTSTANDING until finality is established.

---

## 10. Canonical authority A and freshness (SD-IR-03) [PROP]

### 10.1 Base fields (immutable for the life of a transition)

A is a key=value document (`a_format=1`, §20.5). Its SHA-256 appears as `a=` in every journal record of the
transition and in every delegation. The fields, in canonical order, are:

| Field | Source at each check | Absence |
|---|---|---|
| `history` | `workspace.id`, or the record for genesis | never absent |
| `head` | The record's `history_head` pin | `genesis` for the first scope |
| `record` · `record_sha256` · `generation` | Authority record file; owner-channel value | never |
| `stage` | Record: `provision`, `record` or `closeout` | never |
| `operation` | The executor request, which must be in the record's `operations` | never |
| `scope` | Record: `S<k>-<guest>` for scope stages; `final` for closeout | never |
| `host` | SHA-256 of `<Windows MachineGuid>|<workspace volume UniqueId>`, observed by an `observe` delegate | never |
| `workspace` | SHA-256 of the `workspace.id` bytes | `none` only before genesis |
| `guest` · `vm` · `bios` | Record; IDENTITY records; observed VM GUID and SMBIOS UUID | `vm=none` and `bios=none` before the creation slot settles (they become derived fields, §10.2) |
| `machine` · `receipt` | Record-stage record (§14.3) | `none` in the provision and closeout stages |
| `schedule` | Record-stage record: the schedule SHA-256 | `none-provision` or `none-closeout`: **explicit no-schedule shapes**, not absent values |
| `predecessors` | SHA-256 of the canonical list of predecessor closures **derived from the journal** (§18.4) | `none` only for the genesis scope |
| `exec` | `build_sha256|scripts_sha256|jdk|implementation_commit|procedure_sha256` (existing binding, `PersistentBindingMain`) | never |
| `limits` | `ceiling|floor|headroom|max_active`, from the effective limits (stricter authenticated limits apply) [REQ] | never |
| `freshness` | `policy=<id>|w_obs_s|w_des_s|init_s|epoch_s` from the record (§10.4) | never |
| `valid_until` | Record | never |
| `recovers` | Recovery authority: the TRANSITION-OPEN chain of the original | `none` |
| `adopts` | The CORRECTION-PROPOSED chain adopted | `none` |
| `plan` | Owner-approved plan digest (retirement, provision retirement, final) | `none` |
| `transition` | UUIDv4 generated at open | never |
| `tplan` | SHA-256 of the transition plan: the exact permitted effect population (§11.3) | never |

**Equality is field-by-field recomputation, not a digest echo.** At every check point (§11.2 C2) the executor
re-derives each base field from its source: a fresh owner-channel read, the record and schedule file bytes, a fresh
`observe` of host, VM and BIOS identity, `workspace.id`, the executable binding and the effective limits. It compares
the result byte-for-byte with the A text in TRANSITION-OPEN. Any difference journals `VERIFICATION-FAILED` with the
differing field name, and no further effect may begin. This catches the cases Assignment 4 named: record rollover,
an altered entry point, a replaced non-digest input and an altered limit.

### 10.2 Derived fields

Some identities exist only after an effect. They are **derived fields**. They are never written into the A text,
which stays immutable, and never replace a base field. Each is bound by a journal record before any use, and every
INTENT that uses one names it (`uses=`).

| Derived field | Permitted derivation | Binding record (before use) | Re-verification at use |
|---|---|---|---|
| `vm`, `bios` (after creation) | The creation slot's observed VM GUID and SMBIOS UUID, positively attributed by the creation tag (§12.5) | `IDENTITY` | Every later VM-class effect re-observes and compares |
| `disk.<role>` | The observed `DiskIdentifier` of the disk created at the slot's nonce path | `IDENTITY` | Every disk effect |
| `medium.<launch>` | The launch medium content is a deterministic function of journaled inputs: record bytes, schedule bytes, receipt bytes and the exact LAUNCHED frame, laid out by `medium_format=3` (§20.7). The ISO file digest is **observed** after building, because ISO builder output may vary [EMP E-10]. | `MEDIUM-BUILT` (content digest **and** ISO digest) | The attach slot re-hashes the ISO file immediately before attaching and compares it with MEDIUM-BUILT |
| `activation.<launch>.<e>` | As above, from the ATTACHED and EPOCH-COMMITTED frames and the epoch secret | `MEDIUM-BUILT` (`kind=activation`) | As above |
| `export.<label>.x<k>` | Manifest digest observed after copying | `EXPORT-SETTLED` | Custody verification (§16) |

A derived field that is not bound by its record cannot be used. The use's INTENT names the derived value, and the
executor checks it against the binding record (C2).

### 10.3 Shape-specific A

| Shape | `stage` | `schedule` | `machine`/`receipt` | `predecessors` | Operations permitted (§20.1) |
|---|---|---|---|---|---|
| Genesis provision | provision | `none-provision` | `none` | `none` | `provision`, `setup`, `media` |
| Successor provision | provision | `none-provision` | `none` | derived closure list (§18.4) | `provision`, `setup`, `media` |
| Provision retirement | provision | `none-provision` | `none` | as for the scope | `retire-provision` **only** (separate authority, D4-46AC) |
| Record stage | record | schedule SHA-256 | bound (§14.3) | as for the scope | `setup`, `record`, `resume`, `export`, `preserve`, `cleanup`, `close-scope` |
| Closeout | closeout | `none-closeout` | `none` | all closures (§19) | `final-preserve` or `final-closeout` (separate records) |
| Recovery | stage of the original | as for the original | as for the original | as for the original | `reconcile` **only**, with `recovers=` |

The operation `checkpoint` is refused in every shape in the minimum lifecycle [DIR D4-46AB]. `authority` (the
Revision 1 standalone medium build, script 07) is retired: launch media are built inside the launch transition (§13).

### 10.4 Freshness, expiry and withdrawal [PROP; numbers proposed, not approved, DIR D4-46Z]

**Clocks.** At TRANSITION-OPEN the executor records `(utc0, mono0)` from `Instant.now()` and `System.nanoTime()`.

- **Effective now** is `max(utc_now, utc0 + (mono_now − mono0))`, so UTC can never move expiry backwards.
- **Clock anomaly.** If `|(utc_now − utc0) − (mono_now − mono0)|` exceeds 2 s + 0.5 % of the elapsed time, or UTC
  steps back by more than 2 s, the executor journals `CLOCK-ANOMALY` and treats the authority as expired [EMP E-11].
- **Expiry.** `valid_until` is interpreted as UTC. Expiry holds when effective now ≥ `valid_until`.

**Owner observation.** A successful observation means the owner channel (unchanged; §14.5) returned, within its
30-second query timeout and with the login checks passing, a value equal to `record_sha256`. The executor stores the
monotonic time `t_obs` of the last success. Each observation is journaled as `OWNER-OBSERVED`.

| Rule | Proposed policy |
|---|---|
| F1 Ordinary freshness | An ordinary effect may be initiated only if `mono_now − t_obs ≤ W_obs`. **Proposed W_obs = 600 s (10 min).** |
| F2 Designated reconfirmation | A designated effect (list below) requires a successful observation taken immediately before it, with `mono_now − t_obs ≤ W_des`. **Proposed W_des = 120 s.** |
| F3 Indeterminate, withdrawn or replaced | A query timeout, error, login mismatch or unparseable response is *indeterminate*. A different value is *withdrawn* or *replaced*. Either way: journal `OWNER-STATE state=<indeterminate|withdrawn|replaced>`; **no further effect may begin**; in-flight effects are only observed to settlement; then `TRANSITION-STOPPED cause=owner-<state>`. Continuing needs a new transition under a fresh authority. A later successful read does **not** resume the stopped transition. |
| F4 Per-effect expiry margin | Initiation requires `effective_now + D_max(kind) + 120 s ≤ valid_until`. Otherwise no initiation, followed by TRANSITION-STOPPED `cause=expiry-margin`. |
| F5 Initiation deadline | At most **Δi = 30 s** from the final eligibility check (C7) to initiation. The executor enforces it on its monotonic clock before spawning; the delegate enforces `initiate_before` on UTC. A miss means `ABANDONED` (C7b). |
| F6 Command timeout | Every effect has a maximum duration `D_max(kind)` (table below). On timeout without a terminal observation the executor journals `OUTSTANDING`, initiates nothing further, keeps observing up to 4 × D_max, and then writes TRANSITION-STOPPED `cause=outstanding`. Recovery is required (§12). |
| F7 Admission margin (replaces the unapproved 2-hour margin) | TRANSITION-OPEN requires `valid_until − effective_now ≥ M_adm`, where **M_adm = Σ D_max over the TPLAN slots + (launch transitions) epochs × T_epoch + 900 s**. M_adm is computed and journaled; if the record's window cannot accommodate it, the open is refused. |
| F8 Refresh cadence | While open, the executor refreshes at least every W_obs / 2 (300 s) even when idle, so freshness never lapses silently during a guest run. A failed refresh applies F3. |
| F9 Guest freshness | Bounded per epoch by `not_after` (§13.6). **Proposed T_epoch = 1,800 s**, at most 3,600 s. |

**Designated effects (F2):**
- transition open;
- every VM-class effect: define, configure, start, stop, unregister, disk create, disk attach or detach, medium
  attach or detach, mount, unmount;
- epoch commit;
- every source-removal effect (§16.3);
- final handoff;
- closure commit;
- final survivor write.

**Proposed maximum effect durations `D_max` [PROP; EMP E-12 for corroboration only]:**

| Kind | D_max | Kind | D_max |
|---|---:|---|---:|
| journal append (executor-local) | 5 s | medium build (ISO ≤ 64 MiB) | 300 s |
| directory create / file create (≤ 1 MiB) | 30 s | medium attach / detach | 120 s |
| VM define (WMI) | 300 s | guest start / stop (to Running / Off observed) | 600 s |
| VM configure (one setting group) | 120 s | read-only mount / unmount | 300 s |
| disk create (dynamic VHDX) | 300 s | export copy | 120 s + size / 20 MiB s⁻¹ (computed, capped at 3,600 s) |
| disk attach | 120 s | destination custody verification | 120 s + size / 20 MiB s⁻¹ |
| VM unregister | 600 s | file delete (≤ 64 GiB file) | 300 s |
| directory delete (empty) | 30 s | owner-channel query | 30 s |

**Withdrawal exposure.** The table separates the window in which a *new* effect may still be initiated after the last
successful owner observation from the time needed to observe an already-initiated effect to settlement. Detection is
**not** instantaneous: a withdrawal is seen only at the next observation.

| Window | Bound (proposed numbers) |
|---|---|
| Last successful observation → last possible initiation of an ordinary effect | W_obs + Δi = 630 s |
| … of a designated effect | W_des + Δi = 150 s |
| Initiated effect → terminal observation | ≤ D_max(kind), then OUTSTANDING handling (F6). No new effect starts meanwhile. |
| Final non-VM deletion tail | Governed by the same rules. Every file and directory deletion is an effect under F1; every source-removal deletion is designated under F2. **No tail runs on an older observation.** |
| Guest-side evidence production after a host-side withdrawal | ≤ T_epoch (§13.6); the guest is offline and cannot observe withdrawal |

**Rationale.**
- Each owner-channel query is bounded at 30 s by the existing guard (`runBounded`). Refreshing every 5 minutes adds
  negligible load.
- A 10-minute ordinary window bounds withdrawal exposure to roughly 10 minutes, which is short relative to manual
  operating cadence.
- The 2-minute designated window keeps VM-class and source-removal effects close to a confirmed owner state.
- D_max values are conservative engineering ceilings for the sizes involved. Empirical timing (E-12) may show they
  are generous; it cannot replace them.
- Bounded alternatives for the owner (§30 RD-02): W_obs ∈ {300, 600, 900} s; W_des ∈ {60, 120} s; T_epoch ∈ {900,
  1,800, 3,600} s.

---

## 11. Effect inventory, commitment sequence, task finality and resources (SD-IR-03, SD-IR-02) [PROP]

### 11.1 Complete effect inventory

The inventory covers Revision 1 §10.2 and every path G-17 to G-26 names.

**Check codes:**

| Code | Check |
|---|---|
| O | Executor lock held, transition open, no other open transition |
| A | Field-by-field A recomputation (§10.1) |
| F | Ordinary freshness (F1) |
| D | Designated reconfirmation (F2) |
| X | Expiry margin (F4) |
| R | Fresh resource observation and cumulative accounting (§11.6) |
| T | Fresh target and identity observation |
| C | Adjacent custody verification (§16.3) |
| V | VM state precondition (Off or Running as stated; never Saved; no snapshot) |

**Finality classes (§11.4):**

| Class | Meaning |
|---|---|
| **N** | Executor-local, no external effect |
| **P** | Synchronous, process-bound |
| **J** | Hyper-V or VMMS job-bound |
| **G** | Guest-side |

The *intent record* is INTENT unless stated. *Settlement* is SETTLED (expected post-state observed) or NO-EFFECT
(finality plus pre-state unchanged). Otherwise the slot is OUTSTANDING or, after recovery, AMBIGUOUS.

| EI | Effect | Owner (decides / performs) | Checks | Initiation boundary | Observation for settlement | Class | Recovery |
|---|---|---|---|---|---|---|---|
| EI-01 | **Genesis bootstrap**: create workspace root, `journal/`, segment 000001 with GENESIS, pre-created 000002; then `workspace.id` | executor / delegate (directories, `workspace.id`); executor (journal) | O A D X; no workspace root, or an empty one; no `workspace.id`; no destination history for the id (§18.2) | Lock held **before** any workspace byte. GENESIS is the first journal record; the directories it needs are created by the genesis delegate under an executor-local pre-journal plan, then GENESIS is written, then `workspace.id` is created under its own INTENT. | Directories exist with exact names; GENESIS committed; `workspace.id` bytes equal | P | A partial genesis (directories without a committed GENESIS) refuses everything except genesis `reconcile`, which records the observed partial state in a GENESIS record carrying `recovered_partial=` (§12.7) |
| EI-02 | Journal append | executor | O | W1–W5 (§8.4) | Read-back | N | §8.7 |
| EI-03 | Segment rotation / pre-creation | executor | O | SEGMENT-OPEN | Read-back; next segment empty | N | §8.7 |
| EI-04 | Directory create (guest, media, evidence-export, destination scope dirs) | executor / delegate | O A F X T | INTENT names path and nonce | Exists, empty | P | Exists → SETTLED; absent with finality → NO-EFFECT |
| EI-05 | **VM define** (WMI `DefineSystem` with `ElementName=<guest>`, `Notes=gateb:<history>:<nonce>`, config under `Guests/<guest>-<n32>/`) | executor / delegate | O A D X R T V(no VM with this tag) | INTENT with `nonce` | A VM whose Notes equals the tag (positive attribution §12.5); GUID and BIOS GUID observed → IDENTITY | J | §12.5; ambiguous resources preserved |
| EI-06 | VM configure: CPU, memory, firmware, Secure Boot, `AutomaticStartAction=Nothing`, `AutomaticStopAction=ShutDown`, **`CheckpointType=Disabled`**, integration services, posture | executor / delegate | O A D X T V(Off) | One INTENT per setting group | Settings read back equal | J | Re-observation; a different value → AMBIGUOUS |
| EI-07 | Disk create (system, evidence) at `Guests/<guest>-<n32>/<role>-<n32>.vhdx` | executor / delegate | O A D X R T | INTENT with path, nonce and maximum size | File exists; `DiskIdentifier` observed → IDENTITY | J | Path carries the nonce (§12.5) |
| EI-08 | Disk attach (controller, location) | executor / delegate | O A D X T V(Off) | INTENT names the disk identifier and controller slot | Attachment observed | J | Observation |
| EI-09 | Installation DVD attach | executor / delegate | O A D X T V(Off) | INTENT names the ISO digest (record `media=`) | Attached path and digest | J | Observation |
| EI-10 | Identity registration | executor | O A | IDENTITY record (after the observation) | — | N | — |
| EI-11 | Setup start | executor / delegate | O A D X R(saved-state reserve) T V(Off; no media other than the installation DVD) | INTENT | Running observed | J | §11.4 |
| EI-12 | **Setup stop** (G-17): a guest-initiated shutdown observed, or `Stop-VM` | executor (observe) / delegate (`Stop-VM` only if requested) | O A D X T | INTENT (stop), or `OBSERVED-STATE` for a guest-initiated Off | Off observed | J | §11.4 |
| EI-13 | Installation DVD detach | executor / delegate | O A D X T V(Off) | INTENT | Detached | J | Observation |
| EI-14 | **Launch registration** (LAUNCHED) | executor | O A F X; no open launch for the VM; attempts admissible (§13.3) | LAUNCHED record | — | N | — |
| EI-15 | Launch medium build (ISO at `Media/<launch>/GASPV.iso`, create-new) | executor / delegate | O A F X R T(no file) | INTENT names the content digest | ISO and content digests observed → MEDIUM-BUILT | P | File absent with finality → NO-EFFECT; present → content verified, else AMBIGUOUS |
| EI-16 | Launch medium attach (VM Off) | executor / delegate | O A D X T(ISO re-hash equals MEDIUM-BUILT) V(Off) | INTENT | Attached path; image digest → ATTACHED | J | §13.4 |
| EI-17 | **Epoch commit** (EPOCH-COMMITTED) | executor | O A D X; ATTACHED committed; epoch ≤ E_max | EPOCH-COMMITTED record | — | N | Possibly active from here (§13.4) |
| EI-18 | Activation medium build (`Media/<launch>/GASPA-<e>.iso`) | executor / delegate | O A F X R T | INTENT | MEDIUM-BUILT `kind=activation` | P | As EI-15 |
| EI-19 | Activation medium attach (VM Off) | executor / delegate | O A D X T V(Off) | INTENT | ACTIVATION-ATTACHED | J | §13.4 |
| EI-20 | Guest start (epoch) | executor / delegate | O A D X R T V(Off; both media; no snapshot; not Saved) | INTENT | Running → STARTED | J | §11.4 |
| EI-21 | Guest stop (epoch end): guest-initiated Off observed, or `Stop-VM` (graceful, then turn-off only if the owner's record permits) | executor / delegate | O A D X T | INTENT or OBSERVED-STATE | Off → EPOCH-ENDED | J | §11.4 |
| EI-22 | Cold restart for a `resume` epoch | EI-21 → EI-17 → EI-18 → EI-19 → EI-20 | as listed | each its own | each its own | — | each its own |
| EI-23 | Media detach (activation, then launch) | executor / delegate | O A D X T V(Off) | INTENT per drive | Detached → DETACHED | J | Observation |
| EI-24 | Read-only mount of the evidence disk (G-20) | executor / delegate | O A D X T V(Off; disk not attached to a running VM) | INTENT names the disk identifier and `-ReadOnly` | Mounted read-only; volume identity; drive letter recorded | J | Unmount slot required before close; a mounted-at-recovery disk is unmounted only under a new transition |
| EI-25 | Claim snapshot (read) | executor / delegate (`observe`) | O | — (read-only) | CLAIM-SNAPSHOT record (§13.5) | N | Repeatable |
| EI-26 | Unmount | executor / delegate | O A D X T | INTENT | Not mounted | J | Observation |
| EI-27 | Launch terminal | executor | O A; §13.4 terminal condition | LAUNCH-TERMINAL record | — | N | — |
| EI-28 | Export attempt directory create (`Exports/<label>/x<k>/`) | executor / delegate | O A F X R(2 × evidence plus temp) T | INTENT | Exists → EXPORT-OPEN | P | — |
| EI-29 | Export copy (read-only mount, then copy members, then sanitize) | executor / delegate | O A F X R T | INTENT per member batch (≤ 1 GiB) | Member digests → MEMBER-COPIED | P | A partial copy is retained as an adverse INCOMPLETE member (§15.4) |
| EI-30 | Manifest and custody manifest write | executor / delegate | O A F X | INTENT | Digests → EXPORT-SETTLED | P | — |
| EI-31 | **Preservation copy to the destination** (`<dest>/<history>/<scope>/…`, create-new) | executor / delegate | O A F X T(destination identity, §16.2) | INTENT per batch | Destination digests read back → PRESERVED-COPY | P | Partial → retained; recopy under a new INTENT to a new path |
| EI-32 | **Receipt write** (G-19) | executor / delegate | O A F X T | INTENT | Digest → RECEIPT-WRITTEN | P | — |
| EI-33 | **Plan write** (G-19) | executor / delegate | O A F X T | INTENT | Digest → PLAN-WRITTEN | P | — |
| EI-34 | Plan confirmation (operator types the digest prefix) | executor | O A | PLAN-CONFIRMED record (§17.4) | — | N | — |
| EI-35 | **Custody verification** at the destination | executor / delegate (`observe`) | O A F X | — (read-only) | CUSTODY-VERIFIED record (§16.3) | N | Repeatable; stale after 30 s for source removal |
| EI-36 | VM unregister (WMI `DestroySystem`); indirect: removal of the VM configuration files enumerated in the plan | executor / delegate | O A D X C T V(Off; no snapshot; not Saved; attachments exactly as planned) | INTENT | No VM with that GUID; planned disks present and unchanged; planned config files absent | J | §11.4 |
| EI-37 | Disk delete | executor / delegate | O A D X C T(size, identifier, not attached) | INTENT | Absent | P | — |
| EI-38 | Medium file delete | executor / delegate | O A F X C(if the medium bytes are custody members) T | INTENT | Absent | P | — |
| EI-39 | Local export tree delete (per file, then directory) | executor / delegate | O A D X C T | INTENT per file | Absent | P | — |
| EI-40 | Other file and empty directory deletes | executor / delegate | O A F X T | INTENT | Absent | P | — |
| EI-41 | Enrolment material local-copy delete | executor / delegate | O A D X C T | INTENT | Absent | P | — |
| EI-42 | **Scope closure**: SCOPE-CLOSED record, then the closure document create-new at the destination | executor / delegate | O A D X C(closure inputs) T | SCOPE-CLOSED record, then INTENT (document) | Document read back → CLOSURE-PRESERVED | N + P | §18.5 |
| EI-43 | Recovery records (RECOVERY-OPEN, FINALITY, OBSERVATION, RECONCILED, TRANSITION-RESOLVED, CORRECTION-*) | recovery executor | O A (recovery A) | records | — | N | §12 |
| EI-44 | Journal snapshot to the destination | executor / delegate | O A F X T | INTENT | Bytes equal → SNAPSHOT-VERIFIED | P | §8.9 |
| EI-45 | **Final handoff**: workspace FINAL-HANDOFF record, then a destination continuation segment with FINAL-CONTINUATION | executor / delegate | O A D X C | FINAL-HANDOFF | §19.3 | N + P | §19.5 |
| EI-46 | Shared-object retirement (`ISO/` media, `Enrolment/` local copies, projections) | executor / delegate | O A D X C T | INTENT (destination journal) | Absent | P | §19.5 |
| EI-47 | Workspace journal segment delete | executor / delegate | O A D X C(snapshot verified within 30 s) T | INTENT (destination journal) | Absent | P | §19.5 |
| EI-48 | `workspace.id` delete, then workspace root removal | executor / delegate | O A D X C T | INTENT (destination journal) | Absent | P | §19.5 |
| EI-49 | Final survivor write (`FINAL-CLOSEOUT.txt`, create-new at the destination) | executor / delegate | O A D X | INTENT (destination journal) | Read back → FINAL-SURVIVOR-WRITTEN | P | §19.5 |
| EI-50 | Projection writes (`vm-ids.<seq>.txt`, …) | executor / delegate | O | INTENT | Equality with the journal | P | §8.9 |
| EI-51 | Owner-channel read; inventory and free-space observation | executor / delegate (`observe`) | O | — | OWNER-OBSERVED, RESOURCE-OBSERVED | N | — |
| EG-01 | **Guest phase claim** (ADMISSION v3, create-new), epoch boot binding, register directory creation | guest guard | §13.5 G1–G9 | Claim | Read-back | G | §13.5 |
| EG-02 | Attempt directory and auxiliary logs | recorder (after the claim) | Claim held by this process | After EG-01 only | — | G | Covered by the claim |
| EG-03 | Freeze/unit changes (`FreezeCli`) | recorder (after the claim) | Claim held | After EG-01 only | Outcome records the freeze state | G | Phase INTERRUPTED if no outcome |
| EG-04 | Evidence member writes | recorder | Claim held; `requireInAttempt` | After EG-01 | — | G | — |
| EG-05 | Phase outcome / attempt STATUS | recorder (the claim owner only) | Same process identity as the claim | create-new | Read-back | G | — |

**Indirect and asynchronous consequences.**

- *VM define* writes configuration files under the nonce directory. The nonce directory therefore bounds them, and
  the plan enumerates them at retirement (§17.2).
- *Unregister* removes those configuration files. If any existed, it would also remove saved-state files (refused:
  Saved is never permitted) and checkpoint configuration (refused: checkpoints are disabled and observed absent).
- *Read-only mount* may assign a drive letter and trigger host volume services such as indexing or antivirus reads
  [EMP E-13: no write to the VHDX under `-ReadOnly`].
- *Host shutdown* causes a guest shutdown through `AutomaticStopAction=ShutDown`. The executor observes that as Off
  (OBSERVED-STATE); it is not an executor effect.
- *Host start* causes no VM start, because `AutomaticStartAction=Nothing` is re-observed before every start (EI-20 T)
  [EMP E-4].
- Any VM state change the executor did not initiate (Off → Running, Running → Saved, …) is journaled as
  `UNAUTHORIZED-STATE-CHANGE`. The launch becomes AMBIGUOUS (§13.4) and the transition stops initiating.

**Unsupported implicit effects refuse before commitment.** Planned and observed preconditions exclude every implicit
effect that is not enumerated: checkpoint creation, merge, saved-state creation or discard, and disk compaction or
expansion beyond the counted maximum. A precondition that does not hold means refusal, not observation afterwards.

### 11.2 Canonical effect commitment sequence

Every effect slot of every transition follows exactly this sequence:

| Step | Action | Failure → |
|---|---|---|
| C1 Ownership | Executor lock held; this transition open; the slot is in the TPLAN and has no prior record | refuse the slot |
| C2 Exact authority | Recompute A field by field (§10.1). Derived fields used by the slot are bound (§10.2). | VERIFICATION-FAILED → stop |
| C3 Target and resource observation | `observe` delegate: target identity and state (T, V); for storage-increasing kinds, resources (R, §11.6); for source removal, custody (C, §16.3). Recorded as OBSERVATION. | refuse the slot → stop |
| C4 Freshness | F1, or F2 for designated slots (refreshing the owner observation now); F4 expiry margin; clock-anomaly check | stop |
| C5 Durable intent | INTENT record: slot, try, kind, target, expected post-state, `delegate=sha256(k)`, `initiate_before = utc(now) + 30 s`, executor identity, A digest, the OBSERVATION seqs used. W1–W5. | journal failure → stop; nothing initiated |
| C6 (none) | — | — |
| C7 Final initiation eligibility | Immediately before spawning, re-check without new external observations: C1; monotonic age of the C3 observation ≤ 30 s; F1/F2 still hold on the monotonic clock; F4; no OWNER-STATE or VERIFICATION-FAILED since C5 | **C7b: write `ABANDONED` (slot, try, reason) and do not spawn.** ABANDONED is a durable statement by the only process able to spawn the delegate, made before any spawn, so it establishes non-initiation. |
| C8 Initiation | Spawn the delegate with `k` (§9.3). The delegate re-checks the deadline and the intent, then initiates once. Its `initiated` observation (pid, start time, job id if any) is journaled as INITIATED. | delegate refusal → executor journals `NOT-INITIATED` (delegate-reported, with its process identity, which has exited) |
| C9 Outcome observation | Delegate `post` / `job` observations, plus an independent `observe` delegate where the kind requires it | — |
| C10 Durable settlement | `SETTLED` (expected post-state, attributable) or `NO-EFFECT` (pre-state unchanged **and** finality established: delegate exited and, for class J, job terminal) | otherwise `OUTSTANDING` (F6) |

**Intent versus initiation.** An INTENT authorizes initiation only within its own `initiate_before` window and only
while C7 holds. A durable intent is never authority to initiate later, after the authority or resource conditions
have changed. An authorized effect (INTENT) is distinguished from an initiated one (INITIATED) and from a settled one
(SETTLED or NO-EFFECT). When the executor dies between C5 and C8, recovery treats the slot as possibly initiated
(§8.5) and classifies it only with finality (§12.3).

### 11.3 Transition plan (TPLAN): the exact permitted effect population

At TRANSITION-OPEN the executor computes the **TPLAN**, a canonical list of slots `<n>|<kind>|<target or derivation
rule>|<expected post-state>`. Its digest is the `tplan` field of A.

| Transition | TPLAN source |
|---|---|
| Provisioning | Deterministic from the record's guest specification |
| Launch | Template slots for registration, media, epochs (≤ E_max), stop, detach, mount, snapshot, unmount, terminal |
| Export | Directory, member batches derived from the population, manifests |
| Preservation | Copy batches, receipt, plan |
| Retirement, provision retirement, final closeout | **Exactly the owner-approved plan** (`plan` field of A). The TPLAN must equal the plan's effect lines. |
| Recovery | Only `observe` slots and journal records |

An INTENT whose slot is not in the TPLAN is impossible: C1 refuses it. Retries (`try+1`) occur only in a new
transition whose TPLAN includes the slot again.

### 11.4 Outstanding external tasks and finality [PROP; EMP E-3]

| Event | Meaning | Is it finality? |
|---|---|---|
| Caller (delegate) termination | The delegate process no longer exists: `(pid, creation time)` absent | **Yes for class P.** The effect ran synchronously inside the delegate, so nothing remains to act. **No for class J.** |
| Command return | A cmdlet or WMI call returned. Under VMMS, the job may still be running. | No |
| External task completion | `Msvm_ConcreteJob.JobState ∈ {Completed}` for the recorded job | Yes (job terminal) |
| External task failure | `JobState ∈ {Exception, Killed, Terminated}` | Yes (job terminal). The outcome still requires observation. |
| External task cancellation | A cancel request (`RequestStateChange` to Terminate) | **No** until the job is observed terminal |
| Affirmative inability to act further | **Either** the job is observed terminal, **or** the host boot epoch (`Win32_OperatingSystem.LastBootUpTime`) is later than the INTENT and no delegate with the transition marker exists [EMP E-3: VMMS jobs do not survive a host reboot] | Yes |

**Finality rule.** A slot of class J is final only when its recorded job is observed terminal, or when no job id was
recorded and the host boot epoch has changed since the INTENT. The second case covers a delegate that died before
reporting the job id. A slot of class P is final when its delegate process is absent. Without finality, the slot
stays **OUTSTANDING**, an unchanged observation is not interpreted, and every conflicting mutation is refused. The
operator may restart the host to obtain boot-epoch finality: a deliberate, conservative and observable action.

**An unchanged resource is never proof of non-effect without finality** [DIR from SD-IR-02; FACT G-22].

### 11.5 Effects through other channels

Anything that changes Gate B resources outside an executor effect is either an indirect consequence enumerated in
§11.1 or a trusted-operator violation (§6.3). Examples: Hyper-V Manager, `Start-VM` typed by hand, host shutdown, the
guest's own power actions.

The executor's observations detect unexpected VM state changes, unattributed VMs, disks or files, and missing
attributed resources. It journals each one (`UNAUTHORIZED-STATE-CHANGE`, `UNATTRIBUTED-RESOURCE`,
`MISSING-RESOURCE`) and stops initiating. Only `reconcile` can follow.

### 11.6 Resource commitment [PROP]

**Fresh observation before every storage-increasing or potentially storage-increasing effect** (R, at C3, at most 30 s
before initiation under C7):
- Gate B inventory (`Get-GateBInventory`, every Gate B object counted at its maximum: dynamic disks at capacity
  minus allocation, as today [FACT]);
- free space on the workspace volume;
- the effective limits.

The kinds are EI-01, EI-04, EI-05, EI-07, EI-11, EI-15, EI-18, EI-20, EI-24, EI-28, EI-29, EI-30, EI-31 and EI-44.

Admission requires all of the following [REQ R-2]:
1. `counted + worst_case(effect) + accumulated + headroom ≤ ceiling`;
2. `free_after = free_now − worst_case(effect) ≥ floor`;
3. one active guest.

| Term | Content |
|---|---|
| `worst_case(effect)` | VM define: configuration ≤ 64 MiB. Disk create: its maximum size. Start: RAM-sized saved-state reserve plus static memory (existing rule, `GateBVm.psm1:158`). Medium build: the ISO size bound ×2 (temporary plus final). Export copy: 2 × evidence-disk allocation plus 256 MiB temporary. Preservation copy: destination only (the workspace is unaffected). Mount: 0 B, with a 64 MiB allowance for volume metadata [EMP E-13]. |
| `accumulated` | Actual sizes of every retained Gate B object not already in the inventory: launch and activation media, every export attempt including INCOMPLETE ones, temporary or partial files named by unsettled or NO-EFFECT slots, journal segments, projections, local receipts and plans |
| Cumulative bounds | Per scope at most **L_max = 16 launches** and **X_max = 3 export attempts** per guest. Journal segments are counted at actual size plus 64 MiB growth allowance per open scope. A new launch or export attempt beyond these bounds refuses before commitment (§27.4). |
| Temporary or promoted overlap | No promotion by rename is used. Copies are written directly to their final create-new paths, and a partial file is an adverse member (§15.4), so no separate temporary-plus-final overlap exists beyond the counted ×2 for media builds. |
| Merge transients and disk expansion | None in the checkpoint-free minimum, because checkpoints are disabled and refused [DIR AB]. Dynamic expansion is already counted at maximum. |
| Interrupted operations | Partial objects stay counted in `accumulated` until retired |
| Destructive effects | Free space; they need no R. Each still observes its target (T) and custody (C). |

**No reservation is claimed.** The executor lock excludes other Gate B transitions only. It does not reserve storage
and does not exclude unrelated host activity.

**Trusted-operator quiescence boundary [REQ, stated precisely].** During a transition the operator starts no non-Gate
B workload that writes to the workspace volume. The design does not enforce this. It is bounded by the 30-second
observation-to-initiation window and by fail-closed handling:
- a storage-increasing effect that fails for lack of space settles as NO-EFFECT, or becomes OUTSTANDING (then
  reconciled);
- the next observation refuses.

**Refusal.** If any term cannot be established (unreadable volume, inventory refusal, unknown object), the effect is
refused.

---

## 12. Recovery under fresh authority, provision attribution and provision retirement (SD-IR-02; D4-46AC) [PROP]

### 12.1 Detection

Every executor, after taking the lock and before anything else, validates the journal (§8.4, §8.7) and refuses
everything except `reconcile` if any of these holds:
- an open transition exists;
- an open RECOVERY-OPEN exists;
- an OUTSTANDING slot exists;
- the tail is torn;
- the host boot epoch changed since the last committed record while any slot was unsettled.

### 12.2 Recovery authority

The recovery authority is a distinct owner-approved record:
- `operations=reconcile` only, in the stage of the original transition;
- `recovers=<transition id>|<chain of its TRANSITION-OPEN>`;
- a fresh `history_head` pin;
- its own `valid_until`.

It **references** the original immutable transition. It **does not reactivate** the original's authority: the
original A is never re-admitted, and its expired or withdrawn validity is irrelevant. The recovery transition has its
own A, whose `recovers=` field binds the original by chain. Knowing the transition id alone is not enough.

### 12.3 Recovery phases

| Phase | Purpose | What it may do |
|---|---|---|
| R1 Acquire | Executor lock (which establishes that no live executor holds it), journal validation, `RECOVERY-OPEN recovers=<chain>`. If an open RECOVERY-OPEN for the same original already exists, §12.4 applies. | Journal records only |
| R2 Finality | One `FINALITY` record covering the original: executor absent (implied by the lock, plus its `(pid, start)` observed absent); no live process with `--gateb-delegate <history>/<transition>/`; per class-J slot, the job terminal or boot-epoch finality (§11.4). If finality is not established for any slot, the recovery journals `FINALITY-PENDING` and ends with `RECOVERY-SUSPENDED`. The original stays open, and nothing else may run. | Read-only `observe` delegates |
| R3 Observation | Per unsettled slot: an `observe` delegate captures the target's state and attribution tags → OBSERVATION | **Read-only** |
| R4 Classification | Per slot `RECONCILED class=<SETTLED-OK|NO-EFFECT|AMBIGUOUS>`. SETTLED-OK requires the expected post-state, positively attributed to this slot (§12.5). NO-EFFECT requires finality and the pre-state unchanged. Anything else is AMBIGUOUS. A slot with ABANDONED or NOT-INITIATED is already settled. | Journal records only |
| R5 Resolution | `TRANSITION-RESOLVED` for the original: counts per class plus a `remainder` list of the TPLAN slots not SETTLED-OK; then `RECOVERY-CLOSED` | Journal records only |
| R6 Correction (if needed) | CORRECTION-PROPOSED (§8.10) | Journal records only |

What recovery separates:
- **Read-only observation**: R2 and R3 only.
- **Durable recovery recording**: journal records R1–R6 only.
- **New mutation**: **never inside a recovery transition.** Mutations need an ordinary transition under an ordinary
  authority whose record names `after=<TRANSITION-RESOLVED chain>` and whose TPLAN is the remainder, or an
  owner-approved new plan for it.
- **Retirement**: ordinary `cleanup` or `retire-provision` with an owner-approved plan.
- **Remainder-plan authorization**: the new ordinary authority (owner-approved) binds the remainder exactly.

AMBIGUOUS slots are never retried automatically. They need an owner-approved plan that names each one and its decided
handling. The default is to preserve.

**Preservation.** The original TRANSITION-OPEN, every INTENT, INITIATED, OUTSTANDING and settlement record, and every
prior recovery record stay in place. Nothing is rewritten.

### 12.4 Recovery of an interrupted recovery; contenders

| Case | Handling |
|---|---|
| **Two recovery contenders** | The executor lock admits one. The second refuses at `tryLock`. If the first finishes, the second finds RECOVERY-CLOSED and has nothing to do: its authority's `recovers=` names a resolved transition, so it refuses. |
| **An interrupted recovery** | An open RECOVERY-OPEN without RECOVERY-CLOSED or RECOVERY-SUSPENDED is itself an open transition. A new recovery authority must name the **original** transition, and its R1 also names the earlier RECOVERY-OPEN chain (`supersedes_recovery=`). R2 establishes finality for the earlier recovery executor and its `observe` delegates too. |
| **Stale transition id reuse** | Transition ids are random UUIDv4, and the binding is the TRANSITION-OPEN chain. A reused id with a different chain refuses. |

### 12.5 Positive provision attribution [PROP; EMP E-9]

| Mechanism | Positive? | Immutable? | Assessment |
|---|---|---|---|
| (a) Name, path and creation time after the intent (Revision 1) | No | No | **Rejected** [DIR AC]: lookalikes, reused names and delayed creation defeat it |
| (b) Identity appended after creation (Revision 1 R4) | Only if the append happens | — | Insufficient: a crash between creation and append loses it |
| (c) Pre-assigned VM GUID | — | — | Not available through the supported Hyper-V creation interface [EMP; not relied on] |
| (d) **Creation tag**: VM `Notes` = `gateb:<history>:<nonce>`, set in the same WMI `DefineSystem` call that creates the VM | **Yes**: an unguessable 256-bit nonce recorded in the INTENT before creation | Set atomically with creation [EMP E-9] | **Recommended** for VMs |
| (e) **Nonce-bearing location**: every file and directory a provisioning slot creates lives under `Guests/<guest>-<n32>/` (`n32` = the first 32 hex characters of the slot nonce) at a path recorded in the INTENT | **Yes**: no other actor creates files at a path containing the nonce | The path is fixed at creation | **Recommended** for disks, configuration and directories |

**Attribution rule.** A resource is attributed to a slot if and only if:
- for a VM: its Notes equal the slot's tag exactly, **and** its configuration path lies under the slot's nonce
  directory;
- for a file or directory: its path equals the INTENT's nonce-bearing target exactly.

Names and creation times are recorded for audit only and never used for attribution. If the WMI tag is not
observed on a created VM [EMP E-9 not established], the VM is AMBIGUOUS and preserved.

| Case | Handling |
|---|---|
| Interrupted creation | INTENT, no settlement. Recovery needs finality (class J). Then, if a VM with the tag exists → SETTLED-OK with its GUID (IDENTITY written by the recovery as RECONCILED identity); if none exists → NO-EFFECT. |
| Creation before identity append | As above. Identity follows from the tag, not from timing. |
| Identity append before later settlement (IDENTITY committed, configuration slots unsettled) | Each later slot is classified separately. Identity stands. |
| Unrelated lookalike (same name, path or time; no tag) | Not attributed. `UNATTRIBUTED-RESOURCE`. **Preserved**, never in any plan. |
| Reused name | Irrelevant: attribution uses the tag and nonce |
| Delayed creation (the job completes after the observation) | Prevented by the finality rule: no classification before the job is terminal or the boot epoch changes |
| Two simultaneous recovery contenders | Executor lock (§12.4) |

### 12.6 Provision-only retirement authority [PROP, DIR D4-46AC]

| Aspect | Contract |
|---|---|
| Authority | A separate provision-stage record with `operations=retire-provision` **only**, `schedule=none-provision`, the scope, a fresh `history_head` pin and `plan=<sha256>` of an owner-approved provision-retirement plan. It admits nothing else. |
| Applicability | A scope whose journal shows **no** RECORD-STAGE-ADMITTED, LAUNCHED, EPOCH-COMMITTED, EXPORT-OPEN or receipt record. Every provisioning transition of the scope is CLOSED, STOPPED or RESOLVED, with no OUTSTANDING slot. |
| Population | Only positively attributed resources (§12.5): the tagged VM (unregister plus its enumerated configuration files), the disks and files under the scope's nonce directories, the installation DVD detach, and those directories. Unattributed or AMBIGUOUS resources are **excluded and preserved**, and their presence blocks the abandoned-scope closure (§18.5) until a separately owner-authorized resolution. |
| Execution | The ordinary destructive sequence (§11.2, §17.4): TPLAN equals the plan; designated reconfirmation; T before each effect. No custody check (C) is needed, because no evidence population exists. A setup boot may have written the evidence disk, but no recorder can have run without launch media (§13). |
| Result | `PROVISION-RETIRED`, then `SCOPE-CLOSED kind=abandoned` (§18.5). The guest name may be reused by a later scope with a new nonce, new GUID and new tag. |
| Prerequisite [DIR AC] | The provision-only retirement authority must be implemented, and independently reviewed, before any live admission-only (Model A) authority is used. |

### 12.7 Genesis recovery

A partial genesis is a workspace root or `journal/` directory with no committed GENESIS record.
- It refuses every transition except genesis `reconcile`, under a genesis-shaped recovery authority.
- That recovery opens a new segment. Its GENESIS record carries `recovered_partial=<observed listing digest>` and
  leaves the partial bytes untouched.
- If `workspace.id` exists without a committed GENESIS, the history is AMBIGUOUS. The recovery records it, and the
  owner decides.

---

## 13. Launch, activation and guest phase ownership (SD-IR-01) [PROP]

### 13.1 Activation alternatives compared (DIR D4-46Y)

| Criterion | **Alternative A: separately authenticated activation after durable attachment settlement** | Alternative B: start is the activation boundary |
|---|---|---|
| Mechanism | A launch medium (M_L) carries the authority, the schedule, the enrolment receipt and LAUNCHED. LAUNCHED commits to per-epoch secret digests c_e. An activation medium M_A(e) is built only after ATTACHED and EPOCH-COMMITTED are durable. It carries those exact frames and the secret s_e. The guest requires both media, and H(s_e) = c_e. | The host attaches M_L while the VM is Off, durably settles ATTACHED, then starts the VM. The guest treats "I booted with M_L attached" as activation. |
| Required trusted components | Launch supervisor (executor), with the secret held in memory only; guest guard; Java Canon | Host executor; **every host path that can start or resume the VM**: the Hyper-V Manager UI, `Start-VM`, `AutomaticStartAction`, the VMMS recovery start, a cluster or replica (if any), WMI |
| Guest-observable facts | Both media's bytes; H(s_e) = c_e; the frames name LAUNCHED and ATTACHED by chain; the epoch window; its own machine digest, SMBIOS UUID, boot id and uptime | The M_L bytes only. **No guest-observable fact distinguishes "attached and settled, then started" from "attached, settlement lost, started by another path".** |
| Host-observable facts | Journal: LAUNCHED → MEDIUM-BUILT → ATTACHED → EPOCH-COMMITTED → activation MEDIUM-BUILT → ACTIVATION-ATTACHED → STARTED | Journal plus observed VM state |
| Causal ordering | The guest can hold s_e only if the supervisor wrote it after EPOCH-COMMITTED was durable (W5). EPOCH-COMMITTED requires ATTACHED to be committed. The ordering is **cryptographically witnessed to the guest.** | Ordering is enforced only by host procedure, and is **not** witnessed to the guest |
| Activation authenticity | The preimage s_e (256-bit, CSPRNG) is unforgeable without the supervisor's memory. Frame bytes are bound by their own chain digests and by the digests the frames name. | Only by the absence of other start paths |
| Replay prevention | Per (launch, epoch, boot id) create-new claim in the guest register. Per-VM launch sequence. `not_after`. A reattached old M_A is refused for a claimed epoch, for an older launch sequence and after expiry. | Same register possible, but a premature boot creates a valid-looking first claim |
| Revocation and expiry | Bounded by `not_after` (wall clock with skew margin) **and** by guest uptime ≤ T_epoch (§13.6). There is no host-to-guest revocation channel; exposure is bounded instead (DIR Z). | Same bound, plus the host would need to stop the VM on withdrawal, which is itself a new effect after withdrawal (conflicts with DIR Z) |
| Host interruption | Supervisor death before EPOCH-COMMITTED loses s_e, so **no activation for that epoch can ever exist**. Recovery classifies the launch UNACTIVATED. | A death after attach but before settlement leaves a bootable VM whose boot looks activated |
| Guest interruption | Reboot changes the boot id, and the guest refuses the epoch. Recovery is a new epoch after a cold stop. | Same |
| Required host boot controls | None for authenticity. `AutomaticStartAction=Nothing` is re-observed before every start for resource reasons only (§11.1). | **All** premature start paths must be excluded and the exclusion observed. The operator UI and VMMS cannot be technically excluded inside the trusted-operator model; they would need a host lockdown outside the accepted architecture. |
| Empirical evidence | E-8 (guest clock and uptime), E-10 (ISO determinism is not required, because digests are observed), E-14 (guest boot identity), E-15 (SMBIOS UUID representation) | E-4 plus the exhaustive start-path exclusion, which **cannot be established by observation** (absence of a path is not observable) |
| Complexity | Moderate: one additional ISO per epoch (≤ 1 MiB) and one additional DVD drive | Lower in mechanics, but requires host lockdown |
| Security and operational consequences | Fail-closed: any break causes refusal and a new launch. One more DVD slot. | Fail-open under a trusted-operator mistake. |

A third alternative was considered and rejected: the host writes an activation file to the evidence disk while the VM
is Off. It writes into the evidence source (Revision 1 SD-DEC-03 (c), already rejected), and a guest still cannot
distinguish a write made before settlement from one made after.

**Recommendation [PROP; owner decision RD-01]: Alternative A.** It is the only alternative in which the guest can
itself establish that the required host settlement occurred. It does not depend on start-path exclusions that the
design cannot enforce. No assumption is borrowed from B: start is **not** treated as activation anywhere.

### 13.2 Media

| Medium | Volume label | Built | Content (catalog §20.7) | Size bound |
|---|---|---|---|---|
| Launch medium M_L | `GASPV` (existing guest channel label, preserved) | After LAUNCHED is committed; before attach | `MEDIUM.txt` (`medium_format=3`, `kind=launch`), exact authority record bytes, exact schedule bytes, exact enrolment receipt bytes, exact LAUNCHED line bytes | 16 MiB |
| Activation medium M_A(e) | `GASPA` | After EPOCH-COMMITTED(e) is committed (W5) | `ACTIVATION.txt` (`medium_format=3`, `kind=activation`), the exact ATTACHED line bytes, the exact EPOCH-COMMITTED(e) line bytes, `s_e` (hex) | 1 MiB |

Both are built by a delegate under the executor's INTENT, as create-new ISO files at `Media/<launch>/`. Their digests are
observed and bound by MEDIUM-BUILT before attach (§10.2). They are attached read-only to two fixed DVD locations,
`IDE 1:0` / `SCSI 0:62` for M_L and `SCSI 0:63` for M_A (illustrative). The exact locations are fixed by the
procedure and bound by `procedure_sha256`.

### 13.3 Attachment before settlement: resolution of the IR-01 sequence

| Step | Revision 1 outcome | Revision 2 outcome |
|---|---|---|
| 1. Host commits LAUNCHED | — | LAUNCHED committed: launch id, per-VM `launch_seq`, attempts, `c_1..c_Emax`. The secrets exist only in supervisor memory. |
| 2. Host builds the medium | M_L built | M_L built; MEDIUM-BUILT committed |
| 3. Physical attachment succeeds | Attached | M_L attached (VM Off) |
| 4. Host fails before durable ATTACHED settlement | Guest could boot later with valid-looking bytes | The supervisor dies and **s_1..s_Emax are lost**. EPOCH-COMMITTED was never written, so no M_A can ever be built. |
| 5. Guest obtains access to M_L (any start path) | **Activated (defect)** | The guest guard finds no M_A, or an M_A whose s_e does not hash to c_e, and **refuses every evidence-producing and operational effect**. Possessing M_L bytes is not activation. |
| Recovery | — | The `reconcile` transition observes the attachment (with finality) and classifies the launch **UNACTIVATED**. A new ordinary transition detaches M_L. Every registered attempt is **UNRESOLVED-NOT-ACTIVATED** and carried into the population (§15). A new launch registers new attempts. |

### 13.4 Launch lifecycle

Launch states are derived from journal records. No state is stored outside the journal.

| State | Distinct fact | Authoritative record (journal unless stated) | Consumable? |
|---|---|---|---|
| L0 REGISTERED | Attempts and epoch commitments fixed | LAUNCHED | No |
| L1 MEDIUM-BUILT | M_L content and ISO digests bound | MEDIUM-BUILT `kind=launch` | No |
| L2 ATTACHED-UNSETTLED | An attach INTENT without settlement | INTENT (EI-16) | No; possibly attached |
| L3 ATTACHMENT-SETTLED | M_L attached, the image digest observed equal | ATTACHED | No |
| L4 EPOCH-COMMITTED(e) | Epoch e may be activated until `not_after_e` | EPOCH-COMMITTED | — |
| L5 ACTIVATABLE(e) | M_A(e) attached | MEDIUM-BUILT `kind=activation`; ACTIVATION-ATTACHED | **Yes**: the launch is consumable in epoch e only in L5, L6 or L7, and only until `not_after_e` |
| L6 RUNNING(e) | Start settled | STARTED | Yes (guest-side, within the window) |
| L7 STOPPING(e) | A stop INTENT, or a guest shutdown pending | INTENT (EI-21) | Yes until Off |
| L8 STOPPED(e) | Off observed | EPOCH-ENDED | No. The next epoch requires L4(e+1). |
| L9 TERMINAL | VM Off; the claim set snapshotted read-only; both media detached; no INTENT unsettled | CLAIM-SNAPSHOT, DETACHED ×2, LAUNCH-TERMINAL | No, ever |
| L10 INTERRUPTED | The supervisor died with the launch open | TRANSITION-OPEN without close; RECOVERY → TRANSITION-RESOLVED | No new epoch (secrets lost). Recovery leads to L9 through an ordinary close-launch transition, or L11. |
| L11 AMBIGUOUS | An unauthorized state change, unattributed media or the claim register inconsistent with the snapshot | UNAUTHORIZED-STATE-CHANGE / RECONCILED `AMBIGUOUS` | No. The owner decides; preserve. |
| L12 RETIRED | Media files deleted after preservation of their digests and bytes | Retirement SETTLED for the medium slots | No |

**Launch terminal condition [PROP].** LAUNCH-TERMINAL may be written only when all of the following hold:
- the VM is observed Off;
- no epoch is in L5 to L7;
- a CLAIM-SNAPSHOT taken from a read-only mount (EI-24, EI-25) after the last Off is committed;
- both media are detached and settled;
- the launch has no unsettled INTENT.

A launch is **not** terminal merely because all registered attempts have outcomes: an unexpired epoch could still be
activated by a reattachment. A launch whose attempts are all complete but whose media remain attached stays
non-terminal, and blocks the next launch for the VM.

**One open launch per VM.** LAUNCHED requires that every earlier launch for the VM is TERMINAL, AMBIGUOUS-resolved
or RETIRED. `launch_seq` is the previous value plus 1.

### 13.5 Guest admission, claims and phase ownership (G-23, G-24)

**Guest claim register.** It lives at `<evidence volume>/gateb-claims/`. Entries are created create-new only, and
none is ever rewritten. Kinds:

| Entry | Content (§20.6) | Purpose |
|---|---|---|
| `E-<launch_seq>-<e>.claim` | launch id and chain, epoch, `s_e` digest, boot id, guest UTC at claim, uptime | Binds the epoch to exactly one guest boot |
| `P-<launch_seq>-<e>-<case>-<attempt>-<phase>.claim` | The above, plus phase, operation, process identity (pid and start time), predecessor phase outcome digest | Exclusive phase ownership |
| `<attempt dir>/OUTCOME-<phase>.txt` | Outcome enumeration and claim digest | Written by the claiming process only |
| `<attempt dir>/STATUS` | Attempt status (existing, now v3) | Written by the claim owner of the last phase |

**Guest guard checks.** Each check runs in order, at every recorder entry, before any other guest effect. A failure
is a refusal with **no write**.

| Check | Rule |
|---|---|
| G1 Lock | Acquire the guest OS lock `FileChannel.tryLock()` on `<evidence volume>/gateb-claims/.lock`. Held until the phase's OUTCOME is written or the process exits. |
| G2 Media | Exactly one GASPV and one GASPA medium are present. Both parse under `medium_format=3`. |
| G3 Authority | Record, schedule and receipt digests on M_L equal the values named in LAUNCHED. The existing guest-side admission (`PersistentGuard` guest evaluation, executable binding, stage `record`) passes. |
| G4 Enrolment | SHA-256(receipt) = record `receipt`. The receipt's machine digest equals the observed machine digest (`MachineDigestMain` logic). The receipt's SMBIOS UUID equals the observed SMBIOS UUID [EMP E-15]. |
| G5 Activation | H(s_e) = c_e from LAUNCHED. EPOCH-COMMITTED names the LAUNCHED and ATTACHED chains on the media. Each frame's chain verifies over its body. |
| G6 Freshness | Guest UTC ≤ `not_after_e` + δ (proposed δ = 300 s), **and** guest uptime ≤ T_epoch (proposed 1,800 s), **and** guest UTC ≥ epoch `committed_at` − δ (§13.6) |
| G7 Register | For the epoch claim: no `E-<seq>-<e>` claim exists, or the one that exists names this boot id. No claim for a higher `launch_seq` exists. No claim for the same `launch_seq` and a higher epoch exists. Every phase claim of an earlier epoch of this launch carries an OUTCOME or is treated as INTERRUPTED. |
| G8 Phase | The requested (case, attempt, phase) is listed in LAUNCHED for epoch e's operation (`record` for e = 1, `resume` for e > 1, §13.4). The phase's operation equals the epoch operation. The predecessor phase in the schedule's order (`EvidenceSchedule` rules :447–477) has OUTCOME `success`, except for the first phase of the attempt. No claim exists for this phase in any launch. |
| G9 Claim | Create-new `P-…claim` with process identity; `force`; read back. Only then may the recorder create the attempt directory, logs or members, or perform freeze/unit effects. |

**Ownership.** Only the claiming process (same pid and start time) may write that phase's OUTCOME. A phase claim
without an OUTCOME is **INTERRUPTED** when any of these holds:
- a later guard sees that the claiming process is gone;
- a later epoch exists;
- the launch is TERMINAL.

An interrupted phase is never re-claimed. A retry is a new attempt in a new launch. A freeze/unit effect started
under an INTERRUPTED claim is recorded as **unknown** in the population (§15.2).

### 13.6 Guest authority freshness [PROP; DIR D4-46Z]

The guest is offline from the owner channel. It is **not** described as continuously verified. Its authorization is
bounded:

- `not_after_e = min(valid_until, committed_at_e + T_epoch)`. Proposed T_epoch = 1,800 s.
- Wall-clock bound: guest UTC ≤ `not_after_e` + δ. This depends on Hyper-V time synchronization [EMP E-8].
- Uptime bound: guest uptime ≤ T_epoch, using `CLOCK_BOOTTIME` or `GetTickCount64`. This is independent of the
  guest's wall clock. The start follows `committed_at_e` by at most the activation build, attach and start durations
  plus Δi each (≤ 300 + 120 + 600 + 90 s, i.e. 1,110 s). The uptime bound therefore gives a real-time bound of
  `committed_at_e + 1,110 s + T_epoch` without trusting the guest clock.
- A reboot resets uptime but changes the boot id. G7 then refuses the epoch, because it is already claimed by another
  boot.
- If the guest reboots **before** its first claim, the uptime bound restarts. The wall-clock bound still applies, so
  the exposure is ≤ `not_after_e` + δ, subject to E-8. This residual is stated, not hidden.

| Event | Host behaviour | Guest behaviour | Bound |
|---|---|---|---|
| Owner withdrawal or replacement | The executor stops initiating (F3). It does not stop the VM, because a stop would be a new effect after withdrawal. It observes the VM until Off or until `not_after_e` + δ. | No knowledge; continues until the bound | ≤ T_epoch + 1,110 s (uptime) and ≤ `not_after_e` + δ (wall) |
| Authority expiry (`valid_until`) | As above | `not_after_e` ≤ `valid_until`, so the guest refuses new phase claims at expiry + δ | δ |
| Activation retirement (launch terminal) | Media detached | The guest has no media, so it refuses | Immediate on detach |
| Observed Running after `not_after_e` + δ + 600 s | Journal `EPOCH-OVERRUN`. The launch becomes AMBIGUOUS. The stop is performed only under a **new** authority (recovery → ordinary), never under the withdrawn one. | Guest claims after `not_after_e` are impossible if E-8 holds | — |

A phase in progress when the bound passes may finish its current writes. The guard is checked at claim time only,
and claim granularity is per phase. **No new phase may be claimed after the bound.** This mirrors the host rule that
in-flight effects are observed to settlement and no new effect begins.

### 13.7 Replay, restart and phase cases (commission DR-01 §7.4)

| Case | Result | Mechanism |
|---|---|---|
| Coherent stale medium (an old M_L and M_A reattached) | Refused | G6 (`not_after` passed); G7 (epoch already claimed, or a higher `launch_seq` claimed) |
| Closed launch with an unconsumed attempt | Refused; the attempt is UNRESOLVED-NOT-CLAIMED | TERMINAL means the media are detached; a reattach is refused by G6/G7; the population lists the attempt (§15.2) |
| Reattached medium (same epoch, same boot) | Allowed only within the window and the same boot; this is the same activation | G7 accepts the same boot id. Host-side, an attach without an INTENT is UNAUTHORIZED-STATE-CHANGE, so the launch becomes AMBIGUOUS. |
| Replaced authority generation | New launches use the new record. An old launch's epochs stay bounded by their `not_after`. The host refuses new epochs: A recomputation fails because the record changed. | §10.1; F3 |
| Guest restart (`Restart-VM`) | Not an effect in the inventory. Refused as a host operation: the RestartVm effect is retired, and only cold restarts are permitted (EI-22). | §11.1 |
| Guest reboot (guest-initiated) | The epoch is refused for the new boot (G7). Any phase claimed in the old boot is INTERRUPTED. Continuing needs a cold stop and a new epoch. | G7 |
| Restored guest (evidence disk rolled back) | The host compares the register at each CLAIM-SNAPSHOT and before each new launch (EI-14 T) with the last committed snapshot. A missing claim means **REGISTER-ROLLBACK**: refuse and preserve. | Journal snapshot plus host comparison |
| Saved state | Unexpected Saved refuses every effect except observation [DIR AB]. Saved-state resume is prohibited. Discard is deferred (§27.7). The launch becomes AMBIGUOUS until owner-decided. | V precondition |
| Direct recorder invocation (no media or setup boot) | Refused at G2 | — |
| Direct phase invocation (skipping a predecessor) | Refused at G8 | — |
| Duplicate invocation (same phase) | Refused at G8 (a claim exists) or G1 (lock held) | — |
| Concurrent phase claims (two phases or attempts at once) | The second blocks at G1. After the first releases, the second is checked against G8. Different-attempt concurrency is serialized by the lock. | G1 |
| Cross-launch phase splicing (phase 1 under launch U1, phase 2 under U2) | Refused: a phase's predecessor must have an OUTCOME under the **same launch**. LAUNCHED of U2 cannot list an attempt that U1 listed (host registration refuses an already registered attempt). | G8; LAUNCHED uniqueness |
| Missing or unsuccessful predecessor phase | Refused (G8). The attempt's later phases are UNRESOLVED-PREDECESSOR-FAILED. | G8 |
| Interruption after the claim but before the first output | Claim without OUTCOME → INTERRUPTED. Freeze state unknown. The population records it (§15.2). | G9 ordering |

---

## 14. Enrolment and receipt binding (SD-IR-07, DIR D4-46AD) [PROP; trust models REQ]

### 14.1 Trust models (preserved from D4-46F) [REQ]

- **Model A.** Owner-operated, admission-only operation under demonstrated exclusive owner custody.
- **Model B.** Required before evidence-bearing recording and before independently approved retention, unless the
  owner adopts an equivalent independently established custody model.
- **Model C.** Deferred.

Model A may establish: genesis, provision-stage admission and provisioning effects, setup boots, the witnessed
enrolment observation, and provision retirement (§12.6, which is a prerequisite under DIR AC). Model A cannot
establish recording, export, retention or closure of an evidence-bearing scope. Model A results never substitute for
Model B requirements. This is enforced by the stage split: provision-stage A carries `schedule=none-provision`.

### 14.2 Noncircular witnessed enrolment (retained from Revision 1)

1. **Independent observation.** The guest is under a provision-stage authority that grants no recording. With a
   witness present, the operator runs the read-only `MachineDigestMain` in the guest during a setup boot. It also
   prints the SMBIOS UUID (an additional read-only output) [IMPL].
2. **Witnessed identity evidence.** The witness records the exact output bytes, the operator, the guest name, the
   host-observed VM GUID (`Get-VM`), the boot context, the command and executable identity, and the UTC time.
3. **Receipt creation.** The enrolment receipt (`enrolment_format=2`, R13, §20.13) is created outside the repository
   and the workspace, on the owner-controlled device.
4. **Receipt verification.** The owner verifies its SHA-256 on an owner-controlled device.

The observation (provision stage) neither assumes nor grants the identity being enrolled. The consuming authority
(record stage) is issued afterwards and names the receipt digest.

### 14.3 Immutable association with recording authority

- **Binding.** The owner-approved record-stage authority (`record_format=3`) carries `receipt=<sha256>`,
  `machine=<machine digest>`, `vm=<VM GUID>` and `bios=<SMBIOS UUID>`, copied from the receipt. The owner sets the
  channel value to the record's digest only after checking these four fields against the verified receipt. The
  association is therefore **made before issuance and immutable for the generation**.
- **Single authority.** The schedule (`schedule_format=3`) names the guest by name only. It carries **no** receipt,
  machine or VM fields, so there is no second authority for the same facts (DI-1).
- **Guest-verifiable.** The exact receipt bytes travel on M_L. The guest verifies them (G4) against its **own**
  observed machine digest and SMBIOS UUID. A host-only reference is not relied on.

### 14.4 Verification points

| Point | Check | Refusal |
|---|---|---|
| Authority issuance (owner procedure) | The receipt's SHA-256 is verified on the owner device. The record's four fields equal the receipt's. | The owner does not approve |
| Host admission (every record-stage transition, C2) | The local read-only copy `Enrolment/<guest>-<vm>.receipt` exists; its SHA-256 = `receipt`; its fields = the record's; the observed VM GUID = `vm`; the observed BIOS GUID = `bios` | VERIFICATION-FAILED |
| Launch medium build | The exact receipt bytes are copied to M_L. The MEDIUM-BUILT content digest covers them. | — |
| Guest admission | G4 | Guest refusal, no write |
| Export | The custody manifest names the receipt digest, and the receipt bytes are an export member. Export recomputes the digest. The guest's ADMISSION/CLAIM records name `receipt=`, and the values must be equal. | The export is INCOMPLETE or ADVERSE (§15.4) |
| Independent preservation | The receipt bytes are preserved at the destination, and their digest is re-verified | No receipt approval |
| Scope closure | SCOPE-CLOSED names the receipt digest. The destination copy is verified within the custody check. | No closure |

**Refusal cases:**

| Case | Refused at |
|---|---|
| Missing receipt | Host admission (local copy absent), G4 |
| Wrong or swapped receipt (another guest's) | Digest ≠ record `receipt` |
| Changed bytes | Digest mismatch |
| Wrong machine | G4 machine digest |
| Wrong VM | Host VM GUID; G4 SMBIOS UUID |
| Cloned or substituted identity | The host VM GUID differs for an imported copy. If an identical BIOS UUID and machine digest are cloned onto a VM with the **same** host VM GUID, that is outside detection [stated limit; clone lineage remains deferred, V-H(6)]. |
| Unapproved authority | Owner-channel inequality |
| Missing guest-verifiable association | M_L without receipt bytes fails `medium_format=3` validation (G2) |

### 14.5 Credential separation (preserved) [REQ]

These are unchanged from Revision 1 §11.3:
- the pinned `gh.exe`;
- the repository `Rebowitz/GenealogyArchiveSystem`;
- owner-login equality on every use;
- no new channel: `GAS_GATEB_PV_APPROVED` for authority records and `GAS_GATEB_RETENTION_APPROVED` for receipts;
- the future read-only credential verification requirements.

The design adds two kinds of record to the existing channel: recovery authorities and correction-adopting
authorities. Both are ordinary authority records under the same variable. No credential, store or setting was touched.

---

## 15. Evidence population, export and the entire-population manifest (SD-IR-05, D4-43-IR-02) [PROP]

### 15.1 Separate completeness concepts

Revision 1 had seven concepts. Revision 2 keeps all seven and adds two (C8, C9) required by continuing custody and
closure. **No concept implies another.**

| # | Concept | Established by | Never implies |
|---|---|---|---|
| C1 | **Scheduled population**: the cases and attempt rules the schedule defines | Schedule v3 | That any attempt was registered |
| C2 | **Registered and observed attempt population**: every attempt in any LAUNCHED of the scope, joined with every guest claim and outcome found | Journal LAUNCHED records + CLAIM-SNAPSHOT + export observation | That evidence exists |
| C3 | **Complete evidence custody**: every C2 attempt is classified, and every member found is digest-recorded, including adverse, interrupted, unexpected and duplicate ones | Custody manifest (R7) | Successful proof; byte completeness of a later export |
| C4 | **Exact export bytes**: the export attempt's copied bytes equal the source, member by member | EXPORT-SETTLED with `bytes=complete` | Population completeness |
| C5 | **Case or proof outcome**: per case `PASS`, `FAIL`, `INVALID`, `INCONCLUSIVE`, `DEFERRED` or `NOT-RUN`, as reported by the recorder outcome | Population lines | Custody; preservation. Always labelled `NOT GATE B EVIDENCE` [REQ]. |
| C6 | **Independently established preservation**: the destination holds verified bytes for every custody member, under an owner-approved receipt | PRESERVED-COPY + receipt approval (owner channel) | Continued custody later |
| C7 | **Source-retirement eligibility**: every source the plan removes is either fully preserved, or covered by an exact unresolved acknowledgement (§16.4) | Plan derivation (§17) | That retirement happened |
| C8 | **Continuing custody at the removal boundary**: the destination is re-verified adjacent to each source-removal effect | CUSTODY-VERIFIED within 30 s before INTENT (§16.3) | Durability after the boundary |
| C9 | **Scope closure**: every scope obligation is settled, verified and committed (§18.5) | SCOPE-CLOSED + CLOSURE-PRESERVED + independent verification | Successor eligibility, until the successor-specific checks pass |

The export `COMPLETE` marker is replaced by `EXPORT-SETTLED bytes=complete|incomplete` (C4 only). Population status is
a separate field of the custody manifest (C3). This removes the Revision 1 conflation (G-09 / IR-02 g).

### 15.2 Attempt classification (closed enumeration)

| Class | Condition |
|---|---|
| `COMPLETE` | Every phase claimed and OUTCOME `success`; STATUS written; every required member present |
| `FAILED` / `INVALID` / `INCONCLUSIVE` | STATUS with that outcome |
| `INTERRUPTED` | A claim without OUTCOME (§13.5); freeze state `unknown` where FreezeCli ran |
| `UNRESOLVED-NOT-ACTIVATED` | Registered in a launch that never reached L5 |
| `UNRESOLVED-NOT-CLAIMED` | Registered, the launch activated, no claim for the first phase |
| `UNRESOLVED-PREDECESSOR-FAILED` | Later phases never claimed because a predecessor failed |
| `UNRESOLVED-AMBIGUOUS` | Launch AMBIGUOUS, or the register is inconsistent with the snapshot |
| `UNEXPECTED` | Guest files for an attempt not registered in any launch (adverse; preserved) |

An attempt in any class other than COMPLETE, FAILED, INVALID or INCONCLUSIVE is **unresolved** for D4-46AA.

### 15.3 Entire-population custody manifest (R7, §20.8)

One canonical manifest per export attempt (`custody_format=1`), plus a scope-level custody manifest at closure. Its
lines, in canonical order:

| Line kind | Cardinality | Content |
|---|---|---|
| `scope` | 1 | History, scope, guest, VM GUID, record and schedule digests, receipt digest |
| `export` | 1 per export attempt of the scope (in the scope manifest), or 1 (own) | Label, `x<k>`, `bytes=complete|incomplete`, manifest digest, `retries=x<k-1>` or `none` |
| `launch` | 1 per LAUNCHED of the scope | Launch id, `launch_seq`, LAUNCHED chain, terminal state, CLAIM-SNAPSHOT chain |
| `attempt` | 1 per registered attempt and per UNEXPECTED attempt | `case/a<n>`, launch, class (§15.2), phases claimed / with outcome, STATUS digest or `none` |
| `member` | 1 per file found under the attempt directories and the claim register | Path, size, SHA-256, `role=required|conditional|auxiliary|unexpected|duplicate`, form `raw|sanitized` |
| `absent` | 1 per required or conditional member missing | Path; `reason=condition:<frozen condition id>` (justified absence for a conditional member) or `reason=missing` (adverse) |
| `host` | 1 per host record class retained: journal snapshot range, identity projection, receipts, plans, reconciliations, corrections | Path, SHA-256, seq range |
| `enrolment` | 1 | Receipt path and digest |
| `obligation` | 0..n | `unresolved=<attempt>|source=<disk id>|disposition=retain-source` or `ack=<ack id>` |

**Rules.**
- **Identity.** A member is identified by `(attempt, relative path)` within an export attempt.
- **Duplicate detection.** Two members with the same identity are impossible within an export attempt. The same
  content under two paths is listed twice, with `role=duplicate` on the second, ordered bytewise by path.
- **Cardinality.** Every registered attempt appears exactly once. Attempts appear in ascending numeric order of
  `(case, n)`, and lines within an attempt in ascending bytewise order of path.
- **Retries never erase.** A new export attempt `x<k+1>` is written to a new directory. Its manifest names `x<k>` as
  `retries=`, and the scope manifest lists every attempt, including INCOMPLETE ones. An INCOMPLETE export's partial
  bytes are **retained and preserved** as adverse custody members (G-09 corrected).
- **Raw and sanitized.** Both forms are listed whenever the existing sanitizer runs. A sanitized member names its raw
  source digest.

### 15.4 Export transition

The export transition is an ordinary record-stage transition with operation `export`. Its TPLAN:
- EI-24 read-only mount;
- EI-25 claim snapshot;
- EI-28 directory `Exports/<label>/x<k>/`;
- EI-29 batches;
- EI-30 manifests;
- EI-26 unmount.

**Preconditions:**
- every launch of the scope is TERMINAL or AMBIGUOUS-resolved;
- the VM is Off and not Saved;
- k ≤ X_max (3).

An interrupted copy leaves `x<k>` with partial members. Recovery classifies the slots. The partial directory stays,
counted as `accumulated` (§11.6) and listed in the next scope manifest.

---

## 16. Independent preservation and continuing custody (SD-IR-05, DIR D4-46AA) [PROP; durability EMP]

### 16.1 Preservation contract

- **Destination.** A Model B independent retention destination: an owner-controlled volume physically separate from
  the workspace volume. Git-backed retention is refused [REQ R-7].
- **Copy.** Every export attempt, the custody manifests, the enrolment receipt, journal snapshots, receipts and plans
  are copied create-new to `<dest>/<history>/<scope>/…` (EI-31) and read back. PRESERVED-COPY records the destination
  identity and the digests.
- **Owner approval.** The receipt (`receipt_format=3`, R8) lists every custody member and its destination digest, the
  destination identity, the unresolved obligations and any acknowledgement. The owner verifies it independently on an
  owner-controlled device and sets `GAS_GATEB_RETENTION_APPROVED` to its digest.

### 16.2 Destination identity [PROP; EMP E-7]

`dest_identity` = the canonical tuple of:
- the volume `UniqueId` (GPT partition GUID) and file-system serial;
- the physical disk serial and model, as reported by `Get-PhysicalDisk` / `MSFT_PhysicalDisk` [EMP E-7: stable and
  distinct for the owner's actual device];
- the SHA-256 of a destination marker file `GAS-RETENTION.id`, written once by the owner.

A drive letter is never identity [REQ CLAUDE.md storage rule].

### 16.3 Continuing custody through destructive effects

**Distinctions.** These are separate facts, and none implies another:

| Fact | Meaning |
|---|---|
| Digest equality | The destination bytes equal the recorded digests now |
| Complete population | Every custody member is present |
| Physical destination identity | It is the same device |
| Independent control | The destination is owner-controlled and not writable by Gate B tooling except create-new under its own directory |
| Durability | The bytes survive power or device events after the check [EMP] |
| Availability | Readable at the moment of check |
| Retirement authorization | The approved receipt plus an owner-approved plan |

**Mechanisms compared:**

| Mechanism | Protects the last verified copy through removal? | Cost | Assessment |
|---|---|---|---|
| (a) Verify once at receipt approval (Revision 1) | No. Destination loss before removal goes undetected. | Low | **Rejected** (SD-IR-05) |
| (b) **Adjacent targeted re-verification**: immediately before each source-removal effect (≤ 30 s before INTENT, re-checked at C7), verify the destination's physical identity, the presence of the members whose last local source this effect removes, and their full SHA-256 | Yes, against any single failure before the boundary: a disconnected, changed or unreadable destination refuses the removal | One read of the affected members per removal (bounded by D_max, §10.4) | **Recommended** |
| (c) Dual independent destinations with adjacent re-verification of both | Yes, also against loss of one destination after the boundary | A second device and procedure | Owner option (RD-08); not required by the supported failure model |
| (d) Write-once media (optical or WORM) at the destination | Strengthens durability after the boundary; does not replace (b) | Media | Optional complement |
| (e) Owner attestation before each removal | Not independent of the operator session at the moment of effect; slow | High | Rejected as primary |

**IR-05 sequence, resolved with (b):**

| Step | Event | Result |
|---|---|---|
| 1 | Destination verified (receipt approved) | — |
| 2 | Retirement plan authorized | — |
| 3 | Destination disconnects, changes or becomes unreadable | — |
| 4 | Source removal attempted | C3 custody re-verification (`observe`) fails: identity mismatch, a member missing or unreadable, or a digest mismatch. VERIFICATION-FAILED is journaled. **No INTENT is written.** The transition stops, and every source is retained. |

**Protection between observation and effect.** The window from the custody observation to initiation is at most
30 s (C7), and the removal effect itself is bounded by D_max.

| Model | Statement |
|---|---|
| **Supported failure model** | A single failure: destination loss or source loss, not both inside one removal window. A destination failure after a removal has settled is a durability event after the boundary. It is mitigated only by (c) or (d), and is outside what adjacency can protect. |
| Independent custody assumptions | The destination is physically separate; the owner holds it; Gate B tooling writes there only create-new; no other actor deletes there [trusted owner]. |
| Empirical validation [EMP E-7] | Stable destination identity reporting; read-after-write equality across a disconnect and reconnect; FlushFileBuffers durability on the destination device. |

**Not claimed.** Absolute immunity from simultaneous physical failures.

**Refusal.** If custody cannot be established at a source-removal boundary, retirement is refused for that effect and
every later source-removal effect.

**Source-removal effects:** EI-37 (evidence disk), EI-38 (media whose bytes are custody members), EI-39 (local
exports), EI-41 (local enrolment copy), EI-47 (journal segments) and EI-48 (`workspace.id`). Each one's INTENT names
the CUSTODY-VERIFIED seq it relies on.

### 16.4 Unresolved-source acknowledgement [DIR D4-46AA]

**Default.** `retain-source`. A plan cannot include the evidence disk of a scope with any unresolved attempt
(§15.2) unless the approved receipt carries an acknowledgement block for **each** such attempt. A plan that keeps the
source must still retire everything else and must **not** close the scope: a retained source is a continuing
obligation, and closure needs every obligation settled (§18.5).

**Acknowledgement block** (receipt v3 `ack` lines, §20.9). It binds:

| Field | Content |
|---|---|
| `ack` | Acknowledgement id (`A<n>`) |
| `attempt` | `case/a<n>` and its class |
| `source` | Physical source identity: evidence disk `DiskIdentifier`, VHDX relative path, size, SHA-256 of the VHDX file at acknowledgement time |
| `preserved` | Digest list (the manifest digest) of what **is** preserved for this attempt |
| `missing` | Known missing evidence (the `absent` lines) |
| `unknown` | Statement of the remaining unknown population: for example, "claims after snapshot seq N unknown; freeze state unknown" |
| `consequence` | Fixed text: `IRREVERSIBLE: removal destroys the only source of any unpreserved bytes of this attempt` |
| `preservation` | `dest_identity` and receipt member range |
| `scope` | The exact plan lines (by line digest) that this acknowledgement permits |

**Meaning.** An acknowledgement is **permission to retire** an unresolved source. It is **not** a declaration that the
attempt's evidence was preserved. The scope manifest and closure keep the attempt classified unresolved, with
`retired-under=<ack>`.

---

## 17. Exact retirement plan grammar (SD-IR-05, D4-44-IR-02; DIR D4-46AB) [PROP]

### 17.1 Plan document

`plan_format=3` (R9, §20.10). The header binds:
- history, scope and plan kind (`scoped`, `provision`, `final`);
- the receipt digest (except for `provision`);
- the custody manifest digest;
- the `history_head` the plan was derived from.

Each effect line is one TPLAN slot. A plan is valid only if it is derived by the production derivation from the
journal and observations, **and** the owner approves it. Approval means the authority record names `plan=<sha256>`,
and the operator then confirms the digest prefix (PLAN-CONFIRMED).

### 17.2 Line grammar (closed set)

| Line | Fields | Direct effect | Indirect effects enumerated | Preconditions observed at C3 |
|---|---|---|---|---|
| `dvd-detach` | vm, controller, location, medium path | Detach | none | V(Off) |
| `vm-unregister` | vm GUID, tag, config dir, `expect-config=<list of config files with sizes>`, `expect-disks=<attached disk ids>` | `DestroySystem` | Removal of exactly the `expect-config` files (`.vmcx`, `.vmgs`, `.VMRS` when Off and no saved state). **Must be absent:** `.vmrs` with saved state, any checkpoint (`Get-VMSnapshot` empty), and `AVHDX` files. | V(Off, not Saved, no snapshot); attachments equal `expect-disks`; CheckpointType=Disabled |
| `disk` | path, DiskIdentifier, size, SHA-256 (evidence disks) or `none` (system disks), `chain=none` | File delete | none (no differencing chain in the minimum lifecycle) | Not attached; `Get-VHD` ParentPath empty; identifier equal |
| `medium-file` | path, ISO SHA-256, kind | File delete | none | Not attached |
| `export-dir` | path, manifest SHA-256, member count | Per-member deletes (one slot each, generated by derivation), then `dir` | none | Members equal the manifest |
| `file` | path, size, SHA-256 | Delete | none | Equal |
| `dir` | path | Delete if empty | none | Empty |
| `enrolment-copy` | path, receipt SHA-256 | Delete | none | Equal; preserved |
| `projection` | path, SHA-256 | Delete | none | Equal |
| `journal-segment` (final only) | path, length, SHA-256 | Delete | none | Equal to the verified destination snapshot |
| `workspace-id` (final only) | path, SHA-256 | Delete | none | Equal to the preserved copy |
| `expect` | path or object, `state=absent|present|unchanged` | none (assertion) | — | Assertion re-checked after the last slot |

**Unsupported effects refuse before commitment.** No line exists for checkpoint removal, merge, saved-state discard,
disk chain flattening or `Remove-VM` with snapshots. If the derivation finds a checkpoint, a differencing disk, an
AVHDX, a Saved state or an unexpected attachment, it **refuses to produce a plan** [DIR AB]. Observing a consequence
afterwards never authorizes an unenumerated mutation.

### 17.3 Scope-specific populations

| Plan kind | Includes | Excludes |
|---|---|---|
| `provision` (§12.6) | Only positively attributed scope resources | Unattributed or ambiguous resources (preserved) |
| `scoped` (evidence-bearing scope) | The scope's VM (unregister); system disk; evidence disk (only if no unresolved obligation, or acknowledged); launch and activation media; local export attempts; local enrolment copy; scope directories | Shared records: journal, `workspace.id`, `ISO/` installation media shared by later scopes, projections |
| `final` (§19) | Shared installation media, projections, journal segments (after FINAL-HANDOFF), `workspace.id`, the workspace root | Anything at the destination |

### 17.4 Execution

Retirement is an ordinary transition (`cleanup`, `retire-provision` or `final-closeout`) whose TPLAN equals the plan
lines. For each slot, in plan order, it runs C1–C10. Each source-removal slot adds custody C (§16.3).

After the last slot the `expect` lines are re-checked. Any deviation, absence without attribution or extra object
stops the transition. A planned target found absent before its slot is **not** treated as success: it is
`MISSING-RESOURCE` → stop → reconcile.

### 17.5 Interrupted retirement

Recovery follows §12. Each retirement slot is classified SETTLED-OK, NO-EFFECT or AMBIGUOUS only with finality. The
remainder needs a new owner-approved plan and authority (`after=<TRANSITION-RESOLVED chain>`). An AMBIGUOUS destructive
slot is never retried automatically (DI-9).

### 17.6 Checkpoint-free minimum [DIR D4-46AB]

- No Linux checkpoint in the minimum lifecycle. The `checkpoint` operation is refused in every shape, and
  `05-Checkpoint.ps1` becomes a refusal stub [IMPL].
- `CheckpointType=Disabled` is set at configuration (EI-06) and observed before every start and at retirement.
- Saved-state resume is prohibited. An unexpected Saved state refuses everything except observation; the scope stays
  open with the launch AMBIGUOUS.
- Saved-state discard is deferred, not enabled (§27.7).
- The absence of planned checkpoint operations does not by itself exclude every indirect host effect. The `expect`
  assertions and V preconditions are therefore observed, not assumed.

---

## 18. Scope history, succession and closure (SD-IR-04, DIR D4-46X) [PROP]

### 18.1 History identity and scope records

- **History.** One overall history per workspace lifetime, identified by `history_id`, a UUIDv4 generated at genesis.
  The id is carried by GENESIS, by every SEGMENT-OPEN, by `workspace.id` (`workspace_format=2`, which now holds
  `history=`), by every authority record, and by every destination path `<dest>/<history>/`.
- **Authoritative scope history.** The journal's scope-level records (catalog §20.3) form the history:

| Record | Fact | Uniqueness key |
|---|---|---|
| GENESIS | History opened; `prior=` (closed earlier histories, §18.2) | history |
| SCOPE-OPENED | Scope `k` (`S<k>-<guest>`) opened by a provision transition, before any effect; `predecessors=` the derived closure list digest | (history, k) |
| SCOPE-RECORD-ADMITTED | The first record-stage transition of the scope; record, receipt, `vm`, `bios` | (history, k) |
| PROVISION-RETIRED | Abandoned-provision retirement settled (§12.6) | (history, k) |
| SCOPE-CLOSED | Closure committed: `kind=evidence|abandoned`, closure document digest, obligations, `supersedes=` | (history, k, revision) |
| CLOSURE-PRESERVED | Closure document read back at the destination | (history, k, revision) |
| SNAPSHOT-VERIFIED | Destination journal prefix verified | (history, to-seq) |
| FINAL-HANDOFF / FINAL-CONTINUATION / FINAL-SETTLED | Final closeout (§19) | history |
| CORRECTION-PROPOSED / CORRECTION-ADOPTED | Additive correction (§8.10) | (history, chain) |

**Expected predecessor population.** This is **every SCOPE-OPENED record before the head**, derived from the journal.
It is not the set of predecessors a caller chooses to supply. The SCOPE-OPENED of scope k+1 records the
`predecessors=` digest of the canonical list `S1:<closure digest>,…,Sk:<closure digest>`.

### 18.2 Bootstrap and survival

**Genesis** is an ordinary transition under a provision-stage authority:
- `operations=history-open,provision,setup,media`;
- `history_head=genesis`;
- `history=<new id>`;
- `prior=<list of earlier history ids, each with its FINAL-CLOSEOUT digest>` or `none`.

It is the first transition on a workspace (EI-01). Its preconditions are:
- the executor lock is held, and the lock is host configuration, not workspace state;
- the workspace root is absent or empty;
- no `workspace.id` exists;
- the destination root contains **exactly** the histories named in `prior=`, each with a verified FINAL-CLOSEOUT
  survivor, and no others.

Order: GENESIS is committed first, and `workspace.id` is created under its own INTENT afterwards. **No disposable
workspace state is relied on before GENESIS.**

**Survival.**
- The workspace journal is authoritative until FINAL-HANDOFF; the destination continuation is authoritative after it.
- The independently pinned prefix survives in two places: owner head pins (in the owner-approved records, retained
  under the owner channel history and in the owner register) and destination snapshots (at each closure).
- The survivor of the whole history is the destination: snapshots, the continuation and FINAL-CLOSEOUT.

### 18.3 Owner head pin (the independent completeness boundary)

Every authority record carries `history_head=<seq>|<chain>`, or `genesis`. The owner procedure:

1. The operator runs the read-only `history-report`. It prints the head, the scope list and the latest snapshot
   range.
2. The owner verifies, on the owner device, that the latest destination snapshot reproduces the reported head chain,
   or is a prefix of it, and that the report's scope list matches the owner register.
3. The owner places the head in the record.

At C2 the executor requires the following:
- the journal contains a committed record at `seq` whose chain equals the pin;
- every record after the pin was written by a transition whose own TRANSITION-OPEN is after the pin. Only the current
  transition and its recovery may follow the pin. Anything else means the history moved without owner sight, and is
  refused.

### 18.4 Detection

| Attack or failure | Detection |
|---|---|
| Omitted predecessors | The expected population is derived from SCOPE-OPENED records, not supplied. Successor provision also requires the record's owner-supplied `closures=` list to **equal** the derived list. |
| Missing prefix | Segment chain and SEGMENT-OPEN bindings (§8.3); head pin not reproducible |
| Fork (two divergent journals for one history) | The pin chain matches one branch only. Destination snapshot comparison: a snapshot not a prefix of the journal is CONFLICTING-APPEND. |
| Duplicate successor | Uniqueness key (history, k) of SCOPE-OPENED; the pin excludes a concurrent unseen scope |
| Closure substitution | SCOPE-CLOSED binds the document digest; CLOSURE-PRESERVED binds the destination copy; the owner's `closures=` names it |
| Unrecorded intervening provision | Every provisioning effect needs an INTENT inside a transition whose TPLAN begins with SCOPE-OPENED. Resources created outside it carry no journaled nonce and are UNATTRIBUTED-RESOURCE, so the next transition refuses. A provision that was abandoned while recorded is a scope with PROVISION-RETIRED and SCOPE-CLOSED `kind=abandoned`, and is part of the expected population. |
| False first scope | A genesis authority on a volume with `workspace.id`, a non-empty root or an unnamed destination history is refused. A non-genesis authority whose pin is `genesis` is refused. |
| Workspace reuse | Genesis precondition, plus `workspace.id` carrying `history=` |
| History rollback (an older journal restored) | The pin seq is greater than the head: refused. The snapshot extends beyond the journal: refused. The guest claim register is newer than the journal (claims for launches with no LAUNCHED): refused. |

### 18.5 Scope closure distinctions

| # | Status | Established by | Not established by |
|---|---|---|---|
| 1 | Retirement effects settled | The retirement transition TRANSITION-CLOSED with every slot SETTLED-OK and the `expect` assertions true | A completed plan alone |
| 2 | Preservation obligations verified | Approved receipt + CUSTODY-VERIFIED of the scope manifest at close time | The earlier receipt approval alone |
| 3 | Scope closure eligible | Derived: (1) and (2); no open transition, launch, OUTSTANDING or AMBIGUOUS item in the scope; every unresolved attempt either retained (which blocks closure) or acknowledged and retired | — |
| 4 | Scope closure durably committed | SCOPE-CLOSED in the journal under a `close-scope` transition, naming the closure document digest (R10) | Eligibility |
| 5 | Scope closure independently verified | CLOSURE-PRESERVED + SNAPSHOT-VERIFIED through SCOPE-CLOSED + the owner's verification of the document on the owner device; recorded by the owner naming its digest in the next authority's `closures=` | The executor's own read-back alone |
| 6 | Successor provision eligible | (5) for every scope in the expected population + no open transition + a fresh observation that every predecessor resource is absent (closure `expect` lines) + a successor authority pinning a head at or after the last CLOSURE-PRESERVED | Closure of the immediately preceding scope alone |

**A retained-source scope cannot close.** Its obligation stays open, so successor provision stays blocked. This is
deliberate: the 156 GiB coexistence model (§27.3) leaves no room to proceed with a retained source anyway.

### 18.6 Schedule-free successor provision [REQ provision contract preserved]

The successor provision authority is provision-stage, with:
- `schedule=none-provision` and no schedule file;
- `history_head` pinned;
- `closures=S1:<digest>,…` (owner-verified);
- `scope=S<k+1>-<guest>`.

It grants no recording, export or retention operation. **Predecessor validation happens in C2 of the first
transition and before SCOPE-OPENED**, so it precedes any successor provisioning effect:
- the derived predecessor list equals `closures=`;
- each closure is committed, preserved and verified (statuses 4 and 5);
- the predecessor resources are observed absent.

`supersedes` continues to refuse [REQ R-5, D4-45D]: nothing is adopted. Attempts, launches, resources, media and
exports of the predecessor are never referenced as the successor's own.

### 18.7 Correction and supersession of closures

An error found in a committed closure is handled additively:
1. CORRECTION-PROPOSED `condition=CLOSURE-SUPERSESSION`, with an owner-approved adoption;
2. a new `close-scope` transition writes SCOPE-CLOSED `revision=r+1`, `supersedes=<chain of revision r>`;
3. a new document follows.

The earlier SCOPE-CLOSED and its document stay preserved and visible. If a successor scope was already opened on the
superseded closure, the correction's `result_state=QUARANTINED` applies to the successor until the owner decides.

---

## 19. Final closeout (SD-IR-04, DIR D4-46AE) [PROP]

### 19.1 Objectives

Final closeout must be verifiable **after** the disposable workspace is gone, from retained bytes alone. No
verification input may be destroyed before its independently durable replacement is established and verified.

### 19.2 Authorities

Two separate closeout-stage authority records are used, so that the destructive authority is issued only after
the preservation it depends on is approved:

| Record | Operations | Binds |
|---|---|---|
| Final preservation | `final-preserve` | `history_head`; `closures=` (all scopes) |
| Final closeout | `final-closeout` | `history_head` (at or after FINAL-PRESERVED); `plan=<final plan>`; `receipt=<final receipt>` |

The closeout stage carries `schedule=none-closeout`, and `scope=final`.

### 19.3 Sequence (revised from the commission's concern list, with justification)

| Step | Action | Record (where) | Why here |
|---|---|---|---|
| F1 | **Complete history verification**: validate the journal from GENESIS to the head; every SCOPE-OPENED has a SCOPE-CLOSED (status 5); no open item; every destination snapshot and closure document re-verified | HISTORY-VERIFIED (workspace journal) | Nothing may proceed on an unverified history |
| F2 | **Final preservation**: copy to `<dest>/<history>/final/` (create-new) a snapshot of the journal 1..h, the exact `workspace.id` bytes, the projection files and the history report; read back | PRESERVED-COPY, SNAPSHOT-VERIFIED, FINAL-PRESERVED (workspace) | Establishes durable replacements for every workspace verification input **before** any shared-object retirement |
| F3 | **Final receipt**: lists F2 and every scope's preserved custody; owner approval through `GAS_GATEB_RETENTION_APPROVED` | RECEIPT-WRITTEN; owner channel | Independent attestation of preservation |
| F4 | **Exact final plan**: derived (§17.3 `final`); owner issues the closeout record with `plan=` | PLAN-WRITTEN; PLAN-CONFIRMED | The destructive population is fixed before any effect |
| F5 | **Retirement of shared objects not needed for verification**: installation ISOs and projections, each a planned slot | INTENT/SETTLED (workspace journal) | They are not verification inputs, so they may go while the workspace journal is still authoritative |
| F6 | **External survivor commitment (handoff)**: (a) FINAL-HANDOFF at seq h′ in the workspace journal, naming the destination continuation path; (b) copy segments 1..h′ create-new to the destination and verify them (C, ≤ 30 s); (c) create the destination continuation segment `final-000001.gj`, whose SEGMENT-OPEN binds the last workspace segment's length and SHA-256 and the FINAL-HANDOFF chain; first record FINAL-CONTINUATION. **From here on, the destination continuation is the authoritative journal.** Any append to the workspace journal is a CONFLICTING-APPEND. | FINAL-HANDOFF (workspace), then FINAL-CONTINUATION (destination) | The authoritative history moves to independent retention **before** its workspace copy is retired |
| F7 | **Journal and registry retirement**: delete the workspace journal segments, each after a custody check against the destination copy (≤ 30 s) | INTENT/SETTLED (destination continuation) | Verified replacement exists (F6) |
| F8 | **Workspace identity**: delete `workspace.id` after a custody check of its preserved bytes (F2), then the empty workspace directories and root | INTENT/SETTLED (destination) | `workspace.id` is the last workspace object, so a crash before F8 leaves the workspace identifiable |
| F9 | **Final settlement**: FINAL-SETTLED (destination); write the survivor `FINAL-CLOSEOUT.txt` create-new (R11); read back; FINAL-SURVIVOR-WRITTEN; TRANSITION-CLOSED | destination | The survivor states a settled outcome only after it is true |
| F10 | **Transition ownership release**: the executor exits, and the OS releases the lock. The lock file is host configuration outside the workspace and is not part of the workspace population; the owner may remove it with the host setup procedure. | — | Exclusion is held until the survivor is durable |
| F11 | **Owner acknowledgement**: the owner verifies the survivor and destination continuation on the owner device, then records a register entry (decisions and readiness) naming the survivor digest | Owner register | Independent final attestation |

Two departures from the commission's concern order, with reasons:
- **External survivor commitment (F6) follows the final plan (F4) and shared-object retirement (F5).** The handoff
  must be the boundary after which the workspace journal is no longer written. Steps that can run under the
  workspace journal do so first, which keeps the destination continuation short.
- **Lock release (F10) follows final settlement.** Exclusion must cover every effect, including the survivor write.

### 19.4 `workspace.id` policy (recommendation RD-07)

**Remove it** at F8, as the last workspace object, after its exact bytes are preserved at F2 and custody is verified
adjacently.

| Option | Advantage | Disadvantage |
|---|---|---|
| **Remove (recommended)** | Leaves no orphan state. Reuse is prevented by the destination history check at genesis (§18.2), which survives the workspace. | — |
| Retain as a tombstone | Detects reuse locally | Leaves a workspace object with no live history, makes "workspace removed" ambiguous, and needs a special case in genesis |

### 19.5 Interruption and resumption at every boundary

| Interrupted at | State found | Resumption |
|---|---|---|
| F1 / F2 | The workspace journal is authoritative; partial destination copies exist | Recovery (§12) classifies the slots. Partial copies stay preserved (adverse) and are named. A new `final-preserve` transition re-copies them to new create-new paths. |
| F3 / F4 | No destructive effect yet | Owner action pending; nothing to recover |
| F5 | Some shared objects deleted | Recovery under a closeout recovery authority; the remainder goes in a new plan |
| F6 (a) committed, (b) partial | FINAL-HANDOFF committed and the workspace journal frozen; no continuation yet | Recovery reads the workspace journal, establishes finality, completes no copy itself (it is observation only), and records its findings. **Because the workspace journal is frozen after FINAL-HANDOFF, the recovery records go into a destination continuation that the recovery creates**: its SEGMENT-OPEN binds the handoff, and it may only write recovery records. A new ordinary `final-closeout` transition, with a new plan for the remainder, copies the missing segments. |
| F6 (c) torn | A torn destination continuation segment | §8.7 torn handling on the destination segment |
| F7 / F8 | Some segments or `workspace.id` deleted | The destination continuation is authoritative. Recovery runs from it: the executor locates the history through the recovery authority's `history=` and the destination path, **not** through `workspace.id`. |
| F9 | FINAL-SETTLED without a survivor, or with a partial survivor | Recovery verifies the destination. A new transition writes the survivor create-new under a new name (`FINAL-CLOSEOUT.r2.txt`). The partial file stays and is named. |
| F10 / F11 | — | Owner action |

### 19.6 Independent verification after workspace removal

A verifier holding only the destination and the owner register can verify the closeout from these inputs:
- `<history>/final/` (journal segments 1..h′, `workspace.id` bytes);
- the destination continuation;
- `FINAL-CLOSEOUT.txt`;
- each scope's closure document and custody;
- the owner's pins.

It checks:
- the chain from GENESIS through FINAL-SETTLED;
- that every scope is closed;
- that every planned slot of the final plan settled;
- that the survivor's digests equal the bytes.

---

## 20. Normative schema catalog (SD-IR-07) [PROP]

### 20.0 Properties common to every record

Unless a record's entry states otherwise:

| Property | Rule |
|---|---|
| Encoding, escaping, time, paths, integers, identifiers, absence | §7 |
| Unknown key, missing required key, duplicate key, reordered keys | Refused |
| Forbidden key present | Refused |
| Unknown enumeration value | Refused |
| Unknown or older format | Refused for operative use; readable by `inspect` only (§7.1) |
| Digest range | Whole file bytes, including the final LF (documents); the body (journal lines, §8.2) |
| Durability | Created create-new, flushed (`force(true)`), read back and digest-verified before use. A document's digest is journaled before any consumer relies on it. |
| Retention | Retained until the owning scope's retirement plan or the final plan names it. Every authoritative document is preserved at the destination before its local copy is removed. |
| Recovery | A missing, truncated or different file is refused, never repaired. Regeneration is a new create-new file named in a new record. |
| Compatibility | None with earlier formats. Historical bytes are inspect-only. |

### 20.1 R1 Authority record (`record_format=3`)

| Item | Content |
|---|---|
| Authoritative fact | The owner's authorization for one stage and operation set of one scope, within a validity window. Authoritative when its SHA-256 equals the owner-channel value `GAS_GATEB_PV_APPROVED`. |
| Producer / consumers | Owner (prepared with the operator) / executor (C2), guest guard (via M_L), export, `inspect` |
| Identity | (history, generation); `generation` strictly increases across all records of the history (existing high-water rule) |
| Location | `<workspace>/Authority/record-<generation>.txt`, and on M_L |

Keys, in canonical order:

| # | Key | Type | provision | record | closeout | recovery |
|---|---|---|---|---|---|---|
| 1 | `record_format` | `3` | R | R | R | R |
| 2 | `classification` | enum `PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE` | R | R | R | R |
| 3 | `history` | UUID | R | R | R | R |
| 4 | `history_head` | `genesis` or `<seq>|<chain>` | R | R | R | R |
| 5 | `generation` | integer ≥ 1 | R | R | R | R |
| 6 | `stage` | enum `provision`, `record`, `closeout` | R | R | R | R (stage of the original) |
| 7 | `operations` | list from: `history-open`, `provision`, `setup`, `media`, `retire-provision`, `record`, `resume`, `export`, `preserve`, `cleanup`, `close-scope`, `final-preserve`, `final-closeout`, `reconcile` | R | R | R | R (`reconcile` only) |
| 8 | `scope` | `S<k>-<guest>` or `final` | R | R | R (`final`) | R |
| 9 | `guest` | name | R | R | F | as original |
| 10 | `vm` | GUID | F | R | F | as original |
| 11 | `bios` | GUID | F | R | F | as original |
| 12 | `machine` | SHA-256 | F | R | F | as original |
| 13 | `receipt` | SHA-256 (enrolment receipt) | F | R | F | as original |
| 14 | `schedule` | `none-provision` / SHA-256 / `none-closeout` | R (`none-provision`) | R (SHA-256) | R (`none-closeout`) | as original |
| 15 | `closures` | list `S<k>:<sha256>` or `none` | R (`none` only for genesis) | F | R | as original |
| 16 | `prior` | list `<history>:<sha256>` or `none` | R only with `history-open`, else F | F | F | F |
| 17 | `media` | list of installation ISO SHA-256 | O (absent: no installation medium permitted) | F | F | F |
| 18 | `exec` | `build|scripts|jdk|commit|procedure` | R | R | R | R |
| 19 | `limits` | `ceiling|floor|headroom|max_active` (bytes, bytes, bytes, `1`) | R | R | R | R |
| 20 | `freshness` | `<policy id>|w_obs_s|w_des_s|init_s|epoch_s` | R | R | R | R |
| 21 | `valid_until` | time | R | R | R | R |
| 22 | `recovers` | `<transition>|<TRANSITION-OPEN chain>` | F | F | F | R |
| 23 | `supersedes_recovery` | RECOVERY-OPEN chain | F | F | F | O (absent: no interrupted earlier recovery) |
| 24 | `adopts_correction` | CORRECTION-PROPOSED chain | O | O | O | F |
| 25 | `after` | TRANSITION-RESOLVED chain | O (absent: not a remainder authority) | O | O | F |
| 26 | `plan` | SHA-256 | R with `retire-provision`, else F | R with `cleanup`, else F | R with `final-closeout`, else F | F |
| 27 | `final_receipt` | SHA-256 | F | F | R with `final-closeout`, else F | F |

R = required, O = optional (absence has the stated meaning), F = forbidden. **Shape rules.** `retire-provision` must be
the only operation of its record (DIR AC). `final-preserve` and `final-closeout` never share a record. `reconcile`
never shares a record. `checkpoint`, `authority` and `supersedes` are not keys or operations of format 3: their
presence is an unknown key or value, and is refused.

### 20.2 R2 Schedule (`schedule_format=3`; record stage only)

| Item | Content |
|---|---|
| Fact | The scheduled case population of one evidence-bearing scope (C1) |
| Producer / consumers | Owner / executor (C2 schedule digest), launch registration, guest guard (G3, G8), export population |
| Keys (order) | `schedule_format=3`; `history`; `scope`; `guest` (name only: **no** machine, VM or receipt fields, DI-1); `label`; `case` (repeated, ascending by case id: `<case id>|<recorder class>|<max attempts>|<phase list>`, where the phase list is `<op>:<phase name>` joined by `,`); `member` (repeated, ascending: `<case id>|<role required|conditional|auxiliary>|<relative path pattern>|<condition id or none>`); `condition` (repeated, ascending: `<condition id>|<percent-encoded statement>`) |
| Forbidden | Any v1/v2 key (`predecessors`, `supersedes`, `guest_machine`, `vm`, `receipt`) |
| Identity | SHA-256, named by the record's `schedule` |

### 20.3 R3 Journal (`GJ1`) and record types

**Framing.** §8.2. Fields after the type appear in the order listed. Flattened composites (§7) are shown with their
sub-keys. All records of one transition carry `transition` (UUID) as the first field after the type, except the
history-level types marked †.

| Type | Fields (order) | Uniqueness key |
|---|---|---|
| GENESIS † | `history`, `prior`, `record`, `a`, `recovered_partial` (O; absent: clean genesis) | history |
| SEGMENT-OPEN † | `history`, `segment`, `prev_segment`, `prev_length`, `prev_sha256`, then `torn=none` or `torn_offset`, `torn_length`, `torn_sha256` | (history, segment) |
| TRANSITION-OPEN | `transition`, `a`, `tplan`, `executor_pid`, `executor_start`, `boot`, `exe`, `utc0`, `margin_s` | transition |
| OWNER-OBSERVED | `transition`, `n`, `utc`, `mono_ms`, `value` | (transition, n) |
| OWNER-STATE | `transition`, `n`, `state` (enum `indeterminate`, `withdrawn`, `replaced`) | (transition, n) |
| OBSERVATION | `transition`, `n`, `slot` (or `none`), `kind`, `payload` (SHA-256 of the canonical observation document, stored at `journal/obs/<transition>-<n>.txt`) | (transition, n) |
| RESOURCE-OBSERVED | `transition`, `n`, `counted`, `free`, `accumulated`, `worst`, `ceiling`, `floor`, `headroom` | (transition, n) |
| VERIFICATION-FAILED | `transition`, `n`, `field` | (transition, n) |
| CLOCK-ANOMALY | `transition`, `n`, `utc`, `mono_ms` | (transition, n) |
| INTENT | `transition`, `slot`, `try`, `kind`, `target`, `expect`, `uses` (list or `none`), `obs` (list of OBSERVATION n), `delegate`, `initiate_before`, `executor_pid`, `executor_start`, `a` | (transition, slot, try) |
| ABANDONED | `transition`, `slot`, `try`, `reason` (enum `freshness`, `deadline`, `owner-state`, `verification`, `observation-age`) | (transition, slot, try) |
| INITIATED | `transition`, `slot`, `try`, `delegate_pid`, `delegate_start`, `job` (Msvm_ConcreteJob InstanceID or `none`) | (transition, slot, try) |
| NOT-INITIATED | `transition`, `slot`, `try`, `delegate_pid`, `delegate_start`, `reason` | (transition, slot, try) |
| SETTLED | `transition`, `slot`, `try`, `outcome` (enum `SETTLED`, `NO-EFFECT`), `observed` (SHA-256 of the post observation) | (transition, slot, try) |
| OUTSTANDING | `transition`, `slot`, `try`, `reason` (enum `timeout`, `delegate-error`, `observation-mismatch`), `job` | (transition, slot, try) |
| IDENTITY | `transition`, `slot`, `guest`, `object` (enum `vm`, `disk`), `id`, `bios` (vm) or `none`, `tag` (vm) or `none`, `path` | (history, object, id) |
| TRANSITION-STOPPED | `transition`, `cause` (enum `owner-indeterminate`, `owner-withdrawn`, `owner-replaced`, `expiry-margin`, `verification`, `outstanding`, `resource`, `unauthorized-change`, `operator`) | transition |
| TRANSITION-CLOSED | `transition`, `slots` (count settled), `noeffect` (count) | transition |
| LAUNCHED | `transition`, `launch`, `launch_seq`, `vm`, `record`, `schedule`, `receipt`, `epochs`, `commitments` (list of E SHA-256), `attempts` (list `<case>/a<n>`) | launch; (vm, launch_seq) |
| MEDIUM-BUILT | `transition`, `slot`, `launch`, `medium` (enum `launch`, `activation`), `epoch` (activation) or `none`, `content`, `iso`, `path` | (launch, medium, epoch) |
| ATTACHED | `transition`, `slot`, `launch`, `vm`, `location`, `iso` | launch |
| EPOCH-COMMITTED | `transition`, `launch`, `epoch`, `operation` (enum `record`, `resume`), `launched` (chain), `attached` (chain), `committed_at`, `not_after` | (launch, epoch) |
| ACTIVATION-ATTACHED | `transition`, `slot`, `launch`, `epoch`, `location`, `iso` | (launch, epoch) |
| STARTED / EPOCH-ENDED | `transition`, `slot`, `launch`, `epoch`, `observed` | (launch, epoch) |
| OBSERVED-STATE | `transition`, `n`, `vm`, `state` (enum `Off`, `Running`, `Saved`, `Paused`, `Other`) | (transition, n) |
| UNAUTHORIZED-STATE-CHANGE | `transition`, `n`, `vm`, `from`, `to` | (transition, n) |
| EPOCH-OVERRUN | `transition`, `launch`, `epoch`, `observed_at` | (launch, epoch) |
| DETACHED | `transition`, `slot`, `launch`, `medium`, `epoch` or `none` | (launch, medium, epoch) |
| CLAIM-SNAPSHOT | `transition`, `n`, `vm`, `claims` (SHA-256 of the canonical register listing), `count`, `max_launch_seq` | (transition, n) |
| LAUNCH-TERMINAL | `transition`, `launch`, `snapshot` (CLAIM-SNAPSHOT chain), `state` (enum `TERMINAL`, `UNACTIVATED`) | launch |
| EXPORT-OPEN / EXPORT-SETTLED | `transition`, `label`, `x`, then (SETTLED) `bytes` (enum `complete`, `incomplete`), `manifest`, `custody` | (scope, x) |
| MEMBER-COPIED | `transition`, `slot`, `x`, `batch`, `digest` (batch listing SHA-256) | (transition, slot) |
| PRESERVED-COPY | `transition`, `slot`, `dest` (dest_identity SHA-256), `listing` (SHA-256) | (transition, slot) |
| CUSTODY-VERIFIED | `transition`, `n`, `dest`, `members` (SHA-256 of the verified member listing), `count`, `for_slot` | (transition, n) |
| RECEIPT-WRITTEN / PLAN-WRITTEN | `transition`, `slot`, `digest`, `path` | (transition, slot) |
| PLAN-CONFIRMED | `transition`, `plan`, `prefix` | transition |
| UNATTRIBUTED-RESOURCE / MISSING-RESOURCE | `transition`, `n`, `object`, `identity` | (transition, n) |
| SCOPE-OPENED | `transition`, `scope`, `k`, `guest`, `predecessors` | (history, k) |
| SCOPE-RECORD-ADMITTED | `transition`, `scope`, `record`, `receipt`, `vm`, `bios` | scope |
| PROVISION-RETIRED | `transition`, `scope`, `plan` | scope |
| SCOPE-CLOSED | `transition`, `scope`, `revision`, `kind` (enum `evidence`, `abandoned`), `document`, `supersedes` (chain or `none`) | (scope, revision) |
| CLOSURE-PRESERVED | `transition`, `scope`, `revision`, `dest`, `document` | (scope, revision) |
| SNAPSHOT-VERIFIED | `transition`, `from`, `to`, `to_chain`, `dest`, `digest` | (from, to) |
| HISTORY-VERIFIED / FINAL-PRESERVED | `transition`, `head_seq`, `head_chain`, `digest` | transition |
| FINAL-HANDOFF | `transition`, `continuation` (destination path), `last_segment`, `dest` | history |
| FINAL-CONTINUATION † | `history`, `handoff` (chain), `transition` | history |
| FINAL-SETTLED / FINAL-SURVIVOR-WRITTEN | `transition`, `digest` | history |
| RECOVERY-OPEN | `transition`, `recovers`, `recovers_chain`, `supersedes_recovery` or `none` | transition |
| FINALITY / FINALITY-PENDING | `transition`, `recovers`, `slots` (list `<slot>.<try>:<basis>`, basis enum `exited`, `job-terminal`, `boot-epoch`, `abandoned`, `not-initiated`) | (transition, recovers) |
| RECONCILED | `transition`, `recovers`, `slot`, `try`, `class` (enum `SETTLED-OK`, `NO-EFFECT`, `AMBIGUOUS`), `observed` | (recovers, slot, try) |
| TRANSITION-RESOLVED | `transition`, `recovers`, `settled`, `noeffect`, `ambiguous`, `remainder` (list of slots) | recovers |
| RECOVERY-CLOSED / RECOVERY-SUSPENDED | `transition`, `recovers` | transition |
| CORRECTION-PROPOSED | `transition`, `subject`, `condition`, `observed`, `preserved_path`, `preserved_sha256`, `recovery_record`, `finality`, `interpretation`, `evidence`, `result_state` | chain |
| CORRECTION-ADOPTED | `transition`, `proposal` (chain), `record` (owner record SHA-256) | proposal |

**Producer.** The executor holding the lock is the only producer. **Consumers.** The executor, recovery, `inspect`,
`history-report` and the projections. `GENESIS` has seq 1. A segment's SEGMENT-OPEN is always its first record,
except in segment 1.

### 20.4 R15 Delegate observation line (`OBS1`)

`OBS1|slot=<n>|try=<t>|kind=<kind>|phase=<phase>|<kind-specific fields>`, followed by LF, on the delegate's stdout.
`phase` is one of `pre`, `initiated`, `job`, `post` or `error`. Kind-specific fields:
- `initiated` lines carry `pid`, `start` and `job`;
- `post` lines carry `observed` (the SHA-256 of the canonical observation document the delegate also writes to the
  path named in the INTENT);
- `error` lines carry `code`.

Validation: §7, closed kinds and phases, and the order `pre` → `initiated` → `job`* → `post` | `error`.

### 20.5 R14 Canonical authority (`a_format=1`)

Key=value document with the base fields of §10.1, in that order:
`a_format`, `history`, `head`, `record`, `record_sha256`, `generation`, `stage`, `operation`, `scope`, `host`,
`workspace`, `guest`, `vm`, `bios`, `machine`, `receipt`, `schedule`, `predecessors`, `exec`, `limits`, `freshness`,
`valid_until`, `recovers`, `adopts`, `plan`, `transition`, `tplan`.

All keys are required. Inapplicable values are `none` (or `none-provision` / `none-closeout` for `schedule`). The
document is stored at `journal/a/<transition>.txt`. Its SHA-256 is `a` in TRANSITION-OPEN and in every record and
token of the transition. Derived fields are never part of it (§10.2).

### 20.6 R5 Guest records

| Record | Format and keys (order) | Producer | Notes |
|---|---|---|---|
| Epoch claim `E-<launch_seq>-<e>.claim` | `claim_format=1`; `kind=epoch`; `launch`; `launch_seq`; `epoch`; `secret_sha256` (= c_e); `boot`; `utc`; `uptime_ms`; `machine`; `bios` | Guest guard (G9 for the first phase of the epoch) | create-new; `force`; read back |
| Phase claim `P-<launch_seq>-<e>-<case>-a<n>-<phase>.claim` | `claim_format=1`; `kind=phase`; `launch`; `launch_seq`; `epoch`; `case`; `attempt`; `phase`; `operation`; `boot`; `pid`; `pstart`; `utc`; `uptime_ms`; `predecessor` (OUTCOME SHA-256 or `none`); `receipt` | Guest guard (G9) | Precedes every recorder effect |
| `OUTCOME-<phase>.txt` | `outcome_format=1`; `claim` (SHA-256 of the claim file); `outcome` (enum `success`, `failure`, `invalid`, `inconclusive`); `freeze` (enum `none`, `applied`, `released`, `unknown`); `members` (SHA-256 of the member listing) | Claiming process only | create-new |
| `STATUS` | `status_format=3`; `attempt`; `class` (enum as §15.2 terminal classes); `outcomes` (list of OUTCOME SHA-256) | Claim owner of the last phase | Replaces the v1/v2 STATUS |

Paths are relative to the evidence volume root. Attempt directories keep their existing layout.

### 20.7 R6 Launch medium and R6b activation medium (`medium_format=3`)

| | `MEDIUM.txt` (launch) | `ACTIVATION.txt` (activation) |
|---|---|---|
| Keys (order) | `medium_format=3`; `kind=launch`; `history`; `launch`; `launch_seq`; `vm`; `record` (file name and SHA-256); `schedule`; `receipt`; `launched` (file name of the exact LAUNCHED line bytes) | `medium_format=3`; `kind=activation`; `history`; `launch`; `epoch`; `attached` (file name of the exact ATTACHED line bytes); `epoch_record` (file name of the exact EPOCH-COMMITTED line bytes); `secret` (64 hex) |
| Other files | `record.txt`, `schedule.txt`, `enrolment.receipt`, `LAUNCHED.gj1` (exact bytes) | `ATTACHED.gj1`, `EPOCH.gj1` (exact bytes) |
| Content digest | SHA-256 of the canonical listing `<name>|<size>|<sha256>` per file, ascending by name | same |
| Forbidden | Any file not listed (unexpected file → G2 refusal) | same |

### 20.8 R7 Custody manifest (`custody_format=1`)

Header keys: `custody_format=1`, `history`, `scope`, `level` (enum `export`, `scope`). Then the line kinds of §15.3,
in the order given there, each as a `key=value` line whose value is a `|` composite in the field order of §15.3.

### 20.9 R8 Receipt (`receipt_format=3`)

| Item | Content |
|---|---|
| Fact | Owner-approved statement of preserved custody and of the retirement eligibility of sources; authoritative when its SHA-256 equals `GAS_GATEB_RETENTION_APPROVED` |
| Keys | `receipt_format=3`; `history`; `scope` (or `final`); `custody` (scope manifest SHA-256); `dest` (dest_identity SHA-256); `dest_volume`; `dest_disk`; `dest_marker`; `member` (repeated: `<dest path>|<size>|<sha256>`, ascending); `obligation` (repeated: `<attempt>|<class>|<disposition retain-source or ack:<id>>`); `ack` (repeated; fields per §16.4: `<id>|<attempt>|<class>|<disk id>|<vhdx path>|<size>|<vhdx sha256>|<preserved manifest sha256>|<missing listing sha256>|<unknown statement>|<consequence token>|<dest sha256>|<permitted plan-line digests>`) |
| Rules | An `obligation` with `ack:<id>` requires exactly one matching `ack`. An `ack` without an obligation is refused. `consequence` must equal the fixed token `IRREVERSIBLE-ONLY-SOURCE-REMOVAL`. |

### 20.10 R9 Retirement plan (`plan_format=3`)

Header: `plan_format=3`; `history`; `scope`; `kind` (enum `scoped`, `provision`, `final`); `receipt` (or `none` for
`provision`); `custody` (or `none`); `head`. Then `line=<n>|<line kind>|<fields of §17.2 joined by |>`, ascending by
`n` from 1 without gaps. The plan's line list is its TPLAN.

### 20.11 R10 Closure document (`closure_format=1`)

Keys: `closure_format=1`; `history`; `scope`; `revision`; `kind`; `supersedes`; `opened` (SCOPE-OPENED chain);
`launches` (list of LAUNCH-TERMINAL chains); `custody` (scope manifest SHA-256); `receipt`; `enrolment` (receipt
SHA-256 or `none` for an abandoned scope); `retirement` (TRANSITION-CLOSED chain); `obligations` (list or `none`);
`expect` (SHA-256 of the observed absence listing); `snapshot_to` (seq).

### 20.12 R11 Final closeout survivor (`final_format=1`)

Keys: `final_format=1`; `history`; `genesis` (chain); `prior`; `closures` (list `S<k>:<document sha256>`);
`handoff` (chain); `continuation` (destination path and SHA-256 at FINAL-SETTLED); `segments` (list
`<n>:<length>:<sha256>`); `workspace_id` (SHA-256 of the preserved bytes); `final_plan`; `final_receipt`;
`settled` (FINAL-SETTLED chain); `verified_at` (time). It is written create-new at `<dest>/<history>/FINAL-CLOSEOUT.txt`.

### 20.13 R13 Enrolment receipt (`enrolment_format=2`; external)

Keys: `enrolment_format=2`; `guest`; `vm` (host VMId); `bios` (SMBIOS UUID as reported by the guest, lowercase);
`machine` (machine digest); `observed_output` (SHA-256 of the exact printed bytes); `operator`; `witness`;
`boot_context` (enum `setup`); `executable` (`exec` tuple); `observed_at`. It is produced on the owner device; a
read-only copy is placed at `<workspace>/Enrolment/<guest>-<vm>.receipt`, and the exact bytes travel on M_L.

### 20.14 Other records

| Record | Contract |
|---|---|
| R4 Identity projection `vm-ids.<seq>.txt` | Existing `vm-ids.txt` grammar, derived from IDENTITY; non-authoritative (§8.9) |
| R16 TPLAN `tplan_format=1` | `slot=<n>|<kind>|<target or derivation rule>|<expected post-state>`, ascending; stored at `journal/tplan/<transition>.txt` |
| R17 Delegation stdin | Exactly four LF-terminated lines: `k=<64 hex>`, `intent=<exact INTENT line, percent-encoded>`, `at=<segment path>|<offset>`, `params=<kind-specific document SHA-256>`. Nothing else is accepted. |
| R18 `workspace.id` (`workspace_format=2`) | `workspace_format=2`; `history`; `volume` (UniqueId); `created_at` |
| Executor lock | An OS object; empty file; carries no history (§9.2) |
| Correction | Journal types CORRECTION-PROPOSED and CORRECTION-ADOPTED (§8.10, §20.3) |

---

## 21. Canonical byte vectors (SD-IR-07) [PROP]

These are **specification vectors**, not implemented fixtures. Every identity, digest and secret is **manufactured**:
`M(x)` denotes `SHA-256("manufactured:" + x)` and stands for a real digest. Nothing was executed against product or
`gateb` code. The digests below were computed over the exact bytes shown, each ending with one LF, using a local
hashing utility. A future implementation must reproduce them exactly in Java (host and guest) and, where PowerShell
consumes or produces the form, in PowerShell 5.1 and 7 [IMPL, tests TM-C01–C06].

### 21.1 Positive vectors

#### V-01 Provision authority (genesis, first scope)

```text
record_format=3
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=genesis
generation=1
stage=provision
operations=history-open,media,provision,setup
scope=S1-gasgb-linux
guest=gasgb-linux
schedule=none-provision
closures=none
prior=none
media=7d6740b115352ffdece555dbbd7b8e17534904108f13750d17dbc2ae1d11d2cf
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P1|600|120|30|1800
valid_until=2027-01-04T18:00:00.000Z
```

Bytes: 749. SHA-256: `2d795b88ec01d65b13640b07d9b8cfff8e0d6c06d49f8359a636e075c5b93aac`.

#### V-02 Record-stage authority

```text
record_format=3
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=41|eeedc4c34aaf8bbda426fa15dc83856bbb9dba974fa6df28cef380e5bc789c63
generation=3
stage=record
operations=export,preserve,record,resume,setup
scope=S1-gasgb-linux
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=8cbaf93c78fd5d514d8e5d2ce96a73ea4a9c67bffd85f724c521741bd96fa16d
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P1|600|120|30|1800
valid_until=2027-01-11T18:00:00.000Z
```

Bytes: 989. SHA-256: `5c8a045559acb8f9756d002da378c1c9c79ecfcc22b8515fdf6bfed5b1fce388`.

#### V-03 Successor provision authority (schedule-free)

```text
record_format=3
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=212|128c13c1b915adcd296aff0f788ab2128183e9542726c89a1077a87d39f228ad
generation=7
stage=provision
operations=media,provision,setup
scope=S2-gasgb-windows
guest=gasgb-windows
schedule=none-provision
closures=S1:a80eff46c4dfdf7175ad85d59418af35a37bf5204bde6eb162a253626031b9fc
media=5d605f3cb612f50af63187541725d648ffd4025cd40238bf5258e309d313a8aa
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P1|600|120|30|1800
valid_until=2027-02-01T18:00:00.000Z
```

Bytes: 853. SHA-256: `63478302c266a0668f395f416b54c38a88c2b57fb72b6220e8a1d921e6e8cb85`.

#### V-04 Recovery authority

```text
record_format=3
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=97|ca839e42ff8a6b10a46b0aea3008a9cb54e682c8750327d25585375d4497f18a
generation=4
stage=record
operations=reconcile
scope=S1-gasgb-linux
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=8cbaf93c78fd5d514d8e5d2ce96a73ea4a9c67bffd85f724c521741bd96fa16d
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P1|600|120|30|1800
valid_until=2027-01-05T18:00:00.000Z
recovers=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|0c64cb42de961eb44b6e8eced6aef9aeac41a8da80af276edaac829a5986b3b9
```

Bytes: 1074. SHA-256: `64c55133b800ea0720369d6953324423d72df52e6357e37900fba7cbe2f3294e`.

#### V-05 Canonical A (launch transition under V-02)

`record_sha256` is the SHA-256 of V-02 above, so the vector is internally consistent.

```text
a_format=1
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
head=41|eeedc4c34aaf8bbda426fa15dc83856bbb9dba974fa6df28cef380e5bc789c63
record=Authority/record-3.txt
record_sha256=5c8a045559acb8f9756d002da378c1c9c79ecfcc22b8515fdf6bfed5b1fce388
generation=3
stage=record
operation=record
scope=S1-gasgb-linux
host=8b0c87b5cbccd554b762aaf9e863824138c7a2ff9f00e2beee686dd940f2dcb2
workspace=ab4cac334b49a8d51d3f1ab31a56452bc3640043eb4557b8de17fcfb0c829729
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=8cbaf93c78fd5d514d8e5d2ce96a73ea4a9c67bffd85f724c521741bd96fa16d
predecessors=none
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P1|600|120|30|1800
valid_until=2027-01-11T18:00:00.000Z
recovers=none
adopts=none
plan=none
transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50
tplan=eebba802be110f82f3a4f963307da68568e5ee5f1bbf4a7c0dcc5497fe7166cc
```

Bytes: 1303. SHA-256: `39c6deda0902af1e8d7e9f87a871e65d22241bdf4f794cd2cd393f7f8db9e078`.

#### V-06 Journal INTENT (seq 55)

Lines V-06 to V-14 are one manufactured chain: each `prev` is the previous line's `c`. Seq 54's chain is the manufactured value `ca11ea0b2bd5df5e2e5a9d6bb7dae5631967bd6e3dc5370a26f3f235a7cd5716`.

```text
GJ1|55|ca11ea0b2bd5df5e2e5a9d6bb7dae5631967bd6e3dc5370a26f3f235a7cd5716|INTENT|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=7|try=1|kind=medium-attach|target=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|expect=attached:SCSI:0:62|uses=medium.launch|obs=12,13|delegate=2a89cd382debbf5b61e8b017bbaaf502675cc312969d2d1fc93f4cf65da5b053|initiate_before=2027-01-04T10:15:30.000Z|executor_pid=4312|executor_start=2027-01-04T10:01:02.345Z|a=39c6deda0902af1e8d7e9f87a871e65d22241bdf4f794cd2cd393f7f8db9e078|c=7a635e75ab0ed06ed51e3737500943fb97497af3ae76557ae89aff5c19a17a42
```

Bytes: 565. SHA-256: `f5b55d33e3b95db073d0820a6e1c38b41bc6dddf1f04279ab1930d6b5c419126`.

#### V-07 Launch registration LAUNCHED (seq 56)

Epoch secrets (manufactured): s_1 = `e7e20e4c2b0d866b18630dd90917401057583956dd5a43624d7f046546abddad`, s_2 = `a919c98d8f0b4b790134bdb9e2b73c3eb8fa4f526a556a8356e2e1ed2199806d`. `commitments` = SHA-256 of the 32 secret bytes (hex-decoded).

```text
GJ1|56|7a635e75ab0ed06ed51e3737500943fb97497af3ae76557ae89aff5c19a17a42|LAUNCHED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|launch=c0ffee00-1111-4222-8333-444455556666|launch_seq=1|vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|record=5c8a045559acb8f9756d002da378c1c9c79ecfcc22b8515fdf6bfed5b1fce388|schedule=8cbaf93c78fd5d514d8e5d2ce96a73ea4a9c67bffd85f724c521741bd96fa16d|receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe|epochs=2|commitments=fc4632c7773f57d2d1ff1f7a51e3ec80e1b26752fad20dd29baef6aa125e28d7,8a50e6046af2f84ba27e162723016ebe911b22f911b010a49aadfae27e6189cc|attempts=D-8-identity/a1,D-8-linux-exclusion/a1|c=f99ee03302d53ce8d825e8489d0f9f6f3d0304dd2801135fc4e4468d7fdc8438
```

Bytes: 711. SHA-256: `ebf297b3ba0e3688c91359f6cdf8039a2c111ad686ddafad56ba228802c5ac4e`.

#### V-08 Settlement SETTLED (seq 57)

```text
GJ1|57|f99ee03302d53ce8d825e8489d0f9f6f3d0304dd2801135fc4e4468d7fdc8438|SETTLED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=7|try=1|outcome=SETTLED|observed=1294c4d8d8d90f7192f5a916f62b21722a3357d4caa5204869ef3578d6a55e37|c=50a09d4a287436ab12f57256962a18cd3e68cf8740a4002dcad51bae2bbe327f
```

Bytes: 298. SHA-256: `aa643e44ddae6975d08f1dd5aa84cca15913f317431be0347aad681141cf4205`.

#### V-09 Attachment ATTACHED (seq 58)

```text
GJ1|58|50a09d4a287436ab12f57256962a18cd3e68cf8740a4002dcad51bae2bbe327f|ATTACHED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=7|launch=c0ffee00-1111-4222-8333-444455556666|vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|location=SCSI:0:62|iso=842fbec34a55384837d30e6b2bf7092bd519066950c920730258b93a7aa907eb|c=850100c02bfb8f509e4b7ab47c44f42368f8d507c4947142889c69b338e58365
```

Bytes: 375. SHA-256: `7ee79ae4cc336ee06053c41921b4f0a9b08a01f021fb4a8540b7ddb5526722ba`.

#### V-10 Activation EPOCH-COMMITTED (seq 59)

```text
GJ1|59|850100c02bfb8f509e4b7ab47c44f42368f8d507c4947142889c69b338e58365|EPOCH-COMMITTED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|launch=c0ffee00-1111-4222-8333-444455556666|epoch=1|operation=record|launched=f99ee03302d53ce8d825e8489d0f9f6f3d0304dd2801135fc4e4468d7fdc8438|attached=850100c02bfb8f509e4b7ab47c44f42368f8d507c4947142889c69b338e58365|committed_at=2027-01-04T10:16:00.000Z|not_after=2027-01-04T10:46:00.000Z|c=3ebcfed5abaaf0375fdf50296694498c69e1c3cc410de7ab8e0f58a9c5a0bf56
```

Bytes: 493. SHA-256: `86633383bcd3d51b2e9312db3f5af05d15b2ff5631dbf61707e85133f21aedb2`.

#### V-11 LAUNCH-TERMINAL (seq 60)

```text
GJ1|60|3ebcfed5abaaf0375fdf50296694498c69e1c3cc410de7ab8e0f58a9c5a0bf56|LAUNCH-TERMINAL|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|launch=c0ffee00-1111-4222-8333-444455556666|snapshot=dbda56ee4c4068cd42928fe1181fdfd91215d57a7871fc88b8a67f0b7257a482|state=TERMINAL|c=312321a937881027fea669e009ad58d976f340df5b3ed2391489c8b96317ee1c
```

Bytes: 336. SHA-256: `f04602e9c599045448b73e4700c1f9c0342f03b0bd1400955c9d969147a5b204`.

#### V-12 Preservation verification CUSTODY-VERIFIED (seq 61)

```text
GJ1|61|312321a937881027fea669e009ad58d976f340df5b3ed2391489c8b96317ee1c|CUSTODY-VERIFIED|transition=b2d4f6a8-1c3e-4a5b-9d7f-0a2c4e6a8b1d|n=4|dest=7b1835b67e2895713f1f2e074babd616f233b0712405eeb57a7e37abadb6ac96|members=7276a4abdaab3b431ce6cb309212e1185d2e067468cb513fb94c69d8f0ea358c|count=38|for_slot=11|c=7187a53cc33082677c304bde6c1722871717edc18316f288cb10ef6ad7023e2a
```

Bytes: 372. SHA-256: `bc94b49bf2e074f2213431c2c7bf3b5c008a95274ef1fbfef1a2897a0262b23b`.

#### V-13 SCOPE-CLOSED (seq 62)

```text
GJ1|62|7187a53cc33082677c304bde6c1722871717edc18316f288cb10ef6ad7023e2a|SCOPE-CLOSED|transition=d4e6a8b0-2c4e-4f6a-8b0d-2e4a6c8e0f2a|scope=S1-gasgb-linux|revision=1|kind=evidence|document=a80eff46c4dfdf7175ad85d59418af35a37bf5204bde6eb162a253626031b9fc|supersedes=none|c=5030617f89e522f89c1cee03a3e36254fe09f69ffdcecc0bd17b767c93a06fe7
```

Bytes: 336. SHA-256: `5f9b60dd0d553b9b0cf06313cddc7787bf9dbf22585f57253e1f07a86ecc70e7`.

#### V-14 CORRECTION-PROPOSED (seq 63)

```text
GJ1|63|5030617f89e522f89c1cee03a3e36254fe09f69ffdcecc0bd17b767c93a06fe7|CORRECTION-PROPOSED|transition=e5f7a9b1-3d5f-4a7b-9c1e-3f5a7b9c1d3e|subject=segment:000004:offset:1048576:length:217|condition=TORN-TAIL|observed=301,302|preserved_path=journal/000004.gj|preserved_sha256=50e2ccd1592f25abe917cef101f5c07084aceb3e489769b3c7c7a5c0b0588783|recovery_record=62852198c9654517398ac4cb2cb1850c064da688cfd94d4b6e82f3c233eadbf4|finality=303|interpretation=NOT-A-COMMITTED-RECORD|evidence=301,302,303|result_state=CONTINUE|c=5c371470c5dd26dbe817345e022820933a0c14f764f4bc03c7e5269e3d9254e3
```

Bytes: 583. SHA-256: `e84aa1549885209803133f6879518f3b2a82a8f3881a2a0df86b26e3c191f1e0`.

#### V-15 Activation medium descriptor ACTIVATION.txt

The guest checks SHA-256(hex-decode(secret)) = the first `commitments` element of V-07: `fc4632c7773f57d2d1ff1f7a51e3ec80e1b26752fad20dd29baef6aa125e28d7`.

```text
medium_format=3
kind=activation
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
launch=c0ffee00-1111-4222-8333-444455556666
epoch=1
attached=ATTACHED.gj1
epoch_record=EPOCH.gj1
secret=e7e20e4c2b0d866b18630dd90917401057583956dd5a43624d7f046546abddad
```

Bytes: 246. SHA-256: `1885b4ca09d88760cbc0a273b1f44b0cccc6ef7fd26217156cc83cdff193359a`.

#### V-16 Guest phase claim

```text
claim_format=1
kind=phase
launch=c0ffee00-1111-4222-8333-444455556666
launch_seq=1
epoch=1
case=D-8-identity
attempt=a1
phase=identity
operation=record
boot=3f9a1c2e-7b4d-4e8f-a1c3-5d7e9f1b3c5e
pid=1207
pstart=2027-01-04T10:19:41.112Z
utc=2027-01-04T10:19:41.230Z
uptime_ms=93117
predecessor=none
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
```

Bytes: 370. SHA-256: `9e1d123ee32f096e5122ff37eeac4ad9127d9f3a9af223da6e84ea48e6f2ba72`.

#### V-17 Unresolved-source acknowledgement line (receipt_format=3)

The unknown-population statement shows percent-encoding of space (%20) and `;` (%3B).

```text
ack=A1|D-8-linux-exclusion/a2|INTERRUPTED|6d1e3f5a-7b9c-4d1e-8f3a-5b7c9d1e3f5a|Guests/gasgb-linux-7b15bcd74b0735bfd22cc10fb8d2a645/evidence-7b15bcd74b0735bfd22cc10fb8d2a645.vhdx|4294967296|6c69d399dc5b510d658e99d2a6b627516a3b806e848af000d7ebc0c512102026|71ce05dc1144534d880ecb1aca757581620f64f44db38eee239c36526bfaa55c|5818b970c1f80209e9ea40b01bc7f6032ece763194921ad95ad01c02a2247e92|claims%20after%20snapshot%20seq%2087%20unknown%3B%20freeze%20state%20unknown|IRREVERSIBLE-ONLY-SOURCE-REMOVAL|7b1835b67e2895713f1f2e074babd616f233b0712405eeb57a7e37abadb6ac96|5f612f4f6158e978909e2a0b73b4d5d8fc7edc743a251f15c849c7b0930ebc36
```

Bytes: 624. SHA-256: `2cda161676a14377766a564a96330acc36d262e93b1ff60d32f69df985c10049`.

#### V-18 Final closeout survivor FINAL-CLOSEOUT.txt

```text
final_format=1
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
genesis=31a3bc9cf5fe1a228f0d370e5b0d8bb776a9b80be52e3305b9a8d3e176aaf4f1
prior=none
closures=S1:a80eff46c4dfdf7175ad85d59418af35a37bf5204bde6eb162a253626031b9fc,S2:511f54a3541486dbbf08582baa88055e3a4cab44fb27dc8c1cd12064b214bb9a
handoff=73753b9d949ca59430e14bcfc772b0df793a3fcf493f6dd7a7d7e9e6ec25923e
continuation=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6/final/final-000001.gj|6197d96201155fac0f5d082ac73b229201f39d9a22f2968066d5304adc0be4a4
segments=1:16777216:c8ceba0b9c91da6a8bd5023b4e725332235cf2a4eab803da355efe8a16b89c4b,2:9113040:aed4dc0c43a60195bee5fec01aa86440e741b8a8abdadf2b8a84e23fa774c3e7
workspace_id=ab4cac334b49a8d51d3f1ab31a56452bc3640043eb4557b8de17fcfb0c829729
final_plan=b3e9580d1a1a94e2803b322295b6ebc4c3431737366fa2230599b7ccc58f25f3
final_receipt=c1e4cdef873180f8ac37127c041c18d59b6bda1c894f931967f27b5b6657add7
settled=9c33d7d85d3e4686d6d4c6690f091789da6d160100b00fe6f98404ab88ea6cac
verified_at=2027-03-02T15:40:12.004Z
```

Bytes: 1002. SHA-256: `6d56e52b8bc9969ac4d46eaa2a08dd5825c2cbc8bf9229a9f562548903c56809`.

#### V-19 Delegate observation line (PowerShell → Java)

```text
OBS1|slot=7|try=1|kind=medium-attach|phase=initiated|pid=5120|start=2027-01-04T10:15:11.020Z|job=none
```

Bytes: 102. SHA-256: `980d8f1d5a814ed183edcafc4b0abd3ab07aeb5be290ea2dcb7ce1a0c03fb50f`.

#### V-20 UTF-8 path encoding

The path `logs/Müller notes.txt` is NFC; `ü` is UTF-8 C3 BC, written `%C3%BC`; the space is `%20`.

```text
member=D-8-identity/a1|logs/M%C3%BCller%20notes.txt|1204|fae962e52801622880447d2eb9b5c16ba9813bee6a1b84c76cb84fffe330831c
```

Bytes: 122. SHA-256: `e4a9fe11814a205b0aec292114aea7208f8896f90a6d3405c7cea7224f70e4e5`.

### 21.2 Negative vectors (each must be refused; no effect, no write)

| ID | Derived from | Mutation (exact) | Required refusal |
|---|---|---|---|
| NV-01 | V-01 | Line `stage provision` (no `=`) | Malformed line |
| NV-02 | V-01 | `valid_until` line removed | Missing required key |
| NV-03 | V-01 | `guest=gasgb-linux` appears twice | Duplicate key |
| NV-04 | V-01 | `stage` and `generation` lines swapped | Reordered keys |
| NV-05 | V-01 | `schedule=` + a SHA-256 with `stage=provision` | Conflicting shape: provision forbids a schedule |
| NV-06 | V-02 | `closures=none` added | Forbidden key for the record stage |
| NV-07 | V-01 | `record_format=4` | Unknown version |
| NV-08 | V-01 | `record_format=2`; or a `schedule_format=1` file supplied at the provision stage | Legacy operative input (§7.1) |
| NV-09 | V-06 | Prefix `GJ2` | Unknown journal version |
| NV-10 | V-20 | `%c3%bc` (lowercase hex) | Noncanonical escape |
| NV-11 | V-20 | `logs/M%C3%BCller%20notes.txt` written as `%6Cogs/…` (escaped unreserved `l`) | Noncanonical escape |
| NV-12 | V-20 | `u%CC%88` (decomposed ü) in place of `%C3%BC` | Non-NFC text |
| NV-13 | V-01 | Line terminator CR LF on any line | Forbidden byte (CR) |
| NV-14 | V-01 | Leading EF BB BF | Forbidden bytes (BOM) |
| NV-15 | V-01 | Final LF missing; or an extra empty line at the end | Framing |
| NV-16 | V-20 | Path `logs/../a1/x.txt` | Path segment `..` |
| NV-17 | receipt | Two `member` paths `Logs/A.txt` and `logs/a.txt` | Case-fold collision |
| NV-18 | V-02 | `vm=5B0C7E1A-…` (uppercase GUID) | Noncanonical identifier |
| NV-19 | V-06 | `slot=07` | Leading zero |
| NV-20 | V-06 | One hex digit of `c=` changed | Chain mismatch |
| NV-21 | V-07 | `prev` replaced by a chain other than V-06's `c` | Chain discontinuity |
| NV-22 | V-07 | Seq 58 instead of 56 | Sequence gap |
| NV-23 | V-07 | A second LAUNCHED with the same `vm` and `launch_seq=1` | Uniqueness conflict (CONFLICTING-APPEND) |
| NV-24 | V-05 | `recovers=` line absent | Missing required key (A has every key) |
| NV-25 | V-04 | `operations=cleanup,reconcile` | `reconcile` must stand alone |
| NV-26 | V-15 | `secret` whose SHA-256 differs from the first commitment of V-07 | Guest G5 refusal |
| NV-27 | V-16 | `predecessor=` an OUTCOME digest from another launch | Guest G8 refusal (splicing) |
| NV-28 | V-17 | `consequence` token altered | Receipt refusal |
| NV-29 | V-01 | `prior=` given as an empty value | Empty value: `none` required |
| NV-30 | V-02 | `plan=none` added (optional key with value `none`) | `none` is never a valid optional value |
| NV-31 | V-19 | `phase=post` before `phase=initiated` | Observation order |
| NV-32 | V-19 | An extra field `note=x` | Unknown field |

---

## 22. Integrated lifecycle and transition table (DR-08) [PROP]

Revision 1's S00–S24, P1–P2 and T01–T20 are **replaced**. Old state counts are not kept for appearance (§31 and the
traceability document map them). All states are derived from committed journal records (§8). **Historical facts**
(records) are kept separate from **current authorization** (the A of an open transition, which exists only while the
transition is open).

### 22.1 Scope and history states

| State | Derived from | Meaning |
|---|---|---|
| H0 NO-HISTORY | No GENESIS; destination holds only `prior` histories | Genesis possible |
| H1 HISTORY-OPEN | GENESIS | — |
| S-OPEN | SCOPE-OPENED (k) | Provisioning in progress |
| S-PROVISIONED | IDENTITY (vm, disks), every provisioning slot SETTLED | Setup possible |
| S-RECORD | SCOPE-RECORD-ADMITTED | Recording authority in force for the scope |
| S-LAUNCH | A LAUNCHED not yet LAUNCH-TERMINAL (launch states L0–L11, §13.4) | — |
| S-QUIESCENT | Every launch TERMINAL (or AMBIGUOUS-resolved) | Export possible |
| S-EXPORTED | EXPORT-SETTLED (any `x`), scope custody manifest computed | — |
| S-PRESERVED | PRESERVED-COPY for the whole custody + receipt approved (owner channel) | Retirement plan derivable |
| S-RETIRING | A `cleanup` transition open or resolved with a remainder | — |
| S-RETIRED | Retirement TRANSITION-CLOSED, every slot SETTLED-OK, `expect` assertions hold | — |
| S-CLOSED | SCOPE-CLOSED (latest revision) | Status 4 (§18.5) |
| S-VERIFIED | CLOSURE-PRESERVED + SNAPSHOT-VERIFIED + owner `closures=` in a later record | Statuses 5–6 |
| P-RETIRING / P-RETIRED | `retire-provision` transition / PROVISION-RETIRED | Abandoned provision |
| S-ABANDONED-CLOSED | SCOPE-CLOSED `kind=abandoned` | — |
| F-PRESERVED | FINAL-PRESERVED | — |
| F-HANDED-OFF | FINAL-HANDOFF + FINAL-CONTINUATION | Destination journal authoritative |
| F-SETTLED | FINAL-SETTLED + FINAL-SURVIVOR-WRITTEN | — |
| F-ACKNOWLEDGED | Owner register entry | Terminal |
| X-OPEN | A transition open without close, stop or resolution | Only `reconcile` |
| X-SUSPENDED | RECOVERY-SUSPENDED (finality pending) | Only `reconcile` |
| Q-QUARANTINED | CORRECTION-ADOPTED with `result_state=QUARANTINED` | Preservation and owner-decided retirement only |

**Effect-level states** (per TPLAN slot, orthogonal):

PLANNED → INTENDED → (ABANDONED | INITIATED | NOT-INITIATED) → (SETTLED | NO-EFFECT | OUTSTANDING) →, after
recovery, RECONCILED (SETTLED-OK | NO-EFFECT | AMBIGUOUS).

### 22.2 Transition table

Every transition has the same exclusive owner, the executor holding the lock (§9). The commitment boundary of every
effect is §11.2 C5–C8, and every transition starts with TRANSITION-OPEN and ends with TRANSITION-CLOSED or STOPPED.

| T | Transition | Source → result | Authority (stage / operation) | Required records before | Exact preconditions | Permitted effects (EI) | Settlement |
|---|---|---|---|---|---|---|---|
| T01 | Genesis | H0 → H1 | provision / `history-open` | none (destination listing) | §18.2 genesis preconditions; lock held | EI-01, EI-02, EI-03 | GENESIS; `workspace.id` SETTLED |
| T02 | Scope open and provision | H1 or all prior scopes S-VERIFIED → S-OPEN → S-PROVISIONED | provision / `provision`, `media` | GENESIS; for k > 1, every SCOPE-CLOSED and CLOSURE-PRESERVED in the expected population | Pin valid; `closures=` equals the derived list; predecessor resources observed absent | SCOPE-OPENED; EI-04 to EI-10 | IDENTITY records; slots SETTLED |
| T03 | Setup | S-PROVISIONED → S-PROVISIONED | provision or record / `setup` | IDENTITY | V(Off); no launch medium attached | EI-09, EI-11, EI-12, EI-13 | STARTED/OBSERVED-STATE Off |
| T04 | Provision retirement | S-OPEN or S-PROVISIONED → P-RETIRED → S-ABANDONED-CLOSED | provision / `retire-provision` (alone) + plan | No SCOPE-RECORD-ADMITTED, LAUNCHED or EXPORT-OPEN in the scope; no OUTSTANDING | Plan population positively attributed (§12.5) | Plan lines (§17.2) | PROVISION-RETIRED; then T14 (`kind=abandoned`) |
| T05 | Record admission | S-PROVISIONED → S-RECORD | record / `setup` | IDENTITY; enrolment receipt verified by the owner | §14.4 host admission | Enrolment-copy place (EI-40 class, create-new) | SCOPE-RECORD-ADMITTED |
| T06 | Launch open | S-RECORD or S-QUIESCENT → S-LAUNCH (L3) | record / `record` | SCOPE-RECORD-ADMITTED; earlier launches TERMINAL | Attempts not registered before; `launch_seq` next; ≤ L_max | EI-14, EI-15, EI-16 | LAUNCHED, MEDIUM-BUILT, ATTACHED |
| T07 | Epoch activation | L3 or L8 → L6 | record / `record` (e = 1) or `resume` (e > 1); the same transition as T06 | ATTACHED; EPOCH-ENDED of e−1 | e ≤ E_max; V(Off) | EI-17 to EI-20 | EPOCH-COMMITTED, ACTIVATION-ATTACHED, STARTED |
| T08 | Epoch end | L6 → L8 | (same transition) | STARTED | — | EI-21 | EPOCH-ENDED |
| T09 | Launch terminal | L8 → L9; S-LAUNCH → S-QUIESCENT | (same transition) or a later ordinary transition after recovery | EPOCH-ENDED of the last epoch | V(Off) | EI-23 to EI-27 | CLAIM-SNAPSHOT, DETACHED ×2, LAUNCH-TERMINAL |
| T10 | Export | S-QUIESCENT → S-EXPORTED | record / `export` | LAUNCH-TERMINAL for every launch | V(Off, not Saved); x ≤ X_max | EI-24 to EI-26, EI-28 to EI-30 | EXPORT-SETTLED |
| T11 | Preservation | S-EXPORTED → S-PRESERVED (after owner approval) | record / `preserve` | EXPORT-SETTLED; scope custody manifest | Destination identity observed | EI-31, EI-32, EI-44 | PRESERVED-COPY, RECEIPT-WRITTEN; owner approval |
| T12 | Scoped retirement | S-PRESERVED → S-RETIRED | record / `cleanup` + plan | Approved receipt; PLAN-WRITTEN; owner record names `plan=` | Custody C before each source-removal slot; V preconditions | EI-33, EI-34, EI-36 to EI-41 | TRANSITION-CLOSED; `expect` assertions |
| T13 | Scope closure | S-RETIRED or P-RETIRED → S-CLOSED or S-ABANDONED-CLOSED | record or provision / `close-scope` | Eligibility (§18.5 status 3) | No open item in the scope | EI-42, EI-44 | SCOPE-CLOSED, CLOSURE-PRESERVED, SNAPSHOT-VERIFIED |
| T14 | Closure verification | S-CLOSED → S-VERIFIED | Owner action; consumed by T02 or T15 through `closures=` | CLOSURE-PRESERVED | Owner verifies the document on the owner device | none | The next authority's `closures=` |
| T15 | Final preservation | All S-VERIFIED → F-PRESERVED | closeout / `final-preserve` | Every SCOPE-CLOSED verified | F1 | EI-31, EI-32, EI-44 | HISTORY-VERIFIED, FINAL-PRESERVED, RECEIPT-WRITTEN |
| T16 | Final closeout | F-PRESERVED → F-HANDED-OFF → F-SETTLED | closeout / `final-closeout` + plan + final receipt | Final receipt approved; PLAN-CONFIRMED | §19.3 F5 to F9 | EI-45 to EI-49 | FINAL-SETTLED, FINAL-SURVIVOR-WRITTEN |
| T17 | Owner acknowledgement | F-SETTLED → F-ACKNOWLEDGED | Owner register | Survivor | §19.6 verification | none | Register entry |
| T18 | Recovery | X-OPEN → resolved (or X-SUSPENDED) | as original / `reconcile` with `recovers=` | Open transition | Lock; §12.3 R1, R2 | `observe` only | TRANSITION-RESOLVED, RECOVERY-CLOSED |
| T19 | Remainder | Resolved → as the original transition's result | as original + `after=` | TRANSITION-RESOLVED | TPLAN = remainder (or a new owner plan) | Those of the original kind | As the original |
| T20 | Correction | any → CONTINUE, QUARANTINED or SUPERSEDED | as applicable / `reconcile`, then an authority with `adopts_correction` | CORRECTION-PROPOSED | §8.10 | none | CORRECTION-ADOPTED |
| T21 | Export retry | S-EXPORTED (`bytes=incomplete`) → S-EXPORTED | record / `export` | EXPORT-SETTLED x | x + 1 ≤ X_max | as T10 into `x+1` | EXPORT-SETTLED x+1 (x retained) |

**Failure, interruption and prohibited alternatives:**

| T | Failure (no effect begun) | Interruption → recovery | Prohibited alternatives |
|---|---|---|---|
| T01 | Refuse; nothing written | Partial genesis → genesis `reconcile` (§12.7) | Creating `workspace.id` before GENESIS |
| T02 | Refuse before SCOPE-OPENED | T18 → T19 or T04 | Supplying predecessors instead of deriving them; validating predecessors later |
| T03 | Refuse | T18 | Starting with launch media attached |
| T04 | Refuse; resources preserved | T18 → T19 | Name, path or time attribution; deleting unattributed resources |
| T05 | VERIFICATION-FAILED | T18 | Host-only receipt reference |
| T06 | Refuse | T18 → launch UNACTIVATED → T19 (detach) | Reusing a registered attempt; a medium built before LAUNCHED |
| T07 | ABANDONED or STOPPED | T18; secrets lost → no further epoch | Start as activation; `Restart-VM` |
| T08 | — | T18 | Stopping under withdrawn authority |
| T09 | Refuse | T18 → T19 | Terminal without a read-only snapshot |
| T10 | Refuse | T18; partial `x` retained | Overwriting an export; export with an open launch |
| T11 | Refuse | T18; partial destination copies retained | Git-backed retention |
| T12 | Custody failure → stop | T18 → T19 | `Remove-VM` with snapshots; retiring an unresolved source without `ack` |
| T13 | Refuse | T18 | Closing with a retained source or an open item |
| T15 | Refuse | T18 | — |
| T16 | Custody failure → stop | §19.5 | Deleting a verification input before its replacement is verified; appending to the workspace journal after handoff |
| T18 | FINALITY-PENDING → X-SUSPENDED | Interrupted recovery → T18 with `supersedes_recovery` | Mutation inside recovery; classification without finality |
| T19 | Refuse | T18 | Automatic retry of AMBIGUOUS slots |
| T20 | — | T18 | Editing or truncating journal bytes |
| T21 | Refuse at X_max | T18 | Deleting `x` |

### 22.3 Transition ↔ record ↔ invariant cross-reference

| T | Records written (R3 types unless noted) | Records consumed | Invariants (§24) |
|---|---|---|---|
| T01 | GENESIS, TRANSITION-OPEN/CLOSED, INTENT/SETTLED, R18 | R1 | I-1, DI-12, DI-14 |
| T02 | SCOPE-OPENED, IDENTITY, INTENT/INITIATED/SETTLED, RESOURCE-OBSERVED | R1, journal | I-1, I-6, DI-6, DI-11, DI-13, DI-14 |
| T03 | STARTED, OBSERVED-STATE | R1 | I-2, I-6 |
| T04 | PROVISION-RETIRED, plan slots | R1, R9 | I-5, DI-8, DI-11 |
| T05 | SCOPE-RECORD-ADMITTED | R1, R13 | DI-3 |
| T06 | LAUNCHED, MEDIUM-BUILT, ATTACHED | R1, R2, R13 | I-3, DI-2, DI-15 |
| T07 | EPOCH-COMMITTED, ACTIVATION-ATTACHED, STARTED | journal | I-3, I-6, DI-2, DI-15, DI-16 |
| T08 | EPOCH-ENDED | — | I-6 |
| T09 | CLAIM-SNAPSHOT, DETACHED, LAUNCH-TERMINAL | R5 (read-only) | I-4, DI-2 |
| T10 | EXPORT-OPEN, MEMBER-COPIED, EXPORT-SETTLED, R7 | R5, journal | I-4, DI-7 |
| T11 | PRESERVED-COPY, RECEIPT-WRITTEN, SNAPSHOT-VERIFIED, R8 | R7 | I-5 |
| T12 | PLAN-WRITTEN, PLAN-CONFIRMED, CUSTODY-VERIFIED, slots, R9 | R8 | I-5, DI-5, DI-8, DI-17 |
| T13 | SCOPE-CLOSED, CLOSURE-PRESERVED, R10 | journal, R7, R8 | DI-6, DI-7 |
| T15 | HISTORY-VERIFIED, FINAL-PRESERVED | journal, R10 | DI-18 |
| T16 | FINAL-HANDOFF, FINAL-CONTINUATION, FINAL-SETTLED, FINAL-SURVIVOR-WRITTEN, R11 | R9, R8 | I-5, DI-17, DI-18 |
| T18 | RECOVERY-OPEN, FINALITY, RECONCILED, TRANSITION-RESOLVED, RECOVERY-CLOSED | journal | I-8, DI-9, DI-10 |
| T19 | as the original | TRANSITION-RESOLVED | I-8, DI-9 |
| T20 | CORRECTION-PROPOSED/ADOPTED | journal | I-8, DI-12 |
| T21 | as T10 | EXPORT-SETTLED | I-4 |

**Checks against the DR-08 prohibitions.** No transition:
- requires a record that cannot yet exist: LAUNCHED precedes M_L, and EPOCH-COMMITTED precedes M_A;
- consumes an inadmissible schedule: provision and closeout carry `none-*`;
- depends on expired authority: C4/F4 apply on every slot;
- allows an uncommitted effect: C5;
- permits unsafe replay: G7, uniqueness keys;
- conceals an unresolved attempt: §15.2, the receipt obligation, and closure;
- conceals an outstanding task: OUTSTANDING blocks all but T18;
- retires verification inputs early: §19.3;
- creates a successor before closure: T02 preconditions.

---

## 23. Worked lifecycle traces (DR-09) [PROP; manufactured; nothing executed]

All identities are manufactured (§21): history `0f1e2d3c-…`, Linux VM `5b0c7e1a-…`, Windows VM `9a8b7c6d-…`
(manufactured). Journal sequence numbers are illustrative and increase monotonically. "Gen" is the authority
generation.

### 23.1 Trace A: cold Linux-to-Windows succession

| # | Step | Authority (gen; stage / ops) | Authoritative records (type, illustrative seq) | State transition | History relationship |
|---|---|---|---|---|---|
| 1 | First history bootstrap | Gen 1; provision / `history-open,media,provision,setup`; `history_head=genesis`, `prior=none` (V-01) | GENESIS (1), TRANSITION-OPEN (2), OWNER-OBSERVED, INTENT/SETTLED `workspace.id` (3–8) | H0 → H1 | Root of the chain; destination holds no history |
| 2 | Linux provision authority | Gen 1, as above | TRANSITION-OPEN carries A with `predecessors=none` | — | The same transition as step 1, or a new one pinned at seq 8 |
| 3 | Workspace and guest provisioning | Gen 1 | SCOPE-OPENED S1 (9); per slot OBSERVATION, RESOURCE-OBSERVED, INTENT, INITIATED, SETTLED (10–40); IDENTITY vm/disks (tag, nonce paths) | H1 → S1 S-OPEN → S-PROVISIONED | IDENTITY bound by tags; `vm-ids.9.txt` projection |
| 4 | Setup | Gen 1 / `setup` | INTENT/STARTED; OBSERVED-STATE Off (guest-initiated); DVD detach SETTLED (41–52) | S-PROVISIONED | — |
| 5 | Witnessed enrolment | No host transition; the observation occurs during the step-4 setup boot | External R13 receipt (owner device) | — | Outside the journal; noncircular (§14.2) |
| 6 | Exact receipt binding | Gen 3; record / `setup` (V-02 shape) naming `receipt`, `machine`, `vm`, `bios`; pin seq 52 | Enrolment-copy INTENT/SETTLED; SCOPE-RECORD-ADMITTED (53–58) | → S-RECORD | The owner pin includes the whole provision history |
| 7 | Record-stage authority | Gen 3 / `record,resume,export,preserve,setup` | TRANSITION-OPEN with V-05 A | — | — |
| 8 | Launch registration | Gen 3 / `record` | LAUNCHED (V-07 shape; seq 60): launch_seq 1, attempts `D-8-identity/a1`, `D-8-linux-exclusion/a1`, commitments c_1, c_2 | → L0 | — |
| 9 | Medium construction and attachment | Gen 3 | MEDIUM-BUILT launch (62); INTENT (V-06 shape) / INITIATED / SETTLED (63–65); ATTACHED (66) | L1 → L3 | Attachment settled before any secret leaves memory |
| 10 | Durable activation | Gen 3 | EPOCH-COMMITTED e=1 (67, F2 designated); MEDIUM-BUILT activation; ACTIVATION-ATTACHED; STARTED (68–75) | L4 → L6 | The M_A bytes contain frames 66 and 67 |
| 11 | Guest phase claims | Guest guard | Guest `E-1-1.claim`; `P-1-1-D-8-identity-a1-identity.claim` (V-16); subsequent phase claims | — | The guest register mirrors launch and epoch |
| 12 | Evidence-producing effects | Guest recorders after G9 | Attempt members; OUTCOME `success` for D-8-identity/a1. D-8-linux-exclusion/a1 phase 2 claim; the guest reboots unexpectedly → claim without OUTCOME | — | The host observes no state change (the guest stays Running): the reboot is invisible to the host. In-guest: epoch 1 refused for the new boot. |
| 13 | Terminal launch | Gen 3 | EPOCH-ENDED (guest shutdown observed); read-only mount, CLAIM-SNAPSHOT, unmount; DETACHED ×2; LAUNCH-TERMINAL (80–95) | L6 → L9; S-LAUNCH → S-QUIESCENT | Epoch 2 was never committed, so c_2's secret is discarded |
| 14 | Export, including an adverse attempt | Gen 3 / `export` | EXPORT-OPEN x1; MEMBER-COPIED; EXPORT-SETTLED `bytes=complete` (96–110). Custody manifest: `D-8-identity/a1 COMPLETE`, `D-8-linux-exclusion/a1 INTERRUPTED` (freeze `unknown`) | → S-EXPORTED | — |
| 14a | Second launch for the interrupted case | Gen 3 / `record` | LAUNCHED launch_seq 2, attempt `D-8-linux-exclusion/a2` … LAUNCH-TERMINAL; export x2 `complete` (x1 retained) | → S-EXPORTED | Retry is a new attempt and a new export attempt; a1 stays adverse |
| 15 | Independent preservation | Gen 3 / `preserve` | PRESERVED-COPY; scope custody manifest; RECEIPT-WRITTEN (receipt_format=3, obligation `D-8-linux-exclusion/a1 INTERRUPTED ack:A1` with the V-17 shape); SNAPSHOT-VERIFIED 1..140; owner sets the retention variable | → S-PRESERVED | The destination holds the journal prefix to 140 |
| 16 | Exact scoped retirement | Gen 5; record / `cleanup`; `plan=<scoped plan>` | PLAN-WRITTEN, PLAN-CONFIRMED; per slot: dvd-detach, vm-unregister (expect-config, no snapshot), disk (system), disk (evidence; CUSTODY-VERIFIED ≤ 30 s, ack A1), medium files, export dirs (custody), enrolment copy (custody), dirs; TRANSITION-CLOSED (141–205) | → S-RETIRED | — |
| 17 | Durable Linux closure | Gen 5 / `close-scope` | SCOPE-CLOSED S1 rev 1 (V-13 shape); closure document; CLOSURE-PRESERVED; SNAPSHOT-VERIFIED 1..212 | → S-CLOSED | — |
| 18 | Complete predecessor verification | Owner verifies the closure document; Gen 7 record pins head 212 with `closures=S1:<digest>` (V-03) | TRANSITION-OPEN: derived list {S1} equals `closures=`; predecessor resources observed absent | S1 → S-VERIFIED | The pin makes the S1 history owner-attested |
| 19 | Schedule-free Windows successor provision | Gen 7; provision / `media,provision,setup` | SCOPE-OPENED S2 (`predecessors=` digest of {S1}); provisioning slots; IDENTITY (213–260) | S2 S-OPEN → S-PROVISIONED | Successor chained after S1 closure; nothing adopted |
| 20 | Windows enrolment and recording | Gen 9 (record admission, receipt Windows); Gen 9 launches with `record` epoch 1 and `resume` epoch 2 (cold restart between) | SCOPE-RECORD-ADMITTED S2; LAUNCHED (epochs 2); EPOCH-COMMITTED 1/2; claims; LAUNCH-TERMINAL | → S-QUIESCENT | — |
| 21 | Windows export and preservation | Gen 9 / `export`, `preserve` | EXPORT-SETTLED x1; PRESERVED-COPY; receipt; SNAPSHOT-VERIFIED | → S-PRESERVED | — |
| 22 | Windows scoped retirement | Gen 11 / `cleanup` + plan; then `close-scope` | Slots; SCOPE-CLOSED S2; CLOSURE-PRESERVED; SNAPSHOT-VERIFIED 1..420 | → S-CLOSED → S-VERIFIED (owner) | — |
| 23 | Final closeout eligibility | Owner verifies S2; every scope S-VERIFIED; no open item | Derived | Eligible for T15 | The expected population {S1, S2} is complete up to the pin |

### 23.2 Trace B: final closeout

| # | Step | Authority | Records (where) | Result |
|---|---|---|---|---|
| B1 | Complete history discovery | Gen 13; closeout / `final-preserve`; pin 420; `closures=S1:…,S2:…` | HISTORY-VERIFIED (workspace): GENESIS..420 valid; scopes {S1, S2} closed and verified | — |
| B2 | Continuing custody obligations | Gen 13 | CUSTODY-VERIFIED for every scope custody manifest (S1 obligation A1 retired under its ack; S2 none) | No open obligation |
| B3 | Shared-resource population | Gen 13 | OBSERVATION: `ISO/` installation media (2), projections, journal segments 1–2, `workspace.id`, workspace directories | Population fixed |
| B4 | Final preservation | Gen 13 | PRESERVED-COPY `final/` (journal 1..h, `workspace.id` bytes, projections, history report); SNAPSHOT-VERIFIED; FINAL-PRESERVED; final receipt RECEIPT-WRITTEN; owner approval | F-PRESERVED |
| B5 | External survivor (handoff) | Gen 15; closeout / `final-closeout`; `plan=`, `final_receipt=` | After F5: FINAL-HANDOFF (workspace, last workspace record); destination copy of segments verified; FINAL-CONTINUATION (destination seq h′+1) | F-HANDED-OFF |
| B6 | Exact final retirement authority and plan | Gen 15 | PLAN-CONFIRMED (workspace, before handoff) | — |
| B7 | Retirement of shared objects | Gen 15 | ISO and projection slots before handoff; journal segments, `workspace.id` and directories after handoff (destination journal), each with CUSTODY-VERIFIED | — |
| B8 | Lock and marker handling | — | The lock is held throughout and released at process exit (F10); the durable marker (open transition) closes with TRANSITION-CLOSED in the destination continuation | — |
| B9 | Workspace identity disposition | Gen 15 | `workspace.id` deleted last (custody against the F2 copy) | Workspace absent |
| B10 | Final settlement | Gen 15 | FINAL-SETTLED; FINAL-CLOSEOUT.txt (V-18 shape); FINAL-SURVIVOR-WRITTEN; TRANSITION-CLOSED (destination) | F-SETTLED |
| B11 | Owner acknowledgement | Owner | Register entry naming the survivor digest | F-ACKNOWLEDGED |
| B12 | Independent verification after removal | Any verifier with the destination and the register | §19.6 checks | Verifiable |

### 23.3 Interruption branches (both traces)

Each branch names the point, what the journal shows, and the only permitted continuation. **No branch resumes an
ambiguous effect or discards history.**

| # | Interruption type | Trace A instance | Trace B instance | Journal shows | Continuation |
|---|---|---|---|---|---|
| IB-1 | Before intent | Step 9: resource observation for the M_L build shows the floor breached | B7: CUSTODY-VERIFIED fails for segment 1 | OBSERVATION; TRANSITION-STOPPED `resource` / VERIFICATION-FAILED | New transition after the cause is resolved; nothing to reconcile |
| IB-2 | After intent, before initiation | Step 10: EPOCH-COMMITTED written, then the activation-attach INTENT; C7 finds W_des exceeded | B7: INTENT for deleting `workspace.id`; C7 finds the owner state indeterminate | INTENT + ABANDONED | Non-initiation established; new transition (new epoch requires a new launch, because secrets are memory-only per supervisor) |
| IB-3 | During the external effect | Step 3: delegate dies during VM define (class J) | B7: delegate dies during a segment delete (class P) | INTENT, INITIATED, no settlement | T18: FINALITY (job terminal or boot epoch / delegate exited) → RECONCILED by tag or path; never retried automatically |
| IB-4 | After the effect, before settlement | Step 16: VM unregistered, executor killed before SETTLED | B5: destination continuation written, executor killed | INTENT/INITIATED; resource absent or present | T18 classifies SETTLED-OK only with attribution and finality; remainder via T19 |
| IB-5 | During journal commitment | Step 8: power loss while writing LAUNCHED | B10: torn FINAL-SETTLED in the destination continuation | Torn tail | T18 + CORRECTION `TORN-TAIL`; the torn LAUNCHED is not a record, so no medium could exist (medium follows LAUNCHED W5); FINAL-SETTLED is re-written by a new transition |
| IB-6 | During independent preservation | Step 15: destination disconnected mid-copy | B4: partial `final/` copy | PRESERVED-COPY absent; partial destination files | Partial files preserved and named; recopy to new paths; no receipt until complete |
| IB-7 | During retirement | Step 16: custody check fails before the evidence-disk slot | B7: segment 2 deleted, executor dies | Earlier slots SETTLED; stop or INTENT open | Stop → new plan for the remainder; or T18 → T19 |
| IB-8 | During closure | Step 17: SCOPE-CLOSED committed, document write interrupted | B10: FINAL-SETTLED committed, survivor partial | SCOPE-CLOSED without CLOSURE-PRESERVED | T18; a new close transition writes the document to a new name; status 5 not reached until preserved |
| IB-9 | During authority replacement | Step 12: owner issues gen 4 while epoch 1 is running | B7: owner replaces gen 15 mid-tail | OWNER-STATE `replaced` | No new effect; the guest bounded by `not_after`; in-flight slot settles; TRANSITION-STOPPED; continuation under the new authority (T19) |
| IB-10 | During exclusive recovery acquisition | Step 3 recovery: two operators start `reconcile` | B5 recovery: recovery executor dies after RECOVERY-OPEN | One `tryLock` succeeds; the other refuses. An open RECOVERY-OPEN. | The second refuses with no write; the interrupted recovery is superseded by a new T18 naming `supersedes_recovery` |

---

## 24. Invariants (DR-10) [PROP]

Every invariant is **proposed**. None is enforced until a future implementation establishes it at the named boundary
and an independent review verifies it.

### 24.1 Governing invariant families (preserved: I-1 to I-8)

| ID | Statement | Governing basis | Authoritative record | Enforcing component | Transitions | Refusal | Recovery | Verification |
|---|---|---|---|---|---|---|---|---|
| I-1 Stage and lifecycle authority | Every transition occurs inside an explicitly authorized stage, operation, scope and guest | R-1; D4-45 CP-04 | R1; A (R14) | Executor C2; guest G3 | all | Refuse; nothing written beyond VERIFICATION-FAILED | Issue the correct authority | U, I tests (TM-N03, N06, N33) |
| I-2 Confinement | No effect escapes the exact guest, machine, medium, operation, resource or evidence scope | R-1; FC-05/06 | A; TPLAN (R16); IDENTITY | Executor C1/C3; delegate target check; guest G4/G8 | T02–T16 | Refuse the slot | §12 | I, F tests (TM-N15, N27) |
| I-3 Immutable execution identity | A and the bound derived fields cannot be substituted after TRANSITION-OPEN | D4-43 CP-04; FC-05 | TRANSITION-OPEN; MEDIUM-BUILT | Executor C2 per slot; guest G3/G5 | all | VERIFICATION-FAILED → stop | New transition | TM-N06 |
| I-4 Completeness | Every registered attempt and member remains attributable, including adverse and interrupted ones | D4-44 CP-02; D4-45 CP-02 | LAUNCHED; R5; R7 | Export population; receipt; closure | T09–T13, T21 | Refuse closure; export marked incomplete | Classify, never erase | TM-N11, N24, N36 |
| I-5 Preservation before deletion | Retiring an evidence-bearing source requires approved preservation, adjacent custody and exact retirement authority (including unresolved acknowledgement) | D4-44-IR-02; R-7; DIR AA | R8; CUSTODY-VERIFIED; R9 | Executor C3 (C) | T12, T16 | Stop before the slot | New receipt or plan | TM-N12, N13, N37 |
| I-6 Adjacent resource and authority commitment | Every effect is initiated under a fresh valid A and adjacent resource state, within the initiation deadline | D4-43-IR-03; R-2; DIR Z | OWNER-OBSERVED; RESOURCE-OBSERVED; INTENT | Executor C2–C7; delegate deadline | all | ABANDONED or STOPPED | T18 / T19 | TM-N07, N08, N38–N40 |
| I-7 Installer and preparation prerequisites | Accepted installer, distribution, identity, migration, layout, staging and execution prerequisites remain effective | Governing supplement; GAS-P4-008 | Governing documents | Unchanged components | outside | — | — | No change (§32.1) |
| I-8 Interruption and recovery | Interruption never creates an authorized successor, erases unresolved state or converts ambiguity into success | D4-45 CP-05; DIR AE | Journal; RECONCILED; CORRECTION | Executor §12.1 detection; recovery | T18–T20 | Refuse all but `reconcile` | §12 | TM-N16, N25, N41–N44 |

### 24.2 Derived invariants (DI-1 to DI-11 revised; DI-12 to DI-19 added)

| ID | Statement | Basis | Authoritative record | Enforcing component and boundary | Transitions | Refusal / recovery | Verification |
|---|---|---|---|---|---|---|---|
| DI-1 One authority per fact | Each fact has exactly one authoritative record; the journal replaces the R3/R9 ledgers and `vm-ids.txt`; projections and snapshots never authorize | SD-IR-06 | Journal (R3) | Every consumer reads the journal; projection check (§8.9) | all | Divergent projection → stale, never used | TM-N45 |
| DI-2 Activation and claim before evidence | No guest evidence, log, directory, freeze or unit effect exists without a verified two-medium activation and a prior durable phase claim by the same process | SD-IR-01; IR-02 | LAUNCHED; EPOCH-COMMITTED; R5 claims | Guest G1–G9; export cross-check | T06–T10 | Guest refusal; export classifies unclaimed files UNEXPECTED | TM-N01, N02, N26–N31 |
| DI-3 Guest-verifiable enrolment association | Record-stage authority binds the exact receipt; the guest verifies it against its own identity; the host verifies the VM GUID | SD-IR-07; DIR AD | R1 `receipt`; R13 | Host C2; G4; export; closure | T05–T13 | Refuse | TM-N09, N46 |
| DI-4 Canonical A continuity | Every slot's A recomputation equals the TRANSITION-OPEN A field by field | SD-IR-03 | TRANSITION-OPEN; R14 | Executor C2 | all | VERIFICATION-FAILED | TM-N06 |
| DI-5 Exact effect population | Only TPLAN slots (the confirmed plan for destructive transitions) execute; indirect effects are enumerated; unsupported implicit effects refuse before commitment | D4-44-IR-02; DIR AB | R16; R9 | Executor C1; plan derivation | T04, T12, T16 | Refuse | TM-N15 |
| DI-6 Closed-scope succession | A successor's first effect follows complete validation of the derived predecessor population; nothing is adopted | DIR X; D4-45D | SCOPE-OPENED; SCOPE-CLOSED; R1 `closures` | Executor C2 of T02 | T02 | Refuse | TM-N18, N19, N47–N50 |
| DI-7 Distinct completeness concepts | C1–C9 (§15.1) are separate; none implies another | IR-02 g; DIR AA | R7; EXPORT-SETTLED | Export, receipt, closure | T10–T13 | — | TM-P05 |
| DI-8 No implicit destructive authority | No destructive slot without an owner-approved plan digest and confirmation; resource pressure is never cleanup authority | existing | R1 `plan`; PLAN-CONFIRMED | Executor C1 | T04, T12, T16 | Refuse | TM-N14 |
| DI-9 No automatic retry of ambiguous effects | An AMBIGUOUS slot blocks until an owner-approved plan names its handling | D4-45 CP-05 | RECONCILED | Executor | T19 | Refuse | TM-N16 |
| DI-10 Single live executor, separate durable state | At most one executor holds the OS lock; open transitions are derived from the journal; the lock is never taken as history | SD-IR-02 | OS lock; TRANSITION-OPEN | Executor startup | all | Refuse (`tryLock`) | TM-N20, N51 |
| DI-11 Positive attribution | Every created resource is attributable by a tag or nonce path recorded in the INTENT before creation | SD-IR-02; DIR AC | INTENT `target`; IDENTITY | Executor; recovery R4 | T02, T04, T18 | Unattributed → preserved | TM-N21, N52 |
| DI-12 Additive history | No journal byte is edited, truncated or deleted before final handoff and verified preservation; corrections are additive and owner-approved | SD-IR-06; DIR AE | Journal; CORRECTION | Writer W1; recovery | all | Refuse | TM-N25, N41 |
| DI-13 Owner-pinned completeness | Every transition's authority pins a committed head; no unexplained record follows the pin | SD-IR-04 | R1 `history_head` | Executor C2 | all | Refuse | TM-N48 |
| DI-14 Genesis before workspace | No workspace state precedes GENESIS; genesis refuses over existing workspace or unnamed destination history | SD-IR-04 | GENESIS | T01 preconditions | T01 | Refuse | TM-N49 |
| DI-15 Intent-bounded initiation | Initiation only within `initiate_before`, after C7; an intent is never later authority | SD-IR-03 | INTENT; ABANDONED | Executor C7; delegate | all | ABANDONED | TM-N39 |
| DI-16 Bounded freshness | Host effects within W_obs/W_des and the expiry margin; guest phases within `not_after_e` + δ and uptime ≤ T_epoch | DIR Z | OWNER-OBSERVED; EPOCH-COMMITTED | Executor C4; guest G6 | all; guest | Refuse | TM-N07, N38, N53 |
| DI-17 Continuing custody | Every source-removal slot relies on a CUSTODY-VERIFIED ≤ 30 s older than its initiation | SD-IR-05 | CUSTODY-VERIFIED | Executor C3/C7 | T12, T16 | Stop | TM-N37 |
| DI-18 Verification inputs replaced first | No verification input is removed before its destination replacement is verified | SD-IR-04; DIR AE | FINAL-PRESERVED; SNAPSHOT-VERIFIED | Final plan derivation; C | T16 | Refuse | TM-N54 |
| DI-19 Finality before classification | No slot is classified without finality of its executor, delegate and job | SD-IR-02 | FINALITY | Recovery R2 | T18 | FINALITY-PENDING | TM-N42, N43 |

---

## 25. Diagrams (DR-10) [PROP]

Diagrams A–H are revised to the Revision 2 contracts; I–L are new. Where a diagram and the text differ, the text governs.

### Diagram A: Provisioning, attribution and provision retirement

```mermaid
flowchart TD
  A0["Provision authority<br/>(pinned head, closures)"] --> A1["TRANSITION-OPEN<br/>A recomputed"]
  A1 --> A2{"Predecessors derived<br/>equal closures=?"}
  A2 -- no --> AR["Refuse<br/>(no effect)"]
  A2 -- yes --> A3["SCOPE-OPENED"]
  A3 --> A4["Per slot: observe, INTENT with nonce,<br/>C7, delegate, settle"]
  A4 --> A5["IDENTITY by tag and nonce path"]
  A5 --> A6["S-PROVISIONED"]
  A4 -- "interrupted" --> A7["Recovery: finality,<br/>attribute by tag only"]
  A7 --> A8{"Attributed?"}
  A8 -- yes --> A9["RECONCILED SETTLED-OK"]
  A8 -- "no, lookalike" --> A10["UNATTRIBUTED<br/>preserved"]
  A6 --> A11["retire-provision authority<br/>(alone, plan=)"]
  A9 --> A11
  A11 --> A12["Planned slots, attributed only"]
  A12 --> A13["PROVISION-RETIRED,<br/>SCOPE-CLOSED abandoned"]
```

### Diagram B: Witnessed enrolment and receipt binding

```mermaid
sequenceDiagram
  participant W as Witness and operator
  participant G as Guest (setup boot)
  participant O as Owner device
  participant H as Host executor
  W->>G: run MachineDigestMain (read-only)
  G-->>W: machine digest and SMBIOS UUID
  W->>O: exact output, VM GUID, context
  O->>O: create enrolment receipt and verify SHA-256
  O->>H: record-stage authority with receipt, machine, vm, bios
  H->>H: C2 verifies local receipt copy and VM GUID
  H->>G: receipt bytes on launch medium
  G->>G: G4 checks receipt against own identity
```

### Diagram C: Launch, activation and phase claims

```mermaid
sequenceDiagram
  participant S as Launch supervisor
  participant J as Journal
  participant V as Hyper-V
  participant G as Guest guard
  S->>J: LAUNCHED (commitments to epoch secrets)
  S->>V: build and attach launch medium (VM Off)
  S->>J: ATTACHED
  S->>J: EPOCH-COMMITTED e (durable)
  S->>V: build and attach activation medium with secret
  S->>V: start
  G->>G: verify both media, preimage, receipt, window
  G->>G: epoch claim for this boot, then phase claim
  G->>G: evidence, OUTCOME, STATUS
  V-->>S: Off observed
  S->>J: EPOCH-ENDED, CLAIM-SNAPSHOT, DETACHED, LAUNCH-TERMINAL
```

### Diagram D: Export and the entire population

```mermaid
flowchart LR
  D1["All launches TERMINAL"] --> D2["Read-only mount,<br/>CLAIM-SNAPSHOT"]
  D2 --> D3["Join LAUNCHED attempts<br/>with claims and outcomes"]
  D3 --> D4["Classify every attempt<br/>(COMPLETE ... UNEXPECTED)"]
  D4 --> D5["Copy to Exports/label/x(k)<br/>create-new"]
  D5 --> D6{"Bytes complete?"}
  D6 -- yes --> D7["EXPORT-SETTLED complete"]
  D6 -- no --> D8["EXPORT-SETTLED incomplete<br/>retained, retry x(k+1)"]
  D7 --> D9["Scope custody manifest<br/>lists every export attempt"]
  D8 --> D9
```

### Diagram E: Preservation, continuing custody and scoped retirement

```mermaid
flowchart TD
  E1["PRESERVED-COPY at destination"] --> E2["Receipt v3 with obligations and acks"]
  E2 --> E3["Owner approval (retention channel)"]
  E3 --> E4["Plan v3 derived, owner plan=, confirmed"]
  E4 --> E5{"Next slot removes a source?"}
  E5 -- no --> E8["Ordinary C1 to C10"]
  E5 -- yes --> E6["CUSTODY-VERIFIED (identity, presence, digests)"]
  E6 --> E7{"Within 30 s and equal?"}
  E7 -- no --> E9["Stop, retain all sources"]
  E7 -- yes --> E8
  E8 --> E5
  E8 --> E10["TRANSITION-CLOSED, expect assertions"]
```

### Diagram F: Authority and resource commitment per effect

```mermaid
flowchart LR
  F1["C1 ownership"] --> F2["C2 A field by field"]
  F2 --> F3["C3 target, resource, custody"]
  F3 --> F4["C4 freshness and expiry margin"]
  F4 --> F5["C5 INTENT durable"]
  F5 --> F6{"C7 still eligible<br/>within 30 s?"}
  F6 -- no --> F7["ABANDONED (never spawned)"]
  F6 -- yes --> F8["C8 delegate initiates once"]
  F8 --> F9["C9 observe"]
  F9 --> F10{"Expected and final?"}
  F10 -- yes --> F11["SETTLED or NO-EFFECT"]
  F10 -- no --> F12["OUTSTANDING, stop"]
```

### Diagram G: Sequential Linux and Windows lifecycle

```mermaid
flowchart LR
  G0["GENESIS"] --> G1["S1 Linux: provision, record, export,<br/>preserve, retire"]
  G1 --> G2["SCOPE-CLOSED S1,<br/>preserved, owner-verified"]
  G2 --> G3["Owner pin plus closures=S1"]
  G3 --> G4["S2 Windows: provision, record, export,<br/>preserve, retire"]
  G4 --> G5["SCOPE-CLOSED S2"]
  G5 --> G6["Final preservation, handoff,<br/>final closeout"]
```

### Diagram H: Interruption and reconciliation

```mermaid
flowchart TD
  H1["Executor starts, takes lock"] --> H2{"Open transition, outstanding slot,<br/>torn tail or boot change?"}
  H2 -- no --> H3["Ordinary transition"]
  H2 -- yes --> H4["Only reconcile admitted"]
  H4 --> H5["RECOVERY-OPEN recovers=chain"]
  H5 --> H6{"Finality for every slot?"}
  H6 -- no --> H7["FINALITY-PENDING,<br/>RECOVERY-SUSPENDED"]
  H6 -- yes --> H8["Observe, RECONCILED per slot"]
  H8 --> H9["TRANSITION-RESOLVED with remainder"]
  H9 --> H10["New ordinary authority after=,<br/>remainder plan"]
```

### Diagram I (new): Live ownership and delegation

```mermaid
sequenceDiagram
  participant E as Executor (holds OS lock)
  participant J as Journal
  participant D as Delegate (PowerShell)
  participant X as Other process
  E->>J: INTENT with digest of per-effect secret
  E->>D: spawn with marker, secret on stdin
  D->>D: check parent, intent bytes, secret digest, deadline
  D->>D: initiate exactly one effect
  D-->>E: OBS1 lines (initiated, job, post)
  E->>J: INITIATED, SETTLED
  X->>X: no lock, no secret
  X--xD: cannot obtain effect authority
```

### Diagram J (new): Journal framing and recovery of a torn tail

```mermaid
flowchart LR
  J1["Segment n: committed records"] --> J2["Torn bytes after last LF"]
  J2 --> J3["Recovery: lock, finality"]
  J3 --> J4["Segment n+1: SEGMENT-OPEN binds<br/>previous length, SHA-256, torn range"]
  J4 --> J5["CORRECTION-PROPOSED TORN-TAIL"]
  J5 --> J6["Owner adopts by chain"]
  J6 --> J7["CORRECTION-ADOPTED"]
```

### Diagram K (new): Scope history and owner pins

```mermaid
flowchart LR
  K1["GENESIS seq 1"] --> K2["SCOPE-OPENED S1"]
  K2 --> K3["SCOPE-CLOSED S1"]
  K3 --> K4["SNAPSHOT-VERIFIED 1..n<br/>at destination"]
  K4 --> K5["Owner pin head n,<br/>closures=S1"]
  K5 --> K6["SCOPE-OPENED S2<br/>predecessors derived"]
```

### Diagram L (new): Final closeout order

```mermaid
flowchart TD
  L1["F1 history verified"] --> L2["F2 final preservation"]
  L2 --> L3["F3 final receipt approved"]
  L3 --> L4["F4 final plan confirmed"]
  L4 --> L5["F5 shared non-verification objects retired"]
  L5 --> L6["F6 FINAL-HANDOFF, destination continuation"]
  L6 --> L7["F7 workspace journal segments retired"]
  L7 --> L8["F8 workspace.id and root retired"]
  L8 --> L9["F9 FINAL-SETTLED, survivor written"]
  L9 --> L10["F10 lock released at exit"]
  L10 --> L11["F11 owner acknowledgement"]
```

---

## 26. Scenario walkthroughs (DR-10) [PROP; design walkthroughs only, none executed]

### 26.1 The 28 Revision 1 scenarios, reassessed

"Rev 1 assumption" names what Revision 1 relied on. "Revision 2 result" follows from the contracts cited.

| # | Scenario | Rev 1 assumption now obsolete | Revision 2 result (contract) | Inv |
|---|---|---|---|---|
| 1 | Successful initial provisioning | `TRANSITION.lock` in the workspace | T01 then T02. Lock taken before any workspace byte. GENESIS, SCOPE-OPENED, tagged IDENTITY. (§18.2, §12.5) | I-1, DI-11, DI-14 |
| 2 | Abandoned provisioning before enrolment | Combined provision record with `retire-provision` | Separate `retire-provision`-only authority; attributed population only; SCOPE-CLOSED `abandoned` (§12.6) | I-5, DI-8, DI-11 |
| 3 | Interrupted provisioning after partial creation | Attribution by name, path and time | Finality first (job terminal or boot epoch), then attribution by tag and nonce path; unattributed preserved (§11.4, §12.5) | I-8, DI-11, DI-19 |
| 4 | Authority expiry before commitment | Commit-time check only | F4/F7: refused at TRANSITION-OPEN or at the slot; ABANDONED if after INTENT (§10.4) | I-6, DI-15 |
| 5 | Direct recorder invocation without registration | Single medium carries the registration | No activation medium → G2 refusal; no write (§13.5) | DI-2 |
| 6 | Duplicate or replayed registration | Medium descriptor correlation | LAUNCHED uniqueness (vm, launch_seq); attempts registered once; guest G7 refuses claimed epochs and older launches (§13.7) | I-3, I-4 |
| 7 | Interruption after registration, before launch | LAUNCHED without ATTACHED → UNRESOLVED-NOT-LAUNCHED | Secrets lost; recovery marks the launch UNACTIVATED; attempts UNRESOLVED-NOT-ACTIVATED; carried to receipt obligations (§13.3, §15.2) | I-4, I-8 |
| 8 | Interruption during an evidence phase | ADMISSION without STATUS | Claim without OUTCOME → INTERRUPTED; freeze `unknown`; retry is a new attempt in a new launch (§13.5) | I-4 |
| 9 | Generation rollover between validation and effect | OC bound at VM-class lines | OWNER-STATE `replaced` at the next observation (≤ W_obs, or ≤ W_des for designated slots) → no new slot; TRANSITION-STOPPED; an INTENT already written but not initiated becomes ABANDONED (§10.4) | I-3, I-6 |
| 10 | Resource change between admission and effect | RA before build and start | Fresh R at C3 for every storage-increasing slot, ≤ 30 s before initiation (C7); refusal → STOPPED (§11.6) | I-6 |
| 11 | Successful complete export | `COMPLETE` marker | EXPORT-SETTLED `bytes=complete` + separate custody classification (§15) | I-4, DI-7 |
| 12 | Registered attempt or member missing | — | UNRESOLVED-* classes; `absent reason=missing`; retry `x<k+1>` keeps `x<k>` (§15.3) | I-4 |
| 13 | Failed or incomplete preservation | Destination re-verified once | No receipt until PRESERVED-COPY complete; partial files preserved (§16.1) | I-5 |
| 14 | Retirement of the only source of unresolved evidence | `retain-source` / `retire-source-acknowledged` keyword | Default retain; retirement requires the exact `ack` block; scope cannot close while a source is retained (§16.4, §18.5) | I-5, DI-7 |
| 15 | Destination change after receipt | Path or serial check at T16 | Adjacent custody before each removal: physical identity mismatch → stop (§16.3) | I-5, DI-17 |
| 16 | Successful Linux scoped retirement | Plan v2 | Plan v3 with indirect effects and custody per source slot (§17) | I-5, DI-5 |
| 17 | Windows successor after Linux closure | Successor schedule names closure digests | Schedule-free provision authority: pin + `closures=` equal to the derived population; validation before SCOPE-OPENED (§18.6) | DI-6, DI-13 |
| 18 | Final closeout across both scopes | Final plan removing everything except a marker | §19 sequence with handoff and destination survivor (§19.3) | I-5, DI-18 |
| 19 | Checkpoint removal or merge | Option N / Option M | Checkpoint-free minimum: a checkpoint present → plan derivation refuses (§17.6) | DI-5 |
| 20 | Interrupted cleanup | Reconciliation of an R9 line | T18 with finality; remainder by T19 under a new plan (§12, §17.5) | I-8, DI-9 |
| 21 | Resource absent without attributable evidence | Stop + ambiguous | MISSING-RESOURCE → stop → T18; AMBIGUOUS (§17.4) | I-2, I-8 |
| 22 | Unsupported Saved resume | Refusal; SD-DEC-09 discard | Refusal; launch AMBIGUOUS; discard deferred (§13.7, §27.7) | I-8 |
| 23 | Authority withdrawal during a committed operation | Next OC | F3: no new effect; in-flight slot observed to settlement; STOPPED; the guest bounded by `not_after` (§10.4, §13.6) | I-6 |
| 24 | Concealment or relabelling of an adverse attempt | Gap-free numbering | Entire-population manifest; every LAUNCHED attempt appears once; UNEXPECTED files listed (§15.3) | I-4 |
| 25 | Stale transition lock after host crash | Persistent lock blocks | The OS lock is released by the crash; the open transition (journal) forces T18; the lock file carries no state (§9) | DI-10, I-8 |
| 26 | Phase in a different launch than its predecessor | `LAUNCH=` in admission | G8 requires the predecessor OUTCOME under the same launch; LAUNCHED cannot re-register an attempt (§13.7) | DI-2, I-3 |
| 27 | Medium for one VM attached to another | Descriptor guest and machine | G3 (record `vm`) + G4 (receipt vs own identity); host ATTACHED names the VM (§13.5) | I-2, DI-3 |
| 28 | Torn host ledger line | SD-DEC-13 correction | Torn tail → new segment binding the torn bytes → CORRECTION `TORN-TAIL`, owner-adopted (§8.7, §8.10) | I-8, DI-12 |

### 26.2 Counterexamples from the Assignment 4 findings

| # | Counterexample (finding) | Sequence | Result under the revised contracts |
|---|---|---|---|
| 29 | Physical attachment before settlement (IR-01) | LAUNCHED; M_L built; attach succeeds; supervisor killed before ATTACHED; operator starts the VM | No EPOCH-COMMITTED, no s_1 anywhere; guest refuses at G2 (no M_A) or G5 (wrong preimage). Recovery: UNACTIVATED; attempts UNRESOLVED-NOT-ACTIVATED (§13.3). |
| 30 | Coherent stale activation (IR-01) | After LAUNCH-TERMINAL, an operator reattaches the original M_L and M_A and starts | G6 refuses (`not_after` passed, uptime fresh but wall clock beyond); G7 refuses if the epoch was claimed. Host: attach without INTENT → UNAUTHORIZED-STATE-CHANGE (§13.7). |
| 31 | Concurrent recorder admission (IR-01) | Two recorder processes start phases of different attempts at once | The second blocks on G1; after the first claims, the second is checked against G8 and claims only if its own predecessor rules hold. No interleaved first writes (§13.5). |
| 32 | Live task during recovery (IR-02) | Executor dies during VM define; VMMS job still running; operator starts `reconcile` | R2 finds the job not terminal → FINALITY-PENDING → RECOVERY-SUSPENDED; no classification; everything else refused (§12.3). |
| 33 | Two recovery contenders (IR-02) | Two operators run `reconcile` together | One `tryLock` wins; the other refuses with no write (§12.4). |
| 34 | Expired original authority (IR-02) | Original `valid_until` passed during the interruption | Recovery runs under its own fresh authority naming `recovers=<chain>`; the original A is never re-admitted (§12.2). |
| 35 | Long non-VM deletion tail (IR-03) | A plan with 4,000 file deletions after the VM unregister | Each slot requires F1 (W_obs 600 s) and F4; source-removal slots require F2 (W_des 120 s) and custody; the refresh cadence (F8) keeps freshness or stops (§10.4). |
| 36 | Authority rollover after intent (IR-03) | INTENT written; owner replaces the record before C7 | C7 sees OWNER-STATE `replaced` (refreshed at C4 for designated slots, or detected by the F8 refresh) → ABANDONED; delegate never spawned (§11.2). |
| 37 | Resource pressure after observation (IR-03) | RESOURCE-OBSERVED; another process fills the volume within 30 s | Effect fails → NO-EFFECT with finality, or OUTSTANDING; next C3 refuses. The 30-s window is the stated quiescence boundary (§11.6). |
| 38 | Missing predecessor (IR-04) | S2 authority supplies `closures=` omitting an abandoned S2′ | Derived population includes S2′ (SCOPE-OPENED); inequality → refuse (§18.4). |
| 39 | Forked successor (IR-04) | A copy of the journal is used on a second workspace to open S2 twice | Pin chain matches one branch only; the second SCOPE-OPENED for k=2 conflicts at the destination snapshot (§18.4). |
| 40 | Abandoned intervening provision (IR-04) | S2 provision abandoned without retirement, then S3 attempted | S2 has no SCOPE-CLOSED → successor ineligible; T04 must close S2 `abandoned` first (§18.5). |
| 41 | False first scope (IR-04) | A genesis authority on a volume with an existing history | Genesis preconditions refuse (`workspace.id` present or destination history not in `prior`) (§18.2). |
| 42 | Final closeout after record retirement (IR-04) | A final plan that deletes the journal before preserving it | Plan derivation refuses (DI-18); deletion slots require custody against the FINAL-PRESERVED copy (§19.3). |
| 43 | Custody loss after initial verification (IR-05) | Receipt approved; destination unplugged; evidence-disk removal attempted | C3 custody fails → VERIFICATION-FAILED, no INTENT, stop (§16.3). |
| 44 | Unrelated lookalike provision resource (IR-02) | A VM with the guest name but no tag exists after an interrupted define | Not attributed; UNATTRIBUTED-RESOURCE; preserved; abandoned closure blocked until owner-resolved (§12.5). |
| 45 | Delayed asynchronous effect (IR-02) | VM define job completes after the executor's death and after an empty observation | Finality rule prevents classifying before the job is terminal or the boot epoch changes; the later observation finds the tagged VM → SETTLED-OK (§11.4). |
| 46 | Complete unacknowledged journal record (IR-06) | INTENT fully written; executor dies before read-back | Committed by the bytes; slot possibly initiated; recovery requires finality (§8.5). |
| 47 | Lost committed prefix (IR-06) | Segment 2 file deleted by an operator | Segment chain broken; pin not reproducible → refuse; CORRECTION `LOST-PREFIX` → QUARANTINED (§8.7). |
| 48 | Partial mirror (IR-06) | Destination snapshot copy truncated | Projection check fails; new snapshot create-new; the partial one preserved; no authority effect (§8.9). |
| 49 | Torn journal with outstanding task (IR-06) | Power loss tears the tail while a disk-create job runs | Torn tail and boot change → `reconcile` only; finality by boot epoch; torn bytes bound by SEGMENT-OPEN; slot classified by nonce path (§8.7, §11.4). |
| 50 | Wrong guest enrolment receipt (IR-07) | Windows receipt placed for the Linux guest | Host C2 receipt digest ≠ record; G4 machine digest ≠ own → refuse (§14.4). |
| 51 | Accumulated launch media and incomplete exports (IR-05, IR-03) | Twelve failed launches and three incomplete exports | Each counted in `accumulated`; L_max 16 and X_max 3 bounds refuse the 17th launch or 4th export before commitment; retirement removes them only after custody (§11.6, §27.4). |

---

## 27. Resource model and deferred mechanisms (DR-11)

### 27.1 Limits [REQ, unchanged]

| Limit | Value |
|---|---|
| Ceiling | 140 GiB = **150,323,855,360 B** |
| Floor | 30 GiB = **32,212,254,720 B** |
| Headroom | 5 GiB = **5,368,709,120 B**, inside every admission |
| Active guests | One |
| Stricter authenticated limits | Apply (`Get-GateBEffectiveLimits`) |

None of these values is evidence of actual available storage.

### 27.2 Preserved modeled arithmetic [REQ; FACT from `PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`]

| Quantity | GiB | Bytes |
|---|---:|---:|
| Linux peak (L1–L4) | 64.0 | 68,719,476,736 |
| Linux peak with the optional checkpoint (not in the minimum lifecycle) | 106.0 | 113,816,633,344 |
| Windows conditional peak W4 | 118.5 | 127,238,406,144 |
| Additional saved-state reserve when concurrently counted | 6.0 | 6,442,450,944 |
| Qualified combined Windows peak | 124.5 | 133,680,857,088 |
| Ceiling margin at the qualified peak | 15.5 | 16,642,998,272 |
| Ceiling margin without the extra 6 GiB | 21.5 | 23,085,449,216 |

**The 15.5 GiB margin is a ceiling margin, not free space.** Every storage-increasing effect re-observes actual
values (§11.6).

### 27.3 Coexistence (Alternative C check, unchanged) [PROP, modeled]

| Case | GiB | Bytes | Against the ceiling |
|---|---:|---:|---|
| Both guests provisioned, two exports, ISOs, headroom | 156.0 | 167,503,724,544 | Exceeds by 16 GiB (17,179,869,184 B) |
| The same after removing the Linux local export | 152.0 | 163,208,757,248 | Exceeds by 12 GiB (12,884,901,888 B) |

Succession is therefore resource-necessary. A scope that retains its evidence source (§16.4) cannot be followed by a
successor (§18.5), consistent with this arithmetic.

### 27.4 Cumulative growth (new) [PROP, modeled bounds]

| Term | Bound per scope | Bytes | Basis |
|---|---|---:|---|
| Launch and activation media | L_max = 16 launches × (16 MiB M_L + E_max 4 × 1 MiB M_A) | 335,544,320 | §13.2 size bounds; retained until scoped retirement |
| Media build overlap (temporary + final) | ×2 of one medium, during the build only | ≤ 33,554,432 | Counted as `worst_case` at EI-15/EI-18 |
| Repeated exports | X_max = 3 attempts; two beyond the first counted at the 4 GiB per-attempt admission | 8,589,934,592 | §15.4; incomplete attempts retained |
| Incomplete copies | Inside the export attempt bound (partial members are retained in place, never promoted) | 0 extra | §15.3 |
| Temporary or promoted overlap | None: no rename promotion | 0 | §11.6 |
| Journal growth | Allowance per open scope; lines ≤ 16 KiB | 67,108,864 | §8.2 |
| Retained local receipts, plans, observation documents, projections | Allowance | 16,777,216 | — |
| Mount metadata (indirect) | Allowance per mount | 67,108,864 | [EMP E-13] |
| External survivor material | At the destination only; not counted against the workspace ceiling | — | Destination capacity is an owner prerequisite [EMP E-7] |
| **Cumulative allowance** (excluding the build overlap, which is transient) | | **9,076,473,856** (8.453125 GiB) | — |

Applied to the modeled peaks:

| Scope | Peak + cumulative allowance | Bytes | Remaining ceiling margin |
|---|---|---:|---:|
| Linux | 64 GiB + allowance | 77,795,950,592 | 72,527,904,768 B (67.546875 GiB) |
| Windows (W4) | 118.5 GiB + allowance | 136,314,880,000 | 14,008,975,360 B (13.046875 GiB) |
| Windows qualified (with 6 GiB) | 124.5 GiB + allowance | 142,757,330,944 | 7,566,524,416 B (7.046875 GiB) |

**Bounded admission.** A new launch beyond L_max, an export attempt beyond X_max, or any storage-increasing effect whose
adjacent observation fails R refuses **before** commitment. These bounds are proposed numbers (§30 RD-11). They are a
**modeled** feasibility statement, not an observation of free space, and they do not reduce any live check.

### 27.5 Clone estimates (unchanged, not authorized) [REQ]

| Scenario | GiB | Bytes |
|---|---:|---:|
| Full copy | 188.0 | 201,863,462,912 |
| Full copy plus export allowance | 192.0 | 206,158,430,208 |
| Clone alongside the W3/W4 state | 200.5 | 215,285,235,712 |
| Largest modeled method | 268.0 | 287,762,808,832 |
| Conditional frozen-parent child allowance | 19.5 or 13.5 | 20,937,965,568 or 14,495,514,624 |

None is established feasible within the limits. Clone, stalled-copy calibration and storage acquisition stay
deferred and unauthorized.

### 27.6 Identity requirements [REQ]

D-8 identity and Linux exclusion schedules, V-H(5) and V-H(6) clone lineage are preserved. A rebuilt guest in a
successor scope is a new guest (new tag, new VM GUID, new enrolment), never a clone or continuation.

### 27.7 Deferred mechanisms (the seven Revision 1 areas)

| # | Area | Revision 2 supported behaviour | Deferred or refused | Governing basis | Required refusal | Owner decision |
|---|---|---|---|---|---|---|
| 1 | Cross-generation continuation | Closed-scope succession by derived population and pinned closures (§18) | General continuation and adoption: **deferred** | D4-45D; DIR X | `supersedes` and adoption refused; successor without verified closures refused | None new (DIR X approved the direction) |
| 2 | Saved-state resume | Cold start only | Resume: **prohibited**. Saved discard: **deferred** | D4-45 CP-03; DIR AB | Unexpected Saved refuses everything but observation | A future discard authority would need its own commission |
| 3 | Interrupted cleanup | Stop, recover with finality, remainder plan (§12, §17.5) | Automatic retry of ambiguous effects: refused | D4-45 CP-05 | AMBIGUOUS blocks | RD-05/RD-06 (mechanisms) |
| 4 | Git-backed durability | — | **Deferred and refused** | D4-45 CP-05; D4-46F | Git receipt refused | None |
| 5 | Provisioning recovery | `retire-provision` authority (§12.6) | — | D4-44-IR-01 residual; DIR AC | Unattributed or ambiguous resources preserved | Prerequisite before live Model A |
| 6 | Two-schedule final closeout | §18–§19 | — | D4-44-IR-02; DIR AE | Final closeout without verified closures refused | RD-07 (`workspace.id`), RD-10 (survivor) |
| 7 | Enrolment receipt binding | Record-level binding plus guest verification (§14) | — | D4-45 CP-08; DIR AD | Record-stage authority without a receipt refused | None new |

**Minimum usable lifecycle [PROP].** It has these properties:
- cold start only;
- checkpoint-free for both guests;
- Saved refused;
- closed-scope succession;
- stop-and-recover;
- owner-channel receipts only;
- provision retirement;
- bound enrolment receipts;
- two-medium activation;
- the journal as the single authority.

**Design readiness versus feasibility.** This section establishes design-level bounds only. Actual storage, device,
timing and Hyper-V behaviour remain unobserved (§32.2). No measurement, acquisition or calibration was performed.

---

## 28. Discriminating acceptance-test matrix (DR-12) [PROP; not implemented; not executed]

### 28.1 Conventions

| Class | Meaning | Credit |
|---|---|---|
| **M-U** | Manufactured pure/unit: Java decisions on manufactured inputs | Mechanism only |
| **M-I** | Manufactured integration through the production composition; seams replace external observations and effects only | Mechanism only |
| **M-F** | Manufactured fault injection at a durable boundary (crash, torn write, observation change) | Mechanism only |
| **C** | Cross-language contract (Java host ↔ Java guest ↔ PowerShell 5.1 and 7) using the §21 vectors | Contract only |
| **H** | Hosted regression (CI, Windows and Linux runners) | Regression only |
| **O** | Future named persistent operational verification; requires separate owner authorization | Operational, `NOT GATE B EVIDENCE` |
| **P** | Formal Gate B proof evidence | **Never credited by this subsystem** |

**Seam rule [PROP].** Seams may replace only these external things:
- Hyper-V and WMI verbs and their observations;
- filesystem free-space and destination-identity observations;
- the owner-channel response;
- the clocks;
- process enumeration;
- the guest's identity readings.

Every admission, A recomputation, commitment, freshness, classification, attribution, custody and settlement decision
runs in production code. A fixture that decides is a test defect.

**Absence assertions.** Every row asserts the absence of every effect outside the "permitted" list, using the seam
effect log. Every row also asserts that no journal or guest file exists beyond the listed records.

**PASS criterion.** A row passes only if all of these hold:
- the exact decisions and records are observed;
- the absence assertions hold;
- for rows marked **D** ("discriminating"), the same row run against the Revision 1 contract would **fail**, for the
  reason given.

### 28.2 Disposition of the 48 Revision 1 rows

| Rev 1 rows | Disposition | Reason |
|---|---|---|
| TM-P01, P05, P06, P07, P08, P09, P10, P11, P12 | **Revised** (same IDs) | Records, authority shapes and custody changed |
| TM-P02, P03, P04 | **Revised** | Single-medium registration replaced by two-medium activation and claims |
| TM-N01, N02, N05, N09, N10, N11, N12, N13, N14, N16, N17, N18, N19, N22, N23, N24 | **Revised** | Same intent; new contracts |
| TM-N03, N04 | **Revised** | Now driven by the §21 negative vectors |
| TM-N06, N07, N08 | **Revised** | Field-by-field A; F1–F7; C7 |
| TM-N15 | **Revised** | Checkpoint-free refusal replaces Option N/M |
| TM-N20 | **Replaced** by TM-N51 and TM-N20 (revised) | The lock is an OS lock; a persistent marker no longer blocks |
| TM-N21 | **Revised** | Attribution by tag replaces "intent before identity" timing |
| TM-N25 | **Revised** | Journal torn tail replaces ledger torn line |
| TM-N26 | **Revised** | `Restart-VM` is retired; cold-epoch restart only |
| TM-C01 | **Replaced** | PowerShell no longer writes authoritative records; journal grammar is Java-only, and PS↔Java contracts are OBS1 and delegation |
| TM-C02 | **Replaced** by TM-C02 (A recomputation parity, host and guest) | A echo is replaced by recomputation |
| TM-C03, C05 | **Revised** | Plan v3; vectors |
| TM-C04 | **Replaced** by TM-C07 | Write-through parity no longer applies (one writer); delegation stdin replaces it |
| TM-O01 | **Replaced** | Option N premise is moot (checkpoint-free); replaced by Hyper-V job finality (TM-O06) |
| TM-O02 to O05 | **Revised** | Timing now validates D_max and W bounds |

### 28.3 Positive and transition rows

| ID | Req / finding / inv | Production path | Initial state and inputs | Injected | Expected decisions and durable records | Permitted (P) / prohibited (X) effects | Retained evidence; recovery | Class |
|---|---|---|---|---|---|---|---|---|
| TM-P01 | R-1, DIR X; SD-IR-04; DI-14 | Executor T01 → T02 | Empty volume; V-01 record; owner seam returns its digest | — | GENESIS (seq 1) before any directory except journal; SCOPE-OPENED; IDENTITY with tag | P: EI-01, EI-04 to EI-10. X: any effect before the lock; any `workspace.id` before GENESIS | Journal; — | M-I |
| TM-P02 | SD-IR-01; DI-2 | T06, T07 | S-RECORD; V-02 | — | LAUNCHED → MEDIUM-BUILT → ATTACHED → EPOCH-COMMITTED → activation MEDIUM-BUILT → ACTIVATION-ATTACHED → STARTED, in that order | P: EI-14 to EI-20. X: activation build before EPOCH-COMMITTED W5 | Media files; — | M-I **D** (Rev 1 has no activation medium) |
| TM-P03 | SD-IR-01; DI-2 | Guest guard G1–G9 | Manufactured M_L, M_A (V-15), register empty | — | Epoch claim, then phase claim, then attempt directory | P: claim files, attempt writes. X: any write before G9 | Register | M-U+I (G) **D** |
| TM-P04 | SD-IR-01 | T07 epoch 2 (`resume`) | Epoch 1 ended Off | — | EPOCH-COMMITTED e=2 `resume`; guest accepts the `resume` phase only | P: cold stop/start. X: `Restart-VM` | — | M-I |
| TM-P05 | DI-7; SD-IR-05 | Export population | Attempts in every §15.2 class | — | Custody manifest lines per §15.3, all classes distinct; EXPORT-SETTLED `bytes` independent of classes | X: any class merged | Manifest | M-U |
| TM-P06 | SD-IR-05; I-4 | T10 → T21 | x1 interrupted | Crash in copy | x1 retained `incomplete`; x2 `complete`; scope manifest lists both | X: deletion or overwrite of x1 | x1, x2 | M-I+F **D** (Rev 1 export refuses an existing destination) |
| TM-P07 | DIR AA; SD-IR-05 | T11 → T12 → T13 | S-PRESERVED; manufactured approved receipt | — | CUSTODY-VERIFIED precedes every source-removal INTENT; TRANSITION-CLOSED; SCOPE-CLOSED; CLOSURE-PRESERVED | X: `Remove-VMSnapshot`; combined VM effect | Closure doc | M-I **D** (Rev 1 has no per-removal custody) |
| TM-P08 | DIR X; DI-6 | T02 (successor) | S1 closed and preserved; V-03 | — | Predecessor derivation equals `closures=`; SCOPE-OPENED S2 after validation | X: any effect before validation | — | M-I **D** (Rev 1 validated only supplied digests) |
| TM-P09 | DIR AE; DI-18 | T15 → T16 | Two verified scopes | — | §19.3 order exactly; FINAL-HANDOFF before segment deletes; survivor last | X: segment delete before destination copy verification | Destination final set | M-I **D** (Rev 1 had no survivor) |
| TM-P10 | DIR AC | T04 | S-PROVISIONED, tagged VM | — | Only attributed resources in the plan; PROVISION-RETIRED; SCOPE-CLOSED `abandoned` | X: deletion of an untagged lookalike | — | M-I **D** |
| TM-P11 | SD-IR-02; DI-19 | T18 → T19 | Open transition; INTENT/INITIATED; job seam terminal | Executor crash after effect | FINALITY; RECONCILED SETTLED-OK; TRANSITION-RESOLVED; remainder under a new authority | P: `observe` only in T18 | — | M-F |
| TM-P12 | DIR AD; DI-3 | T05; G4 | Manufactured receipt (R13) | — | SCOPE-RECORD-ADMITTED; guest G4 passes | — | Receipt copy | M-U+I **D** |
| TM-P13 | DIR AE; DI-12 | T18 + T20 | Torn tail | Torn write | New SEGMENT-OPEN with torn binding; CORRECTION-PROPOSED; owner adoption; CORRECTION-ADOPTED | X: any byte change in the old segment | Old segment | M-F (new) |
| TM-P14 | DI-13 | `history-report`; C2 pin | Journal head 212 | — | Report reproduces head; C2 accepts a matching pin | — | — | M-U (new) |
| TM-P15 | SD-IR-01 | T09 | Epoch ended | — | CLAIM-SNAPSHOT from a read-only mount; DETACHED ×2; LAUNCH-TERMINAL | X: terminal while a medium remains attached | Snapshot | M-I (new) |
| TM-P16 | SD-IR-02 | Delegate runner | INTENT + secret | — | Delegate initiates exactly once, reports OBS1 | — | — | M-I (W) (new) |

### 28.4 Negative rows

All rows: inputs manufactured; expected result is refusal or stop with the named record; **no effect** beyond those
listed; class as stated. Revision 1 IDs keep their numbers (revised); TM-N27 onward are new.

| ID | Req / finding / inv | Production path | Initial state; injected fault | Expected decision and records | Prohibited effects | Recovery expectation | Class | D |
|---|---|---|---|---|---|---|---|---|
| TM-N01 | SD-IR-01; DI-2 | Guest guard | Setup boot, no media | G2 refusal | Any guest write | — | M-U (G) | |
| TM-N02 | SD-IR-01 | Guest guard | M_L of launch U1 with M_A of U2 | G5 refusal | Any write | — | M-U (G) | **D** |
| TM-N03 | SD-IR-07 | All parsers | NV-07, NV-08, NV-09 | Unknown or legacy version refusal | — | — | M-U + C | **D** (Rev 1 admitted v1 schedules) |
| TM-N04 | SD-IR-07 | All parsers | NV-01 to NV-06, NV-10 to NV-32 | Refusal per vector | — | — | M-U + C | **D** |
| TM-N05 | SD-IR-01 | LAUNCHED; G8 | Attempt already registered or claimed | Refusal | — | — | M-U | |
| TM-N06 | SD-IR-03; DI-4 | C2 | Record file replaced mid-transition; entry script digest changed; limits changed | VERIFICATION-FAILED field named; STOP | Any later slot | New transition | M-I+F | **D** (Rev 1 compared the digest only) |
| TM-N07 | DIR Z; DI-16 | C4/F4 | Clock seam crosses `valid_until − D_max − 120 s` | No INTENT; TRANSITION-STOPPED `expiry-margin` | Initiation | New authority | M-F | **D** |
| TM-N08 | SD-IR-03 | C3 R | Free-space seam drops below the floor | Refusal; STOPPED `resource` | Initiation | — | M-F | |
| TM-N09 | DIR AD | C2; G4 | Receipt missing, digest differs, machine or VM differs | VERIFICATION-FAILED / G4 refusal | — | — | M-U+I | **D** |
| TM-N10 | SD-IR-05 | Receipt / plan | x1 incomplete only | Plan refuses to retire the source | Deletion | — | M-U+I | |
| TM-N11 | IR-02 | Population | Required member missing; registered attempt without claims | `absent reason=missing`; UNRESOLVED-NOT-CLAIMED | — | — | M-U | |
| TM-N12 | DIR AA | C3 custody | Destination byte altered after approval | VERIFICATION-FAILED; stop | Source removal | New receipt | M-I+F | |
| TM-N13 | DIR AA | Custody | Destination identity differs (other disk serial) | Stop | Source removal | — | M-I | |
| TM-N14 | DI-8 | C1 | No plan; plan digest mismatch; unresolved source without `ack` | Refusal | Any deletion | — | M-I | |
| TM-N15 | DIR AB; DI-5 | Plan derivation | Checkpoint present; AVHDX present; Saved; unexpected attachment | Plan refusal | `Remove-VMSnapshot`, merge | — | M-I | **D** |
| TM-N16 | DI-9 | T19 | Slot AMBIGUOUS | Refusal of automatic retry | Repeat effect | Owner plan | M-F | |
| TM-N17 | I-8 | C3 | Planned file absent before its slot | MISSING-RESOURCE; stop | — | T18 | M-F | |
| TM-N18 | DIR X | T02 C2 | Closure digest differs; closure unpreserved | Refusal | Any provisioning effect | — | M-U | |
| TM-N19 | D4-45D | C2 | `supersedes` present; adoption attempted | Refusal (unknown key) | — | — | M-U | |
| TM-N20 | DI-10 | Startup | Open transition in journal, lock free | Only `reconcile` admitted | Ordinary effects | T18 | M-I | **D** |
| TM-N21 | DI-11 | T18 | Crash between define and IDENTITY | Tag attribution → SETTLED-OK + IDENTITY by recovery | — | — | M-F | **D** |
| TM-N22 | DIR AB | V precondition | Guest Saved | Refusal; launch AMBIGUOUS | Start | Owner decision | M-I | |
| TM-N23 | DIR AE | T15/T16 | One scope unverified; open item; destination mismatch | Refusal | — | — | M-U+I | |
| TM-N24 | DIR AC | T04 | LAUNCHED present for the VM | Refusal of `retire-provision` | Deletion | — | M-I | |
| TM-N25 | SD-IR-06 | Startup | Torn tail | `reconcile` only | Any byte change | T18 + T20 | M-F | |
| TM-N26 | SD-IR-01 | Operation set | `Restart-VM` requested | Refusal (no such effect) | Restart | — | M-I | |
| TM-N27 | SD-IR-01 | T06/T07; guest | Supervisor killed after physical attach, before ATTACHED; seam starts the VM | Guest refuses (no M_A); recovery UNACTIVATED | Any guest evidence | T18 | M-F | **D** |
| TM-N28 | SD-IR-01 | Guest G6/G7 | Old M_L + M_A reattached after TERMINAL | Refusal | Writes | — | M-U (G) | **D** |
| TM-N29 | SD-IR-01 | Guest G1 | Two recorder processes concurrently | Second waits or refuses; one claim | Interleaved first writes | — | M-I (G) | **D** |
| TM-N30 | SD-IR-01 | Guest G7 | Reboot inside an epoch | Refusal for the new boot; old claim INTERRUPTED | — | New epoch | M-U (G) | **D** |
| TM-N31 | SD-IR-01 | Guest G8 | Phase 2 under launch U2, phase 1 under U1 | Refusal | — | — | M-U (G) | |
| TM-N32 | SD-IR-01 | Host snapshot comparison | Register missing a snapshotted claim | REGISTER-ROLLBACK refusal | New launch | Owner | M-I | **D** |
| TM-N33 | DIR AB | C2 | `operations` contains `checkpoint` or `authority` | Refusal | — | — | M-U | |
| TM-N34 | DIR AB | Observation | VM becomes Saved during an epoch | UNAUTHORIZED-STATE-CHANGE; AMBIGUOUS | Any effect but observation | Owner | M-F | |
| TM-N35 | SD-IR-01 | Guest G8 | Predecessor OUTCOME `failure` | Refusal; UNRESOLVED-PREDECESSOR-FAILED | — | — | M-U (G) | |
| TM-N36 | SD-IR-05 | Export | x2 attempted with x1 deleted by the seam | MISSING-RESOURCE; stop | — | T18 | M-I | |
| TM-N37 | SD-IR-05; DI-17 | C3 custody | Destination disconnected after approval | VERIFICATION-FAILED before INTENT | Removal | — | M-F | **D** |
| TM-N38 | SD-IR-03; DIR Z | C4 | 4,000-file tail; owner seam stops answering at file 1,200 | OWNER-STATE `indeterminate`; STOPPED | File 1,201 onward | New authority | M-F | **D** |
| TM-N39 | SD-IR-03; DI-15 | C7 | Owner seam changes value after INTENT | ABANDONED; delegate never spawned | Initiation | — | M-F | **D** |
| TM-N40 | SD-IR-03 | C3/C7 | Free space falls within the 30-s window | NO-EFFECT or OUTSTANDING; next C3 refuses | Retry | T18 | M-F | |
| TM-N41 | SD-IR-06 | Writer W5 | Crash after a complete INTENT write, before read-back | INTENT committed; slot possibly initiated | Classification without finality | T18 | M-F | **D** |
| TM-N42 | SD-IR-02; DI-19 | T18 R2 | Job seam not terminal | FINALITY-PENDING; RECOVERY-SUSPENDED | Classification | Later T18 | M-F | **D** |
| TM-N43 | SD-IR-02 | T18 R1 | Two contenders; and an interrupted recovery | One acquires; `supersedes_recovery` required | Second writer | — | M-I+F | **D** |
| TM-N44 | SD-IR-06 | T18 | Torn tail while a job is outstanding | Finality via boot epoch or job; torn binding | Classification before finality | — | M-F | **D** |
| TM-N45 | DI-1 | Projection check | Truncated `vm-ids.<seq>.txt` / snapshot | Stale projection; no authority effect | Use of projection | Regenerate | M-U | **D** |
| TM-N46 | SD-IR-07 | C2; G4 | Windows receipt for the Linux guest | Refusal at host and guest | — | — | M-U+I | **D** |
| TM-N47 | SD-IR-04 | T02 C2 | `closures=` omits an abandoned scope | Refusal | — | — | M-U | **D** |
| TM-N48 | SD-IR-04; DI-13 | C2 pin | Pin from a forked journal | Refusal | — | — | M-U | **D** |
| TM-N49 | SD-IR-04; DI-14 | T01 | `workspace.id` present; unnamed destination history | Refusal | Any write | — | M-I | **D** |
| TM-N50 | SD-IR-04 | T02 | Intervening unretired provision; duplicate SCOPE-OPENED k | Refusal | — | — | M-U | **D** |
| TM-N51 | SD-IR-02 | Startup | Second executor while the first is live | `tryLock` refusal; no write | Any write | — | M-I (W) | **D** |
| TM-N52 | SD-IR-02; DIR AC | T18 R4 | Untagged lookalike VM; job completes after the observation | Not attributed; no classification before finality | Deletion | Owner | M-F | **D** |
| TM-N53 | DIR Z | Guest G6 | Guest clock past `not_after` + δ; uptime > T_epoch | Refusal | Claims | — | M-U (G) | **D** |
| TM-N54 | DIR AE; DI-18 | Final plan derivation | Plan deleting the journal before FINAL-PRESERVED | Refusal | Deletion | — | M-U | **D** |
| TM-N55 | SD-IR-06 | Validator | Segment 2 missing | Refusal; CORRECTION `LOST-PREFIX` path | Ordinary transitions | Quarantine | M-F | **D** |
| TM-N56 | SD-IR-05/03 | C3 R; bounds | 17th launch; 4th export | Refusal before commitment | — | — | M-U | **D** |
| TM-N57 | SD-IR-02 | T18 | Original authority expired | Recovery under its own authority proceeds; original A not re-admitted | Ordinary effects | — | M-I | **D** |
| TM-N58 | SD-IR-02 | Delegate | Delegate invoked without secret, or with a forged parent | Refusal | Effect | — | M-I (W) | **D** |

### 28.5 Cross-language contract, hosted and operational rows

| ID | Contract or purpose | Path | Class |
|---|---|---|---|
| TM-C01 | Journal GJ1 grammar: Java writer, Java validator, `inspect` agree on V-06 to V-14 and NV-09, NV-19 to NV-23 | Java ↔ Java | C |
| TM-C02 | A recomputation: host and guest Java produce byte-identical V-05 from the same inputs | Java host ↔ Java guest | C |
| TM-C03 | Plan v3 lines: Java derivation ↔ PowerShell delegate kinds; an unknown kind refuses in PowerShell | Java ↔ PS 5.1 and 7 | C |
| TM-C04 | OBS1 lines: PowerShell output (V-19) parsed identically; NV-31 and NV-32 refused | PS ↔ Java | C |
| TM-C05 | GUID, hash, time, integer and path canonicalization (V-20, NV-10 to NV-18) identical in Java and PowerShell | both | C |
| TM-C06 | Every §21 positive vector reproduces its SHA-256 in Java and PowerShell; every negative vector is refused | both | C |
| TM-C07 | Delegation stdin (R17): exactly four lines; any other form refused | Java ↔ PS | C |
| TM-H01 | Focused hosted regression: `gateb` selfchecks, `gateb/vm-controls`, plus TM-C01 to C07, on hosted Windows and Linux | CI | H |
| TM-O01 | OS lock release on crash and `TerminateProcess` (E-1); delegate stdin isolation (E-2) | Host | O |
| TM-O02 | Effect timings against D_max; owner-channel latency against W_obs/W_des (E-12) | Host | O |
| TM-O03 | Model A provisioning and `retire-provision` on owner-authorized disposable resources | Host | O |
| TM-O04 | Model B launch, activation, recording, export, preservation, retirement and closure | Host + guest | O |
| TM-O05 | Destination identity and durability (E-7) | Owner | O |
| TM-O06 | Hyper-V job observability and termination across a host reboot (E-3) | Host | O |
| TM-O07 | WMI DefineSystem tag atomicity (E-9) | Host | O |
| TM-O08 | Guest clock, uptime, boot id and SMBIOS UUID representation (E-8, E-14, E-15) | Guest | O |
| TM-O09 | Flush and namespace durability on the actual devices (E-5, E-6) | Host | O |
| TM-O10 | Read-only mount side effects (E-13) | Host | O |

**Totals.** 16 positive + 58 negative + 7 contract + 1 hosted + 10 operational = **92** rows. Of the 48 Revision 1
rows: 43 are revised in place and 5 are replaced (TM-N20, which is split into a revised TM-N20 and the new TM-N51;
TM-C01; TM-C02; TM-C04; TM-O01). Rows marked **D** are discriminating against Revision 1.

### 28.6 Finding → discriminating tests

| Finding | Discriminating tests |
|---|---|
| SD-IR-01 | TM-P02, P03, N02, N27, N28, N29, N30, N32, N53 |
| SD-IR-02 | TM-N20, N21, N42, N43, N51, N52, N57, N58, P11 |
| SD-IR-03 | TM-N06, N07, N38, N39, N56 |
| SD-IR-04 | TM-P01, P08, P09, N47, N48, N49, N50, N54 |
| SD-IR-05 | TM-P06, P07, N15, N37, N56 |
| SD-IR-06 | TM-N41, N44, N45, N55, P13 |
| SD-IR-07 | TM-N03, N04, N09, N46, C05, C06 |
| D4-43-IR-02 (future closure) | SD-IR-01 set + TM-P05, N11, O04 |
| D4-43-IR-03 (future closure) | SD-IR-02 and SD-IR-03 sets + O01, O02, O06 |
| D4-44-IR-02 (future closure) | SD-IR-04 and SD-IR-05 sets + O03, O04, O05 |

### 28.7 Existing tests to preserve

These are unchanged from Revision 1 §22.6:
- the `gateb` selfchecks;
- `gateb/vm-controls`;
- the D4-42 FC-06 and D4-43 CP-04 synthetic controls;
- the recorded hosted counts (CI 3,548; guarded 760 per OS; W16/W18 29 installer controls).

They may change only where a contract version legitimately changes, and each such change must be recorded.

---

## 29. Implementation impact and package structure (DR-13) [PROP; no package is authorized]

### 29.1 Methodology [DIR D4-46AF]

There is one coordinated future implementation assignment. It has three internal milestones (WP-A, WP-B and WP-C, in
that order), a package-specific verification at each milestone, and **one** independent review of the whole
composition at the end. Separate review rounds per package are not proposed.

### 29.2 Packages

| | WP-A: Canonical records, journal, ownership, recovery and commitment | WP-B: Activation, launch and phase ownership, enrolment binding, population | WP-C: Custody, exact retirement, scope history, final closeout |
|---|---|---|---|
| Contracts owned | §7 Canon; R3 journal; R14 A; R15 OBS1; R16 TPLAN; R17 delegation; executor lock; §11.2 sequence; §12 recovery and attribution; F1–F9 | R5 guest records; R6 and R6b media; R13 receipt binding; G1–G9; §15 population and R7 manifest | R8 receipt; R9 plan; R10 closure; R11 survivor; §16 custody; §17 grammar; §18 history; §19 final |
| Expected source impact | New `gateb/src/gateb/journal/*` (canonical codec, journal writer and validator) and an executor entry point; `PersistentGuard` (format 3 record, operations, shapes); `EvidenceMain` reduced to executor subcommands; `GateBVm.psm1` split into delegate kinds; `gateb/vm/*.ps1` become thin launchers; new `Invoke-GateBDelegate.ps1` | `PersistentRequests` (guard G1–G9, claims); recorder classes (call the guard before any effect: `VmIdentityRecord`, `VmVhRecord`, `FreezeCli`, `VhProbe`); `EvidenceSchedule` (schedule v3, population); `MachineDigestMain` (SMBIOS UUID output) | `EvidenceSchedule` and `EvidenceMain` (receipt v3, plan v3, closure, survivor, history report); `06-ExportEvidence.ps1`, `09-Cleanup.ps1` as launchers; `05-Checkpoint.ps1` refusal stub; `gateb/vm/README.md` procedure |
| Expected test impact | TM-P01, P11, P13, P14, P16; N06–N08, N17, N20, N21, N25, N33, N38–N45, N51, N52, N55, N57, N58; C01, C02, C04, C05, C06, C07 | TM-P02–P05, P12, P15; N01–N05, N09, N11, N22, N26–N32, N34–N35, N46, N53 | TM-P06–P10; N10, N12–N16, N18, N19, N23, N24, N36, N37, N47–N50, N54, N56; C03 |
| Dependencies | — | WP-A | WP-A; WP-B (population) |
| Shared contracts | Canon, journal, A, TPLAN and delegation are consumed by WP-B and WP-C | Population consumed by WP-C | — |
| Compatibility | None with earlier operative formats (§7.1) | Same | Same |
| Historical read-only behaviour | `inspect` reads v1/v2 bytes without admitting | Same for v1/v2 admissions and STATUS | Same for v1 receipts and plans |
| Migration of operative formats | None needed: no persistent operation has occurred; manufactured fixtures are regenerated | Same | Same |
| Safe rollback limits | Before any persistent operation: revert the commits; no live state exists. **After** any journal is written: rollback must never delete or rewrite journal records. A reverted tool refuses the GJ1 journal (unknown format) rather than ignoring it. | Same: guest claim registers are never deleted | Same: destination records are never deleted |
| Internal milestone | A: canonical records, journal, executor, delegation and recovery pass their rows through the production composition | B: guest guard and media pass their rows; two-medium end-to-end manufactured launch | C: manufactured two-scope sequence through T01–T17, including Trace A interruption branches IB-1 to IB-10 |
| Package-specific verification | M-U, M-I, M-F, C rows above | Same | Same |

**Whole-composition verification.** Run all 92 rows' manufactured and contract classes, plus TM-H01 on hosted Windows
and Linux, plus a manufactured replay of Trace A and Trace B with every interruption branch. The O rows stay future
operational work.

**Required regression scope.** TM-H01 (focused: `gateb` only). `deploy/` and installer evidence are not touched, so
W16/W18 are not repeated (§32.1).

**New dependencies.** None: no service, database, daemon, orchestration engine, network component or third-party
library. Java NIO file locks, SHA-256 and WMI through PowerShell are already available.

**Additional owner decisions required before implementation.** RD-01 to RD-14 (§30) and an owner release of the
implementation assignment. Assignment 6 re-verification comes first (D4-46AH).

---

## 30. Owner decisions (DR-14)

### 30.1 The fourteen Revision 1 decisions mapped to D4-46W–AH

| Rev 1 decision | Approved disposition | Incorporation in Revision 2 | Remaining |
|---|---|---|---|
| SD-DEC-01 Design basis B | D4-46X: independently closed scopes as the candidate basis | §5 (B with the journal as scope index) | RD-12 |
| SD-DEC-02 Closed-scope succession boundary | D4-46X: no adoption; complete predecessor validation before any successor effect | §18.4–§18.6 | None |
| SD-DEC-03 Registration delivery | D4-46Y: evaluate A and B; per-launch medium a candidate only | §13.1–§13.3 | RD-01 |
| SD-DEC-04 Reconfirmation granularity | D4-46Z: reconfirmation before designated effects plus a finite deadline for all | §10.4 F1–F2 | RD-02 |
| SD-DEC-05 Expiry policy (2-hour margin) | D4-46Z: in-flight may settle; no new effect; 2 h not approved | §10.4 F3–F7 | RD-03, RD-04 |
| SD-DEC-06 Unresolved disposition | D4-46AA: retain-source default; exact acknowledgement | §16.4; R8 | None |
| SD-DEC-07 Checkpoints | D4-46AB: no Linux checkpoints in the minimum lifecycle | §17.6 | None |
| SD-DEC-08 Scoped retirement population | D4-46AA: retire local exports and media only after continuing custody | §16.3, §17.3 | RD-08 |
| SD-DEC-09 Saved guests | D4-46AB: resume prohibited; unexpected Saved refuses; discard deferred | §13.7, §27.7 | Deferred |
| SD-DEC-10 Provision recovery and attribution by observation | D4-46AC: separate authority; positive attribution; name, path and time never suffice | §12.5–§12.6 | RD-13 |
| SD-DEC-11 Enrolment receipt binding in the schedule | D4-46AD: bind into the recording authority; guest-verifiable | §14.3 (record-level, not schedule-level) | None |
| SD-DEC-12 Final closeout acknowledgement and `workspace.id` | D4-46AE: specify; recommend one policy | §19 | RD-07, RD-10 |
| SD-DEC-13 Stale lock and torn ledger | D4-46AE: journal recovery and additive correction | §8.7, §8.10, §9, §12 | RD-05, RD-06, RD-09 |
| SD-DEC-14 Package granularity | D4-46AF: one coordinated assignment | §29 | None |

### 30.2 Decision-ready proposals (none is approved)

Readiness classes: **R** = ready for owner consideration; **CD** = conditional on another design decision; **CE** =
conditional on empirical evidence; **DR** = deferred and refused; **NR** = not ready.

| ID | Decision | Proposal (builder recommendation) | Alternatives and consequences | Class | Smallest next decision |
|---|---|---|---|---|---|
| RD-01 | Launch activation mechanism | Alternative A: two media, epoch preimages, guest claim register (§13) | B: start as activation; requires unenforceable start-path exclusions; fail-open | R; implementation **CE** on E-8, E-14, E-15 | Approve A as the basis for Assignment 6 re-verification |
| RD-02 | Freshness policy and numbers | W_obs 600 s; W_des 120 s; refresh every 300 s; Δi 30 s; T_epoch 1,800 s; δ 300 s; clock anomaly 2 s + 0.5 % | W_obs 300/900; W_des 60; T_epoch 900/3,600. Shorter values add owner-channel queries and stop risk. | R (numbers provisional; **CE** E-12 for corroboration only) | Choose the four numbers |
| RD-03 | Admission margin | M_adm = Σ D_max(TPLAN) + epochs × T_epoch + 900 s, computed and journaled per transition | A fixed margin (the unapproved 2 h) over- or under-protects depending on the plan | R | Approve the formula |
| RD-04 | Effect initiation and duration limits | §10.4 D_max table; per-effect expiry margin D_max + 120 s; timeout → OUTSTANDING | Larger D_max: fewer stops, more exposure | R; **CE** E-12 | Approve as provisional ceilings |
| RD-05 | Live execution exclusion | OS exclusive lock on `%ProgramData%\GAS-GateB\executor.lock`, held for the executor's lifetime; delegates authenticated by per-effect secret | A named mutex (also released on exit, but not visible to Java without native code); a service (rejected: new infrastructure) | **CE** E-1, E-2 | Approve subject to TM-O01 |
| RD-06 | Recovery ownership | Recovery authority naming the original by chain; lock; finality first; observation-only recovery; mutation only by later ordinary transitions | Allowing mutation inside recovery (rejected: conflates classification and action) | **CD** on RD-05 | Approve with RD-05 |
| RD-07 | `workspace.id` disposition | Remove last at F8 after preservation | Retain as tombstone | R | Choose remove or retain |
| RD-08 | Continuing custody | Adjacent targeted re-verification ≤ 30 s before each source removal; single-failure model | Dual destination (stronger after the boundary; second device); WORM complement | R; **CE** E-7 | Approve (b), optionally add (c) |
| RD-09 | Journal commitment and correction | GJ1 single-writer hash-chained segments; commit by bytes; two-step owner-adopted correction with closed enumerations | Separate ledgers (rejected by SD-IR-06) | R; durability **CE** E-5, E-6 | Approve |
| RD-10 | Final closeout survivor | Destination continuation after FINAL-HANDOFF + FINAL-CLOSEOUT document + owner register entry | Survivor only (no continuation): loses recovery records during the tail | **CD** on RD-09 | Approve |
| RD-11 | Cumulative bounds | L_max 16; X_max 3; E_max 4; allowance per §27.4 | Lower bounds reduce retry ability; higher bounds reduce the Windows margin | R | Choose numbers |
| RD-12 | Scope index | The journal's scope records plus owner head pins (Alternative B) | A′ bounded campaign index (a second record of the same facts) | R | Approve B |
| RD-13 | Provision attribution | WMI DefineSystem with a Notes tag; nonce-bearing paths | Name, path and time (rejected by DIR AC) | **CE** E-9 | Approve subject to TM-O07 |
| RD-14 | New stage and operations | `stage=closeout`; operations `history-open`, `retire-provision`, `reconcile`, `preserve`, `close-scope`, `final-preserve`, `final-closeout`; retire `checkpoint` and `authority` | Reuse the record stage for closeout (mixes recording and final authority) | R (feasibility-level; no governing amendment, §32.1) | Approve |
| — | Saved-state discard | Not proposed | — | DR (deferred) | — |
| — | Git-backed durability | Not proposed | — | DR (refused) | — |
| — | General cross-generation continuation | Not proposed | — | DR (deferred, D4-45D) | — |
| — | Model C trust | Not proposed | — | NR | — |

No proposal repeats a requirement the owner already approved. Approved directions are incorporated, not re-asked.

---

## 31. Design finding correction matrix (DR-15)

The builder dispositions below are the only ones the commission permits. **No finding is declared closed.** Closure
of any design finding is for independent re-verification (Assignment 6, on hold) and the owner.

### 31.1 D4-46-SD-IR-01 (BLOCKING): Guest admission cannot establish settled current launch

| Field | Content |
|---|---|
| 1 Original finding | The guest cannot distinguish a medium attached before settlement from one attached after it. Stale coherent media and restored guests can present valid bytes. There is no canonical launch-terminal record. Per-phase files do not enforce predecessor settlement, a single owner or a high-water after rollback. |
| 2 Failure sequence | LAUNCHED → build → attach → host failure before ATTACHED → the guest boots and admits |
| 3 Revised sections | §13 (all), §14.4, §15.2, §22 (T06–T09), §23 |
| 4 Records | LAUNCHED (commitments), MEDIUM-BUILT, ATTACHED, EPOCH-COMMITTED, ACTIVATION-ATTACHED, STARTED, EPOCH-ENDED, CLAIM-SNAPSHOT, LAUNCH-TERMINAL; R5 claims and outcomes; R6/R6b media |
| 5 Transitions | T06–T09 |
| 6 Invariants | I-2, I-3, DI-2, DI-15, DI-16 |
| 7 Scenarios | 5–8, 26, 27, 29–31 |
| 8 Tests | TM-P02, P03, P04, P15; N01, N02, N05, N26–N32, N34, N35, N53 |
| 9 Owner decisions | RD-01, RD-02 (T_epoch, δ) |
| 10 Empirical prerequisites | E-8 (guest clock and uptime), E-14 (boot identity), E-15 (SMBIOS UUID representation), E-10 (guest medium reading) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | That the epoch preimage makes activation unforgeable without durable EPOCH-COMMITTED; that G1–G9 precede every recorder effect; that the stated residual (a reboot before the first claim, bounded by the wall clock under E-8) is acceptable |

### 31.2 D4-46-SD-IR-02 (BLOCKING): Transition and recovery ownership lacks a live exclusion contract

| Field | Content |
|---|---|
| 1 Original finding | A persistent marker does not exclude live callers. Recovery cannot prove that the prior executor or a Hyper-V task is terminal. Release creates a dead end. Name, path and time attribution misattributes. |
| 2 Failure sequence | Create or unregister still running → recovery sees the pre-state unchanged → classifies as failed → conflicting retry |
| 3 Revised sections | §9, §11.4, §12 |
| 4 Records | Executor lock (OS object); TRANSITION-OPEN executor identity; INTENT `delegate`; INITIATED; OUTSTANDING; RECOVERY-OPEN; FINALITY; RECONCILED; TRANSITION-RESOLVED; R17 |
| 5 Transitions | T18, T19, T04 |
| 6 Invariants | DI-10, DI-11, DI-19, I-8 |
| 7 Scenarios | 3, 25, 32–34, 44, 45 |
| 8 Tests | TM-P11, P16; N20, N21, N42, N43, N51, N52, N57, N58 |
| 9 Owner decisions | RD-05, RD-06, RD-13 |
| 10 Empirical prerequisites | E-1 (lock release), E-2 (delegate isolation and parent identity), E-3 (job finality and reboot), E-9 (creation tag atomicity) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | That the lock, delegation secret and finality rule close every ownership gap within the trusted-operator boundary, and that the fallbacks when E-1, E-3 or E-9 fail are fail-closed |

### 31.3 D4-46-SD-IR-03 (BLOCKING): Final effect commitment does not bind complete authority, withdrawal and resources

| Field | Content |
|---|---|
| 1 Original finding | No canonical A or derived-medium rule. Withdrawal is bounded only at VM-class lines. Effects are missing from the inventory. One RA at batch entry. Margin semantics ambiguous. |
| 2 Failure sequence | A long file-deletion tail after the last VM line continues after withdrawal; record rollover across separately admitted phases |
| 3 Revised sections | §10, §11 |
| 4 Records | R14 A; TPLAN; OWNER-OBSERVED; OWNER-STATE; RESOURCE-OBSERVED; INTENT; ABANDONED; CLOCK-ANOMALY; VERIFICATION-FAILED |
| 5 Transitions | All |
| 6 Invariants | I-1, I-3, I-6, DI-4, DI-15, DI-16 |
| 7 Scenarios | 4, 9, 10, 23, 35–37 |
| 8 Tests | TM-N06, N07, N08, N38, N39, N40, N56 |
| 9 Owner decisions | RD-02, RD-03, RD-04, RD-11 |
| 10 Empirical prerequisites | E-11 (host clocks), E-12 (timings and latency), E-17 (resource drift) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | Completeness of the EI-01 to EI-51 and EG-01 to EG-05 inventory; the enforceability of F1–F9; the soundness of the quiescence statement |

### 31.4 D4-46-SD-IR-04 (BLOCKING): Succession cannot establish complete predecessor history or finalize itself

| Field | Content |
|---|---|
| 1 Original finding | A successor provision cannot consume a schedule. Supplied digests cannot detect omission or forks. Settlement and closure are conflated. Final closeout destroys its own inputs. |
| 2 Failure sequence | Windows provision omits an unclosed Linux obligation; final closeout deletes the ledger before producing its closure |
| 3 Revised sections | §5, §8 (journal as scope index), §18, §19 |
| 4 Records | GENESIS, SCOPE-OPENED, SCOPE-RECORD-ADMITTED, PROVISION-RETIRED, SCOPE-CLOSED, CLOSURE-PRESERVED, SNAPSHOT-VERIFIED, HISTORY-VERIFIED, FINAL-*; R1 `history_head`, `closures`, `prior`; R10; R11; R18 |
| 5 Transitions | T01, T02, T13–T17 |
| 6 Invariants | DI-6, DI-13, DI-14, DI-18 |
| 7 Scenarios | 17, 18, 38–42 |
| 8 Tests | TM-P01, P08, P09, P14; N18, N23, N47–N50, N54 |
| 9 Owner decisions | RD-07, RD-10, RD-12, RD-14 |
| 10 Empirical prerequisites | E-5, E-6 (durability), E-7 (destination) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | That the owner head pin is a sufficient independent completeness boundary; that the §19.3 order never destroys an input before its replacement; that handoff recovery is consistent |

### 31.5 D4-46-SD-IR-05 (BLOCKING): Retained evidence can lose its last verified copy during retirement

| Field | Content |
|---|---|
| 1 Original finding | The destination is checked once before the batch. Unresolved dispositions are not bound to physical sources. Manifests are incomplete. Unregister's indirect effects are observed only afterwards. |
| 2 Failure sequence | Destination verified → plan authorized → destination disconnects → source removed |
| 3 Revised sections | §15, §16, §17 |
| 4 Records | R7 custody manifest; R8 receipt v3 (`obligation`, `ack`); R9 plan v3; CUSTODY-VERIFIED; PRESERVED-COPY |
| 5 Transitions | T10–T13, T16, T21 |
| 6 Invariants | I-4, I-5, DI-5, DI-7, DI-17 |
| 7 Scenarios | 11–16, 19, 24, 43, 51 |
| 8 Tests | TM-P05, P06, P07; N10–N15, N36, N37, N56 |
| 9 Owner decisions | RD-08, RD-11 |
| 10 Empirical prerequisites | E-7 (destination identity, durability), E-18 (checkpoint-free feasibility) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | That adjacent targeted re-verification within 30 s satisfies DIR AA under the stated single-failure model; completeness of the manifest; plan grammar coverage |

### 31.6 D4-46-SD-IR-06 (MAJOR): Durable journal commitment and interruption recovery are underspecified

| Field | Content |
|---|---|
| 1 Original finding | Complete unacknowledged records are ambiguous. Rename durability is assumed. Mirrors diverge. Lost prefixes are undetectable. Correction has no grammar. |
| 2 Failure sequence | A complete line on disk with the writer dead before read-back; a torn line with a live effect |
| 3 Revised sections | §8, §12, §20.3 |
| 4 Records | GJ1 framing; SEGMENT-OPEN; CORRECTION-PROPOSED/ADOPTED; SNAPSHOT-VERIFIED; projections R4 |
| 5 Transitions | T18, T20 |
| 6 Invariants | DI-1, DI-12, DI-19, I-8 |
| 7 Scenarios | 28, 46–49 |
| 8 Tests | TM-P13; N25, N41, N44, N45, N55; C01 |
| 9 Owner decisions | RD-09 |
| 10 Empirical prerequisites | E-5, E-6 |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | That commitment by bytes, the lost-tail detection means and the correction contract give one interpretation to every interrupted state |

### 31.7 D4-46-SD-IR-07 (MAJOR): Record grammar and enrolment association do not support all consumers

| Field | Content |
|---|---|
| 1 Original finding | The guest cannot prove the receipt association. Schemas are incomplete. Records are used without contracts. A v1 schedule fallback is contradictory. |
| 2 Failure sequence | A verifier reads only the machine value and admits without the receipt binding |
| 3 Revised sections | §7, §14, §20, §21 |
| 4 Records | R1–R18 |
| 5 Transitions | T05, and all (parsing) |
| 6 Invariants | DI-1, DI-3 |
| 7 Scenarios | 27, 50 |
| 8 Tests | TM-P12; N03, N04, N09, N46; C02–C07 |
| 9 Owner decisions | RD-14 |
| 10 Empirical prerequisites | E-15 (SMBIOS UUID representation) |
| 11 Builder disposition | **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION** |
| 12 Independent verification required | Catalog completeness against every record named in §8–§19; vector correctness; the stated clone limit |

### 31.8 Future closure criteria for the engineering findings (all remain PARTIALLY CLOSED)

| Finding | Implementation required | Independent evidence | Operational evidence |
|---|---|---|---|
| **D4-43-IR-02** | WP-B and the WP-C population: G1–G9 before every recorder effect; two-medium activation; LAUNCH-TERMINAL; entire-population manifest; unresolved obligations enforced before retirement | TM-P02–P05, P15; N01, N02, N05, N11, N26–N32, N35, N53 through production paths; an independent trace of every recorder class (`VmIdentityRecord`, `VmVhRecord`, `FreezeCli`, `VhProbe`) and every launch path | Yes, for operational closure: TM-O04 and TM-O08. Manufactured or hosted evidence supports engineering closure of the mechanism only. |
| **D4-43-IR-03** | WP-A: canonical A, executor lock, delegation, §11.2 sequence, F1–F9, resource commitment | TM-P11, P16; N06–N08, N20, N38–N40, N42, N43, N51, N57, N58; C01–C07; reviewer confirms no inventory effect lacks C1–C10 | Partially: TM-O01, O02, O06 corroborate E-1, E-3 and E-12 |
| **D4-44-IR-02** | WP-C: plan v3 with indirect effects, custody, receipt v3, scope history, closure and final closeout, `retire-provision` | TM-P06–P10, P13; N10, N12–N15, N18, N23, N24, N36, N37, N47–N50, N54; manufactured Trace A and B replay with IB-1 to IB-10 | Yes: TM-O03, O04, O05, O07, O09 |

D4-44-IR-01 remains CLOSED within its accepted historical scope. The engineering register remains 43 CLOSED, 16
PARTIALLY CLOSED, 0 OPEN (59). The seven design findings are a separate population, all OPEN pending
re-verification.

---

## 32. Governing preservation and empirical prerequisites (DR-16)

### 32.1 Governing preservation

| Requirement | Preservation |
|---|---|
| Architecture C (retained with specified conditions) | Untouched: this subsystem is test-only Gate B preparation tooling; no product, worker or publication semantics change |
| Gate A acceptance | Unchanged |
| Complete six-field token comparisons (T-1/T-4/T-6 `IS NOT DISTINCT FROM`; T-3 unchanged) | Untouched |
| Conservative process-identity observation and refusal | Untouched. The executor's process identity checks (§9.3, §12.3) are Gate B preparation tooling mechanisms, unrelated to product process-identity decisions. |
| Installation fencing; transaction and locking requirements | Untouched. The executor lock is a preparation exclusion object, unrelated to product fencing or database locking. |
| Automatic-takeover protection | Untouched |
| Proof 2(f), Proof 2(q) | Untouched; preparation results remain `NOT GATE B EVIDENCE` |
| AU-5 (limited), AU-6, AU-7 (deferred NFS), AU-9 (not authorized) | Untouched; the guard still refuses AU-9 and shakedown contexts |
| OD-R5, OD-R10 | Untouched |
| B-7 deferral | Preserved |
| D-8 | Preserved as Linux-scope cases; outstanding |
| V-H(6) clone lineage | Preserved; a rebuild is never a clone; clone deferred |
| Execution prerequisites (supplement) | Preserved (I-7) |
| Independent retention | Strengthened (§16) |
| Windows stalled-copy and native-rename obligations | Separate obligations; unchanged; not satisfied by this design |
| Formal proof eligibility | Unchanged; nothing here is eligibility |
| Accepted regression protections | Preserved (§28.7); W16 hosted Windows lifecycle evidence is not repeated, because no package touches `deploy/` |
| Governing amendment | **None required.** New stages, operations and record formats are feasibility-level contracts (RD-14). The governing plan and prerequisites at `b2cbd58` name neither stage nor operation vocabulary. |

### 32.2 Empirical prerequisites [EMP; none observed; no credit taken]

| ID | Dependency | Future observation (separately authorized) | Acceptance condition | Consequence if not established |
|---|---|---|---|---|
| E-1 | Host exclusion primitive | Java `FileChannel.tryLock` on the host JDK: release on normal exit, `TerminateProcess`, crash; contention refusal | Released in all three; second `tryLock` fails while held | RD-05 not approvable; all transitions refused (no executor may run) |
| E-2 | Delegated process behaviour | Parent identity via `Win32_Process` (pid + creation time) is stable and unforgeable by a non-admin; stdin pipe unreadable by others | Both hold | Delegation secret transport changed (for example a per-effect ACL-protected file); until then refuse |
| E-3 | Hyper-V task observability and finality | `Msvm_ConcreteJob` reporting for define, VHD create, attach, destroy; job states after caller death; jobs after host reboot | Jobs observable to terminal; none survive reboot | Class-J effects stay OUTSTANDING until host reboot is observed (boot-epoch finality only); if jobs survive reboot, J effects are unsupported and refused |
| E-4 | Host boot and activation controls | `AutomaticStartAction=Nothing` honoured across host restart | VM remains Off | Not needed for activation authenticity (RD-01 A); if it fails, unexpected starts are detected as UNAUTHORIZED-STATE-CHANGE and the launch becomes AMBIGUOUS |
| E-5 | Filesystem and device durability | FlushFileBuffers on the F: device and controller survives power loss | Records acknowledged after W3 survive | Treat every power event as a possible lost tail (§8.7): full reconciliation and QUARANTINE on any discrepancy |
| E-6 | Namespace durability | New file directory entries after flush survive power loss | Survive | Availability loss only: missing files refused, never assumed (§8.6) |
| E-7 | Independent destination identity and custody | Stable volume UniqueId, disk serial and marker; read-after-write across disconnect; destination flush durability; capacity | Stable and distinct; durable | Preservation and retirement refused; Model B not established |
| E-8 | Guest clock behaviour | Hyper-V time synchronization accuracy; `CLOCK_BOOTTIME` / `GetTickCount64` behaviour across Saved (refused anyway) and reboot | Skew ≤ δ; uptime resets on boot | Reduce T_epoch and δ, or require the uptime bound only (refuse any claim not within T_epoch of boot) |
| E-9 | WMI creation tag atomicity | `DefineSystem` with Notes set in the embedded instance | VM never observed without its Notes | Provision attribution via nonce config path only; VMs not attributable are preserved |
| E-10 | Named medium admission | Guest finds GASPV and GASPA by label on both guest OSes; ISO builder output | Labels found; content digests stable (ISO byte digests may vary and are observed) | Medium location by fixed controller path instead of label |
| E-11 | Host clock behaviour | Monotonic vs UTC under time synchronization | Divergence within the anomaly threshold under normal sync | Anomaly threshold adjusted; anomalies stop transitions |
| E-12 | Owner-channel latency, secure credential access, effect timings | `gh` query latency under the guard's minimal environment; D_max corroboration | Within 30 s; D_max not exceeded under normal operation | Freshness numbers revisited (RD-02, RD-04); timeouts lead to OUTSTANDING, not to unsafe continuation |
| E-13 | Read-only mount side effects | `Mount-VHD -ReadOnly`: no write to the VHDX; drive letter assignment; host services | No VHDX modification | Read-only mount replaced by host-side copy of the VHDX file (more storage) |
| E-14 | Guest boot identity | Linux `/proc/sys/kernel/random/boot_id`; Windows boot identity derivation | Unique per boot | Epoch claims bind to uptime-at-claim + LastBootUpTime; if still ambiguous, one phase per epoch |
| E-15 | Named host/guest identity | SMBIOS UUID as read in the guest vs the host BIOS GUID representation | Deterministic mapping | Receipt carries the guest-observed form only; host check uses VMId alone |
| E-16 | Secure credential access | Owner-associated read-only credential under the guard's environment (existing future requirement) | Read-only, owner login | No live authority can be admitted |
| E-17 | Resource drift and peak capacity | Actual free space, dynamic expansion, saved-state reserve | Within the modeled bounds | Admissions refuse; no feasibility claim |
| E-18 | Checkpoint-free lifecycle feasibility | `CheckpointType=Disabled` honoured; the Windows procedure needs no checkpoint | Both | The minimum lifecycle is not feasible as specified; an owner decision would be required |

---

## 33. Risks and unresolved limitations

| Risk or limitation | Effect | Mitigation | Tag |
|---|---|---|---|
| Trusted-operator boundary | An administrator acting outside Gate B tooling can create, start or delete resources | Detection (unattributed, unauthorized change, rollback, custody); fail-closed | [REQ] |
| Hostile guest kernel outside the model | Forged guest records | Host CLAIM-SNAPSHOT and export cross-checks; not claimed to defeat | [REQ] |
| Guest reboot before the first claim | Exposure bounded by the wall clock and δ only | E-8; RD-02 numbers | [PROP] |
| Perfect clone with identical BIOS UUID and VMId | Undetectable guest-side and host-side | Clone lineage deferred; outside the supported model | [PROP] stated limit |
| Simultaneous destination and source failure within 30 s | Last copy may be lost | Single-failure model stated; dual destination option (RD-08) | [PROP] |
| Lost journal tail after a power loss without durable flush | Undetectable from the journal alone | Boot-epoch rule, pins, snapshots, unattributed-resource refusal; QUARANTINE | [EMP E-5] |
| Many empirical prerequisites | The design may need adjustment after observation | Each has a fail-closed fallback (§32.2) | [EMP] |
| Larger implementation than Revision 1 | Implementation cost and review effort | One coordinated assignment; no new infrastructure | [PROP] |
| Design not yet re-verified | Latent defects | Assignment 6 (on hold) | — |
| Thirteen broader partial findings | Readiness not implied | No claim made | [REQ] |

---

## Appendix A. Builder observation (no finding identifier)

G-15 remains a documentation observation in `issues.md`: the stale D4-42 class comment in `PersistentGuard.java:50–54`
about provision-stage operations, superseded by :79–91 and :110. It does not change the 59-finding register. The source
comment was not edited. Any correction belongs to a future authorized implementation package (WP-A touches
`PersistentGuard`).

*End of proposed design (Revision 2).*
