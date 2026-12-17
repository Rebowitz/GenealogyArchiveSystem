<!-- Builder preservation note (Assignment 7, 2026-12-16): this file preserves the D4-46 Assignment 7 commission as received in the owner's session message. The message carried the commission five times, split into 207 paste segments that cut words and lines at arbitrary points. The builder joined each copy's segments in order and compared the five copies: they are identical in every non-whitespace character. They differed only in blank lines and line breaks at segment boundaries; each such point was resolved to the majority reading. No word was added, removed or reworded. Exact byte equivalence to the owner's original source text cannot be established, because only the segmented transmission was available. Everything below this note is the commission text. -->

# Genealogy Archive System

# D4-46 Assignment 7

## Bounded Subsystem Design Consolidation and Revision 3

**Assigned agent:** Claude Code — Primary Builder  
**Assignment authority:** Project Owner, D4-46AI–AT  
**Date authorized:** December 16, 2026  
**Execution status:** AUTHORIZED  
**Assignment classification:** Bounded documentation-only design revision  
**Corrective implementation:** NOT AUTHORIZED  
**Empirical verification:** NOT AUTHORIZED  
**Persistent operations:** NOT AUTHORIZED  
**Additional paid expenditure:** NOT AUTHORIZED  

---

# 1. Explicit owner authorization

The Project Owner has approved all twelve D4-46AI through D4-46AT decisions as recommended by the Project Coordinator.

The owner expressly requested:

> Assess my decisions and prepare the complete self-contained Claude Code Assignment 7 if authorized. All existing implementation, operational and expenditure holds remain in effect.

D4-46AS authorizes execution of this bounded design revision assignment.

This commission constitutes the complete execution authorization for Assignment 7.

Do not request duplicate authorization for activities expressly permitted herein.

If this commission arrives in multiple messages, do not begin execution until the complete numbered commission and its final end marker have been received.

Codex is to remain idle throughout this assignment.

Assignment 8 is approved as the subsequent independent review stage but is NOT RELEASED for execution.

---

# 2. Project governance

Repository:

`Rebowitz/GenealogyArchiveSystem`

Established local repository:

`F:\GitHubRepositories\GenealogyResearchArchive`

Preferred external report directory:

`F:\Claude\GenealogyArchiveSystem`

The established development methodology remains:

- Claude Code is the primary builder.
- Codex is the independent reviewer.
- The Project Owner authorizes substantive decisions, acceptance, implementation and operations.
- Accepted specifications and implementation baselines govern subsequent work.
- Preserve accepted functionality, evidence and regression protections.
- Optimize engineering quality per dollar rather than speed.
- Use included subscription capacity before considering incremental expenditure.
- No additional paid expenditure is authorized.
- There is no project deadline requiring accelerated work.

Do not repeat completed historical engineering audits.

Do not perform another broad architectural exploration unless a concrete incompatibility makes the approved candidate architecture untenable.

If subscription limits interrupt the assignment, stop safely, preserve authorized work and report the incomplete state. Do not purchase additional capacity.

---

# 3. Assignment objective

Produce an integrated Revision 3 of the proposed Gate B preparation-control subsystem design that resolves the seven residual design deficiencies identified in Assignment 6.

The primary objective is:

**One coherent, enforceable minimum preparation lifecycle under one consistent set of normative contracts.**

The assignment is not an exercise in maximizing:

- Document length.
- Number of records.
- Number of states.
- Number of diagrams.
- Number of scenarios.
- Number of acceptance tests.
- Number of recovery mechanisms.

Prefer consolidation and removal of unnecessary complexity wherever equivalent or stronger safety properties can be established.

Do not sacrifice a required safety property merely to simplify the design.

Revision 3 must remain subordinate to the accepted governing documents.

Revision 3 must be explicitly marked:

**PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT RE-VERIFICATION**

---

# 4. Exact starting baselines

## 4.1 Accepted governing baseline

Branch:

`origin/phase-4`

Commit:

`b2cbd5836e9a761e9a971c76abb035cea06a5740`

Accepted governing documents:

### Architecture C Boundary Contract — Draft 8

Blob:

`e3982b9798b602009282358e2b734d62b0241513`

Bytes: 147,320

SHA-256:

`6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7`

### Gate B Plan — Revision 7

Blob:

`38a77b94221ea846108ca393dd4487892cae3507`

Bytes: 71,773

SHA-256:

`b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1`

### Gate B Execution Prerequisites Supplement

Blob:

`75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82`

Bytes: 6,184

SHA-256:

`6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875`

### Governing decision register

Blob:

`4fb9c865c0e3caff79d9e629edf06ff36c27c2bc`

Bytes: 89,354

SHA-256:

`57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909`

These are accepted governing requirements.

No modification to these governing objects or their branch is authorized.

## 4.2 Executable baseline

`f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`

All executable source, scripts, tests, workflows and operational configuration must remain unchanged.

## 4.3 Earlier feasibility baselines

Accepted feasibility administrative baseline:

`d36e32485e6d6a46ff6fad11598bda9b73cc21a7`

Assignment 3 administrative commit:

`cb6faed71f384a71cb12e0594edc79bfbd2f4f01`

Assignment 3 original proposed design:

`bbbf2099f5756959a3be36acaf9ee559a6db3f4e`

Assignment 5 administrative commit:

`29487a62f9a6808d137b97102ce511d8beba2b63`

Assignment 5 proposed Revision 2 commit:

`32f6a700b31a87622309a6c3d7b9d9778f0bdabc`

Expected direct parent of Revision 2:

`29487a62f9a6808d137b97102ce511d8beba2b63`

## 4.4 Authorized working branch

`phase-4-gate-b-feasibility`

Expected published starting reference:

`origin/phase-4-gate-b-feasibility`

Expected starting commit:

`32f6a700b31a87622309a6c3d7b9d9778f0bdabc`

Do not silently substitute a different starting baseline.

If the exact local or remote baseline differs, stop before editing and report the discrepancy.

## 4.5 Protected references

Expected remote main:

`20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`

Previously recorded divergent local branches:

- Local main: `0b8f32b61947f38c1190c2d1acb6d4e9e8540d35`
- Local phase-4: `776af970c506a22314938f1a5397341709d1574f`

Do not synchronize, reset, rebase, merge or otherwise modify these protected branches.

---

# 5. Required authoritative inputs

## 5.1 Revision 2 subsystem design

`docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`

Expected blob:

`e553762962a6409bfd6c8aec2d1e1ac34b92aab0`

Bytes: 328,356

Reported lines: 3,724

SHA-256:

`be34946d0c47821738c43a7ad23b5ccf9d2face9ba42984582cb56aa3a161ddb`

Read the complete normative design, including appendices.

## 5.2 Assignment 6 independent report

Required report:

`Gate-B-D4-46-Assignment-6-Focused-Independent-Subsystem-Design-Reverification-Report.md`

Preferred source:

`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-46-Assignment-6-Focused-Independent-Subsystem-Design-Reverification-Report.md`

Authorized fallback source:

`C:\Users\Robert B. Andrews\Documents\Codex\2026-12-07\files-pasted-by-the-user-genealogy\outputs\Gate-B-D4-46-Assignment-6-Focused-Independent-Subsystem-Design-Reverification-Report.md`

Required exact byte length:

50,487

Required SHA-256:

`aaebcf91f1e66e82daf921f742dbecd3e32748c9953e6b279a6986b68322607d`

The Project Coordinator independently verified the uploaded report against these values.

Independently verify the accessible source before using it.

If neither authorized source provides the exact required bytes, stop before editing and request the correct report.

Do not reconstruct the report from terminal summaries.

Read the complete report.

Its seven residual counterexamples, RD decision assessments, empirical assessments and integrated lifecycle conclusions govern the correction population.

## 5.3 Preserved Assignment 4 independent report

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`

Blob:

`9907758acca85eac1cf1da27e3adbb3bb50aa4f6`

Bytes: 61,561

SHA-256:

`934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`

Preserve unchanged.

## 5.4 Assignment 5 commission

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`

Blob:

`5a0aca8c05addf212d956d732d12c10a7e54a2f5`

Bytes: 68,270

SHA-256:

`b53e7566b424619e420c1f866b903cd4c1a9565bc024ec2ca0d153ee40251cba`

This is the previously disclosed reconstruction of the segmented Assignment 5 commission.

Assignment 6 found adequate substantive scope but could not establish exact equivalence to the unavailable original segmented inputs.

Preserve the reconstruction and its provenance limitation unchanged.

Do not retroactively characterize it as an exact original.

## 5.5 Assignment 5 traceability

`docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`

Blob:

`11cb3b2243122020f58caed796c810b66ac6fbc2`

Bytes: 14,614

SHA-256:

`34e0595cac60a3888d97c9d390e117a383a126dfcb5ee3fe287ac2005b5d48b2`

Preserve unchanged.

## 5.6 Assignment 5 external completion report

`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-46-Assignment-5-Concentrated-Design-Revision-Report.md`

Bytes: 24,998

SHA-256:

`b230321a4fcf85b36c9bb330c1bc870b811dd7b563e6cce6b7f4fab4331e45f2`

Use as supporting historical material.

The independent Assignment 6 dispositions supersede the builder's earlier all-pass conclusions.

## 5.7 Starting administrative artifacts

| Artifact | Blob | Bytes |
|---|---|---:|
| Feasibility decision register | `9a96474fa898fcbf45965f525d241f8dcd0b3b78` | 137,838 |
| Readiness inventory | `1c22eed2ab277d0e80e9c3ef3257877517a49434` | 44,313 |
| Issues register | `7d2cafe4c96af4ee13a61bb02ea8226936950527` | 136,297 |
| `.gitattributes` | `8c62444ca4e0ccd1a4b150858d2fff084d6b8f37` | 1,210 |

