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

### Increment C2: B-9 grouping current-run revalidation (ACCEPTED, exact scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED**, corrected C2 within its independently reviewed scope (D4-46 Assignment 58, 2026-12-25; `PHASE-4-DECISIONS.md`) |
| Accepted executable | `11d516cb8644ca5e349ff7fae8289c8c08bf23c0` on `phase-4` (reviewed C2 `cbd9c2e` plus the 55-01 correction) |
| Independent review | Assignment 55 (11,108 bytes, SHA-256 `b44c4375260e83ace8f1a19431c63a64c257fec960ac7097fbb870a1471338d0`), finding 55-01; Assignment 57 focused reverification (10,051 bytes, SHA-256 `07e17be5c8f01bc67ef5c3214d36380e48e516604871751c181806382250ba1a`), 55-01 resolved |
| Builder records | Assignment 54 (16,175 bytes, SHA-256 `dedff086e0b0017f220284107faf08ffe2659b87de0b8dd2effaae97cda19714`); Assignment 56 (17,790 bytes, SHA-256 `7f44abd67391ed83248ccda0d9519993769425abd16cba8086fee5805e2d1406`) |

1. **Implemented.** Each grouping chunk transaction verifies under the capture-session row lock that its own run is
   RUNNING and the session's only RUNNING run, before and until it commits; run-state transitions take the same
   lock first. Stale-run closure and run registration run in the database session holding the grouping advisory
   lock and verify that ownership there (55-01).
2. **Schema/migration changes.** None.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** `C2GroupingCurrentRunIT` (10 tests); existing regressions unchanged.
5. **Results.** Local (Windows 10, JDK 21): compile and 426 unit tests pass; no local PostgreSQL. CI run
   `51527284911`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 861 tests per cell, 0 failures.
6. **Known limitations.** As recorded by Assignment 57: the connection and transaction conclusion depends on the
   reviewed common DataSource wiring; abort and close fallbacks do not by themselves prove physical pool eviction for
   every unusual driver failure.
7. **Unresolved specification questions.** None introduced.
8. **Deviations.** Integration tests ran only in CI (owner-accepted substitution for local PostgreSQL).

### Increment C3: D-LP-9 (a) administrator coordination, GAS-P4-003 (ACCEPTED, exact scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED**, within its independently reviewed scope, with a specific evidence substitution (D4-46 Assignment 60, 2026-12-25; `PHASE-4-DECISIONS.md`) |
| Accepted executable | `edca50fe98efd734fb63f52ce051f84028f15ee0` on `phase-4` |
| Independent review | Assignment 59 (10,765 bytes, SHA-256 `f7ce55a202df58c579cc947934884a09111c1fd70ff45167e929c6c059c660dc`), finding 59-01, closed by owner disposition |
| Builder record | Assignment 58 (18,304 bytes, SHA-256 `efa8a9cc8a8815ec8c4b5c6e4c742bccb6b558fbd84ee47a7c1675165f7c3ccb`) |

1. **Implemented.** `UserService.update` takes the reserved key `pg_advisory_xact_lock(7340, 1)` first in its own
   outermost READ COMMITTED transaction, then reads the enabled administrators without row locks. The
   administrator-row FOR UPDATE is removed.
2. **Schema/migration changes.** None.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** `C3UserAdministrationIT` (13 tests); existing regressions unchanged.
5. **Results.** Local (Windows 10, JDK 21): compile and 426 unit tests pass; no local PostgreSQL. CI run
   `51751342515`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 874 tests per cell, 0 failures.
6. **Known limitations.** The old deadlock was reproduced at database level, not through the old application service,
   and the corrected replay did not drive a Phase 3 add or grouping unit of work (59-01). The separate NOWAIT
   characterization was not run. The guard cannot detect arbitrary unannounced SQL.
7. **Unresolved specification questions.** None introduced.
8. **Deviations.** The original application-service reproduction and replay requirement was **not executed**; the owner
   accepted the controlled evidence in its place for this gate only. Integration tests ran only in CI (owner-accepted
   substitution for local PostgreSQL).

### Increment C4: durable operation-ownership core (ACCEPTED, isolated development scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED**, corrected C4 within its independently reviewed isolated development scope under D4-51 (D4-46 Assignment 65, 2026-12-25; `PHASE-4-DECISIONS.md`). Not activation, and not platform qualification. |
| Accepted executable | `9c05a159b2109766a041c4a5b341d57718c697c1` on `phase-4` (reviewed C4 `718eea8` plus the 62-01 and 62-02 corrections) |
| Independent review | Assignment 62 (11,202 bytes, SHA-256 `d6cf0528a0fa9aa63382f6d863d28e2423e945d1253fecfd8ab0380228eaebae`), findings 62-01 and 62-02; Assignment 64 focused reverification (10,217 bytes, SHA-256 `6a0756bc7c3d707873bffff8144bb44f7a69a8629f5b9ce372cb371c6844967a`), both resolved |
| Builder records | Assignment 61 (14,749 bytes, SHA-256 `ea701ee61a603d0d5efdde98f4a077157f16b2dbb179bbf4a026b6515f2a4281`); Assignment 63 (10,108 bytes, SHA-256 `8e65a80dc85fc9ba190cc13c28a0f88be87585ed7b5aa6eeecfc71eb5277e5f5`) |

1. **Implemented.** Package `data.ownership`, called by no product path: the six-field owner token and strict process
   identity parsing; T-1 acquisition, ordinary and inserting, in the session holding the operation's advisory lock
   (62-01); T-4 exact-token release; T-2 settlement within one monotonic deadline (62-02); the T-3 and T-5 effect
   transaction with its complete operation-row prefix; the operation level of `LockSequence`.
2. **Schema/migration changes.** None in the product. The columns and `installation_state` existed only in a
   development-only test migration.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** `C4EffectOwnershipIT` (57 tests), `OwnershipIsolationTest`, `OwnershipValuesTest`, and
   additions to `ArchitectureTest` and `LockSequenceTest`; existing regressions unchanged.
5. **Results.** Local (Windows 10, JDK 21): compile and 464 unit tests pass; no local PostgreSQL. CI run
   `51889671398`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 969 tests per cell, 0 failures.
6. **Known limitations.** Development only: no operational protection is delivered. The settlement helper's network
   timeout is per read and its cancellation is cooperative. Pool cleanup and real network failure are not qualified.
   The conditions retained before window conversion are listed in the owner's decision entry.
7. **Unresolved specification questions.** None introduced.
8. **Deviations.** Integration tests ran only in CI. The corrected tests were not run against the uncorrected code.

### Increment C5: control schema, installation identity and runtime admission (ACCEPTED, isolated development scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED**, corrected C5 within its isolated development scope under D4-51 (D4-46 Assignment 73, 2026-12-26; `PHASE-4-DECISIONS.md`). Not activation, and not platform qualification. |
| Accepted executable | `3ec19aba4069ae7dd6d74bd192e70e588b4518ee` on `phase-4` |
| Independent review | Assignment 66 (12,010 bytes, SHA-256 `69a334fd872581d0f8e11197f0ec0457ace636149cf586eb9354cf3773ffd7d5`), findings 66-01 and 66-02; Assignments 68 and 70 (identities in `PHASE-4-GATE-C-CORRECTIONS.md`); Assignment 72 (8,978 bytes, SHA-256 `4e08b74adf0f36f5c647aef960b5bfeaeaab58e66f94850c63bcb5cd7e9071a9`). Both findings closed. |
| Builder records | Assignment 65 (16,702 bytes, SHA-256 `82b36b1e98fd45061d4c768f75c93113d6017e394a64cb8e18c295a12770e5ac`); Assignment 67 (9,823 bytes, SHA-256 `0bded9567090549350c816ec615e9a8f7e62c5315523a7ae84ae26941246200d`); Assignment 69 (12,042 bytes, SHA-256 `351df6df68065732647d3d2c3b7e5dcdc9a260fe5919f809858fb1a8259fcdd3`); Assignment 71 (10,508 bytes, SHA-256 `532ba1f406cef86bbd4832d29bafa170b3658c2e3dd8990d82ebe8a054c4fa2b`) |

1. **Implemented.** A candidate control schema; host and process identity; runtime admission with a sticky mismatch latch
   (OD-4 and its supplement); final commitment authorization; containment of connections that can be neither rolled back
   nor closed. No operational path calls the admission or ownership code.
2. **Schema/migration changes.** None in the product corpus. The candidate control migration is development only.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** Listed in the builder records; the last correction added `ContaminatedConnectionTest` (18 cases).
5. **Results.** CI run `51937018045`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 1,208 tests per cell (634 unit,
   574 integration), 0 failures. Local (Windows 10, JDK 21): 634 unit tests pass; no local PostgreSQL.
