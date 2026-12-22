# Gate B formal run procedure (TEST-ONLY; attended)

D4-49; supplement Part C.3–C.5; D4-46 Assignments 38, 40 and 42 (design), implemented under Assignment 44. This
document describes **how** a formal run is released, observed, classified and preserved. It authorizes nothing: a
formal run additionally needs the owner's separate authorization of formal execution, after independent review and
owner acceptance of the executable commit. Controls (`kind=control`) follow the same steps and are proof-disabled.

## 1. Identities

| Identity | Meaning |
|---|---|
| E | The reviewed executable commit on `phase-4-gate-b-feasibility`. Contains no scope; its push refuses at the guard. |
| R | A child of E that adds **only** `gateb/formal/RELEASE.scope`. Pushing R creates the candidate run. |
| Scope | `gateb/formal/RELEASE.scope`, canonical, LF, nine lines in fixed order (below). Its SHA-256 is over the git blob. |
| Partition | `gateb/formal/partition-<name>.txt` at E (whole plan items, dependency-complete, PREP-007 `limit=` lines). |
| Run | The GitHub Actions run created by the push of R. Attempt 1 only. |
| Comment | `GAS-GATEB-RELEASE run=<run_id> commit=<R> scope=<scope-sha256>` — byte-exact, no trailing space. |

```
GAS-GATEB-SCOPE v1
kind=formal                       (or control)
label=RA-YYYYMMDD-NN              (control: RC-YYYYMMDD-NN, optionally -FAILAFTER)
executable=<E, 40 hex>
cells=L16,L18,W16,W18
partition=gateb/formal/partition-full.txt
partition-sha256=<sha256 of: git cat-file blob E:gateb/formal/partition-full.txt>
period=<approved execution period>
preserve=<preservation destination>
```

## 2. Release (owner, attended)

1. Confirm that ordinary CI is green at E and that nothing else is pending on the branch (the `gate-b` concurrency
   group holds one pending run; a newer pending run cancels an older one).
2. Create R: on top of E, add the scope file and nothing else; commit; push (fast-forward). Record R.
3. Open the run. Job **Release guard** must print `ELIGIBLE`, the scope values, and the expected comment. If it
   prints `REFUSED`, stop: nothing waits for approval.
4. Obtain each value **independently** of the guard output and compare:
   - run id: from the run's own URL;
   - R: `git rev-parse HEAD` of your local clone at the pushed commit;
   - scope digest: `git cat-file blob R:gateb/formal/RELEASE.scope | sha256sum`;
   - executable, partition and partition digest: against the accepted review record of E.
5. Compose the comment from the independently obtained values. Under **Review deployments**, select `gate-b-formal`,
   paste the comment, and **Approve** once. Any other reviewer, environment, comment, or a second differing approval
   makes every in-job check refuse.
6. To withdraw before approval: **Reject**, or cancel the run.

## 3. Observation

- Each `Proofs / <cell>` job's first step prints `APPROVAL RECORD` (HTTP status, bytes, SHA-256, body) and
  `APPROVAL CHECK … ADMIT` or `REFUSED`. A refusal ends the job with exit 3 before any effect.
- `GateBRunner` prints `GATE-B GUARD: verdict consumed`, then producer-time binding lines (`GATEB-RUNJSON`,
  `GATEB-EV`, `GATEB-CASE`, `GATEB-OUT`, `GATEB-ABSENT`, `GATEB-FILE`, `GATEB-MANIFEST`, `GATEB-MANLINE`,
  `GATEB-RECON`, `GATEB-COMPLETE`). The retained job log is the authority for verification.

## 4. Classification of each cell's attempt

| Observation | Classification |
|---|---|
| Check refused (exit 3) | Not executed. No evidence child. |
| `GATEB-COMPLETE … reconciliation=OK exit=0` | Completed and reconciled; outcomes stand as recorded, subject to verification. |
| `exit=5` | Completed; some case in scope not implemented (NOT RUN recorded). |
| `exit=6` / `reconciliation=FAILED` | Completed; affected cases INVALID for credit; outcomes preserved. |
| No `GATEB-COMPLETE` (timeout, cancellation, runner loss, crash) | **Interrupted**: preserved; never creditable; never resumed. |

**Never re-run** a released run (re-run all, re-run failed, or resume): attempts after 1 refuse at the guard and at
the check, and the original attempt's records remain the record. A further execution needs a new release commit R′
(a new child of E with a new label) and a new owner approval.

## 5. Preservation (every attempt, including adverse and interrupted ones)

Before the platform's retention expires, for each cell:

1. Download the job log (`gh api repos/Rebowitz/GenealogyArchiveSystem/actions/jobs/<job_id>/logs > <cell>.log`),
   the artifact `gateb-evidence-<cell>`, and the run's review record
   (`gh api repos/Rebowitz/GenealogyArchiveSystem/actions/runs/<run_id>/approvals > approvals.json`).
2. Record bytes and SHA-256 of each file at the `preserve=` destination. Never edit, re-order or delete any of them.
3. Verify: `java -cp gateb/target/classes gateb.evidence.FormalEvidenceVerifier <cell>.log <run child>
   --scope <scope file> --approvals approvals.json`. The verifier reports every case's original outcome and whether it
   is ELIGIBLE FOR CREDIT, NO CREDIT (outcome) or INVALID FOR CREDIT, and classifies each conditional absence
   (NON_APPLICABLE_ESTABLISHED, CONTRADICTED, UNSUPPORTED, DEMONSTRABLY_FALSE, INSUFFICIENT, APPLICABLE_MISSING).
4. AU-10 commitment of sanitized evidence is a separate authorization.

## 6. Controls

A `kind=control` scope (label `RC-…`) runs only job `release-control` in four cells: the same environment, approval
and in-job check in control mode (`WOULD ADMIT` or `REFUSED`), and nothing else. With `-FAILAFTER` the job fails
deliberately after a would-admit verdict, so that **Re-run failed jobs** (attempt 2) can be observed to refuse at the
check, and **Re-run all jobs** to refuse at the guard. Controls never execute a proof and never produce evidence.
