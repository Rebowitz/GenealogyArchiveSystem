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