6. **Known limitations.** Driver failures are synthetic. A connection that cannot be evicted costs one pool slot. All
   activation and qualification obligations remain. GAS-P4-037, GAS-P4-038 and GAS-P4-039 are OPEN.
7. **Unresolved specification questions.** None introduced by the acceptance.
8. **Deviations.** Integration tests ran only in CI.

### Increment C6: records-domain lock ordering (ACCEPTED, released scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released scope (D4-46 Assignment 75, 2026-12-26; `PHASE-4-DECISIONS.md`). GAS-P4-002 is closed within that scope. |
| Accepted executable | `9a07c5cbf10e118d0cc416ba8f4327f414b808d2` on `phase-4` |
| Independent review | Assignment 74 (11,095 bytes, SHA-256 `8ffad4d52e037a9daa1d2db5fec596949fec1a56e4fda111ea571e8a5c0d122c`), no material finding |
| Builder record | Assignment 73 (14,871 bytes, SHA-256 `de8929b5d706e8a811debc2742a3c44f5e9a6765f262450c89ff115ab87e584a`) |

1. **Implemented.** The retained order Session, File, Content, Worksheet, Record, Source, Repository in every
   records-domain writer, with rows of one table in PostgreSQL's UUID order. Restriction of a File with its derivatives
   (OD-2, D-LP-3). File-before-content order in destruction and content sharing (D-LP-6a, D-LP-6b).
2. **Schema/migration changes.** None.
3. **File/storage behavior.** Lock order only.
4. **Acceptance tests.** `C6RecordsLockOrderIT` (20 tests) and additions to `LockSequenceTest`.
5. **Results.** CI run `52003325675`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 1,233 tests per cell (639 unit,
   594 integration), 0 failures. Local (Windows 10, JDK 21): 639 unit tests pass; no local PostgreSQL.
6. **Known limitations.** Implicit locks follow the order by analysis, not by the guard. Waiting is not bounded.
   Preservation-window tokens, operation-row prefix and conversion remain outstanding.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI. The uncorrected services were not run against the new schedules.

### Increment C7: transaction and connection integrity (ACCEPTED, released scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released scope (D4-46 Assignment 77, 2026-12-26; `PHASE-4-DECISIONS.md`). GAS-P4-038 and GAS-P4-039 are closed. |
| Accepted executable | `33f541af61629b6868ebd53e1134b28a9eb5eedf` on `phase-4` |
| Independent review | Assignment 76 (10,087 bytes, SHA-256 `b34c3fdf8c6db346f3aa213aaf800d7f7287f0dbd66fce88ba35cee26e4d5c49`), no material finding |
| Builder record | Assignment 75 (14,191 bytes, SHA-256 `2749980f8059420508c429619c8e4eb00e2ab11875d56ddb747cdca9fd535873`) |

1. **Implemented.** One transaction manager for every product transaction. It rolls back before auto-commit is restored
   and excludes a connection that can be neither rolled back nor closed. A connection whose advisory-lock request was not
   answered is excluded, never lent again.
2. **Schema/migration changes.** None.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** 28 cases in `ContaminatedConnectionTest`, `C7ConnectionIntegrityIT` (5) and one architecture rule.
5. **Results.** CI run `52021045788`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 1,267 tests per cell (668 unit,
   599 integration), 0 failures. Local (Windows 10, JDK 21): 668 unit tests pass; no local PostgreSQL.
6. **Known limitations.** Failures are injected above the driver. A connection that cannot be evicted costs one pool slot.
   A lost COMMIT answer on an ordinary path is reported as an error and may stand for durable work.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI.

### Increment C8: product migration integrity (ACCEPTED, released scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released product-migrator scope (D4-46 Assignment 79, 2026-12-26; `PHASE-4-DECISIONS.md`). GAS-P4-037 and GAS-P4-040 are closed for that scope. |
| Accepted executable | `c4dfc65dd404d2cf752aca149ee4fd2e5b5a771a` on `phase-4` |
| Independent review | Assignment 78 (10,084 bytes, SHA-256 `b957aebe3f0aba0b7388aaf229b59d009184e3a98d4e5382e89f21e62b1dc4c6`), no material finding |
| Builder record | Assignment 77 (13,046 bytes, SHA-256 `dc3ab0f4de9b9d5217dced03f50f94ed059b72302f2213125566e7ebe3f7067b`) |

1. **Implemented.** Flyway runs on a single connection (D-2), so a migration and its history row commit together. Its
   connections are guarded: after an uncertain COMMIT, ROLLBACK or change of auto-commit the run stops and nothing repeats.
2. **Schema/migration changes.** None. The corpus is still V0001 to V0025.
3. **File/storage behavior.** None changed.
4. **Acceptance tests.** `MigrationConnectionsTest`, `MigrationIntegrityIT` and one architecture rule.
5. **Results.** CI run `52039523773`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 1,302 tests per cell (685 unit,
   617 integration), 0 failures. Local (Windows 10, JDK 21): 685 unit tests pass; no local PostgreSQL.
6. **Known limitations.** Failures are controlled at the JDBC level. An uncertain migration outcome is reported, not
   settled. The corpus is not authenticated, and COPY or nontransactional scripts are not yet excluded.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI.

### Increment C9: ingest and repair windows over durable ownership (ACCEPTED, isolated development scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its isolated development scope (D4-46 Assignment 83, 2026-12-27; `PHASE-4-DECISIONS.md`). Findings 80-01 and 80-02 are closed. |
| Accepted executable | `4f0a62b8cea042c7c8273587f57e611fbb39811d` on `phase-4` |
| Independent review | Assignment 80 (11,577 bytes, SHA-256 `0e45319e58af3ae7024c7dd894a5b512a080f9fdfc84f03192fc071dfd318081`), two findings; Assignment 82 confirmation (7,857 bytes, SHA-256 `646a2e25067d193a45cdcb8ef7f0247bd8f75812d0a44ae363c18501e95ffcd2`), both resolved |
| Builder record | Assignment 81 (11,692 bytes, SHA-256 `b9586e0eaee07958abee6732a6f7c963fcb7ceaf3121d5c5acc133b1504cd97e`) |

1. **Implemented.** The ingest and repair services act through `OperationEffects`. The product has only the accepted
   advisory-lock implementation; the one with durable ownership is a test source, in an isolated assembly.
2. **Schema/migration changes.** None.
3. **File/storage behavior.** In the isolated assembly, a required force or flush that fails keeps the operation's token.
4. **Acceptance tests.** `C9IngestRepairIT`, `OwnTransactionsTest`, `SafeFilesTest` and architecture rules.
5. **Results.** CI run `52101593477`, attempt 1: Linux and Windows × PostgreSQL 16 and 18, 1,383 tests per cell (692 unit,
   691 integration), 0 failures. Local (Windows 10, JDK 21): 692 unit tests pass; no local PostgreSQL.
6. **Known limitations.** Failures are injected at the call. Windows flushes no directory. Without reclaim, a kept token
   strands its operation. GAS-P4-004 and GAS-P4-042 stay open.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI.

### Increment C10: ordinary-product durability (ACCEPTED, released scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released scope (D4-46 Assignment 85, 2026-12-27; `PHASE-4-DECISIONS.md`). GAS-P4-041 and GAS-P4-043 are closed. |
| Accepted executable | `4daf3d5ba4810f2c83ac895a06d6ed647311ee85` on `phase-4` |
| Independent review | Assignment 84 (9,602 bytes, SHA-256 `5813bd0eeea17ad8da01166210dea87d411f801cc9048f4795f18d2ec354a238`), no material finding |
| Builder record | Assignment 83 (12,663 bytes, SHA-256 `38664c904158dd2251a1566c88647ea0fb3b80819aede1befdea41eb643099dc`) |

1. **Implemented.** The product repeats a required force or flush that an earlier attempt did not establish, before it
   records anything that relies on it. The C9 primitives and services are reused; durable ownership stays isolated.
2. **Schema/migration changes.** None.
3. **File/storage behavior.** Staging and its cleanup are recorded only after the directory was flushed. Promotion flushes
   directories it finds, and forces and flushes a copy before it is promoted and published.
4. **Acceptance tests.** `C10OrdinaryDurabilityIT`, `AdvisoryEffectsTest`, and additions to `SafeFilesTest`,
   `StagingAreaTest` and `ArchitectureTest`.
5. **Results.** Local (Windows 10, JDK 21): 697 unit tests pass; no local PostgreSQL. CI run `52162388664`,
   attempt 1, at the executable: success on Linux and Windows × PostgreSQL 16 and 18, 1,436 tests per cell (697 unit, 739
   integration), 0 failures.
