# D4-46 Assignment 5 commission (preserved)

> **Preservation note (builder; not part of the commission).** Below the rule that follows is the complete
> owner-authorized D4-46 Assignment 5 commission as the owner delivered it to the primary builder on 2026-12-16. It is
> preserved under its §23.3 so that Assignment 6 can inspect the authoritative commission and its completion criteria.
>
> The commission reached the builder as one message. The text arrived as a run of pasted segments containing two
> complete, identical copies, and the segment boundaries fell at arbitrary points, including mid-word. The builder joined
> the segments and compared the two copies against each other. Where a boundary fell inside a word or a line, the
> continuous text of the other copy was used. No sentence, list item, value or heading was added, removed, reordered or
> reworded. Markdown structure (headings, lists, the table and blank lines) follows the received text.
>
> No byte-exact original file was supplied, so this document's own committed identity, recorded in
> `PHASE-4-DECISIONS.md` and the Assignment 5 completion report, is the preserved identity.

---

# Genealogy Archive System
## D4-46 — Assignment 5
### Concentrated Preparation-Control Subsystem Design Revision

**Assigned agent:** Claude Code — Primary Builder  
**Independent reviewer:** Codex  
**Authorization:** Owner-approved bounded design revision and documentation-only publication  
**Implementation authorization:** NONE

---

## 1. Explicit owner authorization

The project owner has approved all recommendations for D4-46W through D4-46AH.

Proceed with Assignment 5.

You are authorized to:

- Record the approved owner decisions.
- Preserve the Assignment 4 independent review report byte-exactly.
- Preserve this Assignment 5 commission and its completion criteria.
- Revise the proposed Preparation-Control Subsystem Design.
- Update the associated design traceability, readiness inventory and issue documentation.
- Prepare the external builder completion report.
- Create and publish the bounded documentation-only commits specified below.

You are not authorized to implement any proposed mechanism.

The revised design must remain:

**PROPOSED DESIGN — NOT APPROVED FOR IMPLEMENTATION**

Assignment 6 remains on hold pending owner assessment of your completed revision and explicit release of the independent review commission.

---

## 2. Purpose

Correct all seven design findings identified by the D4-46 Assignment 4 independent review.

Produce one coherent revised subsystem design that:

1. Establishes guest-verifiable launch activation before evidence-producing effects.
2. Establishes exclusive live execution and recovery ownership.
3. Establishes complete authority and resource commitment at actual effect boundaries.
4. Establishes exhaustive predecessor history and interruption-safe final closeout.
5. Establishes continuing independent evidence custody throughout retirement.
6. Establishes authoritative durable journal and interruption semantics.
7. Establishes complete cross-language record contracts and enrolment receipt binding.

Do not treat these as seven unrelated documentation patches.

Resolve their shared interfaces, ordering, authoritative state, interruption semantics and enforcement dependencies.

Retain closed-scope succession as the candidate design basis.

Retain Architecture C with its specified conditions.

---

## 3. Exact repository baselines

Repository:

`Rebowitz/GenealogyArchiveSystem`

Local repository:

`F:\GitHubRepositories\GenealogyResearchArchive`

### 3.1 Accepted governing baseline

Branch:

`origin/phase-4`

Commit:

`b2cbd5836e9a761e9a971c76abb035cea06a5740`

### 3.2 Accepted feasibility administrative baseline

Commit:

`d36e32485e6d6a46ff6fad11598bda9b73cc21a7`

### 3.3 Assignment 3 administrative commit

Commit:

`cb6faed71f384a71cb12e0594edc79bfbd2f4f01`

### 3.4 Assignment 3 proposed design commit

Expected starting feasibility branch head:

`bbbf2099f5756959a3be36acaf9ee559a6db3f4e`

Branch:

`origin/phase-4-gate-b-feasibility`

The owner accepts the independently verified administrative and deliverable population of the Assignment 3 commits.

The owner does not accept the original proposed design as an implementation specification.

### 3.5 Executable baseline

Commit:

`f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`

All executable paths must remain unchanged.

### 3.6 Main and divergent local branches

Published main:

`20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`

Previously verified local main:

`0b8f32b61947f38c1190c2d1acb6d4e9e8540d35`

Previously verified local phase-4:

`776af970c506a22314938f1a5397341709d1574f`

Do not reset, reconcile, merge, rebase or otherwise modify these divergent local branches.

Use the existing isolated feasibility working tree where appropriate.

Verify all starting references and working-tree status before editing.

Stop and report unexpected baseline movement, uncommitted changes or incompatible repository state.

---

## 4. Required source materials

### 4.1 Original proposed design

At commit `bbbf2099f5756959a3be36acaf9ee559a6db3f4e`:

`docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`

Expected identity:

- Git blob: `1c8b8ab3bdde3abe3c59c45997da580603e5b86d`
- Length: 183,205 bytes
- Lines: 1,983
- SHA-256: `ceddc264e3f0c21a2e43011392233d5a7b83f17713d1024c9b2b6e08167ed1e7`

### 4.2 Assignment 4 independent review

Required external source:

`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-46-Assignment-4-Independent-Subsystem-Design-Review.md`

Expected length:

61,561 bytes.

Expected SHA-256:

`934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`

Original Codex output location, if the owner has not yet copied the report:

`C:\Users\Robert B. Andrews\Documents\Codex\2026-12-07\files-pasted-by-the-user-genealogy\outputs\Gate-B-D4-46-Assignment-4-Independent-Subsystem-Design-Review.md`

Verify the exact bytes before relying on or preserving the report.

If neither accessible copy matches the expected identity, stop before modifying the repository.

Do not reconstruct the report from a terminal summary.

Read the complete report, including all seven findings, record-by-record analysis, transition analysis, scenario assessments, acceptance-test deficiencies, owner decision recommendations and empirical prerequisites.

### 4.3 Assignment 3 builder report

`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-46-Concentrated-Subsystem-Design-Review-Report.md`

Expected length: 23,511 bytes.

Expected SHA-256:

`464825fe0c7edc2f3268efce5754b1c81ecc8abd88dddb8544587e47c2e91e27`

### 4.4 Accepted governing documents

At the accepted governing commit, inspect:

- `docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`
- `docs/PHASE-4-WP1-GATE-B-PLAN.md`
- `docs/PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`
- `docs/PHASE-4-DECISIONS.md`

Expected governing document identities:

| Document | Git blob | Bytes |
|---|---|---:|
| Contract Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 |
| Plan Revision 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 |
| Execution prerequisites | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 |
| Governing decisions | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 |

### 4.5 Preserved independent reports and related records

Inspect the applicable preserved versions of:

- D4-45 Independent Corrective Work Review.
- D4-45 Revision 5 Governing Incorporation Proposal.
- D4-46 Assignment 2 Independent Governing Incorporation Review.
- D4-46 Assignment 2 Focused Independent Reverification Report.
- D4-46 Governing Acceptance Record.
- Owner trust boundary procedure.
- Credential separation decision note.
- Enrolment evidence procedure.
- Readiness inventory.
- Engineering issue register.
- Resource planning and deferred-mechanism records.

Reuse accepted evidence within its established scope.

Do not repeat unaffected historical audits.

---

## 5. Approved owner decisions — D4-46W through AH

Record the following as approved owner decisions dated 2026-12-16.

Preserve their substantive meaning and distinctions between approved requirements, deferred mechanisms and future authorization.

### D4-46W — Independent review acceptance

Accept the Assignment 4 independent verdict of REVISIONS REQUIRED and all seven design findings.

