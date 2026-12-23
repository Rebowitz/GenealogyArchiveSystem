# Gate B execution guard (TEST-ONLY)

> **D4-46 Assignment 44 (2026-12-22): the decision-level AU-9 authority is retired.** The committed record
> `gateb/AU-9.authorization` and the repository variable `GAS_GATEB_AU9` can no longer release anything: their presence
> is ambiguous authority and **refuses** everywhere (release guard, in-job check, point of use; Assignment 40 DA-3).
> `Au9Guard.evaluate` always refuses and states why; `Au9GuardMain` exits 3. Formal execution is released **per run**
> by the owner's attended approval of one identified GitHub run. The release, observation, classification and
> preservation procedure is `gateb/FORMAL-RUN-PROCEDURE.md`.

The workflow still **fails closed**: a push alone never starts a formal proof.

| Layer | Where | Condition |
|---|---|---|
| 1. Release guard (pre-approval) | job `release-guard`, `gateb.guard.ReleaseMain guard` | The pushed head commit R is a child of the scope's executable commit E, differs from it only in `gateb/formal/RELEASE.scope`, the scope and its partition are canonical (git blobs, SHA-256), the event is a first-attempt `push` of this branch in `Rebowitz/GenealogyArchiveSystem` by this workflow file, and no retired, persistent, shakedown or case-filter context exists |
| 2. Protected job | job `proofs` (formal) or `release-control` (control) | `environment: gate-b-formal` (owner-only required reviewer, no administrator bypass, this branch only, no secrets, no wait timer); `permissions: contents: read, actions: read` |
| 3. In-job approval check (step 1) | `gateb.guard.ReleaseMain check <repo> <cell> formal\|control` | Re-reads this run's review record with the job's read-only token; admits only if every record is the owner's `approved` review of exactly `gate-b-formal` with the byte-exact comment `GAS-GATEB-RELEASE run=<run_id> commit=<R> scope=<scope-sha256>`, and layer 1 still holds. Formal mode writes the one-use verdict `$RUNNER_TEMP/gateb-release.verdict`; control mode never does |
| 4. Point of use | `RunMode.proof` (only from `GateBRunner`) | Consumes the verdict once (exclusive `gateb-release.consumed` marker) after re-checking run, attempt, cell, release commit, executable and the recomputed scope digest; exits 3 otherwise |
| 5. Verifier | `gateb.evidence.FormalEvidenceVerifier` | Re-derives every case, output, absence, file and completion from the retained job log and, in formal mode only, reconciles it with the approved partition, the platform run, job and artifact records, the review record and the actual inputs; integrity-only otherwise (Assignments 40 §3, 42, 46; owner supplement) |

How a push behaves now:
- `prepare` (Linux and Windows) compiles `gateb/`, runs the non-proof self-checks (including the K-1 to K-14 release
  and evidence-integrity fixtures), compiles the harness, prints `GateBRunner --readiness`, shows that `GateBRunner`
  and `FrRunner` refuse with exit 3 and create nothing (K-10), and produces a labelled K-11e evidence fixture.
- `release-guard` refuses every push that is not a release (an ordinary push has no scope) and outputs
  `formal-eligible=false`, `control-eligible=false`; `proofs` and `release-control` are **skipped**.
- `kind=control` scopes run only `release-control`: the same environment, approval and check, and nothing else (no
  harness, runner, verdict, evidence or upload). `kind=control` can never admit formal execution.
- A re-run or resume of a released run (attempt 2 or later) refuses at the guard and at the check. Never re-run.
- The workflow has no `pull_request`, `pull_request_target`, `schedule` or `workflow_dispatch` trigger, and its
  token is read-only.

The regular `ci.yml` also runs on pushes to this branch (it triggers on every push). It builds the root Maven
project only; `gateb/` is outside it, so CI never compiles or runs Gate B material.

## D4-38 shakedown authorization (separate; non-evidentiary)

D4-38 part A (owner, 2026-12-01) authorizes **non-evidentiary harness shakedowns** on the disposable GitHub-hosted
cells before AU-9. They exercise the same runners, but can never produce a Gate B outcome, and their authorization is
built so that it **cannot satisfy the AU-9 guard**.

| Property | Formal release (proofs; formerly AU-9) | D4-38 shakedown |
|---|---|---|
| Committed record | `gateb/formal/RELEASE.scope` in a release child of the executable commit (`gateb/AU-9.authorization` refuses) | `gateb/shakedown/SHAKEDOWN.request`: `authorization=D4-38`, `label=HARNESS SHAKEDOWN — NOT GATE B EVIDENCE`, `request=<id>`, optional `scope=<items>`; a `decision=` line makes it invalid |
| Variable | none; the owner's approval of the run for `gate-b-formal` (`GAS_GATEB_AU9` refuses) | `GAS_GATEB_SHAKEDOWN`, set **only** by the workflow's shakedown job, to the request ID |
| Invocation | push of a release commit, then the owner's attended approval of that run | a pushed head commit that **itself changes** the request record; any other push records "not invoked" |
| In-process guard | one-use release verdict, `RunMode.proof` (exit 3); AU-9 itself retired (Assignment 44) | `ShakedownGuard.requireInvoked` (exit 4) |
| Entry point | `gateb.run.GateBRunner` only (`FrRunner` refuses; `VhProbe` is persistent-preparation only) | `gateb.run.ShakedownRunner` only |
| Records | `test-evidence/gate-b/<run_id>-<attempt>-<cell>/` (exclusive) | `test-evidence/gate-b-shakedown/` |
| Case results | PASS, FAIL, INVALID, INCONCLUSIVE, NOT RUN; `RESULT.txt` | `OBSERVED-…` only, each labelled; `SHAKEDOWN-OBSERVATIONS.txt`; no `RESULT` file |

Mixing is refused: a proof entry point exits 3 when `GAS_GATEB_SHAKEDOWN` is set, and the release guard refuses a
shakedown context. The `proofs` job depends only on the release guard job. `RunMode` (`gateb/src/gateb/run/RunMode.java`) is the only place that decides where records go
and how results are worded.

**Validation (non-destructive).**
- Self-checks (`gateb/build.sh`): the shakedown guard accepts only a well-formed D4-38 request with the matching
  variable; it refuses without the variable, with a mismatching or duplicated request, under another decision, without
  the exact label, and with a `decision=` line; the AU-9 guard refuses the shakedown record whatever the AU-9 variable
  holds; records and variables differ; every shakedown wording is an observation; the shakedown root is outside
  `test-evidence/gate-b/`.
- Workflow job `shakedown-guard` re-checks on every push that the AU-9 guard refuses in a shakedown context and that
  the shakedown guard refuses without its variable.
- Local (2026-12-01): `ShakedownRunner` exits 4 without the variable and without the record; `GateBRunner`,
  `FrRunner` and `VhProbe` exit 3, also with `GAS_GATEB_SHAKEDOWN` and `GAS_GATEB_AU9=D4-38` offered; nothing was
  created.