6. **Known limitations.** Failures are injected at the call; no storage or power failure was exercised. Windows flushes no
   directory. Files published earlier are not verified again. GAS-P4-044 is new and not corrected.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI.

### Increment C11: quarantine, administration, unresolved objects and integrity (ACCEPTED, released scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released scope (D4-46 Assignment 89, 2026-12-28; `PHASE-4-DECISIONS.md`). 86-01, GAS-P4-042 and the quarantine component of GAS-P4-044 are closed. |
| Accepted executable | `655ac6dde5773545ccf11a0e1665594fc317f86f` on `phase-4` |
| Independent review | Assignment 86 (13,581 bytes, SHA-256 `0cacee600b8af81b111a05ec513b684e44bf126e2fdb8ba3c88d5be4c5c2cc20`) at `e0e053a36ca668e46e6a6d48f18430a7ab10096c`, one finding; Assignment 88 confirmation (9,696 bytes, SHA-256 `98a3583c3dafa0b8a1eb970997bf13649363f0dbd650abf63ad5baae93fa220f`), resolved |
| Builder records | Assignment 85 (16,049 bytes, SHA-256 `34a56382bca9e970fcf25be4eec039214cacfd43dc5f2c16a697af294bab8ab6`); Assignment 87 (12,468 bytes, SHA-256 `6393bbd090573e585407458a2f4fbd126dc74affdbe39263597e43459c00450e`) |

1. **Implemented.** The remaining Group 3 windows act through `OperationEffects`: quarantine intent, movement, settlement and
   reconciliation; cancellation and retry; release, attestation, quarantine and closing of unresolved objects; integrity
   checks, re-verification and recorded absence. Durable ownership stays a test source. Destruction refuses it (Group 4).
2. **Schema/migration changes.** None.
3. **File/storage behavior.** Ordinary product: a quarantine move is settled only after both directories were flushed, also if
   an earlier attempt moved the object (GAS-P4-044, quarantine); a superseded repair is blocked and can be cancelled
   (GAS-P4-042); a repair settles another operation's move only under that operation's lock.
4. **Acceptance tests.** `C11QuarantineAdministrationIT`, additions to `C10OrdinaryDurabilityIT` and `ArchitectureTest`.
5. **Results.** Local (Windows 10, JDK 21): 698 unit tests pass; no local PostgreSQL. CI run `52183256898`, attempt 1, at the
   executable: success on Linux and Windows × PostgreSQL 16 and 18, 1,483 tests per cell (698 unit, 785 integration),
   0 failures. The first run, `52181482027` at `15b641e`, failed in six new cases with wrong schedules or expectations.
6. **Known limitations.** Failures are injected at the call. Windows flushes no directory. Without reclaim, a kept token strands
   its operation. An unfinished destruction always refuses integrity changes (Group 4). GAS-P4-004 and the destruction component of
   GAS-P4-044 stay OPEN.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI.

**Correction of 86-01 (Assignment 87).** Closing a record on absence, settling a quarantine move and retiring a pending generation
establish their physical evidence again in every attempt and once more under its locks; failure messages say what is known of the
object. No schema change. The last re-check also applies in the ordinary product. Local: 698 unit tests pass. CI run
`52225077460`, attempt 1, at the corrected executable: success on Linux and Windows × PostgreSQL 16 and 18, 1,540 tests per cell
(698 unit, 842 integration), 0 failures. Details: `PHASE-4-GATE-C-CORRECTIONS.md`, 86-01 (CLOSED).

### Increment C12: reclaim, recovery and destruction (ACCEPTED, exact scope)

| | |
|---|---|
| Owner disposition | **ACCEPTED** within its released development scope (D4-46 Assignment 93, 2026-12-29; `PHASE-4-DECISIONS.md`) |
| Independent reviews | Assignment 90 (14,026 bytes, SHA-256 `e5129f66a26e65d09a13b163ed7a3ed9dd449fe63aecbf56dd1b52361caa5d14`): corrections required, 90-01. Assignment 92 (8,534 bytes, SHA-256 `d3714aed10f45a98fd3774fc715af710eafb7da2d18ba29bbabe5038638a78f6`): accepted, 90-01 confirmed corrected |
| Reviewed executable | `b979ce9377556e15cb0cdb528ffdaba538db2e33` |
| Accepted executable | `0a20d254f3b1311fe469939f44353b06d19f088a` on `phase-4` |

1. **Implemented.** Reclaim of an operation from a former owner (T-6), with the exclusion of its process and of its storage
   requests (E-1) apart from the exact-token transaction (E-2); a Linux observation of a recorded former process; recovery under
   reclaimed intervals; destruction (intent, removal, completion) through `OperationEffects`. Durable ownership stays a test source.
   **The product reclaims nothing:** its only exclusion refuses, and a Windows process is never reclaimed automatically.
2. **Schema/migration changes.** None.
3. **File/storage behavior.** Ordinary product: a destruction, and the closing of an unresolved record, rely on an absence only
   after it was flushed (GAS-P4-044, destruction); a removal looks at its locations once more in its completing transaction.
4. **Acceptance tests.** `C12ReclaimIT`, `C12RecoveryIT`, `C12DestructionIT`, `C12SurvivingRenewalIT`, `FormerProcessTest`; additions
   to `C10OrdinaryDurabilityIT` and `ArchitectureTest`.
5. **Results.** Local (Windows 10, JDK 21): 731 unit tests pass; no local PostgreSQL. CI run `52443788913`, attempt 1, at
   `51c708913d0fdda932eb73d76428b0b9e58b1973`, which differs from the executable only in the CI job limit (45 to 75 minutes, owner):
   success on Linux and Windows × PostgreSQL 16 and 18, 1,671 tests per cell (731 unit, 940 integration), 0 failures, 0 skipped.
   Before that, run `52251251727` at the executable was cancelled twice by the 45-minute limit on Windows with PostgreSQL 16
   (1,504 and 1,539 of 1,671 reported, 0 failures); its other three cells succeeded.
6. **Known limitations.** What is known of a former process and its storage requests is scripted in the tests; only the Linux
   observation runs against a real host, as a development test. Failures are injected at the call. Windows flushes no directory.
   GAS-P4-004 and the destruction component of GAS-P4-044 stay OPEN.
7. **Unresolved specification questions.** None.
8. **Deviations.** Integration tests ran only in CI. The destruction code was drafted before the reclaim controls had run on
   PostgreSQL; it was committed only after they had passed on both Linux cells.

**Correction of 90-01 (Assignment 91).** All operations that one piece of work covers hold their advisory locks in one database
session, so an owned destruction needs two pooled connections however many operations its content has had. No schema change; the
ordinary product's behaviour is unchanged. Local
(Windows 10, JDK 21): 737 unit tests pass. CI run `52473496952`, attempt 1, at the corrected executable: success on Linux and
Windows × PostgreSQL 16 and 18, 1,697 tests per cell (737 unit, 960 integration), 0 failures, 0 skipped. The owner closed the
destruction component of GAS-P4-044, scoped, independently of this finding. Details: `PHASE-4-GATE-C-CORRECTIONS.md`, 90-01 (CLOSED).

### Increment C13: offline maintenance and candidate deployment (ACCEPTED, isolated development scope)

| | |
|---|---|
| Release | D4-46 Assignment 93; privilege allocation OD-6 adopted for development only (`PHASE-4-DECISIONS.md`, 2026-12-29) |
| Owner disposition | **ACCEPTED** within its released development scope (D4-46 Assignment 99, 2026-12-30; `PHASE-4-DECISIONS.md`). No operational use of any kind is released |
| Accepted executable | `f7909e8c7c1b8ac9c5e5944500847971fa175daf` on `phase-4` |
| Independent reviews | Assignments 94, 96 and 98 (identities in `PHASE-4-GATE-C-CORRECTIONS.md`). 94-01 to 94-04 are CLOSED |
| First reviewed executable | `834ee192746879029bd6397a6a669217af68c579` on `phase-4` |