Accept Assignment 3's published administrative and deliverable population within its independently verified scope.

Withhold acceptance of the proposed design as an implementation specification.

Preserve the engineering register unchanged.

### D4-46X — Candidate architecture and succession

Use independently closed scopes as the candidate design basis.

Require:

- One discoverable, durable and authoritative scope history.
- Complete predecessor validation before any successor provisioning effect.
- No adoption of previous attempts, authority, guests or resources.
- Continuing independent custody of previous evidence.
- A single authoritative scope index using existing mechanisms where practical.

A bounded staged campaign index may be proposed if necessary to satisfy these requirements, without introducing unnecessary orchestration infrastructure.

This decision clarifies D4-45D: closed-scope succession may be designed, but cross-generation continuation remains prohibited.

No governing amendment is presently authorized or considered necessary.

### D4-46Y — Launch activation

Final mechanism selection is deferred.

Evaluate:

A. Separately authenticated guest-visible activation after durable attachment settlement.

B. Start as the activation boundary, with enforceable exclusion of all premature guest access and stale-medium paths.

Recommend one complete, enforceable mechanism.

A per-launch medium remains a candidate, not an approved mechanism.

### D4-46Z — Authority freshness and expiry

Require reconfirmation of exact authority before designated effects and at a finite, enforced freshness deadline covering all remaining effects.

On expiry, withdrawal, indeterminate owner state or verification failure, no further effect may begin.

An already initiated effect may be observed through terminal settlement, but that does not authorize another effect.

Defer final numerical selection of:

- Authority freshness interval.
- Admission margin.
- Permitted maximum duration of individual effects.

Propose justified bounds.

Empirical observations may corroborate an enforceable bound but cannot substitute for one.

The original two-hour admission margin is not approved.

### D4-46AA — Unresolved evidence and scoped retirement

Default to retaining unresolved evidence sources.

Any exceptional retirement acknowledgement must identify:

- Exact source.
- Affected attempt.
- Known preserved population.
- Remaining uncertainty.
- Irreversible consequences.

Permit retirement of enumerated local exports and media only after continuing independent custody has been established through each applicable source-removal boundary.

Preserve shared history and outstanding obligations until verified final closeout.

### D4-46AB — Checkpoints and Saved-state policy

Design the minimum preparation lifecycle without Linux checkpoints.

Preserve all existing proof requirements.

Checkpoint-dependent operations remain deferred until separately authorized empirical verification.

Saved-state resume remains prohibited.

Unexpected Saved state must cause safe refusal.

Saved-state discard remains deferred until its exact identity, evidence implications, irreversible effects and host behavior have been established and separately approved.

### D4-46AC — Provision recovery

Design a separate provision-only retirement authority.

Require:

- Positive resource attribution.
- Exclusive recovery ownership.
- Affirmative settlement of outstanding effects.

Name, path and creation-time similarity alone must never authorize deletion.

Ambiguous resources remain preserved pending separately authorized resolution.

Provision recovery remains a prerequisite before live admission-only authority can be used.

### D4-46AD — Enrolment receipt binding

Bind the exact witnessed enrolment receipt and VM/machine identity into owner-approved recording authority before issuance.

Verify that immutable association at host admission, guest admission and export.

Preserve the exact receipt bytes independently.

No evidence-bearing authority may be granted while the association remains unverified.

### D4-46AE — Final closeout and journal recovery

Final mechanism selection remains deferred.

Specify:

- An independently durable final-closeout record surviving retirement of workspace records.
- Exact ordering of preservation, retirement, lock release and final acknowledgement.
- One unambiguous policy for retaining or removing `workspace.id`.
- Exclusive recovery ownership.
- One authoritative journal commitment contract.
- Additive correction records that cannot erase historical evidence or conceal unsettled execution.

Recommend precise final decisions after developing the revised contracts.

Do not approve your own recommendations.

### D4-46AF — Future implementation granularity

Retain one coordinated future corrective implementation assignment, with internal package milestones and an independent review of the complete production composition.

This is approval of future development methodology only.

It does not authorize implementation.

### D4-46AG — Bounded design revision

Authorize Assignment 5 to produce one concentrated design revision addressing all seven independent design findings.

Require canonical contracts, complete schemas, worked end-to-end traces, revised lifecycle models, discriminating tests, updated owner decision recommendations, exact independent report preservation and documentation-only repository changes.

Authorize the bounded documentation publication described in §24.

### D4-46AH — Focused independent re-verification

Approve focused independent re-verification as the subsequent review stage.

The next independent review will address all seven design findings and affected dependencies without repeating unaffected portions of Assignment 4.

Assignment 6 requires a separate explicit release after owner assessment of Assignment 5.

Implementation approval remains contingent on successful independent re-verification, resolution of outstanding owner decisions, explicit acceptance of the exact revised design and separate implementation authorization.

---

## 6. Design revision methodology

Retain useful and independently supported portions of the original proposal.

Revise affected normative contracts comprehensively.

Do not append contradictory supplementary language while leaving obsolete normative requirements in place.

For every material design change identify:

- Governing requirement.
- Approved owner decision.
- Independent finding.
- Authoritative state.
- Producer.
- Consumer.
- Enforcement boundary.
- Interruption behavior.
- Recovery behavior.
- Verification requirement.
- Remaining empirical prerequisite.

Distinguish:

1. Accepted governing requirements.
2. Approved design direction.
3. Proposed normative mechanisms.
4. Independently verified source behavior.
5. Source-derived failure sequences.
6. Empirical assumptions.
7. Future implementation.
8. Future operational verification.

Use a revised document designation, preferably Revision 2, while preserving the original proposed design identity in the revision history.

Do not change governing Contract Draft 8 or Plan Revision 7.

If a genuine governing conflict is discovered, report the exact conflict and minimum proposed amendment separately. Do not incorporate it.

---

## 7. DR-01 — Guest-visible launch activation

Addresses D4-46-SD-IR-01.

Read the complete independent finding and related IR-04, IR-05, IR-06, IR-13 and IR-14 analysis.

### 7.1 Compare activation alternatives

Evaluate both owner-authorized alternatives.

For each identify:

- Required trusted components.
- Guest-observable facts.
- Host-observable facts.
- Causal ordering.
- Activation authenticity.
- Replay prevention.
- Revocation and expiry behavior.
- Host and guest interruption behavior.
- Required host boot controls.
- Required empirical evidence.
- Implementation complexity.
- Security and operational consequences.

A third alternative may be evaluated only if materially justified.

Recommend one complete mechanism.

Do not combine incompatible assumptions from different alternatives.

### 7.2 Resolve attachment-before-settlement

Explicitly resolve this sequence:

1. Host commits LAUNCHED.
2. Host builds the authority medium.
3. Physical attachment succeeds.
4. Host fails before durable ATTACHED settlement.
5. Guest obtains access to the medium.

The revised contract must refuse evidence-producing activity unless the guest can establish the required activation condition.

Possession of bytes created before attachment settlement is not proof of a later host settlement.

If the selected design relies on start as activation, specify how every premature boot/access path is excluded, including supported operator actions, automatic start behavior, stale attachments and recovery.

Do not assume those exclusions exist without defining their enforcement and empirical prerequisites.

### 7.3 Exact launch lifecycle

Define authoritative records and state transitions for:

- Registered.
- Medium built.
- Attached but unsettled.
- Attachment settled.
- Activated.
- Running.
- Stopping.
- Stopped.
- Terminal.
- Interrupted.
- Ambiguous.
- Retired.

