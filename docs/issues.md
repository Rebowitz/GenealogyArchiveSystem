# Builder-identified issues

These are issues the builder found in its own work. Independent audit findings are kept in the
`PHASE-N-*CORRECTIONS.md` files. Where an issue here and an audit finding describe the same problem, each
cross-references the other.

## GAS-P4-PLAN-001 — MAJOR — Removing a Record Role that has Role-backed Mentions (Phase 4 planning)

| | |
|---|---|
| Found | 2026-11-15, while correcting review finding PR4-R3 (lock order) |
| Phase | 4 (planning; no code) |
| Status | **DECIDED: Option C approved by the owner, 2026-11-15.** Design recorded in planning documents (no code). Implementation pending Phase 4 authorization (WP4). |
| Related | PR4-R3 (`PHASE-4-PLAN-REVIEW-CORRECTIONS.md`); D4-12 B; D4-16 policy S; Phase 3 accepted Role removal |

**Cause.**
- Phase 3 removes a Record Role with a physical `DELETE` (`ArchivalRecordRepository`, accepted behaviour).
- Approved D4-12 B makes a Mention *Role-backed*: `mention.record_role_id` references the Role, and the Mention's
  wording is read from the Role's `party_as_written`. A collective may be Role-backed the same way (D4-14).
- With the foreign keys, removing a Role that has a Mention or collective fails with a foreign-key error.

**Consequences.**
1. **Behaviour change.** A Role that has a Mention can no longer be removed. Existing data is unaffected, because
   no Mentions exist before Phase 4.
2. **Disclosure.** Under policy S, an Editor who sees no Mention on a Role may be refused removal because of a
   hidden RESTRICTED Mention or collective. The refusal itself reveals that a hidden object exists. This is the
   collision class of C-1.
3. **Lost wording.** If removal were simply allowed (for example `ON DELETE SET NULL`), the Mention would lose its
   wording, which D4-12 B keeps only on the Role. That violates A-004.

**Options presented to the owner** (Option C was approved; A and B were not chosen):
- **A. Block removal** whenever any Mention or collective references the Role, with one generic message for
  everyone. Simple, but it leaves the disclosure in consequence 2.
- **B. Allow removal, preserving the wording.** In the same transaction, each Role-backed Mention and collective
  becomes a free one carrying the Role's `party_as_written`, with history. This changes D4-12 B's
  "never duplicated" rule for this one event, and the transaction touches hidden objects.
- **C. Replace physical Role removal with a recoverable WITHDRAWN state** once Phase 4 is installed. A withdrawn
  Role keeps its wording and identity, and is hidden from the Record's active Roles. No foreign-key failure and no
  disclosure. This changes accepted Phase 3 behaviour (removal becomes withdrawal) and needs a migration that adds
  a lifecycle column without changing existing rows.

**Resolution (Option C, approved 2026-11-15).** Design and tests are in clarifications §11 and ADR-0012 §5a; the
register records the decision.
- An additive `record_role.lifecycle` (ACTIVE or WITHDRAWN, default ACTIVE with no row rewrite), withdrawal
  attribution, and a `BEFORE DELETE` `reject_removal()` trigger.
- "Withdraw role" replaces "Remove role"; "Restore role" returns the same Role.
- Withdrawal never reads, locks or changes Mentions or collectives, so neither its outcome nor its timing can
  disclose a hidden object.
- A withdrawn Role's references stay, labelled and frozen for writes until restoration. Wording corrections of
  ACTIVE Roles change no Phase 4 row.
- **Lock order.** Role withdraw, restore and correct are L1-only lifecycle updates (W12). The implicit L3/L4
  foreign-key lock that physical deletion would have taken no longer exists (clarifications §5.5.3 and §11.5;
  LO-4, LO-5, RW-10).
- **Tests.** RW-1…RW-11.

**Residual note.** Roles removed physically *before* the Phase 4 upgrade cannot be recovered; their Phase 3
`ROLE_REMOVED` history stays as written.

## GAS-P4-001: MINOR. Envelope of FROM and TO dates (Phase 4 WP1)

| | |
|---|---|
| Found | 2026-11-16, implementing WP1 |
| Status | **FIXED.** Owner decision 2026-11-16; implemented in `3db9c4b`; specification text corrected in the WP1 documentation commit. |

**Cause.** In the accepted clarifications, §2.3 step 5 said "POINT, FROM and TO use p1's envelope", which is a
closed range. Verified worked example 18 stores `from 1840` as 1840-01-01 … open, an open end. No example covered
TO.

**Decision (owner).**
- FROM runs from p1.earliest to an open end.
- TO runs from an open start to p1.latest.
- The §2.3 text is corrected to match. Plan §4.1 is aligned.

**Implementation.**
- `DateEnvelopes`.
- Test `HistoricalDateTest.openFormsFollowOwnerDecisionGasP4_001`.
- Example 18 in the 37-row fixture is unchanged.

## GAS-P4-002: MINOR. Internal order of lock level L1 (Phase 4 WP1)

| | |
|---|---|
| Found | 2026-11-16, registering the Phase 3 row locks (LO-1 to LO-3) |
| Status | **CLOSED** within the released records-domain scope (owner, D4-46 Assignment 75, 2026-12-26), at `9a07c5c`. *Earlier status:* **OPEN, escalated.** **SUPERSEDED ASSERTION:** the deadlock-freedom premise stated below (L1 is safe because session-first locking serialises it) is **wrong across sessions and subsystems** and must not be relied on; see WP1-R1 (BLOCKING), Scenarios A–D and GAS-P4-003. The replacement protocol is proposed in [`PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md`](PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md), now revision 3.5 (D-LP-1…D-LP-9; modified Option C with P2-8g; global fail-closed activation, §5.6), and is not implemented. Not closed by specification. Response record: [`PHASE-4-WP1-AUDIT-CORRECTIONS.md`](PHASE-4-WP1-AUDIT-CORRECTIONS.md). |

**[D4-31, 2026-11-17]** The replacement direction is now Architecture C (owner decision D4-31 in
[`PHASE-4-DECISIONS.md`](PHASE-4-DECISIONS.md)). Proposal revision 3.9 is superseded as the intended architectural
direction and retained as historical design and review evidence. Status unchanged: OPEN.

**[Gate C increment C6, 2026-12-26]** Builder implementation of the retained records-domain order (contract s.4.1),
released by D4-46 Assignment 73: `phase-4` `e3165e4`, completed by `9a07c5cbf10e118d0cc416ba8f4327f414b808d2`.
- Session, then Files, then worksheet rows, then Record; rows of one table in PostgreSQL's UUID order. This applies to
  grouping, session additions, removal and marks, and linking.
- Restricting a File locks its derivatives first (OD-2, D-LP-3). Destruction and content sharing lock their Files before
  the content (D-LP-6a, D-LP-6b), without tokens or the operation-row prefix.
- `LockSequence` now checks the order inside L1 and separates a requested lock from one that is held. It cannot see the
  locks PostgreSQL takes itself for foreign keys, unique indexes and triggers.
- Tests: `C6RecordsLockOrderIT`, `LockSequenceTest` (`c6_...`). The opaque-L1 test named below was replaced, because it
  asserted the superseded premise.

Status before Assignment 74 (superseded): still OPEN, pending the consolidated independent C6 review and owner disposition.

**[Owner disposition, D4-46 Assignment 75, 2026-12-26]** **CLOSED** within the released records-domain scope, on the
Assignment 74 independent review. Preservation-window tokens, prefix and conversion, and the other WP1 lock-ordering
obligations, stay outstanding; this closure does not cover them.

> **Superseded assertion (kept for the record, do not rely on it):** the text below describes the original premise.