1. **Implemented,** in `data.ownership`, which the rest of the product may not use:
   - *Entry and exit* (contract s.6): freeze, closing of the runtime role, exclusion and fence, drain, OFFLINE, validation, READY,
     reopening. Every run repeats entry in full and continues from the state it finds. Only sessions of the installation's own runtime
     role, or recorded by the tool itself, are ended, by PID and start time; any other session refuses maintenance.
   - *Bootstrap, one-time transition, maintenance, rebinding* (s.7.5, s.7.6), each with its receipts. An Archive ID is created only in
     the attempt whose seed found no archive, and is otherwise only compared.
   - *Uncertain COMMIT* (s.7.4): the session is first shown to have ended; then the evidence that is atomic with that transaction
     decides. Contradictory evidence, or a session that cannot be shown to have ended, stops.
   - *Migration corpus* (`MigrationCorpus`): approved names and SHA-256, one source per file, permitted statements only,
     hexadecimal substitutions; the bytes that were checked are the bytes that run. No callback or script configuration is seen.
   - *Historical admission* (s.8): one producer classification for every operation, generation, owner, quarantine entry and unresolved
     object, then the conflict checks. One finding keeps the whole archive OFFLINE. Nothing is repaired.
   - *Privileges* (`AdoptedGrants`): exactly the adopted ones; the effective authority is verified, including PUBLIC, columns,
     memberships, defaults, owner-rights functions, and use of the roles elsewhere in the cluster.
   - *Tokens of former owners* are released only on this attempt's REBIND receipt or an explicit storage exclusion, by exact value.
   - *Candidate deployment* (test resources under `src/test/resources/deployment`): provisioning of a new installation, transfer of an
     existing one, and host scripts for the fence, freeze and unfreeze on Linux and Windows.
2. **Schema/migration changes.** None in the product (V0001 to V0025). `V0026` stays a test resource.
3. **File/storage behavior.** None. Ordinary product: unchanged. Its migrator can now name the connections whose transaction could
   not be ended; `DataSources` has a variant that opens no connection in advance.
4. **Acceptance tests.** `C13MaintenanceIT`, `C13MaintenanceProcessIT`, `C13ExistingArchiveIT`, `C13PrivilegesIT`,
   `C13WriterCompatibilityIT`, seven `*RuntimeRoleIT` suites (accepted writers under the adopted privileges), `MigrationCorpusTest`,
   `AdoptedGrantsTest`; additions to `ArchitectureTest` and to both CI service tests.
5. **Results.** CI run `52534260149`, attempt 1, at the executable: success on Linux and Windows × PostgreSQL 16 and 18, 1,863 tests per
   cell (790 unit, 1,073 integration), 0 failures, 0 skipped. Against the accepted C12 run: none missing, 166 added, the same in every
   cell. Both service tests exercised the fence, freeze and unfreeze with the installed services. Local (Windows 10, JDK 21): all 790
   unit tests at `34d84f7`; C13 suites on PostgreSQL 16.16 or 18.1; 371 tests of the accepted writer suites with the services as the
   runtime role, two of them after a temporary change of the test, which watched or configured the fixture's own connection pool.
   Earlier runs: `52509046942` at `34d84f7` failed in all four cells only because one test was skipped (its server allowed no prepared
   transactions; CI servers now do); `52520682190` at `074b62e` succeeded.
6. **Known limitations.**
   - The product has no `MaintenanceHost`: what a host reports (freeze, former processes and hosts, storage exclusion) is scripted in
     the tests. The host scripts are exercised separately, on CI machines, and are not connected to maintenance.
   - The statement check of the corpus is a conservative scan, not a PostgreSQL parser. What is done inside a `DO` or function body is not examined;
     the approved digest is what vouches for it.
   - Running the installer again while the application is frozen puts it back in place. The runtime role and the fence still hold.
   - The transfer refuses an installation whose single role is a superuser or is used for anything else; the DBA has to separate it first.
   - Whether a row with a writer's shape really came from that writer cannot be told from the records (accepted assumption R39-T).
   - Admission also refuses states that accepted writers can leave, where AU-4 requires it: an interrupted ingest whose staged upload was
     lost, with an open unresolved record at its target, keeps the archive OFFLINE. Resolving it needs the ordinary product beforehand.
   - The slowest CI cell (Windows, PostgreSQL 16) took 58 minutes of the 75 allowed. It took 68 and 70 before a needless
     cleanup in the test support was removed.
   - GAS-P4-004 stays OPEN: overlaps are refused in isolation only.
7. **Unresolved specification questions.** None.
8. **Deviations.** None from the contract. The accepted writers needed no privilege beyond the adopted ones.

**Correction of 94-01 to 94-04 (Assignment 95).** Executable `9a7b7809bd8950696cdff9838f5216fc76180365`. Reopening needs the pending exit
that the host noted for exactly that READY and target; a transition is noted completely before its COMMIT and decided value by
value; the applied migrations are validated before any effect and again under exclusion; an unresolved copy needs a record that
names its location as the operation's target; no privilege may be passed on and nothing reachable may lie outside the adopted
boundary. No schema change, no wider privilege, no operational use; the ordinary product's behaviour is unchanged. Local (Windows 10,
JDK 21): 791 unit tests pass. CI run `52667870098`, attempt 1: success on Linux and Windows × PostgreSQL 16 and 18, 1,898 tests per
cell (791 unit, 1,107 integration), 0 failures, 0 skipped; none of the 1,863 before is missing, 35 added. The slowest cell took 59 of 75 minutes.
Limits and details: `PHASE-4-GATE-C-CORRECTIONS.md`, 94-01 to 94-04 (OPEN). C13 stays NOT ACCEPTED; GAS-P4-004 stays OPEN.

**Correction of the residuals of 94-01, 94-02 and 94-04 (Assignment 97).** Executable `f7909e8c7c1b8ac9c5e5944500847971fa175daf`. An exit goes on only while the launch artifacts,
credential, units and LOGIN are observed to be as it left them; the receipts must form one succession of attempts and bindings that ends at the
installation state; the privilege comparison covers sequences and every relation operation outside the schema. No schema change, no
wider privilege, no operational use. Local (Windows 10, JDK 21): 791 unit tests pass.
CI run `52686619269`, attempt 1: success on Linux and Windows × PostgreSQL 16 and 18, 1,916 tests per cell (791 unit, 1,125 integration), 0 failures, 0 skipped; none of the 1,898 before is missing, 18 added. The slowest cell took 53 of 75 minutes.
Limits and details: `PHASE-4-GATE-C-CORRECTIONS.md`, Assignment 96 (94-01, 94-02, 94-04 OPEN; 94-03 CLOSED). C13 stays NOT ACCEPTED; GAS-P4-004 stays OPEN.

**Acceptance (Assignment 99, 2026-12-30).** The two correction paragraphs above give the state before it. GAS-P4-004 stays OPEN.

### Increment C14: integrated product candidate (ACCEPTED, isolated development scope)

| | |
|---|---|
| Release | D4-46 Assignment 99 (`PHASE-4-DECISIONS.md`, 2026-12-30) |
| Reviewed executable (Assignment 100) | `b6295c3f97792c6d7c4dd1dc9ebdae8af30fd3d9` on `phase-4` |
| Corrected executable (Assignment 101, confirmed in part by Assignment 102) | `0759a7737c9e43a2226fde5d71051e1219fc0ff0` on `phase-4` |
| Corrected executable (Assignment 103) | `005ebc418096b955c1cbd1cf1fd2784573160c0a` on `phase-4` |
| **Accepted executable** (corrected, Assignment 105) | `66b83d5f9a55adc3595c56fecdbd76dd18092a02` on `phase-4` |
| Owner disposition | **ACCEPTED** within its isolated development scope (D4-46 Assignment 107, 2026-12-31; `PHASE-4-DECISIONS.md`). No operational use of any kind is released |
| Independent reviews | Assignments 100, 102, 104 and 106 (identities in `PHASE-4-GATE-C-CORRECTIONS.md`) |
| Findings | 100-01 to 100-04, 53-01, GAS-P4-045 and GAS-P4-046 CLOSED in their scopes. GAS-P4-004, GAS-P4-005 and GAS-P4-047 OPEN. Statements below that a finding stays open describe the state when they were written |

1. **Implemented,** in test sources only (`src/test/java/.../candidate`, `boot/CandidateProcesses`, `platform/installation/CandidateMechanisms`):
   - *Runtime* (`CandidateRuntime`): shared fence before the first database connection, own process identity, host ID, installation state and
     schema decide admission. Without admission every connection is read only at the server, work on operations is refused, and the archive
     is not ready. The check is repeated every 5 s; after a mismatch nothing new is committed and the process ends itself (exit code 7).
   - *Entry paths* (`Candidate`): the product's web application, worker and administrative commands over the accepted services, with
     durable ownership for receiving, ingest, repair, quarantine, settlement, recovery and destruction. `migrate` and `init-archive` are refused;
     bootstrap, transition, maintenance, rebinding and reopening go through the accepted `Maintenance`.
   - *Maintenance host* (`InstalledMaintenanceHost`) for Linux and Windows: application file by SHA-256, runtime credential, expected Archive
     ID, reports, checkpoint and volume markers. The service manager is reached only through the host scripts, which now can also observe a
     freeze without changing anything (`observe-frozen`). It never claims storage exclusion.
   - *Attempt record* (`AttemptRecord`): append-only, each entry forced to disk and chained by digest, locked by one process until it ends.
     Only an incomplete last entry is dropped; any other damage refuses. Entries missing at the end cannot be seen from the file itself.
   - *Migration corpus:* V0001 to V0026 by an explicit list of SHA-256 (`candidate/corpus.sha256`). The product's own corpus is unchanged.