These labels may be consolidated or renamed where justified, but their distinct facts must remain representable.

Define what makes a launch consumable.

Define the exact launch-terminal condition.

A launch is not necessarily terminal merely because all currently registered attempts are complete.

### 7.4 Replay and phase ownership

Specify refusal or supported behavior for:

- Coherent stale medium.
- Closed launch with an unconsumed attempt.
- Reattached medium.
- Replaced authority generation.
- Guest restart.
- Guest reboot.
- Restored guest.
- Saved state.
- Direct recorder invocation.
- Direct phase invocation.
- Duplicate invocation.
- Concurrent phase claims.
- Cross-launch phase splicing.
- Missing or unsuccessful predecessor phase.
- Interruption after claim but before first output.

Require exact launch, attempt, phase and current execution identity.

Establish durable exclusive phase ownership before every first evidence-producing or operational effect.

Cover auxiliary directory/log creation and freeze/unit effects.

### 7.5 Guest authority freshness

Define how guest admission and subsequent guest effects observe expiry, withdrawal and activation retirement.

If an offline guest cannot obtain a current fact, do not describe it as continuously verified.

Specify a bounded enforceable guest authorization model or fail-closed restriction consistent with D4-46Z.

Do not silently weaken the accepted authority requirements.

---

## 8. DR-02 — Exclusive execution and recovery ownership

Addresses D4-46-SD-IR-02.

### 8.1 Separate live exclusion from durable history

Define distinct mechanisms for:

- Exclusive live executor ownership.
- Durable transition identity and recovery marker.
- Delegated execution.
- Authoritative effect intent.
- Outstanding external task ownership.
- Recovery eligibility.
- Unique reconciler ownership.
- Conditional release.

A persistent marker is not itself a live exclusion mechanism.

Specify the actual proposed operating-system or equivalent exclusion primitive, its lifetime and its cross-language use.

### 8.2 Cross-language execution ownership

Define how Java and PowerShell participate in one transition without allowing two independent callers to acquire effect authority.

Specify:

- Owning process.
- Handle or ownership lifetime.
- Child/delegated invocation identity.
- Authentication of delegation.
- Allowed operations.
- Revocation.
- Process exit.
- Host interruption.
- Ownership transfer, if supported.
- Recovery acquisition.

Do not rely solely on knowledge of a transition identifier or marker contents.

### 8.3 Outstanding external tasks

Distinguish:

- Caller termination.
- Command return.
- External task completion.
- External task failure.
- External task cancellation.
- Affirmative inability of the task to act further.

An unchanged resource is not proof that an asynchronous effect failed or never began.

Specify required finality observations for relevant Hyper-V, filesystem and disk operations.

Where affirmative finality cannot be established, preserve ambiguity and refuse conflicting mutation.

### 8.4 Recovery under fresh authority

Define recovery authority that references the original immutable transition without reactivating its expired or withdrawn authority.

Separate:

- Read-only observation.
- Durable recovery recording.
- New mutation.
- Retirement.
- Remainder-plan authorization.

Require exclusive recovery ownership and affirmative retirement of the prior executor and outstanding tasks.

Preserve the original transition and all prior intent/settlement records.

### 8.5 Provision attribution

Specify positive resource attribution when creation may have succeeded before identity registration.

Compare feasible immutable creation-attribution mechanisms.

If attribution cannot be established, preserve the resource and refuse retirement.

Name, path and time alone are insufficient.

Define the safe handling of:

- Interrupted creation.
- Creation before identity append.
- Identity append before subsequent settlement.
- Unrelated lookalike resources.
- Reused names.
- Delayed creation.
- Two simultaneous recovery contenders.

---

## 9. DR-03 — Canonical authority and point-of-effect commitment

Addresses D4-46-SD-IR-03.

### 9.1 Canonical authority tuple

Define one complete canonical authority identity A.

Include every applicable identity and restriction needed to authorize an effect, including:

- Owner-approved record.
- Operation.
- Stage.
- Scope and history.
- Authority generation.
- Host.
- Guest and VM identity.
- Machine identity.
- Schedule or explicit no-schedule shape.
- Execution inputs.
- Medium descriptor or permitted derivation.
- Resource limits.
- Expiry.
- Transition.
- Exact permitted effect population.

Do not reduce equality to a record-digest echo.

Define immutable base fields and any permitted derived fields.

For a medium created during a transition, specify the permitted derivation, actual observed identity and digest binding before its use.

### 9.2 Complete effect inventory

Extend the original source inventory to include all material first writes and alternate/implicit effects identified by Codex.

Cover:

- Initial workspace and ledger bootstrap.
- Directory creation.
- Identity registration.
- VM creation and configuration.
- Disk creation and attachment.
- Setup start and stop.
- Restart.
- Registration.
- Medium construction and attachment.
- Mount and unmount.
- Export copying.
- Receipt creation.
- Plan creation and confirmation.
- Preservation verification records.
- Journal and registry writes.
- Recovery recording.
- Retirement.
- Closure.
- Shared-resource and workspace retirement.

Include relevant indirect effects and asynchronous consequences.

For each effect identify its exact owner, applicable checks, intent record, initiation boundary, observations, settlement and recovery.

### 9.3 Canonical effect commitment sequence

Specify one enforceable sequence covering:

- Exclusive ownership.
- Current exact authority.
- Resource and target observation.
- Applicable freshness.
- Durable intent.
- Final initiation eligibility.
- Effect initiation.
- Actual outcome observation.
- Durable settlement.

Resolve the gap between durable intent and effect initiation.

A durable intent does not authorize initiation after its authority or resource conditions become invalid.

Define the behavior when final eligibility fails after intent was committed but before initiation.

Do not conflate an authorized effect with an already initiated effect.

### 9.4 Finite authority withdrawal exposure

Propose a finite enforced maximum authority freshness interval or equivalent bounded policy.

Cover every effect class, including the final non-VM deletion tail.

Specify:

- Monotonic elapsed-time checks.
- UTC expiry interpretation.
- Clock anomaly handling.
- Owner-channel observation validity.
- Indeterminate response.
- Refresh failure.
- Authority replacement.
- Withdrawal.
- Admission margin.
- Effect initiation deadline.
- Command timeout.
- In-flight effect observation.
- Outstanding task handling.

Distinguish the maximum time during which an effect may be initiated after the last successful owner observation from the time needed to observe an already initiated effect to terminal settlement.

Do not imply instantaneous withdrawal detection between observations.

Provide proposed numerical bounds or clearly identified bounded alternatives, with engineering rationale and empirical prerequisites.

No numerical policy is owner-approved by this assignment.

### 9.5 Resource commitment

Require fresh applicable resource observations before every storage-increasing or potentially storage-increasing effect.

Where proposing a bounded reservation or safe batch, define its actual enforcement and evidence basis.

Include:

- Shared-volume pressure.
- Temporary files.
- Copy amplification.
- Disk expansion.
- Merge transients.
- Accumulated media.
- Incomplete exports.
- Existing retained objects.
- Interrupted operations.
- Headroom.

The transition lock does not reserve storage or exclude unrelated host activity.

Define the trusted-operator quiescence boundary accurately.

Refuse where the required resource bound cannot be established.

---

## 10. DR-04 — Complete predecessor history and final closeout

Addresses D4-46-SD-IR-04.

### 10.1 Authoritative scope history

Define one discoverable durable history that establishes:

- Unique overall history identity.
- First scope.
- Every subsequent provision attempt.
- Every evidence-bearing scope.
- Abandoned provisions.
- Exact predecessor relationships.
- Scope closure.
- Continuing custody obligations.
- Final closeout.
- Authorized additive correction or supersession.

Specify the authoritative expected predecessor population.

Checking only the digests of supplied predecessors is insufficient.

Use existing catalog, ledger or equivalent bounded mechanisms where practical.

Avoid introducing a general orchestration service or unnecessary database.

### 10.2 History bootstrap and survival

Define how the first history identity is created under applicable authority before disposable workspace state is relied upon.

Define where the authoritative history or independently pinned prefix survives.

Explain how the design detects:

- Omitted predecessors.
- Missing prefix.
- Fork.
- Duplicate successor.
- Closure substitution.
- Unrecorded intervening provision.
- False first scope.
- Workspace reuse.
- History rollback.

Do not claim completeness without an independently established completeness boundary.

### 10.3 Schedule-free successor provision

Preserve the accepted no-schedule provision-stage contract.

Specify how a provision-stage approval binds the exact current history and required predecessor closure without introducing recording authority or a record-stage schedule.

Require complete predecessor validation before the first successor provisioning effect.

Do not postpone predecessor validation until enrolment or recording.

### 10.4 Scope closure

Distinguish:

- Retirement effects settled.
- Preservation obligations verified.
- Scope closure eligible.
- Scope closure durably committed.
- Scope closure independently verified.
- Successor provision eligible.

A completed retirement plan is not automatically a committed scope closure.

Define additive correction and supersession without concealing earlier closure records.

### 10.5 Final closeout

Specify an independently durable survivor containing all facts needed to verify final closeout.

Define the exact order of:

1. Complete history verification.
2. Final preservation.
3. External survivor commitment.
4. Exact final retirement plan.
5. Shared-resource retirement.
6. Host-ledger and registry retirement.
7. Transition ownership release.
8. Workspace identity handling.
9. Final closure settlement.
10. Owner acknowledgement.

The ordering above identifies required concerns, not an imposed normative sequence. Revise the sequence where necessary and justify it.

No required verification input may be destroyed before its independently durable replacement is established.

Recommend one unambiguous policy for `workspace.id`.

Demonstrate safe interruption and resumption at every material boundary.

Final closure must remain independently verifiable from retained bytes after disposable workspace retirement.

---

## 11. DR-05 — Continuing independent custody and exact retirement

Addresses D4-46-SD-IR-05.

### 11.1 Separate completeness concepts

Preserve and refine the original seven completeness concepts.

Distinguish:

- Scheduled population.
- Registered and observed attempt population.
- Complete evidence custody.
- Exact export bytes.
- Successful case/proof outcome.
- Independently established preservation.
- Source-retirement eligibility.

Do not treat exported bytes or a complete custody manifest as successful proof.

### 11.2 Entire-population manifest

Define a canonical manifest covering:

- Every registered attempt.
- Attempts with no guest files.
- Interrupted attempts.
- Failed, invalid, inconclusive and deferred outcomes.
- Required members.
- Conditional members.
- Frozen conditions justifying absence.
- Unexpected and duplicate members.
- Raw and sanitized evidence.
- Every export attempt.
- Prior incomplete exports.
- Retry relationships.
- Historical authority.
- Host launch and effect history.
- Identity records.
- Enrolment receipts.
- Reconciliation.
- Retirement records.
- Outstanding source obligations.

Specify exact identity, digest, cardinality and classification rules.

Do not allow retries to erase earlier adverse evidence.

### 11.3 Continuing independent custody

Compare feasible mechanisms for establishing continuing independent custody through destructive effects.

Distinguish:

- Digest equality.
- Complete population.
- Physical destination identity.
- Independent control.
- Durability.
- Availability.
- Retirement authorization.

Resolve the sequence:

1. Destination verified.
2. Retirement plan authorized.
3. Destination disconnects, changes or becomes unreadable.
4. Source removal is attempted.

An earlier successful hash does not prove continued custody.

Define a custody model that protects the last verified copy through the applicable source-removal boundary.

If relying on adjacent re-verification, explain the protection against loss between observation and effect.

Do not claim absolute immunity from arbitrary simultaneous physical failures.

State the supported failure model, independent custody assumptions and required empirical validation precisely.

Where required custody cannot be established, refuse retirement.

### 11.4 Unresolved-source acknowledgement

Default to retain-source.

Any proposed retirement acknowledgement must bind:

- Exact attempt.
- Exact physical source identity.
- Known preserved digests.
- Known missing evidence.
- Remaining unknown population.
- Irreversible consequence.
- Applicable independent preservation facts.
- Exact owner-approved retirement scope.

Distinguish permission to retire an unresolved source from a declaration that its evidence was successfully preserved.

### 11.5 Exact direct and indirect effects

Define the retirement plan grammar for every supported direct and indirect effect.

Include:

- VM unregister.
- Configuration removal.
- Disk and disk-chain effects.
- Checkpoint-related effects.
- Saved-state effects.
- Medium detachment and deletion.
- Local exports.
- Files and directories.
- Enrolment material.
- Shared records.
- Workspace retirement.

For unsupported or unbounded implicit effects, refuse before commitment.

Do not authorize an unenumerated mutation merely because its consequences can be observed afterward.

### 11.6 Minimum supported lifecycle

Use the owner-approved checkpoint-free minimum.

Unexpected checkpoints or Saved state must cause safe refusal unless a separately authorized supported recovery path exists.

Do not enable Saved-state discard.

Do not infer that the absence of planned checkpoint operations eliminates every possible indirect host effect.

---

## 12. DR-06 — Durable journal and interruption semantics

Addresses D4-46-SD-IR-06.

### 12.1 One authoritative commit history

Define one authoritative history for effect intent, initiation where observable, settlement, reconciliation and closure.

Resolve the original R3/R9 mirrored-write ambiguity.

If projections or mirrors remain:

- Identify the authority.
- Define projection order.
- Define consistency checks.
- Define recovery from partial projection.
- Prohibit projections from independently authorizing effects.

### 12.2 Canonical framing and sequencing

Specify:

- Record version.
- Sequence.
- Unique identity.
- Previous-record or prefix binding.
- Canonical byte representation.
- Framing.
- Digest range.
- Required fields.
- Commit semantics.
- Duplicate detection.
- Unknown-version refusal.
- Truncation detection.
- Independent prefix anchoring.

Explain what evidence establishes that the committed population is complete.

### 12.3 Complete but unacknowledged records

Resolve the case where a complete valid record reaches storage but the writer fails before read-back or acknowledgement.

Define:

- Whether the record is authoritative.
- What can be inferred about its commitment.
- Whether an effect may have begun.
- Required recovery observations.
- Whether a later record can be appended.
- Whether a retry is permitted.

Do not require a reader to know an unrecorded historical fact.

### 12.4 Durability model

Distinguish:

- Process-crash survival.
- Operating-system failure.
- Power-loss survival.
- Namespace and directory-entry durability.
- Storage-device guarantees.
- Independent external retention.

File-content flushing, rename and read-back are not automatically equivalent to durable namespace publication.

Specify proposed mechanisms and the exact guarantees they depend upon.

Identify empirical validation requirements separately.

### 12.5 Torn and missing history

Define refusal and recovery for:

- Torn record.
- Complete but unacknowledged record.
- Missing committed prefix.
- Missing final record.
- Conflicting append.
- Duplicate settlement.
- Partial mirror.
- Unknown version.
- Outstanding external task.
- Lost or replaced marker.

