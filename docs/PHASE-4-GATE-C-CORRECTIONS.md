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