Expected SHA-256 values:

Decision register:

`32d5ddc05a565e834be0c23b276961359ee3358bf31fa677af19b3b124cf7d89`

Readiness inventory:

`6f225d5a275e724cfc950add64ef269e7e1b953e613bddc4d9b1284c538a69d2`

Issues register:

`fcac8a6d26aa1905343b6b6e5599305643b7f362c0aa0d947c6276e637f4b500`

`.gitattributes`:

`86a4fded701abc6fff933e68d3e5c4e8e2cdf8307cdcf741b4e62e3b11658718`

---

# 6. Approved owner decisions D4-46AI–AT

Record all twelve decisions in the feasibility decision register.

The following substantive directions are approved. Preserve their conditions and limitations.

## D4-46AI — Accept Assignment 6 independent review

Accept the independent verdict REVISIONS REQUIRED.

Accept:

- Seven partially closed design findings.
- Five residual BLOCKING severities.
- Two residual MAJOR severities.
- No new finding IDs.
- Unchanged engineering finding dispositions.
- The independent review's administrative conclusions within their reviewed scope.
- The stated limitation concerning original Assignment 5 commission provenance.

Preserve the exact Assignment 6 independent report.

Revision 2 is not accepted for implementation.

## D4-46AJ — Architecture and design consolidation

Retain Architecture C with its specified conditions.

Retain closed-scope succession as the candidate design.

Require Revision 3 to consolidate mechanisms and resolve composition contradictions rather than routinely expand the design.

Do not authorize general cross-generation continuation.

## D4-46AK — Guest activation

Applicable decision: RD-01.

Prefer authenticated epoch commitment as the candidate guest-visible activation boundary.

Classify subsequent physical attachment settlement separately as a host custody and recovery fact.

Require a coherent contract for:

- Guest-observable authorization.
- Replay prevention.
- Exact identity.
- Expiry.
- Launch interruption.
- Phase ownership.
- Terminal attempts.
- Host attachment recovery.

Final activation mechanism selection remains deferred pending adequate design and independent review.

## D4-46AL — Execution and recovery

Applicable decisions: RD-05, RD-06 and RD-13.

Prefer eliminating unnecessary delegation.

Approve as conditional design policies:

- Fresh reconcile-only recovery authority.
- Exclusive recovery ownership.
- Affirmative task finality.
- Positive resource attribution.
- Separate authorization of subsequent ordinary effects.

Defer final lock, delegation and creation-attribution mechanisms pending corrected design and required empirical verification.

Do not treat a missing process, missing job, timeout or unchanged resource as sufficient proof of finality.

## D4-46AM — Freshness and effect limits

Applicable decisions: RD-02, RD-03 and RD-04.

Require:

- The earliest applicable controlling deadline at actual effect initiation.
- Conservative treatment of clock uncertainty.
- No new effects after applicable expiry.
- Explicit distinction between new effects and settlement of already initiated effects.
- Enforceable observation freshness and resource commitment.

Approve the conditional admission-margin calculation methodology.

Approve candidate effect ceilings for design purposes only.

Do not approve final numerical freshness windows, initiation limits, effect-duration limits or admission margins.

## D4-46AN — Owner pins and scope history

Applicable decision: RD-12.

Require fresh, strictly increasing owner-pinned authority for each separately authorized ordinary transition in the minimum design.

Preserve complete authoritative predecessor discovery.

Quantify owner interactions for the complete lifecycle.

Do not introduce a multi-transition authority optimization into the minimum design.

Any such optimization remains deferred.

## D4-46AO — Independent evidence custody

Applicable decision: RD-08.

Reject adjacent verification of a single retention destination as sufficient for intentional source retirement.

Require survivability of one independent destination failure during source retirement.

Prefer two independently verified retained copies in distinct failure domains, or a demonstrably equivalent protected custody arrangement.

Apply the approved protection to applicable evidence, adverse and incomplete exports, receipts, authoritative history and final closeout records.

Do not infer independent failure domains from separate directories or volume labels.

Do not authorize storage purchases, evidence movement or operational retention.

## D4-46AP — Journal and final closeout

Applicable decisions: RD-07, RD-09 and RD-10.

Prefer an enduring authoritative journal outside disposable workspace state from genesis.

Evaluate elimination of authoritative journal transfer.

Final journal and final survivor mechanisms remain subject to independent review and owner selection.

Approve workspace-marker removal only conditionally, after independently verified survival and safe final settlement.

Otherwise retain the marker and refuse further incompatible operations.

## D4-46AQ — Cumulative resource limits

Applicable decision: RD-11.

Approve a conditional planning envelope of:

- 16 launches.
- 3 exports.
- 4 epochs.

These are candidate planning bounds, not approved operational limits.

Require exact cumulative accounting, including retries, transient allocations, abandoned objects, journal growth, independent retention capacity and stricter authenticated limits.

No operational feasibility credit is conferred.

## D4-46AR — Canonical stage grammar

Applicable decision: RD-14.

Require one authoritative conditional schema.

For schedule-free provision, use the explicit representation:

`schedule=none-provision`

No schedule file or recording authority accompanies schedule-free provision.

Include consistent `history-open` vocabulary.

Require exact stage-specific operation and authority bindings.

Historical formats remain inspection-only.

## D4-46AS — Authorize Assignment 7

Authorize one coordinated documentation-only Revision 3 assignment.

Authorized work includes:

- Exact independent report preservation.
- Recording approved owner decisions.
- Correcting normative design contracts.
- Consolidating unnecessary mechanisms.
- Correcting integrated lifecycle traces.
- Updating affected verification specifications.
- Bounded publication expressly defined in this commission.

No implementation or empirical operations are authorized.

## D4-46AT — Subsequent independent review

Require focused independent re-verification of Revision 3 against:

- All seven residual findings.
- The approved owner decisions.
- The integrated lifecycle.
- Affected dependent contracts.
- Affected acceptance-test specifications.

Assignment 8 requires separate explicit owner release.

Do not repeat accepted historical engineering or archive verification without a demonstrated dependency.

---

# 7. Accepted independent findings and starting dispositions

The Assignment 6 independent review establishes:

| Finding | Severity | Starting disposition |
|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | PARTIALLY CLOSED |
| D4-46-SD-IR-02 | BLOCKING | PARTIALLY CLOSED |
| D4-46-SD-IR-03 | BLOCKING | PARTIALLY CLOSED |
| D4-46-SD-IR-04 | BLOCKING | PARTIALLY CLOSED |
| D4-46-SD-IR-05 | BLOCKING | PARTIALLY CLOSED |
| D4-46-SD-IR-06 | MAJOR | PARTIALLY CLOSED |
| D4-46-SD-IR-07 | MAJOR | PARTIALLY CLOSED |

New Assignment 6 finding IDs: zero.

Independent Assignment 5 design-revision requirement assessment:

- 3 PASS.
- 11 PARTIAL.
- 2 FAIL.

Independent Assignment 5 completion-criteria assessment:

- 19 PASS.
- 22 PARTIAL.
- 5 FAIL.

Existing engineering findings:

- 43 CLOSED.
- 16 PARTIALLY CLOSED.
- 0 OPEN.
- Total: 59.

The three targeted engineering findings remain design-inadequate:

- D4-43-IR-02.
- D4-43-IR-03.
- D4-44-IR-02.

D4-44-IR-01 remains CLOSED within its accepted historical scope.

Do not close any independent finding during this builder assignment.

For each proposed correction use:

- PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION.
- PARTIAL — SPECIFIED DEFICIENCY REMAINS.
- BLOCKED — SPECIFIED LIMITATION.

Keep the accepted independent dispositions visible.

---

# 8. Required working sequence

Perform the assignment in the following logical order.

## Stage A — Establish the authoritative inputs

Verify baselines, report identity, starting administrative artifacts and authorized file scope.

Record the approved owner decisions.

## Stage B — Reproduce the seven residual counterexamples

For each residual finding, analytically reproduce the Assignment 6 counterexample using Revision 2's actual normative rules.

Identify the exact contradiction or missing property.

Do not treat the builder's earlier completion checklist as proof of correctness.

## Stage C — Consolidate normative contracts

Resolve the seven residual deficiencies together.

Evaluate removal of unnecessary delegation, journal transfer and duplicated authority.

Identify shared mechanisms and dependencies before changing illustrations or tests.

## Stage D — Demonstrate complete lifecycle composition

Construct and walk the three required end-to-end traces under the corrected normative rules.

If a trace fails, correct the normative contract or report the unresolved limitation.

Do not insert informal exceptions into a worked trace.

## Stage E — Reconcile dependent material

Update affected:

- Record schemas.
- Canonical vectors.
- State transitions.
- Invariants.
- Diagrams.
- Scenarios.
- Acceptance-test specifications.
- Owner decision recommendations.
- Empirical prerequisites.
- Implementation composition requirements.

## Stage F — Perform builder consistency review

Revisit every residual counterexample against Revision 3.

Verify that the proposed correction prevents the original deficient outcome without creating another contradictory boundary.

Complete the required traceability and completion assessment.

## Stage G — Publish bounded documentation changes

Publish only if the exact publication conditions in this commission are satisfied.

Prepare the external completion report.

Stop.

---

# 9. CR-01 — Guest-visible activation boundary

Primary finding:

`D4-46-SD-IR-01`

Applicable owner decisions:

D4-46AK, D4-46AM and D4-46AD.

## 9.1 Required counterexample

Revision 2 permits:

1. Launch attachment is settled.
2. EPOCH-COMMITTED is durably recorded.
3. Activation medium M_A is constructed.
4. M_A is physically attached.
5. Host execution is interrupted before ACTIVATION-ATTACHED is recorded.
6. The guest observes both authentic media.
7. Guest checks can pass despite the absence of the declared L5 attachment-settlement prerequisite.

The guest cannot distinguish this state from the purportedly admissible settled state.

Reproduce this contradiction precisely.

## 9.2 Preferred correction direction

Evaluate authenticated epoch commitment as the exact guest-visible activation boundary.

Under that candidate:

- The guest-verifiable activation fact must exist before guest effects can be admitted.
- Authentic activation material must not be available before the required durable commitment.
- Physical activation attachment outcome remains a separately tracked host fact.
- An unsettled host attachment must not be falsely represented as settled.
- The host recovery contract must preserve potentially active guest effects and exact custody obligations.

Do not simply delete the host settlement requirement from the guest allow-list without establishing the resulting safety and recovery semantics.

Determine whether guest admission before host activation-attachment settlement is actually safe under the revised contract.

If it is safe, state exactly why.

If it is not safe, propose an observable gate that genuinely enforces the required later boundary.

Do not introduce an infinite sequence of media communicating the settlement of earlier media.

## 9.3 Complete activation contract

Specify:

- Exact launch and epoch identities.
- Exact authority and enrolment binding.
- Commitment and secret-release ordering.
- Required guest-observable facts.
- Host-only custody facts.
- Boot identity requirements.
- Durable guest claims.
- Claim uniqueness.
- Terminal attempt semantics.
- Replay and rollback refusal.
- Current authority and expiry.
- Host interruption recovery.
- Guest interruption recovery.
- Allowed and forbidden subsequent effects.

Carry CR-03 freshness requirements into every guest effect boundary.

Explicitly distinguish:

- Historical proof that an epoch was authorized.
- Current permission to consume that epoch.
- Current permission to initiate each subsequent effect.

Cover at minimum:

- Launch medium only.
- Activation medium before commitment.
- Physical attachment before settlement.
- Premature boot.
- Already-running guest.
- Unclaimed reboot.
- Claimed reboot.
- Duplicate invocation.
- Direct recorder invocation.
- Stale media.
- Reattached media.
- Wrong guest.
- Wrong receipt.
- Restored or rolled-back guest state.
- Terminal launch.
- Expired authority.
- Concurrent phase claim.
- Ancillary preparation writes.
- Freeze and unit effects.

Preserve actual recorder entry-point coverage from the executable baseline.

Do not grant guest identity or replay guarantees beyond the stated and subsequently verifiable trust model.

## 9.4 Deliverable

Provide one normative activation state machine and one recommended candidate mechanism.

State:

- Why it resolves the original and residual counterexamples.
- What remains empirically dependent.
- What remains subject to owner selection.
- What safe refusal occurs if a prerequisite fails.

Final mechanism approval is not authorized.

---

# 10. CR-02 — Execution ownership, delegation and recovery

Primary finding:

`D4-46-SD-IR-02`

Applicable owner decisions:

D4-46AL and D4-46AC.

## 10.1 Required counterexample

A delegate:

1. Validates its parent executor.
2. Pauses before initiating an external effect.
3. The parent dies.
4. The parent-held executor lock is released.
5. Recovery can acquire the lock.
6. The delegate resumes and initiates the effect.

The earlier parent check does not establish ownership at actual initiation.

Reproduce the contradiction.

## 10.2 Required simplification analysis

Identify every necessary cross-process effect path in the proposed design.

Distinguish:

- Necessary process boundaries.
- Convenience delegation.
- Pure observation helpers.
- External asynchronous effect producers.
- Operations that can remain under one actual initiator.

Evaluate whether unnecessary mutation delegation can be eliminated.

Do not introduce a general orchestration service unless a concrete required property cannot otherwise be established.

For every retained delegation mechanism, explain why it is necessary.

## 10.3 Normative ownership contract

Establish one enforceable contract covering:

- Live executor exclusion.
- Stable protected lock identity.
- Actual effect initiation.
- Durable transition ownership.
- Delegated authority, if retained.
- Asynchronous external task ownership.
- Recovery exclusion.
- Affirmative finality.

A parent-process check followed by a later unprotected invocation is insufficient.

If an operation may be irrevocably admitted before the parent dies, define:

- The exact irrevocable admission boundary.
- The authority required at that boundary.
- Whether later physical initiation remains possible.
- The latest permitted initiation.
- The complete potential effect population.
- How recovery detects that population.
- How conflicting activity is excluded.
- What establishes affirmative finality.

Do not use the term irrevocably admitted to conceal a later unauthorized initiation.

Align the contract with CR-03.

## 10.4 Outstanding task recovery

Resolve the recorded class-J job disappearance deficiency.

Address:

- Job identity recorded and subsequently absent.
- Job identity never obtained.
- Caller termination.
- Delegate termination.
- Executor termination.
- Host restart.
- Missing terminal observation.
- Unchanged resource inventory.
- Observation failure.
- Timeout.
- Concurrent recovery attempts.

A reboot is not automatically proof of external task finality.

Specify class-specific conditions under which a reboot or other observation can establish inability to act.

Where finality cannot be established, preserve OUTSTANDING and refuse conflicting operations.

Do not authorize actual reboot or task termination.

## 10.5 Provision recovery

Preserve:

- Separately authorized provision-only recovery.
- Positive attribution before retirement.
- Exact scope and attempt association.
- Exclusive recovery.
- Affirmative settlement of prior effects.
- Preservation of ambiguous resources.

Evaluate whether the proposed creation-tag and nonce-path mechanism remains necessary and adequate.

Final attribution selection remains empirically dependent.

## 10.6 Deliverable

Provide one normative ownership and recovery model.

Include a clear mapping from actual effect producers to:

- Owner.
- Authority.
- Initiation gate.
- Outstanding state.
- Finality observation.
- Recovery disposition.

State the reduction or increase in delegation mechanisms compared with Revision 2.

---

# 11. CR-03 — Actual-initiation authority, freshness and resources

Primary finding:

`D4-46-SD-IR-03`

Applicable owner decisions:

D4-46AM, D4-46AQ and D4-46Z.

## 11.1 Required counterexample

Revision 2 permits:

- C3 observation at t=0.
- C5 deadline establishment at t=25 seconds.
- C7 check at t=29 seconds.
- Actual delegated API invocation at t=45 seconds.

The observation is 45 seconds old despite the proposed 30-second point-of-effect bound.

Reproduce the exact contract failure.

Also reproduce the guest expiry counterexample involving claims through `valid_until + δ`.

## 11.2 One controlling deadline

Define the controlling initiation deadline as the earliest applicable bound arising from:

- Authority expiry.
- Owner-observation freshness.
- Designated reconfirmation freshness.
- Resource-observation freshness.
- Custody-observation freshness.
- Exact target-observation freshness.
- Operation or slot deadline.
- Delegate initiation deadline, if applicable.
- Guest activation or phase deadline.
- Other applicable admitted constraints.

Specify how these bounds are expressed, compared and carried to the actual effect initiator.

Use non-regressing elapsed-time measurements where appropriate.

Define conservative conversion between wall-clock and monotonic bounds.

Do not extend an approved expiry through clock-skew tolerance.

## 11.3 Actual initiation semantics

Define what constitutes initiation for each effect class.

Distinguish:

- Preparing an intent.
- Committing an intent.
- Acknowledging an intent.
- Final eligibility.
- Actual external invocation.
- Irrevocable external acceptance.
- Outstanding execution.
- Observation.
- Settlement.

A check followed by an arbitrarily delayed invocation is insufficient.

Explicitly address the unavoidable possibility of scheduling delay between a software check and an external API invocation.

Do not claim that adjacent checks provide impossible atomicity.

For every effect class, establish an enforceable admission boundary, a justified bound or an equivalent protected mechanism.

If an effect class cannot satisfy the approved initiation contract, refuse that effect and report the limitation.

Empirical timing measurements alone must not substitute for an enforceable design property.

## 11.4 Owner withdrawal and indeterminate state

Define:

- Designated owner reconfirmation.
- Maximum permitted freshness.
- Withdrawal handling.
- Unavailable owner channel.
- Indeterminate owner state.
- Expired observations.
- Late responses.
- Stale delegated authority.
- Failure during final non-VM operations.

State the maximum possible delay between withdrawal and refusal of new effects under each proposed host and offline guest contract.

If no finite defensible bound exists, identify the unresolved design deficiency.

## 11.5 Guest phase sub-effects

Do not classify an entire phase as one in-flight effect merely to permit arbitrary later writes after expiry.

Enumerate the applicable guest effect population.

For each effect or narrowly defined indivisible admitted operation, establish:

- Initiation boundary.
- Authority.
- Deadline.
- Resource implications.
- Interruption behavior.
- Permitted settlement.

Clock uncertainty must shorten the permissible admission interval where needed.

No new effect may be initiated after the applicable approved expiry.

## 11.6 Candidate numerical policies

Reassess the Revision 2 proposed values, including:

- Ordinary freshness window.
- Designated reconfirmation window.
- Idle refresh.
- Initiation deadline.
- Guest epoch duration.
- Clock-skew allowance.
- Clock anomaly threshold.
- Effect-duration ceilings.
- Admission margin.

These remain proposed numerical policies.

Preserve the approved calculation methodology only where it accounts for every necessary slot, actual invocation delay and settlement allowance.

Do not treat a timeout as proof of effect termination.

## 11.7 Resource commitment

Preserve:

- 140 GiB maximum footprint: 150,323,855,360 bytes.
- 30 GiB minimum free-space floor: 32,212,254,720 bytes.
- 5 GiB headroom: 5,368,709,120 bytes.
- One active guest.
- Stricter authenticated limits.

Reassess the candidate 16-launch, 3-export and 4-epoch planning envelope.

Define:

- Exact accounting scope.
- Per-volume constraints.
- Cumulative allocations.
- Transient overlap.
- Abandoned objects.
- Failed creations.
- Media.
- Export retries.
- Journal and receipt growth.
- Retention duplication.
- Copy and verification overhead.
- Indirect VM effects.
- Shutdown and settlement requirements.

An executor lock does not reserve physical storage.

Where actual resource commitment requires a reservation, protected quiescence or another mechanism, specify the required property and safe refusal.

Do not infer current storage capacity.

## 11.8 Deliverable

Provide one normative effect-initiation contract used consistently by:

- Host executor.
- Retained delegates.
- External task initiators.
- Guest recorder.
- Export and preservation paths.
- Retirement paths.
- Final closeout.

Provide explicit timing and capacity equations where the design permits them.

Identify every remaining empirical dependency.

---

# 12. CR-04 — Owner pins, predecessor history and succession

Primary finding:

`D4-46-SD-IR-04`

Applicable owner decisions:

D4-46AN and D4-46X.

## 12.1 Required counterexample

Revision 2's owner-pin rule refuses intervening ordinary transitions beyond the applicable pin.

Its worked lifecycle nevertheless reuses Gen 3, pinned at sequence 52, after setup and enrolment advance history through sequence 58.

Later recording, export, retry and preservation transitions reuse that authority.

The first separate ordinary transition following the intervening transition must refuse under the normative rule.

Reproduce this contradiction.

Also examine the analogous bootstrap and cleanup/close-scope inconsistencies.

## 12.2 Minimum owner-pin policy

Use fresh, strictly increasing owner-pinned authority for each separately authorized ordinary transition.

Specify:

- Authority generation.
- Exact owner-approved record identity.
- Exact journal head.
- Operation.
- Stage.
- Scope.
- Applicable schedule or schedule-free provision.
- Effect population.
- Expiry.
- Recovery relationship.

Changing the authority bytes or applicable pin requires the appropriate new owner approval.

Do not reuse an earlier generation as though its approval covered a different record.

Do not relax complete-history requirements to permit the worked trace.

Do not introduce a campaign-wide approval or multi-transition optimization.

## 12.3 Owner interaction count

For the complete minimum lifecycle, calculate:

- Number of distinct ordinary authority issuances.
- Number of required designated reconfirmations.
- Number of separately authorized recovery operations in the interruption trace.
- Number of closure or final acknowledgement actions.
- Conditional additional interactions caused by retries.

Distinguish mandatory interactions from optional or failure-dependent interactions.

Do not hide owner approvals inside generic transition descriptions.

Identify the practical owner workload.

If the minimum design is impractical, report that fact rather than introducing an unauthorized optimization.

## 12.4 Complete scope history

Preserve:

- Discoverable genesis.
- Authoritative scope index.
- Exact predecessor derivation.
- Abandoned and interrupted provision history.
- Closed-scope succession.
- Continuing independent custody.
- No adoption of predecessor attempts or authority.
- No relabeling of predecessor evidence.
- Schedule-free successor provision.
- Independent closure verification before successor effects.

Address:

- Missing scope.
- Forked history.
- Duplicate scope.
- Omitted predecessor.
- Abandoned provision between closed scopes.
- Stale owner pin.
- Restored earlier workspace.
- Missing or unanchored journal suffix.
- Reuse of historical authority.

A hash chain alone does not prove completeness.

Coordinate this requirement with CR-06.

## 12.5 Deliverable

Provide one authoritative owner-pin progression and scope lifecycle.

Demonstrate it in the complete Linux-to-Windows trace required by Section 16.

---

# 13. CR-05 — Continuing independent custody and retirement

Primary finding:

`D4-46-SD-IR-05`

Applicable owner decisions:

D4-46AO, D4-46AA and D4-46AB.

## 13.1 Required counterexample

Revision 2 permits:

1. Independent destination bytes are verified.
2. The destination fails.
3. The original source is intentionally removed.
4. No retained copy survives.

The intentional removal of the source does not consume the allowance for an unexpected independent destination failure.

A shorter verification interval does not eliminate this failure mode.

Reproduce the counterexample.

## 13.2 Approved custody requirement

Intentional source retirement must not cause irreversible evidence loss following one independent destination failure during retirement.

The preferred candidate is:

- Original source.
- Independently verified retained copy A.
- Independently verified retained copy B.
- Distinct applicable failure domains.

A demonstrably equivalent protected custody arrangement may be proposed.

Do not present adjacent single-destination rehashing as an equivalent.

Do not treat WORM or immutability alone as protection against physical destination failure.

## 13.3 Failure model

Define precisely:

- Protected evidence population.
- Independent destination.
- Relevant failure domain.
- Failure during verification.
- Failure between verification and initiation.
- Failure during retirement.
- Failure immediately after retirement.
- Detection of degraded custody.
- Subsequent operation refusal.
- Restoration of required protection.
- Receipt survival.
- Authoritative history survival.

Distinguish:

- One independent destination failure.
- Common-mode failure.
- Multiple independent failures.
- Intentional authorized source removal.
- Unauthorized or accidental deletion.
- Loss of an unpreserved unresolved source.

Do not promise protection against arbitrary simultaneous failures.

Explain the protection interval and post-retirement durability obligations.

If a destination failure is detected, specify which subsequent operations must stop until protection is restored.

## 13.4 Evidence population

Apply custody protection to every applicable preserved member, including:

- Raw evidence.
- Adverse evidence.
- Failed attempts.
- Incomplete attempts.
- Partial exports.
- Export retries.
- Host records.
- Guest records.
- Exact enrolment receipts.
- Authority records.
- Activation records.
- Authoritative journal records.
- Scope history.
- Retirement records.
- Final verification inputs.
- Final closeout records.

Preserve the distinction between:

- Proof eligibility.
- Evidence completeness.
- Export completeness.
- Custody completeness.
- Retirement eligibility.
- Authorized unresolved-source retirement.
- Closure.
- Final independent verification.

Do not merge these concepts merely to reduce the number of states.

## 13.5 Unresolved-source exception

Preserve the retain-source default.

Any separately authorized retirement of an unresolved source must identify:

- Exact source.
- Exact scope and attempt.
- Known preserved population.
- Unpreserved or uncertain population.
- Irreversible consequences.
- Exact owner acknowledgement.

Such acknowledgement must not:

- Declare missing evidence preserved.
- Grant proof eligibility.
- Authorize unrelated destruction.
- Waive custody protection for other preserved members.
- Conceal unresolved history.

Clarify the relationship between the approved unresolved-source exception and the new single-failure survivability requirement.

## 13.6 Exact retirement

Preserve exact direct and indirect effect admission.

Address:

- VM stop.
- VM unregister.
- Disk removal.
- Media detach.
- Media removal.
- Local export removal.
- Empty-directory removal.
- Workspace retirement.
- Journal-related retirement.
- Shared-history retention.
- Implicit Hyper-V effects.
- Checkpoint-related effects.
- Saved-state handling.

The minimum remains checkpoint-free.

Unexpected Saved state must refuse.

Saved resume and discard remain unauthorized and deferred within their established scope.

## 13.7 Capacity and practical feasibility

Calculate the incremental storage implications of the preferred custody model using the proposed design's evidence populations and bounded assumptions.

Distinguish:

- Workspace footprint.
- Local transient copies.
- External retained copies.
- Independent journal protection.
- Required external free space.
- Per-destination capacity.
- Total retained bytes.

Do not assume that suitable independent destinations are presently available.

Do not inspect actual storage devices or acquire storage.

Report any owner decision that will later be needed concerning retention capacity or failure independence.

## 13.8 Deliverable

Provide one normative custody and retirement contract.

Demonstrate single-failure survivability in the trace required by Section 18.

---

# 14. CR-06 — Authoritative journal and final closeout

Primary finding:

`D4-46-SD-IR-06`

Applicable owner decisions:

D4-46AP, D4-46AN and D4-46AE.

## 14.1 Required counterexamples

Reproduce both residual deficiencies.

### Counterexample A — Final handoff

Revision 2 contains inconsistent rules concerning:

- FINAL-HANDOFF.
- Frozen workspace journal.
- FINAL-CONTINUATION.
- Destination authority.
- Recovery-only destination records.

Interruption can leave a verifier selecting an absent destination or accepting a premature continuation.

### Counterexample B — Invisible lost tail

A durable registered but unlaunched attempt may exist in an unanchored journal suffix.

Loss of that suffix may leave no corresponding resource or inventory discrepancy.

Reboot plus matching inventory does not establish complete history.

## 14.2 Preferred simplification

Evaluate placing the authoritative journal in a protected enduring location outside disposable workspace state from genesis through final closeout.

Determine whether this eliminates the need for authoritative journal transfer.

Distinguish:

- One logical authoritative journal.
- Its writable authoritative instance.
- Independently retained copies.
- Immutable verification snapshots.
- Owner head pins.
- Disposable projections.
- Recovery authority.

Redundant retained copies must not become competing writable authorities.

Explain:

- How the enduring journal is discovered.
- How its identity is protected.
- How exclusive ownership is established.
- How its storage is accounted for.
- How its independent protection satisfies CR-05.
- How recovery works after workspace loss.
- How final verification works after workspace retirement.
- How a later independent workspace avoids adopting old authority.

Do not assume an external path is durable or independent merely because it is outside the workspace directory.