Do not erase or silently repair original evidence.

### 12.6 Additive correction

Specify an exact owner-approved correction-record contract.

Bind the correction to:

- Original immutable record or damaged history identity.
- Observed condition.
- Applicable exclusive recovery authority.
- Prior executor/task finality.
- Exact proposed interpretation.
- Evidence supporting that interpretation.
- Preserved original bytes.
- Resulting history state.

Correction must not convert an unsettled live effect into a terminal outcome without affirmative evidence.

Recommend the final journal and recovery mechanism for owner consideration.

---

## 13. DR-07 — Complete cross-language records and enrolment binding

Addresses D4-46-SD-IR-07.

### 13.1 Normative schema catalog

Revise R1–R10 and any required additional record contracts.

For every record define:

- Record name.
- Version.
- Authoritative fact.
- Producer.
- Consumers.
- Required fields.
- Forbidden fields.
- Optional fields and exact absence semantics.
- Field types.
- Cardinality.
- Closed enumerations.
- Identity rules.
- Canonical ordering.
- Encoding.
- Digest range.
- Time representation.
- Path representation.
- Escaping.
- Validation.
- Durability.
- Retention.
- Recovery.
- Compatibility.

Do not use undefined record types or state values in normative transitions.

### 13.2 Cross-language parity

Provide design-level canonical byte vectors for relevant Java, PowerShell and guest consumers.

Include representative:

- Valid provision authority.
- Valid record authority.
- Successor provision.
- Recovery authority.
- Canonical A.
- Launch registration.
- Activation.
- Phase claim.
- Terminal launch.
- Effect intent.
- Settlement.
- Preservation verification.
- Unresolved-source acknowledgement.
- Scope closure.
- Final closeout.
- Correction record.

Include negative vectors for malformed, missing, duplicate, reordered, conflicting, unknown-version and noncanonical fields.

Include relevant UTF-8/ASCII and path encoding cases.

These are specification vectors, not implemented fixtures.

Do not execute product tests.

### 13.3 Legacy handling

Refuse unknown or legacy operative input unless an explicitly supported typed contract has been independently reviewed and owner-approved.

Retain historical bytes for read-only inspection.

Remove the original contradiction suggesting a v1 schedule is provision-stage admissible while provision admits no schedule.

Do not create a compatibility bypass for launch, enrolment or predecessor validation.

### 13.4 Enrolment receipt association

Specify how the exact witnessed receipt and VM/machine identity become immutably associated with owner-approved recording authority before issuance.

Specify the guest-verifiable association.

A host-only receipt reference is insufficient if the guest cannot establish the required binding.

Define verification at:

- Authority issuance.
- Host admission.
- Guest admission.
- Export.
- Independent preservation.
- Scope closure.

Preserve exact receipt bytes independently.

Include refusal for:

- Missing receipt.
- Wrong receipt.
- Swapped receipt.
- Changed bytes.
- Wrong machine.
- Wrong VM.
- Cloned or substituted identity.
- Unapproved authority.
- Missing guest-verifiable association.

Preserve the noncircular witnessed enrolment procedure.

---

## 14. DR-08 — Integrated lifecycle and transition revision

Reconcile all revised record contracts and effect boundaries into one normative lifecycle.

Revise the original scope states, provision recovery states, effect-level states and transition table as necessary.

Do not preserve obsolete state counts merely to maintain the appearance of compatibility.

For each transition define:

- Source state.
- Required authority.
- Required records.
- Exclusive owner.
- Exact preconditions.
- Commitment boundary.
- Permitted effects.
- Required observations.
- Settlement.
- Resulting state.
- Failure state.
- Interruption state.
- Recovery path.
- Prohibited alternatives.

Separate historical facts from current authorization.

Ensure no transition:

- Requires a record that cannot yet exist.
- Consumes an inadmissible schedule.
- Depends on expired authority.
- Allows an uncommitted effect.
- Permits unsafe replay.
- Conceals an unresolved attempt.
- Conceals an outstanding external task.
- Retires required verification inputs prematurely.
- Creates a successor before predecessor closure.

Provide a transition-to-record and transition-to-invariant cross-reference.

---

## 15. DR-09 — Worked end-to-end lifecycle traces

Provide two complete worked positive traces and their interruption branches.

### Trace A — Cold Linux-to-Windows succession

Cover:

1. First history bootstrap.
2. Linux provision authority.
3. Workspace and guest provisioning.
4. Setup.
5. Witnessed enrolment.
6. Exact receipt binding.
7. Record-stage authority.
8. Launch registration.
9. Medium construction and attachment.
10. Durable activation.
11. Guest phase claims.
12. Evidence-producing effects.
13. Terminal launch.
14. Export, including an adverse attempt.
15. Independent preservation.
16. Exact scoped retirement.
17. Durable Linux closure.
18. Complete predecessor verification.
19. Schedule-free Windows successor provision.
20. Windows enrolment and recording.
21. Windows export and preservation.
22. Windows scoped retirement.
23. Final closeout eligibility.

At each step identify the exact authoritative record types, applicable authority, state transition and durable history relationship.

Use clearly manufactured illustrative identities.

Do not create actual credentials, approvals, media, guests or evidence.

### Trace B — Final closeout

Begin with independently verified closed Linux and Windows scopes.

Trace:

- Complete history discovery.
- All continuing custody obligations.
- Shared-resource population.
- Final preservation.
- External survivor.
- Exact final retirement authority and plan.
- Retirement of shared objects.
- Lock and marker handling.
- Workspace identity disposition.
- Final settlement.
- Owner acknowledgement.
- Independent verification after disposable workspace removal.

### Required interruption branches

For both traces include representative failures:

- Before intent.
- After intent but before initiation.
- During external effect.
- After effect but before settlement.
- During journal commitment.
- During independent preservation.
- During retirement.
- During closure.
- During authority replacement.
- During exclusive recovery acquisition.

Demonstrate that no branch silently resumes an ambiguous effect or discards required history.

---

## 16. DR-10 — Invariants, diagrams and scenario walkthroughs

Preserve the original governing invariants I-1 through I-8.

Revise DI-1 through DI-11 and add derived invariants only where justified.

For every invariant identify:

- Governing basis.
- Authoritative record.
- Enforcing component.
- Applicable transition.
- Refusal behavior.
- Recovery behavior.
- Verification method.

Revise all eight diagrams A–H.

Add diagrams where necessary to make the revised activation, live ownership, journal and final-closeout contracts understandable.

Diagrams must agree with normative text.

Reassess all 28 original scenarios.

Preserve useful coverage, update obsolete assumptions and add missing counterexamples.

At minimum explicitly address every concrete failure sequence in the seven independent findings, including:

- Physical attachment before settlement.
- Coherent stale activation.
- Concurrent recorder admission.
- Live task during recovery.
- Two recovery contenders.
- Expired original authority.
- Long non-VM deletion tail.
- Authority rollover after intent.
- Resource pressure after observation.
- Missing predecessor.
- Forked successor.
- Abandoned intervening provision.
- False first scope.
- Final closeout after record retirement.
- Custody loss after initial verification.
- Unrelated lookalike provision resource.
- Delayed asynchronous effect.
- Complete unacknowledged journal record.
- Lost committed prefix.
- Partial mirror.
- Torn journal with outstanding task.
- Wrong guest enrolment receipt.
- Accumulated launch media and incomplete exports.

Each scenario must follow from the revised contracts rather than assume its expected result.

