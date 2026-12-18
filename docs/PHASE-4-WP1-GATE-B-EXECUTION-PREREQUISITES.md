# Phase 4 WP1 Gate B execution prerequisites

> **ADOPTED — Revision 2 (owner decision D4-47, 2026-12-18; documentation-only adoption under D4-46 Assignment 18).**
> Revision 2 of this supplement,
> prepared under D4-46 Assignment 12 (2026-12-17) and corrected under D4-46 Assignment 14 (2026-12-18) to resolve
> independent review findings GR-IR-01 to GR-IR-08 and GR-IR-10 (Assignment 13) and to implement owner-approved
> policy decisions OD-12-1 to OD-12-3 exactly. Further corrected under D4-46 Assignment 16 (2026-12-18) only for the
> two residuals that Assignment 15 found PARTIALLY CLOSED: GR-IR-02 (operation-class applicability of the trust-chain
> stages; operation-level nonreplay distinct from recording-attempt claims) and GR-IR-04 (a released dispatch right,
> including an attached but unstarted authority medium, is outstanding and never cancelled as unclaimed). The
> Assignment 14 corrected draft is preserved unmodified. Owner decision **D4-47**. Base: `phase-4`
> `b2cbd5836e9a761e9a971c76abb035cea06a5740`, blob `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` (6,184 bytes, SHA-256
> `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875`). Changed: the introduction, Prerequisite 6,
> Prerequisite 8 and the new Part B. Prerequisites 1–5 and 7 and the closing paragraph are unchanged. The owner
> approved the four policy decisions this revision implements; that approval was not itself adoption of this text.
> The Assignment 17 focused independent reverification accepted the Assignment 16 corrected draft (GR-IR-01 to
> GR-IR-11 CLOSED), and on 2026-12-18 the owner approved it and adopted D4-47; this revision governs in place of the
> base text. This supplement authorizes nothing (D4-47I).

