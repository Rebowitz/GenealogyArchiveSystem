# Gate B Preparation-Control Subsystem Design — Revision 3 (D4-46 Assignment 7)

> **PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT RE-VERIFICATION**
>
> This is Revision 3 of the proposed preparation-control subsystem design. It replaces Revision 2 as one integrated
> normative proposal: it is a consolidation, not an addendum. It is not an approved implementation specification and
> authorizes nothing. In particular it authorizes no corrective implementation, persistent operation, live trust
> verification, credential use, enrolment, recording, export, retention, cleanup, cloning, calibration or storage
> acquisition.
>
> It was written under D4-46AS (Assignment 7) to resolve the seven residual design deficiencies the Assignment 6
> independent re-verification found: D4-46-SD-IR-01 to SD-IR-07, all PARTIALLY CLOSED, five BLOCKING and two MAJOR.
> It has **not** been independently re-verified; that is Assignment 8 (D4-46AT), which is approved as the next stage
> but not released. This document closes no design finding. It changes no engineering finding disposition: the register
> stays at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). Every correction here is **PROPOSED CORRECTION — PENDING
> INDEPENDENT RE-VERIFICATION**.

## Revision history

| Revision | Commit | Blob | Bytes | SHA-256 | Status |
|---|---|---|---:|---|---|
| 1 (D4-46 Assignment 3) | `bbbf2099f5756959a3be36acaf9ee559a6db3f4e` | `1c8b8ab3bdde3abe3c59c45997da580603e5b86d` | 183,205 (1,983 lines) | `ceddc264e3f0c21a2e43011392233d5a7b83f17713d1024c9b2b6e08167ed1e7` | Assignment 4: REVISIONS REQUIRED. Not accepted (D4-46W). Retained in Git history. |
| 2 (D4-46 Assignment 5) | `32f6a700b31a87622309a6c3d7b9d9778f0bdabc` | `e553762962a6409bfd6c8aec2d1e1ac34b92aab0` | 328,356 (3,724 lines) | `be34946d0c47821738c43a7ad23b5ccf9d2face9ba42984582cb56aa3a161ddb` | Assignment 6: REVISIONS REQUIRED. Not accepted for implementation (D4-46AI). Retained in Git history. |
| 3 (D4-46 Assignment 7) | this document | — | — | — | PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT RE-VERIFICATION (Assignment 8, not released) |

Finding-by-finding traceability is in
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md).
That document is builder traceability only. Where it and this design differ, this design is the proposal.

**Reading rule.** Revision 3 is self-contained. Earlier mechanisms are named only as historical or rejected
alternatives, always labelled as such; none of them is normative here. The single normative statement of each
contract is the section named in §1.3. Prose, diagrams (§21), traces (§22–§24) and vectors (§19) are derived from those
sections. If any derived text disagrees with its governing section, the governing section controls and the
disagreement is a defect.

---

## 0. Identification and statement classes

| Item | Identity |
|---|---|
| Accepted governing baseline | `b2cbd5836e9a761e9a971c76abb035cea06a5740` (`origin/phase-4`; D4-46U) |
| Accepted feasibility administrative baseline | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` (D4-46U) |
| Executable baseline inspected | `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed` (D4-45 final). The `gateb/` source is unchanged since it. |
| Revision 2 | `32f6a700b31a87622309a6c3d7b9d9778f0bdabc` (D4-46 Assignment 5 B) |
| Assignment 7 Commit A | `a8a68d7` (D4-46AI–AT recorded; Assignment 6 report and Assignment 7 commission preserved) |
| Authorization of this revision | D4-46AS (2026-12-16): Assignment 7, documentation only |
| Independent review answered | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md) (50,487 bytes, SHA-256 `aaebcf91…2607d`) |
| Governing commission | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md) |
| Engineering findings addressed (future closure only) | D4-43-IR-02, D4-43-IR-03, D4-44-IR-02 (all PARTIALLY CLOSED; unchanged) |
| Design findings addressed | D4-46-SD-IR-01 to SD-IR-05 (BLOCKING), SD-IR-06 and SD-IR-07 (MAJOR); all PARTIALLY CLOSED independently; none closed here |

Accepted governing documents (at `b2cbd58`; unchanged):

| Document | Blob | Bytes | SHA-256 |
|---|---|---:|---|
| `PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`, Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| `PHASE-4-WP1-GATE-B-PLAN.md`, Revision 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| `PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |
| `PHASE-4-DECISIONS.md` (governing register) | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |

**Statement classes.** Every normative statement carries one tag:

| Tag | Class | Meaning |
|---|---|---|
| **[REQ]** | Accepted governing requirement | A governing-document requirement or an owner decision earlier than D4-46W |
| **[DIR]** | Approved owner direction | D4-46W–AH and D4-46AI–AT directions this design must satisfy. Conditional directions stay conditional. |
| **[PROP]** | Proposed normative mechanism | A mechanism this document proposes; not approved |
| **[FACT]** | Verified source behaviour | Source fact at the executable baseline, with a line reference |
| **[SRC-EXP]** | Source-derived failure sequence | What source or a proposed contract implies would happen; nothing executed |
| **[EMP]** | Empirical assumption | Depends on behaviour needing future, separately authorized observation (§30); no credit taken |
| **[IMPL]** | Future implementation | Work a future authorized implementation must do |
| **[OPV]** | Future operational verification | Evidence only a separately authorized persistent operation can supply |

Line references are to files at the executable baseline. `GateBVm.psm1` is `gateb/vm/GateBVm.psm1`; Java classes
are under `gateb/src/gateb/`.

---

## 1. Executive summary

### 1.1 Result of the consolidation

Assignment 6 found that Revision 2's mechanisms were individually reasonable but did not compose. There were six
seams: a guest-visible fact missing at the admission boundary, initiation checked too early, a pin rule its own traces
broke, last-copy custody exposed between verification and deletion, journal authority moving during final closeout,
and two normative schemas. Revision 3 closes each seam with **one** contract and removes the mechanisms that created
it. In summary:

| Concern | Revision 2 | Revision 3 (proposed) |
|---|---|---|
| Guest activation boundary | Two media (M_L, M_A); L5 required a host attachment settlement the guest never saw | **Authenticated epoch commitment** is the boundary. One epoch medium per epoch is built only after EPOCH-COMMITTED is durably acknowledged. Attachment settlement is a host custody fact only. (§12) |
| Execution ownership | Per-effect PowerShell or Java delegate; parent check once, before initiation | File effects run **in-process** in the executor; no delegation. Hyper-V, ISO and mount verbs run in **one effect host per transition**, which holds its own lock range. Its gate is a live round trip to the executor immediately before each invocation. Recovery cannot start while it lives. (§9) |
| Timing | Several separately checked windows, the last one 30 s before a delegated call | **One controlling deadline** per slot: the earliest of all applicable bounds, carried as a budget measured on the initiator's own monotonic clock from its own gate request. Guest skew **shortens** the window. (§10) |
| Owner pins | Pin with reuse of a generation across transitions (contradicted by the traces) | **One authority per ordinary transition**, pinned at exactly the current head; generation strictly increasing. 17 issuances in the minimum lifecycle. (§16) |
| Custody | One destination, re-verified adjacently | **Two independently verified retained copies (A and B) in distinct failure domains** before any source removal. A single independent destination failure at any moment leaves a verified copy. (§15) |
| Journal | Workspace journal, destination snapshots, final handoff to a destination continuation | **One enduring journal outside the workspace from genesis**, with synchronous mirrors at A and B. A record is acknowledged only when all three copies hold it. **No authority transfer exists.** (§8, §17) |
| Schemas | Two clauses disagreeing on the provision `schedule` key; `history-open` missing from one table | **One conditional schema per family** (§18). 14 families instead of 18. `schedule=none-provision` and `history-open` are fixed in one table. |

### 1.2 What is retained

- Closed-scope succession (Alternative B) as the candidate [DIR D4-46X, D4-46AJ].
- The baseline inventory G-01 to G-26 (§4), the effect inventory principle, stop-and-reconcile recovery, positive
  provision attribution by creation tag and nonce path, the provision-only retirement authority, the noncircular
  witnessed enrolment, the Model A / B / C split and credential separation.
- The entire-population custody manifest, the nine distinct completeness concepts, the unresolved-source default
  `retain-source` with its exact acknowledgement, the exact retirement plan grammar and the checkpoint-free minimum.
- The GJ hash-chained, committed-by-bytes journal framing and the two-step additive correction contract.

### 1.3 Single normative statement of each contract

| # | Contract | Governing section |
|---:|---|---|
| 1 | Guest-visible activation | §12 |
| 2 | Actual effect initiation | §10.3–§10.5, §11.2 |
| 3 | Live ownership and recovery | §9 |
| 4 | Authority freshness | §10.6–§10.8 |
| 5 | Resource commitment | §11.4 |
| 6 | Owner-pin progression | §16.2 |
| 7 | Scope history | §16.3–§16.6 |
| 8 | Independent custody | §15 |
| 9 | Journal authority | §8 |
| 10 | Final closeout | §17 |
| 11 | Canonical schema | §7, §18 |

### 1.4 Minimum lifecycle determination (CR-11 §19.2)

**Yes, conditionally.** Under the proposed normative design, assuming only the stated prerequisites and that each is
later verified, the minimum cold Linux-to-Windows lifecycle can be completed. Trace A (§22) is the supporting trace:
17 ordinary transitions, each under its own pinned authority, from genesis to a sealed history verified from retained
copies alone. Trace B (§23) and Trace C (§24) show the supported interruption and custody-failure paths.

The conditions are explicit:
- The empirical prerequisites of §30 must hold. Where one fails, its stated refusal applies. Two of those refusals
  would make the minimum lifecycle infeasible as specified rather than merely slower: E-3 failing for VMMS job
  finality, and E-8 failing for guest clock assurance (§30.3).
- Two independent retention destinations in distinct failure domains must exist and stay connected through every
  journal-writing transition (§8.4, §15.2). Their availability is an owner prerequisite, not a fact this design
  establishes.
- The owner must perform 25 mandatory actions (§16.4).

No transition in Trace A is blocked under the corrected rules. This determination is the builder's and is pending
independent re-verification.

### 1.5 Principal remaining limits

- **Empirical prerequisites (§30) [EMP].** None is verified and no credit is taken. Each has a fail-closed refusal.
- **Trusted-operator boundary [REQ].** Activity by host administrators outside Gate B tooling is detected where
  observable, never claimed to be prevented (§6.3).
- **Scheduling delay between the final software gate and the external call** cannot be eliminated. It is bounded by
  a gate allowance and detected afterwards (§10.4). It is not claimed to be atomic.
- **Guest exposure after owner withdrawal** is bounded by the epoch window, at most T_epoch, because the offline guest
  cannot observe withdrawal (§10.7).
- **Owner selections pending (§29).** No mechanism, number or physical arrangement here is approved.

---

## 2. Scope and exclusions

**In scope.** The preparation-control subsystem of Gate B feasibility tooling under `gateb/`:
- authority admission;
- the enduring journal and its mirrors;
- live ownership, the effect host and recovery;
- effect initiation and resources;
- launch, activation and guest phase ownership;
- enrolment binding;
- evidence population and export;
- dual-destination custody and exact retirement;
- scope history and succession;
- final closeout.

**Out of scope.** Any redesign of Architecture C, the product (`src/`), the installer (`deploy/`), the formal proof
harnesses (Proofs 1–3, AU-9), hosted CI, trust-verification procedures beyond the binding points of §13, clone and
stalled-copy calibration mechanics, and the thirteen broader partial findings except as §3.4 names.

**Exclusions honoured [REQ, commission §29–§30].** No source, test, script, workflow or configuration file was changed.
No build, test, SQL, CI, Hyper-V, storage, credential, enrolment, recording, export, retention or cleanup activity
occurred. Nothing was purchased. All traces and scenarios are design walkthroughs. Identities, digests, sequence
numbers and timings in §19 and §22–§24 are manufactured or illustrative and are not host observations.

---

## 3. Governing requirements, owner directions and finding traceability

### 3.1 Engineering findings targeted (future closure only)

| Finding | Residual defect (D4-45 review) | Revision 3 response |
|---|---|---|
| **D4-43-IR-02** (MAJOR) | Recorder admission does not consume a launch registration; bypass paths; invisible interruptions; late export refusal; tail without evidence coexisting with COMPLETE; unresolved attempts without disposition | §12 epoch activation and claims; §14 population; §15.5 acknowledgement |
| **D4-43-IR-03** (MAJOR) | Separate admissions never compared; expiry spans workflows; grouped effects under earlier admission; undefined commitment points | §9 ownership; §10 controlling deadline; §11 effect inventory and commitment sequence |
| **D4-44-IR-02** (BLOCKING at baseline) | One-schedule deletion verifier; preserved exports block cleanup; combined VM effect | §15 exact retirement; §16 scope history; §17 final closeout |

D4-44-IR-01 remains CLOSED within its accepted historical scope. Its residual (an abandoned first stage strands the
workspace) is addressed by the provision-only retirement authority (§9.9).

### 3.2 Residual design findings answered (Assignment 6)

| Finding | Class (residual) | Disposition (independent) | Revision 3 governing sections |
|---|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | PARTIALLY CLOSED | §12, §13 |
| D4-46-SD-IR-02 | BLOCKING | PARTIALLY CLOSED | §9 |
| D4-46-SD-IR-03 | BLOCKING | PARTIALLY CLOSED | §10, §11, §12.6 |
| D4-46-SD-IR-04 | BLOCKING | PARTIALLY CLOSED | §16, §22 |
| D4-46-SD-IR-05 | BLOCKING | PARTIALLY CLOSED | §15, §24 |
| D4-46-SD-IR-06 | MAJOR | PARTIALLY CLOSED | §8, §17, §23 |
| D4-46-SD-IR-07 | MAJOR | PARTIALLY CLOSED | §7, §13, §18, §19 |

### 3.3 Requirements and directions consumed

| Ref | Requirement or direction | Where honoured |
|---|---|---|
| R-1 [REQ] | Named persistent authorization through the owner channel; results labelled `PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE`; no AU-9, network-filesystem, Gate C or WP2 authority | §10, §18.1 |
| R-2 [REQ] | Ceiling 140 GiB = 150,323,855,360 B; floor 30 GiB = 32,212,254,720 B; headroom 5 GiB = 5,368,709,120 B; one active guest; stricter authenticated limits apply | §11.4, §27 |
| R-3 [REQ] | Checkpoint-free Windows procedure | §15.7, §27 |
| R-4 [REQ] | D-8 identity and Linux exclusion schedules; V-H(5); V-H(6) clone lineage | §27.6 |
| R-5 [REQ] | D4-45D: cross-generation continuation deferred; `supersedes` refuses | §16.6 |
| R-6 [REQ] | D4-46F: Model A admission-only; Model B before evidence-bearing work and independently approved retention; Model C deferred | §13.1 |
| R-7 [REQ] | Git-backed retention refused | §15.2 |
| R-8 [REQ] | Saved-state resume refused | §12.8, §15.7 |
| R-9 [REQ] | Architecture C, Gate A, complete-token comparisons, Proof 2(f)/(q), AU-5/6/7/9, OD-R5, OD-R10, B-7, W16 evidence | §32 |
| D4-46X–AH [DIR] | Earlier Assignment 4 directions (scope index, activation alternatives, freshness, custody, checkpoint-free minimum, provision recovery, receipt binding, final closeout, coordinated implementation) | Unchanged in force; refined by AI–AT below |
| **D4-46AI** | Accept the Assignment 6 verdict; seven partially closed findings; Revision 2 not accepted | §0, §3.2 |
| **D4-46AJ** | Retain Architecture C and closed-scope succession; consolidate rather than expand; no general continuation | §1, §28 |
| **D4-46AK** (RD-01) | Epoch commitment preferred as the guest-visible boundary; attachment settlement a host custody and recovery fact | §12 |
| **D4-46AL** (RD-05, 06, 13) | Prefer eliminating unnecessary delegation; conditional policies for fresh reconcile-only recovery, exclusive recovery, affirmative finality, positive attribution and separately authorized later effects; missing process, missing job, timeout or unchanged resource is never finality | §9 |
| **D4-46AM** (RD-02, 03, 04) | Earliest controlling deadline at actual initiation; conservative clock uncertainty; no new effect after expiry; new versus settling effects distinguished; methodology approved conditionally; numbers not approved | §10, §11 |
| **D4-46AN** (RD-12) | Fresh, strictly increasing, owner-pinned authority per ordinary transition; quantify owner interactions; no multi-transition optimization | §16, §22 |
| **D4-46AO** (RD-08) | Single-destination adjacency rejected; survive one independent destination failure; prefer two verified copies in distinct failure domains; apply to all retained populations; no inference of independence from directories or labels | §15, §24 |
| **D4-46AP** (RD-07, 09, 10) | Prefer an enduring journal outside the workspace from genesis; evaluate elimination of transfer; marker removal only conditionally | §8, §17 |
| **D4-46AQ** (RD-11) | Planning envelope 16 launches, 3 exports, 4 epochs; exact cumulative accounting; no feasibility credit | §11.4, §27.4 |
| **D4-46AR** (RD-14) | One conditional schema; `schedule=none-provision`; consistent `history-open`; historical formats inspection-only | §7, §18 |
| **D4-46AS** | Authorize this documentation-only revision | §2 |
| **D4-46AT** | Focused independent re-verification (Assignment 8) required; not released | §0 |

### 3.4 Broader partial findings: dependencies only

These are unchanged and none is claimed closed:
- GB-IR-01, GB-IR-03, GB-IR-06, PREP-001, PREP-006, PREP-007, PREP-009 and PREP-011 depend on these mechanisms.
- GAS-P4-007 is consistent with §14.1.
- GAS-P4-008 is untouched (I-7).
- GAS-P4-012 and FP-IR-01 are preserved (§13.5).
- GAS-P4-017 is preserved (§27.6).

---

## 4. Baseline inventory [FACT unless tagged]

Revision 2 §4 established the executable-baseline inventory. Assignment 6 did not dispute it. It is retained here,
condensed, as the factual input to this design. The component map is unchanged:
- `guard/PersistentGuard.java`;
- `identity/PersistentRequests.java`;
- `guard/EvidenceSchedule.java`;
- `identity/EvidenceMain.java`;
- `guard/OwnerDigestChannel.java`;
- `identity/PersistentGuardMain.java`;
- `identity/MachineDigestMain.java`, `identity/PersistentBindingMain.java`;
- the guest recorders `identity/VmIdentityRecord.java`, `identity/VmVhRecord.java`, `identity/VhProbe.java`,
  `maint/FreezeCli.java`;
- `vm/GateBVm.psm1`;
- scripts `vm/00`–`09`.

### 4.1 Recorder entry points that the guest guard must cover (CR-01) [FACT]

| Entry point | Admission call | First output after admission | Operational effect |
|---|---|---|---|
| `VmIdentityRecord` | `:71` → `PersistentRequests.admit(..., hostSide=false)` | `:76` `requireInAttempt`; attempt files; `:217` `closeAttempt` | none |
| `VmVhRecord` | `:44` | `:47`, `:78`/`:81` | none |
| `VhProbe` | `:24` | `:39` | none |
| `FreezeCli` | `:31` (`D-8-linux-exclusion`) | `:36–37`; `:62`/`:73`/`:77` | **freeze/unit state change** |
| `PersistentRequests.openAttempt` | `:206–254` (called from `admit` `:121`) | creates the attempt directory and writes `ADMISSION-<phase>.txt` | — |

Revision 3 places the guest guard (§12.5) **inside** `PersistentRequests.admit` at `:121`, before `openAttempt`
[IMPL]. Every recorder above therefore passes through it before its first write, its preparation writes and any
freeze/unit effect. The guard consumes the host launch fact through the epoch medium. At baseline it consumes none
(`PersistentRequests.java:121,206ff`; `EvidenceMain.java:123–181` registers host-only).

### 4.2 Gaps G-01 to G-26 (condensed)

| Gap | Fact | Addressed in |
|---|---|---|
| G-01 | Guest attempt opening reads no host registration | §12 |
| G-02 | `-Restart` registers and checks nothing | §12.8 (retired) |
| G-03 | Several independent admissions in one host transition, never compared | §10.1 (one A per transition) |
| G-04 | Expiry checked at admission only (`PersistentGuard.java:385`, `GateBVm.psm1:82`) | §10.3 |
| G-05 | `RemoveVm` (`GateBVm.psm1:743`) composes snapshot removal, merge, wait and `Remove-VM` | §15.6 |
| G-06 | `Add-Content` ledger lines without write-through | §8 |
| G-07 | `vm-ids.txt` appended after the effect | §9.8 |
| G-08 | No retirement for abandoned provisioning | §9.9 |
| G-09 | An existing export destination refuses; INCOMPLETE cannot be retried | §14.4 |
| G-10 | Scoped plan covers the guest folder only | §15.6 |
| G-11 | `-Mode full` targets a retired Linux guest [SRC-EXP] | §15.6, §16 |
| G-12 | No required disposition for UNRESOLVED before retirement | §15.5 |
| G-13 | No closed-scope or final-closeout record | §16, §17 |
| G-14 | Enrolment receipt not bound | §13 |
| G-15 | Stale class comment `PersistentGuard.java:50–54` | Appendix A (observation only) |
| G-16, G-21 | Scripts callable out of order; `05-Checkpoint.ps1` bypasses composition | §9.2 (scripts become launchers), §15.7 |
| G-17 | Setup stop not an inventoried effect | §11.1 |
| G-18 | Bootstrap writes precede any ledger | §8.2 (GENESIS precedes workspace bytes) |
| G-19 | Receipt and plan files written before their decision | §11.1 (documents are slots) |
| G-20 | Read-only mount and unmount are unrecorded host effects | §11.1 |
| G-22 | VMMS jobs outlive callers [SRC-EXP] | §9.6 |
| G-23 | Concurrent recorder invocations can both pass existence checks | §12.5 G1, G9 |
| G-24 | Freeze/unit effect after admission with unknown outcome on interruption | §12.6 |
| G-25 | Checkpoint type not set; automatic actions not re-asserted | §11.1 EI-05 |
| G-26 | Ledger lines carry no sequence or chain | §8 |

---

## 5. Stage B: reproduction of the seven residual counterexamples against Revision 2 [SRC-EXP]

Each reproduction applies Revision 2's normative text at `32f6a70` exactly as written. Section numbers in this section
refer to **Revision 2**. Nothing was executed.

### 5.1 SD-IR-01: activation attached before settlement, second stage

Revision 2 rules used:
- §13.4 makes the launch consumable only in L5–L7, and L5 requires ACTIVATION-ATTACHED;
- §13.5 G5 checks only that H(s_e) = c_e and that EPOCH-COMMITTED names the LAUNCHED and ATTACHED chains;
- §20.7 places on M_A only the ATTACHED and EPOCH-COMMITTED frames and s_e.

| Step | Revision 2 event | Guest-observable state |
|---|---|---|
| 1 | ATTACHED (M_L) committed | — |
| 2 | EPOCH-COMMITTED(e) committed (W5) | — |
| 3 | M_A(e) built; MEDIUM-BUILT committed | — |
| 4 | M_A(e) physically attached | Both media present |
| 5 | Executor dies before ACTIVATION-ATTACHED | Unchanged |
| 6 | The VM is started by any path | G1–G9 all pass: G5 needs nothing after EPOCH-COMMITTED |

The guest admits in a state that §13.4 declares non-consumable (L4, not L5). Contradiction: the declared allow-list
(L5–L7) is not enforceable by any guest-observable fact. Adding a settlement medium for M_A would recreate the same
gap one stage later.

The baseline recorders (`PersistentRequests.java:121,206ff`) consume no host fact, so the gap reaches every recorder
entry point. **Reproduced.**

### 5.2 SD-IR-02: parent dies after the delegate's check

Revision 2 rules used:
- §9.3 has the delegate check `Win32_Process` parent identity once, "before initiating anything";
- §9.2 releases the OS lock on executor exit;
- §12.3 R1 lets recovery take the lock;
- §12.3 R2 enumerates delegates by marker.

| t | Event |
|---|---|
| 0 | Delegate passes every §9.3 check, including the parent check and `initiate_before` |
| 1 | Delegate is descheduled |
| 2 | Executor dies; OS releases `executor.lock` |
| 3 | Recovery executor acquires the lock (R1 permits it) |
| 4 | Delegate resumes; still before `initiate_before` (UTC); calls the Hyper-V verb |

§9.3 promises "a delegate that has not yet initiated when the executor dies sees its parent gone and refuses". No rule
re-checks after t=0, so the promise is unenforced. Recovery R2 may see the delegate by marker and suspend, but nothing
stops the delegate's initiation. Separately, §11.4 grants boot-epoch finality only when **no** job id was recorded. A
recorded job that later disappears from `Msvm_ConcreteJob` enumeration without an observed terminal state has no
finality path, so it stays OUTSTANDING forever. **Reproduced.**

### 5.3 SD-IR-03: initiation timing and guest expiry

Revision 2 rules used:
- §11.2 C3 (observation), C5 (`initiate_before = utc(now) + 30 s`), C7 ("monotonic age of the C3 observation ≤ 30 s")
  and C8 (spawn);
- §9.3 has the delegate check only `initiate_before` on its UTC clock.

| t (s) | Event | Check applied |
|---:|---|---|
| 0 | C3 resource and target observation | — |
| 25 | C5 INTENT, `initiate_before` = 55 | — |
| 29 | C7: observation age 29 ≤ 30 | passes |
| 29.1 | Delegate spawned | — |
| 45 | Delegate calls the API (scheduling delay) | `initiate_before` 55 ≥ 45 passes |

At the effect the observation is 45 s old, against the claimed 30 s point-of-effect bound. A host-clock step back of
up to 10 s also extends the UTC deadline. Guest side, §13.5 G6 admits while guest UTC ≤ `not_after_e` + δ (δ = 300 s).
D4-46Z forbids new effects after expiry, so the skew allowance extends authority instead of shortening it. After a
claim, §13.6 lets a phase "finish its current writes" with no bound on how many distinct writes follow. **Reproduced.**

### 5.4 SD-IR-04: owner-pin reuse

Revision 2 rules used:
- §18.3 C2: "every record after the pin was written by a transition whose own TRANSITION-OPEN is after the pin. Only
  the current transition and its recovery may follow the pin."

Revision 2 Trace A (§23.1) issues Gen 3 pinned at seq 52, runs setup and enrolment through seq 58, then reuses Gen 3
for a separate record transition. At that transition's C2 the records 53–58 belong to an earlier, already closed
ordinary transition, which is neither "the current transition" nor "its recovery". The rule refuses, so the trace
cannot proceed.

The same holds for the following:
- Gen 5 cleanup followed by a separate close-scope;
- Gen 1 bootstrap "then a new one pinned at seq 8", which changes the record bytes and therefore needs a new owner
  approval that the trace does not count.

**Reproduced.**

### 5.5 SD-IR-05: destination failure after verification

Revision 2 rules used:
- §16.3 mechanism (b): custody re-verified ≤ 30 s before INTENT and re-checked at C7, which is a timestamp comparison,
  not a new observation;
- the supported failure model is "a single failure".

| t (s) | Event |
|---:|---|
| 0 | CUSTODY-VERIFIED for the evidence disk's members at the single destination |
| 5 | Destination device fails (undetected) |
| 10 | Evidence-disk delete initiates (within 30 s) and settles |

Result: zero copies. The intentional deletion is not a "failure" under the model, so the one unexpected failure
suffices to lose the last copy. No shorter interval removes the window. **Reproduced.**

### 5.6 SD-IR-06: final handoff and invisible lost tail

**Counterexample A.** Revision 2 rules used:
- §18.2 makes the destination continuation authoritative after FINAL-HANDOFF;
- §19.3 F6(c) requires FINAL-CONTINUATION first;
- §19.5 lets recovery after F6(a) create a destination continuation containing only recovery records before the
  frozen prefix is copied.

Interrupt after F6(a). A verifier following §18.2 selects the destination continuation, which is absent, so recovery
is stranded. Alternatively, it accepts the recovery-created continuation as authority, although that continuation
lacks the verified prefix. There are two inconsistent authority rules. **Reproduced.**

**Counterexample B.** Revision 2 rules used:
- §8.8 anchors completeness only at owner pins, closure snapshots and media frames;
- §8.7 detects a lost tail by boot change, pins beyond the end, unattributed resources or unregistered claims.

Commit LAUNCHED (registering attempts) and acknowledge it; the medium build has not started. Power loss with a
non-durable flush loses the record. After reboot:
- the boot-change rule forces reconciliation;
- the inventory matches;
- no medium, claim or pin names the lost record.

The registration has vanished without trace, and the "full reconciliation" certifies a history that is not complete.
**Reproduced.**

### 5.7 SD-IR-07: schema contradictions

- §7.1: provision "carries `schedule=none` and **no** schedule key or file".
- §10.3, §18.6, §20.1 row 14 and V-01/V-03: provision requires `schedule=none-provision`.

A parser built from §7.1 refuses V-01; a parser built from §20.1 accepts it. Separately:
- §10.3's genesis row lists `provision`, `setup`, `media`;
- §18.2 and V-01 require `history-open`.

A validator built from §10.3 refuses V-01's `operations` value. **Reproduced (both).**

---

## 6. Recommended architecture

### 6.1 Structure [PROP]

```
Owner channel (unchanged): GAS_GATEB_PV_APPROVED (authority records), GAS_GATEB_RETENTION_APPROVED (receipts)
   │  record_format=4: ONE operation, ONE scope, pin = exact current head, generation strictly increasing
   ▼
HOST (Windows, elevated operator)
 ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 │ EXECUTOR (Java, one process per transition)                                                     │
 │  • executor lock %ProgramData%\GAS-GateB\executor.lock : acquires range E1 then E0 (§9.2)       │
 │  • sole writer of the ENDURING JOURNAL  %ProgramData%\GAS-GateB\history\<history>\  (J)         │
 │    with synchronous MIRRORS  <A>\GAS-GateB\<history>\journal\  and  <B>\…  (§8)                 │
 │  • recomputes A; enforces the controlling deadline; performs FILE effects in-process            │
 │  • spawns ONE EFFECT HOST per transition for Hyper-V / ISO / mount / observe verbs               │
 └───────────────┬─────────────────────────────────────────────────────────────────────────────────┘
                 │ EH1 over stdin/stdout; effect host holds lock range E1 for its whole life (§9.3)
 ┌───────────────▼──────────────────────────────┐
 │ EFFECT HOST (PowerShell): per instruction:   │── WMI/VMMS (class J jobs), IMAPI (ISO), Mount-VHD
 │ verify intent → gate round trip → invoke     │
 └──────────────────────────────────────────────┘
                 │ epoch medium GASPV (one per epoch, built only after EPOCH-COMMITTED is acknowledged)
 ┌───────────────▼─────────────────────────────────────────────────────────────────────────────────┐
 │ GUEST: recorder → PersistentRequests.admit → guest guard G1–G9 → durable phase claim → effects  │
 └─────────────────────────────────────────────────────────────────────────────────────────────────┘
Retention destinations A and B (distinct failure domains): journal mirrors and documents; preserved exports,
custody manifests, receipts, enrolment receipts, closure documents, final inputs and the FINAL-CLOSEOUT survivor.
Workspace volume (F:): disposable Hyper-V resources, ISOs, local exports, workspace.id. Never authoritative history.
```

### 6.2 Authoritative sources of truth (CR-11)

| Fact | Single authority | Never authoritative |
|---|---|---|
| Owner approval of an authority or receipt | Owner channel value equal to the document's SHA-256 | Local copies, journal echoes |
| All host-side history (transitions, intents, settlements, identities, launches, epochs, exports, custody, retirement, scope history, recovery, corrections, final closeout) | The **logical journal**: the acknowledged record sequence of J, mirrored identically at A and B (§8) | `vm-ids.txt` and any other projection; the workspace |
| Guest attempt facts (claims, outcomes, status) | Guest claim register and attempt records on the evidence volume (§12.5) | Host echoes; corroborated by the host claims observation |
| Exact enrolment association | The owner-approved record-stage authority's `receipt`/`machine`/`vm`/`bios` fields (§13) | The schedule (carries none) |
| Live exclusion | The OS lock held by a live process (§9.2) | The lock file's contents (empty) |
| Preserved bytes | The copies at A and B, by digest in the owner-approved receipt (§15) | The workspace source after retirement |

### 6.3 Trust and failure model [REQ boundary, PROP statement]

| Actor or failure | Model |
|---|---|
| Owner | Trusted. The owner channel is authoritative. The owner verifies on an owner-controlled device. |
| Host operator | Trusted-operator quiescence boundary [REQ, D4-45 CP-01]: only Gate B entry points run during a transition. Violations are **detected** where observable (unattributed resources, unauthorized VM state change, register rollback, custody drift, mirror divergence), never claimed to be prevented. |
| Other host software | Not excluded. It may consume space or hold files. Fresh observation at each gate; fail closed; no reservation claimed (§11.4). |
| Guest kernel and administrator | Outside the model as an adversary. Guest checks defend against stale, replayed, premature and misordered invocation, not a hostile kernel. |
| Process crash (executor, effect host, recorder) | Supported (§9, §23) |
| Host OS crash or power loss | Supported to the extent of §8.5. An acknowledged record survives a single-device loss because three copies exist. An unacknowledged record may be lost, but no effect depends on one. |
| One retention destination failure, at any moment | Supported: survivability, not merely detection (§15.3, §24) |
| Common-mode or multiple independent failures | **Not supported.** Stated, not hidden (§15.3). |

---

## 7. Canonical encoding foundations (SD-IR-07) [PROP]

One Java class (illustratively `gateb.record.Canon`) implements these rules for the executor and for the guest guard,
which run the same jar. PowerShell never produces or parses authoritative record bytes. It produces and consumes only
EH1 lines (§18.10), which the executor validates strictly. Cross-language parity is therefore one contract: EH1.

| Concern | Rule (unchanged from Revision 2 unless marked) |
|---|---|
| Character set | ASCII 0x21–0x7E plus LF (0x0A) as the only line terminator. No BOM, CR, TAB, space or other control byte. |
| Unreserved value bytes | `U` = `A–Z a–z 0–9` and `- . _ ~ : / @ +` |
| Escaping | Text is NFC, then UTF-8, then each byte outside `U` becomes `%HH` (uppercase). An escape of a `U` byte, lowercase hex, a malformed escape or non-NFC text is **noncanonical** and refused. |
| Composite values | Key=value documents: sub-fields separated by `|`, in catalog order. Single-line records (journal, EH1): `|` separates fields, so composites are flattened into separately named keys. |
| Lists | Elements separated by `,`, in catalog order (ascending bytewise unless stated). A list element may itself be a `|` composite in key=value documents. An empty list is `none`. |
| Key=value documents | First line `<kind>_format=<n>`. Then `key=value` lines in the catalog's canonical order, each key exactly once unless marked *repeated* (repeated keys contiguous). Exactly one final LF. Unknown, missing, duplicated or reordered keys are refused. |
| Presence (**changed**) | The schema for each family states, per conditional shape, whether each key is **R** (required; never `none`), **N** (required; the value may be `none`, whose meaning is stated), or **F** (forbidden). **There is no optional key anywhere in Revision 3.** A shape is selected by one discriminator (`operation` for R1, `kind` elsewhere), never inferred from which keys happen to be present. |
| Digest | SHA-256, lowercase hex. Whole-file bytes (documents); the body (journal lines). |
| Identifiers | GUIDs and UUIDs lowercase `8-4-4-4-12`. Generated identifiers are UUIDv4. Secrets and nonces are 32 CSPRNG bytes written as 64 lowercase hex. |
| Integers | Decimal, no sign, no leading zero, at most 2^63−1 |
| Time | UTC `YYYY-MM-DDTHH:MM:SS.mmmZ`. Durations are integer seconds (`*_s`) or milliseconds (`*_ms`). |
| Enumerations | Closed. An unknown value is refused. |
| Paths | Workspace paths are relative to the workspace root identified by `workspace.id`. Journal and document paths are relative to the history root J. Destination paths are relative to the destination root, identified by its volume identity (§15.2). Separator `/`. Refused: empty segments, `.`, `..`, a leading `/`, `:` in a segment, a segment ending in `.` or space, more than 240 encoded bytes, and two paths in one record equal under Unicode case folding. Drive letters are never identity [REQ storage rule]. |
| Versioning | Every record carries its format key. Unknown or older formats are **refused for operative use** with no fallback. Historical bytes are readable only by the read-only `inspect` command, which never admits, authorizes or classifies. |

### 7.1 Legacy and Revision 2 formats (resolves the SD-IR-07 contradiction)

- The Revision 2 statement that provision "carries `schedule=none` and no schedule key" is **withdrawn**. The only
  normative rule is §18.1: every provision-stage authority (`history-open`, `provision`, `setup`, `retire-provision`)
  carries exactly `schedule=none-provision`. No schedule file exists and no recording authority is granted.
- The baseline formats (schedule 1–2, record 1–2, ledger v1/v2, medium 1–2, admission v1/v2, receipt v1/v2, plan
  v1/v2) are inspection-only.
- The never-implemented Revision 2 proposal formats are also inspection-only, and Revision 3 bumps every changed
  family's format number: `record_format=3`, `schedule_format=3`, `GJ1`, `medium_format=3`, `a_format=1`,
  `claim_format=1`, `custody_format=1`, `receipt_format=3`, `plan_format=3`, `closure_format=1`, `final_format=1`,
  `OBS1`.
- Unchanged families keep their numbers: `enrolment_format=2` and `workspace_format=2`.
- No persistent operation has occurred [FACT, readiness inventory]. No operative legacy record exists to migrate, and
  manufactured fixtures are regenerated [IMPL].

---

## 8. The authoritative journal: enduring, mirrored, never transferred (SD-IR-06; CR-06) [PROP]

### 8.1 Evaluation: enduring journal versus transfer (CR-06 §14.2)