2. **Isolation** (D4-51D). The product's classes, package, installers and configuration hold nothing of the candidate (`CandidateIsolationTest`,
   `ArchitectureTest`). The candidate runs only on a database whose name and comment, and on storage whose neighbouring file, carry the same token
   of a disposable fixture; services and maintenance check that before any effect. No setting turns this off. Its package is made in CI
   from test classes; a test shows that no fixture, fault or synthetic identity is in it or reachable from it.
3. **Schema/migration changes.** None in the product. `V0026` stays a test resource.
4. **File/storage behavior.** Ordinary product: unchanged. The only change under `src/main` is the description of the receiver renewal (53-01).
5. **Acceptance tests.** `C14CandidateIT` and `C14ExistingArchiveIT` (real processes, real fence, host and process identity; bootstrap,
   startup, upgrade of an inherited archive, privileges, exclusion, interrupted maintenance, refusals, identity loss, killed worker),
   `GasP4004CandidateIT`, seven `*CandidateIT` suites (accepted suites over the candidate), `AttemptRecordTest`, `CandidateIsolationTest`,
   `OperationWriterInventoryTest` (15 writing statements), `UncertainCommitCandidateIT` (the server ends the session within a COMMIT), `RenewalLoadIT`,
   `RenewalLoadCandidateIT`; candidate sections in both
   installed-service tests.
6. **Results.** Local (Windows 10, JDK 21): 799 unit tests pass (791 + 8 new; run before the last test-support corrections).
   CI run `52747536096`: success on Linux and Windows × PostgreSQL 16 and 18, 2,007 tests per cell (799 unit, 1,208 integration), 0 failures, 0 skipped; none
   of the 1,916 before is missing, the same 91 added in every cell. Installed-service tests pass in all four. **Windows/16 needed a second attempt:** the first
   was cancelled at the 75-minute limit on a slow machine, without a failed test, ten classes before the end. Successful Windows cells took 64 of 75 minutes (53
   before C14); the C14 tests take about 11. Earlier runs failed on test support only: a staging directory made by the fixture, a missing measurement, `/opt` left
   writable by the hosted image, and a control that looked for the wrong check (on Windows it passed without proving anything until corrected).
7. **Known limitations.**
   - *Where the candidate refuses and the ordinary product goes on:* work of a process that ended within a storage call (D4-50B), and an operation
     whose storage call ended with an error or whose COMMIT was not confirmed (GAS-P4-045, OPEN). Both keep their ownership; nothing takes them over.
   - Fence, host ID and process identity are exercised, not qualified. That storage requests are settled is never established.
   - CI margin: a Windows machine slower than usual can exceed the 75-minute limit, as happened once.
   - The seven suites over the candidate use a synthetic fence and host, because one process can take the fence only once.
   - The Windows installer leaves the data directory open to the installing account. The candidate refuses that; CI closes it first.
   - The candidate also refuses an application below a directory that others can write. The hosted Ubuntu image leaves `/opt` like that; the service
     test shows the refusal first and then closes `/opt` on that machine.
   - In an installed service, a mismatch at startup is retried by the service manager (Linux: every 30 s), each time refused.
   - The candidate receives at most as many uploads at once as it has database connections less four; a further one is refused (GAS-P4-046).
     The ordinary product has no such limit.
   - When other work keeps every database connection busy without a pause, a receiver's renewal can take longer than PT1M (76.65 s measured), in
     the ordinary product too (53-01).
   - GAS-P4-004, GAS-P4-005 and 53-01 stay OPEN.
8. **Unresolved specification questions.** For activation: which returned storage errors and unconfirmed effects may count as settled (GAS-P4-045).
   For 53-01: accept the measured envelope with its limit, or give the renewal a connection of its own.
9. **Deviations.** None from the contract.

#### C14 corrections (D4-46 Assignment 101)

Items 1 to 9 above describe the reviewed executable. What follows replaces them where they differ. Findings and responses:
`PHASE-4-GATE-C-CORRECTIONS.md`, Assignment 100; issues: GAS-P4-045 and GAS-P4-046 in `issues.md`. **All stay OPEN** until the owner disposes.

1. **Implemented.**
   - *100-01* (candidate): an interrupted exit is taken up only with a value kept outside the attempt record, renewed at every end of an exit.
   - *100-02* (candidate): before anything is changed, the database, both roles, every directory, the application and the installed services are shown to
     be of one disposable installation; repeated before each change on the host.
   - *100-03* (candidate): the running package identifies itself; the target has to be the same bytes.
   - *100-04* (candidate): uploads and repairs together get the pool's connections less four; below five connections none is accepted.
   - *53-01* (**ordinary product** and candidate): one further connection for each process that receives uploads, for renewals only, opened when first needed.
   - *GAS-P4-045* (candidate): a refusal by the host that changed nothing, and a COMMIT that the server itself decides, are settled. All else keeps ownership.
2. **Schema/migration changes.** None. No privilege was added.
3. **File/storage behavior.** Ordinary product: unchanged. Its only behavioral change is the renewal connection.
4. **Results.** CI run `52850417627` (attempt 1, `0759a77`): success on Linux and Windows × PostgreSQL 16 and 18, **2,045 tests per cell (811 unit, 1,234
   integration)**, 0 failures, 0 skipped. Against 2,007: 39 added, the same in every cell, and one replaced: `RenewalLoadIT.reportedForASaturatedPool` only
   reported the gap; the same load is now among the asserted ones. Installed-service tests pass in all four cells. Local (Windows 10): 811 unit tests
   and the new and most directly affected integration suites pass; `C14CandidateIT` had four connection timeouts on the overloaded machine and passed when
   repeated. The remaining integration suites ran in CI only.
5. **Renewal gaps** (largest over the four CI cells, grace 60 s):

   | Load | Largest gap |
   |---|---|
   | 20 competitors for 10 connections without a pause ("saturated pool"; 75.01 to 75.07 s before) | 5.04 s |
   | every ordinary connection held for the whole 72 s, 8 stalled receivers, 4 rows held 30 s | 10.08 s; 34.73 s for the held rows |
   | 30 receivers on 10 connections | 5.64 s |
   | 4 rows held 30 s, mixed receiving and reading | 10.12 s; 35.06 s for the held rows |

   In the second load the reviewed product reached 76.14 s (local). A receiver renewed over the ordinary connections in the same run was not renewed for
   72 s and was abandoned by the unchanged rule.
6. **What the measurements do not promise.** While the database cannot be reached nothing is renewed; after it returns, receivers within their grace go
   on and others are abandoned. Rows held by others still add up: 1.25 s each at the shortest timeout, so about 44 held rows make a minute. A
   process that is not scheduled renews nothing.
7. **Faults found on the way.** Three CI runs failed first. (a) A control upload without a renewal time, and (b) a service-test check that expected the runtime
   role to be open, were faults of the new tests. (c) The new check of the installed services expected the command `web`, while the web service runs
   `serve`, and so refused every healthy installation: a defect of this correction, found by the installed-service test and corrected on both platforms.
8. **Changed expectations of existing tests.** `UncertainCommitCandidateIT` (a COMMIT the server decides now goes on) and
   `DestructionCandidateIT` (now the accepted retry of `DestructionIT.tx007_...`) follow the released GAS-P4-045 correction.
9. **Known limitations.** Items 7 above, except that a refused storage call and a decided COMMIT no longer block, and that the renewal no longer waits for ordinary
   connections. In addition: setting back the attempt record *and* its counterpart together is not seen; after restoring a whole server full maintenance
   stays mandatory. The marks and role comments are for disposable fixtures; activation needs its own evidence in their place. A file in use is
   recognised only on an English Windows. Windows cells took 61 and 66 of 75 minutes.
10. **Unresolved specification questions.** None new. Which of the GAS-P4-045 dispositions activation may rely on stays with the owner.
11. **Deviations.** None from the contract.

#### C14 residual corrections (D4-46 Assignment 103)

This replaces the above where it differs. Findings and responses: `PHASE-4-GATE-C-CORRECTIONS.md`, Assignment 102; GAS-P4-045 in `issues.md`. **100-02, the rest
of 100-03 and GAS-P4-045 stay OPEN** until the owner disposes.

1. **Implemented.**
   - *100-02, 100-03* (candidate): the application has to be the one file that the services start and the host scripts set aside and put back; the services'
     whole command is compared; every path has to be canonical already and is used as it was checked.
   - *GAS-P4-045* (candidate): every storage request is remembered by itself, and nothing later settles one that did not return. The only release after an error is
     that of an exclusive creation that found something.
