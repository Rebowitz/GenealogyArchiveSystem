# Gate B Preparation-Control Subsystem Design — D4-46 Assignment 7 Traceability (Revision 3)

> **BUILDER TRACEABILITY — NOT AN INDEPENDENT FINDING-CLOSURE RECORD**
>
> This document traces Revision 3 of the proposed preparation-control subsystem design to the seven residual design
> findings of the Assignment 6 independent re-verification (D4-46-SD-IR-01 to SD-IR-07) and to commission requirements
> CR-01 to CR-14.
>
> - Revision 3 is **PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT RE-VERIFICATION**.
> - Every finding remains **PARTIALLY CLOSED** in the independent register. No finding is closed here.
> - No empirical prerequisite is verified.
> - The engineering register is unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).
> - Assignment 8 (focused independent re-verification, D4-46AT) is approved as the next stage and is **not released**.

## 0. Identities

| Item | Identity |
|---|---|
| Revision 3 design | `docs/PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`: 302,908 bytes, 4,163 lines, SHA-256 `1d96835bbe52f67df1c458427f1c14487d65e763135223e852a650bc2e929574` |
| Revision 2 design (replaced) | Commit `32f6a700b31a87622309a6c3d7b9d9778f0bdabc`, blob `e553762962a6409bfd6c8aec2d1e1ac34b92aab0`, 328,356 bytes, 3,724 lines, SHA-256 `be34946d0c47821738c43a7ad23b5ccf9d2face9ba42984582cb56aa3a161ddb` |
| Assignment 6 report (answered) | `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`, 50,487 bytes, SHA-256 `aaebcf91f1e66e82daf921f742dbecd3e32748c9953e6b279a6986b68322607d` |
| Commission | `docs/PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md` (preserved in Commit A `a8a68d7`) |
| Owner directions applied | D4-46AI to D4-46AT (recorded in Commit A) |
| Governing baseline | `b2cbd5836e9a761e9a971c76abb035cea06a5740` (unchanged) |
| Executable baseline | `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed` (unchanged; no source modified) |

**Section references.** In this document, "§n" means a section of **Revision 3**. Revision 2 sections are written as
"Rev 2 §n".

---

## 1. Working method (Stages A–G)

| Stage | Performed | Result |
|---|---|---|
| A. Establish inputs | Read the Revision 2 design, the Assignment 6 report, the commission, the decision register, the readiness inventory and the baseline sources named in Revision 2 §4 | Inputs identified (§0) |
| B. Reproduce counterexamples | All seven reproduced analytically against Revision 2's normative text | §5 of the design; every one reproduced |
| C. Consolidate contracts | One governing section per contract (design §1.3) | 11 contracts, each with a single statement |
| D. Demonstrate composition | Trace A (§22), Trace B (§23), Trace C (§24) | No transition blocked; supported interruptions recover |
| E. Reconcile dependent material | Invariants, transition table, diagrams, scenarios, tests, RD, E, resources | §20, §21, §25–§30 |
| F. Builder consistency review | Section 6 of this document | Defects found during consolidation were corrected before publication |
| G. Publish bounded changes | Commit B: five paths. The design, this document and the three registers. | See the external report |

**Vectors.** A temporary script outside the repository generated and checked every vector. It is not a deliverable
and no project code was executed. It ran **84 checks**, and all passed:
- 19 positive vectors (V-01 to V-19), including the 15-line V-08 excerpt;
- 22 negative vectors;
- the cross-record joins listed in §19.1.

The vectors embedded in the published design were re-extracted and re-hashed against the generator output, with no
mismatch.

---

## 2. Finding-by-finding traceability (17 items each)