| Criterion | Revision 2: workspace journal → destination continuation | **Revision 3: enduring journal J outside the workspace, mirrored synchronously to A and B** |
|---|---|---|
| Writable authoritative instances over the lifetime | Two, at different times; authority moves at FINAL-HANDOFF | **One (J), always** |
| Authority transfers | One, with an interruptible cut (counterexample A) | **None** |
| Retained copies | Snapshots at closures (lagging) | Mirrors at A and B, identical through the last acknowledged record (never lagging an acknowledged record) |
| Loss-sensitive tail (counterexample B) | Detectable only through pins and snapshots | **No acknowledged record can be lost by a single device loss.** It exists on three devices before anything depends on it. |
| Final closeout | Handoff, continuation and recovery-only destination records | Seal J in place; the survivor names J's sealed prefix, mirrored at A and B (§17) |
| Workspace retirement | Must avoid retiring the journal before handoff | The workspace never held history |
| Cost | Snapshot copies at closures | One mirrored append per record (three flushes); both destinations connected through every journal-writing transition |

**Conclusion [PROP; owner selection RD-09, RD-10].** The enduring journal eliminates authority transfer, and with it
the whole FINAL-HANDOFF / FINAL-CONTINUATION mechanism. Transfer is not needed. No alternative transfer contract
(CR-06 §14.3) is retained, so there is only one normative handoff rule: there is no handoff.

### 8.2 Location, discovery, identity and protection

