# Phase 4 WP1 Gate B — D4-43 CP-03 targeted W16 lifecycle verification: request plan

**Classification:** HARNESS SHAKEDOWN — NOT GATE B EVIDENCE (D4-38 mechanism; D4-43D authorization). AU-9 NOT
AUTHORIZED. This document is written **before dispatch**, as D4-43 §45 requires. Results are appended in §8 after
retrieval; the plan above §8 is not changed afterwards.

## 1. Request

| Field | Value |
|---|---|
| Request ID | `sd-20261211-38` (the next after `sd-20261210-37`; verified unused in the `SHAKEDOWN.request` history) |
| Tested commit | the request commit, whose only change is `gateb/shakedown/SHAKEDOWN.request`. Its parent is the final D4-43 CP-01/02/04/05 code: `aca3b0f` (code identical to `169e4e2`; `aca3b0f` adds only the Revision 4 document) |
| `scope=` | `P1,V-R,F-T,Proof 2` |
| `cases=` | `Proof 2:(f)`. Matches by prefix: `(f)` and `(f) ADR-0010 placement controls`. |
| Cells | The workflow's shakedown matrix has no cell filter, so the request runs on L16, L18, W16 and W18. **W16 is the target cell.** The other cells' observations are recorded as incidental; they are not requested and not used to fill a W16 gap. No mechanism was added to filter cells (that would be scope growth). |

## 2. Why these cases

**P1 point 5 (the full observer lifecycle).**
- The GAS-P4-027 correction (`Launcher.finish`: confirm exit, otherwise retire the WinSW registration and require
  OS-confirmed absence) changed the retirement of P1 observers.
- Point 5 samples a live subject repeatedly with the cross-account ADR-0010 observer pair (web observing worker, and
  the reverse), across a wall-clock step. Each observer is a new registration of the **same service name**, so every
  sample exercises observer retirement followed by service-name reuse.
- The final code was observed on W18 only (sd-37 attempt 2, PASS). W16 was lost to infrastructure in sd-37. The last
  W16 observation (sd-36, `941df38`) predates the correction.

**P1 point 7: included.**
- Its observers run as the invoking account (`Account.SELF`), so it does not itself reuse an ADR-0010 service name.
- It does use the changed `Launcher.finish` for every observer, and it runs in the same P1 fixture after point 5's
  retirements.
- P1 is requested **unfiltered**: points 1–8 all run, which also keeps P1 a complete prerequisite (§3).

**Dependent schedule: Proof 2 (f) (adopted owner reclaim and contention).** It exercises the changed lifecycle
mechanism because, on Windows:
- it runs owner/follower pairs **under the exact ADR-0010 identities**: (web, worker), then (web, SELF), then (SELF,
  worker);
- the owner and the follower are live together, and the follower's reclaim against the live owner must be refused
  (live-owner refusal on the staging token);
- the owner is then terminated (`kill`, then `confirmExit`: affirmative termination), and the follower's subsequent
  reclaim is admitted (subsequent safe admission);
- the **web name is reused** in pair 2 and the **worker name** in pair 3, and reuse requires the previous registration
  to be retired with OS-confirmed absence. That is the same `Launcher` reuse path the GAS-P4-027 correction
  hardened.

The prefix `(f)` also runs the ADR-0010 placement controls (the staging placement under the service identities; the
CP-01 ownership model).

**Not repeated (D4-43 §18, §21):**
- the Flyway connection-loss variants (Proof 1 (e));
- F-O, §12.1 and F-R;
- the rest of Proof 2;
- V-H and P2.

The final observer change does not affect them, and they need no repetition for commit uniformity. §5 gives the
applicability determinations.

## 3. Prerequisite chain (preserved, not bypassed)

`Eligibility.PREREQUISITES`: `Proof 2` ← `P1`, `V-R`, `F-T`.
- All three are in `scope=` and run **in full**. Only the Proof 2 cases are filtered.
- The dispatcher decides Proof 2's eligibility from this run's recorded P1, V-R and F-T statuses on the same cell
  (diagnostic path):
  - FAIL or INVALID: Proof 2 is not run;
  - other states: it runs under the labelled preparation rule, with no readiness inference.
- No prior evidence is substituted (`APPROVED_PRIOR_EVIDENCE` is empty).
- P1 has no prerequisites.

## 4. Expected observations (explicit witnesses, W16)

