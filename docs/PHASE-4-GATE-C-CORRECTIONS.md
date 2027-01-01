# Phase 4 WP1 Gate C: independent review findings and builder responses

Independent findings are the reviewer's. Their text below is transcribed verbatim from the review report and is
never edited. Builder responses, evidence and fix identities are recorded separately under each finding. A finding
is closed only by the owner's disposition or by the closure stage the reviewer names, never by a builder response.

## Assignment 53: consolidated independent C1 implementation review

Report: `Gate-C-D4-46-Assignment-53-Independent-C1-Implementation-Review.md` (10,991 bytes, SHA-256
`67830d783d082a7d460893b92bdc635fac1232b06f432ca5d9cc76d99fe4fb5a`). Recommendation: **ACCEPT — READY FOR OWNER C1 ACCEPTANCE CONSIDERATION**, components A–D, at
`023bf55e184bab441ac9a512944f9d5e79768fe2`. Owner disposition: C1 **ACCEPTED** at that commit (D4-46 Assignment 54,
2026-12-23; see the C1 acceptance entry in `PHASE-4-DECISIONS.md`).

### 53-01

**Finding (verbatim, Assignment 53):**

**53-01 · MINOR, nonblocking for C1.** IngestionService's renewalLockWaitMillis comment and A52 overstate timing. A single thread waits the fixed delay *after* each pass. At PT1M the delay is 5 s and the configured wait is 1.25 s. Four full waits consume 5 s before overhead, making start-to-start spacing about 10 s or longer. Forty-four such waits plus the delay consume a minute even before other costs. This is arithmetic, not an observed load result. Neither twelve passes nor renewal by a deadline is guaranteed. Connection acquisition and statement/commit time are additional. A blocked row can miss its own renewal, and accumulated delays can expose even another live, byte-stalled receiver to expiry if both timestamps age out.

This does not change the database eligibility rule, defeat independence or establish a regression under the exercised conditions. Existing live-slow and stopped-receiver coverage remains, and the one-busy-row experiment distinguishes bounded progress. It does not establish an operating envelope. **Close at Gate C realistic-load assessment** by correcting the timing description and demonstrating actual per-operation renewal gaps against supported grace periods under representative concurrency and contention, including slow receivers. Do not rely on unavailable database service or infer production capacity from Gate B.

**Owner classification (Assignment 54).** MINOR and **nonblocking**. Retained as an open obligation, with closure
at the **Gate C realistic renewal-load assessment**.

**Status.** OPEN. No builder response or correction has been made. Assignment 54 does not authorize the timing
correction or load work. Nothing in the C1 records should be read as saying that the renewal interval guarantees a
fixed number of successful passes, or as establishing production capacity.

**Builder response (D4-46 Assignment 99, Gate C increment C14).** The description is corrected; the behaviour is unchanged.
`IngestionService` now says that the delay begins after a pass, that every busy row can add its full wait to the pass, that waiting for a
connection and executing come on top, and that neither a number of passes nor a renewal by a deadline is guaranteed. The statement of twelve passes
in the older records is superseded by this response.

**Measured** (`RenewalLoadIT`, `RenewalLoadCandidateIT`): gaps between the renewals of each upload, recorded in the database by its own clock.
Grace period PT1M (delay 5 s, wait per busy row 1.25 s). Stalled receivers send nothing after their first bytes, so only the renewal keeps them alive;
slow ones send 512 bytes every 200 ms.

| Load (connections in the pool) | Receivers (slow + stalled) | Measured | Largest gap, row free | Largest gap, row held 30 s |
|---|---|---|---|---|
| Ordinary queries (10) | 2 + 4 | 45 s | 5.04 s | - |
| The same, four rows held (10) | 2 + 6 | 45 s | 10.81 s | 37.00 s |
| Three times as many receivers as connections (10) | 8 + 22 | 45 s | 5.12 s | - |
| Renewals often queue for a connection: 15 threads, 1 s of work, 0.5 s pause (10) | 2 + 6 | 45 s | 7.03 s | - |
| Candidate, four rows held (12) | 2 + 6 | 45 s | 10.87 s | 37.05 s |
| **Saturated:** 20 threads taking every connection back at once (10) | 2 + 6 | 75 s | **76.65 s** | - |

Local, Windows 10, PostgreSQL 16.11, the candidate on 18.1. After every load but the last, recovery's own rule was asked what it would abandon: nothing.
CI run `52747536096` repeated the loads in all four cells with similar values; the saturated pool gave about 75 s, the whole measurement, in each.

**Operating envelope shown.** With PT1M, under every load but the last, the gap stays well below the grace period. It follows the finding's
arithmetic: about 5 s, plus 1.25 s per busy row, plus every wait for a connection.

**Demonstrated limit.** While other work keeps the pool saturated without a pause, the renewal hardly gets a connection. The gap then exceeded PT1M, so recovery
may take a live, stalled receiver for abandoned. Its upload would end without being archived; nothing archived is affected. The concern of the finding is
therefore confirmed for this case, in the ordinary product.

**Other limits.** By arithmetic, not by a test: 44 busy rows, or a row held for about 55 s, also exceed PT1M. PT1M is the shortest period that can be configured,
and the delay and the waits are at their maximum there already, so a longer one only adds margin. In the candidate a receiving upload keeps a connection, so
the number of uploads is limited there to the pool size less four (GAS-P4-046). These are development tests on small disposable databases, no statement
about production throughput and no Gate B qualification.

**For the owner.** Either accept the envelope with its limit, or release a small change that gives the renewal a connection of its own. The builder
recommends the latter; it was not made, because it changes accepted product behaviour outside this release.

**Status after this response.** *Earlier:* OPEN, pending independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 103), after the correction of
Assignment 101, within the measured envelope and its limits.

## Assignment 55: independent C2 implementation review

Report: `Gate-C-D4-46-Assignment-55-Independent-C2-Implementation-Review.md` (11,108 bytes, SHA-256
`b44c4375260e83ace8f1a19431c63a64c257fec960ac7097fbb870a1471338d0`). Verdict: **CORRECTIONS REQUIRED — MATERIAL C2
IMPLEMENTATION DEFECT**, at `cbd9c2ed2b408ffbf143904dd61672fd19bb7439`. The owner accepted the review and retained
the verdict (D4-46 Assignment 56, which commissions one bounded correction of 55-01).

### 55-01

**Finding (verbatim, Assignment 55; heading "55-01 · BLOCKING · C2 grouping authority"):**

**Basis.** Architecture C §4.3 B-8/B-9, Phase 3 completion lines 58–66 and grouping requirements R-004/R-005. The advisory lock excludes competing live database sessions. Losing that session does not stop the application thread. Phase 3 admits one grouping run per session and allows interruption of a stale run. A replacement still holding the lock is not stale. B-9 requires the chunk's own RUNNING run to be current. A stale caller cannot establish that premise by first displacing the valid holder.

**Product path.** CaptureSessionController:176 calls GroupingService.apply. After permission, session and optional visible cutoff checks, apply:166–178 acquires OperationLocks.tryLock once. Its Held handle retains a dedicated connection for eventual release (OperationLocks:114–146). The database work uses separate transaction connections. Neither underSessionLock nor its startup callbacks establish continued entitlement to change the lifecycle. The following are source-derived schedules, not newly executed tests.

1. **Loss before closure.** A acquires the advisory lock and loses its session before line 173. B acquires it, registers and remains RUNNING. A resumes. Lines 229–230 and GroupingRunRepository:154–158 interrupt every RUNNING row for the session, including B. A can cause this durable change even if its subsequent plan fails and A never registers.
2. **Loss after closure.** A already closed stale runs, then loses the session before registration, including during planning. Pause A at BEFORE_PLAN for a concrete example. B acquires, registers and pauses at AFTER_PLAN with eligible rows untouched. A resumes, plans and calls startRun:234–238. That transaction interrupts B and inserts A. A now passes isCurrent and can commit Records, links, worksheet marks and accounting while B still owns the advisory lock. B's next chunk refuses. If B already committed chunks those remain, but B can lose its remaining work. A wider apply request can also proceed beyond B's narrower cutoff under A's own permissions.

A row lock orders these actions without determining which starter is entitled to perform them. The first exposure exists at initial closure. C2's additional unconditional close at registration makes the second displacement explicit. This is a lifecycle correctness defect even with perfectly serialized chunks. No duplicate archival effect or visibility breach is required to establish it. No evidence establishes that it occurred in production.

**Minimum correction and closure.** Restrict correction to startup authority at both stale closure and registration, including intervening planning and waits for the session row. A former holder must be unable to interrupt a legitimate successor, register over it or derive effects from that registration. Require authority effective at the transition, without a gap between checking and acting. Removing just the second close leaves the first exposure. Preserve authorized stale-run recovery, the existing chunk checks, prior commits and legitimate replacement progress. Demonstrate both loss windows through actual competing apply calls with advisory backend loss. Confirm B stays current and completes, A cannot displace it or leave new effects, and the same refusal holds if A's planning fails after the first window. Retain the registered-run and rollback regressions. No global registry, broader redesign or new work is authorized here.

**Builder response (Assignment 56).** Corrected at `11d516cb8644ca5e349ff7fae8289c8c08bf23c0`. Stale-run closure and
run registration now each run in their own transaction in the database session that holds the capture session's
grouping advisory lock (`OperationLocks.tryLockSession` / `SessionHeld`). Inside that transaction, after the capture
session row lock, the session verifies in `pg_locks` that it holds the lock. A runner whose lock session was lost
cannot commit either change: PostgreSQL ends the session, which releases the lock and rolls back any open transaction
of it, before another runner can take the lock, and the runner's next statement in that session fails. No check is
separated from the change it authorizes. Chunk revalidation, `finishRun`, rollback and accounting are unchanged.
`tryLock` and `tryLockAll` are unchanged.

**Evidence.** Three tests in `C2GroupingCurrentRunIT` (`f55_01_…`), each with actual advisory backend loss: loss
before stale-run closure, loss between the closure and registration, and loss inside the registration transaction
after the check. CI run 51527284911 (attempt 1) at `11d516c` succeeded in all four cells, with 861 tests per cell
(426 unit and 435 integration). Details are in the Assignment 56 correction record.

**Status.** OPEN until focused independent reverification of 55-01. This builder response is not that
reverification.

**Independent reverification (Assignment 57).** `Gate-C-D4-46-Assignment-57-Focused-Independent-55-01-Reverification.md`
(10,051 bytes, SHA-256 `07e17be5c8f01bc67ef5c3214d36380e48e516604871751c181806382250ba1a`): **ACCEPT — READY FOR OWNER
C2 ACCEPTANCE CONSIDERATION**; 55-01 resolved at executable `11d516cb8644ca5e349ff7fae8289c8c08bf23c0`.

**Owner disposition (Assignment 58, 2026-12-25).** **CLOSED.** The owner accepted Assignment 57, closed 55-01 and
accepted corrected C2 at `11d516c` within its independently reviewed scope (`PHASE-4-DECISIONS.md`). The finding
text above is unchanged.

## Assignment 59: consolidated independent C3 implementation review

Report: `Gate-C-D4-46-Assignment-59-Consolidated-Independent-C3-Implementation-Review.md` (10,765 bytes, SHA-256
`f7ce55a202df58c579cc947934884a09111c1fd70ff45167e929c6c059c660dc`). Verdict: **OWNER DISPOSITION REQUIRED**, at
`edca50fe98efd734fb63f52ce051f84028f15ee0`. The review found no material product defect.

### 59-01

**Finding (verbatim, Assignment 59; heading "59-01 · MAJOR evidence gap · Blocks unconditional C3 acceptance"):**

D4-46 Assignment 58's adoption entry in PHASE-4-DECISIONS incorporates proposal §4.10 and LP-14b as amended, expressly including fourth assessment §8 items 1–8. Item 1 specifies BASE application-service reproduction. LP-14a identifies add or grouping, a second history writer and a role change. Item 2 requires corrected replay of the original actors.