This supplement governs readiness for the applicable stages in the [Gate B plan](PHASE-4-WP1-GATE-B-PLAN.md#10-owner-decisions-and-authorizations-required-before-execution). The [Architecture C boundary contract](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) and accepted ADRs define system behavior, and the Plan defines schedules and authorization. Part B of this supplement defines how a separately granted preparation or evidence-recording authorization, and a separately authorized attended infrastructure, retirement or recovery step, is admitted or released, executed, withdrawn and settled (D4-47). Apply these requirements with those documents. Any conflict or unclear applicability stops the affected activity for owner clarification. This supplement grants no authority and contains no assertion of actual execution or proof credit.

## Part A. Execution prerequisites

**Execution prerequisites.** Before any formal Gate B execution, and before any persistent operation where
indicated, each of the following is verified and recorded for the exact commit to be executed. A prerequisite that
is not verified is recorded NOT RUN with its reason, and the dependent execution does not start. A successful
shakedown, ordinary CI run or synthetic control does not satisfy a prerequisite unless the prerequisite names it,
and none broadens authority.

1. **Admitted installer ownership (Windows).** Every installation-controlled object the installer creates
   (DataDir, its missing ancestors and every security-relevant child, including staging) is owned by
   Administrators with its complete protected descriptor set at creation. This is verified natively after creation,
   not inferred from a command's success. Existing customer directories and shared ancestors are observed and never
   re-owned. Existing objects the services would refuse are refused before anything is created. The completed tree
   is admitted under the services' own runtime rule, and both ADR-0010 services are observed operating on it
   (upload and staging; worker stop, kill, restart and recovery) on both Windows cells.
2. **Final applicable Windows lifecycle observations.** On each Windows cell, the final observer lifecycle (observer
   identity and account, OS-confirmed retirement before service-identity reuse, affirmative termination) and one
   dependent identity/staging contention schedule were observed at the executable commit, or at a commit with no
   intervening change to those mechanisms.
3. **Successful guarded extraction.** On both operating systems, the guarded preparation compiled and verified the
   Gate B code and ran its self-checks from a Maven distribution:
   - whose archive bytes were authenticated against the approved SHA-256 before extraction;
   - which was extracted by an approved mechanism that rejects unsafe, duplicate, colliding, linked, malformed or
     truncated members into a fresh private destination;
   - whose extracted layout was verified against the admitted archive.

   No external extraction utility is assumed present.
4. **Actual authenticated migration resources.** Migration executes only the authenticated approved corpus bytes
   and effective inputs, from the immutable admitted snapshot, with execution binding verified before `migrate`.
5. **Exact ordinary regression.** The complete ordinary matrix passed at the executable commit with zero failures,
   errors or skips:
   - Linux and Windows, PostgreSQL 16 and 18;
   - the recorded unit and integration counts;
   - packaged smoke;
   - real Linux systemd and Windows WinSW services.

   Every change in counts is explained.
6. **End-to-end authorized medium, guest and execution binding (persistent operations only).** A persistent
   preparation or evidence-recording operation (domain AD2) proceeds only through the ordered trust-chain stages of
   Part B, B.3.3, **as they apply to the operation's actual executing location and constituents** (B.3.1, B.3.3).
   Each condition below is required **at the stage named, where that stage applies**, and no condition requires an
   observation that only a later stage can produce. None of the operation's governed effects is dispatched before its
   admission is durably accounted. Authority-medium construction and attachment and guest admission apply when the
   operation, or a constituent of it, actually executes in a guest. A host-executed operation instead meets the
   host-side controls of B.4.4; it does not require a guest medium or a guest admission of its own merely because its
   input originated in a guest.
   - **Stages 1–2, host eligibility and the logical admission decision (B.3.4).** The host admitted the exact
     owner-approved record bytes against the owner's digest through the admitted GitHub client. The record's
     current owner pin, strictly increasing authority generation, exact scope for its operation class (B.3.1) and
     one-use claim, and the host eligibility observations that Prerequisites 6–8 require for this stage, hold at the
     decision.
   - **Stage 3, durable accounting (B.3.5).** The decision is durably accounted before any dispatch.
   - **Stage 4, dispatch (B.4.1).** *Guest-executed operation:* the authority medium carries exactly those bytes and
     a descriptor binding record, generation, stage, guest, enrolled machine, digest, expiry and the identity of the
     admitted operation and its dispatch. The medium was attached by an attributable, ledgered host action to the
     identified VM, as the dispatch of that already admitted operation. *Host-executed operation:* the attributable,
     exactly bound host dispatch of that already admitted operation to the executing host component, bound to the
     admission and dispatch identity and to the exact executing input, source, destination and target identities as
     applicable (B.4.4); no authority medium is constructed or attached for it.
   - **Stage 5, guest admission (B.4.2), guest-executed operations only.** The guest admitted exactly one matching
     medium, verified its identity and binding, and established preventive current authorization and nonreplay of
     the exact active dispatch and of the admitted operation's execution before any governed effect, and, for each
     recording constituent, of its relevant enumerated recording-attempt claim before the corresponding recording
     effect. A host-executed operation has no guest admission stage; the preventive one-use and nonreplay controls of
     B.4.4 apply to it before its governed effects.
   - **Stage 6, point of use (B.4.3).** The executing classes, scripts, JDK and configuration, in the guest or on the
     host as applicable, match the record at the point of use.
   - **Stage 7, later verification.** Export, preservation and cleanup verify the applicable chain before acting,
     including the originating guest, record, medium and evidence provenance of any input an earlier operation
     produced. That originating chain is a prerequisite where applicable; it never substitutes for the acting
     operation's own admission and dispatch.

   Expiry bounds the logical admission decision (B.3.4), not dispatch, guest admission or the physical start of an
   admitted operation's effects (B.4). On the qualified new path (B.12) the guest's verification of the medium is an
   identity, binding and nonreplay verification and does not re-evaluate expiry; the descriptor still binds expiry
   as part of the record's identity. Synthetic controls of this chain are not actual host/guest admission. Each
   actual admission is a separately authorized persistent operation.
7. **Retained prerequisites (Revision 2, unchanged):** "Establish effective selected identity in each
   writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but
   scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved
   migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and
   independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN."
8. **Protected application directories, strict resource admission and persistent evidence binding (D4-44 §50).**
   Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Those limits are **preventively** protected under Part B, B.10.1, by a justified and continuously effective bound from admission through actual consumption and settlement; a declared maximum, a fixed or capped virtual disk or a post-transition inventory alone does not satisfy this, and a transition whose bound cannot be established refuses. The preventive bound need not be a check at the physical start of each write, provided it remains effective throughout. The post-transition inventory is verified and recorded; any divergence is an exception under B.8 and never a substitute for prevention. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. From before each destructive step through its actual removal, maintain continuing destructive eligibility, including independently verified protection of the complete retained population against one independent destination failure (B.11.3). Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation.

Record future readiness results, adverse attempts and applicable exact commits in the separately maintained feasibility evidence records. Do not change this supplement when an observation changes. Changes to requirements require a governing owner decision. B-7, D-8, AU-7, separate persistent authorities, implementation-transfer holds, and the AU-9 requirement remain applicable as recorded in the Plan and owner decisions.

## Part B. Preparation, evidence-recording and attended-step authorization policy (D4-47)

### B.1 Status, purpose and limits

Part B replaces the requirement that authority be valid at the actual physical initiation of each effect
(D4-46Z and D4-46AM, as superseded in scope by D4-47F) **only** in two exactly bounded scopes:
1. **AD2:** within the exact scope of a preparation or evidence-recording operation validly admitted at one
   serialized logical admission decision (B.3, owner decision OD-12-1, OD-12-2);
2. **Attended steps:** within one separately authorized, exactly identified, owner-invoked or owner-attended AD1, AD5
   or AD6 step validly released at a recorded step release decision (B.11, owner decision OD-12-3).

Everywhere else the existing requirements apply unchanged, including D4-46Z and D4-46AM for any operation outside
those two scopes. Part B grants no authority. Every operation and step it describes still requires its own separately
recorded owner authorization, and every hold recorded in the Plan and the owner decisions remains in force.

No continuing protection is relaxed by Part B. It does not change product semantics, the Architecture C contract,
product authorization, the six-field effect-owner token and its exact null-safe comparisons, canonical process
identity, transactional fencing, process-held exclusion, affirmative former-writer exclusion, conservative refusal,
restricted-information protection, production data integrity, installer and service security, product recovery or
accepted Phase 1–3 behavior. It does not relax any formal Gate B evidence or timing requirement (B.6), preventive
resource protection (B.10.1) or continuing custody and destructive eligibility (B.11.3).

### B.2 Authority domains

Domains are assigned by **operation**, not by who performs or attends it.

| Domain | What it covers | Governing rule |
|---|---|---|
| **AD1 Independent owner infrastructure** | Owner-performed host, Hyper-V, storage and network steps that are **not** constituents of an AD2 dispatch: for example VM creation and registration, virtual-disk creation for a new guest, network-posture configuration, enrolment, provisioning of retention destinations. | Documented owner procedures with attributable ledgered actions where Prerequisite 6 or 8 requires them. A step enumerated under the approved procedure and separately authorized follows B.11 (OD-12-3). Any other AD1 step keeps the existing requirements. |
| **AD2 Preparation and evidence recording** | Separately authorized persistent preparation (guest setup stages, guarded extraction, authenticated migration in a persistent guest); evidence-bearing recording of a frozen schedule; non-destructive export and preservation copying. Includes every **dispatch constituent** of an admitted AD2 operation: authority-medium construction and attachment, and any VM start that releases its dispatch right, whoever performs or attends them. | **Part B, B.3–B.10, B.12.** |
| **AD3 Product operations** | Everything the product does, including the real pending writes, native renames, refusals, interruptions, terminations and recoveries that the proofs observe. | Architecture C contract, accepted ADRs and decisions. **Unchanged.** No Part B timing concession applies. |
| **AD4 Formal evidence admissibility** | Classification and acceptance of results. | Plan §§4.6, 7, 8.5, 9 and 10, and B.6. |
| **AD5 Destructive retirement and cleanup** | Deletion, source retirement, VM retirement, virtual-disk removal. | Separate authority and affirmative eligibility (Prerequisite 8, D4-46AA, D4-46AC, D4-46AO); B.11. |
| **AD6 Exceptional recovery** | Observe-only reconciliation of an uncertain, interrupted or contained operation; any corrective mutation under separate fresh exact authority. | Separate authority (D4-46AL); B.9 and B.11. |

An authorization belongs to exactly one domain. An AD2 authorization never authorizes an AD1, AD3, AD5 or AD6
effect. A **mixed operation** is enumerated by constituent, and each constituent is governed in its own domain under
its own authority. For example:
- *Start a guest for recording:* the start is AD2 dispatch of the admitted recording operation; its storage effect
  is within that admission's resource bound (B.10.1).
- *Build and attach an authority medium:* AD2 dispatch constituents, only after durable accounting (B.3.5, B.4.1).
- *Withdraw before dispatch:* where cancellation wins before the first release or claim of the dispatch right
  (B.4.1), no medium is constructed or attached and no start or host dispatch occurs; the operation never dispatched.
- *Contain an outstanding operation:* once the dispatch right has been released or claimed (including for medium
  construction or attachment), fencing later starts, detaching an attached medium of a VM not started since
  attachment, or turning off and confirming the exact VM are protective exclusion acts under B.7.2, performed only
  under applicable separately authorized protective authority. They authorize no new effect, never delete, discard
  Saved state or remove or merge checkpoints, and never make a dispatched operation one that never dispatched.
- *Retire a source after export:* the export is AD2; each deletion is a separately authorized AD5 step.
- *Recover after interruption:* reconciliation is observe-only AD6; any corrective mutation is a separate AD6 step
  (and, if destructive, also AD5) under fresh exact authority.

The timing concessions of B.4 and B.11 never extend to AD3, to unrelated administrative activity, or to any
operation not exactly within the scopes of B.1.

### B.3 AD2 admission

**B.3.1 Authorization record.** An AD2 authorization is an owner-approved, authenticated record (Prerequisite 6
chain). It is consumable once and states exactly:
- the operation class and named stage; the current owner pin; the authority generation, which is strictly greater
  than every earlier generation for the affected scope (D4-46AN);
- where the operation and each of its constituents execute (in an identified verification guest or on the host);
- the VM, guest and enrolled machine (for a host-executed operation: the executing host component, and the
  originating VM, guest and enrolled machine of its inputs where applicable); the executable, script, JDK and
  configuration identities; the input digests;
- the resource limits (B.10.1);
- a not-before time and a **finite expiry**;
- an **expected execution period** with the progress expectations of B.8;
- the exact scope for its operation class, without forcing one class into another's model:

| Operation class | Exact scope bound by the record |
|---|---|
| Non-recording preparation | The named stage, its exact inputs, its targets, its output population and the applicable provenance. |
| Evidence-bearing recording | The frozen schedule, its enumerated attempt identities and expected members. |
| Non-destructive export or preservation | The exact source population, the destinations, the output manifest population and the applicable provenance. |

Distinct operations are never combined into one authorization. Where one authorized operation has both recording
and non-recording constituents, the record enumerates each constituent within that operation's exact scope and
identifies which constituents are governed by the frozen recording schedule; the stage applicability of B.3.3 and
the pre-effect controls of B.4.2 and B.4.4 follow from the stated executing location and constituents.

**B.3.2 Admission boundary.** For operations executed in a verification guest, the admission boundary is a **host
authority boundary outside guest-restorable state**. For operations executed on the host, it is the executing host
component under the same rules. The boundary maintains one **serialized order** over every admission decision,
withdrawal, dispatch-right claim and cancellation for the affected scope and for every potentially overlapping or
conflicting scope (shared guest, VM, workspace, storage, inputs, outputs or evidence destinations). Part B does not
prescribe the ledger or claim-storage technology (Increment 1).

**B.3.3 Trust-chain stages and events.** The following are distinct, occur in this order where they apply and are
recorded separately. No stage's precondition depends on an observation that only a later stage can produce.

**Applicability by operation class.** Each stage applies as the admitted operation's actual executing location and
constituents (B.3.1) require:
- Stages 1–3, stage 4 dispatch, stage 6 and settlement apply to **every** AD2 operation.
- The guest forms of stage 4 (authority-medium construction, ledgered attachment and any VM start that releases the
  right) and stage 5 (guest admission) apply when the operation, or a constituent of it, **actually executes in a
  guest**.
- A **host-executed** operation (for example non-destructive export or preservation copying on the host) is
  dispatched by attributable, exactly bound host dispatch and meets the host-side pre-effect controls of B.4.4. It
  has no guest medium construction, attachment or admission of its own, and none is required or created for it
  merely because its input originated in a guest. The authenticated trust chain of the operation that produced its
  input is verified where applicable (stage 7, B.4.4) and never substitutes for the host operation's own admission,
  dispatch and nonreplay.
- Recording-attempt claims apply only to constituents governed by a frozen recording schedule (B.4.2). They are
  additional to, and never replace, the operation-level and dispatch-level controls that apply to every operation.
- Stage 7 applies wherever export, preservation or cleanup acts on the operation's outputs or on inputs produced by
  an earlier operation.

| # | Stage or event | Meaning | Consequence |
|---|---|---|---|
| — | **Authority validation** | Any verification of authenticity, digest, binding, scope, not-before, expiry, consumption or withdrawal state outside the logical admission decision. | Confers nothing. An earlier validation is never evidence that a later decision was valid. |
| 1 | **Host eligibility observations and exact authority verification** | Collection of the host observations the decision needs. | Usable at stage 2 only if their applicability is established at the decision (B.3.4). |
| 2 | **Logical admission decision** | One serialized decision binding every element of B.3.4. | Establishes the admitted operation if B.3.4 holds and durable accounting completes. |
| 3 | **Durable accounting** | The durable record of that decision (B.3.5). | Required before dispatch. May complete after expiry. |
| 4 | **Dispatch** | Attributable, exactly bound release of the right to execute: for a guest-executed operation, medium construction and ledgered attachment to the identified VM and any VM start that releases the right; for a host-executed operation, the bound host dispatch to the executing host component (B.4.4). The first of these released or claimed is the first release or claim of the dispatch right (B.4.1). | Only after durable accounting. May occur after expiry. Once it has won against cancellation, the operation is outstanding (B.4.1, B.7). |
| 5 | **Guest admission** (guest-executed operations only) | Verification of medium, identity and active dispatch, with preventive operation-level and dispatch-level nonreplay and, for each recording constituent, the eligibility of its enumerated recording-attempt claim (B.4.2). | Required before any governed effect in the guest. A host-executed operation has no stage 5; B.4.4 applies before its governed effects. |
| 6 | **Point-of-use execution binding** | Executable, script, JDK and configuration identity at load or launch, at the executing guest or host component (B.4.3). | A mismatch refuses or stops the operation. |
| — | **Physical initiation** | The actual material start of an individual effect at its producer. | Not governed by expiry (B.4). Observed and classified as far as observation allows (B.5). |
| 7 | **Later verification** | Export, preservation and cleanup verification of the applicable chain, including the originating guest, record, medium and evidence provenance of inputs produced by an earlier operation. | Supplements, and never replaces, the preventive stages; never substitutes for a later operation's own admission and dispatch. |
| — | **Settlement** | Affirmatively observed terminal outcome of every initiated effect and every operational obligation (B.7). | Closes the admitted operation. |

**B.3.4 The logical admission decision.** An AD2 admission is valid only if one **serialized logical admission
decision** binds all of the following at the same position in the serialized order:
1. the exact authenticated authority: the owner-approved record bytes and digest, bound to the exact scope of B.3.1;
2. the current owner pin, and an authority generation strictly greater than every earlier generation for the scope;
3. the exact one-use claim of this authorization, made in the decision; concurrent decisions on the same
   authorization yield at most one valid admission;
4. a clock observation `t_A` from a clock **qualified for this decision**, with its approved uncertainty `u`, such that
   `t_A − u ≥ not-before` **and** `t_A + u ≤ expiry` (both endpoints inclusive);
5. effective-withdrawal ordering: no withdrawal of the authorization, its generation or its owner pin is ordered
   before the decision (B.7);
6. the applicable identity and eligibility facts required by Prerequisites 6–8 for this stage;
7. the exact operation scope;
8. complete predecessor discovery (D4-46X, D4-46AN): every predecessor in the scope history is discovered and its
   closure condition holds (B.9);
9. no potentially overlapping or conflicting operation that is outstanding, uncertain or unsettled (B.7, B.9).

**Clock state.** A missing, invalid, unqualified or anomalous clock state (for example an unknown synchronization
state, a backward step, an uncertainty outside the approved `u`, or a failed health observation) refuses.

**Earlier observations.** Observations may be collected before the decision (stage 1), but each is applicable only if
its continued validity at the decision's position in the order is established: it is re-observed for the decision,
or it is an immutably verified fact (for example the bytes behind a verified digest), or a control demonstrably keeps
it current until the decision. Otherwise the decision refuses. No other decision, claim, withdrawal or cancellation
affecting a bound element can be ordered between that element's evaluation and the decision.

An expired, withdrawn, mismatched, consumed, stale or otherwise invalid authorization establishes no admission.
Failure of any element is a safe refusal and is recorded.

**B.3.5 Durable accounting.** Durable accounting records the decision: `t_A`, the clock source, `u`, the authority
identity, owner pin, generation, claim, exact scope, its position in the serialized order, the expected execution
period, and its own completion time. It:
- must complete before any dispatch;
- may complete after expiry;
- records a decision actually made; it never establishes an admission retrospectively, and it never turns an earlier
  validation, or a decision that failed B.3.4, into a valid later admission.

**B.3.6 Failed or uncertain accounting.** If durable accounting fails or its outcome is unknown:
- nothing is dispatched;
- the authorization is never reused, and no potentially conflicting work is admitted or dispatched, across process
  loss and restart, until the outcome is affirmatively classified by authoritative reconciliation (observe-only AD6,
  B.9);
- the boundary maintains a recoverable **spent or pending** state for the claim, or an effective **refusal fence** over
  the affected scope, that survives process loss and restart until that reconciliation;
- an absent ADMITTED record alone never establishes that an authority is unused or that no dispatch occurred;
- further work in the scope requires a fresh authorization.

**B.3.7 Discriminating acceptance criteria.** The admission implementation (Increment 1) is accepted only against
analytical and synthetic controls at its actual program seams that at least distinguish:

| Case | Required outcome |
|---|---|
| Validation at 27 s; decision attempted at 35 s; expiry 30 s | Refuse. The earlier validation confers nothing. |
| Serialized decision at `t_A` = 27 s with approved `u`, lower endpoint satisfied and `t_A + u ≤ 30 s`; durable accounting and dispatch at 35 s | Permitted under the revised AD2 policy; accounting and dispatch after expiry are recorded and disclosed (B.5). |
| `t_A` = 10 s, not-before 10 s, `u` = 1 s | Refuse (lower endpoint: `t_A − u` < not-before). |
| Concurrent claims of one authorization | At most one valid admission. |
| Effective withdrawal ordered before the decision | Refuse. |
| Stale owner pin or non-increasing generation | Refuse. |
| Missing, unqualified or anomalous clock state | Refuse. |
| Accounting failure or unknown outcome, then process loss and restart | No dispatch, no reuse, conflicting work refused until affirmatively classified. |
| Overlapping or conflicting predecessor work outstanding or uncertain | Refuse until the required settlement (B.9). |

These criteria are future requirements. Their existence grants no qualification credit.

### B.4 Admitted AD2 operations after expiry

An operation validly admitted under B.3 may be durably accounted, dispatched and executed, and its effects may
physically begin and complete, after the authorization expires. The owner has accepted late accounting, dispatch and
physical commencement following valid AD2 admission (OD-12-1). The scope is exactly the scope recorded at admission:
- one authorization, one generation, one named stage or operation, one VM and guest (for a host-executed operation,
  its executing host component and the originating VM and guest of its inputs where applicable);
- for recording, one frozen schedule and its enumerated attempt identities and expected members, each attempt
  claimed once before its first evidence-producing effect, and the enumerated effects of those attempts, including
  the product actions the frozen schedule requires;
- for non-recording preparation and for export or preservation, the exact inputs, targets and output population of
  B.3.1.

Expiry, and continuation after expiry, never authorize: an additional or unenumerated operation, attempt, retry or
schedule member; scope expansion; automatic restart, resumption or replay; a successor admission; recovery beyond the
admitted operation; or any AD5 retirement or cleanup. Distinct admissions are never combined, and one admission never
covers a campaign of operations. A retry is permitted only where the frozen schedule enumerates it as part of the
attempt.

**B.4.1 Dispatch right, cancellation and the ordered winner.** Each admitted operation has one dispatch right. Its
first release or claim and any cancellation of it while unclaimed are entries in the serialized order of B.3.2, and
**exactly one wins**:
- if cancellation is ordered first, every construction, attach, start and host-dispatch path and every alternative
  executor entry point refuses the right, and the operation never dispatches;
- if the first release or claim is ordered first, the operation is outstanding, and withdrawal requires execution
  exclusion and settlement (B.7).

**The first release or claim** is the earliest release or claim of any dispatch constituent: release for
authority-medium construction, for medium attachment, for a VM start that releases the right, for host dispatch of a
host-executed operation, or for any other dispatch constituent. Cancellation as unclaimed can win only if it is
ordered before that first release or claim, and only then is the operation classified as **never dispatched**; that
classification requires that no dispatch constituent was released or claimed. A winning cancellation is durably
recorded in the serialized order and in the operation's history. Once a release or claim has won, the operation is
**previously dispatched and outstanding** until execution exclusion and settlement are established (B.7, B.7.2),
whether or not guest execution, any governed effect or any recording has begun; it can never afterwards be cancelled
as unclaimed, and its actual dispatch history is preserved. An absent guest start, an absent recording, a VM Off
observation or a later medium detachment never by itself establishes that no dispatch occurred.

Every construction, attach, start and host-dispatch path and every alternative executor entry point consults that
order before acting; none bypasses it. Where the order between a cancellation and a release cannot be established,
the right is treated as claimed and the operation as outstanding with an uncertain outcome: the refusal fence or
spent or pending state of B.3.6 holds, and no never-dispatched classification, reuse of the authorization, or
conflicting or successor work follows until authoritative reconciliation (B.9).

**B.4.2 Guest admission and preventive nonreplay (guest-executed operations).** This clause applies to every
AD2 operation, or constituent, that executes in a guest, whether or not it records evidence. Within the guest, no
governed effect occurs until the guest has:
1. admitted exactly one medium and verified its identity and its binding to the record, generation, stage, guest,
   enrolled machine and digest;
2. bound the medium and the executing components at the point of use (B.4.3);
3. obtained **preventive proof of current authorization and nonreplay** of the live, exact, admitted operation and
   its active dispatch (operation-level and dispatch-level nonreplay), from authoritative state outside
   guest-restorable state or through a demonstrably equivalent preventive mechanism that survives, or refuses safely
   across, restoration of guest state; and
4. **additionally, for each recording constituent** governed by a frozen recording schedule, before its
   corresponding governed recording effect: preventive proof, from the same kind of authoritative state or
   equivalent preventive mechanism, of an eligible, unconsumed claim of the relevant enumerated recording attempt.

Items 1–3 apply to every guest-executed operation. Item 4 is an additional control and never replaces items 1–3.
An operation with no recording constituent and no frozen recording-attempt schedule (for example separately admitted
non-recording guest preparation) requires no recording-attempt claim, and no attempt identity is invented for it; for
such an operation the nonreplay of the exact active dispatch and attempt is the nonreplay of item 3 applied to the
operation's single admitted execution under its active dispatch. The absence of a recording-attempt requirement never
waives item 3. In an operation with both recording and non-recording constituents, items 1–3 govern every
constituent and item 4 governs each recording constituent; no route reaches a recording effect without the relevant
claim, and no operation with a recording constituent is exempt from item 4.

A guest-local create-new marker, and a historical host ledger entry, are each insufficient by themselves. For
recording and non-recording guest operations alike, the guest refuses before the first governed effect on: a copied
authority medium; a stale or detached medium; restored guest claim state; a guest reboot without eligible fresh
authority; direct invocation that bypasses guest admission; a duplicate operation, dispatch or attempt claim; unknown
active-dispatch or nonreplay status; unresolved eligibility; and invalid or unresolved predecessor state. A fresh
admission of remaining work uses new claims and never replays an earlier claim.

On the qualified new path (B.12) the guest does not re-evaluate expiry. Verification of the evidence chain at
export (stage 7) remains required where applicable; it supplements and never replaces this preventive enforcement.
Part B does not select the anti-replay transport or claim-storage mechanism (Increments 1–3).

**B.4.3 Point-of-use binding.** The executable, script, JDK and configuration identity are verified at the point of
use (before load or launch) against the record, under the protected-directory controls of Prerequisite 8 and, for a
guest-executed operation, the guest's protected installation layout.

**B.4.4 Host-executed AD2 operations.** For an AD2 operation, or constituent, that executes on the host (for example
non-destructive export or preservation copying), no governed effect occurs until the executing host component has
established, through the admission boundary of B.3.2:
1. the exact authorized operation and scope (B.3.1) and its current, eligible one-use admission (B.3.4), durably
   accounted (B.3.5);
2. the exact attributable host dispatch binding: the admission and dispatch identity bound to the executing host
   component, through the ordered dispatch right (B.4.1);
3. the exact executing input, source, destination and target identities, as applicable, and point-of-use binding of
   the executing components (B.4.3);
4. **preventive one-use and nonreplay enforcement** of the exact operation and its active dispatch before the relevant
   governed effects, which survives, or refuses safely across, process loss and restart; a duplicate invocation, a
   replayed or reused dispatch, restored or copied claim state, direct invocation that bypasses the boundary, and
   unknown active-dispatch, nonreplay or eligibility status each refuse before the first governed effect;
5. the continuing applicable eligibility, resource (B.10.1), custody (B.11.3) and predecessor (B.9) controls; and
6. where its inputs were produced by an earlier operation, verification of the applicable originating guest, record,
   medium and evidence provenance (stage 7) before acting on them.

A host-executed operation requires no guest medium construction, attachment or admission of its own, and none is
constructed or performed for it merely because its input originated in a guest. The originating operation's
authenticated trust chain remains a prerequisite wherever applicable; it never substitutes for the host operation's
own admission, dispatch and nonreplay, and originating media identity and evidence provenance are never waived where
they apply. A host-executed operation with a recording constituent is subject to the recording-attempt claims of
B.4.2 item 4 for that constituent, enforced at its executing component. Part B does not select the host claim or
nonreplay mechanism (Increment 1).

### B.5 Timing observation and disclosure

A validly admitted AD2 operation may begin, and may initiate any of its admitted effects, after its authorization
expires. Nothing in the Gate B documents claims that this is prevented, and nothing claims that every exact
physical-initiation instant can be observed. The operation records what is actually observed, classified as:

| Classification | Meaning |
|---|---|
| **Observed invocation** | The time a caller invoked an operation or effect. It is never proof of producer-level physical initiation. |
| **Observed dispatch** | The time the dispatch right was released (B.4.1). |
| **Directly observed initiation** | A producer-level observation of the actual start of an effect. |
| **Corroborated initiation interval** | An interval bounded by independent observations within which initiation occurred. |
| **Unknown initiation time** | No observation bounds the initiation. |

Each value carries its clock source, its uncertainty and any correlation limitation between clocks. A **preparation
timing deviation** is classified as **known** (an observation establishes that accounting, dispatch or initiation
occurred after expiry, or that an expected period or progress expectation was exceeded, B.8), **possible** (an
interval or uncertainty admits it) or **unknown** (no observation bounds it). Each deviation is attributed to the
component and the observation that show it and is reported with the evidence.

### B.6 Formal evidence

A validly admitted operation's delayed physical commencement is not by itself a formal failure, and evidence produced
within the scope of a valid admission is not rejected solely because of a preparation timing deviation under B.5. It
is assessed under the formal requirements of the item that uses it, which remain unchanged: exact executable and
input provenance; required actual product behavior; the required real pending product-write observations and real
pending native-rename observations; live refusal observations; formal interruption and termination observations with
affirmative termination; recovery observations; platform-specific conditions; V-H(6) clone lineage; complete
adverse, incomplete and interrupted attempt populations; and every required timing and correlation condition,
including the Plan §5.9 F-R same-JVM monotonic measurement and exact identifying readback, and Plan §5.7 Windows (g).
Where such a requirement imposes its own timing or execution condition, that condition is applied, and evidence that
lacks or fails it keeps its existing classification under Plan §4.6. Every timing deviation, known, possible or
unknown, is disclosed to the independent evidence assessment. Adverse and incomplete evidence is preserved without
unjustified formal credit.

Evidence produced outside the scope of a valid admission (an unenumerated attempt, an admission refused or never
established, or an effect after execution exclusion was established) is never formal evidence. It is preserved and
classified as adverse. Synthetic or hosted-only evidence never substitutes for required actual persistent product
behavior.

### B.7 Withdrawal, exclusion and settlement

The owner may request withdrawal of an authorization, an authority generation or an owner pin at any time. The
following states are distinct and are recorded separately:

| State | Established by | Effect |
|---|---|---|
| **Withdrawal requested** | An attributable owner request. | None by itself. |
| **Withdrawal effective for new admissions** | The withdrawal is durably recorded in the serialized order (B.3.2). | Every admission decision ordered after it refuses. A decision ordered before it stands. |
| **Dispatch right cancelled** | Cancellation ordered before the first release or claim of any dispatch constituent (B.4.1), durably recorded. | The operation never dispatched: no dispatch constituent was released or claimed. |
| **Outstanding admitted execution** | A released or claimed dispatch right (including release for authority-medium construction or attachment, before any guest start or recording) whose operation is not settled; or a right whose order against cancellation cannot be established (B.4.1). | Shown as outstanding (with an uncertain outcome where the order is unknown). Requires execution exclusion and settlement; never cancelled as unclaimed. Blocks conflicting and successor work (B.9). |
| **Execution exclusion established** | Affirmative, positively observed evidence that no executor can initiate any further effect of the operation (B.7.2). | No further effect of the operation can occur. **It does not settle external work already accepted.** |
| **Operational obligations settled** | Every initiated effect, external or host job, material effect, resource consumption (B.10.1) and custody obligation (B.11.3) has an affirmatively observed terminal outcome, with evidence and history preserved. | The operation is closed operationally. |
| **Operational outcome uncertain** | Exclusion, or any operational obligation, cannot be affirmatively established. | Remains outstanding. Blocks same-scope, conflicting and successor admission (B.9). Needs AD6 reconciliation. |
| **Historical evidence outcome uncertain** | After operational obligations are settled, a historical fact remains undetermined, for example an uncertain timestamp or an adverse or incomplete evidence classification. | Recorded and disclosed. Does not by itself block a successor once B.9 eligibility is independently established. |

Unresolved external jobs, unknown material effects, unsettled resource consumption and incomplete custody are
operational uncertainty. They are never reclassified as historical evidence uncertainty.

**B.7.1 Limitation.** Withdrawal is not instantaneous revocation. A previously admitted operation, and any executor
that already holds its dispatch right (including a suspended, paused or unreachable executor), may still initiate
effects until execution exclusion is established. Nothing in the Gate B documents promises otherwise.

**B.7.2 Practice.**
- **Never-dispatched cancellation.** An unclaimed dispatch right is cancelled only through the ordered winner of
  B.4.1, where cancellation is ordered before the first release or claim of any dispatch constituent: no medium is
  constructed or attached for the operation, no start or host dispatch occurs, and the cancellation is durably
  recorded with the operation's history.
- **Previously dispatched operations.** Once the first release or claim has won, including release for
  authority-medium construction or attachment, the operation is previously dispatched and outstanding even if no
  guest has started and nothing has been recorded. Its withdrawal requires execution exclusion and settlement; it is
  never cancelled as unclaimed, and its dispatch is never removed from its history. Where the order between
  cancellation and release cannot be established, the operation is outstanding with an uncertain outcome under the
  refusal fence of B.3.6 and B.4.1.
- **Medium attached, VM not started since attachment.** With Saved state excluded (D4-46AB), the operation is
  previously dispatched and outstanding (or, where the release order or operational status is uncertain, retains the
  conservative uncertain classification and refusal fence). Later starts are prevented through authoritative control
  (the serialized order and the start fence). Any required detachment is performed only under applicable separately
  authorized protective authority (B.8) and is an exclusion act. Execution exclusion is established only when its
  elements are affirmatively observed: no Saved state, no pending start, later starts fenced, the medium detached and
  the exact VM and medium identity corroborated. Settlement is established independently: every actual dispatched
  constituent (construction, attachment and any other released constituent), any outstanding host, guest or external
  work, and the applicable resource, evidence, custody and history obligations each have an affirmatively observed
  terminal outcome (B.7). Conflicting and successor work stays prohibited until exclusion, settlement and predecessor
  eligibility hold (B.9). Detachment contributes to exclusion; it never retroactively erases the dispatch,
  establishes never-dispatched cancellation or establishes settlement, and a VM Off observation never proves that all
  applicable work has terminated.
- **Running executor.** A running executor is excluded by an affirmative act whose result is positively observed:
  the exact VM is turned off and confirmed Off, with no Saved state, no pending start, later starts fenced, the
  dispatch medium detached and the exact executor identity corroborated; or the exact executor process is
  affirmatively terminated under the existing termination evidence rules. A stop or kill is an exclusion act; it does
  not settle host or external work already accepted, whose terminal outcome is observed separately.

A VM Off observation, a process exit, a missing job, elapsed time or a shutdown request is never by itself proof of
execution exclusion or settlement. After withdrawal is effective, no new admission for the withdrawn authorization,
generation or owner pin is made.

### B.8 Operational control

AD2 operations run only in the controlled verification environments the Plan authorizes (Plan §4.7), with the owner
or a designated operator attending admission and available to act during the expected execution period. Each
authorization states an expected execution period and progress expectations, each with a practicable escalation
path. These are operational limits used to detect exceptions. They are not producer-enforced initiation guarantees.
When the operator is unavailable, no new admission is made.

If an expected period or progress expectation is exceeded, or a timing deviation shows execution after expiry
without progress, the operator:
1. stops new admissions for the affected scope;
2. records the exception;
3. initiates appropriate containment (B.7.2);
4. records the outstanding-operation status;
5. preserves all evidence; and
6. requires affirmative settlement, or separately authorized AD6 reconciliation.

A timer, a shutdown request, an elapsed period, a missing process or job, or an absence of activity is never proof
of execution exclusion or of settlement. No authorization creates an entitlement to unattended execution beyond its
expected execution period, and manual attendance never substitutes for a technical prevention that Part B requires.

### B.9 Interruption, replay, recovery and succession

- Each admission has a one-use claim held outside guest-restorable state (B.3.2). A copied medium, a cached record or
  restored guest state carries no fresh authority (B.4.2).
- Each enumerated recording-attempt identity is claimed once before its first evidence-producing effect. A second
  claim refuses. Every operation, recording or not, is additionally protected by preventive operation-level and
  dispatch-level nonreplay (B.4.2, B.4.4).
- After executor loss, guest reboot, restoration or rollback, recording does not restart automatically. The
  interrupted attempt is preserved and classified as interrupted, adverse or uncertain.
- A same-scope, conflicting or successor admission, including continuation of the remaining schedule, requires a
  fresh authorization and is admitted only when **all** of the following are affirmatively established:
  1. execution exclusion of the earlier operation (B.7.2);
  2. settlement of every operational obligation of the earlier operation (B.7);
  3. predecessor closure and the candidate's eligibility, established independently (D4-46X).

  An earlier operation whose dispatch right was released or claimed, including one whose authority medium was
  attached but never started, and one whose release order is uncertain, is subject to all three conditions;
  execution exclusion alone, including after detachment, never establishes settlement (B.7, B.7.2). A historical
  evidence uncertainty may remain once these hold (B.7). A fresh admission uses new claims and never replays an
  earlier claim.
- **AD6 reconciliation is observe-only.** It classifies, and never mutates. Any corrective mutation requires separate
  fresh exact authority (D4-46AL; B.11).
- A safe refusal is not a recovery. A recovery is recorded as such only with affirmative exclusion and settlement
  evidence (D4-46AL).

### B.10 Continuing eligibility

Each continuing requirement keeps its protection at a boundary where an established control enforces it:

| Requirement | Enforcement |
|---|---|
| Executable, script, JDK and configuration identity (Prerequisite 6) | At the admission decision where applicable and at the point of use (B.4.3), protected by the Windows application directory protection of Prerequisite 8 and the guest's protected installation layout. A mismatch refuses or stops the operation. |
| VM, guest, enrolled machine and medium identity | At the admission decision, at guest admission (B.4.2) for guest-executed operations, at the host pre-effect verification of a host-executed operation for the originating identities of its inputs where applicable (B.4.4), and at export and cleanup (Prerequisite 6, stage 7). |
| Environment containment (scratch only; no production volume or data; Plan §4.7) | Structurally, by environment configuration established before the admission decision: production data and storage physically or structurally excluded, network configuration protected, and the approved containment continuing through any delay. A configuration change during an admitted operation is an exception (B.8). |
| Resource limits (Prerequisite 8) | **Preventive**, under B.10.1. |
| Custody before export completion and cleanup (Prerequisite 8, D4-46AO) | Preventive preconditions, continuing through actual removal (B.11.3). |
| Authority expiry and withdrawal | At the logical admission decision (B.3.4) or the step release decision (B.11.2) only. Not re-evaluated at the physical initiation of an admitted or released effect. |
| Product protections | The product's own mechanisms at their own boundaries. Unchanged. |

No continuing requirement in the Gate B documents is to be read as requiring that authority, expiry or withdrawal
state be re-evaluated at the physical initiation of an effect within the scopes of B.1. Every other continuing
requirement keeps its protection through that delay.

**B.10.1 Preventive resource protection.** The following limits apply, with any stricter authenticated record or
governing limit prevailing: a preparation workspace storage ceiling of **140 GiB**, a required free-space floor of
**30 GiB** on the host volume holding the workspace, a required headroom of **5 GiB** inside the ceiling, and at most
**one active verification guest**. (Sources: D4-43F and D4-44I in the feasibility register, the 5 GiB headroom of D4-41 CP-06, and strategic
direction HS-15. Conditional planning arithmetic, including the D4-46AQ envelope and any conditional peak, is planning
only and is never resource qualification.)

Each storage transition, and each admitted operation for its whole duration, is protected by a **justified and
continuously effective** bounded allocation, isolation, reservation or equivalent preventive control, effective from
the admission or release decision through actual consumption and settlement. The bound accounts for:
- unavoidable contention, and unrelated allocations on the same volume where relevant: either the workspace is
  isolated from them or their worst-case consumption is itself enforceably bounded;
- transient allocations;
- retained evidence;
- abandoned and interrupted attempts;
- outstanding operations;
- cumulative storage use;
- predecessor and successor overlap;
- the applicable independent retention destinations.

A declared maximum alone is not an enforceable bound. A fixed or capped virtual disk does not by itself control every
relevant storage consumer. A post-transition inventory detects divergence but never replaces prevention. Where a
necessary bound cannot be established, the transition or admission refuses. Part B prescribes no reservation
mechanism and assumes no storage acquisition; the mechanism and its empirical qualification are Increment 4
responsibilities.

### B.11 Attended infrastructure, retirement and recovery steps (AD1, AD5, AD6)

AD1, AD5 and AD6 steps keep their separate authority and are never continued under an AD2 admission.

**B.11.1 Scope.** This clause applies **only** to each separately authorized, exactly identified, owner-invoked or
owner-attended AD1, AD5 or AD6 step enumerated under the approved procedure. Any other AD1, AD5 or AD6 operation keeps
the existing requirements (including D4-46Z and D4-46AM) and, where it cannot meet them, remains held. The concession
never extends to AD3, to unrestricted automation or to unrelated administrative activity.

**B.11.2 Step release decision (owner decision OD-12-3).** Only for each step within B.11.1, finite authority bounds a
recorded and non-replayable **step release decision**, conservatively timed and ordered against effective withdrawal:
- the decision uses a clock qualified for it, with `t_R − u ≥ not-before` and `t_R + u ≤ expiry` (both inclusive), and
  refuses on missing, invalid, unqualified or anomalous clock state;
- it is ordered against effective withdrawal in the serialized order (B.3.2) and binds the exact step, target, owner
  pin and generation;
- an already released exact step may be dispatched, begin and complete later; this may include commencement after a
  withdrawal request but before affirmative execution exclusion, which the owner has expressly accepted;
- no subsequent step is covered; each further step needs its own release decision, and an earlier release is never
  reused for another step;
- on withdrawal, pending unclaimed work is withheld; claimed or uncertain work requires affirmative exclusion and
  settlement (B.7);
- unrelated recovery is never performed under an earlier authorization.

No hard deadline applies to the later invocation, dispatch, commencement or completion of a validly released step.
Owner attendance is never proof of continuing eligibility and never substitutes for technical prevention.

**B.11.3 Continuing destructive eligibility and custody.** Exact target, exclusive control, protected resources and
any destructive eligibility, including independently verified custody, shall remain valid **through the destructive
operation**, up to and including actual removal. Loss of any of them, or inability to assure them, forbids enabling
the destructive operation. Specifically:
- **Custody.** The complete required retained population is protected against **one independent destination
  failure** by independently verified retained copies in distinct failure domains, or a demonstrably equivalent
  protected arrangement (D4-46AO). The population includes successful evidence, adverse evidence, incomplete and
  interrupted attempts, unresolved members requiring preservation, required receipts, authoritative history and final
  closeout records. Failure-domain independence is verified, never inferred from labels, directories or volumes.
- **Loss of a destination.** If one independent destination fails or cannot be verified, further removals are
  prevented until the applicable protection is restored through separately authorized action. A prior receipt never
  becomes an entitlement to delete a source after the required custody condition ceases to hold.
- **Target and effects.** The exact target identity is verified; every attributable indirect effect (for example VM
  stop, unregistration, and removal of configuration, paging, saved-state or virtual-disk files) is enumerated and
  bound to the step; affirmative predecessor closure is established (D4-46X).
- **Preserved provisions.** Unresolved-source retirement decisions (D4-46AA); separate provision-only retirement
  authority (D4-46AC); the prohibition of Saved-state resume and the deferral of Saved-state discard (D4-46AB); the
  checkpoint-free minimum lifecycle (D4-46AB), under which checkpoint creation, removal and merge are **not** ordinary
  minimum-lifecycle operations; explicit handling of indirect VM effects (D4-44-IR-02); and separate retirement
  authorization.
- **No repetition.** No uncertain destructive step is repeated. A step whose outcome is uncertain is reconciled under
  observe-only AD6 and recorded; any corrective action needs separate fresh exact authority.

Finality is never inferred from process exit, VM Off state, an unmount request or an absent external job alone.
Complete predecessor history is preserved, and successor admission requires verified predecessor closure (D4-46X).

**B.11.4 AD6.** AD6 reconciliation itself is observe-only. A corrective mutation requires separate fresh exact
authority and, if destructive, is also an AD5 step under B.11.3.

**B.11.5 What the owner has not accepted.** The OD-12-3 concession does not accept: loss of continuing
destructive-operation eligibility; loss of required independent evidence custody; unrestricted automation; reuse of
an earlier release for another step; manual attendance as a substitute for technical prevention; repetition of an
uncertain destructive operation; or unrelated recovery under an earlier authorization.

### B.12 Transition from the existing preparation path

The new AD2 route defined by B.3–B.4 is **not active** in any persistent path until its dependent controls are
composed, independently reviewed, empirically qualified where applicable and separately released: host admission
and dispatch (B.3, B.4.1), guest and host preventive nonreplay (B.4.2, B.4.4), execution exclusion and recovery (B.7, B.9), and the
applicable resource and custody controls (B.10.1, B.11.3). Until then:
- an incomplete replacement route is disabled, unavailable or synthetic-only, or held in an equivalent fail-closed
  intermediate state that is itself testable;
- the existing active-path safeguards, including existing guest-side expiry re-evaluation, remain in force on the
  existing path;
- guest expiry re-evaluation is removed only from the qualified new AD2 path, and no check that still serves a new
  admission or an unrelated authority domain is removed.

Implementing or independently reviewing any single increment releases no persistent operation. Persistent use remains
on hold until the applicable composed controls and prerequisites are affirmatively qualified and separately released.