---

## 17. DR-11 — Resource planning and deferred mechanisms

Preserve the accepted limits:

- 140 GiB ceiling: 150,323,855,360 bytes.
- 30 GiB free-space floor: 32,212,254,720 bytes.
- 5 GiB headroom: 5,368,709,120 bytes.
- One active guest.
- Stricter authenticated limits apply.

Preserve and verify the modeled arithmetic:

- Linux: 64 GiB.
- Linux with optional checkpoint: 106 GiB.
- Windows: 118.5 GiB.
- Windows with additional 6 GiB: 124.5 GiB.
- Corresponding ceiling margin: 15.5 GiB.
- Modeled coexistence: 156 GiB or 152 GiB in the stated cases.
- Existing clone scenarios: 188, 192, 200.5 and 268 GiB.
- Conditional child allowance: 19.5 or 13.5 GiB.

Do not treat ceiling margin as actual free space.

Extend the resource model to account for:

- Cumulative launch media.
- Repeated exports.
- Incomplete copies.
- Temporary/promoted overlap.
- Journal growth.
- External survivor material.
- Retained local receipts.
- Copy amplification.
- Interrupted operations.
- Applicable indirect effects.

Define bounded admission or refusal for cumulative growth.

Review all seven deferred mechanisms:

1. Cross-generation continuation.
2. Saved-state resume.
3. Interrupted cleanup.
4. Git-backed durability.
5. Provisioning recovery.
6. Two-schedule final closeout.
7. Enrolment receipt binding.

Preserve approved deferrals.

Distinguish design readiness from actual resource or operational feasibility.

No live storage measurement, acquisition or calibration is authorized.

---

## 18. DR-12 — Discriminating acceptance-test matrix

Reassess all 48 original acceptance-test rows.

Revise or replace inadequate rows and add required coverage.

For each test specify:

- Test identifier.
- Governing requirement.
- Design finding.
- Invariant.
- Production decision path.
- Initial state.
- Inputs.
- Injected observation or fault.
- Expected exact decisions.
- Permitted effects.
- Prohibited effects.
- Required durable records.
- Required retained evidence.
- Recovery expectation.
- Verification class.

Distinguish:

- Pure/manufactured tests.
- Cross-language contract tests.
- Hosted regression tests.
- Future named persistent operational tests.
- Formal Gate B proof evidence.

Test seams may replace external observations and effects only.

Do not allow a fixture to bypass the actual production admission, authority, commitment, classification or settlement decision.

Require explicit absence-of-mutation assertions.

Include fault injection at every material durable boundary.

Require tests that would fail under the original deficient design and pass only when the revised contract is enforced.

Provide an explicit mapping from each independent finding to its discriminating tests.

No test implementation or execution is authorized.

---

## 19. DR-13 — Updated implementation impact and package structure

Retain the coordinated future implementation methodology.

Revise WP-A, WP-B and WP-C as necessary.

Recommended dependency structure:

### WP-A

Canonical records, authoritative journal, live execution ownership, recovery and point-of-effect commitment.

### WP-B

Guest-visible activation, launch/phase ownership, enrolment binding and evidence population.

### WP-C

Continuing custody, exact retirement, complete scope history and final closeout.

The package labels and internal boundaries may be refined where justified.

Specify:

- Dependencies.
- Shared contracts.
- Expected source and test impact.
- Compatibility.
- Historical-read-only behavior.
- Migration of operative formats.
- Safe rollback limitations.
- Internal milestones.
- Package-specific verification.
- Whole-composition verification.
- Required regression scope.

Do not propose rollback that erases newly committed historical records.

Avoid unnecessary new dependencies, services, databases or general orchestration infrastructure.

Identify any additional owner decision required before implementation.

Do not implement any package.

---

## 20. DR-14 — Owner decision recommendations

Reassess all fourteen original SD-DEC decisions.

Map each to its approved D4-46W–AH disposition.

For approved design requirements, demonstrate incorporation.

For deferred mechanisms, provide precise recommendations and remaining dependencies.

At minimum provide decision-ready proposals for:

- Launch activation mechanism.
- Authority freshness policy and numerical bounds.
- Admission margin.
- Effect initiation and duration limits.
- Final closeout survivor.
- `workspace.id` disposition.
- Live execution exclusion mechanism.
- Recovery ownership mechanism.
- Journal commitment and correction semantics.
- Continuing independent custody mechanism.

Distinguish:

- Ready for owner consideration.
- Conditional on another design decision.
- Conditional on empirical evidence.
- Deferred and refused.
- Not ready.

Do not mark any newly proposed mechanism owner-approved.

Do not request owner decisions that merely duplicate already approved requirements.

If alternatives remain unresolved, identify their precise consequences and the smallest next decision required.

---

## 21. DR-15 — Finding-specific correction and closure traceability

Create a design finding correction matrix for:

- D4-46-SD-IR-01 — BLOCKING.
- D4-46-SD-IR-02 — BLOCKING.
- D4-46-SD-IR-03 — BLOCKING.
- D4-46-SD-IR-04 — BLOCKING.
- D4-46-SD-IR-05 — BLOCKING.
- D4-46-SD-IR-06 — MAJOR.
- D4-46-SD-IR-07 — MAJOR.

For each include:

1. Original independent finding.
2. Concrete failure sequence.
3. Revised normative sections.
4. Revised record contracts.
5. Revised transitions.
6. Revised invariants.
7. Revised scenarios.
8. Discriminating acceptance tests.
9. Affected owner decisions.
10. Remaining empirical prerequisites.
11. Builder disposition.
12. Independent verification required.

Permitted builder dispositions:

- DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION.
- PARTIAL DESIGN CORRECTION — SPECIFIED GAP REMAINS.
- DESIGN CORRECTION BLOCKED — SPECIFIED OWNER DECISION OR REQUIREMENT CONFLICT.

Do not declare an independent finding CLOSED.

If a finding cannot be fully corrected, report the actual gap.

Separately reassess future closure criteria for:

- D4-43-IR-02.
- D4-43-IR-03.
- D4-44-IR-02.

All three engineering findings remain PARTIALLY CLOSED.

D4-44-IR-01 remains CLOSED within its accepted historical scope.

The engineering register remains:

- 43 CLOSED.
- 16 PARTIALLY CLOSED.
- 0 OPEN.
- 59 total.

The seven design findings remain a separate review population.

---

## 22. DR-16 — Governing preservation and empirical prerequisites

Preserve:

- Architecture C.
- Gate A acceptance.
- Complete six-field token comparisons.
- Process-identity observation and refusal.
- Fencing.
- Transaction and locking requirements.
- Automatic-takeover protection.
- Proof 2(f) and 2(q).
- AU-5, AU-6, AU-7 and AU-9.
- OD-R5 and OD-R10.
- B-7.
- D-8.
- V-H(6) clone lineage.
- Execution prerequisites.
- Independent retention.
- Windows stalled-copy and native-rename obligations.
- Formal proof eligibility.
- Accepted regression protections.

Preparation remains NOT GATE B EVIDENCE.

Identify every empirical prerequisite that the revised design depends upon.

At minimum address:

- Actual host exclusion primitive behavior.
- Delegated process behavior.
- Hyper-V task observability and finality.
- Host boot and activation controls.
- Filesystem and device durability.
- Namespace durability.
- Independent destination identity and custody.
- Owner-channel latency and secure credential access.
- Clock behavior.
- Resource drift and peak capacity.
- Checkpoint-free lifecycle feasibility.
- Named host/guest identity and medium admission.

