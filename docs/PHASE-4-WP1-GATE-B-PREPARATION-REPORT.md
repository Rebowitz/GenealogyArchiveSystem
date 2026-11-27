# Phase 4 WP1 Gate B: preparation completion and execution readiness report (D4-37 continuation)

| | |
|---|---|
| Date | 2026-11-27 |
| Authority | D4-37 (AU-3 to AU-7, AU-10, OD-R5, OD-R10). **AU-9 NOT AUTHORIZED.** Gate B NOT ACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD. |
| Branch | `phase-4-gate-b-feasibility` (feasibility only; never merged) |
| Starting commit | `b73b00f021349b78bba99de4493811cedb6d9cd1` |
| Ending commit | see §1 |
| Environment | Owner's workstation: Windows 10 Pro x64, Temurin JDK 21.0.13, Maven Wrapper 3.9.11; scratch PostgreSQL 18.4 (EDB portable binaries, bound to 127.0.0.1 only, in the session's temporary directory) |

No feasibility proof was executed. Nothing in this report is Gate B evidence.

## 1. Commits

| Commit | Content |
|---|---|
| `ac3a971` | GAS-P4-006: RecoveryIT investigation (documentation only; separate from the prototype) |
| `79b94e1` | GAS-GB-PREP-002…005 resolved in dependency-free components |
| `6dbe26b` | Inert production-side prototype (token protocol, F-T guard, wiring) and the inactive `gateb` profile |
| `a3f88ff` | Harness, maintenance-tool prototype, F-R runner, dispatcher, workflow wiring |
| final commit | AU-6 identities, issue dispositions, results readiness table, this report |

The ending SHA is the branch head after the final commit (given in the chat report). **No commit has been pushed.**

## 2. Implementation summary

See `docs/issues.md` GAS-GB-PREP-001 (update of 2026-11-27) for the full list. In short:
- **F-R** complete: explicit fixed-rate renewer, readback dispatcher, t0 rule, sound evaluator, runner.
- **Fence identity** for Windows and Linux by an anchor hard link (`Files.isSameFile`), no dependency.
- **Production-side prototype**, inert unless a harness installs it: F-T guard, token protocol T-1…T-6, O prefix,
  per-operation renewal, wiring into receiving, cleanStaging, promotion, quarantine settlement, U release and
  cancellation finalization.
- **Maintenance-tool prototype** with receipts (OD-5 dedicated-table stand-in) and §7.4 classification.
- **Flyway wiring** of the test-only migrations; **AU-6** build script and job; **Handle** pinned.
- **Runners**: F-R implemented; V-H partial; all others not yet written (dispatcher reports them and fails closed).

## 3. Files and components changed

Production files (feasibility branch only; marked TEST-ONLY): `pom.xml` (inactive profile `gateb`);
`data/OutermostTransactions`, `data/EffectOwnerTokens`, `data/GatebPrototypeHooks` (new);
`preservation/EffectIntervals` (new); `data/FileOperationRepository`, `preservation/IngestionService`,
`RecoveryService`, `OperationProcessor`, `QuarantineMoves`, `UnresolvedObjects`, `OperationAdminService` (gated call
sites). Not changed: `QuarantineRepository`, `UnresolvedObjectRepository` (their SQL is reached inside EDTs whose O
prefix is taken by the callers).

Test-only trees: `gateb/src` (F-R, fence identity), `gateb/harness` (new), `gateb/tools`, `gateb/ci`,
`gateb/legacy`, `gateb/selfcheck`; `.github/workflows/gate-b-feasibility.yml`; docs.

## 4. Maven dependency resolution and build

- `./mvnw -B -ntp -DskipTests package`: every dependency and plugin resolved from Maven Central; BUILD SUCCESS.
- `./mvnw -Pgateb clean test` on the modified tree: the profile compiles `gateb/src` and `gateb/harness` with the
  test sources; BUILD SUCCESS.
- `gateb/build.sh` (plain `javac`, `-Xlint:all -Werror`): clean.

## 5. Non-proof validation

| Check | Tree | Result |
|---|---|---|
| Unit suite | `b73b00f` | 426 run, 0 failed |
| Integration suite, scratch PostgreSQL 18.4, Windows | `b73b00f` | 403 run, 0 failed. Claude Code stopped the Maven process for low workstation memory **after** the failsafe summary, before Maven's final line; no test was cut short. |
| Unit suite incl. ArchUnit | modified (prototype inert) | 426 run, 0 failed |
| Targeted ITs over every modified path (RecoveryIT, IngestionIT, Phase2AuditCorrectionsIT, WorkerProcessKillIT) | modified (prototype inert) | 160 run, 0 failed |
| Full integration suite | modified | **NOT RUN locally** (memory); regular CI runs it on four cells at publication |
| gateb self-checks (synthetic) | modified | 64 run, 0 failed (46 before) |
| `MigrationWiringCheck` (superuser setup role) | modified | PASSED: 27 migrations, SEED atomic, receipts append-only |
| AU-9 refusal of each proof entry point | modified | `GateBRunner`, `FrRunner`, `VhProbe`: exit 3, nothing created |
| Handle pin verifier | — | genuine download verified; tampered pin fails closed |
| `prepare` job on Ubuntu and Windows | — | not run (unpublished) |

