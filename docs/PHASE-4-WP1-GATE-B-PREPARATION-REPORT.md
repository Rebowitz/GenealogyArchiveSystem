# Phase 4 WP1 Gate B: preparation completion and execution readiness report (D4-37, continued under D4-38)

| | |
|---|---|
| Date | 2026-12-01/02 (continuation); first part 2026-11-27 |
| Authority | D4-37 (AU-3 to AU-7, AU-10, OD-R5, OD-R10) and **D4-38** (2026-12-01: PREP-008 Option B shakedown, GAS-P4-006 correction, publication). **AU-9 NOT AUTHORIZED.** Gate B NOT ACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD. |
| Branch | `phase-4-gate-b-feasibility` (feasibility only; never merged) |
| Starting commit (continuation) | `13e0c742f6523d6dcf4bca239602018b4b13e61d` (published baseline before it: `b73b00f021349b78bba99de4493811cedb6d9cd1`) |
| Ending commit | see §1 |
| Environment | Owner's workstation (compilation, unit and targeted integration tests, synthetic self-checks only; scratch PostgreSQL 18.4 bound to 127.0.0.1); GitHub-hosted cells L16, L18, W16, W18 for regular CI and D4-38 shakedowns |

No feasibility proof was executed. Nothing in this report is Gate B evidence. Shakedown observations are labelled
**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE** and are never credited toward Gate B.

## 1. Commits and publication