For each specify the future observation required, expected acceptance condition and consequence if not established.

Do not perform these observations.

Do not award empirical credit through static reasoning.

No governing amendment is presently required. If a conflict is discovered, stop the affected design choice and report it separately.

---

## 23. Authorized documentation deliverables

### 23.1 Revised primary design

Revise:

`docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`

This must be a complete integrated normative design, not merely a correction addendum.

### 23.2 Preserved independent report

Create:

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`

Preserve the exact 61,561 source bytes.

Expected SHA-256:

`934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`

Add only the necessary path-specific `.gitattributes` entry to prevent text conversion of this report.

Verify the committed Git blob bytes, not merely the working-tree file.

Preserve all earlier independent report bytes and existing attributes.

### 23.3 Assignment 5 commission

Create:

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`

Preserve the complete owner-authorized Assignment 5 commission, including:

- Owner decisions.
- Exact baselines.
- Required work.
- Authorized file population.
- Completion checklist.
- Publication conditions.
- Authorization limits.
- Stop condition.

This document is required so Assignment 6 can independently inspect the authoritative commission and completion criteria.

Preserve the substantive commission without shortening, reinterpretation or omission.

Record its committed identity.

If the complete original commission cannot be preserved reliably from the received instructions, stop before publication and request the exact commission text.

### 23.4 Revision traceability

Create:

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`

Include:

- All seven design finding correction mappings.
- Original-to-revised contract mapping.
- Owner decision incorporation.
- Deferred decisions.
- Acceptance-test mapping.
- Completion checklist results.
- Remaining empirical prerequisites.

This is a traceability document, not an alternative normative specification.

### 23.5 Administrative updates

Update only:

- `docs/PHASE-4-DECISIONS.md`
- `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`
- `docs/issues.md`
- `.gitattributes`, within the report-preservation scope above.

Record D4-46W–AH accurately.

Maintain separate design and engineering finding populations.

Preserve the stale `PersistentGuard.java` comment as a builder observation without a finding ID.

Do not edit the source comment.

### 23.6 Exact permitted file population

The authorized union is eight files:

1. `.gitattributes`
2. `docs/PHASE-4-DECISIONS.md`
3. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`
4. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`
5. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`
6. `docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`
7. `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`
8. `docs/issues.md`

No other repository file changes are authorized.

If additional files appear necessary, report the need before modifying them.

---

## 24. Authorized commits and publication

Use two documentation-only commits on the feasibility branch.

### Commit A — Owner decisions, commission and independent review preservation

Direct descendant of:

`bbbf2099f5756959a3be36acaf9ee559a6db3f4e`

Permitted changed files:

- `.gitattributes`
- `docs/PHASE-4-DECISIONS.md`
- Preserved Assignment 4 independent review.
- Assignment 5 commission.
- Readiness inventory.
- `docs/issues.md`

Record owner decisions and the accepted independent review.

Do not imply design acceptance.

### Commit B — Revised proposed design and traceability

Direct descendant of Commit A.

Permitted changed files:

- Revised primary design.
- Assignment 5 revision traceability.
- `docs/PHASE-4-DECISIONS.md`
- Readiness inventory.
- `docs/issues.md`

Record proposed corrections and recommendations.

Do not mark independent findings closed.

### Publication authorization

The owner authorizes ordinary fast-forward publication of these two documentation-only commits to:

`origin/phase-4-gate-b-feasibility`

Use the one-time `[skip ci]` provision for both authorized commit messages.

This authorization does not extend to any later commit or workflow.

Before publication:

1. Verify exact starting branch and parentage.
2. Verify clean and expected working-tree state.
3. Verify the authorized changed-file populations.
4. Verify no executable or workflow changes.
5. Verify exact report preservation.
6. Verify governing and main references remain unchanged.
7. Inspect applicable workflow triggers and publication restrictions.
8. Verify that ordinary publication with the authorized skip provision is compatible with the current repository conditions.

Do not modify workflow definitions, branch protection, rulesets or required checks.

Prefer one ordinary fast-forward push publishing both consecutive commits.

Do not force-push.

Do not create or merge a pull request.

Do not create a tag.

If publication is blocked or trigger behavior cannot be established, stop before pushing and report the limitation.

After publication:

- Verify exact remote branch identity.
- Verify both commit objects and parentage.
- Observe attributable workflow history for at least five minutes.
- Perform at least six spaced read-only observations covering both exact commits.
- Record observation timestamps and results.
- Inspect relevant event types, not only the ordinary push workflow.

Do not dispatch, rerun or cancel workflows under this assignment.

If an unexpected workflow starts, stop further publication activity and report it immediately, including its identity and current state. Do not initiate further CI activity.

Do not claim historical absence of workflow activity beyond the observed evidence.

Do not alter accepted governing or main branches.

---

## 25. Assignment 5 completion checklist

Evaluate each criterion explicitly as PASS, PARTIAL, FAIL or NOT APPLICABLE, with supporting evidence.

Do not award PASS merely because a section exists.

### Administrative and preservation criteria

**C01.** Exact starting baselines verified.

**C02.** Approved D4-46W–AH decisions recorded accurately.

**C03.** Assignment 4 independent report preserved byte-exactly.

**C04.** Complete Assignment 5 commission and checklist preserved.

**C05.** Earlier independent reports and accepted governing materials preserved.

### Design correction criteria

**C06.** Launch activation alternatives evaluated and one coherent mechanism recommended.

**C07.** Attachment-before-settlement counterexample resolved by the proposed causal contract.

**C08.** Replay, terminal launch, guest freshness and exclusive phase ownership specified.

**C09.** Live execution exclusion distinguished from durable recovery history.

**C10.** Cross-language delegation and unique recovery ownership specified.

**C11.** Outstanding external task finality and conservative recovery specified.

**C12.** Positive provision attribution and ambiguous-resource refusal specified.

**C13.** Complete canonical authority A and permitted derivations specified.

**C14.** Complete effect inventory and actual initiation commitment specified.

**C15.** Finite authority freshness and withdrawal policy proposed, including final non-VM tail.

**C16.** Adjacent resource commitment and cumulative resource bounds specified.

**C17.** Discoverable complete scope history and predecessor population specified.

**C18.** Schedule-free successor provision validated before its first effect.

**C19.** Scope closure distinguished from retirement settlement.

**C20.** Interruption-safe external final survivor and exact closeout ordering specified.

**C21.** Entire-population evidence manifest and adverse retry preservation specified.

**C22.** Continuing independent custody through retirement boundaries specified.

**C23.** Exact unresolved-source acknowledgement and direct/indirect retirement effects specified.

**C24.** One authoritative journal and complete commit/recovery semantics specified.

**C25.** Durability guarantees and empirical assumptions distinguished.

**C26.** Additive correction and missing/torn history refusal specified.

**C27.** Complete versioned cross-language record grammar and canonical vectors supplied.

**C28.** Guest-verifiable exact enrolment receipt association specified.

### Integration and verification criteria

**C29.** Complete revised lifecycle and transition table internally consistent.

**C30.** Worked cold Linux-to-Windows trace complete.

**C31.** Worked final-closeout trace complete.

**C32.** Required interruption branches addressed.

**C33.** Invariants, diagrams and scenario walkthroughs reconciled.

**C34.** Original 48 acceptance-test rows reassessed and discriminating coverage supplied.

**C35.** All seven design findings mapped to corrections and tests.

