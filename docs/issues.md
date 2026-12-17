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
| Status | **OPEN, escalated.** **SUPERSEDED ASSERTION:** the deadlock-freedom premise stated below (L1 is safe because session-first locking serialises it) is **wrong across sessions and subsystems** and must not be relied on; see WP1-R1 (BLOCKING), Scenarios A–D and GAS-P4-003. The replacement protocol is proposed in [`PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md`](PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md), now revision 3.5 (D-LP-1…D-LP-9; modified Option C with P2-8g; global fail-closed activation, §5.6), and is not implemented. Not closed by specification. Response record: [`PHASE-4-WP1-AUDIT-CORRECTIONS.md`](PHASE-4-WP1-AUDIT-CORRECTIONS.md). |

**[D4-31, 2026-11-17]** The replacement direction is now Architecture C (owner decision D4-31 in
[`PHASE-4-DECISIONS.md`](PHASE-4-DECISIONS.md)). Proposal revision 3.9 is superseded as the intended architectural
direction and retained as historical design and review evidence. Status unchanged: OPEN.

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
| Status | **OPEN, needs owner decision D-LP-9.** Not fixed; no production code changed. **[3.2]** The third assessment recommends amended option (a), specified in proposal §4.10. NOWAIT is withdrawn as an equivalent: a two-transaction cycle (password reset of the role change's target) was reproduced locally (proposal §11.7). Closure requires implementation and service-level LP-14b on all four CI configurations. |
| Related | Second-review reconciliation SR2-B1 (`PHASE-4-WP1-AUDIT-CORRECTIONS.md`); proposal §3.2 rule TR, §5 L7, §11.5 |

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
| Status | **OPEN; source-derived, not executed.** **[3.4] Severity raised from MINOR to MAJOR,** as independently recommended. Not fixed; no production code changed. Proposed fix: P2-8g (Wh1a, Wh1b, Wh2) plus fail-closed admission of pre-existing overlaps (proposal §5.4; **[3.5]** global fail-closed activation, §5.6, replacing 3.4's §5.5 isolation), part of decision D-LP-8. P2-8g is proposed, not implemented or accepted. |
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

## GAS-P4-005: MINOR. An older web process keeps writing against a newer schema (accepted Phase 1–2 code)

| | |
|---|---|
| Found | 2026-11-16, feasibility analysis for lock-protocol revision 3.5 (proposal §5.6.1) |
| Phase | Defect in accepted code (web process); found during Phase 4 WP1 |
| Status | **OPEN; source-derived, not executed against the application.** Not fixed; no production code changed. Proposed remedy: layer A of the activation write gate (proposal §5.6.2, part of decision D-LP-8 (v)). |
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

## GAS-P4-006: MINOR. Two accepted Phase 2 integration tests assert a state that concurrent recovery may legitimately advance (intermittent CI failure) — CORRECTED (feasibility branch; pending independent verification)

| | |
|---|---|
| Found | 2026-11-27, investigating the regular CI failure on `phase-4-gate-b-feasibility` at `b73b00f` (run 45939635813, job `ubuntu-24.04 / PostgreSQL 18`) |
| Phase | Accepted Phase 2 test code; found during Phase 4 WP1 Gate B preparation. **Not** part of the Gate B prototype. |
| Status | **CORRECTED on the feasibility branch, pending independent verification** (owner authorization D4-38 part B, 2026-12-01). Test code only; no production or prototype code changed. Transfer to the governing application branch is separately controlled. |
| Related | GAS-P2-001 (the requirement these tests protect) |

**Observed.** `RecoveryIT.requirement1_aSlowButActiveUploadIsNeverDiscardedByRecovery` failed at `RecoveryIT.java:331`:
expected `STAGED`, was `PROMOTING` (836 tests, 1 failure). The requirement assertion on the line before it
(`abandonedByRecovery == 0`) passed.

**Not caused by the feasibility branch.** Commit `b73b00f` changed no file the root `pom.xml` compiles (`gateb/`,
`docs/`, `test-evidence/` and a workflow only). The test is unchanged since `02c25e2` (2026-11-05); `RecoveryService`
since `972a41f`, `IngestionService.receive` since Phase 2. The same tree at `776af97` passed on all four cells.

**History.** The same assertion shape failed once before, in a sibling test:
`Phase2AuditCorrectionsIT.gasP2_001_aLiveReceiverBlockedLongerThanTheTimeoutKeepsItsUpload` (`:642`, expected
`STAGED`, was `PROMOTING`), CI run 44043401128 at `dcd44f1` (2026-11-17), `ubuntu-24.04 / PostgreSQL 16`; the other
three cells passed. These are the only two occurrences in the retrievable CI history (228 runs of `ci.yml`,
2026-10-28 to 2026-11-27, four cells each). The third CI failure in that window is unrelated
(`WorkerProcessKillIT`, Windows, 2026-11-16).

**Cause (from source, then reproduced).**
1. `IngestionService.receive` (`IngestionService.java:215–216`) stages the upload, commits RECEIVING → STAGED and
   enqueues the ingest job (`:285–290`), and only then **re-reads** the operation and returns that fresh row.
2. Both tests run `RecoveryService.runOnce()` concurrently in a loop (every 200 ms and 150 ms). `runOnce` drives every
   STAGED operation forward (`RecoveryService.java:75`, by design, "STAGED/PROMOTING/… are driven forward"), and
   `OperationProcessor.plan` commits STAGED → PROMOTING (`OperationProcessor.java:120`).
3. If a recovery pass selects the operation between the STAGED commit and the re-read, the re-read returns
   `PROMOTING` (or a later state). The tests then assert `STAGED` on that returned object.

The window is a few milliseconds per 150–200 ms cycle, which matches the rare, cell-independent failures.

**Controlled reproduction (local, 2026-11-27).** Windows 10, JDK 21.0.13, a scratch PostgreSQL 18.4 cluster bound
to 127.0.0.1 only, starting tree `b73b00f`. An **uncommitted** diagnostic test used the same production paths and
fixture, but ran the recovery loop without its sleep and delivered the 24 bytes at once. In 40 repetitions,
`receive` returned `PROMOTING` 17 times and `STAGED` 23 times; recovery abandoned **nothing** in any repetition. The
diagnostic was removed from the tree afterwards.

**Classification.**
- **Incorrect test assumption, timing-sensitive** (primary). The tests assume no concurrent actor advances the
  operation before `receive` returns, but they themselves run one that does.
- **Not** an application concurrency or state-transition defect: STAGED → PROMOTING by recovery is accepted
  behaviour, it runs under the operation's advisory lock (`OperationProcessor.process`), and the requirement under
  test (a slow but active upload is never abandoned) held in every failing run and in every reproduction.
- **Not** environment-specific: failed on Linux PostgreSQL 16 and 18; reproduced on Windows PostgreSQL 18.
- Residual: `Phase2AuditCorrectionsIT:643` (`fx.process(...)` then `COMPLETED`) is exposed to the same interleaving
  when recovery is still promoting the operation; it has not been observed to fail.

**Recommended correction (needs owner authorization; not applied).** Keep the requirement assertions and replace
only the snapshot assertion with one that does not depend on scheduling:
- assert that the receiver itself recorded RECEIVING → STAGED (the operation's event history), that no ABANDONED
  event exists, and that the state is STAGED **or a later state of the promotion sequence**; and
- in the sibling test, wait for the operation to reach COMPLETED (bounded) rather than assume `fx.process` acquires
  the advisory lock first.

Neither change touches production code or weakens what the tests protect (GAS-P2-001). Suppression, retries or a
longer sleep are **not** recommended: they would hide the interleaving instead of removing the false assumption.

**Correction (2026-12-01, D4-38 part B; separate commit on `phase-4-gate-b-feasibility`).**
- New test support `testsupport/ReceiverHandOff.assertStagedByReceiver` checks scheduling-independent facts: the
  returned and the current state are STAGED or a later state of the promotion sequence (PROMOTING, PROMOTED,
  COMMITTED, COMPLETED); exactly one transition out of RECEIVING, to STAGED, with the receiver's own detail
  `received <n> bytes`; no ABANDONED event; every later event stays in the promotion sequence and never goes
  backwards. Anything else (BLOCKED, WAITING_FOR_VOLUME, CANCELLED, REJECTED, cleanup states) fails, with the
  operation's whole event history in the message.
- `RecoveryIT.requirement1_aSlowButActiveUploadIsNeverDiscardedByRecovery`: the `abandonedByRecovery == 0`
  requirement assertion is unchanged; the snapshot `STAGED` and size assertions are replaced by the check above.
- `Phase2AuditCorrectionsIT.gasP2_001_aLiveReceiverBlockedLongerThanTheTimeoutKeepsItsUpload`: `abandoned == 0`
  unchanged; the hand-off check runs on what `receive` returned; the worker side is then driven to a final state with
  a **bounded** wait (30 s) **while recovery keeps running**. Each attempt calls `process`; when recovery holds the
  operation's lock, `process` returns false and the loop yields 20 ms. When `process` held the lock and the state is
  still not final, the loop stops (no progress possible) and the assertion fails with the history. The final state
  must be COMPLETED. No assertion is retried.
- Deterministic coverage, `RecoveryIT.gasP4_006_recoveryAdvancingAStagedUploadIsALegitimateHandOffButAnUnstagedUploadIsNot`:
  the formerly failing interleaving in fixed order (receive → STAGED, then a recovery pass advances it, so the
  snapshot is past STAGED), which the check must accept; and two negative controls it must reject: an upload its
  receiver abandoned itself (I/O failure injected after the staging write) and an upload whose receiver died before
  staging (still RECEIVING, never handed off). No sleeps.

**Validation (local, 2026-12-01).** Windows 10, JDK 21.0.13, scratch PostgreSQL 18.4 on 127.0.0.1:
`RecoveryIT` 16 run, 0 failed (including the new test); `Phase2AuditCorrectionsIT` 129 run, 0 failed. CI on the
four cells: see the D4-38 continuation report (`docs/PHASE-4-WP1-GATE-B-PREPARATION-REPORT.md`).

**Residual limitations.**
- The deterministic test reproduces the *outcome* of the race (a snapshot past STAGED) in fixed order; it does not
  force the exact interleaving inside `receive` (between its STAGED commit and its re-read). Forcing that would need
  a new production fault point, which this correction does not add (no production change).
- The concurrent tests remain timing-dependent in *which* path occurs; both paths are now accepted by an assertion
  that rejects every illegitimate state.
- **Not independently verified.** Incorporation into an accepted application baseline needs independent
  verification (D4-38 part B).


## GAS-P4-007: MAJOR (independent review 2026-12-03, adopted by D4-39; builder originally MINOR). Accepted BackgroundJobIT lease test failed once on Windows (intermittent CI failure) — OPEN

**D4-39 update (2026-12-04):** bounded instrumented investigation `gateb/harness/gateb/run/JobLeaseRunner.java` (shakedown item GAS-P4-007; accepted code unchanged): sd-20261204-16, 30 iterations on each of L16, L18, W16, W18 — all SUCCEEDED-ONCE, no overlapping owner, no lease warning; deliberate expiry control PASS on all four. The original failure did not recur and its cause is not established; it stays OPEN (further investigation required, lower priority). Details: [`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md) §12.


| | |
|---|---|
| Found | 2026-12-03, regular CI run 47056132985 (commit `229b7d4`, feasibility branch), cell windows-2025 / PostgreSQL 18 |
| Status | **OPEN** (not corrected; observed once) |

`BackgroundJobIT.leaseIsRenewedWhileAHealthyWorkerRunsAHandlerLongerThanTheLease` failed at line 283: after
`runOne` returned `true`, the job's state was still `RUNNING`, not `SUCCEEDED` (837 tests, 1 failure). The branch has no
change to `org.genealogyarchive.jobs` or its tests since the D4-38 baseline, so the failure is in accepted Phase 1–3
code or its test under runner load, not in the Gate B prototype. The cause (a completion write refused after a lease
race, or a read before the completion became visible) is not established; the job-runner source and the CI log
(authenticated access) were not examined further in this assignment. Recorded so a repetition is recognised;
investigation belongs with the accepted jobs component, outside D4-38.

## GAS-P4-008: MAJOR (independent review 2026-12-03, adopted by D4-39; builder originally MINOR). Concurrent first uploads can race the staging directory's creation (accepted Phase 2 code) — OPEN

**D4-39 update (2026-12-04): CORRECTED on the feasibility branch, `5f1f51a` — pending independent verification.** POSIX staging is created with owner-only attributes atomically; a concurrent creation is validated like any existing path; Windows ACL validation unchanged. New `StagingAreaTest` cases; the concurrency test fails against the uncorrected class. §12.1 C no longer pre-creates staging. Not transferred to `phase-4`. See [`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md) CW-11.


| | |
|---|---|
| Found | 2026-12-03, shakedown sd-20261203-11 (non-evidentiary), §12.1 C on L16 and L18 |
| Status | **OPEN** (not corrected; accepted code outside D4-38) |

`StagingArea.verify` creates a missing staging directory with `Files.createDirectory` (default permissions) and only
then restricts it to the owner. Two uploads starting together in a fresh process: one saw the directory between the two
steps and refused with "the staging directory is accessible to other users"; a second concurrent `createDirectory` would
also fail ("cannot be used"). The failure is safe (an upload is refused, nothing is written), and it needs a staging
directory that does not yet exist. Direction: create with owner-only permissions atomically
(`PosixFilePermissions.asFileAttribute`) and tolerate an existing directory. The §12.1 C harness now creates staging
before its two concurrent uploads.

## Gate B execution preparation (D4-37), feasibility branch only

These entries exist only on `phase-4-gate-b-feasibility`. They concern test-only preparation material, not
production code. Gate B proofs are NOT EXECUTED (AU-9 NOT AUTHORIZED).

**Independent dispositions (review of 2026-12-03, adopted by D4-39 on 2026-12-04).** The independent review
([`PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md))
disposed: PREP-001 PARTIALLY CLOSED; PREP-002, -003, -004, -005 and -008 CLOSED; PREP-006 PARTIALLY CLOSED; PREP-007,
-009 and -010 OPEN; PREP-011 PARTIALLY CLOSED. Its own findings GB-IR-01…10 cross-reference these entries: GB-IR-01 ↔
PREP-009; GB-IR-02 ↔ PREP-010; GB-IR-03 ↔ PREP-011 (1); GB-IR-04 ↔ PREP-011 (3); GB-IR-05 ↔ PREP-007 (2); GB-IR-06 ↔
PREP-006; GB-IR-07 (AU-6 provenance; no builder entry); GB-IR-08 (PREP-009 history, Proof 2 (f)); GB-IR-09 (evidence
completeness); GB-IR-10 ↔ PREP-001. Builder responses and fix commits are recorded in
[`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md). Only the independent
reviewer closes these findings; a builder correction stays PENDING INDEPENDENT VERIFICATION.

### GAS-GB-PREP-001 — MAJOR — Spring-dependent prototype work not yet built

| | |
|---|---|
| Found | 2026-11-26, during D4-37 preparation |
| Status | **OPEN** |

**Cause.** The preparation workspace could not reach Maven Central, so nothing depending on Spring, Flyway or the
PostgreSQL JDBC driver could be compiled. Only dependency-free `gateb/` components were built and checked.
**Not yet built:** the prototype edits to `IngestionService`, `FileOperationRepository`, `RecoveryService`,
`QuarantineMoves`, `QuarantineRepository`, `UnresolvedObjectRepository` and `OperationAdminService` (token wiring,
T-1…T-7, single-row renewal in production code); the F-T outermost-transaction guard on `TransactionTemplate`; the
maintenance-tool prototype (M, X, B steps, receipts, unknown-COMMIT classification); a Flyway configuration that
adds `gateb/sql/migration` with its placeholders; the legacy-artifact build job (AU-6); the proof runners and their
wiring into the guarded workflow.
**Fix.** Build them on the feasibility branch in an environment with Maven Central access (a GitHub runner or the
owner's workstation), then re-run the non-proof checks. No proof runs until AU-9.

**Update (2026-11-27): PARTIALLY RESOLVED. Maven Central resolution verified on the owner's workstation; the
Spring-dependent prototype is built. The proof runners are mostly NOT written.**

Built and checked (non-proof):
- Maven profile `gateb` (inactive by default) compiles `gateb/src` and the new `gateb/harness` as test sources; no
  dependency added; nothing enters the production jar.
- Production-side prototype, **inert unless a Gate B harness installs it** (no global switch; production startup
  never installs it): `OutermostTransactions` (F-T guard); `EffectOwnerTokens` (T-1 CAS and insert-with-token, T-2
  own-backend record and absence check, T-3 O prefix in PostgreSQL UUID order, T-4, T-6 with `lock_timeout`, NOWAIT,
  CAS and `EFFECT_OWNER_RECLAIMED` event); `GatebPrototypeHooks` (thread-bound intervals, predicate on
  single-statement EDTs, per-operation renewal, F-R renewal override); `EffectIntervals` (T-1/T-6 with an injected
  E-1 check, T-2, T-4; C-1: a failed step leaves the interval open). Wired into `IngestionService` (receiving,
  per-operation renewal), `RecoveryService.cleanStaging`, `OperationProcessor` (interval per pass; O prefix first in
  every promotion EDT, including the Ct-first `createOwned` and `commitShared` windows), `QuarantineMoves` (settle and
  `reconcileAll`), `UnresolvedObjects.release` and `OperationAdminService.performCancel`.
- `gateb/harness`: `GatebFlyway` (authentic chain plus `gateb/sql/migration`, placeholders, `*:pending`-only prefix
  validation); the maintenance-tool prototype `MaintenanceTool` and `ServiceFreeze` (M-1…M-6, migrate, MIGRATED
  checkpoint, X-1…X-3, B-4 joined to the accepted `initialize` transaction, rebind, §6.6 reading, §7.4 classification
  for ENTER_OFFLINE/REBIND/READY, SEED and ARCHIVE_INITIALIZED); `MigrationWiringCheck` (non-proof); runners
  `FrRunner` (complete), `VhProbe` (partial) and the dispatcher `GateBRunner`.
- AU-6 build script and workflow job; workflow `proofs` job wired to the dispatcher (still AU-9-gated).

Still open, so the item stays OPEN: runners for V-R, P1, P2, F-T, F-O, Proof 1 (a)–(o), Proof 2 (a)–(q) and §12.1
A–C, the V-H evaluator, the client-death launcher, the filesystem-block seam and the acquisition instrumentation.
`GateBRunner --readiness` lists each. The dispatcher exits 5 while any is missing, so no proof job can look complete.
Prototype limits recorded in GAS-GB-PREP-007.

**Update (2026-12-01, D4-38 continuation): PARTIALLY RESOLVED; runner implementation in progress.** Added on the
feasibility branch (commits from `5b493fd`): the case-level proof matrix (`gateb/src/gateb/run/Matrix.java`; the
single readiness record, printed by `GateBRunner --readiness`); a dispatcher shared by the AU-9 and D4-38 entry points
that records every case (run, NOT RUN with reason, or INVALID when a runner ends without recording it); the scratch
world (`ScratchWorld`: scratch database, the candidate roles executed as written, the authentic Flyway chain run by
the administrative role, effective identities recorded, server-side barrier and barrier-hook seams); the runtime-role
application (`ScratchApp`) and the application subject JVM (`AppSubject`, with the filesystem-block seam at accepted
fault points); the generic subject JVM and launcher (self, sudo root, sudo service user, Windows virtual service
accounts through the SHA-256-pinned WinSW; exit confirmed by parent status and OS enumeration); host setup
(protected directory, service user, OS lock views). Runners implemented: V-H points 1-4 (5-6 need the VMs), V-R 1-5
and N, P1 1-6, P2 1-9, F-T (nested-tx, nested-edt, outermost), F-R, Proof 2 (a), (c), (h), (i), (j), (k), (o), (q).
**Not yet implemented:** Proof 1 (a)-(o); Proof 2 (b), (d), (e), (f), (g) local, (l), (m), (n), (p); §12.1 A-C;
F-O; the V-H VM procedure's evaluator wiring. The dispatcher still exits 5 under AU-9 while any case is missing.

**Update (2026-12-03, D4-38 continuation, second part): RESOLVED for every case that can run on the GitHub cells.**
Runners now exist for Proof 1 (a)-(o) (`Proof1Runner`, `Proof1Recovery` with a COMMIT-time barrier for unknown-COMMIT
cases, `Proof1Services` with real producers, systemd/WinSW services and the AU-6 legacy builds), Proof 2 (a)-(q) on local
volumes (`Proof2Runner`, `Proof2Extra`: device-mapper kernel stall on Linux, labelled Java seam on Windows), §12.1 A-C
(pre-acquisition row-security barrier, per-operation acquisition instrumentation) and F-O opposite, renewal, stale-cas
and late. `Matrix` lists no NOT_IMPLEMENTED case; only V-H 5-6 (owner VMs) and the AU-7 NFS cases remain NOT RUN by
design. Remaining open work is harness or prototype correction found by shakedowns (GAS-GB-PREP-009 to -011), not missing
runners.

### GAS-GB-PREP-002 — MAJOR (reassessed from MINOR) — F-R t0 selection rule is a harness choice

**Original text (2026-11-26).** With fixed-rate renewal at exactly the 5 s interval (OD-R10), the result depends on
where t0 falls relative to the renewal schedule. The harness should set t0 to the first scheduled renewal-cycle
start (`PerOperationRenewer.scheduleOriginNs() + n·I`) after the window precondition holds, and record that rule in
the evidence. This is a disclosed harness choice, not a change to the acceptance rule; the results reviewer must be
told of it.

**Reassessment (2026-11-27): MAJOR.** As built, nothing tied the recorded t0 to that rule, so a run could have used
a t0 chosen after its data were seen. Because the outcome depends on the phase of t0, that is a route to an
incorrect **PASS**, which affects proof validity. The recorded schedule origin was also taken before the executor's
internal origin, so intervals and cycles were not exactly aligned.

**Status: FIXED (prototype), for disclosure at results review.**
- `PerOperationRenewer` runs an explicit fixed-rate schedule on `System.nanoTime()`: cycle n starts at the first
  moment at or after `origin + n·P`, never early, never skipped, never overlapping. The period is the accepted
  interval (OD-R10).
- `FrT0Rule` states the rule once: t0 is the first scheduled cycle start at or after the precondition time P (every
  operation has an identifying readback of an eligible committed renewal, completely received). The online harness
  and the evaluator both use it.
- `FrEvaluator` recomputes t0 from the recorded data; a recorded t0 that differs makes the run **INVALID**. An
  acceptance run whose renewal period is not the 5 s interval is INVALID.
- D4-35 conformance: every acceptance time (schedule, renewal statements, COMMIT, readback send and complete
  receipt) is `System.nanoTime()` in the one JVM that runs renewer and readbacks; readbacks use separate connections
  (`ReadbackDispatcher`). PostgreSQL times are not inputs.
- Self-checks: aligned t0 PASS; t0 shifted by a period INVALID; t0 shifted by half a period INVALID.
- The rule is still a disclosed harness rule; the results reviewer must be told of it.

### GAS-GB-PREP-003 — MAJOR (reassessed from MINOR) — F-R Fail rule: warm-up renewals

**Original text (2026-11-26).** Read literally, the Fail rule's "shown committed and visible before interval k began
(by a timely identifying readback for an earlier interval)" can never be met by warm-up renewals made before t0,
which would make every miss undemonstrable. `FrEvaluator` additionally treats a renewal identified by a readback
completed by t0 as visible before every interval. This can only turn INCONCLUSIVE into FAIL, never anything into
PASS. It is commented in the code and must be disclosed to the results reviewer.

**Reassessment (2026-11-27): MAJOR.** The reading itself is needed and is sound: an identifying readback completely
received by t0 shows the renewal committed and visible before every interval, which is what the Fail rule's main
clause requires. But the evaluator applied it without the conditions that make it sound, and three paths could
produce an **incorrect FAIL**:
1. it accepted warm-up identities that were not credit-eligible, outside the no-reuse bound of rule (d);
2. it ignored readbacks that observed a row version no logged renewal wrote, so an unlogged writer could have made
   the row visible in the interval while the log "demonstrated" a miss;
3. the renewer, after a failed COMMIT, switched the connection back to auto-commit, which can commit an open
   transaction implicitly, while the record said "not committed".

**Status: FIXED (prototype), for disclosure at results review.**
- The warm-up reading applies to credit-eligible renewals only.
- A readback, sent after the operation's first logged COMMIT returned, that observes a row version produced by no
  logged renewal makes the run **INVALID** (renewal log incomplete). A readback finding no row, or a state other
  than RECEIVING, is also INVALID.
- Renewal outcomes are `COMMITTED`, `NOT_COMMITTED` (failure before COMMIT was sent; the connection is aborted, so
  the server rolls back) or `UNKNOWN` (COMMIT sent, no successful return). Only `NOT_COMMITTED`, or a COMMIT sent at
  or after the deadline, supports "not yet committed at the deadline". The renewer never toggles auto-commit; on any
  failure it aborts the connection and stops.
- Self-checks: a miss in interval 0 is a demonstrated FAIL; an ineligible warm-up never yields FAIL; an unlogged row
  version is INVALID; an UNKNOWN COMMIT before the deadline gives INCONCLUSIVE; leaving RECEIVING is INVALID.
- The F-R runner must keep each operation's row written only by the renewer (receivers blocked, no recovery pass),
  so condition 2 holds by construction and is checked by the evaluator.

### GAS-GB-PREP-004 — MAJOR (reassessed from MINOR) — Windows fence file identity unavailable

**Original text (2026-11-26).** `FileIdentity` returns no identity on Windows, because Java's `fileKey()` may be null
there and no dependency-free method is established. The prototype fence therefore refuses on Windows. P2 decides
whether a dependency-free method exists (D4-34: no automatic JNA).

**Reassessment (2026-11-27): MAJOR.** As built, P2 test point 7 would certainly FAIL on Windows, and every
fence-dependent Proof 1 case on W16 and W18 would stop (plan §7). The limitation had not been investigated. The
Linux method also had a gap: a recorded `(dev, inode)` value can be reused by a re-created file on ext4 or xfs.

**Investigation (2026-11-27, owner's Windows 10 workstation, NTFS, JDK 21.0.13; component level only: temporary
files, no lock, no protected directory, no service account; not P2 evidence).**

| Candidate | Result | Disposition |
|---|---|---|
| `BasicFileAttributes.fileKey()` | `null` on NTFS | Not usable on Windows |
| `Files.isSameFile` against a provisioned **hard-link anchor** | `true` for the provisioned object; `false` after delete-and-recreate, after replace, and with the anchor missing | **Adopted** on both platforms |
| `fsutil file queryfileid` | Returns the 128-bit ID, but the probe shell was elevated, so its behaviour under unprivileged virtual accounts is unknown | Harness corroboration only (admin), not the mechanism |
| `creationTime` | Not unique: NTFS "tunnelling" restores the creation time of a file re-created under the same name within seconds | Rejected |
| `com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE` | Prevents rename and delete while open, but is a proprietary `jdk.unsupported` API | Not adopted (hardening only) |

**Status: RESOLVED in the prototype; feasibility still decided by P2 test point 7.**
- `FileIdentity.provision` creates the fence object and an anchor hard link in the same protected directory.
  `checkSameObject` requires both to be regular files that `Files.isSameFile` reports as the same object (Windows:
  volume serial number and file index; Linux: device and inode by `stat`). The anchor keeps the original object
  linked, so its identity cannot be reused by a re-created file.
- `InstallationFence` checks identity before and after locking, for producers and the maintenance tool.
- Restrictions P2 must verify, not assume: on Linux nothing in a fence-holding JVM may open the anchor (same inode;
  closing any descriptor releases the process's POSIX locks), and the check uses `stat` only; on Windows the check
  opens handles to both names after locking, which is expected not to release a `LockFileEx` lock and is exercised
  by P2 test points (2) and (4). NTFS only (ReFS file indexes are not guaranteed unique).
- A component self-check of the primitive runs in the `prepare` job on Ubuntu and Windows.
- No new dependency; no JNA.

**Update (2026-12-01).** The P2 runner (plan §5.2 points 1-9) now exercises the anchor-hard-link identity on the
cells under the real service accounts: producer startup and maintenance against missing, replaced and re-created
objects and an object replaced while held (point 7); a symbolic link and a directory link or junction (point 9); the
protected directory's ownership and service-account write access checked first (INVALID otherwise). The temporary-file
component checks are not treated as P2 evidence. Shakedown observations are in
`test-evidence/gate-b-shakedown/RUNS.md`. Status unchanged: RESOLVED in the prototype; P2 under AU-9 decides.

### GAS-GB-PREP-005 — MINOR — Sysinternals Handle not yet pinned

**Original text (2026-11-26).** D4-37 authorizes Handle with version and SHA-256 pinned. The pin is recorded when the
tool is first downloaded for the Windows cells (from `download.sysinternals.com`), before any run uses it.

**Status: FIXED (2026-11-27).** `gateb/tools/sysinternals-handle.pin`: Handle **5.0**, `handle64.exe` SHA-256
`24bafcc570cc9bbb6b6e6652a57a519e0464e3996891aaba6f55299cce20b04f`, archive SHA-256
`279aaf8eccb6f79147f4dcc6ba091fb895c4cb8b199a0dd186a4c76bc519d2cd`, Authenticode signer Microsoft Corporation
(status Valid when recorded). `gateb/tools/Get-PinnedHandle.ps1` downloads into a new directory and refuses, deleting
the download, on any mismatch of archive hash, executable hash, version or signer. Checked on the workstation: the
genuine download verifies; a tampered pin fails closed. The tool was not run.

**Update (2026-12-01).** The fail-closed fetch is now verified in the applicable Windows environment on every push:
the Windows `prepare` job downloads Handle 5.0 through `Get-PinnedHandle.ps1` (archive SHA-256, executable SHA-256,
version, Microsoft signer) and then runs the script against a tampered copy of the pin, which must refuse with exit 1
and leave no files. Shakedown jobs fetch the verified tool for the P2 Windows lock view (`GATEB_HANDLE`). The tool is
never run except as that lock view. Status: FIXED (pin unchanged).

### GAS-GB-PREP-006 — MINOR — Windows real-kernel stall method not identified

**D4-39 update (2026-12-04, GB-IR-06):** the Windows Proof 2 (g) seam run was wrongly attributed to OD-R5; (g) on Windows is now recorded NOT RUN and the seam run is a diagnostic (`437d9ee`). Method proposal: [`PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md`](PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md) D-5.


**Status: OPEN (OD-R5 fallback authorized).** Proof 2 (b) on W16/W18 will be a labelled Java-seam test, with
the real-kernel claim INCONCLUSIVE or NOT RUN, unless a valid method is found first.

**Update (2026-11-27): classification unchanged (MINOR); distinction preserved.** No Windows real-kernel stall method
has been identified. The rule for the Proof 2 (b) runner, when written, is fixed now:
- the Windows run is labelled **"Java-seam block (OD-R5)"**; its result is reported only as a Java-seam observation;
- the real-kernel claim for W16/W18 is reported **NOT RUN** (no method) or **INCONCLUSIVE**, never PASS, and the
  Java-seam result is **never** credited to it or described as equivalent;
- Linux local storage has a candidate real-kernel stall that needs no new dependency: a device-mapper target over a
  loop device, suspended with `dmsetup suspend`, which blocks writes and `fsync` in the kernel. It is a candidate only;
  the runner must confirm the block in the kernel (for example the thread's `/proc/<pid>/stack` or `wchan`), or the run
  is INVALID (plan §5.7 (b) "Block not confirmed in the kernel").

**Update (2026-12-01).** OD-R5 retained. The filesystem-block seam used by Proof 2 is the application subject's
`block <POINT>` command at accepted fault points: a **Java seam**, labelled as such in every record and never credited
as a real-kernel or NAS stall. Proof 2 (b) is not yet implemented: on Windows it will run as the labelled Java-seam
test with the real-kernel claim reported NOT RUN or INCONCLUSIVE; on Linux the device-mapper candidate (a disposable
loop device with `dmsetup suspend` on the GitHub cell, never on the owner's workstation) must show the writer's thread
in uninterruptible kernel wait (`/proc/<pid>/task/<tid>/stat` state `D` and its `wchan`), else the run is INVALID.
Status: OPEN.

**Update (2026-12-03): Proof 2 (b) and (g) implemented.** Linux: a device-mapper linear device over a loop file is the
stall volume; `dmsetup suspend` froze it and the writer's thread was confirmed in uninterruptible kernel wait
(`/proc/<pid>/task/<tid>/stat` state D, wchan e.g. `percpu_rwsem_wait`) before W2's attempts (shakedown sd-20261203-10).
Windows: the labelled Java-seam test runs and the case is recorded INCONCLUSIVE (OD-R5); the real-kernel claim is never
credited. Proof 2 (g) on Windows uses the same labelled seam and is likewise INCONCLUSIVE: no local real-stall method was
identified there either (owner attention: OD-R5 names (b) only). Status: OPEN only for the absent Windows method.

### GAS-GB-PREP-007 — MAJOR — Prototype limits that a proof run must respect or close first

**D4-39 update (2026-12-04, GB-IR-05):** limitation 2 now has an executable schedule, F-O "cross-operation repair" (`623bc30`). Each of the six limitations is reassessed in [`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md) §9. Still OPEN.


| | |
|---|---|
| Found | 2026-11-27, building the Spring-dependent prototype |
| Status | **OPEN** (preparation; blocks only the runs named below) |

1. **Quarantine settlement prefix incomplete.** `QuarantineMoves.settle` takes the O prefix of the Q operation only.
   Contract §5.4.2 requires the complete set, including every claimant operation whose claim `releaseTargetsAt`
   touches. Until that is built, F-O and Proof 2 settlement schedules must contain no other claimant at the source
   path, and any result is limited to that case.
2. **Cross-operation settlement by a repair** (`quarantineSuperseded`) is not wired to the other operation's interval;
   contract: "A repair's own token alone never authorizes another Q operation's settlement". Not on the bounded F-O
   path list; must not be exercised as evidence.
3. **Receiver STAGED hand-off.** The receiver enqueues the ingest job before its T-4 release, so a worker may first be
   refused ("interval active in this JVM", or E-1 not established for a live receiver) and retry. Safe (refusal), but
   it can delay promotion in a run; runners must not treat that delay as a failure.
4. **T-2 relies on the connection pool closing a broken connection.** Spring/Hikari give the writer no handle to close
   its own attempted connection explicitly; a connection-level error evicts it. Proof 2 (k) tests exactly the
   "own backend still present" outcome.
5. **F-R runner** uses the scratch test role (renewal throughput does not depend on the role's privileges) and blocked
   upload bodies; both are disclosed in its evidence.
6. **ServiceFreeze unfreeze on Windows** restores a fixed restart policy rather than the recorded pre-freeze one; the
   run records both states for comparison.

**Update (2026-12-01, D4-38 continuation): per-limitation dispositions.** The item stays **OPEN** while any material
contract departure or unverified obligation remains.

| # | Limitation | Disposition |
|---|---|---|
| 1 | Quarantine settlement prefix incomplete | **CORRECTED in the prototype** (`8744bba`). `SettlementOwnership` determines the complete set (the Q operation and every claimant whose claim `releaseTargetsAt` touches, including final ones), holds or acquires every member's interval before any physical effect, takes the complete prefix in PostgreSQL UUID order as the settlement EDT's first statements, re-reads the claimant set without locking and rolls back on a late discovery (bounded rediscovery, then refusal), and restricts the claim release to the prefix. The move's intent is an EDT under the Q operation's prefix. **Not yet exercised** by a runner (F-O and the settlement schedules of Proof 2 are not implemented). |
| 2 | Cross-operation settlement by a repair | **CORRECTED in the prototype** (`8744bba`): a caller holding another operation's interval (repair retirement, destruction) never settles on that token; the Q operation's own interval is acquired or reclaimed first, or the settlement refuses. Bounded proof coverage is not claimed: no runner exercises it yet, and `DestructionProcessor` and repair paths are otherwise outside the prototype's wired path list. |
| 3 | Receiver STAGED hand-off | **VERIFIED by source, not yet by a run.** The receiver commits STAGED and enqueues the ingest job inside its interval, then releases (T-4). A worker reaching the operation before the release is refused ("interval active in this JVM" or E-1 not established for the live receiver), takes no effect and retries; the receiver's release always follows (or C-1 leaves the interval open for recovery after a failure). Progress is therefore delayed only for the duration of the receiver's own last step, which is the contract's ownership rule, not a runner exemption. No runner treats such a refusal as success; Proof 2 (e) (not yet implemented) will observe it. |
| 4 | T-2 and database connection closure | **Proof obligation kept; Proof 2 (k) implemented.** The prototype never relies on pool eviction for backend absence: T-2 records the exact `(pid, backend_start)` inside the token transaction before its CAS and then checks that exact tuple's absence from a fresh connection, bounded. Proof 2 (k) holds the acquire statement at a server-side barrier while the writer's client times out, and requires "own token transaction outcome unknown; backend still present", no effect and no signal. |
| 5 | F-R workload and database role | **CORRECTED** (`5b493fd`): the measured renewal runs as the scratch world's runtime role (V-R candidate grants), readbacks and xid samples as the independent observer role; the harness superuser only builds the world. Blocked bodies are kept: they make the renewer the only writer of the measured rows, which the transaction-attribution rules need, and they do not change the plan's load (100 concurrent RECEIVING uploads, I = 5 s, ≥ 60 intervals, zero misses, D4-35). Disclosed in the run's evidence. Shakedown: OBSERVED-PASS on L18, W16 and W18. |
| 6 | Windows service restoration | **CORRECTED** (`8744bba`): `ServiceFreeze` records each service's configuration durably before any change (Windows start type and delayed flag, failure reset period, actions with delays, non-crash flag; systemd enablement state), reuses an unrestored snapshot after a crash, restores exactly the recorded values, reads them back and fails visibly on any difference; it refuses before any change when a configuration cannot be recorded exactly (a failure command line or reboot message). Self-checked with a fake service manager; not yet exercised against real services (Proof 1 is not implemented). |

**Update (2026-12-03, D4-38 continuation, second part): execution-based validation through shakedowns (non-evidentiary).**
The item stays **OPEN**: limitation 2 is still not exercised, limitation 6 is exact only where systemd can mask the unit, and nothing
below is Gate B evidence (the formal runs under AU-9 decide).

| # | Limitation | Execution status (shakedowns sd-20261203-08 to -12; `RUNS.md`) |
|---|---|---|
| 1 | Quarantine settlement prefix | **Exercised; no contrary observation.** F-O paths on all four cells (sd-11): the settlement EDTs take the complete prefix first in UUID order, with no ordering violation and no unclassified write; F-O late (sd-10, sd-11, all cells): a claimant appearing after discovery made the settlement EDT roll back with only its prefix and the unlocked re-read, and the rediscovered settlement committed with the claimant in its prefix and released its claim; Proof 2 (d5): a dead former owner's settlement EDT held before its O check rolled back after the reclaim, leaving the quarantine record unchanged. |
| 2 | Cross-operation settlement by a repair | **Not exercised.** No runner drives a repair retirement or destruction that settles another operation's quarantine move (those paths are outside the bounded F-O list). Proof obligation kept; disclosed as incomplete coverage. |
| 3 | Receiver STAGED hand-off | **Observed.** Operations staged by one JVM and promoted by another after the receiver's release, or reclaimed after its death, progressed in Proof 2 (a), (c), (j), (o), (q) and F-O paths on all cells; Proof 2 (e) e3: an actively renewing slow upload held past the receiving timeout stayed RECEIVING through a recovery pass and then reached STAGED (Linux, sd-11). No refusal stayed stuck. |
| 4 | T-2 and connection closure | **Exercised.** Proof 2 (k) on all cells (own backend still present: report, no effect, no signal); Proof 2 (d) d2 (unknown acquire COMMIT held at a COMMIT barrier: both outcomes, committed and backend ended, then progress without a reclaim). |
| 5 | F-R role and workload | Unchanged since the first part (observed PASS on L18, W16, W18); not re-run in this part. |
| 6 | Exact restoration of the recorded service configuration | **Linux: exercised on a real systemd service** (Proof 1 (g), sd-11, L16 and L18): with the unit in a vendor directory, M-2 froze it, entry completed, X-3 (d) restored exactly the recorded `UnitFileState` and `Restart` (verified by read-back) and the service started again. With the accepted installer's `/etc/systemd/system` layout M-2 cannot mask the unit (GAS-GB-PREP-011 1). **Windows: exercised on a real WinSW service** (sd-13 and sd-14, W16 and W18): M-2 froze it, entry completed, X-3 (d) restored exactly the recorded start type, failure reset period, actions and flag (verified by read-back), and the service started again. |

### GAS-GB-PREP-008 — MAJOR — Owner decision: prototype mechanics are unexercised against PostgreSQL before AU-9

| | |
|---|---|
| Found | 2026-11-27 |
| Status | **OPEN — owner decision** |

**Cause.** Compilation, self-checks on synthetic input, the migration-wiring check and the regular suite with the
prototype inactive do **not** exercise the token protocol, the O prefix, the fence or the maintenance tool against a
real database or real processes. Doing so on any environment is, in substance, executing the F-T, F-O, Proof 1 or
Proof 2 hypotheses, which AU-9 does not yet authorize. The prototype paths have therefore never run.

**Effect.** The first AU-9 runs will also be the first shakedown of the harness. Plan §4.6 allows a harness defect to
be fixed and the run repeated as a new recorded run, so this is not a safety issue, but it can produce INVALID runs
and repeated cycles under AU-9.

**Options for the owner.** (a) Proceed to AU-9 as planned and accept shakedown INVALID runs, each disclosed. (b)
Authorize, separately and before AU-9, **non-evidentiary shakedown runs** on the disposable GitHub cells only, whose
outputs are labelled "harness shakedown — not Gate B evidence", are never credited, and are kept separate from
`test-evidence/gate-b/`. The builder recommends (b): it keeps the evidentiary runs clean.

**Update (2026-12-01): DECIDED — Option B approved (D4-38 part A).** Implemented as a separate, fail-closed shakedown
authorization (`gateb/AU-9-GUARD.md`, "D4-38 shakedown authorization"): a committed request record plus a variable
that only the workflow's shakedown job sets, and only when the pushed head commit itself changes the record; it cannot
satisfy the AU-9 guard; shakedown records go to `test-evidence/gate-b-shakedown/`, labelled, with `OBSERVED-…`
results only. Runs, observations and corrections: `test-evidence/gate-b-shakedown/RUNS.md`. Status: CLOSED (decided
and implemented); shakedown findings are tracked in GAS-GB-PREP-009.

### GAS-GB-PREP-009 — MAJOR — Findings from D4-38 harness shakedowns

**D4-39 update (2026-12-04, GB-IR-01, GB-IR-08):** OS-derived identity candidate (`e12e80e`, `3cf73ae`); the adverse baseline observations reproduce unchanged in sd-20261204-15. The omitted sd-11 Linux (f) failure is recorded in the RUNS.md addendum. Owner decision D-1. Still OPEN.


| | |
|---|---|
| Found | 2026-12-01, shakedown sd-20261201-01 (non-evidentiary; not Gate B evidence) |
| Status | **OPEN** (each finding below has its own disposition) |

1. **V-R 4 candidate grant (substantive, candidate).** The administrative role could not see `backend_start` and
   `state` of a backend of a role it is not a member of (all cells that ran). Plan §5.4 had left this "to be
   established". **Corrected:** `pg_read_all_stats` added to `gateb_roles_candidate.sql` (read-only statistics; no
   signalling). Re-verification pending (sd-20261201-03). V-R 5 keeps measuring the termination reach.
2. **V-R N probe (harness defect).** The same-role signalling probe cancelled its own statement. Fixed.
3. **F-T matrix state (harness defect).** F-T was reported NOT RUN. Fixed.
4. **Workflow (harness defect).** The PREP-005 check's expected refusal propagated exit status 1, skipping
   sd-20261201-02. Fixed.
5. **Infrastructure.** L16's harness build failed once in sd-20261201-01 while it passed elsewhere; the workflow now
   publishes failing steps' error lines as annotations.

6. **P1 point 5 on Linux: clock step (substantive observation; owner attention).** Shakedown sd-20261201-03, cells
   L16 and L18 (Ubuntu 24.04): a live subject process was observed SAME before a +90 s wall-clock step; a **fresh JVM**
   after the step derived its `ProcessHandle` start instant **exactly 90 s later** and classified it **DIFFERENT**;
   after stepping back it was SAME again. Under AU-9 this is plan §5.1's FAIL criterion ("any live recorded process
   classified absent or different"): E-1 would then authorize an unsafe reclaim of a live writer's interval after a
   clock step. **Mechanism (consistent with the data; not yet confirmed from JDK source in this session):** on Linux,
   Java derives the start instant from the process's start time in clock ticks since boot plus a boot time that is
   itself derived from the current wall clock, so a step moves the derived instant for any JVM that reads the boot
   time after the step. **Not a harness defect, and not corrected:** plan §8.6 forbids an ad hoc replacement
   mechanism; candidate directions (a clock-independent identity such as start ticks plus the kernel boot ID, or
   refusing E-1 after a detected step) change the contract's E-1 representation and need an owner decision after the
   formal P1 run. Windows: see the W16/W18 records (FILETIME creation time is not derived from the current clock).
   The shakedown is non-evidentiary; P1 under AU-9 decides.

7. **P1 points 1-3 on Windows: cross-virtual-account ABSENT (substantive observation; owner attention).**
   Shakedown sd-20261201-03, cell W18 (Windows Server 2025): an observer running as `NT SERVICE\GasGatebP1Web…`
   classified a **live** subject running as `NT SERVICE\GasGatebP1Worker…` (alive by an independent OS enumeration
   before and after the observation) as **ABSENT**: `ProcessHandle.of(pid)` returned empty, so an access denial was
   conflated with "no such process" (plan §5.1 test point 3); the reverse pair likewise; the administrator observing
   the same process got SAME. Under AU-9 this is P1's FAIL criterion and would let E-1 authorize an unsafe reclaim
   between the Web and Worker services. P1 point 5's Windows "ABSENT" samples are the same effect (its observer pair
   is Web observing Worker), not a clock effect. **Not corrected** (plan §8.6): candidate directions (an OS query that
   distinguishes access denial from absence, as the harness oracle does, or running both producers under one
   account) change the E-1 mechanism or the accepted service-account arrangement and need an owner decision after the
   formal P1 run. The runner had labelled the case INVALID because WinSW exit confirmation failed; that labelling was
   a harness defect (a live misclassification does not depend on exit confirmation) and is fixed.
8. **Harness defects found in sd-20261201-03, fixed:** WinSW exit confirmation (now the SCM's STOPPED state and exit
   code plus OS enumeration); P2 point 6 measured launch time instead of each holder's lock wait; runner aborts hid
   their cause (now recorded in the case basis, and each case is guarded).

9. **Prototype liveness defect, corrected (sd-20261202-04, Proof 2 (j)).** With a surviving former backend holding O
   (held at a server-side barrier after W1's death), W2's **T-1 acquire CAS waited without bound** on the row lock,
   so the worker never reached the reclaim and its 55P03 refusal (the run's call timed out after 2 minutes). Safety was
   unaffected (W2 waited; nothing was written), but liveness was not as the contract describes ("waits, or hits
   `lock_timeout` and retries, reporting busy", §5.4 residual). **Corrected** in `EffectOwnerTokens.acquire`: a
   transaction-local `lock_timeout` (2 s, as T-6) bounds the row wait; 55P03 rolls the attempt back and is reported as
   not acquired (a known outcome, never T-2); the caller then reads the token and proceeds to T-6 or refuses.
10. **Harness defects found in sd-20261202-04, fixed:** the shared work directory was sticky (1777), so subjects under
    the service account could not consume the harness's command files (P2 4, 5, 8 and the normal-exit part of 3);
    Proof 1 (m) called X-3 unfreeze after a refusal that preceded M-2; P1 6 failed on killing an already ended
    reusing process. The F-O analyzer now distinguishes a re-assertion of an operation already in the leading prefix
    (no new lock) from a new operation locked after other statements (a violation); the four sd-04 F-O findings are
    re-judged on the next run, not dismissed.

Shakedown results are never credited toward Gate B. Further runs are appended to
`test-evidence/gate-b-shakedown/RUNS.md`.

**Update (2026-12-03, D4-38 continuation): preservation and further findings.**

*Items 6 and 7 preserved as substantive observations (owner direction 2026-12-03: not corrected, not reclassified,
not treated as authorization to reclaim; adverse scenarios only on disposable cells).*
- **Environments.** GitHub-hosted cells: L16/L18 = Ubuntu 24.04 runner with PostgreSQL 16/18; W16/W18 = Windows
  Server 2025 runner with PostgreSQL 16/18; Temurin JDK 21 (`actions/setup-java`, `java-version: "21"`). Exact image,
  PostgreSQL and JDK patch versions are recorded in each run's raw artifact (settings and environment events), which
  needs the owner's GitHub sign-in to download (`test-evidence/gate-b-shakedown/ARTIFACTS.md`).
- **Source identities.** First observed in sd-20261201-03 (run 46797799951, commit `ccb0511`); unchanged in every later
  run that included P1, latest sd-20261203-10 (run 47056132940, commit `229b7d4`). Classifier:
  `gateb/src/gateb/identity/ProcessIdentityClassifier.java` with `StartInstants.canonical`; runner
  `gateb/harness/gateb/run/P1Runner.java` points 1-3 and 5.
- **Reproduction, item 6 (Linux clock step).** Launch a subject JVM; from a fresh JVM read
  `ProcessHandle.of(pid).info().startInstant()` (SAME); `sudo date -s "+90 seconds"`; read again from a **new** JVM
  (start instant 90 s later: DIFFERENT); `sudo date -s "-90 seconds"` (SAME again). P1Runner point 5 does exactly this.
- **Reproduction, item 7 (Windows cross virtual account).** Install two WinSW services under `NT SERVICE\<Web>` and
  `NT SERVICE\<Worker>` running subject JVMs; from the Web subject call `ProcessHandle.of(<Worker pid>)`: empty (ABSENT)
  although the Worker lives (confirmed by the administrator's enumeration); the reverse pair likewise. P1Runner points
  1-3 do this. sd-20261203-10 W18 also shows point 5's samples ABSENT for the same reason ("no-handle").
- **Isolation.** Proof 2 (f) (E-1 inside the token flow across accounts) is the only other case that exercises these
  classifications; it runs on the disposable cells only and records a reclaim while the owner lives as a FAIL. No other
  shakedown scenario depends on a cross-account or post-clock-step classification.

11. **P2 points 3 and 4 on Windows (harness defect, fixed).** Normal and shutdown-hook exits of WinSW-launched subjects
    were not confirmed because the SCM keeps the wrapper RUNNING after its child exits normally. Exit is now also
    confirmed by the wrapper's child list (CIM `ParentProcessId`) as parent-side evidence plus OS enumeration, with
    diagnostics recorded on any unconfirmed exit. sd-20261203-10: P2 3 and 4 observed PASS on W16 and W18.
12. **P1 point 6 on Windows (incomplete harness, not a platform limitation).** The harness kept the dead subject's
    `Process` object (an open OS handle), and Windows never reuses a PID while a handle to the exited process is open;
    the cycling loop also orphaned `ping` children. Corrected: the handle is released after confirmed exit and the
    cycle spawns short-lived processes only. sd-20261203-10: real reuse achieved on W16 and W18 (and Linux); the dead
    record was classified DIFFERENT.
13. **Harness defects found in sd-20261203-08 to -10, fixed:** see `RUNS.md` classifications (COMMIT barrier on the
    receipt table; command delivery; fixtures' search path and BLOCKED reason; writer key precedence; census revoke
    scope; quarantine table name; application-subject command protocol; stall-volume hashes; held-body completion;
    legacy output parsing; analyzer re-assertion within the prefix).

### GAS-GB-PREP-010 — MAJOR — Flyway history row commits separately from its migration (E-5, SEED atomicity)

**D4-39 update (2026-12-04, GB-IR-02):** cause traced to Flyway 12.4.0 connection handling; single-connection candidate (`0dd68fc`). Owner decision D-2. Still OPEN.


| | |
|---|---|
| Found | 2026-12-03, shakedown sd-20261203-08 (non-evidentiary; not Gate B evidence); confirmed in sd-20261203-09 |
| Status | **OPEN — substantive observation; owner decision** (not corrected) |

**Observation.** Proof 1 (e), (h) and (o) hold a migration's commit with a COMMIT-time barrier (a deferred constraint
trigger on `flyway_schema_history`) and decide the unknown outcome after the attempting backend is gone. With the
accepted Flyway configuration (Flyway 12.4.0; PostgreSQL support's `useSingleConnection()` returns
`!isTransactionalLock()`, and the transactional lock defaults on, so the migration runs on a separate connection from
the schema-history table):
- the V9002 control migration's `installation_state` row and SEED receipt were **already committed and visible** while
  its history row's commit was still held; terminating the held backend left them committed **without** a history
  row, so the §7.4 SEED classification refused (all-or-none not met);
- in Proof 1 (e), V9005's table existed while its history row was absent, so the history said "not committed" and the
  rerun failed ("relation already exists").
Same on all four cells (L16, L18, W16, W18). Run identifiers and full text: `test-evidence/gate-b-shakedown/RUNS.md`.

**Bearing.** Contract §7.1 E-5 ("native Flyway evidence is authoritative for migration steps"), §7.4 (Flyway branch)
and §9.2 / §7.5 B-3 (SEED atomic with the control migration's history row) assume the history row is in the
migration's own transaction. The observation shows a window in which a step is committed without its history row.
The classification never decided while the attempting backend lived (UNDECIDED in every branch), and the SEED rule
refused rather than guessed; the unsafe element is the E-5 premise itself (a NOT COMMITTED reading of a committed step).

**Reproduction.** On a scratch database: arm `gateb_harness.commit_armed('flyway_schema_history', '<version>')`,
hold the barrier, run the maintenance tool's migrate, wait for the backend at the barrier, read the migration's effect
from a fresh connection (visible), terminate the backend, then classify (`Proof1Recovery.migrationStep`, `seedInDoubt`).

**Not corrected** (plan §8.6). Candidate directions for the owner (each changes accepted configuration or the
contract's evidence rule): Flyway's non-transactional lock mode (single connection), or E-5 reading migration effects
as well as history. Proof 1 (e) and the SEED branches record OBSERVED-FAIL with this explanation until decided.

### GAS-GB-PREP-011 — MAJOR — Maintenance-tool and token prototype observations from Proof 1 (g) and Proof 2 (p)

**D4-39 update (2026-12-04):** item 1 (GB-IR-03): two exclusion candidates (`3234316`), owner decision D-3, OPEN. Item 3 (GB-IR-04): CORRECTED in `EffectOwnerTokens` through `pg_stat_get_backend_*` (`4e8a6a0`) — pending independent verification.


| | |
|---|---|
| Found | 2026-12-03, shakedown sd-20261203-10 (non-evidentiary; not Gate B evidence) |
| Status | **OPEN** (items 1 and 3 need an owner decision; item 2 corrected in the harness and prototype wait) |

1. **M-2 cannot mask the accepted Linux units (substantive; owner decision).** The accepted installer
   (`deploy/linux/install.sh`) writes `genealogy-archive-{web,worker}.service` into `/etc/systemd/system`. `systemctl
   mask` refuses such a unit ("File … already exists"), so the prototype's M-2 freeze ("disable and mask", contract
   §6.4; persistent across reboots, C-08) fails before entry. Proof 1 (g) on L16/L18 recorded the refusal of the freeze
   (no unsafe effect); the negative control still refused at M-4. The supported path is also exercised with the unit in
   a vendor directory (`/usr/local/lib/systemd/system`), which systemd can mask. Directions (each an owner decision):
   install units in a vendor unit directory, or freeze by a persistent drop-in rather than a mask. Not corrected.
2. **Windows: a frozen service reports STOPPED while its producer process still holds the fence.** M-4 refused (the
   fence did its job: safe). The prototype's freeze does not wait for the service's processes to end; Proof 1 (g)'s
   supported path now waits (bounded) for the recorded producer process to end and enters again, recording both
   attempts. Corrected in the prototype: the Windows freeze waits (bounded) for the SCM's STOPPED state (sd-11). The
   sd-10/sd-11 failure itself was mainly a harness defect (the negative control killed the WinSW wrapper, orphaning
   the producer). sd-13/sd-14: the supported path completes on W16 and W18.
3. **Token transactions read the own backend's `pg_stat_activity` row (substantive; owner attention).** T-2 records
   the backend's `(pid, backend_start)` with `SELECT … backend_start FROM pg_stat_activity WHERE pid =
   pg_backend_pid()`. With `pg_stat_activity` unreadable by the runtime role (Proof 2 (p)), no token transaction ran, so
   after the writer's confirmed exit the reclaim never completed. Safety held (nothing was written), but the contract's
   (p) expectation is "no effect on reclaim authority, because the census is not an input". The own-row read is an
   input of T-2's own-backend record. Directions: the backend-start function (`pg_stat_get_backend_start`) or another
   source of the own backend's start; an owner decision whether the own-row read counts as "the census". Not corrected.

## D4-40 final preparation (feasibility branch only; builder findings, 2026-12-07)

Builder-reported. Each correction is on `phase-4-gate-b-feasibility` only and pending independent verification. The
independent review's own findings (GB-IR-01…10, PREP-001…011) are answered in the D4-40 final preparation report, not
restated here.

### GAS-P4-009 — MINOR — Windows broad-access check never recognised the Everyone group (accepted Phase 2 code)

| | |
|---|---|
| Found | 2026-12-07, FP-10 test development (local Windows run) |
| Cause | Java reports well-known groups without a domain as `\Everyone`; `SafeFiles.broadAccessProblems` compared exact lower-case names (`everyone`), so an Everyone grant on the staging directory was accepted. Users/Authenticated Users (`BUILTIN\`, `NT AUTHORITY\` names) were matched. |
| Fix | `SafeFiles.isBroadPrincipal` normalises the leading separator and also matches the SID strings Java returns for unresolvable accounts; used by the staging and new protected-parent checks. Test `aStagingDirectoryReadableByEveryoneIsRefusedOnWindows`. Commit `e9b40b8`. |
| Status | **CORRECTED** (feasibility branch, separately identifiable with GAS-P4-008; transfer needs owner authorization). |

### GAS-P4-010 — MAJOR — Gate B dispatcher applied no plan §7 dependency stops

| | |
|---|---|
| Found | 2026-12-07, FP-11 pre-execution validation |
| Cause | `Dispatcher.dispatch` ran every item in scope regardless of prerequisite outcomes on the cell; the plan requires a FAIL in a prerequisite to stop every dependent case (NOT RUN with the reason). Earlier shakedowns therefore could not demonstrate prerequisite routing (no formal run was affected: none was executed). |
| Fix | Prerequisite map per plan §7; FAIL or INVALID (diagnostics excluded) stops the dependent item's implemented cases with the failed prerequisite named; otherwise a "prerequisites" record states each status. Commit `20600fc`. |
| Status | **CORRECTED** (feasibility branch; pending hosted observation of an actual stop and independent verification). |

### GAS-P4-011 — MINOR — Matrix did not register several required cases

| | |
|---|---|
| Found | 2026-12-07, FP-11 pre-execution validation |
| Cause | The dispatcher reports INVALID only for matrix-registered cases a runner fails to record; the new adopted P1 points, Proof 1 connection-loss and installer cases and Proof 2 "(p) backend identity" were not registered, so a silent omission would not have been reported. P1 descriptions still named `ProcessHandle`. |
| Fix | Registered; descriptions updated. Commit `20600fc`. |
| Status | **CORRECTED** (feasibility branch). |

### GAS-P4-012 — MINOR — gateb/vm/README.md Step 7 Windows command corrupted

| | |
|---|---|
| Found | 2026-12-07, FP-12 review |
| Cause | Escape sequences (`\t`, `\v`) had replaced parts of `gateb\target\classes` and `C:\gas-evidence\vh-records.txt` in the Windows V-H recording command. |
| Fix | Repaired. Commit `8acc4bf`. |
| Status | **CORRECTED**. |

### GAS-P4-013 — MINOR — FP-02 harness regression: subject start-up identity read delayed fence roles (Windows)

| | |
|---|---|
| Found | 2026-12-07, sd-20261207-26 W18 (P2 6 FAIL; the dispatcher's dependency stop then held Proof 1 NOT RUN) |
| Cause | FP-02 made every `gateb.subject.Subject` record its OS-native identity at start-up, before its role action. On Windows the first read starts the OS PowerShell helper (~5 s), which pushed a fence holder's start-to-lock time to 5977 ms, above P2 6's 5 s serialisation criterion, without any fence serialisation. |
| Fix | Only the `idle` role (whose identity P1 and the VM recorder read) reports OSID; the P2 criterion is unchanged. Commit `b1ba249`. sd-27 P2 1–9 PASS on all four cells. |
| Status | **CORRECTED** (feasibility branch). |

### GAS-P4-014 — MINOR — D4-40 report omitted a failed guarded run at the documentation head

| | |
|---|---|
| Found | 2026-12-09, D4-41 start-up verification |
| Cause | The push of documentation head `cf0c4fb` (2026-12-07) triggered guarded run 47835579192, whose AU-6 legacy job 146685494648 failed with Maven Central HTTP 429 after the bounded retries (dependency resolution; infrastructure). The D4-40 report and terminal summary named only the earlier successful runs at `8eff11f`. |
| Fix | Disclosed in the D4-41 report (correction of the D4-40 record). No code change; no rerun (no executable change after `8eff11f`). |
| Status | **CORRECTED (disclosure)**. |

### GAS-P4-015 — MINOR — CP-04 first Windows CI run: machine-relative SDDL alias LA uninterpretable

| | |
|---|---|
| Found | 2026-12-09, CI 48272803472 (W16/W18 StagingAreaTest: 4 failures, 7 errors) |
| Cause | `icacls /save` writes the built-in local Administrator as the machine-relative alias `LA`; the runner's account is that Administrator. The trusted-chain rule correctly failed closed ("uninterpretable trustee 'LA'") because it could not expand a machine-relative alias. |
| Fix | `LA`/`LG` are resolved from the machine SID only when the process runs as a local account (NTSystem domain = COMPUTERNAME); otherwise they stay uninterpretable. Commit `1eb519c`; +1 test. |
| Status | **CORRECTED** (CI 48278043071 and later: StagingAreaTest 19/19 on W16/W18). |

### GAS-P4-016 — MINOR — CP-06 guard package briefly depended on gateb.identity

| | |
|---|---|
| Found | 2026-12-09, guarded run 48277076728 (shakedown-guard and AU-9-guard jobs did not compile) |
| Cause | The workflow compiles `gateb/src/gateb/guard` alone (and the AU-9 job only `Au9Guard` + `Au9GuardMain`); the new persistent guard imported `gateb.identity`. Build failure only; no guard accepted anything. |
| Fix | Request builder and CLIs moved to `gateb.identity`; `Au9Guard` carries its own persistent constants (self-checked). Commit `a9870d1`; guarded run 48278043071… success. |
| Status | **CORRECTED**. |

### GAS-P4-017 — MAJOR (owner decision) — hard worst-case VM admission: no Windows checkpoint fits the 140 GB budget

| | |
|---|---|
| Found | 2026-12-09, D4-41 CP-06 (converting projected-growth warnings into hard admission) |
| Cause | Counting every disk at its maximum and a checkpoint at the full virtual size of the disks it differences: Windows base 6 + 80 + 2 GB evidence = 88 GB; one checkpoint +82 GB = 170 GB > 140 GB. Both guests fully grown together (with ISOs) also exceed 140 GB. |
| Fix | Admission stays hard; provisioning is sequential (one guest at a time). The Windows checkpoint conflict needs an owner decision (smaller Windows disk, export instead of checkpoint, or no Windows checkpoint). |
| Status | **OPEN — OWNER DECISION**. |

### GAS-P4-018 — MAJOR (blocking CP-04 closure; owner decision) — trusted-chain rule refuses the accepted Windows service test's placement and the harness's shared staging

| | |
|---|---|
| Found | 2026-12-09, CI 48278043071 (`a9870d1`): unit 459 and integration 411 tests PASS on W16 and W18; the WINDOWS SERVICE TEST failed: "the staging directory is writable or replaceable by other users (D:\: owner NT AUTHORITY\NETWORK SERVICE is not a trusted principal)". Linux cells (incl. SYSTEMD SERVICE TEST with the new installer) PASS. |
| Cause | Not a defect of the rule: the accepted CI service test installs with `-DataDir $env:RUNNER_TEMP\…` on the runner's `D:` data volume, whose root is owned by NETWORK SERVICE (S-1-5-20, shared by many services; as owner it can rewrite `D:\`'s DACL and replace the chain). The product default `%ProgramData%\GenealogyArchive` is a different, supported placement. Likewise the Gate B harness's shared work directory `C:\gateb-work-*` deliberately grants Users and SERVICE Modify for its cross-account schedules, so harness staging on Windows is refused. |
| Options (owner) | (a) Run the CI service test at the supported default placement (`%ProgramData%`) — a change to accepted CI test infrastructure (placement only; assertions unchanged); (b) a narrowly configured per-installation trusted SID (e.g. a recorded volume-root owner) — a model extension; (c) keep the rule and declare such placements unsupported. Trusting NETWORK SERVICE generally is not proposed. The harness needs a protected staging chain whose writers are only the supported SIDs (redesign of its shared staging for cross-account cases). |
| Status | **OPEN — OWNER DECISION** (stop condition "Windows staging protection cannot be established within the supported trusted-account model" reached for these placements; not resolved by weakening the rule). |

### GAS-P4-019 — MAJOR — sd-20261209-28 findings: CP-03 verification over-restricted; installer resume preflight incomplete; three harness controls defective

| | |
|---|---|
| Found | 2026-12-09, sd-20261209-28 (run 48284167441 attempt 2, `6266f65`) |
| Cause | (1) CP-03 applied the exact-restorability state restriction to M-4 *verification* (`ServiceFreeze.notFrozen` via `capture`), so frozen producers in state `failed` or `activating` were reported "not restorable" instead of frozen / not frozen — Proof 1 (a) and the (g) restart-policy negative control FAIL (L16/L18). (2) The resume preflight did not detect an administrator file placed at an old unit path the installer had already removed: resume wrote its own vendor file before refusing at verification (no administrator object was overwritten, but the refusal was not before mutation). (3) Harness: the "nothing changed" snapshot listed the new installer lock file; the contention control's lock holder could not open the lock (reset() removes the state directory); the Windows unsupported-executable-context control added `windir` beside the runner's differently-cased variable (Java's Windows ProcessBuilder map is case-sensitive), so the child kept the original value and read SAME. |
| Fix | (1) `notFrozen` reads the reported state (masked and inactive/failed = frozen; anything else not frozen); the snapshot restriction is unchanged; +5 self-checks. (2) Resume preflight refuses an object at a removed old path and re-checks runtime/precedence configuration before any mutation. (3) Lock file excluded from the snapshot; holder creates the state directory; case-insensitive environment replacement. Targeted re-verification requested (sd-20261209-29). |
| Status | **BUILDER-VERIFIED** (sd-20261209-29…31: Proof 1 (a), (g) and the 12 installer cases PASS; P1 7 PASS on W16/W18). |

### GAS-P4-020 — MAJOR — CP-03 pre-restore drift check refused a legitimately failed (stopped) producer

| | |
|---|---|
| Found | 2026-12-09, sd-20261209-30 (L16/L18 Proof 1 (g) FAIL; recorded after the sd-29 harness correction): "X-3 (d): the unit configuration changed during maintenance …: ActiveState 'failed' is not one the tool can restore exactly" |
| Cause | Same class as GAS-P4-019 (1): the drift check and post-restore read-back used the strict snapshot parser; a producer stopped by M-2 is legitimately `failed` while excluded. |
| Fix | `ServiceFreeze.observe` (reported state as it is) for the drift check and read-back; the snapshot stays strict; +1 self-check. Re-verified by sd-20261209-31. |
| Status | **BUILDER-VERIFIED** (sd-20261209-31: Proof 1 (g) PASS on all four cells). |

### D4-42 status updates (2026-12-09; independent D4-41 dispositions govern)

| Finding | Independent (D4-41) | Builder status after D4-42 |
|---|---|---|
| GAS-P4-019 | CLOSED | CLOSED (independent); unchanged |
| GAS-P4-020 | CLOSED | CLOSED (independent); unchanged |
| GAS-P4-018 | OPEN | ordinary-CI part BUILDER-VERIFIED: CI 48473934952 at `0a90c5e` — W16 and W18 WINDOWS SERVICE TEST PASSED (ProgramData placement), D: negative control refused on both; harness part OPEN (GAS-P4-021) — pending independent review |
| GAS-P4-008 | PARTIALLY CLOSED | FC-03 BUILDER-CORRECTED (single native descriptor per opened object, no cache, executable image chain, creation-boundary binding) — pending independent review |
| GAS-P4-017 | OPEN | OPEN — D4-42D checkpoint-free planning approved; FC-07 procedure not yet prepared in this cycle (see report) |

### GAS-P4-021 — MAJOR (blocking restoration of Windows upload-dependent hosted cases) — harness multi-account staging cannot be represented under the two-identity trusted model

| | |
|---|---|
| Found | 2026-12-09, D4-42 FC-04 analysis |
| Cause | The supported Windows model trusts only SYSTEM, Administrators, TrustedInstaller, the process's own SID and the two ADR-0010 virtual service accounts, whose SIDs derive from the exact service names `GenealogyArchiveWeb`/`GenealogyArchiveWorker`. The Gate B harness launches many concurrent subjects under distinct virtual-service names (`GasGatebP1Web`, `GasGbF2Web…`, `GasGatebFenceWorker`, …) and shares a work directory granting Users/SERVICE Modify. A subject's staging chain therefore always contains another subject's untrusted grant, and only one service can carry each ADR-0010 name at a time. |
| Consequence | P1/P2/F-T/Proof 1 cases without staging are unaffected; Windows F-O, staging-dependent Proof 2, §12.1 and F-R cannot be credited until the harness maps each schedule's web/worker roles onto the two ADR-0010 identities (sequential service registration) with an installer-shaped protected staging root. Not broadened by trust expansion (D4-42B). |
| Status | **BUILDER-VERIFIED (D4-42 continuation, 2026-12-10)**: the harness was restructured onto the exact ADR-0010 identities with OS-confirmed sequential registration and protected ProgramData placement (`d1926ea`, `0dcf7e8`, `9c97cdc`, `50041fd`; inventory `PHASE-4-WP1-GATE-B-WINDOWS-SCHEDULE-IDENTITY-INVENTORY.md`). Every Windows schedule, including the new placement controls, PASS on W16 (sd-20261210-36) and W18 (sd-20261210-37, final code). Pending independent review. See GAS-P4-025…027 for the defects found on the way. |

## D4-42 continuation (2026-12-10; builder findings and status updates; independent dispositions govern)

The continuation of 2026-12-10 (Decision 1: FC-01…FC-08; Decision 2: GAS-P4-021 restructuring) is recorded in
`PHASE-4-DECISIONS.md` (supplement to D4-42A–J). The consolidated report is at
`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-42-Consolidated-Corrective-Work-Report.md`. Every status below is pending
independent review (D4-42J). Hosted observations are HARNESS SHAKEDOWN, NOT GATE B EVIDENCE.

### GAS-P4-022 — MAJOR — FC-03 interim native identity layout was wrong (BY_HANDLE_FILE_INFORMATION)

| | |
|---|---|
| Found | 2026-12-10, by the new FC-03 replacement control (interim FC-03 code `b07e196`) |
| Cause | `BY_HANDLE_FILE_INFORMATION` was declared with `long` FILETIMEs, so the sequential layout shifted every later field by 4 bytes. The reported "volume" was `nFileSizeHigh`, and the "index" lost `nFileIndexHigh` (volume serial and NTFS sequence number). |
| Consequence | A replacement that reused an MFT record could look like the same object. The descriptor decision could therefore have been attributed to the wrong object. |
| Fix | `2de5a41`: exact 52-byte layout (observed volume serial, index carries the sequence). SDDL with conditional ACEs is parsed to end of line and refused by the rule. REAL controls: a conditional allow ACE changes the native descriptor while the JDK projection is identical, and is refused; a replaced directory gets a new identity and is decided on its own descriptor. |
| Status | **BUILDER-VERIFIED**: WindowsNativeDescriptorControlTest on the ordinary CI Windows cells (CI 48602771339 at `50041fd`, W16/W18: 883 tests, 0 failures, 0 skipped). Cross-reference: GAS-P4-008 (FC-03). |

### GAS-P4-023 — MINOR — FC-01 platform portability defects found by hosted Linux runs

| | |
|---|---|
| Found | 2026-12-10: sd-20261210-32 (run 48491820255, Prepare/ubuntu-24.04); ordinary CI 48491820314 and 48495737960 (ubuntu-24.04 PG16/PG18) |
| Cause | (1) On Linux the syntactic Windows candidate parses as a relative path, and its null root reached `Files.isDirectory(null)` (NullPointerException in the self-check). (2) The helper's PATH/PSModulePath were derived from `java.nio.file.Path`, whose separator is the running platform's. (3) The new real-Windows tests were `@EnabledOnOs(WINDOWS)`, i.e. reported as 7 skips on Linux, which the CI summary rejects. |
| Consequence | Linux prepare and Linux ordinary CI failed. There was no safety consequence: Windows behaviour is unchanged, and the defect failed closed or failed the build. |
| Fix | `e0e6784` (harness) and `d769eaf` (product): refuse a non-absolute candidate; build the environment text from the admitted root. `cb3dc2d`: such tests are tagged `windows-host` and excluded on non-Windows hosts by an OS-activated Surefire profile. They are not skipped, and they run on every Windows cell. No test was weakened. |
| Status | **BUILDER-VERIFIED**: (1) and (2) by sd-20261210-33 Prepare/ubuntu (success); (3) by ordinary CI 48588794884 and 48602771339 (Linux 876 tests, Windows 883 tests per cell, 0 skipped). |

### GAS-P4-024 — MINOR — FC-02 execution binding re-resolved the admitted versions after admission

| | |
|---|---|
| Found | 2026-12-10, sd-20261210-33 (run 48494695805): Proof 1 (e) admission probe FAIL on L16, L18 and W16 |
| Cause | The binding compared the executing versions with versions obtained by re-resolving the *admitted* configuration. That re-scanned the filesystem and counted V9010, which the control adds after admission. |
| Consequence | The replacement-and-addition control was refused instead of executing the admitted bytes, so the binding was over-strict and failed closed. Safety was not affected: the alternate-provider control refused correctly, and both connection-loss variants passed on L16/L18/W16. |
| Fix | `09132db`: each snapshot entry carries the version admission resolved, and the binding compares with `AuthenticatedResources.versions()`. Nothing is re-resolved after admission. |
| Status | **BUILDER-VERIFIED** (sd-20261210-35, run 48502535496: L18, W16 and W18 — the replacement-and-addition control executed exactly the admitted bytes ("executed 1"), the alternate provider was refused, and both connection-loss variants passed; L16 had no observation (Maven Central HTTP 429)). |

### GAS-P4-025 — MINOR — sd-20261210-33 W16 harness defects (ADR-0010 lifecycle restructuring)

| | |
|---|---|
| Found | 2026-12-10, sd-20261210-33 W16 |
| Cause | (1) P1 7: the look-alike executable-root control read REFUSE with the correct reason ("…owned by runneradmin, not NT SERVICE\TrustedInstaller"), but the assertion tested the underscore-encoded detail. (2) P1 5 INVALID: an observer whose exit had just been confirmed was still observable while its WinSW wrapper held the process object, so the next registration of `GenealogyArchiveWeb` refused reuse. |
| Consequence | The W16 P1 dependency stop held Proof 2 (including the ADR-0010 placement controls), F-O, §12.1 and F-R NOT RUN on W16. The mechanisms were correct: the refusal was correct, and reuse was refused rather than assumed. |
| Fix | `0dcf7e8`: (1) the assertion normalises underscores; (2) `register()` waits, bounded by 60 s, for the OS to confirm the prior subject gone before refusing. The rule is unchanged. |
| Status | **BUILDER-VERIFIED** (sd-20261210-35: P1 5 and P1 7 PASS on W16 and W18; Windows Proof 2, F-O, §12.1 and F-R then ran and passed under the ADR-0010 identities, except the placement controls, GAS-P4-026). |

### GAS-P4-026 — MINOR (installer implication: owner decision) — installer-shaped placement owned by the creating account is refused under the service identities

| | |
|---|---|
| Found | 2026-12-10, sd-20261210-35 W16/W18, Proof 2 "(f) ADR-0010 placement controls" (positive cases) |
| Cause | On the hosted runners the harness JVM's default owner is its own account (`runneradmin`, RID 500, SDDL alias `LA`). `icacls /restore` applies a DACL but not the `O:` part, and a parent created under `%ProgramData%` expands CREATOR OWNER to `LA`. A subject running as `NT SERVICE\GenealogyArchive*` cannot resolve the machine-relative alias, so the owner is "not established". `WindowsTrustedChain` refuses (correct, fail closed). Locally, the elevated owner defaults to Administrators, which hid this. |
| Consequence | The positive placement cases were refused on W16/W18. All negative controls refused as required. **Installer implication:** `deploy/windows/install-services.ps1` does not set an owner either. An installation performed by an account whose default owner is itself (the built-in Administrator, or a policy-configured default owner) would yield a chain the services refuse: ingestion unavailable, no safety loss. The accepted ordinary-CI service test passes on the same runners, so its path is not affected as observed. The installer is not changed in this cycle (scope); setting the owner to Administrators there is an **owner decision**. |
| Fix (harness) | The harness sets the owner of every directory it creates to Administrators (`icacls /setowner *S-1-5-32-544`), and gives a `GenealogyArchive` parent that it creates the protected installer-shaped descriptor. No trusted principal is added. Local placement controls: both positive cases ADMITTED; untrusted owner, broad grant, WRITE_DAC-only, junction and substitution REFUSED; cleanup leaves no parent. |
| Status | **BUILDER-VERIFIED** on W16 (sd-20261210-36, run 48588794848: placement controls PASS with both ADR-0010 identities live; F-O, F-R, both connection-loss variants PASS). Also verified on W18 (sd-20261210-37, run 48602771369 attempt 2, final code `50041fd`). The installer implication remains an owner decision. |

### GAS-P4-027 — MINOR — P1 observers' exit not enforced before their ADR-0010 name is reused

| | |
|---|---|
| Found | 2026-12-10, sd-20261210-36 W18 P1 5 INVALID ("GenealogyArchiveWeb is still in use by registration #24 (subject p1-observer-81 alive)", after the 60 s bounded wait of `0dcf7e8`) |
| Cause | `P1Runner.observe` ignored the result of `confirmExit`. An observer whose exit was not confirmed within the bound kept its WinSW registration until the end of the fixture. The next observer therefore found the name held by a subject the OS still reported, and the refusal was correct. |
| Fix | New `Launcher.finish(subject, bound)`. It confirms exit. If exit is not confirmed for a virtual-account subject, it retires the registration (WinSW stop terminates the wrapper and child; uninstall; SCM absence) and then requires OS-confirmed absence. Otherwise it throws, and the case is INVALID with a reason. P1 observers use it. Reuse still requires OS-confirmed absence. |
| Status | **BUILDER-VERIFIED** (sd-20261210-37 W18, final code: P1 5 PASS; every dependent Windows item ran and passed). |

### D4-42 continuation status table (2026-12-10; independent dispositions govern)

| Finding | Independent (D4-41) | Builder status after the continuation |
|---|---|---|
| GAS-P4-008 | PARTIALLY CLOSED | FC-03 BUILDER-VERIFIED (GAS-P4-022 corrected; ordinary CI Windows cells) — pending independent review |
| GAS-P4-017 | OPEN | FC-07 checkpoint-free procedure PREPARED — NOT EXECUTED; Windows clone infeasible: OWNER DECISION OD-D4-42-FC07-CLONE (checkpoint-free rebuild recommended) |
| GAS-P4-018 | OPEN | ordinary-CI part BUILDER-VERIFIED on every head; harness part closed by GAS-P4-021 — pending independent review |
| GAS-P4-021 | (builder, D4-42) | BUILDER-VERIFIED (W16 sd-36, W18 sd-37) |
| GAS-P4-007 | PARTIALLY CLOSED, nonblocking (D4-40E) | unchanged; no recurrence in any D4-42 run |
| GAS-P4-019, GAS-P4-020 | CLOSED | unchanged |

Infrastructure, classified per D4-42I and preserved, without credit:
- Maven Central HTTP 429: sd-35 L16, sd-36 AU-6 legacy, sd-37 L16.
- Runner without `unzip` in the verified Maven bootstrap: sd-33 W18 attempt 1, sd-37 Windows prepare attempt 1, sd-37
  W16. This recurs. The bootstrap could use a built-in extractor, but that would change the verified bootstrap, so it
  is recommended for owner consideration and was not changed here.
- Hosted runner lost communication: sd-36 L18.

There was no dependency cache and no paid expenditure.


## D4-43 (2026-12-11; builder findings and status updates; independent D4-42 dispositions govern)

Baseline preserved: 45 findings (28 CLOSED, 16 PARTIALLY CLOSED, 1 OPEN), per the D4-42 independent review. The builder
closes nothing. New builder findings below are numbered from GAS-P4-028.

### GAS-P4-028 — MAJOR — CP-01 left `logs\service` without the services' Modify right (WinSW wrapper logs; graceful stop lost)

| | |
|---|---|
| Found | 2026-12-11. Ordinary CI 48720024725 (`9c6c53b`), both Windows cells: "web service stop was not graceful". The wrapper log had no service-mode entries. |
| Cause | CP-01 (`a2a1e31`) creates each installation child with its own protected descriptor. `logs\service` therefore stopped inheriting the services' `(OI)(CI)M` grant on `logs`, and the WinSW wrappers (running as the virtual accounts) could not write there. |
| Fix | `a75b7a7`: an explicit grant on `logs\service` restores the pre-CP-01 effective rights. Owner and protection are unchanged. |
| Status | BUILDER-VERIFIED: ordinary CI 48724150120 (`343cc70`) and 48729493215 (`293b0e6`), both Windows cells, graceful stops. |

### GAS-P4-029 — MINOR — CP-04 host-channel path expectations used build-platform path semantics

| | |
|---|---|
| Found | 2026-12-11. Guarded Prepare/ubuntu-24.04, run 48724150131 (`343cc70`): 2 of 602 self-checks FAILED on Linux; Windows passed. |
| Cause | `OwnerDigestChannel.environmentProblems` built the expected `APPDATA` with `Path.of` (POSIX separators on Linux). The self-check tested `GH.isAbsolute()`, which is false for a Windows path under Linux semantics. The host channel is Windows-only, so runtime behaviour on the host was unaffected. |
| Fix | `169e4e2`: both use exact Windows path text. |
| Status | BUILDER-VERIFIED: Prepare/ubuntu 603 self-checks, 0 failures, in run 48729493224. The failed Prepare/ubuntu of run 48724150131 is preserved as an adverse result. |

### GAS-P4-030 — MAJOR (preparation only) — the V-H(5/6) recorder bypassed the CP-04 admission

| | |
|---|---|
| Found | 2026-12-11, builder review during CP-03 dependency analysis. |
| Cause | `gateb/harness/gateb/run/VhProbe.java` called `PersistentGuard.require` directly. It therefore neither raised the guest's generation high-water mark (stale-generation refusal) nor wrote the admission line binding the record digest and the medium descriptor digest that export cross-checks. Fail-closed at export, but an unbound recorder path. |
| Fix | `7b2ba47`: `PersistentRequests.admit` plus the printed admission line. A new self-check refuses any caller outside `PersistentRequests` that reaches `PersistentGuard.require`. |
| Status | BUILDER-CORRECTED (synthetic). Nothing executed. |

### GAS-P4-031 — MINOR — VM identity checks read the first recorded GUID; a checkpoint-free rebuild was not distinguishable from resume

| | |
|---|---|
| Found | 2026-12-11, CP-05 review. |
| Cause | `Assert-GateBVm`, `Assert-GateBEvidenceDisk`, `06-ExportEvidence.ps1` and `09-Cleanup.ps1` took the first `<Name> <id>` line of `vm-ids.txt`. After a rebuild under the same name, they would refuse the new guest or match the retired one. Nothing recorded the retirement of the previous guest. |
| Fix | `343cc70`: `Get-GateBCurrentId` and `Test-GateBRebuildLineage`. 09 records `<Name>-Retired <GUID>` after `Remove-VM`; 03 refuses a new guest while a previous GUID of the name is unretired. CP-05 synthetic controls. |
| Status | BUILDER-CORRECTED (synthetic). Nothing executed. |

### GAS-P4-032 — MINOR — the saved-state allowance was counted only at guest creation

| | |
|---|---|
| Found | 2026-12-11, CP-05 §34 component review. |
| Cause | `03-CreateVms.ps1` admitted the guest's static memory as saved-state storage, but later admissions (04, 05, 06, 07) did not count it for registered guests. A `Save-VM` could exceed the projection. |
| Fix | `343cc70`: `Get-GateBPossibleGrowthBytes` adds each registered Gate B guest's static memory at every transition. |
| Status | BUILDER-CORRECTED (synthetic). Nothing executed. |

### GAS-P4-033 — MINOR — a targeted shakedown filter left Proof 2 "(p) backend identity" unrecorded (reported INVALID)

| | |
|---|---|
| Found | 2026-12-11. `sd-20261211-38` (run 48729493224, `293b0e6`, `cases=Proof 2:(f)`), W16 and W18: `Proof 2 (p) backend identity — OBSERVED-INVALID — harness defect: the runner ended without recording this case`. |
| Cause | `Proof2Extra.caseP` also records the matrix case `(p) backend identity`. Its guarded call in `Proof2Runner` named only `(p)`, so a filter excluding `(p)` skipped the whole step without recording that case, and the dispatcher's end-of-item sweep marked it INVALID. Filter bookkeeping only: the case was out of schedule, and formal runs never filter. |
| Fix | `b3307f4`: the guarded call names both cases, so a filtered run records NOT_RUN. |
| Status | BUILDER-CORRECTED. Also observed (pre-fix) on all four cells of attempt 2. Not re-observed by a filtered hosted run; no further request was made. Compiled and passing on the final head: CI 48735073432, guarded Prepare 48735073438 (603 self-checks on both OSes). |

### D4-43 reconciliation of the actionable findings (D4-43 §50; independent dispositions govern; nothing is closed by the builder)

| Finding | D4-42 independent disposition | D4-43 implementation | Builder verification | Evidence | Remaining deferred obligation | Proposed independent closure condition |
|---|---|---|---|---|---|---|
| GAS-P4-026 | PARTIALLY CLOSED (MAJOR installer remainder) | CP-01 `a2a1e31`, `dcf71fc`, `a11af6b`, `a75b7a7` (GAS-P4-028) | BUILDER-VERIFIED | ordinary CI 48729493215 W16 and W18 service test: individual-admin token control, 11 created objects owned by BA with protected DACLs, shared ancestors unchanged, reinstall admitted, unsafe owner, descriptor and reparse refused (preflight only), both services graceful, upload, worker kill/restart/recovery | none | review of the boundary code and controls |
| GAS-P4-008 | PARTIALLY CLOSED | as GAS-P4-026 | BUILDER-VERIFIED | as GAS-P4-026 | none | as GAS-P4-026 |
| D4-42-IR-01 | OPEN (MAJOR) | CP-02 `9c6c53b` (SafeUnzip) | BUILDER-VERIFIED | guarded Prepare/windows passed on runs 48720024592, 48724150131, 48729290338, 48729493224 (bootstrap self-test 9 cases, incl. U: fake unzip first on PATH, not used; SafeUnzipSelfTest 31/0) | none | review of the extraction and negative controls |
| GAS-P4-027 | PARTIALLY CLOSED (final W16) | CP-03 targeted `sd-20261211-38` | BUILDER-VERIFIED on W16 and W18 | run 48729493224: P1 5 and 7 PASS; lifecycle journal with no reuse refusal or problems | none hosted | review of the W16 witnesses |
| GAS-P4-021 | PARTIALLY CLOSED | CP-03 (Proof 2 (f) and placement controls) | BUILDER-VERIFIED on W16 and W18 | run 48729493224 | none hosted | as GAS-P4-027 |
| FP-IR-01 | PARTIALLY CLOSED | CP-04 `5fdbc64`, `7b2ba47` (GAS-P4-030), `169e4e2` (GAS-P4-029) | PREPARED — NOT EXECUTED; synthetic controls pass | self-checks 603 on both OSes (run 48729493224 Prepare); CP-04 PowerShell controls 53/0 | actual owner trust boundary and host/guest admission (persistent, NOT AUTHORIZED) | review; actual admission only under separate authority |
| GAS-P4-012 | PARTIALLY CLOSED | CP-04 export and cleanup binding | PREPARED — NOT EXECUTED | CP-04 controls 53/0; FC-06 23/0 | actual export and cleanup (NOT AUTHORIZED) | as FP-IR-01 |
| GAS-P4-017 | PARTIALLY CLOSED | CP-05 `343cc70` (GAS-P4-031, GAS-P4-032) | PREPARED — NOT EXECUTED | CP-05 controls 43/0; procedure §2–§3 | V-H(6) Windows clone not feasible within the limits: **owner resource decision** | review of the accounting and the clone report |
| GB-IR-01 | PARTIALLY CLOSED | CP-03 hosted part | hosted part BUILDER-VERIFIED | run 48729493224 | persistent part DEFERRED PENDING AUTHORIZATION | hosted: as GAS-P4-027; persistent: after authorized execution |
| PREP-009 | PARTIALLY CLOSED | as GB-IR-01 | as GB-IR-01 | as GB-IR-01 | as GB-IR-01 | as GB-IR-01 |
| PREP-001 | PARTIALLY CLOSED | Revision 4 item D (proposed prerequisites) | proposal only | Revision 4 | adoption by the owner | owner adoption after review |

Unchanged:
- GAS-P4-007: PARTIALLY CLOSED, nonblocking; no recurrence.
- GB-IR-02, PREP-010, GAS-P4-019 and GAS-P4-020: CLOSED.

New builder findings GAS-P4-028…033 are additions; the 45-finding baseline is not re-counted by the builder.

Infrastructure in D4-43, preserved without credit: Maven Central HTTP 429 in
- run 48724150131 AU-6 legacy;
- run 48729290338 Prepare/ubuntu (harness compilation);
- run 48729493224 attempt 1: AU-6 legacy (retried once in attempt 2: complete), L16 and L18 (incidental; observed in
  attempt 2 only because GitHub re-ran the AU-6 job's dependents);
- run 48735073438 (final head `4a835c5`): AU-6 legacy (not retried; AU-6 inputs unchanged).

CI run 48729290352 (`aca3b0f`) was cancelled by the next push (`cancel-in-progress`; its head is code-identical to the
request commit). No dependency cache and no paid expenditure.

## D4-44 (2026-12-12; builder corrections and reconciliation; the independent D4-43 dispositions govern)

**Baseline preserved.** The D4-43 independent review establishes 54 findings:
- 38 CLOSED;
- 13 PARTIALLY CLOSED: GB-IR-01, GB-IR-03, GB-IR-06, PREP-001, PREP-006, PREP-007, PREP-009, PREP-011, GAS-P4-007,
  GAS-P4-008, GAS-P4-012, GAS-P4-017, FP-IR-01;
- 3 OPEN: D4-43-IR-01, D4-43-IR-02, D4-43-IR-03.

The builder closes nothing. The auditor's finding text is in
`docs/PHASE-4-WP1-GATE-B-D4-43-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md` §7 and is not restated or altered here.
"BUILDER-CORRECTED" means the builder implemented the preparation correction and its discriminating controls passed.
It is not independent closure. Deferred execution obligations are not new defects.

### D4-44 reconciliation of the three open findings and the affected partials

| Finding | Previous independent disposition | D4-44 implementation | Verification | Builder assessment | Remaining independent review | Remaining actual persistent or formal obligations |
|---|---|---|---|---|---|---|
| D4-43-IR-01 | OPEN (MAJOR) | CP-01 `d8ed670`. The full chain is native: `WindowsTrustedChain --mode=application`, `deploy/windows/service-config.ps1` (`Assert-GasApplicationFile`, `Install-GasApplicationFile`, `Remove-GasService`) and `install-services.ps1`, as follows. AppDir, its ancestors and every existing file are admitted (owner SY/BA/TI, no untrusted mutation right, no reparse point) before any privileged use. Missing application directories are created with the protected descriptor at creation. Files are written by temporary file, verify and rename. An existing service is removed through the SCM, so no wrapper is ever executed. The services get read and execute only. | Ordinary CI 48938912739 on W16 (job 150518862331) and W18 (job 150518862671), at the production installer, against a compiled witness executable that records any invocation. The previous AppDir primitive is refused. Eight AppDir refusals pass, each with "no change, no service, no wrapper run": unsupported owner, ordinary mutation right, service mutation right, unsafe parent chain, reparse AppDir, reparse ancestor, writable wrapper and individual-owned wrapper. On fresh install, 2 directories and 5 files are owned by BA with protected DACLs, and the services have read and execute only. On reinstall, the existing services are removed through the SCM with no wrapper run. `WindowsInstallerChainAdmissionTest` +1 test per Windows cell. | **BUILDER-CORRECTED** | review of the native chain, installer ordering and the controls | none hosted; formal installer use under the accepted gate conditions |
| GAS-P4-008 | PARTIALLY CLOSED (AppDir remainder tracked under D4-43-IR-01) | as D4-43-IR-01 | as D4-43-IR-01 | the AppDir remainder is builder-corrected | as D4-43-IR-01 | as D4-43-IR-01 |
| D4-43-IR-02 | OPEN (MAJOR) | CP-02 `48b5583`. An owner-approved companion schedule (`gateb/PERSISTENT-SCHEDULE.authorization`, `gateb.guard.EvidenceSchedule`) is bound through the record's `schedule_sha256` and frozen before recording. It defines exact cases, guests, recorders, maximum attempts, phases, expected members, sanitization, deferrals and the retention destination. Admission opens or continues an identified attempt directory. Recorders write only inside it and close it COMPLETE, FAILED or INCONCLUSIVE. Export (`EvidenceMain export-verify`, `06-ExportEvidence.ps1`) requires exact coverage and provenance for every expected record and attempt. Cleanup (`EvidenceMain cleanup-verify`, `09-Cleanup.ps1`) requires a retention receipt approved through the owner variable `GAS_GATEB_RETENTION_APPROVED`, a verified commit object, the repository identity, the receipt content, and reconciliation of every authorized attempt. | gateb self-checks 674/0 on both OSes. The +71 over 603 are the `Cp02Controls`: the 30 §25 negative controls with sub-variants, plus positive controls. Guarded preparation 48942530758 passed on Windows (job 150530657049) and Linux (job 150530657170). CP-04 controls 53/0 and FC-06 23/0 pass, with pins updated. | **BUILDER-CORRECTED** (preparation; synthetic) | review of the schedule, admission, export and retention design and the controls | actual recording, resume, export, retention and cleanup are persistent operations, **NOT AUTHORIZED**; actual completeness is not claimed |
| FP-IR-01 | PARTIALLY CLOSED | CP-02, which supplies the evidence completeness and retention parts | as D4-43-IR-02 | the preparation parts are corrected | as D4-43-IR-02 | actual owner trust boundary (procedure `docs/PHASE-4-WP1-GATE-B-OWNER-TRUST-BOUNDARY-PROCEDURE.md`, not performed); actual host and guest binding; stays **PARTIAL** |
| GAS-P4-012 | PARTIALLY CLOSED | CP-02 and CP-03 (retention and resource corrections) | as D4-43-IR-02 and D4-43-IR-03 | the preparation parts are corrected | as D4-43-IR-02 | actual admission, export and cleanup; stays **PARTIAL** |
| D4-43-IR-03 | OPEN (MAJOR) | CP-03 `d8be341`, in `gateb/vm/GateBVm.psm1`. `Get-GateBEffectiveLimits` takes the effective ceiling and floor from the exact admitted record bytes: ceiling min(140 GiB, `workspace_gb`), floor max(30 GiB, `free_floor_gb`). The bytes are bound to the digest, the operation and their validity. No caller weakening is possible, and arithmetic is exact [decimal]. `Get-GateBInventory` takes a complete, fail-closed inventory. It covers hidden files and disks, remaining growth, parent chains, registered saved-state reserves counted once, and active guests. Unexpected absences, unsupported topologies and errors are refusals, and an error is never zero. `Assert-GateBStorage` runs immediately before 01, 03, 05, 06, 07, the new `08-StartGuest.ps1` and 09. 00 and 04 are planning-only. A refusal changes and deletes nothing. | `gateb/vm-controls/CP03-SyntheticControls.ps1`: 75 checks covering the 25 §34 controls through `Assert-GateBStorage` with seams, 75/0 locally and in guarded Prepare/windows (run 48942530758, job 150530657049). CP-05 controls 44/0 (+1 for the new script `08-StartGuest.ps1`; the saved-state pin follows the inventory). | **BUILDER-CORRECTED** (preparation; synthetic) | review of the limits, inventory, entry points and controls | actual host admission at every transition is persistent, **NOT AUTHORIZED** |
| GAS-P4-017 | PARTIALLY CLOSED | CP-03, plus the planning arithmetic (procedure §00: qualified conditional Windows peak 124.5 GiB, margin 15.5 GiB) | as D4-43-IR-03 | strict limits and inventory corrected | as D4-43-IR-03 | live admission; Windows V-H(6) clone not feasible within the limits (owner resource decision); stays **PARTIAL** |
| PREP-001 | PARTIALLY CLOSED | Revision 5 D item 8 (proposed; not adopted) | proposal only | unchanged | owner adoption | revised readiness inventory adoption; persistent and copy prerequisites |

Unchanged by D4-44:
- the other partials (GB-IR-01, GB-IR-03, GB-IR-06, PREP-006, PREP-007, PREP-009, PREP-011, GAS-P4-007), with their
  remaining persistent and formal obligations;
- all 38 independent closures, including GAS-P4-032, whose independent closure is preserved; CP-03's strict-limit and
  inventory work is the separate D4-43-IR-03.

### D4-44 builder notes (no new defect findings)

No new implementation defect was found in an accepted mechanism. The following are recorded so they are not concealed:
- **Owner question (CP-02 design).** Export now publishes only scheduled, sanitized cases. The guest's enrolment digest
  (`gateb.identity.MachineDigestMain`, read-only) is not an admitted recorder, so it is transcribed by the operator,
  not exported. Whether enrolment output should become a scheduled case is an owner decision.
- **Residual (CP-02 trust model).** A privileged guest operator could delete the newest attempt directory before export,
  and nothing would detect it. The schedule bounds the attempts but cannot prove that a deleted latest attempt existed.
  A hostile guest administrator is outside the D4-43 §24 model.
- **Residual (CP-02).** Preserved-byte verification relies on the host tool plus the owner-approved receipt digest.
- **Residual (CP-03).** Admission assumes nothing else writes F: between admission and the transition; admission is
  re-run at every transition. Free space comes from `Get-Volume` of F:.
- **Process.** Shell escapes collapsed twice while editing on this host: in `gateb/vm/README.md`, `\a` became BEL
  (fixed in `48b5583`) and `\08` became NUL (fixed before `d8be341`). A control-character scan of all edited files is
  clean.

Infrastructure in D4-44: none observed. There was no HTTP 429, no retry, no cancellation, no dependency cache and no
paid expenditure.

## D4-45 (2026-12-13; independent D4-44 dispositions govern; builder status below)

**Baseline preserved (D4-44 independent review §"All 54 preexisting findings" and §7; D4-45A).** 56 findings:
- **38 CLOSED.** These are unchanged; none reopened.
- **16 PARTIALLY CLOSED:**
  - GB-IR-01, GB-IR-03, GB-IR-06;
  - PREP-001, PREP-006, PREP-007, PREP-009, PREP-011;
  - GAS-P4-007, GAS-P4-008, GAS-P4-012, GAS-P4-017;
  - FP-IR-01;
  - D4-43-IR-01, D4-43-IR-02, D4-43-IR-03 (each MAJOR).
- **2 OPEN:** D4-44-IR-01 and D4-44-IR-02, both BLOCKING. The auditor's text is in
  `docs/PHASE-4-WP1-GATE-B-D4-44-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md` and is not restated or altered here.

The D4-44 independent review records the auditor's own findings. The builder notes of the D4-44 section above (enrolment
transcription, guest-operator deletion residual) are cross-referenced by the review's "Enrollment and synthetic control
limits" and D4-43-IR-02 text; they are not separate findings.

The D4-45 corrective work targets the five engineering findings: D4-43-IR-01, -02 and -03, and D4-44-IR-01 and -02. Its
builder status is recorded at the end of this section once complete. The builder closes nothing.

### GAS-P4-034 — MAJOR — `08-StartGuest.ps1` can never be admitted for `record` or `resume` (builder, found 2026-12-13 in the D4-45 CP-00 review)
- **Cause.** `08-StartGuest.ps1` calls the host guard with schedule `-` for `-Operation record|resume`. In
  `PersistentGuard.evaluate`, a host request without a schedule is admitted only for media, provision, setup, authority,
  checkpoint, export and cleanup (`scheduleFree`), so `record` and `resume` are always refused. Every recorder start
  depends on this path. It is the same class of stage/scope composition defect as D4-44-IR-01. It is source-derived;
  no persistent operation was attempted.
- **Fix.** D4-45 CP-02/CP-04: one host operation rule (a host step never records; recorders name their schedule through the
  admitted recording), plus the durable `LAUNCHED` registration in `08`. Status: open until the D4-45 executable commit
  (recorded below).
- **Builder status (D4-45).** BUILDER-CORRECTED, pending independent review: `c740017` (Java: the host operation rule,
  durable `LAUNCHED` registration) and `dce5060` (`Invoke-GateBStartGuest`: admission → registration → posture →
  `Start-VM`). Verified by the composition C controls (`Cp45Controls`, `CP45-ProductionControls.ps1`). No VM was started.

### GAS-P4-035 — MAJOR — the D4-45 CP-01 separation check could not parse its own `--data-path` option, and a stale CLI assertion (builder; found by ordinary CI 2026-12-13)
- **Cause.** `b07ad80` added the read-only `--mode=separation` to `check-installation-chain`. The usage message changed,
  but `CliTest.checkInstallationChainRequiresPathAndKnownMode` still asserted the old text. CI 49082207132 failed in all
  four cells on this single test (Linux 471 product tests with 1 failure; the Windows cells stopped at the same test),
  so the Windows installer controls did not run on `b07ad80`. The local check could not run Maven: the workstation's
  Maven 3.5.2 is older than the enforcer's minimum 3.6.3. Only the pure rules ran locally, through a direct `javac`
  harness.
- **Fix.** `66ed40c`: the expected message lists the new mode. The unknown-mode refusal assertion is unchanged, so the
  test is not weakened. The same commit moves the final-trust overlap control under Program Files. Under ProgramData,
  that ancestor's own create right would have refused the tree, which is a pass for the wrong reason. The control now
  requires the refusal to name a service SID, after first showing the same tree admitted.
- **Second defect (found by CI 49083520694 on `1a42467`, W18 job 150983646535).** The parser registers options
  explicitly, and `--data-path` was not registered. The separation check therefore answered "Unknown option"
  (exit 64), and the installer refused every layout as "not separate". It failed closed, refusing even supported
  layouts; it did not admit an overlap. The first DataDir negative control caught it because it expects the
  DataDir admission's own message. The builder had wrongly assumed the CLI accepts arbitrary options. Product tests
  passed in all four cells of that run; the two Linux cells passed overall.
- **Fix.** `a0d4577`: `--data-path` registered; `CliTest` proves the option parses on every host (a refusal, not a
  usage error). The junction/link refusal now names the "reparse point". The separation check runs before the
  application and DataDir admissions, so the existing reparse-point controls are now refused by it first, with that
  text; their refusal-before-change assertions are unchanged.
- **Also in that run.** Guarded run 49082207135 failed only in "AU-6 legacy artifacts": Maven Central returned HTTP 429
  (`spring-boot-starter-parent:4.1.1`). This is infrastructure (as D4-42-IR-01 records for 429), not a code defect.
  The Prepare jobs on both OSes passed.

### GAS-P4-036 — MAJOR — the D4-45 CP-01 reordering moved `icacls` grants ahead of service registration, where `icacls` cannot resolve the service SIDs (builder; found by ordinary CI 2026-12-13)
- **Cause.** `b07ad80` applies every grant before the first wrapper execution, using the deterministic ADR-0010 SIDs.
  But `icacls` resolves each trustee, and for a virtual-account SID whose service is not registered it fails with
  "No mapping between account names and security IDs was done". CI 49085881681 on `cb2bbdb` (W18 job 150991084748)
  showed this first in the new final-trust overlap control, the only grant reached before the run stopped. The
  installer's own grants (after the SCM removal, before registration) would fail in the same way, closed: the
  installation stops before any wrapper runs. Separation controls 1-5, the disjoint admission and every D4-42/D4-44
  DataDir and AppDir control passed in that run, as did all four cells' product tests (Windows 892 per cell).
  Reproduced locally on a temporary directory.
- **Fix.** `Grant-GasSidAccess` (`deploy/windows/service-config.ps1`) grants by `SecurityIdentifier` through the native
  descriptor API (DACL section only), with a read-back verification. It covers the `-Replace` form (protected DACL of
  exactly the grants, the former `/inheritance:r /grant:r`) and the additive form. All installer service grants and the
  overlap control use it. Locally it produced the same masks the existing checks expect (RX `0x1200a9`, M `0x1301bf`,
  protected staging `D:PAI(...)`) for the unregistered web service SID, where `icacls` failed. The commit is recorded in
  the D4-45 report.
- **Also in that run.** "AU-6 legacy artifacts" failed again with HTTP 429 from Maven Central (infrastructure).
- **Follow-up (CI 49088542029 on `43aaae9`).** The hosted installer controls run under PowerShell 7, where
  `DirectoryInfo.SetAccessControl` exists only as the `FileSystemAclExtensions` static. The first version of the
  helper had been tested only under Windows PowerShell 5.1 and stopped (closed) at its first call. The helper now
  bridges both runtimes, in the same way as `New-GasInstallationDirectory`. In that run every other control up to that
  point passed again; Linux cells and guarded preparation (both OSes, AU-6) passed.

### D4-45 builder notes (no new defect findings)
- **Two-schedule cleanup limitation (deferred, recorded).**
  - A sequential Linux→Windows lifecycle needs a new generation, so the Windows guest runs under an independent new
    schedule.
  - Cross-generation succession is deferred (D4-45D), so a full cleanup under the second schedule refuses while the
    first schedule's export is in `Evidence`.
  - The final cleanup of a two-schedule lifecycle is an owner decision (`docs/PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md`).
  - This is conservative: nothing is deleted outside a verified population.
- **Enrolment receipt binding (deferred obligation).**
  - The enrolment receipt (`docs/PHASE-4-WP1-GATE-B-ENROLMENT-EVIDENCE-PROCEDURE.md`) is bound to later schedules
    through the owner's preserved-inputs index.
  - No record or schedule field carries its digest, and the guard does not check one.
  - It is to be decided before evidence-bearing recording.
- **CP-07 stopped.** Revision 5 was not incorporated into `phase-4`: several provisions lack an exact governing target,
  and the readiness inventory does not exist on `phase-4` (`docs/PHASE-4-WP1-GATE-B-D4-45-CP07-INCORPORATION-STATUS.md`).
  This is an owner decision, not a defect.

### D4-45 builder status at the final executable commit `f87ff5f` (published head `ff6196f`; nothing closed by the builder)
- **Builder-corrected, pending independent review.**
  - D4-43-IR-01, D4-43-IR-02 and D4-43-IR-03: independent status PARTIALLY CLOSED.
  - D4-44-IR-01 and D4-44-IR-02: independent status OPEN.
  - Builder findings GAS-P4-034, GAS-P4-035 and GAS-P4-036.
- **Hosted results.**
  - CI 49091443956: 3,548 tests, 0 failures, errors or skips; the W16 and W18 installer controls (29 lines each) pass.
  - Gate B 49091443915: 760 self-checks per OS; CP-03 90, CP-45 35, CP-05 44, CP-04 53, FC-06 23.
- **Unchanged.**
  - The 38 closed findings: no regression observed.
  - The 13 broader partial findings and GAS-P4-007's nonblocking historical residual.
  - The conditional independent target (43 CLOSED, 13 PARTIALLY CLOSED, 0 OPEN) is not a builder verdict.

## D4-46 (2026-12-13; independent D4-45 dispositions recorded; accepted by the owner under D4-46A)

The independent (Codex) D4-45 corrective-work review is preserved byte-identically as
[`PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md) (44,352 bytes, SHA-256 `db38538c…5471f`). Its finding text and evidence belong to the reviewer and are not
copied here; see its "New builder findings and accounting" section. Verdict: **REVISIONS REQUIRED**; Architecture C
retained with specified conditions; D4-45H concentrated preparation-control subsystem design review required (D4-46C).

### D4-46 finding register reconciliation (independent dispositions; 59 total: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN)
- **Targeted D4-45 findings:**
  - D4-43-IR-01: **CLOSED** (CP-01).
  - D4-43-IR-02: **PARTIALLY CLOSED** (CP-02): durable provenance verified at export; guest recorder admission does not
    consume the durable registration, and exact attempt/lifecycle continuity is incomplete. Blocks evidence-bearing
    recording.
  - D4-43-IR-03: **PARTIALLY CLOSED** (CP-03): exact inventory and limits corrected; the immediate effect boundary is
    not yet bound under one authority.
  - D4-44-IR-01: **CLOSED** (CP-04). Actual admission is separately blocked by the absence of a safe retirement path
    for interrupted or abandoned provisioning.
  - D4-44-IR-02: **PARTIALLY CLOSED** (CP-05): the exact direct delete plan is fixed; indirect VM effects and
    sequential (multi-schedule) retirement still block scope acceptance.
- **Builder findings:** GAS-P4-034 **CLOSED**; GAS-P4-035 **CLOSED**; GAS-P4-036 **CLOSED**.
- **CLOSED (43):** GB-IR-02, GB-IR-04, GB-IR-05, GB-IR-07, GB-IR-08, GB-IR-09, GB-IR-10, PREP-002, PREP-003, PREP-004, PREP-005, PREP-008, PREP-010, GAS-P4-006, GAS-P4-009, GAS-P4-010, GAS-P4-011, GAS-P4-013, GAS-P4-014, GAS-P4-015, GAS-P4-016, GAS-P4-018, GAS-P4-019, GAS-P4-020, GAS-P4-021, GAS-P4-022, GAS-P4-023, GAS-P4-024, GAS-P4-025, GAS-P4-026, GAS-P4-027, D4-42-IR-01, GAS-P4-028, GAS-P4-029, GAS-P4-030, GAS-P4-031, GAS-P4-032, GAS-P4-033, D4-43-IR-01, D4-44-IR-01, GAS-P4-034, GAS-P4-035, GAS-P4-036.
- **PARTIALLY CLOSED (16):** GB-IR-01, GB-IR-03, GB-IR-06, PREP-001, PREP-006, PREP-007, PREP-009, PREP-011, GAS-P4-007, GAS-P4-008, GAS-P4-012, GAS-P4-017, FP-IR-01, D4-43-IR-02, D4-43-IR-03, D4-44-IR-02.
- **OPEN:** none. No new independent finding; none reopened.
- The three remaining targeted partial findings (D4-43-IR-02, D4-43-IR-03, D4-44-IR-02) are **not** accepted
  engineering; they are inputs to the D4-46C subsystem design review. The thirteen broader partial findings keep their
  remaining obligations (readiness inventory §7.4 and §8).
- Zero OPEN findings does not establish admission-only or evidence-bearing readiness (D4-46A).

### D4-46 builder note — governing documentation stop: contract §9.1 still counts five new columns after the six-field token (found 2026-12-13 in the D4-46I consistency inspection; not an engineering finding, register unchanged at 59)
- **Location:** governing contract §9.1 Inventory, closing line "**New tables:** one (`installation_state`), or two
  with a dedicated receipt table (OD-5). **New columns:** five." (unchanged from `59a1bb4`).
- **Cause:** the approved B-1 incorporation (D4-46D) keeps `effect_owner_started_at` and adds
  `effect_owner_process_id`, so §5.4 now defines six token columns. D4-46I corrected the T-1/T-4/T-6 placeholders
  only; the §9.1 count was outside the authorized replacements.
- **Disposition:** not corrected at first (D4-46 Assignment 1 completion §6 and §17 require a stop and report for any
  further inconsistency); governing publication stopped as blocker B-1. Owner decision **D4-46N** (option A, 2026-12-14)
  approved "**New columns:** six."; applied in the D4-46 governing incorporation commit.
- **Status:** B-1 corrected under D4-46N, subject to independent documentation verification. No implementation impact;
  no change to the 59-finding register.

## D4-46 Assignment 2 documentation findings (2026-12-14; separate from the 59 engineering findings)

Source and finding text: the independent review
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md),
"Documentation findings and minimum correction" (not copied here). Owner decisions D4-46O–S. Builder corrections are
in governing commit `b2cbd5836e9a761e9a971c76abb035cea06a5740` (parent `4aae551`); none of DOC-01 to DOC-03 is independently closed.

| ID | Severity | Status | Builder action |
|---|---|---|---|
| D4-46-DOC-01 | BLOCKING | Builder correction completed, independent verification pending | Contract §5.4 closure paragraph; T-1 all-six-null predicate; T-4 six-field expected-token predicate; T-6 row-lock and update predicates on the same six-field old token. T-3 unchanged. |
| D4-46-DOC-02 | MINOR | Builder correction completed, independent verification pending | Contract header Draft row and §15 Draft 8 net change add "and D4-46N (§9.1 inventory count alignment)". |
| D4-46-DOC-03 | MINOR | Builder correction completed, independent verification pending | Plan §2 row relabelled "Historical planning baseline" with the recommended wording. |
| D4-46-DOC-04 | OBSERVATION | Owner accepted, no correction required | None. P1 terminology preserved. |
| D4-46-DOC-05 | OBSERVATION | Owner accepted, no correction required | None. Draft status heading preserved. |

The engineering register is unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). The D4-45 verdict REVISIONS
REQUIRED and the D4-45H concentrated subsystem design-review requirement remain.

### D4-46 Assignment 2 documentation findings — final dispositions (2026-12-14; D4-46T)

The focused independent re-verification
([`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md),
verdict ACCEPT) supersedes the "builder correction completed" statuses above. The table above is kept as history.

| ID | Original classification | Final disposition |
|---|---|---|
| D4-46-DOC-01 | BLOCKING | Independently CLOSED |
| D4-46-DOC-02 | MINOR | Independently CLOSED |
| D4-46-DOC-03 | MINOR | Independently CLOSED |
| D4-46-DOC-04 | OBSERVATION | Owner-accepted; no correction required |
| D4-46-DOC-05 | OBSERVATION | Owner-accepted; no correction required |

There are zero open documentation findings. The original Assignment 2 verdict, REVISIONS REQUIRED for `4aae551`,
remains the historical record. The engineering register is unchanged at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).

### D4-46 Assignment 3 — proposed subsystem design status (2026-12-14)

The proposed design
[`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md)
addresses D4-43-IR-02, D4-43-IR-03 and D4-44-IR-02. It is **PROPOSED — NOT APPROVED FOR IMPLEMENTATION**, it has not
been independently reviewed (Assignment 4 pending), and it closes nothing. All three findings stay PARTIALLY CLOSED;
the register is unchanged at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).

Builder observation, no finding identifier: the D4-42 class comment in `gateb/src/gateb/guard/PersistentGuard.java`
(lines 50–54) still lists authority, export and cleanup as provision-stage operations. The D4-45 text (lines 79–91) and
the code (`PROVISION_OPERATIONS`, line 110; check at lines 355–359) admit only media, provision and setup. This is a
stale source comment, not a behavioural defect. No source change is authorized; see the design's §4.4 G-15 and
Appendix A.

## D4-46 Assignment 4 design findings (2026-12-16; separate from the 59 engineering findings)

The Assignment 4 independent subsystem design review
([`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md),
verdict REVISIONS REQUIRED, owner-accepted under D4-46W) governs these findings. The finding text belongs to the
reviewer and is not restated here; this register records only identity, classification and status.

| ID | Classification | Subject (short) | Status |
|---|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | Guest admission cannot establish a settled current launch | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-02 | BLOCKING | Transition and recovery ownership lacks a live exclusion contract | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-03 | BLOCKING | Final effect commitment does not bind complete authority, withdrawal and resources | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-04 | BLOCKING | Succession cannot establish complete predecessor history or finalize itself | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-05 | BLOCKING | Retained evidence can lose its last verified copy during retirement | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-06 | MAJOR | Durable journal commitment and interruption recovery are underspecified | OPEN — accepted (D4-46W); Assignment 5 revision pending |
| D4-46-SD-IR-07 | MAJOR | Record grammar and enrolment association do not support all consumers | OPEN — accepted (D4-46W); Assignment 5 revision pending |

Totals: 5 BLOCKING, 2 MAJOR, 0 MINOR, 0 OBSERVATION. Only an independent review can close these findings. The
engineering register is unchanged at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). D4-43-IR-02, D4-43-IR-03 and
D4-44-IR-02 remain PARTIALLY CLOSED; D4-44-IR-01 remains CLOSED within its accepted historical scope.

The builder observation recorded under "D4-46 Assignment 3 — proposed subsystem design status" (the stale D4-42 class
comment at `PersistentGuard.java` lines 50–54) is preserved unchanged, still without a finding identifier. Assignment 4
agreed that it is a non-finding observation. No source change is authorized.

### Assignment 5 proposed corrections (2026-12-16)

Design Revision 2 (`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`, PROPOSED — NOT APPROVED FOR
IMPLEMENTATION) proposes a correction for each of D4-46-SD-IR-01 to SD-IR-07. Builder disposition for all seven:
**DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION**. Their status above remains OPEN; only the
independent re-verification (Assignment 6, on hold) and the owner can change it. The correction matrix is in design
§31; the mapping is in `PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`. The engineering
register is unchanged (43 / 16 / 0, 59). The `PersistentGuard.java` builder observation is unchanged and still has no
finding identifier; the source comment was not edited.

### Assignment 6 independent dispositions (2026-12-16)

The Assignment 6 focused independent re-verification
([`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md),
verdict REVISIONS REQUIRED, owner-accepted under D4-46AI) supersedes the status column of the table above. The
earlier rows are kept as recorded. Finding text belongs to the reviewer and is not restated here.

| ID | Residual severity | Current status |
|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-02 | BLOCKING | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-03 | BLOCKING | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-04 | BLOCKING | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-05 | BLOCKING | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-06 | MAJOR | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |
| D4-46-SD-IR-07 | MAJOR | PARTIALLY CLOSED (Assignment 6); Revision 3 correction pending (Assignment 7) |

New finding IDs from Assignment 6: none. Only an independent review can close these findings (Assignment 8 is
approved but not released). The engineering register is unchanged at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). The
`PersistentGuard.java` builder observation is unchanged, still has no finding identifier, and the source comment was
not edited.

### Assignment 7 builder-proposed corrections (2026-12-16)

Revision 3 of the subsystem design proposes a correction for each residual finding. The traceability is in
`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`. The independent status in the
Assignment 6 table above is unchanged. Finding text belongs to the reviewer and is not restated here.

| ID | Independent status (unchanged) | Builder disposition (Assignment 7) | Revision 3 governing sections |
|---|---|---|---|
| D4-46-SD-IR-01 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §12 |
| D4-46-SD-IR-02 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §9 |
| D4-46-SD-IR-03 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION (stated residual: scheduling delay after the final gate is detected, not prevented) | §10, §11, §12.6 |
| D4-46-SD-IR-04 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §16 |
| D4-46-SD-IR-05 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §15 |
| D4-46-SD-IR-06 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §8, §17 |
| D4-46-SD-IR-07 | PARTIALLY CLOSED | PROPOSED CORRECTION — PENDING INDEPENDENT RE-VERIFICATION | §7, §18 |

**Builder consistency defects.** Nine defects in the builder's own drafts (F-1 to F-9: a vector path, final-closeout
numbering, SEGMENT-OPEN keying, commission CR citations, transition-table columns, missing discriminating tests,
classification vocabulary, the Revision 2 operation count, and validator strings) were found and corrected before
publication. They are listed in the traceability §6. They are not findings and change no register.

**Unchanged.**
- No new finding identifier is assigned.
- Only an independent review can close these findings (Assignment 8 is approved but not released).
- The engineering register is unchanged at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).
- The `PersistentGuard.java` builder observation is unchanged and still has no finding identifier; the source comment
  was not edited.