C3UserAdministrationIT:417–528 reproduces the old SQL verbatim, with real PostgreSQL foreign-key locks, product ChangeRecorder calls, ordered administrator UUIDs, two named blocking edges and exactly one 40P01 victim. It uses a controller connection for the old check and a controlled archive_instance lock in place of the contested Phase 3 resource. The corrected replay uses real UserService.update and those same controlled history transactions. All three complete and the administrator result and attributed history are checked. Neither run drives an actual add/grouping unit of work. The old run also bypasses the old UserService. The probe history calls are observed through futures and transaction completion, without a full Phase 3 business-state oracle.

This is persuasive evidence of the cycle and removal of its incompatible lock edge. It does not independently demonstrate the specified end-to-end scheduling and transaction boundaries of the old application actors or their full corrected replay. The distinction matters because §11.5 already established a database-level characterization before the service-level gate was adopted.

**Recommended owner action.** Explicitly accept the controlled reproduction and corrected service evidence as sufficient for this specific gate if satisfied with that limitation. On that recorded disposition I recommend accepting the executable above and closing GAS-P4-003 within its administrator-check scope. Otherwise retain only the unmet service-schedule evidence requirement on the four configurations, including actual blockers, old 40P01, corrected participant completions and resulting state/history. No product redesign or repeat of unrelated successful tests is indicated. This review grants no execution authority.

**NOWAIT.** LP-14a separately lists the two-transaction NOWAIT characterization. It was omitted. The adopted ACC amendment incorporates the fourth assessment gate, which distinguishes that characterization from acceptance. The rejected alternative is not the implemented mechanism. The positive and negative NOWAIT probes below test row-lock compatibility, not that historical schedule. No separate acceptance blocker or rerun recommended for it.

**Builder response.** None. No code, test or evidence was changed or executed in response to this finding.

**Owner disposition (Assignment 60, 2026-12-25).** **CLOSED by owner-approved evidence substitution.** For this
gate only, the owner accepted the controlled reproduction of the old deadlock and the corrected service-level evidence
in `C3UserAdministrationIT` in place of the original application-service reproduction and replay requirement (fourth
assessment s.8 items 1 and 2; LP-14a). **That original requirement was not executed, and is not represented as
executed.** The limitation the finding describes stands as written. The finding text above is unchanged.

## Assignment 62: consolidated independent C4 implementation review

Report: `Gate-C-D4-46-Assignment-62-Consolidated-Independent-C4-Implementation-Review.md` (11,202 bytes, SHA-256
`d6cf0528a0fa9aa63382f6d863d28e2423e945d1253fecfd8ab0380228eaebae`). Verdict: **CORRECTIONS REQUIRED — MATERIAL C4
DEFECT**, at `718eea81a3f941468375942cd8cc4f078a7730da`. The owner accepted the review as completed independent work and
retained the verdict (D4-46 Assignment 63, which commissions one joint correction of 62-01 and 62-02).

### 62-01

**Finding (verbatim, Assignment 62; heading "62-01 · MAJOR · T-1 acquisition can outlive its scheduling lock · Blocks C4"):**

Architecture C §§5.1 and 5.4 define acquisition at token commit and require the writer to hold the operation advisory lock when acquiring. EffectOwnership.scheduled takes the correct file-operation key on a dedicated OperationLocks connection. acquireUnder then uses OwnTransactions on a separate DataSource checkout. The Held argument is retained for later handoff or cleanup. It is never used to establish continuing ownership during the acquisition transaction.

**Source-derived schedule.** Pause A after its token UPDATE before COMMIT. Its advisory backend ends. B can take that key while A's token transaction remains open. A can commit and return Acquired despite no longer holding the key at acquisition. B need not win the row race. The all-null CAS still excludes a second token, so this is not evidence of two committed owners. Contract trace T-d permits loss after acquisition during copying. It does not waive the explicit T-1 entry condition. Both ordinary and inserting acquisitions share the gap.

**Minimum closure.** Ensure successful T-1 commitment is conditional on holding the correct scheduling lock through acquisition, without a check-to-commit gap. Preserve T-2 treatment of genuinely uncertain commits. Demonstrate loss before mutation and after the CAS before commit, including inserting-form atomicity and legitimate successor progress. Do not impose continued advisory ownership after a valid acquisition. Control 3 deliberately bypasses scheduling to prove CAS exclusion and cannot establish this separate property.

**Builder response (Assignment 63).** Corrected at `9c05a159b2109766a041c4a5b341d57718c697c1`. The T-1 transaction,
ordinary and inserting, now runs in the database session that holds the operation's advisory lock
(`OperationLocks.tryLockSession` / `SessionHeld`, as for 55-01), and verifies there, before the insertion and the
compare-and-set, that the lock is held. If that session ends before COMMIT, PostgreSQL rolls the acquisition back before
another session can take the lock. No check is separated from the commit it authorizes. An unconfirmed COMMIT is still
settled by T-2. After a valid acquisition the token alone carries the ownership, as before.

**Evidence.** `C4EffectOwnershipIT`, `f62_01_…` (7 cases), with actual loss of the advisory backend: before the
transaction, before the compare-and-set, and after it but before COMMIT, each for both forms and each with a successor
that acquires and works; and loss after a valid acquisition. CI run 51889671398 (attempt 1) at `9c05a15` succeeded in
all four cells, with 969 tests per cell (464 unit and 505 integration).

**Status before Assignment 64 (superseded).** OPEN pending focused independent reverification and owner disposition.

**Independent reverification (Assignment 64).** Resolved, at `9c05a159b2109766a041c4a5b341d57718c697c1`. Report:
`Gate-C-D4-46-Assignment-64-Focused-Independent-C4-Reverification.md` (10,217 bytes, SHA-256
`6a0756bc7c3d707873bffff8144bb44f7a69a8629f5b9ce372cb371c6844967a`).

**Owner disposition (Assignment 65, 2026-12-25).** **CLOSED**, with corrected C4 accepted within its isolated development
scope. The finding text above is unchanged.

### 62-02

**Finding (verbatim, Assignment 62; heading "62-02 · BLOCKING · T-2 can grant authority from a late observation · Blocks C4"):**

Architecture C §5.4 T-2 and trace T-c require an undecided result if the exact backend is not absent within the bound. EffectOwnership.settle:252–285 returns a decision on a negative presence query **before** checking elapsed time. It checks time only on presence or observation error, then sleeps a full 50 ms. Neither pool acquisition nor the SQL call is bounded by the remaining budget.

**Source-derived counterexample.** With 20 ms configured, the first poll sees the attempted backend. It remains present at 20 ms and ends at 30 ms. The next poll after 50 ms observes absence. If the attempted token committed, settle returns RECORDED and acquireUnder returns Acquired. The same issue can settle or retry release too late. This example needs neither pool starvation nor database failure. The actual token may be correct, but T-2 requires referral rather than an affirmative decision in this schedule.

**Minimum closure.** Enforce a single monotonic absence deadline through connection acquisition, observation and polling. Do not accept absence first established after expiry. Bound waits and return undecided with the attempted tuple on expiry or inability to establish timely absence. Preserve no signalling, no effect and no resumed release authority. Cover acquire and release with disappearance just after expiry, delayed checkout or observation, and a timely positive control. The surviving-backend tests cover continuous presence, not this transition.

**Builder response (Assignment 63).** Corrected at `9c05a159b2109766a041c4a5b341d57718c697c1`. Each settlement has one
monotonic deadline covering connection checkout, both queries, the pauses between polls and the row readback. A
read-only helper thread observes, because a pool checkout cannot be bounded otherwise; the calling thread alone decides
and stops waiting at the deadline. A finding completed after it does not count, and a later one is discarded. The result
is then undecided, with the attempted backend: no authority, no effect and no release retry. No backend is signalled.

**Evidence.** `C4EffectOwnershipIT`, `f62_02_…` (14 cases), for acquisition and release: the backend ends just after the
deadline (committed and not committed); checkout, presence query or readback held up past it; and timely disappearance as
the positive control. Same CI run as 62-01.

**Status before Assignment 64 (superseded).** OPEN pending focused independent reverification and owner disposition.

**Independent reverification (Assignment 64).** Resolved, at `9c05a159b2109766a041c4a5b341d57718c697c1`. Report:
`Gate-C-D4-46-Assignment-64-Focused-Independent-C4-Reverification.md` (10,217 bytes, SHA-256
`6a0756bc7c3d707873bffff8144bb44f7a69a8629f5b9ce372cb371c6844967a`).

**Owner disposition (Assignment 65, 2026-12-25).** **CLOSED**, with corrected C4 accepted within its isolated development
scope. The finding text above is unchanged.

## Assignment 66: consolidated independent C5 implementation review

Report: `Gate-C-D4-46-Assignment-66-Consolidated-Independent-C5-Implementation-Review.md` (12,010 bytes, SHA-256
`69a334fd872581d0f8e11197f0ec0457ace636149cf586eb9354cf3773ffd7d5`). Verdict: **CORRECTIONS REQUIRED — MATERIAL C5
DEFECT**, at `e4e3807556429aa65176a787c3727d598527baf7`. The owner accepted the review as completed independent work and
retained the verdict (D4-46 Assignment 67, which commissions one joint correction of 66-01 and 66-02).

### 66-01

**Finding (verbatim, Assignment 66):**

**66-01 · MAJOR, blocks C5 · the latch does not order effect authorization and commit.** In data/ownership/AdmittedEffects.java:100–105 the last synchronized check returns inside the work callback. EffectTransactions.run still checks late discovery, OwnTransactions still returns through its transaction callback, and Spring still has to issue COMMIT. Pause after line 104, apply a confirmed mismatch on another thread, then resume. Even a COMMIT not yet requested can now be issued. Registration delays exit but cannot veto that decision. A latch during operation-row lock wait also permits entry to work at line 103 before the rollback check. The integration test latches *inside* work before the final check and misses both boundaries.

There is a related durable path at lines 57–65. After registration, T-1 can wait, then proceed after mismatch. EffectOwnership.acquireInserting (134, 163) inserts the operation and first history event with its token. A changed host observation can latch while the recorded READY binding still matches the old owner. Post-commit handback clears only the token. The ordinary acquisition test checks a pre-existing row's token and cannot establish absence of those inserts.

OD-4 allows safe completion of an irrevocably submitted decision, T-4 or checkpoint withdrawal. It does not authorize newly issuing a business commit after known mismatch. Require a defined ordering between mismatch and the last revocable decision for effect work and effect-bearing acquisition. If mismatch wins, prevent new work and roll back pending mutations. If commitment already won, preserve registration, fence and truthful settlement without further authority. Demonstrate both orders, including blocked entry, the final callback-to-commit gap and inserting T-1 with row/history assertions. No demand to undo a submitted COMMIT.

**Builder response (Assignment 67).** Corrected at `66674efb021915a797af4630d1529fa573ec3a06`.
- The last revocable decision is now taken immediately before COMMIT is requested, after the work and every transaction
  callback. It and the recording of a mismatch exclude each other. If the mismatch is first, COMMIT is not requested and
  the transaction is a known rollback.
- A mismatch found after that decision is recorded at once, without waiting, and cuts the connection of every COMMIT
  call under way before the mismatch report returns. A COMMIT not yet sent then cannot be sent.
- A COMMIT already sent may take effect. It is settled as it ended: by T-2 for an acquisition; for an effect transaction
  the outcome is reported as unknown unless it had been confirmed, and the token stays for recovery. The registration
  stays until the interval ends, so the process keeps its fence, and no further authority is given.
- This covers effect transactions and T-1 in both forms, including an inserted operation and its first history event.
  Work does not begin if the mismatch is found while the operation rows are awaited. T-4 and withdrawal are unrestricted.
- The commit request is made in C4's `OwnTransactions`, so C4 classes were extended. Used without a lifecycle, as in the
  C4 tests, they always permit.

