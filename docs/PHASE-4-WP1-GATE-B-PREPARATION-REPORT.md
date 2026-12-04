# Phase 4 WP1 Gate B: preparation completion and execution readiness report (D4-37, continued under D4-38)

| | |
|---|---|
| Date | 2026-12-03 (second D4-38 continuation); earlier parts 2026-11-27 and 2026-12-01/02 |
| Authority | D4-37 (AU-3 to AU-7, AU-10, OD-R5, OD-R10) and **D4-38** (2026-12-01; owner continuation instruction 2026-12-03). **AU-9 NOT AUTHORIZED.** Gate B NOT ACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD. |
| Branch | `phase-4-gate-b-feasibility` (feasibility only; never merged) |
| Starting commit (this part) | `fee11c0ac1bf38a5df680cb2ded96bb2fe62e95b` |
| Ending commit | see §1 and the chat report |
| Environment | Owner's workstation: compilation and synthetic self-checks only in this part (no database run). GitHub-hosted cells L16, L18 (Ubuntu 24.04), W16, W18 (Windows Server 2025), PostgreSQL 16/18, Temurin JDK 21, for regular CI and D4-38 shakedowns |

No feasibility proof was executed. Nothing in this report is Gate B evidence. Shakedown observations are labelled
**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE** and are never credited toward Gate B.

