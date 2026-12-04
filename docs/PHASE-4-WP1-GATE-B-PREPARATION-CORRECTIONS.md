# Phase 4 WP1 — Gate B preparation corrections (D4-39 consolidated corrective work)

Builder responses to the independent preparation review. The review's finding text is the auditor's and is
preserved, unaltered, in its own file; nothing here rewrites it. Builder-found issues are in
[`issues.md`](issues.md) and cross-referenced.

**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE.** Every shakedown observation cited here is non-evidentiary (D4-38).
Gate B preparation: **REVISIONS REQUIRED**. AU-9: **NOT AUTHORIZED**. Gate B: **NOT ACCEPTED**. Gate C: **NOT
AUTHORIZED**. WP2: **HOLD**. Persistent VM work and AU-7 NFS/NAS execution: **DEFERRED**. No builder correction below
is independently accepted; each awaits independent verification.

- Authorization: **D4-39** ([`PHASE-4-DECISIONS.md`](PHASE-4-DECISIONS.md)), 2026-12-04; identifier confirmed free.
- Independent review (preserved unaltered): [`PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md),
  SHA-256 `06c0215380a6bdd1de480ea699d3a61726fd84578b53c32d021112dd9f73b05e` (identical to the owner's file).
- Starting commit: `cf000438416f65b6a90ff85ac89979366820d36f` (verified 2026-12-04: branch `phase-4-gate-b-feasibility`,
  clean, local = remote; `origin/phase-4` = `776af970c506a22314938f1a5397341709d1574f`, `origin/main` =
  `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`). Final commit: see §2.

## 1. Executive summary

Every independent finding now has a builder disposition. The four blocking feasibility contradictions each have a
candidate that stays inside the accepted architecture, uses existing platform facilities and adds no privilege,
account, runtime dependency or Flyway version change:

| Blocker | Candidate (not adopted) | Discriminating shakedown result (non-evidentiary) |
|---|---|---|
| GB-IR-01 process identity | Linux kernel start ticks (`/proc/<pid>/stat` field 22) in the initial PID namespace; Windows: query-limited open, and a PID that cannot be opened is "absent" only if missing from the complete system process list (Toolhelp + `tasklist`) | Baseline still FAILS (Linux clock step; Windows cross-account live-owner reclaim). Candidate: no live owner excluded on any cell; Proof 2 (f) PASS on all four cells (Windows in sd-17); recovery after confirmed exit on every pair; Linux and Windows-administrator identity stable across ±90 s |
| GB-IR-02 migration atomicity | `flyway.postgresql.transactional.lock=false` (Flyway 12.4.0's supported single-connection path, session advisory lock) plus refusal of non-transactional migrations | xmin-proven shared transaction; Proof 1 (e), (h), (o) PASS on all four cells under the candidate (baseline FAIL ×4) |
| GB-IR-03 Linux exclusion | (a) units in `/usr/local/lib/systemd/system` with native mask; (b) accepted `/etc` layout with an exclusion drop-in | both PASS on L16/L18 incl. manual-start probe and exact restoration; reboot persistence unobserved |
| GB-IR-04 backend identity | own backend and exact-backend wait through `pg_stat_get_backend_*`, typed start (epoch µs) — implemented as an authorized correction | PASS on L16/L18 with the census readable and revoked; §8.4 |

Owner decisions are needed before any candidate becomes the governing design (§16). The AU-6 binary difference is
fully explained (packaging only, build time zone; §4 CW-7). GAS-P4-008 is corrected on the branch with a negative
control. GAS-P4-007: 120 instrumented repetitions without recurrence (cause of the single original failure not
established). The regression of the independently closed findings is clean on all four cells, including F-R at the
accepted workload (sd-18). Two items remain incomplete: the CW-5 cross-operation repair schedule is implemented but has
no valid observation yet (three fixture defects found and corrected; the last run was lost to Maven Central rate
limiting), and the recurring Ubuntu bootstrap failures are now verified as upstream HTTP 429 rate limiting, which
retries cannot overcome.

## 2. Commit identities

Starting `cf000438416f65b6a90ff85ac89979366820d36f`. Commits of this assignment (all on `phase-4-gate-b-feasibility`,
fast-forward only):

| Commit | Content |
|---|---|
| `ff7cf1f` | D4-39 record; independent review preserved; corrections tracking |
| `e12e80e` | CW-1 process-identity candidate; P1 and Proof 2 (f) baseline + candidate; CW-8 controls |
| `4e8a6a0` | CW-4 backend identity correction (prototype class `EffectOwnerTokens`) and probe |
| `0dd68fc` | CW-2 single-connection Flyway candidate, xmin probe, Proof 1 (e)/(h)/(o) reruns |
| `3234316` | CW-3 Linux exclusion candidates |
| `437d9ee` | CW-6 Windows (g) NOT RUN; seam relabelled diagnostic |
| `8d3ce12` | CW-10 Maven bootstrap |
| `6a1a633` | shakedown request sd-20261204-15 |
| `ebdda42` | CW-7 AU-6 provenance |
| `5f1f51a` | GAS-P4-008 correction (accepted Phase 2 code; separately identifiable) |
| `9e51872` | GAS-P4-007 investigation runner |
| `623bc30` | CW-5 cross-operation repair schedule |
| `a993d9c` | CW-9 archive inventory and upload manifest |
| `3cf73ae` | sd-15 harness corrections (identity propagation, P1-5 verdict), CW-8 addendum, report draft |
| `65d9725`, `bfc19b8`, `1321f57`, `f72df6e`, `d0d5e03`, `71f7c6a` | shakedown requests sd-16 … sd-21 (with `ae8870b`, `d803651`, `f39fcc5` and the CW-5 fixture corrections) |
| final | this report, inventories and records (§14 gives the final SHA) |

## 3. Owner authorization

D4-39 (Parts A–I) recorded on the feasibility branch only. **Administrative reconciliation required:** copy D4-38 and
D4-39 into the `phase-4` register when the owner next authorizes a change there.

## 4. Work completed by package

### CW-1 Process identity (GB-IR-01, PREP-009)

**Failure mechanism (source).** `ProcessIdentityClassifier.JAVA` = `ProcessHandle.of(pid).map(h -> h.info().startInstant())`.
(1) Linux: the JDK derives `startInstant` from the boot time in `/proc/stat`, which the kernel recomputes from the wall
clock, so a clock step changes a live process's "start" → DIFFERENT (SD-07, sd-15 P1-5 baseline FAIL again). (2)
Windows: `ProcessHandle.of` opens with `PROCESS_QUERY_LIMITED_INFORMATION`; a process of another virtual service
account denies it and Java returns empty, which the classifier maps to ABSENT (`ProcessIdentityClassifier.java:49–58`).
(3) `AppSubject`/`ScratchApp` grant exclusion on ABSENT or DIFFERENT, so `EffectIntervals.enter` reclaimed a live
owner's interval (SD-11/13 Windows (f)). Every path that reclaims through `EffectIntervals.enter` (T-6) depends on this:
worker processing, recovery, repair, settlement (`SettlementOwnership.establish`), cancellation, and the filesystem
effects that follow; the maintenance tool's backend classification is separate (PostgreSQL backends).

**Candidate** `gateb/src/gateb/identity/OsProcessIdentity.java`, selected only by `GATEB_IDENTITY=os-candidate`
(`gateb/harness/gateb/app/IdentityMode.java`); the baseline stays the default so the adverse results reproduce.
Linux: field 22 of `/proc/<pid>/stat` (clock ticks since boot; never recomputed); refuses outside the initial PID
namespace (`pid:[4026531836]`), under `hidepid`/`subset=pid`, on access denial, malformed text, or a read error while
the entry still exists; ABSENT only when the procfs entry is gone. Windows: an opened process gives its creation time;
an unopenable PID is UNKNOWN (refuse) if listed by either the Toolhelp snapshot (`ProcessHandle.allProcesses`) or
`tasklist.exe`, ABSENT only if listed by neither; list errors refuse. 22 new self-checks (synthetic procfs and lists).
Representation: Linux stores `1970-01-01T00:00:00Z + ticks µs` in the existing `effect_owner_started_at` column
(equality only) — a semantic change of that column needing an owner decision.

**Results** (§12): sd-20261204-15.

### CW-2 Migration atomicity (GB-IR-02, PREP-010)

**Mechanism (Flyway 12.4.0 bytecode, pinned jar).** `JdbcTableSchemaHistory` writes through
`Database.getMainConnection()`; `DbMigrate` executes on `Database.getMigrationConnection()`, which returns the main
connection only when `useSingleConnection()`; `PostgreSQLDatabase.useSingleConnection()` is
`!PostgreSQLConfigurationExtension.isTransactionalLock()`, default `true`. So with the accepted (default)
configuration the history row is written on a second connection in its own transaction: V9005's table committed
without its history row (SD-11, SD-14), the rerun hit a duplicate relation, and SEED split. With
`flyway.postgresql.transactional.lock=false` the migration and its history row are written inside one
`ExecutionTemplate` transaction on one connection, under a session-level advisory lock.

**Candidate** (`GatebFlyway.Mode.SINGLE_CONNECTION`; `TransactionBoundaryGuard`): that property, plus refusal before
`migrate` of any pending migration that cannot run in a transaction, plus a callback that refuses an auto-commit
migration. Verification (`Proof1Recovery.cw2Probe`, fresh sessions): history `xmin` equal to the created relation's
`pg_class` `xmin` and to its data row's `xmin` for every step (actual transaction membership, not connection
identity); the baseline characterised as different transactions; two concurrent migrators; a `CREATE INDEX
CONCURRENTLY` migration refused with no history row and no index. Proof 1 (e), (h), (o) rerun unchanged under the
candidate with the commit barrier, recorded as "(e) single-connection" etc., with the extra assertion that the
migration's effect follows the history decision.

### CW-3 Linux maintenance exclusion (GB-IR-03, PREP-011 1)

`systemctl mask` writes a `/dev/null` link in `/etc/systemd/system`, which cannot replace a unit file the accepted
installer (`deploy/linux/install.sh:45–49`) put there. Two candidates, both exercised on a real systemd unit with a
restart policy in Proof 1 (g) (`ServiceFreeze.LinuxExclusion`):
(a) **vendor layout**: unit in `/usr/local/lib/systemd/system` (the systemd path for locally installed software, below
`/etc` in precedence), native disable + mask — diagnostic only (GB-IR-03; not the accepted layout);
(b) **drop-in on the accepted layout**: `/etc/systemd/system/<unit>.d/zz-gas-maintenance-exclusion.conf` with
`ConditionPathExists=/nonexistent/…` (no start by any trigger, restart or boot) and `RefuseManualStart=yes`, written
before `disable --now`, removed first at X-3 (d), verified in M-4 from systemd's own `DropInPaths`/`RefuseManualStart`.
Both record, while excluded, a manual `systemctl start` attempt and whether any producer process appeared, and
systemd's `UnitFileState, ActiveState, SubState, FragmentPath, DropInPaths, RefuseManualStart, ConditionResult`.
The accepted-layout baseline keeps its refusal under "(g)".

### CW-4 PostgreSQL backend identity (GB-IR-04, PREP-011 3) — authorized correction

`EffectOwnerTokens` (prototype class): own backend = `pg_backend_pid()` and its start from
`pg_stat_get_backend_start(i)` for the id `i` in `pg_stat_get_backend_idset()` whose `pg_stat_get_backend_pid(i)` is
the own PID — backend identifiers are resolved to PIDs, never assumed equal; the start is stored as whole epoch
microseconds (session time zone and DateStyle independent; the former `backend_start::text` was session-formatted).
Exact-backend wait: present if a backend with the recorded PID has the recorded start, or has a hidden start and this
role's user id (fail closed); a backend on the PID with another role (`pg_stat_get_backend_userid`, readable without
privilege) or another start is a different backend; no backend on the PID = exited (PostgreSQL removes a backend's
status entry only after its transaction has ended); an unrecorded start never establishes absence; errors propagate.
No statistics role, signalling or superuser authority (checked in the probe: `read_all_stats=false
signal_backend=false superuser=false`). Proof 2 "(p) backend identity" probe: function/census agreement; replacement;
fail-closed; other-role hidden-row backend; closed backend; each with the census readable and revoked.

### CW-5 Cross-operation repair settlement (GB-IR-05, PREP-007 2)

`FoRunner.crossOperationRepair` (F-O case "cross-operation repair"): a real REPAIR (accepted `RepairService` +
worker + `QuarantineMoves` path) whose quarantine settlement must release every claim at its target, including a
PRIOR operation's claim (fixture-inserted, lower uuid) whose interval a live owner holds. Asserted: refusal with the
database (Q record, unresolved records, both operations' claims and states) and the volume's files unchanged while the
owner lives; after its confirmed exit, the settlement EDT's leading prefix is exactly [prior, repair] in ascending uuid
order, the object QUARANTINED and the prior claim released; F-O analyzer clean. Strict detector controls: a deliberate
file change must be reported by the snapshot comparison, and a write injected before the prefix of the recorded
settlement EDT must make the analyzer FAIL. The late-discovery path stays covered by F-O "late".

### CW-6 Windows real-kernel stall scope (GB-IR-06, PREP-006)

Windows Proof 2 (g) is recorded **NOT RUN** (real-kernel stalled copy and rename; no authorized method); the seam run is
"(g) Java-seam diagnostic" (not OD-R5, no credit). Corrected in `Proof2Extra.caseG`, `Matrix`, the results document and
a correction note in the reviewed preparation report; earlier RUNS.md entries are preserved. Windows (b) stays the
OD-R5 labelled seam. Linux device-mapper stalls and their kernel witness unchanged. Investigation: §16 D-5.

### CW-7 AU-6 legacy provenance (GB-IR-07)

Preserved: source commits `c494d6ac…`, `9eb66ea8…`; workstation `3831dc58…`, `94dab4bb…`; hosted `3ec9680e…`,
`9b9ec112…`. Findings (read-only, `gateb/legacy/compare-jars.py`, hosted JARs from the sd-14 archive):
- a third workstation build (default zone America/New_York) reproduced `3831dc58…` and `94dab4bb…` exactly;
- workstation vs hosted: identical size, entry membership, order and the content of every entry, nested
  `BOOT-INF/lib` JARs included; only the NTFS timestamp extra field (0x000a) of 389/583 and 419 equal-content entries
  differs, by exactly 4 h = the zone offset applied to `project.build.outputTimestamp=2026-10-28T00:00:00Z`:
  **packaging-only, build-environment (JVM time zone)**; no dependency or compiled-content difference;
- a workstation build with only `-Duser.timezone=UTC` reproduced the hosted `3ec9680e…` and `9b9ec112…` exactly.
So each identity set is reproducible from the authorized sources; neither replaces the other. The build now reports
its time zone and which recorded set it reproduced (`AU-6-artifacts.txt` keeps the workstation lines and records the
UTC values separately). Which set governs a formal run: §16 D-6.

### CW-8 PID-reuse assertions and history (GB-IR-08)

History corrected in `test-evidence/gate-b-shakedown/RUNS.md` (addendum): the omitted sd-11 L16/L18 (f) FAIL, its
predicate (`startsWith("HELD")` against "reclaim HELD interval=…"), the `dd34dc3` correction, cells that ran it (sd-13
L18 only; L16 did not run). Harness: `reclaimed()` / `refusedReclaim()` plus a rejection control (true start → must
refuse), in both identity modes. sd-15 L16 and L18: positive control reclaimed, rejection control refused, baseline
and candidate. Simulated reuse (Proof 2 (f)) and real reuse (P1-6) are labelled separately.

### CW-9 Evidence completeness (GB-IR-09)

`test-evidence/gate-b-shakedown/ARCHIVE-INVENTORY.csv` (`gateb/ci/archive-inventory.py`, read-only; the 55 original
ZIPs hashed before and after: unchanged): one keyed row per artifact (outer digest vs preservation record, inner
manifest verification with exact case-sensitive names, classification), one row per member outside a manifest (64
helper documents: RUNS.md ×40, ARTIFACTS.md ×12, legacy-artifacts.txt ×12), explicit NO-ZIP rows (SD-01 L16, SD-05,
SD-12) and HELPER-ONLY-NO-PAYLOAD (SD-06 L18, SD-13 L16). Future runs: `gateb/ci/upload-manifest.py` writes
`UPLOAD-MANIFEST.tsv` into every upload (request, run, attempt, commit, cell, job status, payload status, every file
with sha256, bytes and class). Retrieval metadata for new runs: §13.

### CW-10 Hosted preparation reliability (GB-IR-10, PREP-001)

Verified facts: the exact-review Ubuntu `prepare` job failed in the wrapper's `wget` of the pinned Maven 3.9.11 zip
(job 144185888954; its cause not recorded publicly). In sd-17 and sd-19 one Ubuntu cell each failed the same way; the
diagnostic probe added in `f39fcc5` recorded the cause in sd-19: **HTTP 429 Too Many Requests** from
`repo.maven.apache.org` to that runner (upstream rate limiting; three attempts over ~90 s all refused). Retrying
cannot overcome a sustained 429. A durable remedy needs either a cache of the verified distribution (e.g. the
`actions/cache` action keyed on the pinned SHA-256 — an additional workflow action, owner decision) or acceptance that
a cell can be lost to upstream rate limiting and is re-requested; nothing of this kind was adopted. Correction:
`gateb/ci/bootstrap-maven.sh` runs the wrapper's own bootstrap (pinned URL, wrapper-verified SHA-256) before every
Gate B Maven step and legacy build, at most 3 visible attempts (`::warning::` with verbose wrapper output), then a
hard `::error::`; only the distribution download is retried, never a build, test or assertion. Ordinary CI
(`ci.yml`) unchanged.

### CW-11 Accepted-baseline regressions

- **GAS-P4-006**: independent acceptance recorded; corrected tests, `ReceiverHandOff`, bounded completion and negative
  controls untouched; not transferred.
- **GAS-P4-007**: `JobLeaseRunner` (shakedown item "GAS-P4-007", not a plan item) runs the failing schedule (2 s lease,
  250 ms renewal, handler held 4 s) N times against the unchanged accepted `JobRunner`, with an independent row
  observer (each committed renewal, the largest gap between committed renewals, the observer's own scheduling gaps), a
  competing worker every 200 ms (any claim = overlapping owner), the runner's own warnings, and a deliberate expiry
  control. Source analysis: the job stays RUNNING after `runOne()` returns true only when `complete()` finds the lease
  lost locally (`JobExecution.leaseHeld()`), or the DB refuses `succeed` (`lease_until >= clock_timestamp()` or token),
  or a renewal was refused/raised (`markLost`); all three are logged warnings and are safe (no outcome recorded,
  later reclaimed). A RUNNING result therefore indicates a lease loss, whose cause (stall ≥ 2 s versus defect) the
  observer's gap measurement discriminates. Results: §12.
- **GAS-P4-008**: corrected (`5f1f51a`): POSIX directory created with `PosixFilePermissions.asFileAttribute(rwx------)`
  (owner-only from first visibility), then set to exactly owner-only; a concurrent `FileAlreadyExistsException` is
  validated like any pre-existing path (link, type, broad access) instead of refused; Windows ACL validation unchanged.
  Tests: 8 callers × 25 rounds succeed, mode `rwx------`; existing private directory usable; file at path refused;
  link and broad-access refusals kept. **Negative control:** the concurrency test fails against the uncorrected class
  (`FileAlreadyExistsException` → "cannot be used"). Observed consequence: availability failure; no disclosure was
  observed. §12.1 C no longer pre-creates staging.

### CW-12 Readiness and regression coverage

See §11 (requirement → runner → assertion → evidence inventory) and §15.

## 5. Independent findings GB-IR-01 … GB-IR-10

| Finding | Builder disposition | Objective closure criteria |
|---|---|---|
| GB-IR-01 BLOCKING | **OPEN — OWNER DECISION REQUIRED** (candidate demonstrated; §8.1, §16 D-1) | Owner approves the identity representation and namespace policy; candidate passes P1 1–6 and Proof 2 (f) on all four cells under accepted accounts, including the cross-account Windows pairs |
| GB-IR-02 BLOCKING | **OPEN — OWNER DECISION REQUIRED** (supported configuration candidate; §8.2, §16 D-2) | Owner approves the migration configuration; xmin membership, (e)/(h)/(o) and concurrency pass on all four cells |
| GB-IR-03 BLOCKING | **OPEN — OWNER DECISION REQUIRED** (two candidates; §8.3, §16 D-3) | Owner selects layout or drop-in; supported path exact on the selected layout; reboot persistence observed on an authorized persistent host |
| GB-IR-04 BLOCKING | **CORRECTED — PENDING INDEPENDENT VERIFICATION** | Probe and (p) pass on all four cells; no added privilege |
| GB-IR-05 MAJOR | **PARTIALLY CORRECTED** — runner and detector controls implemented; no valid observation yet (sd-16, 18, 19, 20 INVALID on fixture defects, each diagnosed and corrected; sd-21 lost to HTTP 429) | F-O "cross-operation repair" PASS with both detector controls on all cells |
| GB-IR-06 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** (attribution); the real-kernel Windows (g) requirement remains **OPEN — OWNER DECISION REQUIRED** (§16 D-5) | Code/docs carry no (g) OD-R5 attribution; (g) on Windows NOT RUN until an authorized method exists |
| GB-IR-07 MAJOR | **OPEN — OWNER DECISION REQUIRED** (difference explained; §16 D-6) | Owner selects the formal identity policy; build enforces it before launch |
| GB-IR-08 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** | History addendum present; positive and rejection controls PASS on L16 and L18 (sd-15: done) |
| GB-IR-09 MINOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** | Inventory reconciles with the independent §10; new uploads carry UPLOAD-MANIFEST.tsv |
| GB-IR-10 MAJOR | **OPEN — OWNER DECISION REQUIRED** — bounded, diagnosable bootstrap in place; the cause is now verified as Maven Central HTTP 429 (sd-19, sd-21), which retries cannot overcome; a durable remedy (cache of the verified distribution) needs an added workflow action | Owner decision on a cache; then green `prepare`/legacy jobs across repeated runs |

## 6. PREP-001 … PREP-011

| ID | Independent | Builder disposition |
|---|---|---|
| PREP-001 | PARTIALLY CLOSED | PARTIALLY CORRECTED: traceable inventory (§11), bootstrap (CW-10); V-H 5–6 outstanding |
| PREP-002 | CLOSED | PREVIOUSLY INDEPENDENTLY CLOSED — REGRESSION CHECKED (FrT0Rule/FrEvaluator untouched; F-R workload: §15) |
| PREP-003 | CLOSED | PREVIOUSLY INDEPENDENTLY CLOSED — REGRESSION CHECKED (untouched) |
| PREP-004 | CLOSED | PREVIOUSLY INDEPENDENTLY CLOSED — REGRESSION CHECKED (FileIdentity untouched) |
| PREP-005 | CLOSED | PREVIOUSLY INDEPENDENTLY CLOSED — REGRESSION CHECKED (Handle pin and tamper control unchanged; ran in `prepare`) |
| PREP-006 | PARTIALLY CLOSED | PARTIALLY CORRECTED (attribution); Windows real-kernel (g) OPEN — OWNER DECISION REQUIRED |
| PREP-007 | OPEN | OPEN — FURTHER INVESTIGATION REQUIRED until each limitation below holds on all cells (§9) |
| PREP-008 | CLOSED | PREVIOUSLY INDEPENDENTLY CLOSED — REGRESSION CHECKED (guards and separate paths unchanged; proof jobs skipped in every run) |
| PREP-009 | OPEN | OPEN — OWNER DECISION REQUIRED (= GB-IR-01) |
| PREP-010 | OPEN | OPEN — OWNER DECISION REQUIRED (= GB-IR-02) |
| PREP-011 | PARTIALLY CLOSED | (1) OPEN — OWNER DECISION REQUIRED; (2) previously supported, unchanged; (3) CORRECTED — PENDING INDEPENDENT VERIFICATION |

## 7. GAS-P4-006 … GAS-P4-008

| ID | Builder disposition |
|---|---|
| GAS-P4-006 | Independently CLOSED for the test-only correction; preserved; transfer not performed |
| GAS-P4-007 | OPEN — FURTHER INVESTIGATION REQUIRED (lower priority; §12): 120/120 clean repetitions, cause not established |
| GAS-P4-008 | CORRECTED — PENDING INDEPENDENT VERIFICATION (`5f1f51a`, feasibility branch only) |

## 8. The four blocking investigations — results

All results are HARNESS SHAKEDOWN — NOT GATE B EVIDENCE (runs: sd-15 47278053052, sd-16 47281791954, sd-17 47281851125,
sd-18 47285667288).

### 8.1 GB-IR-01 process identity

| Required case (§7.4) | Baseline (preserved) | CW-1 candidate |
|---|---|---|
| Same live process | Linux SAME; Windows cross-account ABSENT (FAIL) | SAME (same account, administrator); REFUSE cross-account (safe) — all four cells |
| Confirmed terminated process | ABSENT | ABSENT on all cells, including cross-account Windows (recovery proceeds) |
| Recycled PID (REAL reuse, P1-6) | DIFFERENT | DIFFERENT on all four cells |
| Simulated reuse (labelled) | DIFFERENT | DIFFERENT (P1-6, Proof 2 (f) positive control) |
| Unrelated live process with its true start (rejection control) | refused | refused (L16, L18, W16, W18) |
| Clock adjustment ±90 s | Linux DIFFERENT after the step (FAIL, sd-15/17) | Linux SAME at every sample; Windows administrator observer SAME at every sample; Windows cross-account REFUSE throughout (INCONCLUSIVE: safe, not observable) |
| Reboot identity change | not available without persistent hosts | not exercised (VM requirement; §17) |
| Same-account / cross-account | cross-account Windows ABSENT → live-owner reclaim | refuse while alive, reclaim after confirmed exit (Proof 2 (f) PASS W16/W18 in sd-17, L16/L18 in sd-15/17) |
| Administrator owner → virtual-account follower | reclaimed live owner (FAIL) | refused while alive (sd-17) |
| Virtual-account owner → administrator follower | refused | refused while alive |
| Access denial | read as absence | REFUSE (listed by Toolhelp and tasklist but not openable) |
| Unavailable / malformed / ambiguous identity | n/a | REFUSE (self-checks: malformed stat, other pid, hidepid, namespace, read error, list unavailable) |
| Process exit during observation | n/a | ABSENT only if the procfs entry is gone (self-check); else REFUSE |
| Live owner in target I/O | Linux Proof 2 (b)/(g) device-mapper stall: refused | same mechanism (Linux); Windows real-kernel I/O not available (D-5) |
| Recovery after confirmed termination | yes | yes, every pair |

Safety criteria (§7.5): no live owner excluded in any candidate observation; no reclaim on denied or unavailable
observation; stable identity across the clock change wherever the identity is readable; process replacement read
DIFFERENT; recovery after confirmed exit on every pair; no privilege, account or dependency change; no termination
authority used. Remaining: representation and namespace policy (D-1), reboot behaviour (VM).

### 8.2 GB-IR-02 migration atomicity

| Required verification (§8.3) | Result (candidate, all four cells, sd-16) |
|---|---|
| Effects and history share the boundary | history `xmin` = relation `pg_class` `xmin` = data-row `xmin` for 9003–9005; baseline: different for every step |
| SEED atomicity | (h)/(o) SEED in doubt, terminate and release: all-or-none (PASS) |
| Unresolved live COMMIT stays UNDECIDED | (e)/(h)/(o) "decision while alive" UNDECIDED_BACKEND_PRESENT (PASS) |
| Terminated committing backend classifiable | NOT COMMITTED; effect absent with history ("effect follows history" PASS) |
| Released COMMIT durable | COMMITTED; effect present with history |
| No effect without history | asserted in every (e) branch (PASS) |
| Retry after rollback, no duplicate object | (e) terminate branch rerun succeeds; history 9001–9005 true |
| Concurrent migrators serialized | two concurrent: executed 0 and 3; each version once |
| Installation fence and locking | (b), (m) PASS; session advisory lock serialization above |
| Bootstrap preserves one Archive ID | (h) single-connection PASS |
| Non-transactional migration | refused before anything applied (no history row, no index) |

Baseline (e), (h), (o) FAIL on all four cells (preserved). The candidate satisfies the existing contract (E-5 unchanged);
the configuration is an owner decision (D-2).

### 8.3 GB-IR-03 Linux exclusion

Both candidates on L16 and L18 (sd-16): negative control refused (restart policy left in place); supported entry with
a real systemd unit with `Restart=on-failure`; while excluded a manual `systemctl start` produced no producer process;
X-3 (d) restored the recorded `UnitFileState`, `Restart` and enablement exactly (configuration before = after, apart
from the running state); restart afterwards. Recorded systemd fields: UnitFileState, ActiveState, SubState,
FragmentPath, DropInPaths, RefuseManualStart, ConditionResult. Accepted-layout mask: still refused (FAIL, preserved).
**Not observed:** reboot persistence, interrupted entry between drop-in and disable (the snapshot-reuse path is the
existing M-2 retry), upgrade from the existing layout — the latter is an installer change (D-3). The vendor-layout run
is a diagnostic candidate and not the accepted layout.

### 8.4 GB-IR-04 backend identity

Probe and (p) PASS on all four cells (sd-15): the function-derived own start equals the census; a same-role backend
with its true start present, with another start absent (replacement), with no recorded start present (fail closed);
an other-role backend with its true start (its start hidden from the runtime: the hidden-row condition) not taken for
the recorded own backend; a closed backend absent within 10 s; identical with the census revoked; runtime role holds
no statistics, signalling or superuser authority. (p): census unreadable (42501), no advance while the owner lived,
verified completion after its exit. A hidden-row variant inside the full (p) reclaim schedule (owner and follower
under different roles) is not separately constructed: the runtime's T-2 waits only on its own role's backends; the
smallest discriminating method is the probe's other-role case above.

## 9. PREP-007 limitations, reassessed individually

| Limitation | Status at D4-39 | Evidence / remaining |
|---|---|---|
| 1 Settlement prefix | F-O paths and late (rollback + rediscovery) PASS on all cells (sd-16, sd-18) | complete-set across operations awaits a valid CW-5 observation |
| 2 Cross-operation repair settlement | Runner implemented (CW-5); no valid observation (INVALID ×4 on fixture defects; last run lost to HTTP 429) | OPEN |
| 3 STAGED receiver hand-off | Unchanged since D4-38; GAS-P4-006 test controls accepted independently | keep event/size/no-abandonment checks |
| 4 Transaction and connection closure | T-2 census dependence removed (CW-4); F-T, Proof 2 (d)/(k) PASS (sd-15, sd-18) | independent verification of CW-4 |
| 5 F-R role / workload | F-R acceptance PASS on all four cells at `1321f57` (sd-18): 100 receiving operations, 5 s, every operation credited in every interval | re-check at any later baseline |
| 6 Exact restoration | Windows exact (sd-13/14, sd-16 (g) PASS); Linux exact on both candidates; accepted layout still blocked | D-3 |

PREP-007 stays **OPEN**: limitation 2 has no valid observation, 1 depends on it, and 6 depends on D-3.

## 10. Corrective implementations and governing requirements

| Implementation | Governing requirement |
|---|---|
| OsProcessIdentity (candidate) | contract §5.3 E-1/E-2, Proof 2 (f)/(q), plan §5.1 P1 |
| SINGLE_CONNECTION Flyway (candidate) | contract E-5, B-3, §§7.4, 9.2; Proof 1 (e), (h), (o) |
| Linux exclusion candidates | contract §6.4 M-2/M-4/X-3; Proof 1 (g) |
| EffectOwnerTokens T-2 (correction) | contract T-2, §10.1; Proof 2 (p) |
| F-O cross-operation repair | contract §5.4.1–5.4.2, T-3; F-O |
| Windows (g) NOT RUN | D4-37 OD-R5; contract §12 Proof 2 (g) |
| AU-6 provenance reporting | D4-37 AU-6 |
| CW-8 controls | Proof 2 (f), P1 point 6 |
| Inventory/upload manifest | D4-37 AU-10, D4-38 A |
| Maven bootstrap | D4-37 AU-4 |
| StagingArea | accepted Phase 2 requirement 2 (staging protected), GAS-P4-008 |

## 11. Readiness and coverage inventory

[`PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`](PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md): requirement → runner →
assertion → latest evidence → status class, for every case, with the AU-7 and VM deferrals explicit.

## 12. Targeted shakedown results (non-evidentiary)

| Request | Run | Commit | Scope | Cells | Builder classification |
|---|---|---|---|---|---|
| sd-20261204-15 | 47278053052 | `6a1a633` | P1, Proof 2 | 4/4 | CW-1 Linux decisive; CW-4 PASS ×4; CW-8 PASS L16/L18; Windows (f) candidate INVALID (harness defect, fixed `3cf73ae`) |
| sd-20261204-16 | 47281791954 | `65d9725` | Proof 1, F-O, 12.1, GAS-P4-007 | 4/4 | CW-2 candidate PASS ×4 (baseline FAIL ×4); CW-3 both candidates PASS L16/L18; GAS-P4-007 120/120 SUCCEEDED-ONCE + expiry control ×4; F-O five cases PASS ×4; cross-operation INVALID (fixture, fixed `ae8870b`) |
| sd-20261204-17 | 47281851125 | `bfc19b8` | P1, Proof 2 | 3/4 (L18 no payload: Maven bootstrap) | Windows (f) candidate PASS W16/W18; administrator-observer P1-5 PASS |
| sd-20261204-18 | 47285667288 | `1321f57` | V-H, V-R, P2, F-T, F-R, F-O, 12.1 | 4/4 | every regression case PASS on all cells (F-R acceptance, P2 1–9, V-R, V-H 1–4, F-T, F-O five, §12.1 A–C); V-H 5–6 NOT RUN; cross-operation INVALID (fixture) |
| sd-20261204-19 | 47293019226 | `f72df6e` | F-O | 3/4 (L18: HTTP 429) | F-O five PASS; cross-operation INVALID (repair bytes rejected at planning) |
| sd-20261204-20 | 47296043148 | `d0d5e03` | F-O | 4/4 | F-O five PASS; cross-operation INVALID (one processing call completed the repair before the block) |
| sd-20261204-21 | 47298754464 | `71f7c6a` | F-O | 0/4 | no observation: AU-6 legacy build refused by Maven Central (HTTP 429); matrix skipped |

Adverse observations retained: every baseline FAIL above; sd-15 Windows (f) candidate INVALID; cross-operation INVALID in
sd-16, 18, 19, 20; sd-17 and sd-19 L18 no payload and sd-21 no observation (Maven Central HTTP 429). Full per-run entries: `test-evidence/gate-b-shakedown/RUNS.md`.

**GAS-P4-007 disposition.** 120 instrumented repetitions of the failing schedule (30 per cell, both OSes, both
PostgreSQL versions including W18) completed exactly once each with no competing claim and no lease warning; the
expiry control showed reclaim only after expiry, one terminal success and no outcome from the expired attempt. The
original W18 failure did not recur and the source analysis shows its only routes (local lease loss, refused renewal,
refused completion) are logged lease losses that record no outcome (safe). Cause of the single original failure:
**not established** (its log needs authenticated access); a stall ≥ the 2 s lease remains the leading hypothesis but
is not proven. **OPEN — FURTHER INVESTIGATION REQUIRED** (lower priority): the runner now classifies any recurrence
from the observer's gap measurement; no production correction is supported by the evidence.

## 13. Evidence inventory and preservation

- Historical archive (55 ZIPs, unchanged): `test-evidence/gate-b-shakedown/ARCHIVE-INVENTORY.csv` (CW-9).
- New runs: artifacts `gateb-shakedown-<cell>` and `gateb-legacy-artifacts` per run, listed with IDs, byte counts,
  GitHub SHA-256 digests and expiry in `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-39.csv` (machine-readable,
  for the owner's preservation workflow; not downloaded here — artifact download needs authentication, which was not
  used). Each new upload carries `UPLOAD-MANIFEST.tsv`.
- Builder observations and independent corrections are kept side by side (RUNS.md entries unaltered; D4-39 addendum).

## 14. Ordinary CI and non-proof preparation

| Commit | Ordinary CI (`ci.yml`, L16/L18/W16/W18) | Gate B `prepare` (non-proof) |
|---|---|---|
| `6a1a633` | run 47278052906: success | Ubuntu and Windows success |
| `1321f57` (after the CW-4 and GAS-P4-008 production-class changes) | run 47285667512: success | Ubuntu and Windows success |
| final | see the chat report (run started at the final push) | — |

Intermediate CI runs were cancelled by later pushes (`ci.yml` cancels in progress per ref), as designed. Non-proof
preparation: `prepare` green on both OSes in every Gate B run of this assignment; per-cell bootstrap losses to HTTP
429: sd-17 L18, sd-19 L18, sd-21 legacy job (§12).

## 15. Accepted-regression verification

- Ordinary CI green on all four cells at `1321f57`, which contains every production-class change of this assignment
  (`EffectOwnerTokens` T-2, inert unless the Gate B prototype is installed; `StagingArea`). No accepted test was
  weakened, skipped or filtered; `StagingAreaTest` gained three tests.
- Independently closed findings, regression-checked in sd-18 on all four cells: PREP-002/-003 (F-R evaluator and
  workload: PASS), PREP-004 (P2 7, file identity: PASS), PREP-005 (pinned Handle and tamper control in every
  Windows `prepare`: PASS), PREP-008 (separate guards and paths; proof jobs skipped in every run).
- GAS-P4-006 test-only correction untouched; GAS-P2 behaviour preserved (ordinary CI).

## 16. Remaining owner decisions

[`PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md`](PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md): D-1 process
identity representation and namespace policy; D-2 migration configuration; D-3 Linux exclusion layout; D-5 Windows (g)
method or scope ruling; D-6 AU-6 identity policy; plus the VM scope extension and the `phase-4` register
reconciliation. D-4 needs no decision.

## 17. Persistent VM and deferred execution requirements

- V-H 5–6 (reboot, service restart, OS update, clone) on the two owner VMs — unchanged, DEFERRED.
- New, proposed: reboot identity change for D-1 (Linux `boot_id`/start ticks; Windows creation time) and reboot
  persistence of the D-3 exclusion — no PostgreSQL needed; needs a VM scope extension.
- Earliest appropriate point: after D-1 and D-3 are decided and before any AU-9 request.
- AU-7 NFS/NAS cases: NOT RUN (P3, Proof 2 (b)/(g) NFS, NAS-labelled Proof 1).
- The VM scripts and README were reviewed read-only; no defect requiring change was found. No VM was touched.

## 18. Recommended independent review scope

1. CW-1 candidate source (`OsProcessIdentity`, `IdentityMode`) and its sd-15/17 evidence, especially Windows
   cross-account behaviour and the namespace/hidepid handling.
2. CW-2 bytecode trace and the xmin membership method; (e)/(h)/(o) single-connection branches.
3. CW-4 `EffectOwnerTokens` T-2 functions against PostgreSQL 16/18 source semantics.
4. CW-3 drop-in semantics (condition reset by administrator drop-ins) versus the vendor layout.
5. CW-5 runner and fixture (prior claim, DAMAGED content) and its detector controls (sd-18).
6. GAS-P4-008 correction and its negative control; GAS-P4-007 investigation adequacy.
7. CW-7 provenance conclusion (compare-jars method); CW-9 inventory reconciliation with the independent §10.
8. Regression of the independently closed PREP-002…005, -008 (sd-18 and §15).

## 19. Authorization conformance

Within D4-39 and D4-38: work only on `phase-4-gate-b-feasibility`, fast-forward pushes only, remote checked before
each push; `phase-4` and `main` unchanged; no merge, pull request, tag, force-push or history rewrite; no AU-9 record
or variable, every proof job skipped; shakedowns only on disposable GitHub-hosted cells with manufactured data, each by
an explicit request record; no destructive action on the owner's workstation (local actions: compilation, unit tests,
two local Maven builds of the legacy commits, read-only reading of the owner's archive — its 55 ZIPs hashed before and
after, unchanged); no VM touched; no new dependency, privilege, service account, mirror or Flyway/Maven version
change; no permanent change of the token representation, identity model, migration policy or Linux layout (all
candidates selectable and default-off); production-class edits confined to the feasibility branch
(`EffectOwnerTokens` prototype, `StagingArea`); no credentials requested or exposed.

## 20. Expenditure

None. Public-repository GitHub Actions minutes and included subscription capacity only; no paid service, credit or
subscription. The unauthenticated GitHub API rate limit was reached once (waited, no expenditure).