**Evidence.** `C5AdmittedEffectsIT`, `f66_01_…` and `c5_latch_…`; `OwnTransactionsTest`; `EffectLifecycleTest`.
CI run 51911200698 (attempt 1) at `66674ef` succeeded in all four cells, with 1,174 tests per cell (607 unit and 567
integration); all 1,143 reviewed tests are retained.

**Status before Assignment 68 (superseded).** OPEN pending focused independent reverification and owner disposition.

**Independent reverification (Assignment 68).** **Not resolved; remains MAJOR and blocking**, at
`66674efb021915a797af4630d1529fa573ec3a06`. Preventing the COMMIT still depended on the connection being closed in time.
A holder of the commit decision that is paused, while the mismatch is recorded and closing the connection fails, can
still send COMMIT afterwards. Report:
`Gate-C-D4-46-Assignment-68-Focused-Independent-C5-Reverification.md` (9,042 bytes, SHA-256
`cf82379fd9b660ae4b3fc8f12ab67cea8575182ff93662bc9944f4ecefe14423`).

**Owner disposition (Assignment 69, 2026-12-26).** **Remains OPEN and blocking.** The owner adopted the OD-4 governing
supplement (`PHASE-4-DECISIONS.md`, 2026-12-26), which changes the requirement: a commit authorized before the mismatch
may be sent after it. The Assignment 68 finding is not represented as technically disproved.

**Builder response (Assignment 69).** Implemented at `82a8123767d72ce690ecae725039b24dc5247a91`.
- One decision, made after the work and every callback before the commit and serialized with the mismatch latch, is the
  final commitment authorization. It exists only as the return of a call made by the committing transaction itself,
  immediately before that transaction's single JDBC COMMIT, so it cannot be transferred or used again.
- Mismatch first: COMMIT is not requested, and the transaction rolls back. Authorization first: that one COMMIT may be
  sent, and is settled as it ended. The mismatch is recorded at once and neither waits nor touches a connection.
- The connection cutting of Assignment 67 is removed. Closing a connection is cleanup only.
- **Found by the builder and corrected with it:** the Spring transaction manager restores auto-commit after a
  transaction, and the PostgreSQL driver then commits whatever is still open. A statement run by a callback after
  completion, or a transaction whose rollback had failed, could have been committed without authorization. It is now
  rolled back first; a connection that can be neither rolled back nor closed is not used again by the manager.
- **Supplement E:** a host or process that contradicts the admitted identity is recorded before the check queries the
  database (`EffectLifecycle.check`).

**Evidence.** `OwnTransactionsTest`, `EffectLifecycleTest` and `C5AdmittedEffectsIT`, `a69_...` and the retained
`f66_01_...`. CI run 51927504452 (attempt 1) at `82a8123` succeeded in all four cells, with 1190 tests per cell (616 unit and
574 integration). The controls of the former requirement that were replaced are listed in the Assignment 69 record.

**Status before Assignment 70 (superseded).** OPEN pending focused independent confirmation and owner disposition.

**Independent confirmation (Assignment 70).** The explicit authorization path **meets** the amended OD-4 ordering rule.
**66-01 remains OPEN, MAJOR and blocking** for a residual at `82a8123767d72ce690ecae725039b24dc5247a91`, "cleanup can bypass
authorization": if a refused T-1 can be neither rolled back nor closed, the advisory lock still returns its connection to
the pool, and a later borrower that enables auto-commit can commit the rejected token, operation and history. Report:
`Gate-C-D4-46-Assignment-70-Focused-Independent-OD-4-Commitment-Boundary-Confirmation.md` (10,274 bytes, SHA-256
`60f98dca4a40d571e5b74c540c137699bb60f5a9bedd4237e6d349c65833b297`).

**Owner disposition (Assignment 71, 2026-12-26).** Assignment 70 is accepted as completed independent work. Only the
residual is to be corrected. Losing pool capacity, or a controlled shutdown, is preferable to reusing such a connection.

**Builder response (Assignment 71).** Corrected at `3ec19aba4069ae7dd6d74bd192e70e588b4518ee`.
- `OwnTransactions` reports a connection that could be neither rolled back nor closed to the operation lock that owns it.
  This is permanent: the lock runs no further work and no unlock on it, and does not close it.
- HikariCP is asked to evict the entry. If it cannot, the checkout is never returned, so the pool cannot lend it again.
- Neither is treated as the end of the database session. T-2 still decides from the attempted backend only.
- `OperationLocks` also excludes a connection left out of auto-commit by any transaction manager, and one whose unlock
  failed.

**Evidence.** `ContaminatedConnectionTest`, `a71_...` (18 cases, real HikariCP 7.0.2, synthetic driver). Against the code of
`82a8123` the rejected token, operation and history are committed, as Assignment 70 described. CI run 51937018045
(attempt 1) at `3ec19ab` succeeded in all four cells, with 1,208 tests per cell (634 unit and 574 integration); all 1,190
reviewed tests are retained. Limitations are listed in the Assignment 71 record.

**Status before Assignment 72 (superseded).** OPEN pending focused independent confirmation of the containment and owner
disposition.

**Independent confirmation (Assignment 72).** The residual is contained at `3ec19aba4069ae7dd6d74bd192e70e588b4518ee`.
Report: `Gate-C-D4-46-Assignment-72-Focused-Independent-Connection-Containment-Confirmation.md` (8,978 bytes, SHA-256
`4e08b74adf0f36f5c647aef960b5bfeaeaab58e66f94850c63bcb5cd7e9071a9`).

**Owner disposition (Assignment 73, 2026-12-26).** **CLOSED**, under OD-4 as supplemented and the containment correction. C5
is accepted at that commit within its isolated development scope. The finding text above is unchanged. The separate risks
the confirmation names are GAS-P4-038 and GAS-P4-039 in `issues.md`.

### 66-02

**Finding (verbatim, Assignment 66):**

**66-02 · MAJOR, blocks C5 · a positive identity change can be discarded.** RuntimeAdmission.java:111–128 collects host and process values but returns only problems on partial failure. EffectLifecycle.apply compares prior identity only on a complete Admitted decision. Admit H1/P1 with an open interval, observe H2 while schema access is unavailable, or observe P2 with the host unreadable and otherwise matching database state. Neither changed fact reaches the lifecycle. It clears current without latching. AdmittedEffects.run checks only the latch, so an existing interval can issue an effect once its connection works, even before another check. A later normal check can erase the incident. The existing mixed test preserves an OFFLINE observation with unreadable host, the opposite direction.

Require every established host/process contradiction against the admitted identity to latch even with another missing predicate. Exercise both mixed cases with an open interval, attempted work, subsequent matching observations and controlled exit. Retain a purely unavailable control with no contradiction. No additional identity source is needed.

**Builder response (Assignment 67).** Corrected at `66674efb021915a797af4630d1529fa573ec3a06`. A check that is not
admitted now reports the identity facts it did establish: the observed host, the own process, and the host the database
is bound to. If any differs from the admitted identity, the lifecycle records a mismatch, which stays final whatever
later checks find. A missing fact contradicts nothing, so pure unavailability still only suspends new intervals. No
identity source was added.

**Evidence.** `C5AdmittedEffectsIT`, `f66_02_…` (changed host with the schema unavailable; changed process with the host
unreadable; unavailability alone); `EffectLifecycleTest` and `RuntimeAdmissionTest`, `f66_02_…`. Same CI run as 66-01.

**Status before Assignment 68 (superseded).** OPEN pending focused independent reverification and owner disposition.

**Independent reverification (Assignment 68).** Technically resolved, at
`66674efb021915a797af4630d1529fa573ec3a06`. Report:
`Gate-C-D4-46-Assignment-68-Focused-Independent-C5-Reverification.md` (9,042 bytes, SHA-256
`cf82379fd9b660ae4b3fc8f12ab67cea8575182ff93662bc9944f4ecefe14423`).

**Owner disposition (Assignment 69, 2026-12-26).** **CLOSED** on its independently established technical resolution. C5
is not accepted by this. The finding text above is unchanged.

## Assignment 80: consolidated independent C9 implementation review

Report: `Gate-C-D4-46-Assignment-80-Consolidated-Independent-C9-Ingest-and-Repair-Review.md` (11,577 bytes, SHA-256
`0e45319e58af3ae7024c7dd894a5b512a080f9fdfc84f03192fc071dfd318081`). Verdict: **CORRECTIONS REQUIRED**, at
`d1d0514d77213f201e79891f1c8e57935928ba33`. Owner disposition (Assignment 81, 2026-12-27): accepted as completed
independent work, verdict retained; both findings are to be corrected together, followed by one focused confirmation.

**Builder response common to both (Assignment 81).** Corrected at `4f0a62b8cea042c7c8273587f57e611fbb39811d`. Every required force and flush of the converted
work now goes through `OperationEffects.Work`. If one does not return, the interval keeps its token until it ends,
whatever succeeds later. This record is separate from that of unsettled effects, which a later action at the same path
still settles. An architecture rule keeps the converted classes from forcing, flushing or preparing directories
directly. The ordinary product behaves as before.

### 80-01

**Finding (verbatim, Assignment 80):**

**80-01 · MAJOR, blocks C9 · Failed staging durability can be forgotten.** IngestionService.write:347–349 forces the staged bytes and settles the directory. If either throws IOException, receive:285–297 takes the same abandonment route as a short input. OwnedOperationEffects:135–143 has left the path unsettled. After a successful ABANDONED transaction, StagedUploads:22–26 deletes and flushes that same path. The successful second storage call removes the only marker. With cleanup recorded, close:174 can release the token. This affects repair uploads too.

A confirmed removal supports recording removal. It does not satisfy §5.5 C-1's explicit retention on failed force or flush. Recovery sees a free operation with no indication from ownership that storage failed. The short-input control never reaches force and cannot distinguish these outcomes. **Closure** requires retaining failed durability independently of later same-name cleanup. Demonstrate failed file force and failed directory flush separately with subsequent successful cleanup, no release or ordinary reacquisition, alongside clean short-input and late-receiver controls. No need to prohibit ordinary settled discards.

**Builder response (Assignment 81).** The force of the staged bytes and the flush of the staging directory are recorded
as above, so the removal that follows can be recorded as cleaned but no longer releases the token. An upload that was
only too short never needed to be durable, and still releases after its removal.

**Evidence.** `C9IngestRepairIT`, `a81_80_01_...`, for uploads and repair uploads; the negative control forgets failed
durability, as the reviewed code did, and releases. CI identities are in the Assignment 81 record.

**Status before Assignment 82 (superseded).** OPEN pending focused independent confirmation and owner disposition.

**Independent confirmation (Assignment 82).** Closed at the implementation gate, at
`4f0a62b8cea042c7c8273587f57e611fbb39811d`. Report:
`Gate-C-D4-46-Assignment-82-Focused-Independent-C9-Durability-Confirmation.md` (7,857 bytes, SHA-256
`646a2e25067d193a45cdcb8ef7f0247bd8f75812d0a44ae363c18501e95ffcd2`).

**Owner disposition (Assignment 83, 2026-12-27).** **CLOSED.** C9 is accepted within its isolated development scope. The
finding text above is unchanged.

### 80-02

**Finding (verbatim, Assignment 80):**

**80-02 · MAJOR, blocks C9 · Promotion misses namespace settlement.** OperationProcessor.promote:259 calls ManagedVolume.prepare directly. It can create a missing path component (ManagedVolume:183, SafeFiles:183–186). On Linux a successful mkdir followed by a failed parent flush reaches ioProblem, which notes failure or waits for the volume. Work closes with no unsettled entry for this effect. A fresh worker can find the directory already present, skip that parent flush and proceed. Flushing the leaf after copying does not establish durability of the ancestor entry. This is promotion-time work, separate from administrative volume initialization.