2. **Schema/migration changes.** None. No privilege was added.
3. **File/storage behavior.** Ordinary product: the same requests in the same order. `IngestionService`, `SafeFiles`, `StagingArea`, `StagedUploads`, `QuarantineMoves` and
   `DestructionProcessor` now tell the ownership layer more precisely what failed. The progress of an upload is recorded before the next part is read, no longer after a
   part was written.
4. **Results.** CI run `52939096987` (attempt 1, `005ebc4`): success on Linux and Windows × PostgreSQL 16 and 18, **2,071 tests per cell (812 unit, 1,259 integration)**, 0 failures, 0
   skipped. Against 2,045: 27 added and one replaced (`EstablishedOutcomeIT.p045_aRefusalThatChangedNothingIsRetried`, see 6), the same in every cell. Installed-service
   tests, with the new refusals and a healthy maintenance and reopening after them, pass in all four cells. Largest renewal gaps 10.07 s, and 35.08 s for rows held 30 s.
   Local (Windows 10): 812 unit tests, `MaintenanceTargetsIT`, and every test of `EstablishedOutcomeIT` (over several runs); other suites in part only, with
   connection timeouts on the slow machine. CI decides for them.
5. **Runs before.** The Linux cells passed in each. On Windows:

   | Run | Commit | Windows |
   |---|---|---|
   | `52918070765` | `de60741` | Cancelled by the next push: test directories with a short Windows name (`RUNNER~1`) are now refused, so the fixture now uses their real names |
   | `52921759648` | `8061551` | PostgreSQL 18: all tests passed; the installed-service test stopped at a fault of its new check (PowerShell took a variable for a parameter). PostgreSQL 16 cancelled |
   | `52928977336` | `059483b` | PostgreSQL 16: all tests passed; the installed-service test stopped at a second fault of its new checks (settings not put back). PostgreSQL 18: one error, `C13ExistingArchiveIT.c13_31_...`, a race of that accepted test (GAS-P4-047) |

   None was a fault of the correction itself. After `8061551` only `scripts/ci/service-test-windows.ps1` changed.
6. **Changed expectations of existing tests.** `DestructionCandidateIT.tx007_...` and the refusal test of `EstablishedOutcomeIT` expect ownership to stay after a refused
   deletion. The retry expected since Assignment 101 rested on a determination that Assignment 102 did not support.
7. **Known limitations.** A file in use, a directory without write access or any other storage error blocks the operation until supervised offline resolution, which is not
   qualified and is no operational recovery route. One repetition is still trusted: on an English Windows, "in use by another process" followed by success.
   Real links before `..` on Linux are shown by CI only. Windows cells took 63 and 72.5 of 75 minutes: hardly any room is left. The remaining limits of item 9 above apply, except the one on files in use.
8. **Unresolved specification questions.** None new.
9. **Deviations.** None from the contract.

#### C14 correction of concealed retries (D4-46 Assignment 105)

This replaces the above where it differs, above all the one repetition that was still trusted. Finding and response: `PHASE-4-GATE-C-CORRECTIONS.md`, Assignment 104; GAS-P4-045 in
`issues.md`. **GAS-P4-045 stays OPEN** until the owner disposes. 100-02 and 100-03 are CLOSED within the isolated development scope.

1. **Implemented.** Before Windows repeats a storage request, every failure is recorded as unresolved, whatever its message. A required force is never repeated; only opening the
   file for it is, and that is recorded too. The variants that told nobody of a failure are gone.
2. **Schema/migration changes.** None. No privilege was added.
3. **File/storage behavior.** Ordinary product (`SafeFiles`, `StagingArea`, `AdvisoryEffects`): the same requests and repetitions, except that a failed renewed force of a finished copy
   ends the attempt instead of being repeated at once.
4. **Results.** CI run `52994461978` (attempt 1, `66b83d5`): success on Linux and Windows × PostgreSQL 16 and 18, **2,086 tests per cell (813 unit, 1,273 integration)**, 0
   failures, 0 skipped. Against 2,071: 15 added (`RetriedStorageIT` 14, `SafeFilesTest` 1), none missing, the same in every cell. The installed-service tests passed with the same
   checks as before. Largest renewal gaps 10.10 s, and 35.05 s for rows held 30 s.
   Local (Windows 10): 813 unit tests; `RetriedStorageIT` 14 of 14, of which the reviewed executable passes only the 5 healthy ones.
5. **Changed expectations of existing tests.** `EstablishedOutcomeIT.p045_aRepetitionDoesNotHideAnEarlierRequest` and `SafeFilesTest.whatIsKnownOfAFailedRequestIsSaid`
   expected the message "in use by another process" to permit release. They now expect ownership to stay, and the failure to be told.
6. **CI limit.** 90 instead of 75 minutes (owner). Windows with PostgreSQL 16 took 79.3 minutes, and with 18 67.0; the old limit would have ended the first.
7. **Known limitations.** On Windows also a file that another program held only for a moment leaves the operation owned, although its work was completed. Only the supervised offline route
   resolves that, and it is not qualified. Linux repeats nothing, so there only the failure itself is shown. The other limits above apply.
8. **Unresolved specification questions.** None new.
9. **Deviations.** None from the contract.

### C1 to C14: state of the development sequence (2026-12-31, D4-46 Assignment 107)

All fourteen increments are accepted, each at its exact commit and in its exact scope. **This accepts neither Gate C nor WP1,** and it is not the Phase 4 completion report.
Durable ownership, the control schema, maintenance and the integrated candidate stay structurally isolated from the ordinary product (D4-51D). The owner's disposition, the limits of the
evidence and what stays open are in `PHASE-4-DECISIONS.md`, Assignment 107.

### WP1 closing increment (2026-12-31, D4-46 Assignment 108)

Released by the owner after Assignment 107; decision, scope and review plan: `PHASE-4-DECISIONS.md`, Assignment 108. It accepts neither WP1 nor Gate C.

| | |
|---|---|
| Start | `e979d4476ad3fe1c135d95014cf57012ed9060a7` |
| Executable | `91d83e1896b18953561121646da008e072b25e54` on `phase-4` |
| Owner disposition | **ACCEPTED** within its development scope (D4-52, 2026-12-31, D4-46 Assignment 110, on the Assignment 109 review) |

1. **Implemented.**
   - **GAS-P4-004, ordinary product.** `OperationProcessor.planRepair` and the new plan after a partial copy lock the content row and take a number above every number stored or planned for that
     content. It is the rule accepted in C9 and C11, now without the condition on durable ownership. The former query is removed. On this path ordinary work, like the candidate, also plans no new copy for
     content whose destruction has begun.
   - **Implicit-lock audit.** `PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md`: 78 foreign keys, all unique keys, all triggers, other sources. No material defect found.
   - **GAS-P4-047.** The cause on record was incomplete: a second connection pool of the test fixture stayed open. The tests close every pool and then wait, for a bounded time.
   - **CI.** Each environment runs the suite as two parallel jobs, `product` and `candidate`. The job **Complete regression** alone states that a regression is complete.
2. **Schema and migrations.** None. Privileges and ownership unchanged.
3. **Files and storage.** A repair's copy may get a higher generation number than before (`….g3` instead of a second `….g2`). Gaps in the numbers are normal. Nothing stored is renamed.
4. **Acceptance tests.** `GasP4004OrdinaryIT` (7), `GasP4004CandidateIT` (3, one new), `C9IngestRepairIT` (one new), `C13ExistingArchiveIT` (two new). Controls: `FormerGenerationRule` reproduces the former numbering
   in a test database. `complete-regression-test.py` has 9 tests of the CI gate.
5. **Results.** CI run `53068368483`, attempt 1, success in all eight jobs and in **Complete regression**. In each of the four environments 2,097 tests: 813 unit, 1,284 integration; 0 failures, 0 skipped. All
   2,086 accepted tests (run `52994461978`) ran in each, plus the 11 above. Product 1,382, candidate 715. Smoke and installed-service tests passed on both systems and both PostgreSQL versions. Longest job 43
   minutes, before 79. Local, Windows 10: unit suite 813 of 813; affected integration suites on PostgreSQL 16 and 18 passed after the corrections. Two C13 tests and one new test had failed
   before: the second pool (GAS-P4-047), and a test pool that was too small. The full integration suite was not run locally.
6. **Known limitations.** Existing overlaps in a real archive are not examined or repaired. Ordinary operation still lacks the other protections of durable ownership. The audit is an analysis.
7. **Unresolved specification questions.** None.
8. **Deviations.** None.

**Evidence for the closing review.** All tests named here ran in the run above.