> **Correction (2026-12-04, D4-39 CW-6; independent finding GB-IR-06).** Where this report attributes the Windows
> Proof 2 (g) Java-seam run to OD-R5, the attribution is withdrawn: OD-R5 names Windows Proof 2 (b) only. The Windows
> real-kernel (g) requirement is NOT RUN; the seam run is a diagnostic. The vendor-layout Proof 1 (g) observation is a
> diagnostic candidate only (GB-IR-03). The report text below is otherwise preserved as reviewed at `cf00043`; the
> current state is in [`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md).

## 1. Commits and publication (this part)

| Commit | Content |
|---|---|
| `aba9099` | Proof 1 (e), (f), (h), (i), (j), (n), (o): COMMIT-time barrier, recovery paths, bootstrap; maintenance-tool additions |
| `1d394b7` | §12.1 A and C; F-O opposite, renewal, stale-cas, late; U release path; REPAIR receiving carries the prototype token |
| `1201929` | Shakedown request sd-08 |
| `61ba528` | Proof 2 (b), (d), (e), (f), (g) local, (l), (m), (n), (p); sd-08 corrections |
| `682fc0c` | Shakedown request sd-09 |
| `6e60b45` | Proof 1 (a), (b), (g), (k); M-4 service verification and legacy-process scan; Windows exit and PID-reuse corrections |
| `229b7d4` | sd-09 corrections; request sd-10 |
| `4cf4a56` | sd-10 corrections; PREP-010, GAS-P4-007; artifact list; request sd-11 |
| `dd34dc3` | sd-11 corrections; GAS-P4-008, PREP-011; request sd-12 |
| `4d16d5d` | sd-12 record; PREP-007 dispositions; this report; request sd-13 |
| `43cf6e7` | **Final implementation commit**: legacy-process scan through `-EncodedCommand`; sd-13 record; request sd-14 |
| final commit | sd-14 record and final documents (ending SHA in the chat report) |

All commits were published to `origin/phase-4-gate-b-feasibility` by ordinary fast-forward pushes. `phase-4`
(`776af970c506a22314938f1a5397341709d1574f`) and `main` (`20d68c13…`) were not touched. No merge, pull request, tag,
force-push or history rewrite.

## 2. Implementation summary

- **Proof 1 (a)-(o)** — `Proof1Runner` ((c), (d), (l), (m)); `Proof1Recovery` ((e), (f), (h), (i), (j), (n), (o)): a
  COMMIT-time barrier (`gateb/sql/harness/gateb_commit_barrier.sql`, a deferred constraint trigger) holds the committing
  backend at COMMIT so "unknown COMMIT with the original backend alive" is real; each kind runs once terminated and once
  released, and a decision requested while the backend lives must be UNDECIDED; a test-only 3-step chain V9003-V9005;
  bootstrap from a pristine database; every §6.6 crash point. `Proof1Services` ((a), (b), (g), (k)): a compatible
  producer holding the shared fence; real systemd and WinSW services with restart policies; the AU-6 legacy builds
  (legacy web with an upload in flight, legacy worker, an ad-hoc legacy worker; old configuration with the retired
  credential; new configuration given to old binaries).
- **Maintenance-tool prototype additions** — Flyway-step classification (E-5), MIGRATED reconciliation, B-5 recovery, X-3
  actions and the §6.6 recovery choice from the actual state; M-4 verifies every producer service frozen and refuses on
  a live legacy process or an unreadable Java command line (`LegacyProcesses`); Windows freeze waits for STOPPED.
- **Latest shakedown state (non-evidentiary).** Proof 1: every case observed PASS on all four cells except (e), (h),
  (o) (PREP-010) and (g) on Linux (PREP-011 1). Proof 2: every case PASS except (f) on Windows (PREP-009 7, unsafe reclaim
  across virtual accounts), (p) everywhere (PREP-011 3), and (b), (g) on Windows (INCONCLUSIVE, OD-R5). §12.1 A, B PASS
  and C characterised ("REPRODUCED", 40P01) on all cells. F-O: all five cases PASS on all cells. P1: PREP-009 6 and 7
  unchanged; P1 6 and P2 3, 4 now PASS on Windows.
- **Proof 2 (a)-(q) local** — `Proof2Extra`: (b)/(g) Linux kernel stall by device-mapper `suspend` (thread state D
  confirmed), Windows labelled Java seam (OD-R5); (d) durability incl. T-e, T-f and the Q and U EDTs of a dead owner held
  before their O check; (e) receiving M1; (f) E-1 inside the token flow across accounts (account-aware application
  subjects); (l) lock-class stress with a zero-40P01 check; (m) every cancellation branch against a live lost-advisory
  owner; (n) label missing, changed, truncated; (p) census unreadable.
- **§12.1 A, B, C** — pre-acquisition barrier as a RESTRICTIVE row-security policy evaluated before the row lock
  (`gateb_prelock_hooks.sql`), per-operation acquisition instrumentation (shared advisory locks taken after each row
  lock), success and `lock_timeout` runs; C as characterisation only.
- **F-O** — paths (now with cancellation and the U release), opposite, renewal and stale-cas in both orders, late
  discovery; the analyzer allows a leading `lock_timeout` setting and counts a repeated lock of a held row as a
  re-assertion (self-checked).
- **Prototype (production files, inert unless installed)** — `RepairService` carries the token like an upload (T-1 in
  the inserting transaction).
- **Harness** — subject commands (`reclaim-hold`, `edt`, `u-release`, `repair-hold`, `note`), account-aware launch
  with a protected environment file, WinSW services with restart actions and environment, exit confirmation through the
  wrapper's child list, PID-reuse correction, diagnostics.

## 3. Issue dispositions (details in `docs/issues.md`)

| Issue | Severity | Disposition |
|---|---|---|
| GAS-P4-006 two accepted ITs | MINOR | Corrected (`6c60038`), pending independent verification |
| GAS-P4-007 BackgroundJobIT intermittent (new) | MINOR | OPEN; accepted jobs code, observed once on Windows PG18 |
| GAS-P4-008 staging-creation race (new) | MINOR | OPEN; accepted Phase 2 code; safe refusal |
| GAS-GB-PREP-001 runners | MAJOR | RESOLVED for every case runnable on the cells; V-H 5-6 need the VMs |
| GAS-GB-PREP-002, -003 F-R rules | MAJOR | Fixed and retained |
| GAS-GB-PREP-004 Windows fence identity | MAJOR | Resolved in the prototype |
| GAS-GB-PREP-005 Handle pin | MINOR | Fixed |
| GAS-GB-PREP-006 Windows real-kernel stall | MINOR | OPEN (no Windows method); Linux kernel stall implemented and confirmed |
| GAS-GB-PREP-007 prototype limits | MAJOR | OPEN; per-limitation execution status in §4 |
| GAS-GB-PREP-008 shakedown before AU-9 | MAJOR | Closed (decided, implemented) |
| GAS-GB-PREP-009 shakedown findings | MAJOR | OPEN: P1 substantive observations preserved; Windows exit and PID-reuse harness defects fixed |
| GAS-GB-PREP-010 Flyway history in a separate transaction (new) | MAJOR | OPEN, substantive, owner decision |
| GAS-GB-PREP-011 M-2 mask; Windows stop; T-2 census read (new) | MAJOR | OPEN; items 1 and 3 owner decisions |

## 4. GAS-GB-PREP-007 dispositions

| # | Limitation | Status |
|---|---|---|
| 1 | Settlement prefix | Exercised in F-O paths, F-O late and Proof 2 (d5) on all cells; no contrary observation |
| 2 | Cross-operation settlement by a repair | Not exercised (no runner covers it); obligation kept |
| 3 | Receiver STAGED hand-off | Observed: progress after hand-off and after reclaim; slow upload reached STAGED |
| 4 | T-2 and connection closure | Exercised: Proof 2 (k), (d) d2 |
| 5 | F-R role and workload | Corrected; observed earlier; not re-run |
| 6 | Exact service restoration | Exercised and exact on real services: Linux systemd (vendor unit layout; the accepted `/etc` layout cannot be masked, PREP-011) and Windows WinSW (sd-13, sd-14) |

## 5. PREP-009: process-identity observations (preserved, not corrected)

- **Linux clock step (P1 5):** after `+90 s` a fresh JVM derives a live process's start 90 s later: DIFFERENT. Unchanged
  in every run (latest sd-10).
- **Windows cross virtual account (P1 1-3, 5):** `ProcessHandle.of(pid)` is empty for another account's live process:
  ABSENT. Unchanged (latest sd-10). **Proof 2 (f) shows the consequence inside the token flow** (sd-11, W16 and W18):
  followers reclaimed a live owner's interval (Web→Worker; administrator owner seen from a virtual-account follower).
  Same-account and administrator-follower pairs refused; on Linux every pair refused while the owner lived.
- Environments, source identities and reproduction procedures: `docs/issues.md` PREP-009 update. No alternative
  mechanism, account arrangement or contract change was made. No shakedown scenario other than P1 and Proof 2 (f)
  depends on these classifications.

## 6. Regular CI (`ci.yml`)

| Commit | Run | L16 | L18 | W16 | W18 |
|---|---|---|---|---|---|
| `229b7d4` | 47056132985 | pass | pass | pass | **fail**: 837 tests, 1 failure, `BackgroundJobIT` lease test (GAS-P4-007; accepted code) |
| `4cf4a56` (includes the `RepairService` prototype change) | 47062488739 | pass | pass | pass | pass |
| `dd34dc3` | 47068610750 | pass | pass | pass | pass |
| `4d16d5d` | 47073705711 | pass | pass | pass | pass |
| **`43cf6e7` (final implementation commit)** | **47080345200** | **pass** | **pass** | **pass** | **pass** |

Runs for `1201929`, `682fc0c` and `6e60b45` were cancelled by newer pushes (`ci.yml` cancels in-progress runs).
The last part's `fee11c0` Gate B workflow showed the Ubuntu "compile the Spring-dependent harness" step failing once;
the same step passed on every later push; its log needs authenticated access, so the cause is not established.

## 7. Proof-runner readiness matrix

`GateBRunner --readiness` (`gateb/src/gateb/run/Matrix.java`): every case has a runner except V-H 5-6 (owner VMs) and the
AU-7 NFS cases. Proof 2 (b) and (g) on Windows run as the labelled Java seam and record INCONCLUSIVE (OD-R5). See
`docs/PHASE-4-WP1-GATE-B-RESULTS.md`. Under AU-9 the dispatcher would still record the VM and AU-7 cases NOT RUN.

## 8. Shakedowns in this part

Full record (public annotations, unedited, and the builder's classification per run):
`test-evidence/gate-b-shakedown/RUNS.md`. Targeted scopes only; all runs kept.

| Request | Run | Head | Scope | Summary |
|---|---|---|---|---|
| sd-20261203-08 | 47049107643 | `1201929` | Proof 1, 12.1, F-O | First runs of the new runners; PREP-010 first observed; five harness defects |
| sd-20261203-09 | 47052469299 | `682fc0c` | + Proof 2 | 12.1 A, F-O stale-cas, Proof 2 (l), (n) observed PASS; PREP-010 confirmed; harness defects |
| sd-20261203-10 | 47056132940 | `229b7d4` | + P1, P2 | P2 3, 4 and P1 6 PASS on Windows (harness defects confirmed fixed); 12.1 C reproduced 40P01 (characterisation); PREP-011 |
| sd-20261203-11 | 47062488713 | `4cf4a56` | Proof 1, Proof 2, 12.1, F-O | F-O all PASS on all cells; Proof 2 (f) Windows reclaimed live owners (PREP-009 7); Linux real-service restoration exact; GAS-P4-008 |
| sd-20261203-12 | 47068610566 | `dd34dc3` | Proof 1, Proof 2, 12.1 | No cell ran: Ubuntu Maven steps failed (probable infrastructure, not established) |
| sd-20261203-13 | 47073705733 | `4d16d5d` | Proof 1, Proof 2, 12.1 | L16 build failed (same); Proof 1 (g) PASS on Windows (exact WinSW restoration); Proof 1 (a) PASS on Linux; Windows (a) refused by a tool scan defect (fixed) |
| sd-20261203-14 | 47080345205 | `43cf6e7` | Proof 1 | All four cells: (a)-(d), (f), (i)-(n) PASS; (g) PASS on Windows; only PREP-010 ((e), (h), (o)) and PREP-011 1 ((g) Linux) remain |

## 9. Artifact preservation

Raw artifacts could not be downloaded (no GitHub CLI; using the stored git credential for API calls was not
permitted). `test-evidence/gate-b-shakedown/ARTIFACTS.md` lists every shakedown run with its URL, artifact names, sizes,
expiry (2027-03-02/03) and GitHub's SHA-256 digest of each zip, with retrieval and verification steps; priority 1 is
sd-20261202-07 (the P1 observations). Shakedown artifacts stay separate from formal evidence.

## 10. AU-6 legacy artifacts

Unchanged identities (Phase 3 accepted `c494d6a`: `3831dc58…5b98d`; Phase 4 legacy `9eb66ea`: `94dab4bb…1f0e0e`). Built
by the `legacy-artifacts` job on every push; each shakedown cell verifies the run's binaries against `SHA256SUMS`. Proof 1
(k) and (a) now launch them.

## 11. Remaining VM-dependent tasks

Only V-H points 5 and 6 (stability across reboot, service restart and OS update; clone characterisation) need the two
persistent local VMs. Procedure: `gateb/vm/README.md` Steps 0-7; evaluator `VhEvaluatorMain` over `VmVhRecord`. Owner
tasks: install the VMs (Steps 0-6, not authorized yet), then run Step 7 and return the records. Nothing else depends on
the VMs.

## 12. Deviations, incomplete coverage, assumptions

- **Deviations from the accepted plan or contract:** none known in the harness. Substantive observations that bear on
  the contract (PREP-009 6, 7; PREP-010; PREP-011 1, 3) are recorded, not acted on.
- **Incomplete coverage:** PREP-007 2 (cross-operation settlement) not exercised; Proof 2 (b)/(g) real stall on Windows
  (OD-R5); Proof 2 (g) NFS reconnection (AU-7); (p) rows-hidden variant not constructible separately; Proof 1 (a) and (g)
  on Linux use a vendor unit directory after the accepted layout could not be frozen.
- **Approved limitations:** OD-R5; AU-7; AU-5 (OD-5 stand-in, receipt results representation-dependent).
- **Disclosed harness choices and fixtures:** in-process tool crash (sockets closed, fence released); BLOCKED state,
  aged lease, foreign object at the planned target, changed claim and DAMAGED content set by the harness where a case
  needs them (each stated in its evidence); the Proof 1 fence for (b), (g) in a per-run directory.

## 13. Blockers and owner decisions

- **PREP-009 (P1 identity):** the owner has said these will be considered separately before AU-9. Proof 2 (f) now shows
  the Windows effect as an unsafe reclaim inside the token flow.
- **PREP-010:** whether E-5 / SEED atomicity holds with the accepted Flyway configuration (separate history transaction).
- **PREP-011:** M-2 freeze versus the accepted `/etc/systemd/system` unit location; whether T-2's own-row
  `pg_stat_activity` read counts as "the census".
- **OD-R5 scope:** Proof 2 (g) on Windows has no local real-stall method either.
- Optional: authorize the V-H VM installation; retrieve the shakedown artifacts (ARTIFACTS.md).

## 14. Incremental expenditure

None. GitHub Actions minutes on the public repository and the existing subscription.

## 15. Readiness for consolidated independent review

**Implementation is complete for every case runnable on the GitHub cells** (V-H 5-6 excepted). The harness is ready for
the consolidated independent (Codex) review of the preparation. **Not ready for AU-9 on the builder's assessment**
until the owner has decided PREP-009, PREP-010 and PREP-011: under AU-9 they would produce FAIL outcomes, which plan
§8.6 sends to the owner anyway.

## 16. Confirmation of authorization boundaries

No AU-9 record, no `GAS_GATEB_AU9`, no formal proof run (every `proofs` job skipped), no Gate B disposition from a
shakedown, no Gate C or WP2 work, `main` and `phase-4` untouched, no merge, pull request, tag, force-push or rewrite, no
genealogy or archival data (manufactured bytes only), no destructive testing or database run on the owner's workstation
(compilation and synthetic self-checks only), no VM installed or touched, no new dependency, no NFS execution, no
expenditure. Adverse process-identity scenarios ran only on disposable GitHub cells.