Also, createOwned:210–215 observes CREATE_NEW and records target_created in the claim EDT before the first target-parent flush at :351. SafeFiles.createExclusive only opens the channel. A claim protects accountability, but the Linux namespace outcome required before reliance by that EDT is still outstanding. A later copy failure normally retains ownership and limits exposure. **Closure** requires covering effectful preparation under the same authority and failure tracking, establishing required namespace results before relying on them, preserving exclusive creation, claim ordering, channel cleanup and retention on uncertain creation. Demonstrate the ancestor failure with retry refused and the target-parent failure before claim credit, plus normal success. Windows retains the contract's returned-call limit. No new durability subsystem is indicated.

**Builder response (Assignment 81).**
- Each directory of the target path is prepared as an effect of the operation, under its authority. The entry of a
  directory that is already there is flushed as well, because its creator may not have done so.
- The new copy's name is flushed after the exclusive create and before the claim is recorded. If that fails, the claim
  rolls back, the channel is closed and the token stays.
- A copy found from an earlier attempt, and any copy about to be published, is forced and all names down to it are
  flushed before a record relies on it.
- On Windows, flushing a directory remains a no-op and nothing more is claimed.

**Evidence.** `C9IngestRepairIT`, `a81_80_02_...`: each of the eleven required outcomes of a promotion fails in turn. The
negative control releases, and a fresh worker publishes. `ArchitectureTest` and `SafeFilesTest`, one test each. CI
identities are in the Assignment 81 record. The same weakness in the ordinary product is GAS-P4-043 in `issues.md`.

**Status before Assignment 82 (superseded).** OPEN pending focused independent confirmation and owner disposition.

**Independent confirmation (Assignment 82).** Closed at the implementation gate, at
`4f0a62b8cea042c7c8273587f57e611fbb39811d`. Report:
`Gate-C-D4-46-Assignment-82-Focused-Independent-C9-Durability-Confirmation.md` (7,857 bytes, SHA-256
`646a2e25067d193a45cdcb8ef7f0247bd8f75812d0a44ae363c18501e95ffcd2`).

**Owner disposition (Assignment 83, 2026-12-27).** **CLOSED.** C9 is accepted within its isolated development scope. The
finding text above is unchanged.

## Assignment 86: consolidated independent C11 preservation-window review

Report: `Gate-C-D4-46-Assignment-86-Consolidated-Independent-C11-Preservation-Window-Review.md` (13,581 bytes, SHA-256
`0cacee600b8af81b111a05ec513b684e44bf126e2fdb8ba3c88d5be4c5c2cc20`). Verdict: **CORRECTIONS REQUIRED**, at
`e0e053a36ca668e46e6a6d48f18430a7ab10096c`. Owner disposition (Assignment 87, 2026-12-27): accepted as completed independent
work, verdict retained; 86-01 is to be corrected in one bounded correction, followed by one focused confirmation. The review's
other determinations are kept.

### 86-01

**Finding (verbatim, Assignment 86):**

**86-01 · MAJOR · Blocks C11 Group 3 closure**

**A new decision after rollback can use obsolete physical evidence.** OD-2 as adopted at 2052aaba743235b2fc9310707be068b8407d800a requires each attempt to establish applicable authorization and lock membership again. The operation token excludes competing governed work on that operation. It does not certify continued volume availability, absence or object identity. The following is a source-derived schedule, not an executed fault.

1. UnresolvedObjects.closeIfVerifiedAbsent:377–390 establishes absence once, before BoundedAttempts. A late participant can force a complete rollback. On rediscovery the path may be occupied again or the volume may no longer permit verification. The new attempt locks the operation population, content and unresolved row and checks for a pending move. It never probes again. It can resolve ABSENT and retire the generation as MISSING despite the loss of the only physical basis for closure.
2. QuarantineMoves.settle:328–373 captures the outcome before the retry loop. After rollback, record rechecks database claims and generation restrictions, but never rechecks the two endpoints. For example, after a verified arrival and a late-participant rollback, a missing or substituted destination can still receive QUARANTINED credit. The transaction can release source claims and close the unresolved record. A both-absent decision is similarly reused.
3. OperationProcessor.quarantineSuperseded:905–935 captures presence and identity outside the legacy retirement loop. The next attempt can still retire from that old observation even though it rereads the pending generation.

The consequence is a durable disposition that can misidentify the location of accountable bytes or extinguish an unresolved obligation. This concerns a fresh decision after known rollback, beyond the accepted unavoidable gap between a final filesystem check and a database write. The late-claim controls deliberately construct changed populations. They do not show that ordinary planning creates those overlaps, or that changed storage is revalidated on retry.

**Minimum closure.** Retain the three-attempt limit and existing operation authority. For each renewed decision, re-establish the specific physical predicate with the current volume, records and participating population, or stop pending for fresh reconciliation. Require verified absence for absence credit, the intended verified arrival with source absent for move credit, and current presence/identity for retirement. Do not repeat a rename, infer success from existence, or retry an unknown outcome. Keep failure messages factual. In particular OperationAdminService:242–244 can say “nothing was moved” after an interrupted move actually renamed the file and a subsequent flush failed.

**Discriminating evidence.** Force one late-member rollback, then separately restore an absent source, replace or remove the destination, make the volume unverifiable and change a pending-generation object. Verify no stale closure, false event, premature claim release or second rename. Pair with unchanged evidence permitting completion, three conflicts staying pending, and failed flush or unknown COMMIT retaining exclusion. Existing tests cover several positive and refusal cases separately.

**Builder response (Assignment 87).** Corrected at `655ac6dde5773545ccf11a0e1665594fc317f86f`. The common cause was that the
evidence was gathered before the bounded repetition and outlived a rollback. Now it lives no longer than one attempt.
- Each attempt examines the objects itself. In its transaction, after the locks and the check of the operations taking part, it
  probes them again: the volume's identity, and verified absence or the same object. If that fails, the transaction rolls back
  and there is no further attempt; the work stays pending.
- **Closing on absence:** verified absence in each attempt and again in its transaction.
- **Quarantine settlement:** in each attempt the source is verifiably absent, the destination holds the recorded object (size
  and SHA-256; for an attested object also its time) or nothing, and both directories are flushed again. Nothing is moved again.
- **Pending generations:** each attempt decides from what is there then. A change after that leaves the generation pending.
- **Messages:** a failure says that this attempt moved nothing, that the object was moved but the move is not settled, or that
  neither is established. "Nothing was moved" is gone, also where both ends of an interrupted move are occupied.
- The limit of three attempts, the ownership rules and the treatment of an unknown COMMIT are unchanged.

**Limit.** The bytes are hashed in each attempt, before its transaction. Under the locks the object's attributes are compared
(size, times, file key, type), as the integrity checks do. A replacement in between that keeps all of these is not detected.

**Evidence.** `C11QuarantineAdministrationIT` and `C10OrdinaryDurabilityIT`, `a87_86_01_...` (57 cases). Against the reviewed code
(`c4a1d24622dac8c0735299ebf9b12cfbb1995217`, tests only) 49 of them fail on both Linux cells; the other 8 are controls of
behaviour that was already right. CI identities are in the Assignment 87 record.

**Status before Assignment 88 (superseded).** OPEN pending focused independent confirmation and owner disposition.

**Independent confirmation (Assignment 88).** Closed at the implementation gate, at `655ac6dde5773545ccf11a0e1665594fc317f86f`. Report:
`Gate-C-D4-46-Assignment-88-Focused-Independent-C11-Physical-Evidence-Revalidation-Confirmation.md`
(9,696 bytes, SHA-256 `98a3583c3dafa0b8a1eb970997bf13649363f0dbd650abf63ad5baae93fa220f`).

**Owner disposition (Assignment 89, 2026-12-28).** **CLOSED.** C11 is accepted within its released scope, and the limit stated
above is accepted within the adopted operational trust assumptions. The finding text above is unchanged.

## Assignment 90: consolidated independent C12 reclaim, recovery and destruction review

Report: `Gate-C-D4-46-Assignment-90-Consolidated-Independent-C12-Reclaim-Recovery-and-Destruction-Review.md` (14,026 bytes, SHA-256
`e5129f66a26e65d09a13b163ed7a3ed9dd449fe63aecbf56dd1b52361caa5d14`). Verdict: **CORRECTIONS REQUIRED**, at
`b979ce9377556e15cb0cdb528ffdaba538db2e33`. Owner disposition (Assignment 91, 2026-12-29): accepted as completed independent work,
verdict retained; 90-01 is to be corrected in one bounded correction, followed by one focused confirmation. The review's other
determinations are kept, and the destruction component of GAS-P4-044 is closed independently of 90-01.

### 90-01

**Finding (verbatim, Assignment 90):**

**90-01 | Major | Owned destruction can exhaust its own pool**

**A valid history alone can prevent removal indefinitely.** FileOperationRepository.writersOfContent selects every non-DESTROY operation for the content without a state filter. DestructionProcessor:102–113,150–171 includes finished writers in owned mode. For example, one ingest and eight terminal repairs retaining that content ID, plus DESTROY, require ten sessions. No concurrent writer, failed storage or uncertain token is needed.

- IsolatedPreservationHarness:90 uses a ten-connection pool. OwnedOperationEffects:330–352 takes each additional operation separately. EffectOwnership:195,233,287,306 and OperationLocks.tryLockSession reserve a connection per successful interval until it ends. The last acquisition can commit on its own session. All ten are then occupied.
- The next independent transaction (including record at DestructionProcessor:124–136) cannot borrow a connection. With another writer even acquisition cannot finish. The pool's ten-second borrow timeout cannot make this thread return its own sessions while it waits. The exception can bypass the ordinary busy refusal. Intent has the same scaling exposure through FileService:297–325 and OwnedOperationEffects.join with many unfinished writing repairs.
- Release itself borrows before interval.end (EffectOwnership:460). At saturation cleanup can time out and withdraw while leaving a durable token (OwnedOperationEffects:197–205). Same-process reclaim correctly refuses. Even successful later exclusion cannot reduce the historical population. This is a source-derived progress failure, with no demonstrated unauthorized deletion. No reproduction was executed.

PHASE-2-AUDIT-CORRECTIONS.md:103 and RepairLockPoolIT already distinguish visible refusal from pool exhaustion. Ordinary grouped advisory locking avoids this pattern. Its passing control does not exercise the isolated implementation. Including terminal history makes this more than transient contention.

**Minimum closure.** Bound simultaneous session use independently of participant count, leaving capacity for work, settlement and cleanup. Preserve complete participation, advisory authority through acquisition/reclaim, ordered token checks, independent commit handling and retention on uncertainty. Simply increasing the pool, skipping finished claimants or clearing unresolved tokens cannot establish closure. Demonstrate isolated intent and removal with six idle repairs in a small pool and terminal history at and above ten total participants in the present pool. Require healthy completion and capacity for other work, safe live/busy/late refusal and retry, no self-timeouts, leaks or avoidable stranded tokens, and continued retention on failed flush and unknown commit. Focus reverification on this shared boundary and affected regressions.

**Builder response (Assignment 91).** Corrected at `0a20d254f3b1311fe469939f44353b06d19f088a`. The common cause: each participant took its
advisory lock on a pooled connection of its own and kept it for the whole work, beside the connection the work itself needs.
- **One session for each piece of work.** `OperationLocks.LockingSession` holds any number of operation locks in one database
  session, like the existing grouped lock, but each is taken, verified and released separately. Intent, removal, `applyWith`,
  `applyToContent` and all acquisitions and reclaims of one piece of work share it.
- **Bound: two connections for each piece of work,** whatever the number of participants: one for the locks, one for the current
  transaction, read, release or settlement. Fixed exceptions: a nested piece of work on another operation adds one session, and an
  abandoned T-2 observer can keep one connection until its deadline.
- **Authority is unchanged.** Every acquisition and reclaim still commits in the session that holds that operation's lock, verified
  there. Afterwards the token alone carries ownership (contract s.5.4.1). No participant, history or unresolved token is left out.