| Commit | Content |
|---|---|
| `ac3a971`, `79b94e1`, `6dbe26b`, `a3f88ff`, `13e0c74` | First part (2026-11-27), published 2026-12-01 under D4-38 part C (fast-forward `b73b00f..13e0c74`) |
| `6c60038` | **GAS-P4-006** test correction (separate commit; test code only) |
| `8744bba` | GAS-GB-PREP-007 limitations 1, 2, 6 in the prototype |
| `5b493fd` | D4-38 record; shakedown authorization; case matrix; scratch world; V-R, F-T runners; F-R roles (limitation 5) |
| `d9d76a3`, `fb9fa9a`, `ccb0511`, later request commits | Shakedown requests (each a dedicated head commit) |
| `67c7671` | P1 and P2 runners; subject launcher; sd-01 corrections |
| `83f8377` | V-H, Proof 2, §12.1 B runners; application subject; barrier hooks |
| `af26885` | Issue dispositions; shakedown records |
| `1fc492f` | F-O paths and Proof 1 (c), (d), (l), (m) runners; V-H VM procedure; AU-6 per-run binaries |
| `5951d95`, `e3523d1`, `f4a3548`, `7c473a5`, `1518a63` | Shakedown-driven corrections (harness; and the prototype's bounded T-1 row wait), shakedown records |
| `ff72537`, `8cfb22f`, `b18a2a6`, `3579473` | Shakedown requests sd-04 … sd-07 |
| final commit | This report's final state (ending SHA in the chat report) |

All commits were published to `origin/phase-4-gate-b-feasibility` by ordinary fast-forward pushes (D4-38 part C).
`phase-4` (`776af970c506a22314938f1a5397341709d1574f`) and `main` were not touched. No merge, pull request, tag,
force-push or history rewrite.

## 2. Owner authorization record

D4-38 is recorded in `docs/PHASE-4-DECISIONS.md` on the feasibility branch (Decisions A, B, C as approved on
2026-12-01). The corresponding update of the governing `phase-4` branch is deferred, as instructed.

## 3. Implementation summary and changed components

- **Shakedown authorization (D4-38 A)**: `gateb/src/gateb/guard/ShakedownGuard*.java`, `gateb/src/gateb/run/RunMode.java`,
  workflow jobs `shakedown-guard` and `shakedown`; documented in `gateb/AU-9-GUARD.md` (§9 below).
- **Readiness and dispatch**: `Matrix` (case-level matrix; single readiness record), `Dispatcher`, `GateBRunner`
  (AU-9 entry; exits 5 while any case is missing), `ShakedownRunner` (D4-38 entry).
- **Scratch infrastructure**: `ScratchWorld` (database; candidate roles executed as written; authentic Flyway chain
  run by the administrative role; effective identities; barrier and barrier-hook seams), `ScratchApp` (runtime-role
  application; READY by the administrative role), `AppSubject` (separate application JVM with the prototype; the
  labelled Java filesystem-block seam), `Subject` and `Launcher` (child JVMs under self, sudo root, sudo service user,
  Windows virtual service accounts through the pinned WinSW; kill; exit confirmation by parent status and OS
  enumeration), `HostSetup`, `SqlTimeline`, `RecordingDataSource`.
- **Runners**: V-H (1-4), V-R (1-5, N), P1 (1-6), P2 (1-9), F-T (all three), F-O (paths), F-R, Proof 1 (c), (d), (l),
  (m), Proof 2 (a), (c), (h), (i), (j), (k), (o), (q), §12.1 B. Evaluators: `VhEvaluator`, `FoAnalyzer` (plus the
  existing F-R evaluator).
- **Prototype corrections** (production files on this branch, inert unless a harness installs the prototype):
  `QuarantineMoves`, new `SettlementOwnership`, `FileOperationRepository` (claimant read; prefix-restricted release),
  `GatebPrototypeHooks.prefixComplete`, `EffectIntervals.lastRefusal`; harness `ServiceFreeze`/`ServiceConfig`.
- **SQL (scratch only)**: candidate grant adds `pg_read_all_stats` to the administrative role; observer may read
  `file_operation_event`; `gateb_barrier_hooks.sql`.
- **V-H VMs**: `VmVhRecord`, `VhEvaluatorMain`, `gateb/vm/README.md` Step 7.

## 4. Issue dispositions (details in `docs/issues.md`)

| Issue | Severity | Disposition |
|---|---|---|
| GAS-P4-006 RecoveryIT intermittent failure | MINOR | **CORRECTED** (`6c60038`), pending independent verification |
| GAS-GB-PREP-001 Spring-dependent prototype / runners | MAJOR | PARTIALLY RESOLVED: most runners implemented; remaining cases in §8 |
| GAS-GB-PREP-002 F-R t0 rule | MAJOR | FIXED and retained; self-checks extended (delayed cycle never PASS) |
| GAS-GB-PREP-003 F-R incorrect-FAIL paths | MAJOR | FIXED and retained; self-checks extended (incomplete evidence never PASS) |
| GAS-GB-PREP-004 Windows fence identity | MAJOR | RESOLVED in the prototype; P2 runner exercises it under the service accounts; P2 under AU-9 decides |
| GAS-GB-PREP-005 Handle pin | MINOR | FIXED; fail-closed fetch verified in the Windows prepare job on every push |
| GAS-GB-PREP-006 Windows real-kernel stall | MINOR | OPEN; Java seam labelled; Proof 2 (b) not yet implemented |
| GAS-GB-PREP-007 Prototype limits | MAJOR | OPEN; per-limitation dispositions in §5 |
| GAS-GB-PREP-008 Shakedown before AU-9 | MAJOR | CLOSED: decided (D4-38 A) and implemented |
| GAS-GB-PREP-009 Shakedown findings | MAJOR | OPEN (new): two substantive observations for the owner (P1 Linux clock step; P1 Windows cross-account ABSENT), one prototype liveness defect corrected (bounded T-1), harness defects corrected; see §10 |

## 5. GAS-GB-PREP-007 limitations

| # | Limitation | Disposition |
|---|---|---|
| 1 | Quarantine settlement prefix | Corrected in the prototype (complete set, intervals before effects, complete prefix in UUID order, late-discovery rollback, prefix-restricted release; intent under the Q prefix). Not yet exercised by a runner. |
| 2 | Cross-operation settlement by a repair | Corrected (the Q operation's own interval or refusal). Not exercised; destruction and repair paths otherwise outside the wired list. |
| 3 | Receiver STAGED hand-off | Verified by source: refusal and retry follow the ownership rule; no runner exemption. Not yet observed in a run (Proof 2 (e)). |
| 4 | T-2 connection closure | Proof obligation kept; Proof 2 (k) implemented (explicit exact-backend absence check, never pool eviction). |
| 5 | F-R role and workload | Corrected: runtime role renews, observer reads back; blocked bodies retained and disclosed (needed for attribution; load unchanged). |
| 6 | Windows service restoration | Corrected: recorded configuration restored exactly and verified, or visible failure. Self-checked; not yet against real services. |

The item stays OPEN: limitations 1, 2, 3 and 6 are corrected or verified by source but not yet exercised by a run.

## 6. GAS-P4-006

Separate commit `6c60038`. Validation: local Windows/PostgreSQL 18.4: `RecoveryIT` 16/0 (with the new deterministic
test), `Phase2AuditCorrectionsIT` 129/0. Regular CI on `fb9fa9a` (run 46794028561): all four cells passed. Residual
limitations in `docs/issues.md`. Not independently verified.

## 7. Regular CI (`ci.yml`)

| Commit | Run | L16 | L18 | W16 | W18 |
|---|---|---|---|---|---|
| `13e0c74` (publication) | 46785001629 | pass | pass | pass | pass |
| `6c60038` | 46789958787 | pass | pass | cancelled (superseded by a newer push) | cancelled |
| `d9d76a3` | 46791959746 | cancelled | cancelled | cancelled | cancelled |
| `fb9fa9a` (includes GAS-P4-006 and PREP-007 corrections) | 46794028561 | pass | pass | pass | pass |
| `ccb0511` | 46797799678 | pass | pass | pass | pass |
| `8cfb22f` | 46806546229 | pass | pass | pass | pass |
| `b18a2a6` (includes the bounded T-1 prototype change) | 46810309892 | pass | pass | pass | pass |
| `3579473` | 46821231288 | pass | pass | pass | pass |
| final commit | see the chat report | | | | |

`ci.yml` cancels an in-progress run when a newer commit is pushed; the complete runs above are the record.

## 8. Proof-runner readiness matrix

Printed by `GateBRunner --readiness` from `gateb/src/gateb/run/Matrix.java` (the single record).

| Item | Implemented | Not implemented | Other |
|---|---|---|---|
| V-H | 1, 2, 3, 4 | — | 5, 6: owner VMs (procedure ready, installation not authorized) |
| V-R | 1, 2, 3, 4, 5, N | — | |
| P1 | 1-6 | — | |
| P2 | 1-9 | — | |
| F-T | nested-tx, nested-edt, outermost | — | |
| F-O | paths | opposite, renewal, stale-cas, late | |
| Proof 1 | (c), (d), (l), (m) | (a), (b), (e), (f), (g), (h), (i), (j), (k), (n), (o) | NAS-labelled: AU-7 |
| Proof 2 | (a), (c), (h), (i), (j), (k), (o), (q) | (b), (d), (e), (f), (g) local, (l), (m), (n), (p) | (b)/(g) NFS: AU-7 |
| §12.1 | B | A, C | |
| F-R | acceptance | — | |
| P3 | — | — | AU-7 |

Under AU-9 the dispatcher would exit 5 today. Nothing is replaced by a simplified demonstration: an unimplemented case
is NOT RUN with its reason.

## 9. Shakedown authorization and guard validation

Mechanism: `gateb/AU-9-GUARD.md`, "D4-38 shakedown authorization". Validation (non-destructive): self-checks (the
shakedown guard's acceptance and nine refusal conditions; the AU-9 guard refusing the shakedown record and variable;
distinct records and variables; observation-only wording; separate evidence root); the per-push `shakedown-guard` job
re-checks that AU-9 refuses in a shakedown context and that the shakedown guard refuses without its variable; locally,
`ShakedownRunner` exit 4 without the variable or record, and `GateBRunner`, `FrRunner`, `VhProbe` exit 3 also with
`GAS_GATEB_SHAKEDOWN` and `GAS_GATEB_AU9=D4-38` offered. On GitHub, pushes without a request commit recorded "No
shakedown invoked"; the `proofs` job was skipped on every run.

## 10. Shakedown runs, observations, defects and corrections

Full record: `test-evidence/gate-b-shakedown/RUNS.md` (built from the runs' public annotations and job results; raw
artifacts stay on GitHub because the session could not use repository credentials to download them). All runs are
kept, including failed and superseded ones.

| Request | Run | Head | Outcome of the run |
|---|---|---|---|
| sd-20261201-01 | 46791959764 | `d9d76a3` | V-R, F-T, F-R; L16 build failed (infrastructure); V-R 4 candidate-grant finding; 2 harness defects |
| sd-20261201-02 | 46794028337 | `fb9fa9a` | Skipped: workflow defect in the PREP-005 step |
| sd-20261201-03 | 46797799951 | `ccb0511` | First P1, P2, V-H, Proof 2, §12.1 runs; both substantive P1 observations; several harness defects |
| sd-20261202-04 | 46803483057 | `ff72537` | First F-O and Proof 1; prototype T-1 liveness defect; harness defects |
| sd-20261202-05 | 46806546204 | `8cfb22f` | Superseded before it started (a newer request replaced it in the queue) |
| sd-20261202-06 | 46810309897 | `b18a2a6` | Corrections confirmed (Proof 2 (j) PASS); L18 Maven download failed (infrastructure); (k) timing interaction |
| sd-20261202-07 | 46821231227 | `3579473` | All implemented cases observed PASS except: P1 5 (Linux) and P1 1-3, 5 (Windows) substantive; P1 6 Windows INCONCLUSIVE; F-O paths INCONCLUSIVE; P2 3, 4 Windows INVALID (open harness defect) |

**Substantive observations (owner attention; not corrected, plan §8.6):**
1. *P1 on Linux, clock step* (L16, L18, every run): after a +90 s wall-clock step a fresh JVM derives a live
   process's `ProcessHandle` start instant 90 s later and classifies it DIFFERENT. Under AU-9 this is a P1 FAIL and
   would let E-1 authorize an unsafe reclaim after a clock step.
2. *P1 on Windows, cross virtual account* (W16, W18, every run): an observer under one virtual service account gets
   `ProcessHandle.of(pid)` empty for a live process of the other, so it classifies it ABSENT (access denial conflated
   with absence). Under AU-9 this is a P1 FAIL for the Web/Worker account arrangement.
Both point at the E-1 process-identity mechanism (the D4-34-era hypothesis that Java 21 `ProcessHandle` suffices),
not at the token protocol. Candidate directions exist (a clock-independent Linux identity; an OS query that separates
denial from absence; one account for both producers), each needs an owner decision after the formal P1 run.

**Prototype defect found and corrected:** T-1's row wait was unbounded behind a surviving former backend (Proof 2
(j)); now bounded by a transaction-local `lock_timeout`, 55P03 reported as not acquired (`f4a3548`).

**Observed PASS on at least one cell (non-evidentiary):** V-H 1-4; V-R 1-5, N; F-T all; P1 4 (and 1-3 on Linux);
P2 1-9 (Linux), 1, 2, 5, 6, 7, 8, 9 (Windows); Proof 1 (c), (d), (l), (m); Proof 2 (a), (c), (h), (i), (j), (o),
(q), (k); §12.1 B; F-R. In sd-07 this held on all four cells for V-H, V-R, F-T, P2 (except 3, 4 on Windows),
Proof 1, Proof 2 and §12.1 B. F-O paths: no ordering violation in 6 EDTs, INCONCLUSIVE because of
unclassified writes and the unexercised U release path.

## 11. AU-6 legacy artifacts

| Artifact | Commit | SHA-256 (local, two identical builds) |
|---|---|---|
| Phase 3 accepted | `c494d6ac36e0930d56944d43762b1ffe138a1b6c` | `3831dc5817c030ced6ef89b8527557fbf951d22d478127b4c5a1d934f8a5b98d` |
| Phase 4 legacy | `9eb66ea8dc3595e131efa138258d8bd4288dae0d` | `94dab4bb66263606eb4ab8dfa912a105ef8948c689eabbaa6cab894b880f1e0e` |

The `legacy-artifacts` job built both on every push (success). From `1fc492f` it publishes the CI-built SHA-256 and
whether they equal the recorded ones; proof and shakedown cells download that run's binaries and verify them against
its `SHA256SUMS`, so every cell of a run uses the same identified binaries. Use of the Phase 4 artifact does not
accept its implementation.

## 12. Local VM preparation remaining

`gateb/vm/README.md` Steps 0-6 (owner) are unchanged and reviewed: location `F:\GAS-GateB\`, 140 GB budget and 30 GB
free, sequential operation (4 GB and 6 GB never together), no shared folders, Default Switch only, checkpoints,
verified media, cleanup only after acceptance. Step 7 (new) gives the V-H points 5-6 procedure (events, clones within
the budget, evidence extraction by PowerShell Direct or SSH). **VM installation is a remaining practical dependency
for V-H points 5 and 6 only**, and can be requested now; it is not yet authorized.

## 13. Deviations, incomplete implementation, unverified assumptions

The first part's statement "Deviations from specification: none" is **corrected**: it did not distinguish the
categories below.
- **Actual deviations from the accepted plan or contract:** none known.
- **Incomplete implementation:** the cases in §8 "Not implemented"; V-H 5-6 need the VMs.
- **Approved limitations:** OD-R5 (Windows Java-seam for Proof 2 (b)); AU-7 (NFS cases NOT RUN); AU-5 (OD-5 stand-in:
  Proof 1 receipt results are representation-dependent).
- **Unverified assumptions:** PREP-007 limitations 1, 2, 3, 6 corrected but not yet exercised by a passing run (the
  settlement prefix does run inside the F-O paths flow, where no ordering violation was found); the Proof 1 fence
  object for (c)/(d)/(l)/(m) lives in a per-run directory (the protected-directory property is P2's subject); P1 point
  5 and real PID reuse run at shakedown scale in shakedowns (full durations under AU-9 by default).
- **Open harness defect:** Windows exit confirmation after a normal or shutdown-hook exit of a service-launched
  subject (P2 3, 4 INVALID on Windows). The F-O analyzer's classification fix after sd-07 is self-checked but not yet
  re-run.
- **Disclosed harness choices:** blocked F-R bodies; the filesystem-block seam is a Java seam; Proof 2 subjects run
  under the harness account (cross-account E-1 is P1's subject; Proof 2 (f) not implemented).

## 14. Outstanding blockers and genuine owner decisions

- **Owner attention (not yet a decision point):** the two substantive P1 observations above. Under the plan they are
  decided by the formal P1 run after AU-9; if confirmed, E-1 cannot authorize automatic reclaim on those platform and
  account arrangements, the reclaim refuses and recovery is administrative (plan §5.1 safety implications), and the
  owner decides whether to pursue an alternative identity mechanism. Raising them now lets the owner consider whether
  AU-9 should wait for that decision.
- Owner decision (optional): authorize the V-H VM installation now (Step 0-6), so points 5-6 are not on the critical
  path.
- Owner action (optional): download the shakedown artifacts (credentials needed) if raw records are wanted in the
  repository beyond the sanitized annotation record.

## 15. Incremental expenditure

None. GitHub Actions minutes on this public repository, the existing subscription, free downloads (WinSW and Handle,
verified against pins, on GitHub runners only).

## 16. Readiness for consolidated independent review

**Not yet ready for AU-9 or for the consolidated execution-readiness review**: the cases listed as not implemented in
§8 remain. Ready for an interim independent look at the mechanism layer (guards, matrix, scratch world, subjects,
evaluators) if the owner wants one.

## 17. Confirmation of authorization boundaries

No AU-9 record, no `GAS_GATEB_AU9`, no formal proof run (every `proofs` job skipped), no Gate B disposition from a
shakedown, no Gate C or WP2 work, `main` and `phase-4` untouched, no merge, pull request, tag, force-push or rewrite,
no genealogy or archival data (manufactured bytes only), no destructive testing on the owner's workstation (local
work: compilation, unit and targeted integration tests on a loopback scratch cluster, synthetic self-checks, guard
refusal checks), no VM installed or touched, no new dependency, no NFS execution, no expenditure.
