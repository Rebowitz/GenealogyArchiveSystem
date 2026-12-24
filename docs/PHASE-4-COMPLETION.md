# Phase 4 completion record

Phase 4 is **not complete**. This file records completed and owner-accepted increments as they are accepted. It is
not a phase completion report, and it does not accept Phase 4, WP1, Gate C or any work package.

## WP1 Gate C

### Increment C1: outermost-transaction guard and terminal-class conformance (ACCEPTED, exact scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED**, components A–D only (D4-46 Assignment 54, 2026-12-23; `PHASE-4-DECISIONS.md`) |
| Accepted commit | `023bf55e184bab441ac9a512944f9d5e79768fe2` on `phase-4` |
| Independent review | Assignment 53, `Gate-C-D4-46-Assignment-53-Independent-C1-Implementation-Review.md` (10,991 bytes, SHA-256 `67830d783d082a7d460893b92bdc635fac1232b06f432ca5d9cc76d99fe4fb5a`) |
| Builder record | Assignment 52, `Gate-C-D4-46-Assignment-52-C1-Implementation-and-Regression-Record.md` (15,732 bytes, SHA-256 `ae4161a053f84757c2b5b7a3cc9381124a3eaa77c23d65984ed241af1939ea16`) |

1. **Implemented.** A: `OutermostTransactions` guard. B: one outermost committed transaction per receiving upload for
   lease renewal, with a bounded transaction-local lock wait. C: guarded per-operation stale-receiving abandonment.
   D: guarded request-only cancellation note (`terminalNote`).
2. **Schema/migration changes.** None.
3. **File/storage behavior.** None changed; receiving-lease semantics and the database-clock stale predicate are
   unchanged.
4. **Acceptance tests.** `C1OutermostTransactionIT` (15 tests); existing regressions unchanged.
5. **Results.** Local (Windows 10, JDK 21): compile and 426 unit tests pass; no local PostgreSQL. CI run
   `51481138741`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 851 tests per cell, 0 failures.
6. **Known limitations.** Finding **53-01** (MINOR, nonblocking; `PHASE-4-GATE-C-CORRECTIONS.md`): the renewal
   timing description overstates the guarantee. The interval does not guarantee a fixed number of successful passes,
   and no production capacity is established. Closure: Gate C realistic renewal-load assessment. The guard cannot
   detect session advisory locks held on other connections.
7. **Unresolved specification questions.** None introduced.
8. **Deviations.** Integration tests ran only in CI (owner-accepted substitution for local PostgreSQL).

### Increment C2: B-9 grouping current-run revalidation (RELEASED; NOT ACCEPTED)

Released by D4-46 Assignment 54. Its implementation commit, regression evidence and status are recorded in the
Assignment 54 implementation record, pending one consolidated independent implementation review and owner
disposition.