| Finding or obligation | Evidence | Not covered |
|---|---|---|
| **WP1-R1** (BLOCKING), locking protocol | Order: contract §4.1. Records domain: C6, C7 (GAS-P4-002 closed, Assignment 75). Administrators: C3 (GAS-P4-003 closed, Assignment 60). Preservation windows with durable ownership: C9 to C12. Ordinary planning: this increment. Implicit locks: the audit | Ordinary settlement, release, integrity decisions and completion of a destruction get the protocol with activation |
| **WP1-R2** (BLOCKING), date constraints | V0025; `HistoricalDateTest` 94, `HistoricalDateIT` 7, `Phase4SchemaIT` 11, among them the seven `wp1r2_` tests. Date code, migrations and their tests are unchanged since `c9dcdf9` | The parts of plan §10 that the owner moved to WP2 to WP6 |
| **WP1-R3** (MAJOR), lock guard | `LockSequenceTest` 23, `LockSequenceIT` 3, among them the eight `wp1r3_` tests. The guard was changed in C3, C4 and C6 (Assignment 74) | The guard sees announced locks only; the audit covers the others |
| **F5-4** (BLOCKING), historical admission | Contract §8, D4-32; `HistoricalAdmission`, `Maintenance`; `C13ExistingArchiveIT`, `C14ExistingArchiveIT`, finding 94-03 (`PHASE-4-GATE-C-CORRECTIONS.md`) | Examination of a real archive; it is not part of the ordinary product |
| **Implicit-lock inventory** (D4-50G) | The audit | New tables need new rows |
| **Other D4-50G obligations** | Outermost rule C1, C4; B-9 C2; operation-row writers and effects C14; privileges and inherited state C13, C14; renewal load 53-01; regression: the run above | Track P, AU-7 and storage topologies stay deferred |

**Acceptance (2026-12-31, D4-46 Assignment 110, D4-52).** WP1 and the closing increment are accepted within their development scopes, and Gate C in part. Dispositions, limits of the evidence and the complete list of
outstanding operational obligations: `PHASE-4-DECISIONS.md`, Assignment 110. This is not the Phase 4 completion report.

## WP2: People (2027-01-01, D4-46 Assignment 110)

Released for development by D4-52. **ACCEPTED within its development scope** (owner, D4-46 Assignment 114, 2027-01-01), at `eeac1ba2235105b4fd03d08fe866ab73f533ae3a`, which contains the correction below.

| | |
|---|---|
| Start | `6f7b7d001ea372c8655044d9b494c81e1d83904f`; accepted WP1 executable `91d83e1896b18953561121646da008e072b25e54` |
| Executable | `205aa6065d6f8bdfe5a7146f3d29564f5ebfda90` on `phase-4` |

1. **Implemented** (plan §4.2, §5, §7 items 1 to 3, 7 and 8, as far as they concern People; ADR-0012).
   - Persons with a permanent number `P…`, living status and note; a Person needs nothing, not even a Name.
   - Names, as many as documented, each with type, parts, dates and provenance. The preferred Name is chosen or follows the order of entry; choosing changes no Name.
   - Relationships with a type, a direction, a parentage qualifier, a period and provenance. They are corrected or withdrawn, never removed.
   - Identity decisions about a pair: proposed, resolved, rejected. Only an Editor resolves. Nothing is merged. Links through other decisions, and contradictions, are shown as such.
   - Historical Dates in their first consumers: the expression is kept as written; the page proposes a reading; only a confirmation stores one; a corrected expression marks the reading as made against the earlier
     wording; a reading can be cleared. The page shows the days covered (and, for "about" or "?", that the date may lie outside them) and what a stated calendar or beginning of the year would change.
   - Pages: People list with search by any Name, Person, date, and the two vocabularies for Administrators.
2. **Schema and migrations.** V0026 adds `person`, `person_name`, `person_relationship`, `person_identity_proposal`, the sequence and series of Person numbers, and their constraints and triggers. No applied
   migration changed. The isolated control migration is now V0027 (provisional), the synthetic later migration V0028; neither is in the product.
3. **Files and storage.** Not affected.
4. **Acceptance tests** (100 new, listed by name in `scripts/ci/added-tests.txt`).

   | Requirement | Tests |
   |---|---|
   | P-001 to P-007, P-009, P-010 | `PersonIT`, `RelationshipIT`, `PersonIdentityIT` |
   | Prohibited inference, items 1 to 5, 8, 12, 13, 20 | `ProhibitedInferenceIT`: every row and history entry an action adds is counted |
   | HD-7 and item 18, persisted parts for People | `PeopleDatesIT`, `PeopleWebIT`, `DateWordsTest` |
   | SEC-001 to SEC-004 for People | `PeopleAuthorizationIT`, `PeopleWebIT`, `AccessPolicyTest` |
   | Lock order LO-1 (W6 to W9) and concurrent writers | `PeopleLockOrderIT` |
   | Upgrade, constraints, failed migration | `Phase4SchemaIT` (`wp2_…`) |
   | Interfaces | `PeopleWebIT` |
   | Future privileges | `PeoplePrivilegesIT`, `AdoptedGrantsTest` |

   **CI gate.** A test that is listed in neither inventory now fails **Complete regression**, and so does a listed new test that did not run. This closes, for listed tests, the limit noted in Assignment 109.
   **Changed expectations of accepted tests.** Names and purposes are unchanged.
   - `RecordsIT.rolesArePartiesAsWritten` expected that no table `person` exists. It now expects that a party as written creates no Person and no relationship.
   - `FriendlyIdIT.unregisteredTypeFailsVisibly` used `person` as its unregistered type; now an invented one.
   - `AccessPolicyTest` and `ArchitectureTest` know the new permission and package. `AdoptedGrantsTest` expects exactly the proposed additions to be missing from the adopted allocation.
   - Tests that name the control migration or the product's last version use the new numbers.
5. **Results.** CI run `53119719818`, attempt 1, success in all eight jobs and in **Complete regression**. In each of the four environments 2,197 tests: 821 unit, 1,376 integration; 0 failures, 0 skipped. All 2,097
   accepted tests (run `53068368483`) ran in each, and all 100 additions, checked by name. Product 1,480, candidate 717. Smoke and installed-service tests passed on both systems and both PostgreSQL versions. Longest
   job 53 minutes. Earlier runs of this assignment found omissions in tests and in the candidate's test wiring, which were corrected; run `53114519056` (`f9f0106`) passed every test and was refused because one new case
   was not listed. Local, Windows 10: the People suites and the affected older suites passed. The full suite was not run locally.
6. **Known limitations.**
   - No page or service sets a Person to restricted; that is WP5. Every read already treats a restricted Person as absent for Editors and Viewers.
     One leftover: a restricted decision about a pair that is itself visible is noticed by an Editor who proposes that pair ("already open"). Nothing can create one before WP5.
   - Free text (notes, rationales) is not searched for identifiers of restricted Persons; WP5.
   - Two proposals of a rejected pair at the same moment, without a rationale, can end in an error page instead of the explanation. The database refuses the row; nothing is stored.
   - Names carry no reference to a Mention before V0028 (WP4). Mentions, Places and the People section of a Record's page belong to WP3 to WP5.
   - With a separate runtime role, People needs privileges that OD-6 does not contain: `PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md`, a proposal for the owner.
   - GAS-P4-005 applies: a build older than V0026 must not run against a newer schema.
7. **Unresolved specification questions.** None that blocks WP2.
8. **Deviations.** None from the specification. Choices made in WP2:
   - Deleting a Name that is preferred clears the preference and chooses no other.
   - Persons and type of a relationship do not change; a wrong one is withdrawn and entered again.
   - Changes of a Name stand in its Person's history.
   - Removing a date's expression detaches the date; its row stays.

### WP2 correction of 111-01 and 111-02 (2027-01-01, D4-46 Assignment 112)

On the Assignment 111 independent review. Findings, responses and the tests for each requirement: [`PHASE-4-WP2-CORRECTIONS.md`](PHASE-4-WP2-CORRECTIONS.md). Independently confirmed
(Assignment 113). Both findings are **CLOSED** and WP2 is accepted within its development scope (owner, Assignment 114).

1. **Implemented.** The preferred Name is decided by its row, and the history tells rows of one wording apart. A new identity decision discloses nothing of a decision that the actor may not see, and is refused beside one.
   A rejection that arrives during the insert is explained instead of ending in an error page.
2. **Schema and migrations.** None. Locks and privileges unchanged.
3. **Files and storage.** Not affected.
4. **Acceptance tests.** Eight new, in `PeopleLockOrderIT` (4), `PeopleAuthorizationIT` (2) and `PeopleWebIT` (2); `scripts/ci/added-tests.txt` now lists 108. No existing test was changed.
5. **Results.** Executable `eeac1ba2235105b4fd03d08fe866ab73f533ae3a`, CI run `53147863765`, attempt 1: success in all eight jobs and in **Complete regression**. In each of the four environments 2,205 tests: 821 unit,
   1,384 integration; 0 failures, 0 skipped. All 2,197 tests of the reviewed executable ran in each, and the eight new ones, checked by name. Product 1,488, candidate 717. Smoke and installed-service tests passed on both
   systems and both PostgreSQL versions. Longest job 49 minutes. Local, Windows 10: all People suites passed; the full suite was not run locally.
