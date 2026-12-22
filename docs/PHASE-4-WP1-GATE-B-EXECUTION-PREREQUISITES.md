# Phase 4 WP1 Gate B execution prerequisites

> **ADOPTED — Revision 4 (owner decision D4-49, 2026-12-21; prepared under D4-46 Assignment 34, corrected under
> Assignment 36; independently reviewed by Assignments 35 and 37; documentation-only adoption under D4-46 Assignment 38).** Base: Revision 3 at
> `phase-4` `6965b8ec2c1219689f5441fa706265ae6f02094d` (blob `4923c1eb89e79d35959e73b982ba14cd7ef50ee6`, 98,631 bytes,
> SHA-256 `90674360536b23c27241993794d06aaf0193207d42d01d33e1dfa8cfe85a8cd1`). Revision 4 implements owner policy directions OD-33-1 to OD-33-5. Changed: this notice, the
> introduction (one sentence), Prerequisite 7 (one appended paragraph), Prerequisite 8 (appended sentences), B.0 (one
> phrase), B.2 (AD2 row, one phrase and one sentence; new HF row) and the new Part C. Every other clause of
> Revision 3 is unchanged. Part B is unchanged for every persistent operation. This supplement authorizes nothing
> (D4-49K).
>
> *Revision 3 notice (historical, preserved unchanged):*
>
> **ADOPTED — Revision 3 (owner decision D4-48, 2026-12-21; prepared under D4-46 Assignment 30, 2026-12-20;
> documentation-only adoption under D4-46 Assignment 32).** Revision 3 implements the owner-approved reconsideration directions
> AR-01 to AR-14 and the owner-accepted Proposed Governing Reconciliation Memorandum (63,831 bytes, SHA-256
> `74a4ae379e5a21279bb343736a7f3540d0a29ca343e9d865ce2d5bb814441e05`), which the owner accepted as the drafting basis
> and not as governing text. Base: Revision 2 at `phase-4` `0c62130c23956580e04e30036a765219b2f94aed`, blob
> `af274ffc5ae9e52620b6996da8134915c97a3959` (61,538 bytes, SHA-256
> `4be904e1bba077bd542a22a514445700937d44da124f1182f5658af098f37a57`). Changed: this notice, the introduction,
> Prerequisite 6, Prerequisite 8 (one sentence) and Part B (new B.0, B.1.1, B.4.5, B.9.1, B.10.2 and B.13; amended
> B.1, B.2, B.3, B.4 introduction, B.4.2 (last paragraph), B.4.4 (new closing paragraph), B.5, B.6 (closing
> sentences of the second paragraph), B.7 (introduction and one sentence of B.7.2), B.8, B.9, B.10 and B.12). Prerequisites 1–5 and 7, the closing paragraph of Part
> A, B.4.1, B.4.3, B.7.1, B.10.1 and B.11 are unchanged. The Assignment 31 focused independent governing review
> accepted the supplementally aligned text (**ACCEPT — READY FOR OWNER GOVERNING ADOPTION CONSIDERATION**), and on
> 2026-12-21 the owner approved it and adopted D4-48; this revision governs in place of Revision 2. This supplement
> authorizes nothing (D4-47I, D4-48L).
>
> **Supplemental alignment (before adoption).** The adopted text of Revision 3 is the supplementally aligned text
> prepared under the owner's Assignment 30 supplemental commission (2026-12-20). It incorporates the owner's explicit
> prospective policy disposition D4-48F(7) by replacing the former source condition of B.0 and aligning Prerequisite
> 6, B.3.1, B.3.4, B.3.7, B.10.2 and B.13. The list of changed locations above is unchanged.
>
> *Revision 2 notice (historical, preserved unchanged):*
>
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