- **Same operation twice.** PostgreSQL grants a lock again to its own session, so the shared session refuses that itself.
- **A session in an unknown state** is excluded with all its locks, as before for one lock. The tokens keep the exclusion; what is
  taken next uses a new session.

**Limit.** The bound is for one piece of work. Several workers at once can still fill a small pool, as before; that does not depend
on history.

**Evidence.** `C12ConnectionBoundIT` and `ContaminatedConnectionTest`, `a91_...`. Results and identities are in the Assignment 91
record.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46
Assignment 93, 2026-12-29) after the focused independent confirmation, Assignment 92: `Gate-C-D4-46-Assignment-92-Focused-Independent-C12-Connection-Resource-Confirmation.md` (8,534 bytes, SHA-256
`d3714aed10f45a98fd3774fc715af710eafb7da2d18ba29bbabe5038638a78f6`), at
`0a20d254f3b1311fe469939f44353b06d19f088a`.

## Assignment 94: consolidated independent C13 maintenance and deployment review

Report: `Gate-C-D4-46-Assignment-94-Consolidated-Independent-C13-Maintenance-and-Deployment-Review.md` (15,053 bytes, SHA-256
`64945d84f64232d7b4c139b47d5112565f7336d22086012a5afa82430b881259`). Verdict: **CORRECTIONS REQUIRED**, at
`834ee192746879029bd6397a6a669217af68c579`. Owner disposition (Assignment 95, 2026-12-29): accepted as completed independent work, verdict
retained; 94-01 to 94-04 are to be corrected together in one bounded correction, with one focused confirmation recommended. The review's other
determinations are kept.

### 94-01

**Finding (verbatim, Assignment 94):**

**94-01 | Reopening cannot distinguish interrupted entry from interrupted exit**

Maintenance.run, enter and reopen (133–162, 223–252, 629–663). Start from completed READY/A. Freeze and close runtime login for the next maintenance. If producer exclusion fails or the tool stops before ENTER_OFFLINE, A and its matching digest remain. A fresh reopen accepts those facts, installs artifacts, configures credentials, can restore LOGIN and unfreeze without finishing exclusion, drain or validation. Contract §6.6 instead requires M-4 through M-6 with a new attempt. The same check cannot distinguish a restored READY copy on the same host with matching IDs and privileges. It never compares the receipt's database or archive identity or the target schema. c13_12 covers OFFLINE and changed-host restoration. c13_09 covers a missing receipt. Neither distinguishes this valid but inapplicable receipt.

**Minimum:** require affirmative evidence that X-3 is pending for this exact validated exit and target. Serialize competing entry/reopen decisions through the external actions. If provenance is ambiguous, require full entry and validation. Preserve genuine X-2/X-3 recovery without replaying READY. Contrast interrupted entry, completed prior exit, same-host restore, wrong target build and each authentic partial exit. Demonstrate no inappropriate LOGIN or unfreeze.

**Builder response (Assignment 95).** Corrected at `9a7b7809bd8950696cdff9838f5216fc76180365`. The common cause: the database says that an installation was validated, never that
its reopening is still due.
- **An exit is noted on the host.** Before the READY COMMIT, the protected attempt record receives the complete transition and its
  target: database (server identity and OID), schema version, digest of the migration corpus, and executable. That note is the
  pending exit. Reopening requires it and, in the database, exactly that receipt and state, the configured archive, installation and
  host, the same target, a validated current schema and the adopted privileges. Otherwise complete maintenance is needed.
- **Entry ends it first.** Before the freeze, an entry closes any pending exit durably. An entry that stops at any later point leaves
  nothing to complete, whatever receipts exist.
- **One at a time.** Entry and reopening both take the attempt record for their process, until it ends, before anything else. So no
  action of the one, on the host or in the database, can fall between a decision and an action of the other. The advisory lock and the
  row lock at the opening of the role stay.
- **Recovery** repeats nothing that is noted as done, and writes no READY again. If the exit had opened the role and it is closed now,
  somebody closed it: refused.
- The record belongs to the host, not to a checkpoint of database and storage. No controller state was added to the database.

**Limit.** A restore of the whole server's files keeps the OID. If such a checkpoint was taken after READY committed and is restored
while that same exit is still pending, it is indistinguishable here. A restore is followed by maintenance, not by completing an exit.

**Evidence.** `C13CorrectionsIT`, `C13ExitEvidenceIT`, `C13MaintenanceProcessIT`, `a95_01_...`.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

### 94-02

**Finding (verbatim, Assignment 94):**

**94-02 | Incomplete transition and migration evidence**

Maintenance.attempted records a backend and descriptive name (351–362). It does not supply the host with the pre-generated receipt ID and complete expected transition under §§7.4 and 9.2. decided (327–340) checks ID, attempt, kind and current singleton but omits the receipt's actual old/new fields. For instance, a READY receipt with a different digest and the expected singleton can be classified committed after lost acknowledgement. The later reopen guard can stop login but cannot make that classification true. Bootstrap settlement compares archive and receipt IDs without establishing the required change-history entry. A reused OFFLINE attempt is not generally checked against its originating SEED or ENTER_OFFLINE evidence.

Maintenance.recordMigrated (427–449) uses the highest SEED/MIGRATED final version across attempts. A receipt ahead of actual history takes the same return as equality. Its unknown-result lookup checks attempt and final version alone. Thus contradictory evidence can suppress reconciliation and pass through to READY. Separately, bind accepts BEHIND before SchemaMigrator.status reaches validateWithResult. An older schema with a bad applied checksum and pending migrations can reach freeze, drain and OFFLINE before Flyway's later validate-on-migrate protection. c13_11's checksum control starts current. No independent exact applied-prefix/order check was found. This is not a claim that Flyway commits a bad checksum.

**Minimum:** preserve the exact attempted tuple in the existing protected attempt record. Match kind-specific atomic evidence on recovery, including SEED, initialization history, rebind pairs and READY digest. Reject contradictory attempt origins and checkpoints. Validate the supported applied prefix before consequential entry and again under exclusion, reconciling only genuine gaps from validated history. Exercise conflicting same-ID payloads, wrong or missing origin, ahead and absent aggregate receipts, behind-but-invalid history and lost acknowledgements. Preserve native history as migration authority.

**Builder response (Assignment 95).** Corrected at `9a7b7809bd8950696cdff9838f5216fc76180365`.
- **What is attempted** is noted completely before its COMMIT: receipt ID, attempt, kind, state before and after, every column of the
  receipt, and the target. SEED is noted before the control migration runs.
- **What is found** (`MaintenanceEvidence`) must be exactly that, value by value, with the expected state; an initialization also needs its archive row and
  its one change-history entry. "Not committed" needs the state as before and no other receipt for the same step. Anything
  else is a contradiction and stops. The release of a former owner's token is decided by the token and its event together.
- **Every bind,** before any effect and again under exclusion, checks that each attempt has exactly one beginning (SEED or
  ENTER_OFFLINE), that an OFFLINE attempt has not reached READY, that binding, archive and initialization agree, that receipts
  are those this host noted, and that SEED and the MIGRATED receipts follow one another through versions in the
  native history. A receipt ahead of the history is refused; only missing ones at the end are reconciled.
- **The applied prefix** is validated at the same two points and around each migration run (`SchemaMigrator.validatedStatus`): the
  versions in their order, and Flyway's own validation with only pending migrations left out. `status()`, D-2 and C8 are unchanged.

**Limit.** On a host that did not make the attempts (after a rebinding) there are no notes to compare; the receipts must then agree
with one another, the state and the history.

**Evidence.** `C13CorrectionsIT`, `C13ExitEvidenceIT`, `a95_02_...`; `c13_04` and `c13_32` for the lost acknowledgements.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

### 94-03

**Finding (verbatim, Assignment 94):**

**94-03 | Historical own-copy classification lacks a positive target witness**

HistoricalAdmission.roles (416–432), unresolvedObject and reference. W1 under §§8.3–8.6 requires an operation's own copy. The predicate accepts a writer, matching volume, OPERATION_COPY, null generation field and a canonical path naming the same content. It never relates the path's generation to that operation's target. Consider a repair committed at generation 2 and a U naming that repair and content at an otherwise unreferenced generation 99 on the same volume. The W1 branch succeeds. There need be no owner, competing plan or alias there. The synthetic reference keyed by operation and U path does not require a corresponding target. V0019/V0020 do not establish this relational witness. A missing witness can therefore yield no finding and permit READY.

**Minimum:** establish the accepted W1 target relation or refuse as UNPROVED. Do not infer an old target from a content UUID or absence of a conflict. Retain separately witnessed historical relationships and the distinct W_Q rule. Contrast valid W1, unrelated same-content paths, unsupported private targets and settled rows through classification and the full READY gate. Retain legitimate repeated repairs and W2/W3. No historical rewriting or operational resolution.

**Builder response (Assignment 95).** Corrected at `9a7b7809bd8950696cdff9838f5216fc76180365`. An OPERATION_COPY record is an operation's own copy only at a location that a record names as
that operation's target: its present target, or the source of one of its own-copy quarantine entries, which is the target at that time
(W_Q) and is itself examined. The form of the path, the content, the volume and the absence of others count for nothing. Everything
else is UNPROVED, open or settled, and a record without the relation is no longer joined to its operation in the alias check. W2, W3 and
W_Q are unchanged. No record is rewritten.

**Consequence.** An operation that left an unresolved copy, was retried and got another target has no such record of the first one
(contract s.8.6: the old target snapshot of a W1 record cannot be known). The accepted product can produce that history, and the
archive is then refused even if the object was resolved since. The retained derivation (proposal s.5.10.6, fixture AA-11q) would have
admitted it on the writer's form alone; finding 94-03 and s.8.3, s.8.5 and s.8.6 of the contract exclude that.

**Evidence.** `C13ExistingArchiveIT`, `a95_03_...`.

**Status.** **CLOSED** by the owner (D4-46 Assignment 97, 2026-12-29) after the focused independent confirmation, Assignment 96 (identified below).

### 94-04

**Finding (verbatim, Assignment 94):**

**94-04 | Exact privilege validation misses delegation and indirect authority**

AdoptedGrants.roleProblems and privilegeProblems (94–196) compare ordinary effective privileges, but the grantability query inspects relation ACLs only. Database CONNECT, schema USAGE and authorized column UPDATE with grant option can have the same compared names and operations. The database comparison discards grantability and the column and schema checks do not test it. These additional delegation rights can survive reopening. The owner-rights function check is limited to routines defined in gas. It does not establish the rights of reachable routines elsewhere, including trigger targets on gas objects. The test changing a gas function's security mode covers only the local case.

**Minimum:** verify nondelegability across every adopted ACL level, and constrain reachable privileged functions and trigger targets to the approved execution boundary. Refuse unresolved effective authority before READY and reopening. Distinguish otherwise identical grantable privileges and external privileged dependencies in disposable controls. Keep the adopted administrative powers unchanged. No general privilege expansion or unrestricted cluster audit is needed.

**Builder response (Assignment 95).** Corrected at `9a7b7809bd8950696cdff9838f5216fc76180365`. The allocation and the administrative powers are unchanged; only the verification is stricter.
- **Nothing may be passed on:** grant options are found on the database, schemas, relations, columns, sequences and routines.
- **Nothing outside the schema:** any direct privilege of the runtime role on another object of the database, access to a relation
  elsewhere through PUBLIC, an executable owner-rights routine elsewhere, or a server routine that is reserved for administrators.
- **What runs without being called:** every trigger of the schema must run a function of the schema, owned by the administrative role;
  rules are refused. A foreign trigger function is refused whether or not it runs with its owner's rights.

Maintenance puts right what it grants itself (schema, relations, columns, sequences). Everything else refuses READY and reopening.

**Limit.** This is not an audit of the cluster. What a function body of the schema does is vouched for by the approved migration.

**Evidence.** `C13PrivilegesIT`, `a95_04_...`; `c13_20` to `c13_23` and the `*RuntimeRoleIT` suites for the unchanged allocation. The
fixture of `c13_09_aReceiptOfAnotherStateIsAContradictionAndStops` now has its interfering function in the schema: elsewhere, it is refused earlier.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