**Cause.**
- Clarifications §5.5.3 rule 1 says rows within one level are locked in ascending UUID order. It also defines L1
  as "the accepted Phase 3 chain, unchanged".
- Accepted Phase 3 grouping (`GroupingService.applyChunk`, GAS-P3-004) does not lock in UUID order:
  - it locks worksheet rows and Files in *plan* order, not UUID order;
  - in the new-Record branch, it re-locks the classification-source row after the Files.
- Phase 3's own safety comes from locking the capture session first. Every multi-row path holds the session lock
  before locking any rows.
  *(Corrected 2026-11-16: this holds within one session only. The audit's Scenarios A and B are cross-session
  cycles; see the proposal.)*

**Effect on Phase 4.** None on deadlock freedom.
- A Phase 4 writer takes at most one L1 lock, on the Record, and takes it first.
- Phase 3 transactions take no Phase 4 lock.
- So no wait cycle can cross between them.

**Implementation.**
- `LockSequence` treats L1 as one opaque level. It does not check Phase 3's internal order there; it does check that
  no L1 lock follows a lock at a higher level.
- Above L1, the full rules apply: level order, UUID order and no upgrade.
- Covered by `LockSequenceTest.lo2_level1KeepsTheAcceptedPhase3OrderUnchecked` and `LockSequenceIT`.

**Proposed wording, not applied** (it is a change to accepted architecture text, so it is for the reviewer and
owner): §5.5.3 rule 1 would add "Within L1 the accepted Phase 3 order applies, serialised by the capture-session
lock; UUID ordering applies from L2 upward."

## GAS-P4-003: MAJOR. Administrator check can deadlock with history writers (accepted user administration)