This supplement governs readiness for the applicable stages in the [Gate B plan](PHASE-4-WP1-GATE-B-PLAN.md#10-owner-decisions-and-authorizations-required-before-execution). The [Architecture C boundary contract](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) and accepted ADRs define system behavior, and the Plan defines schedules and authorization. Part B of this supplement defines how a separately granted preparation or evidence-recording authorization, and a separately authorized attended infrastructure, retirement or recovery step, is admitted or released, executed, withdrawn and settled (D4-47, as amended by D4-48). Part B, B.0, states which requirements apply to the existing route, to the revised AD2 route or to both. Apply these requirements with those documents. Any conflict or unclear applicability stops the affected activity for owner clarification. Part C governs formal execution on the disposable GitHub-hosted cells (domain HF, D4-49), which is not an AD2 operation. This supplement grants no authority and contains no assertion of actual execution or proof credit.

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
   Part B, B.3.3, **as they apply to the operation's actual executing location and constituents** (B.3.1, B.3.3),
   on the route to which the operation belongs (B.0). Each condition below is required **at the stage named, where that stage applies**, and no condition requires an
   observation that only a later stage can produce. None of the operation's governed effects is dispatched before its
   admission is durably accounted. Authority-medium construction and attachment and guest admission apply when the
   operation, or a constituent of it, actually executes in a guest. A host-executed operation instead meets the
   host-side controls of B.4.4; it does not require a guest medium or a guest admission of its own merely because its
   input originated in a guest.
   - **Stages 1–2, host eligibility and the logical admission decision (B.3.4).** *Revised AD2 route (B.0):* the
     exact immutable owner-approved authority record bytes were authenticated against the owner's digest. The
     record's exact scope for its operation class (B.3.1); its stated time restriction, or its explicit statement
     that none is imposed; its unique one-use release identity and strictly increasing release generation for the
     scope; the one-use claim; the current ordered release authority, with no earlier effective withdrawal (B.3.2,
     B.7); the independent currentness of the order, history and outstanding-operation knowledge (B.9.1); and the
     host eligibility observations that Prerequisites 6–8 require for this stage, hold at the attended release
     decision. *Existing route (B.0, B.12):* the host admitted the exact
     owner-approved record bytes against the owner's digest through the admitted GitHub client. The record's
     current owner pin, strictly increasing authority generation, exact scope for its operation class (B.3.1) and
     one-use claim, and the host eligibility observations that Prerequisites 6–8 require for this stage, hold at the
     decision.
   - **Stage 3, durable accounting (B.3.5).** The decision is durably accounted before any dispatch.
   - **Stage 4, dispatch (B.4.1).** *Guest-executed operation:* the authority medium carries exactly those bytes and
     a descriptor binding record, generation, stage, guest, enrolled machine, digest, the record's time restriction
     (or its explicit statement that none is imposed) and the identity of the admitted operation, its release and
     its dispatch. The medium was attached by an attributable, ledgered host action to the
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

   Where a record imposes a time restriction, it bounds the logical admission decision (B.3.4), not dispatch, guest
   admission or the physical start of an admitted operation's effects (B.4). A record that states explicitly that no
   time restriction is imposed has no endpoint to evaluate; its explicit statement is bound as part of the record's
   identity, and a missing or malformed time field refuses (B.3.4). On the qualified revised route (B.12) the guest's
   verification of the medium is an identity, binding and nonreplay verification and does not re-evaluate any time
   restriction; the descriptor still binds the time restriction, or its explicit absence, as part of the record's
   identity. Synthetic controls of this chain are not actual host/guest admission. Each actual admission is a
   separately authorized persistent operation.
7. **Retained prerequisites (Revision 2, unchanged):** "Establish effective selected identity in each
   writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but
   scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved
   migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and
   independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN."

   *Hosted formal execution (D4-49, Part C):* "independently authorised persistent readiness" applies to persistent
   operations and to formal cases whose validity depends on a persistent observation. It is not a prerequisite of
   hosted formal execution. Each such dependent case is recorded NOT RUN with its reason. "Every E-1 subject" here
   means the contract's E-1 automatic-reclaim decision (Plan §3.1, §4.6), not empirical prerequisite E-1.
8. **Protected application directories, strict resource admission and persistent evidence binding (D4-44 §50).**
   Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Those limits are **preventively** protected under Part B, B.10.1, by a justified and continuously effective bound from admission through actual consumption and settlement; a declared maximum, a fixed or capped virtual disk or a post-transition inventory alone does not satisfy this, and a transition whose bound cannot be established refuses. The preventive bound need not be a check at the physical start of each write, provided it remains effective throughout. The narrow detective-protection exception of Part B, B.10.2, applies only to an identified disposable, non-enabling intermediate verification object or operation, and never to these resource limits, protected installations, custody, destructive eligibility or the evidence that enables export, cleanup or any later stage. The post-transition inventory is verified and recorded; any divergence is an exception under B.8 and never a substitute for prevention. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. From before each destructive step through its actual removal, maintain continuing destructive eligibility, including independently verified protection of the complete retained population against one independent destination failure (B.11.3). Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation. For hosted formal execution (Part C), only the verification of protected Windows application executable directories through privileged use applies, alone, on each hosted Windows cell. Every other requirement of this prerequisite, including the stricter governing and authenticated resource admission, the complete inventory at every storage transition and its preventive limits, governs persistent operations and the preparation workspace in full. Hosted platform capacity and schedule fit are planned separately at readiness and are not resource admission under this prerequisite.

Record future readiness results, adverse attempts and applicable exact commits in the separately maintained feasibility evidence records. Do not change this supplement when an observation changes. Changes to requirements require a governing owner decision. B-7, D-8, AU-7, separate persistent authorities, implementation-transfer holds, and the AU-9 requirement remain applicable as recorded in the Plan and owner decisions.

## Part B. Preparation, evidence-recording and attended-step authorization policy (D4-47, as amended by D4-48)

### B.0 Route applicability (D4-48)

Part B distinguishes two preparation routes. Every requirement of Part B applies to the route named below.

| Route | Definition | Governing requirements |
|---|---|---|
| **Existing route** | The preparation path as it exists at the executable baseline, and any path not yet qualified and separately released under B.12. | Every existing active-path safeguard remains in force and unchanged until the revised route is qualified and released (B.12), including guest-side expiry re-evaluation and the owner-pin observation through the admitted GitHub client. Where a clause of Part B states a requirement "on the existing route", the Revision 2 wording quoted there continues to govern. D4-46Z and D4-46AM apply outside the scopes of B.1. Persistent use remains on HOLD. |
| **Revised AD2 route** | The AD2 admission route defined by B.3, B.4 and B.9.1 of this revision. It replaces the Revision 2 formulation of the new AD2 route, which was never implemented, qualified or released. | B.3–B.10 and B.13 as amended by D4-48. It is not active in any persistent path until B.12 is satisfied. |

**Requirements that apply to both routes and to every domain except HF (Part C states the requirements that apply to HF):** Prerequisites 1–5, 7 and 8; the domain separation of
B.2; the formal evidence rules of B.6; the withdrawal, exclusion and settlement states of B.7 and B.7.1; the preventive
resource protection of B.10.1; the attended AD1, AD5 and AD6 step rules and continuing custody and destructive
eligibility of B.11; the transition safeguards of B.12; the Architecture C boundary contract (Draft 8) and accepted
product behavior; and every hold recorded in the Plan and the owner decisions.

**Changed requirements that are not operational until separately qualified and released.** Every revised-route
requirement introduced or amended by D4-48 is prospective: the attended release of B.3.4, the serialization and
authoritative order of B.3.2, the independent continuity of B.9.1, the legitimate execution ownership of B.4.5 and any
classification under B.10.2. None of them is satisfied, and none relaxes any existing-route safeguard, until the
composed controls are independently reviewed, empirically qualified where applicable and separately released under
B.12. A B.10.2 classification additionally requires its own independently reviewed design demonstration.

**Owner policy disposition (D4-48F(7)).** Three revised-route changes rest on the owner's explicit prospective policy
disposition D4-48F(7) (2026-12-20). They do not rest on recovery or verification of the original wording of the
HS-01–24, RS-01–36 and PS-01–36 strategic directions, which remains unavailable:
1. a record's explicit statement that no time restriction is imposed (B.3.1, B.3.4 item 4);
2. the replacement of the current owner pin by the exact authenticated owner-approved authority and the ordered
   attended release (B.3.4 items 1 and 2); and
3. any detective-protection classification under B.10.2.

Absence of the original wording does not, by itself, keep these changes inoperative. They remain subject to the
preceding paragraph: none is operational, and none relaxes any existing-route safeguard, until the composed controls
are independently reviewed, empirically qualified where applicable and separately released under B.12. Earlier
strategic directions are superseded only to the extent of conflict with these three changes (D4-48F(7), F(8)), and
no further supersession is inferred. The AD1, AD5 and AD6 finite attended step release (B.11), formal proof timing
(B.6) and every existing-route safeguard are unchanged.

### B.1 Status, purpose and limits

Part B replaces the requirement that authority be valid at the actual physical initiation of each effect
(D4-46Z and D4-46AM, as superseded in scope by D4-47F and D4-48F) **only** in two exactly bounded scopes:
1. **AD2:** within the exact scope of a preparation or evidence-recording operation validly admitted at one
   serialized logical admission decision, which on the revised route is an attended release decision (B.3; owner
   decisions OD-12-1 and OD-12-2, as amended by D4-48);
2. **Attended steps:** within one separately authorized, exactly identified, owner-invoked or owner-attended AD1, AD5
   or AD6 step validly released at a recorded step release decision (B.11, owner decision OD-12-3).

Everywhere else the existing requirements apply unchanged, including D4-46Z and D4-46AM for any operation outside
those two scopes. Part B grants no authority. Every operation and step it describes still requires its own separately
recorded owner authorization, and every hold recorded in the Plan and the owner decisions remains in force.

No continuing protection is relaxed by Part B, except the single narrowly bounded detective-protection exception of
B.10.2. That exception applies only to a specifically identified disposable, non-enabling intermediate verification
object or operation within structurally confined synthetic verification resources, and never to any protection named
in this paragraph. Part B does not change product semantics, the Architecture C contract,
product authorization, the six-field effect-owner token and its exact null-safe comparisons, canonical process
identity, transactional fencing, process-held exclusion, affirmative former-writer exclusion, conservative refusal,
restricted-information protection, production data integrity, installer and service security, product recovery or
accepted Phase 1–3 behavior. It does not relax any formal Gate B evidence or timing requirement (B.6), preventive
resource protection (B.10.1) or continuing custody and destructive eligibility (B.11.3).

### B.1.1 Trust boundary and domain separation (D4-48)

The owner and explicitly designated host administrators are trusted to follow approved procedures. Deliberate
privileged administrative circumvention is outside the required verification threat model, consistent with
Architecture C assumption A-8. Neither administrative identity nor execution under administrative privilege
establishes that a software process is authorized; administrative privilege alone never constitutes governed-effect
authority. Part B continues to protect against operator error, software defects, accidental misuse, stale, copied and
restored state, interruption and termination, unauthorized reachable execution entry points, invalid evidence and
other foreseeable faults.

Production resources, unrelated host data and unauthorized installations are structurally excluded throughout.
Verification uses only isolated synthetic environments and explicitly eligible verification resources (Plan §4.7,
B.10).

The owner may delegate the release of an AD2 operation to a specifically designated administrator only under an
explicit, recorded, bounded, owner-approved delegation. Attendance alone creates no authority to widen scope, approve
product behavior, change policy or lift a hold.

### B.2 Authority domains

Domains are assigned by **operation**, not by who performs or attends it.

| Domain | What it covers | Governing rule |
|---|---|---|
| **AD1 Independent owner infrastructure** | Owner-performed host, Hyper-V, storage and network steps that are **not** constituents of an AD2 dispatch: for example VM creation and registration, virtual-disk creation for a new guest, network-posture configuration, enrolment, provisioning of retention destinations. | Documented owner procedures with attributable ledgered actions where Prerequisite 6 or 8 requires them. A step enumerated under the approved procedure and separately authorized follows B.11 (OD-12-3). Any other AD1 step keeps the existing requirements. |
| **AD2 Preparation and evidence recording** | Separately authorized persistent preparation (guest setup stages, guarded extraction, authenticated migration in a persistent guest); evidence-bearing recording of a frozen schedule, whether host-executed, guest-executed or mixed; non-destructive export and preservation copying. Only domain HF (D4-49: hosted formal execution and the separately authorized commitment and preservation of its sanitized evidence) is excluded. Includes every **dispatch constituent** of an admitted AD2 operation: authority-medium construction and attachment, and any VM start that releases its dispatch right, whoever performs or attends them. | **Part B, B.3–B.10, B.12 and B.13, on the route that applies (B.0).** |
| **AD3 Product operations** | Everything the product does, including the real pending writes, native renames, refusals, interruptions, terminations and recoveries that the proofs observe. | Architecture C contract, accepted ADRs and decisions. **Unchanged.** No Part B timing concession applies. |
| **AD4 Formal evidence admissibility** | Classification and acceptance of results. | Plan §§4.6, 7, 8.5, 9 and 10, and B.6. |
| **AD5 Destructive retirement and cleanup** | Deletion, source retirement, VM retirement, virtual-disk removal. | Separate authority and affirmative eligibility (Prerequisite 8, D4-46AA, D4-46AC, D4-46AO); B.11. |
| **AD6 Exceptional recovery** | Observe-only reconciliation of an uncertain, interrupted or contained operation; any corrective mutation under separate fresh exact authority. | Separate authority (D4-46AL); B.9 and B.11. |
| **HF Hosted formal execution** (D4-49) | One AU-9 formal run of the frozen schedule on the disposable GitHub-hosted cells L16, L18, W16 and W18 (D4-37 AU-4), under one run authorization, and the separately authorized commitment and preservation of its sanitized evidence (Part C.6). Not AD2. Product effects inside the run remain AD3; classification remains AD4. Every other recording, export and preservation, and every persistent host, guest or mixed operation and dispatch constituent, remains in its domain under its existing safeguards; attendance does not change a domain. | **Part C.** B.3–B.5 and B.7–B.13 do not apply as such; Part C.5 states the B.4.5 outcomes that apply. Any actual persistent preparation operation remains governed by Part B. |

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

**Attendance and release (D4-48).** The person who attends or releases an operation does not determine its domain.
An attended AD2 release, and an attended AD2 dispatch constituent, remain AD2. No AD2 concession applies to AD3. Exact
attended AD1, AD5 and AD6 steps remain governed by B.11, including its finite, conservatively timed step release
decision and its separate authorization; the optional AD2 time restriction of B.3.1 never extends to them.

### B.3 AD2 admission and attended release

**B.3.1 Authorization record and attended release.** On the revised route, each ordinary AD2 operation requires
both:
1. a distinct, immutable, authenticated, owner-approved authority record (Prerequisite 6 chain); and
2. an attributable attended release of that record, made by the owner or by an administrator designated under B.1.1
   at the logical admission decision (B.3.4), in the authoritative order governing its scope (B.3.2).

An approved but unreleased record is not a standing or unattended permission. Each release is consumable once. The
executor never grants or enlarges its own authorization. The record states exactly:
- the operation class and named stage; the unique one-use release identity that its release consumes; the release
  generation, which is strictly greater than every earlier generation for the affected scope (D4-46AN, as amended by
  D4-48F), with explicit linkage to the approved record bytes and digest;
- where the operation and each of its constituents execute (in an identified verification guest or on the host);
- the VM, guest and enrolled machine (for a host-executed operation: the executing host component, and the
  originating VM, guest and enrolled machine of its inputs where applicable); the executable, script, JDK and
  configuration identities; the input digests;
- the resource limits (B.10.1), with any stricter limit that binds the operation;
- the predecessor eligibility on which its release depends (B.9);
- its **time restriction**: a finite not-before, a finite expiry, or both; or an **explicit statement that no time
  restriction is imposed**. Absence of a time restriction is valid only when stated explicitly in the record. A
  missing, empty, malformed, ambiguous or unrecognized time field is never an explicit absence and refuses (B.3.4).
  An explicit absence is not indefinite entitlement, unrestricted dispatch, standing unattended permission, repeated
  admission, automatic resumption or authority expansion (D4-48F(7));
- an **expected execution period** with the progress expectations and escalation path of B.8;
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

For evidence recording, the schedule, its attempt identities and its expected members are frozen before the record
is approved. A separately authorized setup, export or preservation operation binds its own actual scope and
provenance and never inherits a recording grant. No recording attempt is invented for a non-recording operation. A
frozen schedule may enumerate the product actions and test attempts it requires, each recording attempt under the
preventive one-use claim of B.4.2 item 4.

*Existing route.* For a record on the existing route, the Revision 2 record contents continue to apply: "the current
owner pin; the authority generation, which is strictly greater than every earlier generation for the affected scope
(D4-46AN)" and "a not-before time and a **finite expiry**".

**B.3.2 Admission boundary, authoritative order and serialization.** For operations executed in a verification
guest, the admission boundary is a **host authority boundary outside guest-restorable state**. For operations
executed on the host, it is the executing host component under the same rules. The boundary maintains one
**authoritative serialized order** over every release decision, withdrawal, dispatch-right release or claim and
cancellation for the affected scope and for every potentially overlapping or conflicting scope (shared guest, VM,
workspace, storage, inputs, outputs or evidence destinations). A change intended to revoke, replace or supersede
effective authority takes effect only by entering that order. It is never inferred from two matching samples of a
mutable setting.

**Serialization of ordinary operations.** At most one ordinary AD2 operation is outstanding or unresolved at any time
within the controlled verification workspace. No ordinary AD2 release decision is made there while another ordinary
AD2 operation is released but not settled, outstanding, outstanding-uncertain, or subject to a mandatory hold (B.7,
B.9). This restriction:
- goes beyond the one-active-guest limit of B.10.1 and replaces neither it nor B.3.4 item 9;
- never prevents concurrent product processes, or the AD3 concurrency that a frozen proof requires, within one
  released operation's exact scope;
- never prevents separately authorized protective actions (B.7.2, B.8) or separately authorized observe-only AD6
  reconciliation (B.9) while ordinary progression is blocked, and authorizes no corrective action;
- distinguishes the ordinary operational settlement of an earlier operation, which includes keeping its outputs in
  their protected location and their applicable custody and outstanding obligations (B.7, B.11.3), from a later
  planned export, preservation or retirement operation. Completion of that later operation is never a prerequisite
  to releasing it.

If the earlier operation's eligibility cannot be established, ordinary progression stops and the conflict is
returned for owner disposition. AD2 work is never reclassified as AD6 to bypass a hold.

**Continuity.** The order, the operation history and the outstanding-operation knowledge on which a release decision
relies must be independently current across restoration (B.9.1). Part B does not prescribe the order, ledger,
claim-storage or continuity technology. It does not require a machine-maintained per-constituent remote transition
ledger or an external provider (Increment 1; D4-48G).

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
| — | **Authority validation** | Any verification of authenticity, digest, binding, scope, time restriction, release identity, consumption or withdrawal state outside the logical admission decision. | Confers nothing. An earlier validation is never evidence that a later decision was valid. |
| 1 | **Host eligibility observations and exact authority verification** | Collection of the host observations the decision needs. | Usable at stage 2 only if their applicability is established at the decision (B.3.4). |
| 2 | **Logical admission decision** (on the revised route, the **attended release decision**) | One serialized, actual, affirmative, attributable decision binding every element of B.3.4. | Establishes the admitted operation if B.3.4 holds and durable accounting completes. |
| 3 | **Durable accounting** | The durable record of that decision (B.3.5). | Required before dispatch. May complete after any expiry the record imposes. |
| 4 | **Dispatch** | Attributable, exactly bound release of the right to execute: for a guest-executed operation, medium construction and ledgered attachment to the identified VM and any VM start that releases the right; for a host-executed operation, the bound host dispatch to the executing host component (B.4.4). The first of these released or claimed is the first release or claim of the dispatch right (B.4.1). | Only after durable accounting. May occur after any expiry the record imposes. Once it has won against cancellation, the operation is outstanding (B.4.1, B.7). |
| 5 | **Guest admission** (guest-executed operations only) | Verification of medium, identity and active dispatch, with preventive operation-level and dispatch-level nonreplay and, for each recording constituent, the eligibility of its enumerated recording-attempt claim (B.4.2). | Required before any governed effect in the guest. A host-executed operation has no stage 5; B.4.4 applies before its governed effects. |
| 6 | **Point-of-use execution binding** | Executable, script, JDK and configuration identity at load or launch, at the executing guest or host component (B.4.3). | A mismatch refuses or stops the operation. |
| — | **Physical initiation** | The actual material start of an individual effect at its producer. | Not governed by any time restriction of the record (B.4). Observed and classified as far as observation allows (B.5). |
| 7 | **Later verification** | Export, preservation and cleanup verification of the applicable chain, including the originating guest, record, medium and evidence provenance of inputs produced by an earlier operation. | Supplements, and never replaces, the preventive stages; never substitutes for a later operation's own admission and dispatch. |
| — | **Settlement** | Affirmatively observed terminal outcome of every initiated effect and every operational obligation (B.7). | Closes the admitted operation. |

**B.3.4 The logical admission decision (attended release).** On the revised route the logical admission decision is
the **attended release decision**: an actual, affirmative, attributable decision by the owner or an administrator
designated under B.1.1. It is not the submission of a reusable authority file, an earlier validation, a
retrospective observation or proof of mere attendance. An AD2 admission is valid only if one **serialized logical
admission decision** binds all of the following at the same position in the authoritative order:
1. the exact authenticated authority: the immutable owner-approved record bytes and digest, bound to the exact scope
   of B.3.1, and the attributable identity of the person releasing it and of any delegation under which that person
   acts;
2. the current ordered release authority: the record's unique one-use release identity, not previously consumed,
   and a release generation strictly greater than every earlier generation for the scope. No current owner pin is
   required (D4-48F(7)), and the executing component never grants or enlarges its own authority;
3. the exact one-use claim of this authorization, made in the decision; concurrent decisions on the same
   authorization yield at most one valid admission;
4. the record's time restriction:
   - where the record imposes one, a clock observation `t_A` from a clock **qualified for this decision**, with its
     approved uncertainty `u`, such that `t_A − u ≥ not-before` where a not-before is imposed **and**
     `t_A + u ≤ expiry` where an expiry is imposed (each endpoint inclusive);
   - where the record states explicitly that no time restriction is imposed, no time condition is evaluated, and
     nothing in that statement creates a standing permission, an extension, a tolerance window or a retrospective
     release;
   - a missing, empty, malformed, ambiguous or unrecognized time field refuses;
5. effective-withdrawal ordering: no withdrawal of the authorization, its generation or its release authority (or,
   where one is used, its owner pin) is ordered before the decision (B.7);
6. the applicable identity and eligibility facts required by Prerequisites 6–8 for this stage;
7. the exact operation scope;
8. complete predecessor discovery (D4-46X, D4-46AN): every predecessor in the scope history is discovered and its
   closure condition holds (B.9);
9. no potentially overlapping or conflicting operation that is outstanding, uncertain or unsettled, and the
   serialization of ordinary operations (B.3.2, B.7, B.9);
10. independently established currentness of the order, the operation history and the outstanding-operation
    knowledge on which items 2, 5, 8 and 9 rely (B.9.1).

*Existing route.* On the existing route, items 2 and 4 keep their Revision 2 wording: "the current owner pin, and an
authority generation strictly greater than every earlier generation for the scope" and "a clock observation `t_A`
from a clock **qualified for this decision**, with its approved uncertainty `u`, such that `t_A − u ≥ not-before`
**and** `t_A + u ≤ expiry` (both endpoints inclusive)".

**Clock state.** Wherever a time restriction is evaluated, a missing, invalid, unqualified or anomalous clock state
(for example an unknown synchronization state, a backward step, an uncertainty outside the approved `u`, or a failed
health observation) refuses.

**Earlier observations.** Observations may be collected before the decision (stage 1), but each is applicable only if
its continued validity at the decision's position in the order is established: it is re-observed for the decision,
or it is an immutably verified fact (for example the bytes behind a verified digest), or a control demonstrably keeps
it current until the decision. Otherwise the decision refuses. No other decision, claim, withdrawal or cancellation
affecting a bound element can be ordered between that element's evaluation and the decision. Attendance at the
decision is not proof that mutable VM, medium, executable, resource or input facts remained applicable. The immutable
owner record and the ordered authority changes are not proof of any other mutable fact. Actual identity is
established at the point of use where B.4.3 requires it. Later evidence never makes an earlier invalid release valid.

An expired, withdrawn, mismatched, consumed, stale, malformed or otherwise invalid authorization establishes no
admission. Failure or uncertainty of any element is a safe refusal and is recorded. No later append, late
confirmation or historical record can establish a release that was not validly made at the decision.

**B.3.5 Durable accounting.** Durable accounting records the decision: the authority identity; the releasing person
and any delegation; the release identity and generation (and the owner pin, where one is bound); the time restriction
or its explicit absence; `t_A`, the clock source and `u` wherever a time restriction is evaluated; the claim; the
exact scope; its position in the serialized order; the expected execution period; and its own completion time. It:
- must complete before any dispatch;
- may complete after any expiry the record imposes;
- records a decision actually made; it never establishes an admission retrospectively, and it never turns an earlier
  validation, or a decision that failed B.3.4, into a valid later admission. No later append may fabricate a prior
  release.

**B.3.6 Failed or uncertain accounting.** If durable accounting fails or its outcome is unknown:
- nothing is dispatched;
- the authorization is never reused, and no potentially conflicting work is admitted or dispatched, across process
  loss and restart, until the outcome is affirmatively classified by authoritative reconciliation (observe-only AD6,
  B.9);
- the boundary maintains a recoverable **spent or pending** state for the claim, or an effective **refusal fence** over
  the affected scope, that survives process loss and restart until that reconciliation;
- an absent ADMITTED record alone never establishes that an authority is unused or that no dispatch occurred;
- a cancellation that establishes that nothing was dispatched is not reconciliation of the uncertain accounting; a
  historical late confirmation, a matching restored record, the return of connectivity, expiry or the absence of an
  outstanding record is never authoritative reconciliation (B.9);
- further work in the scope requires a fresh authorization and a fresh attended release.

**B.3.7 Discriminating acceptance criteria.** The admission implementation (Increment 1) is accepted only against
analytical and synthetic controls at its actual program seams that at least distinguish the cases below and the
policy discriminators of B.13. The first three rows and the clock row apply wherever a record imposes a time
restriction.

| Case | Required outcome |
|---|---|
| Validation at 27 s; decision attempted at 35 s; expiry 30 s | Refuse. The earlier validation confers nothing. |
| Serialized decision at `t_A` = 27 s with approved `u`, lower endpoint satisfied and `t_A + u ≤ 30 s`; durable accounting and dispatch at 35 s | Permitted under the revised AD2 policy; accounting and dispatch after expiry are recorded and disclosed (B.5). |
| `t_A` = 10 s, not-before 10 s, `u` = 1 s | Refuse (lower endpoint: `t_A − u` < not-before). |
| Record stating explicitly that no time restriction is imposed; every other element valid | Eligible; no time condition is evaluated; the release is one-use and confers no standing, repeated or unattended permission, automatic resumption or authority expansion. |
| Record whose time field is missing, empty, malformed or ambiguous | Refuse. |
| Cached historical release record, retrospective observation or automated replay without an attended release | Refuse. |
| Concurrent claims of one authorization | At most one valid admission. |
| Effective withdrawal ordered before the decision | Refuse. |
| Consumed or reused release identity, non-increasing release generation, or non-current ordered release authority (where an owner pin is bound: a stale owner pin) | Refuse. |
| Missing, unqualified or anomalous clock state where a time restriction is evaluated | Refuse. |
| Accounting failure or unknown outcome, then process loss and restart | No dispatch, no reuse, conflicting work refused until affirmatively classified. |
| Accounting uncertain, then a winning cancellation, a late confirmation or a matching restored record | Mandatory hold remains until observe-only AD6 classification; fresh authority and release only after that (B.9). |
| Overlapping or conflicting predecessor work outstanding or uncertain | Refuse until the required settlement (B.9). |
| A second ordinary AD2 release while another ordinary operation in the workspace is outstanding or unresolved | Refuse. Separately authorized protective actions and observe-only AD6 remain available. |

These criteria are future requirements. Their existence grants no qualification credit. Existing-route controls and
their expected outcomes are unchanged.

### B.4 Admitted AD2 operations: delayed dispatch and execution

An operation validly admitted under B.3 may be durably accounted, dispatched and executed, and its effects may
physically begin and complete, after its attended release decision, including after any expiry its record imposes.
The owner has accepted late accounting, dispatch and physical commencement following valid AD2 admission (OD-12-1,
retained by D4-48D). Such delay remains bounded by the exact operation scope, is observed and reported honestly
(B.5) and is subject to the expected execution period and escalation of B.8. No producer-level hard deadline is
claimed where none exists. A released operation may execute unattended only within its frozen released scope (B.8).
The scope is exactly the scope recorded at admission:
- one authorization, one generation, one named stage or operation, one VM and guest (for a host-executed operation,
  its executing host component and the originating VM and guest of its inputs where applicable);
- for recording, one frozen schedule and its enumerated attempt identities and expected members, each attempt
  claimed once before its first evidence-producing effect, and the enumerated effects of those attempts, including
  the product actions the frozen schedule requires;
- for non-recording preparation and for export or preservation, the exact inputs, targets and output population of
  B.3.1.

Neither expiry, nor the explicit absence of a time restriction, nor continuation after release, ever authorizes: an
additional or unenumerated operation, attempt, retry or schedule member; scope expansion; automatic restart,
resumption or replay; a successor admission; new admission by an unattended executor; recovery beyond the admitted
operation; or any AD5 retirement or cleanup. Distinct admissions are never combined, and one admission never covers a
campaign of operations. A retry is permitted only where the frozen schedule enumerates it as part of the attempt.
Scheduled AD3 restarts and interruption experiments that a frozen schedule enumerates are distinct from automatic
resumption of the AD2 recorder, which is never permitted.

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

The authoritative state or equivalent preventive mechanism of item 3 meets the currentness requirements of B.9.1. No
saved, restored or resurrected positive authority satisfies item 3 or item 4. On the qualified revised route (B.12)
the guest does not re-evaluate any time restriction of an already released operation. Verification of the evidence
chain at export (stage 7) remains required where applicable; it supplements and never replaces this preventive
enforcement. Part B does not select the anti-replay transport or claim-storage mechanism (Increments 1–3).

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

Protection of a host-executed operation's targets and intermediates is preventive. The only exception is that
B.10.2 may permit detective protection for an identified disposable, non-enabling intermediate. The exception never
applies to a wrong-target effect outside the permitted safe scope, to the one-use and nonreplay controls of item 4,
to the source chain of item 6, or to evidence that enables a later stage.

**B.4.5 Legitimate execution ownership and enabling evidence (D4-48).** Authorized executing components alone
perform their governed effects. Assistance, pure observation or computation confers no independently delegated
governed-effect authority. Specifically:
1. **Preventive refusal at every entry.** Every actual direct and alternate execution entry point and mode path
   refuses an unauthorized or replayed governed effect before it occurs. Preventive one-use, operation-level and
   dispatch-level nonreplay for host and guest, and the separately eligible recording-attempt claims at their
   respective first evidence-bearing effects, remain required (B.4.2, B.4.4). Post-effect-only replay detection is
   never sufficient.
2. **Exact binding.** Exact host and guest identity, medium and dispatch binding and point-of-use binding are used
   where applicable. A host-only operation creates no guest medium of its own and still needs its own authority and
   provenance.
3. **Truthful origin of enabling evidence.** Only evidence attributable to the actual legitimate producer and its
   verified outcome may enable a subsequent stage. Correlation, matching strings, the presence of a record, or the
   uniqueness of a commitment do not alone prove exclusive origin or truthful completion. An untrusted local
   completion marker, or a hash taken after the effect, is never credited where the accepting boundary cannot verify
   the actual origin and population. Evidence of unknown completion is preserved without authorizing continuation.
4. **No mandated mechanism.** No separate remote grant per internal constituent is required solely to enforce
   ownership. Any alternative must demonstrate the indispensable properties of items 1–3. Part B selects no
   technical mechanism and does not adopt any proposed design.

### B.5 Timing observation and disclosure

A validly admitted AD2 operation may begin, and may initiate any of its admitted effects, after its attended release,
including after any expiry its record imposes. Nothing in the Gate B documents claims that this is prevented, and
nothing claims that every exact physical-initiation instant can be observed. Invocation is never physical initiation.
The operation records what is actually observed, classified as:

| Classification | Meaning |
|---|---|
| **Observed invocation** | The time a caller invoked an operation or effect. It is never proof of producer-level physical initiation. |
| **Observed dispatch** | The time the dispatch right was released (B.4.1). |
| **Directly observed initiation** | A producer-level observation of the actual start of an effect. |
| **Corroborated initiation interval** | An interval bounded by independent observations within which initiation occurred. |
| **Unknown initiation time** | No observation bounds the initiation. |

Each value carries its clock source, its uncertainty and any correlation limitation between clocks. A **preparation
timing deviation** is classified as **known** (an observation establishes that accounting, dispatch or initiation
occurred after an expiry the record imposed, or that an expected period or progress expectation was exceeded, B.8),
**possible** (an interval or uncertainty admits it) or **unknown** (no observation bounds it). Each deviation is
attributed to the component and the observation that show it and is reported with the evidence. Where a record
states explicitly that no time restriction is imposed, delay after release is reported against the expected
execution period and progress expectations (B.8); no endpoint breach is claimed or inferred.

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
behavior. An output rejected under B.10.2, and evidence whose origin or completion is not attributable under B.4.5,
is never formal evidence; it is preserved and classified as adverse or invalid as applicable, and it never becomes
successful evidence because a later run passed. Formal admission (Plan §4.6) remains independent of harness
self-report.

### B.7 Withdrawal, exclusion and settlement

The owner may request withdrawal of an authorization, a release or authority generation, release authority or, where
one is used, an owner pin at any time. A withdrawal request is not itself effective withdrawal. Effective withdrawal
after a release does not imply termination. Affirmative execution exclusion and settlement are independent duties
(D4-48E). The following states are distinct and are recorded separately:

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
generation, release authority or owner pin is made.

### B.8 Operational control

AD2 operations run only in the controlled verification environments the Plan authorizes (Plan §4.7). Each ordinary
AD2 operation is initiated by an attributable attended release (B.3.4) by the owner or an administrator designated
under B.1.1. After release it may run unattended, but only within its frozen released scope. Continuous physical
attendance during ordinary execution is not required. During the expected execution period an operator able to act
is available through a practicable escalation path. Each authorization states an expected execution period and
progress expectations, each with a practicable escalation path. These are mandatory operational limits used to
detect exceptions. They are not producer-enforced initiation guarantees. When the operator is unavailable, or an
exception has occurred, no new release is made, truthful status is preserved and necessary containment is performed
only under applicable authority. Reconciliation is attended, and any subsequent work is separately authorized and
released (B.9).

If an expected period or progress expectation is exceeded, or a timing deviation shows execution after an expiry the
record imposed without progress, the operator:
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
- No positive effect authority is reconstructed or reused from a lost execution context. After interruption, reboot,
  rollback or loss of live authorization there is no automatic recorder restart, resume or replay.
- Once accounting, dispatch, execution, external effects, resource consumption or custody become unresolved, ordinary
  conflicting, dependent and successor work is refused. An authorization whose accounting is uncertain is never
  reused.
- **A mandatory hold** (the refusal fence or spent or pending state of B.3.6, an outstanding-uncertain
  classification, or any refusal Part B requires) remains effective until it is affirmatively classified through
  separately authorized observe-only AD6. Cancellation alone, a historical late confirmation, a matching restored
  record, the return of connectivity, expiry, or the mere absence of an outstanding record never clears it. Any
  corrective mutation, protective action or retirement requires its own exact applicable authority and eligibility.
- A same-scope, conflicting or successor admission, including continuation of the remaining schedule, requires a
  fresh authorization and is admitted only when **all** of the following are affirmatively established:
  1. execution exclusion of the earlier operation (B.7.2);
  2. settlement of every operational obligation of the earlier operation (B.7);
  3. predecessor closure and the candidate's eligibility, established independently (D4-46X).

  An earlier operation whose dispatch right was released or claimed, including one whose authority medium was
  attached but never started, and one whose release order is uncertain, is subject to all three conditions;
  execution exclusion alone, including after detachment, never establishes settlement (B.7, B.7.2). Execution
  exclusion includes later starts prevented, any active medium handled, exact identity corroborated and the relevant
  executor positively excluded (B.7.2). A historical evidence uncertainty may remain only after operational
  settlement has been affirmatively established, and it is disclosed (B.7). A fresh release of remaining eligible
  scheduled work uses fresh authority, a fresh attended release and new claims, and never replays or reuses an
  earlier claim.
- **AD6 reconciliation is observe-only.** It classifies, and never mutates. Any corrective mutation requires separate
  fresh exact authority (D4-46AL; B.11).
- A safe refusal is not a recovery. A recovery is recorded as such only with affirmative exclusion and settlement
  evidence (D4-46AL).

**B.9.1 Currentness across restoration (D4-48).** This clause states required outcomes. It selects no mechanism.
1. **Independent history.** Complete, discoverable, independently trustworthy history and outstanding-operation
   knowledge are preserved outside the restoration domain of the affected execution and authority state. The record
   distinguishes pending or uncertain authorization and accounting, released and dispatched work, effective
   withdrawal, exclusions, mandatory refusal and affirmative settlement.
2. **Established before reliance.** Independent knowledge of pending and outstanding operations is established
   before any decision that can result in governed effects relies on it. Failure to establish or observe that
   knowledge authorizes no dispatch and no ordinary progression. The absence of a positive independent record is not
   evidence that earlier work did not occur. A pending reservation or a record of intended action is not positive
   dispatch authority.
3. **Strongest hold persists.** The strongest applicable hold remains effective across restoration. This includes a
   local restriction lost through host or guest storage restoration, interrupted reconciliation, ambiguous updates,
   and restoration of an authentic, matching older history. Recovering a matching or apparently consistent state
   never clears a prior mandatory hold. Positive release requires independently current, authenticated, complete
   history and applicable settlement. Missing, inaccessible, ambiguous or conflicting continuity refuses.
4. **Operation-level currentness.** A currentness mechanism may be bounded to the operation, rather than automated
   for every constituent transition, **only** where it is demonstrated that the following actually compose:
   - prevention of unauthorized and repeated effects; and
   - trustworthy authoritative ordering, history and reconciliation.

   A local hash chain, duplicated volumes in the same rollback domain, or voluntary executor self-restraint is not
   sufficient. Permission to consider an operation-level mechanism is not a finding that one satisfies this clause.
5. **No restored authority.** No saved-state resume, automatic restoration of active authority or silently restored
   live execution is permitted. Owner-directed or administrative restoration never restores execution
   authorization, even where every restored local byte is authentic, and a refusal lost through local restoration
   still blocks.
6. **Planned restoration.** Planned host restoration requires, in order:
   - a controlled administrative stop and containment, with independently recorded outstanding status;
   - attended reconciliation (observe-only AD6); and
   - a fresh release before further ordinary work.
7. **Inadvertent restoration.** Foreseeable inadvertent host or guest restoration, and restored or copied-back state,
   refuse safely. An environment that can invisibly restore a live positive execution context without an established
   preventive boundary is not eligible until the risk is prevented, or until it is expressly returned for owner
   disposition. Deliberate administrative bypass is excluded from the threat model (B.1.1); accidental rollback is
   not.
8. **Mechanism neutrality.** This clause permits controlled non-resumption. It mandates no machine-maintained
   per-constituent remote ledger and no external provider. It does not establish that any simpler continuity
   arrangement exists. If no mechanism demonstrably satisfies this clause and the rest of Part B, the affected
   activity stops; continuity is never waived and voluntary host restraint is never substituted (D4-48G).

### B.10 Continuing eligibility

Each continuing requirement keeps its protection at a boundary where an established control enforces it:

| Requirement | Enforcement |
|---|---|
| Executable, script, JDK and configuration identity (Prerequisite 6) | At the admission decision where applicable and at the point of use (B.4.3), protected by the Windows application directory protection of Prerequisite 8 and the guest's protected installation layout. A mismatch refuses or stops the operation. |
| VM, guest, enrolled machine and medium identity | At the admission decision, at guest admission (B.4.2) for guest-executed operations, at the host pre-effect verification of a host-executed operation for the originating identities of its inputs where applicable (B.4.4), and at export and cleanup (Prerequisite 6, stage 7). |
| Environment containment (scratch only; no production volume or data; Plan §4.7) | Structurally, by environment configuration established before the admission decision: production data and storage physically or structurally excluded, network configuration protected, and the approved containment continuing through any delay. No verification process has an access path to production resources, unrelated host data or unauthorized installations; only explicitly eligible verification resources are used (B.1.1). A configuration change during an admitted operation is an exception (B.8). |
| Resource limits (Prerequisite 8) | **Preventive**, under B.10.1. |
| Custody before export completion and cleanup (Prerequisite 8, D4-46AO) | Preventive preconditions, continuing through actual removal (B.11.3). |
| Exact source, target, object and population binding; mutation protection of verification resources | Maintained through all material effects, point of use, completed verification, publication and any later reliance. Preventive, except the narrow detective exception of B.10.2. |
| Authority time restriction (where imposed), release authority and withdrawal | At the logical admission decision (B.3.4) or the step release decision (B.11.2) only. Not re-evaluated at the physical initiation of an admitted or released effect. |
| Product protections | The product's own mechanisms at their own boundaries. Unchanged. |

No continuing requirement in the Gate B documents is to be read as requiring that authority, time-restriction or
withdrawal state be re-evaluated at the physical initiation of an effect within the scopes of B.1. Every other
continuing requirement keeps its protection through that delay.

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

**B.10.2 Narrow detective-protection exception (D4-48).** Prevention is required for any unauthorized or wrong-target
mutation that could:
- damage a protected resource;
- affect authority or enable subsequent work;
- create indistinguishably false evidence;
- defeat mandatory custody; or
- otherwise cause harm that cannot reliably be detected and rejected before reliance.

The protected installation layout, actual executable and input identity, and approved containment are preserved.

Within the owner's prospective policy disposition D4-48F(7), a design may use detective rather than continuous
preventive mutation protection **only** for a specifically identified disposable intermediate object or operation
within structurally confined synthetic verification resources. All of the following must be demonstrated together,
and the classification must be independently reviewed (B.0):
1. the effect itself lies within a safe permitted resource boundary;
2. no protected resource or authority is exposed;
3. all relevant interference, including any material change between verification and use, is reliably detectable
   before any enabling reliance;
4. rejection is enforced, no valid-looking substitute can be credited, and invalid or adverse output remains
   recorded; and
5. any repetition is newly authorized and released.

Transient interference that can be reversed before a later observation does not satisfy this exception. Nor does
interference that can create indistinguishable false producer evidence. A checksum can support content identity; it
does not independently prove origin or truthful generation. If the classification or the detection cannot be
justified, prevention is retained or the operation refuses. A mutation that was unsafe is never classified as
harmless after the fact.

**No detective concession applies to** any of the following:
- mandatory preventive nonreplay (B.4.2, B.4.4, B.4.5);
- authorization, release or withdrawal;
- wrong-target writes outside the permitted safe scope;
- material evidence that enables progression;
- the resource ceiling, floor, headroom and active-guest limits (B.10.1);
- productive input authenticity and actual executable authenticity;
- direct-entry refusal and truthful origin of enabling completion evidence (B.4.5);
- production isolation (B.1.1);
- continuing custody or destructive eligibility (B.11.3);
- product protections and formal evidence requirements (B.6).

Risk classification never permits retrospective-only enforcement of B.10.1. An incomplete or invalid attempt may
cost time and disposable resources. It never becomes successful evidence merely because a later run passed (B.6).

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

The revised AD2 route defined by B.3, B.4 and B.9.1 (B.0) is **not active** in any persistent path until its
dependent controls are composed, independently reviewed, empirically qualified where applicable and separately
released. Those controls are:
- attended release, serialization and dispatch (B.3, B.4.1);
- guest and host preventive nonreplay (B.4.2, B.4.4) and legitimate execution ownership (B.4.5);
- execution exclusion and recovery (B.7, B.9) and independent continuity across restoration (B.9.1);
- the applicable resource and custody controls (B.10.1, B.11.3); and
- any classification relied on under B.10.2.

Until then:
- an incomplete replacement route is disabled, unavailable or synthetic-only, or held in an equivalent fail-closed
  intermediate state that is itself testable;
- the existing active-path safeguards, including existing guest-side expiry re-evaluation and the existing
  owner-pin observation, remain in force on the existing path;
- no weaker direct-entry route through legacy, test or historical code, a historical record or an old mode reaches
  a governed effect;
- guest expiry re-evaluation is removed only from the qualified revised AD2 path, and no check that still serves a new
  admission or an unrelated authority domain is removed;
- reuse of existing code is reviewed under its actual conditions and is never presumed to work unchanged.

Implementing or independently reviewing any single increment releases no persistent operation. Persistent use remains
on hold until the applicable composed controls and prerequisites are affirmatively qualified and separately released.

### B.13 Policy discriminators for the revised route (D4-48)

The following abstract distinguishing outcomes are minimum requirements of the revised route. They are additional to
B.3.7 and to every existing acceptance criterion. They are not executed traces, implementation tests, empirical
criteria or a closure record. They replace none of the 24 historical analytical cases or their recorded results (21
PASS, 3 FAIL: C12, C21 and C22; 0 NOT VERIFIED). A later design assessment crosswalks the original cases, retains
every controlling positive and negative property, and identifies and justifies any revised expectation only on the
qualified revised route.

| ID | Distinguishing pair or case | Required outcome |
|---|---|---|
| QD-01 | Valid attended approval and eligible live release, versus a cached historical record or direct automated replay | Only a valid attended one-use release can proceed. |
| QD-02 | Record stating explicitly that no AD2 time restriction is imposed, versus a malformed or missing time field, versus specified qualified inclusive bounds | The first is eligible on all other facts and confers no standing, repeated or unattended permission; a missing or malformed field refuses; an imposed window is honored with its uncertainty. Existing-route timing is unchanged. |
| QD-03 | Earlier check at 27 s and decision at 35 s with a required expiry of 30 s, versus a valid in-window decision with late durable accounting | The first refuses. The second may dispatch only after durable accounting, and the delay is reported. The lower-endpoint uncertainty negative case is preserved. |
| QD-04 | Effective withdrawal first, versus a request only, versus effective withdrawal after release | One authoritative ordering. No fabricated earlier or later release. |
| QD-05 | Cancellation before any constituent, versus medium release or claim with no VM start, versus ambiguous order | Never-dispatched only in the first. The latter two are outstanding. Uncertainty stays held. Exclusion and settlement remain separate. |
| QD-06 | Confirmed normal accounting, versus accounting uncertain at loss followed by an apparently matching late confirmation or a cancellation | The legitimate positive path remains possible. Uncertainty requires authoritative observe-only AD6 and a fresh release, never reuse or cancellation alone. |
| QD-07 | Local refusal lost after restoration or power loss, followed by current-looking bytes or connection, versus an uninterrupted known safe state | No positive authority is granted on local equality. Independent currentness and persistent refusal are required. A prior hold is never silently lost. |
| QD-08 | Lost live context, VM restore, reboot, copy or direct entry, versus a fresh eligible independently controlled operation | No reconstructed or replayed positive effect. A fresh eligible release can run. |
| QD-09 | Release facts actually applicable, versus a same-value change and revert, or a wrong use-time target or configuration | Relevant currentness or stability and the exact target are proved before the governed effect, or the operation refuses. The immutable owner record and ordered authority changes are not proof of other mutable facts. |
| QD-10 | Non-recording guest operation, versus a recording constituent lacking its own attempt claim, versus a host-only export of guest input | The first needs operation-level and dispatch-level nonreplay. The second refuses. The third needs a separate host release, binding and origin, and no guest medium is fabricated. |
| QD-11 | Genuine producer and correct completion, versus a direct forged register or outcome, a swapped export source or a false but matching digest | Only attributable correct completion may enable a later stage. Actual unauthorized or wrong protected-target mutation is prevented. |
| QD-12 | Detectably corrupted confined non-enabling temporary output, versus undetectable transient substitution or an enabling marker | The temporary output is rejected and preserved without credit. The latter is prevented, or the operation refuses. An unsafe mutation is never classified as harmless after the fact. |
| QD-13 | Exclusion established with an outstanding external job, versus all operational obligations settled with a historical timestamp uncertain | The first blocks. The second may allow fresh eligible work, with the historical uncertainty disclosed. |
| QD-14 | Resource admission with 37 GiB free, a possible 5 GiB effect and a competing 4 GiB allocation | The 30 GiB floor is enforced: one of the two is denied, or the admission refuses. Retrospective-only protection is insufficient. |
| QD-15 | Required independent retained copy lost before or during a destructive effect, versus a protected, verified independent population | Further removal is prevented on loss. Only an exact, separately eligible step is permitted. |
| QD-16 | Valid normal positive run, a frozen product concurrent-service proof and evidence collection, versus an incomplete harness, a failed proof or an unplanned retry | Product concurrency and valid routine progress are supported. Formal classification is truthful. There is no automatic retry and no synthetic substitution. |
| QD-17 | Owner or control channel unavailable, independent currentness ambiguous, an unsettled predecessor, or the administrative operator absent | New ordinary release is withheld and history is preserved. Separately authorized protective acts remain possible. There is no autonomous new work. |
| QD-18 | Revised route incomplete; direct invocation of the legacy or revised mode | The revised persistent route is unavailable. Existing expiry and other safeguards remain active. There is no bypass through an old mode or a historical record. |

These discriminators grant no qualification, closure or readiness credit.

## Part C. Hosted formal execution (D4-49)

### C.1 Scope

Part C governs domain HF (B.2): formal Gate B execution of the frozen schedule on the disposable GitHub-hosted cells
of D4-37 AU-4, and the separately authorized commitment and preservation of its sanitized evidence (C.6). HF is not
an AD2 operation and belongs to neither route of B.0. B.3–B.5 and B.7–B.13 do not apply to it as such; C.5 states the
B.4.5 outcomes that apply. Nothing in Part C relaxes any requirement of Part A or Part B for a persistent operation,
and any actual persistent preparation operation remains governed by Part B under its own authorization. Hosted
execution uses no owner host, owner credential or owner storage. No production resource, genealogy data or other
sensitive data is used anywhere in HF, including commitment and preservation (Plan §4.7).

### C.2 Applicable requirements

At the exact formal commit, and per case and per cell:
- the Gate B Plan, §§4–9, including §7 eligibility;
- AU-4, AU-6 and AU-10;
- Prerequisites 1–5;
- Prerequisite 7, as qualified for HF;
- from Prerequisite 8, only the verification of protected Windows application executable directories through
  privileged use, on each hosted Windows cell;
- B.6, as applied by C.5;
- the Architecture C boundary contract (Draft 8) and every hold recorded in the Plan and the owner decisions.

A prerequisite not verified is recorded NOT RUN and the dependent execution does not start.

### C.3 One attended authorization per exact formal run

AU-9 is granted per formal run. Each formal run requires its own attributable, attended owner authorization. The
authorization binds:
1. a unique run-authorization identity;
2. the full executable commit SHA;
3. the cells;
4. the exact frozen schedule (items and cases), which contains no shakedown filter;
5. the expected execution period and the identity of the preservation destinations (identification only; C.6).

The owner releases it deliberately after observing the exact commit. A schedule that must be split across runs has one
authorization per run. An authorization is used once. A repeated attempt of the released run, including a platform
re-run or resume, and any reuse of its authorization, including where its consumption is uncertain, refuses. A
genuinely new run, including one at the same commit, requires its own distinct attended authorization, issued after
any required C.4 classification of earlier attempts.

**Design acceptance requirements.** The mechanism is selected at the separately released hosted-readiness increment.
Its design checkpoint and implementation review must demonstrate each of the following:
- **DA-1.** A run that lacks a current, matching, unconsumed authorization refuses before the first proof effect, at
  every actual direct and alternate entry (workflow, job, manual dispatch, re-run or direct runner invocation). A
  push, a re-run or a manual dispatch never supplies one.
- **DA-2.** One-use binding distinguishes a **repeated attempt of the released run** (including a platform re-run or
  resume), which refuses, from a **genuinely new run against the same commit**, which proceeds only with its own
  distinct authorization. A second run under an already consumed authorization refuses, and an authorization whose
  consumption is uncertain is treated as consumed, even when the first run's outcome is unknown.
- **DA-3.** A different commit, cell set or schedule, a shakedown filter, or a decision-level record without a run
  identity refuses.
- **DA-4.** Consumption is established preventively before the first proof effect. It does not depend on locally
  restorable state, on voluntary restraint or on attendance alone. Reverting or re-pushing records cannot restore an
  unconsumed authorization.
- **DA-5.** The mechanism does not depend on a paid GitHub feature or on paid capacity. A platform feature is used only
  where it is available to the repository at no incremental cost. Its absence leaves DA-1 to DA-4 satisfied.
- **DA-6.** The attribution and integrity of the authorization rest on stated repository permissions and the
  platform's server-side run record. The basis is reviewed and is not credited as E-16.
- **DA-7.** Each requirement has a discriminating negative control, executed without proof execution.

### C.4 Supervision, interruption and replay

The owner observes the run to completion. There is no automatic retry. A cancelled, interrupted, timed-out or
infrastructure-failed run, or a run with uncertain state, is classified by attended, observe-only review of the run
record and its outputs before any further authorization. It is never resumed. Further work is a genuinely new run
under its own distinct authorization (C.3), which may be at the same commit. Platform re-runs and resumes are refused
under C.3 and are never credited. Every earlier attempt is preserved (C.6).

### C.5 Formal evidence and provenance

B.6 applies to HF, with "valid admission" read as "a matching valid run authorization under C.3". The per-run SHA-256
manifest is emitted to the platform's server-retained run record and written into the evidence artifact. Committed
evidence is verified against both, and against a platform artifact digest where one is available at no cost.

**Execution ownership (B.4.5 outcomes carried into HF).** Only the authorized components of the authorized run, at
the bound commit and with the bound inputs, may cause the bound proof effects. Every actual direct and alternate
entry refuses an unauthorized or replayed proof effect before it occurs (C.3 DA-1). Evidence is relied on as formal
evidence only where the actual legitimate producer, the bound inputs (commit, cells, schedule and AU-6 artifacts)
and truthful completion are established before reliance. Digest or manifest agreement, a matching authorized run,
correlation, matching strings and harness self-report are each necessary where required and never sufficient: an
output substituted inside an authorized run is not formal evidence. The hosted-readiness design checkpoint and
implementation review demonstrate this basis with discriminating negative controls (DA-7). The persistent admission,
authority-medium, guest and recording-attempt claim, dispatch-right and host-guest coordination mechanics of B.3 and
B.4.1–B.4.4 do not apply to HF.

Evidence produced outside a matching valid authorization, evidence whose producer, inputs or completion are not
established under this clause, and evidence from a refused or replayed run is never formal evidence. It is preserved
and classified as adverse or invalid, and it never becomes successful evidence because a later run passed (B.6).

### C.6 Preservation

All attempts are preserved, including adverse, invalid, interrupted and refused attempts, with their evidence and run
logs, before the platform's artifact or log retention expires. Preservation is separate from hosted execution:
- sanitized evidence (no secret, credential, production or other sensitive data) and run logs are committed to the
  repository under AU-10;
- they are copied, with verification, to a second independent preservation location approved under AU-10, by a
  separately authorized, non-destructive preservation step.

The hosted run and its runner have no access to that location. Naming a destination in a run authorization (C.3
item 5) or a schedule grants no access, credential or destructive authority to anyone. No formal evidence or run
record is deleted before the owner's Gate B disposition. HF has no destructive step. Any actual persistent
preparation operation remains governed separately (Part B).

### C.7 Proof dependencies and deferred populations

For each Proof 1 binding case on a hosted cell, the V-H prerequisite is V-H (1)–(4) PASS on that cell, in the same
execution, at the tested commit. This is an explicit Plan §7 exemption. V-H is never reported PASS on that basis. The
following are recorded NOT RUN in HF, with their contract fail-closed routes in force:
- V-H (5) and (6);
- D-8;
- B-7 persistent schedules;
- the Windows Proof 2 (g) real stalled copy;
- AU-7 items;
- any binding case whose observation depends on identifier stability across reboot, service restart, OS update or
  clone.

Windows Proof 2 (b) runs only as the labelled Java seam (OD-R5).
