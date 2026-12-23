# Gate B formal run procedure (TEST-ONLY; attended)

D4-49; supplement Part C.3–C.5; D4-46 Assignments 38, 40 and 42 (design), implemented under Assignment 44. This
document describes **how** a formal run is released, observed, classified and preserved. It authorizes nothing: a
formal run additionally needs the owner's separate authorization of formal execution, after independent review and
owner acceptance of the executable commit. Controls (`kind=control`) follow the same steps and are proof-disabled.

## 1. Identities

| Identity | Meaning |
|---|---|
| E | The reviewed executable commit on `phase-4-gate-b-feasibility`. Contains no scope; its push refuses at the guard. |
| R | A commit whose parent is the **current tip** of `phase-4-gate-b-feasibility`, of which E is an ancestor, and whose net tree difference from E is **only** `gateb/formal/RELEASE.scope` (the guard's rule: `git merge-base --is-ancestor E R`, R ≠ E, `git diff --name-only E R` = the scope file). Pushing R creates the candidate run. History is never rewritten. |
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
2. Create R (PREP-001): check out the current tip of the branch (`git pull --ff-only`), confirm that E is an ancestor
   (`git merge-base --is-ancestor E HEAD`) and that `git diff --name-only E HEAD` is empty (any later commit must
   restore E's tree, otherwise the guard refuses), add the scope file and nothing else, commit, and push as a
   fast-forward. Never reset, rebase or force-push the branch. Record R (`git rev-parse HEAD`).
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
| `GATEB-COMPLETE … reconciliation=OK exit=0` as the terminal binding line, step and job `success` | Completed and reconciled; outcomes stand as recorded, subject to formal verification (§5). |
| `exit=5` | Completed; some case in scope not implemented (NOT RUN recorded). |
| `exit=6` / `reconciliation=FAILED` | Completed; affected cases INVALID for credit; outcomes preserved. |
| No `GATEB-COMPLETE` (timeout, cancellation, runner loss, crash) | **Interrupted**: preserved; never creditable; never resumed. |
| `GATEB-COMPLETE` not terminal, or contradicting `COMPLETION.json`, the reconciliation lines or the platform's step/job conclusion | **Contradictory completion**: preserved; the verifier refuses it; never creditable. |
| Prerequisite 8 refused (event `Prerequisite 8 refused`; Windows cells) | Completed; the item's remaining cases and every later stage NOT RUN (prerequisite not established). |

**Never re-run** a released run (re-run all, re-run failed, or resume): attempts after 1 refuse at the guard and at
the check, and the original attempt's records remain the record. A further execution needs a new release commit R′
(a new child of E with a new label) and a new owner approval.

## 5. Preservation and verification (every attempt, including adverse and interrupted ones)

Before the platform's retention expires, for each cell, obtain every input **independently of the producer** (none
comes from the run child), into one directory per cell (`OWNER=Rebowitz/GenealogyArchiveSystem`):

| File | Command |
|---|---|
| `<cell>.log` | `gh api repos/$OWNER/actions/jobs/<job_id>/logs > <cell>.log` |
| `job.json` | `gh api repos/$OWNER/actions/jobs/<job_id> > job.json` (the `Proofs / <cell>` job of attempt 1) |
| `run.json` | `gh api repos/$OWNER/actions/runs/<run_id>/attempts/1 > run.json` |
| `artifacts.json` | `gh api repos/$OWNER/actions/runs/<run_id>/artifacts > artifacts.json` |
| `evidence.zip` | `gh api repos/$OWNER/actions/artifacts/<artifact_id>/zip > evidence.zip` (artifact `gateb-evidence-<cell>`); extract it into a new, empty directory `child/` |
| `approvals.json` | `gh api repos/$OWNER/actions/runs/<run_id>/approvals > approvals.json` |
| `RELEASE.scope` | `git cat-file blob R:gateb/formal/RELEASE.scope > RELEASE.scope` |
| `partition.txt` | `git cat-file blob E:gateb/formal/partition-full.txt > partition.txt` |
| `au6.txt` | `git cat-file blob E:gateb/legacy/AU-6-approved-digests.txt > au6.txt` |
| E | from the owner's accepted review record of the executable, never from the run |

1. Record bytes and SHA-256 of each file at the `preserve=` destination. Never edit, re-order or delete any of them.
   An attempt that produced no artifact (a refusal, or an interruption before upload) is preserved all the same: its
   job log, job record, run record and review record, with the absence of the artifact recorded. An interruption is
   classified observe-only from these records before any fresh release is considered; it is never resumed.
2. Build the verifier from a clean checkout of E (`git worktree add ../gateb-E E`, then in it `bash gateb/build.sh`
   with JDK 21); its class path is `gateb/target/classes` of that checkout.
3. Verify (from the per-cell directory; `$V` is the E checkout):

   ```
   java -cp $V/gateb/target/classes gateb.evidence.FormalEvidenceVerifier <cell>.log child \
     --scope RELEASE.scope --partition partition.txt --executable <E> --run run.json --job job.json \
     --approvals approvals.json --artifacts artifacts.json --artifact-zip evidence.zip --au6 au6.txt
   ```

   The report header must say `mode=FORMAL`; only then can a case be ELIGIBLE FOR CREDIT. Without every independent
   input the verifier runs integrity-only and never confers formal credit. It reports every case's original outcome
   and whether it is ELIGIBLE FOR CREDIT, NO CREDIT (outcome) or INVALID FOR CREDIT; it derives the expected population
   from the approved partition, reconciles `COMPLETION.json`, the reconciliation records and the platform's step and job
   conclusions, the run, attempt, job, cell, release, executable, scope, review record, artifact digest and contents,
   the connected PostgreSQL major and the AU-6 digests, and re-derives every dependency after its own defects; and it
   classifies each conditional absence (NON_APPLICABLE_ESTABLISHED, CONTRADICTED, UNSUPPORTED, DEMONSTRABLY_FALSE,
   INSUFFICIENT, APPLICABLE_MISSING).
4. AU-10 commitment of sanitized evidence is a separate authorization.

## 6. Controls

A `kind=control` scope (label `RC-…`) runs only job `release-control` in four cells: the same environment, approval
and in-job check in control mode (`WOULD ADMIT` or `REFUSED`), and nothing else. With `-FAILAFTER` the job fails
deliberately after a would-admit verdict, so that **Re-run failed jobs** (attempt 2) can be observed to refuse at the
check, and **Re-run all jobs** to refuse at the guard. Controls never execute a proof and never produce evidence.