### 2.1 D4-46-SD-IR-01: Guest admission cannot establish settled current launch

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-01 |
| 2 | Severity / disposition | BLOCKING; PARTIALLY CLOSED (Assignment 6; unchanged) |
| 3 | A6 counterexample | ATTACHED (M_L) and EPOCH-COMMITTED committed; M_A built and physically attached; the executor dies before ACTIVATION-ATTACHED; the VM is started by any path; G1–G9 all pass. The guest admits in L4, which Rev 2 §13.4 declares non-consumable. A further settlement medium recreates the gap one stage later. (Design §5.1) |
| 4 | Rev 2 deficient provision | Rev 2 §13.4 (consumable only in L5–L7, L5 requires ACTIVATION-ATTACHED); §13.5 G5 (checks only the preimage and the LAUNCHED/ATTACHED chains); §20.7 (M_A content) |
| 5 | Owner direction | D4-46AK: epoch commitment preferred as the guest-visible boundary; attachment settlement a host custody and recovery fact |
| 6 | Rev 3 correction | The guest-visible boundary is the **acknowledged EPOCH-COMMITTED**. The secret s_e leaves executor memory only after that acknowledgement, in the single epoch medium. The host treats the epoch as **possibly active from EPOCH-COMMITTED** whatever the attachment state. LAUNCH-TERMINAL requires Off with finality, a claims observation after the last Off, detach settled, every `not_after` passed and no unsettled INTENT. The guard G1–G9 sits inside `PersistentRequests.admit` before every recorder write. |
| 7 | Corrected normative provision | §12.1 (boundary and safety conditions), §12.2 (medium), §12.3 (U0–U10 and terminal rule), §12.4 (attachment recovery), §12.5 (G1–G9), §12.7 (case list) |
| 8 | Schemas | R1 (`record` operation); R3 LAUNCHED, EPOCH-COMMITTED, MEDIUM-BUILT, LAUNCH-TERMINAL; R5 `claim_format=2`; R6 `medium_format=4` (V-08, V-09, V-10) |
| 9 | Transitions | `record` (launch); `record` (close-launch remainder); `reconcile` (§20.1) |
| 10 | Invariants | I-2, I-3, I-4; DI-2 (revised), DI-16, DI-21 (new) |
| 11 | Trace steps | A04 seq 90–138 (§22.3); B1, B1′, B1″ (§23.1) |
| 12 | Scenarios | 5–8, 26, 27, 29–31, 52, 61 |
| 13 | Tests | TM-P02, P03, P04, P15, P17; N01, N02, N05, N26–N32, N34, N35, N53, N59–N61, N63, N84, N85 |
| 14 | Empirical prerequisites | E-8 (guest clock sync status and δ), E-10 (label, IMAPI), E-14 (boot identity), E-15 (SMBIOS mapping); E-4 non-blocking |
| 15 | Owner selections | RD-01 (mechanism), RD-02 (T_epoch, δ_guest) |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm: (a) that no medium carrying s_e can exist before EPOCH-COMMITTED is acknowledged on J, A and B; (b) that every host decision uses *possibly active* and never attachment settlement as evidence of non-consumption; (c) that the terminal rule captures all consumption; (d) that G1–G9 precede every write of every §4.1 entry point; (e) that admission inside the window during an unsettled attachment is acceptable under D4-46AK |

**Why the counterexample cannot produce the deficient result.** The deficient result was that the guest admits in a
state the host's contract declares non-consumable. In Revision 3:
- The host's contract declares the epoch consumable, or *possibly active*, from EPOCH-COMMITTED onward, so step 6 of
  the counterexample is a permitted admission. It is recorded and captured, not a contradiction.
- No later host fact is a guest admission condition, so no "second stage" exists to attach before settling.
- The variant that matters for safety is an executor dying **before** EPOCH-COMMITTED. That variant cannot produce a
  medium, because s_e is lost with the process.

