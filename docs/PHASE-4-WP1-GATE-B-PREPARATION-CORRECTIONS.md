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
| GB-IR-01 process identity | Linux kernel start ticks (`/proc/<pid>/stat` field 22) in the initial PID namespace; Windows: query-limited open, and a PID that cannot be opened is "absent" only if missing from the complete system process list (Toolhelp + `tasklist`) | Linux: baseline still FAILS P1-5 across the clock step; candidate SAME at every sample; P1-1…3, 6 and Proof 2 (f) PASS. Windows: §8.1 |
| GB-IR-02 migration atomicity | `flyway.postgresql.transactional.lock=false` (Flyway 12.4.0's supported single-connection path, session advisory lock) plus refusal of non-transactional migrations | §8.2 |
| GB-IR-03 Linux exclusion | (a) units in `/usr/local/lib/systemd/system` with native mask; (b) accepted `/etc` layout with an exclusion drop-in | §8.3 |
| GB-IR-04 backend identity | own backend and exact-backend wait through `pg_stat_get_backend_*`, typed start (epoch µs) — implemented as an authorized correction | PASS on L16/L18 with the census readable and revoked; §8.4 |

Owner decisions are needed before any candidate becomes the governing design (§16). The AU-6 binary difference is
fully explained (packaging only, build time zone; §4 CW-7). GAS-P4-008 is corrected on the branch with a negative
control. GAS-P4-007 has an instrumented investigation (§4 CW-11). PREP-007 limitation 2 now has an executable
cross-operation repair schedule (§4 CW-5).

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
| later | see the final section (§20) |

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

Verified fact: the exact-review Ubuntu `prepare` job failed in the wrapper's `wget` of the pinned Maven 3.9.11 zip
(job 144185888954). The network or upstream cause is not established (not inferred). Correction:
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
| GB-IR-05 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** (runner implemented; results §12) | F-O "cross-operation repair" PASS with both detector controls on all cells |
| GB-IR-06 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** (attribution); the real-kernel Windows (g) requirement remains **OPEN — OWNER DECISION REQUIRED** (§16 D-5) | Code/docs carry no (g) OD-R5 attribution; (g) on Windows NOT RUN until an authorized method exists |
| GB-IR-07 MAJOR | **OPEN — OWNER DECISION REQUIRED** (difference explained; §16 D-6) | Owner selects the formal identity policy; build enforces it before launch |
| GB-IR-08 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** | History addendum present; positive and rejection controls PASS on L16 and L18 (sd-15: done) |
| GB-IR-09 MINOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** | Inventory reconciles with the independent §10; new uploads carry UPLOAD-MANIFEST.tsv |
| GB-IR-10 MAJOR | **CORRECTED — PENDING INDEPENDENT VERIFICATION** (bootstrap); environmental cause unknown | Green `prepare` on both OSes and ordinary CI on all four cells at the final commit (§14) |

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
| GAS-P4-007 | see §12 |
| GAS-P4-008 | CORRECTED — PENDING INDEPENDENT VERIFICATION (`5f1f51a`, feasibility branch only) |

## 8. The four blocking investigations

Detailed in §4; shakedown evidence in §12.

## 9. PREP-007 limitations, reassessed individually

Filled from §12.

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

Filled from §12.

## 12. Shakedown results

Filled when classified.

## 13. Evidence inventory and preservation

Filled when classified.

## 14. Ordinary CI and non-proof preparation

Filled at the final commit.

## 15. Accepted-regression verification

Filled at the final commit.

## 16. Remaining owner decisions

Filled at completion.

## 17–20.

Filled at completion.