| Witness (D4-43 §19) | Where it is observed |
|---|---|
| Original owner identity | P1 5 subject identity (`gas-pid/1;windows;pid=…;created=…`); Proof 2 (f) owner launch identity and token owner |
| Observer identity | each `p1-observer-N` launch: account (virtual account SID), PID and creation |
| Actual service-account identity | launch records under `NT SERVICE\GenealogyArchiveWeb` / `…Worker` (ADR-0010 SIDs), not the invoking account |
| Process lifetime overlap | P1 5 observer live while the subject is live; Proof 2 (f) owner and follower both live at the refusal |
| Required backend identity | Proof 2 (f) owner and follower database backends (distinct backend PIDs) at the contention |
| Live-owner observation | P1 5 classification SAME (or a safe REFUSE cross-account) against the live subject; Proof 2 (f) follower REFUSED while the owner lives |
| Observer retirement | the service lifecycle journal: `finished …` (exit confirmed) or `finished … by retiring its registration …; OS confirms it gone` for every observer |
| Affirmative process termination | Proof 2 (f) owner `kill`, then `confirmExit` evidence (`OS enumeration: pid absent` or `pid reused by another start`); never service status alone |
| Service-name reuse | journal `retire(…, "reuse: subject … confirmed gone by the OS")` before each re-registration of the same name; no `REFUSED reuse … still in use` |
| Subsequent safe admission | Proof 2 (f) follower reclaim `HELD interval=…` after the owner's confirmed exit |
| Dependent contention and staging behaviour | Proof 2 (f) case result and the placement controls (protected staging under the ADR-0010 identities) |
| Observer gone before reuse | for each reused name: the retirement's OS-confirmed absence precedes the next registration in the journal order |
| End-of-item retirement | the dispatcher's `service lifecycle (D4-42 Decision 2)` event with no problems |

Expected outcome: P1 5 PASS, P1 7 PASS, and Proof 2 (f) and its placement controls PASS on W16. No `INVALID` service
lifecycle record.

## 5. Applicability of earlier hosted observations (D4-43 §21)

| Observation | Original commit | Mechanism | Intervening change | Applicability | Additional verification |
|---|---|---|---|---|---|
| W18 P1 5/7 and dependents PASS (sd-37 att. 2) | `50041fd` | observer lifecycle (GAS-P4-027) | CP-01 (installer only), CP-02 (Maven bootstrap only), CP-04 (`gateb/src/gateb/guard`, identity CLIs, VM scripts), CP-05 (VM scripts) | applicable: none of these is in the harness launcher or the runners | none |
| W16 P1/Proof 2/F-O/§12.1/F-R PASS (sd-36) | `941df38` | pre-GAS-P4-027 observer retirement | GAS-P4-027 `Launcher.finish` | **not applicable** to the observer lifecycle | **this request** |
| W16/L Proof 1 (e) both connection-loss variants (sd-35/36) | `cc4ea52` / `941df38` | Flyway connection loss | observer lifecycle only (independent review, D4-43 §18) | applicable | none |
| Ordinary CI service test (Windows) | per head | installer and services | CP-01 `logs\service` grant (`a75b7a7`) | re-verified by ordinary CI on the final head | ordinary CI |
| Guarded Prepare (Windows Maven) | `9c6c53b` | CP-02 SafeUnzip | none since | applicable; final guarded preparation repeats it | final guarded preparation |

CP-04 and the shakedown path:
- The shakedown guard uses only `PersistentGuard.contextPresent` (refuse when a persistent context is present), which
  CP-04 did not change.
- No shakedown runner uses the persistent admission. `VhProbe` (persistent V-H(5/6) only, corrected in `7b2ba47`) is
  not dispatched by the shakedown.
- The shakedown classpath compiles `gateb/src` and `gateb/harness`, so this request compiles all of them.

## 6. Retry boundary (D4-42I, D4-43 §46)

- **Classified infrastructure loss** affecting W16 (HTTP 429, runner disconnect, missing platform utility, workflow
  cancellation): **at most one** re-run of the failed jobs (attempt 2). The same practice as sd-33, sd-36 and sd-37.
- If attempt 2 is also lost, stop: report the precise remaining W16 gap and request owner direction. No further
  request.
- **Behavioural FAIL, INVALID or INCONCLUSIVE**: never retried. The adverse result is preserved and investigated
  within the approved bounded scope.
- No attempt is erased.

## 7. Prohibitions observed

- Not AU-9.
- Not a Gate B proof.
- No persistent VM.
- No dependency cache.
- Included capacity only.

## 8. Results (appended after retrieval, 2026-12-11)

