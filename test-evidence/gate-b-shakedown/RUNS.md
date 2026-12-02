# HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

D4-38 part A (owner, 2026-12-01). Every run below is a **non-evidentiary harness shakedown** on disposable
GitHub-hosted cells (Ubuntu 24.04, Windows Server 2025; PostgreSQL 16 and 18; scratch databases; manufactured data).
No line here is a Gate B outcome, and none counts toward Gate B. Results are worded `OBSERVED-…`.

**How these records were made.** Each shakedown job uploads its raw records (`test-evidence/gate-b-shakedown/`, with
per-run SHA-256 manifests) as a workflow artifact, and publishes its sanitized observation summaries as public
annotations. The builder's session could read only the public annotations and job and step results (downloading
artifacts needs repository credentials, which the session was not permitted to use). The sections below are built
from those public data, unedited, followed by the builder's classification. The raw artifacts remain on GitHub for
the platform's retention period; retrieving and committing them needs the owner's credentials.

**Classification keys:** *harness defect* (the harness or workflow was wrong), *infrastructure* (runner, network or
service failure), *prototype defect*, *substantive observation* (behaviour of the mechanism under test that needs
engineering attention), *expected*.

## sd-20261201-01 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46791959764` (Gate B feasibility (guarded)), commit `d9d76a35ae095963799fb1af35eb50a927acc021`, created 2026-12-02T02:02:17Z, conclusion **failure**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261201-01 invoked by head commit d9d76a35ae095963799fb1af35eb50a927acc021
```

### Shakedown / L16 (NOT GATE B EVIDENCE): failure
- step 8 `Build harness (profile gateb)`: **failure**
- warning — warning:

```
No files were found with the provided path: test-evidence/gate-b-shakedown/. No artifacts will be uploaded.
```
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16:

```
no shakedown observations were recorded
```
- failure — failure:

```
Process completed with exit code 1.
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/1):

```
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_5152559e9a, history installed_by gateb_adm_5152559e9a, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-FAIL | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 5045 full; 5046 full; 5047 restricted {pid=5047, backend_start=null, usename=gateb_rt2_5152559e9a, state=null, datname=gateb_scratch_5152559e9a}; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=false, sqlState=57014, detail=ERROR: canceling statement due to user request]
F-T | nested-tx | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-edt | OBSERVED-NOT_RUN | runner not implemented
F-T | outermost | OBSERVED-NOT_RUN | runner not implemented
F-R | acceptance | OBSERVED-PASS | PASS: every operation credited in every interval
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN � NOT GATE B EVIDENCE W18 (1/1):

```
F-R | acceptance | OBSERVED-PASS | PASS: every operation credited in every interval
F-T | nested-tx | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-edt | OBSERVED-NOT_RUN | runner not implemented
F-T | outermost | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_208948194c, history installed_by gateb_adm_208948194c, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-FAIL | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 1884 full; 10032 full; 7544 restricted {pid=7544, backend_start=null, usename=gateb_rt2_208948194c, state=null, datname=gateb_scratch_208948194c}; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=false, sqlState=57014, detail=ERROR: canceling statement due to user request]
```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN � NOT GATE B EVIDENCE W16 (1/1):

```
F-R | acceptance | OBSERVED-PASS | PASS: every operation credited in every interval
F-T | nested-tx | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-edt | OBSERVED-NOT_RUN | runner not implemented
F-T | outermost | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_58cddb5f3d, history installed_by gateb_adm_58cddb5f3d, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-FAIL | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 5356 full; 3732 full; 6968 restricted {pid=6968, backend_start=null, usename=gateb_rt2_58cddb5f3d, state=null, datname=gateb_scratch_58cddb5f3d}; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=false, sqlState=57014, detail=ERROR: canceling statement due to user request]
```

**Builder's classification (sd-20261201-01).**
- L16 `Build harness` failed while the same build passed in the prepare job and on L18, W16 and W18: *infrastructure*
  (unclassifiable further without the job log; the workflow now publishes failing steps' error lines as annotations).
- V-R 4 OBSERVED-FAIL on every cell that ran: the candidate grant did not let the administrative role see
  `backend_start`/`state` of a backend of a role it is not a member of: *substantive observation about the candidate
  grant*, anticipated by plan §5.4 ("visibility may need pg_read_all_stats … to be established"). Correction:
  `pg_read_all_stats` added to the candidate (read-only; no signalling); V-R 5 keeps measuring reach (commit `67c7671`).
- V-R N same-role signalling recorded 57014: the probe cancelled its own statement: *harness defect*, fixed (probe now
  targets a peer backend of the same role).
- F-T NOT RUN: the case matrix still marked F-T unimplemented: *harness defect*, fixed.
- F-R OBSERVED-PASS on L18, W18 and W16 with the renewal as the runtime role and readbacks as the observer role.

## sd-20261201-02 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46794028337` (Gate B feasibility (guarded)), commit `fb9fa9a`, created 2026-12-02T02:18:29Z, conclusion **failure**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261201-02 invoked by head commit fb9fa9a4f48891df1e98898f873b160039d73f96
```

### Shakedown / ${{ matrix.cell }} (NOT GATE B EVIDENCE): skipped

**Builder's classification (sd-20261201-02).** No shakedown job ran: the Windows prepare job failed in the new
GAS-GB-PREP-005 step after the check had succeeded (genuine Handle verified, tampered pin refused), because the
expected refusal's exit status 1 propagated as the step's status: *harness defect (workflow)*, fixed (the refusal's
output is captured and the step exits 0 explicitly). Re-requested as sd-20261201-03.