## Assignment 96: focused independent confirmation of 94-01 to 94-04

Report: `Gate-C-D4-46-Assignment-96-Focused-Independent-C13-Correction-Confirmation.md` (11,003 bytes, SHA-256
`808e2764ee235bc457c70be8cc7bb8cfa838ff4cfd722340721f7b4912a3d773`), at `9a7b7809bd8950696cdff9838f5216fc76180365`. Verdict: owner disposition
required, a material blocker remains. Owner disposition (Assignment 97, 2026-12-29): accepted as completed independent confirmation work. **94-03: CLOSED.** 94-01, 94-02
and 94-04 stay OPEN for the residuals below; what the confirmation found resolved in them stays resolved. The texts above are not changed.

### 94-01, residual

**Independent determination (verbatim, Assignment 96):**

The original stale READY path is corrected. Maintenance.run holds the protected record and closes the pending exit before freeze. Reopening holds the same exclusion through external actions. A pending READY must match the actual receipt, singleton, configuration, host, database identity and OID, executable, schema and corpus digest. Seven partial exits resume without another READY. Process controls distinguish record exclusion from the installation fence.

**Residual.** Contract §6.6 requires reading actual artifact, configuration, LOGIN and unit state on recovery. Maintenance:712–779 skips ARTIFACTS and CREDENTIAL solely on Exit.done. MaintenanceHost defines these as actions noted done. Its configuration exposes installation and archive IDs, and executable identifies the tool. Neither establishes the currently installed launch artifact or credential selection. If either earlier result ceases to hold across interruption, the same tool and intact record can still progress to LOGIN and unfreeze. LOGIN itself is rechecked. The synthetic seven-point control verifies call order with unchanged earlier results.

**Minimum closure.** Require fresh confirmation of already-noted launch and credential postconditions before relying on them, through the existing host boundary. Refuse or safely re-establish discrepancies before proceeding. Demonstrate changed and unverifiable earlier results alongside normal resume, with no READY replay. Real durable storage, exclusive locking and installed service observations remain qualification work.

**Whole-server restore.** A physical copy can preserve every database identifier while the exact exit is still pending. Within trusted, supervised administration, mandatory full maintenance after every restore is sufficient for this indistinguishable case under §§6.1, 7.6 and 8.1. Keep runtime excluded, invalidate pending exit authority and enter full validation before service admission. No automatic restore detection is claimed. This procedural boundary does not replace §6.6 checks during ordinary interrupted exit.

**Builder response (Assignment 97).** Corrected at `f7909e8c7c1b8ac9c5e5944500847971fa175daf`.
- **Observed, not remembered.** The host interface now has to look, each time, at the installed launch artifacts, the selected credential and
  the units. The role's LOGIN is read from the database. A note that an action was done only says what to look at.
- **When.** Before each reopening action, in the transaction that opens the role, and immediately before the freeze ends. Until the role is noted as
  opened, the freeze must be observed too; afterwards the units may be in either state, because ending the freeze may have begun.
- **What does not hold, or cannot be read, refuses.** Nothing is put back there: complete maintenance is the way out. If the results are as
  they were, the same exit is completed without repeating them and without another READY. Notes out of order, and a role that is open
  before this exit came to it, are refused as well.

**Limit.** What the observations really look at on an installed system is an obligation of the future host implementation and its qualification.

**Evidence.** `C13CorrectionsIT`, `a97_01_...`; unchanged `a95_01_...`.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

**Whole-server restoration.** The owner's requirement is recorded in `PHASE-4-DECISIONS.md` (Assignment 97). It is a procedure, not a detection.

### 94-02, residual

**Independent determination (verbatim, Assignment 96):**

Attempted carries receipt ID, kind, attempt, before/after values, payload and target before commitment. Settlement waits for backend absence and compares the complete receipt except database time, singleton and applicable initialization history. SEED, exact rebind pairs and READY digest receive specific checks. Prefix validation runs before consequential entry and under exclusion, checks installed order and validates checksums with pending migrations exempted only for prefix inspection. Checkpoints must follow applied versions. Genuine missing aggregates reconcile from history. D-2 configuration and C8 containment remain intact.

**Residual.** MaintenanceEvidence.problems:100–159 counts one origin per referenced attempt but never requires a matching READY for the predecessor named by ENTER_OFFLINE. The local comparison iterates only receipts still present. For example, SEED A and ENTER_OFFLINE B naming A, with B OFFLINE but A's READY absent, satisfy the origin counts. With otherwise matching archive, initialization, binding and migration evidence, the implementation can continue B although its asserted previous READY lacks the mandatory atomic receipt. Likewise two successors can cite the same earlier completed attempt. When local notes are unavailable after rebind, matching any historical binding in the absence of a current binding receipt cannot establish which binding was last. A fresh exclusion does not resolve contradictory history.

**Minimum closure.** Check one coherent predecessor chain from SEED through the current attempt, requiring each consumed READY, consistent rebind succession and agreement with the current singleton. Refuse missing, forked or contradictory links before continuation. Contrast healthy rebind without former notes against those contradictions. The former host's private record need not be transported when the database evidence is sufficient. No second journal is needed.

**Builder response (Assignment 97).** Corrected at `f7909e8c7c1b8ac9c5e5944500847971fa175daf`, in `MaintenanceEvidence`.
- **One succession.** From SEED on, each attempt begins by leaving the READY of the one before. That one has exactly one READY receipt, and exactly one
  attempt follows it. Every receipt belongs to an attempt of this succession.
- **Its end is the state.** The last attempt, its mode and its report digest are those of `installation_state`.
- **Bindings** follow one another from SEED through every REBIND, also through several in one attempt. The state has the one they lead to; an earlier one is refused.
- **Equivalent omissions closed:** the initialization names the binding of SEED, and a later checkpoint is not of an earlier attempt.
- **When.** Before any effect, again under exclusion, at every reopening step (as before), and now also in the validation before READY.
- The receipts' times are not used, since they come from different hosts. Notes of a former host are not needed.

**Evidence.** `C13CorrectionsIT`, `a97_02_...`; unchanged `a95_02_...`.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

### 94-04, residual

**Independent determination (verbatim, Assignment 96):**

Database, schema, relation, column, sequence and routine delegation checks now cover the reported grant options. The corrected checks reject reachable external owner-rights routines, opened restricted server routines, external table/view access, foreign trigger targets and non-return rules. Ordinary invoker functions confer no extra owner authority by themselves. Approved migration digests are an appropriate trust basis for reviewed bodies within the protected corpus, subject to installed integrity checks. The adopted grants, administrative role powers and writer paths remain unchanged.

**Residual.** AdoptedGrants:173–175 limits effective sequence checks to gas. Lines 198–214 check named runtime ACL dependencies and external table-like objects but omit external sequences from the PUBLIC check. An accessible external sequence with UPDATE through PUBLIC therefore has no required direct runtime ACL entry and falls outside both effective checks. This leaves sequence-setting authority unaccounted for despite OD-6's express exclusion. The external relation list also omits MAINTAIN on versions where the internal check recognizes it. Both READY and reopening rely on this validator.

**Minimum closure.** Include effective external sequence rights and all applicable external relation operations in the existing bounded comparison. Verify refusal at READY and pending exit for otherwise matching permissions, with healthy writers and harmless invoker dependencies retained. No expanded grants or general cluster audit.

**Builder response (Assignment 97).** Corrected at `f7909e8c7c1b8ac9c5e5944500847971fa175daf`, in `AdoptedGrants`; the grants are unchanged.
- Any effective privilege on a sequence outside the schema is refused, whether granted directly or through PUBLIC.
- The same list of operations now applies inside and outside the schema, with MAINTAIN from PostgreSQL 17 on.
- **Equivalent omission closed:** a privilege for PUBLIC on one of the server's own relations or columns beyond what the server set up itself.

**Limit.** Only relations, columns and sequences of this database were added. This is not an audit of the cluster.

**Evidence.** `C13PrivilegesIT`, `a97_04_...`; unchanged `a95_04_...`, `c13_20` to `c13_23` and the `*RuntimeRoleIT` suites.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 99,
2026-12-30) after Assignment 98 (identified below).

## Assignment 98: focused independent confirmation of the residuals of 94-01, 94-02 and 94-04

Report: `Gate-C-D4-46-Assignment-98-Focused-Independent-C13-Residual-Confirmation.md` (8,079 bytes, SHA-256
`61177cce84f09d03281d6ee687ef74d100451a024dfd78654fdfc845bdf7f1bb`), at
`f7909e8c7c1b8ac9c5e5944500847971fa175daf`. Verdict: **ACCEPT — READY FOR OWNER C13 ACCEPTANCE CONSIDERATION**; all three residuals resolved, no new finding. Owner
disposition (Assignment 99, 2026-12-30): accepted; **94-01, 94-02 and 94-04 CLOSED**; 94-03 stays CLOSED; C13 accepted at that commit. The
limits of the evidence are recorded in `PHASE-4-DECISIONS.md`.

## Assignment 100: consolidated independent review of C14 (integration)

Report: `Gate-C-D4-46-Assignment-100-Consolidated-Independent-C14-Integration-Review.md` (15,724 bytes, SHA-256
`5393711d6495e5b3363d6b7916cee9f0a4d3a2bfa68313b8925a3f62c9b46ad2`), at `b6295c3f97792c6d7c4dd1dc9ebdae8af30fd3d9`. Verdict: **CORRECTIONS
REQUIRED — MATERIAL C14 DEFECT**. Owner disposition (D4-46 Assignment 101, 2026-12-30): accepted as completed review work; all four findings
OPEN; one consolidated correction increment released. The finding text is the auditor's and is never altered.

### 100-01

**Finding (verbatim, Assignment 100):**

**100-01 • An obsolete maintenance exit can regain authority.** AttemptRecord locks a protected file, chains and forces entries, checks the surviving sequence and trims incomplete tails. This detects interior damage but accepts an intact prefix. CREATE also cannot distinguish loss from first use by itself. Database receipts constrain transitions, not every local exit action. A missing local note need not contradict a committed receipt. Recording a backend session alone does not establish which local action completed.

Consider a validated READY exit through LOGIN, unfreeze and CLOSED. Loss of CLOSED reconstitutes a pending exit. More seriously, a subsequent full entry invalidates the earlier exit and freezes services. Interrupt before login exclusion changes the database and lose the suffix back through the earlier CLOSED. READY, receipt, binding, target, credentials and login can all still agree. Maintenance.requireResults permits either unit state after LOGIN, and completeExit can unfreeze despite the intervening entry. An idempotent retry does not restore the missing authority. This differs from an unacknowledged torn append. Interior deletion tests and database-ahead checks do not cover it.

Require independent durable corroboration of the current exit and its invalidation, or deny ambiguous continuation and require full maintenance. Verify missing file, valid-prefix rollback, torn close and intervening freeze alongside genuine resumable interruption. Do not replay READY. Whole-server restoration always invalidates continuation and requires full maintenance. This is an integrated §6.6 correctness gap, not a change to C13.

**Builder response (Assignment 101).** `ExitWitness` (new), `AttemptRecord`; `Maintenance` is unchanged.
- **Separate evidence.** One file beside the installation's settings, apart from the attempt record, holds one random value. It is replaced, durably, before
  an exit begins and before one is ended. The exit in the record carries the value it began with.
- **Authority.** An exit is taken up only if the file names the same one. Every complete entry ends the former exit there first, before the freeze, also if its
  own record knows of no exit. A lost close, an earlier prefix, a torn close or a new record therefore gives no authority.
- **Refusal.** Missing or different: "no exit is pending", nothing is changed, and complete maintenance is needed and possible.
- **Kept.** A genuine interruption is taken up as before, and READY is not replayed.

**Limit.** If both files are set back together, as by restoring the whole server, nothing here shows it. The standing rule applies: complete
maintenance after such a restoration.