Run 48729493224 (`293b0e6`):
- Attempt 1: every shakedown cell.
- Attempt 2: a re-run of the failed AU-6 legacy job only (one classified HTTP 429 retry). **Correction:** this section
  first said attempt 2 covered the AU-6 job only. In fact GitHub also re-ran the jobs that depend on AU-6, which are
  all four shakedown cells. See "Attempt 2" below. Artifacts are in `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-43.csv`.

| Cell | Result |
|---|---|
| **W16 (target)** | Prerequisites P1, V-R and F-T established on W16. **P1 points 1–8 OBSERVED-PASS** (selected mechanism). **Proof 2 (f) OBSERVED-PASS** and **(f) ADR-0010 placement controls OBSERVED-PASS**. Artifact `16496061378`, 131,841 bytes. |
| W18 (incidental) | identical to W16. Artifact `16494909100`. |
| L16, L18 (incidental) | lost: Maven Central HTTP 429 at harness compilation, before any case. No observation. Not retried (not targeted). |

**W16 detail:**
- **P1 5:** observer `NT SERVICE\GenealogyArchiveWeb`, 180 s and a +90 s / −90 s wall-clock step. The live subject
  was REFUSE throughout (cross-account; safe). The administrator stability series is SAME. Each observer was
  retired by `Launcher.finish` before the next registration of the same name. No `REFUSED reuse` occurred, and there
  is no `service lifecycle` INVALID record.
- **P1 7:** every negative control REFUSE against the live subject; the positive wrapper control read SAME. The synthetic delayed-helper control (70,000 ms
  delay, 60,000 ms deadline) read `REFUSE … no answer within the 60000 ms deadline (helper_retired)` (60,035 ms): the
  observation deadline is enforced and the helper retired.
- **Lifecycle journal** (P1 and Proof 2 events): **0** `REFUSED reuse`; the `service lifecycle (D4-42 Decision 2)`
  problems are `[]` for both items. Every reuse is preceded by `retired … (reuse: subject … confirmed gone by the OS;
  [stop ok, uninstall ok]; absent from the SCM)`.
- **Proof 2 (f):** for each of the pairs web→worker, web→runneradmin and runneradmin→worker:
  - the follower was **refused while the owner was alive**;
  - the owner was terminated and its exit confirmed by the OS, then the follower **reclaimed**.

  The web name was reused in pair 2 and the worker name in pair 3, after OS-confirmed retirement.
- **Placement controls:** both ADR-0010 identities were live together; the installer-shaped placements were
  admitted; untrusted owner, broad grant, WRITE_DAC-only rights, junction and substitution were refused.
- Witness fields are in the run's `events.jsonl` (subject and observer launch identities and accounts, backend PIDs,
  the lifecycle journal, exit confirmations).

**Adverse observation (both Windows cells): `Proof 2 (p) backend identity — OBSERVED-INVALID`.** "The runner ended
without recording this case." The case was **outside the requested schedule**. `caseP` also records that matrix case,
but its guarded call named only `(p)`, so the filter skipped it unrecorded and the dispatcher's sweep marked it
INVALID. This is a filter bookkeeping defect, not a behavioural observation. It is recorded as **GAS-P4-033** and
corrected in `b3307f4`. The correction is not re-observed by a filtered hosted run; no further request is made.

**Retry reconciliation:**
- AU-6 legacy: attempt 1 lost to HTTP 429; attempt 2 (job 149810907128) complete. Both approved digests verified;
  tampered, swapped and missing artifacts refused. The retry boundary for that job is used.
- No behavioural result was retried.

**Attempt 2 (dependent re-run, 2026-12-11).**
- **What ran:** `gh run rerun 48729493224 --job 149798052123` re-ran the failed AU-6 job. GitHub re-ran its dependent
  jobs with it: all four shakedown cells, on the same commit and request. The guards and Prepare results were carried
  over from attempt 1.
- **Request count:** no additional request was dispatched.
- **W16 and W18** (artifacts 16497056556 and 16497565902): identical to attempt 1.
  - P1 1–8, V-R, F-T, Proof 2 (f) and the placement controls OBSERVED-PASS.
  - Lifecycle journal: 0 `REFUSED reuse`, problems `[]`.
  - `(p) backend identity` OBSERVED-INVALID (GAS-P4-033).
- **L16 and L18** (artifacts 16496775682 and 16496422776): the first Linux observations of this request.
  - P1 1–8, V-R, F-T and Proof 2 (f) OBSERVED-PASS.
  - The placement controls are Windows-only.
  - `(p) backend identity` OBSERVED-INVALID (GAS-P4-033).
- **No conflict with attempt 1.** Both attempts are preserved. The W16 target was already observed in attempt 1, so
  attempt 2 is a second, consistent W16 observation. It is not a retry of a W16 loss.