## 14.3 Alternative if transfer remains necessary

If enduring authority is unsuitable, explain why.

Provide one exact recoverable authority-transfer contract.

At every interruption boundary establish:

- Authoritative source.
- Frozen or writable status.
- Exact prefix identity.
- Recovery-only authority, where applicable.
- Permitted records.
- Prohibited ordinary effects.
- Promotion boundary.
- Independent preservation.
- Recovery discovery.

No ordinary effect may proceed under ambiguous authority.

Do not retain two inconsistent normative handoff rules.

## 14.4 Journal durability and completeness

Preserve or revise the GJ1 contract consistently.

Distinguish:

- Syntactically complete bytes.
- Observed bytes.
- Acknowledged bytes.
- Durably persisted bytes.
- Independently anchored bytes.
- Bytes whose loss is detectable.

Address:

- Process failure.
- OS failure.
- Power loss.
- Namespace persistence failure.
- Device failure.
- Missing prefix.
- Missing suffix.
- Torn record.
- Complete but unacknowledged record.
- Duplicate or conflicting append.
- Missing segment.
- Lost acknowledged record.
- Loss-sensitive history with no external resource artifact.

Define how loss-sensitive facts are independently anchored or protected before dependent effects.

Do not infer complete history from matching inventory alone.

Where completeness cannot be established, require safe refusal.

## 14.5 Additive correction

Preserve:

- Original bytes.
- Exact affected record identity.
- Closed correction vocabulary.
- Appropriate owner adoption.
- Exclusive recovery.
- Affirmative task finality.
- No retroactive authorization.
- No erasure or concealment.
- No fabricated successful history.

Simplify correction mechanics only if equivalent properties remain explicit.

## 14.6 Final closeout

Specify one complete final closeout sequence.

Include:

- Complete history verification.
- Outstanding effect settlement.
- Independent custody verification.
- Final retained verification population.
- Exact final retirement plan.
- Workspace retirement.
- Conditional workspace-marker removal.
- Final settlement.
- Final survivor.
- Lock release.
- Owner acknowledgement.
- Independent verification after workspace removal.

Determine whether final closeout can occur without transferring journal authority.

If the preferred enduring-journal mechanism is selected as the candidate, update the lifecycle accordingly rather than preserving obsolete handoff states.

Workspace-marker removal is conditional.

If safe removal cannot be established, preserve it and stop.

## 14.7 Deliverable

Provide one authoritative journal lifecycle and one final-closeout state machine.

Demonstrate recovery through every material interruption boundary.

Final mechanism approval remains deferred.

---

# 15. CR-07 — Canonical conditional schemas and receipt binding

Primary finding:

`D4-46-SD-IR-07`

Applicable owner decisions:

D4-46AR and D4-46AD.

## 15.1 Required counterexamples

Revision 2 simultaneously requires and prohibits the provision schedule key.

It also omits `history-open` from one normative operation table while requiring it elsewhere.

A conforming parser following one clause can reject a required positive record defined by another clause.

Reproduce both contradictions.

## 15.2 One normative schema

Establish one authoritative conditional schema for each retained authoritative record family.

Require:

- Exact version.
- Record identity.
- Required fields.
- Forbidden fields.
- Optional fields.
- Cardinality.
- Type.
- Allowed values.
- Ordering.
- Encoding.
- Escaping.
- Null and absent semantics.
- Digest computation.
- Writer.
- Reader.
- Authority association.
- Durability.
- Validation.
- Recovery.
- Compatibility.
- Refusal conditions.

For schedule-free provision use:

`schedule=none-provision`

No schedule file or recording authority is permitted for that provision operation.

Include `history-open` consistently in the applicable genesis vocabulary.

Define exact conditional shapes for:

- Genesis.
- Provision.
- Enrolment.
- Recording.
- Export.
- Preservation.
- Retirement.
- Recovery.
- Closure.
- Final closeout.

Do not use a common optional-field convention that permits ambiguous stage interpretation.

## 15.3 Schema consolidation

Evaluate whether Revision 2's eighteen record families remain necessary.

Consolidate only where authoritative meanings, validation and ownership remain unambiguous.

Do not introduce a second authoritative schema in explanatory prose.

Derive field tables, examples and canonical vectors from the same normative contract.

## 15.4 Canonical vectors

Reassess all affected Revision 2 vectors.

Preserve unaffected vectors.

For modified or new vectors:

- Specify exact canonical bytes.
- Calculate exact byte length.
- Calculate SHA-256.
- Verify applicable predecessor relationships.
- Verify semantic validity under the corrected normative schema.
- Verify complete authority and lifecycle joins.

Independent in-memory document-byte and digest calculations are authorized.

Do not execute project parsers, product code, project tests or operational scripts.

Literal digest agreement alone is insufficient.

Include negative vectors that distinguish:

- Required versus forbidden fields.
- Wrong stage.
- Wrong operation.
- Wrong generation.
- Wrong pin.
- Wrong receipt.
- Wrong guest.
- Duplicate field.
- Unsupported version.
- Trailing data.
- Semantically invalid but correctly hashed records.

## 15.5 Enrolment preservation

Preserve the exact witnessed enrolment receipt contract.

The receipt must be bound into immutable owner-approved recording authority before issuance.

Verify the proposed joins among:

- Exact receipt bytes.
- Receipt digest.
- VM identity.
- Machine identity.
- Guest-observable identity.
- Scope.
- Schedule.
- Generation.
- Recording authority.
- Activation.
- Export.
- Independent custody.

No retrospective receipt association.

Preserve Model A, Model B and Model C trust distinctions.

No actual enrolment or credential activity is authorized.

## 15.6 Deliverable

Provide one canonical record catalog and affected vector population.

Historical formats remain inspection-only.

---

# 16. CR-08 — Required Trace A: Complete normal lifecycle

Construct one complete normative trace from genesis through final closeout.

The trace must cover the minimum intended cold Linux-to-Windows lifecycle.

Include:

1. Protected authority and history establishment.
2. Genesis.
3. Schedule-free Linux provision.
4. Exact resource attribution.
5. Linux setup.
6. Witnessed enrolment.
7. Recording authority issuance.
8. Guest-visible activation.
9. Applicable phase effects.
10. Evidence population settlement.
11. Export.
12. Independent preservation.
13. Exact scoped retirement.
14. Linux closure.
15. Independent predecessor verification.
16. Fresh schedule-free Windows successor authority.
17. Windows provision.
18. Windows setup and enrolment.
19. Windows recording and activation.
20. Windows evidence population settlement.
21. Windows export.
22. Independent preservation.
23. Exact Windows scoped retirement.
24. Windows closure.
25. Final closeout.
26. Independent verification after workspace retirement.

The exact number of transitions is to be derived from the corrected design.

Do not treat the above list as permission to combine separately authorized ordinary transitions.

For every transition identify:

- Transition identifier.
- Source state.
- Applicable scope.
- Authority generation.
- Exact history pin.
- Operation and stage.
- Owner issuance or reconfirmation.
- Applicable record identities.
- Preconditions.
- Required observations.
- Controlling initiation deadline.
- Effect population.
- Authoritative intent.
- Initiation.
- Settlement.
- Resulting history head.
- Resulting state.
- Recovery disposition.

Include exact illustrative sequence numbers and authority-generation progression sufficient to verify the pin rules.

Use internally consistent illustrative identities.

Do not present illustrative values as actual host observations.

Walk the complete trace against the normative transition table.

If any transition cannot proceed under the corrected rules, report the earliest blocked transition and its cause.

Provide the owner-interaction count required by CR-04.

---

# 17. CR-09 — Required Trace B: Interrupted execution and final closeout

Construct one complete interruption and recovery trace.

Include an effect interrupted after admission and before affirmative settlement.

Demonstrate:

- Original executor failure.
- Potentially outstanding producer.
- Expiry of original authority.
- Acquisition of exclusive recovery ownership.
- Fresh reconcile-only authority.
- Exact history pin.
- Observation of prior effect state.
- Affirmative finality or safe refusal.
- Additive recovery record.
- Preservation of uncertain evidence.
- Fresh ordinary authority for any authorized remainder.
- Safe continuation or terminal refusal.

Also demonstrate interrupted final closeout under the selected candidate journal model.

Address every applicable material boundary, including:

- Final preservation.
- Final receipt or equivalent.
- Retirement intent.
- Actual retirement initiation.
- Interrupted retirement.
- Workspace identity removal.
- Final settlement.
- Survivor creation.
- Lock release.
- Owner acknowledgement.

If authoritative journal transfer remains in the candidate design, include every transfer boundary.

If transfer is eliminated, demonstrate why the former handoff ambiguity cannot occur.

At every interruption point identify the authoritative history and recovery owner.

Do not require access to workspace files that have already been retired.

The trace may contain explicit safe-refusal branches where recovery is genuinely indeterminate.

However, demonstrate a complete recoverable path for the supported ordinary interruption model.

---

# 18. CR-10 — Required Trace C: Independent custody failure

Construct one complete custody-failure trace.

Start with:

- Exact original evidence population.
- Exact independent retained copy A.
- Exact independent retained copy B, or approved-equivalent candidate protection.
- Verified applicable failure-domain separation.
- Exact custody receipts.
- Fresh retirement authority.
- Applicable resource and custody observations.

Demonstrate a single independent destination failure:

1. After verification but before source removal.
2. During an already initiated source-removal operation.
3. Immediately following source retirement.

For each branch establish:

- Which evidence survives.
- Which receipts survive.
- Which authoritative history survives.
- Whether source removal may initiate.
- Whether an initiated removal may be observed to settlement.
- Which subsequent effects must refuse.
- Whether protection must be restored.
- What fresh authority is required for recovery.
- What final closure status is permitted.

