# AU-9 execution guard (TEST-ONLY)

D4-37 AU-3 requires that the branch workflow **fail closed**: a push alone must not start feasibility proofs
before AU-9. The guard has three independent layers. Proofs run only if all three pass.

| Layer | Where | Condition | State at preparation |
|---|---|---|---|
| 1. Committed record | `gateb/AU-9.authorization` | Exists and contains exactly one line `decision=D4-nn` naming the owner's AU-9 decision | **Absent** |
| 2. Owner-set repository variable | GitHub → Settings → Secrets and variables → Actions → Variables → `GAS_GATEB_AU9` | Equals the same `D4-nn` | **Not set** |
| 3. In-process check | `gateb.guard.Au9Guard.requireAuthorized` | Every proof entry point re-evaluates layers 1 and 2 and exits with status 3 otherwise | Refuses |

How a push behaves today:
- Job `prepare` (Linux and Windows) compiles `gateb/` and runs the **non-proof** self-checks. Nothing else.
- Job `au9-guard` evaluates layers 1 and 2 and reports `REFUSED`. It succeeds, so the push is not shown as broken,
  but its output `authorized` is `false`.
- Job `prepare` also compiles the harness (`-Pgateb test-compile`) and prints `GateBRunner --readiness`, which runs
  nothing. Job `legacy-artifacts` builds the AU-6 JARs and records their SHA-256; it launches nothing.
- Job `proofs` depends on `authorized == 'true'` and is **skipped**. If it were ever reached without
  authorization, its first step re-runs the guard and fails. Its runner step calls `GateBRunner`, whose first action
  is the in-process guard (layer 3), and which exits 5 while any required runner is missing, so the job cannot
  appear complete.
- The workflow has no `pull_request`, `pull_request_target`, `schedule` or `workflow_dispatch` trigger, and its
  token is read-only.

To grant AU-9 later (owner): record the AU-9 decision, commit `gateb/AU-9.authorization` with
`decision=D4-nn`, and set the repository variable `GAS_GATEB_AU9` to `D4-nn`. Optionally also add a GitHub
environment `gate-b-proofs` with yourself as required reviewer and attach it to the `proofs` job, so that every
proof run waits for your approval.

The regular `ci.yml` also runs on pushes to this branch (it triggers on every push). It builds the root Maven
project only; `gateb/` is outside it, so CI never compiles or runs Gate B material.

## D4-38 shakedown authorization (separate; non-evidentiary)

D4-38 part A (owner, 2026-12-01) authorizes **non-evidentiary harness shakedowns** on the disposable GitHub-hosted
cells before AU-9. They exercise the same runners, but can never produce a Gate B outcome, and their authorization is
built so that it **cannot satisfy the AU-9 guard**.

| Property | AU-9 (proofs) | D4-38 shakedown |
|---|---|---|
| Committed record | `gateb/AU-9.authorization`, `decision=D4-nn` | `gateb/shakedown/SHAKEDOWN.request`: `authorization=D4-38`, `label=HARNESS SHAKEDOWN — NOT GATE B EVIDENCE`, `request=<id>`, optional `scope=<items>`; a `decision=` line makes it invalid |
| Variable | repository variable `GAS_GATEB_AU9` (owner-set) | `GAS_GATEB_SHAKEDOWN`, set **only** by the workflow's shakedown job, to the request ID |
| Invocation | owner records AU-9 | a pushed head commit that **itself changes** the request record; any other push records "not invoked" |
| In-process guard | `Au9Guard.requireAuthorized` (exit 3) | `ShakedownGuard.requireInvoked` (exit 4) |
| Entry point | `gateb.run.GateBRunner` (and `FrRunner`, `VhProbe`) | `gateb.run.ShakedownRunner` only |
| Records | `test-evidence/gate-b/` | `test-evidence/gate-b-shakedown/` |
| Case results | PASS, FAIL, INVALID, INCONCLUSIVE, NOT RUN; `RESULT.txt` | `OBSERVED-…` only, each labelled; `SHAKEDOWN-OBSERVATIONS.txt`; no `RESULT` file |

Mixing is refused: a proof entry point exits 3 when `GAS_GATEB_SHAKEDOWN` is set. The `proofs` job still depends only
on the AU-9 guard job. `RunMode` (`gateb/src/gateb/run/RunMode.java`) is the only place that decides where records go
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