**Residual.** A premature boot by an operator (outside the executor's start slot) is admitted within the window. It is
detected (ANOMALY → U9) and captured, not prevented. This is consistent with the trusted-operator boundary.

### 2.2 D4-46-SD-IR-02: Transition and recovery ownership lacks a live exclusion contract

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-02 |
| 2 | Severity / disposition | BLOCKING; PARTIALLY CLOSED |
| 3 | A6 counterexample | The delegate passes its once-only parent check and is descheduled. The executor dies and the OS releases the lock. A recovery executor acquires the lock. The delegate resumes and calls the Hyper-V verb before `initiate_before`. Also: a recorded job id that disappears without an observed terminal state has no finality path. (Design §5.2) |
| 4 | Rev 2 deficient provision | Rev 2 §9.3 (one parent check "before initiating anything"); §9.2 (lock released on exit); §12.3 R1/R2 (recovery takes the lock; marker enumeration); §11.4 (boot-epoch finality only when no job id) |
| 5 | Owner direction | D4-46AL: prefer eliminating unnecessary delegation; fresh reconcile-only recovery; exclusive recovery; affirmative finality; a missing process, missing job, timeout or unchanged resource is never finality |
| 6 | Rev 3 correction | File effects run in-process (delegation eliminated). One effect host per transition runs only VM, ISO and mount verbs. Lock ranges: every executor acquires **E1 then E0**, and the effect host holds E1 for its life. Invariant: while an effect host lives, only its parent can hold E0, and no recovery can start. At the gate, the effect host performs a live round trip with the executor (`gate`/`go`) and probes E0 (if E0 is acquirable, the parent is gone, so it refuses). Finality is defined per class; a lost job stays OUTSTANDING except under E-3-qualified VMMS-restart finality. Recovery is a fresh `reconcile` that only observes. |
| 7 | Corrected normative provision | §9.1–§9.7; §11.2 C6–C9; §10.4 |
| 8 | Schemas | R3 TRANSITION-OPEN (`effect_key`), INTENT, INITIATED (`by`, `budget_ms`, `gate_ms`, `return_ms`, `job`, `late`), ABANDONED, OUTSTANDING, FINALITY, RECONCILED, TRANSITION-RESOLVED; R1 `recovers` / `adopts_correction`; R15 EH1 (V-11); V-05 |
| 9 | Transitions | All ordinary transitions (ownership); `reconcile`; remainder authorities (`after`) |
| 10 | Invariants | I-8; DI-9, DI-10 (revised), DI-11, DI-19 (revised) |
| 11 | Trace steps | B1 seq 104–110, B1′ (safe refusal), B2a, B2b (§23) |
| 12 | Scenarios | 3, 25, 32–34, 44, 45, 53, 60 |
| 13 | Tests | TM-P11, P16, P18; N20, N21, N42, N43, N51, N52, N57, N58, N64–N68 |
| 14 | Empirical prerequisites | E-1 (two-range release; Java ↔ .NET interoperation), E-2 (parent identity, stdin, E0 probe), E-3 (job finality across a VMMS restart), E-9 (tag atomicity) |
| 15 | Owner selections | RD-05, RD-06, RD-13 |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm the E1-before-E0 ownership proof (§9.2); that every conflicting activity is excluded while any producer could still initiate; that the post-boundary window (H6/H7 → H8) cannot coincide with recovery; that class finality never relies on absence or timeout; that the fail-closed outcomes when E-1, E-2, E-3 or E-9 fail are acceptable |

**Why the counterexample cannot produce the deficient result.** The deficient result was an initiation by an orphaned
producer while a recovery executor was active.
- **Parent dies before the boundary.** If the parent dies before the effect host's H6/H7 boundary, the H6 probe
  acquires E0 and the effect host refuses.
- **Parent dies after the boundary.** If it dies after the boundary, the invocation may proceed, but the effect host
  still holds E1. A recovery executor fails at E1 and writes nothing until the effect host exits, and its finality
  step then sees class H/J producers through E1 and the job record.
- **Lost job id.** A lost job id yields no classification (FINALITY pending → STOPPED) unless E-3 is established.

**Residual.**
- **Interruption cases.** If E-3 fails, class-J slots with lost job evidence stay OUTSTANDING permanently. That is a
  disclosed feasibility limitation (§30.3), not an unsafe outcome.
- **VMMS restart.** Restarting VMMS to obtain finality needs a separate owner authorization.

### 2.3 D4-46-SD-IR-03: Final effect commitment does not bind complete authority, withdrawal and resources

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-03 |
| 2 | Severity / disposition | BLOCKING; PARTIALLY CLOSED |
| 3 | A6 counterexample | Observation at t=0, INTENT at t=25 (`initiate_before` 55), C7 at t=29 (age 29 ≤ 30), delegated API call at t=45 (passes `initiate_before`): a 45-s-old observation against the 30-s bound. Host clock step back extends the UTC deadline. Guest admits to `not_after` + δ (300 s) and lets a phase "finish its current writes" without bound. (Design §5.3) |
| 4 | Rev 2 deficient provision | Rev 2 §11.2 C3/C5/C7/C8; §9.3 (delegate checks only `initiate_before`); §13.5 G6 (`not_after` + δ); §13.6 (unbounded completion writes) |
| 5 | Owner direction | D4-46AM: earliest controlling deadline at actual initiation; conservative clock uncertainty; no new effect after expiry; new versus settling effects distinguished; methodology approved conditionally; numbers not approved |
| 6 | Rev 3 correction | **One controlling deadline D_ctrl** per slot: the minimum of authority expiry less margin, owner freshness, target, resource and custody freshness (measured from each observation's **request** instant), the slot deadline from intent, epoch or phase bounds and admitted constraints. It is all on the executor's monotonic clock, with UTC converted once at open, reduced by σ_host, and with an anomaly treated as expiry. It is carried to the initiator as a **budget** measured on the initiator's own clock from its own gate request; the initiator refuses unless now − h1 ≤ r − g. Late initiation is **detected** (`return_ms > budget` → `late=possible` → ANOMALY → stop). Guest: `admit_by = not_after − δ − phase_max`; every new sub-effect is checked against `not_after − δ − g`; after the deadline only settlement writes are allowed. |
| 7 | Corrected normative provision | §10.3 (D_ctrl), §10.4 (initiation semantics and gate allowance), §10.5–§10.8, §11.2, §11.4, §12.6 |
| 8 | Schemas | R1 `freshness` (`P2|…`), `valid_until`; R3 OWNER (`sent_ms`), OBSERVATION (`sent_ms`), INTENT (`deadline_ms`), INITIATED, ANOMALY (`clock`, `late-initiation`), TRANSITION-OPEN (`utc0`, `margin_s`); R2 `phase_max_s`; R5 `admit_by` (V-10) |
| 9 | Transitions | All |
| 10 | Invariants | I-1, I-3, I-6; DI-4, DI-15, DI-16 (revised) |
| 11 | Trace steps | A04 (V-08 `budget_ms`, `gate_ms`, `return_ms`), A17 designated reads |
| 12 | Scenarios | 4, 9, 10, 23, 35–37, 54, 55 |
| 13 | Tests | TM-N06, N07, N08, N38, N39, N40, N56, N62, N69–N71, N85 |
| 14 | Empirical prerequisites | E-8, E-11 (σ_host, anomaly), E-12 (latency, D_max, g), E-17 |
| 15 | Owner selections | RD-02, RD-03, RD-04, RD-11 |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** (with the stated residual below) |
| 17 | Independent closure verification | Confirm that D_ctrl includes every applicable bound; that the budget derivation (e1 ≥ h1) is conservative; that every effect class has an enforceable admission boundary (§10.4); **that the detected-late-initiation treatment is an acceptable "equivalent protected mechanism" for the irreducible scheduling delay**; that guest sub-effects after the deadline are settlement only and finite |

**Why the counterexample cannot produce the deficient result.** The deficient result was a **contract-permitted**
invocation on a 45-second-old observation. Under Revision 3, the gate request at t=29 receives a budget of 1 s
(D_ctrl = 30), and the effect host's own check (1 − 2 < 0) refuses. No contract-compliant path reaches an invocation
at t=45. A UTC step back cannot extend any bound, because bounds are monotonic after a single conservative conversion.
The guest window can only shrink with δ.

**Residual (stated, not hidden).**
- **What remains possible.** On a general-purpose OS, a thread can be descheduled between the final check (H7) and
  the API call (H8). A physically late invocation therefore remains possible.
- **How Revision 3 treats it.** It is a **detected contract violation**: one invocation at most, then ANOMALY and
  stop, with the owner informed. It is never a permitted outcome.
- **Not atomicity.** The design does not claim atomicity.
- **Assessment.** The builder considers this the "justified bound or equivalent protected mechanism" that CR-03 §11.3
  allows. Whether it is acceptable is expressly left to the independent reviewer (item 17).

### 2.4 D4-46-SD-IR-04: Succession cannot establish complete predecessor history or finalize itself

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-04 |
| 2 | Severity / disposition | BLOCKING; PARTIALLY CLOSED |
| 3 | A6 counterexample | Rev 2 Trace A reuses Gen 3 (pinned at seq 52) for a separate record transition after setup records 53–58; Rev 2 §18.3 C2 then refuses, so the trace cannot proceed. The same holds for Gen 5 cleanup → close-scope, and for bootstrap "a new one pinned at seq 8" without a counted approval. (Design §5.4) |
| 4 | Rev 2 deficient provision | Rev 2 §18.3 C2 and Rev 2 §23.1 (trace), which are mutually inconsistent |
| 5 | Owner direction | D4-46AN: a fresh, strictly increasing, owner-pinned authority per ordinary transition; quantify owner interactions; no multi-transition optimization |
| 6 | Rev 3 correction | P1–P7. One authority, one transition, one operation. The pin equals the exact current acknowledged head at TRANSITION-OPEN (refusal writes nothing). Generation is strictly increasing. An authority is consumed at open. Recovery is pinned the same way. There is no campaign authority. Scope states are derived. The predecessor list is derived from SCOPE-OPENED records. |
| 7 | Corrected normative provision | §16.1–§16.7; §18.1 (R1 grammar: single `operation`) |
| 8 | Schemas | R1 `history_head`, `generation`, `operation`, `closures`, `prior`, `after`; R3 TRANSITION-OPEN, SCOPE-OPENED, SCOPE-CLOSED (V-13), GENESIS (V-07); R10 closure |
| 9 | Transitions | All 17 Trace A transitions; `close-scope`; `retire-provision`; successor `provision` |
| 10 | Invariants | DI-6, DI-13 (revised), DI-14 |
| 11 | Trace steps | §22.1 (pins 12, 69, 89, 138, 174, 220, 304, 314, 371, 397, 446, 482, 528, 612, 622, 642); §22.1a walk |
| 12 | Scenarios | 1, 16–18, 38–42, 56 |
| 13 | Tests | TM-P01, P08, P09, P17, P20; N47–N50, N54, N72–N74 |
| 14 | Empirical prerequisites | None specific (owner-device procedure); E-7 for the closure copies at A and B |
| 15 | Owner selections | RD-12, RD-14; owner workload acceptance (25 mandatory actions) |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm that Trace A's pins and generations satisfy P1–P7 at every step (the generator verified the arithmetic); that no rule requires a generation to span transitions; that the owner workload is correctly counted; that predecessor derivation detects omission, forks and abandoned scopes |

**Why the counterexample cannot produce the deficient result.** Gen 3 is consumed by its own `setup` transition (P4).
The record transition is a new authority, Gen 4, pinned at seq 89, the setup transition's last record (V-03). There is
no rule under which an earlier, closed transition's records follow a pin. Every pin is the immediately preceding head,
so the Revision 2 contradiction cannot arise. Bootstrap (A01 → A02) and cleanup → close-scope (A07 → A08) follow the
same rule.

### 2.5 D4-46-SD-IR-05: Retained evidence can lose its last verified copy during retirement

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-05 |
| 2 | Severity / disposition | BLOCKING; PARTIALLY CLOSED |
| 3 | A6 counterexample | CUSTODY-VERIFIED at t=0 at the single destination. The destination fails undetected at t=5. The evidence-disk delete initiates at t=10 and settles. Zero copies remain. (Design §5.5) |
| 4 | Rev 2 deficient provision | Rev 2 §16.3 mechanism (b), adjacent re-verification of one destination; single-failure model |
| 5 | Owner direction | D4-46AO: single-destination adjacency rejected; survive one independent destination failure at any moment; prefer two verified copies in distinct failure domains; apply to all retained populations; no inference of independence from directories or labels |
| 6 | Rev 3 correction | Two retention destinations A and B on distinct physical devices: observed serials plus an owner-attested domain declaration bound in GENESIS and every authority. A source-removal slot passes only if both destinations are present (≤ 30 s), every member it removes is verified at both (≤ 900 s), the receipt lists it with both digests, and a fresh owner read is taken. A detected failure → degraded → restoration to B′ under a fresh authority. An acknowledgement never waives dual custody of preserved members. Capacity is stated. |
| 7 | Corrected normative provision | §15.1–§15.8; §8.6 (degraded); §14.1 (C8) |
| 8 | Schemas | R1 `custody`; R3 OBSERVATION `custody` (V-12), MIRROR-STATE; R7 `custody_format=2`; R8 `receipt_format=4` (`copy`, `ack` V-17); R9 `plan_format=4` (`custody=`) |
| 9 | Transitions | `preserve`, `cleanup`, `close-scope`, `final-closeout`; `reconcile` (restoration) |
| 10 | Invariants | I-4, I-5 (strengthened); DI-5, DI-7, DI-17 (revised) |
| 11 | Trace steps | A06, A07 (V-12 at 233); Trace C C1a/b/c, C2, C3, C4, C5 (§24) |
| 12 | Scenarios | 11–16, 19, 24, 43, 51, 57, 62 |
| 13 | Tests | TM-P06, P07, P19; N10–N15, N36, N37, N56, N75–N77 |
| 14 | Empirical prerequisites | E-7 (two destinations, identity, capacity), E-19 (synchronous mirrors), E-18 |
| 15 | Owner selections | RD-08 (physical arrangement and availability), RD-11 (`dest_reserve`) |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm survivability for a single failure at every moment (before, during and after the removal); that the design does not depend on detection; that every retained population (journal, receipts, closure documents, final inputs, survivor, activation records) is dual-held; that the acknowledgement cannot reduce protection; that common-mode exclusion by owner attestation is acceptable |

**Why the counterexample cannot produce the deficient result.** At t=10 the removed members are held verified at
**both** A and B. The t=5 failure of one destination leaves the other's verified copy. The removal itself is not a
failure, and the model permits one independent failure at any moment, which leaves at least one verified copy (§15.3
table).

**Residual.** Common-mode or double failure is outside the supported model and is stated, not hidden. The existence
of two suitable destinations is an owner prerequisite.

### 2.6 D4-46-SD-IR-06: Durable journal commitment and interruption recovery are underspecified

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-06 |
| 2 | Severity / disposition | MAJOR; PARTIALLY CLOSED |
| 3 | A6 counterexamples | **A:** interrupt after FINAL-HANDOFF; a verifier following Rev 2 §18.2 selects an absent destination continuation, or accepts a recovery-only continuation lacking the prefix. **B:** an acknowledged LAUNCHED is lost by power loss with a non-durable flush; reconciliation finds a matching inventory and certifies an incomplete history. (Design §5.6) |
| 4 | Rev 2 deficient provision | Rev 2 §18.2, §19.3 F6, §19.5 (handoff and continuation); §8.7 and §8.8 (lost-tail detection and anchors) |
| 5 | Owner direction | D4-46AP: prefer an enduring journal outside the workspace from genesis; evaluate eliminating transfer; marker removal only conditionally |
| 6 | Rev 3 correction | One enduring journal J under `%ProgramData%` from genesis, with **synchronous mirrors at A and B**. A record is **acknowledged** only after it is committed and read back in all three copies; nothing depends on an unacknowledged record. **No transfer exists.** Final closeout writes FINAL-SETTLED, then the survivor at A and B, then HISTORY-SEALED, in place. Torn tail, missing copy, J loss and divergence are each handled by additive correction (TORN-TAIL, COPY-RESTORED, JOURNAL-RESTORED, CONFLICTING-APPEND). `workspace.id` removal is conditional. |
| 7 | Corrected normative provision | §8.1–§8.10; §17.1–§17.6 |
| 8 | Schemas | R3 GJ2 framing, SEGMENT-OPEN, MIRROR-STATE, CORRECTION-PROPOSED (V-18), CORRECTION-ADOPTED, FINAL-SETTLED (V-14), HISTORY-SEALED (V-15); R11 `final_format=2` (V-16); R18 |
| 9 | Transitions | Every journal write; `final-preserve`; `final-closeout`; `reconcile` |
| 10 | Invariants | DI-1, DI-12 (revised), DI-18, DI-20 (new), DI-22 (new) |
| 11 | Trace steps | A17 seq 643–683 (§22.4); B2a; B2b seq 675–698 (§23.2) |
| 12 | Scenarios | 18, 28, 42, 46–49, 58, 63 |
| 13 | Tests | TM-P13, P18, P20; N25, N41, N44, N45, N55, N78–N80, N86 |
| 14 | Empirical prerequisites | E-5, E-6 (J device), E-19 (mirror devices) |
| 15 | Owner selections | RD-07, RD-09, RD-10; J allowance (RD-11) |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm that exactly one authoritative history exists at every boundary; that no acknowledged record can be lost by one device loss; that the completeness statement (§8.9) never infers completeness from absence; that verification after workspace retirement needs only A or B and the owner register |

**Why the counterexamples cannot produce the deficient results.**
- **A.** There is no FINAL-HANDOFF and no continuation, so there is no second candidate history to select. Recovery
  appends to J like every other record.
- **B.** LAUNCHED is acknowledged only after it is present and read back on J, A and B. Losing J's tail leaves the
  mirrors holding it, and recovery finds it (TM-N86). A record that was never acknowledged authorized nothing, so its
  loss changes no outcome.

**Residual.** Loss of two of the three devices is outside the model. Every transition needs both destinations
connected (E-19).

### 2.7 D4-46-SD-IR-07: Record grammar and enrolment association do not support all consumers

| # | Item | Content |
|---:|---|---|
| 1 | Finding | D4-46-SD-IR-07 |
| 2 | Severity / disposition | MAJOR; PARTIALLY CLOSED |
| 3 | A6 counterexample | Rev 2 §7.1 ("no schedule key") versus §10.3, §18.6, §20.1 and V-01/V-03 (`schedule=none-provision`): two parsers disagree on V-01. §10.3's genesis row omits `history-open`, which §18.2 and V-01 require. (Design §5.7) |
| 4 | Rev 2 deficient provision | Rev 2 §7.1; §10.3; §20.1 |
| 5 | Owner direction | D4-46AR: one conditional schema; `schedule=none-provision`; consistent `history-open`; historical formats inspection-only |
| 6 | Rev 3 correction | One presence table per family (R / N / F, no optional key) selected by one discriminator. `schedule=none-provision` is required for every provision-stage authority. `history-open` appears in the single operation table. Formats are bumped; legacy and Revision 2 formats are inspection-only. Receipt joins are re-stated. 14 families. |
| 7 | Corrected normative provision | §7, §7.1, §13.3, §18 (catalog), §19 (vectors) |
| 8 | Schemas | All 14 families; R1 presence table; V-01 to V-19; NV-01 to NV-22 |
| 9 | Transitions | All (parsing at TRANSITION-OPEN) |
| 10 | Invariants | DI-1, DI-3 |
| 11 | Trace steps | Every authority in Trace A (V-01 to V-04), V-05 in Trace B |
| 12 | Scenarios | 27, 50, 59 |
| 13 | Tests | TM-P12; N03, N04, N09, N46, N81, N82; C01–C06, C08 |
| 14 | Empirical prerequisites | E-15 |
| 15 | Owner selections | RD-14 |
| 16 | Builder disposition | **PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION** |
| 17 | Independent closure verification | Confirm that the catalog covers every record named in §8–§17; that the presence table is unambiguous; that the vectors reproduce; that NV-11/NV-12 are refused by joins; that no second normative statement of any grammar remains |

**Why the counterexample cannot produce the deficient result.** Only one rule exists, the §18.1 presence table, and
§7.1 now defers to it by withdrawing the Revision 2 statement. V-01 carries `schedule=none-provision` and
`operation=history-open`, and both appear in that single table. NV-01 to NV-03 and NV-05/NV-06 show the refusals.

---

## 3. CR-01 to CR-14 completion dispositions

| CR | Requirement | Design location | Disposition |
|---|---|---|---|
| CR-01 | Guest-visible activation boundary | §12, §4.1, §5.1 | **COMPLETE — PROPOSED** |
| CR-02 | Execution ownership, delegation and recovery | §9, §5.2 | **COMPLETE — PROPOSED** (E-1, E-2, E-3 and E-9 remain empirical; fail-closed fallbacks stated) |
| CR-03 | Actual-initiation authority, freshness and resources | §10, §11, §12.6, §5.3 | **COMPLETE — PROPOSED**. The irreducible scheduling-delay residual is explicitly addressed (§10.4) and submitted for independent judgment (§2.3 item 17). Numbers are not approved. |
| CR-04 | Owner pins, predecessor history and succession | §16, §22, §5.4 | **COMPLETE — PROPOSED** |
| CR-05 | Continuing independent custody and retirement | §15, §24, §5.5 | **COMPLETE — PROPOSED** (physical destinations are an owner prerequisite) |
| CR-06 | Authoritative journal and final closeout | §8, §17, §23.2, §5.6 | **COMPLETE — PROPOSED** |
| CR-07 | Canonical conditional schemas and receipt binding | §7, §13.3, §18, §19 | **COMPLETE — PROPOSED** |
| CR-08 | Trace A | §22 (22.1, 22.1a, 22.2–22.5) | **COMPLETE — PROPOSED**. A01, A04 and A17 are itemized exactly; other transitions have illustrative record counts (stated in §22.1). |
| CR-09 | Trace B | §23 | **COMPLETE — PROPOSED** |
| CR-10 | Trace C | §24 | **COMPLETE — PROPOSED** |
| CR-11 | Integrated consistency and simplification review | §1.3, §6.2, §28, §1.4 | **COMPLETE — PROPOSED** |
| CR-12 | Dependent material and tests | §20, §21, §25, §26 | **COMPLETE — PROPOSED** |
| CR-13 | Owner decisions and empirical prerequisites | §29, §30 | **COMPLETE — PROPOSED** |
| CR-14 | Governing preservation and implementation composition | §32 | **COMPLETE — PROPOSED** (no governing amendment required) |

**What COMPLETE — PROPOSED means.** It means the builder has produced the required design material. It is not
independent acceptance, not owner approval, and not verification of any empirical prerequisite.

---

## 4. Remaining owner selections and empirical prerequisites

**Owner selections (design §29).** RD-01 to RD-14 all remain unselected. Their readiness labels:

| Readiness label | Decisions |
|---|---|
| READY FOR OWNER SELECTION AFTER INDEPENDENT REVIEW | RD-01, 02, 04, 06, 07, 09, 10, 12, 14; RD-11 (J allowance, host free space, `dest_reserve`) |
| CONDITIONAL DESIGN DIRECTION | RD-03; RD-11 (envelope) |
| EMPIRICAL VERIFICATION REQUIRED BEFORE FINAL SELECTION | RD-05, RD-08, RD-13 |
| DEFERRED | Saved discard, general continuation, Model C, campaign authority, restart-to-obtain-finality |
| REJECTED | Git-backed durability |

**Empirical prerequisites (design §30).** E-1 to E-19, none verified. The dispositions:
- RETAINED: 9;
- MODIFIED: 9;
- new: 1 (E-19, mirror destinations).

Feasibility-limiting outcomes: E-3 (interruption finality) and E-8 (guest clock). Availability prerequisites: E-7 and
E-19.

---

## 5. Engineering findings and registers (unchanged)

The engineering findings below are targeted for future closure only:
- D4-43-IR-02 and D4-43-IR-03 remain **PARTIALLY CLOSED**;
- D4-44-IR-02 remains **PARTIALLY CLOSED**;
- D4-44-IR-01 remains CLOSED within its accepted historical scope.

The register stays at **43 CLOSED / 16 PARTIALLY CLOSED / 0 OPEN (59)**.

The seven design findings stay PARTIALLY CLOSED as accepted under D4-46AI.

G-15 remains an observation only, with no finding identifier. `PersistentGuard.java:50–54` was not edited.

---

## 6. Builder consistency review (Stage F)

These are defects the builder found in its own drafts during consolidation. All were corrected before publication,
and none is an independent finding.

| # | Defect found | Correction |
|---:|---|---|
| F-1 | V-18 named `history/000001.gj2` while §8.2 places segments under `journal/` | V-18 regenerated with `journal/000001.gj2` |
| F-2 | A17's survivor and seal records did not fit the earlier numbering (survivor slots need INTENT, INITIATED and SETTLED at each destination, plus a DOCUMENT and a designated read) | A17 re-itemized: FINAL-SETTLED 673, survivor 674–680, seal 683; V-14, V-15 and V-18 regenerated; Trace B2b renumbered |
| F-3 | SEGMENT-OPEN was keyed per copy, which would make J, A and B diverge | One identical SEGMENT-OPEN with a `torn` list naming each copy's bytes |
| F-4 | Commission CR numbers were mis-cited in section headings (CR-08/09/10 versus the traces; CR-09/14 versus simplification) | Corrected to the commission's numbering |
| F-5 | The transition table lacked the CR-12 §20.1 columns (ownership, deadline, prohibited effects, settlement, interruption) | Common-rule table plus per-operation columns (§20.1) |
| F-6 | The test matrix lacked rows for premature boot, recorder ancillary writes, independent survivor verification and the invisible lost suffix | TM-N84, N85, P20 and N86 added; categories mapped (§26.6) |
| F-7 | Mechanism labels included values outside the commission's vocabulary | Relabelled with the six permitted classifications (§28.1) |
| F-8 | The Revision 2 operation count was overstated, and nonexistent operation names were listed as retired | Corrected to 14 → 12; retired list corrected |
| F-9 | NV-01/NV-02 expected strings differed from the validator output | Aligned; 84 of 84 checks pass |

---

## 7. Complexity summary

| Measure | Revision 2 | Revision 3 |
|---|---:|---:|
| Document bytes | 328,356 | 302,908 |
| Document lines | 3,724 | 4,163 |
| Record families | 18 | 14 |
| Journal types | ≈ 52 | 30 |
| Writable histories | 2 | 1 |
| Journal authority transfers | 1 | 0 |
| Mutation delegation paths | 2 | 1 |
| Guest activation facts | 3 | 1 |
| Ordinary / recovery transition types | 15 / 2 | 11 / 1 |
| Effect classes | 4 | 5 |
| Owner authority issuances (minimum lifecycle) | 8 (inconsistent with its own pin rule) | 17 |
| Custody destinations | 1 | 2 |
| Diagrams | 12 | 7 |
| Scenarios | 51 | 63 |
| Test rows | 92 | 126 |
| Empirical prerequisites | 18 | 19 |

The document has more lines but fewer bytes. Lines are shorter because of the per-transition and per-branch tables.

*End of Assignment 7 traceability. Builder traceability only; no finding is closed; Revision 3 is not accepted.*