Include partial multi-member retirement and interruption.

The design must not depend on detecting the destination failure before an already initiated irreversible effect completes.

Demonstrate the actual survivability property, not merely a refusal following a detected failure.

Also demonstrate that an unresolved-source acknowledgement does not incorrectly waive protection of unrelated preserved members.

---

# 19. CR-11 — Integrated consistency and simplification review

After completing CR-01–CR-10, review the entire composed design.

Establish one consistent contract for each of the following:

1. Guest-visible activation.
2. Actual effect initiation.
3. Live ownership and recovery.
4. Authority freshness.
5. Resource commitment.
6. Owner-pin progression.
7. Scope history.
8. Independent custody.
9. Journal authority.
10. Final closeout.
11. Canonical schema.

Identify all retained authoritative sources of truth.

For each proposed mechanism, classify it as:

- RETAINED.
- SIMPLIFIED.
- CONSOLIDATED.
- REPLACED.
- ELIMINATED.
- NEW — REQUIRED FOR AN APPROVED PROPERTY.

Explain every elimination and every new mechanism.

Do not retain obsolete alternative state machines as simultaneously normative.

Keep historical alternatives clearly identified as historical or rejected.

## 19.1 Required complexity comparison

Compare Revision 2 and Revision 3 for:

- Document bytes.
- Document lines.
- Authoritative record families.
- Authoritative writable histories.
- Ordinary transition types.
- Recovery transition types.
- Effect classes.
- Mutation delegation paths.
- Guest activation stages.
- Journal authority transfers.
- Required owner approvals.
- Independent custody destinations.
- Diagrams.
- Scenarios.
- Acceptance-test rows.
- Empirical prerequisites.

Report actual counts and meaningful changes.

Do not manipulate counting conventions to manufacture an apparent reduction.

An increase is acceptable where justified by an approved requirement.

A reduction is acceptable only where required properties remain established.

## 19.2 Minimum lifecycle determination

Explicitly answer:

Can the minimum supported lifecycle be completed under the proposed normative design, assuming only the stated and appropriately verified prerequisites?

If yes, identify the complete supporting trace.

If no, identify the exact blocking transition.

Do not declare Revision 3 complete merely because individual sections appear internally reasonable.

---

# 20. CR-12 — Reconcile dependent design material and tests

Reconcile all affected material with the corrected normative contracts.

Revision 2 reported:

- 18 record families.
- 12 diagrams.
- 51 scenarios.
- 92 acceptance-test rows.
- 8 governing invariants.
- 19 derived invariants.

These counts are starting references, not mandatory targets.

Preserve unaffected accepted requirements and discriminating coverage.

For affected material:

- Correct.
- Consolidate.
- Replace.
- Retire with explicit traceability.

Do not silently delete a previously required protection.

## 20.1 Invariants and transitions

Preserve all eight governing invariants.

Reassess the derived invariants.

Provide a complete normative transition table covering retained ordinary, recovery and finalization states.

Each transition must identify:

- Required authority.
- Required ownership.
- Preconditions.
- Applicable deadline.
- Authoritative records.
- Permitted effects.
- Prohibited effects.
- Settlement.
- Resulting state.
- Interruption and recovery.

Derive diagrams and worked traces from this table.

## 20.2 Acceptance-test requirements

Reassess affected Revision 2 acceptance tests rather than routinely adding duplicate rows.

Require discriminating tests for:

- Activation attachment interruption.
- Premature boot.
- Unclaimed reboot and replay.
- Actual recorder ancillary writes.
- Parent death after delegate check.
- Delayed external initiation.
- Lost recorded job identity.
- Concurrent recovery.
- Actual observation expiry.
- Clock regression.
- Guest skew and phase sub-effects.
- Owner withdrawal during final tail.
- Stale owner-pin reuse.
- Complete fresh-pin succession.
- Omitted or forked predecessor.
- Abandoned provision.
- Single destination failure after verification.
- Single destination failure during retirement.
- Independent survivor verification.
- Invisible lost registered journal suffix.
- Final-closeout interruption.
- Canonical provision grammar.
- `history-open` consistency.
- Substituted receipt.
- Cross-language semantic agreement.

Preserve production decision seams.

Future tests may substitute external observations or effects, but must not substitute the decision logic under test.

Require absence assertions for prohibited effects.

A refusal return code alone is insufficient.

Distinguish:

- Manufactured contract tests.
- Cross-language contract tests.
- Hosted tests.
- Future empirical verification.
- Future persistent operational tests.
- Formal Gate B evidence.

No tests are to be implemented or executed.

---

# 21. CR-13 — Owner decisions and empirical prerequisites

## 21.1 RD-01–RD-14

Provide a complete fourteen-row decision matrix.

For each decision record:

- Previous proposal.
- Assignment 6 independent disposition.
- Applicable approved D4-46AI–AT direction.
- Revised candidate mechanism or policy.
- Remaining alternatives.
- Dependencies.
- Remaining empirical prerequisites.
- Remaining owner selection.
- Recommended readiness.

Use:

- APPROVED POLICY — IMPLEMENTATION NOT AUTHORIZED.
- CONDITIONAL DESIGN DIRECTION.
- READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW.
- EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION.
- DESIGN DEFICIENCY REMAINS.
- DEFERRED.
- REJECTED.

Do not treat the approved conditional directions as final mechanism selections.

Preserve the distinction between approved custody requirements and the candidate physical custody arrangement.

## 21.2 E-1–E-18

Reassess all eighteen Revision 2 empirical prerequisites.

For each classify:

- RETAINED.
- MODIFIED.
- CONSOLIDATED.
- ELIMINATED THROUGH EQUIVALENT DESIGN.

For each retained or modified prerequisite identify:

- Exact property requiring verification.
- Why the design depends on it.
- Acceptance condition.
- Proposed verification method.
- Required evidence.
- Safe refusal or fallback.
- Affected transitions.
- Affected owner decisions.
- Consequence of failure.

For each consolidated or eliminated prerequisite identify the equivalent mechanism and preserved property.

Do not eliminate a prerequisite merely because its verification is difficult.

Identify any newly necessary empirical prerequisite using a stable identifier and explicit justification.

All empirical prerequisites remain unverified.

## 21.3 Safe future verification paths

Identify how each required empirical property could later be established without first performing an operation prohibited until that property is known.

Where necessary, specify a future separately authorized disposable verification path.

Do not perform it.

Identify any circular prerequisite or unusable fallback.

A safe refusal that permanently prevents the minimum lifecycle must be disclosed as a feasibility limitation.

---

# 22. CR-14 — Governing preservation and future implementation composition

Preserve the accepted governing baseline and all previously accepted engineering requirements.

Specifically preserve:

- Architecture C.
- Gate A acceptance.
- Complete six-field effect-owner token comparisons.
- Canonical versioned process identity.
- Attribution-only treatment of `effect_owner_started_at`.
- Exact compare-and-set requirements.
- Process-held fencing.
- Automatic takeover protections.
- Applicable transaction and lock predicates.
- Proof 2(f).
- Proof 2(q).
- AU-5.
- AU-6.
- AU-7.
- AU-9 restrictions.
- OD-R5.
- OD-R10.
- B-7.
- D-8.
- V-H(6).
- Accepted execution prerequisites.
- Independent retention.
- Native rename obligations.
- Real stalled-copy obligations.
- Accepted Windows lifecycle evidence.
- Installer and product regression protections.
- Formal proof eligibility boundaries.

Preserve the established deferrals concerning:

- General cross-generation continuation.
- Saved resume.
- Saved discard.
- Unsupported checkpoint operations.
- Git-backed retention.
- Model C.
- Cloning and calibration.
- Formal Gate B operations.

Preserve the existing observation concerning the stale comment at lines 50–54 of `PersistentGuard.java`.

Do not edit that comment or open a new finding merely to record the already known observation.

## 22.1 Governing amendment

Assignment 6 found no governing amendment necessary.

Reassess this conclusion only where affected by Revision 3.

If a governing amendment appears necessary:

- Identify the exact provision.
- Explain the incompatibility.
- Identify the minimum substantive change.
- Stop short of modifying governing documents.
- Request an owner decision.

## 22.2 Future implementation

Preserve one coordinated future implementation assignment with internal milestones:

- WP-A: Canonical records, journal, ownership, recovery and commitment.
- WP-B: Activation, phase ownership, enrolment and evidence population.
- WP-C: Custody, retirement, history and final closeout.

Update milestone dependencies to reflect the consolidated design.

No milestone may expose a partially integrated operative path.

Require whole-composition independent implementation review before operational authorization.

Preserve:

- Legacy-format refusal.
- Historical inspect-only access.
- Rollback without erasing committed history.
- Applicable compatibility and migration requirements.
- Regression scope.
- Exact source and test impact.
- Accepted functionality.

No implementation is authorized.

---

# 23. Required correction traceability

Create a complete Assignment 7 traceability document.

For each of the seven residual findings include:

1. Finding identifier.
2. Accepted independent severity and disposition.
3. Exact Assignment 6 counterexample.
4. Revision 2 deficient normative provision.
5. Approved owner direction.
6. Revision 3 proposed correction.
7. Corrected normative provision.
8. Affected record schemas.
9. Affected transitions.
10. Affected invariants.
11. Affected lifecycle trace steps.
12. Affected scenarios.
13. Affected acceptance tests.
14. Remaining empirical prerequisites.
15. Remaining owner selections.
16. Builder disposition.
17. Required independent closure verification.