**Evidence.** `C14CorrectionsIT.c14_09_...` and `c14_10_...`, `AttemptRecordTest` (three new). On the reviewed code the schedule of the finding (finished exit, new entry
interrupted after the freeze and before the login is closed, record set back) ends with "DONE reopened". Interrupted only after the login was closed, the
reviewed code refused too.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 103), within the
scope that Assignment 102 established.

### 100-02

**Finding (verbatim, Assignment 100):**

**100-02 • Disposable authority does not cover the installation.** Candidate.maintain calls holdRecord before DisposableFixture.require, so even a rejected target can see record creation or truncation. The gas_test_ name, database comment and matching sibling witnesses positively bind the configured volume roots. They do not bind the independent staging directory, administrator directory, installed application, service credentials or OS units. Scripted host actions operate on installed services. A disposable database and marked roots paired with a protected but unrelated installation can pass that check. Protection establishes who may modify a directory, not whether it is disposable. The actual administrative pool is also created afresh after the checked pool closes.

Bind all effective mutable targets to the same disposable installation before mutation, including record access that can write. Carry the verified configuration through use or revalidate it. Demonstrate mixed-target refusal without file, role or service change on both platforms. No actual unrelated installation impact observed.

**Builder response (Assignment 101).** `InstalledMaintenanceHost.admit` (new), `DisposableFixture`, `HostActions.observeTargets` (new), both host scripts.
- **First.** Admission only looks. The attempt record is opened after it; every action that changes something refuses without it.
- **What is bound to the database's token:** each storage root, staging, cache, and the directories of the settings, the fence, the attempt record, the application and
  the services' password, each by a mark of its own beside the place where it really is (links and junctions are followed); and both roles, by their comment.
- **Services.** systemd or Windows is asked what its units would really start; another application, configuration or account is refused. With these
  arguments the scripts repeat that before every action.
- **Through use.** Before each change on the host the configuration and all marks are examined again and have to be the same. Every
  administrative connection is asked for the database's name, identity, server and token before it is given out.

**Limits.** Between a check and the change after it, somebody with administrative rights could still replace something. The mark is for disposable
fixtures; what stands in its place for a real installation is part of activation.

**Evidence.** `C14CorrectionsIT.c14_11_...`, `MaintenanceTargetsIT`, and refusals in both installed-service tests, each followed by a check that nothing was changed. The
reviewed code maintained an installation whose administrative directory carried another fixture's mark.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 105), within the
isolated C14 development scope.

### 100-03

**Finding (verbatim, Assignment 100):**

**100-03 • Maintenance executable identity is asserted by the target.** MaintenanceHost.executable requires identification of this executable by content. InstalledMaintenanceHost.executable hashes the configured target. Installation and later comparison use that same source. Running tool A with a different protected target B can therefore report B while applying A's corpus and logic. CI supplied the same candidate for both, which exercises only agreement. Establish the running package identity independently and require agreement with the authorized target and installed bytes through reopening. Refuse a different or replaced target before relying on it. No production corpus approval follows.

**Builder response (Assignment 101).** `RunningExecutable` (new), `InstalledMaintenanceHost`.
- **Identity** comes from where the running classes were loaded, not from a setting. The content is taken when the process begins, and the file has to be the same
  whenever it is used. A process that does not run from one protected package file is refused.
- **Agreement.** The authorized target has to be the same bytes, before anything is changed and at every later use, also when an exit is taken up. What is
  installed is compared with it while it is copied, before it takes the application's place.

**Limit.** The Java runtime and the operating system are trusted. No approval of a production corpus follows.

**Evidence.** `C14CorrectionsIT.c14_12_...`, `RunningExecutableTest`, `MaintenanceTargetsIT`, and a different target in both installed-service tests. The reviewed code
installed a target that was not the running package.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 105), within the
isolated C14 development scope.

### 100-04

**Finding (verbatim, Assignment 100):**

**100-04 • GAS-P4-046 remains open at small pool sizes.** InstallationConfigLoader accepts 1–100. EffectsInProgress reserves four but uses max(1, size − 4). Sizes 1–4 still admit one. At one, a receiving lock can pin the only connection while progress or completion needs another checkout. Timeouts and retained ownership are possible. Refuse receiving when the reserve cannot fit or require at least five for upload-enabled operation. Check 1, 4, 5 and default 10, mixed ingest/repair, refusal before insertion, fault release and uncertain cleanup.

**Builder response (Assignment 101).** `EffectsInProgress.Receivers`, `CandidateRuntime`.
- The capacity is the pool's size less four, and none below five. Such a pool refuses every upload and repair, before anything is recorded, and says that at
  least five connections are needed.
- There is one limit for each pool, however often services are made over it, for ingests and repairs together. A place is given back when the work ends, whether or
  not its ownership is.

**Limit.** The four connections are headroom of this process, no guarantee for any one use of them and none for other processes. With very small pools other
work can wait for a second connection too, as in the ordinary product.

**Evidence.** `ReceiversTest`; `RenewalLoadCandidateIT.receivingIsBoundedByThePool` with 1, 4, 5 and 10 connections, ingests and a repair together, failed uploads more often
than there are places, and one that has to keep its ownership. The reviewed code admitted an upload with four connections, and with one ran into a
connection timeout.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 103), within the
scope that Assignment 102 established.

### 53-01, GAS-P4-045 and GAS-P4-046 in Assignment 100

**Independent determinations (verbatim, Assignment 100):**

**53-01 — confirmed, correct before Gate C under owner direction.** Local 76.65 s is reported, 16.65 s beyond grace. Retained CI saturated gaps were 75.01, 75.02, 75.07 and 75.07 s. Twenty competing one-second database sleepers without pause against ten connections, two slow and six stalled receivers for 75 s, credibly demonstrate ordinary pool starvation. Server-side renewal observations include window edges and missing renewals. This establishes exposure, not executed abandonment. The test's delay threshold alone does not enforce grace. Short 45 s loads cannot establish a 60 s guarantee. Candidate contention used 12 connections and four rows held 30 s, not the saturated ordinary case.

Use a bounded renewal-only checkout independent of ordinary demand, retaining single-row transactions, authority, containment and shutdown controls. That removes this checkout competition only. Check live stalled receivers beyond grace under saturation in both applicable paths, row waits accumulating across a pass, scheduling delay, unavailable database and recovery. Do not promise renewal during outage.

**GAS-P4-045 — settle policy before Gate C, correct before activation.** Release through normal checked completion only after established failure with no outstanding request, uncertain commit or unresolved physical consequence and current ownership verified. Known durability failure is adverse even if the call ended. Preserve evidence and ownership until safe disposition. Unsettled requests require verified exclusion and settlement. Resolve uncertain commitment against authoritative transaction evidence where possible, otherwise retain and contain. Never infer clearance from error, elapsed time or a dead process. Existing supervised offline resolution suffices where it can establish safety. Otherwise remain blocked. No new recovery subsystem justified.

**046 — retain policy subject to 100-04.** Unlike ordinary receiving, candidate uploads pin sessions. All 12 pinned can starve independent work. FileController and PreservationController reach IngestionService and RepairService through beginReceiving. Nonblocking acquisition precedes creation, failure returns the permit and Work.close releases once in finally. Permit return does not clear ownership. Candidate control holds eight of twelve, refuses the ninth without a row, checks readiness and renewal, then progress after release. Six of ten is a reasonable default. Four slots provide headroom, not guaranteed availability for concurrent progress, EDT, settlement, other clients or a second limiter sharing a pool.

**Builder response to 53-01 (Assignment 101).** `DataSources.createForRenewals`, `CoreConfiguration`, `FileOperationRepository`, `CandidateRuntime`. Each process
that receives uploads has one further connection, for renewals and nothing else, opened when first needed and closed with the process, in the ordinary product
and in the candidate. The transaction of one row, the eligibility, the database's clock and the wait for a held row are unchanged. In the candidate it
is subject to the same admission as every other connection. See the measurements in `PHASE-4-COMPLETION.md`.

**Builder response to GAS-P4-045 and GAS-P4-046.** See `issues.md`; for 046 also 100-04 above.

**Evidence.** `RenewalLoadIT` and `RenewalLoadCandidateIT`, `renewalsDoNotWaitForTheOrdinaryConnections` and `renewalsGoOnAfterTheDatabaseWasUnavailable`; for GAS-P4-045
`EstablishedOutcomeIT`, `UncertainCommitCandidateIT` and `DestructionCandidateIT`.

**Status.** *Earlier:* all three OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner in their scopes: 53-01 and GAS-P4-046
(D4-46 Assignment 103), GAS-P4-045 (D4-46 Assignment 107).

## Assignment 102: focused independent confirmation of the C14 corrections

Report: `Gate-C-D4-46-Assignment-102-Focused-Independent-C14-Correction-Confirmation.md` (12,095 bytes, SHA-256
`a387174c57add57792f99cef270a72c6ae25e990a77b41918ce4b25b320d578b`), at `0759a7737c9e43a2226fde5d71051e1219fc0ff0`. Verdict: **OWNER
DISPOSITION REQUIRED — MATERIAL BLOCKER REMAINS**. Owner disposition (D4-46 Assignment 103, 2026-12-30): accepted as completed confirmation work.
**100-01, 100-04, 53-01: CLOSED** within their established scopes; **GAS-P4-046: CLOSED** within the integrated development scope. 100-02, what remains of
100-03, and GAS-P4-045 stay OPEN; one bounded correction released. The finding text is the auditor's and is never altered.

### 100-02 and 100-03, residual

**Finding (verbatim, Assignment 102):**

**100-02 — partial, major blocker. 100-03 — package comparison supported, installed-service agreement still blocked by the same dependency.** Candidate.maintain admits before holdRecord. DisposableFixture checks database name, OID, cluster identifier, token and both role comments. The administrative wrapper compares actual checkouts. Marked directories cover roots, staging, cache, settings, fence, record, application and service password. Private administrator inputs, file link checks, repeated configuration checks and service observations materially improve isolation. RunningExecutable independently locates and hashes the protected package, refuses unavailable or changed identity, and compares the target. ProtectedFiles checks streamed bytes before replacement and the host rechecks installed content.

- **Windows counterexample.** HostActions.Scripted passes only application.getParent() as AppDir. maintenance-host.ps1 constructs genealogy-archive.jar there, checks WinSW against that name and freezes/restores that file. InstalledMaintenanceHost.installedApplication instead selects the configured filename or its frozen sibling. An existing other.jar alongside the service JAR passes the directory check with otherwise valid settings. Java can replace and verify other.jar while the script restores the old service JAR. Even a missing sibling allows consequential entry before the discrepancy surfaces. This violates the exact launch-artifact and D4-51D target boundary without any administrative race.
- **Path resolution.** DisposableFixture.real normalizes away parent traversals before resolving links. On Linux a linked intermediate directory followed by .. can resolve elsewhere when the original path is used. For example, the administrator directory is retained as supplied and AttemptRecord.hold opens beneath it. A final-component no-link check does not establish equivalent traversal. Require an identical effective path for checks and use, or refuse ambiguous paths.
- Require exact service executable/configuration agreement before record access and through freeze, installation and reopening. Reject same-directory wrong names and ambiguous resolution without mutation. A refusal is sufficient. No broader deployment redesign required. Existing systemd and WinSW controls exercise foreign marks, role, service and target changes with application, record, witness, freeze and role checks. Linux compares the full JAR path. Neither a foreign directory nor different package bytes exercises the Windows sibling case.

**Builder response (Assignment 103).** `InstalledMaintenanceHost`, `DisposableFixture.exact`, `HostActions.Scripted`, `maintenance-host.ps1`, `maintenance-host.sh`.
- **One application file.** The application has to be named `genealogy-archive.jar`, the only name that the installers write, the services start and the host
  scripts set aside and put back. Any other name is refused when the settings are read, before the database is asked and before the attempt record.
  The file has to be there, in place or set aside, but not both.
