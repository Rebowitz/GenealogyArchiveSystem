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