Explicitly explain why the original residual counterexample cannot produce the same deficient result under the proposed corrected contract.

Where the counterexample remains possible, do not claim a complete correction.

Include CR-01–CR-14 completion dispositions.

Use:

- COMPLETE — PROPOSED.
- PARTIAL.
- BLOCKED.
- NOT APPLICABLE, with justification.

This is builder traceability, not an independent finding-closure record.

---

# 24. Required deliverables and authorized changed-file population

The complete authorized repository change population is eight paths.

## 24.1 Existing files authorized for modification

1. `.gitattributes`

2. `docs/PHASE-4-DECISIONS.md`

3. `docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`

4. `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`

5. `docs/issues.md`

## 24.2 New files authorized for creation

6. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`

7. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md`

8. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`

No other repository file changes are authorized.

The three required lifecycle traces must be incorporated into the integrated design document or its appendices, not separate unapproved files.

## 24.3 Independent report preservation

Preserve the exact 50,487-byte Assignment 6 report.

Required SHA-256:

`aaebcf91f1e66e82daf921f742dbecd3e32748c9953e6b279a6986b68322607d`

Add only the necessary path-specific `-text` attribute for the new independent report.

Verify exact bytes in the working file and committed Git blob.

Do not change existing attribute entries.

## 24.4 Commission preservation

Preserve the complete substantive Assignment 7 commission, including:

- Explicit authorization.
- Exact baselines.
- All owner decisions.
- CR-01–CR-14.
- Required deliverables.
- Completion checklist.
- Publication authority.
- Continuing holds.
- Terminal stop condition.
- Final end marker.

Preserve the received text faithfully.

If segmented transmission prevents reliable preservation, request the missing or complete authoritative text.

Do not silently reconstruct missing requirements.

If normalization or segmentation prevents exact byte equivalence to the originally transmitted text, disclose the limitation and establish substantive completeness before publication.

If substantive completeness cannot be established, stop before publication.

---

# 25. Required administrative dispositions

Update the feasibility decision register, readiness inventory and issues register consistently.

Record:

- Accepted Assignment 6 verdict.
- Approved D4-46AI–AT decisions.
- Exact Assignment 6 report identity.
- Assignment 7 authorization.
- Revision 3 proposed status.
- Seven independent residual finding dispositions.
- Builder-proposed correction status.
- Unchanged engineering finding population.
- Remaining owner selections.
- Remaining empirical prerequisites.
- Assignment 8 hold.

Do not overwrite historical dispositions with builder conclusions.

Do not mark Revision 3 accepted.

Do not mark any empirical prerequisite verified.

Do not mark any targeted engineering finding closed.

---

# 26. Completion checklist C7-01–C7-40

Provide an explicit result for every criterion.

Use PASS, PARTIAL, FAIL or NOT APPLICABLE with justification.

A PASS means the builder has established the stated documentation requirement, not that independent acceptance has occurred.

## Administrative integrity

**C7-01.** Exact starting governing, executable and feasibility baselines verified.

**C7-02.** All D4-46AI–AT decisions faithfully recorded.

**C7-03.** Assignment 6 report preserved with exact required bytes and SHA-256.

**C7-04.** Complete Assignment 7 commission preserved, with any transmission limitation disclosed.

**C7-05.** Earlier independent reports, commissions, accepted governing artifacts and executable baseline preserved unchanged.

## Activation, ownership and initiation

**C7-06.** Original and residual activation counterexamples reproduced and addressed by one guest-observable admission boundary.

**C7-07.** Activation, replay, boot, terminal attempt, exact receipt and phase ownership contracts compose consistently.

**C7-08.** Unnecessary delegation evaluated and retained delegation justified.

**C7-09.** Parent-loss-before-initiation counterexample resolved by an enforceable ownership contract.

**C7-10.** Lost recorded job, asynchronous finality and exclusive recovery contracts complete.

**C7-11.** Actual effect initiation uses the earliest applicable controlling deadline.

**C7-12.** Guest expiry and clock uncertainty do not authorize late new effects.

**C7-13.** Every retained effect class has explicit initiation, outstanding and settlement semantics.

**C7-14.** Resource commitment and cumulative capacity accounting cover actual effects, transient allocations and independent custody.

## History, custody and journal

**C7-15.** Fresh strictly increasing owner-pinned authority used for every separate ordinary transition.

**C7-16.** Complete predecessor discovery and schedule-free closed-scope succession preserved.

**C7-17.** Owner interaction counts established for the complete minimum lifecycle.

**C7-18.** Single-independent-destination-failure survivability established in the proposed retirement contract.

**C7-19.** Protected evidence population includes adverse, incomplete, historical, receipt and final verification records.

**C7-20.** Unresolved-source acknowledgement remains exact and does not confer preservation or proof credit.

**C7-21.** Exact direct and indirect retirement effects, checkpoint-free minimum and Saved refusal preserved.

**C7-22.** Enduring authoritative journal evaluated; retained authority-transfer mechanism, if any, justified.

**C7-23.** Exactly one authoritative history and recovery disposition established at every final-closeout boundary.

**C7-24.** Loss-sensitive journal-tail protection and completeness refusal are explicit.

**C7-25.** Final survivor and conditional workspace-marker removal support independent verification after workspace retirement.

## Schema and composition

**C7-26.** One normative conditional schema resolves provision schedule-key and `history-open` contradictions.

**C7-27.** Affected canonical vectors verified for bytes, digests and semantic lifecycle consistency.

**C7-28.** Complete normal Linux-to-Windows trace follows every normative authority and transition rule.

**C7-29.** Interrupted execution and final-closeout trace demonstrates exclusive recovery, finality and safe continuation or refusal.

**C7-30.** Custody-failure trace demonstrates actual surviving evidence through source retirement.

**C7-31.** Integrated transition table, invariants, diagrams and affected scenarios are mutually consistent.

**C7-32.** All seven residual counterexamples reassessed against Revision 3 with explicit proposed closure conditions.

**C7-33.** Affected acceptance tests discriminate actual deficient and corrected production compositions.

## Decisions, feasibility and governance

**C7-34.** All fourteen RD decisions reassessed without converting conditional directions into final approvals.

**C7-35.** All eighteen empirical prerequisites accounted for, with justified changes and no empirical credit.

**C7-36.** Complexity comparison completed and every new or eliminated mechanism justified.

**C7-37.** Governing requirements, established deferrals, implementation milestones and regression protections preserved.

**C7-38.** Engineering register remains 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN.

## Publication and terminal integrity

**C7-39.** Authorized file population, exact object identities, publication conditions and workflow observations verified.

**C7-40.** External report completed; all processes terminated; no unauthorized activity or additional expenditure; all continuing holds preserved.

Do not force all criteria to PASS.

A remaining material design deficiency must be reported as PARTIAL or FAIL.

---

# 27. Authorized publication procedure

D4-46AS authorizes the bounded documentation-only publication specified here.

This is a new, assignment-specific authorization.

Earlier `[skip ci]` authorizations remain exhausted.

## 27.1 Commit A — Administrative preservation and owner decisions

Create one commit whose sole parent is:

`32f6a700b31a87622309a6c3d7b9d9778f0bdabc`

Authorized Commit A population:

1. `.gitattributes`
2. `docs/PHASE-4-DECISIONS.md`
3. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`
4. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md`
5. `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`
6. `docs/issues.md`

Suggested commit subject:

`Record D4-46 Assignment 6 review and Revision 3 owner directions [skip ci]`

Commit A must not claim Revision 3 completion.

## 27.2 Commit B — Proposed Revision 3

Create one commit whose sole parent is Commit A.

Authorized Commit B population:

1. `docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`
2. `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`
3. `docs/PHASE-4-DECISIONS.md`
4. `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`
5. `docs/issues.md`

Suggested commit subject:

`Consolidate proposed Gate B preparation-control design Revision 3 [skip ci]`

Commit B must explicitly preserve the proposed and independently unverified status.

## 27.3 Pre-publication verification

Before pushing verify:

- Exact starting remote reference.
- Exact local branch.
- Exact parentage.
- Exact changed-file populations.
- Eight-path union.
- Exact independent report preservation.
- Commission preservation.
- No source, test, script, workflow or operational configuration changes.
- No governing branch changes.
- No protected reference changes.
- No unrelated staged or unstaged changes.
- Both commit subjects contain `[skip ci]`.
- Applicable workflow definitions and triggers.
- Applicable branch protection and ruleset conditions.
- Ordinary fast-forward publication is permitted.

If any material uncertainty exists concerning safe publication without unauthorized workflow execution, stop before pushing and report it.

Do not change workflow files, rulesets, branch protection or required checks.

If the design remains materially incomplete, preserve authorized local work and report the limitation before publishing Commit B.

Do not publish a materially incomplete Revision 3 as a completed correction package.

## 27.4 Push authorization

Authorize one ordinary fast-forward push of the two completed documentation commits to:

`origin/phase-4-gate-b-feasibility`

Prefer one push containing both commits.

No force push.

No other branch publication.

No pull request.

No merge.

No tag.

No workflow dispatch.

## 27.5 Post-publication workflow verification

Following successful publication, perform read-only workflow history observations:

- At least six spaced observations.
- Across at least five minutes.
- Cover both exact new commit identities.
- Cover all applicable event types.

Include:

- push;
- pull_request;
- pull_request_target;
- workflow_dispatch;
- workflow_run;
- schedule.

Record observation timestamps and results.

Also identify any unexpected workflow created following the push.

If an unexpected workflow is discovered:

- Report it immediately.
- Do not dispatch another workflow.
- Do not rerun it.
- Do not cancel it.
- Do not change workflow configuration.
- Await owner instructions where further action would be required.

Verify final remote reference and working-tree state.

The Assignment 7 `[skip ci]` authorization is exhausted after this bounded publication.

---

# 28. External completion report

Create one complete Markdown report:

`Gate-B-D4-46-Assignment-7-Design-Consolidation-and-Revision-3-Report.md`

Preferred destination:

`F:\Claude\GenealogyArchiveSystem\`

If the preferred destination is unavailable, use an accessible authorized external output directory.

Report the exact actual path.

Do not place the external report in the repository.

Do not overwrite an existing report.

The report must include:

## A. Executive result

- Overall builder completion classification.
- Exact starting baseline.
- Exact proposed Revision 3 commit.
- Architecture recommendation.
- Closed-scope succession recommendation.
- Minimum lifecycle conclusion.

## B. Approved owner decisions

- D4-46AI–AT.
- Conditions and remaining selections.

## C. Seven residual findings

- Original counterexamples.
- Proposed corrections.
- Corrected normative references.
- Remaining deficiencies.
- Independent closure requirements.

## D. CR-01–CR-14 results

Complete requirement assessment.

## E. Integrated lifecycle traces

- Normal lifecycle conclusion.
- Interrupted execution and final-closeout conclusion.
- Independent custody-failure conclusion.
- Exact design references.
- Any blocked transition.

## F. Simplification assessment

- Retained mechanisms.
- Eliminated mechanisms.
- Consolidated mechanisms.
- New mechanisms and justification.
- Revision 2 versus Revision 3 complexity comparison.

## G. Owner interaction and capacity implications

- Authority issuance count.
- Reconfirmation requirements.
- Recovery interaction count.
- Final acknowledgement requirements.
- Independent custody capacity assumptions.
- Unverified practical constraints.

## H. RD-01–RD-14

Complete revised readiness matrix.

## I. Empirical prerequisites

Complete E-1–E-18 mapping, any justified new prerequisites and all remaining verification dependencies.

## J. Acceptance-test reconciliation

- Preserved coverage.
- Changed coverage.
- Consolidated coverage.
- New discriminating requirements.
- No test execution.

## K. Completion checklist

Complete C7-01–C7-40 results and totals.

## L. Governing and engineering preservation

- Governing amendment determination.
- Existing engineering finding population.
- Targeted engineering design-adequacy proposal.
- Continuing implementation restrictions.

## M. Publication and object identities

For each changed artifact report:

- Exact path.
- Git blob.
- Byte length.
- Line count.
- SHA-256.

Report:

- Commit A.
- Commit B.
- Direct parentage.
- Exact changed-file populations.
- Push interval.
- Remote reference.
- Workflow observations.
- Final working-tree status.

## N. Deviations and limitations

Identify every material deviation, unresolved question, incomplete requirement and assumption.

Do not hide a limitation behind an all-pass summary.

## O. Recommended next stage

Recommend focused Assignment 8 review of the exact proposed Revision 3 and affected dependencies.

Do not commission or initiate Assignment 8.

## P. Authorization and terminal status

Record all continuing holds, unauthorized-operation status, process termination and expenditure.

---

# 29. Authorized activities

The following activities are authorized:

- Read-only inspection of exact Git objects.
- Read-only inspection of repository files.
- Read-only inspection of relevant external reports.
- Static source inspection where required for design grounding.
- Analytical counterexample reproduction.
- Analytical lifecycle walkthroughs.
- In-memory arithmetic.
- In-memory canonical document-byte and digest calculations.
- Editing the eight authorized repository paths.
- Creating the two authorized documentation commits.
- The bounded ordinary fast-forward publication.
- Read-only workflow verification.
- Preparation of the external completion report.

Temporary analytical processing must remain outside the repository.

Do not create project utilities or executable verification programs as deliverables.

Do not execute project source, project tests or operational scripts.

---

# 30. Prohibited activities

The following remain prohibited:

- Corrective implementation.
- Source-code modification.
- Test modification.
- Script modification.
- Migration modification.
- Workflow modification.
- Operational configuration modification.
- Governing-document modification.
- Unapproved repository file changes.
- Unapproved commits.
- Publication outside the authorized branch.
- Force push.
- Pull requests.
- Merges.
- Tags.
- Rebases.
- Resets.
- Modification of protected branches.
- Repository cleanup.
- Workflow dispatch.
- Workflow rerun.
- Workflow cancellation.
- Builds.
- Test execution.
- Product execution.
- SQL execution.
- Database creation or modification.
- Migration execution.
- Archive regeneration.
- Artifact redownload campaigns.
- Hyper-V operational inspection or mutation.
- VM creation, start, stop, restart or removal.
- Checkpoint operations.
- Saved-state operations.
- Medium creation, mounting, attachment or removal.
- Actual storage or custody experiments.
- Live owner-channel verification.
- Preparation credential access, creation or modification.
- Enrolment.
- Evidence recording.
- Evidence export.
- Retention operations.
- Cleanup operations.
- Cloning.
- Calibration.
- Formal proof execution.
- AU-9.
- Storage or equipment purchases.
- Additional paid expenditure.

Ordinary authenticated GitHub access required for the expressly authorized repository publication and read-only verification is permitted.

That permission does not authorize preparation-operation credential use.

---

# 31. Continuing project status

Unless separately changed by the Project Owner:

| Item | Status |
|---|---|
| Architecture C | RETAINED WITH SPECIFIED CONDITIONS |
| Closed-scope succession | RETAINED AS CANDIDATE |
| Gate A | ACCEPTED |
| Governing Draft 8 | ACCEPTED |
| Gate B Plan Revision 7 | ACCEPTED |
| Execution Prerequisites Supplement | ACCEPTED |
| Assignment 6 | Independent REVISIONS REQUIRED verdict accepted |
| Revision 2 | NOT ACCEPTED FOR IMPLEMENTATION |
| Assignment 7 | AUTHORIZED — documentation only |
| Revision 3 | PROPOSED — pending independent review |
| Existing design findings | 7 PARTIALLY CLOSED independently |
| Existing engineering findings | 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN |
| Empirical prerequisites | UNVERIFIED |
| Assignment 8 | APPROVED AS NEXT STAGE — NOT RELEASED |
| Corrective implementation | NOT AUTHORIZED |
| Persistent operations | NOT AUTHORIZED |
| AU-9 | NOT AUTHORIZED |
| Gate B | UNACCEPTED |
| Gate C | NOT AUTHORIZED |
| WP2 | HOLD |
| Implementation transfer | DEFERRED |
| Additional paid expenditure | NOT AUTHORIZED |

Preparation design work provides no formal Gate B evidence.

---

# 32. Efficiency and escalation

Complete one coherent bounded revision where reasonably possible.

Do not interrupt the owner with routine intermediate questions that can be resolved from approved decisions and authoritative inputs.

Escalate when:

- An exact required input is unavailable.
- The authorized starting baseline cannot be established.
- Commission completeness cannot be established.
- An approved requirement is internally incompatible with another approved requirement.
- A necessary mechanism requires a new substantive owner decision.
- The minimum lifecycle cannot be made coherent without architectural redesign.
- Safe publication cannot be established.
- Subscription limits prevent completion.
- A prohibited operation would be required.

If one design deficiency cannot be resolved, continue other useful authorized design work where feasible.

Do not declare success merely to advance to another review cycle.

Do not undertake unrelated design expansion after the bounded objectives are satisfied.

---

# 33. Terminal completion requirements

Use exactly one overall builder classification:

**DESIGN CONSOLIDATION COMPLETE — REVISION 3 PROPOSED — PENDING INDEPENDENT RE-VERIFICATION**

or:

**PARTIAL — SPECIFIED DESIGN DEFICIENCIES REMAIN**

or:

**BLOCKED — SPECIFIED LIMITATION**

Before reporting completion:

1. Confirm the external report is saved.
2. Calculate its exact byte length.
3. Calculate its SHA-256.
4. Record its exact actual path.
5. Confirm final repository state.
6. Confirm exact publication status.
7. Confirm no unauthorized mutation.
8. Confirm no unauthorized operation.
9. Confirm no build, test, SQL or unauthorized CI execution.
10. Confirm all assignment processes have terminated.
11. Confirm additional paid expenditure was $0, or report any discrepancy.
12. Identify every material limitation.
13. Identify every deviation from this commission.
14. Identify exact remaining owner decisions.
15. Stop.

Provide a concise terminal summary containing:

- Overall builder classification.
- Exact starting and final commits.
- Individual proposed dispositions of all seven residual findings.
- CR-01–CR-14 totals.
- C7-01–C7-40 totals.
- Normal lifecycle result.
- Interrupted lifecycle result.
- Custody-failure lifecycle result.
- Complexity comparison.
- Retained or eliminated delegation mechanisms.
- Recommended activation boundary.
- Recommended journal location and authority model.
- Recommended custody mechanism.
- Mandatory owner interaction count.
- Conditional additional owner interactions.
- RD-01–RD-14 readiness summary.
- Empirical prerequisite mapping summary.
- Governing amendment determination.
- Unchanged engineering finding population.
- Exact authorized changed-file population.
- Publication and workflow observation results.
- External report path.
- External report byte length.
- External report SHA-256.
- Unauthorized activity status.
- Process termination status.
- Paid expenditure.
- Remaining owner decisions.
- Continuing authorization holds.

Do not begin corrective implementation.

Do not conduct empirical verification.

Do not perform preparation operations.

Do not declare independent finding closure.

Do not declare Revision 3 accepted.

Do not begin Assignment 8.

Await Project Owner instructions.

---

**END OF AUTHORIZED D4-46 ASSIGNMENT 7 COMMISSION**