6. **Known limitations.** Two limits stated above under "Known limitations" are superseded: the "already open" answer about a restricted decision, and the error page after two simultaneous proposals. What remains: an Editor can
   conclude from the refusal that something stands in the way of the pair; removing that signal belongs to WP5. The other limits stand.
7. **Unresolved specification questions.** None.
8. **Deviations.** None. Choice: an Editor cannot decide about a pair that has a hidden decision, not even with a rationale; an Administrator can.

## WP3: Places (2027-01-01, D4-46 Assignment 114)

Released for development by Assignment 114, against disposable databases only. **Not accepted**: independent review and the owner's disposition are pending.

| | |
|---|---|
| Start | `4cac6501b1b12be853410a952966dfa4ebf86896`; accepted WP2 executable `eeac1ba2235105b4fd03d08fe866ab73f533ae3a` |
| Executable | `61af12e16521281500ddd387f932feaeb0209c47` on `phase-4` |

1. **Implemented** (plan §4.3, §5, §7 items 4, 7 and 8 as far as they concern Places; ADR-0012 §4; clarifications §1).
   - Places with a permanent number `PL…`, optional type, approximate location in words, optional coordinates with a note on their precision, and a note. A Place needs nothing, not even a Name or a type.
   - Names, as many as documented, each with type, dates and provenance. The preferred Name is a row, as for People (111-01); choosing one changes no Name.
   - Jurisdiction links: a Place lies within another, by kind and basis, for a time, with provenance. A change of county is another link. Overlapping, disputed and contradictory links stand side by side. Links are
     corrected or withdrawn, never removed.
   - Cycles whose periods may overlap are shown on the pages of their Places, with the periods. They are never stored and refuse nothing. A date that is missing, unread, approximate, uncertain or read from earlier
     wording leaves an overlap possible. The search ends at 20 cycles or 20,000 steps and then says so.
   - Pages: Places list with search by any Name and by group, Place, date (shared with People), and the two vocabularies for Administrators.
2. **Schema and migrations.** V0027 adds `place`, `place_name`, `jurisdiction_link`, the sequence and series of Place numbers, and their constraints and triggers. V0001 to V0026 are unchanged, checked by their digests.
   The isolated control migration is now V0028 (provisional), the synthetic later migration V0029; neither is in the product. V0028 stays the plan's number of the Mentions migration.
3. **Files and storage.** Not affected.
4. **Acceptance tests** (76 new, listed by name in `scripts/ci/added-tests.txt`; `accepted-tests.txt` now holds the 2,205 accepted ones).

   | Requirement | Tests |
   |---|---|
   | L-001, L-002, L-004; A-001 to A-003, A-010; D4-18 to D4-21, D4-30 | `PlaceIT`, `JurisdictionCyclesIT` |
   | Prohibited inference, items 15 and 19; D4-19 | `PlacesProhibitedInferenceIT`: every row and history entry an action adds is counted |
   | HD-7 and item 18, persisted parts for Places | `PlacesDatesIT`, `PlacesProhibitedInferenceIT.item18_…`, `PlacesWebIT` |
   | SEC-002, SEC-003, SEC-005, SEC-007, SEC-008 for Places | `PlacesAuthorizationIT`, `PlaceIT`, `PlacesWebIT` |
   | Lock order LO-1 (W13) and concurrent writers | `PlacesLockOrderIT` |
   | Upgrade, constraints, failed migration | `Phase4SchemaIT` (`wp3_…`) |
   | Interfaces | `PlacesWebIT` |
   | Future privileges | `PlacesPrivilegesIT`, `AdoptedGrantsTest` |

   **Changed expectations of accepted tests.** Names and purposes are unchanged.
   - Tests that name the control migration, the synthetic migration or the product's last version use the new numbers.
   - `ArchitectureTest` knows the new package. `AdoptedGrantsTest` expects exactly the proposals for People and Places to be missing from the adopted allocation.
   - `OwnershipIsolationTest.c4_15_noProductFileCarriesOrNamesTheDevelopmentSchema` forbids the number of the control migration in every product file. That number, now V0028, already stands in two comments of the applied
     migration V0026, as the plan's number for Mentions. The test allows exactly these two comments in this file, once each, and nothing else.
5. **Results.** CI run `53253860526`, attempt 1: success in all eight jobs and in **Complete regression**. In each of the four environments 2,281 tests: 822 unit, 1,459 integration; 0 failures, 0 skipped. All 2,205
   accepted tests ran in each, and the 76 new ones, checked by name. Product 1,562, candidate 719. Smoke and installed-service tests passed on both systems and both PostgreSQL versions. Longest job 47 minutes.
   An earlier run, `53250891969` (`14a2a41`), failed in `C13ExistingArchiveIT.c13_30_…`: one version number was missed in the renumbering. The executable corrects it; that change is in the test only.
   Local, Windows 10: the Places suites and the suites that hold version numbers passed; the full suite was not run locally.
6. **Known limitations.**
   - "Mentioned in" on a Place's page, L-003 and a Name's reference to a Mention belong to WP4.
   - A Citation marked deleted at the same moment as it is named stays named, as in WP2.
   - Free text (notes, reasons, descriptions) is not searched for what restricted Records contain; WP5, as for People.
   - Cycles are shown only on the pages of the Places that take part, and not at the moment of saving.
   - With a separate runtime role, Places needs privileges that OD-6 does not contain: `PHASE-4-WP3-LOCKS-AND-PRIVILEGES.md`, a proposal to be decided together with that for People.
   - GAS-P4-005 applies: a build older than V0027 must not run against a newer schema.
7. **Unresolved specification questions.** None that blocks WP3.
8. **Deviations.** None from the specification. Choices made in WP3:
   - The two Places of a link do not change; a wrong link is withdrawn, which is final, and entered again.
   - Coordinates are decimal degrees, both or neither, with the digits as entered. A note on precision needs coordinates; a location without them is described in words.
   - Changes of a Name stand in its Place's history; a link has its own, shown on the page of the Place that lies within the other.
   - Dates and provenance of People and Places use the same code; for this, two classes of the People package became public. Their behaviour is unchanged.

### WP3 correction of 115-01, 115-02 and 115-03 (2027-01-02, D4-46 Assignment 116)

Findings, responses and tests: [`PHASE-4-WP3-CORRECTIONS.md`](PHASE-4-WP3-CORRECTIONS.md). Executable `b5a4181defa04633356a18ac370a369d86b67a34`. **Not accepted**: independent confirmation and the owner's disposition are pending.

1. **Implemented.** A correction of a Place's Name or jurisdiction link keeps a Record or Citation that the actor may not see, and refuses an entry in its place. Results of the Place services no longer contain stored
   references. The page tells an undecided search for cycles apart from a cycle found; one way is followed for at most 200 links. The isolation scan excuses only the two comments of the unchanged V0026.
2. **Schema and migrations.** None changed.
3. **Files and storage.** Not affected.
4. **Acceptance tests.** 15 new (6 integration, 9 unit); `added-tests.txt` now lists 91 for WP3. **Changed expectations:** `PlaceIT.a010_…` and `PlacesAuthorizationIT.sec007_aRestrictedRecordCannotBeNamedOrLostByAnEditor`
   read the stored reference from the database, because results no longer hold it. `OwnershipIsolationTest.c4_15_noProductFileCarriesOrNamesTheDevelopmentSchema` has the narrower exception. No assertion was dropped.
5. **Results.** CI run `53273675043`, attempt 1: success in all eight jobs and in **Complete regression**. In each of the four environments 2,296 tests: 831 unit, 1,465 integration; 0 failures, 0 skipped; all 2,281
   reviewed ones and the 15 new ones, checked by name. Product 1,577, candidate 719. Smoke and installed-service tests passed on both systems and both PostgreSQL versions. Longest job 50 minutes. Local, Windows 10 with
   PostgreSQL 16.11: the affected suites passed; the full suite was not run locally.
6. **Known limitations.** An Editor learns from the refusal that something is withheld in a field, not what. If a restriction is lifted while an Editor has the form open, the then visible reference is removed by the empty
   field, as any visible one. GAS-P4-048 (`issues.md`): accepted People code has the deficiency of 115-01; reported, not changed. The other limits of WP3 stand.
7. **Unresolved specification questions.** None.
8. **Deviations.** None. Choice: a way of more than 200 links counts as not fully checked.