**C36.** All fourteen original SD decisions reassessed with deferred decisions clearly identified.

**C37.** Implementation package dependencies and regression scope revised.

**C38.** Governing requirements, resource limits and accepted deferrals preserved.

**C39.** Empirical prerequisites explicitly identified without awarding operational credit.

**C40.** Engineering register remains unchanged and design findings remain independently unclosed.

### Publication and final status criteria

**C41.** Only the eight authorized files changed.

**C42.** Exact commit identities, parentage and document identities verified.

**C43.** Authorized publication and workflow-history observations completed, or publication limitation reported accurately.

**C44.** External completion report written and its final byte length and SHA-256 calculated.

**C45.** No unauthorized operation, executable change or additional paid expenditure.

**C46.** All review-related processes terminated and all continuing holds preserved.

A material unresolved design deficiency must remain visible in the checklist and overall disposition.

Do not equate builder completion with independent acceptance.

---

## 26. Required external completion report

Prepare:

`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-46-Assignment-5-Concentrated-Design-Revision-Report.md`

Include:

1. Executive summary.
2. Exact starting baselines.
3. Owner decision incorporation.
4. Independent report preservation.
5. Assignment commission preservation.
6. DR-01 through DR-16 results.
7. Seven-finding correction matrix.
8. Recommended activation mechanism.
9. Recommended exclusive ownership and recovery mechanism.
10. Recommended authority freshness and expiry policy.
11. Recommended durable journal contract.
12. Recommended independent custody mechanism.
13. Recommended scope history and final closeout mechanism.
14. Worked lifecycle trace assessment.
15. Revised record and transition populations.
16. Revised invariants, diagrams and scenarios.
17. Revised acceptance-test population and discriminating coverage.
18. Remaining owner decisions.
19. Empirical prerequisites.
20. Implementation impact.
21. Governing preservation assessment.
22. Engineering finding register.
23. C01–C46 completion checklist.
24. Exact changed-file populations.
25. Commit identities and parentage.
26. Document blob identities, byte lengths and SHA-256 digests.
27. Publication and workflow observations.
28. Remaining limitations.
29. Recommended focused independent re-verification scope.
30. Continuing authorization holds.
31. Final repository and process status.
32. Additional paid expenditure.

Calculate final file identity from the saved bytes.

Do not overwrite earlier reports.

If the preferred external directory is inaccessible, use an authorized output directory and report the actual absolute path.

Do not bypass filesystem restrictions.

Do not add the external completion report to the repository.

---

## 27. Required terminal completion summary

Provide:

- Overall builder disposition.
- Exact reviewed and starting commits.
- DR-01 through DR-16 disposition summary.
- Individual proposed correction status for all seven design findings.
- Recommended activation mechanism.
- Recommended exclusive execution/recovery mechanism.
- Recommended authority freshness policy.
- Recommended journal mechanism.
- Recommended custody and final-closeout mechanisms.
- Remaining owner decisions.
- Revised record, transition, invariant, diagram, scenario and test counts.
- C01–C46 PASS/PARTIAL/FAIL/NOT APPLICABLE totals.
- Engineering register confirmation.
- Governing amendment assessment.
- Exact new commits and remote branch status.
- Revised primary design path, blob, bytes, lines and SHA-256.
- Commission and traceability document identities.
- Preserved independent report identity.
- Workflow-history observation result.
- Actual external report path, bytes and SHA-256.
- Repository and working-tree status.
- Unauthorized operation status.
- Background process termination status.
- Additional paid expenditure.
- Assignment 6 hold confirmation.

Use one overall builder disposition:

**DESIGN REVISION COMPLETE — PROPOSED — PENDING INDEPENDENT RE-VERIFICATION**

or:

**DESIGN REVISION PARTIAL — SPECIFIED GAPS REMAIN**

or:

**DESIGN REVISION BLOCKED — SPECIFIED LIMITATION**

Do not use an independent acceptance verdict.

---

## 28. Authorization limits

Authorized:

- Static source and document inspection.
- Architectural reasoning.
- Design documentation revision.
- Exact report and commission preservation.
- Design-level canonical examples and manufactured specification vectors.
- External completion report.
- The two bounded documentation commits.
- The specified ordinary fast-forward publication.
- Read-only repository and workflow verification.

Not authorized:

- Source changes.
- Script changes.
- Test or fixture implementation.
- Migration changes.
- Workflow changes.
- Product configuration changes.
- Governing branch changes.
- Main branch changes.
- Corrective implementation.
- Implementation transfer.
- Build execution.
- Test execution.
- SQL execution.
- CI dispatch, rerun or cancellation.
- Actual trust verification.
- Credential creation, inspection or modification.
- Owner approval-variable changes.
- Actual enrolment.
- Authority-medium creation or attachment.
- VM creation, start, restart or modification.
- Persistent recording.
- Export.
- Retention operations.
- Cleanup or retirement.
- Clone creation.
- Stalled-copy calibration.
- Storage acquisition.
- Additional paid expenditure.

Do not use live operational activity to resolve a design question.

If an essential design question depends on empirical behavior, specify the required future evidence and safe refusal boundary.

Engineering quality and correctness take priority over speed.

Use included subscription capacity. If usage limits are reached, stop or pause rather than purchasing additional capacity.

---

## 29. Required continuing project status

| Item | Required status |
|---|---|
| Architecture C | RETAINED WITH SPECIFIED CONDITIONS |
| Gate A | ACCEPTED |
| Governing baseline b2cbd58 | OWNER ACCEPTED |
| Feasibility baseline d36e324 | OWNER ACCEPTED WITHIN REVIEWED SCOPE |
| Assignment 2 | COMPLETE AND ACCEPTED |
| Assignment 3 administrative population | ACCEPTED WITHIN REVIEWED SCOPE |
| Original Assignment 3 design | NOT ACCEPTED FOR IMPLEMENTATION |
| Assignment 4 | OWNER ACCEPTED — REVISIONS REQUIRED |
| D4-46W–AH | OWNER APPROVED |
| Assignment 5 revised design | PROPOSED — NOT APPROVED FOR IMPLEMENTATION |
| Design findings | SEVEN — PENDING INDEPENDENT RE-VERIFICATION |
| Engineering register | 43 CLOSED / 16 PARTIALLY CLOSED / 0 OPEN |
| Deferred mechanism decisions | PENDING |
| Assignment 6 | HOLD PENDING EXPLICIT RELEASE |
| Corrective implementation | NOT AUTHORIZED |
| AU-9 | NOT AUTHORIZED |
| Gate B | UNACCEPTED |
| Gate C | NOT AUTHORIZED |
| WP2 | HOLD |
| Persistent operations | NOT AUTHORIZED |
| Implementation transfer | DEFERRED |
| Actual trust and credentials | NOT AUTHORIZED |
| Actual enrolment | NOT AUTHORIZED |
| Actual recording, export, retention and cleanup | NOT AUTHORIZED |
| Clone and real stalled-copy calibration | DEFERRED |
| Additional paid expenditure | NOT AUTHORIZED |

Assignment 5 completion does not approve the revised design, close independent findings, authorize implementation or release any operational hold.

---

## 30. Stop condition

Complete the bounded design revision and authorized documentation publication.

Prepare the external completion report.

Verify the final repository state.

Terminate all review-related background processes.

Return the terminal completion summary.

Then stop.

Do not begin Assignment 6.

Do not begin implementation.

Do not begin operational preparation.

Await explicit owner instructions.

**END OF D4-46 ASSIGNMENT 5**