## 6. AU-6 artifacts (`gateb/legacy/AU-6-artifacts.txt`)

| Artifact | Commit | SHA-256 |
|---|---|---|
| Phase 3 accepted | `c494d6ac36e0930d56944d43762b1ffe138a1b6c` | `3831dc5817c030ced6ef89b8527557fbf951d22d478127b4c5a1d934f8a5b98d` |
| Phase 4 legacy | `9eb66ea8dc3595e131efa138258d8bd4288dae0d` | `94dab4bb66263606eb4ab8dfa912a105ef8948c689eabbaa6cab894b880f1e0e` |

JDK 21.0.13.1, each commit's own Maven Wrapper 3.9.11, clean `git archive` export, tests skipped; two builds
byte-identical. The workflow rebuilds them once on the runner for all cells.

## 7. Issue dispositions (details in `docs/issues.md`)

| Issue | Severity | Disposition |
|---|---|---|
| GAS-GB-PREP-001 Spring-dependent prototype | MAJOR | PARTIALLY RESOLVED: prototype built; most proof runners not written |
| GAS-GB-PREP-002 F-R t0 rule | MAJOR (from MINOR) | FIXED; disclose at results review |
| GAS-GB-PREP-003 F-R warm-up reading | MAJOR (from MINOR) | FIXED (three incorrect-FAIL paths closed); disclose |
| GAS-GB-PREP-004 Windows fence identity | MAJOR (from MINOR) | RESOLVED in prototype (anchor hard link); P2 decides |
| GAS-GB-PREP-005 Handle pin | MINOR | FIXED (5.0, SHA-256, signer) |
| GAS-GB-PREP-006 Windows real-kernel stall | MINOR | OPEN; Java-seam labelling rule fixed; Linux dm-suspend candidate |
| GAS-GB-PREP-007 Prototype limits | MAJOR | OPEN (new) |
| GAS-GB-PREP-008 Mechanics unexercised before AU-9 | MAJOR | OPEN, owner decision (new) |
| GAS-P4-006 RecoveryIT intermittent failure | MINOR | OPEN, correction needs owner authorization (new) |

## 8. RecoveryIT investigation

See GAS-P4-006: an incorrect, timing-sensitive test assumption. Not an application defect, not platform-specific,
not caused by the feasibility branch. Reproduced (17 of 40 with a tight loop; no upload ever abandoned).

## 9. Proof runners and readiness

F-R implemented; V-H partial; V-R, P1, P2, F-T, F-O, Proof 1, Proof 2 and §12.1 not implemented; P3 and NFS variants
deferred (AU-7). The dispatcher exits 5 while any required runner is missing; the `proofs` job stays AU-9-gated.

## 10. AU-9 safeguards verified

No `gateb/AU-9.authorization`; `GAS_GATEB_AU9` unset; guard unchanged; every proof entry point calls the guard first
(exit 3 verified).

## 11. Remaining local VM preparation

Unchanged from `gateb/vm/README.md` (F: had 172 GB free). V-H runs additionally need the V-H evaluator and the
per-account launch steps, not yet written.

## 12. Blockers, limitations and owner decisions

1. GAS-GB-PREP-008: authorize non-evidentiary shakedown runs before AU-9 (recommended), or accept shakedown INVALID
   runs under AU-9.
2. GAS-P4-006: authorize the test-assertion correction.
3. Runner implementation (V-R, P1, P2, F-T, F-O, Proof 1, Proof 2, §12.1) remains, within D4-37.
4. GAS-GB-PREP-007 limits constrain specific runs until closed.
5. The full regular suite on the modified tree has not run locally; publication runs it in CI.

## 13. Incremental expenditure

None. Free downloads only (PostgreSQL 18.4 portable binaries, Sysinternals Handle) into the session temp directory.

## 14. Readiness

**Not ready for AU-9.** Ready for owner-approved publication, CI confirmation, the PREP-008 decision and continued
runner implementation. VM installation may proceed in parallel at the owner's choice.

## 15. Confirmation

No feasibility proof, destructive test, VM or service installation, AU-9 record, `GAS_GATEB_AU9` value, merge, push,
force-push or history rewrite occurred; `phase-4` and `main` untouched; scratch databases only, on a loopback-only
cluster; no genealogy data. Gate B is not passed or accepted.