| Property | Contract |
|---|---|
| Writable instance J | `%ProgramData%\GAS-GateB\history\<history_id>\` on the host system volume. J is **not** the workspace volume. Contents: `journal/NNNNNN.gj2` segments; `docs/` (every document a journal record names: A documents, observation documents, custody manifests, receipts, plans, closure documents, epoch-medium content files, preserved `workspace.id` bytes). |
| Protection | The ACL grants write to Administrators and SYSTEM only; it is created by the owner's host-setup procedure together with the executor lock [IMPL, OPV]. J is not claimed to be independent of the host: its independence comes from the mirrors. |
| Mirrors | `<A root>/GAS-GateB/<history_id>/journal/` and `docs/` on destination A, and the same on B. The executor writes them; no other writer exists. A mirror is never appended to independently and is never writable authority. |
| Discovery | The executor locates J from the authority record's `history` field. Nothing is discovered from the workspace. A verifier without the host locates the history from a destination root and the owner register. |
| Identity | GENESIS (seq 1) binds `history`, the executor-lock file identity (`lock`, §9.2), both mirror destination identities and the failure-domain declaration (V-07). Every SEGMENT-OPEN repeats `history`. |
| New workspace or new history | Genesis creates a new `history_id` directory. An existing sealed history is never reopened: HISTORY-SEALED is terminal. A new history's GENESIS names sealed predecessors in `prior=`. A workspace volume holding a `workspace.id` that names another history is refused (§16.6). |
| Storage accounting | J and each mirror: allowance 256 MiB per history, covering journal and documents (§27.4). Host system volume free-space requirement: at least 1 GiB at every transition open [PROP; owner selection RD-11]. |

### 8.3 Framing (GJ2) [PROP]

```
body  = "GJ2" "|" seq "|" prev "|" type *( "|" key "=" value )
line  = body "|c=" chain LF          ; chain = SHA-256(body), lowercase hex
```

- **Sequence and chain.** GENESIS has seq 1 and `prev` of 64 zeros. Each later record has seq = previous + 1, across
  segments, and `prev` = the previous record's `c`.
- **Types and length.** Types form the closed set of §18.3; fields appear in the catalog order. A line is at most
  16,384 bytes.
- **Uniqueness and conflict.** Every type has a uniqueness key. A second record with the same key is a
  CONFLICTING-APPEND, never an ignorable duplicate.
- **Segment open.** Every segment except the first begins with SEGMENT-OPEN. It binds the previous segment's length
  and SHA-256 and any torn tail (`torn=none`, or offset, length and SHA-256).
- **Rotation.** A segment is rotated at 16 MiB and on a torn tail.
- **Pre-creation.** The next segment file is pre-created and flushed when a segment opens [EMP E-6].

### 8.4 Commit, mirror and acknowledgement [PROP]

**Byte states (CR-06 §14.4):**

| State | Meaning | Who may rely on it |
|---|---|---|
| Syntactically complete | An LF-terminated line that parses and whose chain verifies | No one, by itself |
| Committed | Syntactically complete, `prev` and `seq` continue the previous committed record, and every earlier byte is committed. A property of the bytes in **one** copy. | Recovery, for classification only |
| Observed | Read back by the writer in this boot | — |
| Durably persisted | Survived a power loss on its device [EMP E-5] | — |
| **Acknowledged** | Committed and read back byte-identically in J **and** in both mirrors after each copy's flush. In degraded mode (§8.6): J plus the surviving mirror, under an acknowledged MIRROR-STATE `degraded`. | **Everything.** Only an acknowledged record may authorize or precede any effect, guest release or later record. |
| Independently anchored | Acknowledged; at least two copies on distinct failure domains | Completeness claims |
| Loss detectable | Every acknowledged record. Losing any one copy leaves two identical copies, and divergence between copies is detected at the next open. | — |

**Writer protocol (executor only):**

| Step | Action |
|---|---|
| W1 | For each copy (J, A, B), check that the file length equals the cached end offset. A mismatch is a conflicting append: stop and journal nothing more. Only recovery follows. |
| W2 | Write the encoded line at the cached offset of J, `force(true)`, then read back and verify. |
| W3 | Repeat W2 for mirror A, then for mirror B. |
| W4 | **Acknowledge.** Update the cached offsets and chain. Only now may anything that depends on the record start (§11.2). |
| W5 | If any copy fails W2/W3: do not acknowledge. Stop the transition (TRANSITION-STOPPED cannot itself be acknowledged, so the open transition is left for recovery). Recovery decides between continuing in degraded mode and refusing (§8.6). |

**Consequence for counterexample B.** LAUNCHED is acknowledged only after it is on three devices. A power loss on the
host can lose only J's unflushed tail. The mirrors hold every acknowledged record, so the registration cannot vanish
silently. Records that were written but not acknowledged have no dependent effect (W4), so losing them changes
nothing that happened. Recovery records the difference as a correction, and never as "no discrepancy".

### 8.5 Durability and failure cases

| Failure | Effect on the logical journal | Handling |
|---|---|---|
| Executor process crash | Unacknowledged tail may be complete in some copies and absent from others | Recovery takes the longest prefix present and identical in all available copies as acknowledged. Records beyond it in any copy are *committed but unacknowledged*. Each is treated as possibly authoritative for **classification** (an INTENT is possibly initiated, §9.6), but nothing further is authorized by it. |
| OS crash or power loss (host) | J may lose unflushed bytes or tear | Mirrors are on separate devices and hold every acknowledged record. Recovery compares the three copies (§8.7). |
| Namespace loss of a new file (segment or document) | A file may be missing after power loss even though its data was flushed [EMP E-6] | Every document's digest is journaled, and the document exists in three copies. A missing copy is restored only by recovery, from an identical copy, under CORRECTION `COPY-RESTORED`. Nothing is ever assumed. |
| Host system device failure (J lost) | Mirrors A and B hold the acknowledged history | QUARANTINE: only `reconcile`. J is restored byte-identically from a mirror by a reconcile transition that adopts CORRECTION `JOURNAL-RESTORED` (§8.8). |
| One destination failure | J and the other mirror hold the history | The degraded-mode rule (§8.6) |
| Two devices lost (common mode or multiple) | Possibly unrecoverable | **Outside the supported model** (§15.3). Refuse. |

### 8.6 Degraded mirror state

- **Detection.** A destination becomes unavailable, its identity changes, or its mirror diverges from J.
- **Immediate effect.** The executor stops (W5). Every ordinary transition then refuses at open.
- **Degraded mode.** A `reconcile` transition may record MIRROR-STATE `state=degraded|lost=<a|b>`, acknowledged in J
  and the surviving mirror. While the history is degraded:
  - **only** recovery observations, classification records, and the custody-restoration transition (§15.4) may be
    written;
  - no ordinary effect, no guest release (EPOCH-COMMITTED) and no source removal may occur.
- **Restoration.** A new destination B′ is established under a fresh owner-approved authority that names it in
  `custody`. The transition copies the acknowledged history and the documents byte-identically to B′ and verifies them.
  MIRROR-STATE `state=restored|replacement=<identity>` is then acknowledged on all three copies.

### 8.7 Torn, missing, divergent and conflicting history

| Condition | Detection | Behaviour | Recovery | Never |
|---|---|---|---|---|
| Torn tail in one copy | Trailing bytes after the last committed record | All transitions except `reconcile` refuse | New segment in **every** copy, opened by one identical SEGMENT-OPEN record. It binds each copy's torn bytes (copy, offset, length, SHA-256), which stay untouched. CORRECTION `TORN-TAIL` (V-18). | Truncate, rewrite or repair |
| Committed but unacknowledged record | Present in some copies beyond the common acknowledged prefix | `reconcile` only | Classified (possibly initiated if it is an INTENT; §9.6). The copies are made identical only by appending, in the new segment, a SEGMENT-OPEN that binds each copy's differing bytes. The record's content is never treated as authorizing. | Treat it as acknowledged |
| Missing prefix (segment missing or shortened in one copy) | SEGMENT-OPEN binding fails; copies differ | QUARANTINE | CORRECTION `COPY-RESTORED` from an identical copy, owner-adopted | Rebuild from projections |
| Divergent acknowledged prefixes (fork) | Copies disagree before the common end | QUARANTINE | CORRECTION `CONFLICTING-APPEND`; the owner decides with the pin history (§16.5) | Pick a branch automatically |
| Unknown version or type | Parser | Refuse | CORRECTION `UNKNOWN-RECORD` | Skip |
| Lost executor lock file or changed lock identity | Lock identity differs from GENESIS `lock` | Refuse | Owner host-setup restores it; CORRECTION `LOCK-REPLACED` adopted before use | Re-create silently |

### 8.8 Additive correction [PROP]

The Revision 2 contract is retained, with its vocabulary consolidated:

1. **CORRECTION-PROPOSED** is written by a `reconcile` transition. It binds:
   - `subject`;
   - `condition`, from `TORN-TAIL`, `COPY-RESTORED`, `JOURNAL-RESTORED`, `CONFLICTING-APPEND`, `UNKNOWN-RECORD`,
     `LOCK-REPLACED`, `CLOSURE-SUPERSESSION`;
   - `observed`;
   - `preserved_path` and `preserved_sha256` (exact original bytes, never altered);
   - `recovery_record`;
   - `finality`;
   - `interpretation`, from `NOT-A-COMMITTED-RECORD`, `HISTORY-QUARANTINED`, `COPY-REPLACED`, `CLOSURE-SUPERSEDED-BY`;
   - `evidence`;
   - `result_state`, from `CONTINUE`, `QUARANTINED`, `SUPERSEDED`.
2. **Owner adoption.** A fresh `reconcile` authority with `adopts_correction=<chain>`.
3. **CORRECTION-ADOPTED** names the proposal and the owner record. It takes effect from its own seq.

**Hard rules [PROP]:**
- A correction never classifies an effect outcome (only RECONCILED does, after finality).
- It never makes an OUTSTANDING or possibly-initiated effect terminal.
- It never authorizes retroactively.
- It erases nothing and conceals nothing.
- It never fabricates a successful history.

`PROJECTION-DIVERGENCE` is eliminated together with authoritative projections. `LOST-PREFIX` and
`LOST-TAIL-SUSPECTED` are replaced by `COPY-RESTORED`: with three copies, loss is a copy condition, not an unknowable
history condition.

### 8.9 Completeness statement [PROP]

The acknowledged history is complete if at least two of the three copies survive and agree. It is also complete if
exactly one copy survives and the most recent owner pin (§16.2) or the sealed survivor (§17) reproduces that copy's
chain at or beyond the last pinned record; in that case completeness holds **up to that pin**, and anything later in
the copy is QUARANTINED pending owner decision.

The design never infers completeness from matching inventory or from the absence of discrepancy. Where completeness
cannot be established, every ordinary transition refuses.

### 8.10 Projections

`vm-ids.txt` and any status listing are **disposable outputs**. They are regenerated from the journal on demand,
never read by any decision and never retained as authority. They are listed in the retirement plan as ordinary files.
The Revision 2 identity-projection family (R4) is eliminated.

---

## 9. Live ownership, the effect host and recovery (SD-IR-02; CR-02) [PROP]

### 9.1 Cross-process effect paths and the delegation decision (CR-02 §10.2)

| Path | Class | Necessary process boundary? | Revision 3 |
|---|---|---|---|
| Journal append, mirrors, documents (create-new, flush, read-back) | Executor-local file I/O | No | **In-process** in the executor (Java NIO) |
| Workspace directory create, export copy, preservation copy to A and B, file and directory delete, custody hashing | File effects | No: Java NIO performs them directly | **In-process.** The Revision 2 delegation of these is **eliminated**. |
| Owner-channel query (`gh`) | Read-only external process | Yes: the existing bounded runner (`OwnerDigestChannel.runBounded`) | Retained as a **read-only observation helper**. It is not a mutation path. |
| Hyper-V verbs: define, configure, VHD create, attach and detach, DVD attach and detach, start, stop, unregister | VMMS / WMI, class J | Yes: the supported interfaces are PowerShell Hyper-V cmdlets and WMI, which Java cannot call without new infrastructure | **Effect host**: one PowerShell process per transition |
| ISO build | IMAPI through PowerShell | Yes (no Java ISO writer without a new dependency) | Effect host (class H) |
| Read-only mount and unmount of the evidence VHDX | Storage, through PowerShell | Yes | Effect host (class H) |
| Inventory, VM state, free space, destination identity and job observations | Read-only | Yes, for the Hyper-V and WMI ones | Effect host `observe` instructions (read-only) |
| Guest recorders | In the guest | Inherent | Guest guard (§12.5) |
| VMMS jobs | External asynchronous producer | Inherent | Owned by the INTENT that created them (§9.6) |

**Result.** There are two mutation delegation paths in Revision 2: the PowerShell delegate runner, and Java child
delegates, both per effect, each with a per-effect secret. Revision 3 has **one** retained mutation path: one effect
host per transition, justified only for verbs Java cannot reach. No orchestration service is introduced.

### 9.2 The executor lock: two ranges, one ordering rule [PROP; EMP E-1]

The lock object is `%ProgramData%\GAS-GateB\executor.lock`. It is an empty file created by the owner's host-setup
procedure under a protected ACL. Its identity (volume serial and NTFS file index) is recorded in GENESIS `lock` and
compared at every acquisition. The file is never created, deleted or read as history by the tooling.

| Range | Name | Held by |
|---|---|---|
| Byte 0 | **E0 (executor)** | The executor (ordinary or recovery) for its whole life |
| Byte 1 | **E1 (effect)** | The executor until it spawns its effect host; then the effect host for its whole life. A recovery executor holds E1 itself for its whole life and runs only an observe-only effect host (below). |

**Acquisition rule (every executor, ordinary or recovery).**
1. `tryLock` E1 (exclusive, non-blocking). On failure: refuse with "an effect host or executor is live" and write
   nothing.
2. `tryLock` E0. On failure: release E1, then refuse.
3. Verify the lock identity against GENESIS. On mismatch: release both and refuse.

**Effect host rule.** The effect host acquires **only** E1, at start, with a bounded retry of at most 2 s. It holds E1
until exit and never acquires E0 except for the probe below.

**Spawn handover.** The executor, holding E0 and E1, spawns the effect host, then releases E1. The effect host takes
E1. If another executor X takes E1 in that gap, X then fails on E0 (held) and releases. The effect host retries. If it
cannot obtain E1 within 2 s it exits without any effect, and the executor journals nothing more and stops (EI recovery).

**Ownership invariant (DI-10).** *While any effect host holds E1, the only process that can hold E0 is the executor
that spawned it.* Proof: every E0 acquisition except the parent's happens while the acquirer holds E1 (rule 1 before
rule 2). The parent acquired E0 before the effect host existed. While the effect host holds E1, no other process can
hold E1, and so none can acquire E0. When the parent dies, E0 becomes free, and no other process can take it while the
effect host lives.

**Recovery exclusion.** A recovery executor cannot start while any effect host lives (rule 1). Conflicting executor
activity during a possibly-acting effect host is therefore impossible. This is what Revision 2's marker enumeration
did not enforce.

**Observe-only effect host in recovery.** A recovery executor never releases E1. Its effect host is spawned with
`--observe-only`, takes no lock, and accepts only `observe` instructions. Every mutating instruction kind is refused
by both the effect host and the executor (the TPLAN of a reconcile transition contains only observe slots).

### 9.3 The effect host and the actual-initiation gate [PROP; EMP E-2]

**Start.** The executor spawns
`powershell.exe -NoProfile -NonInteractive -File gateb\vm\Invoke-GateBEffectHost.ps1 --history <id> --transition <t>`.
The `--transition` argument is not secret. The effect host:
1. acquires E1;
2. verifies that its parent process is the executor named in TRANSITION-OPEN (pid and creation time);
3. reads a `hello` line carrying the per-transition key `k`;
4. checks SHA-256(`k`) = TRANSITION-OPEN `effect_key`.

Any failure means exit with no effect.

The Revision 2 per-effect secret is SIMPLIFIED to one per-transition key. The key's purpose is unchanged: a process
started by anyone other than the executor cannot obtain instructions.

**Per instruction (one effect each):**

| Step | Effect host action | Refusal |
|---|---|---|
| H1 | Receive `effect` with slot, try, kind, target, `intent_seq`, `intent_c` and parameters | Malformed → `refused` |
| H2 | **Intent durable.** Read J. A record at `intent_seq` with chain `intent_c` must exist, be an INTENT for this slot and try, and lie within the acknowledged prefix (present identically in J and both mirrors, or in the degraded set) | `refused reason=intent` |
| H3 | **Static match.** The kind and target equal the INTENT's | `refused reason=identity` |
| H4 | Perform the slot's **pre-invocation target observation** where the kind requires one (§11.1), and report it | `refused reason=precondition` |
| H5 | **Gate request.** Record h1 = its own monotonic `Stopwatch` timestamp and send `gate`. Wait for `go budget_ms=r` at most 5 s. | No `go` within 5 s, or `refuse` → `refused reason=gate` |
| H6 | **Parent-liveness probe.** `tryLock` E0. If it **succeeds**, the parent is gone: release it and refuse. If it fails, E0 is held, and by the invariant of §9.2 only by the parent. | `refused reason=parent-gone` |
| H7 | **Deadline.** Require `Stopwatch.now − h1 ≤ r − g`, where g is the gate allowance (§10.4) | `refused reason=deadline` |
| H8 | **Invoke** the one API call. Record `return_ms` = time from h1 to the return or acceptance. | — |
| H9 | Report `initiated` with `gate_ms`, `return_ms`, `job` and `late` (`late=possible` if `return_ms > r`) | — |
| H10 | For a class J kind with a job, poll the job to a terminal state within D_max, reporting `job` lines; then report `post` with the observation digest | Timeout → `post` absent; the executor applies §9.6 |

**The executor's side of the gate (C7).** On receiving `gate` for a slot, the executor re-checks immediately:
- it holds E0;
- the transition is open and the slot's INTENT is acknowledged;
- no OWNER result other than `match`, and no ANOMALY, since the INTENT;
- every bound of the controlling deadline (§10.3) is still in the future.

It replies `go budget_ms=r`, where r = D_ctrl − now on the executor's monotonic clock. Otherwise it replies `refuse`
and journals ABANDONED.

**Why the budget is conservative.** The executor computes r at an instant e1 that lies between h1 (when the effect
host sent `gate`) and h2 (when it received `go`). The effect host measures from h1. Because e1 ≥ h1, h1 + r ≤ e1 + r =
D_ctrl in real time. No cross-process clock or timebase is needed.

**Irrevocable admission boundary (CR-02 §10.3).** The boundary is the completion of H6 and H7. After it, the effect
host invokes without further checks.

| Question | Answer |
|---|---|
| Authority required at the boundary | An acknowledged INTENT; a `go` issued under a live E0 holder within its budget; the effect-host key |
| Is physical initiation still possible after the parent dies? | Only inside the window between H6/H7 and H8, which is bounded by g and by scheduling. If the parent dies inside that window, the invocation still happens. |
| Latest permitted initiation | h1 + r − g at the gate. The actual call time lies in [gate, return]. If `return_ms > r`, late initiation is **detected** and recorded as `late=possible`, and the transition stops after observing settlement (§10.4). |
| Complete potential effect population | Exactly the one call named by the INTENT. The effect host performs one invocation per `effect` instruction and accepts no instruction after parent loss. |
| How recovery detects it | The INTENT exists without a settlement, so the slot is possibly initiated (§9.6). |
| How conflicting activity is excluded | The orphaned effect host holds E1, so no executor can start until it exits (§9.2) |
| What establishes affirmative finality | Per class (§9.6) |

This removes the Revision 2 gap. No check is separated from the invocation by more than the gate allowance plus
scheduling delay, and no recovery or second executor can run while an effect could still be initiated.

### 9.4 Effect host lifecycle and parent loss

| Event | Effect host behaviour | Executor behaviour |
|---|---|---|
| Parent dies before H6 | H6 succeeds in taking E0 → `refused`; exit; E1 released | — |
| Parent dies between H6 and H8 | The invocation proceeds (inside the boundary). Stdout breaks, so the effect host finishes H8–H10 locally, writes nothing authoritative, and exits. | Recovery later classifies the slot by §9.6 |
| Effect host dies at any point | E1 released by the OS | Executor: `post` absent → OUTSTANDING (H) or job tracking (J) → §9.6; stops initiating |
| Executor finishes the transition | Sends `exit`; the effect host exits | Waits for exit (E1 back), then writes TRANSITION-CLOSED |

### 9.5 Producer mapping table (CR-02 §10.6)

| Producer | Effects | Owner | Authority | Initiation gate | Outstanding state | Finality observation | Recovery disposition |
|---|---|---|---|---|---|---|---|
| Executor (Java, in-process) | Journal and mirror appends; document create-new at J/A/B; workspace directory create; export copy; preservation copy; file and directory delete; custody hashing | The transition's executor (E0) | The transition's A | §11.2 C7, in-process immediately before the OS call | INTENT without SETTLED or ABANDONED | Class P: the executor process is gone, which is implied by acquiring E0 and E1 | Observe the target; RECONCILED `SETTLED-OK` / `NO-EFFECT` / `AMBIGUOUS` |
| Effect host (PowerShell) | ISO build; read-only mount and unmount | The transition's executor through the effect host (E1) | Same A; the INTENT | H5–H7 round-trip gate | INTENT without SETTLED | Class H: the effect host is gone (E1 acquirable). The synchronous call ended with it. | As above |
| Effect host → VMMS | Define, configure, VHD create, attach and detach, DVD attach and detach, start, stop, unregister | As above | As above | As above | INTENT without SETTLED; or INITIATED `job=<id>` without a terminal `job` | Class J (§9.6) | As above; OUTSTANDING until class-J finality |
| Guest guard and recorder | Claims, attempt directory and logs, members, freeze/unit, OUTCOME, STATUS | The claiming guest process | EPOCH-COMMITTED + epoch medium | G1–G9 (§12.5), plus the per-sub-effect deadline (§12.6) | A claim without OUTCOME | The epoch has ended (VM observed Off with finality, or the epoch window passed plus the guest stopped) | Classified INTERRUPTED or by outcome; never re-claimed |
| Owner-channel runner | None (read-only) | Executor | — | — | — | Process bounded at 30 s | Indeterminate → OWNER `indeterminate` → stop (§10.7) |

### 9.6 Outstanding tasks and affirmative finality (CR-02 §10.4) [PROP; EMP E-3]

| Class | Finality is established only by |
|---|---|
| N (executor-local journal record) | Trivial |
| P (executor in-process file effect) | Acquisition of E0 and E1 by a later executor. The OS call ran inside the dead process. |
| H (effect-host synchronous verb) | Acquisition of E1 by a later executor |
| J, job id recorded | Observation of that job in a terminal state (`JobState` ∈ {Completed, Terminated, Killed, Exception}) |
| J, `job=none` reported by INITIATED | The method returned "completed" synchronously, so the call was final at return. The report is journaled. |
| J, no INITIATED (the call outcome is unknown), **or** the recorded job is no longer enumerable without an observed terminal state | **Not established** by any of these: effect-host death, job absence, timeout, unchanged target, or failed observation. Finality is established only by **VMMS-restart finality**: the observed VMMS service start time (or host boot time) is later than the INTENT, **and** E-3 has established for this job class that VMMS jobs do not survive a VMMS restart, **and** a fresh target observation is taken after that restart. Until then the slot is **OUTSTANDING**. |

**Rules [PROP, DIR D4-46AL]:**
- A missing process, a missing job, a timeout or an unchanged resource is never finality.
- A reboot or VMMS restart is not finality by itself. It counts only for class J, and only after E-3 establishes the
  class-specific behaviour.
- The design never initiates a restart. A restart to obtain finality is a separate operational action that needs its
  own owner authorization, which is not granted here.
- While any slot is OUTSTANDING, every transition except `reconcile` refuses. A conflicting operation on the slot's
  target is refused.
- If E-3 fails, class J effects whose job evidence is lost stay OUTSTANDING permanently. The affected scope then
  cannot close. That is a disclosed feasibility limitation (§30.3).

**Concurrent recovery.** The lock admits one recovery. A second recovery refuses at E1 or E0 with no write. An
interrupted recovery is itself an open transition: the next reconcile authority lists both the original and the
interrupted recovery in `recovers` (§18.1). Its finality step covers the earlier recovery executor and its
observe-only effect host as class P and class H producers.

### 9.7 Recovery transition (fresh authority, observation only) [PROP]

**Authority.** A distinct owner-approved record:
- `operation=reconcile`;
- the stage of the original;
- `recovers=<transition>|<chain of its TRANSITION-OPEN>[,…]`;
- `adopts_correction` (`none` or a proposal chain);
- a fresh pin at exactly the current acknowledged head (§16.2);
- its own `valid_until`.

It references the original and never re-admits the original's A. The original's expiry is irrelevant.

| Phase | Records | May do |
|---|---|---|
| R1 Acquire | E1, then E0 (§9.2); journal and mirror comparison (§8.7); TRANSITION-OPEN `operation=reconcile` | Journal only |
| R2 Finality | One FINALITY record per original slot that is unsettled, with basis ∈ {`exited-P`, `exited-H`, `job-terminal`, `returned-completed`, `vmms-restart`, `abandoned`}, or `result=pending` | Observe-only effect host |
| R3 Observation | OBSERVATION per unsettled slot: target state, tag and nonce attribution, VM state, attachment, claims | Read-only |
| R4 Classification | RECONCILED `SETTLED-OK` (expected post-state, positively attributed, finality) / `NO-EFFECT` (finality and unchanged pre-state) / `AMBIGUOUS` | Journal only |
| R5 Resolution | TRANSITION-RESOLVED (counts and `remainder`), then TRANSITION-CLOSED of the reconcile transition. Or, if any finality is pending, TRANSITION-STOPPED `cause=finality-pending`, leaving the original open. | Journal only |
| R6 Correction (if needed) | CORRECTION-PROPOSED; adoption needs a further reconcile authority | Journal only |

**Separation.** A recovery transition performs **no mutation**. Any remainder needs an ordinary authority with
`after=<TRANSITION-RESOLVED chain>` whose TPLAN is exactly the remainder, or an owner-approved new plan. AMBIGUOUS slots
are never retried automatically; the default is to preserve.

### 9.8 Positive provision attribution [PROP; EMP E-9] (retained, reassessed)

The CR-02 §10.5 reassessment confirms both mechanisms are still necessary:

- **The creation tag is necessary.** The VM GUID cannot be pre-assigned, and names and times are not attribution
  (D4-46AC). The tag is `Notes=gateb:<history>:<nonce>`, set in the same WMI `DefineSystem` call.
- **The nonce path is necessary.** A disk's identifier is learnt only after creation. The path is
  `Guests/<guest>-<n32>/…`, recorded in the INTENT before creation.

**Attribution rule:**
- A VM is attributed to a slot iff its Notes equal the slot's tag **and** its configuration path lies under the slot's
  nonce directory.
- A file or directory is attributed iff its path equals the INTENT's nonce-bearing target.

**Adequacy.** Adequate only if E-9 shows the tag is present on every observable VM created by `DefineSystem`,
including a VM observed while the job is still running. Until E-9 holds:
- a VM with the guest's name but without a verifiable tag is AMBIGUOUS and preserved;
- classification waits for class-J finality (§9.6), so an "early lookup before R4" cannot attribute.

**Cases:**

| Case | Handling |
|---|---|
| Interrupted creation | §9.6, then the tag |
| Lookalike | UNATTRIBUTED; preserved; never in a plan |
| Reused name | Irrelevant |
| Delayed creation | Prevented by finality |
| Two recovery contenders | Lock (§9.6) |

### 9.9 Provision-only retirement authority [PROP, DIR D4-46AC] (retained)

- **Authority.** A provision-stage record with `operation=retire-provision`, `schedule=none-provision`,
  `vm`/`bios` = the attributed identity or `none`, `plan=<sha256>`, and a fresh pin.
- **Applicability.** The scope's journal shows no record-stage transition, LAUNCHED, EXPORT-SETTLED or receipt. No
  transition of the scope is open, and no slot is OUTSTANDING.
- **Population.** Only positively attributed resources. AMBIGUOUS and unattributed resources are excluded and
  preserved, and they block the abandoned-scope closure until a separately authorized resolution.
- **Result.** TRANSITION-CLOSED of the `retire-provision` transition. A later `close-scope` transition then writes
  SCOPE-CLOSED `kind=abandoned`.
- **Prerequisite [DIR AC].** This authority must be implemented and independently reviewed before any live Model A
  authority is used.

### 9.10 Genesis recovery

A partial genesis is a J directory, a mirror directory or a workspace root, with no acknowledged GENESIS. Handling:
- Every transition except a genesis-shaped `reconcile` refuses. That reconcile authority has stage provision, the
  original operation `history-open` and pin `genesis`.
- The reconcile records the observed partial state in a new GENESIS with `recovered_partial=<listing digest>` in a new
  history directory, and leaves the partial bytes untouched.
- A `workspace.id` with no acknowledged GENESIS makes the history AMBIGUOUS. The owner decides.

---

## 10. Authority, canonical A, the controlling deadline and freshness (SD-IR-03; CR-03) [PROP]

### 10.1 Canonical A (`a_format=2`)

A is a key=value document (§18.2, V-06). It contains the transition's immutable base fields, in canonical order, and
then the transition plan as repeated `slot` lines. The Revision 2 TPLAN family is CONSOLIDATED into A. Its SHA-256 is
`a` in TRANSITION-OPEN and in every INTENT of the transition.

**Equality is field-by-field recomputation.** At every slot's C2 the executor re-derives each base field from its
source and compares it byte for byte with the A text bound in TRANSITION-OPEN. The sources are:
- a fresh owner-channel read;
- the record and schedule bytes;
- a fresh observation of host, VM and BIOS identity;
- `workspace.id`;
- the executable binding;
- the effective limits.

Any difference produces ANOMALY `kind=verification` naming the field, and no further effect may begin.

**Derived fields** (VM GUID and BIOS after creation, disk identifiers, epoch-medium ISO digests, export manifest
digests) are never written into A. Each is bound by its own record (IDENTITY, MEDIUM-BUILT, EXPORT-SETTLED) before
any use, and the INTENT that uses one names it in `uses=`.

### 10.2 Distinctions (CR-03 §11.3, CR-01 §9.3)

| Concept | Meaning | Record |
|---|---|---|
| Historical authorization | The owner approved this record, pinned at this head | Owner channel; TRANSITION-OPEN |
| Current permission to proceed | This transition still holds a matching, fresh owner observation, is unexpired and has no anomaly | OWNER, ANOMALY |
| Prepared intent | The executor has computed the slot, target, expectation and deadline | — (memory) |
| Committed intent | The INTENT bytes are committed in at least one copy | INTENT |
| Acknowledged intent | The INTENT is on all copies (§8.4). Only now may initiation be requested. | INTENT (acknowledged) |
| Final eligibility | The executor's C7 answer to a gate request: `go budget_ms=r` | (no record; ABANDONED on refusal) |
| Actual external invocation | The one API or OS call | INITIATED (`gate_ms`, `return_ms`) |
| Irrevocable external acceptance | The external system has accepted the call: the OS call entered (P, H) or VMMS returned "completed" or "job started" (J) | INITIATED `job` |
| Outstanding execution | Accepted, not yet observed terminal | INITIATED without SETTLED; OUTSTANDING |
| Observation | A post-state reading | OBSERVATION / `post` |
| Settlement | The expected post-state is observed (`SETTLED`), or finality holds with the pre-state unchanged (`NO-EFFECT`) | SETTLED |
| Current permission to consume an epoch (guest) | The guest holds the epoch medium, inside `admit_by` for the phase (§12.6) | Guest claim |

### 10.3 The single controlling deadline (CR-03 §11.2)

For each slot, at intent preparation (C5) and again at final eligibility (C7), the executor computes, on its own
monotonic clock (milliseconds since TRANSITION-OPEN, `mono`):

```
D_ctrl(slot) = min(
   V        = mono(valid_until) − margin(kind),        authority expiry less the slot's own completion margin
   O        = t_owner + W(kind),                       owner freshness: W_obs ordinary, W_des designated
   T        = t_target + W_tgt,                        target-observation freshness (if the slot needs one)
   R        = t_resource + W_tgt,                      resource-observation freshness (if storage-increasing)
   C        = t_custody + W_cust,                      custody-observation freshness (if a source removal)
   S        = t_intent + Δi,                           slot deadline from intent commitment
   P        = phase or epoch bound, if the slot depends on one (e.g. an epoch's media attach before not_after)
   X        = any stricter admitted constraint (limits, owner record), converted the same way )
```

where:
- `t_owner`, `t_target`, `t_resource` and `t_custody` are the executor-monotonic instants at which each observation was
  **requested**. Using the request instant overestimates age, so it is conservative.
- `margin(kind) = D_max(kind) + 120 s` (completion margin, retained from Revision 2 F4).
- `mono(valid_until) = mono_0 + (valid_until − utc_0) − σ_host`, where `utc_0` and `mono_0` are captured together at
  TRANSITION-OPEN and σ_host is the host-clock uncertainty bound (§10.6).

**Conversion rule (conservative).** UTC enters only once, at TRANSITION-OPEN, reduced by σ_host. After that every
comparison uses the non-regressing monotonic clock. A later UTC change cannot extend any deadline. If
`|(utc_now − utc_0) − (mono_now − mono_0)|` exceeds 2 s + 0.5 % of the elapsed time at any refresh, the executor journals
ANOMALY `kind=clock` and treats the authority as expired (no new effect) [EMP E-11].

**Carrying it to the initiator.**
- In-process effects: the executor checks `mono_now ≤ D_ctrl − g` immediately before the OS call.
- Effect-host effects: the executor answers the gate request with `budget_ms = D_ctrl − mono_now`. The effect host
  enforces `stopwatch_now − h1 ≤ budget − g` (§9.3 H7).
- Guest effects: §12.6.

**Which changes invalidate a slot.** Any one of the following, after the INTENT, makes the executor answer `refuse`
and journal ABANDONED:
- OWNER `withdrawn`, `replaced` or `indeterminate`;
- any ANOMALY (verification, clock, unauthorized state change, unattributed or missing resource);
- a new OBSERVATION of the target that differs from the one the INTENT names;
- a MIRROR failure (§8.6);
- D_ctrl passing.

**Counterexample (§5.3) under Revision 3.** The resource observation is requested at t=0, the INTENT is acknowledged at
t=25, and the gate request arrives at t=29 with W_tgt = 30 and g = 2. Then:
- D_ctrl = min(T = 30, S = 25 + 30 = 55, …) = 30;
- the executor answers with budget = 30 − 29 = 1 s;
- the effect host has 1 − 2 < 0 s left at H7, so it refuses.

The t=45 invocation **cannot occur**. To proceed, the transition must re-observe, which means a new OBSERVATION and a
new INTENT `try` inside a new transition, or a re-observation before the INTENT in the same slot preparation.

### 10.4 Initiation semantics per effect class and the gate allowance (CR-03 §11.3)

| Class | Initiation | Enforceable admission boundary | Bound on the gate-to-invocation delay | Irrevocable acceptance | Settlement |
|---|---|---|---|---|---|
| N journal record | The acknowledged write | W1–W4 | — | Acknowledgement | Itself |
| P executor file effect | The OS call (create, write, delete) | In-process check immediately before the call | g, and detected afterwards (below) | Call entry | Post-observation (existence, digest, absence) |
| H effect-host synchronous verb | The cmdlet or COM call | H6–H7 | g, and detected afterwards | Call entry | `post` observation |
| J VMMS verb | The WMI method call | H6–H7 | g, and detected afterwards | Method returns `0` (completed) or `4096` (job started) | Job terminal + post-observation; or §9.6 |
| G guest sub-effect | The file create or the freeze/unit call | §12.6 per-sub-effect check | g_guest, and detected afterwards | Call entry | OUTCOME |

**Gate allowance and detection [PROP].** No software check can be atomic with an external call: the process may be
descheduled between them. The design therefore:
1. reserves a gate allowance g (proposed 2 s; guest g_guest 2 s) inside every deadline;
2. records `gate_ms` and `return_ms` against the initiator's own clock;
3. sets `late=possible` when `return_ms > budget`. The invocation then possibly happened after D_ctrl. The executor
   journals ANOMALY `kind=late-initiation`, observes the slot to settlement, initiates nothing further, and ends with
   TRANSITION-STOPPED `cause=late-initiation`. The owner sees the anomaly at the next authority issuance.

Exposure from a late initiation is therefore bounded by detection, not by assertion. It is limited to the single
invocation already past its gate, and nothing further follows it. Measured timings (E-12) may tune g but cannot replace
this rule.

### 10.5 Timeouts

Every kind has `D_max(kind)` (§10.8). If no terminal observation arrives by D_max, the executor:
- journals OUTSTANDING;
- initiates nothing further;
- keeps observing up to 4 × D_max;
- then writes TRANSITION-STOPPED `cause=outstanding`.

**A timeout proves nothing about effect termination** [DIR D4-46AM]. It only proves that no further effect was
initiated. Finality follows §9.6.

### 10.6 Clocks, skew and anomaly [PROP; EMP E-8, E-11]

| Symbol | Meaning | Proposed value | Direction |
|---|---|---|---|
| σ_host | Bound on host UTC error relative to true time | 2 s | Subtracted from `valid_until` (shortens) |
| δ_guest | Bound on guest UTC error relative to true time | 60 s | Subtracted from the guest window (shortens, §12.6) |
| Clock anomaly | `|ΔUTC − Δmono|` above 2 s + 0.5 % of elapsed time, or a UTC step back of more than 2 s | — | Authority treated as expired |
| g, g_guest | Gate allowance | 2 s, 2 s | Subtracted from every budget |

Revision 2's δ = 300 s, which extended guest admission past `not_after`, is **withdrawn**. Skew can only shorten an
approved window.

### 10.7 Owner observation, withdrawal and indeterminate state (CR-03 §11.4)

**Reading the channel.** A successful observation means the owner channel (unchanged, §13.5) returned, within its
30-second bounded query and with the login checks passing, a value equal to `record_sha256`. The executor journals
OWNER `result=match` with the request instant.

**Results other than `match`.** A timeout, error, login mismatch or unparseable reply is `indeterminate`. A different
value is `withdrawn` (unset) or `replaced`. On any of these:
- no new slot may pass C7;
- in-flight effects are observed to settlement only;
- the executor writes TRANSITION-STOPPED `cause=owner-<result>`.

A later successful read never resumes a stopped transition. A **late reply**, arriving after the 30 s bound, is
`indeterminate`, and its value is ignored.

**Freshness windows:**

| Rule | Proposed |
|---|---|
| W_obs, ordinary owner freshness | 600 s |
| W_des, designated owner reconfirmation (a fresh read is requested for the slot) | 120 s |
| Idle refresh while a transition is open | every 300 s (W_obs / 2), including during guest runs |
| Δi, intent-to-gate slot deadline | 30 s |
| W_tgt, target and resource observation freshness | 30 s |
| W_cust, custody observation freshness for source removal | 900 s (both destinations; §15.4) |
| T_epoch | 1,800 s (bounded alternatives 900 / 1,800 / 3,600) |

**Designated effects (W_des).** These need a fresh read:
- TRANSITION-OPEN;
- every VM-class verb (define, configure, VHD create, attach and detach, DVD attach and detach, start, stop,
  unregister);
- read-only mount and unmount;
- EPOCH-COMMITTED;
- every source removal (§15.4);
- SCOPE-CLOSED;
- FINAL-SETTLED;
- the survivor write;
- HISTORY-SEALED.

**Maximum delay from withdrawal to refusal of new effects:**

| Contract | Bound | Basis |
|---|---|---|
| Host, ordinary effect | ≤ W_obs = 600 s after the last successful read before the withdrawal (no new gate passes after O) | D_ctrl term O |
| Host, designated effect | ≤ W_des = 120 s | D_ctrl term O |
| Host, final non-VM deletion tail | Same rules: every deletion is a slot under D_ctrl; every source-removal deletion is designated | No tail runs on an older observation |
| Host, late initiation | One invocation possibly past its gate (detected, §10.4) | §10.4 |
| Offline guest | ≤ the remaining epoch window: at most T_epoch from EPOCH-COMMITTED, also bounded by `valid_until` − σ_host (§12.6). The guest cannot observe withdrawal. | §12.6 |
| Already initiated effect | Observed to settlement; ≤ D_max then OUTSTANDING; no new effect | §10.5 |

A finite bound exists for every contract. The offline guest bound is the largest, and it is stated rather than hidden.

### 10.8 Effect-duration ceilings and admission margin [PROP; methodology approved conditionally (D4-46AM); numbers not approved]

| Kind | D_max | Kind | D_max |
|---|---:|---|---:|
| Journal append (three copies, flush and read-back each) | 15 s | Owner-channel query | 30 s |
| Document create-new at J, A and B (≤ 1 MiB) | 30 s | Epoch medium ISO build (≤ 4 MiB) | 300 s |
| Workspace directory create | 30 s | Epoch medium attach or detach | 120 s |
| VM define (WMI) | 300 s | Guest start or stop (to Running or Off) | 600 s |
| VM configure (one setting group) | 120 s | Read-only mount or unmount | 300 s |
| VHD create (dynamic) | 300 s | Export copy | 120 s + size / 20 MiB s⁻¹, capped at 3,600 s |
| VHD attach | 120 s | Preservation copy to one destination | 120 s + size / 20 MiB s⁻¹, capped at 3,600 s |
| VM unregister | 600 s | Custody verification (both destinations) | 120 s + 2 × size / 20 MiB s⁻¹, capped at 3,600 s |
| File delete (≤ 64 GiB) | 300 s | Directory delete (empty) | 30 s |
| Target, resource or VM-state observation | 60 s | Job poll interval | 2 s |

**Outliers (CR-03 §11.6).**
- A copy, custody verification or delete whose computed D_max exceeds the 3,600 s cap is split into members or batches
  of at most 1 GiB, each its own slot.
- A member larger than 64 GiB is refused (none is expected; the evidence disk is the largest object).

**Admission margin (methodology approved conditionally).** At TRANSITION-OPEN:

```
M_adm = Σ_{slots in A} ( D_max(kind) + Δi + g )
      + E × T_epoch                                    (launch transitions; E = epochs)
      + N_designated × 30 s                            (owner reads)
      + 4 × max_{J slots} D_max(kind)                  (OUTSTANDING observation allowance, §10.5)
      + 900 s                                          (reserve)
```

TRANSITION-OPEN refuses unless `mono(valid_until) − mono_now ≥ M_adm`. M_adm is journaled (`margin_s`). The margin
is a refusal criterion only. It never authorizes an effect after expiry, because each slot's V term still applies.

---

## 11. Effect inventory, commitment sequence and resource commitment (SD-IR-03) [PROP]

### 11.1 Effect inventory (consolidated)

**Check codes:**

| Code | Check |
|---|---|
| O | Ownership: E0 held, transition open, no other open transition, no OUTSTANDING slot |
| A | A recomputation |
| D | Designated owner read |
| T | Target observation |
| R | Resource observation |
| C | Dual custody observation |
| V | VM precondition: Off or Running as stated; never Saved; no snapshot; checkpoint type Disabled |

Every slot is also subject to D_ctrl (§10.3). Class N/P/H/J/G is as in §10.4.

| EI | Effect | Producer | Checks | Class | Settlement observation |
|---|---|---|---|---|---|
| EI-01 | Genesis: J and mirror directories, GENESIS, workspace root, `workspace.id` | Executor | O A D; J absent; A/B roots hold only histories named in `prior`; workspace root absent or empty | N + P | GENESIS acknowledged; root and `workspace.id` bytes equal |
| EI-02 | Journal and document append (three copies) | Executor | O | N | Read-back ×3 |
| EI-03 | Workspace directory create (guest nonce dir, media, exports) | Executor | O A T R | P | Exists, empty |
| EI-04 | VM define (`DefineSystem`, Notes tag, config under the nonce dir) | Effect host | O A D T R V(no tagged VM) | J | Tagged VM; GUID and BIOS → IDENTITY |
| EI-05 | VM configure (CPU, memory, firmware, Secure Boot, `AutomaticStartAction=Nothing`, `AutomaticStopAction=ShutDown`, `CheckpointType=Disabled`, integration services) | Effect host | O A D T V(Off) | J | Settings read back equal |
| EI-06 | VHD create (system, evidence) at a nonce path | Effect host | O A D T R | J | `DiskIdentifier` → IDENTITY |
| EI-07 | VHD attach | Effect host | O A D T V(Off) | J | Attachment observed |
| EI-08 | Installation DVD attach or detach (`media` digest) | Effect host | O A D T V(Off) | J | Observed |
| EI-09 | Setup start | Effect host | O A D T R V(Off; installation DVD only) | J | Running |
| EI-10 | Guest stop (any phase): an observed guest-initiated Off, or `Stop-VM` (graceful) | Effect host | O A D T | J | Off |
| EI-11 | LAUNCHED (attempt registration, epoch commitments) | Executor | O A; previous launch TERMINAL; attempts admissible; `launch_seq` + 1; L_max | N | Acknowledged |
| EI-12 | **EPOCH-COMMITTED(e)** | Executor | O A D; VM Off; e ≤ E_max; no epoch of this launch possibly active (§12.3) | N | Acknowledged ⇒ the epoch is **possibly active** |
| EI-13 | Epoch medium build (`Media/<launch>/GASPV-<e>.iso`, create-new) | Effect host | O A T R | H | ISO and content digests → MEDIUM-BUILT |
| EI-14 | Epoch medium attach (DVD location fixed by the procedure) | Effect host | O A D T(ISO re-hash = MEDIUM-BUILT) V(Off) | J | Attached (host custody fact) |
| EI-15 | Guest start (epoch) | Effect host | O A D T R V(Off; exactly the epoch medium; no snapshot) | J | Running |
| EI-16 | Read-only mount and unmount of the evidence VHDX | Effect host | O A D T V(Off) | H | Mounted read-only, volume identity, drive letter; then not mounted |
| EI-17 | Claims observation (read-only, from the mount) | Effect host (`observe`) | O | N | OBSERVATION `kind=claims` |
| EI-18 | Epoch medium detach | Effect host | O A D T V(Off) | J | Detached |
| EI-19 | LAUNCH-TERMINAL | Executor | O A; §12.4 terminal condition | N | Acknowledged |
| EI-20 | Export directory and member copy (batches ≤ 1 GiB; partial members retained as adverse) | Executor | O A T R | P | Member digests |
| EI-21 | Custody manifest document; EXPORT-SETTLED | Executor | O A | P + N | Digest |
| EI-22 | Preservation copy to destination A and to destination B (create-new, separate slots) | Executor | O A T(destination identity) | P | Read-back digests |
| EI-23 | Receipt and plan documents | Executor | O A | P | DOCUMENT |
| EI-24 | VM unregister (`DestroySystem`; indirect: the enumerated configuration files) | Effect host | O A D C T V(Off; no snapshot; not Saved; attachments as planned) | J | No VM with the GUID; planned disks present; config files absent |
| EI-25 | VHD delete, medium ISO delete, local export member and directory delete, enrolment local-copy delete, other file and empty-directory delete | Executor | O A T; **D and C if a source removal** (§15.4) | P | Absent |
| EI-26 | Closure document; SCOPE-CLOSED | Executor | O A D C(closure inputs) | P + N | DOCUMENT; acknowledged |
| EI-27 | Final inputs preservation (`workspace.id` bytes and the final inventory to `docs/`, mirrored) | Executor | O A D | P | DOCUMENT |
| EI-28 | Final retirement of workspace objects (§17) | Executor / effect host | As EI-24 and EI-25 | P / J | Absent |
| EI-29 | FINAL-SETTLED; survivor document at A and B; HISTORY-SEALED | Executor | O A D C | N + P | Read-back at A and B |
| EI-30 | Recovery records (FINALITY, OBSERVATION, RECONCILED, TRANSITION-RESOLVED, CORRECTION-*, MIRROR-STATE) | Recovery executor | O A (recovery A) | N | Acknowledged |
| EI-31 | Owner-channel read; inventory, free-space, destination-identity and job observations | Executor / effect host | O | N | OWNER / OBSERVATION |
| EG-01 | Guest epoch and phase claim (create-new) | Guest guard | G1–G9 (§12.5) | G | Read-back |
| EG-02 | Attempt directory, `ADMISSION-<phase>.txt`, auxiliary logs | Recorder after EG-01 | Claim held; per-sub-effect deadline | G | — |
| EG-03 | Freeze/unit apply (`FreezeCli`) | Recorder after EG-01 | Claim held; per-sub-effect deadline | G | OUTCOME `freeze` |
| EG-04 | Evidence member writes | Recorder | Claim held; per-sub-effect deadline | G | — |
| EG-05 | Freeze/unit release; OUTCOME; STATUS (settlement writes) | Claim owner | Claim held; **settlement, not new** (§12.6) | G | Read-back |

**Indirect and implicit effects:**
- *Define* writes configuration under the nonce directory.
- *Unregister* removes those files. Saved-state and checkpoint files are refused by precondition.
- *Mount* may assign a drive letter and trigger host volume services [EMP E-13].
- *Host shutdown* stops the guest through `AutomaticStopAction`. This is observed, not an executor effect.
- *Host start* starts nothing (`AutomaticStartAction=Nothing`, re-observed before every start) [EMP E-4].
- Any VM state change the executor did not initiate produces ANOMALY `kind=unauthorized-state-change`, after which the
  transition stops initiating.

Unsupported implicit effects refuse before commitment: checkpoint creation, merge, saved-state creation or discard, and
disk compaction or expansion beyond the counted maximum.

**Retired operations.** The following are retired:
- `authority` (the standalone medium build);
- `media` (consolidated into provision's C3 observation of the installation ISO digest);
- `resume` as an authority operation (epochs of one launch run inside one `record` transition);
- `checkpoint`;
- `Restart-VM`.

### 11.2 Commitment sequence (every slot)

| Step | Action | On failure |
|---|---|---|
| C1 Ownership | E0 held; transition open; slot in A; no prior record for this (slot, try) | Refuse the slot |
| C2 Authority | Recompute A field by field; bind derived fields | ANOMALY `verification` → stop |
| C3 Observation | Target, resource and custody observations as the kind requires, each requested at a recorded `mono` instant; OBSERVATION records | Refuse → stop |
| C4 Freshness | Designated owner read if required; compute D_ctrl; require `D_ctrl − mono_now ≥ Δi_min` (5 s) | Stop |
| C5 Intent | INTENT (slot, try, kind, target, expect, uses, obs, `deadline_ms` = D_ctrl, `a`); acknowledged (W1–W4) | Journal failure → stop; nothing initiated |
| C6 Request | In-process: proceed to C7. Effect host: send `effect`; the effect host runs H1–H5. | Effect host refusal → ABANDONED `by=effect-host` |
| C7 Final eligibility | Re-check O, ownership, OWNER and ANOMALY since C5, mirror state, and `mono_now ≤ D_ctrl − g`. In-process: proceed. Effect host: reply `go budget_ms`. | ABANDONED `by=executor`, reason ∈ {owner-state, verification, observation-age, deadline, mirror} |
| C8 Initiation | In-process OS call; or effect host H6–H8 | Effect host refusal after `go` → ABANDONED `by=effect-host` |
| C9 Report | INITIATED with `gate_ms`, `return_ms`, `job`, `late` | — |
| C10 Settlement | SETTLED `outcome=SETTLED` (expected post-state, attributable) or `NO-EFFECT` (finality + unchanged pre-state) | OUTSTANDING (§10.5) |

**ABANDONED establishes non-initiation** only when it is written by the executor before any `go`, or reported by the
effect host before H8. In either case the only process that could initiate has declared that it will not. An INTENT
with no later record is possibly initiated, and recovery classifies it only with finality (§9.6).

### 11.3 Transition plan

The TPLAN is the `slot` lines of A (§18.2). Its sources:

| Transition | Slots |
|---|---|
| history-open | Fixed genesis template |
| provision | Derived deterministically from the record's guest specification |
| setup | Start, stop observation, installation DVD detach |
| record (launch) | Per epoch: build, attach, start, stop; then mount, claims, unmount, detach |
| export | Mount, claims, directory, batches, manifest, unmount |
| preserve | Copies to A, copies to B, receipt, plan |
| close-scope | Closure document |
| final-preserve | Final inputs, final receipt, final plan |
| retire-provision, cleanup, final-closeout | **Exactly the owner-approved plan's lines** (`plan=` in the record). The plan's derivation and approval precede the authority. |
| reconcile | Observe slots only |

A slot not in A cannot be intended (C1). A retry is a new `try` in a **new transition** under a **new authority**.

### 11.4 Resource commitment (CR-03 §11.7) [PROP]

**Accounting scope:**

| Volume or store | Constraint | Counted objects |
|---|---|---|
| Workspace volume (F:) | Ceiling, floor and headroom [REQ R-2] | Every Gate B object at its maximum: VMs (configuration ≤ 64 MiB), VHDX at capacity, saved-state reserve for a start, epoch ISOs, export attempts (including INCOMPLETE), and partial files of unsettled or NO-EFFECT slots |
| Host system volume (J) | Free space ≥ 1 GiB at open [PROP] | Journal and documents (allowance 256 MiB per history) |
| Destination A and destination B (each) | The destination capacity requirement (§15.8) | Mirrors, preserved exports, documents, survivor |

**Admission inequalities.** These are checked at C3 for every storage-increasing slot, with the observation subject to
D_ctrl term R (≤ 30 s):

```
(1) counted_now + worst_case(slot) + accumulated + headroom ≤ min(ceiling, stricter authenticated ceiling)
(2) free_now(workspace) − worst_case(slot) ≥ max(floor, stricter authenticated floor)
(3) active guests after the slot ≤ 1
(4) for preservation copies: free_now(dest) − size(slot) ≥ dest_reserve (owner-selected; §15.8)
```

| Term | Content |
|---|---|
| `worst_case` | Define: 64 MiB. VHD create: its maximum. Start: RAM-sized saved-state reserve plus static memory (`GateBVm.psm1:158`). ISO build: 2 × 4 MiB. Export batch: batch size, plus 256 MiB temporary. Mount: 64 MiB metadata allowance [EMP E-13]. Preservation: destination only. |
| `accumulated` | Retained Gate B objects not in the inventory: epoch ISOs, every export attempt including INCOMPLETE, partial files named by unsettled slots |
| Planning envelope [DIR D4-46AQ, conditional] | Per scope: L_max 16 launches, X_max 3 export attempts, E_max 4 epochs per launch. A slot beyond them refuses before C5. |
| Transient overlap | Only the ISO build (×2, counted). No rename promotion anywhere. |
| Abandoned objects and failed creations | Counted until retired (they remain in the inventory or in `accumulated`) |
| Indirect VM effects | Saved-state reserve on start; configuration on define; no checkpoints or merges (refused) |
| Shutdown and settlement | No storage effect is assumed from a stop. Settlement observations re-read actual sizes. |

**No reservation.** The executor lock excludes other Gate B executors only. It does not reserve storage or exclude
unrelated host activity. The required property is that no Gate B effect initiates unless (1)–(4) held on an
observation at most W_tgt old at its gate. Unrelated consumption inside that window is outside the trusted-operator
quiescence boundary [REQ]. Its consequence is a failed effect, which settles as NO-EFFECT or OUTSTANDING and is never
silent, and the next observation refuses. If any term cannot be established, the slot refuses.

---

## 12. Launch, epoch activation and guest phase ownership (SD-IR-01; CR-01) [PROP]

### 12.1 The guest-visible boundary: authenticated epoch commitment [PROP; candidate under D4-46AK; final selection deferred]

**Definition.** Epoch e of launch U is *activated* when EPOCH-COMMITTED(U, e) is **acknowledged** (§8.4). The guest
can verify activation by itself. It holds:
- the exact LAUNCHED and EPOCH-COMMITTED line bytes, whose chains verify;
- the secret s_e, where SHA-256(s_e) = c_e and c_e was committed in LAUNCHED.

s_e exists only in the memory of the executor that registered U, until that executor builds the epoch medium. It
builds the medium **only after** EPOCH-COMMITTED(e) is acknowledged.

**Ordering witness.** A medium carrying s_e can exist only after EPOCH-COMMITTED was acknowledged on three copies.
That is the guest-visible activation fact. Nothing later in the host sequence (build, attach, start) is a guest
admission condition.

**Host custody facts.** Medium build (MEDIUM-BUILT), physical attachment (attach SETTLED), start, stop and detach are
host custody and recovery facts. They are classified by observation. An unsettled attachment is never represented as
settled: it is an INTENT without SETTLED, which recovery classifies (§12.7).

**Is admission before attachment settlement safe? Yes, under these four conditions, each enforced:**

1. **Authorization precedes availability.** The owner-pinned `record` authority authorized the launch. EPOCH-COMMITTED
   was acknowledged under a designated owner read before any copy of s_e left memory. Every authority fact the guest
   relies on is durable on three devices before the guest can see it.
2. **The host treats the epoch as possibly active from EPOCH-COMMITTED onward, whatever the medium's state.** The host
   uses *possibly active(e)* everywhere: terminal condition, population, retirement and successor eligibility. It
   never uses "attached and settled" as a precondition for treating consumption as possible. The host's view therefore
   always over-approximates the guest's: *consumable(e) ⇒ possibly active(e)*.
3. **Every consequence of consumption is captured independently of attachment settlement.** The launch can become
   TERMINAL only after VM Off is observed with finality and a read-only claims observation is taken after the last Off
   (§12.4). Population (§14) is built from that observation and from export, so any claim and evidence produced during
   an unsettled attachment is classified.
4. **Consumption is bounded in time.** The guest admits only before `admit_by`, which is derived from `not_after_e`
   and shortened by skew (§12.6).

What would make it unsafe, if any part of the design treated attachment settlement as evidence of non-consumption.
§12.4 forbids that.

**Why the Revision 2 counterexample (§5.1) cannot recur.** There is no second-stage medium. Attach-then-die leaves an
epoch that was already declared possibly active at EPOCH-COMMITTED. The guest's admission in that state is
authorized, and the host's recovery classifies the attachment as a custody fact and captures the claims at terminal. No
infinite chain of settlement media is needed, because no guest condition follows EPOCH-COMMITTED.

**Why the Revision 1 counterexample (M_L attached before settlement) cannot recur.** No medium exists before
EPOCH-COMMITTED. An executor that dies before EPOCH-COMMITTED loses s_e, so no medium for that epoch can ever exist.

### 12.2 The epoch medium (one per epoch; CONSOLIDATES Revision 2 M_L and M_A)

| Item | Contract |
|---|---|
| Label | `GASPV` (the existing guest channel label, preserved) |
| Built | After EPOCH-COMMITTED(e) is acknowledged; by the effect host under INTENT (EI-13); create-new at `Media/<launch>/GASPV-<e>.iso` |
| Content (`medium_format=4`, §18.5, V-09) | `EPOCH.txt` descriptor; exact authority record bytes; exact schedule bytes; exact enrolment receipt bytes; exact LAUNCHED line bytes; exact EPOCH-COMMITTED line bytes; s_e |
| Size bound | 4 MiB |
| Bound before attach | MEDIUM-BUILT (content digest and observed ISO digest). The attach slot re-hashes the ISO immediately before invocation (T). |
| Attachment | One fixed DVD location, bound by `procedure_sha256` |
| Secret custody | s_e is in executor memory, then in the ISO file, then retained as a custody member after the launch is terminal (§15.2). After terminal it activates nothing: the epoch is claimed or expired, and the launch is terminal. |

**Simplification.** Revision 2 used two media and two DVD drives per launch. Revision 3 uses one medium per epoch and
one drive.

### 12.3 Launch and epoch state machine (normative)

States are derived from acknowledged journal records only.

| State | Defining records | Guest may consume? | Host meaning | Exits |
|---|---|---|---|---|
| **U0 REGISTERED** | LAUNCHED (attempts, `launch_seq`, `epochs`, c_1..c_E) | No (no s_e outside memory) | Attempts registered; nothing possibly active | → U1(e) by EPOCH-COMMITTED; → U8 by interruption |
| **U1 COMMITTED(e)** | EPOCH-COMMITTED(e) | Only once a medium exists (U2+) | **Possibly active(e) from here** | → U2 |
| U2 MEDIUM-BUILT(e) | MEDIUM-BUILT | If attached by any path, yes until `admit_by` | Possibly active | → U3 |
| U3 ATTACH-PENDING(e) | Attach INTENT without SETTLED | As U2 | **Host custody fact: attachment unknown** | → U4; → U8 |
| U4 ATTACHED(e) | Attach SETTLED | Yes (window) | Possibly active | → U5 |
| U5 RUNNING(e) | Start SETTLED, or Running observed | Yes (window) | Possibly active | → U6 |
| U6 STOPPED(e) | Stop SETTLED or Off observed, with class-J finality | No new boot can claim this epoch after its window; a reboot cannot reclaim it (G7) | Possibly active until terminal | → U1(e+1) (the next epoch: requires Off, `e+1 ≤ E`, the previous epoch's window expired **or** its E-claim observed, and the same executor still live); or → U7 |
| **U7 TERMINAL** | LAUNCH-TERMINAL | **Never** | Consumption closed: Off with finality; claims observed after the last Off; medium detached and settled; no unsettled INTENT; every committed epoch's `not_after` has passed | → U10 |
| U8 INTERRUPTED | Executor gone with the transition open (secrets lost) | Any already committed epoch, within its window | Possibly active for committed epochs; **no new epoch can ever be committed** (s_e lost) | → recovery → close-launch remainder → U7; or U9 |
| U9 AMBIGUOUS | ANOMALY `unauthorized-state-change`, `register-rollback`, unattributed medium, or Saved | Treated as possibly active until resolved | Owner decides; preserve | → U7 only under an owner-approved plan |
| U10 RETIRED | Retirement SETTLED for the medium ISO | No | — | — |

**Terminal rule [PROP].** LAUNCH-TERMINAL may be written only when all of the following hold:
1. the VM is observed Off, with class-J finality for any stop;
2. a claims observation (EI-17), taken from a read-only mount after the last Off, is acknowledged;
3. the medium is detached and the detach is settled;
4. every committed epoch's `not_after` has passed. Waiting for it is a pure host delay, not an effect;
5. no INTENT of the launch is unsettled.

Attempt outcomes alone never make a launch terminal.

**One open launch per VM.** LAUNCHED requires every earlier launch of the VM to be TERMINAL, or AMBIGUOUS and resolved
under an owner plan. `launch_seq` = previous + 1.

**An epoch is serialized.** Within one launch transition the executor commits epoch e+1 only when both hold:
- the VM is Off with finality;
- epoch e's E-claim has been observed through the claims observation (EI-17), or epoch e's `not_after` has passed.

This keeps at most one epoch possibly active at a time.

### 12.4 Host attachment recovery (CR-01 §9.3)

| Interruption point | Host record state | Recovery classification | Subsequent ordinary remainder |
|---|---|---|---|
| Before LAUNCHED is acknowledged | Possibly an unacknowledged LAUNCHED | §8.5: nothing depends on it; no launch exists | New launch under a new authority |
| After LAUNCHED, before EPOCH-COMMITTED | U0 | Launch UNACTIVATED; attempts `UNRESOLVED-NOT-ACTIVATED` | `record` remainder: LAUNCH-TERMINAL `state=UNACTIVATED` (no medium exists) |
| After EPOCH-COMMITTED, before the build is settled | U1 / possibly a partial ISO | Build slot finality (H) → SETTLED-OK / NO-EFFECT / AMBIGUOUS; epoch possibly active | Close-launch remainder: mount, claims, unmount, detach (if attached), terminal |
| Attach INTENT, no settlement (U3) | Unknown attachment | Attach finality (J) → attached / not attached / AMBIGUOUS | As above |
| Running or stopping | U5 / U6 | Stop or Off observation with finality; claims observation | As above |
| Executor alive; owner withdrawal | — | No new effect; observe the VM until Off or until `not_after` passes; no stop under the withdrawn authority | Close-launch under a new authority |

The remainder is an ordinary `record` transition under a fresh authority with `after=<TRANSITION-RESOLVED chain>`.
Its A contains only close-launch slots and never an EPOCH-COMMITTED: it cannot create activation material, because it
does not hold the original s_e values.

### 12.5 Guest guard (inside `PersistentRequests.admit`, before any guest write)

Each check runs in order at every recorder entry (§4.1). Any failure is a refusal with **no write** of any kind: no
attempt directory, no log, no admission file, no freeze.

| Check | Rule |
|---|---|
| G1 Lock | `FileChannel.tryLock()` on `<evidence volume>/gateb-claims/.lock`, held until this phase's OUTCOME is written or the process exits. A second recorder blocks or refuses. |
| G2 Medium | Exactly one `GASPV` medium. It parses as `medium_format=4` `kind=epoch`, and every file it lists is present and equal (an unexpected file refuses). |
| G3 Authority | Record, schedule and receipt digests on the medium equal LAUNCHED's. The existing guest-side admission passes (`PersistentGuard` guest evaluation, stage `record`, executable binding). |
| G4 Enrolment | SHA-256(receipt) = the record's `receipt`. The receipt's machine digest = the observed machine digest. The receipt's `bios` = the observed SMBIOS UUID [EMP E-15]. The receipt's guest = the record's `guest`. |
| G5 Activation | The LAUNCHED and EPOCH-COMMITTED chains verify over their bodies. EPOCH names LAUNCHED's chain. SHA-256(s_e) = c_e. |
| G6 Time | The guest time source is synchronized [EMP E-8]. `boot_wall = utc_now − uptime` satisfies `boot_wall ≥ committed_at_e + δ_guest` (the guest booted after commitment, so an already-running guest is refused). And `utc_now ≤ admit_by(phase)`, where `admit_by = not_after_e − δ_guest − phase_max_s(phase)` (§12.6). |
| G7 Register | No E-claim for (launch_seq, e) exists, or the existing one names this boot. No claim exists for a higher `launch_seq`, or for the same launch and a higher epoch. Every phase claim of an earlier epoch of this launch has an OUTCOME, or is treated as INTERRUPTED. |
| G8 Phase | The requested (case, attempt, phase) is listed in LAUNCHED. The phase's operation equals the epoch's operation (`record` for e = 1, `resume` for e > 1). The predecessor phase has OUTCOME `success` under the **same launch**. No claim for this phase exists in any launch. |
| G9 Claim | Write the E-claim, if this is the first claim of the epoch in this boot, then the P-claim (`claim_format=2`, V-10), each create-new, `force` and read back. Only then may EG-02 to EG-04 run. |

### 12.6 Guest effect population and the per-sub-effect deadline (CR-03 §11.5)

**Window.** `not_after_e = min(valid_until − σ_host, committed_at_e + T_epoch)`, fixed in EPOCH-COMMITTED. All guest
checks use the guest's UTC **minus** nothing and **compare against bounds already reduced by δ_guest**, so a fast guest
clock cannot gain time and a slow one is covered by δ_guest [EMP E-8].

**Phase admission.** The phase is admitted only if `utc_now + δ_guest + phase_max_s ≤ not_after_e`. That is,
`utc_now ≤ admit_by`. `phase_max_s` is the maximum duration declared for the phase in the schedule (§18.4).

**Sub-effects.** The admitted phase's effect population is enumerated. Each new sub-effect is checked at its own
initiation against `utc_now + δ_guest + g_guest ≤ not_after_e`.

| # | Sub-effect | New or settlement | Initiation boundary | Deadline check | Interruption |
|---|---|---|---|---|---|
| EG-01 | E-claim, P-claim | New | G9 create-new | G6 `admit_by` | A claim without OUTCOME → INTERRUPTED |
| EG-02a | Attempt directory create | New | The create call | Per-sub-effect | Directory without members → adverse, listed |
| EG-02b | `ADMISSION-<phase>.txt` (existing) | New | The create call | Per-sub-effect | Listed |
| EG-02c | Each auxiliary log file create | New | The create call | Per-sub-effect | Partial log listed |
| EG-03 | Freeze/unit apply | New | The `FreezeCli` call | Per-sub-effect | OUTCOME `freeze=unknown` if no OUTCOME |
| EG-04 | Each evidence member file create; appends inside an already created member | New (create); the same effect (append, within the member's own write sequence) | The create call | Per-sub-effect at create. An append run is bounded by `phase_max_s`, already inside `admit_by`. | Partial member → adverse |
| EG-05a | Freeze/unit release | **Settlement** of EG-03 | Always permitted for a claim owner that applied a freeze | None (restores state) | `freeze=unknown` |
| EG-05b | OUTCOME (including `outcome=deadline`) | **Settlement** | Claim owner | None | — |
| EG-05c | STATUS | **Settlement** | Claim owner of the last phase | None | — |

**After the deadline**, no new sub-effect starts. The recorder stops at the next sub-effect boundary and performs only
EG-05 settlement writes, with `outcome=deadline` if work was cut short. EG-05 writes are finite (at most three files
and one freeze release per phase) and add no new evidence. This is the D4-46AM distinction: new effects stop, and
settlement of initiated effects completes.

**Resource implications.** Guest writes go to the evidence disk, which is already counted at its maximum on the host.
No new host resource arises.

**Counterexample (§5.3, guest) under Revision 3.** With T_epoch = 1,800 s, δ_guest = 60 s and phase_max = 600 s, the
last admissible phase claim is at `not_after_e − 660 s`. The last new sub-effect is at `not_after_e − 62 s` by guest
clock, which is no later than `not_after_e` in true time if the guest error is ≤ δ_guest. No new effect can follow
expiry within the stated E-8 bound. If E-8 cannot be established, G6's synchronization check refuses every claim (§30).

### 12.7 Replay, restart and the CR-01 case list

| Case | Result | Mechanism |
|---|---|---|
| Launch medium only (no epoch) | Impossible: there is no launch-only medium. A medium for an uncommitted epoch cannot exist. | §12.2 |
| Activation material before commitment | Impossible: s_e is in executor memory only until EPOCH-COMMITTED is acknowledged | §12.1 |
| Physical attachment before settlement | Admissible within the window; host classifies the attachment by observation; claims captured at terminal | §12.1, §12.4 |
| Premature boot (the VM started outside an executor start slot) | The guest may consume within the window (the epoch is already possibly active). The host journals ANOMALY `unauthorized-state-change`; the launch becomes U9 AMBIGUOUS; the owner decides; claims are captured. | §11.1, §12.3 |
| Already-running guest (booted before commitment; medium hot-attached by an operator) | Refused: G6 `boot_wall ≥ committed_at + δ` fails | G6 |
| Unclaimed reboot | A new boot may claim within the window (nothing was consumed). The window does not restart: `not_after_e` is wall-clock. | G6, G7 |
| Claimed reboot | Refused: the E-claim names the earlier boot | G7 |
| Duplicate invocation of a phase | Refused: G1 (lock held) or G8 (claim exists) | G1, G8 |
| Direct recorder invocation (no medium; setup boot) | Refused at G2 before any write | G2 |
| Stale media (an older launch or epoch reattached) | Refused: G7 (a higher `launch_seq` or epoch was claimed, or the epoch already claimed) or G6 (`admit_by` passed) | G6, G7 |
| Reattached media (same epoch, same boot, inside the window) | The same activation; the host journals the unplanned attachment change as ANOMALY → U9 | G7; §11.1 |
| Wrong guest | Refused: G4 machine and SMBIOS; G3 record `guest` | G3, G4 |
| Wrong receipt | Refused: G4 digest ≠ record `receipt` (and NV-11) | G4 |
| Restored or rolled-back guest register | The guest cannot see its own rollback. The host compares each claims observation with the previous acknowledged one: a missing claim produces ANOMALY `register-rollback`, U9, refuse and preserve. Every new launch requires the previous launch TERMINAL with its claims observation, so a rollback is detected no later than the next terminal. | EI-17; §12.3 |
| Terminal launch | Never consumable: the medium is detached; every window has passed | §12.3 |
| Expired authority | `not_after_e ≤ valid_until − σ_host`; no phase after `admit_by` | G6 |
| Concurrent phase claim | Serialized by G1; the second is checked against G8 after the first releases | G1, G8 |
| Ancillary preparation writes | Only after G9 (inside `admit`), each a counted sub-effect | §12.6 |
| Freeze and unit effects | After G9 only; apply is new, release is settlement | §12.6 |
| Cross-launch phase splicing | Refused: the predecessor OUTCOME must be under the same launch; LAUNCHED refuses an already registered attempt | G8 |
| Saved state | Unexpected Saved refuses every effect except observation; the launch becomes U9; resume prohibited; discard deferred | V; §15.7 |
| `Restart-VM` | Not an effect in the inventory (retired). A guest-initiated reboot is the claimed-reboot case. | §11.1 |

### 12.8 Boot identity

A claim binds the guest boot identity: Linux `/proc/sys/kernel/random/boot_id`; the Windows derivation is an [EMP E-14]
prerequisite. Uptime (`CLOCK_BOOTTIME` / `GetTickCount64`) is recorded for audit and used in G6's `boot_wall`.
Revision 2's uptime ≤ T_epoch rule is retained only as defence in depth. It is not credited, because a reboot resets
uptime.

---

## 13. Enrolment and receipt binding (SD-IR-07; DIR D4-46AD) [PROP; trust models REQ] (retained, re-joined)

### 13.1 Trust models [REQ, D4-46F]

**Model A** is owner-operated and admission-only. It may establish:
- genesis;
- provision-stage admission and provisioning effects;
- setup boots;
- the witnessed enrolment observation;
- provision retirement.

**Model B** is required before evidence-bearing recording and before independently approved retention. **Model C** is
deferred.

The stage split enforces this: every provision-stage record carries `schedule=none-provision` and no recording
operation (§18.1).

### 13.2 Noncircular witnessed enrolment (retained)

During a setup boot under the provision-stage `setup` authority, with a witness present, the operator runs the
read-only `MachineDigestMain` (plus a read-only SMBIOS UUID print [IMPL]). The witness records:
- the exact output bytes;
- the operator and guest;
- the host-observed VM GUID;
- the boot context;
- the command and executable identity;
- the UTC time.

The receipt (`enrolment_format=2`, unchanged) is created on the owner device, and the owner verifies its SHA-256 there.

### 13.3 Joins (CR-07 §15.5)

| Join | Rule | Checked at |
|---|---|---|
| Receipt bytes ↔ digest | SHA-256(receipt) = record `receipt` | Owner issuance; host C2; G4; export; preservation |
| Digest ↔ VM identity | Receipt `vm` = record `vm` = IDENTITY of the scope's VM; host observes the VM GUID | Host C2 |
| Machine identity | Receipt `machine` = record `machine` = guest-observed machine digest | G4 |
| Guest-observable identity | Receipt `bios` = record `bios` = guest-observed SMBIOS UUID [EMP E-15] | G4 |
| Scope | Record `scope` names the scope whose SCOPE-OPENED named the guest; the receipt's `guest` = the record's `guest` | Host C2; G4 |
| Schedule | The schedule names the guest **by name only** (DI-1) and its digest is the record's `schedule` | Host C2; G3 |
| Generation | Every record-stage authority of the scope carries the identical four fields. A different receipt for the same scope is refused (no retrospective association). | Host C2 |
| Recording authority | The record is owner-approved through the channel **after** the owner checks the four fields against the verified receipt. The association is made before issuance and is immutable. | Owner procedure |
| Activation | The epoch medium carries the exact receipt bytes; LAUNCHED names its digest | G3, G4 |
| Export | The receipt is a custody member; the manifest names its digest; the guest claims name `receipt` | Export |
| Independent custody | Receipt bytes preserved at A and B (§15.2) | Preservation; closure |

**Refusals:**

| Case | Refused at |
|---|---|
| Missing receipt | Host C2: the local read-only copy at `docs/enrolment/<guest>-<vm>.receipt` in J is absent |
| Wrong or swapped receipt | Digest (NV-11) |
| Changed bytes | Digest |
| Wrong machine | G4 |
| Wrong VM | Host GUID, or G4 SMBIOS |
| Unapproved authority | Owner channel |
| Retrospective association | A record whose receipt differs from the scope's earlier record-stage records |
| Clone with an identical BIOS UUID, machine digest **and** host VM GUID | Outside detection [stated limit; V-H(6) clone lineage deferred] |

The local read-only copy of the receipt now lives in J's `docs/`, not the workspace, so it no longer needs a workspace
retirement slot. EI-41 of Revision 2 is ELIMINATED.

### 13.4 Credential separation (preserved) [REQ]

These are unchanged:
- the pinned `gh.exe`;
- the repository;
- owner-login equality;
- no new channel: `GAS_GATEB_PV_APPROVED` for authority records and `GAS_GATEB_RETENTION_APPROVED` for receipts;
- the future read-only credential requirement (E-16).

Recovery, correction-adoption and custody-restoration authorities are ordinary authority records under the same
variable. No credential, store or setting was touched.

### 13.5 Owner channel

Unchanged:
- `OwnerDigestChannel` `HOST`/`GUEST` (:62–63);
- the pinned `GH` (:70);
- `runBounded` (:247).

---

## 14. Evidence population and export (SD-IR-05; D4-43-IR-02) [PROP] (retained, re-joined)

### 14.1 Distinct completeness concepts (retained; none implies another)

| # | Concept | Established by |
|---|---|---|
| C1 | Scheduled population | Schedule |
| C2 | Registered and observed attempt population | LAUNCHED + claims observations + export |
| C3 | Complete evidence custody | Custody manifest |
| C4 | Exact export bytes | EXPORT-SETTLED `bytes=complete` |
| C5 | Case or proof outcome (always `NOT GATE B EVIDENCE`) | Population lines |
| C6 | Independently established preservation | Verified copies at **A and B** + owner-approved receipt |
| C7 | Source-retirement eligibility | Plan derivation (§15.6) |
| C8 | Dual custody at the removal gate | OBSERVATION `kind=custody` for both destinations, within W_cust (§15.4) |
| C9 | Scope closure | SCOPE-CLOSED + closure document at A and B + owner verification |

These map onto the CR-05 §13.4 vocabulary as follows:

| CR-05 term | Concept |
|---|---|
| Proof eligibility | C5 |
| Evidence completeness | C2/C3 |
| Export completeness | C4 |
| Custody completeness | C3 + C6 |
| Retirement eligibility | C7 |
| Authorized unresolved-source retirement | C7 with an acknowledgement |
| Closure | C9 |
| Final independent verification | §17.6 |

### 14.2 Attempt classes (retained)

The classes are:
- `COMPLETE`, `FAILED`, `INVALID`, `INCONCLUSIVE`;
- `INTERRUPTED`;
- `UNRESOLVED-NOT-ACTIVATED`, `UNRESOLVED-NOT-CLAIMED`, `UNRESOLVED-PREDECESSOR-FAILED`, `UNRESOLVED-AMBIGUOUS`;
- `UNEXPECTED`;
- new: `DEADLINE` (an OUTCOME `outcome=deadline`; unresolved).

Every class other than COMPLETE, FAILED, INVALID and INCONCLUSIVE is **unresolved** under D4-46AA.

### 14.3 Custody manifest (`custody_format=2`)

The line kinds and rules of Revision 2 are retained:
- `scope`, `export`, `launch`, `attempt`, `member`, `absent`, `host`, `enrolment` and `obligation` lines;
- identity by (attempt, relative path);
- `role=duplicate`;
- ascending order;
- retries never erase;
- raw and sanitized forms both listed.

Changes:
- The `host` lines now name journal and document ranges in J and their mirror digests.
- A new `medium` line kind lists each epoch ISO and its content files (activation records are custody members:
  CR-05 §13.4).

### 14.4 Export transition

Export is an ordinary `record`-stage transition with `operation=export`. Its slots are:
- EI-16 mount;
- EI-17 claims;
- EI-20 directory `Exports/<label>/x<k>/` and batches;
- EI-21 manifest and EXPORT-SETTLED;
- EI-16 unmount.

**Preconditions:**
- every launch of the scope is TERMINAL, or AMBIGUOUS-resolved;
- the VM is Off and not Saved;
- k ≤ X_max.

An interrupted copy leaves `x<k>` with partial members. Recovery classifies the slots, and the partial directory is
retained, counted in `accumulated` and listed in the next manifest.

---

## 15. Dual independent custody and exact retirement (SD-IR-05; CR-05; DIR D4-46AO, AA, AB) [PROP]

### 15.1 Requirement [DIR D4-46AO]

Intentional source retirement must not cause irreversible loss of preserved evidence following **one** independent
destination failure at any moment during retirement. Adjacent verification of a single destination is rejected, because
the deliberate deletion does not consume the failure allowance (§5.5).

### 15.2 Candidate arrangement: two verified copies in distinct failure domains [PROP; physical arrangement subject to owner selection RD-08]

| Element | Contract |
|---|---|
| Destinations | Two Model B retention destinations, **A** and **B**. Each is owner-controlled and physically separate from the workspace device and from the host system device holding J. Git-backed retention is refused [REQ R-7]. |
| Destination identity (each) | The canonical tuple of: volume `UniqueId` and filesystem serial; physical disk serial and model (`MSFT_PhysicalDisk`) [EMP E-7]; and the SHA-256 of the owner-written marker `GAS-RETENTION.id`. A drive letter or label is never identity. |
| Failure-domain declaration | An owner-approved document (`domains` digest, bound in every authority's `custody` field and in GENESIS). It states, for A and B: physical device serials (distinct, and observed at each custody check); enclosure, controller and power arrangement; and physical location. The serials are **observed**; the enclosure, power and location facts are **owner-attested** and are not claimed to be observable. Separate directories, volumes or labels on one device are never distinct domains. |
| Writes | Create-new only, under `<root>/GAS-GateB/<history>/`. The executor is the only Gate B writer. Nothing is ever overwritten or deleted at a destination by Gate B tooling. |
| Verification | Full SHA-256 read of each member at each destination, compared with the manifest digest; destination identity re-observed |

**Equivalents considered.**

| Option | Assessment |
|---|---|
| Single destination with adjacent re-verification | **Rejected** [DIR D4-46AO] |
| WORM or immutable media alone | **Rejected as an equivalent.** It protects against overwrite, not physical device loss. It may complement A/B. |
| Two copies on one device or enclosure | **Rejected.** Not distinct failure domains. |
| A + B (candidate) | Survives one independent destination failure at any moment (§15.3) |
| Retained redundant source until disposal is safe | Equivalent in property, but it blocks successor provisioning: the coexistence arithmetic of §27.3 exceeds the ceiling. Not proposed for the minimum. |

### 15.3 Failure model

**Protected evidence population.** These are custody members, preserved at both A and B:
- raw and sanitized evidence members;
- adverse, failed, interrupted and incomplete attempts;
- every export attempt, including partial exports and retries;
- guest records (claims, outcomes, STATUS);
- exact enrolment receipts;
- authority records;
- epoch-medium content files and ISOs (activation records);
- custody manifests and receipts;
- the journal and its documents (held as mirrors, §8);
- scope-history and closure documents;
- retirement plans;
- final verification inputs;
- the final survivor.

| Event | Statement |
|---|---|
| One independent destination failure | Loss or unreadability of A, **or** of B (device, enclosure, connection), at any single moment. **Supported.** |
| Common-mode failure (A and B together, e.g. a shared enclosure, power or site event) | **Not supported.** The domain declaration is the owner's attestation that it is excluded; the design cannot observe it. |
| Multiple independent failures (A and B separately before restoration) | **Not supported.** Restoration after the first detected failure (§15.4) is the mitigation. |
| Intentional authorized source removal | Not a failure. Permitted only through §15.4. |
| Unauthorized or accidental deletion at a destination | Trusted-owner boundary. Detected at the next custody observation (digest or presence); treated as that destination's failure. |
| Loss of an unpreserved unresolved source | Only under an exact acknowledgement (§15.5). The irreversible loss is the owner's explicit decision. |

**Timing of a single destination failure relative to retirement:**

| Failure moment | Source removal may initiate? | What survives |
|---|---|---|
| During custody verification | No: the verification fails → ANOMALY; mirror degraded (§8.6) → stop | Source + the other destination |
| Between verification and initiation (undetected) | Yes, if the gate passes. The design does not depend on detecting it. | The other destination's verified copy |
| During an already initiated removal | The removal completes or fails; it is observed to settlement | The other destination's verified copy |
| Immediately after retirement | — | The other destination's verified copy |

In every row at least one verified copy survives. **This is a survivability property, not a refusal-after-detection
property** (CR-05 §13.3).

**Protection interval and post-retirement obligation.**
- From the first source removal of a scope onward, the scope's preserved population exists only at A and B. The
  obligation is to hold **two** verified copies until final closeout, and thereafter under the owner's retention
  policy, which is outside this design.
- When any custody or mirror observation detects a degraded destination, the history enters the degraded state of
  §8.6. Every ordinary transition then refuses until protection is restored:
  - all source removals;
  - SCOPE-CLOSED;
  - successor provisioning;
  - EPOCH-COMMITTED;
  - final preservation and closeout.
- **Restoration** runs under a fresh owner authority naming the replacement destination B′ in `custody`, with a new
  domain declaration. It copies every acknowledged record, document and preserved member from the surviving
  destination (and, for the journal, from J) to B′ create-new, verifies by full digest, and acknowledges MIRROR-STATE
  `restored`.
- **Receipt survival.** Receipts are documents in J and at A and B. One failure leaves two copies.
- **Authoritative-history survival.** §8.5.

### 15.4 The source-removal gate

A **source-removal effect** is any slot that deletes or makes unrecoverable the last workspace copy of a protected
member. The slots are:
- VM unregister, for its enumerated configuration if preserved;
- VHD delete, for the evidence disk;
- epoch ISO delete;
- local export member deletes;
- `workspace.id` delete.

The enrolment copy and journal segments are no longer workspace objects (§8.2, §13.3).

For each source-removal slot, let S(slot) be the protected members whose last local source the slot removes, as
enumerated by the plan line. The slot may pass C7 only if:

1. **Identity now:** destinations A and B are both observed present with the expected identities, in an observation at
   most W_tgt (30 s) old (D_ctrl term T).
2. **Content verified:** for every member m in S(slot), both A and B hold m with its manifest digest, verified by a
   full-read hash at each destination in an OBSERVATION `kind=custody` (V-12) at most W_cust (900 s) old (D_ctrl term
   C).
3. **Approval:** the owner-approved receipt lists every m in S(slot) with both destination digests, and the authority's
   `plan` contains the slot's exact line.
4. The slot is designated: a fresh owner read is taken.

If any condition fails, the slot is refused. That slot and every later source-removal slot of the transition then stop.

The two windows differ (30 s for presence, 900 s for full content) because survivability rests on **redundancy**, not
adjacency. A full-content re-hash of gigabytes is not needed within seconds, but presence and identity are re-observed
immediately before each removal, so a removal never proceeds against a destination already known to be gone.

### 15.5 Unresolved-source exception (retained default; relationship to D4-46AO)

**Default.** `retain-source`. A plan may include the evidence disk of a scope that has any unresolved attempt (§14.2)
only if the approved receipt carries an `ack` line for **each** such attempt (V-17). A scope with a retained source
cannot close (§16.4).

**The acknowledgement binds:**
- the exact source: disk identifier, VHDX path, size and file SHA-256;
- the scope and attempt and its class;
- the preserved population digest for that attempt;
- the missing listing;
- the stated unknown population;
- the fixed consequence token `IRREVERSIBLE-ONLY-SOURCE-REMOVAL`;
- **both** destination identities;
- the exact plan-line digests it permits.

**It never:**
- declares missing evidence preserved;
- grants proof eligibility;
- authorizes unrelated destruction (only the named plan lines);
- conceals unresolved history (the attempt stays classified unresolved, with `retired-under=<ack>`).

**Relationship to the single-failure requirement.** The acknowledgement accepts the loss of the **unpreserved** bytes
of the named source only. It does not waive §15.4 for anything preserved. The removal slot still requires both A and B
to hold every preserved member of that attempt and of every other attempt on the disk. An acknowledgement can never
permit a removal while only one verified copy exists.

### 15.6 Exact retirement (retained grammar, `plan_format=4`)

The Revision 2 plan grammar is retained, with these changes:
- `enrolment-copy` and `journal-segment` lines are **eliminated**: neither object is in the workspace;
- a `vm-stop` line is **added** for a plan that must stop a VM found Running (normally refused; see below);
- every source-removal line carries `custody=<S(slot) listing digest>`.

| Line | Direct effect | Indirect effects enumerated | Preconditions observed |
|---|---|---|---|
| `vm-stop` | Graceful stop | Guest shutdown | Only if the owner plan names it; V(Running, not Saved) |
| `dvd-detach` | Detach | none | V(Off) |
| `vm-unregister` | `DestroySystem` | Removal of exactly `expect-config`. **Must be absent:** saved state, checkpoints, AVHDX. | V(Off, not Saved, no snapshot); attachments = `expect-disks`; CheckpointType=Disabled |
| `disk` | File delete | none (no differencing chain) | Not attached; ParentPath empty; identifier equal |
| `medium-file` | File delete | none | Not attached |
| `export-dir` → per-member `file` lines, then `dir` | Deletes | none | Members equal the manifest |
| `file`, `dir` | Delete | none | Equal / empty |
| `projection` | Delete (disposable) | none | — |
| `workspace-id` (final only) | Delete | none | §17.3 conditions |
| `expect` | Assertion | — | Re-checked after the last slot |

**Unsupported effects refuse before commitment.** There is no line for checkpoint removal, merge, saved-state discard,
chain flattening or `Remove-VM` with snapshots. If plan derivation finds a checkpoint, a differencing disk, an AVHDX, a
Saved state or an unexpected attachment, it refuses to produce a plan [DIR AB]. A planned target found absent before
its slot is MISSING-RESOURCE → stop → reconcile; it is never success.

**Populations by plan kind:**

| Plan kind | Includes | Excludes |
|---|---|---|
| `provision` | Attributed resources only | Unattributed or ambiguous resources |
| `scoped` | VM, disks, epoch ISOs, local exports, scope directories, projections | `workspace.id`; shared installation ISOs still needed by a later scope; everything in J or at A/B |
| `final` | Shared installation ISOs, remaining projections and directories, `workspace.id` (conditional), the workspace root | J, A, B: never retired by Gate B tooling |

**Shared-history retention.** The journal, its documents and all destination content are never in any plan.

### 15.7 Checkpoint-free minimum and Saved state [DIR D4-46AB] (retained)

- `checkpoint` is refused in every shape. `05-Checkpoint.ps1` becomes a refusal stub [IMPL].
- `CheckpointType=Disabled` is set at configuration and observed before every start and at retirement.
- Unexpected Saved refuses everything except observation; the launch becomes U9.
- Saved resume is prohibited, and Saved discard is deferred and unauthorized.

### 15.8 Capacity (CR-05 §13.7) [PROP, modeled; nothing inspected]

| Quantity | Bytes | Basis |
|---|---:|---|
| Per scope, preserved exports (X_max = 3 attempts × 4 GiB admission bound) | 12,884,901,888 | §14.4 |
| Per scope, epoch ISOs (16 launches × 4 epochs × 4 MiB) | 268,435,456 | §12.2 |
| Per history, journal and documents (mirror) | 268,435,456 | §8.2 |
| **Per destination, two scopes + history** | **26,575,110,144 (24.75 GiB)** | 2 × (12,884,901,888 + 268,435,456) + 268,435,456 |
| **Total retained across A and B** | **53,150,220,288 (49.5 GiB)** | 2 × the above |
| Workspace footprint increase from dual custody | 0 | Copies go directly from the workspace to A and to B. There is no local staging. |
| Local transient copies | 0 beyond the export attempt itself | — |
| Host system volume (J) | ≤ 268,435,456 | §8.2 |

These figures are bounds, not estimates of actual evidence size.

**Requirements and owner decisions.**
- Each destination needs free space ≥ 24.75 GiB plus an owner-selected reserve `dest_reserve`. The proposal is 1 GiB,
  pending owner selection (RD-11).
- The owner must later decide whether suitable independent destinations exist, their domain separation and their
  retention period (RD-08). **No destination is assumed available, and no storage is to be acquired under this
  assignment.**

---

## 16. Owner pins, scope history and succession (SD-IR-04; CR-04; DIR D4-46AN, X) [PROP]

### 16.1 Owner procedure for every authority

1. The operator runs the read-only `history-report`. It prints:
   - the acknowledged head (seq and chain);
   - the agreement of J, A and B up to the head;
   - the scope list and states;
   - the highest generation;
   - the open or OUTSTANDING items.
2. On an owner-controlled device, the owner reads the head from mirror A or B and checks that it reproduces the
   reported head chain. The owner also checks that the scope list matches the owner register.
3. The owner prepares exactly one record (§18.1): the next generation, `history_head` = that head, one operation, one
   scope, the applicable bindings. The owner sets the channel to its SHA-256.

### 16.2 Pin progression rule (normative)

| Rule | Statement |
|---|---|
| P1 One authority, one transition | Each owner-approved record authorizes **exactly one** transition with exactly one operation. |
| P2 Exact head | At TRANSITION-OPEN (before any record is written), the record's `history_head` must equal the **current acknowledged head** exactly: seq and chain. TRANSITION-OPEN is then seq = pin + 1 with `prev` = pin chain (V-08). Otherwise refuse, **writing nothing**. |
| P3 Generation | `generation` is greater than every generation named in any TRANSITION-OPEN of the history |
| P4 Consumption | Once its TRANSITION-OPEN is acknowledged, an authority is consumed. Any later use fails P2, because the head has moved. |
| P5 Within a transition | Every record after the pin belongs to this transition. That holds by construction: no other transition can open while this one is open. |
| P6 Recovery | A `reconcile` authority is pinned in the same way, at the head left by the interruption. That head includes any committed-but-unacknowledged records only after recovery has made the copies identical (§8.7). |
| P7 No optimization | No campaign, multi-transition or reusable authority exists in the minimum design [DIR D4-46AN]. Any such optimization is deferred. |

**Why the Revision 2 counterexample (§5.4) cannot recur.** Gen 3 is consumed by its own transition (P4). The record
transition needs a new generation pinned at that transition's resulting head: in Trace A, Gen 4 is pinned at seq 89
(V-03). No generation is reused, and no completeness requirement is relaxed. Bootstrap (A01 to A02) and cleanup /
close-scope (A07 to A08) follow the same rule (§22).

### 16.3 Scope records and derived states

| Record | Fact | Uniqueness |
|---|---|---|
| GENESIS | History opened; `prior` | history |
| SCOPE-OPENED | Scope k (`S<k>-<guest>`) opened, after predecessor validation and before any provisioning effect; `predecessors` = digest of the derived closure list | (history, k) |
| SCOPE-CLOSED | `kind=evidence|abandoned`, closure document digest, `revision`, `supersedes` | (scope, revision) |
| HISTORY-SEALED | Final | history |

Scope states are **derived**, never stored:

| State | Derived from |
|---|---|
| OPENED | SCOPE-OPENED |
| PROVISIONED | The provision transition is closed |
| ENROLLED | The setup transition is closed |
| RECORDING | A record-stage TRANSITION-OPEN exists |
| EXPORTED | EXPORT-SETTLED exists |
| PRESERVED | A receipt DOCUMENT exists and copies at A and B are settled |
| RETIRED | The cleanup or retire-provision transition is closed with every slot SETTLED-OK and `expect` true |
| CLOSED | SCOPE-CLOSED |
| VERIFIED | The owner names the closure document in a later authority's `closures` |

The Revision 2 SCOPE-RECORD-ADMITTED, PROVISION-RETIRED, CLOSURE-PRESERVED and SNAPSHOT-VERIFIED records are
ELIMINATED: each fact is derivable from records that already exist.

### 16.4 Owner interaction count (CR-04 §12.3), for the minimum lifecycle of Trace A

| Interaction | Count | Mandatory? |
|---|---:|---|
| Ordinary authority issuances (one per transition, A01–A17) | 17 | Yes |
| Retention receipt approvals (`GAS_GATEB_RETENTION_APPROVED`): S1, S2, final | 3 | Yes |
| Closure document verifications on the owner device (S1, S2), each named in the next authority's `closures` | 2 | Yes |
| Witnessed enrolment receipts created and verified on the owner device (Linux, Windows) | 2 | Yes |
| Final acknowledgement (register entry naming the survivor digest) | 1 | Yes |
| **Mandatory owner actions** | **25** | — |
| Designated and idle owner-channel reads by the executor (automatic, no owner action; illustrative count from Trace A) | 115 | Automatic |
| Failure-domain declaration and destination marker setup (once per history, before genesis) | 1 | Precondition (counted separately) |

**Conditional additional interactions, each failure-dependent:**

| Event | Additional owner actions |
|---|---|
| Each export retry | +1 export authority, +1 preserve authority, +1 receipt approval (if already preserved) |
| Each interrupted transition | +1 reconcile authority; +1 remainder authority if a remainder exists |
| Each class-J finality needing a VMMS restart | +1 separate operational authorization (outside this design) +1 reconcile authority |
| Each correction | +1 reconcile authority adopting it |
| Each additional launch (e.g. after a failed or interrupted launch) | +1 record authority, plus a close-launch remainder authority if interrupted |
| An abandoned provision | +1 `retire-provision` authority, +1 `close-scope` authority, +1 closure verification |
| A destination failure | +1 custody-restoration authority, +1 new domain declaration, +1 reconcile authority for the stopped transition |
| A final-closeout interruption (Trace B) | +2 to +3 (reconcile, adoption if a correction is needed, remainder) |

**Practical workload.** There are 25 mandatory owner actions across two scopes, about 12 per scope. Each issuance
requires a fresh `history-report` check of the head against a mirror, so the owner cannot prepare issuances in advance
for later transitions. This is the deliberate cost of D4-46AN. It is a finite and sequential workload, practicable for
a cold, owner-operated lifecycle. It is **not** an optimization; any reduction is deferred (P7).

### 16.5 Complete predecessor discovery and detection

| Case | Detection |
|---|---|
| Missing scope or omitted predecessor | The expected population is **every SCOPE-OPENED before the head**, derived from the journal and never supplied. A successor record's `closures` must equal the derived list exactly. |
| Abandoned provision between closed scopes | It is a scope with SCOPE-OPENED; it must reach SCOPE-CLOSED `kind=abandoned` (§9.9) before any successor. Its closure is in the derived list. |
| Duplicate scope | Uniqueness (history, k); P2 excludes a concurrent unseen scope |
| Forked history | Copies of J, A and B diverge → QUARANTINE (§8.7). A pin matches at most one branch. The owner decides. |
| Stale owner pin | P2: refuse, no write |
| Reuse of historical authority | P3/P4: generation and head mismatch |
| Restored earlier workspace | The workspace holds no history. A restored workspace shows resources inconsistent with the journal (UNATTRIBUTED or MISSING) → stop → reconcile. A restored **J** without matching mirrors → copies diverge → QUARANTINE. |
| Missing or unanchored journal suffix | No acknowledged suffix can be unanchored (§8.4). An unacknowledged suffix authorized nothing. |
| False first scope | A genesis authority is refused unless: J for a new id is absent; A and B hold exactly the histories in `prior`, each sealed with a verified survivor; and the workspace root is absent or empty with no `workspace.id`. A non-genesis authority pinned at `genesis` is refused (NV-06). |
| Closure substitution | SCOPE-CLOSED binds the document digest; the document is at A and B; `closures` names it |

### 16.6 Schedule-free successor provision (retained; grammar corrected)

The successor provision authority is `operation=provision`, `stage=provision`, **`schedule=none-provision`**, with the
pin and with `closures` = the owner-verified list of every predecessor closure (V-04). Validation happens at its
TRANSITION-OPEN, before SCOPE-OPENED and therefore before any successor effect:
- the derived predecessor list equals `closures`;
- each closure is committed, and its document is present and verified at A and B (custody observation);
- every predecessor resource is observed absent (each closure document's `expect`);
- no transition is open and no slot is OUTSTANDING;
- the history is not degraded.

`supersedes` refuses [REQ R-5, D4-45D]. Nothing is adopted. No predecessor attempt, authority, launch, resource,
medium or export is referenced as the successor's own, and no predecessor evidence is relabelled.

### 16.7 Correction and supersession of closures (retained)

A closure error is handled additively:
1. CORRECTION-PROPOSED `CLOSURE-SUPERSESSION`, adopted by the owner;
2. a new `close-scope` transition writes SCOPE-CLOSED `revision=r+1`, `supersedes=<chain>`.

Both documents remain. If a successor scope was opened on the superseded closure, the successor is QUARANTINED until
the owner decides.

---

## 17. Final closeout without journal transfer (SD-IR-06, SD-IR-04; CR-06 §14.6; DIR D4-46AP) [PROP]

### 17.1 Authorities

| Transition | Operation | Binds |
|---|---|---|
| A16 | `final-preserve` (closeout stage, `scope=final`, `schedule=none-closeout`) | Pin; `closures` = all scopes |
| A17 | `final-closeout` | Pin (at or after A16's result); `closures`; `plan` = the final plan; `final_receipt` |

### 17.2 Final-closeout state machine (normative)

| State | Entered by | Authoritative history | Workspace |
|---|---|---|---|
| FC0 READY | Every scope CLOSED and VERIFIED; nothing open or OUTSTANDING; history not degraded | J + A + B | Present |
| FC1 HISTORY-VERIFIED | A16: OBSERVATION `kind=history`. J, A and B identical through the head; every SCOPE-OPENED has a latest SCOPE-CLOSED; every closure document verified at A and B. | J + A + B | Present |
| FC2 INPUTS-PRESERVED | A16: the exact `workspace.id` bytes and the final inventory copied into `docs/` (therefore at J, A and B); final receipt and final plan DOCUMENTs; TRANSITION-CLOSED | J + A + B | Present |
| (owner) | Final receipt approval (retention channel); A17 authority issued with `plan` and `final_receipt` | — | — |
| FC3 RETIRING | A17: plan slots in order: installation ISOs, projections, empty directories; then `workspace.id` (conditional, §17.3); then the workspace root | J + A + B | Shrinking |
| FC4 FINAL-SETTLED | Every plan slot SETTLED-OK, `expect` true; FINAL-SETTLED acknowledged (V-14) | J + A + B | Gone, or marker retained (§17.3) |
| FC5 SURVIVOR-WRITTEN | `FINAL-CLOSEOUT.txt` (V-16) written create-new at A and at B as two slots, read back; DOCUMENT acknowledged | J + A + B | — |
| FC6 SEALED | HISTORY-SEALED (V-15) acknowledged: the history's last record. Any later append is CONFLICTING-APPEND. | J + A + B (sealed) | — |
| (exit) | The executor exits; the OS releases E0 and E1 | — | — |
| FC7 ACKNOWLEDGED | The owner verifies the survivor and the sealed mirror on the owner device and records a register entry naming the survivor digest | — | — |

**There is no handoff, continuation or authority transfer.** J is the writable instance from GENESIS through
HISTORY-SEALED. A and B are its mirrors throughout. Counterexample A (§5.6) has no state to arise in.

### 17.3 Workspace-marker policy (conditional; RD-07)

`workspace.id` is removed by the last workspace-object slot before the root, **only if** all of these hold:
1. its exact bytes are in `docs/` and verified at J, A and B (FC2);
2. FINAL-SETTLED can be reached, meaning every other plan slot is SETTLED-OK;
3. the history is not degraded;
4. the dual custody gate (§15.4) passes for it.

If any condition cannot be established, the plan's `workspace-id` slot is ABANDONED, the marker is **retained**, the
survivor records `workspace_marker=retained`, and the history is sealed with the marker in place. A genesis on that
volume is then refused while a marker naming a sealed history remains, until a separately owner-authorized removal. In
that case the marker is a tombstone that a later genesis refuses.

### 17.4 Interruption at every boundary (Trace B §23.2 walks these)

| Interrupted at | Authoritative history | Recovery owner | Recovery and continuation |
|---|---|---|---|
| A16, any slot | J + A + B | `reconcile` (closeout stage) under a fresh pin | Classify the slots; remainder `final-preserve` authority |
| Between A16 and A17 (owner pending) | J + A + B | — | Nothing to recover |
| A17 before the first slot | J + A + B | `reconcile` | TRANSITION-RESOLVED with remainder = the whole plan |
| A17 during an ISO, projection or directory delete | J + A + B | `reconcile`; class P finality by E0/E1 acquisition | Classify; remainder authority with `after` |
| A17 during the `workspace.id` delete | J + A + B. The marker's bytes are in `docs/`. **No workspace file is needed**: the history is located by the authority's `history` id. | `reconcile` | SETTLED-OK (absent) or NO-EFFECT (present with finality); remainder |
| After FINAL-SETTLED, before both survivor copies are settled | J + A + B | `reconcile` | Observe both survivor paths. A partial or absent copy produces a new create-new name (`FINAL-CLOSEOUT.r2.txt`) in the remainder. The partial file stays and is named. |
| Power loss tearing J's tail during survivor writing (Trace B) | A + B hold every acknowledged record; J's torn tail is bound in a new segment | `reconcile` with CORRECTION `TORN-TAIL` (V-18) | §23.2 |
| After both survivor copies, before HISTORY-SEALED | J + A + B | `reconcile` | Remainder: HISTORY-SEALED only |
| After HISTORY-SEALED, before exit | Sealed J + A + B | — | Nothing: the lock is released by exit or crash; the history is complete |
| FC7 | — | Owner | Owner action |

At every boundary there is exactly one authoritative history: the acknowledged prefix of J, A and B. There is exactly
one recovery owner: the `reconcile` executor holding E1 and E0 under a fresh authority.

### 17.5 Lock release

The lock is released only when the executor exits after FC6. Exclusion therefore covers every effect, including the
survivor write and the seal. The lock file is host configuration outside the workspace and is never in a plan. The
owner may remove it with the host-setup procedure.

### 17.6 Independent verification after workspace retirement

A verifier holding only **one** of A or B plus the owner register can verify the closeout. Inputs:
- `journal/` and `docs/`, the mirror of J sealed at HISTORY-SEALED;
- `FINAL-CLOSEOUT.txt`;
- each scope's preserved custody and closure documents.

It checks:
- the chain from GENESIS through HISTORY-SEALED;
- that every SCOPE-OPENED has a SCOPE-CLOSED;
- that every final-plan slot settled;
- the survivor's digests against the bytes, and `workspace_id` against the preserved bytes;
- the owner register's pins against the chain.

No workspace object and no host object is needed. With both A and B available, the verifier also confirms they are
identical.

---

## 18. Schema catalog (SD-IR-07; CR-07) [PROP]

**Families: 14** (Revision 2: 18).

| ID | Family | Format | Status in Revision 3 |
|---|---|---|---|
| R1 | Authority record | `record_format=4` | Revised: conditional grammar; consolidated operations |
| R2 | Schedule | `schedule_format=4` | Revised: `phase_max_s` |
| R3 | Journal | GJ2 | Revised: 30 types (Revision 2: about 52) |
| R4 | Identity projection | — | **Eliminated** (a disposable output, §8.10) |
| R5 | Guest claims and records | `claim_format=2` | Revised: epoch and launch binding; `admit_by` |
| R6 | Epoch medium | `medium_format=4` | Revised: one medium per epoch (consolidates launch and activation media) |
| R7 | Custody manifest | `custody_format=2` | Revised: `medium` lines; J ranges |
| R8 | Retention receipt | `receipt_format=4` | Revised: both destinations |
| R9 | Retirement plan | `plan_format=4` | Revised: §15.6 |
| R10 | Closure document | `closure_format=2` | Revised: destination verification of both |
| R11 | Final survivor | `final_format=2` | Revised: no handoff |
| R12 | Observation documents | (inside DOCUMENT payloads; `OBS1` retired) | **Consolidated** into GJ2 OBSERVATION plus a document payload |
| R13 | Enrolment receipt | `enrolment_format=2` | **Unchanged** |
| R14 | Canonical A, including the transition plan | `a_format=2` | Revised; **R16 TPLAN consolidated** |
| R15 | Effect-host protocol | EH1 | New, replacing the two Revision 2 delegate protocols |
| R16 | Transition plan | — | **Consolidated** into R14 |
| R17 | Delegate request | — | **Eliminated** (no per-effect delegate) |
| R18 | `workspace.id` | `workspace_format=2` | **Unchanged** (it no longer names a journal location) |

### 18.1 R1 authority record (`record_format=4`) — conditional grammar

**Key order** (every present key appears in this order):

`record_format`, `classification`, `history`, `history_head`, `generation`, `stage`, `operation`, `scope`, `guest`,
`vm`, `bios`, `machine`, `receipt`, `schedule`, `closures`, `prior`, `media`, `custody`, `exec`, `limits`,
`freshness`, `valid_until`, `recovers`, `adopts_correction`, `after`, `plan`, `final_receipt`.

**Value forms:**

| Key | Form |
|---|---|
| `classification` | `PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE` |
| `history` | UUID |
| `history_head` | `genesis`, or `<seq>|<chain>` |
| `generation` | Integer ≥ 1 |
| `stage` | `provision`, `record` or `closeout` |
| `operation` | One of 12 (below) |
| `scope` | `S<k>-<guest>` or `final` |
| `vm`, `bios` | GUID |
| `machine`, `receipt`, `media`, `plan`, `final_receipt` | SHA-256 |
| `schedule` | `none-provision`, `none-closeout` or SHA-256 |
| `closures` | `S<k>:<sha256>` list, or `none` |
| `prior` | Sealed history list `<history>|<survivor sha256>`, or `none` |
| `custody` | `<A identity sha256>|<B identity sha256>|<domains sha256>` |
| `exec` | Revision 2 form |
| `limits` | `ceiling|floor|headroom|active` bytes and count |
| `freshness` | `P2|w_obs|w_des|Δi|w_tgt|w_cust|T_epoch|δ_guest|σ_host|g` |
| `valid_until` | Time |
| `recovers` | List of `<transition>|<chain of its TRANSITION-OPEN>` |
| `adopts_correction` | Chain of a CORRECTION-PROPOSED |
| `after` | Chain of a TRANSITION-RESOLVED |

**Operations (12):**
- provision stage: `history-open`, `provision`, `setup`, `retire-provision`;
- record stage: `record`, `export`, `preserve`, `cleanup`, `close-scope`;
- closeout stage: `final-preserve`, `final-closeout`;
- any stage: `reconcile`.

**Retired operations:** `media` and `resume` (Revision 2 list values), and `authority` and `checkpoint` (baseline operations already retired by Revision 2). Revision 2's `operations` **list** is replaced by the single-valued `operation` key.
`cleanup` covers Revision 2's scoped cleanup; `close-scope` is now a distinct transition, so SCOPE-CLOSED has its own
pin.

**Presence table** (R = required, value never `none`; N = required, `none` permitted with the stated meaning; F =
forbidden; there is no optional key). The columns are: HO `history-open`; PV `provision`; SU `setup`; RP
`retire-provision`; REC the five record-stage operations; FP `final-preserve`; FC `final-closeout`; RC `reconcile`.

| Key | HO | PV | SU | RP | REC | FP | FC | RC |
|---|---|---|---|---|---|---|---|---|
| `record_format` … `operation` | R | R | R | R | R | R | R | R |
| `history_head` value | `genesis` | pin | pin | pin | pin | pin | pin | pin (`genesis` only for genesis recovery, §9.10) |
| `scope` | F | R | R | R | R | R (`final`) | R (`final`) | R |
| `guest` | F | R | R | R | R | F | F | as original |
| `vm`, `bios` | F | F | R | N (`none` = no VM attributed) | R | F | F | as original |
| `machine`, `receipt` | F | F | F | F | R | F | F | as original |
| `schedule` | `none-provision` | `none-provision` | `none-provision` | `none-provision` | SHA-256 | `none-closeout` | `none-closeout` | as original's stage |
| `closures` | F | N (`none` = first scope) | F | F | F | R | R | F |
| `prior` | N (`none` = first history) | F | F | F | F | F | F | F |
| `media` | F | R | R | F | F | F | F | F |
| `custody`, `exec`, `limits`, `freshness`, `valid_until` | R | R | R | R | R | R | R | R |
| `recovers` | F | F | F | F | F | F | F | N |
| `adopts_correction` | F | F | F | F | F | F | F | N |
| `after` | F | N | N | N | N | N | N | F |
| `plan` | F | F | F | R | R for `cleanup`; F otherwise | F | R | F |
| `final_receipt` | F | F | F | F | F | F | R | F |

**Further rules for `reconcile`:**
- At least one of `recovers` and `adopts_correction` is not `none`.
- Its `stage`, `scope`, `guest`, `vm`, `bios`, `machine`, `receipt` and `schedule` must equal those of the recovered
  transition's authority.

**Semantic refusals beyond syntax** (with the order of checks at TRANSITION-OPEN):
1. format and syntax;
2. presence table;
3. owner channel equality;
4. pin equals the current acknowledged head (P2);
5. generation (P3);
6. the history is neither degraded nor quarantined, except for `reconcile`;
7. no open transition and no OUTSTANDING slot, except for `reconcile`;
8. operation preconditions (scope state, §16.3);
9. joins (§13.3, §16.5);
10. `custody` equals GENESIS (or the latest MIRROR-STATE `restored`);
11. admission margin (§10.8).

Every refusal happens before any write.

The executable test of the grammar is the validator in the scratch generator (outside the repository). Its
illustrative refusal strings appear in §19.3.

### 18.2 R14 canonical A (`a_format=2`)

**Keys in order:**
- `a_format`, `history`, `head`, `record`, `record_sha256`, `generation`, `stage`, `operation`, `scope`, `host`,
  `workspace`;
- `guest`, `vm`, `bios`, `machine`, `receipt`, `schedule`, `predecessors`, `custody`, `exec`, `limits`, `freshness`,
  `valid_until`;
- `recovers`, `adopts`, `after`, `plan`, `transition`, `epochs`;
- then repeated `slot` lines.

Keys that the authority forbids for the operation are written as `none` in A: A is a derived document with a fixed
shape. `epochs` is the epoch count for a `record` launch, and `0` otherwise.

**Slot line:** `slot=<n>|<kind>|<target>|<expect>|<class N/P/H/J>|<designated y/n>` (V-06). Slot numbers are 1…n with
no gaps. Kinds are those of §11.1.

### 18.3 R3 journal (GJ2): the 30 record types

**Field rules:**
- Every type begins with `transition=` except the three history-level types (marked †).
- Field order is as listed.
- **Uniq** is the uniqueness key.
- Every field in the list is required, and the only `none` values are those stated.

| # | Type | Fields after `transition` | Uniq | Writer |
|---|---|---|---|---|
| 1 | GENESIS † | `history`, `prior`, `record`, `a`, `lock`, `mirror_a`, `mirror_b`, `domains` (V-07) | history | Executor |
| 2 | SEGMENT-OPEN † | `history`, `segment`, `previous_length`, `previous_sha256` (of the previous segment's acknowledged bytes), `torn` (`none`, or a list of `<copy j/a/b>:<offset>:<length>:<sha256>` naming each copy's untouched trailing bytes) | segment | Executor / recovery |
| 3 | MIRROR-STATE † | `history`, `state` (`degraded|restored`), `lost`, `replacement` (`none` while degraded), `domains` | seq | Recovery / restoration |
| 4 | TRANSITION-OPEN | `operation`, `generation`, `a`, `executor_pid`, `executor_start`, `boot`, `effect_key`, `utc0`, `margin_s` (V-08) | transition | Executor |
| 5 | OWNER | `n`, `kind`, `result` (`match|withdrawn|replaced|indeterminate`), `value` (`none` unless replaced), `sent_ms` | (transition, n) | Executor |
| 6 | OBSERVATION | `n`, `kind` (`target|resource|vm-state|claims|custody|history|inventory|media`), `slot` (`none` = not slot-bound), `sent_ms`, `payload` (document SHA-256) | (transition, n) | Executor / effect host via executor |
| 7 | ANOMALY | `n`, `kind` (`verification|clock|late-initiation|unauthorized-state-change|unattributed|missing|register-rollback|mirror`), `subject`, `payload` | (transition, n) | Executor |
| 8 | INTENT | `slot`, `try`, `kind`, `target`, `expect`, `uses` (`none` permitted), `obs` (`none` permitted), `deadline_ms`, `a` | (transition, slot, try) | Executor |
| 9 | INITIATED | `slot`, `try`, `by` (`executor|effect-host`), `budget_ms`, `gate_ms`, `return_ms`, `job` (`none` = completed at return), `late` (`no|possible`) | (transition, slot, try) | Executor |
| 10 | ABANDONED | `slot`, `try`, `by`, `reason` | (transition, slot, try) | Executor |
| 11 | SETTLED | `slot`, `try`, `outcome` (`SETTLED|NO-EFFECT`), `observed` | (transition, slot, try) | Executor |
| 12 | OUTSTANDING | `slot`, `try`, `job` (`none` = no job id), `since_ms` | (transition, slot, try) | Executor |
| 13 | TRANSITION-STOPPED | `cause`, `open_slots` | transition | Executor |
| 14 | TRANSITION-CLOSED | `slots`, `settled`, `noeffect` | transition | Executor |
| 15 | IDENTITY | `slot`, `kind` (`vm|bios|disk`), `value`, `config` | (scope, kind, value) | Executor |
| 16 | LAUNCHED | `launch`, `launch_seq`, `vm`, `record`, `schedule`, `receipt`, `epochs`, `commitments`, `attempts` | launch; (vm, launch_seq) | Executor |
| 17 | MEDIUM-BUILT | `slot`, `launch`, `epoch`, `content`, `iso`, `path` | (launch, epoch) | Executor |
| 18 | EPOCH-COMMITTED | `launch`, `epoch`, `operation` (`record|resume`), `launched`, `committed_at`, `not_after` | (launch, epoch) | Executor |
| 19 | LAUNCH-TERMINAL | `launch`, `state` (`TERMINAL|UNACTIVATED`), `claims` (observation n), `epochs_committed`, `last_not_after` | launch | Executor |
| 20 | EXPORT-SETTLED | `scope`, `attempt` (x<k>), `manifest`, `bytes` (`complete|incomplete`), `members` | (scope, attempt) | Executor |
| 21 | DOCUMENT | `kind` (`receipt|plan|closure|final-receipt|final-plan|inputs|survivor|observation`), `path`, `sha256`, `copies` (`j,a,b`) | (kind, path) | Executor |
| 22 | SCOPE-OPENED | `scope`, `guest`, `k`, `predecessors` | (history, k) | Executor |
| 23 | SCOPE-CLOSED | `scope`, `revision`, `kind` (`evidence|abandoned`), `document`, `supersedes` (`none` permitted) (V-13) | (scope, revision) | Executor |
| 24 | FINALITY | `original`, `slot`, `try`, `basis` (`exited-P|exited-H|job-terminal|returned-completed|vmms-restart|abandoned|pending`), `evidence` | (transition, original, slot, try) | Recovery |
| 25 | RECONCILED | `original`, `slot`, `try`, `class` (`SETTLED-OK|NO-EFFECT|AMBIGUOUS`), `finality`, `observation` | (original, slot, try) | Recovery |
| 26 | TRANSITION-RESOLVED | `original`, `settled`, `noeffect`, `ambiguous`, `remainder` (`none` or slot list) | original | Recovery |
| 27 | CORRECTION-PROPOSED | `subject`, `condition`, `observed`, `preserved_path`, `preserved_sha256`, `recovery_record`, `finality`, `interpretation`, `evidence`, `result_state` (V-18) | subject | Recovery |
| 28 | CORRECTION-ADOPTED | `proposal`, `owner` (OWNER n) | proposal | Recovery |
| 29 | FINAL-SETTLED | `slots`, `noeffect`, `plan` (V-14) | history | Executor |
| 30 | HISTORY-SEALED | `survivor`, `copies`, `head_settled` (V-15) | history | Executor |

**Revision 2 types eliminated or consolidated** (about 22):

| Revision 2 type or types | Revision 3 disposition |
|---|---|
| PLAN-CONFIRMED | → TRANSITION-OPEN, which binds `a` and thereby the plan |
| LAUNCH-ATTACH-PENDING, ACTIVATION-* | → INTENT/SETTLED + EPOCH-COMMITTED |
| SCOPE-RECORD-ADMITTED, PROVISION-RETIRED, CLOSURE-PRESERVED, SNAPSHOT-VERIFIED | → derived states (§16.3) |
| FINAL-HANDOFF, FINAL-CONTINUATION, CONTINUATION-* | → none (no transfer) |
| PROJECTION-* | → none |
| DELEGATE-* | → INITIATED `by=effect-host` |
| RECOVERY-OPEN | → TRANSITION-OPEN `operation=reconcile` |
| TORN-TAIL, LOST-PREFIX | → SEGMENT-OPEN `torn` + CORRECTION |
| Separate custody, inventory and target observation types | → OBSERVATION `kind` |

### 18.4 R2 schedule (`schedule_format=4`)

**Keys in order:** `schedule_format`, `classification`, `scope`, `guest`, then repeated `case` lines.

**Case line:**
```
case=<case>|<attempt>|<phase list>
```
- Each phase-list element is `<phase>:<operation>:<phase_max_s>`, where operation is `record` or `resume`.
- `phase_max_s` is 60–1,200.
- The guest is named by **name only**: no VM GUID, BIOS or receipt (DI-1).
- Joins: the record's `schedule` = SHA-256 of these bytes; LAUNCHED `attempts` ⊆ the case lines.

### 18.5 R6 epoch medium (`medium_format=4`)

**`EPOCH.txt` keys in order:** `medium_format`, `kind=epoch`, `history`, `launch`, `launch_seq`, `epoch`, `vm`,
`record`, `schedule`, `receipt`, `launched`, `epoch_record`, `secret` (V-09).

- File entries take the form `<file name>|<sha256>`.
- **Files on the medium:** exactly `EPOCH.txt`, `record.txt`, `schedule.txt`, `enrolment.receipt`, `LAUNCHED.gj2` and
  `EPOCH.gj2`.
- **Guard joins (G2–G5):**
  - each listed file's SHA-256 equals its entry;
  - the record, schedule and receipt digests equal LAUNCHED's;
  - the `LAUNCHED.gj2` and `EPOCH.gj2` chains verify;
  - EPOCH-COMMITTED `launched` equals LAUNCHED's chain;
  - SHA-256(`secret`) equals LAUNCHED `commitments`[epoch].

### 18.6 R5 guest records (`claim_format=2`)

| Kind | Keys in order |
|---|---|
| `epoch` | `claim_format`, `kind`, `launch`, `launch_seq`, `epoch`, `boot`, `pid`, `pstart`, `utc`, `uptime_ms`, `not_after`, `secret_sha256` |
| `phase` | V-10 |
| `outcome` | `claim_format`, `kind`, `launch`, `epoch`, `case`, `attempt`, `phase`, `outcome` (`success|failure|invalid|inconclusive|deadline`), `freeze` (`none|applied-released|unknown`), `utc` |
| `status` | `claim_format`, `kind`, `launch`, `case`, `attempt`, `state`, `utc` |

**Paths:** `gateb-claims/<launch_seq>/<epoch>/E.claim` and `gateb-claims/<launch_seq>/<epoch>/<case>/<attempt>/<phase>.{claim,outcome}`
on the evidence volume, created with create-new.

### 18.7 R7 custody manifest, R8 receipt, R9 plan, R10 closure

| Family | Format | Contract |
|---|---|---|
| R7 custody manifest | `custody_format=2` | §14.3. The line kinds are `scope`, `export`, `launch`, `medium`, `attempt`, `member` (V-19), `absent`, `host`, `enrolment` and `obligation`. |
| R8 retention receipt | `receipt_format=4` | **Header:** `receipt_format`, `kind` (`scope|final`), `history`, `scope`, `manifest`, `dest_a`, `dest_b`, `domains`. **Repeated `copy` lines:** `copy=<member listing digest>|<a sha256>|<b sha256>`. **Repeated `ack` lines** (V-17). The owner approves the receipt's SHA-256 through `GAS_GATEB_RETENTION_APPROVED`. |
| R9 retirement plan | `plan_format=4` | **Header:** `plan_format`, `kind` (`provision|scoped|final`), `history`, `scope`, `inventory` (observation digest). **Repeated lines:** §15.6 grammar, each `<n>|<line kind>|<target>|<preconditions>|<expect>|<custody>`. A trailing `expect` line. |
| R10 closure document | `closure_format=2` | `closure_format`, `scope`, `kind`, `revision`, `history`, `opened` (SCOPE-OPENED chain), `transitions` (list of TRANSITION-CLOSED chains), `export`, `receipt`, `plan`, `expect` (absent-resource listing digest), `dest_a`, `dest_b` (verified copy digests of this scope's preserved population), `supersedes` |

### 18.8 R11 survivor (`final_format=2`)

**Keys:** V-16 (`final_format`, `history`, `genesis`, `prior`, `closures`, `final_plan`, `final_receipt`, `settled`,
`journal`, `workspace_marker`, `workspace_id`, `copies`, `written_at`).

**Rules:**
- `workspace_marker` is `removed` or `retained`.
- `journal` is `<first seq>|<settled seq>|<sha256 of the record bytes in that range>`.

### 18.9 R13 enrolment receipt and R18 `workspace.id` (unchanged)

The formats are unchanged. The join rules are §13.3 and §16.5. `workspace.id`'s Revision 2 field naming the journal
location is ignored by Revision 3, because Revision 3 never locates history from it. The format number is unchanged
because the bytes are unchanged; the meaning of the field is now **non-authoritative**. An owner selection between
dropping the field (a format bump to 3) and keeping it is recorded as RD-07 detail.

### 18.10 R15 effect-host protocol (EH1)

One line per message, LF-terminated, using the GJ2 value alphabet, at most 4,096 bytes. Any parse failure ends the
session with no effect.

| Direction | `op` | Fields |
|---|---|---|
| Executor → effect host | `hello` | `transition`, `k`, `pid`, `start` |
| Executor → effect host | `effect` | `slot`, `try`, `kind`, `target`, `intent_seq`, `intent_c`, `params` |
| Executor → effect host | `observe` | `n`, `kind`, `target` |
| Executor → effect host | `go` | `slot`, `try`, `budget_ms` |
| Executor → effect host | `refuse` | `slot`, `try`, `reason` |
| Executor → effect host | `exit` | — |
| Effect host → executor | `gate` | `slot`, `try` |
| Effect host → executor | `refused` | `slot`, `try`, `reason` |
| Effect host → executor | `initiated` | `slot`, `try`, `gate_ms`, `return_ms`, `job`, `late` |
| Effect host → executor | `job` | `slot`, `try`, `id`, `state` |
| Effect host → executor | `post` | `slot`, `try`, `observed` |
| Effect host → executor | `observed` | `n`, `payload` |

The exchange for one slot is V-11. An observe-only effect host (§9.2) accepts only `hello`, `observe` and `exit`.

---

## 19. Canonical vectors (CR-07 §15.4) [PROP]

### 19.1 Method

Every vector below was generated and checked by a temporary script outside the repository. That script is not a
deliverable and no project code was executed. Each byte count and SHA-256 is computed over the exact bytes shown,
including the single final LF.

**Manufactured values.** Values of the form SHA-256("manufactured:…") stand for digests of documents not reproduced
here, and are labelled manufactured. The enrolment receipt digest `48c4784f…`, the installation media digests and the
V-19 member are carried over from Revision 2 unchanged.

**Joins verified by the script:**
- V-02, V-03, V-04 and V-05 pins name the previous transition's last seq (Trace A, §22), and V-05 names the last
  acknowledged record of the interrupted transition (V-08 seq 103);
- V-06 `record_sha256` = SHA-256(V-03); V-06 `head` = V-03 `history_head`;
- V-08: TRANSITION-OPEN seq = pin + 1; its `a` = SHA-256(V-06); each record's `prev` is the previous record's `c`;
  each INTENT's `a` = TRANSITION-OPEN `a`; EPOCH-COMMITTED `launched` = LAUNCHED `c`;
  SHA-256(secret) = LAUNCHED `commitments`;
- V-09: the `launched` and `epoch_record` digests are SHA-256 of the exact V-08 LAUNCHED and EPOCH-COMMITTED lines;
  `secret` hashes to the commitment;
- V-10: `not_after` = EPOCH-COMMITTED `not_after`; `admit_by` = `not_after` − δ_guest (60 s) − `phase_max_s` (600 s);
  `secret_sha256` = the commitment;
- V-11: `intent_seq` and `intent_c` name V-08's attach INTENT; the `go` budget equals the INITIATED `budget_ms`;
- V-05 `recovers` names V-08's TRANSITION-OPEN chain;
- V-16 `genesis` = V-07 `c`; `settled` = V-14 seq and `c`; V-15 `survivor` = SHA-256(V-16); `head_settled` = V-14 seq.

Eighty-four checks passed: 19 positive vectors, 22 negative vectors and the cross-record joins above. The check output
is reported in the external assignment report.

### 19.2 Positive vectors

#### V-01 Genesis authority (`history-open`; Trace A, A01)

Revised from Revision 2 V-01. One operation; `schedule=none-provision` is present with its exact value (CR-07); `history_head=genesis`; `prior=none`; `custody` binds destinations A and B from genesis.

```text
record_format=4
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=genesis
generation=1
stage=provision
operation=history-open
schedule=none-provision
prior=none
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-01-04T18:00:00.000Z
```

Bytes: 819. SHA-256: `d91eaa07d7397c4e658d248b1105d557a187982eea232a96243eee99cab9ae2d`.

#### V-02 Linux provision authority (Trace A, A02)

New (split from Revision 2 V-01). Pinned at the head after A01, seq 12. `closures=none` because S1 has no predecessor.

```text
record_format=4
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=12|bbb2792aac263c2a725487c06b8cb8ef2be7dd097d976c5a4d2df222ff6ddecd
generation=2
stage=provision
operation=provision
scope=S1-gasgb-linux
guest=gasgb-linux
schedule=none-provision
closures=none
media=7d6740b115352ffdece555dbbd7b8e17534904108f13750d17dbc2ae1d11d2cf
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-01-05T18:00:00.000Z
after=none
```

Bytes: 1,000. SHA-256: `83bd020e7d06f8f713eef2c4fd786aeb1ffb7e263cd8e3792c9283871d1b4283`.

#### V-03 Linux record-stage authority (Trace A, A04)

Revised from Revision 2 V-02. One operation (`record`), pinned at seq 89, the head after setup A03 (CR-04). Binds the exact receipt, machine, VM and BIOS identities (§13).

```text
record_format=4
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=89|34c81b1f4df858231a472d45ad0eb2ae4d80429b18f9595cb0057ef9fe42f84f
generation=4
stage=record
operation=record
scope=S1-gasgb-linux
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=90173c777e8b81030eb90e5adfa521c19b02ca897871bf8949b8ca4da4036600
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-01-08T18:00:00.000Z
after=none
```

Bytes: 1,187. SHA-256: `5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f`.

#### V-04 Windows successor provision authority (Trace A, A09)

Revised from Revision 2 V-03. Pinned at seq 314, the head after A08 closed S1. `closures` equals the S1 closure-document digest named by V-13.

```text
record_format=4
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=314|d8fae5416e2e0c95c8910d6b53f5b1ea380604324ed35757567357051e754328
generation=9
stage=provision
operation=provision
scope=S2-gasgb-windows
guest=gasgb-windows
schedule=none-provision
closures=S1:f69fcf3e6a93fe9cf31772c26962b74a311012e213e22b5487af54bb037ec73c
media=5d605f3cb612f50af63187541725d648ffd4025cd40238bf5258e309d313a8aa
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-02-01T18:00:00.000Z
after=none
```

Bytes: 1,068. SHA-256: `589ff4cc0ded6a99a8d245d16ea09a0ff9680e3fffb979eeaec636411ded331f`.

#### V-05 Reconcile authority (Trace B, generation 5)

Revised from Revision 2 V-04. Pinned at seq 103, the last acknowledged record before the interruption. `recovers` binds the interrupted transition by the chain of its TRANSITION-OPEN (seq 90 in V-08). `supersedes_recovery` is consolidated into the `recovers` list (§18.1).

```text
record_format=4
classification=PERSISTENT-PREPARATION-OBSERVATION-NOT-GATE-B-EVIDENCE
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
history_head=103|90a92fd274266e9625e13bcb2ffc81fb397c41183bbb4b5dba355abe3bf17265
generation=5
stage=record
operation=reconcile
scope=S1-gasgb-linux
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=90173c777e8b81030eb90e5adfa521c19b02ca897871bf8949b8ca4da4036600
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-01-09T18:00:00.000Z
recovers=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|bcdfd0a7bd54c65cd7abea7d2f62d0d146b335d70bddd9f072a16ff4d10a9e34
adopts_correction=none
```

Bytes: 1,314. SHA-256: `9b26aa2fd1fdb8eb5f39589a4d473ea6ce1f35dcd54713499477f446117718ff`.

#### V-06 Canonical A with its consolidated TPLAN (`a_format=2`; the A04 launch transition)

Revised from Revision 2 V-05; the TPLAN (Revision 2 R16) is consolidated into A as `slot` lines (§18.2). `record_sha256` is the SHA-256 of V-03 and `head` equals V-03's pin.

```text
a_format=2
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
head=89|34c81b1f4df858231a472d45ad0eb2ae4d80429b18f9595cb0057ef9fe42f84f
record=authority/record-4.txt
record_sha256=5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f
generation=4
stage=record
operation=record
scope=S1-gasgb-linux
host=7c75dcf5e9712c816382828b933e68f1340cf6f629617c517c38ee3c1adf0976
workspace=103890bffcc1fb1a9d087defe8fdd4302d813014b5599740dad444b653742594
guest=gasgb-linux
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
bios=8e2f4a6c-1b3d-4e5f-a6b7-c8d9e0f1a2b3
machine=e57e0f884543b6a3cc78abb8aaa06e54598ac7cdc174915a3671a06b6ddd87c3
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
schedule=90173c777e8b81030eb90e5adfa521c19b02ca897871bf8949b8ca4da4036600
predecessors=none
custody=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4
exec=0d1ff97865911eb69eab1218e572b8b334ac030dd6538548df8384f14da5b871|176b7cd97fc019a3e3872fe5001cd55e91ac8b3b4d675d16698fb9fce6a52758|jdk-21.0.5|f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed|0a401880af01fad9698f8cc3cc4be5f7b099cf7ac66411e2ceb42202f3561444
limits=150323855360|32212254720|5368709120|1
freshness=P2|600|120|30|30|900|1800|60|2|2
valid_until=2027-01-08T18:00:00.000Z
recovers=none
adopts=none
after=none
plan=none
transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50
epochs=1
slot=1|medium-build|Media/c0ffee00-1111-4222-8333-444455556666/GASPV-1.iso|built|H|n
slot=2|medium-attach|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:SCSI:0:62|attached|J|y
slot=3|vm-start|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|Running|J|y
slot=4|vm-stop|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|Off|J|y
slot=5|mount-ro|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:evidence|mounted-ro|H|y
slot=6|unmount|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:evidence|unmounted|H|y
slot=7|medium-detach|5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:SCSI:0:62|detached|J|y
```

Bytes: 1,993. SHA-256: `a749c26b48bb654509fdff4928e453e06f70b3769ded7108a4ff27f9536bf2c7`.

#### V-07 GENESIS (seq 1)

New. Binds the executor-lock identity and the two mirror destinations from the first record (§8, §9).

```text
GJ2|1|0000000000000000000000000000000000000000000000000000000000000000|GENESIS|history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6|prior=none|record=d91eaa07d7397c4e658d248b1105d557a187982eea232a96243eee99cab9ae2d|a=bea7f850a00a08e6f9d4378be2197bbe1ae9e93eb8540d3c6e2c3133e85ef7d3|lock=3a7f19c2-0000000000012f4e|mirror_a=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|mirror_b=74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|domains=2fd42b33761604262ff8edc67c9691d710218ce4af8bcde42c597dae3cf3abd4|c=a9f555fdaa8b5778e0e2ec0a39b18fef9f5eee34e8334fed9adb1d0c4dbc95b7
```

Bytes: 593. SHA-256: `ed6a81e9354868fba171c65f21b5474ef9803f71e91272e6b1c4172c563a846c`.

#### V-08 Journal excerpt, seq 90 to 104 (A04 launch: open through settlement of the epoch-medium attachment)

New consecutive excerpt replacing Revision 2 V-06 to V-11. Seq 90's `prev` is the manufactured pin chain of seq 89, which equals V-03's `history_head`; seq 90 is therefore exactly pin + 1 (§16.2). Each later `prev` is the previous line's `c`. TRANSITION-OPEN and both INTENT lines carry `a` = SHA-256(V-06).

```text
GJ2|90|34c81b1f4df858231a472d45ad0eb2ae4d80429b18f9595cb0057ef9fe42f84f|TRANSITION-OPEN|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|operation=record|generation=4|a=a749c26b48bb654509fdff4928e453e06f70b3769ded7108a4ff27f9536bf2c7|executor_pid=4312|executor_start=2027-01-04T10:01:02.345Z|boot=2027-01-04T07:58:40.000Z|effect_key=8137bd90d8b59d455a637f6317b7839956e4c9d1fe88f260e0bbfd4198655ec7|utc0=2027-01-04T10:01:03.000Z|margin_s=9774|c=bcdfd0a7bd54c65cd7abea7d2f62d0d146b335d70bddd9f072a16ff4d10a9e34
GJ2|91|bcdfd0a7bd54c65cd7abea7d2f62d0d146b335d70bddd9f072a16ff4d10a9e34|OWNER|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|n=1|kind=record|result=match|value=5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f|sent_ms=120|c=a545d0ca3318aee930609f05b105557d8081d77c344b8809ff568262dc8dd692
GJ2|92|a545d0ca3318aee930609f05b105557d8081d77c344b8809ff568262dc8dd692|LAUNCHED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|launch=c0ffee00-1111-4222-8333-444455556666|launch_seq=1|vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d|record=5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f|schedule=90173c777e8b81030eb90e5adfa521c19b02ca897871bf8949b8ca4da4036600|receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe|epochs=1|commitments=fc4632c7773f57d2d1ff1f7a51e3ec80e1b26752fad20dd29baef6aa125e28d7|attempts=D-8-identity/a1,D-8-linux-exclusion/a1|c=fbdfb55d7848b1ba4423124fc81d5b151e3c1ada57572f95f4312cabf823477f
GJ2|93|fbdfb55d7848b1ba4423124fc81d5b151e3c1ada57572f95f4312cabf823477f|OWNER|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|n=2|kind=record|result=match|value=5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f|sent_ms=2410|c=cd03294caa832f64f59d7d0905be2063c86508a4b272709e09e9a1ffe7a887e8
GJ2|94|cd03294caa832f64f59d7d0905be2063c86508a4b272709e09e9a1ffe7a887e8|EPOCH-COMMITTED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|launch=c0ffee00-1111-4222-8333-444455556666|epoch=1|operation=record|launched=fbdfb55d7848b1ba4423124fc81d5b151e3c1ada57572f95f4312cabf823477f|committed_at=2027-01-04T10:01:06.000Z|not_after=2027-01-04T10:31:06.000Z|c=6462925f9821eb57c08cd28f5e2ee10a2ae12bf673ca47553d29ffb716cd149b
GJ2|95|6462925f9821eb57c08cd28f5e2ee10a2ae12bf673ca47553d29ffb716cd149b|OBSERVATION|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|n=1|kind=target|slot=1|sent_ms=2990|payload=fbbeb4c7fcfa4b1cc669298d1664bf250817a05a6a56181d54eeb108bff619b1|c=11e0263bb97b9fb83a87a2703555abbc8025da6295cb63ebb84525256bf09ce2
GJ2|96|11e0263bb97b9fb83a87a2703555abbc8025da6295cb63ebb84525256bf09ce2|INTENT|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=1|try=1|kind=medium-build|target=Media/c0ffee00-1111-4222-8333-444455556666/GASPV-1.iso|expect=built|uses=epoch.1|obs=1|deadline_ms=32990|a=a749c26b48bb654509fdff4928e453e06f70b3769ded7108a4ff27f9536bf2c7|c=7bf93a47f085e0f531eec2c728fde987eb67c62d133d3d69c70b8bc354d88a64
GJ2|97|7bf93a47f085e0f531eec2c728fde987eb67c62d133d3d69c70b8bc354d88a64|INITIATED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=1|try=1|by=effect-host|budget_ms=29700|gate_ms=2|return_ms=8411|job=none|late=no|c=58906ebda140c5d4c082493d3c8e0b42b4fba69752c85ba509509e37762a5871
GJ2|98|58906ebda140c5d4c082493d3c8e0b42b4fba69752c85ba509509e37762a5871|SETTLED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=1|try=1|outcome=SETTLED|observed=dc364caf0c421cee220e14266a1ab1c5ee559639ba6a0020fdf9044af0eb8c40|c=164a565ea7c7b65d58bdc7b2c3eea2dcf1a7ba4b4488b5cd65f9370742d04bfc
GJ2|99|164a565ea7c7b65d58bdc7b2c3eea2dcf1a7ba4b4488b5cd65f9370742d04bfc|MEDIUM-BUILT|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=1|launch=c0ffee00-1111-4222-8333-444455556666|epoch=1|content=b8e9fe876389a3b9176378345de5ecec3bdf19682538b9b5d8889a5048be911e|iso=14571d88df9c6759161c7f67629350460a64f5dce41d48db6321f968ceba0feb|path=Media/c0ffee00-1111-4222-8333-444455556666/GASPV-1.iso|c=814f4a6f5e3de8f9feb5e3da667916ba0118bfbfe0fdf15fabae2945da5bf54d
GJ2|100|814f4a6f5e3de8f9feb5e3da667916ba0118bfbfe0fdf15fabae2945da5bf54d|OWNER|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|n=3|kind=record|result=match|value=5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f|sent_ms=12050|c=df9e3efaeed8838f06c8e47dcb7248dea7e397d73e27e9ca1de4cbcb432b6ebc
GJ2|101|df9e3efaeed8838f06c8e47dcb7248dea7e397d73e27e9ca1de4cbcb432b6ebc|OBSERVATION|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|n=2|kind=target|slot=2|sent_ms=12380|payload=d09193f24dcf4f109a5d741906a46b9073a3e9c1cd9a286597053673d7b286f8|c=c9d46219aaf5adc839bfbfb1bed8b46639ca404325f8dbbc50f6eb0d0388b8fe
GJ2|102|c9d46219aaf5adc839bfbfb1bed8b46639ca404325f8dbbc50f6eb0d0388b8fe|INTENT|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=2|try=1|kind=medium-attach|target=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:SCSI:0:62|expect=attached|uses=medium.1.1|obs=2|deadline_ms=42380|a=a749c26b48bb654509fdff4928e453e06f70b3769ded7108a4ff27f9536bf2c7|c=57b143495ddb69d39eff34b44e2a44412b9506cc269f35312d1def716552dbfc
GJ2|103|57b143495ddb69d39eff34b44e2a44412b9506cc269f35312d1def716552dbfc|INITIATED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=2|try=1|by=effect-host|budget_ms=29640|gate_ms=3|return_ms=412|job=none|late=no|c=90a92fd274266e9625e13bcb2ffc81fb397c41183bbb4b5dba355abe3bf17265
GJ2|104|90a92fd274266e9625e13bcb2ffc81fb397c41183bbb4b5dba355abe3bf17265|SETTLED|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|slot=2|try=1|outcome=SETTLED|observed=f372e189179ba94944fc2dddff017b28f17e41a8504b73b8bf0596feac73c373|c=b1d78756ac3a0baf1b6237f5be7b0dc35b6b496f0533fd33dddae54541210b7b
```

Whole excerpt: 5,542 bytes, SHA-256 `2c1d36bfa527447de50e38a8b9f81c5e96fced798289929c27670f3a608f4173`.

| Seq | Type | Bytes | SHA-256 of the line | `c` (body chain) |
|---:|---|---:|---|---|

| 90 | TRANSITION-OPEN | 508 | `5471a2c34bec08d199e0e3d490af9e86bc5eeeff7b3deb77e4c452eff082566d` | `bcdfd0a7bd54c65cd7abea7d2f62d0d146b335d70bddd9f072a16ff4d10a9e34` |

| 91 | OWNER | 305 | `7aafb6ddd154a52eb59867fafac232cfb23225165abb5f31e3b76f373376aa7a` | `a545d0ca3318aee930609f05b105557d8081d77c344b8809ff568262dc8dd692` |

| 92 | LAUNCHED | 646 | `a992432f6b7e7e5322c51afdacf77706d8e8d4451b28b06699b919fed492dd0e` | `fbdfb55d7848b1ba4423124fc81d5b151e3c1ada57572f95f4312cabf823477f` |

| 93 | OWNER | 306 | `71730062a8457425810e7b487aff6c37f8d3c69b710715222915230b4d6e0a7e` | `cd03294caa832f64f59d7d0905be2063c86508a4b272709e09e9a1ffe7a887e8` |

| 94 | EPOCH-COMMITTED | 419 | `95822176d4128f9e0df20dce9881150dd737adc4cd2f991665af932effd922e3` | `6462925f9821eb57c08cd28f5e2ee10a2ae12bf673ca47553d29ffb716cd149b` |

| 95 | OBSERVATION | 308 | `f1989ee3f6b63af4a112a821434255e66e6012cd6f64dfb7a9542a16398f09fc` | `11e0263bb97b9fb83a87a2703555abbc8025da6295cb63ebb84525256bf09ce2` |

| 96 | INTENT | 404 | `96ea6c6afb1b431dc49e006401bfe63a8b3b5b506089453c240f113bbee54e6e` | `7bf93a47f085e0f531eec2c728fde987eb67c62d133d3d69c70b8bc354d88a64` |

| 97 | INITIATED | 283 | `952b4fe463aabe5d3d4ae2a32f90ddbce93018dd7587375226eb5236242cf175` | `58906ebda140c5d4c082493d3c8e0b42b4fba69752c85ba509509e37762a5871` |

| 98 | SETTLED | 298 | `6d08a05c98ceb769a953fde0ba7e87b692e9b68e898e829f7a26eebac016ad71` | `164a565ea7c7b65d58bdc7b2c3eea2dcf1a7ba4b4488b5cd65f9370742d04bfc` |

| 99 | MEDIUM-BUILT | 461 | `9072641ca8dff516578c345ecc1a4cdd4961a3fb3339d205d62276b5959d8bbf` | `814f4a6f5e3de8f9feb5e3da667916ba0118bfbfe0fdf15fabae2945da5bf54d` |

| 100 | OWNER | 308 | `591c777e10f656b1f76ba5359325d741c32be2ebea89f9f9e4e795db63fcb9f6` | `df9e3efaeed8838f06c8e47dcb7248dea7e397d73e27e9ca1de4cbcb432b6ebc` |

| 101 | OBSERVATION | 310 | `bbae37f6368a314b5c6290081870cbcc107edfb60ad15a099ec929ebc389862c` | `c9d46219aaf5adc839bfbfb1bed8b46639ca404325f8dbbc50f6eb0d0388b8fe` |

| 102 | INTENT | 404 | `eb5de881c64e5406d310633498ba03a5b3de3e2ebb4f7e4f887f7fa5043618e7` | `57b143495ddb69d39eff34b44e2a44412b9506cc269f35312d1def716552dbfc` |

| 103 | INITIATED | 283 | `21826cf048a39059ded3e31042e2cf234435ab59b5343bc2e47f4496663f5d58` | `90a92fd274266e9625e13bcb2ffc81fb397c41183bbb4b5dba355abe3bf17265` |

| 104 | SETTLED | 299 | `ae86ffa3129da35dfc9727c109fdd93cd959d5fac625dade27a7c7d2cbb90a23` | `b1d78756ac3a0baf1b6237f5be7b0dc35b6b496f0533fd33dddae54541210b7b` |



#### V-09 Epoch medium descriptor `EPOCH.txt` (`medium_format=4`)

Replaces Revision 2 V-15. `launched` and `epoch_record` are the SHA-256 of the exact V-08 line bytes for seq 92 and seq 94. `secret` is s_1, whose SHA-256 is the commitment in seq 92.

```text
medium_format=4
kind=epoch
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
launch=c0ffee00-1111-4222-8333-444455556666
launch_seq=1
epoch=1
vm=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d
record=record.txt|5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f
schedule=schedule.txt|90173c777e8b81030eb90e5adfa521c19b02ca897871bf8949b8ca4da4036600
receipt=enrolment.receipt|48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
launched=LAUNCHED.gj2|a992432f6b7e7e5322c51afdacf77706d8e8d4451b28b06699b919fed492dd0e
epoch_record=EPOCH.gj2|95822176d4128f9e0df20dce9881150dd737adc4cd2f991665af932effd922e3
secret=e7e20e4c2b0d866b18630dd90917401057583956dd5a43624d7f046546abddad
```

Bytes: 685. SHA-256: `f224f8ffb3bc5c33c7e9d795cb47fc3dcfbe50b5190b241fcd26c9ea13be7d2a`.

#### V-10 Guest phase claim (`claim_format=2`)

Revised from Revision 2 V-16. Adds `not_after`, `phase_max_s` and `admit_by` = `not_after` − guest skew (60 s) − `phase_max_s` (600 s) (§12.6).

```text
claim_format=2
kind=phase
launch=c0ffee00-1111-4222-8333-444455556666
launch_seq=1
epoch=1
case=D-8-identity
attempt=a1
phase=record
operation=record
boot=6f1c2b9a-55d3-4e21-9c0b-7d8e9f0a1b2c
pid=1873
pstart=2027-01-04T10:04:41.210Z
utc=2027-01-04T10:05:02.004Z
uptime_ms=61377
not_after=2027-01-04T10:31:06.000Z
phase_max_s=600
admit_by=2027-01-04T10:20:06.000Z
predecessor=none
receipt=48c4784f7623ea3913c91c3b6a4be12396453580820f18facab47ac5e50e82fe
secret_sha256=fc4632c7773f57d2d1ff1f7a51e3ec80e1b26752fad20dd29baef6aa125e28d7
```

Bytes: 532. SHA-256: `a5bd3f1cc4144e23dce96f74a200d5bacd4714efa40ffb50ec8ffbd7b8caa0ee`.

#### V-11 Effect-host exchange (EH1; Java ↔ PowerShell)

Replaces Revision 2 V-19 (OBS1) and R17 (delegation stdin). `intent_c` is the chain of INTENT seq 102 in V-08. The `k` shown is a manufactured preimage; the TRANSITION-OPEN `effect_key` in V-08 is a separately manufactured digest, so this vector tests grammar, not that join.

```text
EH1|op=hello|transition=a1c3e5f7-0b2d-4f61-8a3c-5e7f9b1d3f50|k=9f2d4c6b8a0e1f3d5b7a9c1e3f5d7b9a1c3e5f7d9b1a3c5e7f9d1b3a5c7e9f10|pid=5120|start=2027-01-04T10:01:04.870Z
EH1|op=effect|slot=2|try=1|kind=medium-attach|target=5b0c7e1a-2d3f-4a6b-9c8d-0e1f2a3b4c5d:SCSI:0:62|intent_seq=102|intent_c=57b143495ddb69d39eff34b44e2a44412b9506cc269f35312d1def716552dbfc|params=80f0dd28ad6675aa756f52c773a3242f16554d02b2f682840955c852e9cfe163
EH1|op=gate|slot=2|try=1
EH1|op=go|slot=2|try=1|budget_ms=29640
EH1|op=initiated|slot=2|try=1|gate_ms=3|return_ms=412|job=none|late=no
EH1|op=post|slot=2|try=1|observed=f372e189179ba94944fc2dddff017b28f17e41a8504b73b8bf0596feac73c373
```

Bytes: 663. SHA-256: `3813bb349373adb849358aeb66aa29e9bd76744884146c2c5d7c8d863aa26f85`.

#### V-12 Custody OBSERVATION (A07, dual destination)

Replaces Revision 2 V-12 (CUSTODY-VERIFIED). Standalone line with a stated manufactured `prev`.

```text
GJ2|233|10a8482bab8e8c76020a6d18c10757a102d5425b2e6992c39d9b71a1425c83a4|OBSERVATION|transition=b2d4f6a8-1c3e-4a5b-8c7d-9e0f1a2b3c4d|n=4|kind=custody|slot=3|sent_ms=48211|payload=c710f8098dad74d3eec653e6ed3e5732eb56a552f13e026938ac3dbe090c829f|c=8b65b99c14f09ff5aa2569707b5653307b42a1bb401ea7a4a320636b1301be78
```

Bytes: 311. SHA-256: `ac73fe3de21c810c906f24967fe1c69fad1278c2536efae94596909bdf562279`.

#### V-13 SCOPE-CLOSED (A08, seq 313)

Revised from Revision 2 V-13. Standalone line with a stated manufactured `prev`.

```text
GJ2|313|3a5f9886d01e683b797ca61fb5a42d3d030a37c6d85636b1f2b6e2c935ac3e4d|SCOPE-CLOSED|transition=d4f6a8b0-3e5a-4c7d-8e9f-1a2b3c4d5e6f|scope=S1-gasgb-linux|revision=1|kind=evidence|document=f69fcf3e6a93fe9cf31772c26962b74a311012e213e22b5487af54bb037ec73c|supersedes=none|c=afe4f7219cf2d8675868b64337d3a232c31545cb719cf965a43847caf0a7abe5
```

Bytes: 337. SHA-256: `e8845f5e17f2ba384f2d4abdbc32b604bb462fdf95bd0e2848b4b0f8985b6e11`.

#### V-14 FINAL-SETTLED (A17, seq 673)

New. Standalone line with a stated manufactured `prev`.

```text
GJ2|673|35e55d32dc7f40c98c82e9db907ecca446fcafdc13794b9f46539be079805a87|FINAL-SETTLED|transition=e5a7b9c1-4f6b-4d8e-9fa0-2b3c4d5e6f70|slots=7|noeffect=0|plan=a4a3edf783db5f9b0366bff19c44727959fcd59aafcb730b45ee395463443fb8|c=843861ffe6c8e09df6a20d0ecfff6a3f8ea99b7cd0f868045efd1835d9f99500
```

Bytes: 291. SHA-256: `143323637d5f92cb431265bca6806bb3d4edd45fe0ea932abc1d299ba8c48122`.

#### V-15 HISTORY-SEALED (A17, seq 683)

New. `survivor` is the SHA-256 of V-16. Standalone line with a stated manufactured `prev`.

```text
GJ2|683|2d7a89af3484965012e1431d72e2d0799c801f4c3830ba4c925a1e8a34de8599|HISTORY-SEALED|transition=e5a7b9c1-4f6b-4d8e-9fa0-2b3c4d5e6f70|survivor=444425d42eccfbfd414b31c7583acf9a6a43ef87ab27f7977cb51df0b572c3b0|copies=a,b|head_settled=673|c=7d41dfd1504a0e5d7760d968c141a284610048ab3b828f8aeb715c4fc3270214
```

Bytes: 305. SHA-256: `aed084ece73b3826f1588cfa0ee3fd16a913297af21e469ae91c24946490ffc5`.

#### V-16 Final survivor `FINAL-CLOSEOUT.txt` (`final_format=2`)

Revised from Revision 2 V-18. No handoff or continuation fields: the journal never moves (§17). `settled` names V-14's seq and chain; `genesis` names V-07's chain.

```text
final_format=2
history=0f1e2d3c-4b5a-4968-8778-a1b2c3d4e5f6
genesis=a9f555fdaa8b5778e0e2ec0a39b18fef9f5eee34e8334fed9adb1d0c4dbc95b7
prior=none
closures=S1:f69fcf3e6a93fe9cf31772c26962b74a311012e213e22b5487af54bb037ec73c,S2:72d4fc41a234cdde9d47afdcdf559d3354fb39c599a19b8641843b32f787df1e
final_plan=a4a3edf783db5f9b0366bff19c44727959fcd59aafcb730b45ee395463443fb8
final_receipt=dcc4cd662effaded279af082ae704965966d7550cbcd1a6571dedf3c55e31c9f
settled=673|843861ffe6c8e09df6a20d0ecfff6a3f8ea99b7cd0f868045efd1835d9f99500
journal=1|673|1724450908d9680a2611d88fe7822c4cf22cc0036f12979cee269ba8af6fbf4c
workspace_marker=removed
workspace_id=103890bffcc1fb1a9d087defe8fdd4302d813014b5599740dad444b653742594
copies=1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920
written_at=2027-02-20T16:40:12.500Z
```

Bytes: 876. SHA-256: `444425d42eccfbfd414b31c7583acf9a6a43ef87ab27f7977cb51df0b572c3b0`.

#### V-17 Unresolved-source acknowledgement line (`receipt_format=4`)

Revised from Revision 2 V-17. Names both destinations, because the acknowledgement does not waive dual custody of what is preserved (§15.5).

```text
ack=A1|D-8-linux-exclusion/a1|INTERRUPTED|6a1f0c2e-7b3d-4c5e-9f8a-0b1c2d3e4f5a|Guests/gasgb-linux-cddc7ba6ce938b97f351db598f2a4bdf/evidence-3b0d5123a6a6a19025b8173cfdab7d62.vhdx|8589934592|eb02b55eb4a82bb447113955d7c9c4d27aaa4fc4f96be99a951264a861ce51a5|3410a6b30ea700f15f6053b475ceca612765c43adfe41c40e7ea0bc0553eb4fb|a051801606081fe27d7e71d3c76b98e201c96e6739eaf1a43aa8e0328400cad2|freeze%20state%20unknown%3B%20claims%20after%20snapshot%20unknown|IRREVERSIBLE-ONLY-SOURCE-REMOVAL|1ade723c8b70f7a86fb70c58fb266d36966313a791efdc44a5c2dc982e74b2b0|74a74ad76251adfc04dc884f41efb81f52bf52ddbf7463559bae14aedefc9920|a87d36ef8d6cbbad2143990221a22ece23818148b16e532245115e017326320f
```

Bytes: 678. SHA-256: `16494c2f51c30149756f5c354236c1f2f653c3d3ffb67a3345a4dc72b84a7850`.

#### V-18 CORRECTION-PROPOSED (Trace B final closeout, seq 683)

Revised from Revision 2 V-14. A torn tail in segment 1 of J after a power loss during the survivor write (§23.2); mirrors A and B are intact. Standalone line with a stated manufactured `prev`.

```text
GJ2|683|2d7a89af3484965012e1431d72e2d0799c801f4c3830ba4c925a1e8a34de8599|CORRECTION-PROPOSED|transition=f6b8c0d2-5a7c-4e9f-a0b1-3c4d5e6f7081|subject=segment-000001:offset-281344:length-361|condition=TORN-TAIL|observed=680,681|preserved_path=journal/000001.gj2|preserved_sha256=3cd618014cc905fa4aa6a1fd7a63fd2eae0a5e48fe5399c1c08bc0c70ee416da|recovery_record=676|finality=679|interpretation=NOT-A-COMMITTED-RECORD|evidence=680,681|result_state=CONTINUE|c=e060ca6a0f3dfbfdec702abf5949a712a34958e438c9672bfe78bcf1a03363da
```

Bytes: 519. SHA-256: `e7e9f55e842d0521db3f9283b1d63019d5f1e442e7e954f49c53f9f5e21790f2`.

#### V-19 UTF-8 path encoding (custody manifest `member` line)

**Preserved byte-identical from Revision 2 V-20** (122 bytes, same SHA-256). The `member` grammar is unchanged.

```text
member=D-8-identity/a1|logs/M%C3%BCller%20notes.txt|1204|fae962e52801622880447d2eb9b5c16ba9813bee6a1b84c76cb84fffe330831c
```

Bytes: 122. SHA-256: `e4a9fe11814a205b0aec292114aea7208f8896f90a6d3405c7cea7224f70e4e5`.

### 19.3 Negative vectors

Each negative vector is a single mutation of the named positive vector. The *required refusal* column gives the scratch
validator's result string, which illustrates the refusal class; the implementation's wording is not prescribed.

| ID | From | Mutation | Required refusal (validator result) | Bytes | SHA-256 |
|---|---|---|---|---:|---|
| NV-01 | V-02 | `schedule` line removed | `missing required key schedule for provision` | 976 | `8cc77e73d10b06bac2114d64bd21cbf351669f9cb71272ab8306fa4316df1304` |
| NV-02 | V-02 | `schedule=none` instead of `none-provision` | `none not permitted for schedule` | 990 | `090252e1380cd7bf66ac151d0321f9439fef80d4dc407506b91917ba83c63c0b` |
| NV-03 | V-02 | `schedule=` a SHA-256 at `stage=provision` | `provision requires schedule=none-provision` | 1050 | `0ef84ab75f031e832e0cdc3f1518c2814d9f5598ac2f25ce62c95134288df2c1` |
| NV-04 | V-03 | `closures=none` inserted after `schedule` | `forbidden key closures for record` | 1201 | `94331ed4dba304d800895d32a8b0287ca362e164d83040b38e6a3e48c7d1b8ab` |
| NV-05 | V-01 | `operation=history-open` changed to `provision` (genesis pin kept) | `missing required key scope for provision` | 816 | `370fc4195094ca5a1fe8281c6861460063df939f0fdde6f280359a8f75ac2026` |
| NV-06 | V-02 | `operation=history-open` with a seq pin (scope present) | `forbidden key scope for history-open` | 1003 | `4ac7b1f604880e1134c9f3bddb32f6d6ddd195e1f68dd448d4cc6672535ba1b8` |
| NV-07 | V-03 | `stage=provision` with `operation=record` | `wrong stage for operation` | 1190 | `d79f4f3a1d5dab42cb4b5eb6cbbd36ee974d63b17df1a620770194363410fe98` |
| NV-08 | V-03 | `operation=cleanup` without `plan` | `missing required key plan for cleanup` | 1188 | `5f3afff82f881cb595239d7e12ed57cf71a72715b716031b6084ade2d19a5242` |
| NV-09 | V-03 | generation 4 presented when the journal high-water is 4 | `generation not strictly increasing` | 1187 | `5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f` |
| NV-10 | V-03 | pin one record behind the head (stale) | `stale or wrong pin` | 1187 | `5af1dca3491699dd6651a9d2eb215a385fcafd3a487a29b0479fbd4a786b966f` |
| NV-11 | V-03 | `receipt` digest of another guest's receipt | Syntactically valid; refused by a join (see note) | 1187 | `6225dce8712e3de80f0852826c1be3aed68ad3cd3695eae6089066624de2b357` |
| NV-12 | V-03 | `guest=gasgb-windows` in the S1 record | Syntactically valid; refused by a join (see note) | 1189 | `a347d32c1da948d2540d43207c4aa756fe0a14525e472d08870860fec5ce4941` |
| NV-13 | V-02 | `guest=gasgb-linux` duplicated | `duplicate key` | 1018 | `0bca44748006a1bddf613244417993fab2462eeca0ab43b12a0c569622e676ed` |
| NV-14 | V-01 | `record_format=3` | `unsupported version` | 819 | `5332bf84a9ad2a96381429962a176a1aa9f0cd74311ded727b9d8eeca62d0a83` |
| NV-15 | V-01 | trailing empty line | `framing` | 820 | `0e3b8c9791a755d180e0c84986f9bfa2daa65be22a16ea6eea85c821319181df` |
| NV-16 | V-01 | CR LF line ends | `forbidden byte CR` | 833 | `8cc3399317feabe9a203d5ec95976986264591e841d789d1e2677cb7474b5264` |
| NV-17 | V-01 | `stage` and `generation` swapped | `reordered keys` | 819 | `768938ecf9dea91fe356ec62b282ae38963f93b9d9834c969abee74b5bba43cd` |
| NV-18 | V-03 | `vm` in uppercase | `noncanonical identifier vm` | 1187 | `d0c26099bf18002eebe2c044e538434aaabfe1a01d705285d1f6c8b832ec22a0` |
| NV-19 | V-03 | `plan=none` added (forbidden for record) | `forbidden key plan for record` | 1197 | `a4262b9f16803721e1ed35fe69824b7ea0dda8c47a2e64ce56b67b73422a1da7` |
| NV-20 | V-05 | `recovers=none` and `adopts_correction=none` | `reconcile names nothing` | 1217 | `2984b883ff282557ebb56ae12b766e45108522143909a0aea8d2b7f39712c3d3` |
| NV-21 | V-03 | `operations=record,export` (Revision 2 plural key) | `unknown key operations` | 1195 | `7fae47083ff3821be4b3bbdc9cdf9250a25eeae035f9098b4a1f981b244cdfdf` |
| NV-22 | V-01 | `prior=` empty | `empty value` | 815 | `0f80f4902e6b58545d7024731753ccd3f6760aec1be4129438594dcae82417a8` |

**Notes on the negative vectors:**
- **NV-09 and NV-10 have the same bytes as V-03.** They are refused only in context: NV-09 when the journal's
  highest generation is already 4; NV-10 when the acknowledged head has moved past seq 89.
- **NV-11 and NV-12 are syntactically valid** and are refused by joins:
  - NV-11 (substituted receipt): host C2 (receipt ≠ the scope's enrolment copy); guest G4 (digest of the medium's
    receipt ≠ the record's `receipt`, or the machine/SMBIOS mismatch);
  - NV-12 (wrong guest): host C2 (the scope's SCOPE-OPENED names `gasgb-linux`); guest G3/G4.
- Every refusal occurs before any journal write: the authority checks run before TRANSITION-OPEN.

---

## 20. Transition table and invariants (CR-07, CR-12) [PROP]

### 20.1 Transitions

Each row is one transition under one authority (§16.2). Diagrams (§21) and traces (§22–§24) are derived from this
table. **Common to every row:**

| Column | Common rule |
|---|---|
| Required authority | One owner-approved R1 record, with exactly the row's `operation`, pinned at the exact current head, at the next generation; owner channel `match` (§16.2, §18.1) |
| Required ownership | E1 then E0 held by the executor (§9.2). Effect-host verbs run only in the transition's effect host, which holds E1 for life. `reconcile` runs an observe-only effect host. |
| Applicable deadline | M_adm at TRANSITION-OPEN (§10.8); D_ctrl per slot at the gate (§10.3); guest `admit_by` and per-sub-effect deadlines (§12.6) |
| Authoritative records | TRANSITION-OPEN; OWNER; OBSERVATION; INTENT, INITIATED, SETTLED / ABANDONED / OUTSTANDING per slot; TRANSITION-CLOSED or TRANSITION-STOPPED; plus the distinctive records below. All are acknowledged on J, A and B (§8.4). |
| Permitted effects | Exactly the A slots (§11.3), each through C1–C10 (§11.2) |
| Prohibited effects | Every effect not in A; any slot whose INTENT is not acknowledged; any initiation after D_ctrl − g; any effect while degraded or quarantined; any effect while another transition is open or a slot is OUTSTANDING (except `reconcile`); checkpoint, merge, Saved resume or discard, `Restart-VM` |
| Settlement | SETTLED with the expected post-state positively attributed, or NO-EFFECT with finality; otherwise OUTSTANDING (§10.5) |
| Interruption and recovery | The transition stays open. Recovery is a `reconcile` under a fresh pinned authority (§9.7). Its remainder runs under a new ordinary authority with `after=`. |

**Per-operation specifics:**

| Operation | Additional preconditions | Slots (A) | Distinctive records | Additional prohibited | Resulting state | Specific interruption handling |
|---|---|---|---|---|---|---|
| `history-open` | §16.5 false-first-scope checks; A and B identities and the domains declaration observed | Workspace root; `workspace.id` | GENESIS (seq 1, before TRANSITION-OPEN) | Any workspace byte before GENESIS is acknowledged | History open | Genesis recovery (§9.10) |
| `provision` | Predecessor validation (§16.6); installation ISO digest observed = `media` | Nonce directory; define; configure (×3 groups); VHD create ×2; attach ×2; DVD attach | SCOPE-OPENED; IDENTITY ×4 | A VM without the creation tag; a path outside the nonce directory | PROVISIONED | Class-J finality; tag/nonce attribution (§9.6, §9.8); or `retire-provision` |
| `setup` | VM Off; only the installation DVD attached | Start; Off observation (witnessed enrolment happens during the run); DVD detach | — | Any epoch medium; any recording authority | ENROLLED (receipt created off-host) | Off observed with finality; remainder detach |
| `retire-provision` | §9.9 applicability; plan approved | Exactly the plan lines | — | Unattributed or ambiguous resources | Abandoned resources retired | Remainder plan lines |
| `record` (launch) | Previous launch TERMINAL; receipt joins (§13.3) | Per epoch: build, attach, start, stop; then mount, claims, unmount, detach | LAUNCHED; EPOCH-COMMITTED; MEDIUM-BUILT; LAUNCH-TERMINAL | Medium build before EPOCH-COMMITTED is acknowledged; a second possibly active epoch | Launch TERMINAL | U8 → close-launch remainder (§12.4) |
| `record` (close-launch remainder) | `after` = TRANSITION-RESOLVED | Mount, claims, unmount, detach | LAUNCH-TERMINAL | EPOCH-COMMITTED; start | Launch TERMINAL | Again a remainder |
| `export` | §14.4 | Mount; claims; directory; batches; manifest; unmount | EXPORT-SETTLED | Overwrite or delete of an earlier attempt | EXPORTED | Partial attempt retained; next `x<k+1>` |
| `preserve` | Export settled; A and B identities | Copies to A; copies to B; custody verification; receipt and plan documents | DOCUMENT; OBSERVATION `custody` | Overwrite at a destination | PRESERVED (receipt approved off-host) | Partial copies retained; new create-new names |
| `cleanup` | Receipt approved; plan approved; §15.4 per source-removal slot | Exactly the plan lines | OBSERVATION `custody` | Source removal without two verified copies | RETIRED | Remainder after reconcile; degraded → restoration first |
| `close-scope` | RETIRED; every launch TERMINAL; nothing OUTSTANDING | Closure document at J, A, B | SCOPE-CLOSED | — | CLOSED | Remainder |
| `final-preserve` | Every scope CLOSED and VERIFIED (`closures`) | History verification; inputs; final receipt; final plan | DOCUMENT ×4 | Any retirement | FC2 | Remainder; COPY-RESTORED if a copy is missing |
| `final-closeout` | Final receipt approved; plan approved | Plan lines; survivor at A; survivor at B | FINAL-SETTLED; DOCUMENT; HISTORY-SEALED | Any record after HISTORY-SEALED; retirement of J, A or B content | FC6 SEALED | §17.4 at every boundary |
| `reconcile` | `recovers` or `adopts_correction` | Observe only | FINALITY; RECONCILED; TRANSITION-RESOLVED; CORRECTION-*; MIRROR-STATE | Every mutation | Classification only | A later `reconcile` lists it in `recovers` |
| `reconcile` (restoration, §8.6) | Owner-approved `custody` naming B′ | Copy the history and documents to B′ (the only reconcile mutation: create-new at a new destination) | MIRROR-STATE `restored` | Any workspace, VM or source effect | Protection restored | Partial B′ copies retained; repeat |

The restoration row is the only reconcile shape that creates anything, and what it creates is copies at a new
destination. It never touches the workspace or VMs.

### 20.2 Governing invariants I-1 to I-8 (preserved, re-mapped)

| Invariant | Revision 3 enforcement | Section |
|---|---|---|
| I-1 Stage and lifecycle authority | R1 conditional grammar; one operation per authority; guest G3/G8 | §18.1, §12.5 |
| I-2 Confinement | A slots; INTENT targets; effect-host H3; guest G4/G8 | §10.1, §9.3, §12.5 |
| I-3 Immutable execution identity | A recomputed field by field at C2; derived fields bound before use | §10.1 |
| I-4 Completeness | LAUNCHED; claims observation after the last Off; custody manifest; closure | §12.3, §14 |
| I-5 Preservation before deletion | **Strengthened:** dual custody at A and B, verified, at every source-removal gate | §15.4 |
| I-6 Adjacent resource and authority commitment | **Strengthened:** single D_ctrl carried to the initiator; round-trip gate | §10.3, §9.3 |
| I-7 Installer and preparation prerequisites | Unchanged components | §32 |
| I-8 Interruption and recovery | Fresh reconcile authority; finality per class; no mutation during recovery | §9.6, §9.7 |

### 20.3 Derived invariants (Revision 2 DI-1 to DI-19, reassessed)

| ID | Revision 3 statement | Disposition |
|---|---|---|
| DI-1 One authority per fact | Each fact has one record in J; mirrors are copies, not authorities; projections are disposable | Retained; snapshots removed |
| DI-2 Activation and claim before evidence | No guest write of any kind precedes G1–G9 (claim) under an epoch whose EPOCH-COMMITTED is acknowledged and verifiable from the medium | **Revised** (one medium; commitment boundary) |
| DI-3 Guest-verifiable enrolment association | Unchanged | Retained |
| DI-4 Canonical A continuity | Unchanged, with TPLAN inside A | Retained |
| DI-5 Exact effect population | A slots only; plan lines exactly for destructive transitions | Retained (PLAN-CONFIRMED consolidated) |
| DI-6 Closed-scope succession | Unchanged | Retained |
| DI-7 Distinct completeness concepts | C1–C9 (§14.1) | Retained, extended (C8 dual custody) |
| DI-8 No implicit destructive authority | Unchanged | Retained |
| DI-9 No automatic retry of ambiguous effects | Unchanged | Retained |
| DI-10 Single live executor and no recovery while an effect host lives | E1-before-E0 ordering; the effect host holds E1 for life (§9.2) | **Revised** |
| DI-11 Positive attribution | Unchanged; adequacy conditional on E-9 | Retained |
| DI-12 Additive history | No byte of J or a mirror is edited, truncated or deleted, ever; the history is sealed, not handed off | **Revised** (no handoff) |
| DI-13 Owner-pinned completeness | Pin = exact current head; one authority per transition | **Revised** (P1–P7) |
| DI-14 Genesis before workspace | Unchanged, plus A and B prior-history check | Retained |
| DI-15 Deadline-bounded initiation | No initiation after D_ctrl − g as measured by the initiator; late initiation detected and stops the transition | **Revised** |
| DI-16 Bounded freshness | Host per §10.7; guest phases admitted only before `admit_by`; skew shortens | **Revised** |
| DI-17 Dual continuing custody | Every source removal requires both A and B verified (≤ W_cust) and present (≤ W_tgt) | **Revised** |
| DI-18 Verification inputs replaced first | Final inputs in `docs/` at J, A and B before any final retirement slot | Retained (simplified) |
| DI-19 Finality before classification | Per class (§9.6); class J requires a job terminal, `returned-completed` or E-3-qualified VMMS restart | **Revised** |
| DI-20 Acknowledgement before dependence (**new**) | No effect, guest release or later record depends on a record not acknowledged on all copies (or the degraded set) | New (§8.4) |
| DI-21 Possibly active from commitment (**new**) | The host treats epoch e as possibly active from EPOCH-COMMITTED(e) until LAUNCH-TERMINAL, regardless of attachment | New (§12.1) |
| DI-22 Single authoritative history (**new**) | J is the only writable history from GENESIS to HISTORY-SEALED; there is no transfer | New (§8.1) |

Derived invariants: 22. Nine are revised, three are new, and ten are retained.

---

## 21. Diagrams (CR-12 §20) [PROP]

### 21.1 Components and authorities

```mermaid
flowchart LR
  OWN[Owner device<br/>register, receipts,<br/>history-report check] -- channel value --> GH[(gh owner channel)]
  GH -- read-only query --> EX[Executor<br/>Java; holds E0]
  EX -- EH1 stdin/stdout --> EH[Effect host<br/>PowerShell; holds E1]
  EH -- WMI / cmdlets --> VMMS[Hyper-V VMMS]
  EX -- in-process file I/O --> WS[(Workspace F:)]
  EX -- append + flush --> J[(J: %ProgramData%<br/>history)]
  EX -- mirror --> DA[(Destination A)]
  EX -- mirror --> DB[(Destination B)]
  VMMS --> VM[Guest VM]
  VM -- reads --> MED[Epoch medium GASPV]
  VM -- guard G1..G9 --> EV[(Evidence volume)]
```

### 21.2 Lock ranges and the initiation gate

```mermaid
sequenceDiagram
  participant X as Executor (E0)
  participant H as Effect host (E1)
  participant V as VMMS
  X->>X: tryLock E1, tryLock E0, verify lock id
  X->>H: spawn; release E1
  H->>H: lock E1 (≤ 2 s)
  X->>H: hello k
  X->>X: INTENT acknowledged (J, A, B)
  X->>H: effect slot, intent_seq, intent_c
  H->>H: H2 intent durable, H3 match, H4 observe
  H->>X: gate (h1)
  X->>X: C7 re-check; r = D_ctrl − now
  X->>H: go budget_ms=r
  H->>H: H6 tryLock E0 fails (parent alive); H7 now − h1 ≤ r − g
  H->>V: invoke (one call)
  H->>X: initiated gate_ms return_ms job late
  X->>X: INITIATED acknowledged
  H->>X: job …, post
  X->>X: SETTLED acknowledged
```

### 21.3 Launch and epoch states

```mermaid
stateDiagram-v2
  [*] --> U0: LAUNCHED
  U0 --> U1: EPOCH-COMMITTED(e)<br/>possibly active from here
  U1 --> U2: MEDIUM-BUILT
  U2 --> U3: attach INTENT
  U3 --> U4: attach SETTLED
  U4 --> U5: start SETTLED
  U5 --> U6: Off with finality
  U6 --> U1: next epoch (Off, window done or E-claim seen)
  U6 --> U7: LAUNCH-TERMINAL
  U0 --> U8: interruption
  U1 --> U8
  U3 --> U8
  U5 --> U8
  U8 --> U7: reconcile + close-launch remainder
  U5 --> U9: unauthorized change / rollback / Saved
  U9 --> U7: owner plan
  U7 --> U10: ISO retired
```

### 21.4 Acknowledgement

```mermaid
flowchart LR
  E[encode line] --> W1{lengths = cached?}
  W1 -- no --> STOP[stop; recovery only]
  W1 -- yes --> J[write J, force, read back]
  J --> A[write A, force, read back]
  A --> B[write B, force, read back]
  B --> ACK[acknowledged:<br/>dependants may start]
  J -- fail --> STOP
  A -- fail --> STOP
  B -- fail --> STOP
```

### 21.5 Source-removal gate

```mermaid
flowchart TD
  S[source-removal slot] --> P{A and B present,<br/>identity ≤ 30 s}
  P -- no --> R[refuse; stop]
  P -- yes --> C{every member of S verified<br/>at A and B ≤ 900 s}
  C -- no --> R
  C -- yes --> Q{receipt lists S with both digests;<br/>plan line in authority}
  Q -- no --> R
  Q -- yes --> O{fresh owner read ≤ 120 s}
  O -- no --> R
  O -- yes --> G[C7 gate; initiate]
```

### 21.6 Scope and history lifecycle

```mermaid
stateDiagram-v2
  [*] --> HistoryOpen: GENESIS
  HistoryOpen --> Opened: SCOPE-OPENED
  Opened --> Provisioned
  Provisioned --> Enrolled
  Provisioned --> Retired: retire-provision
  Enrolled --> Recording
  Recording --> Exported
  Exported --> Preserved
  Preserved --> Retired: cleanup
  Retired --> Closed: SCOPE-CLOSED
  Closed --> Verified: owner names closure
  Verified --> Opened: successor scope
  Verified --> FC1: final-preserve
  FC1 --> FC2
  FC2 --> FC3: final-closeout
  FC3 --> FC4: FINAL-SETTLED
  FC4 --> FC5: survivor at A and B
  FC5 --> FC6: HISTORY-SEALED
  FC6 --> [*]
```

### 21.7 Recovery

```mermaid
flowchart TD
  I[interruption] --> L{E1 acquirable?}
  L -- no --> WAIT[refuse; effect host still live]
  L -- yes --> E0{E0 acquirable?}
  E0 -- no --> WAIT2[refuse; executor live]
  E0 -- yes --> CMP[compare J, A, B<br/>torn / divergent?]
  CMP --> F[FINALITY per slot]
  F -- pending --> STP[TRANSITION-STOPPED finality-pending]
  F -- established --> O[OBSERVATION]
  O --> RC[RECONCILED]
  RC --> RES[TRANSITION-RESOLVED remainder]
  CMP -- torn/divergent --> CP[CORRECTION-PROPOSED]
  CP --> AD[owner adoption: reconcile authority]
  RES --> REM[remainder: ordinary authority with after=]
```

Diagrams: 7 (Revision 2: 12). The two delegate diagrams, the two-media diagram, the handoff diagram and the snapshot
diagram are removed together with the mechanisms they depicted.

---

## 22. Trace A: complete cold Linux-to-Windows lifecycle (CR-08) [PROP; manufactured; nothing executed]

### 22.1 Composition

Trace A runs from genesis to sealed history: two closed scopes and no interruption. Every row is one transition under
one owner authority. Each pin is the previous row's last seq, which the generator script verified (§19.1). Owner reads
are the executor's automatic channel reads (open, designated and idle refresh) and are not owner actions (§16.4).

| Row | Operation | Gen | Scope | Pin (`history_head` seq) | Seqs | Records | Owner reads | Principal records | Vector |
|---|---|---:|---|---|---|---:|---:|---|---|
| A01 | `history-open` | 1 | — | `genesis` | 1–12 | 12 | 1 | GENESIS (1); TRANSITION-OPEN (2) | V-01, V-07 |
| A02 | `provision` | 2 | S1-gasgb-linux | 12 | 13–69 | 57 | 10 | SCOPE-OPENED; IDENTITY ×4 | V-02 |
| A03 | `setup` | 3 | S1 | 69 | 70–89 | 20 | 9 | Start; Off; DVD detach (enrolment witnessed during the run) | — |
| A04 | `record` | 4 | S1 | 89 | 90–138 | 49 | 13 | LAUNCHED 92; EPOCH-COMMITTED 94; MEDIUM-BUILT 99; LAUNCH-TERMINAL 136 | V-03, V-06, V-08 to V-11 |
| A05 | `export` | 5 | S1 | 138 | 139–174 | 36 | 3 | EXPORT-SETTLED `x1` | — |
| A06 | `preserve` | 6 | S1 | 174 | 175–220 | 46 | 2 | Copies to A and to B; custody; receipt and plan DOCUMENTs | — |
| (owner) | Receipt approval S1 | — | — | — | — | — | — | Retention channel | — |
| A07 | `cleanup` | 7 | S1 | 220 | 221–304 | 84 | 12 | OBSERVATION `custody` per source removal (233 for the evidence disk) | V-12 |
| A08 | `close-scope` | 8 | S1 | 304 | 305–314 | 10 | 2 | SCOPE-CLOSED 313 | V-13 |
| (owner) | Closure verification S1 (named in A09 `closures`) | — | — | — | — | — | — | — | — |
| A09 | `provision` | 9 | S2-gasgb-windows | 314 | 315–371 | 57 | 10 | Predecessor validation; SCOPE-OPENED | V-04 |
| A10 | `setup` | 10 | S2 | 371 | 372–397 | 26 | 15 | Longer Windows setup run (idle refreshes) | — |
| A11 | `record` | 11 | S2 | 397 | 398–446 | 49 | 13 | Launch | — |
| A12 | `export` | 12 | S2 | 446 | 447–482 | 36 | 3 | EXPORT-SETTLED | — |
| A13 | `preserve` | 13 | S2 | 482 | 483–528 | 46 | 2 | A and B copies; receipt | — |
| (owner) | Receipt approval S2 | — | — | — | — | — | — | — | — |
| A14 | `cleanup` | 14 | S2 | 528 | 529–612 | 84 | 12 | Custody per source removal | — |
| A15 | `close-scope` | 15 | S2 | 612 | 613–622 | 10 | 2 | SCOPE-CLOSED | — |
| (owner) | Closure verification S2 (named in A16 `closures`) | — | — | — | — | — | — | — | — |
| A16 | `final-preserve` | 16 | final | 622 | 623–642 | 20 | 2 | OBSERVATION `history`; inputs; final receipt; final plan | — |
| (owner) | Final receipt approval | — | — | — | — | — | — | — | — |
| A17 | `final-closeout` | 17 | final | 642 | 643–683 | 41 | 4 | FINAL-SETTLED 673; survivor at A and B; HISTORY-SEALED 683 | V-14 to V-16 |
| (owner) | Final acknowledgement (register entry) | — | — | — | — | — | — | — | — |

**Totals:** 683 records; 17 generations; 115 automatic owner-channel reads; 25 mandatory owner actions (§16.4).

**How exact the record counts are.**
- **A01, A04 and A17** are itemized exactly below.
- **The other rows** are illustrative allowances built from the same components: TRANSITION-OPEN; OWNER; per slot,
  OBSERVATION, INTENT, INITIATED and SETTLED; designated and idle OWNER refreshes; the transition-specific records;
  TRANSITION-CLOSED. Their exact counts depend on observation and refresh timing, and on the member population of the
  exports.
- **What the trace demonstrates does not depend on those counts:** pin = previous last seq; strictly increasing
  generation; one operation per authority; no generation reused.

### 22.1a Per-transition walk against the transition table (§20.1)

Each row satisfies the common rules of §20.1 and the per-operation row of its operation. Fields given once in §20.1 are
not repeated:
- **Ownership:** E1 + E0, plus an effect host for J/H slots.
- **Initiation:** C7/H7 gate, then INITIATED.
- **Settlement:** SETTLED per slot.
- **Interruption:** the transition stays open, and recovery is a `reconcile` under a fresh pin.

**Stages:**
- A01–A03 and A09–A10 are `provision`;
- A04–A08 and A11–A15 are `record`;
- A16–A17 are `closeout`.

**Controlling deadline of every slot:** D_ctrl (§10.3) under that row's `valid_until` and `freshness`
`P2|600|120|30|30|900|1800|60|2|2`.

The "Record identities" column names the identities the authority and its A bind (§18.1, §18.2).

| Row | Source state | Record identities | Required observations | Effect population (A slots) | Designated (W_des) slots | Resulting head | Resulting state | Recovery disposition |
|---|---|---|---|---|---|---:|---|---|
| A01 | No history; workspace root absent | V-01; `custody` (A, B, domains); `exec`; `limits` | Inventory: J absent, A/B roots, workspace | Root dir; `workspace.id` | — | 12 | History open | Genesis recovery (§9.10) |
| A02 | History open, no scope | V-02 (`guest`, `media`, `closures=none`) | Installation ISO digest; target per slot; resources per storage-increasing slot | Nonce dir; define; configure ×3; VHD create ×2; attach ×2; DVD attach | All VM-class slots | 69 | S1 PROVISIONED | Class-J finality; tag/nonce attribution; or `retire-provision` |
| A03 | S1 PROVISIONED | Record gen 3 (`vm`, `bios`, `media`) | VM Off; installation DVD only | Start; Off observation; DVD detach | Start, detach | 89 | S1 ENROLLED; Linux receipt created off-host | Off observed; remainder detach |
| A04 | S1 ENROLLED; receipt verified by the owner | V-03 (`vm`, `bios`, `machine`, `receipt`, `schedule`); V-06 A | Target per slot; VM Off; ISO re-hash before attach; claims after the last Off | Build; attach; start; stop; mount; claims; unmount; detach (V-06) | Attach, start, stop, mount, unmount, detach; EPOCH-COMMITTED | 138 | Launch 1 TERMINAL | U8 → close-launch remainder (Trace B1) |
| A05 | Launch TERMINAL | Record gen 5 (same identities) | VM Off, not Saved; resources per batch | Mount; claims; dir; batches; manifest; unmount | Mount, unmount | 174 | S1 EXPORTED (`x1`) | Partial attempt retained; `x2` |
| A06 | EXPORTED | Record gen 6 | Destination identities of A and B | Copies to A; copies to B; custody verification; receipt and plan documents | — | 220 | S1 PRESERVED; receipt approved off-host | Partial copies retained |
| A07 | PRESERVED; receipt and plan approved | Record gen 7 (`plan`) | Custody (both destinations) ≤ 900 s; presence ≤ 30 s; targets | Exactly the plan lines (unregister, disks, ISO, export members, directories, projection) | Unregister and every source removal | 304 | S1 RETIRED | Remainder; degraded → restoration (Trace C) |
| A08 | RETIRED | Record gen 8 | Closure inputs at A and B | Closure document | SCOPE-CLOSED | 314 | S1 CLOSED; verified by the owner off-host | Remainder |
| A09 | S1 CLOSED and VERIFIED | V-04 (`closures` = S1) | Predecessor resources absent; closure documents at A and B | As A02 | As A02 | 371 | S2 PROVISIONED | As A02 |
| A10 | S2 PROVISIONED | Record gen 10 | As A03 | As A03 | As A03 | 397 | S2 ENROLLED; Windows receipt off-host | As A03 |
| A11 | S2 ENROLLED | Record gen 11 (S2 identities) | As A04 | As A04 | As A04 | 446 | Launch TERMINAL | As A04 |
| A12–A15 | As A05–A08 for S2 | Gens 12–15 | As A05–A08 | As A05–A08 | As A05–A08 | 482, 528, 612, 622 | S2 EXPORTED → PRESERVED → RETIRED → CLOSED and VERIFIED | As A05–A08 |
| A16 | Both scopes VERIFIED | Gen 16 (`closures` = S1, S2) | OBSERVATION `history` (J = A = B) | History verification; inputs to `docs/`; final receipt; final plan | — | 642 | FC2; final receipt approved off-host | §17.4 |
| A17 | FC2; final receipt and plan approved | Gen 17 (`plan`, `final_receipt`) | Inventory; custody of the final inputs; targets | Plan lines; survivor at A; survivor at B | `workspace.id`; FINAL-SETTLED; survivors; seal | 683 | FC6 SEALED; then FC7 owner acknowledgement | §17.4; Trace B2 |

**Walk result.** Every transition proceeds under the corrected rules, and **no transition is blocked**. The earliest
transitions that could block are A04 and A11 (if E-8 fails) and any class-J interruption (if E-3 fails). Neither is
part of the uninterrupted Trace A (§30.3).

### 22.2 A01 itemized (seq 1–12)

| Seq | Record | Note |
|---:|---|---|
| 1 | GENESIS | V-07; `record` = SHA-256(V-01); binds the lock, mirrors A and B, and domains |
| 2 | TRANSITION-OPEN `history-open` gen 1 | Exception to P2 for genesis only: the pin is `genesis` and TRANSITION-OPEN follows GENESIS |
| 3 | OWNER n=1 `match` | The read was taken before GENESIS was written; journaled here |
| 4 | OBSERVATION `inventory` | J for the history absent before genesis; A and B roots hold no history (`prior=none`); the workspace root is absent |
| 5 | OBSERVATION `target` slot 1 | — |
| 6–8 | INTENT, INITIATED, SETTLED slot 1 | Workspace root directory create (P) |
| 9–11 | INTENT, INITIATED, SETTLED slot 2 | `workspace.id` create-new (P) |
| 12 | TRANSITION-CLOSED | — |

### 22.3 A04 itemized (seq 90–138): the launch

Seq 90 to 104 are V-08 exactly. They run from TRANSITION-OPEN through OWNER, LAUNCHED, OWNER and EPOCH-COMMITTED,
then the medium build (OBSERVATION, INTENT, INITIATED, SETTLED, MEDIUM-BUILT), then the attach (OWNER, OBSERVATION,
INTENT 102, INITIATED 103, SETTLED 104).

| Seq | Record | Note |
|---:|---|---|
| 105–109 | OWNER, OBSERVATION, INTENT, INITIATED, SETTLED slot 3 | VM start (J, designated; V: Off, exactly the epoch medium) |
| 110–114 | OWNER ×5 | Idle refresh every 300 s during the guest run |
| 115–119 | OWNER, OBSERVATION, INTENT, INITIATED, SETTLED slot 4 | Graceful stop to Off (J). The executor then waits until `not_after` (10:31:06) has passed, which is a delay and not an effect. |
| 120–124 | OWNER, OBSERVATION, INTENT, INITIATED, SETTLED slot 5 | Read-only mount (H) |
| 125 | OBSERVATION `claims` | Claims after the last Off: E-claim, the P-claims and OUTCOMEs of D-8-identity/a1 and D-8-linux-exclusion/a1 |
| 126–130 | OWNER, OBSERVATION, INTENT, INITIATED, SETTLED slot 6 | Unmount (H) |
| 131–135 | OWNER, OBSERVATION, INTENT, INITIATED, SETTLED slot 7 | Epoch medium detach (J) |
| 136 | LAUNCH-TERMINAL `state=TERMINAL` | All five terminal conditions hold (§12.3) |
| 137 | OBSERVATION `inventory` | — |
| 138 | TRANSITION-CLOSED | — |

The 13 owner reads are 91, 93, 100, 105, 110–114, 115, 120, 126 and 131.

### 22.4 A17 itemized (seq 643–683): final closeout

| Seq | Record | Note |
|---:|---|---|
| 643 | TRANSITION-OPEN `final-closeout` gen 17 | Pin 642 |
| 644 | OWNER n=1 | — |
| 645 | OBSERVATION `inventory` | Final population equals the final plan |
| 646–660 | Slots 1–5: INTENT, INITIATED, SETTLED each | Installation ISOs ×2, projection, two empty directories (P; not source removals) |
| 661 | OWNER n=2 | Designated: source removal of `workspace.id` |
| 662 | OBSERVATION `custody` | The preserved `workspace.id` bytes and final inputs verified at A and B |
| 663 | OBSERVATION `target` slot 6 | — |
| 664–666 | INTENT, INITIATED, SETTLED slot 6 | `workspace.id` delete (§17.3 conditions hold) |
| 667 | OBSERVATION `target` slot 7 | — |
| 668–670 | INTENT, INITIATED, SETTLED slot 7 | Workspace root delete (empty) |
| 671 | OBSERVATION `inventory` | The plan's `expect` holds |
| 672 | OWNER n=3 | Designated: covers FINAL-SETTLED and both survivor slots (each within W_des = 120 s of this read) |
| 673 | FINAL-SETTLED | V-14 (`slots=7`) |
| 674–676 | INTENT, INITIATED, SETTLED slot 8 | Survivor `FINAL-CLOSEOUT.txt` create-new at A. INTENT `expect` = SHA-256(V-16). |
| 677–679 | INTENT, INITIATED, SETTLED slot 9 | Survivor create-new at B |
| 680 | DOCUMENT `survivor` | `copies=j,a,b` |
| 681 | OWNER n=4 | Designated for the seal |
| 682 | OBSERVATION `history` | J, A and B identical through 681; survivor verified at A and B |
| 683 | HISTORY-SEALED | V-15; the history's last record. The executor exits, and the OS releases E0 and E1. |

### 22.5 What Trace A demonstrates

| Property | Where |
|---|---|
| One authority per transition; exact pins | Every row: pin = the previous row's last seq |
| Strictly increasing generation; no reuse | 1–17 |
| Genesis | A01 (V-01, V-07) |
| Provision bootstrap | A02 is pinned at A01's end (12), not at genesis |
| Setup and enrolment | A03; receipt created off-host; joined in A04 (V-03 `receipt`) |
| Launch, activation and claims | A04 (§22.3) |
| Export and dual preservation | A05, A06 |
| Cleanup and closure with separate pins | A07 pin 220, A08 pin 304 |
| Successor validation | A09: `closures` = S1's closure (V-04); predecessor resources absent |
| Final preservation and sealing | A16, A17 (§22.4) |
| Owner actions | 25, sequential (§16.4) |

---

## 23. Trace B: interruptions, recovery and final closeout under failure (CR-09) [PROP; manufactured]

Trace B branches from Trace A. A branch's records replace Trace A's from the branch point onward, so seq numbers
coincide with Trace A's only before the branch point.

### 23.1 B1: executor killed during the launch, after the attachment was initiated

**Branch point:** after seq 103 (INITIATED, slot 2 attach, `job=none`). The executor process is killed before writing
SETTLED. The VM is Off and the medium is attached; the effect host exits on broken stdout (§9.4).

**Reconcile, generation 5** (V-05: pin `103|<chain>`, `recovers` = A04's TRANSITION-OPEN chain):

| Seq | Record | Note |
|---:|---|---|
| — | Acquisition | E1 free (the effect host has exited), E0 free (the executor is dead). J, A and B are identical through 103. |
| 104 | TRANSITION-OPEN `reconcile` gen 5 | — |
| 105 | OWNER n=1 | — |
| 106 | FINALITY slot 2 `basis=returned-completed` | INITIATED 103 recorded `job=none`, so the call returned completed (§9.6) |
| 107 | OBSERVATION `vm-state` | VM Off; epoch medium attached at SCSI 0:62 with the ISO equal to MEDIUM-BUILT |
| 108 | RECONCILED slot 2 `SETTLED-OK` | — |
| 109 | TRANSITION-RESOLVED | `remainder` = close-launch: mount, claims, unmount, detach, terminal |
| 110 | TRANSITION-CLOSED (reconcile) | A04 is resolved. Epoch 1 stays **possibly active** (committed at 94) until LAUNCH-TERMINAL. |

**Original authority expired.** The interruption is discovered only after Gen 4's `valid_until`
(2027-01-08T18:00:00.000Z) has passed. Generation 5 is its own authority (`valid_until` 2027-01-09T18:00:00.000Z) and
never re-admits Gen 4's A (§9.7).

**Generation 6** is an ordinary `record` authority with `after` = chain 109 (seq 111 onward):
1. Its A contains only close-launch slots. It cannot commit an epoch, because the original s_1 is lost (§12.4).
2. The executor observes the VM Off. It waits until `not_after` (10:31:06) has passed: the medium is attached, and a
   start by anyone else would be an ANOMALY, but the wait closes the window whatever happens.
3. Mount; claims observation (none: the VM never started); unmount; detach; LAUNCH-TERMINAL.
4. The a1 attempts are classified `UNRESOLVED-NOT-CLAIMED`.

**Generation 7** is a new `record` launch: `launch_seq=2` and new attempts a2. G7 refuses any medium of launch 1.

**B1′ safe-refusal sub-branch.** The effect host dies at H8: the WMI call may have been made, but no `initiated` line
was sent. So the journal holds INTENT 102 with no INITIATED and no job id.
- Under reconcile, slot 2 is class J with no INITIATED. FINALITY `basis=pending` (§9.6).
- Then TRANSITION-STOPPED `cause=finality-pending`. A04 stays open, and everything except `reconcile` refuses.
- Finality can come only from a VMMS-restart observation under E-3, which needs a separately authorized restart.
- This is the honest cost of affirmative finality (§30.3).

**B1″ executor killed after EPOCH-COMMITTED (94), before the build settled.**
- Finality for the build slot is class H. A partial ISO is classified by observation (AMBIGUOUS if it is present and
  its digest is unknown).
- The epoch is possibly active, but no medium can carry s_1 unless the build completed. If the build completed and
  the ISO was never attached, no guest can read it.
- The close-launch remainder proceeds as in B1, and the partial or complete ISO is retained, counted and listed as a
  custody member.

### 23.2 B2: interruptions during final closeout

**Final-closeout boundaries.** §17.4 gives the authoritative history and recovery owner at every boundary. Those
boundaries are:
- final preservation (A16 slots);
- final receipt (the owner approval between A16 and A17);
- retirement intent and initiation (A17 slots 1–7);
- interrupted retirement (B2a);
- workspace identity removal (B2a);
- final settlement (FINAL-SETTLED 673);
- survivor creation (B2b);
- lock release (exit after HISTORY-SEALED, §17.5);
- owner acknowledgement (FC7).

**Why the former handoff ambiguity cannot occur.** Revision 2's counterexample A required two candidate authoritative
histories: the workspace journal and a destination continuation. Revision 3 has exactly one writable history (J),
whose acknowledged prefix is also held at A and B. At no boundary is there a second history to select. Recovery
records are appended to the same J and mirrored like every other record.

**B2a: crash during the `workspace.id` delete.** Branch after seq 664 (INTENT slot 6, A17).
- **Reconcile, generation 18** (pin 664):
  - 665 TRANSITION-OPEN;
  - 666 OWNER;
  - 667 FINALITY slot 6 `exited-P` (E0 and E1 acquired);
  - 668 OBSERVATION `target`: the marker is absent → 669 RECONCILED `SETTLED-OK`; if it were present → `NO-EFFECT`;
  - 670 TRANSITION-RESOLVED, with `remainder` = slot 7 (root), FINAL-SETTLED, survivor ×2 and seal;
  - 671 TRANSITION-CLOSED.
- **Generation 19** is `final-closeout` with `after` = chain 670 and the same `plan` and `final_receipt`. Its A
  contains the remainder.
- **No workspace file is needed for any of this:** the history is located from the authority's `history` field, and
  the marker's bytes have been in `docs/` since FC2.

**B2b: power loss tears J during the survivor write.** Branch after seq 674 (INTENT slot 8, survivor at A,
acknowledged). The executor creates the survivor at A, then power fails while INITIATED is being written to J. J
holds 361 torn bytes after 674. Mirrors A and B end at 674, because W3 never ran for 675. The survivor file at A is
complete, as observed in this branch.

| Seq | Record | Note |
|---:|---|---|
| — | Acquisition | After host restart: E1 and E0 free. Comparison finds J = A = B through 674, plus J's torn tail (offset 281,344, length 361). All transitions except `reconcile` refuse. |
| 675 | SEGMENT-OPEN (segment 2, in all three copies) | `torn=j:281344:361:<sha256>`; segment 1 of J is untouched |
| 676 | TRANSITION-OPEN `reconcile` gen 18 (pin 674) | `recovers` = A17's TRANSITION-OPEN chain |
| 677 | OWNER n=1 | — |
| 678 | OBSERVATION `history` | Three-copy comparison; the torn bytes are listed |
| 679 | FINALITY slot 8 `exited-P` | — |
| 680 | OBSERVATION `target` (survivor at A) | Present; SHA-256 = INTENT 674 `expect` |
| 681 | OBSERVATION `target` (survivor at B) | Absent (slot 9 never intended) |
| 682 | RECONCILED slot 8 `SETTLED-OK` | — |
| 683 | CORRECTION-PROPOSED `TORN-TAIL` | V-18: `recovery_record=676`, `finality=679`, `observed=680,681`, `result_state=CONTINUE` |
| 684 | TRANSITION-RESOLVED | `remainder` = survivor at B, DOCUMENT, seal |
| 685 | TRANSITION-CLOSED | — |

**Generation 19 adopts the correction:** a `reconcile` authority with `adopts_correction` = chain 683.
- 686 TRANSITION-OPEN;
- 687 OWNER;
- 688 CORRECTION-ADOPTED;
- 689 TRANSITION-CLOSED.

**Generation 20** is `final-closeout` with `after` = chain 684:
- 690 TRANSITION-OPEN;
- 691 OWNER (designated);
- 692–694 survivor create-new at B. Its bytes are copied from A after verifying SHA-256 = V-16; they were already
  fixed by INTENT 674.
- 695 DOCUMENT `survivor`;
- 696 OWNER;
- 697 OBSERVATION `history`;
- 698 HISTORY-SEALED.

**Exactly one authoritative history at every point.** At each instant it is the acknowledged prefix of J, A and B.
The torn bytes stay preserved in J's segment 1, and are named by SEGMENT-OPEN 675 and by CORRECTION 683.
`FINAL-SETTLED` (673) is unchanged; the survivor's `settled` still names it.

### 23.3 B3: other interruption branches (compact)

| Branch | Point | Recovery | Remainder |
|---|---|---|---|
| IB-1 | A02, during VM define (job id recorded) | FINALITY `job-terminal` once the job is Completed; tag attribution → SETTLED-OK + IDENTITY | Provision remainder |
| IB-2 | A02, define with the job lost | FINALITY pending → STOPPED (§9.6) | Requires E-3 + an authorized VMMS restart |
| IB-3 | A05, copy batch 2 | FINALITY `exited-P`; partial member observed → AMBIGUOUS for the batch; `x1` retained | Export `x2` under a new authority (X_max) |
| IB-4 | A06, copy to B | FINALITY `exited-P`; partial file at B → AMBIGUOUS; never deleted | New create-new name at B (`.r2`); custody recomputed |
| IB-5 | A07, before the evidence-disk delete INTENT | Nothing to classify; TRANSITION-RESOLVED, remainder = the rest of the plan | Cleanup remainder |
| IB-6 | A07, during VM unregister | FINALITY by job; post-state observed | Remainder |
| IB-7 | A08, before SCOPE-CLOSED | TRANSITION-RESOLVED | close-scope remainder |
| IB-8 | Between A15 and A16 | Nothing open | — |
| IB-9 | A16, during the inputs copy to `docs/` | FINALITY `exited-P`; document copies compared; missing copy → CORRECTION `COPY-RESTORED` | final-preserve remainder |
| IB-10 | After HISTORY-SEALED | Nothing | — |

---

## 24. Trace C: custody and retirement under destination failure (CR-10) [PROP; manufactured]

**Starting conditions (manufactured):**

| Item | Value |
|---|---|
| Original evidence population | S1 custody manifest (V-19 shows one `member` line). Attempts D-8-identity/a1 (`COMPLETE`) and D-8-linux-exclusion/a1 (`INTERRUPTED`); export `x1`; epoch ISO `GASPV-1.iso`; enrolment receipt `48c4784f…` |
| Retained copy A and copy B | Every member, created create-new by A06 and read back with matching digests |
| Failure-domain separation | GENESIS `domains` and the authority's `custody`: distinct observed disk serials; owner-attested enclosure, power and location |
| Custody receipt | S1 receipt (`receipt_format=4`) with a `copy` line for both destinations and V-17's `ack`, approved through the retention channel |
| Fresh retirement authority | Gen 7 `cleanup`, pinned at 220, `plan` = the S1 scoped plan |
| Observations | Presence ≤ 30 s and custody ≤ 900 s for each source-removal slot (V-12 at 233) |

**Setting:** A07, cleanup of S1.
- The receipt was approved after A06, which verified every preserved member at both A and B.
- Slot 3 is the evidence-disk delete (a source removal): OBSERVATION `custody` at seq 233 (V-12), OWNER designated,
  INTENT, INITIATED, SETTLED.
- Slot 4 is the epoch ISO delete, and slots 5–9 are local export member deletes. Each is a source removal.

### 24.1 C1: destination B fails after verification, before removal initiation

| Variant | Sequence | Result |
|---|---|---|
| C1a detected | B is unplugged after the custody observation (233) and before slot 3's INTENT | The next journal append (OWNER or INTENT) fails at W3 for mirror B. Nothing is acknowledged, the transition stops (W5), and no removal is initiated. |
| C1b detected by the gate | B fails after INTENT is acknowledged, before C7 | The C7 T term (identity ≤ 30 s) requires a fresh presence observation for source removal; it fails → ABANDONED would need a journal write, which fails at W3 → stop with no initiation. Recovery classifies the slot as not initiated: FINALITY `exited-P` and the target is unchanged → NO-EFFECT. |
| C1c undetected | B fails silently in the instant between C7 and the OS delete call | The delete proceeds. **A still holds every member of S(slot 3) verified** at 233. The next append (INITIATED) fails at W3, and the transition stops. |

**Recovery for all three variants:**
- reconcile → MIRROR-STATE `degraded`, `lost=b`;
- every ordinary transition refuses, as do all further removals and SCOPE-CLOSED;
- a restoration authority names B′ and copies the acknowledged history, the documents and every preserved member from
  A (and J) to B′, verified;
- MIRROR-STATE `restored`;
- the cleanup remainder then runs under a new authority whose `custody` names A and B′.

**What survives in every variant:** J plus mirror A hold the full history, and A holds every preserved member. The
source is gone only in C1c, where it was removed while A's copy was verified.

### 24.2 C2: destination B fails during the removal

The delete of the evidence VHDX (64 GiB, D_max 300 s) is in progress when B fails.
- The delete completes or fails. Either way the INITIATED or SETTLED append fails at W3, and the transition stops.
- Recovery classifies the slot by finality (class P, `exited-P`) and observation: absent → SETTLED-OK; present →
  NO-EFFECT; partial is impossible for a file delete.
- The history is degraded and restored as in C1.
- **Survivors:** A's verified copy of every member, and J + A for the history.

### 24.3 C3: destination B fails immediately after retirement

Slots 3–9 have all settled, and B fails before A08.
- A08 (close-scope) refuses at open: the mirror is degraded and its first append fails.
- Restoration proceeds as in C1, and then A08 runs.
- **Survivors:** A's copies of every preserved member, the receipt (in `docs/` at J and A) and the journal (J and A).

### 24.4 C4: partial multi-member retirement

B fails after slot 3 (evidence disk) settled and before slot 4 (ISO).
- Slot 4 cannot pass: its first append fails.
- **State:** the evidence disk is retired; the ISO and the local export members remain. They are counted in
  `accumulated`, listed in the inventory and still protected.
- **Recovery:** degraded → restoration → a cleanup remainder authority naming slots 4–9.
- The scope cannot close before the remainder completes (RETIRED requires every plan slot SETTLED-OK).

### 24.5 Branch summary (CR-10 fields)

| Field | C1 before removal | C2 during removal | C3 after retirement |
|---|---|---|---|
| Evidence that survives | Source + A (C1a/C1b); A only for removed members (C1c) | A | A |
| Receipts that survive | `docs/` at J and A | Same | Same |
| Authoritative history that survives | J + A (acknowledged prefix) | J + A | J + A |
| May source removal initiate? | No (C1a/C1b: appends fail; the C7 presence check fails). C1c: yes, undetected, and A's verified copy survives | Already initiated | — |
| May an initiated removal be observed to settlement? | — | Yes: by recovery (class P finality, observation) | — |
| Subsequent effects that must refuse | Every ordinary transition until restoration (degraded, §8.6) | Same | Same, including A08 close-scope |
| Must protection be restored? | Yes (B′) | Yes | Yes |
| Fresh authority required | `reconcile` (MIRROR-STATE degraded); restoration authority naming B′; then a cleanup remainder authority | Same | Same; then `close-scope` |
| Final closure status permitted | CLOSED only after restoration and remainder | Same | CLOSED only after restoration |

**Survivability, not detection.** In C1c and C2 the design does not detect the failure before the irreversible effect
completes. The property holds anyway, because A held verified copies of every removed member at the gate.

### 24.6 C5: acknowledgement does not waive custody of other members

S1 has attempt D-8-linux-exclusion/a1 `INTERRUPTED` (unresolved). The receipt carries V-17's `ack` for it, permitting
plan line 3 (the evidence disk).
- At slot 3's C3, the custody observation finds that B's copy of a **preserved** member of D-8-identity/a1 has a
  different digest. B was altered or corrupted after approval.
- **Result:** the slot is refused. The ack names only the unpreserved bytes of the interrupted attempt; it does not
  permit removal while any preserved member on the disk has fewer than two verified copies (§15.5).
- ANOMALY `verification`; MIRROR-STATE `degraded` for B's custody; restoration from A; a new receipt approval for the
  replaced destination.
- The ack is never extended, and the unresolved attempt stays classified as unresolved.

---

## 25. Scenario walkthroughs (CR-12) [PROP; design walkthroughs only, none executed]

### 25.1 The 51 Revision 2 scenarios, reassessed

The disposition codes are:
- **=** retained (the Revision 2 result still holds under the Revision 3 contract);
- **R** revised (the result now follows from a different contract);
- **C→n** consolidated into scenario n.

| # | Scenario | Disp. | Revision 3 result (contract) |
|---|---|---|---|
| 1 | Successful initial provisioning | R | A01 → A02: E1/E0; GENESIS on J + A + B before any workspace byte; SCOPE-OPENED; tagged IDENTITY (§22) |
| 2 | Abandoned provisioning before enrolment | = | `retire-provision`; attributed population; then `close-scope` `abandoned` (§9.9) |
| 3 | Interrupted provisioning after partial creation | R | Class-J finality (job terminal or E-3 VMMS restart), then tag attribution; unattributed resources preserved (§9.6, §9.8) |
| 4 | Authority expiry before commitment | R | D_ctrl term V: refused at TRANSITION-OPEN (M_adm) or at the gate; ABANDONED (§10.3) |
| 5 | Direct recorder invocation without registration | = | G2: no epoch medium → refused, no write (§12.5) |
| 6 | Duplicate or replayed registration | = | LAUNCHED uniqueness (vm, launch_seq); G7/G8 (§12.5) |
| 7 | Interruption after registration, before launch | R | U0: no EPOCH-COMMITTED, so no medium can exist; UNACTIVATED; attempts UNRESOLVED-NOT-ACTIVATED (§12.4) |
| 8 | Interruption during an evidence phase | = | Claim without OUTCOME → INTERRUPTED; `freeze=unknown` (§12.6) |
| 9 | Generation rollover between validation and effect | R | OWNER `replaced` → C7 `refuse` → ABANDONED; bounded by W_obs / W_des (§10.7) |
| 10 | Resource change between admission and effect | R | D_ctrl term R: the observation must be ≤ 30 s old **at the gate**, not at intent (§10.3, §11.4) |
| 11 | Successful complete export | = | EXPORT-SETTLED `bytes=complete`; custody classification separate (§14) |
| 12 | Registered attempt or member missing | = | UNRESOLVED-*; `absent`; retries keep earlier attempts (§14.3) |
| 13 | Failed or incomplete preservation | R | No receipt until A **and** B copies are verified; partial copies kept and named (IB-4) |
| 14 | Retirement of the only source of unresolved evidence | R | Default retain; `ack` binds both destinations; does not waive dual custody of preserved members (§15.5, Trace C5) |
| 15 | Destination change after receipt | R | Identity re-observed ≤ 30 s at each source-removal gate; a changed identity is a destination failure → degraded → restoration (§15.4) |
| 16 | Successful Linux scoped retirement | R | `cleanup` (A07) then `close-scope` (A08) under separate pins (§22) |
| 17 | Windows successor after Linux closure | R | A09 `schedule=none-provision`, `closures` = derived list; validated at TRANSITION-OPEN (§16.6) |
| 18 | Final closeout across both scopes | R | A16 → A17; no handoff; FINAL-SETTLED → survivor at A and B → HISTORY-SEALED (§17) |
| 19 | Checkpoint removal or merge | = | Plan derivation refuses (§15.7) |
| 20 | Interrupted cleanup | R | Fresh `reconcile` → TRANSITION-RESOLVED → remainder with `after` (§9.7; IB-5, IB-6) |
| 21 | Resource absent without attributable evidence | = | MISSING-RESOURCE → stop → reconcile → AMBIGUOUS (§15.6) |
| 22 | Unsupported Saved resume | = | Refused; launch U9; discard deferred (§15.7) |
| 23 | Authority withdrawal during a committed operation | R | Host: no new gate after O (≤ 600 s / 120 s); guest: bounded by `admit_by` (§10.7, §12.6) |
| 24 | Concealment or relabelling of an adverse attempt | = | Entire-population manifest (§14.3) |
| 25 | Stale transition lock after host crash | R | E0 and E1 released by the OS; the open transition forces `reconcile` (§9.2) |
| 26 | Phase in a different launch than its predecessor | = | G8 (§12.5) |
| 27 | Medium for one VM attached to another | R | G3 (record `vm`), G4 (machine, SMBIOS); host ANOMALY for an unplanned attachment (§12.7) |
| 28 | Torn host ledger line | R | Torn tail in one copy; mirrors intact; SEGMENT-OPEN binding; CORRECTION `TORN-TAIL` (§8.7; B2b) |
| 29 | Physical attachment before settlement (IR-01) | R | **Admissible within the window**: the epoch was already possibly active at EPOCH-COMMITTED; the host classifies the attachment and captures claims before terminal (§12.1, B1) |
| 30 | Coherent stale activation | = | G6 `admit_by` passed or G7 claimed; host ANOMALY (§12.7) |
| 31 | Concurrent recorder admission | = | G1 (§12.5) |
| 32 | Live task during recovery | R | Class J: job not terminal → FINALITY pending → STOPPED; an orphaned effect host holds E1, so recovery cannot even start (§9.2, §9.6) |
| 33 | Two recovery contenders | R | E1/E0 ordering: one wins, the other refuses with no write (§9.2) |
| 34 | Expired original authority | = | Fresh reconcile authority (§9.7) |
| 35 | Long non-VM deletion tail | R | Every slot under D_ctrl; source removals designated (§10.7) |
| 36 | Authority rollover after intent | R | C7 `refuse`; ABANDONED; no `go` (§9.3) |
| 37 | Resource pressure after observation | = | Quiescence boundary; NO-EFFECT or OUTSTANDING; never silent (§11.4) |
| 38 | Missing predecessor | = | Derived list ≠ `closures` → refuse (§16.5) |
| 39 | Forked successor | R | Copies diverge, or the pin matches one branch only → QUARANTINE (§16.5) |
| 40 | Abandoned intervening provision | = | Must close `abandoned` first (§16.5) |
| 41 | False first scope | R | J, A and B prior-history checks; `workspace.id` refusal (§16.5) |
| 42 | Final closeout after record retirement | R | The journal is never in a plan; J is not in the workspace (§15.6) |
| 43 | Custody loss after initial verification | R | Detected → refuse; undetected → the other destination survives (§15.3, Trace C1) |
| 44 | Unrelated lookalike provision resource | = | UNATTRIBUTED; preserved (§9.8) |
| 45 | Delayed asynchronous effect | R | Class-J finality prevents early classification (§9.6) |
| 46 | Complete unacknowledged journal record | R | Committed but unacknowledged: classified as possibly initiated; authorizes nothing (§8.5) |
| 47 | Lost committed prefix | R | Copy condition: COPY-RESTORED from an identical copy (§8.7) |
| 48 | Partial mirror | R | Mirror write failure → nothing acknowledged → stop → degraded/restoration (§8.6) |
| 49 | Torn journal with an outstanding task | R | Torn tail bound; class-J finality required before classification (§8.7, §9.6) |
| 50 | Wrong guest enrolment receipt | = | Host C2; G4 (NV-11) |
| 51 | Accumulated launch media and incomplete exports | R | Counted; L_max / X_max / E_max refuse before C5 (§11.4, §27.4) |

### 25.2 Assignment 6 counterexamples and new compositions

| # | Scenario (finding) | Sequence | Revision 3 result |
|---|---|---|---|
| 52 | Second-stage attach-then-die (SD-IR-01) | §5.1 | No second stage exists. The epoch is possibly active from EPOCH-COMMITTED; the attachment is classified by recovery; claims are captured at terminal (§12.1, B1) |
| 53 | Parent dies after the delegate's check (SD-IR-02) | §5.2 | The effect host's H6 probe of E0 at the gate; recovery is excluded by E1 while the effect host lives (§9.2, §9.3) |
| 54 | Initiation 45 s after a 30 s observation (SD-IR-03) | §5.3 | Budget 1 s at the gate → refusal (§10.3) |
| 55 | Guest effect after expiry (SD-IR-03) | §5.3 | `admit_by` and per-sub-effect deadline; settlement-only writes after the deadline (§12.6) |
| 56 | Generation reused across transitions (SD-IR-04) | §5.4 | P1–P4: consumed at TRANSITION-OPEN; the next transition needs a new generation at the new head (§16.2) |
| 57 | Destination failure between verification and deletion (SD-IR-05) | §5.5 | The other destination's verified copy survives (Trace C1–C3) |
| 58 | Final handoff interruption and invisible lost tail (SD-IR-06) | §5.6 | No handoff; acknowledgement on three devices; torn J tail recovered from the mirrors (B2b) |
| 59 | Provision `schedule` contradiction (SD-IR-07) | §5.7 | One table: `none-provision` required (NV-01 to NV-03) |
| 60 | Recovery while an orphaned effect host lives | B1 variant | Refused at E1, with no write |
| 61 | Already-running guest with a hot-attached epoch medium | §12.7 | G6 `boot_wall` refusal |
| 62 | Mirror destination fails mid-transition | Trace C1a | No acknowledgement → stop → degraded → restoration |
| 63 | Host system device loss (J lost) | §8.5 | QUARANTINE → `JOURNAL-RESTORED` from A or B |

Scenarios: 63 (51 reassessed: 19 retained, 32 revised, none consolidated away; 12 new).

---

## 26. Discriminating acceptance-test matrix (CR-12) [PROP; not implemented; not executed]

### 26.1 Conventions

The classes M-U, M-I, M-F, C, H, O and P and the absence assertions are retained from Revision 2 §28.1. Changes:

- **Seam rule.** Seams may replace only these external things:
  - Hyper-V and WMI verbs and their observations;
  - IMAPI and mount;
  - free-space and destination-identity observations;
  - destination write failures;
  - the owner-channel response;
  - the clocks;
  - process termination (killing the executor or effect host at a named step);
  - power-loss truncation of a named copy;
  - the guest's identity and time readings.

  The executor, the effect-host protocol, the lock ranges, the guest guard, the writer protocol and every decision run
  in production code.
- **D now means discriminating against Revision 2.** The same row run against the Revision 2 contract would **fail**
  for the stated reason.

### 26.2 Disposition of the 92 Revision 2 rows

| Revision 2 rows | Disposition | Reason |
|---|---|---|
| TM-P01, P05–P08, P10–P15 | **Revised** (same IDs) | New records, J and mirrors, one authority per transition |
| TM-P02, P03, P04 | **Revised** | One epoch medium; commitment boundary; `resume` as an epoch operation |
| TM-P09 | **Revised** | No handoff: sealed history and survivor at A and B |
| TM-P16 | **Replaced** by TM-P16 (effect host) | Delegate runner eliminated |
| TM-N01, N03, N05–N25, N26, N31, N33–N36, N40, N46–N52, N54, N56, N57 | **Revised** | Same intent; Revision 3 contracts and records |
| TM-N02 | **Revised** | Epoch medium of launch 1 presented with the LAUNCHED bytes of launch 2 → G5 refusal |
| TM-N04 | **Revised** | Driven by NV-01 to NV-22 |
| TM-N27, N28, N29, N30, N32 | **Revised** | N27 now asserts admission **is** permitted within the window and that the host captures it (no longer a refusal) |
| TM-N37 | **Revised** | Dual custody; refusal on detection; survival without detection is TM-N76 |
| TM-N38, N39 | **Revised** | D_ctrl and the round-trip gate |
| TM-N41, N44 | **Revised** | Acknowledgement on three copies |
| TM-N42, N43 | **Revised** | Class finality; `recovers` list (replaces `supersedes_recovery`) |
| TM-N45 | **Revised** | Projection is disposable and never read; the row asserts that no decision reads it |
| TM-N53 | **Revised** | `admit_by`; δ shortens; uptime not credited |
| TM-N55 | **Revised** | COPY-RESTORED replaces LOST-PREFIX |
| TM-N58 | **Revised** | Effect-host key and parent check |
| TM-C01, C02, C03, C05, C06 | **Revised** | GJ2; A with slots; plan v4; vectors V-01 to V-19 and NV-01 to NV-22 |
| TM-C04 | **Replaced** | EH1 (V-11) replaces OBS1 |
| TM-C07 | **Eliminated** | Delegation stdin no longer exists (consolidated into TM-C04) |
| TM-H01 | **Revised** | Includes the C rows |
| TM-O01 to O10 | **Revised** | E-item scope changes (§30) |

### 26.3 New rows (discriminating against Revision 2 unless marked)

| ID | Finding / invariant | Production path | Initial state; injected fault | Expected decisions and records | Prohibited effects | Class | D (why Revision 2 fails) |
|---|---|---|---|---|---|---|---|
| TM-P17 | All; §22 | Executor, effect host, guard | Empty host, two destination seams, owner seam answering V-01 to V-04 and their successors | Trace A: 17 transitions, pins and generations exactly as in §22.1; FINAL-SETTLED; survivor at A and B; HISTORY-SEALED | Any effect not in an A slot | M-I | **D**: Revision 2's Trace A reused Gen 3 |
| TM-P18 | SD-IR-02, 06; §23 | Same | Trace A state at seqs 103, 664, 674 | B1, B2a, B2b exactly; CORRECTION adopted; sealed history identical across J, A, B | Mutation inside reconcile | M-F | **D**: Revision 2 had no transfer-free final recovery |
| TM-P19 | SD-IR-05; §24 | Same | A07 with destination-B seam failures at C1a/b/c, C2, C3, C4, C5 | Trace C results; MIRROR-STATE degraded/restored | Removal with fewer than two verified copies at the gate | M-F | **D**: Revision 2 had a single destination |
| TM-N59 | SD-IR-01; DI-21 | Executor; guard | Kill the executor after attach INITIATED, before SETTLED; seam starts the VM | Guest admits within the window; recovery classifies the attachment; LAUNCH-TERMINAL refused until the claims observation after the last Off; the claims are in the export population | Terminal before claims; treating an unsettled attach as non-consumption | M-F | **D**: Revision 2 required ACTIVATION-ATTACHED for admission |
| TM-N60 | SD-IR-01; DI-20 | Executor | Mirror B write fails at EPOCH-COMMITTED | Not acknowledged; no ISO built; no secret on disk | Medium build | M-F | **D**: Revision 2 acknowledged on one device |
| TM-N61 | SD-IR-01 | Guard G6 | Guest booted before `committed_at`; medium hot-attached | Refusal | Any guest write | M-U (G) | **D**: no `boot_wall` rule in Revision 2 |
| TM-N62 | SD-IR-03; DI-16 | Guard G6, §12.6 | Clock seam at `admit_by` + 1 s; second case: a sub-effect at `not_after` − δ − g + 1 s | Phase refused; sub-effect refused; OUTCOME `deadline`, STATUS and freeze release still written | New sub-effects after the deadline | M-U (G) | **D**: Revision 2 admitted to `not_after` + δ |
| TM-N63 | SD-IR-01 | Guard G7 | Reboot inside the window, unclaimed; then reboot after a claim | First admitted (same `not_after`); second refused | — | M-U (G) | — |
| TM-N64 | SD-IR-02; DI-10 | Executor startup | Orphaned effect host holding E1; executor dead | Recovery refuses with no write | Any write | M-I (W) | **D**: Revision 2 enumerated markers |
| TM-N65 | SD-IR-02 | Effect host H6 | Kill the parent between `go` and H6 | H6 acquires E0 → `refused`; no invocation | VMMS call | M-F (W) | **D**: Revision 2 checked the parent once, before |
| TM-N66 | SD-IR-02 | Effect host H2 | INTENT present in J only (mirror lagging); wrong key; forged parent | Refused | VMMS call | M-I (W) | **D** |
| TM-N67 | SD-IR-02; DI-19 | Reconcile R2 | (a) Class J INTENT with no INITIATED, target showing the expected state; (b) INITIATED with a recorded job id that is no longer enumerable and was never observed terminal (lost recorded job identity) | FINALITY pending; STOPPED; no classification | Classification | M-F | **D**: Revision 2 allowed boot-epoch finality without E-3 |
| TM-N68 | SD-IR-02 | Lock ranges | A second executor starts during the spawn handover | The second fails at E0 and releases E1; the effect host obtains E1 within 2 s | Two E0 holders | M-I (W) | **D** |
| TM-N69 | SD-IR-03; DI-15 | C7 / H7 | Resource observation at t=0, INTENT at t=25, gate at t=29, W_tgt 30, g 2 | Budget 1 s → effect host refuses → ABANDONED | Invocation | M-F | **D**: Revision 2 permitted the t=45 call |
| TM-N70 | SD-IR-03 | INITIATED | Seam delays the call so `return_ms > budget` | `late=possible`; ANOMALY; settlement observed; STOPPED | Any further slot | M-F | **D** |
| TM-N71 | SD-IR-03 | §10.3 | UTC regresses 10 min after open (clock regression); UTC steps forward 10 min; divergence beyond the anomaly threshold | No deadline extension; anomaly → expired | New effects | M-F | **D** |
| TM-N72 | SD-IR-04; DI-13 | TRANSITION-OPEN | Gen 3 authority presented for the record transition (the §5.4 counterexample) | Refused (P2/P3), no write | — | M-U | **D**: Revision 2's trace required it |
| TM-N73 | SD-IR-04 | TRANSITION-OPEN | The same authority presented twice | Second refused (P4) | — | M-U | **D** |
| TM-N74 | SD-IR-04 | R1 grammar | An authority naming two operations (NV-21) | Refused | — | M-U | **D** |
| TM-N75 | SD-IR-05; DI-17 | C7 + seam | B fails silently between C7 and the delete (C1c) | Delete proceeds; A verified; next append fails; degraded; restoration | Any further removal before restoration | M-F | **D**: Revision 2 could lose the last copy |
| TM-N76 | SD-IR-05 | C3 custody | B's copy of a preserved member altered; an `ack` exists for another attempt (C5) | Refused | Removal | M-F | **D** |
| TM-N77 | SD-IR-05 | Custody observation | A and B on the same physical disk serial | Refused at genesis and at every custody observation | — | M-U | **D** |
| TM-N78 | SD-IR-06; DI-22 | Writer; reconcile | Power-loss truncation of J after INTENT 674 (B2b) | Mirrors intact; SEGMENT-OPEN binds the torn bytes; CORRECTION; survivor completed; sealed | Byte change in segment 1 | M-F | **D**: Revision 2 handoff ambiguity |
| TM-N79 | SD-IR-06 | Startup | J missing entirely | QUARANTINE; restoration from A under `JOURNAL-RESTORED` | Ordinary transitions | M-F | **D** |
| TM-N80 | SD-IR-06 | Final closeout | Crash during the `workspace.id` delete (B2a) | History located without the workspace; remainder completes | — | M-F | **D** |
| TM-N81 | SD-IR-07 | Validators | NV-01 to NV-22; legacy formats `record_format=1..3` | Refused per vector; `inspect` reads legacy bytes without admitting | — | M-U + C | **D**: Revision 2 had two schedule rules |
| TM-N82 | §15.6 | Plan derivation | A plan line for `journal-segment` or `enrolment-copy` | Refused (no such line kind) | — | M-U | — |
| TM-N83 | §8.6 | Degraded mode | An ordinary authority while MIRROR-STATE is `degraded` | Refused | Any effect | M-I | — |
| TM-P20 | SD-IR-04, 06; §17.6 | Verifier (`inspect`) | Only mirror A (then only B) plus the owner register; workspace and host absent | Chain GENESIS → HISTORY-SEALED verified; every scope closed; survivor digests and `workspace_id` match | Any read of the workspace or J | M-U | **D**: Revision 2 depended on the continuation |
| TM-N84 | SD-IR-01 | Executor observation; guard | Seam starts the VM after EPOCH-COMMITTED, before the start slot (premature boot) | Guest may admit within the window; host ANOMALY `unauthorized-state-change`; U9; claims captured before terminal | Any further executor effect except observation | M-F | **D**: Revision 2 refused at G2/G5 and treated the launch as unconsumed |
| TM-N85 | SD-IR-01; DI-2 | Each recorder entry point (§4.1) | `VmIdentityRecord`, `VmVhRecord`, `VhProbe`, `FreezeCli` invoked with each G2–G8 failure; a fifth case passes G9 then reaches the deadline | No attempt directory, admission file, log or freeze before G9; after the deadline only OUTCOME, STATUS and freeze release | Any ancillary write before G9; any new write after the deadline | M-I (G) | — |
| TM-N86 | SD-IR-06; DI-20 | Writer; reconcile | LAUNCHED acknowledged, then J truncated by power loss before the medium build (invisible lost registered suffix) | Mirrors hold LAUNCHED; recovery finds it; launch U0 → UNACTIVATED; nothing certifies a history without it | A clean reconciliation that omits LAUNCHED | M-F | **D**: §5.6 counterexample B |
| TM-C08 | R15 | Java ↔ PowerShell 5.1 and 7 | V-11 lines; malformed and over-length lines | Identical parse; refusals end the session | — | C | — |
| TM-O11 | E-2 | Host | Effect-host parent identity; stdin isolation; cross-runtime byte-range lock interoperation (.NET `FileStream.Lock` ↔ Java `FileChannel.lock`) | Operational | — | O | — |
| TM-O12 | E-19 | Destinations | Synchronous mirror flush, read-back and latency on the actual A and B devices; behaviour on disconnect | Operational | — | O | — |

### 26.4 Totals

| Class | Revision 2 | Revision 3 |
|---|---:|---:|
| Positive (TM-P) | 16 | 20 |
| Negative (TM-N) | 58 | 86 |
| Contract (TM-C) | 7 | 7 (C07 eliminated; C08 new) |
| Hosted (TM-H) | 1 | 1 |
| Operational (TM-O) | 10 | 12 |
| **Total** | **92** | **126** |

**Why the test count rises.** The count rises while the mechanisms are consolidated. Assignment 6 found composition
seams that no Revision 2 row exercised, and CR-12 requires a discriminator for each. Of the 34 rows added, 28 are
discriminating against Revision 2.

### 26.5 Finding → discriminating tests

| Finding | Discriminating tests |
|---|---|
| SD-IR-01 | TM-P02, P03, P17; N02, N27–N30, N32, N59–N61, N63, N84 |
| SD-IR-02 | TM-P11, P16, P18; N20, N21, N42, N43, N51, N52, N57, N58, N64–N68 |
| SD-IR-03 | TM-N06, N07, N38, N39, N56, N62, N69–N71 |
| SD-IR-04 | TM-P01, P08, P09, P17, P20; N47–N50, N54, N72–N74 |
| SD-IR-05 | TM-P06, P07, P19; N15, N37, N56, N75–N77 |
| SD-IR-06 | TM-P13, P18, P20; N25, N41, N44, N45, N55, N78–N80, N86 |
| SD-IR-07 | TM-N03, N04, N09, N46, N81; C05, C06, C08 |

### 26.6 Required discriminating categories (CR-12 §20.2)

| Required category | Rows |
|---|---|
| Activation attachment interruption | TM-N59; P18 (B1) |
| Premature boot | TM-N84 |
| Unclaimed reboot and replay | TM-N63, N28, N30 |
| Actual recorder ancillary writes | TM-N85 |
| Parent death after delegate check | TM-N65 |
| Delayed external initiation | TM-N70 |
| Lost recorded job identity | TM-N67 (b) |
| Concurrent recovery | TM-N43, N64, N68 |
| Actual observation expiry | TM-N69 |
| Clock regression | TM-N71 |
| Guest skew and phase sub-effects | TM-N62, N85 |
| Owner withdrawal during final tail | TM-N38 |
| Stale owner-pin reuse | TM-N72, N73 |
| Complete fresh-pin succession | TM-P17 |
| Omitted or forked predecessor | TM-N47, N48 |
| Abandoned provision | TM-P10, N50 |
| Single destination failure after verification | TM-N75; P19 (C1) |
| Single destination failure during retirement | TM-P19 (C2, C4) |
| Independent survivor verification | TM-P20 |
| Invisible lost registered journal suffix | TM-N86 |
| Final-closeout interruption | TM-N78, N80; P18 (B2) |
| Canonical provision grammar | TM-N81 (NV-01 to NV-03) |
| `history-open` consistency | TM-N81 (NV-05, NV-06) |
| Substituted receipt | TM-N46, N81 (NV-11) |
| Cross-language semantic agreement | TM-C01 to C06, C08 |

**Test kinds kept distinct:**
- manufactured contract tests (M-U, M-I, M-F);
- cross-language contract tests (C);
- hosted tests (H);
- future empirical verification and persistent operational tests (O);
- formal Gate B evidence (P, never credited).

No test is implemented or executed by this document.

### 26.7 Existing tests to preserve

Unchanged from Revision 2 §28.7. The tests are:
- the `gateb` selfchecks;
- `gateb/vm-controls`;
- the D4-42 FC-06 and D4-43 CP-04 synthetic controls;
- the recorded hosted counts (CI 3,548; guarded 760 per OS; W16/W18 29 installer controls).

---

## 27. Resource model and deferred mechanisms (CR-03 §11.7, CR-05 §13.7, CR-14)

### 27.1 Limits [REQ, unchanged]

| Limit | Value |
|---|---|
| Ceiling | 140 GiB = **150,323,855,360 B** |
| Floor | 30 GiB = **32,212,254,720 B** |
| Headroom | 5 GiB = **5,368,709,120 B**, inside every admission |
| Active guests | One |
| Stricter authenticated limits | Apply (`Get-GateBEffectiveLimits`) |

### 27.2 Preserved modeled arithmetic [REQ; FACT from `PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`]

Unchanged from Revision 2 §27.2:

| Quantity | Bytes |
|---|---:|
| Linux peak | 68,719,476,736 |
| Windows conditional peak W4 | 127,238,406,144 |
| Qualified combined Windows peak | 133,680,857,088 |
| Ceiling margin at the qualified peak | 16,642,998,272 |

The 15.5 GiB margin is a ceiling margin, not free space.

### 27.3 Coexistence [PROP, modeled; unchanged]

| Case | Total | Against the ceiling |
|---|---:|---|
| Both guests provisioned, with exports, ISOs and headroom | 167,503,724,544 B | Exceeds by 17,179,869,184 B |
| The same after removing the Linux local export | 163,208,757,248 B | Exceeds by 12,884,901,888 B |

Succession remains resource-necessary.

### 27.4 Cumulative workspace allowance (revised) [PROP, modeled bounds]

| Term | Bound per scope | Bytes |
|---|---|---:|
| Epoch media | 16 launches × 4 epochs × 4 MiB | 268,435,456 |
| ISO build overlap (transient; counted as `worst_case` only) | 2 × 4 MiB | (8,388,608) |
| Repeated exports beyond the first | 2 × 4 GiB | 8,589,934,592 |
| Mount metadata | Allowance | 67,108,864 |
| Journal, documents, receipts, plans, enrolment copy | **Moved to J** (host system volume) | 0 |
| Projections | Disposable; inside the mount and media allowance | 0 |
| **Cumulative workspace allowance** | | **8,925,478,912 (8.3125 GiB)** |

Applied to the modeled peaks:

| Scope | Peak + allowance | Remaining ceiling margin |
|---|---:|---:|
| Linux | 77,644,955,648 | 72,678,899,712 |
| Windows W4 | 136,163,885,056 | 14,159,970,304 |
| Windows qualified | 142,606,336,000 | 7,717,519,360 |

**Outside the workspace:**
- J on the host system volume: ≤ 268,435,456 per history.
- Each destination: 26,575,110,144, as in §15.8.

These are modeled statements. They are not observations of free space, and no feasibility credit is taken
[DIR D4-46AQ].

### 27.5 Clone estimates (unchanged, not authorized) [REQ]

Unchanged from Revision 2 §27.5. Clone, stalled-copy calibration and storage acquisition remain deferred and
unauthorized.

### 27.6 Identity requirements [REQ]

These are preserved:
- the D-8 identity and Linux exclusion schedules;
- V-H(5);
- V-H(6) clone lineage;
- GAS-P4-017.

A rebuilt guest in a successor scope is a new guest, never a clone or continuation.

### 27.7 Deferred and refused mechanisms

| Area | Revision 3 supported behaviour | Deferred or refused |
|---|---|---|
| Cross-generation continuation | Closed-scope succession | General continuation **deferred** (D4-45D) |
| Saved state | Cold start only | Resume **prohibited**; discard **deferred** |
| Interrupted cleanup | Stop, reconcile, remainder | Automatic retry of ambiguous effects **refused** |
| Git-backed durability | — | **Refused** |
| Provisioning recovery | `retire-provision` | — |
| Final closeout | Sealed enduring journal; survivor at A and B | Journal transfer **eliminated** |
| Enrolment binding | Record-level plus guest verification | — |
| Campaign or multi-transition authorities | — | **Deferred** (P7, D4-46AN) |
| Restart-to-obtain-finality | — | Separate owner authorization; not granted here |
| Common-mode destination failure | — | **Not supported** (§15.3) |

**Minimum usable lifecycle [PROP].** It has these properties:
- cold start;
- checkpoint-free;
- Saved refused;
- closed-scope succession;
- stop-and-reconcile;
- owner-channel receipts;
- provision retirement;
- bound enrolment receipts;
- one epoch medium per epoch;
- an enduring journal mirrored to A and B;
- dual-destination custody;
- one pinned authority per transition.

---

## 28. Simplification classification and complexity comparison (CR-11 §19.1) [PROP]

### 28.1 Mechanism classification (CR-11; CR-02 §10.2)

The labels are the commission's: RETAINED, SIMPLIFIED, CONSOLIDATED, REPLACED, ELIMINATED, NEW — REQUIRED FOR AN
APPROVED PROPERTY.

| Mechanism | Classification | Revision 3 and justification |
|---|---|---|
| Two media per launch (M_L, M_A); two DVD locations | CONSOLIDATED | One epoch medium per epoch; one DVD location. The guest needs only the commitment fact (D4-46AK). |
| Launch states L0–L11 with ATTACHED / ACTIVATION-ATTACHED as admission facts | SIMPLIFIED | U0–U10; attachment is a host custody fact (§12.3) |
| Per-effect PowerShell delegate runner for file effects | ELIMINATED | Java performs file effects in-process; no process boundary is needed (§9.1, D4-46AL) |
| Java child delegates | ELIMINATED | Same reason |
| PowerShell delegates for VM, ISO and mount verbs | CONSOLIDATED | One effect host per transition (§9.3) |
| Per-effect delegation secret | SIMPLIFIED | One per-transition key |
| Marker-enumeration ownership | REPLACED | E0/E1 byte ranges with a fixed acquisition order (§9.2) |
| Freshness windows F1–F9 checked at different points | CONSOLIDATED | One D_ctrl, checked at the gate (§10.3) |
| `initiate_before` UTC deadline at the delegate | REPLACED | Budget on the initiator's own monotonic clock, from its gate request |
| PLAN-CONFIRMED | CONSOLIDATED | A binds the plan (§10.1) |
| TPLAN family R16 | CONSOLIDATED | Into A (R14) |
| `media`, `resume` operations | CONSOLIDATED | Into provision observation and epoch operation |
| `operations` list per authority; generation reuse | REPLACED | One `operation`; P1–P7 (§16.2) |
| SCOPE-RECORD-ADMITTED, PROVISION-RETIRED, CLOSURE-PRESERVED, SNAPSHOT-VERIFIED | ELIMINATED | The facts are derivable from existing records (§16.3) |
| Workspace journal with destination snapshots | REPLACED | Enduring J with synchronous mirrors (§8) |
| FINAL-HANDOFF, destination continuation, continuation recovery | ELIMINATED | No transfer exists (D4-46AP; §17) |
| Identity projection R4 as an input | ELIMINATED | A disposable output (§8.10) |
| LOST-PREFIX, LOST-TAIL-SUSPECTED, PROJECTION-DIVERGENCE | CONSOLIDATED | COPY-RESTORED, JOURNAL-RESTORED |
| OBS1 (R12) and the R17 delegate request | CONSOLIDATED | EH1 (R15) |
| Single-destination adjacent custody | REPLACED | Dual A/B custody (D4-46AO; §15) |
| Boot-epoch finality for class J | REPLACED | VMMS-restart finality conditional on E-3 (§9.6) |
| δ extending the guest window | REPLACED | δ shortens it (§10.6) |
| Creation tag and nonce attribution; `retire-provision`; witnessed enrolment; custody manifest; acknowledgement; plan grammar; checkpoint-free minimum; additive correction; GJ framing | RETAINED | §9.8, §9.9, §13, §14, §15.5–§15.7, §8.3, §8.8 |
| Mirrors at A and B, three-copy acknowledgement | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required so that an acknowledged record survives one device loss without transfer (D4-46AP; counterexample B) |
| MIRROR-STATE and restoration | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required to restore protection after one destination failure (D4-46AO) |
| Effect-host gate round trip and E0 probe | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required for actual-initiation authority (D4-46AM) and parent-death safety (D4-46AL) |
| Late-initiation detection (`late`) | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required to address scheduling delay without claiming atomicity (CR-03 §11.3) |
| Claims observation after the last Off as a terminal condition | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required to capture consumption independently of attachment settlement (D4-46AK) |
| `admit_by` and per-sub-effect guest deadline | NEW — REQUIRED FOR AN APPROVED PROPERTY | Required for "no new effect after expiry" in the guest (D4-46AM) |

**Historical alternatives.** No Revision 2 state machine remains normative. Revision 2 mechanisms are named only in
this table, in §5 and in "replaces" notes, and always as historical.

### 28.2 Complexity comparison (CR-11 §19.1)

Counting conventions are the same for both revisions. An increase is marked with the requirement that justifies it.

| Measure | Revision 2 | Revision 3 | Change and justification |
|---|---:|---:|---|
| Document bytes | 328,356 | see §28.3 | Reported externally (§28.3) |
| Document lines | 3,724 | see §28.3 | Reported externally |
| Authoritative record families | 18 | 14 | −4 (R4, R12, R16, R17) |
| Journal record types | ≈ 52 | 30 | −22 |
| Authoritative writable histories (over the lifetime) | 2 (workspace journal, then destination continuation) | 1 (J) | −1 |
| Ordinary transition types | 15 (T01–T13, T15, T16; T19 and T21 as variants) | 11 operations (`record` has launch and close-launch shapes) | −4 |
| Recovery transition types | 2 (T18 recovery, T20 correction) | 1 (`reconcile`, in recover, adopt and restoration shapes) | −1 |
| Effect classes | 4 (N, P, J, G) | 5 (N, P, H, J, G) | +1: in-process file effects (P) and effect-host synchronous verbs (H) have different finality producers (§9.6) |
| Mutation delegation paths | 2 (PowerShell delegate, Java child) | 1 (effect host; VM, ISO and mount only) | −1 |
| Guest activation stages | 2 media plus attachment settlement (three facts) | 1 (EPOCH-COMMITTED) | −2 |
| Journal authority transfers | 1 (FINAL-HANDOFF) | 0 | −1 |
| Required owner approvals (minimum lifecycle) | 8 authority issuances in its Trace A (invalid under its own pin rule) + 3 receipts | 17 issuances + 3 receipts + 2 closure verifications + 2 enrolment receipts + 1 acknowledgement = 25 | +9 issuances: one authority per transition (D4-46AN) |
| Independent custody destinations | 1 | 2 | +1 (D4-46AO) |
| Diagrams | 12 | 7 | −5 |
| Scenarios | 51 | 63 | +12: the A6 counterexamples and new compositions |
| Acceptance-test rows | 92 | 126 | +34: CR-12 §20.2 required discriminators |
| Empirical prerequisites | 18 | 19 | +1: E-19 (mirror destinations, D4-46AP/AO) |
| Derived invariants | 19 | 22 | +3 (DI-20 to DI-22) |
| Owner decisions RD | 14 | 14 | 0 |

**Assessment.** The mechanisms are reduced:
- one history instead of two;
- one delegation path instead of two;
- one activation fact instead of three;
- no transfer;
- one deadline;
- four fewer families and twenty-two fewer journal types.

The increases are confined to owner issuances (an approved owner direction), a second destination (an approved owner
direction), and verification material (scenarios, tests, one prerequisite). No count was redefined to manufacture a
reduction.

### 28.3 Document size

The size of this document is reported in the traceability document and the assignment report, because the document
cannot state its own final byte count without changing it. It is longer than a pure consolidation would suggest,
because it adds:
- three complete traces with itemized sequence ranges;
- the full R1 presence table and the 30-type catalog;
- the custody failure model;
- 34 new test rows.

These are explanatory and verification material. They do not add normative mechanisms.

### 28.4 Engineering assessment (ENGINEERING-DESIGN-INSTRUCTIONS simplicity gate) [PROP]

- **Convergence.** Revision 3 is the third design round (Revision 1, Revision 2 and Revision 3).
- **Escalation.** The owner commissioned this consolidation under D4-46AJ precisely to address the convergence
  concern. Revision 3 reduces mechanisms rather than adding to them.
- **Builder gate view.** **READY FOR IMPLEMENTATION REVIEW** is **not** claimed. The proposed status is
  CONTINUE, pending independent re-verification (Assignment 8, not released).
- **If re-verification finds further composition defects** of the same class, the builder recommends RECONSIDER at
  the owner level rather than a Revision 4 of the same shape.

---

## 29. Owner decisions RD-01 to RD-14 (CR-13 §21.1) [PROP; none approved by this document]

**Readiness labels** (from the commission):
- APPROVED POLICY — IMPLEMENTATION NOT AUTHORIZED;
- CONDITIONAL DESIGN DIRECTION;
- READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW;
- EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION;
- DESIGN DEFICIENCY REMAINS;
- DEFERRED;
- REJECTED.

"A6" is the Assignment 6 classification.

| ID | Decision | A6 | Owner direction | Revision 3 proposal | Revision 3 readiness |
|---|---|---|---|---|---|
| RD-01 | Activation mechanism | DESIGN REVISION REQUIRED | D4-46AK | Authenticated epoch commitment; one epoch medium per epoch; attachment as a custody fact (§12) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW; implementation conditional on E-8, E-10, E-14, E-15 |
| RD-02 | Freshness numbers | DESIGN REVISION REQUIRED | D4-46AM | `P2|600|120|30|30|900|1800|60|2|2` (§10.7) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW (numbers; E-12 corroborates only) |
| RD-03 | Admission margin | READY WITH CONDITIONS | D4-46AM (methodology approved conditionally) | M_adm formula (§10.8) | CONDITIONAL DESIGN DIRECTION |
| RD-04 | D_max ceilings | READY WITH CONDITIONS | D4-46AM | §10.8 table, plus a gate allowance g = 2 s | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW (provisional; E-12) |
| RD-05 | Live exclusion | EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION | D4-46AL | E0/E1 byte ranges; the effect host holds E1; E0 probe (§9.2) | EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION (E-1, E-2) |
| RD-06 | Recovery ownership | READY WITH CONDITIONS | D4-46AL | Fresh `reconcile` authority; observation only; class finality (§9.6–§9.7) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW (with RD-05) |
| RD-07 | `workspace.id` disposition | READY WITH CONDITIONS | D4-46AP | Conditional removal; otherwise retained as a recorded tombstone (§17.3) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW |
| RD-08 | Custody arrangement | DESIGN REVISION REQUIRED | D4-46AO | Two destinations A and B in distinct failure domains; owner-attested domains with observed serials (§15.2) | EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION (E-7, E-19; physical availability is an owner prerequisite) |
| RD-09 | Journal commitment | DESIGN REVISION REQUIRED | D4-46AP | Enduring J outside the workspace; synchronous mirrors; three-copy acknowledgement (§8) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW; durability conditional on E-5, E-6, E-19 |
| RD-10 | Final survivor | DESIGN REVISION REQUIRED | D4-46AP | Seal in place; survivor at A and B; no transfer (§17) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW (with RD-09) |
| RD-11 | Cumulative bounds | READY WITH CONDITIONS | D4-46AQ (envelope conditionally approved) | L_max 16, X_max 3, E_max 4; J allowance 256 MiB; host free space ≥ 1 GiB; `dest_reserve` 1 GiB | CONDITIONAL DESIGN DIRECTION (envelope); READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW (J allowance, host free space, `dest_reserve`) |
| RD-12 | Scope index and pins | DESIGN REVISION REQUIRED | D4-46AN | One authority per transition; exact head pin; 25 mandatory owner actions (§16) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW |
| RD-13 | Provision attribution | EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION | D4-46AC, D4-46AL | Notes tag and nonce path (§9.8) | EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION (E-9) |
| RD-14 | Stages, operations and schema | READY WITH CONDITIONS | D4-46AR | 12 operations; 14 families; conditional R1 grammar (§18) | READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW |
| — | Saved-state discard | — | D4-46AB | Not proposed | DEFERRED |
| — | Git-backed durability | — | R-7 | Not proposed | REJECTED |
| — | General cross-generation continuation | — | D4-45D | Not proposed | DEFERRED |
| — | Model C trust | — | D4-46F | Not proposed | DEFERRED |
| — | Campaign or multi-transition authority | — | D4-46AN | Not proposed (P7) | DEFERRED |
| — | Restart to obtain class-J finality | — | D4-46AL | Separate operational authorization | DEFERRED (not granted) |

No row is labelled APPROVED POLICY. The owner directions D4-46AK–AR approve **directions and conditional policies**,
not these mechanisms or numbers. No row is labelled DESIGN DEFICIENCY REMAINS in the builder's assessment. That
assessment is itself pending independent re-verification.

---

## 30. Empirical prerequisites E-1 to E-19 (CR-13 §21.2–§21.3) [EMP; none observed; no credit taken]

### 30.1 Classification

**Disposition codes:** RET = RETAINED; MOD = MODIFIED; CON = CONSOLIDATED; ELIM = ELIMINATED THROUGH EQUIVALENT DESIGN.
The A6 labels are carried over from Assignment 6.

| ID | Subject | A6 labels | Disp. | Revision 3 dependency | Acceptance condition | Consequence if not established |
|---|---|---|---|---|---|---|
| E-1 | Lock release | 2, 4 | MOD | Two byte ranges of one file; release on exit, `TerminateProcess` and crash, for both ranges independently; Java ↔ .NET byte-range interoperation | Each range released in every case; contention fails | RD-05 not approvable; no executor may run |
| E-2 | Effect-host behaviour | 2, 4 | MOD | Parent identity (pid + creation time); stdin isolation; the E0 probe as parent-liveness | All hold | No effect-host verb may run; VM, ISO and mount effects refused |
| E-3 | VMMS job finality | 2, 4 | MOD | Job observability to terminal; **whether jobs survive a VMMS service restart**, per job class | Observable; none survive | Class-J slots without job evidence stay OUTSTANDING permanently (§30.3) |
| E-4 | Boot controls | 1 | RET | `AutomaticStartAction=Nothing` honoured | VM stays Off | Not needed for activation authenticity; an unexpected start → ANOMALY → U9 |
| E-5 | Flush durability | 2, 4 | MOD | `force(true)` / FlushFileBuffers durability on the **host system device** (J) | Acknowledged records survive power loss | Acknowledgement still requires the mirrors; J loss → restoration from a mirror (§8.5) |
| E-6 | Namespace durability | 1, 4 | MOD | New files and directories on J and the mirrors survive power loss after flush | Survive | Missing files restored from an identical copy (COPY-RESTORED); availability only |
| E-7 | Destination identity and custody | 2, 3, 4 | MOD | Stable identity tuple for **two** destinations; observed disk serials distinct; capacity | Stable, distinct, sufficient | Preservation and source removal refused; Model B not established |
| E-8 | Guest clock | 2, 3, 4 | MOD | Guest time synchronization status is observable and its error is ≤ δ_guest = 60 s | Holds on both guest OSes | G6 refuses every claim; recording infeasible (§30.3) |
| E-9 | WMI tag atomicity | 2, 4 | RET | Notes present from first observability | Never observed untagged | Attribution by nonce path only; untagged VMs preserved |
| E-10 | Medium label and ISO | 1 | MOD | One label `GASPV`; IMAPI ISO build under PowerShell 5.1; content stable | Found; stable | Medium located by fixed controller path |
| E-11 | Host clock | 2, 4 | MOD | Per-process monotonic clocks non-regressing; σ_host ≤ 2 s; anomaly threshold under normal sync | Holds | Larger σ_host (shorter windows) or anomalies stop transitions |
| E-12 | Latency and timings | 1, 2 | RET | `gh` latency; D_max corroboration; gate allowance g | Within bounds | Numbers revisited; timeouts → OUTSTANDING; late initiation detected |
| E-13 | Read-only mount effects | 2, 4, 5 | RET | No VHDX modification; drive letter; services | No modification | Host-side copy of the VHDX instead (more storage) |
| E-14 | Guest boot id | 2, 3, 4 | RET | Unique per boot; uptime resets on boot | Holds | Claims bind to uptime and LastBootUpTime; one phase per epoch if still ambiguous |
| E-15 | SMBIOS mapping | 2, 3, 4 | RET | Guest SMBIOS UUID ↔ host BIOS GUID | Deterministic | Receipt carries the guest form only; host uses VMId alone |
| E-16 | Credential | 1, 4 | RET | Read-only owner credential under the guard environment | Holds | No live authority admitted |
| E-17 | Resource drift | 1, 2, 4 | RET | Actual free space and expansion within modeled bounds | Holds | Admissions refuse |
| E-18 | Checkpoint-free feasibility | 1, 4 | RET | `CheckpointType=Disabled` honoured; Windows procedure needs no checkpoint | Both | Minimum lifecycle not feasible as specified; owner decision |
| **E-19** | **Mirror destination availability and durability (new)** | — | **New** | Synchronous create, append, flush and read-back on A and B within the journal D_max (15 s); behaviour on disconnect (an error, never a silent success); durability after flush | Holds on the actual devices | No record can be acknowledged → no transition can run; degraded mode only |

Totals:
- RETAINED: 9 (E-4, E-9, E-12–E-18);
- MODIFIED: 9 (E-1, E-2, E-3, E-5, E-6, E-7, E-8, E-10, E-11);
- New: 1 (E-19);
- CONSOLIDATED: 0;
- ELIMINATED THROUGH EQUIVALENT DESIGN: 0.

The Revision 2 dependency on reboot finality is narrowed to VMMS restart within E-3. The GASPA label dependency is
removed from E-10 together with the second medium.

### 30.2 Safe verification paths (none performed; each needs separate owner authorization)

| ID | Path | Why it is safe |
|---|---|---|
| E-1, E-2 | A purpose-written probe on a host with no Gate B history: two processes lock ranges of a scratch file in `%TEMP%`; kill with `TerminateProcess`; observe release; cross-runtime locking | No Gate B lock file, VM, credential or workspace |
| E-3 | A disposable VM with no evidence: define, VHD create, attach; observe `Msvm_ConcreteJob`; restart VMMS only under its own authorization | Disposable resources; outside every Gate B history |
| E-4 | A disposable VM; host restart under its own authorization | No evidence |
| E-5, E-6, E-19 | Scratch files on the actual devices; power interruption only under separate owner authorization and with no Gate B data present | Scratch data only |
| E-7 | Read-only identity queries on the candidate destinations, plus owner attestation of the domains | Read-only |
| E-8, E-14, E-15 | Read-only queries inside disposable guests | No evidence volume |
| E-9 | `DefineSystem` of a disposable VM with Notes; poll during the job | Disposable |
| E-10 | IMAPI build of a scratch ISO with non-secret content; read by label in a disposable guest | Non-secret content |
| E-11, E-12 | Passive timing observation; `gh` query of a non-authority value | Read-only |
| E-13 | Mount a disposable VHDX read-only; compare its hash before and after | Disposable |
| E-16 | Covered by the existing future credential requirement | — |
| E-17, E-18 | The existing checkpoint-free procedure measurements under their own authorization | Existing governance |

### 30.3 Feasibility-limiting refusals

Two empirical outcomes would make the minimum lifecycle **infeasible as specified**, rather than merely slower or
more conservative:
1. **E-3 fails.** If VMMS jobs can survive a VMMS restart, or their termination is unobservable, any class-J effect
   whose job evidence is lost has no affirmative finality. The slot stays OUTSTANDING and its scope cannot close.
   Normal operation (job ids recorded, jobs observed terminal) is unaffected; only interruption cases are blocked.
2. **E-8 fails.** If guest clock synchronization status cannot be established, G6 refuses every phase claim and no
   recording can occur.

E-7 and E-19 are **availability** prerequisites: without two suitable destinations nothing can be acknowledged.
That is a precondition the owner either meets or does not, rather than a design limitation.

---

## 31. Design finding correction matrix (commission §23) [builder dispositions only]

**Builder dispositions.** These are the only ones the commission permits:
- PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION;
- PARTIAL — SPECIFIED DEFICIENCY REMAINS;
- BLOCKED — SPECIFIED LIMITATION.

**Status.** Every finding remains **PARTIALLY CLOSED** in the independent register. No finding is closed here. The
complete 17-item traceability for each finding is in
`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`.

| Finding | Severity | Corrected contract (single statement) | Counterexample disposition | Discriminating tests | Builder disposition |
|---|---|---|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | §12: authenticated epoch commitment; one epoch medium; possibly active from commitment; terminal after claims post-Off; G1–G9 inside `admit` | §5.1 cannot occur: no second stage; attachment is not an admission fact; consumption captured | TM-N59–N63, P17 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-02 | BLOCKING | §9: in-process file effects; one effect host per transition holding E1; E0 probe at the gate; recovery excluded while E1 is held; class finality | §5.2 cannot occur: a parent death before the boundary refuses at H6; after the boundary, recovery cannot start until the effect host exits | TM-N64–N68, P18 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-03 | BLOCKING | §10.3–§10.5, §11.2, §12.6: D_ctrl at the gate, measured by the initiator; δ shortens; per-sub-effect guest deadline; late initiation detected | §5.3 cannot occur: budget 1 s → refusal; guest admission ends at `admit_by` | TM-N62, N69–N71 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-04 | BLOCKING | §16.2: one authority per transition; exact head; strictly increasing generation | §5.4 cannot occur: Gen 3 is consumed by setup; the record transition uses Gen 4 at seq 89 | TM-N72–N74, P17 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-05 | BLOCKING | §15: two verified copies (A, B) in distinct domains at every source-removal gate | §5.5 cannot cause loss: the other copy survives any single failure at any moment | TM-N75–N77, P19 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-06 | MAJOR | §8, §17: enduring J, three-copy acknowledgement, no transfer, sealed in place | §5.6 cannot occur: there is no handoff; no acknowledged record exists on fewer than three devices | TM-N78–N80, P18 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |
| D4-46-SD-IR-07 | MAJOR | §7, §18: one conditional schema per family; `schedule=none-provision`; one operation table | §5.7 cannot occur: one rule; NV-01–NV-03 | TM-N81, C08 | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION |

**Engineering findings (future closure only).** D4-43-IR-02, D4-43-IR-03 and D4-44-IR-02 remain **PARTIALLY CLOSED**.
Their future closure criteria are those of Revision 2 §31.8, re-pointed to these sections:
- D4-43-IR-02: §12, §14;
- D4-43-IR-03: §9, §10, §11;
- D4-44-IR-02: §15–§17.

The following stay unchanged:
- D4-44-IR-01 stays CLOSED within its accepted historical scope.
- The engineering register stays **43 CLOSED / 16 PARTIALLY CLOSED / 0 OPEN (59)**.

---

## 32. Governing preservation and implementation packaging (CR-14 §22)

### 32.1 Governing preservation

Revision 2 §32.1 is retained without change in any row:
- Architecture C;
- Gate A;
- complete six-field token comparisons;
- process-identity observation;
- installation fencing;
- automatic-takeover protection;
- Proof 2(f) and 2(q);
- AU-5, AU-6, AU-7 and AU-9;
- OD-R5 and OD-R10;
- B-7;
- D-8;
- V-H(6);
- the execution prerequisites;
- the stalled-copy and native-rename obligations;
- formal proof eligibility;
- the regression protections.

Two rows are restated:

| Requirement | Revision 3 |
|---|---|
| Independent retention | **Strengthened** to two destinations (§15) |
| Executor lock | Still a preparation exclusion object, unrelated to product fencing; now two byte ranges |

**Governing amendment: none required.** The new and changed stages, operations and formats are feasibility-level
contracts (RD-14). The enduring journal lives in `%ProgramData%`, which is host configuration and not an archival
Storage Volume. It stores preparation records, not archival Files. Its location is installation configuration, as the
v1 hosting rule requires.

### 32.2 Packaging (retained: one coordinated assignment, D4-46AF)

| | WP-A | WP-B | WP-C |
|---|---|---|---|
| Contracts | §7 canon; §8 J and mirrors; R14 A; R15 EH1; §9 ownership, effect host, recovery, attribution; §10–§11 | §12 guard and epoch medium; §13 receipt joins; §14 population | §15 custody; §16 pins and history; §17 final closeout; R8–R11 |
| Expected source impact | New `gateb/src/gateb/journal/*`; the executor entry point; `PersistentGuard` (format 4, operation table); `Invoke-GateBEffectHost.ps1` replacing the per-script effects in `GateBVm.psm1`; `gateb/vm/*.ps1` become launchers | `PersistentRequests.admit` (G1–G9); recorder classes call `admit` first; `EvidenceSchedule` (format 4, `phase_max_s`); `MachineDigestMain` (SMBIOS UUID) | `EvidenceSchedule` / `EvidenceMain` (receipt, plan, closure, survivor, `history-report`); `05-Checkpoint.ps1` refusal stub |
| Tests | Rows of §26 for SD-IR-02, 03, 06, 07 | Rows for SD-IR-01 | Rows for SD-IR-04, 05; P17–P19 |
| New dependencies | None. Java NIO byte-range locks, SHA-256, PowerShell Hyper-V/WMI and IMAPI already exist. | None | None |

One independent review of the whole composition takes place at the end. Implementation is **not authorized**.

---

## 33. Risks and unresolved limitations

| Risk or limitation | Effect | Mitigation | Tag |
|---|---|---|---|
| Trusted-operator boundary | Administrator activity outside Gate B tooling | Detection; fail-closed | [REQ] |
| Hostile guest kernel | Forged guest records | Host claims observation and export cross-checks; not claimed to defeat | [REQ] |
| Gate-to-invocation scheduling delay | One possibly late invocation | Gate allowance g; detection; stop (§10.4) | [PROP] |
| Offline guest after withdrawal | Up to T_epoch of guest activity | Stated bound; `admit_by` | [PROP] |
| Common-mode or double destination failure | Loss of retained copies | Not supported; owner-attested domains; restoration after a first failure | [PROP] stated limit |
| Destination availability | Every transition needs both mirrors connected | Degraded mode allows recovery only | [EMP E-19] |
| E-3 or E-8 failure | Minimum lifecycle infeasible as specified (§30.3) | Fail-closed; owner decision | [EMP] |
| Perfect clone (BIOS UUID, machine digest, VMId) | Undetectable | Clone lineage deferred | [PROP] stated limit |
| Owner workload | 25 sequential mandatory actions; no advance issuance | Deliberate (D4-46AN); optimization deferred | [PROP] |
| Third design round | Convergence risk | Consolidation; RECONSIDER recommended if the same class recurs (§28.4) | [PROP] |
| Design not re-verified | Latent defects | Assignment 8 (not released) | — |
| Thirteen broader partial findings | Readiness not implied | No claim made | [REQ] |

---

## Appendix A. Builder observation (no finding identifier)

G-15 remains a documentation observation in `issues.md`. It concerns the stale D4-42 class comment in
`PersistentGuard.java:50–54` about provision-stage operations, superseded by :79–91 and :110.
- It does not change the 59-finding register.
- The source comment was not edited.
- Any correction belongs to a future authorized implementation package. WP-A touches `PersistentGuard`.

*End of proposed design (Revision 3). PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT
RE-VERIFICATION.*