- **The host is given the whole path.** The Windows script got only the directory; it now gets the application's full path and refuses unless that is exactly the
  file it freezes and restores. The Linux script compares the text of the path, no longer what both resolve to. Both repeat this before every action.
- **The whole command of the service.** Its arguments have to be exactly what the installer writes. Before, only the end was compared, so an earlier
  `-jar` or class would have been what runs. `startarguments`, which WinSW uses instead, are refused.
- **One path for check and use.** Nothing is normalized for a check any more. Every path (settings file, administrators' directory, application, target,
  checkpoint, passwords, fence, storage, staging, cache, attempt record, exit witness) has to be the canonical absolute path already, without links, `..` or
  another spelling, and is then used as it is. Otherwise it is refused.

**On the example.** The administrators' directory itself was already refused by the protection check, which also needs a canonical path. The gap was real for
the paths that this check does not see, such as the services' password file, the fence, the settings file and the storage directories.

**Limit.** As before: between a check and the change after it, somebody with administrative rights could still replace something.

**Evidence.** `MaintenanceTargetsIT.targets_onlyTheFileThatTheServicesStartIsTheApplication` and `targets_aPathWithAWayBackIsRefused`; new refusals in both
installed-service tests, each followed by a check that application, attempt record, witness, freeze note and role were not touched. Results:
`PHASE-4-COMPLETION.md`.

**Status.** CLOSED within the isolated C14 development scope (Assignment 104; owner, Assignment 105).

### GAS-P4-045, residual

**Finding (verbatim, Assignment 102):**

**GAS-P4-045 — partial, major blocker**

Contract §§5.1(a–c), 5.5 and T-4 require every effect settled before exact-token release. Recommend these individual dispositions.

- **Host refusal:** allow only a positively established no-effect refusal with no outstanding earlier work. Refuse blanket reliance on OwnedWork.storage. Its exception filter and file key/times/size/type snapshot cannot identify which step of a compound callback failed. QuarantineMoves observes only the destination of a two-path move. Equal metadata or two absences do not prove settlement of all requests.
- **Other storage errors, changed or unreadable objects:** retain. The implementation can lose that distinction. A staging write throwing a device IOException leaves the path in unsettled. IngestionService.abandon calls StagedUploads.remove using that same path. A successful delete or already-absent result plus directory flush returns normally and storage unconditionally removes the earlier entry. With no failed force or other kept reason, close can release. Namespace cleanup alone does not establish that the earlier request cannot still act. This contradicts the stated retention rule. Preserve unresolved attempts independently of later same-path success or establish explicit settlement. Conservative retention suffices. Check failed write followed by successful cleanup and a genuinely refused single operation separately.
- **Required force/flush failure:** retain. durable records failure separately in kept, so later success cannot erase it. Preserve adverse evidence. Process loss also retains ownership.
- **Confirmed abort:** accept as database rollback only. OwnTransactions obtains the transaction's own full ID before commit. An authoritative aborted response permits ordinary checked release only after independent physical settlement. UncertainCommitCandidateIT checks the interrupted archival transaction remains PROMOTED and retry completes once.
- **Confirmed commit:** accept within the same authoritative database and transaction context. EffectTransactions requires committed status for the captured xid8 and matching xmin or xmax across all locked operations. The latter can reflect locking and is corroboration only. Neither substitutes for physical settlement. Preserve exact ownership and OD-4 ordering.
- **Unknown, forgotten, contradictory, missing or still pending:** retain and stop affected intervals. The polling budget is not a hard bound on blocked database calls. No speculative release or stale execution. EstablishedOutcomeIT supports the separate branches. DestructionCandidateIT restores the retry assertion for a refused deletion, without establishing safety for arbitrary compound failures. Require supervised exclusion and outcome resolution for residual uncertainty. No automatic reclaim.

**Builder response (Assignment 103).** See GAS-P4-045 in `issues.md`.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 107), after the
further correction of Assignment 105.

---

## Assignment 104: focused independent confirmation of the residual C14 corrections

Report: `Gate-C-D4-46-Assignment-104-Focused-Independent-C14-Residual-Confirmation.md` (9,269 bytes, SHA-256
`7affa61eaad14bc7e33a25658cba942cca4b51f6994ca6fd182d2e18676b2d3d`), at `005ebc418096b955c1cbd1cf1fd2784573160c0a`. Verdict: **OWNER
DISPOSITION REQUIRED — MATERIAL BLOCKER REMAINS**. Owner disposition (D4-46 Assignment 105, 2026-12-31): accepted as completed confirmation work.
**100-02 and 100-03: CLOSED** within the isolated C14 development scope; the earlier closures are preserved. GAS-P4-045 stays OPEN and blocks the acceptance of C14; one
bounded correction released. The finding text is the auditor's and is never altered.

### 100-02 and 100-03 (CLOSED)

**Determination (verbatim, Assignment 104):**

InstalledMaintenanceHost requires the installer filename genealogy-archive.jar and a regular file in exactly one of the live and frozen locations. DisposableFixture.exact compares the original absolute path with actual resolution before use and rejects noncanonical traversal. The installation text check precedes reliance on loader-shortened paths. Existing fixture, role, administrative checkout, credential and protection checks remain. Host admission precedes writable record access and maintenance authority changes.

HostActions now sends the full file to Windows. maintenance-host.ps1 compares it with the JAR it freezes and restores, checks the registered wrapper and complete expected arguments, and refuses overriding startarguments. Linux compares literal application/configuration paths, checks resolution and the complete systemd launch arguments. Both check before acting. The retained RunningExecutable comparison binds the tool to the target and verified installed bytes before reopening. An inherited old JAR may legitimately differ before replacement.

Actual installed controls cover missing and present siblings, direct script observation and freeze refusal, conflicting class/JAR or wrapper arguments, Linux linked traversal and Windows junction and parent traversal. They check application content, record, witness, freeze, role and service indicators before healthy maintenance, reopening and service use. This supports the commissioned boundary under trusted administration. No claim against coordinated privileged replacement.

### GAS-P4-045, concealed retries

**Finding (verbatim, Assignment 104):**

**Supported changes.** OwnedOperationEffects now tracks distinct Request objects. A completed cleanup cannot remove a failed staging write, and a later success at the same name removes only its own request. A move records both places. Failed protection and required durability calls that propagate remain adverse. Joined operations retain tokens together on unresolved work. Sender interruption is separated from failed disk writes. A confirmed commit or abort decides only the transaction. Unknown, contradictory or forgotten outcomes stop work. Process death provides no release. Normal T-4 still requires current exact ownership, and ended work cannot resume.

**Exclusive creation is supportable at the reviewed call sites.** SafeFiles.createExclusive translates FileAlreadyExistsException from exclusive CREATE_NEW into a privately constructed NothingCreatedException. The matching subject clears only that request. The reviewed creation paths attempt creation before writing. A general collision exception or an earlier failed request gains no clearance.

**Windows retry exception is unsupported.** SafeFiles.withSharingRetry, lines 286–318, suppresses the failure notification when FileSystemException.getReason() contains “being used by another process”. This supplies neither a verified native failure stage nor proof that the complete operation performed no effect. The callback can include more than opening a file. No evidence establishes that every applicable move or delete failed before any consequential step.

- DestructionProcessor, StagingArea and QuarantineMoves rely on notification to mark retried failures unresolved. If notification is skipped and the next call succeeds, the outer request returns normally and is removed. Separately recorded failures survive, but this first attempt can disappear entirely. A two-path request does not cure that omission.
- SafeFilesTest and EstablishedOutcomeIT.p045_aRepetitionDoesNotHideAnEarlierRequest distinguish a synthetic device error from the English message. The latter explicitly expects release on Windows for the message followed by success. The test throws before doing anything. It never distinguishes the same message after a partial effect. Its pass confirms the decision rule only.
- The same evidence gap reaches durability. OwnedWork.settleContent calls SafeFiles.forceExisting, which retries open, force and close together through the overload with an empty failure observer. A retryable FileSystemException from force followed by success could leave durable seeing only success, even for a different reason string. This is a source-level failure path, not a claim that CI observed a failed force.

**Minimum disposition.** Under owner rules 1–3 and contract §§5.1(a–b), 5.5 and T-4, retain ownership for every ambiguous earlier attempt, including the English case. Ensure a failed required force cannot be hidden inside a retry. Conservative refusal or recording the failure before retry is sufficient. Preserve the narrow exclusive-create exception. The discriminating cases are an earlier ambiguous or partial effect with that same text and a failed required force followed by success. No new ownership architecture or automatic recovery is justified.

**Builder response (Assignment 105).** `SafeFiles`, `StagingArea`, `AdvisoryEffects`; the candidate's `OwnedOperationEffects`. Details: GAS-P4-045 in `issues.md`.
- **No message is trusted.** `withSharingRetry` reports every failure, whatever it says, before it runs the action again. The staging removal, the deletion of an original
  and the quarantine move (both its places) record it as unresolved, and nothing later removes that.
- **A required force is never repeated.** `forceExisting` repeats only the opening of the file, and each failure of that is recorded. A force or close that fails ends the call, and the
  outcome counts as not durable. Directory flushes were never repeated.
- **No way around it.** The variants without a recipient for failures, `withSharingRetry(action)`, `forceExisting(file)` and `StagingArea.delete(id)`, no longer exist.
- **Kept.** The exclusive creation that found something settles only itself, also within a repetition.

**Evidence.** `RetriedStorageIT`, `SafeFilesTest`, `EstablishedOutcomeIT.p045_aRepetitionDoesNotHideAnEarlierRequest`. Results: `PHASE-4-COMPLETION.md`.

**Status.** *Earlier:* OPEN pending focused independent confirmation and owner disposition. **CLOSED** by the owner (D4-46 Assignment 107), within the
isolated C14 development scope; see Assignment 106.

---

## Assignment 106: focused independent confirmation of GAS-P4-045

Report: `Gate-C-D4-46-Assignment-106-Focused-Independent-GAS-P4-045-Closure-Confirmation.md` (7,183 bytes, SHA-256
`1d88349d889ecc7de97fe3c324f333e62518edb03a5e709f027c29b022b28ca8`), at
`66b83d5f9a55adc3595c56fecdbd76dd18092a02`. Verdict: **ACCEPT — READY FOR OWNER C14 ACCEPTANCE CONSIDERATION**. No new finding. Owner disposition (D4-46 Assignment 107, 2026-12-31):
accepted; **GAS-P4-045 CLOSED** and **C14 ACCEPTED** at that commit, within the isolated development scope. All earlier closures are preserved. The limits of the evidence are in
`PHASE-4-DECISIONS.md`, Assignment 107.

---

## WP1 closing increment (D4-46 Assignment 108, 2026-12-31)

Not a response to a new review. It supplies what the consolidated independent closing review of WP1 needs. Nothing here closes a finding.

| Item | Builder response | Status |
|---|---|---|
| WP1-R1, WP1-R2, WP1-R3, F5-4 | No new code. Mapping to accepted evidence: `PHASE-4-COMPLETION.md`, WP1 closing increment | OPEN or pending independent verification, as before |
| Implicit-lock audit (D4-50G, contract B-1, §5.4.2) | `PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md`; no material defect found | Pending independent review |
| GAS-P4-004, ordinary product | Corrected in both planning places; `issues.md` | OPEN |
| GAS-P4-047 | Corrected in the tests; the recorded cause was incomplete; `issues.md` | OPEN |

**Owner dispositions (2026-12-31, D4-46 Assignment 110, D4-52, on the independent review of Assignment 109).** The statuses in the table above are those at submission. WP1-R1 and F5-4: satisfied within
development scope. WP1-R2, WP1-R3 and GAS-P4-047: CLOSED. Implicit-lock audit: satisfied within the audited development scope. GAS-P4-004: the ordinary-product development correction is accepted; existing
overlaps and activation remain OPEN. Record: `PHASE-4-DECISIONS.md`, Assignment 110.
