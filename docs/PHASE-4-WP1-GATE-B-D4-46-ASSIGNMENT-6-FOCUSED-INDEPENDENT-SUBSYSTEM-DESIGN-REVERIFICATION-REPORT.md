# Genealogy Archive System
## D4-46 Assignment 6 · Focused independent subsystem design re-verification
### 2026-12-16

**REVISIONS REQUIRED. Retain Architecture C with its specified conditions and retain closed-scope succession as the candidate. Revision 2 is unsuitable for implementation approval.**

Revision 2 makes material progress on all seven Assignment 4 findings. All seven remain **PARTIALLY CLOSED** at design level. Five retain blocking severity and two retain major severity. The remaining problems cluster around a guest activation fact that is still absent at a declared admission boundary, cross-process initiation, time and resource checks that end before the actual effect, incompatible owner pins and lifecycle traces, continuity of last-copy custody, authority during final journal handoff, and divergent normative record rules. Those are contract-derived counterexamples. The review observed no live incident. No new finding ID is warranted because these defects fall under the existing findings.

## Administrative integrity and method

| Reference | Verified identity |
|---|---|
| Accepted governing | `b2cbd5836e9a761e9a971c76abb035cea06a5740` |
| Accepted feasibility administrative | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` |
| Executable baseline | `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed` |
| Assignment 3 baseline | `cb6faed71f384a71cb12e0594edc79bfbd2f4f01`, then `bbbf2099f5756959a3be36acaf9ee559a6db3f4e` |
| Assignment 5 A | `29487a62f9a6808d137b97102ce511d8beba2b63`, sole parent bbbf209 |
| Assignment 5 B, advertised feasibility head | `32f6a700b31a87622309a6c3d7b9d9778f0bdabc`, sole parent 29487a6 |

Advertised main remains `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`. Local main `0b8f32b61947f38c1190c2d1acb6d4e9e8540d35` and phase-4 `776af970c506a22314938f1a5397341709d1574f` retain their divergence. The feasibility worktree is clean. A adds the report and reconstructed commission and changes .gitattributes, decisions, readiness and issues. B changes the design, traceability, decisions, readiness and issues. The union is eight permitted paths. The attribute change concerns report and commission preservation. Source, tests, scripts, workflows and operational configuration are absent from the incremental change, and executable baseline paths are unchanged. Earlier independent artifacts and governing blobs are preserved. Both exact commit subjects carry `[skip ci]`. GitHub queries for push, pull_request, pull_request_target, workflow_dispatch, workflow_run and schedule yielded zero runs for both heads. The builder’s transport/time and historical settings statements remain reported history. Assignment 6 release comes from the current owner commission, which supersedes the earlier hold wording in the published records.

| Artifact | Blob | Bytes | SHA-256 |
|---|---|---:|---|
| Revision 2 (3,724 lines) | `e553762962a6409bfd6c8aec2d1e1ac34b92aab0` | 328,356 | `be34946d0c47821738c43a7ad23b5ccf9d2face9ba42984582cb56aa3a161ddb` |
| Traceability | `11cb3b2243122020f58caed796c810b66ac6fbc2` | 14,614 | `34e0595cac60a3888d97c9d390e117a383a126dfcb5ee3fe287ac2005b5d48b2` |
| Reconstructed commission (2,254 lines) | `5a0aca8c05addf212d956d732d12c10a7e54a2f5` | 68,270 | `b53e7566b424619e420c1f866b903cd4c1a9565bc024ec2ca0d153ee40251cba` |
| Assignment 4 independent review | `9907758acca85eac1cf1da27e3adbb3bb50aa4f6` | 61,561 | `934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8` |
| Assignment 5 external builder report | — | 24,998 | `b230321a4fcf85b36c9bb330c1bc870b811dd7b563e6cce6b7f4fab4331e45f2` |
| Feasibility decisions | `9a96474fa898fcbf45965f525d241f8dcd0b3b78` | 137,838 | `32d5ddc05a565e834be0c23b276961359ee3358bf31fa677af19b3b124cf7d89` |
| Readiness | `1c22eed2ab277d0e80e9c3ef3257877517a49434` | 44,313 | `6f225d5a275e724cfc950add64ef269e7e1b953e613bddc4d9b1284c538a69d2` |
| Issues | `7d2cafe4c96af4ee13a61bb02ea8226936950527` | 136,297 | `fcac8a6d26aa1905343b6b6e5599305643b7f362c0aa0d947c6276e637f4b500` |
| .gitattributes | `8c62444ca4e0ccd1a4b150858d2fff084d6b8f37` | 1,210 | `86a4fded701abc6fff933e68d3e5c4e8e2cdf8307cdcf741b4e62e3b11658718` |

The reconstruction identifies its provenance, states the explicit design-only release, exact starting baselines, W–AH, DR-01–16, eight permitted paths, C01–46, bounded publication, holds and terminal stop. These match the retained owner directions and current Assignment 6 description as to substantive scope. The original segmented inputs were unavailable as one authoritative byte population. This limits provenance equivalence, with no identified material authorization ambiguity. The Assignment 4 Git blob is byte-equal to the original Codex output. The single added attribute marks that exact report path `-text`; the reconstructed commission retains normal text treatment. The accessible external builder report was read as supporting evidence. Design semantics control over the builder’s checklist.

| Governing artifact at b2cbd58 | Blob | Bytes | SHA-256 |
|---|---|---:|---|
| Contract Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| Plan Rev 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| Execution prerequisites | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |
| Governing decisions | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |

W and X record the adverse Assignment 4 outcome and retained architecture. Y keeps final launch choice unapproved. Z sets enforceable freshness expectations, AA requires continuing custody and exact unresolved-source disposition, AB requires checkpoint-free minimum and Saved refusal, and AC requires affirmative task finality and positive attribution. AD requires immutable receipt association, AE requires complete recovery/finalization, AF requires coordinated future implementation, AG authorized only design revision and AH leads to this separately released review. Revision 2 retains these directions as policy. The following counterexamples identify where the proposed mechanisms fall short of implementing them.

## Seven existing findings and discriminating closure conditions

All counterexamples are analytical applications of the normative design, with f87ff5f used to establish existing consumer boundaries. Numbered sections below refer to Revision 2 at 32f6a70. No operational test or incident is claimed.

### SD-IR-01 · BLOCKING · PARTIALLY CLOSED · Activation and guest effects

Sections 13.1–13.7 solve the original Revision 1 sequence in which M_L is physically attached before its ATTACHED settlement. A guest presented only M_L lacks the epoch preimage and refuses. The exact record/schedule/receipt bytes and create-new phase claims are material gains. However §13.4 calls the launch consumable at L5 only with ACTIVATION-ATTACHED, while G5 receives ATTACHED and EPOCH-COMMITTED for the launch and never receives the later activation attachment settlement. **Counterexample:** commit the launch attachment and epoch, build M_A, attach M_A, then fail before ACTIVATION-ATTACHED. A premature boot sees both authentic media and can satisfy G1–G9. It is observationally identical to L5 for the guest but is outside the declared L5–L7 allow-list. This second-stage gap can be resolved without an infinite chain of settlement media by defining the authenticated epoch commitment as the exact guest-visible activation boundary and making activation-attachment outcome an independently classified host custody fact, or enforcing the stated L5 rule through an observable later gate. Prove the boundary through interruption after each attachment, premature boot, stale and terminal launches, replay after an unclaimed reboot and launch register rollback. Carry the final authority/expiry contract below into that test. At baseline PersistentRequests.java:121 and :206ff, the guard is called before recorder output, but it consumes no host launch fact. Preserve that real entry point for VmIdentityRecord, VmVhRecord, VhProbe and FreezeCli including preparation writes and operational effects. E-8/E-10/E-14/E-15 remain subject to a precise clock, boot and physical identity contract.

### SD-IR-02 · BLOCKING · PARTIALLY CLOSED · Execution ownership and recovery

Sections 9, 11.4 and 12 materially distinguish OS ownership from durable history. Recovery requires fresh reconcile-only authority and positive task/target observations. WMI creation tags and planned nonce paths are stronger than name/time. The point-of-effect ownership assertion still has a gap. A delegate can validate its parent and then pause. The parent can die and release the executor lock before the delegate initiates. The design promises that a not-yet-initiated delegate sees its parent gone, but the prescribed check is once before the process performs the effect. Recovery can take the lock in this window. The marker enumeration should prevent a second mutation while the delegate remains visible, yet it does not enforce the design’s promise that initiation requires a live owner. A recorded class-J job that disappears from enumeration without an observed terminal state also has no explicit reboot recovery path under §11.4’s final sentence, which limits the reboot alternative to no recorded ID. Align live ownership and irrevocable delegation, define the gate at actual invocation and a conservative way to classify lost job state. A delegated operation admitted to outlive the parent must remain possibly active until affirmative finality, with no conflicting executor activity. Test parent loss after the child's final check, two reconcilers, hidden/departed job records, and pre-R4 tag lookup. E-1 must verify lock-object stability and release, E-2 delegate behavior, E-3 class-specific finality, and E-9 atomic attribution before relying on those effects.

### SD-IR-03 · BLOCKING · PARTIALLY CLOSED · Actual authority, freshness and resources

Canonical A, exact plan slots, designated owner reconfirmation, monotonic elapsed checks and non-VM tail coverage improve §§10–11. In C3–C8, a resource/custody observation may be almost 30 seconds old at C7. The delegate then has time left under a UTC deadline set at C5 and does not independently enforce the C3 observation age or final monotonic threshold. For example C3 occurs at t=0, C5 at t=25, C7 at t=29, and the delegate calls the API at t=45 within its C5 deadline. At the effect the observation is 45 seconds old. An earlier host-clock or capacity change may go undetected. The claimed 30-second point-of-effect bound and the actual rules disagree. Encode the earliest applicable deadlines, including observation and owner freshness, expiry and custody, into the delegation. Enforce at initiation using a non-regressing clock and define what changes invalidate the slot. D_max timeouts prove no subsequent initiation while OUTSTANDING, not effect termination. Define special durations and finite capacity accounting for journal writes, owner queries, configuration and copy/delete outliers. On the guest, G6 expressly permits claims through `valid_until + δ` under plausible clock skew, while D4-46Z stops new effects on expiry. Conservative skew should shorten the admissible interval or there must be separate explicit owner approval of a precisely bounded offline contract consistent with Z. A phase may continue producing multiple distinct writes after the claim deadline, contrary to treating all late work as one settled in-flight effect unless that effect population is narrowly defined. Test delayed delegate start, clock regression, foreign A inputs, owner withdrawal in final tail, and skew/expiry with phase sub-effects. E-8/E-11/E-12/E-17 corroborate bounds, with no capability to fix a contradictory rule.

### SD-IR-04 · BLOCKING · PARTIALLY CLOSED · Predecessor history and successor progress

Schedule-free successor authority in §18.6, journal-derived predecessor set and separate S-RETIRED/S-CLOSED/S-VERIFIED states fix the previous missing predecessor input. F6 transfers authority outside the workspace and keeps the lock through survivor settlement. But §18.3 refuses intervening transitions beyond an owner pin except the current transition and its recovery. In §23.1 Gen 3 pins seq 52, completes a setup/enrollment transition through seq 58, then reuses Gen 3 for a new record transition, export, retry and preservation. The first of those separate transitions sees an earlier ordinary TRANSITION-OPEN after its pin and must refuse. The same issue affects Gen 5 cleanup then close-scope, if separate. Gen 1 bootstrap then “a new one pinned at seq 8” likewise changes bytes and cannot keep an identical approval. Specify either a single exact bounded TPLAN that actually contains the whole authorized sequence with compatible operation/authority, or issue a new strictly increasing owner-pinned authority for each necessary transition and rewrite both traces, owner interaction count and tests. Do not relax completeness to accept unseen history. Include an omitted/forked scope and abandoned provision between two independently closed scopes. E-5/E-6/E-7/E-9 remain for surviving records and identities.

### SD-IR-05 · BLOCKING · PARTIALLY CLOSED · Continuing custody and exact retirement

Sections 15–17 substantially improve manifest, retry populations, explicit unresolved-source acknowledgement and plan grammar. Under RD-08 option (b), verify destination bytes at C3, remove the source later, and let the destination fail in between. The design says “single failure,” but deleting the source is an intentional effect and does not consume that failure allowance. A single unexpected destination loss at t=5 followed by scheduled source removal at t=10 can lose the last copy. A C7 timestamp comparison is no new observation. Even a zero-delay rehash cannot provide a continuing custody guarantee against destination failure during the deletion. Keep actual independent protection or a retained redundant source until disposal is safe under the approved failure model. Define what continuity and post-retirement durability the owner accepts and refuse where only an expiring observation exists. Ensure retry/adverse bytes, exact source acknowledgement, enrollment and host evidence are covered by every applicable removal and implicit effect. Test loss or substitution after verification, including final handoff records and local enrollment, and ensure there is a survivor or verified refusal. E-7 and E-13 support independently verified storage and read-only extraction. Gate prerequisites require preserved bytes and independent receipts before cleanup.

### SD-IR-06 · MAJOR · PARTIALLY CLOSED · Journal and recovery authority boundary

The GJ1 committed-by-bytes rule, W5 initiation acknowledgement, chaining, single writer, no destructive repair, and explicit complete/torn/lost-tail cases improve §§8, 12 and 19. §18.2 declares the destination authoritative after FINAL-HANDOFF, while F6(c) requires durable FINAL-CONTINUATION first and F6(a) freezes workspace appends. In the F6(a)/(b) interruption, §19.5 allows recovery to create a destination continuation containing recovery records before a verified exact copy of the frozen journal exists. This may be a defensible recovery mode, but the design lacks one consistent authoritative journal location and admissible record shape across all three phases. A verifier following §18.2 can select an absent destination and strand recovery, or accept a premature continuation as ordinary authority. Specify a uniquely selected frozen source, recovery-only destination claim with original prefix verification and no ordinary effects, authoritative promotion only after durable verified handoff, and exact recovery when local authority/input paths have already been retired. Independently anchored history covers its pinned prefix. A reboot plus matching inventory cannot establish an unanchored lost tail containing a durable registered but unlaunched attempt with no other artifact. Pin or replicate loss-sensitive facts before dependent effects and refuse when completeness is unprovable. Specify the acceptable failure model, do not infer benign history from no discrepancy. Test every handoff cut, complete/unacknowledged and torn lines, invisible lost registered tail, and surviving recovery authority with workspace gone. E-5/E-6/E-7 observe only the stated durability capabilities.

### SD-IR-07 · MAJOR · PARTIALLY CLOSED · Canonical contracts and exact enrollment

Sections 14 and 20.7 put exact enrollment bytes in M_L, join digest with the owner-bound record and repeat identity checks in the guest and export. This substantively addresses the old host-only association. §7.1 simultaneously says provision carries `schedule=none` and “no schedule key or file”. §10.3, §18.6, R1 §20.1 and V-01/V-03 require the key with exact value `none-provision`. §10.3’s operation table also omits `history-open` from genesis whereas §18.2 and V-01 require it. A faithful parser following one normative clause rejects another’s required positive record. Fix one authoritative conditional schema and derive prose/fixtures from it. Resolve key ordering/cardinality and allowed operations for genesis, provision, record, closeout and recovery. Validate fixture semantics and full-chain joins, separately from local byte hashes. Keep old formats historical-only. Verified enrollment association remains conditional on machine/BIOS mapping E-15 and custody. Include cross-boundary canonical approval/negative vectors and true host/guest consumption of a substituted receipt.

**Existing design findings: 0 CLOSED, 7 PARTIALLY CLOSED, 0 OPEN. Residual severity: 5 BLOCKING, 2 MAJOR. New findings: 0 BLOCKING, 0 MAJOR, 0 MINOR.** The additional sequences above explain residuals within their existing root causes.

## FR-01–18 focused dispositions

| FR | Independent disposition |
|---|---|
| 01 | REVISIONS REQUIRED. Original launch-media counterexample improved. Activation-media settlement, freshness and phase edges still fail. |
| 02 | REVISIONS REQUIRED. Live lock and owned recovery improve. Actual delegate initiation and lost class-J task resolution need enforceable rules. |
| 03 | REVISIONS REQUIRED. Full authority/profile and plan model improve. The clock/freshness/observation window is checked too early. |
| 04 | REVISIONS REQUIRED. Schedule-free successor, complete predecessor search and external survivor direction accepted in principle. Strict pin and worked traces conflict. |
| 05 | REVISIONS REQUIRED. Evidence grammar and acknowledgements improve. Owner custody can fail between verification and last-source removal. |
| 06 | REVISIONS REQUIRED. Durable-byte/framed journal and additive recovery progress. Final cutover and unanchored loss-sensitive history incomplete. |
| 07 | REVISIONS REQUIRED. Exact guest receipt binding substantially addressed. Normative grammar still conflicts, including provision shape. |
| 08 | REVISIONS REQUIRED. Worked cold succession and final recovery do not follow all required state/authority transitions. |
| 09 | ACCEPT WITH QUALIFICATIONS. Effect inventory better grounded. Ordinary 00/04 reads remain projection-only; 01–09, recorder prep, mount side effects, freeze/unfreeze, Hyper-V async and executor records must map to effect classification. Unidentified external changes refuse. |
| 10 | REVISIONS REQUIRED. More discriminators supplied, but fixtures can pass while disputed composition fails. |
| 11 | REVISIONS REQUIRED. Independent matrices below replace the builder’s all-pass assertion. |
| 12 | REVISIONS REQUIRED. Recommendations sufficiently specific for partial owner discussion. No package approval. |
| 13 | ACCEPT WITH QUALIFICATIONS. Empirical dependencies identified with several unsafe or incomplete fallbacks. |
| 14 | REVISIONS REQUIRED. Retain closed-scope candidate while consolidating incompatible rules. |
| 15 | ACCEPT. Accepted governing documents and requirement direction preserved. No governing amendment required. |
| 16 | ACCEPT WITH QUALIFICATIONS. One future implementation with internal milestones and whole-composition gate is suitable after design correction. |
| 17 | ACCEPT. Engineering dispositions unchanged. |
| 18 | REVISIONS REQUIRED. All seven materially improved, five blockers survive. No coherent minimum lifecycle under the normative proposal yet. |

## DR-01–DR-16

| DR | Result | Independent basis |
|---|---|---|
| 01 | PARTIAL | §13 separate activation and guest claims. SD-IR-01 later settlement and replay. |
| 02 | PARTIAL | §§9,12 OS exclusion and recovery attribution. SD-IR-02 initiation/finality. |
| 03 | PARTIAL | §§10–11 canonical A and slots. SD-IR-03 actual effect timing and guest expiry. |
| 04 | PARTIAL | §§18–19 history/pins and final closeout. SD-IR-04,06 pin lifecycle and handoff. |
| 05 | PARTIAL | §§15–17 population and scoped exact retirement. SD-IR-05 loss of last copy. |
| 06 | PARTIAL | §8 GJ1 framing, commit and additive correction. SD-IR-06 final authority and missing-tail completeness. |
| 07 | PARTIAL | §§7,14,20–21 canonical grammar and enrollment. SD-IR-07 parser contradiction. |
| 08 | FAIL | §22 intended transition graph retains blocked edges under §§13/18/19. SD-IR-01,04,06. |
| 09 | FAIL | §23 worked Linux and final traces do not discharge normative pin/cutover prerequisites. SD-IR-04,06. |
| 10 | PARTIAL | §§24–26 coverage present. Diagrams and walkthroughs assert unsupported activation/final commitment and custody. |
| 11 | PARTIAL | §27 arithmetic and deferrals improve. No enforceable actual-effect bound or finished cold sequence. SD-IR-03,04. |
| 12 | PARTIAL | §28 adds fault/operational controls. Actual consumers can still pass same-root contradictory traces. |
| 13 | PASS | §29 outlines coordinated implementation impact and dependency order, with operative enablement deferred. |
| 14 | PARTIAL | §30 supplies all decision materials. Several readiness assessments overstate normative closure. |
| 15 | PASS | §31 maps all seven issues and future verification without changing the engineering register. Closure conclusions are tested independently above. |
| 16 | PASS | §32 preserves governing limits/identity and separates empirical dependencies. This credit concerns coverage and preservation, not adequacy of each empirical fallback. |

**DR totals: 3 PASS, 11 PARTIAL, 2 FAIL.**

## C01–C46

| Criterion | Result | Independent basis |
|---|---|---|
| C01 | PASS | Exact starting baselines and parentage verified. |
| C02 | PASS | Recorded W–AH decisions agree within the owner’s design-only scope. |
| C03 | PASS | Original Assignment 4 report blob, length and digest verified. |
| C04 | PARTIAL | Preserved reconstruction contains the required sections. Original segmented byte equivalence unavailable. |
| C05 | PASS | Earlier independent records and accepted governing materials preserved. |
| C06 | PARTIAL | Alternatives compared. Recommended L5 contract has a later settlement gap. |
| C07 | PARTIAL | Original M_L sequence closes. M_A attach-before-settle is still indistinguishable. |
| C08 | PARTIAL | Replay, terminal and claim rules improve. Activation/clock and unclaimed reboot paths remain. |
| C09 | PASS | OS-held ownership is explicitly distinct from durable journal history. |
| C10 | PARTIAL | Recovery lock and token binding improve. Delegate can initiate after executor death. |
| C11 | PARTIAL | Affirmative finality imposed, but recorded missing J job lacks consistent terminal fallback. |
| C12 | PARTIAL | VM tags and nonce paths are proposed. Privilege/availability and inherited asynchronous attribution are conditional. |
| C13 | PARTIAL | Canonical A is defined. Delegation still does not carry each effective observation deadline. |
| C14 | PARTIAL | Inventory and C1–C10 exist. Actual initiation edge remains under-specified. |
| C15 | PARTIAL | Finite policy includes the last tail. Guest expiry and sub-effect rules violate or obscure the bound. |
| C16 | PARTIAL | Adjacent capacity and modeled bounds improve. Late actual dispatch and accumulation still need enforcement. |
| C17 | PARTIAL | Journal set/pins improve completeness, with inconsistent transition reuse and lost-tail semantics. |
| C18 | PARTIAL | Schedule-free successor shape exists. Actual ordinary pin progression and genesis grammar need correction. |
| C19 | PASS | Retirement settlement, committed closure and independent verification are distinct. |
| C20 | FAIL | Final survivor does not have one consistent authority through the interrupted handoff. |
| C21 | PARTIAL | Complete population and adverse export retries modeled; consumer and loss-sensitive history joins remain. |
| C22 | FAIL | Single destination can fail once after C3 and before source removal. |
| C23 | PARTIAL | Acknowledgement and typed retirement effects improved; intact custody is a separate unmet deletion gate. |
| C24 | PARTIAL | Authoritative committed-by-bytes journal is stated. Cutover and complete recovery prerequisites remain. |
| C25 | PASS | Process, power-loss, file and namespace assumptions explicitly differentiated. |
| C26 | PARTIAL | Additive corrections and refusal specified. Unanchored committed tail cannot always be reconstructed or certified complete. |
| C27 | PARTIAL | Catalog and vectors present. Required/forbidden provision schedule key contradicts §7.1. |
| C28 | PASS | Exact receipt conveyed under R1/R2/medium and checked by guest G3/G4; empirical identity remains. |
| C29 | FAIL | Integrated transition table does not close with strict owner pin and activation/closeout rules. |
| C30 | FAIL | Linux trace reuses the pre-setup pin across later ordinary transitions. |
| C31 | FAIL | Final trace does not establish consistent interrupted survivor authority. |
| C32 | PARTIAL | Branches listed; uncovered attach, delegate, late custody and handoff cuts remain. |
| C33 | PARTIAL | Invariants, diagrams and scenarios exist but inherit the conflicting contract boundaries. |
| C34 | PARTIAL | Earlier rows reassessed. New discriminators still needed for actual composition. |
| C35 | PASS | All seven findings trace to revised sections and candidate tests. |
| C36 | PASS | All fourteen original decisions reassessed and pending/deferred choices identified. |
| C37 | PASS | WP-A/B/C dependencies, deliberate legacy refusal and regression scope described. |
| C38 | PASS | Governing documents, resource constraints and key deferrals preserved as requirements. |
| C39 | PASS | 18 empirical subjects identified and no operational credit awarded. |
| C40 | PASS | Engineering and design registers retained independently. |
| C41 | PASS | Only eight authorized paths in union. |
| C42 | PASS | Identities, direct parentage and published refs verified. |
| C43 | PASS | Observed publication and exact-head workflow queries verified; settings and atomic transport are historical builder claims. |
| C44 | PASS | External builder completion report verified by length and digest. |
| C45 | PASS | Executable diff absent. No unauthorized activity or expenditure appears in reviewed evidence; historical operational assertions remain reported. |
| C46 | PARTIAL | Continuing holds verified. Historical termination of all builder processes cannot be independently reconstructed. |

**C totals: 19 PASS, 22 PARTIAL, 5 FAIL, 0 NOT APPLICABLE, 0 UNVERIFIABLE.** Historical evidence limitations are reflected in the qualified rows. They do not imply a new design defect.

## Integrated lifecycle, scope and verification

- **Genesis and provision.** Use a protected stable host lock established outside the workspace. Pin exact external history and establish bootstrapping record first. Reconcile any state from a partial genesis and preserve unknown resources. Carry the schedule-free shape, closed predecessor set, full successor pin and positive attribution into the first mutation. Model A remains exclusively owner-operated admission-only with no evidence or retention authority. Require a usable provision-retirement path after interruption before attempting live admission.
- **Enrollment, launch and recording.** Capture exact witnessed receipt without circular record authority. Model B binds the exact receipt and machine to the admitted record and permits recording only after guest-verifiable current launch activation. Translate TPLAN/operation/phase boundaries consistently across Linux and Windows. A closed and unconsumed launch, same-machine reattach, unexpected reboot, concurrent phase or mismatched record must refuse before preparatory writes. Require affirmative completion of prior phase work. Keep registry evidence and interrupted attempts.
- **Export and independent preservation.** Verify registered, interrupted, complete, failed, invalid, inconclusive and explicitly deferred cases distinctly. Preserve every incomplete retry, exact observed output, manifest status and independent history. Closure can attest custody without granting success credit. Bind actual source retirement to owner-approved exact uncertainty and preserved bytes. Disconnected retention during effects defeats current proposal.
- **Scoped retirement and successor.** Require current authority, resource and custody evidence at effect initiation. Separately classify supported implicit VM/disk effects and recovery readiness. Establish independently verified Linux closure before any Windows resource effect. Repair pins and typed operations in both positive and interruption traces. Keep approved deferral of active cross-generation continuation.
- **Final closeout.** Build exact retained verification inputs first. Enforce one frozen-source/continuation authority at each interruption point, including while a recovery authority records observations. Retire source, workspace records and identity marker only after verified independent survival. Hold executor exclusion through final settlement and validated survivor. Retest from external retained inputs without workspace dependencies.

The baseline still has host-only registration and later export corroboration (`EvidenceMain.java:123–181`, `PersistentRequests.java:121,206ff`), independent phase-level host admissions and resource checks before subsequent work (`GateBVm.psm1:903–1030`), and compound RemoveVm (:743). No baseline code change addresses these defects. Revision 2’s 50-class effect inventory usefully names the executor boundary and path families. Expand the binding at actual delegate entry and test any previously implicit effect by its observable pre/post state. Treat causality, identity and task finality as separate decisions. A single observable output can be consistent with two different histories.

Model arithmetic retained in §27: 140 GiB ceiling, 30 GiB free-space floor, 5 GiB headroom and one active guest, with stricter admitted limits. Linux 64 GiB before new allowances. Windows 118.5 GiB or 124.5 GiB including the extra 6 GiB. Coexistence 156 GiB under the stated inputs, so Linux scope resources must retire before the next provision. Cumulative allowance 9,076,473,856 bytes includes 16 launches × (16 MiB plus 4 × 1 MiB), up to two additional 4 GiB exports, and ledger/projection/mount allowances. Conditional peak with 124.5 GiB is 142,757,330,944 bytes before transient media overlap. Margin 7,566,524,416 bytes represents only ceiling margin. Actual F: free space and external custody capacity are independent conditions. Retired retained files, temp copy overlap, journal fault/recovery records and per-mount peak must fit or refuse. Full-copy clone estimates and deferred child capacity limits remain as previously reviewed. Checkpoint-free cold minimum and Saved refusal remain appropriate. A final destination change, external job or blocked closeout cannot justify freeing space through unapproved effects.

## RD-01–RD-14 · Owner decisions

The detailed §30 table controls the builder proposal. Builder report §18 places RD-04 under empirical whereas §30 calls the ceilings ready with empirical corroboration. It likewise lists RD-08 as empirical while §30 calls adjacent single-destination verification ready with E-7. Neither difference permits final approval. The timing constraints and last-copy protection need design revisions even if measurements are favorable.

| Decision and direction | Builder option and alternatives | Independent classification, conditions and consequence |
|---|---|---|
| RD-01 activation · Y/Z/AD | Two media and epoch preimage over start-as-activation or writing into evidence. | **DESIGN REVISION REQUIRED.** Keep dual media as a candidate. SD-IR-01 and 03 require explicit guest-visible L5/expiry rules. E-8/10/14/15 then apply. No record-stage effects before selection and review. |
| RD-02 freshness · Z | W_obs 600, W_des 120, Δi 30, epoch 1800; shorter/longer policies considered. | **DESIGN REVISION REQUIRED.** Gate actual initiation on earliest admitted deadline and define no guest grace beyond approved expiry. E-8/11/12 corroborate. Numerical decision waits for corrected semantics. |
| RD-03 admission margin · Z | Sum slot maxima plus epochs and 900, versus fixed margin. | **READY WITH EXPLICIT CONDITIONS** as a calculation method only. Cover actual delegated time, every needed control slot and settlement allowance; prevent new effects after expiry independently. Depends on 02/04 and E-12. |
| RD-04 effect limits · Z | Provisional kind/size D_max and expiry margin, with timeout OUTSTANDING. | **READY WITH EXPLICIT CONDITIONS** as candidate ceilings. Add all effect kinds and count delay at actual invocation. Timeout must preserve live-task uncertainty. E-3/12/17 corroborate. |
| RD-05 live exclusion · AC/AE | OS file lock and delegate secret versus named mutex or service. | **EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION**, after SD-IR-02 specifies late delegation and protected lock-object identity. E-1/2. Refuse all executor mutations without proven exclusivity. |
| RD-06 recovery ownership · AC/AE | Fresh reconcile-only authority, observation first, mutation in later ordinary transition. | **READY WITH EXPLICIT CONDITIONS** as policy, dependent on 05/09 and SD-IR-02/06. Define affirmative task end and expired original recovery. E-3/5. No ambiguous retry. |
| RD-07 workspace marker · AE | Remove last with verified external bytes versus tombstone. | **READY WITH EXPLICIT CONDITIONS** only as design preference. 10/12 and SD-IR-04/06 must establish durable survivor and reusable genesis identity across interruption. Otherwise preserve marker and stop. |
| RD-08 continuing custody · AA | Adjacent targeted rehash on one destination; alternatives second destination or WORM complement. | **DESIGN REVISION REQUIRED.** Single destination can fail after validation. Define the approved independent survivability model, and only then choose protected redundant custody or a bounded equivalent. E-7 cannot prove future availability. |
| RD-09 journal · AE | One GJ1 hash-chained journal and owner-adopted correction versus separate ledgers. | **DESIGN REVISION REQUIRED.** Retain single authority direction. Define exact cutover and anti-loss guarantee for actionable tails. Links 06/10/12 and E-5/6/7. |
| RD-10 final survivor · AE | Destination continuation plus final document and owner register, versus survivor alone. | **DESIGN REVISION REQUIRED.** Specify frozen-source recovery through one authoritative boundary and ensure inputs survive. Depends on 07/09 and SD-IR-04/06. |
| RD-11 cumulative bounds · Z/AB | 16 launches, 3 exports, 4 epochs versus tighter caps. | **READY WITH EXPLICIT CONDITIONS** as a planning envelope. Enforce before effects including retries and observed free space, plus external capacity and shutdown behavior. E-12/17. Limits confer no feasibility credit. |
| RD-12 scope index · X/AE | Journal index and owner pin over separate campaign index. | **DESIGN REVISION REQUIRED.** Retain B with complete scope discovery. Correct pin lifecycle in normal/recovery flows and compare to one minimal staged history if needed. E-5/7. |
| RD-13 positive attribution · AC | WMI Notes tag at creation and nonce-bearing paths over name/path/time. | **EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION.** Verify atomic tag/nonce identity and no lookalike attribution. E-3/9. Inconclusive resources remain held. |
| RD-14 stages and vocabulary · AG/AF | Narrow record/provision/recovery/closeout operations over overloading recording. | **READY WITH EXPLICIT CONDITIONS** as a design direction. One authoritative stage grammar, exact head/operation binding, no inclusion of forbidden old operations. SD-IR-04/07. Governed authorization remains separate. |

Six conditional directions, two empirical-before-final selections and six requiring design revision. None is presently approved. Numerical policy, final activation, safe continuing custody and final closeout remain pending. Checkpoint/Saved-state discard, Git-backed retention, general cross-generation continuation and Model C remain deferred or refused in their established scope.

## E-1–E-18 · Future empirical prerequisites

Labels used here: **1** adequately specified future verification, **2** condition needs clarification, **3** fallback inadequate, **4** failure prevents relevant minimum lifecycle, **5** avoidable through simpler equivalent design. No empirical prerequisite is credited as verified. Any proposed observations require separate authorized disposable/safe conditions.

| ID | Evidence and acceptance condition | Fallback, affected stage and decision |
|---|---|---|
| E-1 · 2,4 | Host JDK contention, exit/kill/crash release and stable protected lock object under all supported paths. Show no second owner through replacement/reopen. | Refuse executor transitions. RD-05/06. |
| E-2 · 2,4 | Actual immutable parent/process identity, secret pipe confinement, delayed child, parent loss and actual invocation deadline. Record process/job and mutation traces. | Refuse effects until a defined equivalent delegation. Alternate ACL files add lifecycle burden. RD-05/06. |
| E-3 · 2,4 | Observe each class-J job to affirmative terminal/inability-to-act, including caller death, lost job ID and recorded job disappearance, boot change. | Hold OUTSTANDING. Authorize separate reboot only if evidence establishes its task-finality semantics. RD-06/13. |
| E-4 · 1 | Observe boot/start/restore behavior in cold model and protected VM config. Confirm unintended starts are observed and stop admission. | Journal ambiguous unexpected starts. Requires a valid guest activation fence even if start controls work. RD-01. |
| E-5 · 2,4 | Demonstrate W3 data durability on the exact host/controller under relevant failures and loss-sensitive tail handling. | Freeze/quarantine when complete authority history cannot be established. Inventory reconciliation alone cannot recover invisible lost records. RD-09/12. |
| E-6 · 1,4 | Verify namespace/segment availability after interruption and exact binding of resumed outcome. | Refuse missing path/segment. Can strand scope, so recovery path must be explicit. RD-09/10. |
| E-7 · 2,3,4 | Verify identity and durable independent retention, capacity, safe destination and required redundancy or stable custody during retirement/handoff. | Preserve source. Same-device accessible bytes or a pre-read are insufficient. RD-08/10/12. |
| E-8 · 2,3,4 | Establish wall/monotonic and boot clock behavior through synchronization/reboot and strict guest deadline. | Refuse unsupported clock assurance. Uptime alone resets before first claim and cannot enforce host expiration. RD-01/02. |
| E-9 · 2,4 | Observe atomic creation tags and nonce-path confinement including delegated partial WMI creation. | Preserve unproven resources and stop provisioning/retirement. Path-only alternative needs its own positive attribution. RD-13. |
| E-10 · 1 | Observe both named media consistently on supported guest systems with exact bytes. | Fixed observed physical controller path may be evaluated under same identity gate. Otherwise refuse. RD-01. |
| E-11 · 2,4 | Verify trusted clock source, monotonic elapsed bounds across host/delegate, discontinuity and actual initiation race. | Treat anomalies as stop. Threshold tuning cannot fix a rule that uses wall time after the monotonic gate. RD-02/04. |
| E-12 · 1,2 | Corroborate authenticated query and defined effect deadlines and stable secure retrieval. Include long deletion tail and aborted dispatch. | Timeouts stop/OUTSTANDING. Findings require normative deadline repair independent of observations. RD-02/03/04. |
| E-13 · 2,4,5 | Observe read-only disk mount/unmount and all indirect host effects; no VHDX mutation. | Refuse if source changes; a separately bounded host copy path is optional only if capacity and authority admit it. RD-08/11. |
| E-14 · 2,3,4 | Validate unique boot IDs across reboot, restore and supported OS; show durable claim join and no unclaimed replay. | Uptime plus wall boot time or one phase per epoch does not prove boot identity. Refuse until equivalent evidence. RD-01. |
| E-15 · 2,3,4 | Prove guest observed SMBIOS and enrolled VM GUID/machine association, including different VM with similar machine values. | Refuse unsupported mapping unless a proven independently bound equivalent exists. VM GUID alone is insufficient guest witness. RD-01/13. |
| E-16 · 1,4 | Demonstrate read-only owner-associated credential, secure context, owner identity and separate write custody. | Refuse live Model B authority. No credentials inspected. RD-01/02/08. |
| E-17 · 1,2,4 | Exact host volume and resource inventory, active/hidden/saved growth, simultaneous transient and abandoned retained objects under stricter limits. | Refuse actual admission, never delete to obtain capacity. RD-03/04/11. |
| E-18 · 1,4 | Observe supported cold checkpoint-free path on both OSes, and allow no automatic snapshots/Saved revival. | If minimum cannot run within approved capabilities, return to owner. Preserve proof obligations. RD-13/14. |

Prototype evidence for lock, device, VM/job attribution and boot behavior requires explicitly authorized disposable resources or an existing independent evidence source. It cannot depend on first running the persistence path whose prerequisite it is meant to establish. The design must specify such paths before asking for operational authority. No empirical dependency can substitute for logical consistency of activation, pinning, or custody.

## Complexity and test adequacy

The design grows from 183,205 to 328,356 bytes, extends record families from 10 to 18, diagrams 8 to 12, scenarios 28 to 51 and proposed acceptance tests 48 to 92. A canonical journal that doubles as the scope index is useful. Independent head pins, process-owned host exclusion, phase claims and authenticated retained populations serve distinct facts. The additional complexity is justified only if these mechanisms can compose. Necessary consolidation is one authority/pin lifecycle, one actual mutation/delegation deadline contract, one guest-visible activation boundary, one stable custody boundary, one journal handoff state machine and one schema. Keep byte vectors generated from canonical specifications and derive diagrams/traces from normative transitions. Optional later optimization includes fewer owner approvals under a separately approved exact multi-slot, single-operation transition, reducing media churn after replay safety is proven, and treating unnecessary read-only projections as disposable outputs. A campaign-wide approval channel or feature-overloaded stage would require new owner decisions.

The 92-row matrix introduces more targeted fault and empirical coverage. Preserve its insistence on real admission/classification code with seams only around external facts/effects. Require these discriminators in their production compositions:

1. Stop before guest effects with only M_L, with M_A physically present at the unresolved boundary under the final selected contract, or with an otherwise authentic stale launch. Test both claims and actual recorder ancillary writes.
2. Terminate the executor after delegate checks but before invocation. Delay asynchronous task completion and observe unchanged input before any potential late effect. Start two recovery contenders and observe exact exclusive task outcomes.
3. Violate only actual invocation time/age, including late C3, C5/C7 delays, guest skew, unknown owner state and the final non-VM tail, while all earlier checks pass.
4. Run the complete Linux-to-Windows trace through the real admission shape and then attempt a stale Gen 3 re-use after a completed ordinary transition. Check fresh pinned authority, retained unidentified branches, exact successor set and actual final verification after workspace removal.
5. Introduce a single independent destination loss after rehash and before deletion. Verify continuing retained bytes or refusal. Inject interruption on each side of final handoff and test that a new recovery can uniquely identify authority without deleting evidence or reading unavailable workspace data.
6. Reject a v3 validator pair that disagrees on mandatory `schedule=none-provision`. Replay the intended positives/negatives under both producers and consumers and check framing and whole-trace digests separately. Individual literal digests can match even when a locally valid record cannot be consumed.

Independent in-memory checks reproduced all 20 positive vector lengths and SHA-256 digests in §21.1. The nine journal frames V-06–V-14 match their declared body hashes and internal predecessor links. Those checks establish the literal byte examples. Semantic acceptance still needs a single normative grammar and a valid production transition history.

No SQL, build, test, Hyper-V experiment or runner operation was executed. These are future acceptance tests. WP-A must first establish the state, locking, journal and authority contracts. WP-B should consume those for admission, media and evidence. WP-C should compose retained evidence, exact retirement and external closeout. Each milestone must remain inert for operative use until the complete composition passes independent review, including historical inspect-only rollback with durable records preserved. Require focused regression around changed entry points, no repeat of accepted W16 without a changed dependency. This is a preparation design review and provides no formal proof credit.

## Engineering register, governing requirements and next stage

The 59 engineering findings remain **43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN**. D4-43-IR-02 needs implemented and independently verified pre-effect launch/phase admission and exact custody population plus later named guest observation. D4-43-IR-03 needs implemented effect authority, ownership, freshness and resource constraints with later actual host admission/capacity evidence. D4-44-IR-02 needs exact ongoing independent custody, indirect retirement, reliable recovery and final closeout demonstrated through integrated and subsequently authorized operations. All three design-adequacy dispositions are **inadequate**. D4-44-IR-01 remains CLOSED in its historical record-shape scope. The other thirteen partials remain at baseline. No previously accepted engineering finding is reopened here.

Retain Architecture C, Gate A and exact six-field comparisons, versioned process identity and calendar attribution, exact CAS, fence and lock rules, conservative automatic takeover and Proof 2(f)/(q). Preserve AU-5, AU-6, AU-7, AU-9, OD-R5, OD-R10, B-7, D-8, V-H(6), approved Windows lifecycle and installer/product results, exact independent retention, native rename and real stalled-copy obligations, and formal Gate B eligibility. The governing prerequisites neither require a specific L5 event nor prescribe a cleanup journal mechanism. A properly authorized subordinate preparation design can satisfy those requirements. **No governing amendment is presently required.** New feasibility operation names confer no operational authority.

Recommend one bounded Revision 3 instruction covering the seven existing findings together, centered on two corrected end-to-end traces with exact owner issuance points and provable interrupted paths. Require focused independent re-verification of the revised contracts and affected tests rather than repeating historical engineering or archive verification. The owner can decide bounded design directions separately from empirical numbers, operational compatibility or implementation. Implementation consideration requires adequate revised design, owner acceptance and explicit future authorization. Persistent operations additionally require implemented and independently reviewed whole composition, safely established empirical and trust prerequisites, named per-stage owner authorization, sufficient verified custody/capacity, and continued formal authorization boundaries.

## Review limitations and stop

This was read-only Git, document and static source analysis, remote read-only workflow inspection, independent byte hashing and arithmetic. No live trust, durability, credential, VM or formal proof observation. Original segmented Assignment 5 source was unavailable for byte comparison. The reconstructed commission and owner records establish adequate review scope. No project build, test, SQL, CI activity or operational procedure ran. No repository mutation or unauthorized operation. Additional paid expenditure **$0**. Saved to Codex outputs because F: is outside writable roots.

**Architecture C RETAINED WITH SPECIFIED CONDITIONS · Gate A ACCEPTED · Draft 8, Plan Rev 7 and supplement ACCEPTED · Assignment 4 verdict accepted · Assignment 5 design PROPOSED · Assignment 6 complete · RD-01–14 pending · E-1–18 unverified · corrective implementation and persistent operations NOT AUTHORIZED · AU-9 NOT AUTHORIZED · Gate B UNACCEPTED · Gate C NOT AUTHORIZED · WP2 HOLD · implementation transfer DEFERRED · additional paid expenditure NOT AUTHORIZED.**

Await owner instructions.