| | |
|---|---|
| Found | 2026-11-16, reconciling lock-protocol revision 3 with the second Stage A review |
| Phase | Defect in accepted code (user administration); found during Phase 4 WP1 |
| Status | **CLOSED** (owner, 2026-12-25, D4-46 Assignment 60), within the independently reviewed administrator-check scope; fixed at `edca50f`. See the dated entries below. Earlier status, superseded: OPEN, needs owner decision D-LP-9; not fixed; no production code changed. **[3.2]** The third assessment recommends amended option (a), specified in proposal §4.10. NOWAIT is withdrawn as an equivalent: a two-transaction cycle (password reset of the role change's target) was reproduced locally (proposal §11.7). Closure requires implementation and service-level LP-14b on all four CI configurations. |
| Related | Second-review reconciliation SR2-B1 (`PHASE-4-WP1-AUDIT-CORRECTIONS.md`); proposal §3.2 rule TR, §5 L7, §11.5 |

**[OD-1, 2026-12-25; Gate C increment C3]** The owner adopted D-LP-9 (a) (OD-1; D4-46 Assignment 58, recorded in
`PHASE-4-DECISIONS.md`) and released increment C3 to implement it. Builder implementation: `phase-4` commit
`edca50fe98efd734fb63f52ce051f84028f15ee0` (`UserService.update` takes `pg_advisory_xact_lock(7340, 1)` first in its
own outermost READ COMMITTED transaction and reads the administrators without row locks;
`lockEnabledAdministrators` is removed), with `C3UserAdministrationIT` (LP-14a BASE characterisation, LP-14b (i)–(vi)
and the revision-3.3 amendment). Evidence: the Assignment 58 implementation record. Status: **still OPEN**, pending
the consolidated independent C3 implementation review and owner disposition; authorization of the correction does
not close it.

**[Closure, 2026-12-25; D4-46 Assignment 60]** Assignment 59 reviewed C3 at `edca50f` and found no material product
defect. The owner accepted C3 and **closed** this issue within its administrator-check scope. Closure rests on a
specific owner-approved evidence substitution: the old cycle was reproduced at database level under control, and the
corrected behaviour was shown through the real `UserService.update`. The old application-service schedule and its full
corrected replay were **not** executed (finding 59-01, `PHASE-4-GATE-C-CORRECTIONS.md`). Closure makes no claim of
general deadlock freedom. Any future writer that can remove an enabled administrator must take the same key.

**Cause.**
- `UserService.update` runs `AppUserRepository.lockEnabledAdministrators`:
  `SELECT user_id FROM gas.app_user WHERE role = 'ADMINISTRATOR' AND enabled ORDER BY user_id FOR UPDATE`.
- That single statement locks several rows and waits on a later row while holding earlier ones.
- Every history insert takes KEY SHARE on its actor's `app_user` row through a foreign key. That conflicts with FOR
  UPDATE.
- So the check (A) can wait on transaction T1, which holds KEY SHARE on administrator a2 and waits on a row that T2
  holds. T2 then writes history as administrator a1 and waits on A.

**Effect.**
- PostgreSQL detects the cycle and aborts one transaction with 40P01, so it fails visibly and nothing partial is
  committed.
- **[3.3, corrected]** It needs **two or three concurrent actors depending on the schedule.** The three-actor form
  goes through history writers. The two-actor form is a password reset (or other target update) of the role change's
  target, whose history insert waits on the administrator rows. That form also applies to the accepted ordinary
  FOR UPDATE check once it is granted; NOWAIT is not essential to it (proposal §11.7).

**Evidence.** Reproduced on the builder's local PostgreSQL 16 against the real `app_user`, `change_history` and
administrator-check SQL, with a stand-in row for the T1/T2 resource: 40P01 (proposal §11.5). Not yet in CI
(planned LP-14).

**Proposed fix (D-LP-9(a), not applied; proposal §4.10).** Key `pg_advisory_xact_lock(7340, 1)` (two-int4 space,
collision-free with existing keys) as the first statement of `UserService.update`, outermost transaction only; a
fresh plain read of the enabled administrators in a later statement; then the target update (NO KEY UPDATE,
compatible with KEY SHARE). `create` and CLI `create-admin` have a documented insert-only exception. **NOWAIT alone is
not a fix** (proposal §11.7). Keeping the current design is an explicit risk decision only.

## GAS-P4-004: MAJOR. Quarantine settlement can release a newer repair's claim after path reoccupation (accepted Phase 2 code)

| | |
|---|---|
| Found | 2026-11-16, analysing fourth-assessment finding F4-1 |
| Phase | Defect in accepted Phase 2 code; found during Phase 4 WP1 |
| Status | **Ordinary-product development correction ACCEPTED** at `91d83e1` (owner, D4-52, D4-46 Assignment 110, 2026-12-31). **OPEN:** overlaps that already exist in an archive, and the activation obligations. *Earlier status:* **OPEN; source-derived, not executed.** **[3.4] Severity raised from MINOR to MAJOR,** as independently recommended. Not fixed; no production code changed. Proposed fix: P2-8g (Wh1a, Wh1b, Wh2) plus fail-closed admission of pre-existing overlaps (proposal §5.4; **[3.5]** global fail-closed activation, §5.6, replacing 3.4's §5.5 isolation), part of decision D-LP-8. P2-8g is proposed, not implemented or accepted. |
| Related | Fourth assessment F4-1; `PHASE-4-WP1-AUDIT-CORRECTIONS.md` F4-1; proposal §5.4, LP-15(a) |

**Cause.**
- An attested quarantine move of an object at path p is recorded (intent), and the bytes are moved before the
  settlement transaction.
- Between the move and settlement, another repair of the same content can plan the same unrecorded generation
  (`planRepair` ignores other repairs' planned generations). It creates p (CREATE_NEW succeeds on the emptied path)
  and claims it.
- Settlement's `releaseTargetsAt(volume, p)` then releases **every** operation's claim at p, including the new
  repair's legitimate claim on its own copy.

**Effect (bounded, as demonstrated by source analysis) [3.4]:**
- An older settlement may release a newer operation's legitimate ownership claim.
- A subsequent cancellation of that newer operation may leave its copy unaccounted for.

No direct byte loss has been established, and the safety of the bytes is **not** asserted in general.

**Evidence.** Source analysis only (`QuarantineMoves.settle`, `OperationProcessor.planRepair` and `createOwned`).
LP-15(a) characterises it.

**Proposed fix (not applied).** P2-8g: monotonic generation planning (Wh1) and the OPEN-record check in
`createOwned` under Ct(X) Sh (Wh2).

**[Gate C increment C9, 2026-12-27]** Prevention developed in the isolated assembly only (D4-46 Assignment 79).
- **Wh1.** With durable ownership, a repair plans its generation in one transaction that holds the operation row and then
  the content row. The number is one above every generation ever stored or planned, whatever the state of the operation
  that planned it. An exhausted numbering blocks the operation.
- **Wh2.** Before it creates its copy, a repair re-reads its plan and looks for an open unresolved record at the target,
  holding the content row. If either stands in the way, nothing is created and the operation blocks (COLLISION).
- **The defect in planning is reproduced:** the accepted planner gives two unfinished repairs of one content the same
  generation (control in `c9_gen_aPlannedGenerationIsNeverPlannedAgain`).
- **Not done:** the settlement (Wa2, `QuarantineMoves.settle`), which releases the claim, and the handling of overlaps that
  exist already. The new plan after a partial copy (Wh1b) uses the same reservation, but is reached only through a
  quarantine move, which the isolated assembly refuses; so it is not exercised there.
- **The product is unchanged:** its planner and settlement still behave as described above.

Status: **still OPEN** until the complete mechanism, including settlement, is independently established.

**[Gate C increment C11, 2026-12-27, D4-46 Assignment 85]** Settlement developed at
`e0e053a36ca668e46e6a6d48f18430a7ab10096c`.
- **Ordinary product and isolated assembly:** a move is settled only through work on the operation that its entry names; a
  repair that finds another operation's entry first begins work on that operation.
- **Isolated assembly only:** a settlement never ends the claim of another unfinished operation. It then leaves the entry
  INTENDED, before anything is moved if the claim is already there. Every operation whose row it changes takes part, or it
  rolls back and determines them again, at most three times (OD-2). Wh1b and the retirement of pending generations are
  exercised.
- **The defect in settlement is reproduced:** the accepted settlement releases the newer claim (control in
  `c11_clm_anOlderSettlementLeavesANewerClaim`, on a claim inserted by the test).
- **Not done:** the ordinary product still plans and settles as described above. Admission of overlaps that exist already, the
  destruction writers (Group 4) and activation remain.

**[2026-12-28, D4-46 Assignment 89]** C11 is accepted. What remains for this issue: the ordinary product's exposure,
admission of historical overlaps, unconverted writers and activation.

**[Gate C increment C12, 2026-12-28, D4-46 Assignment 89]** The destruction writers are converted in the isolated assembly, at
`b979ce9377556e15cb0cdb528ffdaba538db2e33`: an operation whose claim a removal ends takes part in it, finished or not. The ordinary
product's exposure, historical overlaps and activation remain.

**[2026-12-29, D4-46 Assignment 93]** C12 is accepted. What remains for this issue: the ordinary product's exposure, admission of
historical overlaps, and activation. C13 may develop the refusal of historical overlaps in isolation; that does not close it.

**[Gate C increment C13, 2026-12-29, D4-46 Assignment 93]** The refusal of historical overlaps is developed in isolation
(`HistoricalAdmission`): two unfinished operations that plan the same generation, or independent records of one location, keep the
archive OFFLINE (`c13_31_...`). No archive is examined by the product. The ordinary product's exposure, admission of a real
archive and activation remain.

**[Correction of 94-03, 2026-12-29, D4-46 Assignment 95]** An unresolved copy is attributed to an operation only at a location that a
record names as that operation's target; otherwise the archive stays OFFLINE (`a95_03_...`). Isolated development only; nothing else changes here.

**[2026-12-30, D4-46 Assignment 99]** C13 is accepted. What remains for this issue: the ordinary product's exposure, admission of historical
overlaps in a real archive, and activation. C14 may demonstrate the prevention in an integrated candidate; that does not close it.

**[Gate C increment C14, 2026-12-30, D4-46 Assignment 99]** What is left in the ordinary product is established by execution, through ordinary
operations only (`candidate/GasP4004CandidateIT`, control case):
- **Still there:** the product's planner gives a new repair the location that an attested move has just emptied. If the new repair makes its
  copy after the settlement's last look at that location and before the settlement releases the claims there, its claim is released.
- **Narrower than described above,** by corrections already accepted: a settlement looks again in its own transaction and stops if an object is
  at the location (86-01, C11); and while the older operation still claims it, the single-owner registry refuses a second claim.
- **In the integrated candidate** the new repair gets a generation of its own, waits for the settlement and keeps its claim. An inherited archive
  with two unfinished operations at one location stays OFFLINE; no service or command gets in (`candidate/C14ExistingArchiveIT`).
- **Remaining, exactly:** (1) the ordinary product keeps this window until ownership is activated in it, or until the owner releases a correction
  of its planner and settlement; (2) no real archive has been examined for overlaps that exist already; (3) the product corpus with the
  control migration and activation are not approved.

Status: **still OPEN**.

**[2026-12-31, D4-46 Assignment 107]** C14 is accepted in its isolated development scope. The three remaining points above are unchanged. Status: **still OPEN**.

**[2026-12-31, D4-46 Assignment 108] Corrected in the ordinary product** (WP1 closing increment, owner release). Both places in `OperationProcessor` that plan a
copy, `planRepair` and the new plan after a partial copy, now always lock the content row and take a number above every number stored or planned for that content.
This is the rule accepted in C9 and C11, no longer limited to durable ownership. No later repair gets the location that an older move has emptied, so its settlement finds no foreign claim there.
- **Lock order:** content row, then the own operation row: the accepted sequence of a shared publication. Analysis: `PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md` §4.1.
- **No change** to schema, privileges, ownership, settlement or the candidate. The ordinary creation of a copy has no re-check (Wh2); only the numbering is corrected.
- **Evidence:** `GasP4004OrdinaryIT`, `GasP4004CandidateIT`, `C9IngestRepairIT`. The former rule exists only in the tests (`FormerGenerationRule`) and still shows the defect there.
- **Remaining:** overlaps that an earlier build left in a real archive, and activation (contract §8; D4-51F).
- **Results:** executable `91d83e1`, CI run `53068368483`, all four environments.

Status: **OPEN**, pending the consolidated independent review.

**[2026-12-31, D4-46 Assignment 110] Ordinary-product development correction ACCEPTED** by the owner (D4-52, on the Assignment 109 review). Status: **OPEN** for overlaps that already exist in an archive
and for the activation obligations.

**[2027-01-01, D4-46 Assignment 114]** WP2 is accepted in its development scope and WP3 is released. The remaining operational obligations are unchanged. Status: **still OPEN**.

## GAS-P4-005: MINOR. An older web process keeps writing against a newer schema (accepted Phase 1–2 code)

| | |
|---|---|
| Found | 2026-11-16, feasibility analysis for lock-protocol revision 3.5 (proposal §5.6.1) |
| Phase | Defect in accepted code (web process); found during Phase 4 WP1 |
| Status | **OPEN for activation** (owner, D4-52, 2026-12-31). *Earlier status:* **OPEN; source-derived, not executed against the application.** Not fixed; no production code changed. Proposed remedy: layer A of the activation write gate (proposal §5.6.2, part of decision D-LP-8 (v)). |
| Related | Sixth assessment §7 A (`PHASE-4-WP1-AUDIT-CORRECTIONS.md`, sixth-assessment section); proposal §5.6.1, LP-17 AA-3 and AA-13 |

**Cause.**
- `SchemaMigrator.status()` reports AHEAD when the database holds migrations unknown to the build ("do not run this
  older version against it").
- The worker refuses to start, and stops claiming work, when the status is not ready.
- The web process does not:
  - only `HomeController` checks `SystemStatus.ready()`, and no filter or interceptor gates requests;
  - `IngestionService.readiness` checks the ingestion volume and staging, not the schema;
  - the readiness health group reports OUT_OF_SERVICE without stopping handlers.

**Effect.** A web process of an older build left running, or started by mistake, after a newer build's migration
still accepts uploads, retries, cancellation requests, unresolved decisions, destruction requests and download
evidence writes against a schema it does not know. Nothing is known to be lost. The writes fail visibly where a
constraint rejects them, but the "fail visibly when integrity is uncertain" rule is not met by construction.

**Evidence.** Source analysis at `fe197ed`: `HomeController`, `IngestionService.readiness`, `WorkerProcess.start` and
heartbeat, `SchemaMigrator.status`, `WebSecurityConfiguration`, and the absence of any `HandlerInterceptor` or request
filter other than `TransportSecurityFilter`. The database primitive of the remedy was checked locally (proposal
§11.8 (c)).

**Proposed remedy (not applied).** The activation migration sets the role-in-database default
`default_transaction_read_only = on`. New builds override it at connection start, so any older build becomes
read-only at the database, for writes and locking reads alike. This is part of D-LP-8 (v), not a separate change.

**[3.6] Remedy narrowed** (seventh assessment §3, §13). The role default affects only **new** sessions whose client
does not override it. Existing older-build sessions keep their read-write setting and are ended by same-role
termination during the one-time transition (proposal §5.7.3). Compatible builds are fenced by the instance lease
and the per-connection identity check (§5.7.1–§5.7.5). The remedy does **not** make "all older sessions" read-only.
Status unchanged: OPEN.

**[3.7]** Excluding a running older build is now an **operating-system** matter: the continuous legacy change freeze
(proposal §5.8.2, owner decision D-LP-8 (xi)), with automated aids. Two of those aids apply directly here: an
older build reading the shared configuration exits at load because of the new required key, and a fresh older-build
session is read-only. Neither stops an older process already running filesystem work. Status unchanged: OPEN.

**[3.9]** The compiled migration manifest (proposal §5.10.1) adds a schema-and-protocol rule: an older build has no
upgrade path that leaves its own contract, so it refuses a newer database at every maintenance entry (GA003), and a
newer build gets no ordinary write on an older database outside the recorded MIGRATE transition. This is design
only; it does not change an older process that is already running. Status unchanged: OPEN.

**[D4-31, 2026-11-17]** The 3.9 note above describes a superseded direction. Old-executable exclusion is now governed
by Rule C-08 and remains open proof obligation 1 (`PHASE-4-DECISIONS.md`, D4-31). Status unchanged: OPEN.

**[Gate C increment C14, 2026-12-30, D4-46 Assignment 99]** In the integrated candidate no process writes unless its own migrations, installation and
Archive ID agree with the database; a mismatch found while running ends it (`candidate/C14CandidateIT`, `c14_04`, `c14_06`). A process of the older
build is kept out by the closed former role and the frozen application (`candidate/C14ExistingArchiveIT`). The ordinary product is unchanged. Status: OPEN.

**[2026-12-31, D4-46 Assignment 107]** C14 is accepted in its isolated development scope. Status unchanged: OPEN.

**[2027-01-01, D4-46 Assignment 114]** WP2 is accepted in its development scope and WP3 is released, both for disposable databases only. Status unchanged: OPEN.

## GAS-P4-037: MAJOR. By default Flyway commits a migration and its history row in separate transactions

| | |
|---|---|
| Found | 2026-12-25, D4-46 Assignment 65 (Gate C increment C5), CI run `51897274588`, both Linux cells |
| Phase | Candidate control migration (development only) corrected in Phase 4 C5. The accepted product migrator is **unchanged** |
| Status | **Candidate: FIXED** in the commit that adds this entry. **Product `SchemaMigrator`: OPEN, owner decision before activation** |
| Related | Boundary contract §7.4, §7.5 (B-3), §9.2 (SEED); D4-40 conditional approval D-2 (feasibility branch only) |

**Cause.** Flyway 12.4.0 on PostgreSQL migrates on one connection and writes its history through another, unless
`flyway.postgresql.transactional.lock=false`. The two transactions commit one after the other.

**Effect.** If the process or a connection is lost between the two commits, one is durable without the other. For the
control migration the contract requires history row, installation state and SEED receipt "all together, or none".
Observed: different transaction IDs on the history row and the seed rows. The loss itself was not provoked.

**Fix (candidate).** The disposable runner sets the option, and V0026 refuses unless its own session holds Flyway's
advisory lock, which is so only on a single connection. Tests: `c5_refusal_aHistoryRowInAnotherTransactionIsRefused` and
the one-transaction assertions in `C5ControlSchemaIT`.

**Open.** `SchemaMigrator` keeps the default for V0001 to V0025. V0026 in its present form refuses it. Whether the product
migrator adopts the option (D-2) is an owner decision for the activation step; it was not changed here.

**[Gate C increment C8, 2026-12-26]** Builder correction at `phase-4` `c4dfc65dd404d2cf752aca149ee4fd2e5b5a771a` (D-2 adopted
for the product and C8 released by D4-46 Assignment 77).
- `SchemaMigrator` sets the option. Flyway then uses one connection and a session advisory lock, and a migration commits
  together with its history row.
- Tests: `MigrationIntegrityIT` (`c8_037_...`). Each of V0001 to V0025 shares its transaction with its history row. If the
  commit that carries the history row fails, the earlier configuration leaves the migration applied but unrecorded; the
  product leaves nothing. Concurrent runs are still serialized.
- The control migration remains development only.

Status: **still OPEN**, pending the consolidated independent C8 review and owner disposition.

**[Owner disposition, 2026-12-26, D4-46 Assignment 79]** Status: **CLOSED** for the released product migrator and the
current transactional corpus, on the Assignment 78 independent review of `c4dfc65`.

## GAS-P4-038: MAJOR. An ordinary Spring transaction can commit after a failed rollback (accepted code)

| | |
|---|---|
| Found | Assignment 71 (builder limitation) and Assignment 72 (independent confirmation), 2026-12-26 |
| Phase | Pre-existing, in every service that uses the ordinary transaction manager (`Transactions.template`), including C2's grouping startup |
| Status | **OPEN.** Must be resolved before operational acceptance of the affected paths. Not part of C5 or C6 |
| Related | 66-01 (`PHASE-4-GATE-C-CORRECTIONS.md`), which the C5 paths avoid by using `OwnTransactions` |

**Failure condition.** All of these, in order:
1. A transaction has pending writes and is to be rolled back.
2. The rollback fails, but the connection still works and its transaction is still open.
3. Spring's cleanup restores auto-commit, and that call **succeeds**.
4. PostgreSQL's JDBC driver commits the open transaction when auto-commit is switched on. The rejected writes are durable
   before any later check can react.

**Evidence.** Source and driver behaviour, as reviewed by Assignment 72. Not reproduced on the ordinary manager with a live
server. `ContaminatedConnectionTest` covers that manager only when the restoration itself fails, not when it succeeds.

**Required.** Protection against the implicit commit on the ordinary paths, with a control in which the restoration would
succeed. No general transaction-manager redesign was authorized in C6.

**[Gate C increment C7, 2026-12-26]** Builder correction at `phase-4` `33f541af61629b6868ebd53e1134b28a9eb5eedf`
(released by D4-46 Assignment 75).
- Cause confirmed in the installed Spring 7.0.9, pgjdbc 42.7.13 and HikariCP 7.0.2. The same happens if a COMMIT fails
  and Spring attempts no rollback.
- Every product transaction now uses `ContainedTransactionManager`: C5's containment, moved out of `OwnTransactions`. It
  rolls back before auto-commit is restored. If that fails it closes the connection, and if that fails too, the
  connection is excluded and the operation lock that owns it is told. An architecture rule forbids Spring's own managers.
- Outcomes are reported as before; excluding a connection decides none.
- Tests: `ContaminatedConnectionTest` (`c7_038_...`) and `C7ConnectionIntegrityIT`, whose control over Spring's manager
  commits the refused work on real PostgreSQL.

Status: **still OPEN**, pending the consolidated independent C7 review and owner disposition.

**[Owner disposition, 2026-12-26, D4-46 Assignment 77]** Status: **CLOSED** for the released product paths, on the
Assignment 76 independent review of `33f541a`.

## GAS-P4-039: MINOR. An advisory lock may stay held by a pooled connection if taking it fails uncertainly (accepted code)

| | |
|---|---|
| Found | Assignment 71 (builder limitation, by reading the code), retained by Assignment 72, 2026-12-26 |
| Phase | Pre-existing, `OperationLocks.tryLock` and `tryLockSession` |
| Status | **OPEN.** Must be resolved before operational acceptance of the affected paths. Not part of C5 or C6 |

**Failure condition.** The server grants the lock, but the response is lost or fails. The caller treats the lock as not
taken and returns the connection to the pool, where its session may still hold the lock.

**Effect.** No business transaction is open, so nothing can be committed. The operation or session can appear busy until
that database session ends. Not reproduced.

**[Gate C increment C7, 2026-12-26]** Builder correction at `phase-4` `33f541af61629b6868ebd53e1134b28a9eb5eedf`.
- `tryLock` and `tryLockSession` now treat every failure after the request as uncertain: no authority, and the connection
  is closed and excluded, never returned. `tryLockAll` already did so for `SQLException`; it now does for any failure.
- Eviction is not treated as release: the lock ends only with its database session.
- Tests: `ContaminatedConnectionTest` (`c7_039_...`) and `C7ConnectionIntegrityIT`.

Status: **still OPEN**, pending the consolidated independent C7 review and owner disposition.

**[Owner disposition, 2026-12-26, D4-46 Assignment 77]** Status: **CLOSED** for the released product paths, on the
Assignment 76 independent review of `33f541a`.

## GAS-P4-040: MAJOR. Flyway can commit part of a failed migration after a failed rollback (accepted code)

| | |
|---|---|
| Found | D4-46 Assignment 75 (builder, while listing the transaction managers for GAS-P4-038), 2026-12-26 |
| Phase | Pre-existing, `SchemaMigrator` through Flyway 12.4.0 |
| Status | **OPEN**, not changed. Outside C7, which covers Spring-managed transactions |
| Related | GAS-P4-038 (same mechanism), GAS-P4-037 (Flyway's transactions) |

**Failure condition.** A migration fails, its rollback fails on a connection that still works, and Flyway then restores
auto-commit, which commits what the migration had done so far.

**Evidence.** Bytecode of `TransactionalExecutionTemplate`: a failed rollback is only logged, and auto-commit is restored
afterwards. Not reproduced. Migrations run only from the command line, never in the web application or the worker.

**Open.** Whether and how to contain this is an owner decision, best taken with GAS-P4-037.

**[Gate C increment C8, 2026-12-26]** Builder correction at `phase-4` `c4dfc65dd404d2cf752aca149ee4fd2e5b5a771a`.
- **Reproduced** with complete Flyway runs on real PostgreSQL, with the earlier configuration and with D-2 alone: the failed
  migration stays committed without a history row. D-2 does not contain this defect.
- **Precise condition.** The failure must arise on the client's side (a lost or refused call). After an error reported by
  the server, PostgreSQL turns the later COMMIT into a rollback.
- Flyway now gets its connections through `MigrationConnections`. After a failed COMMIT, ROLLBACK or change of auto-commit,
  the connection is closed and excluded, no further call reaches it, no other is given out, and the run ends with
  `MigrationUnresolvedException`. Nothing is repeated. An architecture rule lets only `SchemaMigrator` start Flyway.
- Flyway itself still logs "Changes successfully rolled back" in this case. That line is not evidence.
- Tests: `MigrationConnectionsTest` and `MigrationIntegrityIT` (`c8_040_...`).

Status: **still OPEN**, pending the consolidated independent C8 review and owner disposition.

**[Owner disposition, 2026-12-26, D4-46 Assignment 79]** Status: **CLOSED** for the released product migrator and the
current transactional corpus, on the Assignment 78 independent review of `c4dfc65`.

## GAS-P4-041: MINOR. A staged upload's directory entry is not flushed before the upload is recorded as staged (accepted code)

| | |
|---|---|
| Found | 2026-12-27, D4-46 Assignment 79 (builder, applying contract s.5.5 C-1) |
| Phase | Pre-existing, Phase 2 receiving (`StagingArea`, `IngestionService`) |
| Status | **OPEN** for the product, not changed. The converted path, in the isolated assembly, flushes the directory |

**Failure condition.** On Linux, the host loses power after the STAGED transition committed and before the filesystem
persisted the new directory entry. The bytes were forced, their name was not. The same holds for the removal of a staged
file, which may then reappear.

**Effect.** The operation blocks visibly (STAGING_INVALID) and the user uploads again; nothing was reported as archived. A
reappearing file is reported by integrity checks. Source-derived, not reproduced.

**[Gate C increment C10, 2026-12-27, D4-46 Assignment 83]** Corrected in the ordinary product at
`4daf3d5ba4810f2c83ac895a06d6ed647311ee85`.
- An upload becomes STAGED only after its bytes were forced and the staging directory was flushed. If either fails it is
  ABANDONED, and the user uploads again.
- `staging_cleaned` is recorded only after the file is gone and the directory was flushed. Otherwise the cleanup stays
  pending, recovery counts it as pending, and the next pass flushes the directory even if the file is already gone.
- Four further removals had the same defect: cancellation, the request for a destruction, and two in the removal of the
  bytes. All now use the same implementation, and an architecture rule keeps it the only one.
- A staged file that cannot be examined is no longer taken to be gone.
- Not covered: the creation of the staging directory itself (provisioning), and uploads staged before this correction.
- Tests: `C10OrdinaryDurabilityIT` (`a83_041_...`), `StagingAreaTest`, `ArchitectureTest`.

**[Owner disposition, 2026-12-27, D4-46 Assignment 85]** Status: **CLOSED** within the released ordinary-product scope, on
the Assignment 84 independent review of `4daf3d5`.

## GAS-P4-042: MINOR. A repair overtaken by another repair of the same content stays PROMOTED (accepted code)

| | |
|---|---|
| Found | 2026-12-27, D4-46 Assignment 79 (builder, while converting `commitRepair`) |
| Phase | Pre-existing, Phase 2 (`OperationProcessor.commitRepair`) |
| Status | **OPEN**, not changed: the accepted outcome is kept by the C9 conversion, and changing it is outside its scope |

**Failure condition.** Two repairs of one content are both PROMOTED. The first commits, so the content is ACTIVE. The
second then finds that nothing needs repair, rolls back and stays PROMOTED. Every recovery pass verifies it again with the
same result, and it cannot be cancelled, because only BLOCKED and WAITING_FOR_VOLUME operations can be.

**Effect.** No byte is lost and its copy stays claimed, but the operation never ends without a manual change. Source-derived,
not reproduced.

**Open.** Its proper outcome (for example blocking it, so that it can be cancelled) is best decided with the conversion of
cancellation (Group 3).

**[Owner decision, 2026-12-27, D4-46 Assignment 85]** Once it is conclusively established that another completed repair
superseded it, the repair becomes visibly BLOCKED and can be cancelled by an authorized user. Its claim and copy stay accounted
for until then, and nothing is done to the copy merely because the other repair completed. Status: **still OPEN**.

**[Gate C increment C11, 2026-12-27, D4-46 Assignment 85]** Implemented at `e0e053a36ca668e46e6a6d48f18430a7ab10096c`, in
the ordinary product too.
- When the content does not need the repair, one transaction blocks the operation (STATE_UNKNOWN, naming the other repair)
  only if the content is ACTIVE and its current copy came from another COMPLETED repair that was committed after this one was
  received. The claim and the copy are kept. Cancelling moves the copy to quarantine.
- **Not covered:** content that is healthy again for another reason, for example because the original came back and was
  verified. No completed repair superseded the operation then, so it stays PROMOTED, as before.
- Tests: `C11QuarantineAdministrationIT` (`c11_042_...`).

**[Owner disposition, 2026-12-28, D4-46 Assignment 89]** Status: **CLOSED** for the accepted supersession predicate and
cancellation route, on the Assignment 86 and 88 independent reviews (accepted executable `655ac6d`).

## GAS-P4-043: MAJOR. A retry after a failed flush goes on without repeating it (accepted code)

| | |
|---|---|
| Found | 2026-12-27, D4-46 Assignment 81 (builder, from finding 80-02 in `PHASE-4-GATE-C-CORRECTIONS.md`) |
| Phase | Pre-existing, Phase 2 (`SafeFiles.ensurePlainDirectory`, `OperationProcessor.promote`) |
| Status | **OPEN** for the product, not changed: outside the correction's scope. The converted path does not have it |

**Failure condition.** On Linux, flushing a directory fails after a managed directory or the copy was created, or forcing
the copy fails. The next attempt finds the directory, or a complete copy, and uses it without flushing or forcing it
again. The upload is published and its staged file removed. Then the host loses power before the filesystem has
persisted what was not flushed.

**Effect.** An original that was reported as archived may be missing or incomplete. Integrity checks would report it. It
takes both a storage error and a power loss. Source-derived, not reproduced.

**[Gate C increment C10, 2026-12-27, D4-46 Assignment 83]** Corrected in the ordinary product at
`4daf3d5ba4810f2c83ac895a06d6ed647311ee85`.
- Every attempt flushes the entry of each directory of the target path, also of one that it finds
  (`OperationProcessor.prepareTarget`, `SafeFiles.ensurePlainDirectory`).
- A complete copy from an earlier attempt is forced, and every name down to it flushed, before the operation becomes
  PROMOTED, and any copy again before it is published. While that fails, nothing is published, the staged upload is kept and
  the operation is retried.
- The name of a new copy is still not flushed before its claim. In the ordinary product a failure there would undo the claim,
  and every retry would end as a COLLISION with the operation's own file. The name is flushed after the copy and again before
  publication.
- Not covered: files published before this correction, and an upload already COMMITTED but not yet finished when it is
  installed. On Windows directories are not flushed, and a protected copy is not forced again. A host that reports success
  for a force after an earlier one failed is believed.
- Tests: `C10OrdinaryDurabilityIT` (`a83_043_...`), `AdvisoryEffectsTest`, `SafeFilesTest`.

**[Owner disposition, 2026-12-27, D4-46 Assignment 85]** Status: **CLOSED** within the released ordinary-product scope, on
the Assignment 84 independent review of `4daf3d5`.

## GAS-P4-044: MAJOR. A quarantine move or a destruction does not repeat a failed directory flush (accepted code)

| | |
|---|---|
| Found | 2026-12-27, D4-46 Assignment 83 (builder, from the population of GAS-P4-043) |
| Phase | Pre-existing, Phase 2 (`QuarantineMoves.settle`, `DestructionProcessor.deleteAuthorized`) |
| Status | **CLOSED** in both components, within their scopes (owner, D4-46 Assignments 89 and 91; see below). As found: not changed, because quarantine and destruction were outside the C10 scope (Group 3 and Group 4) |

**Failure condition.** On Linux, an object was moved to quarantine or deleted, and flushing the directory then fails. The
next attempt finds the object already moved, or already gone, and records that without flushing again. Then the host loses
power before the filesystem has persisted the change.

**Effect.** The object may be back at its former place although it is recorded as quarantined or destroyed. No archived
original is lost. For a destruction, bytes reported as removed may still exist. Source-derived, not reproduced.

**Open.** Best corrected with the conversion of those paths. The quarantine directory's own entry is now flushed on every
move, through `SafeFiles.ensurePlainDirectory`.

**[Owner disposition, 2026-12-27, D4-46 Assignment 85]** Severity raised from MINOR to **MAJOR**, as the Assignment 84 review
recommended for the destruction consequence. The two components are followed separately:

| Component | Route | Status |
|---|---|---|
| Quarantine (`QuarantineMoves.settle`) | C11 (Group 3) | **CLOSED** (owner, 2026-12-28, D4-46 Assignment 89), at `655ac6d` |
| Destruction (`DestructionProcessor.deleteAuthorized`) | C12 (Group 4), released by Assignment 89 | **CLOSED** (owner, 2026-12-29, D4-46 Assignment 91), scoped, at `b979ce9` |

**[Gate C increment C11, 2026-12-27, D4-46 Assignment 85]** Quarantine component corrected at
`e0e053a36ca668e46e6a6d48f18430a7ab10096c`, in the ordinary product too.
- Before a move is settled, both parent directories are flushed, also when the object is found already moved or at neither
  place. If a flush fails, the entry stays INTENDED and the claim is kept. The ordinary product tries again; with durable
  ownership the interval is kept.
- If the source's directory no longer exists, the nearest directory above it is flushed.
- **Not covered:** moves already recorded as settled, and Windows, where directories are not flushed.
- Tests: `C10OrdinaryDurabilityIT` (`a85_044_...`, with a control that reproduces the defect), `C11QuarantineAdministrationIT`
  (`c11_dur_...`). Failures are raised at the call.

The destruction component is unchanged and OPEN (Group 4).

**[Gate C increment C12, 2026-12-28, D4-46 Assignment 89]** Destruction component corrected at
`b979ce9377556e15cb0cdb528ffdaba538db2e33`, in the ordinary product too.
- A deletion is followed by a flush of its directory, as before. New: every other location that a destruction counts as empty is
  flushed too (its directory, or the nearest one still there) before the removal is recorded. A retry that finds the object gone
  therefore repeats the flush. If a flush fails, the destruction stays CLEANUP_INCOMPLETE and nothing is recorded as removed.
- An unresolved record is closed as ABSENT only after the same flush, also by an integrity scan. If that flush fails within a
  destruction, the pass ends there; a later flush in the same pass cannot make up for it.
- The locations are looked at once more in the transaction that records the removal.
- With durable ownership (isolated assembly) a failed flush also keeps the interval of every operation taking part.
- **Not covered:** destructions already recorded as complete, and Windows, where directories are not flushed.
- Tests: `C10OrdinaryDurabilityIT` (`a89_044_...`, with a control that reproduces the defect), `C12DestructionIT`
  (`c12_044_...`). Failures are raised at the call.

Status of the destruction component before Assignment 91 (superseded): MAJOR, OPEN, pending independent review and owner disposition.

**[Owner disposition, 2026-12-29, D4-46 Assignment 91]** Destruction component **CLOSED** within the durability correction that
Assignment 90 established independently, and independently of finding 90-01. Excluded: destructions completed earlier, the accepted
Windows directory-flush limitation, and real storage qualification. Both components are now closed.

---

## GAS-P4-045: MAJOR. With durable ownership, a storage error or a lost COMMIT keeps the operation owned (candidate only)

| | |
|---|---|
| Found | 2026-12-30, D4-46 Assignment 99 (builder, integrating C9 to C12 into the C14 candidate) |
| Phase | Gate C candidate assembly (`OwnedOperationEffects`, test sources). The ordinary product is **not** affected |
| Status | **CLOSED** within the isolated C14 development scope (owner, D4-46 Assignment 107, 2026-12-31, on the Assignment 106 confirmation), at `66b83d5`. Corrected in the candidate (Assignments 101, 103 and 105, below) |

**Condition.** A deletion, write or move ends with an error, for example because another program has the file open on Windows, a directory is not
writable, or the disk is full. The accepted rule counts every such call as unsettled, so the operation keeps its token. An upload that ends early
is an exception: removing its staged part settles it.

**Effect.** No bytes are at risk, and the condition is visible (CLEANUP_INCOMPLETE, a note, the token). But the ordinary product tries again later,
and the candidate does not: its own token stands in the way, reclaim is refused (D4-50B), and maintenance releases tokens only with storage exclusion,
which nothing establishes. The operation stays where it is until then. On Windows a file in use is an everyday event.

**The same consequence by another route.** If the database session ends within the COMMIT of an effect, such as the publication of an ingest, the
accepted rule (contract s.5.1 (c)) decides nothing: the operation stops, keeps its token and stays where it is, even if the transaction did not
commit. Nothing is archived twice (`UncertainCommitCandidateIT`, `archived`). A lost COMMIT when ownership is taken or released is decided, and the work
goes on.

**Evidence.** `DestructionCandidateIT.tx007_...` (the obstacle is gone, recovery runs, the token and the file stay); the ordinary behaviour is in
`DestructionIT.tx007_...`. The same follows a process that ends within a storage call (`RecoveryCandidateIT`, `C14CandidateIT.c14_07_...`), which D4-50B intends.

**Choices for the owner.** (a) Accept it, with a documented administrative route once storage exclusion is qualified. (b) Release a narrow rule for
errors that the operating system returned synchronously before any effect, such as a sharing violation, and for effects whose own records show whether
they were committed, with its own review. The builder recommends (b) before activation; it is not needed for safety.

**Owner disposition (D4-46 Assignment 101, 2026-12-30).** The narrow correction is released: `PHASE-4-DECISIONS.md`.

**Correction (Assignment 101).** The ordinary checked release at the end of the work (contract T-4, only with the current token) now also follows these
two established failures. Everything else keeps ownership as before.

| What ended the attempt | What happens |
|---|---|
| The host answered no (access denied, in use by another program on Windows, not found, directory not empty), **and** the object at the path is the same as before the call | Nothing is open: released; the next attempt goes on |
| The host answered no, but the object is different or cannot be examined | Owned |
| Any other error: device, full volume, interrupted or partial transfer | Owned |
| A required force or flush did not succeed, whatever the reason (contract s.5.5 C-1) | Owned; nothing later settles it |
| COMMIT not confirmed; the server says of the transaction's own number: aborted | Known not to have committed; released; the next attempt goes on |
| The same; the server says: committed, and every operation row carries that number | Known to have committed; the work goes on |
| The same; still in progress, forgotten, contradictory, or no answer within 20 s | Unknown (contract s.5.1 (c)): the interval stops, owned |
| The process ended | Owned (D4-50B); nothing is inferred from that |

The number is asked for in the transaction itself, before COMMIT is requested (`pg_current_xact_id`, `pg_xact_status`); no privilege was added.
Code: `OwnedOperationEffects`, `EffectTransactions`, `OwnTransactions`, `AdmittedEffects.establishingOutcomes`. Only the candidate uses it.

**What remains for each case that stays owned.** Somebody has to establish that no storage request of the former attempt can still take effect, under supervised
offline maintenance with storage exclusion (contract s.6), which is not qualified. For an unknown COMMIT the server has to be
reachable and that transaction ended. In a Windows of another language than English a file in use is not recognised as such, and ownership stays.

**Tests.** `EstablishedOutcomeIT`, `UncertainCommitCandidateIT`, `DestructionCandidateIT` (now with the accepted retry of `DestructionIT.tx007_...`);
unchanged: the retained cases of `C9IngestRepairIT`, `C11QuarantineAdministrationIT`, `C12DestructionIT`, `RecoveryCandidateIT`.

**Assignment 102 (independent): partial.** The transaction outcomes are supported. The first row of the table above is not: the kind of an exception and an
unchanged path do not show that every request is settled, and a later success at the same path erased an earlier failure. Text:
`PHASE-4-GATE-C-CORRECTIONS.md`. The owner's rules: `PHASE-4-DECISIONS.md`, Assignment 103.

**Correction (Assignment 103).** The first two rows of the table no longer apply; the rest does. `OwnedOperationEffects`:
- **Each request is remembered by itself,** not by its path. One that did not return stays open until the work ends, and the work then keeps all its
  tokens. A later write, deletion, look or flush, at that path or elsewhere, changes nothing about it.
- **No error from storage gives a release any more,** whatever its kind and whatever is there afterwards. The comparison of the object before and after is gone.
- **The one exception** is an exclusive creation, a single request, that found something at that name (`SafeFiles.NothingCreatedException`, which only
  `createExclusive` throws). It settles only itself. The same answer to a move counts for nothing.
- **A move counts for both its places.**
- **A repetition does not hide a failure.** On Windows a deletion or move is repeated if it fails. If the earlier attempt failed other than by "in use by another
  process", which Windows finds before it does anything, ownership stays although the repetition succeeds. In another language than English that is not
  recognised, and ownership stays.
- **A failed change of protection** also keeps ownership; before, it was not noted at all.
- **An upload that its sender ends** (too short, too large, broken off) is no failure of storage: every request had returned. `IngestionService.write` now
  says so by returning instead of throwing through the storage call. So such uploads are removed and released as before; one whose write or close
  failed is removed too, but stays owned.

**Consequence, accepted by the owner for the development scope.** A file in use on Windows, or a directory without write access, again blocks the operation
until supervised offline resolution, which needs storage exclusion and is not qualified. This is not an operational recovery route.

**Tests.** `EstablishedOutcomeIT` (the schedules), `SafeFilesTest`. **Changed expectations:** `EstablishedOutcomeIT.p045_aRefusal...` and
`DestructionCandidateIT.tx007_...` expect ownership to stay, the latter as before Assignment 101.

**Assignment 104 (independent): one material residual.** The rest is supported. The exception for "in use by another process" is not: the message does not show that
the request did nothing, and if the repetition succeeded the first attempt disappeared entirely. A failed force could disappear in the same way, because
`forceExisting` repeated opening, force and close together and told nobody. Text: `PHASE-4-GATE-C-CORRECTIONS.md`. The owner rejected the exception (Assignment 105).

**Correction (Assignment 105).** One rule: a failed attempt that is not shown to have done nothing stays unresolved, whatever succeeds later.

| Repeated request | Before | Now |
|---|---|---|
| Removal of a staged upload (`StagedUploads`, `StagingArea.delete`) | Recorded, except "in use" | Every failure recorded before the repetition |
| Deletion of an original (`DestructionProcessor`) | The same | The same; all operations taking part stay owned |
| Quarantine move and return (`QuarantineMoves.rename`) | The same | The same, for both places |
| Renewed force of a finished copy (`settleContent`, `SafeFiles.forceExisting`) | Opening, force and close repeated, nothing recorded | Only the opening is repeated, and recorded. A failed force or close ends the call: not durable |

- The variants of `withSharingRetry`, `forceExisting` and `StagingArea.delete` without a recipient for failures are gone. Two rules of `ArchitectureTest` name the
  new signatures; the one on the removal of staged uploads had not covered the variant that the product uses.
- **Not concerned:** `ExitWitness` and `ProtectedFiles` (candidate, maintenance) also repeat a move of their own files. No operation owns those, their content was
  forced before, and the accepted maintenance is not reopened; they now say explicitly that they record nothing.
- **Ordinary product:** the same requests and repetitions; it has no ownership to keep. One difference in principle: a force that failed is no longer
  repeated at once: the attempt fails, and the job tries again later. As far as the builder knows (not tested), the JDK reports a failed force as a plain
  `IOException`, which was not repeated before either.

**Consequence.** On Windows, also a file that another program held only for a moment leaves the operation owned, although its work was completed. Resolving that needs the
supervised offline route, which is not qualified.

**Tests.** `RetriedStorageIT` lets each of these requests, as the product makes it, fail once below the product's own call (`FaultyFiles`) with that message, with and without an
effect. On the reviewed executable ownership was given up in each of them. Linux repeats nothing; there the failure itself keeps ownership.

**Owner disposition (Assignment 107, 2026-12-31).** CLOSED, on the Assignment 106 confirmation of `66b83d5`. Keeping ownership after an unresolved storage failure is accepted as a
development behaviour. Before activation, supervised resolution with storage exclusion still has to be qualified.

---

## GAS-P4-046: MAJOR. With durable ownership, uploads could take every database connection of the web process (candidate only)

| | |
|---|---|
| Found | 2026-12-30, D4-46 Assignment 99 (builder, measuring renewals for 53-01 over the C14 candidate) |
| Phase | Gate C candidate assembly. The ordinary product is **not** affected: a receiving upload keeps no connection there |
| Status | **CLOSED** within the integrated development scope (owner, D4-46 Assignment 103, 2026-12-30), at `0759a77`. Corrected in the candidate by a limit (below), completed for small pools (finding 100-04) |

**Condition.** The ownership of a new upload is taken in the database session of its advisory lock, and `OwnedOperationEffects.beginReceiving` keeps that
session until the upload ends. Each receiving upload, slow and stalled ones included, therefore occupies one pooled connection.

**Effect.** With as many uploads as connections, nothing else in the web process got one: pages, the progress of the uploads and the renewal of
their receivers. In a development run with twelve connections, twelve uploads stopped one another until several failed, and some of those kept
their ownership (GAS-P4-045). Nothing unverified was archived.

**Correction.** `EffectsInProgress` admits as many uploads at once as the pool has connections less four (six with the default of ten), and refuses one
more before anything is recorded, with a message to try again. The accepted ownership classes are unchanged. Test:
`RenewalLoadCandidateIT.uploadsLeaveConnectionsForEverythingElse`.

**Before activation.** The ordinary product has no such limit; it was measured with 30 uploads on ten connections. If the limit is too low in practice,
`database.maxPoolSize` can be raised to at most 100, or the owner releases a change so that a receiving upload does not keep its lock session.

**Owner disposition (D4-46 Assignment 101, 2026-12-30).** The policy, capacity less four, is retained. **Correction for small pools:** below five
connections nothing is received; before, one upload was still admitted (100-04 in `PHASE-4-GATE-C-CORRECTIONS.md`). Test: `ReceiversTest`,
`RenewalLoadCandidateIT.receivingIsBoundedByThePool`.

---

## GAS-P4-047: MINOR. An accepted test hands a role over without waiting until its last session has ended (test only)

| | |
|---|---|
| Found | 2026-12-31, D4-46 Assignment 103 (builder, CI run `52928977336`, attempt 1, Windows with PostgreSQL 18) |
| Phase | Tests of Gate C increment C13. No product or candidate code is affected |
| Status | **CLOSED** (owner, D4-52, D4-46 Assignment 110, 2026-12-31, on the Assignment 109 review), corrected at `91d83e1`. *Earlier status:* **OPEN**. Not corrected: C13 is accepted and outside Assignment 103 |

**Condition.** `C13ExistingArchiveIT.transfer` closes its connection pool and at once runs `provision-existing.sql`. Closing ends the connection at the client;
the server's session may last a moment longer. The script then refuses, as it should: "... still has a session".

**Effect.** Now and then `c13_31_...` or another test of the class fails on a slow machine. The same Java code had passed in the same cell at the commit before.

**Proposal.** Let the test wait, for a bounded time, until the role has no session. The script's refusal must stay.

**[2026-12-31, D4-46 Assignment 107]** C14 is accepted. Not corrected; status unchanged: OPEN.

**[2026-12-31, D4-46 Assignment 108] Corrected, and the cause above was incomplete.** The bounded wait alone ran into its limit of 30 seconds in two tests of a local run.
- **Cause found:** the test fixture has a second connection pool, which renews the leases of uploads. It connects only if an upload takes long enough for a renewal, as
  on a slow machine, and `fx.ds.close()` does not close it. That session stays until the fixture ends, and the script refuses it correctly. The short delay after a close, described above,
  is real too, but explains only part. Which of the two occurred in run `52928977336` cannot be told from its logs.
- **Correction (tests only):** `PreservationFixture.closeConnections` closes every pool of the fixture; `TestDatabase.awaitNoSession` then waits for at most 30 seconds and otherwise fails,
  naming the sessions. `C13ExistingArchiveIT` and `C14ExistingArchiveIT`, which had the same gap, use both. The script and its refusal are unchanged, and no assertion was removed.
- **Evidence:** `p047_theConnectionThatRenewsUploadsIsClosedForTheTransfer` produces the lasting session at will and shows the refusal;
  `p047_theTransferWaitsForTheLastSessionAndTheScriptRefusesUntilThen` does so for the delayed end.
- **Results:** executable `91d83e1`, CI run `53068368483`, all four environments.

Status: **OPEN**, pending independent confirmation.

**[2026-12-31, D4-46 Assignment 110] CLOSED** by the owner (D4-52) as a defect of the test fixture. Which of the two causes occurred in run `52928977336` stays undetermined.

## GAS-P4-048: MAJOR. An Editor can replace a restricted source of a Person's Name or relationship, and results carry its UUID (accepted People code)

| | |
|---|---|
| Found | 2027-01-02, D4-46 Assignment 116 (builder, while tracing the callers of the code of finding 115-01) |
| Phase | Phase 4 WP2, accepted in its development scope at `eeac1ba`. No operational archive uses Phase 4 builds |
| Status | **OPEN.** Not corrected: Assignment 116 preserves accepted People behaviour and asks for a report. Owner decision needed |
| Related | 115-01 (the same defect for Places; its text and correction are in `PHASE-4-WP3-CORRECTIONS.md`) |

**Condition.** `PersonService.correctName` and `RelationshipService.correct` use `Provenances.resolve`. An empty field keeps a withheld reference, but a visible Record or Citation entered there replaces it. The Editor sees an empty
field and is not told. `PersonName` and `PersonRelationship`, which the services return, contain the stored UUIDs of withheld Records and Citations.

**Effect.** An Editor can displace evidence that they cannot see; the history keeps the earlier value for Administrators. The pages do not show the UUIDs; a caller of the services gets them.

**Evidence.** A probe on a copy of `61af12e`: for a Name and a relationship, the Editor's result contained the hidden UUID, and the Editor's correction replaced the hidden Record. WP3's correction leaves this code as it is.

**Proposal.** Use `Provenances.correct` in the two People corrections, and take the stored references out of `PersonName` and `PersonRelationship` as was done for Places. No migration and no new lock. To be released by
the owner, as a small increment of its own or with WP5.
